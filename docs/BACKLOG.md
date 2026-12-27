# MacTrack — Backlog

Deferred work, organized by what blocks it: **schema-migration-gated** (needs a Room migration + a
build so KSP regenerates the schema JSON), **follow-ups** (UI/feature work with no schema), and
**accounts, roles & AI** (needs a backend and product decisions). Shipped work is checked off at the
bottom. Item codes (SCHEMA-n, UI-n, ACCT-n, AI-n, REL-n) cross-reference commits.

Current status is in [MACTRACK_STATE.md](MACTRACK_STATE.md); the architecture in
[ENGINEERING_SUMMARY.md](ENGINEERING_SUMMARY.md); the threat model in [SECURITY.md](SECURITY.md).

---

## Open

### Schema-migration-gated

Each needs a `Migration(N-1, N)`, a database version bump, and a device build so KSP regenerates
`app/schemas/.../N.json` (currently v10) — done one migration at a time, never destructive.

- [x] **PROF-1: Profile name.** Optional local name requested during onboarding and editable/clearable
      on Profile. Additive `Migration(8,9)` and exported v9 schema; names survive goal reassessment
      and JSON backup/restore. Verified with 53 JVM tests and six Android emulator tests
      (five Food Log regressions plus the v8 migration/profile/backup regression), 2026-12-16.

### Follow-ups (no schema)

- [x] **SEARCH-4: Improve suggested food portions for CNF and Open Food Facts.** Use practical,
      food-specific household measures and gram amounts from the Canadian Nutrient File.
      For Open Food Facts, prefer the package's declared serving when it can be interpreted reliably
      in barcode scans, branded search, and product lookup. Handle missing or inconsistent serving
      data with a clearly labelled weight-based fallback. Use the same defaults in search, Quick Add
      from results, and food detail, and keep previously logged portions intact. Verified with
      `OffServingParserTest` and `CnfPortionSelectionTest` + full JVM unit tests, 2026-12-16.
- [x] **RESEARCH-2: Other barcode nutrition databases.** Rechecked official provider docs,
      2026-12-16. Keep OFF primary; USDA is the optional candidate if real missing-code coverage
      justifies key/configuration work. Commercial providers have credential/caching tradeoffs.
      Findings and follow-up in [BARCODE_SOURCES.md](BARCODE_SOURCES.md).
- [x] **SEARCH-3: Pace Open Food Facts requests.** Shared repository spaces search requests
      by 6.1 seconds and product reads by 4.1 seconds using separate cancellable queues. First
      requests are immediate; cancelled waiters consume no future slot. Local search stays immediate.
      Debug build and all 57 JVM tests pass, including four pacing regressions, 2026-12-16.
- [x] **UI-22: Share nutrient-ring drawing.** Food Log, food detail and food editor now use
      one drawing component, preserving dimensions, colours, labels and stroke widths. Debug build
      and all five Food Log emulator tests pass, 2026-12-16.
- [x] **UI-10: Instrumented tests.** Five cases covering day-strip selection, totals modes,
      swipe-to-reveal with confirmed deletion, replacing a two-decimal edit amount, and historical goals pass on
      the isolated Android 16 emulator as of 2026-12-15. Both APK builds
      pass, and all 53 current JVM tests are green. The test suite and Espresso 3.7.0 compatibility
      fix are included in the verified UI checkpoint. Repeatable
      checks are in [BACKLOG_WORKFLOW.md](BACKLOG_WORKFLOW.md).
- [x] **UI-20: Edit-sheet first input.** Use the shared keypad's replacement flag so the first
      digit replaces a prefilled amount, including two-decimal values such as `1.25`. Reproduced
      and fixed on the emulator; the test checks both saved amount and scaled calories. Verified
      with all five Food Log tests and 53 JVM tests in the verified UI checkpoint.
- [x] **UI-21: Historical Food Log goals.** The selected day now reads the latest goal created before
      the next local day's start. Changing days refreshes the goal. The emulator regression verifies
      that a new goal at midnight applies to its own day and not the preceding day. Query-only fix,
      no schema change. All five Food Log tests and 53 JVM tests pass in the verified UI checkpoint.

### Accounts, roles & AI (needs a backend + product decisions)

Backend decided: **Supabase** (Postgres + Auth + Row-Level Security + a Kotlin SDK) — it supplies the
server-side role enforcement the security model requires with minimal backend to build. Neon and Convex
were both evaluated and rejected ([BACKEND_RESEARCH.md](BACKEND_RESEARCH.md)). Accounts remain scheduled after the public release. AI-3 was explicitly reopened and completed
before release at the user’s request.

