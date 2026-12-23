package com.expenseless.app.domain

import com.expenseless.app.data.AccountEntity
import java.util.Locale

enum class WealthBucket {
    CASH_CHECKING,
    REGULATED_SAVINGS,
    EQUITIES_PEA_CTO,
    RETIREMENT_PEE_PER,
    REAL_ESTATE,
    SCPI,
    CRYPTO,
    VOUCHERS,
    OTHER
}

data class HomeEquitySummary(
    val accountId: String,
    val propertyName: String,
    val linkedLoanId: String?,
    val linkedLoanTitle: String?,
    val grossValueEur: Double,
    val remainingLoanDebtEur: Double,
    val netEquityEur: Double,
    val ltvPercent: Double
)

data class ConvertedAccountBalance(
    val accountId: String,
    val originalCurrency: String,
    val originalBalance: Double,
    val convertedEurBalance: Double,
    val fxRateUsed: Double,
    val bucket: WealthBucket
)

data class WealthAssetBreakdown(
    val bucketsEur: Map<WealthBucket, Double> = emptyMap(),
    val homeEquities: List<HomeEquitySummary> = emptyList(),
    val convertedAccounts: Map<String, ConvertedAccountBalance> = emptyMap(),
    val missingFxCurrencies: Set<String> = emptySet(),
    val cashCheckingTotal: Double = 0.0,
    val regulatedSavingsTotal: Double = 0.0,
    val equitiesTotal: Double = 0.0,
    val retirementTotal: Double = 0.0,
    val realEstateGrossTotal: Double = 0.0,
    val realEstateDebtLinkedTotal: Double = 0.0,
    val realEstateNetEquityTotal: Double = 0.0,
    val scpiTotal: Double = 0.0,
    val cryptoTotal: Double = 0.0,
    val vouchersTotal: Double = 0.0,
    val otherTotal: Double = 0.0,
    val grossExtendedAssetsTotal: Double = 0.0
)

/**
 * Maps accounts and portfolio positions into canonical wealth buckets, converts multi-currency
 * balances using cached FX rates, and computes linked Home Equity (Value - Remaining Loan Debt).
 * Pure Kotlin (zero `android.*` imports).
 */
object WealthAssetBreakdownCalculator {

    val SUPPORTED_ASSET_CLASSES = listOf(
        "STANDARD",
        "REAL_ESTATE",
        "SCPI",
        "PEE",
        "PERCO",
        "PER",
        "CRYPTO",
        "ASSURANCE_VIE",
        "CTO",
        "PEA",
        "OTHER"
    )

    val SUPPORTED_CURRENCIES = listOf("EUR", "USD", "GBP", "CHF")

    fun resolveBucket(account: AccountEntity): WealthBucket {
        return when (account.assetClass.uppercase(Locale.ROOT)) {
            "REAL_ESTATE" -> WealthBucket.REAL_ESTATE
            "SCPI" -> WealthBucket.SCPI
            "PEE", "PERCO", "PER" -> WealthBucket.RETIREMENT_PEE_PER
            "CRYPTO" -> WealthBucket.CRYPTO
            "PEA", "CTO", "ASSURANCE_VIE" -> WealthBucket.EQUITIES_PEA_CTO
            "OTHER" -> WealthBucket.OTHER
            else -> when (account.type.uppercase(Locale.ROOT)) {
                "CHECKING" -> WealthBucket.CASH_CHECKING
                "SAVINGS" -> WealthBucket.REGULATED_SAVINGS
                "INVESTMENT" -> WealthBucket.EQUITIES_PEA_CTO
                "VOUCHER" -> WealthBucket.VOUCHERS
                else -> WealthBucket.OTHER
            }
        }
    }

    fun resolveFxRateToEur(
        currency: String,
        fxRatesToBase: Map<String, Double>
    ): Pair<Double, Boolean> {
        val code = currency.uppercase(Locale.ROOT).ifBlank { "EUR" }
        if (code == "EUR") return 1.0 to true
        val direct = fxRatesToBase["${code}_EUR"] ?: fxRatesToBase[code]
        if (direct != null && direct > 0.0 && direct.isFinite()) return direct to true
        val inverse = fxRatesToBase["EUR_$code"]
        if (inverse != null && inverse > 0.0 && inverse.isFinite()) return (1.0 / inverse) to true
        return 1.0 to false
    }

    fun isExtendedAssetClass(account: AccountEntity): Boolean {
        return when (account.assetClass.uppercase(Locale.ROOT)) {
            "REAL_ESTATE", "SCPI", "PEE", "PERCO", "PER", "CRYPTO", "OTHER" -> true
            else -> false
        }
    }

