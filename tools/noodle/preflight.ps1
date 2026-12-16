param([Parameter(Mandatory)][string]$ProjectRoot, [string]$WorkerPath, [string]$Base)
function Get-NoodleProcessInventory { @(Get-CimInstance Win32_Process -Filter "Name = 'noodle.exe'" -ErrorAction Stop) }
function Get-NoodlePreflight {
    param([string]$ProjectRoot, [string]$WorkerPath, [string]$Base)
    $findings = [System.Collections.Generic.List[string]]::new()
    try { $root = (Resolve-Path -LiteralPath $ProjectRoot -ErrorAction Stop).Path }
    catch { return @('Project root is missing or unreadable.') }
    $processes = @()
    $inspected = $false
    try {
        $processes = @(Get-NoodleProcessInventory)
        $inspected = $true
        foreach ($process in $processes) { $findings.Add("Live Noodle process $($process.ProcessId): project association cannot be verified safely. Stop it manually and rerun preflight.") }
    } catch { $findings.Add('Cannot inspect Noodle processes. Restore process-inspection access and rerun preflight.') }
    $statusPath = Join-Path $root '.noodle/status.json'
    if (Test-Path -LiteralPath $statusPath) {
        try {
            $status = Get-Content -Raw -LiteralPath $statusPath -ErrorAction Stop | ConvertFrom-Json -ErrorAction Stop
            if (!$status -or !$status.PSObject.Properties['loop_state'] -or !$status.PSObject.Properties['active'] -or $status.loop_state -notin @('running','stopped','idle','paused') -or $status.active -isnot [array]) { throw 'Invalid status shape' }
            if ($inspected -and !$processes.Count -and ($status.loop_state -eq 'running' -or @($status.active).Count -gt 0)) { $findings.Add('Stale status claims running or active work without a live Noodle process. Review .noodle/status.json manually; preflight will not repair it.') }
        } catch { $findings.Add('Runtime status is malformed or unreadable. Review .noodle/status.json manually.') }
    }
    try {
        $config = Get-Content -Raw -LiteralPath (Join-Path $root '.noodle.toml') -ErrorAction Stop
        $expected = @"
mode = "manual"

[routing.defaults]
provider = "codex"
model = "gpt-6.2-sol"

[skills]
paths = [".agents/skills"]

[adapters.backlog.scripts]
sync = "pwsh -NoProfile -File tools/noodle/backlog.ps1 -Action sync"
add = "pwsh -NoProfile -File tools/noodle/backlog.ps1 -Action add"
edit = "pwsh -NoProfile -File tools/noodle/backlog.ps1 -Action edit"
done = "pwsh -NoProfile -File tools/noodle/backlog.ps1 -Action done"
"@
        if (($config -replace "`r",'').Trim() -cne $expected.Trim()) { throw 'Unreviewed configuration' }
    } catch { $findings.Add('Missing, malformed, or unreviewed .noodle.toml. Restore the reviewed manual configuration.') }
    if ($WorkerPath) {
        foreach ($file in @('AGENTS.md','CLAUDE.md','docs/MACTRACK_STATE.md','docs/BACKLOG.md','.noodle.toml','.agents/skills/execute/SKILL.md','.agents/skills/noodle/SKILL.md','.agents/skills/schedule/SKILL.md','tools/noodle/backlog.ps1','tools/noodle/noodle.ps1','tools/noodle/preflight.ps1')) {
            if (!(Test-Path -LiteralPath (Join-Path $WorkerPath $file) -PathType Leaf)) { $findings.Add("Worker is missing required rules/setup: $file") }
        }
        if (!$Base) { $findings.Add('Supply the expected worker base revision with -Base.') }
        else {
            $head = & git -C $WorkerPath rev-parse HEAD 2>$null
            $headOk = $LASTEXITCODE -eq 0
            $expectedBase = & git -C $root rev-parse --verify "$Base^{commit}" 2>$null
            if (!$headOk -or $LASTEXITCODE -ne 0 -or $head -ne $expectedBase) { $findings.Add('Worker HEAD does not match the expected base. Prepare the correct isolated worker before execution.') }
        }
    } elseif ($Base) { $findings.Add('A base revision requires an explicit -WorkerPath.') }
    $findings.Add('DEV-1 hold: bounded dispatch and reviewed completion are not implemented. The backlog adapter remains read-only; execution is disabled.')
    return $findings.ToArray()
}
if ($MyInvocation.InvocationName -ne '.') {
    $findings = @(Get-NoodlePreflight -ProjectRoot $ProjectRoot -WorkerPath $WorkerPath -Base $Base)
    foreach ($finding in $findings) { Write-Output "BLOCKED: $finding" }
    if ($findings.Count) { exit 1 }
    exit 0
}
