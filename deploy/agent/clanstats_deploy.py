#!/usr/bin/env python3
"""Pull-based deployment agent of ClanStats.

Runs on a host, started every minute by a systemd timer. It asks GitHub for the newest deployment
of its environment, checks it, makes a database backup, starts the requested images with Docker
Compose, waits until they are healthy, runs a smoke test and reports the result back to the
deployment. If a step fails, it starts the previous images again. The host needs no inbound
access: it only calls the GitHub API and pulls images.

Configuration (environment variables, see deploy/README.md):
  CLANSTATS_REPOSITORY        owner/name of the repository whose deployments are handled
  CLANSTATS_ENVIRONMENT       staging or production
  CLANSTATS_IMAGE_PREFIX      allowed images, for example ghcr.io/<owner>/clanstats-
  CLANSTATS_DEPLOY_DIR        directory with compose.yaml and clanstats.env
  CLANSTATS_BACKUP_DIR        directory for the backups made before each deployment
  CLANSTATS_KEEP_BACKUPS      number of pre-deployment backups to keep (default 10)
  CLANSTATS_BASE_URL          address of the router on the host for the smoke test
  CLANSTATS_ENVIRONMENT_URL   public address, shown on GitHub; its host name is sent in the smoke test
  CLANSTATS_GITHUB_TOKEN_FILE file with a token that may read and write deployments
  CLANSTATS_GITHUB_API_URL    GitHub API (default https://api.github.com; changed in tests)

Only the Python standard library is used, so the agent runs on any host with Python 3.10 or later.
"""

from __future__ import annotations

import datetime
import fcntl
import json
import os
import re
import subprocess
import time
import urllib.error
import urllib.parse
import urllib.request
from dataclasses import dataclass, replace
from pathlib import Path

WORKFLOW_BOT = "github-actions[bot]"
WAITING = {None, "queued", "pending"}
COMPONENTS = ("backend", "frontend")
DESCRIPTION_LIMIT = 140
RELEASE_TAG = re.compile(r"v([0-9]+)\.([0-9]+)\.([0-9]+)(?:-beta\.([0-9]+))?")
TAGS_PER_PAGE = 100
SMOKE_TEST_PATHS = ("/healthz", "/de/", "/en/", "/api/v1/clans")


class Rejected(Exception):
    """The deployment does not meet the rules for this environment and is not carried out."""


class StepFailed(Exception):
    """A step of the deployment failed."""


@dataclass(frozen=True)
class Config:
    repository: str
    environment: str
    image_prefix: str
    deploy_dir: str
    backup_dir: str
    base_url: str
    environment_url: str | None
    keep_backups: int


@dataclass(frozen=True)
class Deployment:
    id: int
    sha: str
    creator: str
    payload: object
    state: str | None


@dataclass(frozen=True)
class Images:
    backend: str
    frontend: str
    # The release these images were deployed as, shown on the website; None between two releases.
    version: str | None = None


def plan(deployments: list[Deployment]) -> tuple[Deployment | None, list[Deployment]]:
    """The deployment to carry out (the newest one, if it waits) and older waiting ones it supersedes."""
    newest_first = sorted(deployments, key=lambda d: d.id, reverse=True)
    if not newest_first:
        return None, []
    newest = newest_first[0]
    target = newest if newest.state in WAITING else None
    superseded = [d for d in newest_first[1:] if d.state in WAITING]
    return target, superseded


def images(payload: object, prefix: str) -> Images:
    """The images a deployment asks for: one per component, from the allowed registry, by digest."""
    if not isinstance(payload, dict):
        raise Rejected("Rejected: the deployment names no images")
    found = {}
    for component in COMPONENTS:
        value = payload.get(component)
        pattern = re.escape(prefix + component) + r"@sha256:[0-9a-f]{64}"
        if not isinstance(value, str) or not re.fullmatch(pattern, value):
            raise Rejected(f"Rejected: the {component} image is not an allowed image by digest")
        found[component] = value
    return Images(**found)


def check(deployment: Deployment, config: Config, on_main: bool, staged: bool) -> None:
    """Accepts only deployments of the release workflow, of commits on main; production only after staging."""
    if deployment.creator != WORKFLOW_BOT:
        raise Rejected("Rejected: not created by the deployment workflow")
    if not on_main:
        raise Rejected("Rejected: the commit is not on main")
    if config.environment == "production" and not staged:
        raise Rejected("Rejected: these images were not deployed successfully to staging")


def release_version(tags: list[str]) -> str | None:
    """The version of a commit with these tags, without "v": a stable release before betas, then the highest."""
    releases = [match for match in map(RELEASE_TAG.fullmatch, tags) if match]
    if not releases:
        return None

    def rank(match: re.Match) -> tuple:
        major, minor, patch, beta = match.groups()
        return beta is None, int(major), int(minor), int(patch), int(beta or 0)

    return max(releases, key=rank)[0][1:]


