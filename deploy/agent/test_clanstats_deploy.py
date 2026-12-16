"""Unit tests of the deployment agent: python3 -m unittest discover -s deploy/agent"""

import unittest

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


class FakeGitHub:
    def __init__(self, deployments, on_main=True, staged=True):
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
