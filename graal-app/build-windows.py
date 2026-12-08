#!/usr/bin/env python3
"""Build the existing app with installed Windows tools and package its native MSI and ZIP."""
import hashlib
import json
import os
from pathlib import Path
import platform
import re
import shutil
import subprocess
import sys

root = Path(__file__).resolve().parents[1]
os.chdir(root)
assert platform.system() == "Windows" and platform.machine().lower() in ("amd64", "x86_64"), "Windows x64 only"
program_files = Path(os.environ.get("PROGRAMFILES", "C:/Program Files"))
program_files_x86 = Path(os.environ.get("PROGRAMFILES(X86)", "C:/Program Files (x86)"))
nik = Path(os.environ.get("GRAALVM_HOME", str(program_files / "BellSoft/LibericaNIK-25-OpenJDK-25"))).resolve()
cache = Path(os.environ.get("KOTLIN_SHARED_CACHE", str(Path.home() / "AppData/Local/JetBrains/Kotlin"))).resolve()
cli_jdk = Path(os.environ.get("KOTLIN_CLI_JAVA_HOME", os.environ.get("JAVA_HOME", str(nik)))).resolve()
version = re.search(r"^set kotlin_cli_version=(.+)$", (root / "kotlin.bat").read_text(encoding="utf-8"), re.M).group(1)
assert (nik / "bin/native-image.cmd").is_file(), "Install Liberica NIK 25 or set GRAALVM_HOME; nothing is installed automatically"
assert (cli_jdk / "bin/java.exe").is_file(), "Set KOTLIN_CLI_JAVA_HOME to an existing JDK 25"
assert re.search(r'^JAVA_VERSION="25(?:\.|\")', (cli_jdk / "release").read_text(encoding="utf-8"), re.M), "An existing JDK 25 is required; no JDK will be provisioned automatically"
assert (cache / f"cli/kotlin-cli-{version}/.flag").is_file(), "The pinned Kotlin CLI must already be cached"
expected_cli = re.search(r"^set kotlin_cli_sha256=(.+)$", (root / "kotlin.bat").read_text(encoding="utf-8"), re.M).group(1)
assert (cache / f"cli/kotlin-cli-{version}/.flag").read_text(encoding="utf-8").strip() == expected_cli, "Cached CLI checksum differs; ask the user to prepare it first"
vswhere = program_files_x86 / "Microsoft Visual Studio/Installer/vswhere.exe"
assert vswhere.is_file(), "Install Visual Studio 2022 C++ build tools first"
vs = Path(subprocess.check_output([str(vswhere), "-utf8", "-latest", "-products", "*", "-version", "[17.0,18.0)", "-requires", "Microsoft.VisualStudio.Component.VC.Tools.x86.x64", "-property", "installationPath"], text=True, encoding="utf-8").strip())
vcvars = vs / "VC/Auxiliary/Build/vcvars64.bat"
assert vcvars.is_file(), "A complete Visual Studio 2022 x64 toolchain is required"
sdks = sorted((program_files_x86 / "Windows Kits/10/bin").glob("*/x64"), key=lambda p: tuple(int(x) for x in p.parent.name.split(".")))
sdk = next((p for p in reversed(sdks) if (p / "rc.exe").is_file() and (p / "mt.exe").is_file()), None)
assert sdk, "Install Windows SDK with rc.exe and mt.exe first"
wix = Path(os.environ.get("WIX_HOME", str(program_files_x86 / "WiX Toolset v3.14"))) / "bin"
assert all((wix / name).is_file() for name in ("candle.exe", "light.exe", "WixUIExtension.dll")), "Install WiX 3.14 or set WIX_HOME first"
crt_versions = sorted([p for p in (vs / "VC/Redist/MSVC").iterdir() if p.is_dir() and p.name[0].isdigit()], key=lambda p: tuple(int(x) for x in p.name.split(".")))
crt = crt_versions[-1] / "x64/Microsoft.VC143.CRT"
assert all((crt / name).is_file() for name in ("msvcp140.dll", "vcruntime140.dll", "vcruntime140_1.dll")), "Existing x64 VC redistributable files are required"
base = root / "build/graal-app-windows"
base.mkdir(parents=True, exist_ok=True)
# Fail closed for ordinary HTTP downloads; all build inputs must already be cached.
os.environ.update({"KOTLIN_CLI_JAVA_HOME": str(cli_jdk), "JAVA_HOME": str(cli_jdk), "KOTLIN_CLI_BOOTSTRAP_CACHE_DIR": str(cache / "cli")})
os.environ["KOTLIN_CLI_JAVA_OPTIONS"] = os.environ.get("KOTLIN_CLI_JAVA_OPTIONS", "") + " -Dhttp.proxyHost=127.0.0.1 -Dhttp.proxyPort=9 -Dhttps.proxyHost=127.0.0.1 -Dhttps.proxyPort=9 -Dhttp.nonProxyHosts=localhost|127.*"
cli = [str(root / "kotlin.bat"), "--shared-cache-dir", str(cache)]
modules = ["contracts", "data", "highlights", "shared-ui", "jvm-app"]
subprocess.run([sys.executable, str(root / "graal-app/test/windows_mouse_wheel_metadata_test.py")], check=True)
subprocess.run([*cli, "check"], check=True)
subprocess.run([*cli, "build", *[argument for module in modules for argument in ["-m", module]]], check=True)
with (base / "deps.txt").open("w", encoding="utf-8") as output:
    subprocess.run([*cli, "show", "dependencies", "-m", "jvm-app"], stdout=output, check=True)

