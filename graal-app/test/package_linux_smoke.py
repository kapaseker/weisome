#!/usr/bin/env python3
"""Verify both release archives after relocation with the source tree and installed JDKs hidden."""
import argparse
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
parser.add_argument('--kind', choices=['all', 'portable', 'deb'], default='all')
args = parser.parse_args()
root = Path(__file__).resolve().parents[2]
base = root / "build/graal-app"
version_text = (root / "jvm-app/module.yaml").read_text(encoding="utf-8").split("  publishing:", 1)[1]
version = re.search(r"^    version: ([0-9]+\.[0-9]+\.[0-9]+)\s*$", version_text, re.M).group(1)
archive = base / "out" / f"WeiSome-native-{version}-linux-x64.tar.xz"
deb = base / "out" / f"weisome-native_{version}_amd64.deb"
assert subprocess.check_output(["dpkg-deb", "-f", str(deb), "Package"], text=True).strip() == "weisome"
assert subprocess.check_output(["dpkg-deb", "-f", str(deb), "Version"], text=True).strip() == version
assert subprocess.check_output(["dpkg-deb", "-f", str(deb), "Architecture"], text=True).strip() == "amd64"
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
    for kind, prefix in [("portable", portable), ("deb", temporary / "unpacked-deb/opt/weisome")]:
        if args.kind != 'all' and kind != args.kind:
            continue
        app = prefix / "lib/weisome-native"
        assert (app / "libjvm.so").stat().st_size < 100_000
        assert not [p for p in prefix.rglob("*.jar") if p.is_file()]
        checksums = prefix / "share/doc/weisome/SHA256SUMS"
        for line in checksums.read_text(encoding="utf-8").splitlines():
            digest, relative = line.split("  ", 1)
            assert hashlib.sha256((prefix / relative).read_bytes()).hexdigest() == digest, relative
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
        for mode in ["training", "write", "read"]:
            properties = [f"-Duser.home={home}"]
            properties += ["-Dweisome.startup.training=true"] if mode == "training" else [f"-Dweisome.graal.smoke={mode}"]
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
