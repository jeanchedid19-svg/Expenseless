package com.expenseless.app.domain

import com.expenseless.app.data.CardEntity
import com.expenseless.app.data.SubscriptionEntity
import com.expenseless.app.data.TransactionEntity
import java.time.LocalDate

data class CardRewardProgress(
    val card: CardEntity,
    val programName: String,
    val ytdEligibleSpend: Double,
    val ytdPointsEarned: Double,
    val ytdRewardValueEur: Double,
    val annualFeeEur: Double,
    val breakEvenSpendRequired: Double,
    val breakEvenProgressFraction: Float,
    val isFeeCovered: Boolean,
    val netValueVsFeeEur: Double
)

data class SubscriptionRewardCandidate(
    val subscription: SubscriptionEntity,
    val currentCard: CardEntity?,
    val recommendedCard: CardEntity,
    val annualizedSpend: Double,
    val estimatedAnnualPoints: Double,
    val estimatedAnnualValueEur: Double
)

data class CardRewardsSummary(
    val rewardCards: List<CardRewardProgress> = emptyList(),
    val optimizationCandidates: List<SubscriptionRewardCandidate> = emptyList(),
    val totalYtdRewardValueEur: Double = 0.0,
    val totalPotentialGainEur: Double = 0.0
)

object CardRewardsCalculator {

    fun computeRewards(
        cards: List<CardEntity>,
        transactions: List<TransactionEntity>,
        subscriptions: List<SubscriptionEntity>,
        today: LocalDate = LocalDate.now()
    ): CardRewardsSummary {
        val yearStartEpoch = LocalDate.of(today.year, 1, 1).toEpochDay()
        val yearEndEpoch = LocalDate.of(today.year, 12, 31).toEpochDay()

        val spendByCardYtd = transactions
            .filter { tx ->
                tx.cardId != null &&
                    tx.transactionStatus != "SCHEDULED" &&
                    tx.amount > 0.0 &&
                    tx.dateEpochDay in yearStartEpoch..yearEndEpoch
            }
            .groupBy { it.cardId!! }
            .mapValues { (_, txs) -> txs.sumOf { it.amount } }

        val rewardCardProgress = cards
            .filter { it.pointsPerEuro > 0.0 || it.annualFeeEur > 0.0 || !it.rewardProgramName.isNullOrBlank() }
            .map { card ->
                val ytdSpend = spendByCardYtd[card.id] ?: 0.0
                val points = ytdSpend * card.pointsPerEuro.coerceAtLeast(0.0)
                val eurPerEuro = card.pointsPerEuro.coerceAtLeast(0.0) * card.pointValueEur.coerceAtLeast(0.0)
                val valueEur = points * card.pointValueEur.coerceAtLeast(0.0)
                val fee = card.annualFeeEur.coerceAtLeast(0.0)
                val breakEvenSpend = if (eurPerEuro > 0.0) fee / eurPerEuro else 0.0
                val progress = when {
                    fee > 0.0 -> (valueEur / fee).toFloat().coerceIn(0f, 1f)
                    valueEur > 0.0 -> 1f
                    else -> 0f
                }
                val isCovered = fee <= 0.0 || valueEur >= fee
                CardRewardProgress(
                    card = card,
                    programName = card.rewardProgramName?.takeIf { it.isNotBlank() } ?: "${card.name} Rewards",
                    ytdEligibleSpend = ytdSpend,
                    ytdPointsEarned = points,
                    ytdRewardValueEur = valueEur,
                    annualFeeEur = fee,
                    breakEvenSpendRequired = breakEvenSpend,
                    breakEvenProgressFraction = progress,
                    isFeeCovered = isCovered,
                    netValueVsFeeEur = valueEur - fee
                )
            }

        val bestRewardCard = cards
            .filter { it.pointsPerEuro > 0.0 && it.pointValueEur > 0.0 }
            .maxByOrNull { it.pointsPerEuro * it.pointValueEur }

        val cardMap = cards.associateBy { it.id }
        val candidates = if (bestRewardCard == null) {
            emptyList()
        } else {
            val endTodayEpoch = today.toEpochDay()
            subscriptions
                .filter { sub ->
                    val active = sub.status == "ACTIVE" &&
                        (sub.endDateEpochDay == null || sub.endDateEpochDay >= endTodayEpoch)
                    val current = cardMap[sub.cardId]
                    val currentYieldPerEur = (current?.pointsPerEuro ?: 0.0) * (current?.pointValueEur ?: 0.0)
                    active && sub.cardId != bestRewardCard.id && currentYieldPerEur <= 0.0 && current?.settlementMode != "RINGFENCED"
                }
                .map { sub ->
                    val annualized = if (sub.billingPeriod == "YEARLY") sub.amount else sub.amount * 12.0
                    val estPoints = annualized * bestRewardCard.pointsPerEuro
                    val estValue = estPoints * bestRewardCard.pointValueEur
                    SubscriptionRewardCandidate(
                        subscription = sub,
                        currentCard = cardMap[sub.cardId],
                        recommendedCard = bestRewardCard,
                        annualizedSpend = annualized,
                        estimatedAnnualPoints = estPoints,
                        estimatedAnnualValueEur = estValue
                    )
                }
                .sortedByDescending { it.estimatedAnnualValueEur }
        }

        return CardRewardsSummary(
            rewardCards = rewardCardProgress,
            optimizationCandidates = candidates,
            totalYtdRewardValueEur = rewardCardProgress.sumOf { it.ytdRewardValueEur },
            totalPotentialGainEur = candidates.sumOf { it.estimatedAnnualValueEur }
        )
    }
}
