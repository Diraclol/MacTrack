# MacTrack — project status

Accurate as of 2026-12-26. The short "where things stand" snapshot: what is built, what is in flight,
and what is next. The full task list is in [BACKLOG.md](BACKLOG.md); the architecture and the reasoning
behind the design are in [ENGINEERING_SUMMARY.md](ENGINEERING_SUMMARY.md).

## Where it stands

The app is built and running on a real Pixel — a complete offline-first tracker:

- Onboarding + TDEE goal engine, goals with a reassess flow.
- Food logging: day view with hour blocks, macro pills and rings, a micronutrient box, a week strip
  with date navigation, drag-to-reorder between blocks, swipe-to-delete. Entries can be moved, pasted
  ("Now" button) or copied by day or hour to another date, and the last of these can be
  undone. Deletes are final.
- Recurring meals: a saved meal can repeat at an hour on chosen weekdays. It is only a suggestion in
  today's log until it is tapped.
- Three-source food search: the bundled Canadian Nutrient File (offline), custom foods, and Open Food
  Facts (branded, by name or barcode) with an offline fallback. "Fits what's left" suggests saved
  foods, meals and recipes for the remaining macros. A drink calculator covers alcohol.
- Custom foods, recipes, and meals with an ingredient picker.
- On-device barcode scanning (CameraX + ML Kit, offline; torch, gallery import).
- Trends and weight tracking (custom Canvas charts, a smoothed weight trend), a food-log calendar
  with a streak.
- Optional daily reminders to log food and to weigh in.
- JSON backup + import, light/dark themes, and a profile with a photo or emoji avatar.

The Room database is at **schema v10** (SCHEMA-1..6 shipped: favourites, caffeine, barcode/emoji,
recipes, a dormant meal-type column, body fat; PROF-1 adds an optional local name; v10 adds
`recurring_meals`). The TDEE engine uses Katch-McArdle when a body fat %
is set and Mifflin-St Jeor otherwise, and is unit-tested against a reference calculator.

The optional AI assistant is built: an opt-in chat tab (bring-your-own Gemini key, OpenAI-compatible
streaming client, key encrypted in the Android Keystore) that estimates macros from text or a food
photo and logs the result after review.

## Latest checkpoint

2026-12-26: PRs #24 to #36 are merged. The list is in [BACKLOG.md](BACKLOG.md) under Shipped.

- 199 JVM tests pass, and 132 Android tests pass on the emulator. The live Gemini tests were not run because
  they need an API key.
- The v9 to v10 upgrade was checked on an installed app on the emulator and on the Pixel 8a. Every
  existing row was unchanged.

## What is next

No feature is in progress. What is left:

- A visual check of the AI menu-photo controls on the Pixel ([AI1_PLAN.md](AI1_PLAN.md)).
- Signed APK releases, which are postponed.
- Accounts and a shared food database (ACCT-1, ACCT-2), planned for after the public release
  ([SUPABASE_PLAN.md](SUPABASE_PLAN.md)).

## Data model (the one load-bearing decision)

`meal_entries` rows are frozen nutrient snapshots plus provenance (source type / id / unit). The
snapshot keeps history immutable — editing or deleting a food never rewrites past logs — while the
provenance lets an entry be reopened, rescaled, and re-logged. A day is a query (`GROUP BY date`),
never a stored total. The full rationale is in [ENGINEERING_SUMMARY.md](ENGINEERING_SUMMARY.md).

## Known issues worth fixing when nearby

- **`DeleteFoodTest.kitchenTrashAsksForEveryType` timed out once** on the emulator while waiting for the
  dialog's message, then passed every later run. The cause is not known. Delete stays disabled until
  that message loads, so nothing can be deleted early.

## Gotchas that have cost time

- New files must be `.kt`; a `.java` file containing Kotlin fails confusingly.
- Exactly one `composable("route")` per route in `MacTrackApp.kt` — duplicates have crept in before.
- Warnings (yellow) never block a build; only errors (red) do.
- A schema-mismatch crash names the offending column in logcat — that is the debugging entry point,
  never a reason to uninstall the app or add a destructive migration (either destroys the data).
