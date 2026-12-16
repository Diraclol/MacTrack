---
name: execute
description: Implement and verify one selected MacTrack backlog item in an assigned worktree.
schedule: "When a manually approved MacTrack order has an execute stage."
---

# Execute one MacTrack change

Read `AGENTS.md`, `CLAUDE.md`, `docs/MACTRACK_STATE.md`, and the full selected
`docs/BACKLOG.md` entry. Work in the assigned worktree. Implement one buildable
step and preserve the repository's Room migration and bundled CNF database rules.

The worker checkout must receive the ignored `AGENTS.md` and `CLAUDE.md` from
the main checkout before dispatch. Never assume a commit includes local rules.

From Windows, run `./gradlew.bat :app:assembleDebug`. For logic changes, also run
`./gradlew.bat :app:testDebugUnitTest`. Report command results and any remaining
device checks. Leave backlog status updates to project review and wait for
explicit authorization before committing.
