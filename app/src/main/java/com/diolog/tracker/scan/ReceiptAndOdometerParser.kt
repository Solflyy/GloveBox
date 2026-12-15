package com.diolog.tracker.scan

import com.diolog.tracker.data.FuelEntry
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatterBuilder
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round

data class ExtractedFuelData(
    val odometerKm: Double? = null,
    val liters: Double? = null,
    val priceInr: Double? = null,
    val pricePerLiter: Double? = null,
    val timestampMillis: Long? = null,
    val hasPrintedTimestamp: Boolean = false,
    val notes: String? = null,
    val rawText: String = "",
    val source: String = FuelEntry.SOURCE_MANUAL
)

/**
 * Offline smart parser for:
 * - Petrol pump receipts (Jio-bp / Reliance BP, IndianOil, HP, BPCL, Shell, Nayara — row or column OCR)
 * - Analog / digital scooter odometer clusters (including 5+1 drum wheels like 4 1 8 4 8 [6] -> 41848.6)
 * - UPI payment screenshots (BHIM, GPay, PhonePe, Paytm — filtering out loan/ad banners & phone status bars)
 */
object ReceiptAndOdometerParser {

    private val priorityAmountLinePatterns = listOf(
        Regex("""(?:total\s*invoice\s*amount|invoice\s*amount|net\s*(?:amt|amount)|grand\s*total|amount\s*tendered|bill\s*amount)\s*[:\-]?\s*(?:₹|rs\.?|inr|rupees)?\s*([0-9]{1,5}(?:,[0-9]{3})*(?:\.[0-9]{1,2})?)""", RegexOption.IGNORE_CASE),
        Regex("""(?:paid|total|amount|amt|sale)\s*[:\-]?\s*(?:₹|rs\.?|inr|rupees)?\s*([0-9]{1,5}(?:,[0-9]{3})*(?:\.[0-9]{1,2})?)""", RegexOption.IGNORE_CASE)
    )

    private val currencySymbolPattern = Regex(
        """(?:₹|rs\.?|inr|rupees)\s*([0-9]{1,5}(?:,[0-9]{3})*(?:\.[0-9]{1,2})?)""",
        RegexOption.IGNORE_CASE
    )

    private val trailingCurrencyPattern = Regex(
        """([0-9]{2,4}\.[0-9]{1,2})\s*(?:₹|rs\.?|inr|rupees)\b""",
        RegexOption.IGNORE_CASE
    )

    private val literPatterns = listOf(
        Regex("""\b([0-9]{1,2}(?:\.[0-9]{1,3})?)\s*(?:ltrs?|lit(?:er|re)s?|l)\b""", RegexOption.IGNORE_CASE),
        Regex("""(?:vol(?:ume)?|qty|quantity|fuel)\s*[:\-]?\s*([0-9]{1,2}(?:\.[0-9]{1,3})?)(?![.\d])""", RegexOption.IGNORE_CASE),
        Regex("""(?:ltrs?|lit(?:er|re)s?)\s*[:\-]?\s*([0-9]{1,2}(?:\.[0-9]{1,3})?)(?![.\d])""", RegexOption.IGNORE_CASE)
    )

    private val ratePatterns = listOf(
        Regex("""(?:rate(?:\s*-\s*rs)?|price\s*/?\s*l|unit\s*price)\s*[:\-]?\s*(?:₹|rs\.?)?\s*([0-9]{2,3}\.[0-9]{1,2})(?![.\d])""", RegexOption.IGNORE_CASE),
        Regex("""([0-9]{2,3}(?:\.[0-9]{1,2})?)\s*/\s*l\b""", RegexOption.IGNORE_CASE)
    )

    private val explicitOdoPatterns = listOf(
        Regex("""(?:odo(?:meter)?|total\s*km|reading|km\s*reading)\s*[:\-]?\s*([0-9]{2,6}(?:\.[0-9])?)""", RegexOption.IGNORE_CASE),
        Regex("""([0-9]{3,6}(?:\.[0-9])?)\s*km\b""", RegexOption.IGNORE_CASE)
    )

