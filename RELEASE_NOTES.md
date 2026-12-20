# Release Notes — Expenseless v4.5.0

**Release Date:** December 20, 2026  
**Version Code:** `47` · **Room Schema:** `AppDatabase v17` (unchanged) · **Backup Schema:** `v15` (unchanged)

## Highlights — Annual Tax & Year-End Financial Pack

### New Features
- **Annual Tax Pack Builder (`AnnualTaxPackBuilder.kt`)**: Consolidates calendar-year income, spend, net savings, savings rate, NDF totals, mileage allowance, and top spending categories.
- **1-Click Annual PDF Exporter (`AnnualTaxPdfExporter.kt`)**: Generates an accountant-ready A4 PDF via native `android.graphics.pdf.PdfDocument`, shareable through `FileProvider`.
- **Year-over-Year Comparison (`YearOverYearCalculator.kt`)**: Compares current vs previous year spend, income, savings deltas, and percent change.

### Live UI Entry Points
- **Hubs (`HubsToolsScreen.kt`)**: Added **Annual Tax Pack** card under `SHARED & WORK TOOLS` opening `AnnualReportSheet.kt` (`Tax Pack` & `YoY Compare` tabs).

### Verification
- Pure-JVM unit tests added: `AnnualTaxAndYoYTest.kt`.