    fun computeBreakdown(
        accounts: List<AccountEntity>,
        portfolioSummary: PortfolioSummary,
        loanModels: List<LoanUiModel>,
        fxRatesToBase: Map<String, Double> = emptyMap()
    ): WealthAssetBreakdown {
        val activeAccounts = accounts.filter { !it.isArchived }
        val linkedInvestmentAccountIds = portfolioSummary.positions
            .filter { it.hasHolding }
            .mapNotNull { it.stock.holdingAccountId }
            .toSet()

        val loanMap = loanModels.associateBy { it.loan.id }
        val buckets = LinkedHashMap<WealthBucket, Double>()
        WealthBucket.entries.forEach { buckets[it] = 0.0 }

        val convertedMap = LinkedHashMap<String, ConvertedAccountBalance>()
        val missingFx = LinkedHashSet<String>()
        val homeEquities = mutableListOf<HomeEquitySummary>()

        var realEstateGross = 0.0
        var realEstateLinkedDebt = 0.0

        for (account in activeAccounts) {
            val bucket = resolveBucket(account)
            val (fxRate, fxFound) = resolveFxRateToEur(account.currency, fxRatesToBase)
            if (!fxFound) missingFx.add(account.currency.uppercase(Locale.ROOT))
            val eurBalance = account.balance * fxRate

            convertedMap[account.id] = ConvertedAccountBalance(
                accountId = account.id,
                originalCurrency = account.currency.uppercase(Locale.ROOT),
                originalBalance = account.balance,
                convertedEurBalance = eurBalance,
                fxRateUsed = fxRate,
                bucket = bucket
            )

            // Zero double-count guard: skip raw INVESTMENT balance when tracked stocks explicitly link into it
            val skipRawBalance = account.type.equals("INVESTMENT", ignoreCase = true) &&
                !isExtendedAssetClass(account) &&
                account.id in linkedInvestmentAccountIds

            if (!skipRawBalance) {
                buckets[bucket] = (buckets[bucket] ?: 0.0) + eurBalance
            }

            if (bucket == WealthBucket.REAL_ESTATE || bucket == WealthBucket.SCPI) {
                if (bucket == WealthBucket.REAL_ESTATE) {
                    realEstateGross += eurBalance
                }
                val linkedLoanId = account.linkedLoanId?.takeIf { it.isNotBlank() }
                if (linkedLoanId != null) {
                    val loanModel = loanMap[linkedLoanId]
                    val remainingDebt = (loanModel?.loan?.remainingPrincipalOverride
                        ?: loanModel?.remainingBalance
                        ?: 0.0).coerceAtLeast(0.0)
                    if (bucket == WealthBucket.REAL_ESTATE) {
                        realEstateLinkedDebt += remainingDebt
                    }
                    val netEquity = eurBalance - remainingDebt
                    val ltv = if (eurBalance > 0.0) (remainingDebt / eurBalance) * 100.0 else 0.0
                    homeEquities.add(
                        HomeEquitySummary(
                            accountId = account.id,
                            propertyName = account.name,
                            linkedLoanId = linkedLoanId,
                            linkedLoanTitle = loanModel?.loan?.title,
                            grossValueEur = eurBalance,
                            remainingLoanDebtEur = remainingDebt,
                            netEquityEur = netEquity,
                            ltvPercent = ltv
                        )
                    )
                }
            }
        }

        // Add tracked portfolio holdings into EQUITIES_PEA_CTO bucket
        buckets[WealthBucket.EQUITIES_PEA_CTO] =
            (buckets[WealthBucket.EQUITIES_PEA_CTO] ?: 0.0) + portfolioSummary.totalMarketValue.coerceAtLeast(0.0)

        val realEstateNet = realEstateGross - realEstateLinkedDebt
        val scpi = buckets[WealthBucket.SCPI] ?: 0.0
        val retirement = buckets[WealthBucket.RETIREMENT_PEE_PER] ?: 0.0
        val crypto = buckets[WealthBucket.CRYPTO] ?: 0.0
        val other = buckets[WealthBucket.OTHER] ?: 0.0

        return WealthAssetBreakdown(
            bucketsEur = buckets,
            homeEquities = homeEquities,
            convertedAccounts = convertedMap,
            missingFxCurrencies = missingFx,
            cashCheckingTotal = buckets[WealthBucket.CASH_CHECKING] ?: 0.0,
            regulatedSavingsTotal = buckets[WealthBucket.REGULATED_SAVINGS] ?: 0.0,
            equitiesTotal = buckets[WealthBucket.EQUITIES_PEA_CTO] ?: 0.0,
            retirementTotal = retirement,
            realEstateGrossTotal = realEstateGross,
            realEstateDebtLinkedTotal = realEstateLinkedDebt,
            realEstateNetEquityTotal = realEstateNet,
            scpiTotal = scpi,
            cryptoTotal = crypto,
            vouchersTotal = buckets[WealthBucket.VOUCHERS] ?: 0.0,
            otherTotal = other,
            grossExtendedAssetsTotal = realEstateGross + scpi + retirement + crypto + other
        )
    }
}
