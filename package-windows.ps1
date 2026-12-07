#Requires -Version 7.0
<#
.SYNOPSIS
    Packages WeiSome into a Windows MSI installer using jpackage.

.DESCRIPTION
    Builds the JVM modules with the Kotlin Toolchain, stages the module jars and
    all resolved runtime dependency jars, then runs jpackage from the same JDK
    the toolchain used for compilation with a base CDS archive in the runtime.
    Mirrors package-linux.sh: the app-image is trained first to produce an AOT
    cache, then wrapped into the MSI.

    Output: build/package/out/weisome-<version>-windows-jvm-x64.msi and .msi.sha256
    The app version is read from jvm-app/module.yaml (publishing.version), the
    single source of truth.

.PARAMETER JdkHome
    Optional JDK home (>= 25) used for jpackage/jlink. Defaults to the JDK
    auto-provisioned by the Kotlin Toolchain, discovered from the build state.

.PARAMETER CacheDir
    Maven cache populated by the toolchain, used to collect dependency jars.

.PARAMETER SelfTest
    Runs the dependency-graph parser self-check and exits without packaging.
#>
[CmdletBinding()]
param(
    [string]$JdkHome,
    [string]$CacheDir = "$env:LOCALAPPDATA\JetBrains\Kotlin\.m2.cache",
    [switch]$SelfTest
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

$Root = $PSScriptRoot
$AppName = 'WeiSome'
$Vendor = 'rocybyte'
$Description = 'Desktop Markdown editor for WeChat Official Account formatting'
$Modules = 'contracts', 'data', 'highlights', 'shared-ui', 'jvm-app'
$MainJar = 'jvm-app-jvm.jar'
# Modules the bundled runtime must contain; jpackage's jdeps scan covers the rest.
$RuntimeModules = 'java.base,java.desktop,java.logging,java.sql,java.management,jdk.unsupported'

# Reads the publishing version separately from the Compose version.
function Get-AppVersion {
    $yaml = Get-Content (Join-Path $Root 'jvm-app\module.yaml') -Raw
    $m = [regex]::Match($yaml, '(?m)^  publishing:\r?\n(?:    #[^\r\n]*\r?\n)*    version:[ \t]*(\d+(?:\.\d+){0,2})[ \t]*\r?$')
    if (-not $m.Success) { throw 'publishing.version not found in jvm-app/module.yaml' }
    return $m.Groups[1].Value
}

# Reads the Main-Class attribute from a jar's MANIFEST.MF.
# ponytail: assumes a single-line Main-Class value (true for this project); manifest
# continuation lines for long class names would need proper unfolding if ever needed.
function Get-MainClass {
    param([string]$JarPath)
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $zip = [System.IO.Compression.ZipFile]::OpenRead($JarPath)
    try {
        $entry = $zip.GetEntry('META-INF/MANIFEST.MF')
        if (-not $entry) { throw "MANIFEST.MF not found in $JarPath" }
        $reader = New-Object System.IO.StreamReader($entry.Open())
        $manifest = $reader.ReadToEnd()
        $reader.Dispose()
    }
    finally { $zip.Dispose() }
    $m = [regex]::Match($manifest, '(?m)^Main-Class:\s*(\S+)\s*$')
    if (-not $m.Success) { throw "Main-Class not found in $JarPath manifest" }
    return $m.Groups[1].Value
}

# Finds the JDK the toolchain compiled jvm-app with, recorded in the compile task's incremental
# state as inputValues['jdk.home']; covers both system JAVA_HOME and provisioned JDKs. Falls
# back to the provisioning state, preferring the Temurin JDK over the JBR for hot reload.
function Find-ToolchainJdk {
    foreach ($f in (Get-ChildItem (Join-Path $Root 'build\incremental.state') -Filter '_jvm-app_compileJvm*' -File -ErrorAction SilentlyContinue |
            Sort-Object LastWriteTime -Descending)) {
        try {
            $state = Get-Content $f.FullName -Raw | ConvertFrom-Json
            $jdkPath = $state.inputValues.'jdk.home'
            if ($jdkPath -and (Test-Path (Join-Path $jdkPath 'bin\jpackage.exe'))) { return $jdkPath }
        } catch { }
    }
    $fallback = $null
    foreach ($f in (Get-ChildItem (Join-Path $Root 'build\incremental.state') -Filter 'jdk-provisioning*' -File -ErrorAction SilentlyContinue |
            Sort-Object LastWriteTime -Descending)) {
        try {
            $state = Get-Content $f.FullName -Raw | ConvertFrom-Json
            $result = $state.outputValues.serializedOutput | ConvertFrom-Json
            if ($result.type -notlike '*.Provisioned') { continue }
            $jdkPath = $result.jdk.homeDir
            if (-not $jdkPath -or -not (Test-Path (Join-Path $jdkPath 'bin\jpackage.exe'))) { continue }
            if ($result.jdk.distribution -eq 'EclipseTemurin') { return $jdkPath }
            if (-not $fallback) { $fallback = $jdkPath }
        } catch { }
    }
    return $fallback
}

# Parses `kotlin show dependencies` tree output into a resolved group:artifact -> version map.
# Lines prefixed with a module name (e.g. `shared-ui:jvm:`) declare requested versions and are
# skipped; only graph nodes carry resolutions. Maven groups must contain a dot. A `-> version`
# suffix overrides the requested version; `-bom` artifacts carry no jar.
function Parse-DependencyGraph {
    param([string[]]$Lines)
    $pattern = '(?<g>[a-z][a-z0-9\-]*(?:\.[a-z0-9\-]+)+):(?<a>[A-Za-z0-9.\-]+):(?<v>\d[\w.\-]*)(?:\s*->\s*(?<rv>\d[\w.\-]*))?'
    $declared = '^(contracts|data|highlights|shared-ui|jvm-app):'
    $resolved = [ordered]@{}
    foreach ($line in $Lines) {
        $body = $line -replace '^[│├╰─\s]+', ''
        if ($body -match $declared) { continue }
        foreach ($x in [regex]::Matches($body, $pattern)) {
            $artifact = "$($x.Groups['g'].Value):$($x.Groups['a'].Value)"
            if ($x.Groups['a'].Value -like '*-bom') { continue }
            $version = if ($x.Groups['rv'].Success) { $x.Groups['rv'].Value } else { $x.Groups['v'].Value }
            if (-not $resolved.Contains($artifact)) {
                $resolved[$artifact] = $version
            } elseif ($resolved[$artifact] -ne $version) {
                throw "inconsistent dependency resolution for ${artifact}: $($resolved[$artifact]) vs $version"
            }
        }
    }
    return $resolved
}

# Copies module jars and all resolved dependency jars into the jpackage --input directory.
# Same-named jars from different groups get the group prefixed to avoid silent overwrite.
function New-StagingDir {
    param([string]$InputDir, $Dependencies)
    if (Test-Path $InputDir) { Remove-Item $InputDir -Recurse -Force }
    New-Item -ItemType Directory -Force -Path $InputDir | Out-Null
    foreach ($m in $Modules) {
        $jar = Join-Path $Root "build\tasks\_${m}_jarJvm\${m}-jvm.jar"
        if (-not (Test-Path $jar)) { throw "missing $jar; run '.\kotlin.bat build -m jvm-app' first" }
        Copy-Item $jar $InputDir
    }
    $names = @{}
    $missing = @()
    foreach ($artifact in $Dependencies.Keys) {
        $g, $a = $artifact -split ':', 2
        $v = $Dependencies[$artifact]
        $gPath = $g -replace '\.', '\'
        $dir = Join-Path $CacheDir "$gPath\$a\$v"
        $src = Join-Path $dir "$a-$v.jar"
        if (-not (Test-Path $src)) {
            # Amper's cache may store jars with a ~ prefix and hash suffix; zero-byte
            # entries are download fragments/locks, not jars.
            $src = Get-ChildItem $dir -Filter "~$a-$v.jar*" -File -ErrorAction SilentlyContinue |
                Where-Object Length -gt 0 | Select-Object -First 1
            if ($src) { $src = $src.FullName }
        }
        if (-not $src) {
            # Gradle Module Metadata redirect nodes (KMP parents like androidx.datastore:datastore,
            # skiko, org.jetbrains re-exports) ship only .pom/.module/sources; real jars are separate nodes.
            $files = @(Get-ChildItem $dir -File -ErrorAction SilentlyContinue)
            $realJars = $files | Where-Object { $_.Name -like '*.jar*' -and $_.Name -notlike '*-sources.jar*' -and $_.Length -gt 0 }
            if ($files.Count -gt 0 -and -not $realJars) { continue }
            $missing += $artifact
            continue
        }
        $dest = "$a-$v.jar"
        if ($names.ContainsKey($dest)) { $dest = ($g -replace '[^\w.\-]', '_') + "_$a-$v.jar" }
        $names[$dest] = $true
        Copy-Item $src (Join-Path $InputDir $dest)
    }
    if ($missing) { throw "dependency jars not found in '$CacheDir' (run a build first): $($missing -join ', ')" }
    # MSI cabinets store DOS timestamps (2-second granularity) and round jar mtimes
    # up on install, which trips the AOT cache's per-jar timestamp check and makes
    # the installed app silently fall back to no cache. Normalize every staged jar
    # to an exact even second so the installed files keep identical mtimes.
    Get-ChildItem $InputDir -Filter '*.jar' | ForEach-Object {
        $t = $_.LastWriteTime
        $_.LastWriteTime = $t.Date.AddSeconds([math]::Floor($t.TimeOfDay.TotalSeconds / 2) * 2)
    }
    return $Modules.Count + $names.Count
}

# Verifies Parse-DependencyGraph against representative tree lines; fails if resolution logic breaks.
function Invoke-SelfTest {
    $sample = @(
        '├─── jvm-app:main:org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0',
        '│    ╰─── org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0',
        '│    ├─── org.jetbrains.kotlin:kotlin-stdlib:1.9.24 -> 2.4.20 (*)',
        '│    ├─── org.jetbrains.kotlinx:kotlinx-coroutines-bom:1.11.0',
        '│    │    ╰─── org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0 (c)',
        '├─── Module contracts',
        '│    ├─── shared-ui:jvm:org.jetbrains.compose.material:material-ripple:1.12.0',
        '│    │    ╰─── org.jetbrains.compose.material:material-ripple:1.12.0 -> 1.12.1 (*)',
        '│    ╰─── org.jetbrains.compose.material:material-ripple:1.12.1 (*)'
    )
    $r = Parse-DependencyGraph $sample
    if ($r['org.jetbrains.kotlin:kotlin-stdlib'] -ne '2.4.20') { throw 'self-test: stdlib resolution wrong' }
    if ($r.Contains('org.jetbrains.kotlinx:kotlinx-coroutines-bom')) { throw 'self-test: bom not skipped' }
    if ($r['org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-compose'] -ne '2.11.0') { throw 'self-test: node line misparsed' }
    if ($r['org.jetbrains.kotlinx:kotlinx-coroutines-core'] -ne '1.11.0') { throw 'self-test: (c) line dropped' }
    if ($r['org.jetbrains.compose.material:material-ripple'] -ne '1.12.1') { throw 'self-test: declared-line version leaked into resolution' }
    Write-Output 'parser self-test OK'
}

if ($SelfTest) { Invoke-SelfTest; exit 0 }

Push-Location $Root
try {
    $version = Get-AppVersion
    Write-Output "version: $version"

    # Build every JVM module: `build -m jvm-app` compiles against dependency classes but
    # does not run their jar tasks, so staging would find no dependency jars on a clean build.
    & .\kotlin.bat build -m contracts -m data -m highlights -m shared-ui -m jvm-app
    if ($LASTEXITCODE -ne 0) { throw "kotlin build failed (exit $LASTEXITCODE)" }

    if (-not $JdkHome) { $JdkHome = Find-ToolchainJdk }
    if (-not $JdkHome -or -not (Test-Path (Join-Path $JdkHome 'bin\jpackage.exe'))) {
        throw 'jpackage not found in the toolchain JDK; pass -JdkHome <path to JDK 25+>'
    }
    Write-Output "jdk: $JdkHome"

    $deps = Parse-DependencyGraph (& .\kotlin.bat show dependencies -m jvm-app)
    $inputDir = Join-Path $Root 'build\package\input'
    $staged = New-StagingDir $inputDir $deps
    Write-Output "staged $staged jars into $inputDir"

    # The launcher ignores -classpath in -jar mode, and without --main-class the
    # cfg has no app.mainclass, so the packaged app dies with NoClassDefFoundError
    # on the first lambda. Passing --main-class makes jpackage write app.mainclass
    # AND put the main jar on app.classpath (verified empirically).
    $mainClass = Get-MainClass (Join-Path $inputDir $MainJar)

    $wix = Get-ChildItem "${env:ProgramFiles(x86)}\WiX Toolset v3*\bin\candle.exe", "${env:ProgramFiles}\WiX Toolset v3*\bin\candle.exe" -ErrorAction SilentlyContinue |
        Select-Object -First 1
    if (-not $wix) { throw 'WiX Toolset 3.x not found; required to build msi (see .github/workflows/release.yml install step)' }
    $env:Path = "$($wix.DirectoryName);$env:Path"
    Write-Output "wix: $($wix.DirectoryName)"

    $outDir = Join-Path $Root 'build\package\out'
    New-Item -ItemType Directory -Force -Path $outDir | Out-Null
    Remove-Item (Join-Path $outDir "$AppName-$version.msi") -ErrorAction SilentlyContinue

    $rtDir = Join-Path $Root 'build\package\runtime'
    Remove-Item $rtDir -Recurse -Force -ErrorAction SilentlyContinue
    & (Join-Path $JdkHome 'bin\jlink.exe') --add-modules $RuntimeModules --output $rtDir `
        --strip-debug --no-man-pages --no-header-files --compress=zip-6
    if ($LASTEXITCODE -ne 0) { throw "jlink failed (exit $LASTEXITCODE)" }
    & (Join-Path $rtDir 'bin\java.exe') -Xshare:dump --enable-native-access=ALL-UNNAMED
    if ($LASTEXITCODE -ne 0) { throw "Xshare:dump failed (exit $LASTEXITCODE)" }
    Write-Output "runtime with base CDS: $rtDir"

    # Two-stage like package-linux.sh: build an app-image, train the AOT cache with
    # the exact classpath and options the packaged cfg passes at production time (the
    # AOT cache consistency check requires both runs to match), then wrap the trained
    # image into the MSI.
    $imageRoot = Join-Path $Root 'build\package\image'
    Remove-Item $imageRoot -Recurse -Force -ErrorAction SilentlyContinue
    & (Join-Path $JdkHome 'bin\jpackage.exe') --type app-image --name $AppName --app-version $version `
        --input $inputDir --main-jar $MainJar --main-class $mainClass `
        --icon (Join-Path $Root 'jvm-app\assets\ic_app.ico') `
        --dest $imageRoot --vendor $Vendor --description $Description `
        --runtime-image $rtDir --java-options '--enable-native-access=ALL-UNNAMED'
    if ($LASTEXITCODE -ne 0) { throw "jpackage app-image failed (exit $LASTEXITCODE)" }

    $imageDir = Join-Path $imageRoot $AppName
    $appDir = Join-Path $imageDir 'app'
    $aotFile = Join-Path $appDir "$AppName.aot"
    $cfgFile = Join-Path $appDir "$AppName.cfg"
    Remove-Item $aotFile -ErrorAction SilentlyContinue

    # Training run. The jpackage exe launcher hangs when -XX:AOTCacheOutput is set
    # (its re-exec'd record child never finishes), so train with the bundled java.exe
    # using the exact classpath, main class and options the cfg passes at production
    # time; the resulting cache loads fine through the exe launcher.
    # A throwaway user.home keeps ~/.weisome untouched; the app self-exits a few
    # seconds after its window opens (weisome.startup.training).
    $java = Join-Path $imageDir 'runtime\bin\java.exe'
    $cp = ((Select-String -Path $cfgFile -Pattern '^app\.classpath=').Line |
        ForEach-Object { $_.Substring('app.classpath='.Length).Replace('$APPDIR', $appDir) }) -join ';'
    $cfgMainClass = (Select-String -Path $cfgFile -Pattern '^app\.mainclass=(.+)$').Matches[0].Groups[1].Value
    $trainHome = Join-Path $imageRoot 'home'
    New-Item -ItemType Directory -Force -Path $trainHome | Out-Null
    $trainArgs = @("-Duser.home=$trainHome", '-Dweisome.startup.training=true',
        '--enable-native-access=ALL-UNNAMED', "-XX:AOTCacheOutput=$aotFile", '-cp', $cp, $cfgMainClass)
    $proc = Start-Process $java -ArgumentList $trainArgs -PassThru -NoNewWindow
    if (-not $proc.WaitForExit(300000)) { $proc.Kill($true); throw 'AOT training run timed out' }
    if ($proc.ExitCode -ne 0) { throw "AOT training run failed (exit $($proc.ExitCode))" }
    if (-not (Test-Path $aotFile) -or (Get-Item $aotFile).Length -eq 0) { throw "AOT cache not produced: $aotFile" }
    Write-Output ("AOT cache: {0} ({1:N1} MB)" -f $aotFile, ((Get-Item $aotFile).Length / 1MB))

    # $APPDIR resolves to the installed app directory at runtime, so the cache
    # survives a per-user install path different from the training path (verified:
    # -XX:AOTMode=on accepts the cache from a moved app-image).
    Add-Content -Path $cfgFile -Value "java-options=-XX:AOTCache=`$APPDIR/$AppName.aot"

    & (Join-Path $JdkHome 'bin\jpackage.exe') --type msi --name $AppName --app-version $version `
        --app-image $imageDir --dest $outDir --vendor $Vendor --description $Description `
        --win-per-user-install --win-menu --win-shortcut --win-dir-chooser
    if ($LASTEXITCODE -ne 0) { throw "jpackage msi failed (exit $LASTEXITCODE)" }

    $artifact = Join-Path $outDir "weisome-$version-windows-jvm-x64.msi"
    Move-Item -LiteralPath (Join-Path $outDir "$AppName-$version.msi") -Destination $artifact -Force
    $digest = (Get-FileHash -LiteralPath $artifact -Algorithm SHA256).Hash.ToLowerInvariant()
    [IO.File]::WriteAllText("$artifact.sha256", "$digest  $([IO.Path]::GetFileName($artifact))`n", [Text.UTF8Encoding]::new($false))
    $msi = Get-Item -LiteralPath $artifact
    Write-Output ("artifact: {0} ({1:N1} MB)" -f $msi.FullName, ($msi.Length / 1MB))
}
finally { Pop-Location }
