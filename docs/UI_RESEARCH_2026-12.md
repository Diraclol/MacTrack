# UI/UX research: MacroFactor and MacrosFirst (2026-12-16)

Purpose: decide which layout and interaction patterns MacTrack should take from MacroFactor
(the existing visual target, see [MACROFACTOR_REFERENCE.md](MACROFACTOR_REFERENCE.md)) and
MacrosFirst, and record a `modern-jetpack-compose` skill review of the Food Log screen.
This is inspiration for patterns, not a copy: no names, icons, illustrations, fonts or text
from either app go into MacTrack.

Sources (read 2026-12-16; layout detail comes from marketing pages, release notes and
screenshot captions, not from using the apps, so treat spatial detail as approximate):
- MacroFactor: dashboard revamp post (Sept 2024), brand refresh post (Sept 2025), App Store
  listing (through 5.8.16), a third-party screenshot gallery (screensdesign.com).
- MacrosFirst: App Store listing (2.1.893, release notes and reviews), macrosfirst.com home,
  "fastest food logger", "barcode scanner" and "auto targets" feature pages.

## 1. What each app does, by screen

### Daily log
| | MacroFactor | MacrosFirst | MacTrack today |
|---|---|---|---|
| Structure | Timeline by time of day (the newer default logger) | Meal sections (breakfast, lunch...) with optional per-meal macro goals | Hour blocks (time-based), same idea as MacroFactor's timeline |
| Date | Date stepper plus a week strip; each day has a small calorie ring | Date header | Stepper plus a week strip of plain day cells |
| Totals | Swipeable summary card: rings "X of goal", page dots; consumed vs remaining toggle that is remembered | Strip of macros left plus kcal | Totals row with 3 modes (left, eaten/goal, rings) cycled by swipe or chips |
| Micros | Tiles with a floor / target / ceiling bar | Nutrition report bars (57 nutrients) | Four tiles with a bar toward a soft target, reorderable |
| Bottom | Docked search bar with barcode and AI-camera icons; optional shortcuts toolbar | "+" add menu; search, barcode and AI search in one flow | Docked search bar with barcode icon |
| Extras | Day notes in the log; bulk copy/paste to dates; move bar | Day Notes card; one-tap "Log items" for scheduled foods; drag between meals | Long-press drag between hours; swipe to delete |

### Logging a food
- **MacroFactor:** number-pad sheet; enter by amount or by a macro or calorie value (the other
  fields back-calculate). Search keeps a staged count and a commit check button in the header.
- **MacrosFirst:** "Nutrient Mode" on the number pad: pick a nutrient, type the amount you want
  (for example 30 g protein) and it solves the serving. Foods are added to a "plate"; the header
  shows the count; a review screen shows each item's effect on remaining macros, then one
  "Log N foods" button. Up to two pinned favourite units appear first.
- **MacTrack today:** shared `NumberPad` with unit chips; cart (in-memory) for staging; pinned
  favourite units already exist. No solve-by-macro mode yet.

### Dashboard
- **MacroFactor:** customisable, reorderable widgets. Main widget is a "Nutrition and targets"
  week view: tap a day column for that day, deselect for the week summary; met targets are
  highlighted. Expenditure and weight-trend cards; edge-to-edge charts with 3/7/14/30/90-day
  ranges, pinch to zoom, hold for a tooltip, full-screen toggle that is remembered.
- **MacrosFirst:** cards for calories and macros, a calorie-overage chart, macro averages over
  a date range, smoothed weight trend.
- **MacTrack today:** "Cals + Macros" bars, a nutrients grid and a 30-day logging calendar, each
  with "See more".

### Principles worth adopting
1. **Adherence-neutral.** MacroFactor shows no warnings or red numbers for going over. A
   MacrosFirst reviewer with a history of food anxiety asked for its red "gone over" warning to
   be optional. MacTrack's reference doc already says "nothing turns red", but the code does
   (see 3.1).
2. **Speed of logging** is the main claim of both apps: recents first, one-tap add at the last
   used serving, stage several foods and log once.
3. **Let the user choose the view** (consumed vs remaining) and remember the choice.

## 2. Roadmap (from the five detailed reports)

Detailed reports, each fact with its source URL: [ui-research/](ui-research/)
1. MacroFactor food logging, 2. MacroFactor dashboard and navigation, 3. MacrosFirst,
4. user sentiment across trackers, 5. MacTrack UI inventory (file:line, theme, per-gap files).

### What MacTrack already has (do not rebuild)
Hour-based timeline (MacroFactor's model), grouped search (Recent, favourites, custom, common,
branded), a `+` on each result that stages the default serving, a staging queue with "Log N",
Quick add, pinned favourite units, "Duplicate & edit" for database foods, barcode with torch and
gallery, AI photo and text logging, reorderable micronutrient tiles.

### What the evidence agrees on
- **Fewest taps to log, and never add taps in a redesign.** The strongest signal in user reviews;
  the MyFitnessPal 2026 redesign that hid the diary is the cautionary case.
- **Adherence-neutral colour.** MacroFactor uses neutral rings and a target line that turns bold
  when met; MacrosFirst makes "overages in red" an optional setting. Red overage is linked to
  anxiety in advocacy and press sources.
- **Show remaining and consumed together, and remember the user's choice.**
- **Stable lists.** Recents must not reorder while typing; whole foods must not be buried under
  branded results.