    private val invoiceIdPattern = Regex(
        """(?:inv(?:oice)?(?:\s*no\.?)?|bill\s*(?:no\.?|#)|receipt\s*(?:no\.?|#))\s*[:#\-]?\s*([A-Z0-9\-]{5,20})""",
        RegexOption.IGNORE_CASE
    )

    private val transactionIdPattern = Regex(
        """(?:transaction\s*id|txn\s*id|upi\s*ref(?:\s*no)?|utr(?:\s*no)?|ref\s*no\.?)\s*[:#\-]?\s*([A-Z0-9]{8,24})""",
        RegexOption.IGNORE_CASE
    )

    private val stationKeywords = listOf(
        "Reliance BP Mobility" to "Jio-bp (Reliance BP)",
        "Jio-bp" to "Jio-bp",
        "Jio bp" to "Jio-bp",
        "IndianOil" to "IndianOil",
        "IOCL" to "IndianOil",
        "HPCL" to "HP Petrol",
        "Hindustan Petroleum" to "HP Petrol",
        "HP Petrol" to "HP Petrol",
        "BPCL" to "Bharat Petroleum",
        "Bharat Petroleum" to "Bharat Petroleum",
        "Shell" to "Shell",
        "Nayara" to "Nayara",
        "Essar" to "Nayara",
        "Reliance" to "Reliance BP"
    )

    private val adOrNoiseLineKeywords = listOf(
        "LOAN", "PERSONAL LOAN", "FINANCE", "UP TO ₹", "UP TO RS",
        "EMI", "CREDIT", "CASHBACK", "REWARD", "KST", "CST", "GSTN", "CIN"
    )

    private val billOrPaymentMarkers = listOf(
        "INVOICE", "CASH MEMO", "TAX INVOICE", "AMOUNT TENDERED", "RATE-RS",
        "TRANSACTION ID", "UPI", "BHIM", "PAID", "GOOGLE PAY", "PHONEPE", "PAYTM",
        "GSTN", "RO ID", "TOLL FREE", "CUSTOMERCARE", "BANKING NAME",
        "ENSURE ZERO", "BEFORE DELIVERY", "RUPEES", "LITRES", "TATSUNO", "GILBARCO", "NOZ "
    )

    fun parseOcrText(
        rawText: String,
        fallbackTimestampMillis: Long? = null,
        lastKnownOdoKm: Double? = null,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): ExtractedFuelData {
        if (rawText.isBlank()) {
            return ExtractedFuelData(
                timestampMillis = fallbackTimestampMillis,
                hasPrintedTimestamp = false,
                rawText = rawText,
                source = FuelEntry.SOURCE_ML_KIT
            )
        }

        val normalized = rawText.replace("\r\n", "\n")
        val lines = normalized.lines().map { it.trim() }.filter { it.isNotEmpty() }

        var priceInr = extractPrice(normalized, lines)
        var rate = extractRate(normalized, lines)
        var liters = extractLiters(normalized, lines)

        // Full 3-way math solver (handles pump dispensers & glitched labels: Price ≈ Liters * Rate)
        if (priceInr == null || liters == null || rate == null) {
            val triplet = solvePriceRateLitersTriplet(normalized, priceInr, rate, liters)
            if (priceInr == null && triplet.first != null) priceInr = triplet.first
            if (rate == null && triplet.second != null) rate = triplet.second
            if (liters == null && triplet.third != null) liters = triplet.third
        }

        // Cross-solve missing or column-split liters/rate using Price = Liters * Rate math
        if (priceInr != null && (liters == null || rate == null)) {
            val solved = solveRateAndLitersFromDecimals(normalized, priceInr, rate, liters)
            if (rate == null && solved.first != null) rate = solved.first
            if (liters == null && solved.second != null) liters = solved.second
        }

        // Dispenser fallback when RUPEES line got separated from rate (e.g. "529.68\n...\n115.65")
        if (priceInr != null && rate == null) {
            val upper = normalized.uppercase(Locale.US)
            if (upper.contains("RUPEES") || upper.contains("LITRES") || upper.contains("BEFORE DELIVERY")) {
                val rateCandidate = Regex("""\b(\d{2,3}\.\d{2})\b""")
                    .findAll(normalized)
                    .mapNotNull { it.groupValues[1].toDoubleOrNull() }
                    .firstOrNull { it in 60.0..180.0 && abs(it - priceInr) > 1.0 }
                if (rateCandidate != null) rate = rateCandidate
            }
        }

        if (liters == null && priceInr != null && rate != null && rate > 40.0) {
            val computed = priceInr / rate
            if (computed in 0.15..25.0) {
                liters = round(computed * 100.0) / 100.0
            }
        }
        val effectiveRate = rate ?: if (priceInr != null && liters != null && liters > 0.0) {
            round((priceInr / liters) * 100.0) / 100.0
        } else null

        val odoKm = extractOdometer(normalized, lines, lastKnownOdoKm, priceInr, liters, effectiveRate)
        val printedTs = extractTimestampMillis(normalized, lines, zoneId)
        val notes = extractNotes(normalized, lines)

        return ExtractedFuelData(
            odometerKm = odoKm,
            liters = liters,
            priceInr = priceInr,
            pricePerLiter = effectiveRate,
            timestampMillis = printedTs ?: fallbackTimestampMillis,
            hasPrintedTimestamp = printedTs != null,
            notes = notes,
            rawText = rawText,
            source = FuelEntry.SOURCE_ML_KIT
        )
    }

