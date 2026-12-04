#!/usr/bin/env bash
# Stage the freshly built module JARs and the offline resolved runtime graph.
set -euo pipefail
cd "$(dirname "$0")/.."
CacheDir="${KOTLIN_SHARED_CACHE:-$HOME/.cache/JetBrains/Kotlin}/.m2.cache"
InputDir='build/graal-app/input'
Modules=(contracts data highlights shared-ui graal-app)
for module in "${Modules[@]}"; do
    [[ -s "build/tasks/_${module}_jarJvm/${module}-jvm.jar" ]] || {
        echo "Missing compiled $module; build it offline first." >&2; exit 1;
    }
done
mkdir -p build/graal-app
bash graal-app/kotlin-offline.sh show dependencies -m graal-app > build/graal-app/deps.txt
rm -rf "$InputDir"
mkdir -p "$InputDir"
python3 - "$CacheDir" "$InputDir" build/graal-app/deps.txt "${Modules[@]}" <<'PY'
import os, re, sys, glob, shutil
cache_dir, input_dir, deps_file = sys.argv[1], sys.argv[2], sys.argv[3]
modules = sys.argv[4:]
for m in modules:
    jar = f'build/tasks/_{m}_jarJvm/{m}-jvm.jar'
    if not os.path.isfile(jar):
        sys.exit(f"missing {jar}; run 'bash graal-app/kotlin-offline.sh build -m graal-app' first")
    shutil.copy(jar, input_dir)

dep = re.compile(r'(?P<g>[a-z][a-z0-9\-]*(?:\.[a-z0-9\-]+)+):(?P<a>[A-Za-z0-9.\-]+):(?P<v>\d[\w.\-]*)(?:\s*->\s*(?P<rv>\d[\w.\-]*))?')
declared = re.compile(r'^(contracts|data|highlights|shared-ui|graal-app):')
resolved, order = {}, []
for line in open(deps_file):
    body = re.sub(r'^[│├╰─\s]+', '', line)
    if declared.match(body):
        continue
    for x in dep.finditer(body):
        artifact = f"{x['g']}:{x['a']}"
        if x['a'].endswith('-bom'):
            continue
        version = x['rv'] or x['v']
        if artifact not in resolved:
            resolved[artifact] = version
            order.append(artifact)
        elif resolved[artifact] != version:
            sys.exit(f"inconsistent dependency resolution for {artifact}: {resolved[artifact]} vs {version}")

names, missing = set(), []
for artifact in order:
    g, a = artifact.split(':', 1)
    v = resolved[artifact]
    d = os.path.join(cache_dir, g.replace('.', '/'), a, v)
    src = os.path.join(d, f'{a}-{v}.jar')
    if not os.path.isfile(src):
        # Amper's cache may store jars with a ~ prefix and hash suffix; zero-byte
        # entries are download fragments/locks, not jars.
        cands = [f for f in glob.glob(os.path.join(d, f'~{a}-{v}.jar*')) if os.path.getsize(f) > 0]
        src = cands[0] if cands else None
    if src is None:
        # Gradle Module Metadata redirect nodes (KMP parents like androidx.datastore:datastore,
        # skiko, org.jetbrains re-exports) ship only .pom/.module/sources; real jars are separate nodes.
        files = glob.glob(os.path.join(d, '*'))
        real_jars = [f for f in files if '.jar' in os.path.basename(f)
                     and not os.path.basename(f).endswith('-sources.jar') and os.path.getsize(f) > 0]
        if files and not real_jars:
            continue
        missing.append(artifact)
        continue
    dest = f'{a}-{v}.jar'
    if dest in names:
        dest = re.sub(r'[^\w.\-]', '_', g) + f'_{a}-{v}.jar'
    names.add(dest)
    shutil.copy(src, os.path.join(input_dir, dest))
if missing:
    sys.exit(f"dependency jars not found in '{cache_dir}' (run a build first): {', '.join(missing)}")
print(len(modules) + len(names))
PY