- [ ] **ACCT-1: Auth + accounts.** Google + email/password sign-in; three roles (admin / Btester /
      regular) enforced server-side via a JWT claim + RLS; no admin credential in the repo. Full design
      — schema, RLS, optional-auth, last-write-wins + tombstone sync, Room migration 10->11, and a phased
      rollout — is in [SUPABASE_PLAN.md](SUPABASE_PLAN.md). Parked post-release.
- [ ] **ACCT-2: Shared food database.** A moderated `shared_foods` table Btesters can grow, with
      server-side validation and rate-limiting so it can't be poisoned. SUPABASE_PLAN §2b/§3; Phase 4.
- [x] **AI-1: Vision extras (opt-in, bring-your-own Gemini key).** Photo + a weight for a more accurate
      estimate; a menu photo -> cutting/bulking suggestion. Provider defaults to Gemini (bring-your-own AI
      Studio key; model access and quotas vary). Slices 1-3 (chat, vision, log-this) already shipped; these
      are further use cases. Photo weight input is built: optional grams beside the attachment,
      dot/comma decimals, validated before Send, included in the visible user message and cleared
      when the attachment is removed/replaced/sent. Menu-photo assistance now requires an explicit
      Cutting/Bulking choice per photo and keeps comparisons advisory, with no log/save actions.
      A real 417 g Nutrition5k fruit-photo trial passed ([comparison](validation/AI1_REAL_FOOD.md)),
      and range-aware nutrition review (`943efe7`) now prefills midpoints while showing original
      ranges. Debug build, 65+ JVM tests, 29 offline emulator tests, and two live synthetic-menu
      trials pass, 2026-12-16. See [AI1_PLAN.md](AI1_PLAN.md).
      The key stays encrypted, never embedded.
- [x] **AI-3: Read-only tools and daily context.** Reopened and verified at the user’s request,
      2026-12-16. Saved/CNF food search, OFF barcode lookup and selected-day historical goals/totals
      are wired through real function calls. Preserves provider metadata, validates arguments and
      bounds tool rounds; no write tools. Nine tool regressions, three live Gemini UI tests and
      57 JVM tests pass. Privacy disclosures updated. See [AI3_PLAN.md](AI3_PLAN.md).
- [x] **AI-4: Ingredient list -> recipe/meal.** Verified 2026-12-16. Real Gemini
      `gemini-3.5-flash-lite` streaming calls pass two emulator UI tests: recipe and meal previews,
      correct totals, nothing saved before confirmation, and correct Kitchen rows after Save.
      Six offline integration tests cover parsing, saved foods, bundled CNF resolution, skipped
      ingredients and persistence; non-finite quantities are rejected. Neon remains quota-blocked
      for the tested project, independently of feature completion. See [AI4_PLAN.md](AI4_PLAN.md)
      and [GEMINI_MODELS.md](GEMINI_MODELS.md).

### Profile front-door

- [x] **PROF-3: Onboarding account choice.** Welcome screen offers "Create an account" and
      "Continue without an account". Account creation explains that accounts are coming soon and
      offers the local setup path. Back from the first setup step returns to the welcome screen.
      Debug build and two isolated emulator interaction tests pass, 2026-12-16. Real sign-up remains ACCT-1.

### Release prep

- [x] **REL-2: Branding.** Launcher icon, splash and About mark are shipped. Per the user’s
      2026-12-16 placement choice, the existing mark now appears beside Dashboard, More, AI and
      onboarding headings, tinted with the theme accent. Back-button headers stay unchanged.
      Debug build passes; Pixel visual review approved by the user, 2026-12-16. iOS icons remain N/A.

## Retired

- **I18N-1: French localisation (fr-CA).** Retired at the user’s request, 2026-12-16.
- **DEV-1: Local orchestration tooling.** Retired at the user’s request, 2026-12-16.
  Launcher/provider setup was already removed; remaining tracked candidate patches are removed,
  and local runtime state is archived under ignored build artifacts. No orchestration work is queued.

## Parked

- **Social feed** — a low-priority "probably not". Not built toward unless revived.

---

## Shipped

### Schema (DB v1 -> v10)

