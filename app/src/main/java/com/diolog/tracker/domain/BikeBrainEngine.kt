package com.diolog.tracker.domain

import com.diolog.tracker.data.AppSettings
import com.diolog.tracker.data.BikeDocument
import com.diolog.tracker.data.CareTaskRecord
import com.diolog.tracker.data.FuelEntry
import com.diolog.tracker.data.ServiceRecord
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

data class DocumentStatusSummary(
    val docType: String,
    val label: String,
    val document: BikeDocument?,
    val daysLeft: Long?,
    val urgency: ReminderUrgency
)

data class DickeyVaultSummary(
    val essentialReadyCount: Int,
    val totalEssentialCount: Int,
    val statuses: List<DocumentStatusSummary>,
    val insuranceDaysLeft: Long?,
    val insuranceUrgency: ReminderUrgency
)

data class WearPartHealth(
    val key: String,
    val title: String,
    val shortLabel: String,
    val healthPercent: Int,
    val kmUsed: Double?,
    val kmInterval: Int?,
    val kmRemaining: Int?,
    val daysRemaining: Long?,
    val predictedDaysLeft: Long?,
    val estimatedDueDateMillis: Long?,
    val lastDoneOdoKm: Double?,
    val lastDoneTimestampMillis: Long?,
    val urgency: ReminderUrgency,
    val hasBaseline: Boolean,
    val spec: CareTaskSpec
)

data class SmartBrainSummary(
    val headline: String,
    val nextAction: String,
    val overallUrgency: ReminderUrgency,
    val effectiveMileageKmPerL: Double,
    val isEstimatedMileage: Boolean,
    val estimatedFullTankRangeKm: Double,
    val nextSafeRefuelOdoKm: Double?,
    val dickeyVault: DickeyVaultSummary,
    val wearParts: List<WearPartHealth> = emptyList(),
    val dueWearPartsCount: Int = 0,
    val averageDailyKm: Double? = null
)

data class CareTaskSpec(
    val key: String,
    val title: String,
    val intervalKm: Int?,
    val intervalDays: Int?,
    val detail: String
)

data class GuideSection(
    val title: String,
    val subtitle: String,
    val bullets: List<String>
)

object BikeBrainEngine {

    val essentialDocOrder = listOf(
        BikeDocument.TYPE_RC to "RC Book",
        BikeDocument.TYPE_INSURANCE to "Insurance",
        BikeDocument.TYPE_PUC to "PUC Certificate",
        BikeDocument.TYPE_LICENCE to "Driving Licence"
    )

    val careTaskSpecs = listOf(
        CareTaskSpec("TIRES", "Tire Air Check (22 / 29-36 PSI)", null, 14, "Low air is the #1 reason for mileage drop on scooters."),
        CareTaskSpec("ENGINE_OIL", "Engine Oil (10W-30 MB • 0.7-0.8L)", 4000, 120, "Keeps engine cool and prevents mileage loss."),
        CareTaskSpec("AIR_FILTER", "Air Filter Clean / Replace", 4000, null, "Dirty air filter chokes mileage and pickup."),
        CareTaskSpec("BRAKES", "Brake Shoe / Pad & Free-Spin Check", 4000, null, "Dragging brakes silently waste fuel."),
        CareTaskSpec("GEAR_OIL", "Transmission / Gear Oil (0.12L)", 8000, null, "Smooth CVT pickup and reduced noise."),
        CareTaskSpec("SPARK_PLUG", "Spark Plug Clean / Replace", 8000, null, "Improves cold starts and combustion efficiency."),
        CareTaskSpec("DRIVE_BELT", "CVT V-Belt & Roller Check", 12000, null, "Inspect wear for smooth acceleration."),
        CareTaskSpec("BATTERY", "12V Battery Health / Charge", 18000, 730, "VRLA battery lasts ~2 years or 18,000 km; keep terminals clean.")
    )

