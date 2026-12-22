import io
import json
import subprocess
import tempfile
import unittest
from pathlib import Path
from unittest.mock import MagicMock, patch

import build_release_images as release


class RetryTest(unittest.TestCase):
    @staticmethod
    def process(status, output):
        process = MagicMock()
        process.__enter__.return_value = process
        process.stdout = io.StringIO(output)
        process.wait.return_value = status
        return process

    @patch.object(release.time, "sleep")
    @patch.object(release.subprocess, "Popen")
    def test_maven_rate_limit_retries_then_succeeds(self, popen, sleep):
        popen.side_effect = [self.process(1, "Received status code 429 from server: Too Many Requests\n"),
                             self.process(0, "BUILD SUCCESSFUL\n")]
        release.run_with_retry(["gradle", "bootJar"])
        self.assertEqual(popen.call_count, 2)
        sleep.assert_called_once_with(30)

    @patch.object(release.time, "sleep")
    @patch.object(release.subprocess, "Popen")
    def test_compilation_failure_is_not_retried(self, popen, sleep):
        popen.return_value = self.process(1, "Compilation failed: cannot find symbol\n")
        with self.assertRaises(subprocess.CalledProcessError):
            release.run_with_retry(["gradle", "bootJar"])
        self.assertEqual(popen.call_count, 1)
        sleep.assert_not_called()

    @patch.object(release.time, "sleep")
    @patch.object(release.subprocess, "Popen")
    def test_persistent_registry_error_fails_after_three_attempts(self, popen, sleep):
        popen.side_effect = [self.process(1, "TLS handshake timeout\n") for _ in range(3)]
        with self.assertRaises(subprocess.CalledProcessError):
            release.run_with_retry(["docker", "buildx", "build"])
        self.assertEqual(popen.call_count, 3)
        self.assertEqual([call.args[0] for call in sleep.call_args_list], [30, 90])


class ImageBuildTest(unittest.TestCase):
    def test_missing_boot_jar_fails_before_docker_build(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            with self.assertRaisesRegex(RuntimeError, "Expected one bootable JAR"):
                release.stage_jar(root, "backend", root / "builder")

    def test_frontend_uses_compose_args_and_service_cache(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            cache = root / "old"
            cache.mkdir()
            (cache / "index.json").write_text("{}")
            command = release.build_command("frontend", {
                "image": "ticket-war/frontend:local",
                "build": {"context": "frontend", "args": {"VITE_API_BASE_URL": "http://localhost:18080"}},
            }, root, cache, root / "next")
            self.assertIn("--load", command)
            self.assertIn(f"type=local,src={cache}", command)
            self.assertIn(f"type=local,dest={root / 'next'},mode=max,ignore-error=true", command)
            self.assertIn("VITE_API_BASE_URL=http://localhost:18080", command)
            self.assertNotIn("--build-context", command)

    def test_java_uses_same_dockerfile_with_prebuilt_jar(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            jars = root / "payment-service/build/libs"
            jars.mkdir(parents=True)
            (jars / "payment.jar").write_bytes(b"boot jar")
            (jars / "payment-plain.jar").write_bytes(b"plain jar")
            builder = root / "builder"
            release.stage_jar(root, "payment-service", builder)
            self.assertEqual((builder / "app/build/libs/app.jar").read_bytes(), b"boot jar")
            command = release.build_command("payment-service", {
                "image": "ticket-war/payment-service:local",
                "build": {"context": ".", "dockerfile": "payment-service/Dockerfile"},
            }, root, root / "old", root / "next", builder)
            self.assertIn(f"builder={builder}", command)
            self.assertIn(str(root / "payment-service/Dockerfile"), command)
            self.assertNotIn("--cache-from", command)

    @patch.object(release.subprocess, "check_output")
    @patch.object(release, "run_with_retry")
    def test_all_images_build_sequentially_and_keep_only_latest_cache(self, run, config):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            names = (*release.JVM_SERVICES, "frontend")
            config.return_value = json.dumps({"services": {name: {
                "image": f"ticket-war/{name}:local", "build": {"context": name},
            } for name in names}})
            cache_root = root / "cache"
            old = cache_root / "backend"
            old.mkdir(parents=True)
            (old / "index.json").write_text("{}")
            (old / "obsolete").touch()
            for service in release.JVM_SERVICES:
                libs = root / service / "build/libs"
                libs.mkdir(parents=True)
                (libs / "test.jar").touch()

            def export_cache(command, **kwargs):
                if "--cache-to" in command:
                    cache = Path(command[command.index("--cache-to") + 1].split(",")[1].removeprefix("dest="))
                    cache.mkdir()
                    (cache / "index.json").write_text("{}")

            run.side_effect = export_cache
            release.build_release_images(root, Path("compose.local.env"), cache_root)
            commands = [call.args[0] for call in run.call_args_list]
            self.assertEqual(len(commands), 14)
            for index, service in enumerate(release.JVM_SERVICES):
                gradle, docker = commands[index * 2:index * 2 + 2]
                self.assertEqual(gradle[1:4], ["-p", service, "bootJar"])
                self.assertIn("--max-workers=2", gradle)
                self.assertIn(f"ticket-war/{service}:local", docker)
            self.assertIn("ticket-war/frontend:local", commands[-2])
            self.assertEqual(commands[-1][-2:], ["pull", "--ignore-buildable"])
            self.assertFalse((old / "obsolete").exists())
            self.assertTrue(all((cache_root / name / "index.json").is_file() for name in names))


if __name__ == "__main__":
    unittest.main()
