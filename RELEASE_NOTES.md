# Expenseless v3.1.1 — Envelope CRUD & Full Overview Integration

## New Features & Improvements
- **Full Create / Edit / Delete Flow in `EnvelopeManagerSheet.kt`**:
  - Added **New**, **Edit**, and **Delete** actions for category envelopes persisted directly via `EnvelopeDao`.
  - Pick any category (including categories with 0 € spend this cycle), set monthly cap, choose rollover strategy (`RESET_MONTHLY`, `ROLLOVER_SURPLUS`, `ROLLOVER_BOTH`, `SINKING_FUND`), and configure optional rollover cap or sinking fund target.
- **Dashboard Wiring (`DashboardScreen.kt`)**:
  - `Envelopes`, `What-If`, and `Cool-Off` buttons are live on Overview with real-time Room persistence for envelopes and cooling-off items.