    fun mergeExtraction(
        existing: ExtractedFuelData,
        incoming: ExtractedFuelData
    ): ExtractedFuelData {
        val price = incoming.priceInr ?: existing.priceInr
        val liters = incoming.liters ?: existing.liters
        val rate = incoming.pricePerLiter ?: existing.pricePerLiter ?: if (price != null && liters != null && liters > 0.0) {
            round((price / liters) * 100.0) / 100.0
        } else null

        // Printed bill/UPI timestamp always wins over generic EXIF photo timestamp
        val resolvedTimestamp = when {
            incoming.hasPrintedTimestamp && incoming.timestampMillis != null -> incoming.timestampMillis
            existing.hasPrintedTimestamp && existing.timestampMillis != null -> existing.timestampMillis
            else -> incoming.timestampMillis ?: existing.timestampMillis
        }

        val combinedNotes = mergeNoteSnippets(existing.notes, incoming.notes)

        return ExtractedFuelData(
            odometerKm = incoming.odometerKm ?: existing.odometerKm,
            liters = liters,
            priceInr = price,
            pricePerLiter = rate,
            timestampMillis = resolvedTimestamp,
            hasPrintedTimestamp = existing.hasPrintedTimestamp || incoming.hasPrintedTimestamp,
            notes = combinedNotes,
            rawText = listOf(existing.rawText, incoming.rawText)
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString("\n---\n"),
            source = incoming.source
        )
    }

    private fun mergeNoteSnippets(first: String?, second: String?): String? {
        val parts = linkedSetOf<String>()
        listOfNotNull(first, second).forEach { block ->
            block.split("•")
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .forEach { snippet ->
                    val alreadyCovered = parts.any { existing ->
                        existing.equals(snippet, ignoreCase = true) ||
                            existing.contains(snippet, ignoreCase = true)
                    }
                    if (!alreadyCovered) {
                        parts.removeAll { snippet.contains(it, ignoreCase = true) }
                        parts.add(snippet)
                    }
                }
        }
        return parts.joinToString(" • ").ifBlank { null }
    }

    private fun extractPrice(text: String, lines: List<String>): Double? {
        val safeLines = lines.filterNot { line ->
            val u = line.uppercase(Locale.US)
            adOrNoiseLineKeywords.any { kw -> u.contains(kw) }
        }
        val safeText = safeLines.joinToString("\n")

        // 1. Line-by-line labeled amount or Paid -> ₹550.49 (across adjacent line)
        for (i in safeLines.indices) {
            val line = safeLines[i]
            for (pattern in priorityAmountLinePatterns) {
                pattern.find(line)?.groupValues?.getOrNull(1)
                    ?.replace(",", "")?.toDoubleOrNull()
                    ?.takeIf { it in 10.0..5000.0 }
                    ?.let { return it }
            }
            if (line.equals("Paid", ignoreCase = true) || line.uppercase(Locale.US).startsWith("TOTAL INVOICE AMOUNT")) {
                safeLines.getOrNull(i + 1)?.let { next ->
                    currencySymbolPattern.find(next)?.groupValues?.getOrNull(1)
                        ?.replace(",", "")?.toDoubleOrNull()
                        ?.takeIf { it in 10.0..5000.0 }
                        ?.let { return it }
                }
            }
        }

        // 2. Explicit currency symbol (₹ / Rs. / INR) on safe lines
        currencySymbolPattern.findAll(safeText)
            .mapNotNull { it.groupValues[1].replace(",", "").toDoubleOrNull() }
            .firstOrNull { it in 10.0..5000.0 }
            ?.let { return it }

        trailingCurrencyPattern.findAll(safeText)
            .mapNotNull { it.groupValues[1].replace(",", "").toDoubleOrNull() }
            .firstOrNull { it in 10.0..5000.0 }
            ?.let { return it }

        return null
    }

