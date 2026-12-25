"""Unit tests of the deployment agent: python3 -m unittest discover -s deploy/agent"""

import subprocess
import tempfile
import unittest
from dataclasses import replace
from pathlib import Path

import clanstats_deploy as agent

PREFIX = "ghcr.io/example/clanstats-"
SHA = "a" * 40
BACKEND = PREFIX + "backend@sha256:" + "1" * 64
FRONTEND = PREFIX + "frontend@sha256:" + "2" * 64
PAYLOAD = {"backend": BACKEND, "frontend": FRONTEND}


def deployment(id, state=None, creator=agent.WORKFLOW_BOT, payload=PAYLOAD, sha=SHA):
    return agent.Deployment(id=id, sha=sha, creator=creator, payload=payload, state=state)


def config(environment="staging"):
    return agent.Config(
        repository="example/clanstats",
        environment=environment,
        image_prefix=PREFIX,
        deploy_dir="/srv/clanstats",
        backup_dir="/srv/clanstats/backups",
        base_url="http://127.0.0.1:8080",
        environment_url="https://staging.example.test",
        keep_backups=3,
    )


class PlanTest(unittest.TestCase):
    def test_handles_the_newest_waiting_deployment(self):
        target, superseded = agent.plan([deployment(2), deployment(1, "success")])

        self.assertEqual(target.id, 2)
        self.assertEqual(superseded, [])

    def test_supersedes_older_waiting_deployments(self):
        target, superseded = agent.plan([deployment(1), deployment(3, "queued"), deployment(2, "pending")])

        self.assertEqual(target.id, 3)
        self.assertEqual([d.id for d in superseded], [2, 1])

    def test_supersedes_waiting_deployments_older_than_a_handled_one(self):
        target, superseded = agent.plan([deployment(2, "success"), deployment(1)])

        self.assertIsNone(target)
        self.assertEqual([d.id for d in superseded], [1])

    def test_without_waiting_deployments_does_nothing(self):
        self.assertEqual(agent.plan([deployment(2, "failure"), deployment(1, "in_progress")]), (None, []))

    def test_without_deployments_does_nothing(self):
        self.assertEqual(agent.plan([]), (None, []))


class ImagesTest(unittest.TestCase):
    def test_accepts_both_images_by_digest(self):
        self.assertEqual(agent.images(PAYLOAD, PREFIX), agent.Images(BACKEND, FRONTEND))

    def test_rejects_a_missing_image(self):
        with self.assertRaisesRegex(agent.Rejected, "frontend"):
            agent.images({"backend": BACKEND}, PREFIX)

    def test_rejects_an_image_from_another_registry(self):
        with self.assertRaisesRegex(agent.Rejected, "backend"):
            agent.images({**PAYLOAD, "backend": "docker.io/other/clanstats-backend@sha256:" + "1" * 64}, PREFIX)

    def test_rejects_a_tag_instead_of_a_digest(self):
        with self.assertRaisesRegex(agent.Rejected, "frontend"):
            agent.images({**PAYLOAD, "frontend": PREFIX + "frontend:latest"}, PREFIX)

    def test_rejects_a_payload_that_is_not_an_object(self):
        with self.assertRaises(agent.Rejected):
            agent.images("backend", PREFIX)


class CheckTest(unittest.TestCase):
    def test_accepts_a_staging_deployment_of_a_main_commit(self):
        agent.check(deployment(1), config("staging"), on_main=True, staged=False)

    def test_rejects_a_deployment_not_created_by_the_workflow(self):
        with self.assertRaisesRegex(agent.Rejected, "workflow"):
            agent.check(deployment(1, creator="someone"), config(), on_main=True, staged=True)

    def test_rejects_a_commit_that_is_not_on_main(self):
        with self.assertRaisesRegex(agent.Rejected, "main"):
            agent.check(deployment(1), config(), on_main=False, staged=True)

    def test_rejects_production_images_that_did_not_pass_staging(self):
        with self.assertRaisesRegex(agent.Rejected, "staging"):
            agent.check(deployment(1), config("production"), on_main=True, staged=False)

    def test_accepts_production_images_that_passed_staging(self):
        agent.check(deployment(1), config("production"), on_main=True, staged=True)


class ReleaseVersionTest(unittest.TestCase):
    def test_names_the_release_of_the_commit(self):
        self.assertEqual(agent.release_version(["v1.2.0"]), "1.2.0")

    def test_names_a_beta(self):
        self.assertEqual(agent.release_version(["v1.3.0-beta.1"]), "1.3.0-beta.1")

    def test_prefers_the_stable_release_to_its_betas(self):
        self.assertEqual(agent.release_version(["v1.3.0-beta.1", "v1.3.0", "v1.3.0-beta.2"]), "1.3.0")

    def test_compares_versions_as_numbers(self):
        self.assertEqual(agent.release_version(["v1.3.0-beta.10", "v1.3.0-beta.9"]), "1.3.0-beta.10")

    def test_ignores_tags_that_are_no_release(self):
        self.assertIsNone(agent.release_version(["latest", "v1.2", "v1.2.0-rc.1", "v1.2.0\nX=1"]))

    def test_without_tags_there_is_no_version(self):
        self.assertIsNone(agent.release_version([]))


class TagsTest(unittest.TestCase):
    def test_finds_the_tags_of_the_commit_on_every_page(self):
        github = agent.GitHub("https://api.example.test", "example/clanstats", "token")
        other = {"name": "v0.0.1", "commit": {"sha": "b" * 40}}
        pages = {
            "/tags?per_page=100&page=1": [other] * 100,
            "/tags?per_page=100&page=2": [other, {"name": "v1.2.0", "commit": {"sha": SHA}}],
        }
        github._request = lambda method, path: pages[path]

        self.assertEqual(github.tags(SHA), ["v1.2.0"])


