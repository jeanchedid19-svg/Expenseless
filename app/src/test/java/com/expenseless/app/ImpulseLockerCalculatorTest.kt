package com.expenseless.app

import com.expenseless.app.data.ImpulseItemEntity
import com.expenseless.app.domain.ImpulseLockerCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImpulseLockerCalculatorTest {

    @Test
    fun evaluatesCountdownUnlockAndResistRate() {
        val items = listOf(
            ImpulseItemEntity(
                id = "i1",
                title = "Headphones",
                estimatedAmount = 180.0,
                coolingDays = 14,
                addedAtEpochDay = 100L,
                unlockAtEpochDay = 114L,
                status = "COOLING"
            ),
            ImpulseItemEntity(
                id = "i2",
                title = "Jacket",
                estimatedAmount = 120.0,
                coolingDays = 7,
                addedAtEpochDay = 90L,
                unlockAtEpochDay = 97L,
                status = "RESISTED"
            ),
            ImpulseItemEntity(
                id = "i3",
                title = "Watch",
                estimatedAmount = 200.0,
                coolingDays = 30,
                addedAtEpochDay = 60L,
                unlockAtEpochDay = 90L,
                status = "PURCHASED"
            )
        )
        val summary = ImpulseLockerCalculator.summarize(items, todayEpochDay = 114L)
        assertEquals("READY", summary.items.first { it.item.id == "i1" }.effectiveStatus)
        assertEquals(120.0, summary.totalResistedAllTime, 0.01)
        assertEquals(50.0, summary.resistRatePercent, 0.01)
        assertEquals(180.0, summary.activeCoolingTotal, 0.01)
        assertTrue(summary.items.first { it.item.id == "i1" }.opportunityCost10YrEur > 350.0)
    }
}
