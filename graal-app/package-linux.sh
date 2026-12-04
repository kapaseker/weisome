#!/usr/bin/env bash
# Build and package the Linux Native Image route without changing the JVM release.
set -euo pipefail
cd "$(dirname "$0")/.."
for tool in bwrap python3 dpkg-deb dpkg-shlibdeps ldd tar; do
    command -v "$tool" >/dev/null || { echo "Missing $tool; install it yourself before continuing." >&2; exit 1; }
done
nik="${GRAALVM_HOME:-/opt/bellsoft/liberica-vm-25.0.5.1-openjdk25}"
[[ -x "$nik/bin/native-image" ]] || { echo 'Set GRAALVM_HOME to an existing NIK installation.' >&2; exit 1; }
bash graal-app/kotlin-offline.sh check -m graal-app
bash graal-app/kotlin-offline.sh build -m contracts -m data -m highlights -m shared-ui -m graal-app
bash graal-app/stage-linux.sh
bash graal-app/native-linux.sh build-optimized
python3 graal-app/package-linux.py
