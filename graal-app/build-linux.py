#!/usr/bin/env python3
"""Build the existing JVM app as a Linux Native Image, then create release archives."""
import hashlib
import json
import os
from pathlib import Path
import platform
import re
import shutil
import subprocess

root = Path(__file__).resolve().parents[1]
os.chdir(root)
assert platform.system() == "Linux" and platform.machine() == "x86_64", "Linux x64 only"
for tool in ["bwrap", "dpkg-deb", "dpkg-shlibdeps", "ldd", "tar"]:
    assert shutil.which(tool), f"Install {tool} before building; nothing will be installed automatically"
nik = Path(os.environ.get("GRAALVM_HOME", "/opt/bellsoft/liberica-vm-25.0.5.1-openjdk25")).expanduser().resolve()
cache = Path(os.environ.get("KOTLIN_SHARED_CACHE", str(Path.home() / ".cache/JetBrains/Kotlin"))).expanduser().resolve()
cli_jdk = Path(os.environ.get("KOTLIN_CLI_JAVA_HOME", os.environ.get("JAVA_HOME", "/usr/lib/jvm/java-25-openjdk-amd64"))).expanduser().resolve()
version = re.search(r"^kotlin_cli_version=(.+)$", (root / "kotlin").read_text(encoding="utf-8"), re.M).group(1)
assert (nik / "bin/native-image").is_file(), "Set GRAALVM_HOME to an installed NIK"
assert (cli_jdk / "bin/java").is_file(), "An installed JDK is required"
assert (cache / f"cli/kotlin-cli-{version}").is_dir(), "The pinned Kotlin CLI must already be cached"
base = root / "build/graal-app"
base.mkdir(parents=True, exist_ok=True)
# Keep the local no-download contract while allowing only known build/cache writes.
cli = ["bwrap", "--unshare-net", "--ro-bind", "/", "/", "--bind", str(root), str(root), "--bind", str(cache), str(cache), "--bind", "/tmp", "/tmp", "--dev", "/dev", "--proc", "/proc"]
skiko = Path.home() / ".skiko"
if skiko.is_dir():
    cli += ["--bind", str(skiko), str(skiko)]
cli += ["--setenv", "KOTLIN_CLI_JAVA_HOME", str(cli_jdk), "--setenv", "KOTLIN_CLI_BOOTSTRAP_CACHE_DIR", str(cache / "cli"), str(root / "kotlin"), "--shared-cache-dir", str(cache)]
modules = ["contracts", "data", "highlights", "shared-ui", "jvm-app"]
subprocess.run([*cli, "check", "-m", "jvm-app"], check=True)
subprocess.run([*cli, "build", *[argument for module in modules for argument in ["-m", module]]], check=True)
with (base / "deps.txt").open("w", encoding="utf-8") as output:
    subprocess.run([*cli, "show", "dependencies", "-m", "jvm-app"], stdout=output, check=True)

# Preserve the dependency-graph collection rules used by package-linux.sh.
staging = base / "input"
if staging.exists():
    shutil.rmtree(staging)
staging.mkdir()
for module in modules:
    jar = root / f"build/tasks/_{module}_jarJvm/{module}-jvm.jar"
    assert jar.is_file(), f"Missing current module JAR: {jar}"
    shutil.copy2(jar, staging / jar.name)
pattern = re.compile(r"(?P<g>[a-z][a-z0-9\-]*(?:\.[a-z0-9\-]+)+):(?P<a>[A-Za-z0-9.\-]+):(?P<v>\d[\w.\-]*)(?:\s*->\s*(?P<rv>\d[\w.\-]*))?")
resolved = {}
for line in (base / "deps.txt").read_text(encoding="utf-8").splitlines():
    body = re.sub(r"^[│├╰─\s]+", "", line)
    if any(body.startswith(module + ":") for module in modules):
        continue
    for match in pattern.finditer(body):
        group, artifact, release = match["g"], match["a"], match["rv"] or match["v"]
        if artifact.endswith("-bom"):
            continue
        key = (group, artifact)
        assert key not in resolved or resolved[key] == release, f"Conflicting resolution: {key}"
        resolved[key] = release
names = set()
for (group, artifact), release in resolved.items():
    directory = cache / ".m2.cache" / group.replace(".", "/") / artifact / release
    source = directory / f"{artifact}-{release}.jar"
    if not source.is_file():
        candidates = [p for p in directory.glob(f"~{artifact}-{release}.jar*") if p.stat().st_size > 0]
        if candidates:
            source = candidates[0]
        elif directory.exists() and not any(".jar" in p.name and not p.name.endswith("-sources.jar") and p.stat().st_size > 0 for p in directory.iterdir()):
            continue  # KMP parent/redirect metadata is not a runtime JAR.
        else:
            raise FileNotFoundError(f"Dependency is not cached: {group}:{artifact}:{release}")
    name = f"{artifact}-{release}.jar"
    if name in names:
        name = re.sub(r"[^\w.\-]", "_", group) + "_" + name
    names.add(name)
    shutil.copy2(source, staging / name)

jars = sorted(staging.glob("*.jar"))
metadata = [root / "graal-app/native-image", root / "graal-app/native-image/collected"]
if os.environ.get("GRAAL_EXTRA_METADATA"):
    extra = Path(os.environ["GRAAL_EXTRA_METADATA"]).resolve()
    assert (extra / "reachability-metadata.json").is_file()
    metadata.append(extra)
image = base / "optimized"
image.mkdir(exist_ok=True)
entry = "com.rocybyte.weisome.MainKt"
with (image / "native-image.log").open("w", encoding="utf-8") as log:
    subprocess.run([str(nik / "bin/native-image"), "--no-fallback", "--enable-native-access=ALL-UNNAMED", "-O2", "-march=compatibility", "--parallelism=4", "-J-Xmx8g", "-H:ConfigurationFileDirectories=" + ",".join(map(str, metadata)), "-cp", ":".join(map(str, jars)), entry, str(image / "weisome-graal")], stdout=log, stderr=subprocess.STDOUT, check=True)
inputs = list(jars)
for directory in metadata:
    inputs.extend(sorted(directory.rglob("*.json")))
manifest = {
    "entry_point": entry,
    "inputs": {str(p.relative_to(root) if p.is_relative_to(root) else p): hashlib.sha256(p.read_bytes()).hexdigest() for p in inputs},
    "native_image": subprocess.check_output([str(nik / "bin/native-image"), "--version"], text=True),
    "binary_sha256": hashlib.sha256((image / "weisome-graal").read_bytes()).hexdigest(),
}
(image / "build-manifest.json").write_text(json.dumps(manifest, indent=2)+"\n", encoding="utf-8")
subprocess.run(["python3", str(root / "graal-app/package-linux.py")], check=True)
