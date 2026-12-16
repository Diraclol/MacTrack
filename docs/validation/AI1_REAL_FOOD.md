# AI-1 real-food spot check — 2026-12-16

One live emulator trial passed through the production image encoder, weight field and Gemini
3.5 Flash-Lite request. Only the photo and 417 g weight were supplied; reference nutrition and
ingredient weights were withheld. The in-memory test database was cleared before inference.
No food was saved. The original photo's SHA-256 matched after transfer to the emulator.

Source: [Nutrition5k documentation](https://github.com/google-research-datasets/Nutrition5k),
[original photo](https://storage.googleapis.com/nutrition5k_dataset/nutrition5k_dataset/imagery/realsense_overhead/dish_1566838351/rgb.png),
and [dish metadata](https://storage.googleapis.com/nutrition5k_dataset/nutrition5k_dataset/metadata/dish_metadata_cafe1.csv).
Full provenance, selection criterion, hash and held-out ingredient masses are in
[nutrition5k-dish_1566838351.json](nutrition5k-dish_1566838351.json).
Attribution: Thames et al., *Nutrition5k: Towards Automatic Nutritional Understanding of Generic Food*,
CVPR 2021, [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Original image unchanged before
the app's normal JPEG encoding.

| Nutrient, entire 417 g plate | Dataset reference | Model reply range | Current review prefill | Prefill minus reference |
| --- | ---: | ---: | ---: | ---: |
| Calories (kcal) | 190.010 | 165–200 | 165 | -25.010 (-13.2%) |
| Protein (g) | 2.490 | 1.5–3.0 | 1.5 | -0.990 (-39.8%) |
| Carbohydrate (g) | 48.034 | 38–46 | 38 | -10.034 (-20.9%) |
| Fat (g) | 0.822 | 0.5–1.5 | 0.5 | -0.322 (-39.2%) |

The model identified mixed fruit and used the supplied total mass. It estimated watermelon 150 g,
pineapple 130 g, blackberries 70 g and raspberries 67 g. Its component calorie estimates sum to 175 kcal;
the top-level answer remained a range. It explicitly described uncertainty in visual proportions
and density. Calories, protein and fat references fall within the reported ranges; carbohydrates
are 2.034 g above the upper bound. Its claim to use CNF raw-fruit data is model wording, not an
independent verification of each nutrient source.

`MacroParser` currently takes the first number on each nutrient line, so a range becomes its
lower endpoint in the editable review form. These prefill errors must not be presented as errors
of the model's full range. Range-aware review remains a follow-up before closing AI-1.

This is one public dataset example, potentially present in model training, not a general accuracy
benchmark. Reference values derive from weighed ingredients and nutrient data rather than laboratory
analysis. Large relative protein/fat errors correspond to small absolute amounts on this fruit plate.

Verification: `AiRecipeLiveTest#liveRealWeighedFoodValidation`, direct Android instrumentation,
`OK (1 test)`. Earlier attempts stopped before inference because Windows stdin transfer truncated
the binary PNG; using `adb push` and checking the hash resolved the fixture transfer. No model-result
selection or accuracy threshold was used. Debug/test APKs compiled. Local raw result:
`build/verification/real-food-20261216/result.json`. Temporary key and emulator input files removed
after the trial.