# Preserve the dependency-graph collection rules used by package-linux.sh.
staging = base / "input"
if staging.exists():
    assert staging.resolve().is_relative_to(root.resolve()) and staging.resolve().is_relative_to(base.resolve()) and staging.name == "input"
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
metadata = [root / "graal-app/native-image/windows"]
if os.environ.get("GRAAL_EXTRA_METADATA"):
    extra = Path(os.environ["GRAAL_EXTRA_METADATA"]).resolve()
    assert (extra / "reachability-metadata.json").is_file()
    metadata.append(extra)
image = base / "optimized"
image.mkdir(exist_ok=True)
entry = "com.rocybyte.weisome.MainKt"
arguments = ["--no-fallback", "--enable-native-access=ALL-UNNAMED", "-Djava.awt.headless=false", "-O2", "-march=compatibility", "--parallelism=4", "-J-Xmx8g", "-H:ConfigurationFileDirectories=" + ",".join(p.as_posix() for p in metadata), "-cp", ";".join(p.as_posix() for p in jars), entry, (image / "WeiSome-native").as_posix()]
argfile = base / "native-image.args"
argfile.write_text("\n".join('"' + value + '"' for value in arguments) + "\n", encoding="utf-8")
with (image / "native-image.log").open("w", encoding="utf-8") as log:
    subprocess.run([str(nik / "bin/native-image.cmd"), "@" + str(argfile)], stdout=log, stderr=subprocess.STDOUT, check=True)
inputs = list(jars)
for directory in metadata:
    inputs.extend(sorted(directory.rglob("*.json")))
manifest = {
    "entry_point": entry,
    "tools": {"nik": str(nik), "vcvars": str(vcvars), "sdk": str(sdk), "wix": str(wix), "crt": str(crt)},
    "inputs": {str(p.relative_to(root) if p.is_relative_to(root) else p): hashlib.sha256(p.read_bytes()).hexdigest() for p in inputs},
    "native_image": subprocess.check_output([str(nik / "bin/native-image.cmd"), "--version"], text=True),
    "binary_sha256": hashlib.sha256((image / "WeiSome-native.exe").read_bytes()).hexdigest(),
}
(image / "build-manifest.json").write_text(json.dumps(manifest, indent=2)+"\n", encoding="utf-8")
subprocess.run([sys.executable, str(root / "graal-app/package-windows.py")], check=True)
