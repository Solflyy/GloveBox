package com.diolog.tracker.scan

import com.diolog.tracker.data.BikeDocument
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/**
 * Standard structured detail keys extracted across RC (Front + Back),
 * Insurance (Photo / PDF), Driving Licence (Front + Back), PUC, and Bills.
 */
object DocumentDetailKeys {
    // RC Book
    const val OWNER_NAME = "Owner Name"
    const val CHASSIS_NO = "Chassis No."
    const val ENGINE_NO = "Engine No."
    const val MAKER_MODEL = "Maker / Model"
    const val FUEL_TYPE = "Fuel Type"
    const val MFG_YEAR = "Mfg. Year"
    const val REG_AUTHORITY = "RTO / Authority"

    // Insurance
    const val INSURER = "Insurer"
    const val POLICY_TYPE = "Policy Type"
    const val IDV = "IDV"
    const val PREMIUM = "Premium"
    const val START_DATE = "Start / Issue Date"

    // Driving Licence
    const val HOLDER_NAME = "Holder Name"
    const val DOB = "Date of Birth"
    const val BLOOD_GROUP = "Blood Group"
    const val VEHICLE_CLASS = "Vehicle Class"

    // PUC
    const val EMISSION_READING = "Emission Reading"

    // Service Bill / Invoice
    const val MERCHANT = "Service Center / Dealer"
    const val AMOUNT = "Bill Amount"
    const val ODOMETER = "Odometer"

    fun orderedKeysForType(docType: String): List<String> = when (docType) {
        BikeDocument.TYPE_RC -> listOf(
            OWNER_NAME,
            CHASSIS_NO,
            ENGINE_NO,
            MAKER_MODEL,
            FUEL_TYPE,
            MFG_YEAR,
            REG_AUTHORITY
        )
        BikeDocument.TYPE_INSURANCE -> listOf(
            INSURER,
            POLICY_TYPE,
            IDV,
            PREMIUM,
            START_DATE
        )
        BikeDocument.TYPE_LICENCE -> listOf(
            HOLDER_NAME,
            DOB,
            BLOOD_GROUP,
            VEHICLE_CLASS,
            START_DATE,
            REG_AUTHORITY
        )
        BikeDocument.TYPE_PUC -> listOf(
            EMISSION_READING,
            FUEL_TYPE,
            START_DATE
        )
        else -> listOf(
            MERCHANT,
            AMOUNT,
            ODOMETER,
            START_DATE
        )
    }
}

data class ExtractedDocumentData(
    val docNumber: String = "",
    val expiryDateMillis: Long? = null,
    val detectedDocType: String? = null,
    val rawText: String = "",
    val fields: Map<String, String> = emptyMap()
)

/**
 * Rich offline parser for Indian vehicle documents (RC front & back, Insurance photo/PDF,
 * PUC certificates, Driving Licence front & back, and Service Bills).
 */
object DocumentOcrParser {

    // Indian vehicle registration number: MH12AB1234, KA-05-MJ-9876, DL 3C AB 1234
    private val REG_NUMBER_REGEX = Regex(
        """\b([A-Z]{2}[\s-]?\d{1,2}[\s-]?[A-Z]{1,3}[\s-]?\d{3,4})\b"""
    )

    // Indian Driving Licence number: MH1220210012345, KA01 20190012345, TN-09-2018-0001234
    private val DL_NUMBER_REGEX = Regex(
        """\b([A-Z]{2}[\s-]?\d{2}[\s-]?(?:19|20)\d{2}[\s-]?\d{6,8})\b"""
    )

    // Generic Policy / PUC / Invoice number after labels
    private val LABELED_ID_REGEX = Regex(
        """(?:POLICY\s*(?:NO\.?|NUMBER)|CERTIFICATE\s*(?:NO\.?|NUMBER)|CERT\.?\s*NO\.?|PUC\s*NO\.?|INVOICE\s*(?:NO\.?|NUMBER)|BILL\s*(?:NO\.?|NUMBER)|RECEIPT\s*(?:NO\.?|NUMBER))\s*[:#\-]?\s*([A-Z0-9][A-Z0-9/\-]{5,26})""",
        RegexOption.IGNORE_CASE
    )

