# AGENTS.md — MacTrack

Read this before touching anything. `docs/MACTRACK_STATE.md` has the current position,
the data-model rationale, and the ordered task queue including the exact next task.

## What this is

Local-first Android calorie and macro tracker. Kotlin, Jetpack Compose, Room. Offline,
single user, no backend, no account. Ships the Canadian Nutrient File as a bundled
read-only SQLite asset (the "Common" food source). Visual and interaction target is
MacroFactor. Package root `com.dirac.mactrack`. Repo github.com/Diraclol/MacTrack (private).

The developer (Dirac) is a beginner Kotlin dev on Windows using Android Studio, testing on
a real Pixel and an emulator.

## How to work here

- **One small buildable step at a time.** Make the change, build it, report, stop. Do not
  stack several features into one turn — that hides which change broke what.
- After each step, say what you changed and why, in plain language. Dirac is learning
  Kotlin and reads the diffs.
- Build after every step. Never hand back code you have not compiled.
- Commit at each working checkpoint, and say what the commit message is.
- No emojis in output.
- When something is a design decision rather than an implementation detail (storage
  shape, sync model, what a screen should show), stop and ask rather than picking.

## Commands

```
./gradlew :app:assembleDebug        # build
./gradlew :app:testDebugUnitTest    # unit tests — the calc engine tests must stay green
./gradlew :app:installDebug         # install over the existing app (never uninstall to fix a DB error)
adb logcat                          # device logs; the Pixel is the real test device
```

## Hard rules — violating these loses user data or breaks the build

1. **Never add `fallbackToDestructiveMigration()`.** Not to fix a schema mismatch, not
   "temporarily", not in a comment as a suggestion. It silently wipes the food log. A
   schema mismatch means the entity and the migration SQL disagree; fix the disagreement.
2. **Never bump `@Database(version = N)` without a real migration.** Add a
   `Migration(N-1, N)` to `data/Migrations.kt`, register it in `MacTrackApplication`'s
   `databaseBuilder`, build so KSP regenerates `app/schemas/.../N.json`, and commit that
   JSON. Migrations are cumulative: 1 to 2, then 2 to 3, never rewrite an old one.
3. **Column defaults must match on both sides.** If a migration adds a `NOT NULL` column
   with a SQL `DEFAULT`, the entity field needs the matching
   `@ColumnInfo(defaultValue = "...")` or Room's startup validation throws.
4. **Never regenerate, modify, or delete `app/src/main/assets/cnf.db`.** It is a
   pre-built 2 MB asset. Adding more micronutrients means rebuilding it from the CNF
   source CSVs, which is a deliberate, separate project — not a side effect of a task.
5. **Never upgrade Kotlin, AGP, Compose, Room, KSP, or Gradle versions without asking.**
   The current combination works. Version drift has cost days before.
6. **New files must be `.kt`.** A `.java` file with Kotlin in it fails in confusing ways.
7. **Exactly one `composable("route")` per route** in `ui/navigation/MacTrackApp.kt`.
   Duplicates have crept in before and are hard to spot.

## Architecture conventions — imitate the existing code

- **Manual DI.** `MacTrackApplication` holds every repository as a `lazy val`. No Hilt,
  no Koin.
- **ViewModels** are built with `viewModelFactory { initializer { ... } }` using
  `APPLICATION_KEY`, exposed as a `companion object { val Factory }`.
- **Data flow.** Repositories expose Room `Flow`s. ViewModels expose `StateFlow` via
  `stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), initial)`. Screens
  `collectAsState()`.
- **Navigation.** Screens take lambdas (`onBack`, `onOpenX`, `onLogged`) and never a
  `NavController`. All wiring lives in the single `NavHost` in `MacTrackApp.kt`.
- **Pushed screens** show `ui/common/BackBar(title, onBack, modifier)` at the top.
- **Bottom nav** is a stock Material `NavigationBar` in `ui/navigation/MacTrackApp.kt`.
  It has three fixed tabs (Dashboard, Food Log, More) plus the AI (BYOK food estimation)
  tab, which the user turns on or off in settings. It is hidden on pushed screens and
  while the keyboard is open, driven by `showBottomBar`.
- **Quick add** lives only in `QuickAddTab` in `UnifiedSearchScreen.kt`. The unused
  `QuickAddScreen.kt` and `QuickAddViewModel.kt` were removed at Daniel's request.
- **Food sources** all map into `data/food/FoodModels.kt`: `Nutrients`, `PortionUnit`,
  `FoodDetail`, with mappers `cnfFoodDetail`, `foodItemDetail`, `mealEntryDetail`, and
  `stagePortion(amount, unit)`. A new source means a new mapper, not a new detail screen.
- **Number pad** is `ui/common/NumberPad.kt`, shared by the food detail screen and the
  log-entry edit sheet. It is stateless: value in, `onValueChange` out, `PadAction`s for
  the bottom row. Caps typed input at two decimals.
- **Cart** is in-memory only (`data/cart/Cart.kt`), never persisted.

## Data model rules

`meal_entries` rows are **snapshots plus provenance**, and both halves matter:

- The nutrient columns are already scaled and frozen at log time. Never recompute a
  historical row from its food. Editing a custom food must not change past logs.
- `sourceType`, `sourceId`, `unitLabel` say where the food came from, so an entry can be
  reopened, re-logged, and analysed. Every new row must set them. `sourceId` holds the
  exact id `FoodDetailViewModel.load(source, id)` accepts.
- `cnf.db` is opened outside Room, so you **cannot** join `meal_entries` to `cnf_food`.
  Do not propose a schema that requires it.
- A day is a query, not a record. Never add a daily-totals table or cache. Aggregate with
  SQL (`GROUP BY date`) when a screen needs periods.
- Rescaling or editing an entry rewrites the same row id and stamps `updatedAt`.

## Git

- Commit per working step. Never bundle unrelated changes.
- `app/schemas/` is tracked. `.idea/` is not.
- Dirac is on PowerShell, where a pasted multi-line `-m "..."` string gets mangled. Use
  separate flags: `git commit -m "subject" -m "body"`.
- Don't `--amend` or force-push without saying so explicitly first.

## What you cannot do

You cannot see the emulator or the Pixel screen. For anything visual — spacing, whether a
screen matches MacroFactor, whether an animation feels right — build it, then ask Dirac to
look and report back. He reviews UI by screenshot in a separate chat.