class ImagesFileTest(unittest.TestCase):
    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.file = Path(directory.name) / "images.env"
        self.host = agent.Host(replace(config(), deploy_dir=directory.name))
        self.host._compose = lambda *args: subprocess.CompletedProcess(args, 0)

    def test_keeps_the_version_with_the_images(self):
        released = agent.Images(BACKEND, FRONTEND, "1.2.0")

        self.host.deploy(released)

        self.assertIn("CLANSTATS_VERSION=1.2.0\n", self.file.read_text())
        self.assertEqual(self.host.running_images(), released)

    def test_a_deployment_without_a_release_has_no_version(self):
        self.host.deploy(agent.Images(BACKEND, FRONTEND))

        self.assertEqual(self.host.running_images(), agent.Images(BACKEND, FRONTEND))

    def test_reads_a_file_written_before_versions_were_kept(self):
        self.file.write_text(f"CLANSTATS_BACKEND_IMAGE={BACKEND}\nCLANSTATS_FRONTEND_IMAGE={FRONTEND}\n")

        self.assertEqual(self.host.running_images(), agent.Images(BACKEND, FRONTEND))


class FakeGitHub:
    def __init__(self, deployments, on_main=True, staged=True, tags=()):
        self._tags = tags
        self._deployments = deployments
        self._on_main = on_main
        self._staged = staged
        self.statuses = []

    def deployments(self, environment):
        return self._deployments

    def on_main(self, sha):
        return self._on_main

    def staged(self, images):
        return self._staged

    def tags(self, sha):
        if isinstance(self._tags, Exception):
            raise self._tags
        return list(self._tags)

    def status(self, deployment_id, state, description, environment_url=None):
        self.statuses.append((deployment_id, state, description, environment_url))


class FakeHost:
    def __init__(self, current=None, fail_at=None):
        self.current = current
        self.fail_at = fail_at
        self.calls = []

    def running_images(self):
        return self.current

    def _step(self, name, *args):
        self.calls.append((name, *args))
        if self.fail_at == name:
            raise agent.StepFailed(name + " failed")

    def backup(self, label):
        self._step("backup", label)

    def deploy(self, images):
        self._step("deploy", images)
        self.current = images

    def smoke_test(self):
        self._step("smoke_test")


class RunTest(unittest.TestCase):
    NEW = agent.Images(BACKEND, FRONTEND)
    OLD = agent.Images(PREFIX + "backend@sha256:" + "3" * 64, PREFIX + "frontend@sha256:" + "4" * 64)

    def test_deploys_with_a_backup_first_and_reports_success(self):
        github, host = FakeGitHub([deployment(7)]), FakeHost(self.OLD)

        agent.run(config(), github, host)

        self.assertEqual(host.calls, [("backup", "aaaaaaa"), ("deploy", self.NEW), ("smoke_test",)])
        self.assertEqual(
            github.statuses,
            [
                (7, "in_progress", "Deploying aaaaaaa", None),
                (7, "success", "Deployed aaaaaaa", "https://staging.example.test"),
            ],
        )

    def test_deploys_a_released_commit_with_its_version(self):
        github, host = FakeGitHub([deployment(7)], tags=["v1.2.0"]), FakeHost(self.OLD)

        agent.run(config(), github, host)

        self.assertEqual(host.current, agent.Images(BACKEND, FRONTEND, "1.2.0"))

    def test_deploys_without_a_version_when_it_cannot_be_looked_up(self):
        github, host = FakeGitHub([deployment(7)], tags=OSError("GitHub is down")), FakeHost(self.OLD)

        agent.run(config(), github, host)

        self.assertEqual(host.current, self.NEW)
        self.assertEqual(github.statuses[-1][1], "success")

    def test_a_failed_step_restores_the_previous_images_and_reports_the_failure(self):
        github, host = FakeGitHub([deployment(7)]), FakeHost(self.OLD, fail_at="smoke_test")

        agent.run(config(), github, host)

        self.assertEqual(host.calls[-1], ("deploy", self.OLD))
        self.assertEqual(github.statuses[-1], (7, "failure", "smoke_test failed; previous version restored", None))

    def test_a_failed_first_deployment_has_nothing_to_restore(self):
        github, host = FakeGitHub([deployment(7)]), FakeHost(None, fail_at="deploy")

        agent.run(config(), github, host)

        self.assertEqual(host.calls, [("backup", "aaaaaaa"), ("deploy", self.NEW)])
        self.assertEqual(github.statuses[-1], (7, "failure", "deploy failed", None))

    def test_a_rejected_deployment_touches_nothing(self):
        github, host = FakeGitHub([deployment(7)], on_main=False), FakeHost(self.OLD)

        agent.run(config(), github, host)

        self.assertEqual(host.calls, [])
        self.assertEqual(github.statuses, [(7, "error", "Rejected: the commit is not on main", None)])

    def test_superseded_deployments_are_closed(self):
        github, host = FakeGitHub([deployment(8, "success"), deployment(7)]), FakeHost(self.OLD)

        agent.run(config(), github, host)

        self.assertEqual(host.calls, [])
        self.assertEqual(github.statuses, [(7, "error", "Superseded by a newer deployment", None)])

    def test_the_description_fits_the_limit_of_github(self):
        long = agent.StepFailed("x" * 300)

        self.assertLessEqual(len(agent.describe_failure(long, restored=True)), 140)


if __name__ == "__main__":
    unittest.main()
