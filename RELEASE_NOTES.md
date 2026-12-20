# Release Notes — Expenseless v4.5.2

**Release Date:** December 20, 2026  
**Version Code:** `49` · **Room Schema:** `AppDatabase v17` (unchanged) · **Backup Schema:** `v15` (unchanged)

## Highlights — Live Gemini Native Audio Voice Integration

- **Live Mic Integration (`AddTransactionSheet.kt`)**: Tapping the microphone inside the Quick Entry bar now records inline via `VoiceAudioRecorder` (16 kHz mono AAC/M4A, guaranteed temp-file deletion in `finally`) whenever `PREF_GEMINI_API_KEY` is configured, and gracefully falls back to Android's `RecognizerIntent` popup otherwise.
- **Gemini Multimodal Audio API (`GeminiAdvisorService.kt`)**: Added `extractExpenseFromAudio(...)` sending inline Base64 `audio/mp4` with structured JSON output and strict ID validation via `GeminiVoiceExpenseMapper`.
