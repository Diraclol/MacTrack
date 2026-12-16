# Backlog workflow

Use one small, buildable slice per iteration. Preserve the existing UI work until its owner authorizes a commit.

## Select a slice

1. Read `AGENTS.md`, `CLAUDE.md`, `docs/MACTRACK_STATE.md`, and the complete backlog entry.
2. Record the backlog ID, observable behavior, starting commit, assigned checkout, allowed files, and required checks.
3. Run `git status --short --branch` in both the main checkout and the assigned checkout.
4. State which uncommitted dependencies the starting commit excludes. Never assume a worker sees the main checkout's changes.
5. Save the baseline diff before editing. Ask before committing, stashing, or merging.

UI-10 contains separate slices for day selection, totals modes, and swipe-to-delete. Leave UI-10 open until all three run successfully on a device.

## Execute and verify

1. Implement one slice. Keep production edits out of test-only slices unless an observed failure requires them.
2. Build with `./gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest`.
3. Run `./gradlew.bat :app:testDebugUnitTest` when logic or the shared test setup changes.
4. Run the selected instrumentation class on an explicitly selected emulator with `:app:connectedDebugAndroidTest`.
5. Inspect the XML results. A compiled test is pending until a device executes it.
6. For a visual change, capture the affected screen and inspect the image. Keep screenshots with that iteration's evidence.
7. Review the diff and compare the original work against its baseline. Record changed paths, commands, exit codes, and remaining checks.
8. Check usage before starting the next worker or slice. Stop at 2% remaining in either window and save a handoff.

Use `ANDROID_SERIAL` to select the emulator. Restore its previous value after the run. Never uninstall the app or clear a personal device to make a test pass. Use an isolated emulator and an in-memory database for UI tests.

## Parallel work

Give each writer a separate Git worktree under `C:/Users/Daniel N/.codex/worktrees/<name>/MacTrack` and a `codex/` branch. Attach that checkout to the chat. Keep one writer per checkout. Separate files alone do not isolate changes to shared state.

Run at most one implementation worker initially. A read-only investigation can overlap it when the result is needed. Share the emulator sequentially. Queue, Food Log, and Add Food changes often share state and should follow one another.

Each worker brief starts with the poteto-mode `worker.md` instruction. Include the goal, exact slice, checkout, base commit, allowed files, checks, and stop condition. Request a short report. Do not repeat broad repository discovery for every slice.

Use low reasoning for routine workers and medium for independent reviews, as approved for this workflow. Escalate a difficult bug explicitly. Keep the configured model until a comparison shows a useful reason to change it.

## Repeatable UI check

Set `JAVA_HOME` to the installed JDK, then run the check from the main checkout:

```powershell
$env:JAVA_HOME = 'C:/Users/Daniel N/.gradle/jdks/eclipse_adoptium-21-amd64-windows.2'
./tools/noodle/verify-ui.ps1 -Checkout '<assigned checkout>' -Serial emulator-5580 -ExpectedTests 5
```

Set `ExpectedTests` to the selected class's exact test count. The script requires a booted emulator and no other connected devices. It archives prior reports, builds both APKs, runs unit and device tests, and rejects missing, failed, skipped, or incorrectly counted results. Each run saves its log, result summary, and available XML evidence in that checkout's `build/verification/` directory. Before Gradle runs, the script also saves the tracked diff, dirty status, test source, version catalog, and verifier. Other untracked source dependencies stay in the checkout and must be preserved too.

## Noodle hold

The first v0.1.5 run produced the day-strip test, but its loop repeatedly launched empty scheduler sessions. Completion also called the read-only backlog adapter with an unsupported positional ID and exited with an error.

Keep manual mode. Do not restart the loop until a bounded trial proves that it dispatches only the selected stage, waits for review, and leaves the main checkout and backlog untouched. Do not hide completion errors with a successful no-op adapter. Direct, supervised steps can continue while Noodle is on hold.

The launcher blocks execution during this hold. It permits exact diagnostic commands such as
`--version`, `skills list`, `status`, `schema mise`, and `schema orders`.
`status` reads persisted state and does not prove that a process is running.

Run the read-only launch preflight before preparing a future dispatch:

```powershell
./tools/noodle/preflight.ps1 -ProjectRoot . -WorkerPath '<assigned checkout>' -Base '<approved commit>'
```

The preflight reports stale runtime state, process-inspection failures, unreviewed configuration,
and missing worker rules or setup. Copy the ignored `AGENTS.md` and `CLAUDE.md` into every worker
checkout. The preflight never repairs runtime state or changes Git. It exits nonzero while the
DEV-1 hold remains, even when all other checks pass. Run its fixture tests with
`pwsh -NoProfile -File tools/noodle/test-preflight.ps1`.

## Handoff

Save the current commit, each checkout's dirty status, selected slice, changed files, test results, emulator serial, next command, and usage remaining. Keep the detailed decision trail in `.audit/backlog-workflow.tsv`. Do not mark a partial backlog entry done.
