package com.diolog.tracker.domain

import com.diolog.tracker.data.AppSettings
import com.diolog.tracker.data.FuelEntry
import com.diolog.tracker.data.PucRecord
import com.diolog.tracker.data.ServiceRecord
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

enum class ReminderUrgency {
    UNSET,
    OK,
    DUE_SOON,
    OVERDUE
}

enum class MileageFormula(val label: String, val summary: String) {
    LAST_FILL_UNUSED(
        label = "Last Fill Unused",
        summary = "Excludes your latest refill until the next odometer reading is logged"
    ),
    FULL_TO_FULL_TOPUP(
        label = "Tank-to-Tank (Top-Up)",
        summary = "Skips first full tank; uses each refill to measure fuel replaced"
    )
}

enum class MileageHealthStatus {
    NEED_MORE_DATA,
    EXCELLENT,
    GOOD,
    WATCH,
    DROPPING_ALERT
}

data class MileageHealth(
    val status: MileageHealthStatus,
    val latestMileageKmPerL: Double?,
    val previousMileageKmPerL: Double?,
    val deltaFromPreviousKmPerL: Double?,
    val deltaFromPreviousPercent: Double?,
    val baselineMileageKmPerL: Double?,
    val deltaFromBaselinePercent: Double?,
    val headline: String,
    val advice: String
)

data class ServiceStatus(
    val hasBaseline: Boolean,
    val lastServiceOdometerKm: Double?,
    val lastServiceDateMillis: Long?,
    val currentOdometerKm: Double,
    val traveledSinceServiceKm: Double,
    val kmLeftForNextService: Double,
    val daysSinceService: Long?,
    val daysLeftForNextService: Long?,
    val nextServiceDateMillis: Long?,
    val urgency: ReminderUrgency
)

data class PucStatus(
    val hasBaseline: Boolean,
    val lastPucDateMillis: Long?,
    val nextPucDateMillis: Long?,
    val daysLeftForNextPuc: Long?,
    val urgency: ReminderUrgency
)

data class MonthlyMileageBar(
    val monthLabel: String,
    val avgKmPerL: Double?,
    val isLatest: Boolean
)

enum class ReportRange(val label: String) {
    MONTH("Month"),
    THREE_MONTHS("3 Months"),
    YEAR("Year")
}

data class ReportProgressPoint(
    val label: String,
    val mileageKmPerL: Double?
)

data class ReportStats(
    val periodLabel: String,
    val totalDistanceKm: Double,
    val averageMileageKmPerL: Double?,
    val totalSpentInr: Double,
    val refillCount: Int,
    val progressPoints: List<ReportProgressPoint>
)

data class DashboardSummary(
    val latestOdometerKm: Double,
    val lastMileageKmPerL: Double?,
    val averageMileageKmPerL: Double?,
    val costPerKmInr: Double?,
    val thisMonthSpendInr: Double,
    val thisMonthDistanceKm: Double,
    val totalSpendInr: Double,
    val totalLiters: Double,
    val totalFills: Int,
    val lastFuelPricePerLiter: Double?,
    val lastFillPendingId: Long? = null,
    val mileageFormula: MileageFormula = MileageFormula.LAST_FILL_UNUSED,
    val mileageByEntryId: Map<Long, Double>,
    val monthlyMileageBars: List<MonthlyMileageBar>,
    val mileageHealth: MileageHealth,
    val serviceStatus: ServiceStatus,
    val pucStatus: PucStatus
)

object MileageCalculator {

