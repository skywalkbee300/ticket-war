"""Build the release smoke images with one shared Gradle cache and bounded retries."""

import argparse
import json
import re
import shutil
import subprocess
import tempfile
import time
from pathlib import Path


JVM_SERVICES = (
    "backend", "notification-service", "reporting-service", "payment-service",
    "reservation-service", "ticket-service",
)
COMPOSE_FILES = (
    "docker-compose.yml", "docker-compose.local.yml", "docker-compose.msa-isolated.yml",
    "docker-compose.gateway-public.yml", "docker-compose.gateway-cutover.yml",
)
TRANSIENT_FAILURE = re.compile(
    r"(?:received status code|http(?: status)?|status code|unexpected status(?: from[^\n]*?)?)"
    r"[: ]+(?:429|500|502|503|504)\b"
    r"|too many requests|toomanyrequests|tls handshake timeout|connection reset by peer"
    r"|read timed out|connection timed out|temporary failure in name resolution"
    r"|\b(?:EAI_AGAIN|ECONNRESET|ETIMEDOUT|E429|E500|E502|E503|E504)\b",
    re.IGNORECASE,
)


def run_with_retry(command, *, cwd=None, delays=(30, 90)):
    for attempt in range(len(delays) + 1):
        with subprocess.Popen(
            command, cwd=cwd, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
            text=True, encoding="utf-8", errors="replace",
        ) as process:
            transient = False
            for line in process.stdout:
                print(line, end="", flush=True)
                transient |= bool(TRANSIENT_FAILURE.search(line))
            status = process.wait()

        if status == 0:
            return
        if not transient or attempt == len(delays):
            raise subprocess.CalledProcessError(status, command)
        print(f"External download failure; retry {attempt + 1}/{len(delays)} "
              f"in {delays[attempt]} seconds.", flush=True)
        time.sleep(delays[attempt])


def compose_command(env_file):
    args = ["docker", "compose", "--env-file", str(env_file)]
    for file in COMPOSE_FILES:
        args.extend(["-f", file])
    return args


def stage_jar(root, service, builder_context):
    jars = [jar for jar in (root / service / "build/libs").glob("*.jar")
            if not jar.name.endswith("-plain.jar")]
    if len(jars) != 1:
        raise RuntimeError(f"Expected one bootable JAR for {service}, found {len(jars)}")
    destination = builder_context / "app/build/libs"
    destination.mkdir(parents=True)
    shutil.copy2(jars[0], destination / "app.jar")


def build_command(service, definition, root, old_cache, new_cache, builder_context=None):
    build = definition["build"]
    context = root / build["context"]
    dockerfile = context / build.get("dockerfile", "Dockerfile")
    command = ["docker", "buildx", "build", "--load", "--progress=plain",
               "--tag", definition["image"], "--file", str(dockerfile)]
    if (old_cache / "index.json").is_file():
        command.extend(["--cache-from", f"type=local,src={old_cache}"])
    command.extend(["--cache-to", f"type=local,dest={new_cache},mode=max,ignore-error=true"])
    if service in JVM_SERVICES:
        if builder_context is None:
            raise ValueError(f"Missing prebuilt JAR context for {service}")
        # Override only the builder stage; keep the production Dockerfile's runtime stage.
        command.extend(["--build-context", f"builder={builder_context}"])
    for name, value in (build.get("args") or {}).items():
        if value is not None:
            command.extend(["--build-arg", f"{name}={value}"])
    command.append(str(context))
    return command


def build_release_images(root, env_file, cache_root):
    root = root.resolve()
    cache_root = cache_root.resolve()
    cache_root.mkdir(parents=True, exist_ok=True)
    compose = compose_command(env_file)
    config = json.loads(subprocess.check_output(
        compose + ["config", "--format", "json"], cwd=root, text=True, encoding="utf-8",
    ))
    services = config["services"]
    expected = set(JVM_SERVICES) | {"frontend"}
    actual = {name for name, definition in services.items() if "build" in definition}
    if actual != expected:
        raise RuntimeError(f"Unexpected release image set: {sorted(actual)}")

    # A shared host Gradle home is reused across all six projects. No concurrent downloads.
    for service in (*JVM_SERVICES, "frontend"):
        print(f"Building release image: {service}", flush=True)
        with tempfile.TemporaryDirectory(prefix="release-image-", dir=cache_root.parent) as tmp:
            staging = Path(tmp)
            builder_context = None
            if service in JVM_SERVICES:
                run_with_retry([str(root / "backend/gradlew"), "-p", service, "bootJar",
                                "--no-daemon", "--max-workers=2", "--build-cache"], cwd=root)
                builder_context = staging / "builder"
                stage_jar(root, service, builder_context)

            old_cache = cache_root / service
            new_cache = staging / "cache"
            run_with_retry(build_command(service, services[service], root, old_cache,
                                         new_cache, builder_context), cwd=root)
            # Keep only the latest exported cache to avoid accumulating obsolete blobs.
            if (new_cache / "index.json").is_file():
                if old_cache.exists():
                    if old_cache.resolve().parent != cache_root:
                        raise RuntimeError("Refusing to replace cache outside the cache directory")
                    shutil.rmtree(old_cache)
                new_cache.rename(old_cache)

    run_with_retry(compose + ["pull", "--ignore-buildable"], cwd=root)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--env-file", type=Path, required=True)
    parser.add_argument("--cache-dir", type=Path, required=True)
    args = parser.parse_args()
    build_release_images(Path.cwd(), args.env_file, args.cache_dir)


if __name__ == "__main__":
    main()
