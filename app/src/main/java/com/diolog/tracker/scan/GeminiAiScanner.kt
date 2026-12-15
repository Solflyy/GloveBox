package com.diolog.tracker.scan

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Base64
import com.diolog.tracker.data.FuelEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

object GeminiAiScanner {

    private const val INTERACTIONS_ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/interactions"
    private const val API_REVISION = "2026-05-20"

    sealed class AiScanResult {
        data class Success(val data: ExtractedFuelData) : AiScanResult()
        data class Error(val message: String) : AiScanResult()
    }

    suspend fun scanImage(
        context: Context,
        imageUri: Uri,
        apiKey: String,
        model: String,
        lastKnownOdoKm: Double?
    ): AiScanResult = scanImages(context, listOf(imageUri), apiKey, model, lastKnownOdoKm)

    suspend fun scanImages(
        context: Context,
        imageUris: List<Uri>,
        apiKey: String,
        model: String,
        lastKnownOdoKm: Double?
    ): AiScanResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            return@withContext AiScanResult.Error("Add your Gemini API key in Settings to use Smart AI Scan.")
        }
        if (imageUris.isEmpty()) {
            return@withContext AiScanResult.Error("Pick or take a photo first.")
        }

        val exifTime = imageUris.firstNotNullOfOrNull { ImageMetadataExtractor.extractTimestampMillis(context, it) }
        val base64List = imageUris.mapNotNull { uri ->
            val bitmap = ImageMetadataExtractor.decodeScaledBitmap(context, uri, maxDimensionPx = 1024) ?: return@mapNotNull null
            try {
                val out = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
                Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            } finally {
                bitmap.recycle()
            }
        }
        if (base64List.isEmpty()) {
            return@withContext AiScanResult.Error("Could not read the selected image(s).")
        }

        val odoHint = lastKnownOdoKm?.let { "Previous known odometer reading is around $it km." } ?: ""
        val prompt = """
            Extract and combine fuel refill details from ${if (base64List.size > 1) "these ${base64List.size} images (may include petrol pump bill, Honda Dio odometer drum cluster with a white tenths-of-km digit on the right, and UPI/BHIM payment screenshot)" else "this image (could be a scooter odometer, petrol pump display, printed fuel bill, or UPI payment screenshot)"}.
            $odoHint
            Ignore bank/loan promotional banners (like personal loan offers) and speedometer dial markings (0-110 km/h).
            Return null for any field not clearly visible. Do not guess numbers that aren't shown.
            For date_time_iso use ISO-8601 local date-time (YYYY-MM-DDTHH:MM:SS) if visible in the bill or payment receipt.
        """.trimIndent()

        val payload = buildRequestPayload(model.ifBlank { "gemini-3.8-flash" }, prompt, base64List)

        val conn = (URL(INTERACTIONS_ENDPOINT).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 30000
            doOutput = true
            setRequestProperty("x-goog-api-key", cleanKey)
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Api-Revision", API_REVISION)
        }

        try {
            conn.outputStream.use { os ->
                os.write(payload.toString().toByteArray(Charsets.UTF_8))
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (code !in 200..299) {
                val errMsg = try {
                    JSONObject(body).optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
                        ?: "AI request failed (HTTP $code)"
                } catch (_: Exception) {
                    "AI request failed (HTTP $code)"
                }
                return@withContext AiScanResult.Error(errMsg)
            }

            val jsonText = extractTextFromInteractionResponse(body)
                ?: return@withContext AiScanResult.Error("AI returned an empty response.")

            val extracted = parseStructuredResponse(jsonText, exifTime)
            AiScanResult.Success(extracted)
        } catch (e: Exception) {
            AiScanResult.Error("Network error: ${e.localizedMessage ?: "check internet connection"}")
        } finally {
            conn.disconnect()
        }
    }

    private fun buildRequestPayload(model: String, prompt: String, base64Images: List<String>): JSONObject {
        val inputArray = JSONArray().apply {
            put(JSONObject().apply {
                put("type", "text")
                put("text", prompt)
            })
            base64Images.forEach { base64Jpeg ->
                put(JSONObject().apply {
                    put("type", "image")
                    put("data", base64Jpeg)
                    put("mime_type", "image/jpeg")
                })
            }
        }

        val schema = JSONObject().apply {
            put("type", "object")
            put("properties", JSONObject().apply {
                put("odometer_km", JSONObject().apply {
                    put("type", JSONArray(listOf("number", "null")))
                    put("description", "Total odometer reading in kilometers")
                })
                put("liters", JSONObject().apply {
                    put("type", JSONArray(listOf("number", "null")))
                    put("description", "Fuel quantity in liters")
                })
                put("price_inr", JSONObject().apply {
                    put("type", JSONArray(listOf("number", "null")))
                    put("description", "Total amount paid in INR")
                })
                put("price_per_liter", JSONObject().apply {
                    put("type", JSONArray(listOf("number", "null")))
                    put("description", "Fuel rate per liter in INR")
                })
                put("date_time_iso", JSONObject().apply {
                    put("type", JSONArray(listOf("string", "null")))
                    put("description", "Visible date and time in YYYY-MM-DDTHH:MM:SS format")
                })
                put("station_or_notes", JSONObject().apply {
                    put("type", JSONArray(listOf("string", "null")))
                    put("description", "Petrol bunk name or short note")
                })
            })
        }

        val responseFormat = JSONObject().apply {
            put("type", "text")
            put("mime_type", "application/json")
            put("schema", schema)
        }

        return JSONObject().apply {
            put("model", model)
            put("input", inputArray)
            put("response_format", responseFormat)
        }
    }

    private fun extractTextFromInteractionResponse(responseJson: String): String? {
        val root = JSONObject(responseJson)
        val steps = root.optJSONArray("steps") ?: return null
        for (i in steps.length() - 1 downTo 0) {
            val step = steps.optJSONObject(i) ?: continue
            if (step.optString("type") == "model_output") {
                val content = step.optJSONArray("content") ?: continue
                for (j in 0 until content.length()) {
                    val part = content.optJSONObject(j) ?: continue
                    if (part.optString("type") == "text") {
                        val txt = part.optString("text")
                        if (txt.isNotBlank()) return txt
                    }
                }
            }
        }
        return null
    }

    private fun parseStructuredResponse(jsonText: String, fallbackTimestamp: Long?): ExtractedFuelData {
        val obj = JSONObject(jsonText)
        val odo = if (obj.isNull("odometer_km")) null else obj.optDouble("odometer_km").takeIf { it.isFinite() && it > 0.0 }
        val liters = if (obj.isNull("liters")) null else obj.optDouble("liters").takeIf { it.isFinite() && it > 0.0 }
        val price = if (obj.isNull("price_inr")) null else obj.optDouble("price_inr").takeIf { it.isFinite() && it > 0.0 }
        val rate = if (obj.isNull("price_per_liter")) null else obj.optDouble("price_per_liter").takeIf { it.isFinite() && it > 0.0 }
        val notes = if (obj.isNull("station_or_notes")) null else obj.optString("station_or_notes").takeIf { it.isNotBlank() }

        val dateIso = if (obj.isNull("date_time_iso")) null else obj.optString("date_time_iso").takeIf { it.isNotBlank() }
        val parsedTs = dateIso?.let { parseIsoTimestamp(it) } ?: fallbackTimestamp

        return ExtractedFuelData(
            odometerKm = odo,
            liters = liters,
            priceInr = price,
            pricePerLiter = rate,
            timestampMillis = parsedTs,
            notes = notes,
            rawText = jsonText,
            source = FuelEntry.SOURCE_GEMINI_AI
        )
    }

    private fun parseIsoTimestamp(iso: String): Long? {
        return try {
            Instant.parse(iso).toEpochMilli()
        } catch (_: Exception) {
            try {
                LocalDateTime.parse(iso).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            } catch (_: Exception) {
                null
            }
        }
    }
}
