# Noodle v0.1.5 manual gates

This is a paused research artifact. The project launcher and provider setup are
removed. DEV-1 records the remaining work; no live dispatch is configured.

This candidate patch targets tag `v0.1.5`, tag object
`6cef89cc5e24f9427c4aa51392fb8f69ccf17d49`, peeled commit
`eaa1d5cce36f73e33e81d4855bb2fc47e33d0b24`.
Patch SHA256: `74751B2DC59B719CA763C890A25705C749F21D6CAA011036BE9CDC621CFD4BFB`.

The patch keeps auto and supervised paths unchanged. Manual preparation reads the
existing orders snapshot without promoting orders-next, injecting schedulers,
repairing orders, or persisting routing defaults. Exactly one non-scheduler order
with one execute stage is required. Pending active/adopted/review sessions block
dispatch globally. The shared spawn boundary rejects other candidates and retries;
scheduler/bootstrap direct entry points and runtime fallback are blocked.

Successful manual completion persists existing pending-review metadata before
checking commits, merging, advancing, calling backlog done, or cleaning worktrees.
Failure, including a failed session containing stage_yield, remains failure.
Explicit review controls remain available for a later operator decision.
Synthetic advance, requeue and respawn are blocked in manual mode.

Restart retains review entries, including entries whose order is missing, and does
not reset stale active stages, archive failed orders, or recover merging stages in
manual mode. Existing sessions may be observed/adopted. Stale states require an
operator decision. This patch does not authorize a live trial or authorize a live dispatch.

## Reproduce from MacTrack root (PowerShell)

Use a fresh destination if build/noodle-upstream already exists. Never reset or
delete an existing checkout to run these commands.

```powershell
git clone --branch v0.1.5 --depth 1 https://github.com/poteto/noodle.git build/noodle-upstream
git -C build/noodle-upstream rev-parse HEAD
# Must print eaa1d5cce36f73e33e81d4855bb2fc47e33d0b24
Get-FileHash tools/noodle/patches/v0.1.5-manual-gates.patch -Algorithm SHA256
git -C build/noodle-upstream apply --check ../../tools/noodle/patches/v0.1.5-manual-gates.patch
git -C build/noodle-upstream apply ../../tools/noodle/patches/v0.1.5-manual-gates.patch
Push-Location build/noodle-upstream
go test ./loop -run '^TestManual|^TestAutoMerge|^TestParkPendingReviewWritesFile$|^TestCycleStampsLoopStateWhenPaused$|^TestDispatchSessionFallsBackToProcess$' -count=1
go build ./loop
Pop-Location
```

Verified on Windows amd64, Go `go1.27.1`; module requires Go 1.25.0 or newer.
Dependencies were downloaded once to the normal Go cache. Focused tests then ran
in process with upstream mock runtimes and fake worktrees/adapters. No Codex or
Noodle CLI was launched. Initial test-first run failed because
`validateManualSnapshot` was undefined; final focused run passed (`ok .../loop
0.732s`). `go build ./loop` passed.

## Full CLI build

The missing upstream UI assets and the full patched CLI now build successfully.
From the patched source checkout, run:

```powershell
pnpm --package=pnpm@10.30.3 dlx pnpm --filter noodle-ui... install --frozen-lockfile
pnpm --package=pnpm@10.30.3 dlx pnpm --filter noodle-ui build
go build -o ../noodle-manual-gates.exe .
```

The filtered install uses upstream's pinned pnpm version and frozen lockfile.
No tracked upstream UI or dependency files changed. Vite produced genuine
`ui/dist/client` assets. The CLI embeds those assets.

Verified output is `build/noodle-manual-gates.exe` in MacTrack, built from
`build/noodle-gate-verification`. It is Windows amd64, 18,039,296 bytes.
SHA256 is `0A985E19058B32DF1DA76D2B5D87108D3CD15FE218BFECE169F09AF2B161E393`.
`go version -m` records upstream revision
`eaa1d5cce36f73e33e81d4855bb2fc47e33d0b24` with local modifications.

Logs are `build/noodle-ui-install.log`, `build/noodle-ui-build.log`, and
`build/noodle-cli-build.log`. The executable was inspected without being run.
It is not installed. The former project launcher is removed. No live trial has
run, and DEV-1 remains paused. Building the CLI does not authorize a dispatch.