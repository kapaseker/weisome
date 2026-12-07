#!/usr/bin/env bash
# Packages WeiSome into a Linux .deb installer using jpackage. Mirrors package-windows.ps1:
# builds the JVM modules with the Kotlin Toolchain, stages the module jars and all resolved
# runtime dependency jars, packages the installer with jpackage, and adds a prebuilt AOT cache
# from the same JDK the toolchain used for compilation.
#
# Output: build/package/out/weisome-<version>-linux-jvm-amd64.deb and .deb.sha256
# The app version is read from jvm-app/module.yaml (publishing.version), the single source of truth.
#
# Environment overrides:
#   JDK_HOME   JDK (>= 25) with jpackage; defaults to the toolchain-provisioned JDK.
#   CACHE_DIR  Maven cache populated by the toolchain, used to collect dependency jars.
# Headless build hosts need xvfb-run and xauth for the training launch.
set -euo pipefail
cd "$(dirname "$0")"

AppName='WeiSome'
Vendor='rocybyte'
Description='Desktop Markdown editor for WeChat Official Account formatting'
Modules=(contracts data highlights shared-ui jvm-app)
MainJar='jvm-app-jvm.jar'
# Modules the bundled runtime must contain; jpackage's jdeps scan covers the rest.
RuntimeModules='java.base,java.desktop,java.logging,java.sql,java.management,jdk.unsupported'
CacheDir="${CACHE_DIR:-$HOME/.cache/JetBrains/Kotlin/.m2.cache}"

# Reads the publishing version separately from the Compose version.
version=$(sed -nE '/^  publishing:/,$s/^    version:[[:space:]]*([0-9]+(\.[0-9]+){0,2})[[:space:]]*$/\1/p' jvm-app/module.yaml)
[ -n "$version" ] || { echo "publishing.version not found in jvm-app/module.yaml" >&2; exit 1; }
echo "version: $version"

# Build every JVM module, not just jvm-app: `build -m jvm-app` compiles against dependency
# classes but does not re-run their jar tasks, which stages stale dependency jars.
./kotlin build -m contracts -m data -m highlights -m shared-ui -m jvm-app

# Finds the JDK the toolchain actually compiled jvm-app with, recorded in the compile task's
# incremental state as inputValues["jdk.home"]. This covers both the system JAVA_HOME case and
# a provisioned JDK, and guarantees jpackage matches the compiled class files.
jdk="${JDK_HOME:-}"
if [ -z "$jdk" ]; then
    jdk=$(python3 - <<'PY'
import glob, json, os
for f in sorted(glob.glob('build/incremental.state/_jvm-app_compileJvm-*'), key=os.path.getmtime, reverse=True):
    try:
        home = json.load(open(f))['inputValues'].get('jdk.home', '')
        if home and os.path.isfile(os.path.join(home, 'bin', 'jpackage')):
            print(home)
            break
    except Exception:
        pass
PY
)
fi
[ -n "$jdk" ] && [ -x "$jdk/bin/jpackage" ] || {
    echo "jpackage not found in the toolchain JDK; pass JDK_HOME=<path to JDK 25+>" >&2; exit 1; }
echo "jdk: $jdk"

# Parses `kotlin show dependencies` tree output and copies module jars plus all resolved
# dependency jars into the jpackage --input directory. Same-named jars from different groups
# get the group prefixed to avoid silent overwrite. Parsing rules are documented in
# package-windows.ps1 (Parse-DependencyGraph / New-StagingDir); keep both in sync.
InputDir='build/package/input'
rm -rf "$InputDir"
mkdir -p "$InputDir"
# shortcut: deps go through a file because the python script itself arrives via stdin (heredoc).
./kotlin show dependencies -m jvm-app > build/package/deps.txt
staged=$(python3 - "$CacheDir" "$InputDir" build/package/deps.txt "${Modules[@]}" <<'PY'
import os, re, sys, glob, shutil
cache_dir, input_dir, deps_file = sys.argv[1], sys.argv[2], sys.argv[3]
modules = sys.argv[4:]
for m in modules:
    jar = f'build/tasks/_{m}_jarJvm/{m}-jvm.jar'
    if not os.path.isfile(jar):
        sys.exit(f"missing {jar}; run './kotlin build -m contracts -m data -m highlights -m shared-ui -m jvm-app' first")
    shutil.copy(jar, input_dir)

dep = re.compile(r'(?P<g>[a-z][a-z0-9\-]*(?:\.[a-z0-9\-]+)+):(?P<a>[A-Za-z0-9.\-]+):(?P<v>\d[\w.\-]*)(?:\s*->\s*(?P<rv>\d[\w.\-]*))?')
declared = re.compile(r'^(contracts|data|highlights|shared-ui|jvm-app):')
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
)
echo "staged $staged jars into $InputDir"

