# Expenseless v4.6.0 Release Notes

**Release Date:** 2026-12-20  
**Version Code:** `52` · **Room Schema:** `v17` (unchanged) · **Backup Schema:** `v15` (unchanged)

## Highlights
- **Gemini Helium Default & Task-Aware Model Routing**: Promoted `gemini-helium` as the default model across Financial Coach, Investment Co-Pilot, and Annual Review, with fallback chain `gemini-helium → gemini-4-hydrogen → gemini-3.8-flash → gemini-3.5-flash-lite`.
- **Silent Downgrade & Prefix-Match Fixes**: Removed `gemini-4-hydrogen` from `LEGACY_DEFAULT_MODEL_IDS` so user-selected `gemini-4-hydrogen` is preserved. Added `isModernThinkingModel(modelId)` so `gemini-helium` properly omits `temperature` and emits `thinkingConfig`.
- **Expanded Thinking Levels (`minimal` – `xhigh`)**: Added `minimal` and `xhigh` thinking presets in Settings and model-aware clamping in `GeminiAdvisorService`.
- **Voice Audio Security & Schema Hardening**: Moved `extractExpenseFromAudio()` API key authentication to the `x-goog-api-key` header, URL-encoded model IDs, added strict `responseSchema` + `thinkingConfig` (`MINIMAL` / `LOW`), and aligned HTTP `429`/`404`/`503` fallback retries.
- **Extended Voice Extraction Fields**: `GeminiVoiceExpenseMapper` now validates `dateIso` and `splitLegs`; `AddTransactionSheet` now applies `tripTag`, `isNdf`, `dateIso`, and uses `GeminiAdvisorService.PREF_GEMINI_MODEL_ID`.
- **SSE Streaming & Vision / Year-in-Review Foundations**: Added `sendMessageStreaming()` with `GeminiStreamingParser` (suppressing `thought: true` parts), `generateYearInReviewBrief()`, and `extractReceiptStructured()` with `GeminiVisionReceiptParser` (TVA & Edenred/Swile split computation).
- **1-Tap API Key & Tier Tester**: Added **Test Key & Tier** diagnostic in Settings (`GeminiAdvisorService.testConnection()`) displaying latency, Free/Paid tier hints, and clear HTTP error messages.

## Tests
- Updated `GeminiAdvisorConfigTest` for `gemini-helium`, `isModernThinkingModel`, `minimal`/`xhigh`, and fallback chain order.
- Added `GeminiStreamingParserTest` and `GeminiVisionReceiptParserTest`.
