# MacTrack UI inventory for a MacroFactor/MacrosFirst-style redesign

Read-only analysis, 2026-12-16, branch chore/compose-skill. Root for all paths:
`app/src/main/java/com/dirac/mactrack/ui/` (written `ui/` below). Line numbers are from the files as read.
CLAUDE.md wins over the skill: `collectAsState()`, inline strings, string routes and the existing
package layout are NOT findings. I could not see the app; visual judgements are from code only.

Coverage: read in full or in the relevant sections: Today, Dashboard, UnifiedSearch (shell),
QueuedFoodsSheet, FoodDetail, NumberPad, all of ui/common and ui/theme, MacTrackApp. The remaining
screens (Trends, Goals, Reassess, More, Weight, NutrientDetail, Calendar, Profile, Onboarding, Library,
CreateFood, Meals, Recipes, AI, AiSettings, Scanner, About, FavoriteUnits) were surveyed by structure
(composables, panels, charts, colour use), not line by line.

---------------------------------------------------------------------------------------------------
## 0. Findings that change the plan (read first)

1. Over-goal still turns red in two places: `ui/feature/today/TodayScreen.kt:412` (bar) and `:432` (ring), both
   `colorScheme.error`. This is G1. MACROFACTOR_REFERENCE.md ("nothing turns red") already documents the
   rule; the code disagrees. All other `colorScheme.error` uses are destructive buttons/labels
   (`common/BuilderParts.kt:284`, `feature/food/CreateFoodScreen.kt:336`, `feature/meals/MealScreen.kt:142`,
   `feature/recipes/RecipesScreen.kt:200`) and are fine.
2. Bottom nav is a stock Material `NavigationBar` (`navigation/MacTrackApp.kt:83-106`), not the
   "floating pill" CLAUDE.md describes. CLAUDE.md is stale here. Up to 4 tabs (`navigation/Destination.kt`:
   Dashboard, Food Log, AI (opt-in via `aiEnabled`, MacTrackApp.kt:75-77), More). MacTrackApp.kt has exactly one
   `composable()` per route (checked), so hard rule 7 holds.
3. `feature/foodsearch/QuickAddScreen.kt` (95 lines) is dead code: no route in MacTrackApp.kt and no caller.
   The live Quick add is `QuickAddTab` in `UnifiedSearchScreen.kt:516`.
4. Two different `MacroPill` composables exist. `TodayScreen.kt:547` is outlined, tinted text, optional flame
   icon (hour header, edit sheet). `common/BuilderParts.kt:155` is filled with hardcoded near-black text
   `Color(0xFF10130F)` (line 161) and an emoji flame (line 172), used in meal/recipe editors. Consolidate.
5. Micronutrient tiles are duplicated: `TodayScreen.kt:450-543` (NutrientDatum/NutrientBox/NutrientCard) and
   `DashboardScreen.kt:166-237` (NutrientTileData/NutrientCard/NutrientTile), plus `NutrientDetailScreen`.
   Both compute `(value / NutrientTargets.X).coerceIn(0,1)` inline.
6. Existing UI tests (androidTest/.../ui/feature) assert literal strings a redesign will touch: "1850 left",
   "250/2100", "2100 left", chips "Remaining" / "Logged" / "Rings", "Done", "Menu photo", "Remove photo", "Send",
   "Delete Greek yogurt". G3 must update or preserve these.
7. There is no spacing token, no shared summary card and no shared macro bar. `TrackerPanel`
   (`common/TrackerComponents.kt:5`) is the only shared container (about 12 screens); the Today and Dashboard cards
   use `Surface`/`Card` directly with different container colours (surfaceContainerHigh vs surfaceContainer)
   and paddings (14dp vs 16dp).
8. UI prefs live in SharedPreferences (`data/repository/ThemeRepository.kt`: `nutrientOrder` :38,
   `favoriteUnits`, `dashboardWeightGraph`), not Room. A persisted totals-view default (G3) and widget order (G9)
   need no schema change. `statMode` is `rememberSaveable` only (`TodayScreen.kt:154`).
9. `data/dao/MealEntryDao.kt:38-43` already has `getDailyTotals(since)` and `GoalDao.getBefore` (:18) exists, so
   G2 week-strip rings need no new SQL schema.

---------------------------------------------------------------------------------------------------
## 1. Theme and design tokens (ui/theme)

### Colour scheme (`theme/Color.kt`, `theme/Theme.kt`)
- Custom sage-green scheme, two hand-written schemes, dynamic colour off by default (`Theme.kt:60-80`).
- Dark: primary `C4D6A5` (Color.kt:5), background `1D1F21`, surface `242628`, surfaceVariant `3A3D40`,
  surfaceContainer `2D2F32`, High `36393C`, Highest `414447`, outline `85898D`, outlineVariant `484B4E`.
- Light: primary `465C31` (Color.kt:20), background `F0F0ED`, surface `FAFAF8`, surfaceVariant `DDDFDC`,
  surfaceContainer `F9F9F7` (almost identical to surface, so cards barely separate in light), High `E8EAE6`,
  Highest `E0E2DE`.