    fun calculateDashboard(
        fuelEntries: List<FuelEntry>,
        serviceRecords: List<ServiceRecord>,
        pucRecords: List<PucRecord>,
        settings: AppSettings,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): DashboardSummary {
        val sortedAsc = fuelEntries.sortedWith(
            compareBy<FuelEntry> { it.timestampMillis }.thenBy { it.odometerKm }
        )

        val mileageByEntryId = mutableMapOf<Long, Double>()
        val cycleMileages = mutableListOf<Double>()
        val cycleStatsByMonth = mutableMapOf<YearMonth, Pair<Double, Double>>() // (km, liters)
        var lastFullOdo: Double? = null
        var pendingLiters = 0.0
        var pendingSpend = 0.0
        var totalCycleKm = 0.0
        var totalCycleLiters = 0.0
        var totalCycleSpend = 0.0
        var lastMileage: Double? = null
        val formula = settings.mileageFormula
        val lastFillPendingId = if (formula == MileageFormula.LAST_FILL_UNUSED && sortedAsc.isNotEmpty()) {
            sortedAsc.last().id
        } else {
            null
        }

        if (formula == MileageFormula.LAST_FILL_UNUSED) {
            var anchorFull: FuelEntry? = null
            var usedLiters = 0.0
            var usedSpend = 0.0

            for (entry in sortedAsc) {
                val anchor = anchorFull
                if (anchor == null) {
                    if (entry.isFullTank && entry.odometerKm > 0.0) {
                        anchorFull = entry
                        usedLiters = entry.liters
                        usedSpend = entry.priceInr
                    }
                    continue
                }

                if (entry.isFullTank && entry.odometerKm > anchor.odometerKm && usedLiters > 0.0) {
                    val deltaKm = entry.odometerKm - anchor.odometerKm
                    val kmPerL = deltaKm / usedLiters
                    if (kmPerL.isFinite() && kmPerL > 0.0) {
                        mileageByEntryId[anchor.id] = kmPerL
                        cycleMileages.add(kmPerL)
                        lastMileage = kmPerL
                        totalCycleKm += deltaKm
                        totalCycleLiters += usedLiters
                        totalCycleSpend += usedSpend
                        val ym = YearMonth.from(Instant.ofEpochMilli(entry.timestampMillis).atZone(zoneId).toLocalDate())
                        val prev = cycleStatsByMonth[ym] ?: (0.0 to 0.0)
                        cycleStatsByMonth[ym] = (prev.first + deltaKm) to (prev.second + usedLiters)
                    }
                    // This entry is the new start; its liters are NOT consumed yet!
                    anchorFull = entry
                    usedLiters = entry.liters
                    usedSpend = entry.priceInr
                } else {
                    // Partial refill inside the ongoing cycle
                    usedLiters += entry.liters
                    usedSpend += entry.priceInr
                }
            }
        } else {
            for (entry in sortedAsc) {
                if (lastFullOdo == null) {
                    if (entry.isFullTank && entry.odometerKm > 0.0) {
                        lastFullOdo = entry.odometerKm
                        pendingLiters = 0.0
                        pendingSpend = 0.0
                    }
                    continue
                }

                pendingLiters += entry.liters
                pendingSpend += entry.priceInr

                if (entry.isFullTank && entry.odometerKm > lastFullOdo && pendingLiters > 0.0) {
                    val deltaKm = entry.odometerKm - lastFullOdo
                    val kmPerL = deltaKm / pendingLiters
                    if (kmPerL.isFinite() && kmPerL > 0.0) {
                        mileageByEntryId[entry.id] = kmPerL
                        cycleMileages.add(kmPerL)
                        lastMileage = kmPerL
                        totalCycleKm += deltaKm
                        totalCycleLiters += pendingLiters
                        totalCycleSpend += pendingSpend
                        val ym = YearMonth.from(Instant.ofEpochMilli(entry.timestampMillis).atZone(zoneId).toLocalDate())
                        val prev = cycleStatsByMonth[ym] ?: (0.0 to 0.0)
                        cycleStatsByMonth[ym] = (prev.first + deltaKm) to (prev.second + pendingLiters)
                    }
                    lastFullOdo = entry.odometerKm
                    pendingLiters = 0.0
                    pendingSpend = 0.0
                }
            }
        }

        val averageMileage = if (totalCycleLiters > 0.0) totalCycleKm / totalCycleLiters else null
        val costPerKm = if (totalCycleKm > 0.0) totalCycleSpend / totalCycleKm else null

        val latestFuelOdo = sortedAsc.maxOfOrNull { it.odometerKm } ?: 0.0
        val latestService = serviceRecords.maxWithOrNull(
            compareBy<ServiceRecord> { it.timestampMillis }.thenBy { it.odometerKm }
        )
        val latestOdo = maxOf(latestFuelOdo, latestService?.odometerKm ?: 0.0)

        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val currentYm = YearMonth.from(today)
        val thisMonthEntries = sortedAsc.filter {
            val d = Instant.ofEpochMilli(it.timestampMillis).atZone(zoneId).toLocalDate()
            d.year == today.year && d.month == today.month
        }
        val thisMonthSpend = thisMonthEntries.sumOf { it.priceInr }
        val thisMonthDistanceKm = cycleStatsByMonth[currentYm]?.first ?: if (thisMonthEntries.size >= 2) {
            (thisMonthEntries.last().odometerKm - thisMonthEntries.first().odometerKm).coerceAtLeast(0.0)
        } else 0.0

        val windowMonths = (4L downTo 0L).map { currentYm.minusMonths(it) }
        val latestNonEmptyMonth = windowMonths.lastOrNull { (cycleStatsByMonth[it]?.second ?: 0.0) > 0.0 }
        val monthlyMileageBars = windowMonths.map { ym ->
            val stats = cycleStatsByMonth[ym]
            val avg = if (stats != null && stats.second > 0.0) stats.first / stats.second else null
            MonthlyMileageBar(
                monthLabel = ym.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH),
                avgKmPerL = avg,
                isLatest = ym == latestNonEmptyMonth
            )
        }

