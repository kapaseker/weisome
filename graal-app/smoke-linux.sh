#!/usr/bin/env bash
# Exercise production data/preview/clipboard code, then reopen in a second process.
set -euo pipefail
cd "$(dirname "$0")/.."
nik="${GRAALVM_HOME:-/opt/bellsoft/liberica-vm-25.0.5.1-openjdk25}"
out="$PWD/build/graal-app"
image="${GRAAL_NATIVE_IMAGE_DIR:-$out}"
kind="${1:-}"
[[ "$kind" == agent || "$kind" == native ]] || { echo 'Usage: bash graal-app/smoke-linux.sh agent|native' >&2; exit 2; }
[[ -n "${DISPLAY:-}" ]] || { echo 'An X11 desktop is required for clipboard verification.' >&2; exit 1; }
shopt -s nullglob
jars=("$out"/input/*.jar)
((${#jars[@]})) || { echo 'Stage the current module first.' >&2; exit 1; }
classpath=$(IFS=:; echo "${jars[*]}")
home="$out/smoke-$kind-home"
mkdir -p "$home" "$out/metadata"
touch "$home/.graal-smoke"
for mode in write read; do
    if [[ "$kind" == agent ]]; then
        command=("$nik/bin/java" --enable-native-access=ALL-UNNAMED "-agentlib:native-image-agent=config-merge-dir=$out/metadata" "-Duser.home=$home" "-Dweisome.graal.smoke=$mode" -cp "$classpath" com.rocybyte.weisome.graal.MainKt)
    else
        [[ -x "$image/weisome-graal" ]] || { echo 'Build the native image first.' >&2; exit 1; }
        mkdir -p "$image/lib"
        cp "$nik/lib/libjawt.so" "$image/lib/"
        command=(env "LD_LIBRARY_PATH=$image:$image/lib${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}" "$image/weisome-graal" "-Djava.home=$image" "-Duser.home=$home" "-Dweisome.graal.smoke=$mode")
    fi
    "${command[@]}" >"$out/smoke-$kind-$mode.log" 2>&1 &
    app_pid=$!
    trap 'kill "$app_pid" 2>/dev/null || true' EXIT
    for ((i=0; i<45; i++)); do
        kill -0 "$app_pid" 2>/dev/null || break
        sleep 1
    done
    if kill -0 "$app_pid" 2>/dev/null; then
        kill "$app_pid" 2>/dev/null || true
        sleep 2
        kill -KILL "$app_pid" 2>/dev/null || true
        echo "Smoke $kind/$mode timed out" >&2
        exit 1
    fi
    if ! wait "$app_pid"; then
        cat "$out/smoke-$kind-$mode.log" >&2
        exit 1
    fi
    trap - EXIT
    grep -q "PERSISTENCE_OK mode=$mode" "$out/smoke-$kind-$mode.log"
    if [[ "$mode" == write ]]; then
        grep -q PREVIEW_AND_LOCAL_HTML_CLIPBOARD_OK "$out/smoke-$kind-$mode.log"
    fi
    if grep -Eq 'Exception in thread|Exception on Toolkit thread|NoClassDefFoundError|Missing.*RegistrationError' "$out/smoke-$kind-$mode.log"; then
        cat "$out/smoke-$kind-$mode.log" >&2
        exit 1
    fi
    cat "$out/smoke-$kind-$mode.log"
done
