---
name: noodle
description: Inspect MacTrack's Noodle setup, backlog adapter, and available task types.
---

# Noodle for MacTrack

From the repository root, run `./tools/noodle/noodle.ps1 --version`,
`./tools/noodle/noodle.ps1 skills list`, or `./tools/noodle/noodle.ps1 status`.
The Windows launcher makes Git's `sh.exe` and the installed Codex CLI
available to Noodle for that process. Use `schema mise` and `schema orders`
through the same launcher for the installed version's contracts.

MacTrack uses manual mode and Codex. Keep manual mode unless the user asks
to change it, and start the loop only on explicit request.

The adapter reads the coded checklist entries in `docs/BACKLOG.md`. Maintain
that file directly during project review. Use
`pwsh -NoProfile -File tools/noodle/backlog.ps1 -Action sync` to preview the
records without starting the loop. For background and sequencing, read
`docs/MACTRACK_STATE.md` and `CLAUDE.md`.

Noodle's generated project state lives under `.noodle/`.