    private val LABELED_REG_REGEX = Regex(
        """(?:REG\.?\s*(?:NO\.?|NUMBER)|REGN\.?\s*NO\.?|VEHICLE\s*NO\.?)\s*[:#\-]?\s*([A-Z]{2}[\s-]?\d{1,2}[\s-]?[A-Z]{1,3}[\s-]?\d{3,4})""",
        RegexOption.IGNORE_CASE
    )

    private val EXPIRY_LINE_KEYWORDS = listOf(
        "VALID UPTO", "VALID TILL", "VALID TO", "VALIDITY",
        "EXPIRY", "EXPIRES", "EXP DATE", "EXP.",
        "POLICY END", "TO DATE", "RISK END", "PERIOD TO",
        "UPTO", "NT VALIDITY", "TR VALIDITY"
    )

    private val START_DATE_KEYWORDS = listOf(
        "ISSUE DATE", "ISSUED ON", "DATE OF ISSUE", "DOI",
        "REG DATE", "REGN DATE", "DATE OF REG",
        "START DATE", "COMMENCEMENT", "RISK START", "FROM DATE",
        "TEST DATE", "TESTING DATE", "DATE OF TEST", "INVOICE DATE", "BILL DATE"
    )

    private val NUMERIC_DATE_REGEX = Regex(
        """\b(\d{1,2})[/\-.](\d{1,2})[/\-.](\d{2,4})\b"""
    )

    private val ALPHA_MONTH_DATE_REGEX = Regex(
        """\b(\d{1,2})[\s\-/](JAN|FEB|MAR|APR|MAY|JUN|JUL|AUG|SEP|SEPT|OCT|NOV|DEC)[A-Z]*[\s\-/,]*(\d{2,4})\b""",
        RegexOption.IGNORE_CASE
    )

    private val CHASSIS_REGEX = Regex(
        """(?:CHASSIS\s*(?:NO\.?|NUMBER)|CH\.?\s*NO\.?|VIN)\s*[:#\-]?\s*([A-HJ-NPR-Z0-9]{10,20})""",
        RegexOption.IGNORE_CASE
    )

    private val ENGINE_REGEX = Regex(
        """(?:ENGINE\s*(?:/MOTOR)?\s*(?:NO\.?|NUMBER)|ENG\.?\s*NO\.?)\s*[:#\-]?\s*([A-Z0-9\-]{6,20})""",
        RegexOption.IGNORE_CASE
    )

    private val OWNER_REGEX = Regex(
        """(?:OWNER(?:'S)?\s*NAME|REGD\.?\s*OWNER|NAME\s*OF\s*OWNER)\s*[:#\-]?\s*([A-Z][A-Z .\']{2,44})""",
        RegexOption.IGNORE_CASE
    )

    private val GENERIC_NAME_REGEX = Regex(
        """^(?:NAME|HOLDER\s*NAME)\s*[:#\-]?\s*([A-Z][A-Z .\']{2,44})$""",
        RegexOption.IGNORE_CASE
    )

    private val MAKER_MODEL_REGEX = Regex(
        """(?:MAKER(?:'S)?\s*(?:NAME|DESC)?|MODEL(?:\s*NAME)?|MAKE\s*&\s*MODEL|VEHICLE\s*MAKE)\s*[:#\-]?\s*([A-Z0-9][A-Z0-9 .,\-/]{2,48})""",
        RegexOption.IGNORE_CASE
    )

    private val FUEL_REGEX = Regex(
        """(?:FUEL\s*(?:TYPE|USED)?\s*[:#\-]?\s*)?(PETROL|DIESEL|ELECTRIC|CNG|LPG|EV|HYBRID|BIFUEL)\b""",
        RegexOption.IGNORE_CASE
    )

    private val MFG_YEAR_REGEX = Regex(
        """(?:MFR\.?\s*(?:DATE|YEAR)?|MFG\.?\s*(?:DATE|YEAR)?|YEAR\s*OF\s*MFG|MONTH/YEAR\s*OF\s*MFG)\s*[:#\-]?\s*(?:\d{1,2}[/\-])?((?:19|20)\d{2})\b""",
        RegexOption.IGNORE_CASE
    )