    private fun extractLiters(text: String, lines: List<String>): Double? {
        for (pattern in literPatterns) {
            pattern.findAll(text)
                .mapNotNull { it.groupValues[1].toDoubleOrNull() }
                .firstOrNull { it in 0.15..25.0 }
                ?.let { return it }
        }
        // Handle table column layout: "Qty" / "UoM" above "4.76" / "Litre"
        for (i in 0 until lines.size - 1) {
            val lu = lines[i].uppercase(Locale.US)
            if (lu == "QTY" || lu == "VOLUME" || lu == "VOL") {
                lines[i + 1].toDoubleOrNull()?.takeIf { it in 0.15..25.0 }?.let { return it }
            }
            if (lines[i + 1].uppercase(Locale.US) in setOf("LITRE", "LITRES", "LITER", "LITERS", "LTR", "LTRS")) {
                lines[i].toDoubleOrNull()?.takeIf { it in 0.15..25.0 }?.let { return it }
            }
        }
        return null
    }

    private fun extractRate(text: String, lines: List<String>): Double? {
        for (pattern in ratePatterns) {
            pattern.findAll(text)
                .mapNotNull { it.groupValues[1].toDoubleOrNull() }
                .firstOrNull { it in 50.0..200.0 }
                ?.let { return it }
        }
        // Handle table header "Rate-Rs" on preceding line
        for (i in 0 until lines.size - 1) {
            val lu = lines[i].uppercase(Locale.US)
            if (lu.contains("RATE-RS") || lu == "RATE" || lu == "RATE/L") {
                lines[i + 1].toDoubleOrNull()?.takeIf { it in 50.0..200.0 }?.let { return it }
            }
        }
        return null
    }

    /**
     * Solves (priceInr, rate, liters) directly when a petrol pump dispenser shows 3 numbers
     * such as 529.68, 115.65, 4.58 without adjacent column headers.
     */
    private fun solvePriceRateLitersTriplet(
        text: String,
        knownPrice: Double?,
        knownRate: Double?,
        knownLiters: Double?
    ): Triple<Double?, Double?, Double?> {
        val decimals = Regex("""\b(\d{1,4}\.\d{1,3})\b""")
            .findAll(text)
            .mapNotNull { it.groupValues[1].toDoubleOrNull() }
            .distinct()
            .toList()

        val priceCands = knownPrice?.let { listOf(it) } ?: decimals.filter { it in 20.0..5000.0 }
        val rateCands = knownRate?.let { listOf(it) } ?: decimals.filter { it in 60.0..180.0 }
        val literCands = knownLiters?.let { listOf(it) } ?: decimals.filter { it in 0.2..25.0 }

        var best: Triple<Double?, Double?, Double?> = Triple(knownPrice, knownRate, knownLiters)
        var bestErr = Double.MAX_VALUE

        for (p in priceCands) {
            for (r in rateCands) {
                if (abs(p - r) < 1.0) continue
                for (q in literCands) {
                    if (abs(q - r) < 1.0 || abs(q - p) < 1.0) continue
                    val err = abs(q * r - p)
                    if (err <= 0.40 && err < bestErr) {
                        bestErr = err
                        best = Triple(p, r, q)
                    }
                }
            }
        }
        return best
    }

