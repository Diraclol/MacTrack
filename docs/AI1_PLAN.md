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

## Remaining

- Review the photo-weight layout on Pixel with a real attachment.
- Try a real weighed food photo with a configured model; compare with its known label/recipe and
  retain the estimate/uncertainty wording. No such accuracy claim is made by the automated tests.
- Design and implement menu-photo assistance for cutting/bulking as a separate slice.
