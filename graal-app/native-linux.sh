#!/usr/bin/env bash
# Native Image harness for the isolated graal-app; run stage-linux.sh after an offline build.
set -euo pipefail
cd "$(dirname "$0")/.."
nik="${GRAALVM_HOME:-/opt/bellsoft/liberica-vm-25.0.5.1-openjdk25}"
out="$PWD/build/graal-app"
mode="${1:-}"
case "$mode" in
    collect|build|build-optimized|run) ;;
    *) echo 'Usage: bash graal-app/native-linux.sh collect|build|build-optimized|run' >&2; exit 2 ;;
esac
[[ -x "$nik/bin/native-image" && -x "$nik/bin/java" ]] || {
    echo 'Set GRAALVM_HOME to an existing NIK installation. Nothing will be downloaded.' >&2; exit 1;
}
shopt -s nullglob
jars=("$PWD"/build/graal-app/input/*.jar)
((${#jars[@]})) || { echo 'No staged JARs; see graal-app/README.md.' >&2; exit 1; }
classpath=$(IFS=:; echo "${jars[*]}")
mkdir -p "$out/home" "$out/metadata"
if [[ "$mode" == collect ]]; then
    [[ -n "${DISPLAY:-}" ]] || { echo 'A real X11 display is required.' >&2; exit 1; }
    "$nik/bin/java" --enable-native-access=ALL-UNNAMED \
        "-agentlib:native-image-agent=config-output-dir=$out/metadata" \
        "-Duser.home=$out/home" -Dweisome.startup.training=true \
        -cp "$classpath" com.rocybyte.weisome.graal.MainKt >"$out/agent.log" 2>&1 &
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
elif [[ "$mode" == build || "$mode" == build-optimized ]]; then
    metadata="$PWD/graal-app/native-image,$PWD/graal-app/native-image/collected"
    if [[ -n "${GRAAL_EXTRA_METADATA:-}" ]]; then
        [[ -s "$GRAAL_EXTRA_METADATA/reachability-metadata.json" ]] || {
            echo 'GRAAL_EXTRA_METADATA must contain reachability-metadata.json.' >&2; exit 1;
        }
        metadata="$metadata,$GRAAL_EXTRA_METADATA"
    fi
    target="$out"
    optimization=(-Ob)
    if [[ "$mode" == build-optimized ]]; then
        target="$out/optimized"
        optimization=(-O2 -march=compatibility)
        mkdir -p "$target"
    fi
    "$nik/bin/native-image" --no-fallback --enable-native-access=ALL-UNNAMED "${optimization[@]}" --parallelism=4 -J-Xmx8g \
        "-H:ConfigurationFileDirectories=$metadata" \
        -cp "$classpath" com.rocybyte.weisome.graal.MainKt "$target/weisome-graal" \
        >"$target/native-image.log" 2>&1
    python3 - "$target" "$nik" "$metadata" "${jars[@]}" <<'PYMANIFEST'
from pathlib import Path
import hashlib, json, subprocess, sys
target, nik, metadata, *jars = sys.argv[1:]
root = Path.cwd()
files = [*map(Path, jars)]
for directory in metadata.split(','):
    files.extend(sorted(Path(directory).rglob('*.json')))
inputs = {str(p.relative_to(root)): hashlib.sha256(p.read_bytes()).hexdigest() for p in files}
manifest = {
    'inputs': inputs,
    'native_image': subprocess.check_output([str(Path(nik)/'bin/native-image'), '--version'], text=True),
    'binary_sha256': hashlib.sha256((Path(target)/'weisome-graal').read_bytes()).hexdigest(),
}
(Path(target)/'build-manifest.json').write_text(json.dumps(manifest, indent=2)+'\n', encoding='utf-8')
PYMANIFEST
else
    [[ -x "$out/weisome-graal" && -f "$nik/lib/libjawt.so" ]] || {
        echo 'Build the image first; the installed NIK must include libjawt.so.' >&2; exit 1;
    }
    mkdir -p "$out/lib"
    cp "$nik/lib/libjawt.so" "$out/lib/"
    # Keep native-image-generated libjvm/libjava shims; never overwrite them with JDK copies.
    LD_LIBRARY_PATH="$out:$out/lib${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}" \
        "$out/weisome-graal" "-Djava.home=$out" "-Duser.home=$out/home" \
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
    # AWT can log an event-thread failure and still exit 0 in startup-training mode.
    if grep -Eq 'Exception in thread|Exception on Toolkit thread|NoClassDefFoundError|Missing.*RegistrationError|Cannot open .*libjawt' "$out/native-run.log"; then
        cat "$out/native-run.log" >&2
        exit 1
    fi
fi
