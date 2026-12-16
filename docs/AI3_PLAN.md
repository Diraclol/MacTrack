# AI-3 — Read-only assistant tools

Reopened and verified on 2026-12-16; no backend or schema migration is required.

## Scope

- `search_foods(query)`: up to five saved-food and five CNF matches, with source and serving basis.
- `lookup_barcode(barcode)`: OFF nutrition portions for a supplied 8–14-digit barcode; uses shared pacing.
- `get_daily_context()`: selected local date, historical goals, logged macro totals and remaining values.
  Missing goals stay null; negative remaining values express over-goal consumption.

No profile data or individual log rows are returned by daily context. Tools are read-only; existing
review controls still log estimates or save recipes/meals. AI screen/settings and README disclose
that requested food results and day aggregates go to the configured provider.

## Protocol

`AiClient.streamTurn` emits text and reassembled function calls. Calls are merged by stream index;
fragmented function names/arguments and provider metadata are preserved. The assistant message with
calls and every matching tool result are returned in order to the next model response. Up to three
tool rounds (four model responses), four calls per round; oversized calls, missing IDs and duplicate
IDs fail. Unknown tools/invalid arguments return structured errors. No endpoint fallback is attempted.
Tool history is local to the current user turn, so a later question can request fresh day context.

References: [Gemini OpenAI compatibility](https://aistudio.google.com/docs/openai),
[thought signatures](https://aistudio.google.com/docs/thought-signatures).

## Verification

Nine Android tests verify local search/serving basis, selected-day historical goals, aggregate-only
context, missing goals, invalid/write calls, fragmented/index-free parallel calls and metadata replay, tool response
ordering, loop limits and cancellation. Six AI-4 integration regressions pass alongside them.
Debug/test APK builds and 57 JVM tests pass. Three live Gemini 3.5 Flash-Lite UI tests pass:
1. Assistant requests both daily context and food search, then reports fixture values of 1,700
   calories remaining and 143 kcal/100 g for the saved egg, without writing any data.
2. AI-4 recipe preview and confirmed saving still pass with tools enabled.
3. AI-4 meal preview and confirmed saving still pass with tools enabled.

The live trial exposed Gemini parallel calls without stream indices; call-ID grouping now handles
that response shape and a regression covers it. XML evidence is in
`build/verification/ai3-final-20261216/results/`. Temporary credentials and isolated test preferences
were removed. Normal app AI settings and Pixel data were untouched by the tests.
OFF barcode execution reuses the existing paced lookup; no live OFF barcode call was required by
this trial. Name-based OFF search remains a possible later extension.

## Later extensions

Name-based OFF search, richer nutrient output and additional tool types can be separate slices.
There are no write tools, orchestration runtime or automatic model changes.
