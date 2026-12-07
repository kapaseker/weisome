#Requires -Version 7.0
<# Verifies the portable launcher or isolated MSI upgrade transactions without touching an installed WeiSome. #>
param([ValidateSet('portable', 'msi')][string]$Kind = 'portable')
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
if ($Kind -eq 'msi' -and -not ([Security.Principal.WindowsPrincipal][Security.Principal.WindowsIdentity]::GetCurrent()).IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)) {
    throw 'Run MSI transaction tests in an administrator PowerShell session; test packages still use per-user installation.'
}
$root = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
$base = Join-Path $root 'build/graal-app-windows'
$version = [regex]::Match((Get-Content -Encoding UTF8 (Join-Path $root 'jvm-app/module.yaml') -Raw).Split('  publishing:')[1], '(?m)^    version: ([0-9]+\.[0-9]+\.[0-9]+)\s*$').Groups[1].Value
if (-not $version) { throw 'Missing publishing.version' }
$testId = [Guid]::NewGuid().ToString('N')
$testRoot = Join-Path $base "test/中文 空格-$testId"
New-Item -ItemType Directory -Path $testRoot -Force | Out-Null
$testHome = Join-Path $testRoot '用户 数据'
New-Item -ItemType Directory -Path (Join-Path $testHome '.weisome') -Force | Out-Null
$marker = Join-Path $testHome '.weisome/preserve.txt'
[IO.File]::WriteAllText($marker, '保留已有数据 Native upgrade', [Text.UTF8Encoding]::new($false))
$markerHash = (Get-FileHash -LiteralPath $marker -Algorithm SHA256).Hash
$newMsi = Join-Path $base "out/weisome-$version-windows-native-x64.msi"
$protectedFiles = @{}
$testProductCodes = [Collections.Generic.List[string]]::new()
$msiProcess = $null
$launcherProcess = $null
$testFailure = $null
$cleanupErrors = [Collections.Generic.List[string]]::new()