- `secondary = onSurfaceVariant`, `tertiary = primary` in both (Theme.kt:21,25 and 47,51): no real secondary or
  tertiary accent. `error`/`errorContainer` are not set (M3 default red). A neutral over-goal colour must be
  added; no existing role fits.

### Macro and micro colours (`theme/MacroColors.kt`, fixed in light and dark)
Protein `E91E63` (pink), Carbs `2196F3`, Fat `4CAF50`, Calories `FF9800`; Sodium `26A69A`, Potassium `66BB6A`,
Fibre `42A5F5`, Caffeine `AB47BC`. Notes: Fat green is close to Potassium green and to the sage primary; Fibre
blue duplicates Carbs blue; all are Material-500 values with no dark/light variants. They are used as text colour
(`TodayScreen.kt:559`, `FoodDetailScreen.kt:343`) where contrast on the light surface is weak (orange and pink
roughly 2:1 to 4:1 by my estimate; not measured).

### Typography (`theme/Type.kt`)
Stock M3 `Typography()` with: headlineLarge Bold -0.65sp tracking, headlineMedium/Small SemiBold, titleLarge and
titleMedium SemiBold, bodyLarge fixed 16/23sp, bodySmall and labelMedium +0.15sp tracking. Default system font.
Hardcoded sp: only `feature/weight/WeightScreen.kt:195` (`10.sp` chart labels) and `common/ClusterIcon.kt:31-32`
(computed emoji sizes). Many call sites add `fontWeight = FontWeight.Bold` on `titleSmall` (Today 406, 534, 774;
Dashboard 228) instead of a dedicated style. There is no large tabular "hero number" style and no small caps
label style.

### Shapes (`Theme.kt:52-57`)
small 8dp, medium 16dp, large 20dp, extraLarge 28dp. Raw `RoundedCornerShape` literals bypass them: 50% pills
(`TodayScreen.kt:262,550`, `BuilderParts.kt:158,190,204`, `UnifiedSearchScreen.kt:171`), 12dp (`NumberPad.kt:76,145,172`,
`FoodDetailScreen.kt:236`), 14dp (`DashboardScreen.kt:221`, `OnboardingScreen.kt:377`), 10dp (`ClusterIcon.kt:36`,
`AiScreen.kt:164`), 18dp (`AiScreen.kt:339`), 2-4dp bars/cells, 16dp text fields (`FieldShape` in
`CreateFoodScreen.kt:61`, `AiSettingsScreen.kt:48`, `UnifiedSearchScreen.kt:538`, `ReassessGoalsScreen.kt:232`).

### Spacing (no tokens)
`.dp` literal frequency across ui/: 8dp x100, 16dp x94, 12dp x67, 4dp x38, 6dp x27, 2dp x25, 10dp x21, 14dp x16,
1dp x10, 3dp x9, 24dp x8. Screen gutter is 16dp almost everywhere (Today :168, Dashboard :87) but card padding mixes
12, 14 and 16 (`FoodDetailScreen.kt:304` 12; `DashboardScreen.kt:140` 14; `:106` 16). Gaps mix 6/8/10/12. The only
named dimension is `KEY_HEIGHT = 52.dp` (`NumberPad.kt:38`).

### Hardcoded colours outside the theme (complete list)
- `common/BuilderParts.kt:161` `Color(0xFF10130F)` pill text.
- `feature/foodsearch/FoodDetailScreen.kt:261` `Color.Black.copy(0.32f)` scrim.
- `feature/food/CreateFoodScreen.kt:397` `Color.White` on a coloured pill.
- `feature/scanner/BarcodeScannerScreen.kt` lines 155-282: Black/White camera overlay (acceptable).

