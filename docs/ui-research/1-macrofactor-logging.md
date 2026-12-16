# MacroFactor food-logging UX (2025-2026) - research report

Method: help-center, blog and store pages fetched via text extraction only (no screenshots seen). So layouts are from prose; pixel sizes, exact colours and key positions are mostly NOT stated anywhere reachable. Items marked [INFERRED] or [UNKNOWN]. H = https://help.macrofactorapp.com/en/articles/ . Reddit/YouTube: no usable MacroFactor-specific threads reachable via search; nothing below is Reddit-sourced.

Dates: logger redesign post updated 2024-09-25 (macrofactor.com/new-food-logger/); Log by Macro shipped v2.8.11, 2024-07-12 (macrofactor.com/version-2-8-11/); logging-speed article updated 2025-10-01 (macrofactor.com/fastest-food-logger-2025/); App Store shows v5.8.x (Nov 2025 icons set; 5.8.3 AI custom food + label scan; 5.7.6 AI recipe import) (apps.apple.com/app/id1553503471). Help articles are undated.

## 1. Food Log / timeline screen
Sources: macrofactor.com/timeline-based-food-logger/ ("Timeline 2.0"); H218-how-to-configure-your-food-timeline; H198-how-to-show-or-hide-empty-hours; H50-how-to-log-to-any-hour-on-the-timeline.

Layout top to bottom:
- Calendar week banner: a week strip, each day a circular indicator of intake vs calorie target; indicators stay neutral colour, never orange/red (timeline post). Setting: Show (collapses on scroll, default) / Show & Pin / Hide (H218). Tapping the date expands to a full calendar, swipe weeks, shortcuts to today / yesterday / 7 days earlier (timeline post).
- Daily bars for calories and macros; swipe horizontally on them to flip Consumed <-> Remaining (H42-switch-between-consumed-and-remaining-views). Dashboard widgets have a Consumed/Remaining toggle too.
- Hourly timeline (no meal buckets): each hour row has an optional macro summary above it, foods as tiles with minute-level timestamps (toggleable), a small "+" per hour (default) that opens search for that hour. Alternative: no "+", long-press the hour label instead (H50, H218).
- Hour labels and shortcuts can be aligned right (suggested for right-handers) or left (H218).
- Timeline Hour Range: sets which hours show by default so sleeping hours can be hidden (H218; H85-intermittent-fasting suggests matching feeding window).
- Menu (top-left, three lines): Hide Empty Hours toggle, timestamps/summary toggles, collapse hours into one row of icons, "copy day", Select Day (H198, timeline post, H95-copy-and-paste). Top-right: calendar icon, customization (settings) icon, three-dot menu (H219).
- Notes section at the bottom of each day (see section 10).
- Floating large "+" at bottom of main pages opens menu of all logging workflows; bottom nav has "More" bottom-right (H215, H219). Customisable toolbar shortcuts on Dashboard/Food Log/Strategy; widgets and long-press app icon open search or barcode directly (H215).
- Tile design (Timeline Tile Builder, H218): density Comfort (recommended) or Condensed; toggle Macros / Weight / Serving; highlight element on tile right side: Edit (default, one-tap serving edit), Energy, or None (room for long names). Two preview tiles update live.

States:
- Empty hours: shown by default; hiding them removes the per-hour add/paste/move targets, so reveal them to log to a specific hour (H198).
- Over target: timeline calendar rings never turn red (timeline post). A setting "Nutrient Reporting" under Feature Settings > Food Log opts into displaying overages (H53-opt-into-displaying-calorie-and-macro-overages) but no source describes the visual (colour/sign). [UNKNOWN] Design implication: MacroFactor deliberately avoids red/penalty styling [INFERRED from the neutral-ring statement and opt-in overages].
- Partial logging concept (H241) affects coaching, not UI.

Gestures:
- Tap tile = select (adds to a multi-day clipboard); tap hour button = select whole hour; Select Day (timeline post, H95).
- Tap right side of a tile opens its editor (also for pre-logged future items) (timeline post). Editing opens food detail with custom keyboard already open and quantity preselected, common servings within thumb reach (timeline post).
- Swipe left on a tile reveals trash; or select + "Remove" in bottom menu (H96-delete-foods-from-your-timeline, via search snippet only).
- Bottom action bar on selection: View, Copy, Move, Remove; bulk timestamp edit; save selection as recipe (timeline post).

## 2. Copy, paste, move
Sources: H95-copy-and-paste; H97-move-foods-to-a-different-time-on-the-timeline; timeline post.
- Copy: select tiles, tap Copy in bottom menu; the bar scrolls horizontally to show paste targets: To Now, To Today / To Tomorrow (same time of day), Paste Inline (onto viewed day, original time; you can change day after copying), Multi-paste Inline (keeps clipboard), Date & Time picker, To Dates (calendar with multi-select by tap or press-drag).
- In Copy mode each hour's "+" becomes a clipboard/paste button; a dedicated bottom toolbar appears. Clipboard persists across days.
- Move: select, tap move, then tap an hour arrow, to today, to tomorrow, or date & time. "Premove" setting: select food then tap an hour arrow with no "move" tap. Multi-select moves together. An older timeline version exists ("Standard (Recommended)" option under Feature Settings > Food Timeline).
- Copy day: top-left menu > copy day.

