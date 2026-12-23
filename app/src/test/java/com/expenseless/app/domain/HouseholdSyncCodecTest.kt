package com.expenseless.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HouseholdSyncCodecTest {

    @Test
    fun encodeDecodeRoundTripAndScopeHelpersWork() {
        val scopes = HouseholdSyncCodec.parseScopes("goals, ENVELOPES, invalid")
        assertEquals(setOf("ENVELOPES", "GOALS"), scopes)
        assertEquals("ENVELOPES,GOALS", HouseholdSyncCodec.formatScopes(scopes))

        val bundle = HouseholdSyncBundle(
            spaceId = "grp_home",
            envelopes = listOf(
                SharedEnvelopePayload(
                    id = "env_1",
                    categoryId = "cat_food",
                    monthlyCap = 500.0,
                    rolloverMode = "ROLLOVER_SURPLUS",
                    rolloverCap = 100.0,
                    sinkingTargetAmount = null,
                    sinkingTargetDateEpochDay = null,
                    currentBalanceCarryover = 25.0,
                    isActive = true,
                    sortOrder = 0,
                    updatedAtEpochMs = 1000L,
                    originDeviceId = "dev_a",
                    isDeleted = false
                )
            ),
            goals = listOf(
                SharedGoalPayload(
                    id = "goal_1",
                    name = "Vacation",
                    iconName = "flight",
                    colorHex = "#10B981",
                    targetAmount = 2500.0,
                    currentAmount = 600.0,
                    monthlyContributionTarget = 200.0,
                    targetDateEpochDay = 21000L,
                    assumedAnnualYieldPercent = 2.4,
                    isArchived = false,
                    sortOrder = 0,
                    createdAtEpochMs = 900L,
                    updatedAtEpochMs = 1000L,
                    originDeviceId = "dev_a",
                    isDeleted = false
                )
            )
        )

        val encoded = HouseholdSyncCodec.encode(bundle)
        assertTrue(encoded.startsWith(HouseholdSyncCodec.PREFIX))
        val decoded = HouseholdSyncCodec.decode(encoded).getOrThrow()
        assertEquals(bundle, decoded)
    }

    @Test
    fun mergeResolvesLwwAndPreservesTombstonesOnTie() {
        val local = HouseholdSyncBundle(
            spaceId = "grp_home",
            envelopes = listOf(
                SharedEnvelopePayload("e1", "c1", 400.0, "RESET_MONTHLY", null, null, null, 0.0, true, 0, 100L, "dev_a", false)
            ),
            goals = listOf(
                SharedGoalPayload("g1", "Trip", "flight", "#10B981", 1000.0, 200.0, null, null, 0.0, false, 0, 50L, 200L, "dev_b", false)
            )
        )
        val remote = HouseholdSyncBundle(
            spaceId = "grp_home",
            envelopes = listOf(
                SharedEnvelopePayload("e1", "c1", 600.0, "RESET_MONTHLY", null, null, null, 0.0, true, 0, 150L, "dev_b", false)
            ),
            goals = listOf(
                SharedGoalPayload("g1", "Trip", "flight", "#10B981", 1000.0, 200.0, null, null, 0.0, false, 0, 50L, 200L, "dev_z", true)
            )
        )

        val merged = HouseholdSyncCodec.merge(local, remote)
        assertEquals(600.0, merged.mergedBundle.envelopes.single().monthlyCap, 0.01)
        assertTrue(merged.mergedBundle.goals.single().isDeleted)
        assertEquals(2, merged.totalChanges)
    }
}