    private val AUTHORITY_REGEX = Regex(
        """(?:REGISTERING\s*AUTHORITY|ISSUING\s*AUTHORITY|LICENSING\s*AUTHORITY|RTO\s*(?:NAME|OFFICE)?)\s*[:#\-]?\s*([A-Z0-9][A-Z0-9 .,\-/]{2,44})""",
        RegexOption.IGNORE_CASE
    )

    private val DOB_REGEX = Regex(
        """(?:D\.?\s*O\.?\s*B\.?|DATE\s*OF\s*BIRTH|BIRTH\s*DATE)\s*[:#\-]?\s*(\d{1,2}[/\-.]\d{1,2}[/\-.]\d{2,4}|\d{1,2}[\s\-/][A-Z]{3,9}[\s\-/]\d{2,4})""",
        RegexOption.IGNORE_CASE
    )

    private val BLOOD_GROUP_REGEX = Regex(
        """(?:BLOOD\s*GROUP|B\.?\s*G\.?)\s*[:#\-]?\s*((?:AB|A|B|O)\s*[+\-](?:\s*VE)?)(?=\s|$|[,;|])""",
        RegexOption.IGNORE_CASE
    )

    private val COV_CODES_REGEX = Regex(
        """\b(MCWG|MCWOG|MC\s*EX\s*50CC|M/CYC\.?WG|LMV-?NT|LMV|HMV|HPMV|TRANS|2WN|3WN)\b""",
        RegexOption.IGNORE_CASE
    )

    private val IDV_REGEX = Regex(
        """(?:TOTAL\s*IDV|INSURED\s*DECLARED\s*VALUE|VEHICLE\s*IDV|IDV)\s*[:#\-]?\s*(?:RS\.?|INR|₹)?\s*([\d,]+(?:\.\d{1,2})?)""",
        RegexOption.IGNORE_CASE
    )

    private val PREMIUM_REGEX = Regex(
        """(?:TOTAL\s*(?:POLICY\s*)?PREMIUM|NET\s*PREMIUM|GROSS\s*PREMIUM|PREMIUM\s*PAYABLE|FINAL\s*PREMIUM)\s*[:#\-]?\s*(?:RS\.?|INR|₹)?\s*([\d,]+(?:\.\d{1,2})?)""",
        RegexOption.IGNORE_CASE
    )

    private val BILL_AMOUNT_REGEX = Regex(
        """(?:GRAND\s*TOTAL|NET\s*AMOUNT|TOTAL\s*AMOUNT|BILL\s*AMOUNT|AMOUNT\s*PAYABLE)\s*[:#\-]?\s*(?:RS\.?|INR|₹)?\s*([\d,]+(?:\.\d{1,2})?)""",
        RegexOption.IGNORE_CASE
    )

    private val PUC_CO_REGEX = Regex(
        """\bCO\s*(?:\(%?\)|%|:)?\s*[:=\-]?\s*(\d+(?:\.\d{1,3})?)\s*%?""",
        RegexOption.IGNORE_CASE
    )

    private val PUC_HC_REGEX = Regex(
        """\bHC\s*(?:\(PPM\)|PPM|:)?\s*[:=\-]?\s*(\d+(?:\.\d{1,2})?)""",
        RegexOption.IGNORE_CASE
    )

    private val ODO_REGEX = Regex(
        """(?:ODOMETER|ODO|KMS?|MILEAGE)\s*[:#\-]?\s*(\d{3,6}(?:\.\d{1,2})?)""",
        RegexOption.IGNORE_CASE
    )

    private val KNOWN_INSURERS = listOf(
        "ACKO GENERAL INSURANCE" to "Acko General Insurance",
        "ACKO" to "Acko General Insurance",
        "GO DIGIT" to "Go Digit Insurance",
        "DIGIT INSURANCE" to "Go Digit Insurance",
        "ICICI LOMBARD" to "ICICI Lombard",
        "HDFC ERGO" to "HDFC ERGO",
        "BAJAJ ALLIANZ" to "Bajaj Allianz",
        "TATA AIG" to "Tata AIG",
        "NEW INDIA ASSURANCE" to "New India Assurance",
        "UNITED INDIA INSURANCE" to "United India Insurance",
        "ORIENTAL INSURANCE" to "Oriental Insurance",
        "NATIONAL INSURANCE" to "National Insurance",
        "SBI GENERAL" to "SBI General",
        "RELIANCE GENERAL" to "Reliance General",
        "KOTAK MAHINDRA" to "Kotak General",
        "CHOLAMANDALAM" to "Chola MS",
        "CHOLA MS" to "Chola MS",
        "FUTURE GENERALI" to "Future Generali",
        "LIBERTY GENERAL" to "Liberty General",
        "IFFCO TOKIO" to "IFFCO-Tokio",
        "ROYAL SUNDARAM" to "Royal Sundaram",
        "MAGMA HDI" to "Magma HDI",
        "ZUNO GENERAL" to "Zuno General"
    )