    fun effectiveCareSpecs(settings: AppSettings): List<CareTaskSpec> {
        val isLargeBike = settings.engineCc > 150
        return careTaskSpecs.map { spec ->
            when (spec.key) {
                "ENGINE_OIL" -> spec.copy(
                    title = if (isLargeBike) "Engine Oil (Synthetic / JASO MA2)" else spec.title,
                    intervalKm = settings.serviceIntervalKm,
                    intervalDays = settings.serviceIntervalDays
                )
                "AIR_FILTER", "BRAKES" -> spec.copy(intervalKm = settings.serviceIntervalKm)
                "GEAR_OIL" -> if (isLargeBike) spec.copy(title = "Chain Lube & Tension Clean", intervalKm = 600) else spec
                "DRIVE_BELT" -> if (isLargeBike) spec.copy(title = "Chain & Sprocket Kit Check", intervalKm = 15000) else spec
                else -> spec
            }
        }
    }

    private fun shortLabelForKey(key: String, engineCc: Int): String = when (key) {
        "TIRES" -> "Tyre Air"
        "ENGINE_OIL" -> "Engine Oil"
        "AIR_FILTER" -> "Air Filter"
        "BRAKES" -> "Brakes"
        "GEAR_OIL" -> if (engineCc > 150) "Chain Lube" else "Gear Oil"
        "SPARK_PLUG" -> "Spark Plug"
        "DRIVE_BELT" -> if (engineCc > 150) "Chain Kit" else "V-Belt"
        "BATTERY" -> "Battery"
        else -> key
    }

    fun guideSections(settings: AppSettings): List<GuideSection> {
        val isLargeBike = settings.engineCc > 150
        return if (!isLargeBike) {
            listOf(
                GuideSection(
                    title = "Daily & Weekly Quick Specs",
                    subtitle = "${settings.bikeName} (${settings.engineCc}cc)",
                    bullets = listOf(
                        "Front Tire Air: 22 PSI • Rear Tire Air: 29 PSI (solo) / 36 PSI (with pillion)",
                        "Fuel Tank: ${settings.tankCapacityL} L • Reserve warning usually around last 1.0–1.3 L",
                        "Best Mileage Speed: Smooth acceleration between 40–55 km/h",
                        "Engine Oil Grade: 10W-30 JASO MB (scooter dry-clutch oil)"
                    )
                ),
                GuideSection(
                    title = "If Mileage Drops Suddenly",
                    subtitle = "5-minute check before visiting a mechanic",
                    bullets = listOf(
                        "1. Check both tire pressures (under-inflated rear tire can drop mileage by 15%).",
                        "2. Spin wheels on center stand — check if front/rear brake is rubbing.",
                        "3. Check air filter for heavy dust or oil clogging.",
                        "4. Try a different petrol pump on next full tank (adulterated fuel).",
                        "5. Check spark plug gap or delayed engine oil service."
                    )
                ),
                GuideSection(
                    title = "Scooter Won't Start Checklist",
                    subtitle = "Quick self-rescue steps",
                    bullets = listOf(
                        "1. Confirm side-stand engine cut-off is UP (modern Honda Dio won't start on side stand).",
                        "2. Hold left/rear brake lever firmly while pressing electric start.",
                        "3. If battery sounds weak, fold out kick-starter (if equipped) or check kill switch.",
                        "4. Check fuel gauge and ensure fuel cap breather isn't blocked."
                    )
                ),
                GuideSection(
                    title = "Traffic Check Ready Folder",
                    subtitle = "Keep these 4 inside your Dickey Vault tab",
                    bullets = listOf(
                        "Registration Certificate (RC)",
                        "Valid Motor Insurance Policy",
                        "Valid Pollution (PUC) Certificate",
                        "Driving Licence"
                    )
                )
            )
        } else {
            listOf(
                GuideSection(
                    title = "Quick Specs & Riding Care",
                    subtitle = "${settings.bikeName} (${settings.engineCc}cc)",
                    bullets = listOf(
                        "Check tire pressure every 2 weeks (28-32 PSI typical — verify sticker on swingarm).",
                        "Lubricate & clean drive chain every 500–700 km.",
                        "Fuel Tank: ${settings.tankCapacityL} L.",
                        "Service every ${settings.serviceIntervalKm} km or ${settings.serviceIntervalDays} days."
                    )
                ),
                GuideSection(
                    title = "If Mileage Drops Suddenly",
                    subtitle = "Quick inspection checklist",
                    bullets = listOf(
                        "1. Check tire air pressure and chain tension/lubrication.",
                        "2. Check if brake pads are dragging on disc.",
                        "3. Inspect air filter and spark plug.",
                        "4. Check fuel quality on next full-tank fill."
                    )
                )
            )
        }
    }

