package com.expenseless.app.domain

import kotlin.math.round

enum class VehicleType {
    CAR,
    MOTORCYCLE,
    MOPED
}

/**
 * Pure Kotlin calculator for the official French URSSAF / DGFiP Barème Kilométrique.
 * Supports exact marginal cumulative calculation (including bracket crossings at 5,000 & 20,000 km)
 * and the +20% electric vehicle bonus.
 */
object FrenchMileageCalculator {

    fun calculateMarginalAllowance(
        ytdKmBefore: Double,
        tripKm: Double,
        vehicleType: VehicleType = VehicleType.CAR,
        fiscalHorsepowerCv: Int = 5,
        isElectric: Boolean = false
    ): Double {
        if (tripKm <= 0.0) return 0.0
        val before = cumulativeAllowance(ytdKmBefore.coerceAtLeast(0.0), vehicleType, fiscalHorsepowerCv, isElectric)
        val after = cumulativeAllowance((ytdKmBefore + tripKm).coerceAtLeast(0.0), vehicleType, fiscalHorsepowerCv, isElectric)
        return round2((after - before).coerceAtLeast(0.0))
    }

    fun cumulativeAllowance(
        totalKm: Double,
        vehicleType: VehicleType = VehicleType.CAR,
        fiscalHorsepowerCv: Int = 5,
        isElectric: Boolean = false
    ): Double {
        if (totalKm <= 0.0) return 0.0
        val base = when (vehicleType) {
            VehicleType.CAR -> carAllowance(totalKm, fiscalHorsepowerCv.coerceIn(3, 7))
            VehicleType.MOTORCYCLE -> motoAllowance(totalKm, fiscalHorsepowerCv)
            VehicleType.MOPED -> mopedAllowance(totalKm)
        }
        val withEvBonus = if (isElectric) base * 1.20 else base
        return round2(withEvBonus)
    }

    private fun carAllowance(d: Double, cv: Int): Double = when (cv) {
        3 -> when {
            d <= 5000.0 -> d * 0.529
            d <= 20000.0 -> (d * 0.316) + 1065.0
            else -> d * 0.370
        }
        4 -> when {
            d <= 5000.0 -> d * 0.606
            d <= 20000.0 -> (d * 0.340) + 1330.0
            else -> d * 0.407
        }
        5 -> when {
            d <= 5000.0 -> d * 0.636
            d <= 20000.0 -> (d * 0.357) + 1395.0
            else -> d * 0.427
        }
        6 -> when {
            d <= 5000.0 -> d * 0.665
            d <= 20000.0 -> (d * 0.374) + 1457.0
            else -> d * 0.447
        }
        else -> when { // 7+ CV
            d <= 5000.0 -> d * 0.697
            d <= 20000.0 -> (d * 0.394) + 1515.0
            else -> d * 0.470
        }
    }

    private fun motoAllowance(d: Double, cv: Int): Double = when {
        cv <= 2 -> when {
            d <= 3000.0 -> d * 0.395
            d <= 6000.0 -> (d * 0.099) + 891.0
            else -> d * 0.248
        }
        cv <= 5 -> when {
            d <= 3000.0 -> d * 0.468
            d <= 6000.0 -> (d * 0.082) + 1158.0
            else -> d * 0.275
        }
        else -> when {
            d <= 3000.0 -> d * 0.606
            d <= 6000.0 -> (d * 0.079) + 1583.0
            else -> d * 0.343
        }
    }

    private fun mopedAllowance(d: Double): Double = when {
        d <= 3000.0 -> d * 0.315
        d <= 6000.0 -> (d * 0.079) + 711.0
        else -> d * 0.198
    }

    private fun round2(v: Double): Double = round(v * 100.0) / 100.0
}