### Components in ui/common and ui/theme
| File | What | Notes |
|---|---|---|
| `common/TrackerComponents.kt` | `TrackerPanel` (:5; Surface, shape large, surfaceContainer, 1dp outlineVariant at 50%), `TrackerChip` (:21; FilterChip, circle, no border), `ScreenHeading` (:33; 40dp tinted logo, headlineLarge title, subtitle, trailing) | Only shared card/chip/heading. All `internal`. |
| `common/NutrientRing.kt` | Canvas ring: fraction, color, trackColor, strokePx; round cap; starts at -90 deg | Drawing only. Stroke in px (call sites convert; `FoodDetailScreen.kt:371` passes literal `14f`). No animation, no semantics. |
| `common/NumberPad.kt` | Stateless: value bar, unit chips (FilterChip, horizontally scrolling), 4x4 keys (52dp, 12dp radius, surfaceVariant), bottom row of `PadAction`s | 2-decimal cap (:61). Keys are `clickable` Boxes with no role or haptics. |
| `common/BackBar.kt` | FilledTonalIconButton back + titleLarge + `actions` slot | `UnifiedSearchScreen.kt:143-160` and `CreateTopBar` (`BuilderParts.kt:59`) hand-roll their own. |
| `common/BuilderParts.kt` | `CreateTopBar`, `InlineValueField`, `LabeledFieldRow`, `SectionCardHeader`, `BuilderEmptyState`, private `MacroPill`, `MacroPills` (:168), `SegmentedToggle` (:179), `IngredientDisplayRow`, `EditAmountDialog` | Meal/recipe editors. |
| `common/CommonComposables.kt` | `EmptyHint`, `CreateMenuItem` | |
| `common/FoodThumbnail.kt` | 42dp emoji tile, small shape, surfaceContainerHigh | |
| `common/ClusterIcon.kt`, `ProfileAvatar.kt`, `DataUrlImage.kt`, `EmojiPickerDialog.kt`, `MarkdownText.kt` | Misc | |
| `common/NutrientTargets.kt` | consts: Sodium 2300, Potassium 3400, Fibre 28, Caffeine 400 | One value per nutrient, not a range. |
| `common/Formatting.kt` | `oneDecimal` | |
| `theme/ThemeMode.kt`, `StartScreen.kt`, `ThemeViewModel.kt` | Prefs | Front for `ThemeRepository` (SharedPreferences). |

---------------------------------------------------------------------------------------------------
## 2. Screens (ui/feature), top to bottom, with issues

Tags: [design] [a11y] [perf] [hygiene]; severity H/M/L for redesign relevance.

### 2.1 Food Log: `feature/today/TodayScreen.kt` (783 lines), `MealLogViewModel.kt`
Top to bottom (Column, 16dp padding, :168):
1. `DayNavigator` (:576-602): prev/next IconButtons around a tappable date column (uppercase full date
   labelMedium + relative label headlineSmall; tap = jump to today), then `DayStrip` (:607-631), a HorizontalPager
   of 209 week pages (Sunday first), 7 `DayCell`s (:634-662): narrow weekday + day number; selected =
   primaryContainer, today = 1dp primary border. No per-day data.
2. Totals card (:177-215): Surface large/surfaceContainerHigh, 16h/14v padding. A horizontal-drag detector
   switches `statMode` 0/1/2 (:154, :186-198). Modes: 0 "N left" via `TotalStat` (:390-422), 1 "eaten/goal"
   via `TotalStat`, 2 rings via `TotalRing` (:427-448; 58dp, 7dp stroke, centre number). Four columns Cal, P, C,
   F; each `TotalStat` = label, value line, 6dp bar with a 2dp goal tick at 80% (:401, :416).
3. `LazyColumn` (:217): chip row "Remaining | Logged | Rings | Nutrients" (:219-228, `TrackerChip`); optional
   `NutrientBox` (:457-519): 4 tiles, long-press drag reorder, order stored in prefs, each `NutrientCard` (:522):
   label, value, 4dp `LinearProgressIndicator` toward `NutrientTargets`; empty text (:242); per-hour block:
   header (:254-276) = hour pill ("8 AM", surfaceVariant) + 4 outlined `MacroPill`s (P, C, F, kcal with flame),
   then `FoodCard`s (:669-783): emoji tile, name (bodyMedium SemiBold, 2 lines), "qty . 12P 30C 5F" (bodySmall),
   right-aligned kcal (titleSmall Bold) + "cal". Swipe-left reveals a 76dp errorContainer delete panel (:693-712);
   long-press-drag moves between hours (:720-739).
4. Docked search bar (:289-308): Surface extraLarge, outlineVariant border, search icon, "Search for a food",
   barcode IconButton. No AI-camera shortcut. (Misaligned brace at :306.)
5. Edit sheet (:310-386): `ModalBottomSheet` with food name, live P/C/F/kcal `MacroPill`s, `NumberPad` with
   Details / Done actions.
Tokens: surfaceContainer/High, surfaceVariant, outlineVariant, primaryContainer, errorContainer, four macro
colours, four micro colours. Hardcoded: 76.dp reveal (:676), 58.dp ring, 7.dp stroke, 6.dp bar, 40f px swipe
threshold (:191), 0.8f goal tick, pager constants 209/104 (:611-612).
Issues:
- [design H] Red over-goal at :412, :432 (G1). `left` can go negative (:392), so text reads "-120 left" (:397);
  neutral wording would be "120 over".
- [design H] Totals are four small stat columns with a 6dp bar; no hero calorie number, no "X of GOAL", no page
  dots; the modes are chips in the list (:223) not part of the card (G3).
- [design M] Day cells carry no data (G2).
- [design M] Macro colour used as text on light surfaces (:559) has weak contrast.
- [a11y M] FoodCard swipe-delete and long-press move have no TalkBack alternative (:669-783); NutrientBox reorder
  has none (:489-512); `NutrientCard` is `Card(Modifier.clickable)` (:523); `DayCell` selection is colour-only
  (:634); date header `clickable` lacks a label (:590); `TotalRing`/`TotalStat` have no merged description.