## 3. Food search
Sources: H215-how-to-log-food-in-macrofactor; H219-how-to-configure-your-food-logger; H46-food-search-database; macrofactor.com/new-food-logger/.
Layout (Actions Sheet over/under a banner):
- Banner at top (Logger Banner): shows nutrition for the plate or whole day; chosen nutrients (presets: calories only, calories+protein, carbs only, all, none); style Oval or Stack; display plate-only, remaining-after-plate, or both; optional plate-contents icons strip; optional one-tap exit and persistent date/time picker; can be reduced to minimal to save vertical space (H214-plate-banner-builder, H219). Swipe left/right on banner toggles plate totals vs remaining day (new-food-logger post).
- Actions Toolbar / ribbon of mode tabs (Scan, Search, Quick Add, Library, Describe; AI Snap too per H258-ai-food-logging); tap a tab or drag the toolbar up to reveal the sheet. Ribbon near top or bottom (H215).
- Before typing: horizontally scrolling Favorites row; Hourly Go-tos (foods you log around this hour, ranked by recency+frequency, deletable via H49); "Latest" list of recent foods (scroll down dismisses keyboard to reveal it).
- After typing: grouped sections in order From History, Custom, Common (research-grade, micronutrient-rich), Branded (largest, last). Sections History/Common/Branded have an expand control with count like "+15". Scrolling dismisses keyboard. No explicit "Recents" tab exists; recents = Latest + From History.
- Food tiles: show macros, weight, serving (toggleable), density Comfort/Compact; right-side highlight = Multi-Add "+" (default) / Energy / None (H219). Standard database shows icons per food, macros directly in results, typo-tolerant, 2-4x faster than legacy (H46).
- Tapping a tile: temporarily adds to plate and opens Food Detail (cancel / edit / confirm) (new-food-logger). Multi-Add "+" on a tile adds the default or last-used serving directly with no detail screen (H40-multi-add-foods). If highlight is not Multi-Add, swipe a tile left-to-right to reveal Multi-Add.
- Database ~1.15M foods in the 2024 post; store listing says 1.36M+ (App Store) .

## 4. Plate / staging ("cart") and commit
Sources: H215, H40, new-food-logger post.
- Plate = running list of the meal. Open by swiping the logging sheet down or tapping arrow in top-right (depends on banner setting).
- Speed mode (default): "Add" button (bottom-right of keyboard, stays visible when keyboard dismissed) stages the selected food and returns to search; "Log Foods" (beside it, or bottom-right in plate view) commits the whole plate including the currently selected food. After add the logger resets for next query. A minified plate gives feedback while staying in the sheet. Describe uses "Find Foods" instead.
- Context mode: after each add, sheet collapses and the plate shows; edit quantities with all other items visible; more swipe gestures.
- Header counters: plate-icon strip and nutrient ovals/stack in the banner act as counters; there is no stated numeric item-count badge [UNKNOWN].
- Plate list: tap the box beside an item to change unit/quantity; "Remove"; recipes have "Expand Ingredients" dropdown; scroll down for nutrition summary with Plate/Day toggle and "Show All Nutrients".
- Calendar icon (plate banner, or sheet) picks date/time; commit button then reads "Log to Date and Time". Time selection setting: Date Time Picker (default, standard OS picker) or Time Pad (one tap picks time and closes; changeable only after entering plate) (H48-time-logging-preferences).
- Step counts (2025): search 2 foods non-default serving 10 steps speed vs 13 context; multi-add 6/6; barcode 5/6; quick-add calories 3/3 (fastest-food-logger-2025).

## 5. Amount entry (custom keyboard / number pad) and Log by Macro
Sources: new-food-logger post; H245-log-by-calories-or-macros; macrofactor.com/mm-july-2024/ ; version-2-8-11.
- Tapping the serving field opens a custom numeric keyboard (new-food-logger). Above the keyboard sits a "Serving Name Toolbar" (unit chips); favourite measurements (up to 2 weight: g/oz/lb; up to 2 volume: ml/cup/tbsp/tsp/fl oz) are moved to priority position (H44-favorite-weight-and-volume-measurements, H219). Foods with weight/volume data auto-recalc between serving units; custom foods auto-convert default serving.
- Changing quantity updates the plate immediately; no save step.
- "Swap" icon at left of the Serving Name Toolbar switches to Log by Calories/Macros (v2.8.11, 2024-07-12): choose a flame (calories) or P / F / C selector (active one toggled black), type target amount, app computes serving (e.g. 200 kcal of peanut butter); measurement switcher arrows show the resulting serving; then Add / Log Foods (H245).
- Key layout, key sizes, button positions: [UNKNOWN] (GIFs only).
- Food Detail: name, calories, macros, effect on the day, micronutrients on scroll; "To Custom" copies into editable custom food; heart "Favorite" button saves with chosen serving; arrow top corner dismisses (H215, H257-favorite-foods).

