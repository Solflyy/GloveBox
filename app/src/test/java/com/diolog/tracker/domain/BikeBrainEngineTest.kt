package com.diolog.tracker.domain

import com.diolog.tracker.data.AppSettings
import com.diolog.tracker.data.BikeDocument
import com.diolog.tracker.data.CareTaskRecord
import com.diolog.tracker.data.FuelEntry
import com.diolog.tracker.data.ServiceRecord
import com.diolog.tracker.scan.DocumentDetailKeys
import com.diolog.tracker.scan.DocumentOcrParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class BikeBrainEngineTest {

    private val zone = ZoneId.of("Asia/Kolkata")

    @Test
    fun `computes full-tank range, dickey vault count, and insurance priority`() {
        val today = LocalDate.of(2026, 12, 4)
        val nowMillis = today.atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
        val settings = AppSettings(tankCapacityL = 5.3, expectedMileageKmPerL = 50.0, insuranceAlertBeforeDays = 15)

        val entries = listOf(
            FuelEntry(id = 1, timestampMillis = nowMillis - 86400000L * 5, odometerKm = 10000.0, liters = 4.0, priceInr = 400.0, pricePerLiter = 100.0, isFullTank = true),
            FuelEntry(id = 2, timestampMillis = nowMillis, odometerKm = 10200.0, liters = 4.0, priceInr = 400.0, pricePerLiter = 100.0, isFullTank = true)
        )
        val insExpiry = today.plusDays(5).atStartOfDay(zone).toInstant().toEpochMilli()
        val docs = listOf(
            BikeDocument(id = 1, docType = BikeDocument.TYPE_RC, title = "RC", docNumber = "KA01AB1234"),
            BikeDocument(id = 2, docType = BikeDocument.TYPE_INSURANCE, title = "Insurance", docNumber = "POL-998877", expiryDateMillis = insExpiry)
        )

        val summary = MileageCalculator.calculateDashboard(entries, emptyList(), emptyList(), settings, nowMillis, zone)
        val brain = BikeBrainEngine.analyzeBrain(entries, docs, summary, settings, nowMillis, zone)

        // 5.3 L * 50.0 km/L = 265 km
        assertEquals(265.0, brain.estimatedFullTankRangeKm, 0.1)
        assertEquals(2, brain.dickeyVault.essentialReadyCount)
        assertEquals(5L, brain.dickeyVault.insuranceDaysLeft)
        assertEquals(ReminderUrgency.DUE_SOON, brain.dickeyVault.insuranceUrgency)
        assertTrue(brain.nextAction.contains("Insurance expires in 5 days"))
    }

    @Test
    fun `parses registration number and expiry date from document OCR text`() {
        val raw = """
            MOTOR INSURANCE CERTIFICATE
            Policy No: OG-26-1001-1802-00012345
            Registration No: KA 05 MN 4321
            Valid Upto: 18/08/2027
        """.trimIndent()

        val parsed = DocumentOcrParser.parseDocumentText(raw, zone)
        assertEquals(BikeDocument.TYPE_INSURANCE, parsed.detectedDocType)
        assertEquals("OG-26-1001-1802-00012345", parsed.docNumber)
        assertNotNull(parsed.expiryDateMillis)
        val dt = Instant.ofEpochMilli(parsed.expiryDateMillis!!).atZone(zone).toLocalDate()
        assertEquals(LocalDate.of(2027, 8, 18), dt)
    }

    @Test
    fun `detects document type for PUC, DL, RC and Service Bill OCR text`() {
        val puc = DocumentOcrParser.parseDocumentText(
            "POLLUTION UNDER CONTROL CERTIFICATE\nCertificate No: PUC987654\nValid Till: 20-05-2027",
            zone
        )
        assertEquals(BikeDocument.TYPE_PUC, puc.detectedDocType)
        assertNotNull(puc.expiryDateMillis)

        val dl = DocumentOcrParser.parseDocumentText(
            "UNION OF INDIA DRIVING LICENCE\nDL No: KA01 20190012345\nValid Till: 01-01-2039",
            zone
        )
        assertEquals(BikeDocument.TYPE_LICENCE, dl.detectedDocType)
        assertNotNull(dl.docNumber)

        val rc = DocumentOcrParser.parseDocumentText(
            "CERTIFICATE OF REGISTRATION\nChassis No: ME4JF...\nReg No: KA05AB9876",
            zone
        )
        assertEquals(BikeDocument.TYPE_RC, rc.detectedDocType)
        assertEquals("KA05AB9876", rc.docNumber)

        val bill = DocumentOcrParser.parseDocumentText(
            "HONDA AUTHORIZED SERVICE\nTax Invoice #INV-402\nTotal Amount Rs 650",
            zone
        )
        assertEquals(BikeDocument.TYPE_BILL, bill.detectedDocType)
    }

    @Test
    fun `merges RC front and back OCR details and preserves JSON round-trip`() {
        val rcFront = """
            FORM 23A REGISTRATION CERTIFICATE
            Reg No: MH 12 AB 4567
            Owner Name: DEEPAK RAM
            Reg Date: 14/03/2024
            Valid Upto: 13/03/2039
        """.trimIndent()
        val rcBack = """
            Chassis No: ME4JF502JMA123456
            Engine No: JF50E8123456
            Maker: HONDA DIO 110
            Fuel Type: PETROL
            Mfg Year: 2024
            Registering Authority: RTO PUNE
        """.trimIndent()

        val frontParsed = DocumentOcrParser.parseDocumentText(rcFront, BikeDocument.TYPE_RC, zone)
        val backParsed = DocumentOcrParser.parseDocumentText(rcBack, BikeDocument.TYPE_RC, zone)
        val merged = DocumentOcrParser.mergeExtractedData(frontParsed, backParsed, BikeDocument.TYPE_RC)

        assertEquals("MH12AB4567", merged.docNumber)
        assertEquals("Deepak Ram", merged.fields[DocumentDetailKeys.OWNER_NAME])
        assertEquals("ME4JF502JMA123456", merged.fields[DocumentDetailKeys.CHASSIS_NO])
        assertEquals("JF50E8123456", merged.fields[DocumentDetailKeys.ENGINE_NO])
        assertEquals("Honda Dio 110", merged.fields[DocumentDetailKeys.MAKER_MODEL])
        assertEquals("Petrol", merged.fields[DocumentDetailKeys.FUEL_TYPE])
        assertEquals("2024", merged.fields[DocumentDetailKeys.MFG_YEAR])
        assertEquals("RTO PUNE", merged.fields[DocumentDetailKeys.REG_AUTHORITY])
        assertNotNull(merged.expiryDateMillis)

        val encoded = DocumentOcrParser.encodeFieldsJson(merged.fields)
        val decoded = DocumentOcrParser.decodeFieldsJson(encoded)
        assertEquals(merged.fields, decoded)
    }

    @Test
    fun `extracts rich insurance PDF fields including insurer IDV premium and dates`() {
        val pdfText = """
            ACKO GENERAL INSURANCE LIMITED
            Two Wheeler Package Policy - Comprehensive
            Policy No: ACKO/2W/99881122
            Period of Insurance: From 10/01/2026 to 09/01/2027
            Total IDV: Rs 58,400
            Total Policy Premium: INR 1,849.00
        """.trimIndent()

        val parsed = DocumentOcrParser.parseDocumentText(pdfText, BikeDocument.TYPE_INSURANCE, zone)
        assertEquals("ACKO/2W/99881122", parsed.docNumber)
        assertEquals("Acko General Insurance", parsed.fields[DocumentDetailKeys.INSURER])
        assertEquals("Comprehensive", parsed.fields[DocumentDetailKeys.POLICY_TYPE])
        assertEquals("₹58,400", parsed.fields[DocumentDetailKeys.IDV])
        assertEquals("₹1,849.00", parsed.fields[DocumentDetailKeys.PREMIUM])
        assertEquals("10/01/2026", parsed.fields[DocumentDetailKeys.START_DATE])
        val expDate = Instant.ofEpochMilli(parsed.expiryDateMillis!!).atZone(zone).toLocalDate()
        assertEquals(LocalDate.of(2027, 1, 9), expDate)
    }

    @Test
    fun `merges Driving Licence front and back details cleanly`() {
        val dlFront = """
            INDIAN UNION DRIVING LICENCE
            DL No: MH1220190054321
            Name: DEEPAK RAM
            DOB: 12-06-1998
            Blood Group: O+
        """.trimIndent()
        val dlBack = """
            Class of Vehicle: MCWG, LMV
            Date of Issue: 15-05-2019
            Valid Till: 11-06-2038
            Licensing Authority: RTO PUNE
        """.trimIndent()

        val merged = DocumentOcrParser.mergeExtractedData(
            DocumentOcrParser.parseDocumentText(dlFront, BikeDocument.TYPE_LICENCE, zone),
            DocumentOcrParser.parseDocumentText(dlBack, BikeDocument.TYPE_LICENCE, zone),
            BikeDocument.TYPE_LICENCE
        )

        assertEquals("MH1220190054321", merged.docNumber)
        assertEquals("Deepak Ram", merged.fields[DocumentDetailKeys.HOLDER_NAME])
        assertEquals("12-06-1998", merged.fields[DocumentDetailKeys.DOB])
        assertEquals("O+", merged.fields[DocumentDetailKeys.BLOOD_GROUP])
        assertEquals("MCWG, LMV", merged.fields[DocumentDetailKeys.VEHICLE_CLASS])
        assertEquals("15-05-2019", merged.fields[DocumentDetailKeys.START_DATE])
        assertEquals("RTO PUNE", merged.fields[DocumentDetailKeys.REG_AUTHORITY])
    }

    @Test
    fun `predicts wear-part health percentages, overdue alerts, and daily-pace ETA`() {
        val today = LocalDate.of(2026, 12, 15)
        val nowMillis = today.atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
        val tenDaysAgo = today.minusDays(10).atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
        val sixtyDaysAgo = today.minusDays(60).atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
        val settings = AppSettings(serviceIntervalKm = 4000, serviceIntervalDays = 120)

        // 500 km across 10 days = 50 km/day riding pace
        val fuels = listOf(
            FuelEntry(id = 1, timestampMillis = tenDaysAgo, odometerKm = 41000.0, liters = 4.0, priceInr = 400.0, pricePerLiter = 100.0, isFullTank = true),
            FuelEntry(id = 2, timestampMillis = nowMillis, odometerKm = 41500.0, liters = 4.0, priceInr = 400.0, pricePerLiter = 100.0, isFullTank = true)
        )
        // Periodic service at 38,000 km -> 3,500 km traveled since service -> Oil/Filter/Brakes = 500 km (13%) left, ~10d ETA!
        val services = listOf(
            ServiceRecord(id = 1, timestampMillis = sixtyDaysAgo, odometerKm = 38000.0, costInr = 950.0, serviceType = "Periodic Service")
        )
        // Spark plug logged at 33,000 km -> 8,500 km used (8,000 km limit -> -500 km OVERDUE)
        val careTasks = listOf(
            CareTaskRecord(id = 1, taskKey = "SPARK_PLUG", title = "Spark Plug", odometerKm = 33000.0, timestampMillis = sixtyDaysAgo)
        )

        val summary = MileageCalculator.calculateDashboard(fuels, services, emptyList(), settings, nowMillis, zone)
        val brain = BikeBrainEngine.analyzeBrain(
            fuelEntries = fuels,
            documents = emptyList(),
            summary = summary,
            settings = settings,
            nowMillis = nowMillis,
            zoneId = zone,
            serviceRecords = services,
            careTasks = careTasks
        )

        assertEquals(50.0, brain.averageDailyKm!!, 0.1)
        assertEquals(8, brain.wearParts.size)

        val oil = brain.wearParts.first { it.key == "ENGINE_OIL" }
        assertTrue(oil.hasBaseline)
        assertEquals(500, oil.kmRemaining)
        assertEquals(13, oil.healthPercent)
        assertEquals(10L, oil.predictedDaysLeft)
        assertEquals(ReminderUrgency.DUE_SOON, oil.urgency)

        val plug = brain.wearParts.first { it.key == "SPARK_PLUG" }
        assertEquals(0, plug.healthPercent)
        assertEquals(-500, plug.kmRemaining)
        assertEquals(ReminderUrgency.OVERDUE, plug.urgency)

        assertTrue(brain.dueWearPartsCount >= 4)
        assertNotNull(brain.wearParts.firstOrNull { it.key == "BATTERY" })
    }
}