def find_version(github, sha: str) -> str | None:
    """The release of a commit. It is only shown, so a failed lookup does not stop the deployment."""
    try:
        return release_version(github.tags(sha))
    except Exception as error:  # noqa: BLE001
        log(f"The version of {sha[:7]} is unknown: {error}")
        return None


def describe_failure(error: Exception, restored: bool) -> str:
    suffix = "; previous version restored" if restored else ""
    text = str(error)[: DESCRIPTION_LIMIT - len(suffix)]
    return text + suffix


def run(config: Config, github, host) -> None:
    """Handles the newest waiting deployment of the environment, if any."""
    target, superseded = plan(github.deployments(config.environment))
    for deployment in superseded:
        github.status(deployment.id, "error", "Superseded by a newer deployment")
    if target is None:
        return
    short = target.sha[:7]
    try:
        requested = images(target.payload, config.image_prefix)
        staged = config.environment == "production" and github.staged(target.payload)
        check(target, config, on_main=github.on_main(target.sha), staged=staged)
    except Rejected as rejection:
        log(f"Deployment {target.id} of {short}: {rejection}")
        github.status(target.id, "error", str(rejection)[:DESCRIPTION_LIMIT])
        return

    requested = replace(requested, version=find_version(github, target.sha))
    log(f"Deployment {target.id}: deploying {short}")
    github.status(target.id, "in_progress", f"Deploying {short}")
    previous = host.running_images()
    try:
        host.backup(short)
        host.deploy(requested)
        host.smoke_test()
    except Exception as failure:  # noqa: BLE001 - every failure is reported and rolled back
        log(f"Deployment {target.id} failed: {failure}")
        restored = previous is not None and previous != requested
        if restored:
            try:
                host.deploy(previous)
            except Exception as rollback_failure:  # noqa: BLE001
                log(f"Restoring the previous version failed: {rollback_failure}")
                restored = False
        github.status(target.id, "failure", describe_failure(failure, restored))
        return
    log(f"Deployment {target.id}: {short} is running")
    github.status(target.id, "success", f"Deployed {short}", config.environment_url)


def log(message: str) -> None:
    print(message, flush=True)


class GitHub:
    """The deployments API of one repository."""

    def __init__(self, api_url: str, repository: str, token: str):
        self._base = f"{api_url.rstrip('/')}/repos/{repository}"
        self._token = token

    def _request(self, method: str, path: str, body: dict | None = None):
        request = urllib.request.Request(
            self._base + path,
            method=method,
            data=None if body is None else json.dumps(body).encode(),
            headers={
                "Accept": "application/vnd.github+json",
                "Authorization": f"Bearer {self._token}",
                "X-GitHub-Api-Version": "2022-11-28",
                "Content-Type": "application/json",
                "User-Agent": "clanstats-deploy",
            },
        )
        with urllib.request.urlopen(request, timeout=30) as response:
            return json.loads(response.read() or b"null")

    def _deployments(self, environment: str, count: int) -> list[Deployment]:
        found = []
        for item in self._request("GET", f"/deployments?environment={environment}&per_page={count}"):
            statuses = self._request("GET", f"/deployments/{item['id']}/statuses?per_page=1")
            payload = item.get("payload")
            if isinstance(payload, str):
                try:
                    payload = json.loads(payload)
                except ValueError:
                    pass
            found.append(
                Deployment(
                    id=item["id"],
                    sha=item["sha"],
                    creator=(item.get("creator") or {}).get("login", ""),
                    payload=payload,
                    state=statuses[0]["state"] if statuses else None,
                )
            )
        return found

    def deployments(self, environment: str) -> list[Deployment]:
        return self._deployments(environment, 10)

    def on_main(self, sha: str) -> bool:
        try:
            comparison = self._request("GET", f"/compare/main...{sha}")
        except urllib.error.HTTPError as error:
            if error.code == 404:
                return False
            raise
        return comparison.get("status") in ("identical", "behind")

    def tags(self, sha: str) -> list[str]:
        """The names of the tags of a commit."""
        found = []
        page = 1
        while True:
            tags = self._request("GET", f"/tags?per_page={TAGS_PER_PAGE}&page={page}")
            found += [tag["name"] for tag in tags if tag["commit"]["sha"] == sha]
            if len(tags) < TAGS_PER_PAGE:
                return found
            page += 1

    def staged(self, payload: object) -> bool:
        return any(d.payload == payload and d.state == "success" for d in self._deployments("staging", 30))

    def status(self, deployment_id: int, state: str, description: str, environment_url: str | None = None) -> None:
        body = {"state": state, "description": description, "auto_inactive": True}
        if environment_url:
            body["environment_url"] = environment_url
        self._request("POST", f"/deployments/{deployment_id}/statuses", body)


