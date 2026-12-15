package com.diolog.tracker.domain

import java.time.LocalDate

enum class RidingCondition(val label: String) {
    CITY("City Traffic"),
    MIXED("Mixed"),
    HIGHWAY("Highway")
}

data class VehiclePreset(
    val name: String,
    val engineCc: Int,
    val tankCapacityL: Double,
    val baseServiceKm: Int,
    val baseServiceDays: Int,
    val baseMileageKmPerL: Double
)

data class VehicleRecommendation(
    val serviceIntervalKm: Int,
    val serviceIntervalDays: Int,
    val pucValidityDays: Int,
    val expectedMileageKmPerL: Double,
    val summaryReason: String
)

object VehicleProfileAnalyzer {

    val presets = listOf(
        VehiclePreset("Honda Dio 110", 110, 5.3, 4000, 120, 48.0),
        VehiclePreset("Honda Dio 125", 125, 5.3, 4000, 120, 46.0),
        VehiclePreset("Honda Activa", 110, 5.3, 4000, 120, 47.0),
        VehiclePreset("TVS Jupiter", 110, 5.1, 4000, 120, 48.0),
        VehiclePreset("Suzuki Access 125", 125, 5.0, 4000, 120, 47.0),
        VehiclePreset("Motorcycle (150cc)", 150, 12.0, 3500, 120, 45.0)
    )

    fun findPreset(modelName: String): VehiclePreset? =
        presets.firstOrNull { it.name.equals(modelName.trim(), ignoreCase = true) }

    fun analyze(
        modelName: String,
        modelYear: Int,
        engineCc: Int,
        condition: RidingCondition,
        currentYear: Int = LocalDate.now().year
    ): VehicleRecommendation {
        val preset = findPreset(modelName)
        val baseKm = preset?.baseServiceKm ?: when {
            engineCc <= 125 -> 4000
            engineCc <= 200 -> 3500
            else -> 5000
        }
        val baseDays = preset?.baseServiceDays ?: 120
        val baseMileage = preset?.baseMileageKmPerL ?: when {
            engineCc <= 115 -> 48.0
            engineCc <= 135 -> 46.0
            engineCc <= 180 -> 42.0
            else -> 32.0
        }

        val ageYears = (currentYear - modelYear).coerceAtLeast(0)

        var recKm = baseKm + when (condition) {
            RidingCondition.CITY -> -500
            RidingCondition.MIXED -> 0
            RidingCondition.HIGHWAY -> 500
        }
        var recDays = when (condition) {
            RidingCondition.CITY -> 90
            RidingCondition.MIXED -> baseDays
            RidingCondition.HIGHWAY -> baseDays
        }
        var recMileage = baseMileage + when (condition) {
            RidingCondition.CITY -> -4.0
            RidingCondition.MIXED -> 0.0
            RidingCondition.HIGHWAY -> 4.0
        }

        if (ageYears >= 5) {
            recKm -= 500
            recDays = minOf(recDays, 90)
            recMileage -= 3.0
        }

        recKm = recKm.coerceIn(2000, 10000)
        recMileage = recMileage.coerceIn(15.0, 75.0)
        val recPucDays = if (ageYears <= 1) 365 else 180

        val reasonParts = mutableListOf<String>()
        reasonParts.add("${engineCc}cc ${condition.label.lowercase()}")
        if (ageYears >= 5) reasonParts.add("${ageYears}yr age adjusted")
        val reason = "Tuned for ${reasonParts.joinToString(" + ")}: service every $recKm km or $recDays days, target ~${recMileage.toInt()} km/L."

        return VehicleRecommendation(
            serviceIntervalKm = recKm,
            serviceIntervalDays = recDays,
            pucValidityDays = recPucDays,
            expectedMileageKmPerL = recMileage,
            summaryReason = reason
        )
    }
}
