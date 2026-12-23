package com.expenseless.app.domain

import com.expenseless.app.data.SalaryProfileEntity
import java.text.Normalizer
import kotlin.math.roundToLong

data class ParsedPayslip(
    val monthlyGross: Double? = null,
    val netBeforeTax: Double? = null,
    val netImposable: Double? = null,
    val pasRatePercent: Double? = null,
    val pasAmount: Double? = null,
    val netAPayer: Double? = null,
    val mutuelleEmployee: Double? = null,
    val titresRestoEmployee: Double? = null,
    val transportReimbursed: Double? = null,
    val isCadreHint: Boolean? = null
) {
    val hasAnyValue: Boolean
        get() = listOf(
            monthlyGross, netBeforeTax, netImposable, pasRatePercent,
            pasAmount, netAPayer, mutuelleEmployee, titresRestoEmployee, transportReimbursed
        ).any { it != null }
}

data class ParsedTaxNotice(
    val taxYear: Int? = null,
    val revenuFiscalDeReference: Double? = null,
    val netImposableAnnual: Double? = null,
    val taxParts: Double? = null,
    val annualTaxNet: Double? = null,
    val pasRatePercent: Double? = null,
    val isCoupleHint: Boolean? = null
) {
    val hasAnyValue: Boolean
        get() = listOf(
            taxYear, revenuFiscalDeReference, netImposableAnnual,
            taxParts, annualTaxNet, pasRatePercent, isCoupleHint
        ).any { it != null }
}

data class PayrollAutofillResult(
    val payslipCount: Int,
    val hasTaxNotice: Boolean,
    val averageMonthlyGross: Double? = null,
    val estimatedAnnualGross: Double? = null,
    val averageNetBeforeTax: Double? = null,
    val averageNetImposable: Double? = null,
    val averageNetAPayer: Double? = null,
    val averageMutuelle: Double? = null,
    val averageTitresResto: Double? = null,
    val averageTransportReimbursed: Double? = null,
    val pasRatePercent: Double? = null,
    val taxParts: Double? = null,
    val isCoupleHint: Boolean? = null,
    val employmentStatusHint: String? = null,
    val taxYear: Int? = null,
    val annualTaxNet: Double? = null,
    val extractedFieldsSummary: List<String> = emptyList()
)

/**
 * Pure Kotlin parser for OCR text extracted from French *fiches de paie* (payslips)
 * and *avis d'imposition* (tax notices). Zero `android.*` imports — 100% JVM-testable.
 */
object FrenchPayrollDocumentParser {

    private val NUMBER_PATTERN = Regex("""\d{1,3}(?:[\s\u00A0.]\d{3})+(?:[.,]\d{1,2})?|\d+(?:[.,]\d{1,2})?""")
    private val PERCENT_PATTERN = Regex("""(\d{1,2}(?:[.,]\d{1,2})?)\s*%""")
    private val YEAR_PATTERN = Regex("""\b(202[0-9])\b""")

    fun parsePayslipText(rawText: String): ParsedPayslip {
        if (rawText.isBlank()) return ParsedPayslip()
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val normalizedFull = normalize(rawText)

        var monthlyGross: Double? = null
        var netBeforeTax: Double? = null
        var netImposable: Double? = null
        var pasRatePercent: Double? = null
        var pasAmount: Double? = null
        var netAPayer: Double? = null
        var mutuelle: Double? = null
        var titresResto: Double? = null
        var transport: Double? = null

        for (i in lines.indices) {
            val norm = normalize(lines[i])
            val nextLine = lines.getOrNull(i + 1).orEmpty()

            if (monthlyGross == null && (
                    norm.contains("salaire de base") ||
                        norm.contains("salaire brut") ||
                        norm.contains("total brut") ||
                        norm.contains("brut mensuel")
                    ) && !norm.contains("cumul")
            ) {
                monthlyGross = extractCandidateAmount(lines[i], nextLine, min = 500.0, max = 50_000.0)
            }

            if (netBeforeTax == null && norm.contains("net a payer avant impot")) {
                netBeforeTax = extractCandidateAmount(lines[i], nextLine, min = 400.0, max = 40_000.0)
            }

            if (netImposable == null && (
                    norm.contains("net imposable") ||
                        norm.contains("net fiscal")
                    ) && !norm.contains("cumul")
            ) {
                netImposable = extractCandidateAmount(lines[i], nextLine, min = 400.0, max = 40_000.0)
            }

            if (!norm.contains("net a payer avant impot") &&
                (norm.contains("impot sur le revenu") || norm.contains("prelevement a la source") || norm.contains("pas"))
            ) {
                if (pasRatePercent == null) {
                    val pct = extractPercent(lines[i]) ?: extractPercent(nextLine)
                    if (pct != null && pct in 0.0..45.0) {
                        pasRatePercent = pct
                    }
                }
                if (pasAmount == null && (norm.contains("preleve") || norm.contains("montant") || norm.contains("impot sur le revenu"))) {
                    pasAmount = extractCandidateAmount(lines[i], nextLine, min = 0.0, max = 15_000.0, pickLast = true)
                }
            }

            if (netAPayer == null && (
                    (norm.contains("net a payer") && !norm.contains("avant impot") && !norm.contains("heures")) ||
                        norm.contains("net paye en euros") ||
                        norm.contains("net verse")
                    )
            ) {
                netAPayer = extractCandidateAmount(lines[i], nextLine, min = 300.0, max = 40_000.0)
            }

            if (mutuelle == null && (norm.contains("mutuelle") || norm.contains("complementaire sante") || norm.contains("frais de sante"))) {
                val value = extractCandidateAmount(lines[i], nextLine, min = 1.0, max = 400.0, pickFirst = true)
                if (value != null) mutuelle = value
            }

            if (titresResto == null && (norm.contains("titre") && norm.contains("rest")) || norm.contains("ticket restaurant")) {
                val value = extractCandidateAmount(lines[i], nextLine, min = 1.0, max = 400.0, pickLast = true)
                if (value != null) titresResto = value
            }

            if (transport == null && (norm.contains("navigo") || norm.contains("remboursement transport") || norm.contains("frais de transport") || norm.contains("indemnite transport"))) {
                val value = extractCandidateAmount(lines[i], nextLine, min = 1.0, max = 300.0, pickLast = true)
                if (value != null) transport = value
            }
        }

        val isCadreHint = when {
            normalizedFull.contains("non cadre") || normalizedFull.contains("non-cadre") -> false
            normalizedFull.contains("cadre") -> true
            else -> null
        }

        return ParsedPayslip(
            monthlyGross = monthlyGross?.let(::round2),
            netBeforeTax = netBeforeTax?.let(::round2),
            netImposable = netImposable?.let(::round2),
            pasRatePercent = pasRatePercent?.let(::round2),
            pasAmount = pasAmount?.let(::round2),
            netAPayer = netAPayer?.let(::round2),
            mutuelleEmployee = mutuelle?.let(::round2),
            titresRestoEmployee = titresResto?.let(::round2),
            transportReimbursed = transport?.let(::round2),
            isCadreHint = isCadreHint
        )
    }

