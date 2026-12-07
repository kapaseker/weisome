#!/usr/bin/env python3
"""Verify both release archives after relocation with the source tree and installed JDKs hidden."""
import argparse
import zipfile
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import tarfile
import tempfile
import time

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--kind', choices=['all', 'portable', 'deb', 'repositories'], default='all')
args = parser.parse_args()
root = Path(__file__).resolve().parents[2]
base = root / "build/graal-app"
version_text = (root / "jvm-app/module.yaml").read_text(encoding="utf-8").split("  publishing:", 1)[1]
version = re.search(r"^    version: ([0-9]+\.[0-9]+\.[0-9]+)\s*$", version_text, re.M).group(1)
archive = base / "out" / f"weisome-{version}-linux-native-amd64.tar.xz"
deb = base / "out" / f"weisome-{version}-linux-native-amd64.deb"
assert subprocess.check_output(["dpkg-deb", "-f", str(deb), "Package"], text=True).strip() == "weisome"
assert subprocess.check_output(["dpkg-deb", "-f", str(deb), "Version"], text=True).strip() == version
assert subprocess.check_output(["dpkg-deb", "-f", str(deb), "Architecture"], text=True).strip() == "amd64"
# A separate native test executable exercises libraries without adding diagnostic modes to the app.
fixture = base / "test/fixture"
if args.kind in ['all', 'repositories']:
    nik = Path(os.environ.get("GRAALVM_HOME", "/opt/bellsoft/liberica-vm-25.0.5.1-openjdk25"))
    classes = base / "test/classes"
    classes.mkdir(parents=True, exist_ok=True)
    source = root / "graal-app/test/NativeRepositorySmoke.java"
    jars = sorted((base / "input").glob("*.jar"))
    assert not (base / "input/graal-app-jvm.jar").exists()
    for jar in jars:
        with zipfile.ZipFile(jar) as archive_input:
            assert not any(n.startswith("com/rocybyte/weisome/graal/") for n in archive_input.namelist())
    subprocess.run([str(nik / "bin/javac"), "-encoding", "UTF-8", "-cp", ":".join(map(str, jars)), "-d", str(classes), str(source)], check=True)
    fingerprint = hashlib.sha256(source.read_bytes() + (base / "optimized/build-manifest.json").read_bytes()).hexdigest()
    fixture_app = fixture / "lib/weisome-native"
    fixture_app.mkdir(parents=True, exist_ok=True)
    stamp = base / "test/fixture-input.sha256"
    if not stamp.exists() or stamp.read_text() != fingerprint or not (fixture_app / "weisome-graal").exists():
        with (base / "test/native-image.log").open("w", encoding="utf-8") as log:
            subprocess.run([str(nik / "bin/native-image"), "--no-fallback", "--enable-native-access=ALL-UNNAMED", "-Ob", "--parallelism=4", "-J-Xmx8g", f"-H:ConfigurationFileDirectories={root}/graal-app/native-image,{root}/graal-app/native-image/collected", "-cp", ":".join(map(str, [classes, *jars])), "com.rocybyte.weisome.nativecheck.NativeRepositorySmoke", str(fixture_app / "weisome-graal")], stdout=log, stderr=subprocess.STDOUT, check=True)
        stamp.write_text(fingerprint, encoding="utf-8")
    (fixture / "bin").mkdir(exist_ok=True)
    shutil.copy2(root / "graal-app/launcher-linux.sh", fixture / "bin/WeiSome")
    (fixture / "bin/WeiSome").chmod(0o755)
    (fixture_app / "lib").mkdir(exist_ok=True)
    shutil.copy2(nik / "lib/libjawt.so", fixture_app / "lib/libjawt.so")
