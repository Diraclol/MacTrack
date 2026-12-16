param(
    [string]$Checkout = (Join-Path $PSScriptRoot '../..'),
    [Parameter(Mandatory)]
    [ValidatePattern('^emulator-\d+$')]
    [string]$Serial,
    [string]$TestClass = 'com.dirac.mactrack.ui.feature.today.TodayScreenTest',
    [Parameter(Mandatory)]
    [ValidateRange(1, 1000)]
    [int]$ExpectedTests
)

$ErrorActionPreference = 'Stop'
$checkoutRoot = (Resolve-Path -LiteralPath $Checkout).Path
$sdkProperty = Get-Content -LiteralPath (Join-Path $checkoutRoot 'local.properties') |
    Where-Object { $_ -match '^sdk\.dir=' } | Select-Object -First 1
if (!$sdkProperty) { throw 'Set sdk.dir in local.properties first.' }
$sdkRoot = $sdkProperty.Substring(8).Replace('\\', '\').Replace('\:', ':')
$adb = Join-Path $sdkRoot 'platform-tools/adb.exe'
$previousSerial = $env:ANDROID_SERIAL
$runStart = Get-Date
$evidence = Join-Path $checkoutRoot "build/verification/$($runStart.ToString('yyyyMMdd-HHmmss-fff'))"
New-Item -ItemType Directory -Path $evidence -Force | Out-Null
$reportRoot = Join-Path $checkoutRoot 'app/build/outputs/androidTest-results/connected'
$gradleExit = $null
$cases = @()
$outcome = 'failed'
$failureMessage = ''
$runOwnsReports = $false

Push-Location $checkoutRoot
try {
    $devices = @(& $adb devices | Where-Object { $_ -match '^\S+\s+(device|offline|unauthorized)\b' })
    if ($LASTEXITCODE -ne 0 -or $devices.Count -ne 1 -or $devices[0] -notmatch "^$([regex]::Escape($Serial))\s+device\b") {
        throw 'Connect only the selected emulator before running this check.'
    }
    $deviceState = & $adb -s $Serial get-state 2>&1
    if ($LASTEXITCODE -ne 0 -or $deviceState -notcontains 'device') {
        throw "Emulator $Serial is not connected."
    }
    $bootState = & $adb -s $Serial shell getprop sys.boot_completed
    if ($LASTEXITCODE -ne 0 -or "$bootState".Trim() -ne '1') {
        throw "Emulator $Serial has not finished booting."
    }
    $env:ANDROID_SERIAL = $Serial
    if (Test-Path -LiteralPath $reportRoot) {
        $resolvedReports = (Resolve-Path -LiteralPath $reportRoot).Path
        $allowedBuildRoot = [IO.Path]::GetFullPath((Join-Path $checkoutRoot 'app/build')) + [IO.Path]::DirectorySeparatorChar
        if (!$resolvedReports.StartsWith($allowedBuildRoot, [StringComparison]::OrdinalIgnoreCase)) {
            throw 'The report directory resolves outside this checkout build directory.'
        }
        Move-Item -LiteralPath $resolvedReports -Destination (Join-Path $evidence 'prior-results')
    }
    $runOwnsReports = $true
    & git diff --binary "--output=$(Join-Path $evidence 'tracked-changes.patch')"
    if ($LASTEXITCODE -ne 0) { throw 'Could not save the tracked diff before verification.' }
    & git status --short --branch | Set-Content -LiteralPath (Join-Path $evidence 'working-tree.txt')
    Copy-Item -LiteralPath $PSCommandPath -Destination (Join-Path $evidence 'verify-ui.ps1')
    Copy-Item -LiteralPath (Join-Path $checkoutRoot 'gradle/libs.versions.toml') -Destination $evidence
    $testSource = Join-Path $checkoutRoot "app/src/androidTest/java/$($TestClass.Replace('.', '/')).kt"
    if (Test-Path -LiteralPath $testSource) {
        Copy-Item -LiteralPath $testSource -Destination $evidence
    }
    $gradleArgs = @(
        ':app:assembleDebug', ':app:assembleDebugAndroidTest',
        ':app:testDebugUnitTest', ':app:connectedDebugAndroidTest',
        "-Pandroid.testInstrumentationRunnerArguments.class=$TestClass", '--console=plain'
    )
    & ./gradlew.bat @gradleArgs *> (Join-Path $evidence 'gradle.log')
    $gradleExit = $LASTEXITCODE
    Get-Content -LiteralPath (Join-Path $evidence 'gradle.log') -Tail 25
    if ($gradleExit -ne 0) { throw "Gradle failed with exit code $gradleExit. Evidence: $evidence" }

    $devicesAfter = @(& $adb devices | Where-Object { $_ -match '^\S+\s+(device|offline|unauthorized)\b' })
    if ($LASTEXITCODE -ne 0 -or $devicesAfter.Count -ne 1 -or $devicesAfter[0] -notmatch "^$([regex]::Escape($Serial))\s+device\b") {
        throw 'The connected device set changed during verification.'
    }
    $reports = @(Get-ChildItem -LiteralPath $reportRoot -Filter 'TEST-*.xml' -Recurse)
    $cases = @($reports | ForEach-Object {
        [xml]$report = Get-Content -LiteralPath $_.FullName -Raw
        $report.SelectNodes('//testcase') | Where-Object { $_.classname -eq $TestClass }
    })
    $failed = @($cases | Where-Object { $_.SelectNodes('failure|error|skipped').Count -gt 0 })
    if ($cases.Count -ne $ExpectedTests -or $failed.Count -ne 0) {
        throw "Expected $ExpectedTests passing tests; found $($cases.Count) tests and $($failed.Count) failures or skips. Evidence: $evidence"
    }
    $outcome = 'passed'
    Write-Output "VERIFIED $($cases.Count) instrumentation tests. Evidence: $evidence"
} catch {
    $failureMessage = $_.Exception.Message
    throw
} finally {
    try {
        if ($runOwnsReports -and (Test-Path -LiteralPath $reportRoot)) {
            Get-ChildItem -LiteralPath $reportRoot -Filter 'TEST-*.xml' -Recurse |
                Copy-Item -Destination $evidence
        }
        [ordered]@{
            status = $outcome
            failure = $failureMessage
            checkout = $checkoutRoot
            head = (& git rev-parse HEAD)
            serial = $Serial
            testClass = $TestClass
            tests = if ($cases.Count -gt 0) { $cases.Count } else { $null }
            expectedTests = $ExpectedTests
            gradleExit = $gradleExit
            started = $runStart.ToString('o')
            completed = (Get-Date).ToString('o')
        } | ConvertTo-Json | Set-Content -LiteralPath (Join-Path $evidence 'result.json')
    } finally {
        $env:ANDROID_SERIAL = $previousSerial
        Pop-Location
    }
}