## 6. Quick Add
Source: H41-quick-add-calories-and-macros-to-your-food-log; H215.
- Fields: Energy, Protein, Fat, Carbs, Alcohol, optional name. Entering macros auto-calculates calories (editable). Buttons: "Log Foods" (commit) or quick-add button bottom-right (stage and continue). Entries are not searchable later; "copy to custom" converts. 3 steps for calorie-only (fastest-food-logger-2025).

## 7. Barcode and label scanner
Sources: H215, H213-label-scanner.
- Scan page with tabs barcode / label; centre code in frame; flashlight tool; "Search" button to switch; swipe to Library. No barcode match auto-switches to label mode. Label scanner takes a photo (best with US/Canada labels), fills nutrition and best-effort serving; failure cases: glare, round, tiny labels. Optional toggle to submit new custom food to OpenFoodFacts (H246). Barcode result opens detail screen with units/quantity then Add/Log Foods. Post-capture review controls [UNKNOWN].

## 8. AI Snap and Describe
Sources: H258-ai-food-logging; H216-log-foods-with-describe.
- "+" > AI tab: two options, Snap (photo) and Describe (photo plus optional text). Both land on the Plate with AI-estimated foods/servings, editable, recipes expandable (swipe left on recipe > Explode). Branded items matched to the DB. Finish with Log Foods.
- Text Describe (far-right tab of the logging menu): type or dictate, "Find Foods" button, results placed on plate for review, then Log Items. Generic foods only; supports quantities ("one cup", "100g") and "500 calorie bean burrito" style. Always goes via the plate.
- Loading/error states and layout of the input box: [UNKNOWN].

## 9. Library, favorites, custom foods, recipes
Sources: H215, H257.
- Library: toggles Favorites / Recipes / Custom, search bar, sort button (A-Z, Z-A, newest), prominent "+" to create. Custom items: Edit, Share, Duplicate, Delete; recipes add Prepare, Explode, To Custom.
- Favorites: shown atop search, horizontal scroll, tap adds to plate with saved serving; in manager: "+" button on the right, swipe left for + / pencil / trash, reorganize button top-right turns "+" into "=" drag handles (press-and-hold drag).
- "Create & Add" saves a custom food and puts it on the plate in one step.

## 10. Day notes
Source: H217-add-notes-to-your-day.
- Bottom of the day's timeline: "Notes" label with a prominent "+"; text editor, check mark top-right saves, X closes, paint-palette icon top-left picks a colour label. Also on the watch app (H263).

## 11. Logging to other days/hours
Sources: H50, H51-log-food-to-future-days, H228-log-food-to-previous-days (titles only), timeline post.
- Add shortcut beside any hour supports future hours; hourly go-tos relearn for the tapped hour; last-used serving remembered.

## Gaps
No sourced detail on: exact colours, type sizes, row heights, over-target visuals in logger, Android-specific differences, the keyboard's keys, empty-state copy for an empty day or empty Library, long-press-to-drag reordering of logged foods (not described; only favorites reorder). Reddit/YouTube material unreachable.

## Top 10 patterns worth imitating in an Android Compose app (ranked for a fast logger)
1. Add vs Log split ("stage" then commit): a persistent Add button that returns to a fresh search, plus a Log button committing the whole plate including the current item (H215).
2. Multi-Add "+" on every result tile that adds the last-used serving with zero detail screen (H40).
3. Pre-search surface: favorites row, hour-aware go-to foods (ranked by recency+frequency for the hour), then a Latest list, all before typing (H215).
4. Custom in-app numeric keyboard with a unit-chip toolbar above it, quantity pre-selected, favourite units promoted, and a swap button to enter by calories/macros instead (new-food-logger, mm-july-2024, H245).
5. Grouped search results (History, Custom, Common, Branded) with per-group "+N" expanders, scroll-to-dismiss keyboard (H215).
6. Hourly timeline with "+" per hour, optional long-press-hour alternative, hide-empty-hours, configurable hour range and left/right handedness (H218, H198).
7. Tap-to-select clipboard on timeline tiles with Copy/Move/Remove bottom bar, hour paste targets, multi-paste, "to today/tomorrow", copy day (H95, H97, timeline post).
8. Banner that toggles plate totals vs remaining day via swipe, with configurable nutrients and a minimal mode (H214, new-food-logger).
9. Non-punitive over-target: neutral rings, consumed/remaining swipe toggle, overage display opt-in (timeline post, H53, H42).
10. Quick Add with macros auto-computing calories, plus Speed vs Context logging-style switch and density (Comfort/Compact) and highlight-element tile settings (H41, H45-food-logging-style, H219).
