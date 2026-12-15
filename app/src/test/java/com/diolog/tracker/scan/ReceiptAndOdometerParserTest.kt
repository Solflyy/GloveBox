package com.diolog.tracker.scan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class ReceiptAndOdometerParserTest {

    private val zone = ZoneId.of("Asia/Kolkata")

    @Test
    fun `extracts price and datetime from UPI screenshot text`() {
        val sample = """
            Paid to IndianOil Petrol Bunk
            ₹350.00
            Completed • 03 Dec 2026, 5:42 pm
            UPI Ref: 633812349876
        """.trimIndent()

        val parsed = ReceiptAndOdometerParser.parseOcrText(
            rawText = sample,
            fallbackTimestampMillis = null,
            lastKnownOdoKm = 14200.0,
            zoneId = zone
        )

        assertEquals(350.0, parsed.priceInr!!, 0.01)
        assertTrue(parsed.notes!!.startsWith("IndianOil"))
        assertTrue(parsed.notes!!.contains("UPI 633812349876"))
        assertNotNull(parsed.timestampMillis)
        val dt = Instant.ofEpochMilli(parsed.timestampMillis!!).atZone(zone).toLocalDateTime()
        assertEquals(2026, dt.year)
        assertEquals(12, dt.monthValue)
        assertEquals(3, dt.dayOfMonth)
        assertEquals(17, dt.hour)
        assertEquals(42, dt.minute)
    }

    @Test
    fun `extracts odometer reading using previous odo hint and ignores speed or year`() {
        val sample = """
            HONDA
            0 km/h
            14528
            TOTAL
            12:34
        """.trimIndent()

        val parsed = ReceiptAndOdometerParser.parseOcrText(
            rawText = sample,
            fallbackTimestampMillis = 1700000000000L,
            lastKnownOdoKm = 14200.0,
            zoneId = zone
        )

        assertEquals(14528.0, parsed.odometerKm!!, 0.01)
    }

    @Test
    fun `extracts liters, rate, and amount from petrol pump receipt and merges with odo scan`() {
        val odoScan = ReceiptAndOdometerParser.parseOcrText(
            rawText = "ODO 14528 km",
            fallbackTimestampMillis = 1700000000000L,
            lastKnownOdoKm = 14200.0,
            zoneId = zone
        )

        val billScan = ReceiptAndOdometerParser.parseOcrText(
            rawText = """
                HP PETROL PUMP
                DATE: 03/12/2026 18:10
                RATE: 101.45
                VOL: 3.45 L
                AMT: 350.00
            """.trimIndent(),
            fallbackTimestampMillis = null,
            lastKnownOdoKm = 14200.0,
            zoneId = zone
        )

        val merged = ReceiptAndOdometerParser.mergeExtraction(odoScan, billScan)
        assertEquals(14528.0, merged.odometerKm!!, 0.01)
        assertEquals(3.45, merged.liters!!, 0.01)
        assertEquals(350.0, merged.priceInr!!, 0.01)
        assertEquals(101.45, merged.pricePerLiter!!, 0.01)
        assertEquals("HP Petrol", merged.notes)
    }

    @Test
    fun `parses real Jio-bp cash memo column layout without false odometer matches`() {
        val jioBpReceipt = """
            Reliance BP Mobility Limited
            Plot No. 333/141
            Ankadakatte village Koteshwara
            Kundapur-546222
            RO ID: 1045 / RO Code: KRF035
            PIN: 576222
            Contact No: 9611123935
            Cash Memo - Original
            Date : 05/12/2026 10:19:26
            Inv : 26120514408
            Product
            PETROL
            Qty
            4.76
            UoM
            Litre
            Rate-Rs
            115.65
            Amount-Rs
            550.49
            Total Invoice Amount: Rs.550.49
            Method Of Payment : CASH
            Amount Tendered : Rs.550.49
            KST No: 80450003 w.e.f 06.06.2020
            FP-5/DSM-13 Sat, 05 Dec 2026 10:19:31
        """.trimIndent()

        val parsed = ReceiptAndOdometerParser.parseOcrText(
            rawText = jioBpReceipt,
            fallbackTimestampMillis = null,
            lastKnownOdoKm = null,
            zoneId = zone
        )

        assertNull(parsed.odometerKm) // must NOT mistake RO ID 1045 or Plot No 333 as odometer
        assertEquals(4.76, parsed.liters!!, 0.01)
        assertEquals(115.65, parsed.pricePerLiter!!, 0.01)
        assertEquals(550.49, parsed.priceInr!!, 0.01)
        assertTrue(parsed.hasPrintedTimestamp)
        val dt = Instant.ofEpochMilli(parsed.timestampMillis!!).atZone(zone).toLocalDateTime()
        assertEquals(2026, dt.year)
        assertEquals(12, dt.monthValue)
        assertEquals(5, dt.dayOfMonth)
        assertEquals(10, dt.hour)
        assertEquals(19, dt.minute)
        assertTrue(parsed.notes!!.contains("Jio-bp"))
        assertTrue(parsed.notes!!.contains("Inv 26120514408"))
    }

    @Test
    fun `parses Honda Dio analog drum odometer with dial noise and 3-photo BHIM UPI merge`() {
        val dioCluster = """
            60
            50 70
            40 ECONOMY 80
            30 km 90
            4 1 8 4 8 6
            20 100
            10 110
            0 km/h
        """.trimIndent()

        val bhimUpi = """
            10:40 30:21 69
            BHIM - Bharat's Own Payments App
            Paid
            ₹550.49
            Paid in 1.3 Seconds
            Banking Name
            Reliance BP Mobility Limited
            KUNDAPUR
            Transaction ID
            102006396269
            Date & Time
            5th Dec 26, 10:20
            am
            Trip plans running over budget?
            Get Personal Loans up to ₹1500000
        """.trimIndent()

        val odoParsed = ReceiptAndOdometerParser.parseOcrText(
            rawText = dioCluster,
            fallbackTimestampMillis = 1700000000000L,
            lastKnownOdoKm = 41510.0,
            zoneId = zone
        )
        assertEquals(41848.6, odoParsed.odometerKm!!, 0.01)

        val upiParsed = ReceiptAndOdometerParser.parseOcrText(
            rawText = bhimUpi,
            fallbackTimestampMillis = null,
            lastKnownOdoKm = 41510.0,
            zoneId = zone
        )
        assertEquals(550.49, upiParsed.priceInr!!, 0.01)
        assertNull(upiParsed.odometerKm)
        assertTrue(upiParsed.hasPrintedTimestamp)
        val upiDt = Instant.ofEpochMilli(upiParsed.timestampMillis!!).atZone(zone).toLocalDateTime()
        assertEquals(2026, upiDt.year)
        assertEquals(12, upiDt.monthValue)
        assertEquals(5, upiDt.dayOfMonth)
        assertEquals(10, upiDt.hour)
        assertEquals(20, upiDt.minute)
        assertTrue(upiParsed.notes!!.contains("UPI 102006396269"))

        // Full 3-photo merge (Odo + Bill + UPI) leaves zero manual fields missing
        val billParsed = ReceiptAndOdometerParser.parseOcrText(
            rawText = "Reliance BP Mobility Limited\nDate : 05/12/2026 10:19:26\nInv : 26120514408\nPETROL 4.76 Litre 115.65 550.49",
            fallbackTimestampMillis = null,
            lastKnownOdoKm = 41510.0,
            zoneId = zone
        )
        val allMerged = ReceiptAndOdometerParser.mergeExtraction(
            ReceiptAndOdometerParser.mergeExtraction(billParsed, odoParsed),
            upiParsed
        )
        assertEquals(41848.6, allMerged.odometerKm!!, 0.01)
        assertEquals(4.76, allMerged.liters!!, 0.01)
        assertEquals(550.49, allMerged.priceInr!!, 0.01)
        assertEquals(115.65, allMerged.pricePerLiter!!, 0.01)
        assertTrue(allMerged.notes!!.contains("Inv 26120514408"))
        assertTrue(allMerged.notes!!.contains("UPI 102006396269"))
    }

    @Test
    fun `parses Tatsuno petrol pump dispenser display and ignores keypad and totalizer`() {
        val pumpDisplay = """
            ENSURE ZERO BEFORE DELIVERY
            529.68 RUPEES
            LITRE 115.65
            4.58 LITRES
            NOZ 1: 177835360.91R
            1829215.19L
            7 8 9 F1
            4 5 6 F2
            1 2 3 F3
        """.trimIndent()

        val parsed = ReceiptAndOdometerParser.parseOcrText(
            rawText = pumpDisplay,
            fallbackTimestampMillis = 1796449119000L,
            lastKnownOdoKm = 41510.0,
            zoneId = zone
        )

        assertNull(parsed.odometerKm) // never mistake 789 / 456 / 123 / 789456 for odometer
        assertEquals(529.68, parsed.priceInr!!, 0.01)
        assertEquals(115.65, parsed.pricePerLiter!!, 0.01)
        assertEquals(4.58, parsed.liters!!, 0.01)

        // Even when sun glare washes out "4.58" on LITRES, compute liters from Rupees / Rate
        val glareDisplay = """
            ENSURE ZERO BEFORE DELIVERY
            529.68
            RUPEES
            LITRE 115.65
            LITRES
        """.trimIndent()
        val glareParsed = ReceiptAndOdometerParser.parseOcrText(
            rawText = glareDisplay,
            fallbackTimestampMillis = 1796449119000L,
            lastKnownOdoKm = 41510.0,
            zoneId = zone
        )
        assertEquals(529.68, glareParsed.priceInr!!, 0.01)
        assertEquals(115.65, glareParsed.pricePerLiter!!, 0.01)
        assertEquals(4.58, glareParsed.liters!!, 0.01)
    }
}
