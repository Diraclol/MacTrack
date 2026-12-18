# MacroFactor UI research: dashboard, analytics, strategy, onboarding, navigation, visual system

Research date: 2026-12-16. Paraphrased. [U] = uncertain/inferred. Gaps are stated: much of the app is paywalled and image-only, and the help center has little on chart gestures.

Date caveat: the dashboard-revamp post fetched as "rolled out Sept 26, 2024 (updated Sept 25, 2024)", but a search snippet attributed the same revamp and Strategy page to a Sept 2022 newsletter (https://macrofactor.com/mm-september-2022/). The 2022 date is more plausible given the 4.0.0 notes (Nov 2024) describe a further dashboard overhaul. Treat the revamp year as [U]. Sources: https://macrofactor.com/dashboard-revamp/ , https://macrofactor.com/mm-september-2022/

## 1. Navigation

- Bottom bar [partly U]: a centre "+" quick-actions button, "More" at bottom right, "Strategy" at bottom right area (a tab with an alert dot when a check-in is available). Help articles name only these; the full tab list (Dashboard, Food Log, Strategy, More) is not stated explicitly and is inferred. https://help.macrofactorapp.com/en/articles/112-how-to-configure-your-shortcuts-and-toolbar , https://help.macrofactorapp.com/en/articles/247-introduction-to-check-ins-and-coaching-modules
- The "+" opens a Shortcuts / Actions sheet. The toolbar can be dragged up to open the full Actions Sheet. Its settings icon is at top right of that sheet. (112 article; search summary of the Actions Toolbar help page.)
- Shortcuts toolbar (floating, above the bottom bar; fades on scroll; can be turned off). Four styles: (1) Search + small Barcode button; (2) Search, Barcode, plus one custom top shortcut; (3) Four Custom shortcuts, colour-coded; (4) None. https://help.macrofactorapp.com/en/articles/112-how-to-configure-your-shortcuts-and-toolbar , https://macrofactor.com/dashboard-revamp/
- Managing shortcuts: drag handle (two horizontal lines) on the right of each row to reorder; "Add or Remove Shortcuts" toggles; colour switch then paintbrush to colour each. Same article.
- Favourites: the dashboard-revamp post says one toolbar layout shows four favourites. No dedicated favourites-sheet documentation found. [U]
- More page: houses Feature Settings (Dashboard, Shortcuts, Strategy modules), settings and a profile monogram. https://macrofactor.com/dashboard-revamp/ , https://help.macrofactorapp.com/en/articles/254-how-to-customize-your-dashboard
- Version 5.6.5 note: "improved shortcuts design and toolbar capabilities" (iOS listing, https://apps.apple.com/us/app/macrofactor-macro-tracker/id1553503471).
- ScreensDesign notes: persistent bottom navigation with a search entry point; bottom-sheet modals for editing; selectable cards throughout. https://screensdesign.com/apps/macrofactor-macro-tracker/

## 2. Dashboard (4.0.0, Nov 19, 2024)

Source for structure: https://macrofactor.com/release-4-0-0/ , https://macrofactor.com/dashboard-customization/ (updated Nov 20, 2024), https://help.macrofactorapp.com/en/articles/22-get-to-know-your-dashboard

Top to bottom:
1. Hat (top area): shows Weekly Nutrition, Daily Nutrition, or Energy Balance. Can be removed; insights can be reordered or off. The three hat widgets are swipeable horizontally (https://help.macrofactorapp.com/en/articles/225-understanding-the-widgets-at-the-top-of-the-dashboard).
2. Five reorderable sections: Insights & Analytics, Habits, Nutrition, Body Metrics, General. Each has a "See All" link to an inner dashboard (five inner dashboards).
   - Insights & Analytics: Expenditure, Weight Trend, Goal Progress tiles (all tappable).
   - Habits: weight logging and food logging consistency tiles side by side; streaks, yearly view, interactive calendar (revamp post).
   - Nutrition: calories, protein, fat, carbs by default; optional vitamins, minerals, detailed macro breakdown; ~60 nutrients trackable, pinnable, top food sources per nutrient, custom targets; Nutrition Data Manager tile at the bottom.
   - Body Metrics: scale weight and visual body fat by default; optional progress photos (3 angles), tape measurements (24); Full Body tile with day-swipe and "Compare All Metrics" between two dates.
   - General (new in 4.0.0): Steps (Apple Health / Health Connect) and Period Tracking.
3. Customisation: icon at top right of Dashboard, or More > Feature Settings > Dashboard. Up/down arrows to reorder, checkmark/Save, "Add or Remove" with per-tile detail toggles, swipe left on a widget to remove, "Reset to Original App Defaults". https://help.macrofactorapp.com/en/articles/254-how-to-customize-your-dashboard
4. Nutrient tiles can show % toward target, Consumed, or Remaining; any number of macros/micros can be pinned. Charts aggregate Daily/Weekly/Monthly. Release notes 4.0.0.
5. Stated design intent: preserve the look and feel while adding control (4.0.0 notes).

### Nutrition & Targets widget (hat, default first)
- Week of bars for calories (fire icon), P, F, C. One day highlighted by a box (default today; past and future days viewable). Highlighted day values on the right: consumed bold on top, target lighter below. Gray target line on each bar; line turns bold black (light) / white (dark) when target reached. Tap a day to focus; tap selected day again to return to week view. Consumed/Remaining toggle (e.g. 2000 target, 600 eaten shows 1400), choice remembered. https://help.macrofactorapp.com/en/articles/225-understanding-the-widgets-at-the-top-of-the-dashboard , https://macrofactor.com/dashboard-revamp/

### Energy Balance widget
- Last 30 days (revamped to custom intervals in 4.0.0). Two tabs: Targets (blue intake bars, yellow dotted target line) and Expenditure (blue bars, orange dotted expenditure line). Equation under chart: average intake, average target or expenditure, and Difference (positive = surplus in Expenditure view). https://help.macrofactorapp.com/en/articles/225-understanding-the-widgets-at-the-top-of-the-dashboard , https://help.macrofactorapp.com/en/articles/224-interpreting-the-energy-balance-widget

### Daily Nutrition / "Food Log Focus"
- Row 1: calories remaining, consumed, daily target; row 2: macro intake vs target (remaining view shows what is left). Same 225 article.

### Expenditure, Weight Trend, Goal Progress tiles
- Weight Trend chart: pale line for scale weight, deep purple line for trend; "Current Trend" stat. https://help.macrofactorapp.com/en/articles/21-weight-trend
- Goal Progress: for gain/loss a waterfall chart (Week 0 bar = goal size, weekly bars lighter for progress and darker for regress, gray bar for remaining); for maintenance a dial with target weight in the centre showing Under/Over beyond 1.5 lb. https://help.macrofactorapp.com/en/articles/22-get-to-know-your-dashboard
- Habits Scale Weight tile: today's weight plus 7-day line; Nutrition tile: today's calories plus stacked weekly bars; tap opens longer graph with add/edit. Same article.

## 3. Analytics screens

- Charts: default or expanded full-screen edge-to-edge view (remembered); pinch and pan; tap-and-hold tooltip showing daily macros; interval choices listed as 3/7/14/30/90 days in the revamp post (post says six, lists five [U]). https://macrofactor.com/dashboard-revamp/
- ScreensDesign (current app, video-derived): analytics for expenditure, weight trend, energy balance, body fat, steps, macros, period tracking; range selectors such as 1W, 3M, 1Y; averaging modals; short educational cards; weight trend algorithm choice (V1/V2) in settings. https://screensdesign.com/apps/macrofactor-macro-tracker/
- Insights and streak data open in a bottom sheet ("Insights & Data") (revamp post via search summary).
- Weekly nutrition averages article exists (/18-view-weekly-nutrition-averages) but was not fetched.
- Not found: precise tooltip layouts or summary-stat rows per screen. [U]

## 4. Strategy / goals / check-in

- Strategy combines coaching, goal-setting and macro program. Check-in panel with live countdown; can check in up to 2 days early, move check-in day to any weekday, dismiss (reminds later); goal ring shows progress. Alert dot on the Strategy tab when available. https://macrofactor.com/dashboard-revamp/ , https://help.macrofactorapp.com/en/articles/247-introduction-to-check-ins-and-coaching-modules
- Check-in flow: tap Check-In; "MF Coach" introduces coaching modules (explain, optional questions, then guidance or an approved change); completion screen lets you permanently dismiss modules; decline option; Fast Check-In skips modules (More > Strategy). Same 247 article.
- Button row under the Strategy header is swipeable (includes Change Check-in Day) (search summary of /124-change-your-check-in-day).
- Coached/Collaborative/Manual program modes; adherence-neutral algorithm (App Store listing).

## 5. Onboarding (ScreensDesign, https://screensdesign.com/apps/macrofactor-macro-tracker/)

One question per screen with Next button. Order: welcome (Get Started / Log In) > privacy consent > health permissions > basics (sex, DOB, height, weight sliders/pickers) > weight history cards > activity profile (body fat range grid, exercise, lifting/cardio) > chat-style TDEE explanation > testimonials > acquisition survey > goal cards, target/rate sliders, goal summary with budget and end date > program setup (diet, calorie floor, training type, shifted calorie days, protein cards) > loading "Set New Program" then weekly macro summary > swipeable feature intro > paywall (monthly/6-month/annual, annual preselected) > account creation (Apple/Google/email) > email verification > 30-day timeline > legal consent. Paywall comes before account creation. New Pentagram illustrations and animations appear in onboarding and check-in (https://macrofactor.com/new-look/).

## 6. Visual system

- Rebrand (page updated Sept 16, 2025) with Pentagram: new logo set (wordmark, stacked wordmark, monogram), custom typeface "Macro Sans" for headlines and key messages, redesigned and more consistent food icons with better icon matching, space-themed illustrations and animations, tied to the MacroFactor Workouts launch. https://macrofactor.com/new-look/ , https://www.pentagram.com/work/macrofactor
- Brand palette: black #000000 and white #FFFFFF primary; supporting blue #215CDA, purple #A101C9, green #08C343, orange #CE5400, used mainly for icons and illustrations. Brand page names DM Sans for external designs using app images (the in-app body font is not stated). https://macrofactor.com/brand-guidelines/
- In-app chart colours seen in docs: blue intake bars, yellow dotted target line, orange dotted expenditure line, deep purple weight trend, black/white target-met state. Specific macro colour assignments (protein/fat/carb) are not documented in text; Android widget "MacroFactor theme" colour-codes nutrients (https://macrofactor.com/version-4-1-0/). [macro colour mapping U]
- Dashboard style described as modern, colourful, adherence-neutral (revamp post).
- Themes: dark mode and theme selection and app icon choice exist (ScreensDesign). Widgets: MacroFactor theme or Material (wallpaper-harmonised) theme, both follow system light/dark (4.1.0, Dec 2, 2024). In-app dynamic colour not confirmed. [U]
- Android home widgets: Nutrient Collection (4 nutrients with bars), Collection with Shortcuts (circular progress + 3 percents + 3 shortcuts), Nutrient Focus, Current & Remaining text widget (4.1.0). The 2025 annual report mentions refreshed Android widgets. https://macrofactor.com/annual-report-2025/
- Card density, corner radius, motion curves, and font sizes: no source text; obtain from screenshots. [U]

## Top 10 patterns worth imitating in an Android Compose app

1. Selectable week bars: tap a day to focus, tap again to return to the week summary; box around the selected day (Nutrition & Targets).
2. Consumed/Remaining toggle, persisted, switching the numeric readouts (and "% of target" as a third mode on tiles).
3. Target line on each bar that changes from gray to bold black/white on hit: a neutral, non-judgmental "goal met" cue, no red/green shaming.
4. Dashboard as ordered sections (Insights, Habits, Nutrition, Body, General) with per-tile toggles, up/down reordering, swipe-to-remove, and reset to defaults; stored as a simple ordered list.
5. "See All" from each section into an inner dashboard, keeping the main screen compact.
6. Energy Balance bars plus dotted reference line with a three-number equation (avg intake, avg target/expenditure, difference) and a Targets/Expenditure tab switch.
7. Weight chart with pale raw line plus bold smoothed trend line and a single "current trend" stat.
8. Charts with compact view and remembered full-screen edge-to-edge mode, pinch/pan, tap-and-hold tooltip, and range chips (1W/3M/1Y style).
9. Floating shortcuts toolbar with presets (search+barcode, +custom, four coloured, none) that fades on scroll, plus a centre "+" opening an actions sheet.
10. Restrained palette: black/white surfaces with sparse saturated accent colours for data and illustration; goal ring and waterfall/dial visuals for goal progress; check-in countdown panel with an alert dot on the Strategy tab.
