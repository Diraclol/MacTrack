# MacTrack — project status

Accurate as of 2026-12-15. The short "where things stand" snapshot: what is built, what is in flight,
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

The Room database is at **schema v8** (SCHEMA-1..6 shipped: favourites, caffeine, barcode/emoji,
recipes, a dormant meal-type column, body fat). The TDEE engine uses Katch-McArdle when a body fat %
is set and Mifflin-St Jeor otherwise, and is unit-tested against a reference calculator.

The optional AI assistant is built: an opt-in chat tab (bring-your-own Gemini key, OpenAI-compatible
streaming client, key encrypted in the Android Keystore) that estimates macros from text or a food
photo and logs the result after review.

## In flight

Development checkpoint, 2026-12-15: the modern UI and editable queue are verified for the saved checkpoint.
UI-10 now has five Compose tests verified on an isolated Android 16 emulator against
that current UI. App and test APK builds pass, and all 53 JVM tests are green. Espresso was updated
from 3.5.1 to 3.7.0 to fix the removed `InputManager.getInstance` call in the test runtime.
The checkpoint includes the tests and compatibility fix. Follow [BACKLOG_WORKFLOW.md](BACKLOG_WORKFLOW.md)
for bounded slices and usage checks. Noodle v0.1.5 remains on hold under DEV-1 because its first loop
repeatedly launched empty schedulers and failed completion through the read-only backlog adapter.
The approved DEV-1 preflight slice now blocks launches and checks runtime state, process access,
reviewed manual configuration, and worker rules/setup/base. Fixture tests cover blocked execution
and permitted diagnostics. Bounded dispatch and completion remain unfinished, so the loop stays paused.

- **AI-4 (ingredient list -> recipe/meal).** The deterministic core and the preview/save flow are
  built; it still needs on-device testing with a real Gemini key. See
  [AI4_PLAN.md](AI4_PLAN.md).
- **UI-10 (automated tests).** Day-strip, totals-mode, and confirmed swipe-deletion coverage now passes
  on the emulator. The changes passed independent review and emulator verification.

## What is next

A matter of sequencing (see the backlog): instrumented UI tests, and — scheduled after the public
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
- **The ring composable is still duplicated** between the dashboard and the food-detail screen. The
  macro colour palette has already been extracted to `ui/theme/MacroColors`; fold the ring in next.

## Gotchas that have cost time

- New files must be `.kt`; a `.java` file containing Kotlin fails confusingly.
- Exactly one `composable("route")` per route in `MacTrackApp.kt` — duplicates have crept in before.
- Warnings (yellow) never block a build; only errors (red) do.
- A schema-mismatch crash names the offending column in logcat — that is the debugging entry point,
  never a reason to uninstall the app or add a destructive migration (either destroys the data).
