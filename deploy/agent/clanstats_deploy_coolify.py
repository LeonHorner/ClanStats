#!/usr/bin/env python3
"""The deployment agent for an installation in Coolify.

Runs as a container next to ClanStats and looks for deployments every minute. The rules are those of
clanstats_deploy.py; only the steps on the host differ. They go through Coolify's API, so the agent
needs no access to Docker: Coolify backs up the database, starts the images and reports the result.

Configuration (environment variables, see deploy/coolify/README.md):
  CLANSTATS_REPOSITORY, CLANSTATS_ENVIRONMENT, CLANSTATS_IMAGE_PREFIX, CLANSTATS_ENVIRONMENT_URL
                                 as in clanstats_deploy.py
  CLANSTATS_BASE_URL             address for the smoke test (default: CLANSTATS_ENVIRONMENT_URL)
  CLANSTATS_GITHUB_TOKEN         token that may read and write deployments
  CLANSTATS_COOLIFY_URL          address of Coolify, without /api/v1
  CLANSTATS_COOLIFY_TOKEN        API token with the permissions read, write and deploy
  CLANSTATS_COOLIFY_APPLICATION  UUID of the ClanStats application
  CLANSTATS_COOLIFY_DATABASE     UUID of its database, which needs a backup schedule
  CLANSTATS_STATE_DIR            directory that remembers the running images (default /state)
"""

from __future__ import annotations

import json
import os
import time
import urllib.error
import urllib.parse
import urllib.request
from collections.abc import Callable
from pathlib import Path

import clanstats_deploy as agent
from clanstats_deploy import Images, StepFailed, log

INTERVAL = 60
POLL_INTERVAL = 5
BACKUP_TIMEOUT = 1800
DEPLOY_TIMEOUT = 900
SMOKE_TEST_ATTEMPTS = 40


class Coolify:
    """The part of Coolify's API that a deployment needs."""

    def __init__(self, url: str, token: str):
        self._base = url.rstrip("/") + "/api/v1"
        self._token = token

    def request(self, method: str, path: str, body: dict | None = None):
        request = urllib.request.Request(
            self._base + path,
            method=method,
            data=None if body is None else json.dumps(body).encode(),
            headers={
                "Accept": "application/json",
                "Authorization": f"Bearer {self._token}",
                "Content-Type": "application/json",
            },
        )
        try:
            with urllib.request.urlopen(request, timeout=60) as response:
                return json.loads(response.read() or b"null")
        except urllib.error.HTTPError as error:
            raise StepFailed(f"Coolify answered {method} {path.split('?')[0]} with {error.code}") from error


class CoolifyHost:
    """The ClanStats application and its database in Coolify."""

    def __init__(self, coolify, application: str, database: str, state_dir: str,
                 smoke_test: Callable[[], None], sleep: Callable[[float], None] = time.sleep):
        self._coolify = coolify
        self._application = application
        self._database = database
        self._state = Path(state_dir) / "images.json"
        self._smoke_test = smoke_test
        self._sleep = sleep

    def running_images(self) -> Images | None:
        if not self._state.exists():
            return None
        return Images(**json.loads(self._state.read_text()))

    def backup(self, label: str) -> None:
        schedules = self._coolify.request("GET", f"/databases/{self._database}/backups")
        schedule = next((s["uuid"] for s in schedules if s.get("enabled")), None)
        if schedule is None:
            raise StepFailed("backup failed: the database has no active backup schedule in Coolify")
        path = f"/databases/{self._database}/backups/{schedule}"
        known = {e["uuid"] for e in self._executions(path)}
        self._coolify.request("PATCH", path, {"backup_now": True})

        def finished() -> bool:
            new = [e for e in self._executions(path) if e["uuid"] not in known]
            if any(e["status"] == "failed" for e in new):
                raise StepFailed("backup failed in Coolify")
            return any(e["status"] == "success" for e in new)

        self._wait(finished, BACKUP_TIMEOUT, "backup")
        log(f"Backup before {label} finished")

    def _executions(self, path: str) -> list[dict]:
        return self._coolify.request("GET", path + "/executions")["executions"]

    def deploy(self, images: Images) -> None:
        self._coolify.request("PATCH", f"/applications/{self._application}/envs/bulk", {"data": [
            {"key": "CLANSTATS_BACKEND_IMAGE", "value": images.backend},
            {"key": "CLANSTATS_FRONTEND_IMAGE", "value": images.frontend},
        ]})
        started = self._coolify.request("POST", f"/deploy?uuid={urllib.parse.quote(self._application)}")
        deployment = started["deployments"][0]["deployment_uuid"]

        def finished() -> bool:
            status = self._coolify.request("GET", f"/deployments/{deployment}")["status"]
            if status not in ("queued", "in_progress", "finished"):
                raise StepFailed(f"Coolify deployment {deployment}: {status}")
            return status == "finished"

        self._wait(finished, DEPLOY_TIMEOUT, "deployment")
        partial = self._state.with_suffix(".partial")
        partial.write_text(json.dumps({"backend": images.backend, "frontend": images.frontend}))
        partial.replace(self._state)

    def smoke_test(self) -> None:
        self._smoke_test()

    def _wait(self, finished: Callable[[], bool], timeout: int, step: str) -> None:
        for _ in range(timeout // POLL_INTERVAL):
            if finished():
                return
            self._sleep(POLL_INTERVAL)
        raise StepFailed(f"{step} did not finish within {timeout // 60} minutes")


def main() -> None:
    env = os.environ
    environment_url = env["CLANSTATS_ENVIRONMENT_URL"].rstrip("/")
    base_url = (env.get("CLANSTATS_BASE_URL") or environment_url).rstrip("/")
    state_dir = env.get("CLANSTATS_STATE_DIR", "/state")
    config = agent.config_from_environment({
        **env,
        "CLANSTATS_DEPLOY_DIR": state_dir,
        "CLANSTATS_BACKUP_DIR": state_dir,
        "CLANSTATS_BASE_URL": base_url,
    })
    # The frontend only answers for its public host name, also when the base URL is another address.
    headers = {"Host": urllib.parse.urlsplit(environment_url).netloc}
    host = CoolifyHost(
        Coolify(env["CLANSTATS_COOLIFY_URL"], env["CLANSTATS_COOLIFY_TOKEN"]),
        env["CLANSTATS_COOLIFY_APPLICATION"],
        env["CLANSTATS_COOLIFY_DATABASE"],
        state_dir,
        lambda: agent.smoke_test(base_url, headers, SMOKE_TEST_ATTEMPTS),
    )
    github = agent.GitHub(env.get("CLANSTATS_GITHUB_API_URL") or "https://api.github.com",
                          config.repository, env["CLANSTATS_GITHUB_TOKEN"])
    log(f"Looking for {config.environment} deployments of {config.repository}")
    while True:
        try:
            agent.run(config, github, host)
        except Exception as error:  # noqa: BLE001 - for example GitHub is unreachable; try again
            log(f"Looking for deployments failed: {error}")
        time.sleep(INTERVAL)


if __name__ == "__main__":
    main()
