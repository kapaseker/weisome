#!/usr/bin/env bash
# Run the existing CLI with writable caches and physically disabled networking.
set -euo pipefail
cd "$(dirname "$0")/.."
cache="${KOTLIN_SHARED_CACHE:-$HOME/.cache/JetBrains/Kotlin}"
version=$(sed -n 's/^kotlin_cli_version=//p' kotlin)
[[ -d "$cache/cli/kotlin-cli-$version" ]] || {
    echo 'The pinned CLI must already be installed; automatic provisioning is disabled.' >&2; exit 1;
}
cli_jdk="${KOTLIN_CLI_JAVA_HOME:-${JAVA_HOME:-/usr/lib/jvm/java-25-openjdk-amd64}}"
[[ -x "$cli_jdk/bin/java" ]] || { echo 'An existing JDK is required.' >&2; exit 1; }
command -v bwrap >/dev/null || { echo 'bubblewrap must already be installed.' >&2; exit 1; }
skiko_mount=()
if [[ -d "$HOME/.skiko" ]]; then
    skiko_mount=(--bind "$HOME/.skiko" "$HOME/.skiko")
fi
exec bwrap --unshare-net --ro-bind / / --bind "$PWD" "$PWD" \
    --bind "$cache" "$cache" "${skiko_mount[@]}" --bind /tmp /tmp --dev /dev --proc /proc \
    --setenv KOTLIN_CLI_JAVA_HOME "$cli_jdk" \
    --setenv KOTLIN_CLI_BOOTSTRAP_CACHE_DIR "$cache/cli" \
    ./kotlin --shared-cache-dir "$cache" "$@"
