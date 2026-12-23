"""Unit tests of the deployment agent for Coolify: python3 -m unittest discover -s deploy/agent"""

import tempfile
import unittest

import clanstats_deploy as agent
import clanstats_deploy_coolify as coolify_agent

NEW = agent.Images("backend@sha256:new", "frontend@sha256:new")
SCHEDULE = {"uuid": "schedule", "enabled": True}


class FakeCoolify:
    """Answers like Coolify; a started backup or deployment runs through the given statuses."""

    def __init__(self, schedules=(SCHEDULE,), backup=("success",), deployment=("finished",)):
        self._schedules = list(schedules)
        self._backup = list(backup)
        self._deployment = list(deployment)
        self._backup_started = False
        self.changes = []

    def request(self, method, path, body=None):
        if method != "GET":
            self.changes.append((method, path, body))
        if method == "GET" and path == "/databases/db/backups":
            return self._schedules
        if method == "GET" and path == "/databases/db/backups/schedule/executions":
            old = [{"uuid": "old", "status": "failed"}]
            return {"executions": old + ([{"uuid": "new", "status": self._next(self._backup)}] if self._backup_started else [])}
        if method == "PATCH" and path == "/databases/db/backups/schedule":
            self._backup_started = True
            return {}
        if method == "PATCH" and path == "/applications/app/envs/bulk":
            return []
        if method == "POST" and path == "/deploy?uuid=app":
            return {"deployments": [{"deployment_uuid": "run"}]}
        if method == "GET" and path == "/deployments/run":
            return {"status": self._next(self._deployment)}
        raise AssertionError(f"unexpected request: {method} {path}")

    @staticmethod
    def _next(statuses):
        return statuses.pop(0) if len(statuses) > 1 else statuses[0]


class CoolifyHostTest(unittest.TestCase):
    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.state_dir = directory.name

    def host(self, coolify):
        return coolify_agent.CoolifyHost(coolify, "app", "db", self.state_dir, lambda: None, sleep=lambda seconds: None)

    def test_before_the_first_deployment_no_images_are_known(self):
        self.assertIsNone(self.host(FakeCoolify()).running_images())

    def test_sets_the_images_before_it_starts_the_deployment(self):
        coolify = FakeCoolify(deployment=("queued", "in_progress", "finished"))

        self.host(coolify).deploy(NEW)

        self.assertEqual(coolify.changes, [
            ("PATCH", "/applications/app/envs/bulk", {"data": [
                {"key": "CLANSTATS_BACKEND_IMAGE", "value": NEW.backend},
                {"key": "CLANSTATS_FRONTEND_IMAGE", "value": NEW.frontend},
            ]}),
            ("POST", "/deploy?uuid=app", None),
        ])

    def test_remembers_the_deployed_images_across_restarts(self):
        self.host(FakeCoolify()).deploy(NEW)

        self.assertEqual(self.host(FakeCoolify()).running_images(), NEW)

    def test_a_deployment_that_does_not_finish_fails_and_is_not_remembered(self):
        for status in ("failed", "cancelled-by-user", "skipped", "in_progress"):
            with self.subTest(status):
                host = self.host(FakeCoolify(deployment=(status,)))

                with self.assertRaises(agent.StepFailed):
                    host.deploy(NEW)
                self.assertIsNone(host.running_images())

    def test_waits_for_a_new_backup(self):
        coolify = FakeCoolify(backup=("running", "success"))

        self.host(coolify).backup("aaaaaaa")

        self.assertEqual(coolify.changes, [("PATCH", "/databases/db/backups/schedule", {"backup_now": True})])

    def test_a_failed_backup_fails_the_step(self):
        with self.assertRaisesRegex(agent.StepFailed, "backup failed"):
            self.host(FakeCoolify(backup=("running", "failed"))).backup("aaaaaaa")

    def test_a_backup_that_never_ends_fails_the_step(self):
        with self.assertRaisesRegex(agent.StepFailed, "did not finish"):
            self.host(FakeCoolify(backup=("running",))).backup("aaaaaaa")

    def test_without_an_active_backup_schedule_the_step_fails(self):
        for schedules in ([], [{**SCHEDULE, "enabled": False}]):
            with self.subTest(schedules):
                with self.assertRaisesRegex(agent.StepFailed, "no active backup schedule"):
                    self.host(FakeCoolify(schedules)).backup("aaaaaaa")


if __name__ == "__main__":
    unittest.main()
