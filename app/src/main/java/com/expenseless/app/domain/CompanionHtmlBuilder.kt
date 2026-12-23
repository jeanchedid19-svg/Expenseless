package com.expenseless.app.domain

import java.util.Locale

data class CompanionTxRow(
    val dateIso: String,
    val place: String,
    val categoryName: String,
    val cardName: String,
    val amount: Double
)

data class CompanionCategoryRow(
    val name: String,
    val amount: Double,
    val sharePercent: Double
)

data class CompanionEnvelopeRow(
    val name: String,
    val spent: Double,
    val cap: Double
)

data class CompanionGoalRow(
    val name: String,
    val current: Double,
    val target: Double
)

data class CompanionDashboardSnapshot(
    val cycleLabel: String,
    val currencySymbol: String = "€",
    val spentInCycle: Double = 0.0,
    val monthlyBudget: Double = 0.0,
    val safeDailyAllowance: Double = 0.0,
    val daysRemaining: Int = 0,
    val netWorth: Double = 0.0,
    val categories: List<CompanionCategoryRow> = emptyList(),
    val recentTransactions: List<CompanionTxRow> = emptyList(),
    val envelopes: List<CompanionEnvelopeRow> = emptyList(),
    val goals: List<CompanionGoalRow> = emptyList()
)

/**
 * Pure Kotlin XSS-safe HTML + JSON renderer for the local Wi-Fi Web Companion.
 * Zero `android.*` imports.
 */
object CompanionHtmlBuilder {

