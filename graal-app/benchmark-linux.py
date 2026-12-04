#!/usr/bin/env python3
"""Compare the same instrumented host on JDK, trained JDK AOT, and optimized Native Image."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import shutil
import sqlite3
import subprocess
import time

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("phase", choices=["prepare", "train", "measure"])
parser.add_argument("--repeats", type=int, default=7)
parser.add_argument("--warmups", type=int, default=2)
parser.add_argument("--idle-seconds", type=float, default=5)
args = parser.parse_args()
root = Path(__file__).resolve().parents[1]
out = root / "build/graal-app"
bench = out / "benchmark"
home = bench / "home"
seed = bench / "seed"
ready = bench / "ready.txt"
runtime = bench / "runtime"
cache = bench / "app.aot"
jdk = Path(os.environ.get("BENCH_JDK_HOME", "/usr/lib/jvm/java-25-openjdk-amd64"))
nik = Path(os.environ.get("GRAALVM_HOME", "/opt/bellsoft/liberica-vm-25.0.5.1-openjdk25"))
optimized = out / "optimized"
jars = sorted((out / "input").glob("*.jar"))
assert jars, "Stage the current module first"
classpath = ":".join(str(p) for p in jars)
main = "com.rocybyte.weisome.graal.MainKt"
bench.mkdir(parents=True, exist_ok=True)
home.mkdir(exist_ok=True)
common = ["-Xms16m", "-Xmx512m", f"-Duser.home={home}", f"-Dweisome.graal.readyFile={ready}"]
java = [str(runtime / "bin/java"), "--enable-native-access=ALL-UNNAMED", *common]

if args.phase == "prepare":
    assert not runtime.exists(), "Use the existing prepared baseline; do not silently replace it"
    with (bench / "prepare.log").open("w", encoding="utf-8") as log:
        subprocess.run([str(jdk / "bin/jlink"), "--add-modules", "java.base,java.desktop,java.logging,java.sql,java.management,jdk.unsupported", "--output", str(runtime), "--strip-debug", "--no-man-pages", "--no-header-files", "--compress=zip-6"], stdout=log, stderr=subprocess.STDOUT, check=True)
        subprocess.run([str(runtime / "bin/java"), "-Xshare:dump", "--enable-native-access=ALL-UNNAMED"], stdout=log, stderr=subprocess.STDOUT, check=True)
    seed.mkdir(exist_ok=True)
    original = out / "smoke-native-home/.weisome"
    with sqlite3.connect(f"file:{original / 'articles.db'}?mode=ro", uri=True) as source:
        count = source.execute("SELECT count(*) FROM articles").fetchone()[0]
        with sqlite3.connect(seed / "articles.db") as destination:
            source.backup(destination)
    shutil.copy2(original / "weisome_settings.preferences_pb", seed / "weisome_settings.preferences_pb")
    manifest = {"articles": count, "jars": {p.name: hashlib.sha256(p.read_bytes()).hexdigest() for p in jars}, "jdk_release": (jdk / "release").read_text()}
    (bench / "manifest.json").write_text(json.dumps(manifest, indent=2), encoding="utf-8")
    print(f"Prepared local jlink+CDS baseline and consistent database snapshot: {count} articles")
else:
    manifest = json.loads((bench / "manifest.json").read_text())
    assert manifest["jars"] == {p.name: hashlib.sha256(p.read_bytes()).hexdigest() for p in jars}, "Input changed; retrain baseline"
    expected = f"READY articles={manifest['articles']}"
    if args.phase == "train":
        shutil.rmtree(home / ".weisome", ignore_errors=True)
        shutil.copytree(seed, home / ".weisome")
        ready.unlink(missing_ok=True)
        with (bench / "train.log").open("w", encoding="utf-8") as log:
            process = subprocess.Popen([*java, f"-XX:AOTCacheOutput={cache}", "-Dweisome.startup.training=true", "-cp", classpath, main], stdout=log, stderr=subprocess.STDOUT)
            try:
                deadline = time.monotonic() + 60
                while process.poll() is None and time.monotonic() < deadline:
                    time.sleep(0.1)
                assert process.poll() == 0, "Training failed or timed out; inspect train.log"
                assert ready.read_text().strip() == expected
                assert cache.stat().st_size > 0
            finally:
                if process.poll() is None:
                    process.kill()
                    process.wait(timeout=5)
        print(f"Trained current JDK AOT cache: {cache.stat().st_size} bytes")
    else:
        assert args.repeats >= 3 and args.warmups >= 1 and args.idle_seconds >= 1
        assert cache.exists() and (optimized / "weisome-graal").exists()
        (optimized / "lib").mkdir(exist_ok=True)
        shutil.copy2(nik / "lib/libjawt.so", optimized / "lib/libjawt.so")
        native_env = os.environ.copy()
        native_env["LD_LIBRARY_PATH"] = f"{optimized}:{optimized / 'lib'}" + (":" + os.environ["LD_LIBRARY_PATH"] if os.environ.get("LD_LIBRARY_PATH") else "")
        modes = ["jdk", "jdk-aot", "native-o2"]
        results = []
        for round_index in range(args.warmups + args.repeats):
            for offset in range(3):
                mode = modes[(round_index + offset) % 3]
                warmup = round_index < args.warmups
                shutil.rmtree(home / ".weisome", ignore_errors=True)
                shutil.copytree(seed, home / ".weisome")
                ready.unlink(missing_ok=True)
                if mode == "native-o2":
                    command = [str(optimized / "weisome-graal"), *common, f"-Djava.home={optimized}"]
                    environment = native_env
                else:
                    options = [f"-XX:AOTCache={cache}", "-XX:AOTMode=on"] if mode == "jdk-aot" else []
                    if mode == "jdk-aot" and warmup and round_index == 0:
                        options.append("-Xlog:aot=info")
                    command = [*java, *options, "-cp", classpath, main]
                    environment = os.environ.copy()
                logpath = bench / f"{round_index:02d}-{mode}.log"
                with logpath.open("w", encoding="utf-8") as log:
                    start = time.perf_counter()
                    process = subprocess.Popen(command, env=environment, stdout=log, stderr=subprocess.STDOUT)
                    try:
                        while not ready.exists() or ready.stat().st_size == 0:
                            assert process.poll() is None, f"{mode} exited before readiness: {logpath}"
                            assert time.perf_counter() - start < 30, f"{mode} readiness timeout: {logpath}"
                            time.sleep(0.002)
                        elapsed_ms = (time.perf_counter() - start) * 1000
                        assert ready.read_text().strip() == expected
                        memory = []
                        for delay in [0, args.idle_seconds]:
                            if delay:
                                time.sleep(delay)
                            assert process.poll() is None
                            values = {}
                            for line in Path(f"/proc/{process.pid}/smaps_rollup").read_text().splitlines():
                                if line.startswith(("Rss:", "Pss:")):
                                    key, number, _ = line.split()
                                    values[key.rstrip(":")] = int(number)
                            assert values.keys() == {"Rss", "Pss"}
                            memory.append(values)
                        windows = [row.split()[0] for row in subprocess.check_output(["wmctrl", "-lp"], text=True).splitlines() if row.split()[2] == str(process.pid)]
                        assert windows, f"{mode} has no registered window"
                        # Measurement is complete; terminate only this isolated child process.
                        process.terminate()
                        process.wait(timeout=10)
                        assert process.returncode in (0, -15, 143), process.returncode
                        logtext = logpath.read_text(encoding="utf-8")
                        assert not any(message in logtext for message in ["Exception in thread", "Exception on Toolkit thread", "Error was captured", "NoClassDefFoundError", "NoSuchMethodError", "MissingResourceException"]), logpath
                        row = {"round": round_index, "mode": mode, "warmup": warmup, "ready_ms": elapsed_ms, "ready_memory_kib": memory[0], "idle_memory_kib": memory[1]}
                        results.append(row)
                        (bench / "samples.json").write_text(json.dumps(results, indent=2), encoding="utf-8")
                        print(f"{mode} warmup={warmup} ready={elapsed_ms:.1f}ms RSS={memory[1]['Rss']/1024:.1f}MiB PSS={memory[1]['Pss']/1024:.1f}MiB", flush=True)
                    finally:
                        if process.poll() is None:
                            process.terminate()
                            try:
                                process.wait(timeout=3)
                            except subprocess.TimeoutExpired:
                                process.kill()
                                process.wait(timeout=3)
