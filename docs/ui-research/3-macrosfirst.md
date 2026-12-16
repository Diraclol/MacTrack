# MacrosFirst UX research (round 2: pages not previously covered)

Conventions: [I] = inferred from titles/text, not stated; [U] = uncertain. "MF" = MacrosFirst. All text paraphrased. Help-centre collection pages gave titles only; articles I opened are cited individually.
Gaps: no Google Play listing was retrievable (search returned only third-party aggregators); no direct Reddit MF-vs-MacroFactor thread was found; no YouTube descriptions retrieved. Screenshots were not viewable, so visual layout is partly [I].

## 1. Journal (daily log)
Sources: https://help.macrosfirst.com/en/articles/1-progress-rings-and-stars-in-the-journal , /76-customize-your-food-layout , /74-daily-meals , /40-display-optional-nutrients , /67-show-overages-in-red (all on help.macrosfirst.com/en/articles/), https://macrosfirst.com/features/micronutrients/
Layout top to bottom (order partly [I]):
1. Date strip / calendar at top showing daily progress rings; with the calendar open, a month view. Days within +/-5% of the calorie goal get a gold star (calories only, not macros). Rings for calories and each macro glow when within +/-5% of target.
2. Header totals for calories and macros, plus up to 4 pinned nutrients (of 57) alongside them. Tap a pinned nutrient to open its report; long-press to replace/remove it.
3. Meal sections (named, orderable, optionally each with its own targets). Foods listed under each meal; "+" next to each meal opens search for that meal.
4. Plus: recurring foods appear as striped placeholders that do not count in reports or streaks until you act on that day (log them, edit them, or log anything else, which converts them to real entries).
Interactions: tap today's target in the Journal to open a sheet of Saved Targets for a one-off date override (Plus; free users get a plain date override) (https://macrosfirst.com/features/carb-cycling/). Help articles also list: copy meals/whole days to another day, move foods between meals, hide foods in a meal, save a logged meal as a reusable meal, reorder meals, add/edit meals, show the time a meal was logged, quick-add water and alcohol (titles only: https://help.macrosfirst.com/en/collections/1-food-log).
States: empty days inherit the meal schedule; days with logged foods are never rewritten by schedule edits (https://help.macrosfirst.com/en/articles/74-daily-meals). Each day must keep at least one meal.
Quick Track: from a meal's "+", then the "+" at top right of search, then "Quick Track"; enter any nutrients; calories auto-compute from macros if blank; name optional, defaults to "Quick Track @ <time>" (https://help.macrosfirst.com/en/articles/25-quick-track).
Display settings (More > Food Layout, live preview on top, synced to account): text size Smaller/Regular/Bigger; food icons on/off; coloured macros vs plain; show grams next to serving (off by default, e.g. "3 cookie (30 g)") (https://help.macrosfirst.com/en/articles/76-customize-your-food-layout). More > Display > "Show Overages in Red": a macro total turns red in the Journal header and in any meal with its own goals; explicitly optional because users split on it (https://help.macrosfirst.com/en/articles/67-show-overages-in-red). Week start day setting and nutrient visibility also exist (https://help.macrosfirst.com/en/collections/6-reporting).
Praise: IIFYM review calls it fast, clean, easy to learn (ease of use 9/10) and likes per-meal macro setting and alcohol converted into carbs/fat so totals reconcile (https://iifym.com/blog/best-macro-tracking-app/). Complaint there: an extra confirmation tap when logging, and users cannot submit corrections to food data.

## 2. Food search / add flow
Sources: https://macrosfirst.com/features/food-database/ , https://macrosfirst.com/features/ai-food-logging/
- Results are grouped in four sections: Recent, Saved (your own foods), Core Foods (lab/USDA-type, 28k+, all 57 nutrients), Branded Foods (label data, ~14 nutrients). Search by name or barcode; barcode scans search Branded plus your custom foods that carry a barcode.
- Fixing a wrong entry: "..." > Create Copy > edit numbers > log the copy; the copy stays in your account.
- Create food: "+" > Create Food, by typing, Scan Nutrition Label, or (after a failed barcode) two photos. Stored under More > Saved Foods, Meals & Recipes.
- Claims "every food verified"; user submissions only appear after verification; AI-built foods are marked with a sparkle and are unverified. Vendor claims [U].
- Help articles: favourite serving units, auto-calculate portions, filter/sort recents (titles only).
- AI Search (Plus, 7-day trial): text, voice, photo (camera or gallery) with an optional notes field; result splits a dish into ingredients, each with serving and macros. Tap food to change serving; swipe left to swap/remove; swipe left on a dish and tap split icon to see ingredients; checkmark logs the meal with totals updating live. Photo mode adds unseen ingredients (e.g. cooking oil), editable. AI identifies foods/portions but nutrient values come from the database. Can paste an ingredient list or import a recipe from a URL. Lock-screen widget, Siri and long-press app icon open AI Search directly (iOS only; skip for Android, though an Android app shortcut/widget is analogous). Source: https://macrosfirst.com/features/ai-food-logging/
- Free: search, barcode, label scan, custom foods. MacroFactor's offline equivalent of AI is irrelevant to MacTrack (offline), but the "review list with swipe actions then one confirm" pattern transfers.

## 3. Nutrients screens
Source: https://macrosfirst.com/features/micronutrients/ , https://help.macrosfirst.com/en/articles/40-display-optional-nutrients
- Dashboard "Nutrients" section: up to 10 pinned nutrients with amount vs target and percent. Journal pins up to 4. More > Nutrients > Nutrient Visibility hides nutrients but keeps their history.
- Nutrients screen: calories/macros, carb and fat sub-detail, then every nutrient against today's target. Nutrient detail: average, chart, target, top food sources, daily history.
- Each nutrient has minimum / goal / maximum (US DRI and EFSA; lower min, higher goal, higher max when they differ); caffeine/alcohol/trans fat are max-only; fibre scales with carbs; amino acids scale with protein; custom ranges are Plus.
- Chart: daily bars against the range band and goal line, range presets, pinch-zoom, drag through time, press-and-hold a day for the exact amount.
- "Data Completeness" flag warns when a total is understated because logged foods lack that nutrient. Strong honesty pattern.
- Nutrition Report: day or averaged over a range; Top Sources (free: one day; Plus: any range); Meal Nutrients Report (Plus).

## 4. Nutrient Mode number pad
Pick a nutrient, enter an amount, app solves the serving (https://macrosfirst.com/features/micronutrients/). MacroFactor's solver covers only kcal/P/C/F, per MF's own comparison page (biased) (https://macrosfirst.com/compare/macrofactor/).

## 5. Plan tab (targets)
Sources: https://macrosfirst.com/features/carb-cycling/ , https://help.macrosfirst.com/en/collections/8-goals-nutrition-plans-and-expenditure , https://help.macrosfirst.com/en/articles/89-weekly-check-in
- Manual plan: one bar per weekday with calorie/macro targets; tap a day, enter P/C/F in grams or percent, calories computed automatically; copy a day to others of the same type. Plus Saved Targets: named presets (Strength, Rest, Refeed) assigned to weekdays or single dates; editing a preset updates all days using it but not already-logged days. List shows each preset's macros and which weekdays use it.
- Autopilot: "Shift calories" gives chosen high days ~15% more than average and lowers the others, protein unchanged. Copilot: you split a weekly budget; lock days so check-ins adjust only unlocked ones.
- Weekly check-in (Plus): Plan tab shows a countdown; when due, a notification and a red dot on the tab. Three steps: (1) review log; auto-completes if every day reached at least 70% of target, otherwise mark under-logged days to exclude them; (2) weigh in (auto-complete if already weighed today; need at least two weigh-ins in 14 days); (3) review change in target, then "Accept changes" or "Skip, keep current plan". Progress is saved if you exit. Targets never change silently while due.
- Help titles: Expenditure chart, scale vs trend weight, energy balance (titles only, content [U]).
- Watch workout calories are not added to targets.

## 6. Daily Meals settings
Source: https://help.macrosfirst.com/en/articles/74-daily-meals . More > Daily Meals; each meal has name plus optional targets, edited from a "..." menu next to the meal name; free: one schedule for all 7 days; Plus: per-day schedules, copy a day, recurring foods. Editing rules never touch days with logged food. Note: article does not say how per-meal targets relate to daily totals [U].

## 7. Reporting
https://help.macrosfirst.com/en/collections/6-reporting (titles): Nutrition Report, macronutrient charting, body weight, download food log, favourite nutrients, nutrient chart navigation, top sources, hiding nutrients, home and lock-screen widgets, meal nutrients report, week start day, step tracking, "control how calories are reported" (Macro Math, 4/4/9, Plus per https://macrosfirst.com/plus/). Export: Excel/Google Sheets are Plus.

## 8. Custom foods / recipes / meals
https://help.macrosfirst.com/en/collections/4-custom-foods-recipes-and-meals (titles only): create/edit/copy foods, meals, recipes; import recipe from website; save from daily log; share via link; custom food icons; edit foods in the global database (copy-on-edit, see section 2).

## 9. Monetisation, coaching, Android
- Free tier is broad: database, barcode and label scan, recipes, custom macro targets, carb cycling, custom daily meals, 57 nutrients, Nutrition Report, one-day Top Sources, widgets, no ads claimed. Plus: $71.99/yr or $11.99/mo, adds auto targets, AI Search, Siri, recurring foods, any-range charts, custom micronutrient targets, notes, API, export (https://macrosfirst.com/plus/). A third-party catalogue says free Android users see annoying ads, contradicting the vendor [U] (https://apps.appfollow.io/android/macrosfirst-macro-tracker/com.ha.prepsmart?country=us).
- Coaching: client accepts a follow request; coach sees the log, charts, targets and weight via More > Friends (https://macrosfirst.com/coaching/). Irrelevant for offline MacTrack.
- Android package com.ha.prepsmart; vendor claims 4.8 on Play, aggregator shows 4.7 with ~2,000 reviews [U]. IIFYM cites 4.9 on App Store from ~23k reviews.

## MacrosFirst vs MacroFactor: where each one's UX is better
Caveat: the main source is MF's own page and is biased (https://macrosfirst.com/compare/macrofactor/); MacroFactor facts below are MF's claims unless a second source is named.
MacrosFirst better (per MF page, plus third parties where noted):
- Named meals with per-meal targets and recurring foods; MacroFactor uses an hourly timeline, no per-meal targets, saving a meal means saving a recipe (compare page).
- Manual targets: saved/named targets and copy-to-other-days; MacroFactor reportedly needs each day typed separately (compare page, [U]).
- Free tier: MacroFactor has none (compare page; also https://iifym.com/blog/best-macro-tracking-app/ which rates MF ease of use 9 vs 7).
- Simplicity: IIFYM calls MacroFactor's interface dense, with a learning curve on settings.
- Nutrient reporting: custom date ranges for Top Sources (MacroFactor only day/week/month per MF page); portion solver for any nutrient; alcohol converted to macros.
- Platform integration: Siri, widgets (iOS).
MacroFactor better:
- Expenditure algorithm: MF concedes MacroFactor's has run longer with more data (compare page); IIFYM praises its trend-weight smoothing and not penalising overage.
- Body progress: weights, measurements, progress photos, before/after, period tracking; MF's own page grants MacroFactor a clear win.
- Training companion app; verified database praised (IIFYM database accuracy 9 vs 7; MacroFactor size 6 vs 7, which contradicts the 1.36M vs 5M claim [U]).
- Logging action count: MF's own "speed index" gives MacrosFirst 22 vs 24 actions, so a negligible difference; label scanner reads other languages.
Reddit: no direct thread found; a Reddit-summary page was likely generated and was not used (https://macaron.im/playbook/macrofactor-reddit-reviews). Other competitor-written comparison (biased): https://dev.to/chowdownapp/chowdown-vs-macrosfirst-best-free-macro-tracker-compared-2026-55j3 notes clean UX, auto-calculated friendly servings like "1 medium bowl", but manual search friction.

## Top 10 patterns worth imitating in an Android Compose app (ranked)
1. Search results grouped into Recent / Saved / Core / Branded sections (we can use Recent / My foods / Database) with recents pinned at top. Low effort, high daily value.
2. "Create Copy" to edit any database food into a personal one rather than mutating the original.
3. Named meals with optional per-meal targets, editable via a "..." menu on the meal header; edits never rewrite days that already have entries.
4. Saved Targets: named day types (Rest, Training, Refeed) assigned to weekdays and overridable for one date from a sheet opened by tapping the target in the Journal.
5. Progress rings and a gold star within +/-5% of the calorie goal, shown in a weekly/monthly calendar strip. Cheap Canvas drawing.
6. Food Layout settings with live preview (text size, icons, coloured macros, grams beside serving) plus an optional "overages in red" toggle (users are split, so keep it a setting).
7. Pinned nutrients: 4 in Journal header, long-press to swap, drag to reorder; hidden nutrients keep history.
8. Nutrient chart with min/goal/max band, range presets, pinch-zoom, long-press for exact value, plus a Data Completeness warning when logs lack nutrient data.
9. Quick Track: name-optional entry where calories derive from macros when blank, auto-named "Quick Track @ time".
10. Weekly check-in as a resumable 3-step wizard (review log excluding under-logged days, weigh in, accept/skip) with a red-dot tab badge; targets never change without consent. Only relevant if MacTrack adds adaptive targets; the "exclude under-logged days" idea is useful even without it. Runner-up: striped placeholder rows for scheduled foods that only count once acted on.