    /**
     * Solves column-reordered fuel receipts (e.g. `4.76`, `115.65`, `550.49`) by verifying
     * which pair satisfies `liters * rate ≈ priceInr`.
     */
    private fun solveRateAndLitersFromDecimals(
        text: String,
        priceInr: Double,
        knownRate: Double?,
        knownLiters: Double?
    ): Pair<Double?, Double?> {
        val decimals = Regex("""\b(\d{1,3}\.\d{1,3})\b""")
            .findAll(text)
            .mapNotNull { it.groupValues[1].toDoubleOrNull() }
            .distinct()
            .toList()

        if (knownRate != null && knownLiters == null) {
            val qMatch = decimals.firstOrNull { q ->
                q in 0.15..25.0 && abs(q * knownRate - priceInr) <= 0.65
            }
            if (qMatch != null) return knownRate to qMatch
        }

        if (knownLiters != null && knownRate == null) {
            val rMatch = decimals.firstOrNull { r ->
                r in 50.0..200.0 && abs(knownLiters * r - priceInr) <= 0.65
            }
            if (rMatch != null) return rMatch to knownLiters
        }

        var bestRate: Double? = knownRate
        var bestLiters: Double? = knownLiters
        var bestErr = Double.MAX_VALUE

        for (r in decimals) {
            if (r !in 50.0..200.0 || abs(r - priceInr) < 0.01) continue
            for (q in decimals) {
                if (q !in 0.15..25.0 || abs(q - r) < 0.01) continue
                val err = abs(q * r - priceInr)
                if (err <= 0.65 && err < bestErr) {
                    bestErr = err
                    bestRate = r
                    bestLiters = q
                }
            }
        }
        return bestRate to bestLiters
    }

    private fun extractOdometer(
        text: String,
        lines: List<String>,
        lastKnownOdoKm: Double?,
        priceInr: Double?,
        liters: Double?,
        rate: Double?
    ): Double? {
        for (pattern in explicitOdoPatterns) {
            val candidates = pattern.findAll(text)
                .mapNotNull { it.groupValues[1].toDoubleOrNull() }
                .filter { it in 50.0..250000.0 }
                .toList()
            if (candidates.isNotEmpty()) {
                return pickBestOdometer(candidates, lastKnownOdoKm)
            }
        }

        // Prevent guessing RO ID / Plot No / PIN codes on petrol receipts or UPI screenshots as an odometer reading
        val upper = text.uppercase(Locale.US)
        val isReceiptOrPayment = billOrPaymentMarkers.count { upper.contains(it) } >= 2
        if (isReceiptOrPayment) {
            return null
        }

        val candidates = mutableListOf<Double>()

        val dialSpeedMarks = setOf(0.0, 10.0, 20.0, 30.0, 40.0, 50.0, 60.0, 70.0, 80.0, 90.0, 100.0, 110.0, 120.0)
        // 1. Reconstruct mechanical segmented drum wheels like "4 1 8 4 8", "4 1 8 4 8 6", "41 8 48", "41848 6"
        val isDialCluster = upper.contains("KM/H") || upper.contains("ECONOMY") || upper.contains("HONDA")
        for (line in lines) {
            val tokens = Regex("""\b\d+\b""").findAll(line).map { it.value }.toList()
            val allDialTicks = tokens.size in 1..2 && tokens.all { t ->
                val v = t.toDoubleOrNull()
                v != null && v in dialSpeedMarks
            }
            if (!allDialTicks && tokens.size >= 2) {
                val joined = tokens.joinToString("")
                val onlyShortOrDrumGroups = tokens.size >= 3 || (tokens.size == 2 && tokens[0].length in 3..5 && tokens[1].length == 1)
                if (onlyShortOrDrumGroups && joined.length in 4..6 && tokens.all { it.length <= 5 }) {
                    if (joined.length == 6 && tokens.last().length == 1) {
                        "${joined.substring(0, 5)}.${joined[5]}".toDoubleOrNull()?.let { candidates.add(it) }
                    } else if (tokens.last().length == 1 && joined.length == 5 && tokens[0].length == 4) {
                        "${joined.substring(0, 4)}.${joined[4]}".toDoubleOrNull()?.let { candidates.add(it) }
                    } else {
                        joined.toDoubleOrNull()?.takeIf { it in 150.0..200000.0 }?.let { candidates.add(it) }
                    }
                }
            }
        }

        // 2. Clean timestamps, dates, multi-decimal prices, then inspect 3..6 digit numbers
        val cleaned = text
            .replace(Regex("""\b\d{1,2}:\d{2}(?::\d{2})?\b"""), " ")
            .replace(Regex("""\b\d{1,4}[/-]\d{1,2}[/-]\d{2,4}\b"""), " ")
            .replace(Regex("""\b\d+\.\d{2,}\b"""), " ")

        Regex("""\b([0-9]{3,6}(?:\.[0-9])?)\b""")
            .findAll(cleaned)
            .forEach { match ->
                val rawNum = match.groupValues[1]
                val candidate = rawNum.toDoubleOrNull() ?: return@forEach
                if (candidate == priceInr || candidate == liters || candidate == rate) return@forEach
                if (candidate in 2020.0..2035.0) return@forEach
                if (isDialCluster && candidate in dialSpeedMarks) return@forEach

                // Handle 6-digit concatenated read (e.g., 418486 -> 41848.6) when no decimal separator was seen
                if (!rawNum.contains(".") && rawNum.length == 6 && candidate >= 100000.0) {
                    val tenthScaled = "${rawNum.substring(0, 5)}.${rawNum[5]}".toDoubleOrNull()
                    if (tenthScaled != null && (lastKnownOdoKm == null || lastKnownOdoKm < 90000.0 || isDialCluster)) {
                        candidates.add(tenthScaled)
                    }
                }
                if (candidate in 150.0..200000.0) {
                    candidates.add(candidate)
                }
            }

        return pickBestOdometer(candidates.distinct(), lastKnownOdoKm)
    }