# The launcher ignores -classpath in -jar mode, and without --main-class the cfg has no
# app.mainclass, so the packaged app dies with NoClassDefFoundError on the first lambda.
# Passing --main-class makes jpackage write app.mainclass AND put the main jar on
# app.classpath (verified empirically on the Windows packaging).
# shortcut: assumes a single-line Main-Class manifest value (true for this project);
# folded continuation lines would need unfolding if ever needed.
main_class=$(unzip -p "$InputDir/$MainJar" META-INF/MANIFEST.MF | tr -d '\r' \
    | sed -nE 's/^Main-Class:[[:space:]]*(\S+)[[:space:]]*$/\1/p' | head -n1)
[ -n "$main_class" ] || { echo "Main-Class not found in $MainJar manifest" >&2; exit 1; }

rtDir='build/package/runtime'
rm -rf "$rtDir"
"$jdk/bin/jlink" --add-modules "$RuntimeModules" --output "$rtDir" \
    --strip-debug --no-man-pages --no-header-files --compress=zip-6
# Dump with the same --enable-native-access the launcher passes, otherwise the archive
# property mismatches and CDS silently disables optimized module handling at runtime.
"$rtDir/bin/java" -Xshare:dump --enable-native-access=ALL-UNNAMED
outDir='build/package/out'
mkdir -p "$outDir"
rm -f "$outDir"/*.deb

"$jdk/bin/jpackage" --type deb --name "$AppName" --app-version "$version" \
    --input "$InputDir" --main-jar "$MainJar" --main-class "$main_class" \
    --icon jvm-app/assets/ic_app.png \
    --dest "$outDir" --vendor "$Vendor" --description "$Description" \
    --runtime-image "$rtDir" --linux-shortcut \
    --java-options '--enable-native-access=ALL-UNNAMED'

deb=$(ls -t "$outDir"/*.deb | head -n1)
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
dpkg-deb -R "$deb" "$tmp/package"

# Train after jpackage so the cached JAR timestamps match the installed files.
image="$tmp/package/opt/weisome"
mkdir "$tmp/home"
display=()
if [ -z "${DISPLAY:-}" ]; then
    display=(xvfb-run -a)
fi
JAVA_TOOL_OPTIONS="-Duser.home=$tmp/home -Dweisome.startup.training=true -XX:AOTCacheOutput=$image/lib/app/WeiSome.aot" \
    timeout -k 5s 90s "${display[@]}" "$image/bin/$AppName"
test -s "$image/lib/app/WeiSome.aot"
printf '%s\n' 'java-options=-XX:AOTCache=$APPDIR/WeiSome.aot' >> "$image/lib/app/$AppName.cfg"

# jpackage localizes the placeholder desktop Categories by locale ("Unknown"/"未知"), which is
# not a valid freedesktop category; pin it to real ones.
sed -i 's/^Categories=.*/Categories=Utility;TextEditor;/' "$image/lib/weisome-WeiSome.desktop"
# Match the AWT window class so Cinnamon groups windows under the application icon.
printf '%s\n' 'StartupWMClass=com-rocybyte-weisome-MainKt' >> "$image/lib/weisome-WeiSome.desktop"
dpkg-deb -b "$tmp/package" "$deb" >/dev/null

artifact="$outDir/weisome-$version-linux-jvm-amd64.deb"
mv -f -- "$deb" "$artifact"
(cd "$outDir" && sha256sum --text "$(basename "$artifact")" > "$(basename "$artifact").sha256")
echo "artifact: $artifact ($(du -h "$artifact" | cut -f1))"
