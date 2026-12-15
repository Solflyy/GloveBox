package com.diolog.tracker.domain

import com.diolog.tracker.data.AppSettings
import com.diolog.tracker.data.FuelEntry
import com.diolog.tracker.data.PucRecord
import com.diolog.tracker.data.ServiceRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class MileageCalculatorTest {

    private val zone = ZoneId.of("Asia/Kolkata")

    private fun millisOn(date: LocalDate): Long =
        date.atTime(10, 0).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `calculates full-tank to full-tank mileage including partial fills`() {
        val today = LocalDate.of(2026, 12, 3)
        val entries = listOf(
            FuelEntry(id = 1, timestampMillis = millisOn(today.minusDays(20)), odometerKm = 10000.0, liters = 4.0, priceInr = 400.0, pricePerLiter = 100.0, isFullTank = true),
            FuelEntry(id = 2, timestampMillis = millisOn(today.minusDays(10)), odometerKm = 10100.0, liters = 2.0, priceInr = 200.0, pricePerLiter = 100.0, isFullTank = false),
            FuelEntry(id = 3, timestampMillis = millisOn(today), odometerKm = 10250.0, liters = 3.0, priceInr = 300.0, pricePerLiter = 100.0, isFullTank = true)
        )

        val summary = MileageCalculator.calculateDashboard(
            fuelEntries = entries,
            serviceRecords = emptyList(),
            pucRecords = emptyList(),
            settings = AppSettings(mileageFormula = MileageFormula.FULL_TO_FULL_TOPUP),
            nowMillis = millisOn(today),
            zoneId = zone
        )

        assertNull(summary.mileageByEntryId[1L])
        assertNull(summary.mileageByEntryId[2L])
        // 250 km / (2.0 + 3.0) L = 50.0 km/L
        assertEquals(50.0, summary.mileageByEntryId[3L]!!, 0.01)
        assertEquals(50.0, summary.lastMileageKmPerL!!, 0.01)
        assertEquals(50.0, summary.averageMileageKmPerL!!, 0.01)
        // (200 + 300) / 250 km = 2.0 INR/km
        assertEquals(2.0, summary.costPerKmInr!!, 0.01)
        assertEquals(10250.0, summary.latestOdometerKm, 0.01)
    }

    @Test
    fun `computes traveled km from last service, days left, and urgency`() {
        val today = LocalDate.of(2026, 12, 3)
        val settings = AppSettings(
            serviceIntervalKm = 4000,
            serviceIntervalDays = 120,
            serviceAlertBeforeKm = 300,
            serviceAlertBeforeDays = 7
        )
        val service = ServiceRecord(
            id = 1,
            timestampMillis = millisOn(today.minusDays(100)),
            odometerKm = 10000.0
        )
        val fuel = FuelEntry(
            id = 1,
            timestampMillis = millisOn(today),
            odometerKm = 13800.0,
            liters = 3.0,
            priceInr = 300.0,
            pricePerLiter = 100.0,
            isFullTank = true
        )

        val summary = MileageCalculator.calculateDashboard(
            fuelEntries = listOf(fuel),
            serviceRecords = listOf(service),
            pucRecords = emptyList(),
            settings = settings,
            nowMillis = millisOn(today),
            zoneId = zone
        )

        val svc = summary.serviceStatus
        assertTrue(svc.hasBaseline)
        assertEquals(3800.0, svc.traveledSinceServiceKm, 0.01)
        assertEquals(200.0, svc.kmLeftForNextService, 0.01)
        assertEquals(20L, svc.daysLeftForNextService)
        assertEquals(ReminderUrgency.DUE_SOON, svc.urgency)
    }

    @Test
    fun `computes puc days remaining and overdue state`() {
        val today = LocalDate.of(2026, 12, 3)
        val expiryMillis = today.plusDays(10).atStartOfDay(zone).toInstant().toEpochMilli()
        val puc = PucRecord(
            id = 1,
            timestampMillis = millisOn(today.minusDays(170)),
            validityDays = 180,
            expiryMillis = expiryMillis
        )

        val summary = MileageCalculator.calculateDashboard(
            fuelEntries = emptyList(),
            serviceRecords = emptyList(),
            pucRecords = listOf(puc),
            settings = AppSettings(pucAlertBeforeDays = 15),
            nowMillis = millisOn(today),
            zoneId = zone
        )

        assertNotNull(summary.pucStatus.daysLeftForNextPuc)
        assertEquals(10L, summary.pucStatus.daysLeftForNextPuc)
        assertEquals(ReminderUrgency.DUE_SOON, summary.pucStatus.urgency)
    }

    @Test
    fun `detects mileage drop alert compared to previous fill`() {
        val today = LocalDate.of(2026, 12, 3)
        val entries = listOf(
            FuelEntry(id = 1, timestampMillis = millisOn(today.minusDays(20)), odometerKm = 10000.0, liters = 4.0, priceInr = 400.0, pricePerLiter = 100.0, isFullTank = true),
            // 200 km / 4.0 L = 50 km/L
            FuelEntry(id = 2, timestampMillis = millisOn(today.minusDays(10)), odometerKm = 10200.0, liters = 4.0, priceInr = 400.0, pricePerLiter = 100.0, isFullTank = true),
            // 140 km / 4.0 L = 35 km/L -> -30% drop!
            FuelEntry(id = 3, timestampMillis = millisOn(today), odometerKm = 10340.0, liters = 4.0, priceInr = 400.0, pricePerLiter = 100.0, isFullTank = true)
        )

        val summary = MileageCalculator.calculateDashboard(
            fuelEntries = entries,
            serviceRecords = emptyList(),
            pucRecords = emptyList(),
            settings = AppSettings(mileageFormula = MileageFormula.FULL_TO_FULL_TOPUP),
            nowMillis = millisOn(today),
            zoneId = zone
        )

        assertEquals(MileageHealthStatus.DROPPING_ALERT, summary.mileageHealth.status)
        assertEquals(-15.0, summary.mileageHealth.deltaFromPreviousKmPerL!!, 0.01)
        assertEquals(-30.0, summary.mileageHealth.deltaFromPreviousPercent!!, 0.01)
    }

    @Test
    fun `excludes last unused fill in LAST_FILL_UNUSED mode and compares with FULL_TO_FULL_TOPUP on user log`() {
        val dec5 = LocalDate.of(2026, 12, 5)
        val dec8 = LocalDate.of(2026, 12, 8)
        val dec9 = LocalDate.of(2026, 12, 9)
        val dec10 = LocalDate.of(2026, 12, 10)
        val entries = listOf(
            FuelEntry(id = 1, timestampMillis = millisOn(dec5), odometerKm = 41848.0, liters = 4.76, priceInr = 550.49, pricePerLiter = 115.65, isFullTank = true),
            FuelEntry(id = 2, timestampMillis = millisOn(dec8), odometerKm = 42015.0, liters = 3.72, priceInr = 430.22, pricePerLiter = 115.65, isFullTank = false),
            FuelEntry(id = 3, timestampMillis = millisOn(dec9), odometerKm = 42161.5, liters = 3.20, priceInr = 370.00, pricePerLiter = 115.63, isFullTank = true),
            FuelEntry(id = 4, timestampMillis = millisOn(dec10), odometerKm = 42340.0, liters = 4.23, priceInr = 489.20, pricePerLiter = 115.65, isFullTank = true)
        )

        val unusedLastSummary = MileageCalculator.calculateDashboard(
            fuelEntries = entries,
            serviceRecords = emptyList(),
            pucRecords = emptyList(),
            settings = AppSettings(mileageFormula = MileageFormula.LAST_FILL_UNUSED),
            nowMillis = millisOn(dec10),
            zoneId = zone
        )

        assertEquals(4L, unusedLastSummary.lastFillPendingId)
        assertNull(unusedLastSummary.mileageByEntryId[4L])
        // Cycle 1: (42161.5 - 41848) = 313.5 km / (4.76 + 3.72 = 8.48 L) = 36.97 km/L
        assertEquals(36.97, unusedLastSummary.mileageByEntryId[1L]!!, 0.05)
        // Cycle 2: (42340 - 42161.5) = 178.5 km / 3.20 L = 55.78 km/L
        assertEquals(55.78, unusedLastSummary.mileageByEntryId[3L]!!, 0.05)
        // Overall avg: 492.0 km / (4.76 + 3.72 + 3.20 = 11.68 L) = 42.12 km/L
        assertEquals(42.12, unusedLastSummary.averageMileageKmPerL!!, 0.05)
        assertEquals((550.49 + 430.22 + 370.00) / 492.0, unusedLastSummary.costPerKmInr!!, 0.02)

        val topUpSummary = MileageCalculator.calculateDashboard(
            fuelEntries = entries,
            serviceRecords = emptyList(),
            pucRecords = emptyList(),
            settings = AppSettings(mileageFormula = MileageFormula.FULL_TO_FULL_TOPUP),
            nowMillis = millisOn(dec10),
            zoneId = zone
        )
        assertEquals(45.30, topUpSummary.mileageByEntryId[3L]!!, 0.05)
        assertEquals(42.20, topUpSummary.mileageByEntryId[4L]!!, 0.05)
        assertEquals(44.13, topUpSummary.averageMileageKmPerL!!, 0.05)
    }

    @Test
    fun `computes period report statistics for month and 3 months`() {
        val nov = LocalDate.of(2026, 11, 15)
        val dec = LocalDate.of(2026, 12, 3)
        val entries = listOf(
            FuelEntry(id = 1, timestampMillis = millisOn(nov), odometerKm = 41100.0, liters = 4.0, priceInr = 400.0, pricePerLiter = 100.0, isFullTank = true),
            FuelEntry(id = 2, timestampMillis = millisOn(dec.minusDays(2)), odometerKm = 41200.0, liters = 2.5, priceInr = 250.0, pricePerLiter = 100.0, isFullTank = true),
            FuelEntry(id = 3, timestampMillis = millisOn(dec), odometerKm = 41350.0, liters = 3.0, priceInr = 300.0, pricePerLiter = 100.0, isFullTank = true)
        )

        val summary = MileageCalculator.calculateDashboard(
            fuelEntries = entries,
            serviceRecords = emptyList(),
            pucRecords = emptyList(),
            settings = AppSettings(mileageFormula = MileageFormula.FULL_TO_FULL_TOPUP),
            nowMillis = millisOn(dec),
            zoneId = zone
        )

        val decReport = MileageCalculator.calculateReport(
            fuelEntries = entries,
            mileageByEntryId = summary.mileageByEntryId,
            range = ReportRange.MONTH,
            periodOffset = 0,
            nowMillis = millisOn(dec),
            zoneId = zone
        )

        assertEquals("December 2026", decReport.periodLabel)
        assertEquals(150.0, decReport.totalDistanceKm, 0.01)
        assertEquals(550.0, decReport.totalSpentInr, 0.01)
        assertEquals(2, decReport.refillCount)
        assertEquals(45.0, decReport.averageMileageKmPerL!!, 0.01)
        assertEquals(5, decReport.progressPoints.size)
    }
}