    private fun pickBestOdometer(candidates: List<Double>, lastKnownOdoKm: Double?): Double? {
        if (candidates.isEmpty()) return null
        if (lastKnownOdoKm != null && lastKnownOdoKm > 0.0) {
            val realisticForward = candidates.filter { it >= lastKnownOdoKm && (it - lastKnownOdoKm) <= 5000.0 }
            if (realisticForward.isNotEmpty()) {
                return realisticForward.minByOrNull { it - lastKnownOdoKm }
            }
        }
        // Prefer 4..5 digit vehicle odometers (1,000..99,999.9) over small dial numbers or huge artifacts
        return candidates.maxByOrNull { v ->
            when {
                v in 1000.0..99999.9 -> 100000.0 + v
                v >= 100000.0 -> 50000.0 + (v * 0.01)
                else -> v
            }
        }
    }

    private fun extractTimestampMillis(text: String, lines: List<String>, zoneId: ZoneId): Long? {
        // Normalize ordinal day tokens ("5th Dec 26" -> "5 Dec 26") and multiline AM/PM ("10:20\nam" -> "10:20 am")
        val sanitizedLines = lines.filterNot { line ->
            val u = line.uppercase(Locale.US)
            u.contains("W.E.F") || u.contains("KST") || u.contains("CST") || u.contains("GST")
        }
        val cleaned = sanitizedLines.joinToString("\n")
            .replace(Regex("""\b(\d{1,2})(?:st|nd|rd|th)\b""", RegexOption.IGNORE_CASE), "$1")
            .replace(Regex("""(\d{1,2}:\d{2}(?::\d{2})?)\s*\n\s*([ap]m)\b""", RegexOption.IGNORE_CASE), "$1 $2")

        // 1. Numeric dates like "05/12/2026 10:19:26" or "2026-12-05 10:19"
        val numericDateTime = Regex(
            """\b(\d{1,4}[/-]\d{1,2}[/-]\d{2,4})(?:[\s,]+(\d{1,2}:\d{2}(?::\d{2})?(?:\s*[ap]m)?))?""",
            RegexOption.IGNORE_CASE
        )
        numericDateTime.find(cleaned)?.let { m ->
            val dateStr = m.groupValues[1].trim()
            val timeStr = m.groupValues[2].replace(Regex("""\s+"""), " ").trim()
            val date = parseFlexibleDate(
                dateStr,
                listOf("dd/MM/yyyy", "d/M/yyyy", "dd-MM-yyyy", "d-M-yyyy", "yyyy-MM-dd", "dd/MM/yy", "dd-MM-yy")
            )
            if (date != null && date.year in 2018..2040) {
                val time = parseFlexibleTime(timeStr) ?: LocalTime.NOON
                return LocalDateTime.of(date, time).atZone(zoneId).toInstant().toEpochMilli()
            }
        }

        // 2. Month name dates like "03 Dec 2026, 5:42 pm" or "5 Dec 26, 10:20 am"
        val monthNameDateTime = Regex(
            """\b(\d{1,2}\s+[A-Za-z]{3,9}\s+(?:20\d{2}|\d{2}))(?:[\s,]+(\d{1,2}:\d{2}(?::\d{2})?(?:\s*[ap]m)?))?""",
            RegexOption.IGNORE_CASE
        )
        monthNameDateTime.find(cleaned)?.let { m ->
            val dateStr = m.groupValues[1].replace(Regex("""\s+"""), " ").trim()
            val timeStr = m.groupValues[2].replace(Regex("""\s+"""), " ").trim()
            val date = parseFlexibleDate(
                dateStr,
                listOf("d MMM yyyy", "d MMMM yyyy", "d MMM yy", "d MMMM yy")
            )
            if (date != null && date.year in 2018..2040) {
                val time = parseFlexibleTime(timeStr) ?: LocalTime.NOON
                return LocalDateTime.of(date, time).atZone(zoneId).toInstant().toEpochMilli()
            }
        }

        return null
    }

