# MacTrack — project status

Accurate as of 2026-12-16. The short "where things stand" snapshot: what is built, what is in flight,
and what is next. The full task list is in [BACKLOG.md](BACKLOG.md); the architecture and the reasoning
behind the design are in [ENGINEERING_SUMMARY.md](ENGINEERING_SUMMARY.md).

## Where it stands

The app is built and running on a real Pixel — a complete offline-first tracker:

- Onboarding + TDEE goal engine, goals with a reassess flow.
- Food logging: day view with hour blocks, macro pills and rings, a micronutrient box, a week strip
  with date navigation, drag-to-reorder between blocks, swipe-to-delete.
- Three-source food search: the bundled Canadian Nutrient File (offline), custom foods, and Open Food
  Facts (branded, by name or barcode) with an offline fallback.
- Custom foods, recipes, and meals with an ingredient picker.
- On-device barcode scanning (CameraX + ML Kit, offline; torch, gallery import).
- Trends and weight tracking (custom Canvas charts), a food-log calendar with a streak.
- JSON backup + import, light/dark themes, and a profile with a photo or emoji avatar.

The Room database is at **schema v9** (SCHEMA-1..6 shipped: favourites, caffeine, barcode/emoji,
recipes, a dormant meal-type column, body fat; PROF-1 adds an optional local name). The TDEE engine uses Katch-McArdle when a body fat %
is set and Mifflin-St Jeor otherwise, and is unit-tested against a reference calculator.

The optional AI assistant is built: an opt-in chat tab (bring-your-own Gemini key, OpenAI-compatible
streaming client, key encrypted in the Android Keystore) that estimates macros from text or a food
photo and logs the result after review.

## In flight

Development checkpoint, 2026-12-15: the modern UI and editable queue are verified.
Five Food Log Compose tests passed on an isolated Android 16 emulator at the saved
checkpoint. App and test APK builds passed, and all 53 JVM tests were green. Espresso
3.7.0 resolves the removed `InputManager.getInstance` call in that test runtime.

Tooling cleanup, 2026-12-16: the local orchestration launcher, provider configuration,
adapter, preflight, and worker skills are removed. The temporary worker checkouts have
no unique commits; their dirty source was exported before retiring them. Continue
direct development using [BACKLOG_WORKFLOW.md](BACKLOG_WORKFLOW.md) and the standalone
`tools/verify-ui.ps1` verifier. No production app source or schema changed in this cleanup.

DEV-1 is retired at the user's request (2026-12-16). Remaining tracked orchestration research
patches are removed. Local runtime state is archived under ignored build artifacts. No launcher,
provider routing, worker skill setup or orchestration follow-up remains active.

- **AI-4 (ingredient list -> recipe/meal) is verified.** Two live Gemini 3.5 Flash-Lite
  emulator UI tests pass for recipe/meal preview and confirmed saving. Six offline integration
  tests cover parsing, totals, saved foods/CNF resolution and persistence. Non-finite quantities
  are rejected. Neon remains quota-blocked for the tested project. See [AI4_PLAN.md](AI4_PLAN.md).
- **UI-10 (automated tests).** Day-strip, totals-mode, and confirmed swipe-deletion coverage now passes
  on the emulator. The changes passed independent review and emulator verification.

## What is next

PROF-1 implemented, 2026-12-16: onboarding requests an optional name; Profile displays it and
lets it be edited or cleared. The additive v8 -> v9 migration preserves existing profiles.
Names survive goal reassessment and JSON backups; older backups without names remain supported.
Debug/test APK builds, all 53 JVM tests, and six emulator tests pass (including the migration
and backup regression). Profile names were installed on the Pixel 8a and visually approved.

PROF-3 implemented, 2026-12-16: onboarding starts with an account choice. Create an account
shows a coming-soon dialog; continue without an account opens the existing local setup.
The debug build and two isolated emulator interaction tests pass. Existing users skip onboarding.
Emulator visual review approved; welcome screen now respects system-bar insets.

REL-2 header branding is implemented in the shared heading for Dashboard, More, AI and onboarding,
as requested. The existing mark keeps its built-in padding and uses the theme accent. Debug build
passes; Pixel visual review is approved. Back-button headers are unchanged.

UI-22 shared ring drawing and SEARCH-3 OFF request pacing are complete. All 57 JVM tests pass,
including cancellation and separate search/product budgets. Barcode-source research (RESEARCH-2)
keeps OFF primary and identifies USDA as an optional future candidate; no new provider is integrated.
The combined checkpoint passes 57 JVM tests and 14 offline emulator tests, with no failures or
skips; XML evidence is under `build/verification/checkpoint-20261216/results/`.
AI-3 is complete at the user’s request: read-only food search, OFF barcode lookup and selected-day
goals/totals now use real function calls. Nine tool regressions and three live Gemini UI tests
pass, alongside 57 JVM tests. Privacy disclosures are updated. See [AI3_PLAN.md](AI3_PLAN.md).
AI-1 photo-weight and menu workflows are built. Menu photos require a fresh Cutting/Bulking
choice and yield advisory replies without log/save actions. All 65 JVM tests, 15 offline emulator
tests and two live synthetic-menu trials pass. One real Nutrition5k fruit-photo trial also passed;
see [comparison](validation/AI1_REAL_FOOD.md). Range-aware nutrition review and menu-control visual
review remain; see [AI1_PLAN.md](AI1_PLAN.md). Accounts and localisation remain deferred. AI-4 is complete with
the free Gemini 3.5 Flash-Lite model; Neon can be evaluated when project quota is available. Instrumented Food Log coverage is complete. Scheduled after the public
release — accounts, roles, a shared food database, and cloud sync on Supabase
([SUPABASE_PLAN.md](SUPABASE_PLAN.md)). iOS (Compose Multiplatform) and French localisation are later
feature branches.

## Data model (the one load-bearing decision)

`meal_entries` rows are frozen nutrient snapshots plus provenance (source type / id / unit). The
snapshot keeps history immutable — editing or deleting a food never rewrites past logs — while the
provenance lets an entry be reopened, rescaled, and re-logged. A day is a query (`GROUP BY date`),
never a stored total. The full rationale is in [ENGINEERING_SUMMARY.md](ENGINEERING_SUMMARY.md).

## Known issues worth fixing when nearby

- **Historical Food Log goals are fixed (UI-21).** The selected day uses the latest goal
  created before the next local day's start. The goal refreshes on day changes. A midnight-boundary
  emulator regression passes with all five Food Log tests and 53 JVM tests. Existing latest-goal
  callers outside the Food Log retain their behavior. No schema change was needed.
- **Edit-sheet first input is fixed (UI-20).** It now uses the same replacement flag as
  Add Food and the queue. The emulator regression covers replacing `1.25` with `2` and saving the
  correctly scaled calories. All five Food Log tests and 53 JVM tests pass.
- **Repeated ring drawing is consolidated (UI-22).** Food Log, food detail and food editor share
  `ui/common/NutrientRing`. The dashboard already uses other visuals; the previous duplication
  note was stale. All five Food Log emulator tests pass after extraction.

## Gotchas that have cost time

- New files must be `.kt`; a `.java` file containing Kotlin fails confusingly.
- Exactly one `composable("route")` per route in `MacTrackApp.kt` — duplicates have crept in before.
- Warnings (yellow) never block a build; only errors (red) do.
- A schema-mismatch crash names the offending column in logcat — that is the debugging entry point,
  never a reason to uninstall the app or add a destructive migration (either destroys the data).