class Host:
    """The Compose project on this host. The images to run are kept in images.env."""

    def __init__(self, config: Config):
        self._dir = Path(config.deploy_dir)
        self._backups = Path(config.backup_dir)
        self._keep = config.keep_backups
        self._base_url = config.base_url.rstrip("/")
        # The frontend only answers for its public host name, as the reverse proxy forwards it.
        self._host = urllib.parse.urlsplit(config.environment_url).hostname if config.environment_url else None
        self._images = self._dir / "images.env"

    def _compose(self, *args: str, stdout=None) -> subprocess.CompletedProcess:
        command = ["docker", "compose", "--project-directory", str(self._dir), "--env-file",
                   str(self._dir / "clanstats.env"), "--env-file", str(self._images), *args]
        return subprocess.run(command, check=False, stdout=stdout if stdout else subprocess.PIPE,
                              stderr=subprocess.PIPE, text=stdout is None)

    def running_images(self) -> Images | None:
        if not self._images.exists():
            return None
        values = dict(line.split("=", 1) for line in self._images.read_text().splitlines() if "=" in line)
        return Images(values["CLANSTATS_BACKEND_IMAGE"], values["CLANSTATS_FRONTEND_IMAGE"],
                      values.get("CLANSTATS_VERSION") or None)

    def backup(self, label: str) -> None:
        if not self._images.exists():
            log("First deployment: no database to back up")
            return
        self._backups.mkdir(parents=True, exist_ok=True)
        stamp = datetime.datetime.now(datetime.timezone.utc).strftime("%Y%m%dT%H%M%SZ")
        target = self._backups / f"clanstats-{stamp}-{label}.dump"
        partial = target.with_suffix(".partial")
        with open(os.open(partial, os.O_WRONLY | os.O_CREAT | os.O_TRUNC, 0o600), "wb") as out:
            result = self._compose("exec", "-T", "postgres", "sh", "-c",
                                   'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc', stdout=out)
        if result.returncode != 0:
            partial.unlink(missing_ok=True)
            raise StepFailed("backup failed: " + result.stderr.decode(errors="replace").strip()[-200:])
        partial.rename(target)
        for old in sorted(self._backups.glob("clanstats-*.dump"))[: -self._keep]:
            old.unlink()
        log(f"Backup written to {target}")

    def deploy(self, images: Images) -> None:
        previous = self._images.read_text() if self._images.exists() else None
        self._images.write_text(
            f"CLANSTATS_BACKEND_IMAGE={images.backend}\nCLANSTATS_FRONTEND_IMAGE={images.frontend}\n"
            f"CLANSTATS_VERSION={images.version or ''}\n")
        for args in (("pull", "--quiet"), ("up", "--detach", "--wait", "--wait-timeout", "300", "--remove-orphans")):
            result = self._compose(*args)
            if result.returncode != 0:
                if previous is None:
                    self._images.unlink()
                else:
                    self._images.write_text(previous)
                raise StepFailed(f"{args[0]} failed: " + result.stderr.strip()[-200:])

    def smoke_test(self) -> None:
        for path in SMOKE_TEST_PATHS:
            url = self._base_url + path
            for attempt in range(10):
                try:
                    request = urllib.request.Request(url, headers={"Host": self._host} if self._host else {})
                    with urllib.request.urlopen(request, timeout=10) as response:
                        if response.status == 200:
                            break
                except (urllib.error.URLError, OSError):
                    pass
                time.sleep(3)
            else:
                raise StepFailed(f"smoke test failed: {path} did not answer with 200")


def config_from_environment(env: os._Environ) -> Config:
    environment = env["CLANSTATS_ENVIRONMENT"]
    if environment not in ("staging", "production"):
        raise SystemExit("CLANSTATS_ENVIRONMENT must be staging or production")
    return Config(
        repository=env["CLANSTATS_REPOSITORY"],
        environment=environment,
        image_prefix=env["CLANSTATS_IMAGE_PREFIX"],
        deploy_dir=env["CLANSTATS_DEPLOY_DIR"],
        backup_dir=env["CLANSTATS_BACKUP_DIR"],
        base_url=env.get("CLANSTATS_BASE_URL", "http://127.0.0.1:8080"),
        environment_url=env.get("CLANSTATS_ENVIRONMENT_URL") or None,
        keep_backups=int(env.get("CLANSTATS_KEEP_BACKUPS", "10")),
    )


def main() -> None:
    config = config_from_environment(os.environ)
    token = Path(os.environ["CLANSTATS_GITHUB_TOKEN_FILE"]).read_text().strip()
    api_url = os.environ.get("CLANSTATS_GITHUB_API_URL", "https://api.github.com")
    with open(Path(config.deploy_dir) / ".deploy.lock", "w") as lock:
        try:
            fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
        except BlockingIOError:
            log("Another deployment is running")
            return
        run(config, GitHub(api_url, config.repository, token), Host(config))


if __name__ == "__main__":
    main()
