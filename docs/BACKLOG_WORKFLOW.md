# Backlog workflow

Use one small, buildable slice per iteration. Read `AGENTS.md`,
`docs/MACTRACK_STATE.md`, and the complete backlog entry before editing.

## Select and implement a slice

1. Run `git status --short --branch` and identify the starting commit.
2. Record the backlog ID, intended behavior, allowed files, and required checks.
3. Preserve unrelated changes. Use the main checkout for direct work unless an isolated
   checkout is needed. Any extra worktree must have a named owner and a removal plan.
4. Make one buildable change. Commit and push when the user authorizes it.

UI-10, UI-20, and UI-21 are complete at the saved checkpoint. Choose the next open
backlog entry rather than repeating those completed slices.

## Verify the result

1. Build with `./gradlew.bat :app:assembleDebug`.
2. Run `:app:testDebugUnitTest` when logic or shared test setup changes.
3. Build `:app:assembleDebugAndroidTest` and execute the affected instrumentation class
   when a change affects tested device behavior.
4. Select the emulator explicitly with `ANDROID_SERIAL`. Never uninstall the app or
   clear a personal device to make a test pass. Keep UI-test data isolated.
5. Inspect the actual XML reports. Compiling a test does not mean it passed on a device.
6. Review the diff and report changed behavior, checks, and any remaining limits.

## Repeatable UI check

Set `JAVA_HOME` for the current shell if needed, connect only the chosen emulator,
and run the verifier from the main checkout:

```powershell
./tools/verify-ui.ps1 -Serial emulator-5580 -ExpectedTests 5
```

Use `-Checkout '<path>'` for a separate checkout. `local.properties` must contain its SDK
path. Set `ExpectedTests` to the selected class's exact count. The verifier builds both
APKs, runs unit and device tests, checks failed/skipped/count results, and saves evidence
under that checkout's `build/verification/` directory.

## Retired orchestration

DEV-1 is retired at the user's request. No project launcher, provider routing, worker setup or
candidate patch is maintained. Use direct development and the standalone verifier above. Old
runtime state is retained only in ignored build archives; it is not an active configuration.

## Handoff

Save the current commit, dirty status, selected slice, checks and results, and next step.
Keep private working notes outside tracked project documentation.
