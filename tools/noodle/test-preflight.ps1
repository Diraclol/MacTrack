$ErrorActionPreference = 'Stop'
$project = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
. (Join-Path $PSScriptRoot 'preflight.ps1') -ProjectRoot $project
$fixture = Join-Path ([IO.Path]::GetTempPath()) ('noodle-preflight-' + [guid]::NewGuid())
New-Item -ItemType Directory -Path (Join-Path $fixture '.noodle') -Force | Out-Null
Copy-Item (Join-Path $project '.noodle.toml') $fixture
function Assert-Finding([string]$pattern, [bool]$present = $true) {
    $result = @(Get-NoodlePreflight -ProjectRoot $fixture)
    if ([bool]($result -match $pattern) -ne $present) { throw "Unexpected findings for $pattern : $result" }
}
function Get-NoodleProcessInventory { @() }
Assert-Finding 'DEV-1 hold'
Assert-Finding 'Stale' $false
'{"loop_state":"stopped","active":[]}' | Set-Content (Join-Path $fixture '.noodle/status.json')
Assert-Finding 'Stale' $false
'{"loop_state":"running","active":["UI-10"]}' | Set-Content (Join-Path $fixture '.noodle/status.json')
Assert-Finding 'Stale'
function Get-NoodleProcessInventory { @([pscustomobject]@{ProcessId=123}) }
Assert-Finding 'Live Noodle'
function Get-NoodleProcessInventory { throw 'Denied' }
Assert-Finding 'Cannot inspect'
function Get-NoodleProcessInventory { @() }
'{' | Set-Content (Join-Path $fixture '.noodle/status.json')
Assert-Finding 'malformed'
'mode = broken' | Set-Content (Join-Path $fixture '.noodle.toml')
Assert-Finding 'configuration'
Move-Item (Join-Path $fixture '.noodle.toml') (Join-Path $fixture 'config.saved')
Assert-Finding 'configuration'
$result = @(Get-NoodlePreflight -ProjectRoot $project -WorkerPath $fixture -Base 'invalid-base')
if (!($result -match 'missing required') -or !($result -match 'does not match')) { throw 'Worker checks failed' }
$result = @(Get-NoodlePreflight -ProjectRoot $project -WorkerPath $project -Base 'HEAD')
if ($result -match 'missing required|does not match|Supply the expected') { throw 'Valid worker/base rejected' }
$result = @(Get-NoodlePreflight -ProjectRoot $project -WorkerPath $project)
if (!($result -match 'Supply the expected')) { throw 'Missing base accepted' }
$savedLog = $env:NOODLE_TEST_LOG
$savedStub = $env:NOODLE_TEST_STUB
$savedLauncher = $env:NOODLE_TEST_LAUNCHER
try {
    $stub = Join-Path $fixture 'stub.ps1'
    '$global:LASTEXITCODE = 0; Set-Content -LiteralPath $env:NOODLE_TEST_LOG -Value ($args -join " ")' | Set-Content $stub
    $env:NOODLE_TEST_LOG = Join-Path $fixture 'calls.txt'
    $env:NOODLE_TEST_STUB = $stub
    $env:NOODLE_TEST_LAUNCHER = Join-Path $PSScriptRoot 'noodle.ps1'
    $harness = Join-Path $fixture 'harness.ps1'
    @"
param([string]`$Mode)
function Test-Path {
    param([string]`$LiteralPath, [string]`$PathType)
    if (`$LiteralPath -eq (Join-Path `$HOME 'go/bin/noodle.exe')) { return `$false }
    if (`$PathType) { Microsoft.PowerShell.Management\Test-Path -LiteralPath `$LiteralPath -PathType `$PathType } else { Microsoft.PowerShell.Management\Test-Path -LiteralPath `$LiteralPath }
}
function Get-Command {
    param([string]`$Name, [string]`$CommandType, [string]`$ErrorAction)
    if (`$Name -eq 'noodle.exe') { return [pscustomobject]@{Source=`$env:NOODLE_TEST_STUB} }
    [pscustomobject]@{Source='fixture-command'}
}
& `$env:NOODLE_TEST_LAUNCHER `$Mode
exit `$LASTEXITCODE
"@ | Set-Content $harness
    & pwsh -NoProfile -File $harness start
    if ($LASTEXITCODE -eq 0 -or (Test-Path $env:NOODLE_TEST_LOG)) { throw 'Blocked launch invoked noodle or succeeded' }
    & pwsh -NoProfile -File $harness -Mode '--version'
    if ($LASTEXITCODE -ne 0 -or !(Test-Path $env:NOODLE_TEST_LOG)) { throw 'Diagnostic did not invoke stub' }
    Write-Output "Preflight checks passed. Disposable fixture retained at $fixture"

} finally {
    $env:NOODLE_TEST_LOG = $savedLog
    $env:NOODLE_TEST_STUB = $savedStub
    $env:NOODLE_TEST_LAUNCHER = $savedLauncher
}
