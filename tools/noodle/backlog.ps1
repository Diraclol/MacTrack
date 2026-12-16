param(
    [Parameter(Mandatory)]
    [ValidateSet('sync', 'add', 'edit', 'done')]
    [string]$Action
)

$ErrorActionPreference = 'Stop'
if ($Action -ne 'sync') {
    throw 'MacTrack uses a read-only backlog adapter. Update docs/BACKLOG.md during project review.'
}

$backlog = Join-Path $PSScriptRoot '../../docs/BACKLOG.md'
$section = ''
$subsection = ''
$seen = [System.Collections.Generic.HashSet[string]]::new([System.StringComparer]::OrdinalIgnoreCase)
$items = foreach ($line in Get-Content -Encoding utf8 -LiteralPath $backlog) {
    if ($line -match '^##\s+(?<heading>.+)$') {
        $section = $Matches.heading.Trim()
        $subsection = ''
        continue
    }
    if ($line -match '^###\s+(?<heading>.+)$') {
        $subsection = $Matches.heading.Trim()
        continue
    }
    if ($line -notmatch '^\s*-\s+\[(?<mark>[ xX~])\]\s+\*\*(?<id>[A-Z][A-Z0-9]*(?:-[A-Z0-9]+)*-\d+):\s*(?<title>.+?)\*\*') {
        continue
    }

    $id = $Matches.id
    $title = $Matches.title.Trim()
    $mark = $Matches.mark
    if (!$seen.Add($id)) {
        throw "Duplicate MacTrack backlog ID: $id"
    }
    $status = switch ($mark) {
        'x' { 'done' }
        '~' { 'in_progress' }
        default { if ($section -eq 'Open') { 'open' } else { 'blocked' } }
    }
    [ordered]@{
        id = $id
        title = $title
        status = $status
        section = if ($subsection) { "$section / $subsection" } else { $section }
    }
}
foreach ($item in $items) {
    ConvertTo-Json -InputObject $item -Compress
}
