$ErrorActionPreference = 'Stop'

$projectRoot = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '../..')).Path
$diagnostic = ($args.Count -eq 1 -and $args[0] -in @('--version','version','--help','help','-h','status')) -or
    ($args.Count -eq 2 -and (($args[0] -eq 'skills' -and $args[1] -eq 'list') -or ($args[0] -eq 'schema' -and $args[1] -in @('mise','orders'))))
if (!$diagnostic) {
    & (Join-Path $PSScriptRoot 'preflight.ps1') -ProjectRoot $projectRoot
    exit 1
}
$noodlePath = Join-Path $HOME 'go/bin/noodle.exe'
if (!(Test-Path -LiteralPath $noodlePath -PathType Leaf)) {
    $noodle = Get-Command noodle.exe -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1
    $noodlePath = $noodle.Source
}
if (!$noodlePath -or !(Test-Path -LiteralPath $noodlePath -PathType Leaf)) {
    throw 'Noodle is missing. Add noodle.exe to PATH or install it in your user Go bin directory.'
}

$originalPath = $env:Path
try {
    if (!(Get-Command sh.exe -CommandType Application -ErrorAction SilentlyContinue)) {
        $gitShell = Join-Path $env:ProgramFiles 'Git/usr/bin/sh.exe'
        if (!(Test-Path -LiteralPath $gitShell -PathType Leaf)) {
            throw 'Noodle v0.1.5 needs sh on PATH for backlog adapters. Git for Windows provides sh.exe.'
        }
        $env:Path = "$(Split-Path -Parent $gitShell);$env:Path"
    }
    if (!(Get-Command codex.exe -CommandType Application -ErrorAction SilentlyContinue)) {
        $codexBin = Join-Path $env:LOCALAPPDATA 'Programs/OpenAI/Codex/bin'
        if (Test-Path -LiteralPath (Join-Path $codexBin 'codex.exe') -PathType Leaf) {
            $env:Path = "$codexBin;$env:Path"
        }
    }
    & $noodlePath --project-dir $projectRoot @args
    $noodleExitCode = $LASTEXITCODE
} finally {
    $env:Path = $originalPath
}
exit $noodleExitCode
