#!/usr/bin/env bash
# Start a persistent manual-test window, or request its normal close action.
set -euo pipefail
cd "$(dirname "$0")/.."
nik="${GRAALVM_HOME:-/opt/bellsoft/liberica-vm-25.0.5.1-openjdk25}"
out="$PWD/build/graal-app"
image="${GRAAL_NATIVE_IMAGE_DIR:-$out}"
mode="${1:-open}"
[[ "$mode" == open || "$mode" == close ]] || { echo 'Usage: bash graal-app/open-linux.sh open|close' >&2; exit 2; }
if [[ -f "$out/manual.pid" ]]; then
    pid=$(cat "$out/manual.pid")
    live_exe=$(readlink "/proc/$pid/exe" 2>/dev/null || true)
    if [[ "$live_exe" == "$out/weisome-graal" || "$live_exe" == "$out/optimized/weisome-graal" ]]; then
        if [[ "$mode" == open ]]; then
            echo "Manual-test process is already running: $pid"
            exit 0
        fi
        command -v wmctrl >/dev/null || { echo 'Close the window using its own close button.' >&2; exit 1; }
        while read -r window; do
            [[ -z "$window" ]] || wmctrl -ic "$window"
        done < <(wmctrl -lp | awk -v pid="$pid" '$3 == pid {print $1}')
        exit 0
    fi
fi
[[ "$mode" != close ]] || { echo 'No matching manual-test process is running.'; exit 0; }
[[ -n "${DISPLAY:-}" ]] || { echo 'An X11 desktop is required.' >&2; exit 1; }
[[ -x "$image/weisome-graal" && -f "$nik/lib/libjawt.so" ]] || { echo 'Build the native image first.' >&2; exit 1; }
mkdir -p "$out/manual-home" "$image/lib"
cp "$nik/lib/libjawt.so" "$image/lib/"
nohup env "LD_LIBRARY_PATH=$image:$image/lib${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}" \
    "$image/weisome-graal" "-Djava.home=$image" "-Duser.home=$out/manual-home" \
    >"$out/manual.log" 2>&1 </dev/null &
echo "$!" >"$out/manual.pid"
echo "Manual-test PID: $(cat "$out/manual.pid")"
echo "Log: $out/manual.log"
echo 'Close with the window button or: bash graal-app/open-linux.sh close'
