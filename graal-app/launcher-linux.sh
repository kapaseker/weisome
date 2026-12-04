#!/bin/sh
# Resolve the installed or relocated prefix without consulting any JDK installation.
set -eu
launcher=$(readlink -f "$0")
appdir=$(CDPATH= cd -- "$(dirname -- "$launcher")/../lib/weisome-native" && pwd -P)
exec env "LD_LIBRARY_PATH=$appdir:$appdir/lib${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}" \
    "$appdir/weisome-graal" "-Djava.home=$appdir" "$@"