- [perf M] Totals and `groupBy` recomputed each recomposition (:141-150); hour header `item` unkeyed (:254);
  `headerCenterY` keeps stale keys (:159, :258); `resolveHourAt` lambda recreated each recomposition (:162) and
  passed to every `FoodCard`, defeating skipping; `TotalStat` uses `BoxWithConstraints` four times; mode swap has
  no animation.
- [hygiene L] Local `MacroPill` and `NutrientDatum` duplicate other files.

### 2.2 Dashboard: `feature/dashboard/DashboardScreen.kt` (364 lines)
`LazyColumn`, 16h/12v padding, 12dp gaps (:86-88):
1. `ScreenHeading("Dashboard", date)` with a tappable 40dp `ProfileAvatar` (:94-102).
2. "Today" panel (:104-121): `TrackerPanel` surfaceContainerHigh; "Today" labelMedium, "N cal" headlineLarge,
   "of X cal daily target", Add food (Button) and Scan barcode (OutlinedButton). No macros, no ring.
3. `MacroCard` (:132-164): Card large/surfaceContainerHigh, "7-day intake average" + "See more >", four
   `MacroBar`s (:240-253; label, "n / goal unit", default `LinearProgressIndicator`, clamped 1.0, no goal tick,
   no over state). Click goes to Trends.
4. `NutrientCard` (:174-214): "7-day nutrient average" + a row of four `NutrientTile`s (:217-237, surfaceVariant,
   14dp radius, 5dp bar).
5. `FoodStreakCard` (:256-295): 30 squares in 3 rows of 10, primary vs surfaceVariant, "N / 30 days logged".
6. Optional `WeightTrendCard` (:299-341) with a Canvas sparkline (:344-364; 90dp box, 3dp stroke).
Tokens: surfaceContainer(High), surfaceVariant, primary; mixed 14/10/16/12dp, 90.dp, 5.dp, 6.dp.
Issues:
- [design H] No week/adherence widget, no per-day interaction (G9). "See more >" is plain text repeated 3 times
  (:149, :196, :268), not a button role.
- [design M] The Today card duplicates Food Log's job without macro information; macros appear elsewhere as bars
  that look different from Food Log's.
- [a11y M] streak squares carry no semantics (colour-only); `NutrientTile` (:219), `ProfileAvatar` (:100) and
  `FoodStreakCard` (:257) are `clickable` without role or label.
- [perf L] `todayEntries.sumOf` and `days.chunked` per recomposition (:108, :272-275); `WeightSparkline` recomputes
  min/max per recomposition (:345-351).

### 2.3 Search: `feature/foodsearch/UnifiedSearchScreen.kt` (617), `UnifiedSearchViewModel.kt`, `QueuedFoodsSheet.kt` (224)
Top to bottom (:142, `imePadding`): hand-rolled header (back, "Add food", picker "Done (n)", :143-160);
horizontally scrolling `FilterChip` tabs All / Foods / Meals / Recipes / Quick (`TABS`, :166-177; picker mode
All/Foods); tab body (:180-188): `AllTab` (:312; Recent, favourites, custom, common (CNF), branded sections via
`SectionLabel`, rows `FoodRow` :569 with trailing `+` that stages at the default serving, keys at :332-399),
`FoodsTab`, `MealsTab`, `RecipesTab`, `QuickAddTab` (:516). Docked bottom Surface (:190-256): queue strip "N queued .
Review" + "Log N" (:196-216), then OutlinedTextField (search icon, barcode trailing icon :224-229) and a FilledTonal
`+` create button (:251). Dialogs/sheets: `QueuedFoodsSheet`, create menu (:280), discard (:292), log error (:271).
`QueuedFoodsSheet.kt`: ModalBottomSheet; title; `QueueNutrition` (:189-206; 4 columns with 5dp colour dots, no
goal context); list of Cards (name, "amount unit . N cal", Edit TextButton, Close IconButton, :103-129); "Back to
search" + "Log N"; Edit swaps in `QueuedPortionEditor` (:149) which uses the shared `NumberPad`.
Tokens: surfaceContainer/Low/High, outlineVariant, macro colours; 20dp padding, 10dp gaps.
Issues:
- [design H] The header shows neither remaining macros nor a staged-count/commit check (asked for in
  MACROFACTOR_REFERENCE). The cart strip is textual.
- [design H] Cart review shows only summed nutrients, not the effect on remaining macros (G7): `QueueNutrition` takes
  `Nutrients` only, no goal or today's totals.
- [design M] No AI-camera shortcut beside barcode (G6); barcode is a trailing field icon.
- [a11y M] Header is not a `BackBar`; title lacks `heading()`.
- [perf L] 617-line file; `tab` is `remember`, not `rememberSaveable` (:119).