    private val KNOWN_TWO_WHEELER_BRANDS = listOf(
        "HONDA DIO", "HONDA ACTIVA", "HONDA SHINE", "HONDA UNICORN", "HONDA SP",
        "TVS JUPITER", "TVS NTORQ", "TVS APACHE", "TVS RAIDER", "TVS IQUBE",
        "SUZUKI ACCESS", "SUZUKI BURGMAN", "SUZUKI AVENIS", "SUZUKI GIXXER",
        "BAJAJ PULSAR", "BAJAJ CHETAK", "BAJAJ PLATINA",
        "HERO SPLENDOR", "HERO PLEASURE", "HERO XPULSE", "HERO DESTINI",
        "YAMAHA FZ", "YAMAHA R15", "YAMAHA RAY", "YAMAHA FASCINO",
        "ROYAL ENFIELD", "ATHER 450", "OLA S1", "VESPA"
    )

    fun parseDocumentText(rawText: String, zoneId: ZoneId): ExtractedDocumentData =
        parseDocumentText(rawText = rawText, hintedDocType = null, zoneId = zoneId)

    fun parseDocumentText(
        rawText: String,
        hintedDocType: String? = null,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): ExtractedDocumentData {
        if (rawText.isBlank()) return ExtractedDocumentData(detectedDocType = hintedDocType)

        val normalized = rawText.replace('\r', '\n')
        val lines = normalized.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val upper = normalized.uppercase(Locale.US)

        val detectedType = detectDocType(upper) ?: hintedDocType
        val effectiveType = hintedDocType ?: detectedType

        val dlMatch = DL_NUMBER_REGEX.find(upper)?.groupValues?.getOrNull(1)
            ?.replace(Regex("""[\s-]+"""), "")
        val regMatch = (LABELED_REG_REGEX.find(upper) ?: REG_NUMBER_REGEX.find(upper))
            ?.groupValues?.getOrNull(1)
            ?.replace(Regex("""[\s-]+"""), "")
        val labeledId = LABELED_ID_REGEX.find(upper)?.groupValues?.getOrNull(1)?.trim()

        val docNumber = when (effectiveType) {
            BikeDocument.TYPE_LICENCE -> dlMatch ?: labeledId ?: ""
            BikeDocument.TYPE_INSURANCE, BikeDocument.TYPE_PUC, BikeDocument.TYPE_BILL ->
                labeledId ?: regMatch ?: dlMatch ?: ""
            BikeDocument.TYPE_RC -> regMatch ?: labeledId ?: ""
            else -> dlMatch ?: labeledId ?: regMatch ?: ""
        }

        // Expiry date detection: prioritize labeled expiry lines
        var expiryMillis: Long? = null
        val expiryLine = lines.firstOrNull { line ->
            val lu = line.uppercase(Locale.US)
            EXPIRY_LINE_KEYWORDS.any { kw -> lu.contains(kw) }
        }
        if (expiryLine != null) {
            expiryMillis = parseDate(expiryLine, zoneId)
        }

        // Handle "Period of Insurance: DD/MM/YYYY to DD/MM/YYYY" (take LAST date on that line)
        if (expiryMillis == null) {
            val periodLine = lines.firstOrNull { line ->
                val lu = line.uppercase(Locale.US)
                lu.contains("PERIOD OF INSURANCE") || (lu.contains("FROM") && lu.contains("TO"))
            }
            if (periodLine != null) {
                expiryMillis = extractAllDates(periodLine, zoneId).lastOrNull()
            }
        }

        // Next line after expiry keyword
        if (expiryMillis == null) {
            for (i in 0 until lines.size - 1) {
                val lu = lines[i].uppercase(Locale.US)
                if (EXPIRY_LINE_KEYWORDS.any { kw -> lu.contains(kw) }) {
                    val parsed = parseDate(lines[i + 1], zoneId)
                    if (parsed != null) {
                        expiryMillis = parsed
                        break
                    }
                }
            }
        }

        // Fallback: latest plausible future date (for Insurance / PUC)
        if (expiryMillis == null && (effectiveType == BikeDocument.TYPE_INSURANCE || effectiveType == BikeDocument.TYPE_PUC)) {
            val allDates = extractAllDates(normalized, zoneId)
            if (allDates.isNotEmpty()) {
                expiryMillis = allDates.maxOrNull()
            }
        }

        val fields = extractStructuredFields(normalized, lines, upper, effectiveType)

        return ExtractedDocumentData(
            docNumber = docNumber,
            expiryDateMillis = expiryMillis,
            detectedDocType = detectedType,
            rawText = rawText,
            fields = fields
        )
    }