    fun escapeHtml(raw: String): String {
        val sb = StringBuilder(raw.length + 16)
        for (ch in raw) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&#x27;")
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun escapeJson(raw: String): String {
        val sb = StringBuilder(raw.length + 8)
        for (ch in raw) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch.code < 0x20) {
                    sb.append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                } else {
                    sb.append(ch)
                }
            }
        }
        return sb.toString()
    }

    private fun formatMoney(amount: Double, symbol: String, maskAmounts: Boolean): String {
        return if (maskAmounts) {
            "•••• $symbol"
        } else {
            String.format(Locale.US, "%,.2f %s", amount, symbol)
        }
    }

    fun buildSummaryJson(
        snapshot: CompanionDashboardSnapshot,
        maskAmounts: Boolean = false
    ): String {
        val sym = escapeJson(snapshot.currencySymbol)
        val lbl = escapeJson(snapshot.cycleLabel)
        val spentStr = escapeJson(formatMoney(snapshot.spentInCycle, snapshot.currencySymbol, maskAmounts))
        val budgetStr = escapeJson(formatMoney(snapshot.monthlyBudget, snapshot.currencySymbol, maskAmounts))
        val nwStr = escapeJson(formatMoney(snapshot.netWorth, snapshot.currencySymbol, maskAmounts))
        val dailyStr = escapeJson(formatMoney(snapshot.safeDailyAllowance, snapshot.currencySymbol, maskAmounts))
        return buildString {
            append("{")
            append("\"cycleLabel\":\"$lbl\",")
            append("\"currency\":\"$sym\",")
            append("\"masked\":$maskAmounts,")
            append("\"daysRemaining\":${snapshot.daysRemaining},")
            append("\"spentDisplay\":\"$spentStr\",")
            append("\"budgetDisplay\":\"$budgetStr\",")
            append("\"dailyAllowanceDisplay\":\"$dailyStr\",")
            append("\"netWorthDisplay\":\"$nwStr\",")
            if (!maskAmounts) {
                append("\"spentInCycle\":${String.format(Locale.US, "%.2f", snapshot.spentInCycle)},")
                append("\"monthlyBudget\":${String.format(Locale.US, "%.2f", snapshot.monthlyBudget)},")
                append("\"netWorth\":${String.format(Locale.US, "%.2f", snapshot.netWorth)},")
            }
            append("\"recentCount\":${snapshot.recentTransactions.size},")
            append("\"envelopeCount\":${snapshot.envelopes.size},")
            append("\"goalCount\":${snapshot.goals.size}")
            append("}")
        }
    }

    fun buildDashboardHtml(
        snapshot: CompanionDashboardSnapshot,
        maskAmounts: Boolean = false
    ): String {
        val sym = escapeHtml(snapshot.currencySymbol)
        val pct = if (snapshot.monthlyBudget > 0.0) {
            ((snapshot.spentInCycle / snapshot.monthlyBudget) * 100.0).coerceIn(0.0, 100.0)
        } else {
            0.0
        }
        val spentFmt = escapeHtml(formatMoney(snapshot.spentInCycle, snapshot.currencySymbol, maskAmounts))
        val budgetFmt = escapeHtml(formatMoney(snapshot.monthlyBudget, snapshot.currencySymbol, maskAmounts))
        val dailyFmt = escapeHtml(formatMoney(snapshot.safeDailyAllowance, snapshot.currencySymbol, maskAmounts))
        val nwFmt = escapeHtml(formatMoney(snapshot.netWorth, snapshot.currencySymbol, maskAmounts))

        val categoriesHtml = if (snapshot.categories.isEmpty()) {
            "<p class=\"muted\">No category spend in this cycle.</p>"
        } else {
            snapshot.categories.take(8).joinToString("") { cat ->
                val w = cat.sharePercent.coerceIn(0.0, 100.0).toInt()
                "<div class=\"bar-row\">" +
                    "<div class=\"bar-head\"><span>${escapeHtml(cat.name)}</span><span>${escapeHtml(formatMoney(cat.amount, snapshot.currencySymbol, maskAmounts))}</span></div>" +
                    "<div class=\"track\"><div class=\"fill\" style=\"width:${w}%\"></div></div>" +
                    "</div>"
            }
        }

        val envelopesHtml = if (snapshot.envelopes.isEmpty()) {
            "<p class=\"muted\">No active envelopes.</p>"
        } else {
            snapshot.envelopes.take(6).joinToString("") { env ->
                val ratio = if (env.cap > 0.0) ((env.spent / env.cap) * 100.0).coerceIn(0.0, 100.0).toInt() else 0
                "<div class=\"bar-row\">" +
                    "<div class=\"bar-head\"><span>${escapeHtml(env.name)}</span><span>${escapeHtml(formatMoney(env.spent, snapshot.currencySymbol, maskAmounts))} / ${escapeHtml(formatMoney(env.cap, snapshot.currencySymbol, maskAmounts))}</span></div>" +
                    "<div class=\"track\"><div class=\"fill fill-green\" style=\"width:${ratio}%\"></div></div>" +
                    "</div>"
            }
        }

        val goalsHtml = if (snapshot.goals.isEmpty()) {
            "<p class=\"muted\">No active savings goals.</p>"
        } else {
            snapshot.goals.take(6).joinToString("") { g ->
                val ratio = if (g.target > 0.0) ((g.current / g.target) * 100.0).coerceIn(0.0, 100.0).toInt() else 0
                "<div class=\"bar-row\">" +
                    "<div class=\"bar-head\"><span>${escapeHtml(g.name)}</span><span>${escapeHtml(formatMoney(g.current, snapshot.currencySymbol, maskAmounts))} / ${escapeHtml(formatMoney(g.target, snapshot.currencySymbol, maskAmounts))}</span></div>" +
                    "<div class=\"track\"><div class=\"fill fill-indigo\" style=\"width:${ratio}%\"></div></div>" +
                    "</div>"
            }
        }

        val txRowsHtml = if (snapshot.recentTransactions.isEmpty()) {
            "<tr><td colspan=\"4\" class=\"muted\">No transactions recorded yet.</td></tr>"
        } else {
            snapshot.recentTransactions.take(50).joinToString("") { tx ->
                "<tr>" +
                    "<td>${escapeHtml(tx.dateIso)}</td>" +
                    "<td><strong>${escapeHtml(tx.place)}</strong><div class=\"muted\">${escapeHtml(tx.cardName)}</div></td>" +
                    "<td>${escapeHtml(tx.categoryName)}</td>" +
                    "<td class=\"num\">${escapeHtml(formatMoney(tx.amount, snapshot.currencySymbol, maskAmounts))}</td>" +
                    "</tr>"
            }
        }

        val badge = if (maskAmounts) "<span class=\"pill\">MASKED</span>" else "<span class=\"pill\">READ-ONLY LAN</span>"
        return """<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>Expenseless — Local Companion</title>
<style>
*{box-sizing:border-box}body{margin:0;padding:24px;font-family:system-ui,-apple-system,sans-serif;background:#0f172a;color:#f8fafc}
.wrap{max-width:1040px;margin:0 auto;display:grid;gap:16px}
.top{display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px}
.pill{font-size:11px;font-weight:700;padding:4px 10px;border-radius:999px;background:#1e293b;border:1px solid #334155;color:#34d399}
.grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(220px,1fr));gap:12px}
.card{background:#111827;border:1px solid #1f2937;border-radius:14px;padding:16px}
.kpi-label{font-size:12px;color:#94a3b8;margin-bottom:4px}.kpi-val{font-size:22px;font-weight:700;font-family:ui-monospace,monospace}
.bar-row{margin-bottom:10px}.bar-head{display:flex;justify-content:space-between;font-size:13px;margin-bottom:4px}
.track{height:8px;border-radius:999px;background:#1f2937;overflow:hidden}.fill{height:100%;background:#f59e0b;border-radius:999px}
.fill-green{background:#10b981}.fill-indigo{background:#6366f1}
table{width:100%;border-collapse:collapse;font-size:13px}th,td{padding:8px 6px;border-bottom:1px solid #1f2937;text-align:left;vertical-align:top}
th{color:#94a3b8;font-weight:600}.num{text-align:right;font-family:ui-monospace,monospace;white-space:nowrap}.muted{color:#94a3b8;font-size:12px}
h1,h2{margin:0}h2{font-size:15px;margin-bottom:12px}
</style>
</head>
<body>
<div class="wrap">
  <div class="top">
    <div><h1>Expenseless</h1><div class="muted">${escapeHtml(snapshot.cycleLabel)} · Currency: $sym</div></div>
    $badge
  </div>
  <div class="grid">
    <div class="card"><div class="kpi-label">Cycle Spend</div><div class="kpi-val">$spentFmt</div><div class="muted">of $budgetFmt (${String.format(Locale.US, "%.0f", pct)}%)</div></div>
    <div class="card"><div class="kpi-label">Safe Daily Allowance</div><div class="kpi-val">$dailyFmt</div><div class="muted">${snapshot.daysRemaining} day(s) remaining</div></div>
    <div class="card"><div class="kpi-label">Net Worth</div><div class="kpi-val">$nwFmt</div><div class="muted">Local read-only snapshot</div></div>
  </div>
  <div class="grid">
    <div class="card"><h2>Category Breakdown</h2>$categoriesHtml</div>
    <div class="card"><h2>Envelopes & Goals</h2>$envelopesHtml<hr style="border:0;border-top:1px solid #1f2937;margin:12px 0">$goalsHtml</div>
  </div>
  <div class="card">
    <h2>Recent Transactions</h2>
    <table><thead><tr><th>Date</th><th>Merchant</th><th>Category</th><th class="num">Amount</th></tr></thead><tbody>$txRowsHtml</tbody></table>
  </div>
</div>
</body>
</html>"""
    }
}