### 2.4 Food detail: `feature/foodsearch/FoodDetailScreen.kt` (387), `FoodDetailViewModel.kt`
`BackBar` with emoji+name and overflow menu (Duplicate & edit, Edit; :151-182); scrolling column (:185-224):
calorie number + three `ShareRing`s (:365-379; 64dp, stroke literal 14f, share of calories) in a `TrackerPanel`;
`ContributionCard` (:290-316) with four `ContribColumn`s (:318-363; label+value, 6dp bar, "pct% > target" or "no
goal"; title "Contribution to Remaining Daily Macros" for new foods, "Daily Goal" for entries); divider; "Nutrition
(this serving)" with seven text `MicroRow`s (Fibre, Sugar, Sat fat, Sodium, Potassium, Cholesterol, Caffeine).
Docked bottom bar: tap-to-open amount field + Log / Add (or Done) (:227-253). Home-made pad popup: dim scrim +
bottom `Surface` holding `NumberPad` (:256-286; not a Sheet; `padOpen` starts true).
Tokens: surfaceContainer/High, outline, macro colours, `Color.Black 0.32` scrim (:261), 12dp radius, literal 14f.
Issues:
- [design M] Closest screen to MacrosFirst's "effect on remaining macros": reuse `ContributionCard` for G7. It
  clamps at 1.0 with no over state.
- [design M] Micronutrient rows are text only (G5).
- [a11y M] scrim has no dismiss semantics (:258-263); pad popup is not a dialog so focus is not contained;
  `ShareRing` has no description; amount field is a `clickable` Box without role.
- [perf L] `todayEntries.sumOf` x4 per recomposition (:124-127).

### 2.5 Number pad: `common/NumberPad.kt` (179)
Used by Today edit sheet (`TodayScreen.kt:359`), `FoodDetailScreen.kt:269`, `QueuedFoodsSheet.kt:174`.
Issues: [a11y M] keys are `Box.clickable` without `Role.Button`; backspace described only as "Delete"; [design H]
only a unit selector, no nutrient mode (G4); [design L] hardcoded 12dp radius and 8/10dp spacing.

### 2.6 Pushed analytics screens
- `feature/trends/TrendsScreen.kt` (179): `BackBar`, metric and period `TrackerChip`s (:89, :98), one
  `TrackerPanel` with Canvas `TrendBarChart` (:143-179; 4 grid lines, rounded bars, goal line in onSurfaceVariant,
  dashed average in the metric colour). Already neutral on over-goal. Issues: [a11y M] chart has no semantics or
  summary; [design M] no tap/hold tooltip or zoom (MacroFactor has both), no y-axis labels.
- `feature/nutrient/NutrientDetailScreen.kt` (230): `BackBar`, `NutrientChip` selector (:188), summary panel with
  `LinearProgressIndicator` (:127), period chips, `NutrientBarChart` (:212; single 2dp target line), history list.
  Issues: chart a11y gap; single target, no floor/ceiling (G5).
- `feature/weight/WeightScreen.kt` (279): `BackBar`, stats panel, range chips, Canvas line graph with 10sp labels
  (:195), list of entries in `TrackerPanel`s, `WeightLogDialog` with `DatePickerDialog`.
- `feature/streak/FoodLogCalendarScreen.kt` (139): `BackBar`, stats panel, `MonthCalendar` (:90-139; Sunday grid,
  34dp primary circle for logged days). Issue: [a11y M] logged state is colour only.

### 2.7 Goals, profile, settings
- `feature/goals/GoalsScreen.kt` (68): `BackBar`, a `TrackerPanel` of `GoalRow`s (kcal, P, C, F) + Reassess.
- `feature/goals/ReassessGoalsScreen.kt` (237): form: `AlgoReassess` (:119) / `CustomReassess` (:176), `TrackerChip`
  options, `NumField` (:227; 16dp shape), confirm `AlertDialog` (:101).
- `feature/profile/ProfileScreen.kt` (285): `BackBar`, avatar block, `InfoRow`s (:275), body-fat dialog, emoji picker,
  reassess entry, dialogs.
- `feature/more/MoreScreen.kt` (375): `ScreenHeading("More")`, profile panel (:142), `StatItem`s (:366), Display panel
  with Theme chips, Start screen chips, switches for reminder / AI / dashboard weight graph (:204-300), Library and
  data panels, About `MoreLink` (:334-360).
- `feature/more/FavoriteUnitsScreen.kt` (132): `BackBar`, `UnitRow` panels. `feature/about/AboutScreen.kt` (61).
Issues: [design M] every row is its own `TrackerPanel` with its own padding; [a11y L] `clickable` panels without role
(`MoreScreen.kt:142`, `ProfileScreen.kt:166,177`); `TrackerChip` height is the default 32dp.

### 2.8 Library and editors
- `feature/library/LibraryScreen.kt` (299): `BackBar("Kitchen")`, `TrackerChip` tabs, `LazyColumn` of `SwipeToDeleteRow`
  (:189) around `FoodRow`/`RecipeRow`/`MealRow` (`TrackerPanel` rows), create sheet (:174). Swipe-delete again has no
  TalkBack action.
- `feature/food/CreateFoodScreen.kt` (402): top bar, emoji picker, `NutrientField`s, `CalorieRing` (:377, uses
  `NutrientRing`) and `MacroSummary` (:392; `Color.White` at :397), unit chips, delete button in `colorScheme.error` (:336).
- `feature/meals/MealScreen.kt` (171), `feature/recipes/RecipesScreen.kt` (230): `CreateTopBar`, `TrackerPanel`s with
  filled `MacroPills`, ingredient rows, `EditAmountDialog`.
Issues: filled `MacroPills` look different from Food Log's outlined pills [design M]; hardcoded pill text colour;
`CreateTopBar` vs `BackBar`.

### 2.9 AI, scanner, onboarding
- `feature/ai/AiScreen.kt` (388): `ScreenHeading`, `LazyColumn` of `MessageBubble`s (:322; 18dp radius, errorContainer
  for errors), composer panel with photo-mode `TrackerChip`s ("Food photo" / "Menu photo", :170-171), `PhotoWeightField`
  (:240), `LogReviewDialog` (:255). Photo input is a Photo Picker launcher (:93-100), not camera capture; this is the
  "existing AI photo flow" for G6.
- `feature/ai/AiSettingsScreen.kt` (187): `BackBar` + form panel.
- `feature/scanner/BarcodeScannerScreen.kt` (293): full-bleed CameraX preview, white/black overlays, `ScannerOverlay`
  (:268; 16dp radius, 2dp white border).
- `feature/onboarding/OnboardingScreen.kt` (380): `ScreenHeading`, `StepProgress` (:325), `OptionCard` (:345),
  `NumberField` (:370), account-choice screen (:284; `safeDrawingPadding`).

---------------------------------------------------------------------------------------------------
## 3. Gap list G1-G9 (docs/UI_RESEARCH_2026-12.md section 2)

Schema rules in play (CLAUDE.md): never `fallbackToDestructiveMigration`; DB is v9 (`data/AppDatabase.kt:22`); any
bump needs a `Migration(N-1,N)` in `data/Migrations.kt`, registration in `MacTrackApplication`, a committed
`app/schemas/.../10.json`, and matching `@ColumnInfo(defaultValue)`; never touch `cnf.db`; a day is a query, never
a daily-totals table; `meal_entries` rows are frozen snapshots; no join to `cnf_food`. SharedPreferences
(`ThemeRepository`) is not schema.

| # | Files / composables that change | Reusable now | Schema | Size |
|---|---|---|---|---|
| G1 neutral over-goal | `TodayScreen.kt:412` (`TotalStat` fill) and `:432` (`TotalRing`); better via a new `OverGoal` theme token (section 4). For consistency add an over state to `DashboardScreen.kt:240` `MacroBar` and `FoodDetailScreen.kt:318` `ContribColumn`. Wording at `TodayScreen.kt:392-397` ("-120 left" to "120 over"). | `MacroColors.kt`, `NutrientRing` (colour is a parameter) | none | XS for the two lines; S with wording and token |
| G2 week-strip day rings | `TodayScreen.kt` `DayStrip` (:607) and `DayCell` (:634) add a ring per cell; `MealLogViewModel.kt` add a flow of per-day calories for the visible week (`MealEntryDao.getDailyTotals` :38-43 exists; `GoalDao.getBefore` :18 for per-day goals as UI-21 does) | `NutrientRing`, `getDailyTotals`, `getBefore` | none (query only) | S (M if per-day historical goals are wanted) |
| G3 totals page dots + persisted default | `TodayScreen.kt:177-215` replace the drag-detector Row with a 3-page `HorizontalPager` plus dots; chips at `:219-228` kept or removed (open decision); persist default via `ThemeRepository` + `ThemeViewModel` (same pattern as `nutrientOrder`); update the tests that click "Remaining/Logged/Rings" | `TotalStat`, `TotalRing`, `TrackerChip`, ThemeRepository prefs | none | S |
| G4 number pad "by macro" | `common/NumberPad.kt` (new mode params, value-bar label); solve logic at the three call sites (`FoodDetailScreen.kt:269`, `QueuedFoodsSheet.kt:174`, `TodayScreen.kt:359`), preferably one pure function in `data/food/FoodModels.kt` beside `stagePortion` with unit tests | `NumberPad` (stateless, `PadAction`, `unitDisplay`), `PortionUnit.per: Nutrients` (`FoodDetailScreen.kt:116-118`) | none | M (rounding and zero-nutrient decisions) |
| G5 floor/target/ceiling | `TodayScreen.kt:450-543`; `DashboardScreen.kt:166-237`; `NutrientDetailScreen.kt:127,212`; `common/NutrientTargets.kt` (single consts to ranges); later `FoodDetailScreen.kt:216-223` `MicroRow` | `LinearProgressIndicator` today, `NutrientTargets` | none if ranges are constants or prefs; user-editable ranges in Room would be a v10 schema change. Nutrient set is limited to what `meal_entries` stores because `cnf.db` cannot be rebuilt (rule 4) | M (decision: source of numbers) |
| G6 AI-camera shortcut | `TodayScreen.kt:296-307` dock Row; `UnifiedSearchScreen.kt:222-230`; new `onOpenAiPhoto` lambda through both screens; wiring in `navigation/MacTrackApp.kt` (navigate to `Destination.AI.route`; hide when `aiEnabled` is false, :75); `AiScreen.kt:93` owns the picker | `AiScreen` photo flow, `ThemeViewModel.aiEnabled` | none | S (S+ if it should open the picker directly) |
| G7 cart review with effect on remaining | `QueuedFoodsSheet.kt:189` `QueueNutrition` needs goal + today's totals (add flows to `UnifiedSearchViewModel`, as `FoodDetailScreen.kt:83-84` does); extract `ContributionCard` (`FoodDetailScreen.kt:290`) into `ui/common`; per-item delta in rows `:104-129` | `ContributionCard`/`ContribColumn`, `CartItem.nutrients`, `Cart.kt` (stays in-memory) | none | M |
| G8 day notes | New card in `TodayScreen.kt` list (near :229). Data: a new `day_notes(date PK, text, updatedAt)` table is the least invasive (a day stays a query; this is not a totals cache); a column on `meal_entries` would conflict with row semantics. Needs entity, DAO, repo, `AppDatabase` v10, `MIGRATION_9_10`, registration in `MacTrackApplication`, committed `10.json`, plus `BackupManager` export/import | `TrackerPanel`, dialog/text-field patterns | YES (v9 to v10, rules 1-3). Design decision: ask first | M (M+ with backup) |
| G9 week widget + reorder | `DashboardScreen.kt:86-128` becomes a data-driven widget list; new week-columns widget replaces or extends `MacroCard` (:132) using weekly series (`DashboardViewModel.weeklyAvg`, `getDailyTotals`); tap-a-day state; widget order pref in `ThemeRepository` (mirror `nutrientOrder`; `TodayScreen.kt:457-519` is the drag-reorder to extract) | `MacroBar`, `NutrientRing`, `getDailyTotals`, `NutrientBox` reorder logic, `TrendBarChart` | none (prefs) | L |

Suggested order: G1 first (with the token), then G3 and G2 (both live in the Today header and share a day-summary
model), then G6, G7, G4, G5 (independent), G9 once shared bars/cards exist, G8 last and only after schema approval.

---------------------------------------------------------------------------------------------------
## 4. Proposed shared design-system pieces (build first)

All additive; keep the `ui/common` and `ui/theme` layout (skill override: do not split files just for one composable
per file).

1. `ui/theme/Dimens.kt` (new): `object Spacing { xs=4, sm=8, md=12, lg=16, xl=24 }`, `ScreenGutter = 16.dp`,
   `CardPadding = 16.dp`, `ItemGap = 8.dp`, `SectionGap = 12.dp`, `MinTouch = 48.dp`, plus named sizes now scattered
   (`KeyHeight`, `RingSmall = 58.dp`, `RingMedium = 64.dp`, `ProgressBarHeight = 6.dp`, `ThumbSize = 42.dp`). Apply to
   Today and Dashboard cards first.
2. `ui/theme/MacroColors.kt` additions: a neutral over-goal colour (light/dark pair, not `colorScheme.error`); text-safe
   tonal variants of the macro colours (they are used as text at `TodayScreen.kt:559`, `FoodDetailScreen.kt:343`); an
   enum or `MacroPalette` (`Macro(label, short, color)`) so screens stop repeating the P/C/F/Cal label+colour pairs
   (`TodayScreen.kt:203-212`, `DashboardScreen.kt:151-154`, `FoodDetailScreen.kt:309-312`, `QueuedFoodsSheet.kt:200-203`).
3. `ui/theme/Type.kt` additions: `displayNumber` (large, tabular figures via `fontFeatureSettings = "tnum"`) for hero
   calorie and "X of GOAL"; a small label style; replace ad hoc `fontWeight = FontWeight.Bold` on `titleSmall`
   (Today 406, 534, 774; Dashboard 228).
4. `ui/common/SummaryCard.kt` (new): one card container beside `TrackerPanel` with a consistent header (title, trailing
   "See more" as a real button with role and `onClickLabel`), content slot, optional pager with page dots. Used by Today
   totals (G3), Dashboard cards, FoodDetail, cart review. Replaces the hand-rolled header rows (`DashboardScreen.kt:148,195,267`).
5. `ui/common/MacroBar.kt` (new): `MacroProgressBar(consumed, goal, color, showGoalTick, overColor)` based on the
   `TotalStat` bar (`TodayScreen.kt:407-420`, tick at 80%) without `BoxWithConstraints` (use `drawBehind` or `Layout`),
   neutral over-goal rendering, a floor/target/ceiling `RangeBar` variant (G5), and `progressBarRangeInfo` semantics.
   Replaces the Today bar, `NutrientCard` bar, Dashboard `MacroBar`/`NutrientTile` bars, `ContribColumn` bar.
6. `ui/common/MacroRing.kt` (new, wraps `NutrientRing`): ring + centre text + label with merged semantics ("Protein 47
   of 106 grams"), dp-based stroke (removes the px parameter and the literal `14f` at `FoodDetailScreen.kt:371`),
   animated fraction. Used by `TotalRing`, week-strip cells (G2), `ShareRing`, `CalorieRing`.
7. `ui/common/MacroPill.kt` (new): single pill replacing `TodayScreen.kt:547` and `BuilderParts.kt:155`; outlined and
   filled variants; text colour from the theme (no `0xFF10130F`); icon instead of the emoji.
8. `ui/common/NutrientTile.kt` (new): one micronutrient tile (label, value, `RangeBar`) shared by Today and Dashboard
   (removes `NutrientDatum` and `NutrientTileData`); `NutrientTargets` becomes `NutrientRange(floor, target, ceiling)` data.
9. `ui/common/DockedSearchBar.kt` (new): shared by the Today dock (`TodayScreen.kt:289-308`) and the Search dock
   (`UnifiedSearchScreen.kt:190-256`); actions: search, barcode, AI-camera (G6), create.
10. `ui/common/Semantics.kt` (new, small): helpers for custom actions (delete, move, reorder), selectable day cells and
    merged summaries, so the TalkBack fixes from UI_RESEARCH 3.2 are applied uniformly.
11. `NumberPad` hardening with G4: key `Role.Button` and `onClickLabel`, haptics, nutrient-mode row, named dimens.
12. Cleanup before the redesign: delete dead `QuickAddScreen.kt`; correct the "floating pill" line in CLAUDE.md (or
    build the pill); extract `NutrientBox` drag-reorder (`TodayScreen.kt:457-519`) into a reusable `ReorderableRow`
    for G9.

Suggested build order (one small buildable step each): (1) G1 + OverGoal token and wording; (2) `Dimens.kt`;
(3) `MacroPill` consolidation; (4) `MacroBar` then `MacroRing`; (5) `SummaryCard` with pager for G3; (6)
`NutrientTile`/`RangeBar` for G5 (after the numbers decision); (7) dock + AI shortcut (G6); (8) cart review (G7);
(9) G4 pad mode; (10) G2; (11) G9; (12) G8 after schema approval.

---------------------------------------------------------------------------------------------------
## 5. Skill-driven cross-cutting issues, deduplicated

Design (MacroFactor target, with overrides)
- Over-goal red (Today 412, 432); "-N left" wording (Today 392-397).
- No hero number, no "X of GOAL", no page dots (Today 177-215); Dashboard "Today" card has no macros.
- Four visually different card styles (TrackerPanel, high Card, default Card, Surface) and three card paddings.
- Light theme: surfaceContainer `F9F9F7` is nearly identical to surface `FAFAF8`; cards lean on the 1dp outline.
- Macro colours are fixed Material-500 values; Fat/Potassium greens and Carb/Fibre blues are near-duplicates.
- Stock `NavigationBar` rather than a floating pill; 4 destinations when AI is on.

Accessibility
- Swipe-to-delete and long-press move without custom actions: Today `FoodCard` (669-783), `LibraryScreen.kt:189`;
  reorder in `NutrientBox` (489-512).
- `clickable` without role: `TodayScreen.kt:523`, `DashboardScreen.kt:219,257`, `MoreScreen.kt:142`,
  `ProfileScreen.kt:166,177`.
- Colour-only state: `DayCell` selection (Today 634), streak squares (Dashboard 281), calendar circles (Calendar ~126-130).
- Charts without semantics: Trends 143, NutrientDetail 212, Weight 197, Dashboard sparkline 344.
- `NumberPad` keys and FoodDetail amount field are `clickable` Boxes with no role; the pad popup in FoodDetail is not a
  dialog (`FoodDetailScreen.kt:256-286`).
- Rings (`TotalRing`, `ShareRing`, `CalorieRing`) have no merged description.
- Positive: `ScreenHeading` and `BackBar` mark headings; delete icon has a content description.

Performance
- Derived totals not remembered: Today 141-150, Dashboard 108/272, FoodDetail 124-127.
- Unkeyed hour headers and stale `headerCenterY` (Today 254, 159, 258).
- `BoxWithConstraints` in each `TotalStat`.
- Swipe threshold in px (Today 191).
- `resolveHourAt` lambda recreated per recomposition (Today 162) and handed to every `FoodCard`.
- `DayStrip` 209-page pager is lazy and cheap; `LaunchedEffect(selectedPage)` animates on each day change (:619).

Hygiene
- Duplicate `MacroPill`s and nutrient tile types; dead `QuickAddScreen.kt`; misaligned brace `TodayScreen.kt:306`; stale
  CLAUDE.md nav statement; `UnifiedSearchScreen.kt` (617) and `TodayScreen.kt` (783) are the largest files and the ones a
  redesign touches most.