    fun parseTaxNoticeText(rawText: String): ParsedTaxNotice {
        if (rawText.isBlank()) return ParsedTaxNotice()
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val normalizedFull = normalize(rawText)

        var taxYear: Int? = null
        var rfr: Double? = null
        var netImposableAnnual: Double? = null
        var taxParts: Double? = null
        var annualTaxNet: Double? = null
        var pasRate: Double? = null

        for (i in lines.indices) {
            val norm = normalize(lines[i])
            val nextLine = lines.getOrNull(i + 1).orEmpty()

            if (taxYear == null && (norm.contains("revenus de") || norm.contains("avis d'impot") || norm.contains("avis dimpot") || norm.contains("impot"))) {
                taxYear = YEAR_PATTERN.find(lines[i])?.groupValues?.getOrNull(1)?.toIntOrNull()
            }

            if (rfr == null && norm.contains("revenu fiscal de reference")) {
                rfr = extractCandidateAmount(lines[i], nextLine, min = 1_000.0, max = 5_000_000.0)
            }

            if (netImposableAnnual == null && (norm.contains("revenu net imposable") || norm.contains("revenu imposable") || norm.contains("total des salaires"))) {
                netImposableAnnual = extractCandidateAmount(lines[i], nextLine, min = 1_000.0, max = 5_000_000.0)
            }

            if (taxParts == null && (norm.contains("nombre de parts") || norm.contains("nb de parts"))) {
                val candidate = extractCandidateAmount(lines[i], nextLine, min = 1.0, max = 10.0, pickLast = true)
                if (candidate != null && (candidate * 4.0) % 1.0 == 0.0) {
                    taxParts = candidate
                }
            }

            if (annualTaxNet == null && (
                    norm.contains("impot sur le revenu net") ||
                        norm.contains("total de l'impot sur le revenu net") ||
                        norm.contains("impot net avant")
                    )
            ) {
                annualTaxNet = extractCandidateAmount(lines[i], nextLine, min = 0.0, max = 1_000_000.0, pickLast = true)
            }

            if (pasRate == null && (norm.contains("taux personnalise") || norm.contains("taux de prelevement") || norm.contains("taux moyen"))) {
                val pct = extractPercent(lines[i]) ?: extractPercent(nextLine)
                if (pct != null && pct in 0.0..45.0) {
                    pasRate = pct
                }
            }
        }

        val isCoupleHint = when {
            normalizedFull.contains("marie") || normalizedFull.contains("pacse") || normalizedFull.contains("declaration commune") -> true
            normalizedFull.contains("celibataire") || normalizedFull.contains("divorce") -> false
            taxParts != null && taxParts >= 2.0 -> true
            else -> null
        }

        return ParsedTaxNotice(
            taxYear = taxYear,
            revenuFiscalDeReference = rfr?.let(::round2),
            netImposableAnnual = netImposableAnnual?.let(::round2),
            taxParts = taxParts?.let(::round2),
            annualTaxNet = annualTaxNet?.let(::round2),
            pasRatePercent = pasRate?.let(::round2),
            isCoupleHint = isCoupleHint
        )
    }