### Phase A: foundations (no visible change except A2)
| # | Change | Size |
|---|---|---|
| A1 | `ui/theme/Dimens.kt` spacing tokens; one shared `MacroPill`; one shared `NutrientTile` (Today and Dashboard currently duplicate both) | S |
| A2 | Neutral over-goal colour role; Today bar and ring stop using `colorScheme.error` (was G1) | XS |
| A3 | Today fixes from section 3: header keys, stale header map, `remember` totals, dp swipe threshold | S |
| A4 | TalkBack custom actions for swipe-delete, long-press move and tile reorder | S |

### Phase B: Food Log (MacroFactor look)
| # | Change | Source | Size | Decision |
|---|---|---|---|---|
| B1 | Week strip: a small neutral calorie ring in each day cell; optional marker when within 5% of goal | MF, MFirst | S | Star marker or not |
| B2 | Summary card as a pager with dots (remaining, consumed/goal, rings); last view remembered | MF | S | Keep the mode chips? |
| B3 | Per-hour `+` (adds at that hour) and an option to hide empty hours | MF | S | No |
| B4 | Tap to select entries, then a bottom bar with Copy, Move, Remove; paste to an hour or another date | MF | M | No |
| B5 | Day notes card at the bottom of the day | MF, MFirst | M, schema v9 to v10 | Yes |

### Phase C: logging flow
| # | Change | Source | Size | Decision |
|---|---|---|---|---|
| C1 | Search header: today's remaining calories and the staged count with a commit check | MF | S | No |
| C2 | Queue review shows each item's effect on remaining macros (was G7) | MFirst | M | No |
| C3 | Number pad "by macro" swap: type P, C, F or kcal and the serving is solved (was G4) | MF, MFirst | M | Rounding rule |
| C4 | Pre-search "go-to" foods for the current hour (by recency and frequency), above Recent | MF | M | No |
| C5 | AI camera shortcut beside barcode in the docked search bar (was G6) | MF | S | No |

### Phase D: Dashboard and nutrients
| # | Change | Source | Size | Decision |
|---|---|---|---|---|
| D1 | Week bars with a target line that turns bold when met; tap a day to focus, tap again for the week | MF | L | Yes |
| D2 | Dashboard sections that can be reordered and hidden, with "See all" | MF | M | Which sections |
| D3 | Micronutrient min / target / max range bars (was G5) | MF, MFirst | M | Where ranges come from |
| D4 | Food layout settings with live preview (text size, coloured macros, density) | MFirst | M | Later |

Not planned: per-meal goals (MacTrack is time-based), named day-type targets, a shortcuts toolbar,
energy balance and expenditure widgets (wait for the adaptive expenditure engine), paywall and
account flows.

Tests to update with B2 and A2: existing UI tests assert "1850 left", "250/2100" and the chips
"Remaining", "Logged" and "Rings".

Docs note: the bottom nav has three fixed tabs plus the AI (BYOK food estimation) tab, which the
user can turn on or off in settings, so three or four tabs is by design. `CLAUDE.md` still calls it a
floating pill with three tabs; the code is a stock `NavigationBar` (`MacTrackApp.kt:83`). Also,
`QuickAddScreen.kt` has no route (the live Quick add is `QuickAddTab` in `UnifiedSearchScreen.kt`).

## 3. `modern-jetpack-compose` review of `ui/feature/today/TodayScreen.kt`

Run with the MacTrack overrides (CLAUDE.md conventions win). Report only; nothing changed.

### 3.1 Design (high)
**Lines 412 and 432: over-goal fill turns `colorScheme.error`.** Conflicts with the documented
adherence-neutral rule. Use the macro colour (or `onSurfaceVariant`) past the goal tick.
```kotlin
// Before
.background(if (over) MaterialTheme.colorScheme.error else color)
// After
.background(color)   // the tick at 80% already shows "over"
```

### 3.2 Accessibility (medium)
- **FoodCard (669-783): swipe-to-delete and long-press move have no TalkBack equivalent.** Add
  `semantics { customActions = listOf(CustomAccessibilityAction("Delete") {...}, CustomAccessibilityAction("Move to another hour") {...}) }`.
- **NutrientBox (494): long-press reorder has no accessibility action.** Add "Move left" and
  "Move right" custom actions.
- **NutrientCard (523): `Card(Modifier.clickable { })`.** Use `Card(onClick = onClick)` so it
  gets the button role and the ripple is clipped to the card shape.
- **DayCell (646): selection is shown by colour only.** Add
  `semantics { selected = isSel }` and a content description such as "Wednesday 2, selected".
- **Date header (590): `clickable { onToday() }`** should set `onClickLabel = "Go to today"`.

### 3.3 Correctness and performance (medium)
- **Hour header items (254) have no `key`.** The food rows are keyed but the headers are not, so
  item identity shifts when an hour block appears or disappears. Use `item(key = "hour-$hour")`.
- **`headerCenterY` (159, 258) keeps stale positions.** Headers that scrolled off screen or whose
  hour block was emptied keep their last Y, so a drop can resolve to the wrong hour after
  scrolling. Remove keys that are no longer in `byHour`, and consider resolving against
  `LazyListState.layoutInfo.visibleItemsInfo` instead.
- **Totals and `groupBy` (141-150) run on every recomposition.** Wrap in
  `remember(entries) { ... }`.
- **Swipe threshold `40f` (191) is in pixels,** so it varies with screen density. Convert from dp.

### 3.4 Hygiene (low)
- Line 306: misaligned closing brace.

Suggested first fixes: 3.1 (it is also G1), then the header keys and the stale header map (3.3),
then the TalkBack actions (3.2). Each is one small buildable step.
