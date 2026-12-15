package com.diolog.tracker.scan

import android.content.Context
import android.net.Uri
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object OfflineOcrScanner {

    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    suspend fun scanImage(
        context: Context,
        imageUri: Uri,
        lastKnownOdoKm: Double?
    ): ExtractedFuelData = withContext(Dispatchers.IO) {
        val exifTime = ImageMetadataExtractor.extractTimestampMillis(context, imageUri)
        val inputImage = InputImage.fromFilePath(context, imageUri)
        val result = recognizer.process(inputImage).awaitResult()
        val rawText = result.text
        ReceiptAndOdometerParser.parseOcrText(
            rawText = rawText,
            fallbackTimestampMillis = exifTime,
            lastKnownOdoKm = lastKnownOdoKm
        )
    }

    suspend fun scanDocument(
        context: Context,
        imageUri: Uri,
        hintedDocType: String? = null
    ): ExtractedDocumentData = withContext(Dispatchers.IO) {
        val inputImage = InputImage.fromFilePath(context, imageUri)
        val result = recognizer.process(inputImage).awaitResult()
        DocumentOcrParser.parseDocumentText(result.text, hintedDocType)
    }

    suspend fun scanDocumentPdf(
        context: Context,
        pdfUri: Uri,
        hintedDocType: String? = null
    ): ExtractedDocumentData = withContext(Dispatchers.IO) {
        val pages = ImageMetadataExtractor.renderPdfPagesForOcr(context, pdfUri, maxPages = 4)
        if (pages.isEmpty()) return@withContext ExtractedDocumentData(detectedDocType = hintedDocType)
        val combinedText = StringBuilder()
        try {
            pages.forEachIndexed { idx, bmp ->
                val result = recognizer.process(InputImage.fromBitmap(bmp, 0)).awaitResult()
                if (result.text.isNotBlank()) {
                    if (idx > 0 && combinedText.isNotEmpty()) combinedText.append("\n--- PAGE ${idx + 1} ---\n")
                    combinedText.append(result.text)
                }
            }
        } finally {
            pages.forEach { if (!it.isRecycled) it.recycle() }
        }
        DocumentOcrParser.parseDocumentText(combinedText.toString(), hintedDocType)
    }

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { value ->
            if (cont.isActive) cont.resume(value)
        }
        addOnFailureListener { exc ->
            if (cont.isActive) cont.resumeWithException(exc)
        }
    }
}