        val totalSpend = sortedAsc.sumOf { it.priceInr }
        val totalLiters = sortedAsc.sumOf { it.liters }
        val lastFuelPricePerLiter = sortedAsc.lastOrNull { it.pricePerLiter > 0.0 }?.pricePerLiter

        val mileageHealth = computeMileageHealth(cycleMileages, settings)

        val serviceStatus = computeServiceStatus(
            latestOdo = latestOdo,
            latestService = latestService,
            settings = settings,
            today = today,
            zoneId = zoneId
        )

        val latestPuc = pucRecords.maxByOrNull { it.expiryMillis }
        val pucStatus = computePucStatus(
            latestPuc = latestPuc,
            settings = settings,
            today = today,
            zoneId = zoneId
        )

        return DashboardSummary(
            latestOdometerKm = latestOdo,
            lastMileageKmPerL = lastMileage,
            averageMileageKmPerL = averageMileage,
            costPerKmInr = costPerKm,
            thisMonthSpendInr = thisMonthSpend,
            thisMonthDistanceKm = thisMonthDistanceKm,
            totalSpendInr = totalSpend,
            totalLiters = totalLiters,
            totalFills = sortedAsc.size,
            lastFuelPricePerLiter = lastFuelPricePerLiter,
            lastFillPendingId = lastFillPendingId,
            mileageFormula = formula,
            mileageByEntryId = mileageByEntryId,
            monthlyMileageBars = monthlyMileageBars,
            mileageHealth = mileageHealth,
            serviceStatus = serviceStatus,
            pucStatus = pucStatus
        )
    }

    private fun computeMileageHealth(
        cycleMileages: List<Double>,
        settings: AppSettings
    ): MileageHealth {
        if (cycleMileages.isEmpty()) {
            return MileageHealth(
                status = MileageHealthStatus.NEED_MORE_DATA,
                latestMileageKmPerL = null,
                previousMileageKmPerL = null,
                deltaFromPreviousKmPerL = null,
                deltaFromPreviousPercent = null,
                baselineMileageKmPerL = settings.expectedMileageKmPerL,
                deltaFromBaselinePercent = null,
                headline = "Waiting for 2 full-tank fills",
                advice = "Target for ${settings.bikeName}: ~${fmt1(settings.expectedMileageKmPerL)} km/L (${settings.ridingCondition.label})."
            )
        }

        val latest = cycleMileages.last()
        val previous = if (cycleMileages.size >= 2) cycleMileages[cycleMileages.size - 2] else null
        val baseline = if (cycleMileages.size >= 2) {
            cycleMileages.dropLast(1).takeLast(3).average()
        } else {
            settings.expectedMileageKmPerL
        }

        val deltaPrev = previous?.let { latest - it }
        val deltaPrevPct = previous?.takeIf { it > 0.0 }?.let { ((latest - it) / it) * 100.0 }
        val deltaBasePct = if (baseline > 0.0) ((latest - baseline) / baseline) * 100.0 else null

        val worstDropPct = listOfNotNull(deltaPrevPct, deltaBasePct).minOrNull() ?: 0.0

        val status = when {
            worstDropPct <= -15.0 -> MileageHealthStatus.DROPPING_ALERT
            worstDropPct <= -8.0 -> MileageHealthStatus.WATCH
            (deltaPrevPct != null && deltaPrevPct >= 3.0) || (deltaBasePct != null && deltaBasePct >= 0.0) ->
                MileageHealthStatus.EXCELLENT
            else -> MileageHealthStatus.GOOD
        }

        val compareText = if (deltaPrev != null && deltaPrevPct != null) {
            val sign = if (deltaPrev >= 0) "+" else ""
            "$sign${fmt1(deltaPrev)} km/L (${sign}${fmt1(deltaPrevPct)}%) vs previous fill"
        } else {
            val baseDiff = deltaBasePct ?: 0.0
            val sign = if (baseDiff >= 0) "+" else ""
            "${sign}${fmt1(baseDiff)}% vs ${fmt1(baseline)} km/L target"
        }

        val (headline, advice) = when (status) {
            MileageHealthStatus.EXCELLENT ->
                "Mileage Healthy (${fmt1(latest)} km/L)" to "$compareText. Engine & fuel efficiency look great."
            MileageHealthStatus.GOOD ->
                "Mileage Steady (${fmt1(latest)} km/L)" to "$compareText. Normal variation for ${settings.ridingCondition.label.lowercase()}."
            MileageHealthStatus.WATCH ->
                "Slight Drop (${fmt1(latest)} km/L)" to "$compareText. Monitor next fill and check tire air pressure."
            MileageHealthStatus.DROPPING_ALERT ->
                "Mileage Dropping! (${fmt1(latest)} km/L)" to "$compareText. Dropped ${fmt1(abs(worstDropPct))}% — check tire pressure, air filter, spark plug, or brake drag."
            MileageHealthStatus.NEED_MORE_DATA ->
                "Waiting for data" to ""
        }

        return MileageHealth(
            status = status,
            latestMileageKmPerL = latest,
            previousMileageKmPerL = previous,
            deltaFromPreviousKmPerL = deltaPrev,
            deltaFromPreviousPercent = deltaPrevPct,
            baselineMileageKmPerL = baseline,
            deltaFromBaselinePercent = deltaBasePct,
            headline = headline,
            advice = advice
        )
    }

    private fun fmt1(v: Double): String = String.format(Locale.US, "%.1f", v)

    private fun computeServiceStatus(
        latestOdo: Double,
        latestService: ServiceRecord?,
        settings: AppSettings,
        today: LocalDate,
        zoneId: ZoneId
    ): ServiceStatus {
        if (latestService == null) {
            return ServiceStatus(
                hasBaseline = false,
                lastServiceOdometerKm = null,
                lastServiceDateMillis = null,
                currentOdometerKm = latestOdo,
                traveledSinceServiceKm = 0.0,
                kmLeftForNextService = settings.serviceIntervalKm.toDouble(),
                daysSinceService = null,
                daysLeftForNextService = null,
                nextServiceDateMillis = null,
                urgency = ReminderUrgency.UNSET
            )
        }

        val traveledKm = (latestOdo - latestService.odometerKm).coerceAtLeast(0.0)
        val kmLeft = settings.serviceIntervalKm - traveledKm

        val serviceDate = Instant.ofEpochMilli(latestService.timestampMillis).atZone(zoneId).toLocalDate()
        val daysSince = ChronoUnit.DAYS.between(serviceDate, today).coerceAtLeast(0L)
        val nextServiceDate = serviceDate.plusDays(settings.serviceIntervalDays.toLong())
        val daysLeft = ChronoUnit.DAYS.between(today, nextServiceDate)
        val nextServiceDateMillis = nextServiceDate.atStartOfDay(zoneId).toInstant().toEpochMilli()

        val urgency = when {
            kmLeft <= 0.0 || daysLeft <= 0L -> ReminderUrgency.OVERDUE
            kmLeft <= settings.serviceAlertBeforeKm || daysLeft <= settings.serviceAlertBeforeDays -> ReminderUrgency.DUE_SOON
            else -> ReminderUrgency.OK
        }

        return ServiceStatus(
            hasBaseline = true,
            lastServiceOdometerKm = latestService.odometerKm,
            lastServiceDateMillis = latestService.timestampMillis,
            currentOdometerKm = latestOdo,
            traveledSinceServiceKm = traveledKm,
            kmLeftForNextService = kmLeft,
            daysSinceService = daysSince,
            daysLeftForNextService = daysLeft,
            nextServiceDateMillis = nextServiceDateMillis,
            urgency = urgency
        )
    }

    private fun computePucStatus(
        latestPuc: PucRecord?,
        settings: AppSettings,
        today: LocalDate,
        zoneId: ZoneId
    ): PucStatus {
        if (latestPuc == null) {
            return PucStatus(
                hasBaseline = false,
                lastPucDateMillis = null,
                nextPucDateMillis = null,
                daysLeftForNextPuc = null,
                urgency = ReminderUrgency.UNSET
            )
        }

        val expiryDate = Instant.ofEpochMilli(latestPuc.expiryMillis).atZone(zoneId).toLocalDate()
        val daysLeft = ChronoUnit.DAYS.between(today, expiryDate)

        val urgency = when {
            daysLeft <= 0L -> ReminderUrgency.OVERDUE
            daysLeft <= settings.pucAlertBeforeDays -> ReminderUrgency.DUE_SOON
            else -> ReminderUrgency.OK
        }

        return PucStatus(
            hasBaseline = true,
            lastPucDateMillis = latestPuc.timestampMillis,
            nextPucDateMillis = latestPuc.expiryMillis,
            daysLeftForNextPuc = daysLeft,
            urgency = urgency
        )
    }

    /**
     * Computes filtered report statistics and monthly mileage line points for Screen 9 (Reports & Statistics).
     */
    fun calculateReport(
        fuelEntries: List<FuelEntry>,
        mileageByEntryId: Map<Long, Double>,
        range: ReportRange,
        periodOffset: Int = 0,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): ReportStats {
        val safeOffset = periodOffset.coerceAtLeast(0)
        val anchorDate = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val anchorYm = YearMonth.from(anchorDate)

        val (startYm, endYm, periodLabel) = when (range) {
            ReportRange.MONTH -> {
                val target = anchorYm.minusMonths(safeOffset.toLong())
                val label = "${target.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} ${target.year}"
                Triple(target, target, label)
            }
            ReportRange.THREE_MONTHS -> {
                val end = anchorYm.minusMonths(safeOffset.toLong() * 3L)
                val start = end.minusMonths(2)
                val sName = start.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
                val eName = end.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
                Triple(start, end, "$sName – $eName ${end.year}")
            }
            ReportRange.YEAR -> {
                val targetYear = anchorYm.year - safeOffset
                Triple(YearMonth.of(targetYear, 1), YearMonth.of(targetYear, 12), targetYear.toString())
            }
        }

        val sortedAsc = fuelEntries.sortedWith(
            compareBy<FuelEntry> { it.timestampMillis }.thenBy { it.odometerKm }
        )

        val periodEntries = sortedAsc.filter { entry ->
            val ym = YearMonth.from(Instant.ofEpochMilli(entry.timestampMillis).atZone(zoneId).toLocalDate())
            !ym.isBefore(startYm) && !ym.isAfter(endYm)
        }

        val totalSpent = periodEntries.sumOf { it.priceInr }
        val periodCycles = periodEntries.mapNotNull { mileageByEntryId[it.id] }
        val avgMileage = if (periodCycles.isNotEmpty()) periodCycles.average() else null

        val distanceKm = if (periodEntries.size >= 2) {
            (periodEntries.last().odometerKm - periodEntries.first().odometerKm).coerceAtLeast(0.0)
        } else {
            val prevBeforePeriod = sortedAsc.lastOrNull { entry ->
                val ym = YearMonth.from(Instant.ofEpochMilli(entry.timestampMillis).atZone(zoneId).toLocalDate())
                ym.isBefore(startYm)
            }
            if (periodEntries.size == 1 && prevBeforePeriod != null) {
                (periodEntries.first().odometerKm - prevBeforePeriod.odometerKm).coerceAtLeast(0.0)
            } else {
                0.0
            }
        }

        val chartEndYm = endYm
        val chartMonths = when (range) {
            ReportRange.YEAR -> (0..11).map { YearMonth.of(endYm.year, it + 1) }
            else -> (4L downTo 0L).map { chartEndYm.minusMonths(it) }
        }
        val byMonth = sortedAsc.groupBy {
            YearMonth.from(Instant.ofEpochMilli(it.timestampMillis).atZone(zoneId).toLocalDate())
        }
        val progressPoints = chartMonths.map { ym ->
            val vals = byMonth[ym].orEmpty().mapNotNull { mileageByEntryId[it.id] }
            ReportProgressPoint(
                label = ym.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH),
                mileageKmPerL = if (vals.isNotEmpty()) vals.average() else null
            )
        }

        return ReportStats(
            periodLabel = periodLabel,
            totalDistanceKm = distanceKm,
            averageMileageKmPerL = avgMileage,
            totalSpentInr = totalSpent,
            refillCount = periodEntries.size,
            progressPoints = progressPoints
        )
    }
}
