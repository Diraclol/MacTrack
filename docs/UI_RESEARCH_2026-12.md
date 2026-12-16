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

## 2. Gap list for MacTrack (proposed order, each one small and buildable)

| # | Change | Source | Size | Needs a decision? |
|---|---|---|---|---|
| G1 | Over-goal bars and rings use a neutral colour, not `colorScheme.error` | Both | XS | No (already the documented rule) |
| G2 | Week strip: small calorie ring in each day cell | MacroFactor | S | No |
| G3 | Totals card: page dots instead of (or as well as) the mode chips, and a "Totals view" default that persists | MacroFactor | S | Yes: keep the chips? |
| G4 | Number pad "by macro" mode: pick P, C, F or kcal, type the target, the serving is solved | Both | M | Yes: which fields, and rounding |
| G5 | Micronutrient tiles: floor / target / ceiling bar instead of a single soft target | MacroFactor | M | Yes: where do floors and ceilings come from |
| G6 | Docked search bar: AI-camera shortcut beside barcode (opens the existing AI photo flow) | MacroFactor | S | No |
| G7 | Cart review: per-item effect on remaining macros before "Log N foods" | MacrosFirst | M | No |
| G8 | Day notes card in the log | Both | M (needs a schema change, v9 to v10) | Yes |
| G9 | Dashboard: week "Nutrition and targets" widget with tap-a-day; widget reorder | MacroFactor | L | Yes |

Out of scope: per-meal goals (MacTrack is time-based by design), the shortcuts toolbar, paywall
and account flows.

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