    fun analyzeBrain(
        fuelEntries: List<FuelEntry>,
        documents: List<BikeDocument>,
        summary: DashboardSummary,
        settings: AppSettings,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        serviceRecords: List<ServiceRecord> = emptyList(),
        careTasks: List<CareTaskRecord> = emptyList()
    ): SmartBrainSummary {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val vault = buildVaultSummary(documents, summary.pucStatus, settings, today, zoneId)
        val avgDailyKm = computeAverageDailyKm(fuelEntries, zoneId)
        val wearParts = analyzeWearParts(
            currentOdo = summary.latestOdometerKm,
            avgDailyKm = avgDailyKm,
            serviceRecords = serviceRecords,
            careTasks = careTasks,
            settings = settings,
            today = today,
            zoneId = zoneId
        )
        val dueWearPartsCount = wearParts.count {
            it.urgency == ReminderUrgency.OVERDUE || it.urgency == ReminderUrgency.DUE_SOON
        }

        val effectiveMileage = summary.averageMileageKmPerL
            ?: summary.lastMileageKmPerL
            ?: settings.expectedMileageKmPerL
        val isEstimated = summary.averageMileageKmPerL == null && summary.lastMileageKmPerL == null
        val rangeKm = (settings.tankCapacityL * effectiveMileage).coerceAtLeast(0.0)

        val lastFuelEntry = fuelEntries.maxWithOrNull(
            compareBy<FuelEntry> { it.timestampMillis }.thenBy { it.odometerKm }
        )
        val nextRefuelOdo = if (lastFuelEntry != null && lastFuelEntry.odometerKm > 0.0) {
            val usableFraction = if (lastFuelEntry.isFullTank) 0.85 else 0.55
            lastFuelEntry.odometerKm + (rangeKm * usableFraction)
        } else null

        // Determine top priority action across Service, Insurance, PUC, Mileage Health, and Docs
        val priorities = mutableListOf<Triple<Int, ReminderUrgency, String>>()

        if (vault.insuranceUrgency == ReminderUrgency.OVERDUE) {
            priorities.add(Triple(100, ReminderUrgency.OVERDUE, "Insurance expired! Renew immediately."))
        } else if (vault.insuranceUrgency == ReminderUrgency.DUE_SOON) {
            priorities.add(Triple(80, ReminderUrgency.DUE_SOON, "Insurance expires in ${vault.insuranceDaysLeft} days."))
        }

        val pucVault = vault.statuses.firstOrNull { it.docType == BikeDocument.TYPE_PUC }
        val effectivePucUrgency = if (summary.pucStatus.hasBaseline) summary.pucStatus.urgency else pucVault?.urgency ?: ReminderUrgency.UNSET
        val effectivePucDaysLeft = if (summary.pucStatus.hasBaseline) summary.pucStatus.daysLeftForNextPuc else pucVault?.daysLeft
        if (effectivePucUrgency == ReminderUrgency.OVERDUE) {
            priorities.add(Triple(95, ReminderUrgency.OVERDUE, "PUC expired! Renew pollution test."))
        } else if (effectivePucUrgency == ReminderUrgency.DUE_SOON) {
            priorities.add(Triple(75, ReminderUrgency.DUE_SOON, "PUC test due in ${effectivePucDaysLeft ?: 0} days."))
        }

        vault.statuses.firstOrNull { it.docType == BikeDocument.TYPE_RC }?.let { rc ->
            if (rc.urgency == ReminderUrgency.OVERDUE) {
                priorities.add(Triple(88, ReminderUrgency.OVERDUE, "RC validity expired! Check renewal status."))
            } else if (rc.urgency == ReminderUrgency.DUE_SOON) {
                priorities.add(Triple(65, ReminderUrgency.DUE_SOON, "RC expires in ${rc.daysLeft ?: 0} days."))
            }
        }

        vault.statuses.firstOrNull { it.docType == BikeDocument.TYPE_LICENCE }?.let { dl ->
            if (dl.urgency == ReminderUrgency.OVERDUE) {
                priorities.add(Triple(86, ReminderUrgency.OVERDUE, "Driving Licence expired! Renew DL."))
            } else if (dl.urgency == ReminderUrgency.DUE_SOON) {
                priorities.add(Triple(62, ReminderUrgency.DUE_SOON, "Driving Licence expires in ${dl.daysLeft ?: 0} days."))
            }
        }

        val svc = summary.serviceStatus
        if (svc.hasBaseline) {
            if (svc.urgency == ReminderUrgency.OVERDUE) {
                priorities.add(Triple(90, ReminderUrgency.OVERDUE, "Service overdue! Book maintenance soon."))
            } else if (svc.urgency == ReminderUrgency.DUE_SOON) {
                val kmLeft = svc.kmLeftForNextService.roundToInt().coerceAtLeast(0)
                val dLeft = (svc.daysLeftForNextService ?: 0L).coerceAtLeast(0L)
                priorities.add(Triple(70, ReminderUrgency.DUE_SOON, "Service due soon: $kmLeft km / $dLeft days left."))
            }
        } else {
            priorities.add(Triple(30, ReminderUrgency.UNSET, "Log your last service date & KM to start tracking."))
        }

        if (summary.mileageHealth.status == MileageHealthStatus.DROPPING_ALERT) {
            priorities.add(Triple(85, ReminderUrgency.DUE_SOON, "Mileage dropped sharply — check tire air & filter."))
        }

        if (vault.essentialReadyCount < vault.totalEssentialCount) {
            val missing = vault.totalEssentialCount - vault.essentialReadyCount
            priorities.add(Triple(20, ReminderUrgency.UNSET, "$missing road doc(s) missing in Dickey Vault."))
        }

        val topWearAlert = wearParts
            .filter { it.urgency == ReminderUrgency.OVERDUE || it.urgency == ReminderUrgency.DUE_SOON }
            .minByOrNull { it.healthPercent }
        if (topWearAlert != null) {
            val partWeight = if (topWearAlert.urgency == ReminderUrgency.OVERDUE) 74 else 56
            val partDesc = buildString {
                append(topWearAlert.shortLabel)
                append(if (topWearAlert.urgency == ReminderUrgency.OVERDUE) " due now!" else " wear at ${topWearAlert.healthPercent}%")
                topWearAlert.kmRemaining?.let { rem ->
                    if (rem > 0) append(" ($rem km left)") else append(" (${abs(rem)} km overdue)")
                }
            }
            priorities.add(Triple(partWeight, topWearAlert.urgency, partDesc))
        }

        val top = priorities.maxByOrNull { it.first }
        val overallUrgency = top?.second ?: ReminderUrgency.OK
        val nextAction = top?.third ?: "All systems healthy • ~${rangeKm.roundToInt()} km full-tank range."

        val headline = when (overallUrgency) {
            ReminderUrgency.OVERDUE -> "Action Needed"
            ReminderUrgency.DUE_SOON -> "Attention Soon"
            ReminderUrgency.UNSET -> "Setup Pending"
            ReminderUrgency.OK -> "Bike Ready & Healthy"
        }

        return SmartBrainSummary(
            headline = headline,
            nextAction = nextAction,
            overallUrgency = overallUrgency,
            effectiveMileageKmPerL = effectiveMileage,
            isEstimatedMileage = isEstimated,
            estimatedFullTankRangeKm = rangeKm,
            nextSafeRefuelOdoKm = nextRefuelOdo,
            dickeyVault = vault,
            wearParts = wearParts,
            dueWearPartsCount = dueWearPartsCount,
            averageDailyKm = avgDailyKm
        )
    }