try {
    if ($Kind -eq 'portable') {
        Expand-Archive -LiteralPath (Join-Path $base "out/weisome-$version-windows-native-x64.zip") -DestinationPath $testRoot
        $installDir = Join-Path $testRoot 'WeiSome-native'
        foreach ($line in Get-Content -Encoding UTF8 (Join-Path $installDir 'SHA256SUMS')) {
            $digest, $relative = $line -split '  ', 2
            if ((Get-FileHash -LiteralPath (Join-Path $installDir $relative) -Algorithm SHA256).Hash.ToLowerInvariant() -ne $digest) { throw "Archive checksum mismatch: $relative" }
        }
        $launcherBytes = [IO.File]::ReadAllBytes((Join-Path $installDir 'WeiSome.exe'))
        $peOffset = [BitConverter]::ToInt32($launcherBytes, 0x3c)
        if ([BitConverter]::ToUInt16($launcherBytes, $peOffset + 24 + 68) -ne 2) { throw 'Launcher must use Windows GUI subsystem' }
        $info = [Diagnostics.FileVersionInfo]::GetVersionInfo((Join-Path $installDir 'WeiSome.exe'))
        if ($info.ProductName -ne 'WeiSome' -or $info.ProductVersion -ne $version) { throw 'Launcher identity/version resource differs' }
    } else {
        $realInstallDir = Get-ItemPropertyValue -LiteralPath 'HKCU:\Software\rocybyte\WeiSome\Native' -Name InstallDir -ErrorAction SilentlyContinue
        if ($realInstallDir -and (Test-Path -LiteralPath (Join-Path $realInstallDir 'SHA256SUMS'))) {
            foreach ($line in Get-Content -Encoding UTF8 -LiteralPath (Join-Path $realInstallDir 'SHA256SUMS')) {
                $digest, $relative = $line -split '  ', 2
                $path = Join-Path $realInstallDir $relative
                if ((Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash.ToLowerInvariant() -ne $digest) { throw "Existing application is not intact before testing: $relative" }
                $protectedFiles[$path] = $digest
            }
            $protectedFiles[(Join-Path $realInstallDir 'SHA256SUMS')] = (Get-FileHash -LiteralPath (Join-Path $realInstallDir 'SHA256SUMS') -Algorithm SHA256).Hash.ToLowerInvariant()
        }
        # Re-key BOTH real packages, including component GUIDs, shortcuts and registry paths.
        # This exercises their real payloads/transaction rules without sharing installed-product state.
        $installer = New-Object -ComObject WindowsInstaller.Installer
        $oldCode = '{' + [Guid]::NewGuid().ToString().ToUpperInvariant() + '}'
        $newCode = '{' + [Guid]::NewGuid().ToString().ToUpperInvariant() + '}'
        $testProductCodes.Add($oldCode)
        $testProductCodes.Add($newCode)
        $upgrade = '{' + [Guid]::NewGuid().ToString().ToUpperInvariant() + '}'
        $get = [Reflection.BindingFlags]::GetProperty
        $set = [Reflection.BindingFlags]::SetProperty
        $oldMsi = Join-Path $root "build/package/out/weisome-$version-windows-jvm-x64.msi"
        if (-not (Test-Path -LiteralPath $oldMsi)) { throw "Original JVM MSI required: $oldMsi" }
        $original = $installer.OpenDatabase($newMsi, 0)
        $view = $original.OpenView("SELECT ``Value`` FROM ``Property`` WHERE ``Property``='UpgradeCode'")
        $view.Execute(); $row = $view.Fetch()
        $identity = $row.GetType().InvokeMember('StringData', $get, $null, $row, @(1))
        $view.Close()
        if ($identity.Trim('{}') -ne 'D860F89D-8542-3A2C-801F-A637D80A838F') { throw 'Production MSI must keep original UpgradeCode' }
        $testName = 'WeiSomeNativeTest-' + $testId
        $testFileName = 'W' + $testId.Substring(0, 7) + '|' + $testName
        $testOld = Join-Path $testRoot 'old.msi'
        $testNew = Join-Path $testRoot 'native.msi'
        foreach ($case in @(@{ Source = $oldMsi; Path = $testOld; Code = $oldCode }, @{ Source = $newMsi; Path = $testNew; Code = $newCode })) {
            Copy-Item -LiteralPath $case.Source -Destination $case.Path
            $db = $installer.OpenDatabase($case.Path, 1)
            foreach ($property in @(@('ProductCode', $case.Code), @('UpgradeCode', $upgrade), @('ProductName', $testName))) {
                $view = $db.OpenView("UPDATE ``Property`` SET ``Value``='$($property[1])' WHERE ``Property``='$($property[0])'")
                $view.Execute(); $view.Close()
            }
            $view = $db.OpenView('SELECT `UpgradeCode`, `VersionMin`, `VersionMax`, `Language`, `Attributes`, `Remove`, `ActionProperty` FROM `Upgrade`'); $view.Execute()
            $upgradeRows = @()
            while ($row = $view.Fetch()) {
                $values = @(for ($index = 1; $index -le 7; $index++) { $row.GetType().InvokeMember('StringData', $get, $null, $row, @($index)) })
                $values[0] = $upgrade; $upgradeRows += ,$values
            }
            $view.Close()
            $view = $db.OpenView('DELETE FROM `Upgrade`'); $view.Execute(); $view.Close()
            foreach ($values in $upgradeRows) {
                $fields = @(for ($index = 0; $index -lt 7; $index++) { if ($index -eq 4) { $values[$index] } elseif ($values[$index]) { "'" + $values[$index].Replace("'", "''") + "'" } else { 'NULL' } })
                $sql = 'INSERT INTO `Upgrade` (`UpgradeCode`, `VersionMin`, `VersionMax`, `Language`, `Attributes`, `Remove`, `ActionProperty`) VALUES (' + ($fields -join ', ') + ')'
                $view = $db.OpenView($sql); $view.Execute(); $view.Close()
            }
            $view = $db.OpenView('SELECT `Component` FROM `Component`'); $view.Execute()
            $components = @(); while ($row = $view.Fetch()) { $components += $row.GetType().InvokeMember('StringData', $get, $null, $row, @(1)) }; $view.Close()
            foreach ($component in $components) {
                $guid = '{' + [Guid]::NewGuid().ToString().ToUpperInvariant() + '}'
                $view = $db.OpenView("UPDATE ``Component`` SET ``ComponentId``='$guid' WHERE ``Component``='$component'"); $view.Execute(); $view.Close()
            }
            $view = $db.OpenView('SELECT `Registry`, `Key` FROM `Registry`'); $view.Execute()
            $registryRows = @(); while ($row = $view.Fetch()) { $registryRows += ,@($row.GetType().InvokeMember('StringData', $get, $null, $row, @(1)), $row.GetType().InvokeMember('StringData', $get, $null, $row, @(2))) }; $view.Close()
            foreach ($registryRow in $registryRows) {
                $key = $registryRow[1].Replace('Software\rocybyte\WeiSome', "Software\rocybyte\$testName")
                $view = $db.OpenView("UPDATE ``Registry`` SET ``Key``='$key' WHERE ``Registry``='$($registryRow[0])'"); $view.Execute(); $view.Close()
            }
            $view = $db.OpenView('SELECT `Signature_`, `Key` FROM `RegLocator`'); $view.Execute()
            $locatorRows = @(); while ($row = $view.Fetch()) { $locatorRows += ,@($row.GetType().InvokeMember('StringData', $get, $null, $row, @(1)), $row.GetType().InvokeMember('StringData', $get, $null, $row, @(2))) }; $view.Close()
            foreach ($locatorRow in $locatorRows) {
                $key = $locatorRow[1].Replace('Software\rocybyte\WeiSome', "Software\rocybyte\$testName")
                $view = $db.OpenView("UPDATE ``RegLocator`` SET ``Key``='$key' WHERE ``Signature_``='$($locatorRow[0])'"); $view.Execute(); $view.Close()
            }
            # A missing registry lookup must never fall back to the real application's directory.
            $view = $db.OpenView("UPDATE ``Directory`` SET ``DefaultDir``='$testFileName' WHERE ``Directory``='INSTALLDIR'"); $view.Execute(); $view.Close()
            $view = $db.OpenView("UPDATE ``Shortcut`` SET ``Name``='$testFileName'"); $view.Execute(); $view.Close()
            $view = $db.OpenView("UPDATE ``Directory`` SET ``DefaultDir``='$testFileName' WHERE ``Directory_Parent``='ProgramMenuFolder'"); $view.Execute(); $view.Close()
            $summary = $db.GetType().InvokeMember('SummaryInformation', $get, $null, $db, @(20))
            $packageCode = '{' + [Guid]::NewGuid().ToString().ToUpperInvariant() + '}'
            $summary.GetType().InvokeMember('Property', $set, $null, $summary, @(9, $packageCode)) | Out-Null
            $summary.Persist(); $db.Commit()
            [Runtime.InteropServices.Marshal]::FinalReleaseComObject($summary) | Out-Null
            [Runtime.InteropServices.Marshal]::FinalReleaseComObject($db) | Out-Null
            $view = $null; $row = $null; $db = $null; $summary = $null
            [GC]::Collect(); [GC]::WaitForPendingFinalizers()
        }
        $installDir = Join-Path $testRoot '安装 目录'
        if (-not [IO.Path]::GetFullPath($installDir).StartsWith([IO.Path]::GetFullPath($testRoot) + [IO.Path]::DirectorySeparatorChar)) { throw 'Unsafe MSI test destination' }

        $msiProcess = Start-Process msiexec.exe -ArgumentList @('/i', "`"$testOld`"", '/qn', '/norestart', "INSTALLDIR=`"$installDir`"", '/L*v', "`"$testRoot/old-install.log`"") -WindowStyle Hidden -PassThru
        if (-not $msiProcess.WaitForExit(180000)) { throw 'JVM fixture install timeout' }
        if ($msiProcess.ExitCode -notin @(0, 3010)) { throw "JVM fixture install failed: $($msiProcess.ExitCode)" }
        if (-not (Test-Path -LiteralPath (Join-Path $installDir 'app/jvm-app-jvm.jar'))) { throw 'Original JVM payload missing' }

        # Inject a failure inside the install transaction; the old JVM payload must return.
        $failureMsi = Join-Path $testRoot 'rollback.msi'; Copy-Item -LiteralPath $testNew -Destination $failureMsi
        $db = $installer.OpenDatabase($failureMsi, 1)
        $view = $db.OpenView("INSERT INTO ``CustomAction`` (``Action``, ``Type``, ``Source``, ``Target``) VALUES ('PackagingRollbackProbe', 1058, 'SystemFolder', '[SystemFolder]cmd.exe /d /c exit 1')"); $view.Execute(); $view.Close()
        $view = $db.OpenView("INSERT INTO ``InstallExecuteSequence`` (``Action``, ``Condition``, ``Sequence``) VALUES ('PackagingRollbackProbe', 'NOT Installed', 4101)"); $view.Execute(); $view.Close()
        $summary = $db.GetType().InvokeMember('SummaryInformation', $get, $null, $db, @(20))
        $packageCode = '{' + [Guid]::NewGuid().ToString().ToUpperInvariant() + '}'
        $summary.GetType().InvokeMember('Property', $set, $null, $summary, @(9, $packageCode)) | Out-Null
        $summary.Persist(); $db.Commit()
        [Runtime.InteropServices.Marshal]::FinalReleaseComObject($summary) | Out-Null
        [Runtime.InteropServices.Marshal]::FinalReleaseComObject($db) | Out-Null
        $view = $null; $row = $null; $db = $null; $summary = $null
        [GC]::Collect(); [GC]::WaitForPendingFinalizers()
        $msiProcess = Start-Process msiexec.exe -ArgumentList @('/i', "`"$failureMsi`"", '/qn', '/norestart', "INSTALLDIR=`"$installDir`"", '/L*v', "`"$testRoot/rollback.log`"") -WindowStyle Hidden -PassThru
        if (-not $msiProcess.WaitForExit(180000)) { throw 'Rollback probe timeout' }
        if ($msiProcess.ExitCode -ne 1603 -or -not (Test-Path -LiteralPath (Join-Path $installDir 'app/jvm-app-jvm.jar'))) { throw 'Failed upgrade did not restore original JVM payload' }
        $restoredState = $installer.GetType().InvokeMember('ProductState', $get, $null, $installer, @($oldCode))
        if ($restoredState -ne 5) { throw "Old JVM registration not restored: $restoredState" }
        Write-Output 'PASS: failed Native upgrade restores JVM files and product registration'

        $msiProcess = Start-Process msiexec.exe -ArgumentList @('/i', "`"$testNew`"", '/qn', '/norestart', "INSTALLDIR=`"$installDir`"", '/L*v', "`"$testRoot/native-upgrade.log`"") -WindowStyle Hidden -PassThru
        if (-not $msiProcess.WaitForExit(180000)) { throw 'Native upgrade timeout' }
        if ($msiProcess.ExitCode -notin @(0, 3010)) { throw "Native upgrade failed: $($msiProcess.ExitCode)" }
        if (Test-Path -LiteralPath (Join-Path $installDir 'app/jvm-app-jvm.jar')) { throw 'Old JVM JAR survived the upgrade' }
        if (-not (Test-Path -LiteralPath (Join-Path $installDir 'app/WeiSome-native.exe'))) { throw 'Native payload missing' }
        $oldState = $installer.GetType().InvokeMember('ProductState', $get, $null, $installer, @($oldCode))
        if ($oldState -ne -1) { throw "Old JVM product still registered: $oldState" }
        Write-Output 'PASS: same-version JVM MSI is replaced by the Native MSI'

        $downgradeMsi = Join-Path $testRoot 'downgrade.msi'; Copy-Item -LiteralPath $testNew -Destination $downgradeMsi
        $db = $installer.OpenDatabase($downgradeMsi, 1)
        $lowerCode = '{' + [Guid]::NewGuid().ToString().ToUpperInvariant() + '}'
        $testProductCodes.Add($lowerCode)
        foreach ($sql in @("UPDATE ``Property`` SET ``Value``='0.0.0' WHERE ``Property``='ProductVersion'", "UPDATE ``Property`` SET ``Value``='$lowerCode' WHERE ``Property``='ProductCode'")) {
            $view = $db.OpenView($sql); $view.Execute(); $view.Close()
        }
        $view = $db.OpenView('SELECT `UpgradeCode`, `VersionMin`, `VersionMax`, `Language`, `Attributes`, `Remove`, `ActionProperty` FROM `Upgrade`'); $view.Execute()
        $upgradeRows = @()
        while ($row = $view.Fetch()) {
            $values = @(for ($index = 1; $index -le 7; $index++) { $row.GetType().InvokeMember('StringData', $get, $null, $row, @($index)) })
            if ($values[1] -eq $version) { $values[1] = '0.0.0' }; if ($values[2] -eq $version) { $values[2] = '0.0.0' }; $upgradeRows += ,$values
        }
        $view.Close()
        $view = $db.OpenView('DELETE FROM `Upgrade`'); $view.Execute(); $view.Close()
        foreach ($values in $upgradeRows) {
            $fields = @(for ($index = 0; $index -lt 7; $index++) { if ($index -eq 4) { $values[$index] } elseif ($values[$index]) { "'" + $values[$index].Replace("'", "''") + "'" } else { 'NULL' } })
            $sql = 'INSERT INTO `Upgrade` (`UpgradeCode`, `VersionMin`, `VersionMax`, `Language`, `Attributes`, `Remove`, `ActionProperty`) VALUES (' + ($fields -join ', ') + ')'
            $view = $db.OpenView($sql); $view.Execute(); $view.Close()
        }
        $summary = $db.GetType().InvokeMember('SummaryInformation', $get, $null, $db, @(20))
        $packageCode = '{' + [Guid]::NewGuid().ToString().ToUpperInvariant() + '}'
        $summary.GetType().InvokeMember('Property', $set, $null, $summary, @(9, $packageCode)) | Out-Null
        $summary.Persist(); $db.Commit()
        [Runtime.InteropServices.Marshal]::FinalReleaseComObject($summary) | Out-Null
        [Runtime.InteropServices.Marshal]::FinalReleaseComObject($db) | Out-Null
        $view = $null; $row = $null; $db = $null; $summary = $null
        [GC]::Collect(); [GC]::WaitForPendingFinalizers()
        $msiProcess = Start-Process msiexec.exe -ArgumentList @('/i', "`"$downgradeMsi`"", '/qn', '/norestart', "INSTALLDIR=`"$installDir`"", '/L*v', "`"$testRoot/downgrade.log`"") -WindowStyle Hidden -PassThru
        if (-not $msiProcess.WaitForExit(180000)) { throw 'Downgrade probe timeout' }
        if ($msiProcess.ExitCode -ne 1603 -or -not (Select-String -LiteralPath (Join-Path $testRoot 'downgrade.log') -SimpleMatch 'A newer version of WeiSome is already installed.' -Quiet)) { throw 'Lower-version MSI was not rejected by the downgrade rule' }
        Write-Output 'PASS: lower versions are blocked'

    }

    # The same production launcher is tested from a different cwd and a Unicode data path.
    foreach ($name in @('JAVA_HOME', 'GRAALVM_HOME', 'NIK_HOME', 'CLASSPATH', 'JAVA_TOOL_OPTIONS', 'JDK_JAVA_OPTIONS')) { [Environment]::SetEnvironmentVariable($name, $null, 'Process') }
    $env:Path = "$env:SystemRoot\System32;$env:SystemRoot"
    $arguments = @("`"-Duser.home=$testHome`"", '-Dweisome.startup.training=true')
    $launcherProcess = Start-Process -FilePath (Join-Path $installDir 'WeiSome.exe') -ArgumentList $arguments -WorkingDirectory $root -WindowStyle Hidden -PassThru
    $deadline = [DateTime]::UtcNow.AddSeconds(40); $windowSeen = $false; $crtPaths = @()
    while (-not $launcherProcess.HasExited -and [DateTime]::UtcNow -lt $deadline) {
        foreach ($child in @(Get-Process -Name 'WeiSome-native' -ErrorAction SilentlyContinue)) {
            if ($child.Path -eq (Join-Path $installDir 'app/WeiSome-native.exe')) {
                if ($child.MainWindowHandle -ne 0) { $windowSeen = $true }
                try { $crtPaths += @($child.Modules | Where-Object { $_.ModuleName -match '^(msvcp140|vcruntime140|vcruntime140_1)\.dll$' } | ForEach-Object FileName) } catch { }
            }
        }
        Start-Sleep -Milliseconds 100
    }
    if (-not $launcherProcess.HasExited) { $launcherProcess.Kill($true); throw 'Packaged launcher timed out' }
    $launcherProcess.WaitForExit()
    if ($launcherProcess.ExitCode -ne 0 -or -not $windowSeen) { throw "Packaged native launch failed: $($launcherProcess.ExitCode), window=$windowSeen" }
    $crtPaths = @($crtPaths | Sort-Object -Unique)
    if ($crtPaths.Count -lt 3 -or @($crtPaths | Where-Object { -not $_.StartsWith($installDir) }).Count -gt 0) { throw 'Native app did not load bundled CRT libraries' }
    if (-not (Test-Path -LiteralPath (Join-Path $testHome '.skiko'))) { throw 'Unicode test home not used' }
    Write-Output 'PASS: GUI launcher, Unicode/space path, arbitrary cwd, isolated home and bundled CRT'
} catch {
    $testFailure = $_
} finally {
    # An unfinished MSI transaction must settle before another msiexec is started.
    $canUninstall = $true
    if ($null -ne $msiProcess) {
        try {
            if (-not $msiProcess.WaitForExit(180000)) { throw 'MSI transaction still running; automatic uninstall skipped' }
        } catch {
            $canUninstall = $false
            $cleanupErrors.Add($_.Exception.Message)
        }
    }
    if ($null -ne $launcherProcess) {
        try {
            if (-not $launcherProcess.HasExited) { $launcherProcess.Kill($true); $launcherProcess.WaitForExit() }
        } catch { $cleanupErrors.Add("Launcher cleanup failed: $($_.Exception.Message)") }
    }
    foreach ($cleanupCode in $testProductCodes) {
        if (-not $canUninstall) { break }
        try {
            $state = $installer.GetType().InvokeMember('ProductState', $get, $null, $installer, @($cleanupCode))
            if ($state -ge 0) {
                $cleanup = Start-Process msiexec.exe -ArgumentList @('/x', $cleanupCode, '/qn', '/norestart', '/L*v', "`"$testRoot/cleanup-$($cleanupCode.Trim('{}')).log`"") -WindowStyle Hidden -PassThru
                if (-not $cleanup.WaitForExit(180000)) {
                    $canUninstall = $false
                    throw "MSI cleanup timeout: $cleanupCode"
                }
                if ($cleanup.ExitCode -notin @(0, 3010)) { throw "MSI cleanup failed: $cleanupCode, exit=$($cleanup.ExitCode)" }
                $state = $installer.GetType().InvokeMember('ProductState', $get, $null, $installer, @($cleanupCode))
                if ($state -ne -1) { throw "Test product still registered: $cleanupCode, state=$state" }
            }
        } catch { $cleanupErrors.Add($_.Exception.Message) }
    }
    if ($Kind -eq 'msi' -and $testProductCodes.Count -gt 0 -and $canUninstall) {
        try {
            if (Test-Path -LiteralPath (Join-Path $testRoot '安装 目录/WeiSome.exe')) { throw 'Launcher remained after uninstall' }
        } catch { $cleanupErrors.Add($_.Exception.Message) }
    }
    # Verify protected files even when testing or uninstalling fails.
    foreach ($path in $protectedFiles.Keys) {
        try {
            if ((Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash.ToLowerInvariant() -ne $protectedFiles[$path]) { throw "Existing application changed during isolation tests: $path" }
        } catch { $cleanupErrors.Add($_.Exception.Message) }
    }
    try {
        if ((Get-FileHash -LiteralPath $marker -Algorithm SHA256).Hash -ne $markerHash) { throw 'User data marker changed' }
    } catch { $cleanupErrors.Add($_.Exception.Message) }
}
if ($null -ne $testFailure) {
    foreach ($message in $cleanupErrors) { Write-Warning $message -WarningAction Continue }
    throw $testFailure
}
if ($cleanupErrors.Count -gt 0) { throw ($cleanupErrors -join [Environment]::NewLine) }
if ($Kind -eq 'msi') { Write-Output 'PASS: uninstall removes application files and all test product registrations' }
if ($protectedFiles.Count -gt 0) { Write-Output "PASS: $($protectedFiles.Count) existing application files unchanged" }
Write-Output "PASS: user data preserved; evidence: $testRoot"
