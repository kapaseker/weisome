#!/usr/bin/env bash
# Research harness only: consumes existing staged JARs, never downloads or builds Kotlin modules.
set -euo pipefail
cd "$(dirname "$0")/.."
nik="${GRAALVM_HOME:-/opt/bellsoft/liberica-vm-25.0.5.1-openjdk25}"
out="$PWD/build/graal-probe"
mode="${1:-}"
case "$mode" in
    collect|build|run) ;;
    *) echo 'Usage: bash graal-app/probe-linux.sh collect|build|run' >&2; exit 2 ;;
esac
[[ -x "$nik/bin/native-image" && -x "$nik/bin/java" ]] || {
    echo 'Set GRAALVM_HOME to an existing NIK installation. Nothing will be downloaded.' >&2; exit 1;
}
shopt -s nullglob
jars=("$PWD"/build/package/input/*.jar)
((${#jars[@]})) || { echo 'No staged JARs; see graal-app/README.md.' >&2; exit 1; }
classpath=$(IFS=:; echo "${jars[*]}")
mkdir -p "$out/home" "$out/metadata"
if [[ "$mode" == collect ]]; then
    [[ -n "${DISPLAY:-}" ]] || { echo 'A real X11 display is required.' >&2; exit 1; }
    "$nik/bin/java" --enable-native-access=ALL-UNNAMED \
        "-agentlib:native-image-agent=config-output-dir=$out/metadata" \
        "-Duser.home=$out/home" -Dweisome.startup.training=true \
        -cp "$classpath" com.rocybyte.weisome.MainKt >"$out/agent.log" 2>&1 &
    app_pid=$!
    trap 'kill "$app_pid" 2>/dev/null || true' EXIT
    # Existing startup-training mode exits automatically; bound the wait if it fails.
    for ((i=0; i<30; i++)); do
        kill -0 "$app_pid" 2>/dev/null || break
        sleep 1
    done
    if kill -0 "$app_pid" 2>/dev/null; then
        kill "$app_pid" 2>/dev/null || true
        sleep 2
        kill -KILL "$app_pid" 2>/dev/null || true
        echo "Training did not exit in 30 seconds; inspect $out/agent.log" >&2
        exit 1
    fi
    wait "$app_pid"
    trap - EXIT
elif [[ "$mode" == build ]]; then
    [[ -s "$out/metadata/reachability-metadata.json" ]] || {
        echo 'Collect metadata first.' >&2; exit 1;
    }
    "$nik/bin/native-image" --no-fallback -Ob --parallelism=4 -J-Xmx8g \
        "-H:ConfigurationFileDirectories=$out/metadata" \
        -cp "$classpath" com.rocybyte.weisome.MainKt "$out/weisome-probe" \
        >"$out/native-image.log" 2>&1
else
    [[ -x "$out/weisome-probe" && -f "$nik/lib/libjawt.so" ]] || {
        echo 'Build the image first; the installed NIK must include libjawt.so.' >&2; exit 1;
    }
    mkdir -p "$out/lib"
    cp "$nik/lib/libjawt.so" "$out/lib/"
    # Keep native-image-generated libjvm/libjava shims; never overwrite them with JDK copies.
    LD_LIBRARY_PATH="$out:$out/lib${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}" \
        "$out/weisome-probe" "-Djava.home=$out" "-Duser.home=$out/home" \
        -Dweisome.startup.training=true >"$out/native-run.log" 2>&1 &
    app_pid=$!
    trap 'kill "$app_pid" 2>/dev/null || true' EXIT
    for ((i=0; i<30; i++)); do
        kill -0 "$app_pid" 2>/dev/null || break
        sleep 1
    done
    if kill -0 "$app_pid" 2>/dev/null; then
        kill "$app_pid" 2>/dev/null || true
        sleep 2
        kill -KILL "$app_pid" 2>/dev/null || true
        echo "Native training did not exit; inspect $out/native-run.log" >&2
        exit 1
    fi
    wait "$app_pid"
    trap - EXIT
fi