    fun computeAverageDailyKm(
        fuelEntries: List<FuelEntry>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Double? {
        val sorted = fuelEntries
            .filter { it.odometerKm > 0.0 }
            .sortedWith(compareBy<FuelEntry> { it.timestampMillis }.thenBy { it.odometerKm })
        if (sorted.size < 2) return null

        val last = sorted.last()
        // Prefer recent 90-day riding window when >= 2 fills span it, otherwise full recorded span
        val lastDate = Instant.ofEpochMilli(last.timestampMillis).atZone(zoneId).toLocalDate()
        val windowStart = sorted.firstOrNull {
            val d = Instant.ofEpochMilli(it.timestampMillis).atZone(zoneId).toLocalDate()
            ChronoUnit.DAYS.between(d, lastDate) <= 90L
        } ?: sorted.first()

        val first = if (windowStart.id == last.id) sorted.first() else windowStart
        val firstDate = Instant.ofEpochMilli(first.timestampMillis).atZone(zoneId).toLocalDate()
        val spanDays = ChronoUnit.DAYS.between(firstDate, lastDate).coerceAtLeast(1L)
        val spanKm = (last.odometerKm - first.odometerKm).coerceAtLeast(0.0)
        if (spanKm <= 0.0) return null
        return (spanKm / spanDays.toDouble()).coerceIn(1.0, 500.0)
    }

    fun analyzeWearParts(
        currentOdo: Double,
        avgDailyKm: Double?,
        serviceRecords: List<ServiceRecord>,
        careTasks: List<CareTaskRecord>,
        settings: AppSettings,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<WearPartHealth> {
        val latestCare = latestCareByKey(careTasks)
        val latestPeriodicService = serviceRecords
            .filter { svc ->
                val t = svc.serviceType.lowercase(Locale.US)
                t.contains("periodic") || t.contains("full") || t.contains("oil") || t.contains("service")
            }
            .maxWithOrNull(compareBy<ServiceRecord> { it.timestampMillis }.thenBy { it.odometerKm })

        return effectiveCareSpecs(settings).map { spec ->
            val care = latestCare[spec.key]
            val fallbackService = if (
                spec.key in setOf("ENGINE_OIL", "AIR_FILTER", "BRAKES") &&
                latestPeriodicService != null &&
                (care == null || latestPeriodicService.timestampMillis > care.timestampMillis)
            ) {
                latestPeriodicService
            } else null

            val baseOdo = fallbackService?.odometerKm ?: care?.odometerKm
            val baseTs = fallbackService?.timestampMillis ?: care?.timestampMillis
            val hasBaseline = baseTs != null

            val shortLabel = shortLabelForKey(spec.key, settings.engineCc)

            if (!hasBaseline || baseTs == null) {
                WearPartHealth(
                    key = spec.key,
                    title = spec.title,
                    shortLabel = shortLabel,
                    healthPercent = 100,
                    kmUsed = null,
                    kmInterval = spec.intervalKm,
                    kmRemaining = null,
                    daysRemaining = null,
                    predictedDaysLeft = null,
                    estimatedDueDateMillis = null,
                    lastDoneOdoKm = null,
                    lastDoneTimestampMillis = null,
                    urgency = ReminderUrgency.UNSET,
                    hasBaseline = false,
                    spec = spec
                )
            } else {
                val baseDate = Instant.ofEpochMilli(baseTs).atZone(zoneId).toLocalDate()
                val daysUsed = ChronoUnit.DAYS.between(baseDate, today).coerceAtLeast(0L)
                val kmUsed = if (baseOdo != null && baseOdo > 0.0 && currentOdo >= baseOdo) {
                    (currentOdo - baseOdo).coerceAtLeast(0.0)
                } else null

                val kmFrac = if (spec.intervalKm != null && spec.intervalKm > 0 && kmUsed != null) {
                    (1.0 - (kmUsed / spec.intervalKm.toDouble())).coerceIn(0.0, 1.0)
                } else 1.0
                val dayFrac = if (spec.intervalDays != null && spec.intervalDays > 0) {
                    (1.0 - (daysUsed.toDouble() / spec.intervalDays.toDouble())).coerceIn(0.0, 1.0)
                } else 1.0

                val healthPct = (minOf(kmFrac, dayFrac) * 100.0).roundToInt().coerceIn(0, 100)
                val kmRem = if (spec.intervalKm != null && kmUsed != null) {
                    spec.intervalKm - kmUsed.roundToInt()
                } else null
                val daysRem = spec.intervalDays?.let { it.toLong() - daysUsed }

                val daysByPace = if (kmRem != null && avgDailyKm != null && avgDailyKm >= 1.0) {
                    (kmRem.toDouble() / avgDailyKm).roundToLong()
                } else null
                val predictedDaysLeft = listOfNotNull(daysByPace, daysRem).minOrNull()
                val estDueMillis = predictedDaysLeft?.let { d ->
                    today.plusDays(d).atStartOfDay(zoneId).toInstant().toEpochMilli()
                }

                val urgency = when {
                    (kmRem != null && kmRem <= 0) || (daysRem != null && daysRem <= 0L) || healthPct == 0 ->
                        ReminderUrgency.OVERDUE
                    healthPct <= 20 || (kmRem != null && kmRem <= 350) || (predictedDaysLeft != null && predictedDaysLeft <= 10L) ->
                        ReminderUrgency.DUE_SOON
                    else -> ReminderUrgency.OK
                }

                WearPartHealth(
                    key = spec.key,
                    title = spec.title,
                    shortLabel = shortLabel,
                    healthPercent = healthPct,
                    kmUsed = kmUsed,
                    kmInterval = spec.intervalKm,
                    kmRemaining = kmRem,
                    daysRemaining = daysRem,
                    predictedDaysLeft = predictedDaysLeft,
                    estimatedDueDateMillis = estDueMillis,
                    lastDoneOdoKm = baseOdo,
                    lastDoneTimestampMillis = baseTs,
                    urgency = urgency,
                    hasBaseline = true,
                    spec = spec
                )
            }
        }
    }

    private fun buildVaultSummary(
        documents: List<BikeDocument>,
        pucStatus: PucStatus,
        settings: AppSettings,
        today: LocalDate,
        zoneId: ZoneId
    ): DickeyVaultSummary {
        val byType = documents.groupBy { it.docType }
        var readyCount = 0
        var insDaysLeft: Long? = null
        var insUrgency = ReminderUrgency.UNSET

        val statuses = essentialDocOrder.map { (type, label) ->
            val doc = byType[type]?.maxByOrNull { it.updatedAtMillis }
            val hasDoc = doc != null && (
                !doc.photoPath.isNullOrBlank() ||
                    !doc.backPhotoPath.isNullOrBlank() ||
                    !doc.pdfPath.isNullOrBlank() ||
                    doc.docNumber.isNotBlank() ||
                    doc.expiryDateMillis != null ||
                    doc.extractedDetailsJson.isNotBlank()
                )

            // PUC can come from either BikeDocument expiry or PucRecord
            val effectiveExpiry = when (type) {
                BikeDocument.TYPE_PUC -> doc?.expiryDateMillis ?: pucStatus.nextPucDateMillis
                else -> doc?.expiryDateMillis
            }

            val daysLeft = effectiveExpiry?.let { exp ->
                val expDate = Instant.ofEpochMilli(exp).atZone(zoneId).toLocalDate()
                ChronoUnit.DAYS.between(today, expDate)
            }

            val alertLead = when (type) {
                BikeDocument.TYPE_INSURANCE -> settings.insuranceAlertBeforeDays
                BikeDocument.TYPE_PUC -> settings.pucAlertBeforeDays
                else -> 30
            }

            val urgency = when {
                daysLeft != null && daysLeft <= 0L -> ReminderUrgency.OVERDUE
                daysLeft != null && daysLeft <= alertLead -> ReminderUrgency.DUE_SOON
                hasDoc || daysLeft != null -> ReminderUrgency.OK
                else -> ReminderUrgency.UNSET
            }

            if (hasDoc || (type == BikeDocument.TYPE_PUC && pucStatus.hasBaseline)) {
                readyCount++
            }

            if (type == BikeDocument.TYPE_INSURANCE) {
                insDaysLeft = daysLeft
                insUrgency = urgency
            }

            DocumentStatusSummary(
                docType = type,
                label = label,
                document = doc,
                daysLeft = daysLeft,
                urgency = urgency
            )
        }

        return DickeyVaultSummary(
            essentialReadyCount = readyCount,
            totalEssentialCount = essentialDocOrder.size,
            statuses = statuses,
            insuranceDaysLeft = insDaysLeft,
            insuranceUrgency = insUrgency
        )
    }

    fun latestCareByKey(tasks: List<CareTaskRecord>): Map<String, CareTaskRecord> =
        tasks.groupBy { it.taskKey }.mapValues { (_, list) -> list.maxBy { it.timestampMillis } }

    fun formatDaysBadge(daysLeft: Long?): String = when {
        daysLeft == null -> "Saved"
        daysLeft < 0 -> "Expired ${abs(daysLeft)}d ago"
        daysLeft == 0L -> "Expires today"
        else -> "$daysLeft days left"
    }

    fun fmt1(v: Double): String = String.format(Locale.US, "%.1f", v)
}
