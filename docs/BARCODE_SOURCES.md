# Barcode nutrition sources — RESEARCH-2

Checked 2026-12-16. Keep Open Food Facts as the primary branded/barcode source. No additional
provider is needed for this release; evaluate USDA only after collecting representative OFF misses.
No API accounts or paid subscriptions were created.

## Options

- **Open Food Facts:** read operations need no API key; identify the app with a custom User-Agent.
  Search and product lookups have separate rate limits. The current documentation lists 10 search
  requests/minute/IP and 15 product reads/minute/IP and discourages search-as-you-type.
  MacTrack should pace requests across UI and AI call sites, rather than relying only on debounce.
  [Official API guide](https://openfoodfacts.github.io/documentation/docs/Product-Opener/api/)
  and [authentication guide](https://openfoodfacts.github.io/openfoodfacts-server/api/).
- **USDA FoodData Central:** plausible optional fallback. Branded records expose GTIN/UPC alongside
  nutrient data. A data.gov key is required; the standard documented limit is 1,000 requests/hour/IP.
  Data is public domain/CC0. DEMO_KEY is for evaluation, with 30/hour and 50/day limits.
  Exact barcode identity must be verified on returned records, not inferred from a text-search hit.
  [API guide and schema](https://fdc.nal.usda.gov/api-guide/),
  [branded documentation](https://fdc.nal.usda.gov/docs/Branded_Foods_Documentation_Apr2024.pdf).
- **Nutritionix:** structured branded nutrition by UPC is supported at `/v2/search/item` with app-ID
  and app-key authentication. Caching restrictions require product-fit review before integration.
  [Endpoint](https://docx.syndigo.com/developers/docs/search-item-endpoint),
  [caching FAQ](https://docx.syndigo.com/developers/docs/faqs).
- **Edamam:** supports barcode search and nutrients, but its documented caching permissions are
  plan-dependent and limited; eligible cached data requires continuing subscription and user-account
  restrictions. That conflicts with MacTrack's current account-free, persistent local food library.
  [Product and caching terms](https://developer.edamam.com/food-database-api).
- **Barcode Lookup:** supports broad product metadata and a nutrition-facts string, rather than a
  consistently structured nutrient record. Requires a key and a subscription after evaluation.
  Not a direct replacement for the app's nutrient mapper.
  [Official API](https://www.barcodelookup.com/api).

## Follow-up

SEARCH-3 implemented: separate cancellable admission queues in the shared OFF repository use
6.1-second search spacing and 4.1-second product spacing. Four deterministic unit tests cover
idle time, queued concurrency, cancellation without slot reservation, and independent budgets.
CNF/custom food search remains immediate and offline. These are per-process admission limits,
not a guarantee against quota usage by other apps/users behind the same IP or across app restarts.
Before adding USDA, gather real missed Canadian product codes, measure useful matches, and design
optional key storage plus a source mapper. Preserve frozen meal-entry snapshots and attribution.
Research completion does not approve a provider or schema change.
