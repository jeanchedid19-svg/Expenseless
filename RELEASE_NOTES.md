# Release Notes — Expenseless v4.5.1

**Release Date:** December 20, 2026  
**Version Code:** `48` · **Room Schema:** `AppDatabase v17` (unchanged) · **Backup Schema:** `v15` (unchanged)

## Highlights — Complete v4.5.0 Scope & Roadmap Sync

### New Features
- **Shared Native PDF Engine (`PdfDocumentEngine.kt`)**: Centralized A4 layout primitives, headers/footers, pagination, and print-safe typography. Refactored `AnnualTaxPdfExporter.kt` to use it.
- **Year-in-Review AI Brief (`YearInReviewContextBuilder.kt` & `AnnualReportSheet.kt`)**: Added the **`AI Review`** 3rd tab inside `AnnualReportSheet.kt` with a privacy-safe anonymized summary and 1-tap **Copy Brief for Gemini**.
- **Gemini Native Audio Recorder (`VoiceAudioRecorder.kt`)**: Native `MediaRecorder` wrapper (16 kHz mono AAC/M4A, 30-second cap, guaranteed temp file cleanup in `finally`).
- **Voice Expense Validation Mapper (`GeminiVoiceExpenseMapper.kt`)**: Pure-JVM validator guarding against hallucinated card/category IDs and invalid amounts.

### Documentation & Tests
- Updated `roadmap.md` checkmarks (`[x]`) for all implemented features across `v4.1.0` – `v4.5.1`.
- Added `YearInReviewAndVoiceMapperTest.kt`.