    fun mergeDocuments(
        payslips: List<ParsedPayslip>,
        taxNotice: ParsedTaxNotice?,
        monthsPaidPerYear: Int = 12
    ): PayrollAutofillResult {
        val avgGross = average(payslips.mapNotNull { it.monthlyGross })
        val avgNetBefore = average(payslips.mapNotNull { it.netBeforeTax })
        val avgNetImp = average(payslips.mapNotNull { it.netImposable })
        val avgNetAPayer = average(payslips.mapNotNull { it.netAPayer })
        val avgMutuelle = average(payslips.mapNotNull { it.mutuelleEmployee })
        val avgTr = average(payslips.mapNotNull { it.titresRestoEmployee })
        val avgTransport = average(payslips.mapNotNull { it.transportReimbursed })

        val pasFromPayslips = average(payslips.mapNotNull { it.pasRatePercent })
        val mergedPas = taxNotice?.pasRatePercent ?: pasFromPayslips

        val estimatedAnnualGross = avgGross?.let { round2(it * monthsPaidPerYear.coerceIn(12, 13)) }

        val cadreVotes = payslips.mapNotNull { it.isCadreHint }
        val statusHint = when {
            cadreVotes.isEmpty() -> null
            cadreVotes.count { it } >= cadreVotes.count { !it } -> SalaryProfileEntity.STATUS_CADRE
            else -> SalaryProfileEntity.STATUS_NON_CADRE
        }

        val summary = buildList {
            estimatedAnnualGross?.let { add("Gross ${it.toInt()} €/yr") }
            avgNetImp?.let { add("Net imp. ${it.toInt()} €/mo") }
            avgNetAPayer?.let { add("Net à payer ${it.toInt()} €/mo") }
            mergedPas?.let { add("PAS $it%") }
            taxNotice?.taxParts?.let { add("$it parts") }
            avgMutuelle?.let { add("Mutuelle ${it.toInt()} €") }
            avgTr?.let { add("TR ${it.toInt()} €") }
            avgTransport?.let { add("Transport +${it.toInt()} €") }
        }

        return PayrollAutofillResult(
            payslipCount = payslips.size,
            hasTaxNotice = taxNotice != null && taxNotice.hasAnyValue,
            averageMonthlyGross = avgGross?.let(::round2),
            estimatedAnnualGross = estimatedAnnualGross,
            averageNetBeforeTax = avgNetBefore?.let(::round2),
            averageNetImposable = avgNetImp?.let(::round2),
            averageNetAPayer = avgNetAPayer?.let(::round2),
            averageMutuelle = avgMutuelle?.let(::round2),
            averageTitresResto = avgTr?.let(::round2),
            averageTransportReimbursed = avgTransport?.let(::round2),
            pasRatePercent = mergedPas?.let(::round2),
            taxParts = taxNotice?.taxParts?.let(::round2),
            isCoupleHint = taxNotice?.isCoupleHint,
            employmentStatusHint = statusHint,
            taxYear = taxNotice?.taxYear,
            annualTaxNet = taxNotice?.annualTaxNet?.let(::round2),
            extractedFieldsSummary = summary
        )
    }

    private fun extractCandidateAmount(
        line: String,
        nextLine: String,
        min: Double,
        max: Double,
        pickFirst: Boolean = false,
        pickLast: Boolean = false
    ): Double? {
        val primary = parseAllNumbers(line).filter { it in min..max }
        val pool = if (primary.isNotEmpty()) primary else parseAllNumbers(nextLine).filter { it in min..max }
        if (pool.isEmpty()) return null
        return when {
            pickFirst -> pool.first()
            pickLast -> pool.last()
            else -> pool.maxOrNull()
        }
    }

    private fun extractPercent(text: String): Double? {
        val match = PERCENT_PATTERN.find(text) ?: return null
        return parseFrenchNumber(match.groupValues[1])
    }

    private fun parseAllNumbers(text: String): List<Double> =
        NUMBER_PATTERN.findAll(text).mapNotNull { parseFrenchNumber(it.value) }.toList()

    internal fun parseFrenchNumber(raw: String): Double? {
        val cleaned = raw.trim().replace("\u00A0", "").replace(" ", "")
        if (cleaned.isEmpty()) return null
        val normalized = when {
            ',' in cleaned && '.' in cleaned -> {
                if (cleaned.lastIndexOf(',') > cleaned.lastIndexOf('.')) {
                    cleaned.replace(".", "").replace(',', '.')
                } else {
                    cleaned.replace(",", "")
                }
            }
            ',' in cleaned -> cleaned.replace(',', '.')
            cleaned.count { it == '.' } > 1 -> cleaned.replace(".", "")
            else -> cleaned
        }
        return normalized.toDoubleOrNull()
    }

    private fun average(values: List<Double>): Double? =
        if (values.isEmpty()) null else values.average()

    private fun normalize(text: String): String {
        val decomposed = Normalizer.normalize(text, Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("\\p{M}+"), "")
            .lowercase()
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0
}
