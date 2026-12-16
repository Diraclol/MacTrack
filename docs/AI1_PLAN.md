# AI-1 — Vision extras

## Photo + weight input (built, 2026-12-16)

Attaching a photo shows an optional food-weight field in grams. Blank keeps the existing photo
prompt. Dot/comma decimals are accepted; zero, negative, invalid and non-finite weights block Send
in both UI and ViewModel. The visible user message includes the canonical weight, excludes the
container and asks the model to state assumptions/uncertainty. Weight is attachment-scoped in the
ViewModel, survives screen recreation with the photo, and clears on replacement/removal/submission.

The photo follows the existing image request path. Estimates still require review before logging.
No database schema, model choice, credential storage or provider endpoint changes.

Verification: debug/test APK builds, 61 JVM tests and 12 Android tests pass (three photo-input
interactions plus nine assistant-tool regressions). Photo-input tests use a generated one-pixel
fixture and an intentionally invalid URL; they validate preparation/state, not model accuracy.
Evidence: `build/verification/photo-weight-20261216/results/`.

## Menu-photo assistance (built, 2026-12-16)

User decision: choose Cutting or Bulking for each menu photo, rather than guessing from profile
or daily macros. Attach a photo, choose Menu photo, then select a goal. Send is disabled until a
goal is chosen; the ViewModel also rejects goal-less menu submissions. Switching modes clears
stale food weight; replacing/removing/sending the photo resets mode and goal for the next attachment.

The generated visible request asks for up to three visible options, printed nutrition where present,
estimates/unknowns where absent, and a clearer image when text cannot be read. Available day context
is explicitly tied to its selected date and missing goals are not assumed. Image text is treated as
menu data. Goal selection is advice context, not a change to stored goals.

Menu replies cannot show Log this, and the menu path bypasses recipe/meal build parsing. The model
has no write tools. Normal food-photo and text workflows retain their existing review/save behavior.

Verification: debug/test APK builds and all 65 JVM tests pass. Fifteen offline emulator tests
pass (six photo/menu-input cases plus nine assistant-tool regressions). Two live Gemini 3.5
Flash-Lite UI tests pass, one per menu goal. They read a synthetic menu with printed dish/calorie/
protein values, verify a visible-dish recommendation and listed nutrition, and confirm no log/save
controls or database writes. Temporary credentials/test preferences were removed. Evidence:
`build/verification/menu-offline-20261216/results/` and
`build/verification/menu-live-20261216/results/`. These tests do not demonstrate nutrition accuracy
for unlabelled food photography.

## Remaining

- Make nutrition review range-aware: the real-food trial exposed lower-endpoint prefills when
  the model returns ranges. Preserve uncertainty when choosing an editable estimate.
- Review the new menu controls on Pixel with a real menu attachment.

## Real-food validation input

`AiRecipeLiveTest#liveRealWeighedFoodValidation` accepts a real photo via `ai1PhotoFile` and
a separate reference JSON via `ai1ReferenceFile`, both basenames of files in the isolated
emulator app's private cache. The existing temporary-key argument is also required. The photo
passes through the production image encoder and weight field. Seeded foods/logs/goals are cleared
from the in-memory test database; reference numbers are withheld from the model.

The reference describes nutrition for the entire weighed portion, rather than per 100 g:

```json
{
  "weightGrams": 150,
  "source": "Actual package label or measured recipe",
  "portionNutrition": {"calories": 200, "protein": 20, "carbs": 15, "fat": 7}
}
```

These numbers are schema examples, not a food benchmark. The test records the raw reply, parsed
estimate, reference, and signed/absolute/relative differences under the `AI1Validation` log tag
and in the private cache result file. Zero reference nutrients have no relative-error
percentage. A passing request/UI check does not automatically declare nutrition accuracy; review
the actual comparison and uncertainty wording before closing AI-1.

One real-food trial completed using a 417 g Nutrition5k fruit plate. The model returned 165–200 kcal
against 190.01 kcal; carbohydrate range 38–46 g was below 48.034 g. Current parsing selects lower
endpoints, requiring follow-up. See [the full comparison](validation/AI1_REAL_FOOD.md).
