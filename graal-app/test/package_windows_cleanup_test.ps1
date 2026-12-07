#Requires -Version 7.0
<# Exercises the smoke test's actual failure/cleanup block with simulated processes; never invokes MSI. #>
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
$source = Get-Content -LiteralPath (Join-Path $PSScriptRoot 'package_windows_smoke.ps1') -Encoding UTF8 -Raw
$tokens = $null; $errors = $null
$ast = [Management.Automation.Language.Parser]::ParseInput($source, [ref]$tokens, [ref]$errors)
if ($errors.Count) { throw ($errors -join [Environment]::NewLine) }
$outerTry = @($ast.EndBlock.Statements | Where-Object { $_ -is [Management.Automation.Language.TryStatementAst] })[0]
foreach ($code in @('oldCode', 'newCode', 'lowerCode')) {
    if (-not $source.Contains('$testProductCodes.Add($' + $code + ')')) { throw "Missing tracked product: $code" }
}
$exercise = [scriptblock]::Create("try { if (`$scenario -in @('primary', 'primaryexit')) { throw 'Original test failure' } } " +
    $outerTry.CatchClauses[0].Extent.Text + ' finally ' + $outerTry.Finally.Extent.Text +
    $source.Substring($outerTry.Extent.EndOffset))

<# /** Returns a simulated installer process and records only isolated uninstall requests. */ #>
function Start-Process {
    param($FilePath, $ArgumentList, $WindowStyle, [switch]$PassThru)
    if ($FilePath -ne 'msiexec.exe' -or $ArgumentList[0] -ne '/x' -or $ArgumentList[1] -notin $testProductCodes) { throw 'Unexpected process request' }
    $script:attempted.Add($ArgumentList[1])
    if ($scenario -notin @('exit', 'primaryexit', 'timeout', 'registered')) { $script:states[$ArgumentList[1]] = -1 }
    $result = [pscustomobject]@{ ExitCode = $(if ($scenario -in @('exit', 'primaryexit')) { 1603 } else { 0 }) }
    $result | Add-Member ScriptMethod WaitForExit { param($milliseconds) return $scenario -ne 'timeout' }
    return $result
}

<# /** Records integrity checks without reading or changing the real installation. */ #>
function Get-FileHash {
    param($LiteralPath, $Algorithm)
    $script:checked.Add($LiteralPath)
    if ($scenario -eq 'integrity' -and $LiteralPath -eq 'protected') { throw 'Protected file missing' }
    return [pscustomobject]@{ Hash = 'abc' }
}

<# /** Simulates an absent launcher without accessing any installation directory. */ #>
function Test-Path { param($LiteralPath) return $false }

foreach ($scenario in @('success', 'primary', 'primaryexit', 'exit', 'timeout', 'pending', 'registered', 'integrity')) {
    $Kind = 'msi'; $testRoot = $PSScriptRoot
    $testProductCodes = [Collections.Generic.List[string]]::new()
    foreach ($code in @('old', 'new', 'lower')) { $testProductCodes.Add($code) }
    $script:states = @{ old = 5; new = 5; lower = 5 }
    $script:attempted = [Collections.Generic.List[string]]::new()
    $script:checked = [Collections.Generic.List[string]]::new()
    $fakeType = [pscustomobject]@{}
    $fakeType | Add-Member ScriptMethod InvokeMember { param($name, $flags, $binder, $target, $arguments) return $script:states[$arguments[0]] }
    $installer = [pscustomobject]@{}
    $installer | Add-Member ScriptMethod GetType { return $fakeType } -Force
    $get = [Reflection.BindingFlags]::GetProperty
    $msiProcess = $null; $launcherProcess = $null; $testFailure = $null
    if ($scenario -eq 'pending') {
        $msiProcess = [pscustomobject]@{}
        $msiProcess | Add-Member ScriptMethod WaitForExit { param($milliseconds) return $false }
    }
    $cleanupErrors = [Collections.Generic.List[string]]::new()
    $protectedFiles = @{ protected = 'abc' }; $marker = 'marker'; $markerHash = 'abc'
    $failure = $null
    try { . $exercise | Out-Null } catch { $failure = $_.Exception.Message }
    $expected = switch ($scenario) {
        success { $null }
        primary { 'Original test failure' }
        primaryexit { 'Original test failure' }
        exit { 'MSI cleanup failed' }
        timeout { 'MSI cleanup timeout' }
        pending { 'MSI transaction still running' }
        registered { 'Test product still registered' }
        integrity { 'Protected file missing' }
    }
    if (($null -eq $expected -and $null -ne $failure) -or ($null -ne $expected -and ($null -eq $failure -or -not $failure.Contains($expected)))) { throw "Unexpected result for ${scenario}: $failure" }
    $expectedCount = if ($scenario -eq 'pending') { 0 } elseif ($scenario -eq 'timeout') { 1 } else { 3 }
    if ($attempted.Count -ne $expectedCount) { throw "Incorrect uninstall coverage: $scenario" }
    if ($expectedCount -eq 3 -and $attempted[2] -ne 'lower') { throw 'Downgrade product was missed' }
    if ('protected' -notin $checked -or 'marker' -notin $checked) { throw "Integrity checks were skipped: $scenario" }
    Write-Output "PASS: $scenario"
}