    private fun parseFlexibleDate(value: String, patterns: List<String>): LocalDate? {
        for (p in patterns) {
            try {
                val fmt = DateTimeFormatterBuilder()
                    .parseCaseInsensitive()
                    .appendPattern(p)
                    .toFormatter(Locale.ENGLISH)
                return LocalDate.parse(value, fmt)
            } catch (_: Exception) {
            }
        }
        return null
    }

    private fun parseFlexibleTime(value: String): LocalTime? {
        if (value.isBlank()) return null
        val patterns = listOf("h:mm:ss a", "hh:mm:ss a", "H:mm:ss", "HH:mm:ss", "h:mm a", "hh:mm a", "H:mm", "HH:mm")
        for (p in patterns) {
            try {
                val fmt = DateTimeFormatterBuilder()
                    .parseCaseInsensitive()
                    .appendPattern(p)
                    .toFormatter(Locale.ENGLISH)
                return LocalTime.parse(value.uppercase(Locale.ENGLISH), fmt)
            } catch (_: Exception) {
            }
        }
        return null
    }

    private fun extractNotes(text: String, lines: List<String>): String? {
        val parts = mutableListOf<String>()

        var station: String? = null
        for ((needle, label) in stationKeywords) {
            if (text.contains(needle, ignoreCase = true)) {
                station = label
                break
            }
        }
        if (station == null) {
            Regex("""Paid\s+to\s+([A-Za-z0-9 &._-]{3,36})""", RegexOption.IGNORE_CASE)
                .find(text)
                ?.let { station = it.groupValues[1].trim() }
        }
        if (station == null) {
            for (i in 0 until lines.size - 1) {
                if (lines[i].equals("Banking Name", ignoreCase = true)) {
                    station = lines[i + 1].trim()
                    break
                }
            }
        }
        if (!station.isNullOrBlank()) parts.add(station)

        invoiceIdPattern.find(text)?.groupValues?.getOrNull(1)?.trim()?.let { inv ->
            parts.add("Inv $inv")
        }

        var txnId = transactionIdPattern.find(text)?.groupValues?.getOrNull(1)?.trim()
        if (txnId == null) {
            for (i in 0 until lines.size - 1) {
                val lu = lines[i].uppercase(Locale.US)
                if (lu == "TRANSACTION ID" || lu == "UPI REF" || lu == "UPI REF NO" || lu == "UTR") {
                    val nextToken = lines[i + 1].trim()
                    if (Regex("""^[A-Z0-9]{8,24}$""", RegexOption.IGNORE_CASE).matches(nextToken)) {
                        txnId = nextToken
                        break
                    }
                }
            }
        }
        txnId?.let { parts.add("UPI $it") }

        return parts.joinToString(" • ").ifBlank { null }
    }
}