    private fun extractStructuredFields(
        normalized: String,
        lines: List<String>,
        upper: String,
        effectiveType: String?
    ): Map<String, String> {
        val out = linkedMapOf<String, String>()

        // Owner / Holder Name
        val owner = OWNER_REGEX.find(normalized)?.groupValues?.getOrNull(1)?.cleanFieldValue()
            ?: lines.firstNotNullOfOrNull { line ->
                val lu = line.uppercase(Locale.US)
                if (lu.contains("FATHER") || lu.contains("MAKER") || lu.contains("DEALER") || lu.contains("COMPANY")) {
                    null
                } else {
                    GENERIC_NAME_REGEX.find(line)?.groupValues?.getOrNull(1)?.cleanFieldValue()
                }
            }
        if (!owner.isNullOrBlank()) {
            val key = if (effectiveType == BikeDocument.TYPE_LICENCE) {
                DocumentDetailKeys.HOLDER_NAME
            } else {
                DocumentDetailKeys.OWNER_NAME
            }
            out[key] = toTitleCase(owner)
        }

        // Start / Issue Date
        val startLine = lines.firstOrNull { line ->
            val lu = line.uppercase(Locale.US)
            START_DATE_KEYWORDS.any { kw -> lu.contains(kw) }
        }
        if (startLine != null) {
            val rawDateMatch = (NUMERIC_DATE_REGEX.find(startLine)?.value
                ?: ALPHA_MONTH_DATE_REGEX.find(startLine)?.value)?.trim()
            if (!rawDateMatch.isNullOrBlank()) {
                out[DocumentDetailKeys.START_DATE] = rawDateMatch
            }
        } else {
            val periodLine = lines.firstOrNull { line ->
                val lu = line.uppercase(Locale.US)
                lu.contains("PERIOD OF INSURANCE") || (lu.contains("FROM") && lu.contains("TO"))
            }
            if (periodLine != null) {
                val firstDate = (NUMERIC_DATE_REGEX.find(periodLine)?.value
                    ?: ALPHA_MONTH_DATE_REGEX.find(periodLine)?.value)?.trim()
                if (!firstDate.isNullOrBlank()) {
                    out[DocumentDetailKeys.START_DATE] = firstDate
                }
            }
        }

        // RC fields
        CHASSIS_REGEX.find(upper)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.length >= 10 }?.let {
            out[DocumentDetailKeys.CHASSIS_NO] = it
        }
        ENGINE_REGEX.find(upper)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.length >= 6 }?.let {
            out[DocumentDetailKeys.ENGINE_NO] = it
        }
        val makerModel = MAKER_MODEL_REGEX.find(normalized)?.groupValues?.getOrNull(1)?.cleanFieldValue()
            ?: KNOWN_TWO_WHEELER_BRANDS.firstOrNull { brand -> upper.contains(brand) }
        if (!makerModel.isNullOrBlank()) {
            out[DocumentDetailKeys.MAKER_MODEL] = toTitleCase(makerModel)
        }
        FUEL_REGEX.find(upper)?.groupValues?.getOrNull(1)?.trim()?.let { fuel ->
            out[DocumentDetailKeys.FUEL_TYPE] = when (fuel.uppercase(Locale.US)) {
                "EV", "ELECTRIC" -> "Electric"
                else -> toTitleCase(fuel)
            }
        }
        MFG_YEAR_REGEX.find(upper)?.groupValues?.getOrNull(1)?.trim()?.let { year ->
            out[DocumentDetailKeys.MFG_YEAR] = year
        }
        AUTHORITY_REGEX.find(normalized)?.groupValues?.getOrNull(1)?.cleanFieldValue()?.let { rto ->
            out[DocumentDetailKeys.REG_AUTHORITY] = rto
        }

        // Insurance fields
        KNOWN_INSURERS.firstOrNull { (needle, _) -> upper.contains(needle) }?.let { (_, pretty) ->
            out[DocumentDetailKeys.INSURER] = pretty
        }
        val policyType = when {
            upper.contains("ZERO DEP") || upper.contains("NIL DEP") || upper.contains("BUMPER TO BUMPER") -> "Zero Dep Comprehensive"
            upper.contains("COMPREHENSIVE") || upper.contains("PACKAGE POLICY") -> "Comprehensive"
            upper.contains("OWN DAMAGE") || upper.contains("STANDALONE OD") -> "Standalone Own Damage"
            upper.contains("THIRD PARTY") || upper.contains("LIABILITY ONLY") -> "Third Party"
            else -> null
        }
        if (policyType != null) {
            out[DocumentDetailKeys.POLICY_TYPE] = policyType
        }
        IDV_REGEX.find(normalized)?.groupValues?.getOrNull(1)?.trim()?.let { rawIdv ->
            out[DocumentDetailKeys.IDV] = "₹$rawIdv"
        }
        PREMIUM_REGEX.find(normalized)?.groupValues?.getOrNull(1)?.trim()?.let { rawPrem ->
            out[DocumentDetailKeys.PREMIUM] = "₹$rawPrem"
        }

        // DL fields
        DOB_REGEX.find(normalized)?.groupValues?.getOrNull(1)?.trim()?.let { dob ->
            out[DocumentDetailKeys.DOB] = dob
        }
        BLOOD_GROUP_REGEX.find(upper)?.groupValues?.getOrNull(1)?.replace(" ", "")?.let { bg ->
            out[DocumentDetailKeys.BLOOD_GROUP] = bg
        }
        val covMatches = COV_CODES_REGEX.findAll(upper)
            .map { it.groupValues[1].uppercase(Locale.US).replace(Regex("""\s+"""), "") }
            .distinct()
            .toList()
        if (covMatches.isNotEmpty()) {
            out[DocumentDetailKeys.VEHICLE_CLASS] = covMatches.joinToString(", ")
        }

        // PUC emission readings
        val co = PUC_CO_REGEX.find(normalized)?.groupValues?.getOrNull(1)
        val hc = PUC_HC_REGEX.find(normalized)?.groupValues?.getOrNull(1)
        if (co != null || hc != null) {
            val parts = buildList {
                if (co != null) add("CO $co%")
                if (hc != null) add("HC $hc ppm")
            }
            out[DocumentDetailKeys.EMISSION_READING] = parts.joinToString(" • ")
        }

        // Bills / Invoices
        if (effectiveType == BikeDocument.TYPE_BILL || effectiveType == BikeDocument.TYPE_OTHER) {
            BILL_AMOUNT_REGEX.find(normalized)?.groupValues?.getOrNull(1)?.let { amt ->
                out[DocumentDetailKeys.AMOUNT] = "₹$amt"
            }
            ODO_REGEX.find(normalized)?.groupValues?.getOrNull(1)?.let { odo ->
                out[DocumentDetailKeys.ODOMETER] = "$odo km"
            }
            val merchantLine = lines.firstOrNull { line ->
                val lu = line.uppercase(Locale.US)
                line.length in 5..46 && (
                    lu.contains("MOTORS") || lu.contains("HONDA") || lu.contains("SERVICE") ||
                        lu.contains("GARAGE") || lu.contains("AUTO") || lu.contains("TYRES")
                    )
            }
            if (merchantLine != null) {
                out[DocumentDetailKeys.MERCHANT] = toTitleCase(merchantLine.cleanFieldValue())
            }
        }

        return out
    }

    fun detectDocType(upperText: String): String? = when {
        upperText.contains("POLLUTION") || upperText.contains("PUC") || upperText.contains("EMISSION") ->
            BikeDocument.TYPE_PUC
        upperText.contains("INSURANCE") || upperText.contains("POLICY") || upperText.contains("PREMIUM") || upperText.contains("IDV") ->
            BikeDocument.TYPE_INSURANCE
        upperText.contains("DRIVING LICENCE") || upperText.contains("DRIVING LICENSE") ||
            upperText.contains("MCWG") || upperText.contains("MCWOG") || DL_NUMBER_REGEX.containsMatchIn(upperText) ->
            BikeDocument.TYPE_LICENCE
        upperText.contains("REGISTRATION CERTIFICATE") || upperText.contains("CERTIFICATE OF REGISTRATION") ||
            upperText.contains("FORM 23") || upperText.contains("CHASSIS") ||
            upperText.contains("REGISTERING AUTHORITY") || upperText.contains("ENGINE NO") ->
            BikeDocument.TYPE_RC
        upperText.contains("INVOICE") || upperText.contains("TAX INVOICE") ||
            upperText.contains("WARRANTY") || upperText.contains("JOB CARD") ->
            BikeDocument.TYPE_BILL
        else -> null
    }

    /**
     * Merges a newly scanned side or PDF into existing extracted data without losing front-side fields.
     */
    fun mergeExtractedData(
        existing: ExtractedDocumentData,
        incoming: ExtractedDocumentData,
        preferredDocType: String? = null
    ): ExtractedDocumentData {
        val mergedFields = LinkedHashMap<String, String>(existing.fields.size + incoming.fields.size)
        mergedFields.putAll(existing.fields)
        incoming.fields.forEach { (k, v) ->
            if (v.isNotBlank()) mergedFields[k] = v
        }
        val mergedNumber = when {
            incoming.docNumber.isNotBlank() && existing.docNumber.isBlank() -> incoming.docNumber
            incoming.docNumber.length > existing.docNumber.length && preferredDocType == BikeDocument.TYPE_RC -> incoming.docNumber
            existing.docNumber.isNotBlank() -> existing.docNumber
            else -> incoming.docNumber
        }
        val mergedExpiry = incoming.expiryDateMillis ?: existing.expiryDateMillis
        val mergedType = preferredDocType ?: existing.detectedDocType ?: incoming.detectedDocType
        val mergedRaw = listOf(existing.rawText, incoming.rawText)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString("\n--- PAGE BREAK ---\n")

        return ExtractedDocumentData(
            docNumber = mergedNumber,
            expiryDateMillis = mergedExpiry,
            detectedDocType = mergedType,
            rawText = mergedRaw,
            fields = mergedFields
        )
    }

    /**
     * Pure-Kotlin JSON map serializer (safe in JVM unit tests with no Android dependencies).
     */
    fun encodeFieldsJson(fields: Map<String, String>): String {
        val clean = fields.entries.filter { it.key.isNotBlank() && it.value.isNotBlank() }
        if (clean.isEmpty()) return ""
        return clean.joinToString(prefix = "{", postfix = "}", separator = ",") { (k, v) ->
            "\"${escapeJson(k)}\":\"${escapeJson(v)}\""
        }
    }

    /**
     * Pure-Kotlin JSON map deserializer (safe in JVM unit tests with no Android dependencies).
     */
    fun decodeFieldsJson(json: String): Map<String, String> {
        val trimmed = json.trim()
        if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) return emptyMap()
        val result = linkedMapOf<String, String>()
        var i = 1
        val n = trimmed.length - 1
        fun skipWs() {
            while (i < n && (trimmed[i].isWhitespace() || trimmed[i] == ',')) i++
        }
        fun readQuotedString(): String? {
            if (i >= n || trimmed[i] != '"') return null
            i++
            val sb = StringBuilder()
            while (i < n) {
                val c = trimmed[i++]
                if (c == '"') return sb.toString()
                if (c == '\\' && i < n) {
                    val esc = trimmed[i++]
                    when (esc) {
                        '"', '\\', '/' -> sb.append(esc)
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        else -> sb.append(esc)
                    }
                } else {
                    sb.append(c)
                }
            }
            return null
        }
        while (i < n) {
            skipWs()
            if (i >= n) break
            val key = readQuotedString() ?: break
            while (i < n && trimmed[i].isWhitespace()) i++
            if (i >= n || trimmed[i] != ':') break
            i++
            while (i < n && trimmed[i].isWhitespace()) i++
            val value = readQuotedString() ?: break
            if (key.isNotBlank() && value.isNotBlank()) {
                result[key] = value
            }
        }
        return result
    }

    private fun escapeJson(s: String): String = buildString(s.length) {
        for (ch in s) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(ch)
            }
        }
    }

    fun buildSummaryLine(doc: BikeDocument): String {
        val details = decodeFieldsJson(doc.extractedDetailsJson)
        val priorityKeys = DocumentDetailKeys.orderedKeysForType(doc.docType)
        val snippets = priorityKeys.mapNotNull { key ->
            details[key]?.takeIf { it.isNotBlank() }?.let { valText ->
                when (key) {
                    DocumentDetailKeys.CHASSIS_NO -> "Chassis …${valText.takeLast(5)}"
                    DocumentDetailKeys.ENGINE_NO -> "Eng …${valText.takeLast(5)}"
                    DocumentDetailKeys.IDV -> "IDV $valText"
                    DocumentDetailKeys.PREMIUM -> "Prem $valText"
                    DocumentDetailKeys.BLOOD_GROUP -> "BG $valText"
                    else -> valText
                }
            }
        }.take(2)
        return snippets.joinToString(" • ")
    }

    fun parseDate(raw: String, zoneId: ZoneId = ZoneId.systemDefault()): Long? {
        NUMERIC_DATE_REGEX.find(raw)?.let { m ->
            val p1 = m.groupValues[1].toIntOrNull() ?: return@let
            val p2 = m.groupValues[2].toIntOrNull() ?: return@let
            var y = m.groupValues[3].toIntOrNull() ?: return@let
            if (y < 100) y += 2000
            val (day, month) = when {
                p2 in 1..12 && p1 in 1..31 -> p1 to p2
                p1 in 1..12 && p2 in 1..31 -> p2 to p1
                else -> return@let
            }
            return runCatching {
                LocalDate.of(y, month, day)
                    .atStartOfDay(zoneId)
                    .toInstant()
                    .toEpochMilli()
            }.getOrNull()
        }

        ALPHA_MONTH_DATE_REGEX.find(raw)?.let { m ->
            val day = m.groupValues[1].toIntOrNull() ?: return@let
            val month = monthIndex(m.groupValues[2]) ?: return@let
            var y = m.groupValues[3].toIntOrNull() ?: return@let
            if (y < 100) y += 2000
            return runCatching {
                LocalDate.of(y, month, day)
                    .atStartOfDay(zoneId)
                    .toInstant()
                    .toEpochMilli()
            }.getOrNull()
        }

        return null
    }

    private fun extractAllDates(text: String, zoneId: ZoneId = ZoneId.systemDefault()): List<Long> {
        val list = mutableListOf<Long>()
        NUMERIC_DATE_REGEX.findAll(text).forEach { m ->
            parseDate(m.value, zoneId)?.let { list.add(it) }
        }
        ALPHA_MONTH_DATE_REGEX.findAll(text).forEach { m ->
            parseDate(m.value, zoneId)?.let { list.add(it) }
        }
        return list
    }

    private fun String.cleanFieldValue(): String =
        replace(Regex("""\s+"""), " ")
            .trim(' ', ':', '-', '.', ',', '|')

    private fun toTitleCase(input: String): String =
        input.lowercase(Locale.US)
            .split(Regex("""\s+"""))
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                if (word.length <= 2 && word.all { it.isLetter() } && word.uppercase(Locale.US) in setOf("EV", "DL", "UP", "MH", "KA", "TN")) {
                    word.uppercase(Locale.US)
                } else {
                    word.replaceFirstChar { it.titlecase(Locale.US) }
                }
            }

    private fun monthIndex(raw: String): Int? = when (raw.uppercase(Locale.US).take(3)) {
        "JAN" -> 1; "FEB" -> 2; "MAR" -> 3; "APR" -> 4
        "MAY" -> 5; "JUN" -> 6; "JUL" -> 7; "AUG" -> 8
        "SEP" -> 9; "OCT" -> 10; "NOV" -> 11; "DEC" -> 12
        else -> null
    }
}