- [x] **SCHEMA-1: Favourites** (v3) — heart custom foods; a Favorites section in search.
- [x] **SCHEMA-2: Caffeine** (v4) — `caffeineMg` on entries/foods, through totals and the food log.
- [x] **SCHEMA-3: Barcode + emoji/icon** (v5) — nullable `barcode`/`emoji` on foods; an emoji picker.
- [x] **SCHEMA-4: Recipe model** (v6) — `Recipe` + `RecipeIngredient`, per-serving mapping, logging.
- [x] **SCHEMA-5: Meal-type column** (v7) — shipped, but the UI was reverted; the column is dormant.
- [x] **SCHEMA-6: Body fat** (v8) — nullable `bodyFatPct`; enables Katch-McArdle TDEE.
- [x] **Profile name** (v9) — see PROF-1 above.
- [x] **Recurring meals** (v10) — `recurring_meals`: a saved meal, an hour and weekdays (#36).

### December 2026 updates (PRs #24 to #36)

- [x] **Food log** — Now button, editing a logged recipe, and undo (#28); copy a day or hour to
      another date (#33); recurring meals with "Skip today" (#36).
- [x] **Food search** — drink calculator (#26); offline scan message, label calorie check and "Show
      grams first" (#30); retry and missing-calorie text on branded rows (#32); "Fits what's left"
      suggestions (#34).
- [x] **Weight and reminders** — smoothed weight trend (#27); week start day and an optional weigh-in
      reminder (#29); tapping the log reminder keeps queued foods and drafts (#31).
- [x] **Fixes** — guided repair of recipes and meals with missing ingredients (#24); streaks ignore
      future entries (#25); a race in the ingredient draft test (#35).

### Features / UI

- [x] **UI-1: JSON export / import** — every table to a user-picked file, restored by upsert.
- [x] **UI-2: Macro rings** on the food-log totals (a swipe view), all wrapped in one boxed row.
- [x] **UI-3: Trends screen** — metric/period selectors, a daily-average card, a Canvas bar chart.
- [x] **UI-4: Weight screen** — current + change, a log dialog with a date picker, a ranged trend graph.
- [x] **UI-5: Log reminder** — an opt-in daily 8 PM notification (AlarmManager), off by default.
- [x] **UI-6: Drag log items** between hour blocks (long-press + drag).
- [x] **UI-7: Ingredient picker** for Create Recipe / Create Meal (the food search in picker mode).
- [x] **UI-8: Nutrient detail screens** — per-nutrient trend + daily contributors; a dashboard card.
- [x] **UI-9: Barcode camera scanning** — CameraX + bundled ML Kit, offline; torch, gallery import, and
      a viewfinder; a scanned code checks saved foods first, then Open Food Facts.
- [x] **UI-11: Onboarding overhaul** — a stepped wizard with a TDEE reveal and goal adjustment.
- [x] **UI-12: Duplicate & edit** a food from the detail screen's overflow menu.
- [x] **UI-13: Food-log calendar** — a 12-month logged/missed calendar with streak stats.
- [x] **UI-14: Open Food Facts name search** — branded results alongside CNF + custom, debounced.
- [x] **UI-15: Favourite serving units** — pin up to 2 units to the front of every food's picker.
- [x] **UI-16: Coloured macro pills** on the food-log edit-sheet number pad.
- [x] **UI-17: Compact nutrient chips** on the nutrient-detail selector (one row, no wrap).
- [x] **UI-18: Outlined totals box** on the food log.
- [x] **UI-19: Scan button** in the food editor's barcode field (round-trips the scanned code back).
- [x] **SEARCH-2: CNF ranking + plurals** — starts-with ranking and simple singular/plural stemming.
- [x] **SCAN-1: Scan stabilisation** — require the same code across a few frames before accepting.
- [x] **PROF-2: Photo avatar** — pick a gallery photo (downscaled, app-internal) or an emoji.
- [x] **RESEARCH-1: PWA / iOS spike** — iOS via Compose Multiplatform, web via a thin PWA later
      ([PWA_IOS_SPIKE.md](PWA_IOS_SPIKE.md)). The domain/data/calc layers are kept Android-free.

### Release prep

- [x] **REL-1: README** — root README + MIT LICENSE (copyright Daniel Nguyen) + a screenshot gallery.
- [x] **REL-3: CI** — GitHub Actions runs unit tests + a debug build on every push/PR to `main`.
- [x] **REL-4: Docs index** — a navigable knowledge base over all project docs.

### v1 core

- [x] Onboarding + TDEE goal engine (Mifflin-St Jeor / Katch-McArdle, activity, goal, macro split).
- [x] Advanced goal types (recomp / maingain / lean bulk) behind a toggle.
- [x] Common-food search over the bundled CNF asset (read-only, opened outside Room).
- [x] Custom foods + a Kitchen browse of foods/meals/recipes; edit in place, swipe-to-delete.
- [x] Unified food search (All / Foods / Meals / Recipes / Quick add) + an in-memory cart.
- [x] Food detail with full portion units, a contribution-to-remaining card, and macro rings.
- [x] Food log: week strip + date navigation, hour blocks, macro pills, a micronutrient box, swipeable
      totals with a goal tick, swipe-to-delete.
- [x] Dashboard (Cals + Macros + nutrients cards, a logging heatmap) + a Profile with a changeable
      avatar.
- [x] Goals folded with Reassess (TDEE recalc or custom); a default-landing-screen setting.
- [x] Weight logging; a neutral-dark theme + a full blue light theme; a compact bottom-nav pill.
- [x] Security assessment ([SECURITY.md](SECURITY.md)).
