package com.expenseless.app.domain

import com.expenseless.app.data.AccountEntity
import com.expenseless.app.data.CardEntity
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.roundToLong

data class CardRecommendation(
    val bestCard: CardEntity,
    val reason: String,
    val estimatedSavingsOrRewardEur: Double = 0.0,
    val isVoucherPick: Boolean = false,
    val isFxPick: Boolean = false
)

/**
 * Pure Kotlin Smart Card Optimizer (zero `android.*` imports).
 * Recommends the best card for a purchase based on:
 * 1. Meal voucher eligibility & linked balance / daily cap (Edenred / Swile / Ticket Resto).
 * 2. Foreign-currency FX fees (weekday vs. weekend rate).
 * 3. Card rewards yield (`pointsPerEuro * pointValueEur`).
 * 4. Deferred debit cash-flow float advantage.
 */
object SmartCardOptimizer {

    private val FOOD_KEYWORDS = listOf(
        "food", "restaurant", "resto", "dining", "lunch", "grocery", "groceries",
        "supermarket", "bakery", "boulangerie", "cafe", "coffee", "carrefour",
        "monoprix", "franprix", "lidl", "auchan", "leclerc", "picard", "uber eats",
        "deliveroo", "repas", "courses", "alimentation"
    )

    fun recommend(
        cards: List<CardEntity>,
        accounts: List<AccountEntity>,
        amountEur: Double,
        currencyCode: String = "EUR",
        date: LocalDate = LocalDate.now(),
        categoryName: String? = null,
        merchantName: String? = null,
        dailyVoucherCapEur: Double = 25.0
    ): CardRecommendation? {
        if (cards.isEmpty() || amountEur <= 0.0) return null
        val accountMap = accounts.associateBy { it.id }
        val isWeekend = date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY
        val isForeign = !currencyCode.equals("EUR", ignoreCase = true)

        val haystack = "${categoryName.orEmpty()} ${merchantName.orEmpty()}".lowercase()
        val isFoodPurchase = FOOD_KEYWORDS.any { haystack.contains(it) }

        // 1. Meal Voucher / Ringfenced priority for eligible food purchases
        if (!isForeign && isFoodPurchase) {
            val voucherCard = cards.firstOrNull {
                it.type.equals("MEAL_VOUCHER", ignoreCase = true) ||
                    it.settlementMode.equals("RINGFENCED", ignoreCase = true)
            }
            if (voucherCard != null) {
                val linkedBalance = voucherCard.linkedAccountId?.let { accountMap[it]?.balance }
                val capApplies = amountEur > dailyVoucherCapEur
                val hasEnoughBalance = linkedBalance == null || linkedBalance >= amountEur
                if (hasEnoughBalance && linkedBalance != null && linkedBalance > 0.0) {
                    val hint = if (capApplies) {
                        "Use voucher up to ${round2(dailyVoucherCapEur)} € cap (${round2(linkedBalance)} € left)"
                    } else {
                        "Meal voucher eligible (${round2(linkedBalance)} € left)"
                    }
                    return CardRecommendation(
                        bestCard = voucherCard,
                        reason = hint,
                        estimatedSavingsOrRewardEur = round2(minOf(amountEur, dailyVoucherCapEur)),
                        isVoucherPick = true
                    )
                }
            }
        }

        // 2. Foreign-currency purchase: minimize FX fee
        if (isForeign) {
            val rankedByFx = cards
                .filter { !it.type.equals("MEAL_VOUCHER", ignoreCase = true) }
                .ifEmpty { cards }
                .map { card ->
                    val feePct = if (isWeekend && card.fxWeekendFeePercent > 0.0) {
                        card.fxWeekendFeePercent
                    } else {
                        card.fxFeePercent
                    }
                    val rewardEur = amountEur * max(0.0, card.pointsPerEuro) * max(0.0, card.pointValueEur)
                    val netCost = (amountEur * feePct / 100.0) - rewardEur
                    Triple(card, feePct, netCost)
                }
                .sortedBy { it.third }

            val best = rankedByFx.first()
            val worstCost = rankedByFx.last().third
            val saved = max(0.0, worstCost - best.third)
            val dayLabel = if (isWeekend) "weekend" else "weekday"
            val feeText = if (best.second <= 0.0) "0% FX" else "${round2(best.second)}% FX"
            return CardRecommendation(
                bestCard = best.first,
                reason = "$feeText ($dayLabel)" + if (saved >= 0.05) " · saves ${round2(saved)} €" else "",
                estimatedSavingsOrRewardEur = round2(saved),
                isFxPick = true
            )
        }

        // 3. Rewards yield optimization (EUR domestic spend)
        val nonVoucherCards = cards.filter { !it.type.equals("MEAL_VOUCHER", ignoreCase = true) }.ifEmpty { cards }
        val scoredRewards = nonVoucherCards.map { card ->
            val rewardEur = amountEur * max(0.0, card.pointsPerEuro) * max(0.0, card.pointValueEur)
            card to rewardEur
        }.sortedByDescending { it.second }

        val topReward = scoredRewards.firstOrNull()
        if (topReward != null && topReward.second >= 0.05) {
            return CardRecommendation(
                bestCard = topReward.first,
                reason = "+${round2(topReward.second)} € est. rewards" +
                    if (topReward.first.settlementMode == "DEFERRED_MONTHLY") " · deferred" else "",
                estimatedSavingsOrRewardEur = round2(topReward.second)
            )
        }

        // 4. Fallback: deferred debit card for free float
        val deferred = nonVoucherCards.firstOrNull { it.settlementMode == "DEFERRED_MONTHLY" }
        if (deferred != null) {
            return CardRecommendation(
                bestCard = deferred,
                reason = "Deferred debit (day ${deferred.debitDayOfMonth}) preserves cash flow"
            )
        }

        return null
    }

    private fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0
}