logs = base / "package-verification"
logs.mkdir(exist_ok=True)
results = []
with tempfile.TemporaryDirectory(prefix="weisome-native-release-") as directory:
    temporary = Path(directory)
    with tarfile.open(archive, "r:xz") as contents:
        contents.extractall(temporary / "unpacked-tar", filter="data")
    portable = temporary / "relocated 中文 space"
    shutil.move(str(temporary / "unpacked-tar/WeiSome-native"), portable)
    subprocess.run(["dpkg-deb", "-x", str(deb), str(temporary / "unpacked-deb")], check=True)
    cases = [("portable", portable), ("deb", temporary / "unpacked-deb/opt/weisome")]
    if args.kind in ['all', 'repositories']:
        test_prefix = temporary / "test-only repository fixture"
        shutil.copytree(fixture, test_prefix)
        cases.append(("repositories", test_prefix))
    for kind, prefix in cases:
        if args.kind != 'all' and kind != args.kind:
            continue
        app = prefix / "lib/weisome-native"
        assert (app / "libjvm.so").stat().st_size < 100_000
        assert not [p for p in prefix.rglob("*.jar") if p.is_file()]
        if kind != "repositories":
            checksums = prefix / "share/doc/weisome/SHA256SUMS"
            for line in checksums.read_text(encoding="utf-8").splitlines():
                digest, relative = line.split("  ", 1)
                assert hashlib.sha256((prefix / relative).read_bytes()).hexdigest() == digest, relative
            build = json.loads((prefix / "share/doc/weisome/build-manifest.json").read_text())["build"]
            assert build["entry_point"] == "com.rocybyte.weisome.MainKt"
        home = temporary / f"{kind}-home"
        home.mkdir()
        (home / ".graal-smoke").touch()
        cache = temporary / f"{kind}-cache"
        cache.mkdir()
        sandbox = ["bwrap", "--unshare-net", "--die-with-parent", "--ro-bind", "/", "/", "--bind", "/tmp", "/tmp", "--dev-bind", "/dev", "/dev", "--proc", "/proc", "--chdir", str(temporary)]
        hidden = [root, Path("/usr/lib/jvm"), Path("/opt/bellsoft"), Path("/opt/weisome"), Path.home() / ".cache/JetBrains/Kotlin", Path.home() / ".skiko"]
        for path in hidden:
            if path.exists():
                sandbox += ["--tmpfs", str(path)]
        for variable in ["JAVA_HOME", "GRAALVM_HOME", "CLASSPATH", "LD_LIBRARY_PATH", "JAVA_TOOL_OPTIONS", "JDK_JAVA_OPTIONS"]:
            sandbox += ["--unsetenv", variable]
        sandbox += ["--setenv", "XDG_CACHE_HOME", str(cache)]
        launcher = prefix / "bin/WeiSome"
        if kind == "deb":
            sandbox += ["--ro-bind", str(prefix), "/opt/weisome"]
            launcher = Path("/opt/weisome/bin/WeiSome")
        for mode in (["write", "read"] if kind == "repositories" else ["training"]):
            properties = [f"-Duser.home={home}"]
            properties += ["-Dweisome.startup.training=true"] if mode == "training" else [mode]
            logpath = logs / f"{kind}-{mode}.log"
            with logpath.open("w", encoding="utf-8") as log:
                process = subprocess.Popen([*sandbox, str(launcher), *properties], stdout=log, stderr=subprocess.STDOUT)
                try:
                    deadline = time.monotonic() + 45
                    while process.poll() is None and time.monotonic() < deadline:
                        time.sleep(0.1)
                    assert process.poll() == 0, f"{kind}/{mode} exit={process.poll()} (None means timeout): {logpath}"
                finally:
                    if process.poll() is None:
                        process.terminate()
                        try:
                            process.wait(timeout=3)
                        except subprocess.TimeoutExpired:
                            process.kill()
                            process.wait(timeout=3)
            text = logpath.read_text(encoding="utf-8")
            assert not any(error in text for error in ["Exception in thread", "Exception on Toolkit thread", "Error was captured", "NoSuchMethodError", "NoClassDefFoundError", "MissingResourceException"]), text
            if mode != "training":
                assert f"PERSISTENCE_OK mode={mode}" in text, text
            if mode == "write":
                assert "PREVIEW_AND_LOCAL_HTML_CLIPBOARD_OK" in text, text
            results.append({"artifact": kind, "mode": mode, "exit_code": 0, "jdk_source_cache_hidden": True})
            (logs / "results.json").write_text(json.dumps(results, indent=2), encoding="utf-8")
            print(f"PASS {kind}/{mode}: relocated, JDK/source/cache hidden", flush=True)
print(f"Selected release archives passed all {len(results)} isolated checks; no package was installed.")
