package com.expenseless.app

import com.expenseless.app.domain.FrenchMileageCalculator
import com.expenseless.app.domain.VehicleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FrenchMileageCalculatorTest {

    @Test
    fun calculatesBracketCrossingAndEvBonus() {
        val base = FrenchMileageCalculator.calculateMarginalAllowance(
            ytdKmBefore = 0.0,
            tripKm = 100.0,
            vehicleType = VehicleType.CAR,
            fiscalHorsepowerCv = 5,
            isElectric = false
        )
        assertEquals(63.60, base, 0.01)

        val ev = FrenchMileageCalculator.calculateMarginalAllowance(
            ytdKmBefore = 0.0,
            tripKm = 100.0,
            vehicleType = VehicleType.CAR,
            fiscalHorsepowerCv = 5,
            isElectric = true
        )
        assertEquals(76.32, ev, 0.01)

        val crossing = FrenchMileageCalculator.calculateMarginalAllowance(
            ytdKmBefore = 4950.0,
            tripKm = 100.0,
            vehicleType = VehicleType.CAR,
            fiscalHorsepowerCv = 5,
            isElectric = false
        )
        assertTrue(crossing > 0.0 && crossing < base)
    }
}
