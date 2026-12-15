package com.diolog.tracker.scan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.UUID

object ImageMetadataExtractor {

    fun extractTimestampMillis(context: Context, uri: Uri): Long? {
        // 1. Try EXIF DateTimeOriginal / DateTime
        try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                val dateString = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                    ?: exif.getAttribute(ExifInterface.TAG_DATETIME_DIGITIZED)
                    ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
                if (!dateString.isNullOrBlank()) {
                    val sdf = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US)
                    sdf.parse(dateString)?.time?.let { return it }
                }
            }
        } catch (_: Exception) {
        }

        // 2. Try MediaStore DATE_TAKEN / DATE_MODIFIED
        try {
            val projection = arrayOf(
                MediaStore.Images.Media.DATE_TAKEN,
                MediaStore.MediaColumns.DATE_MODIFIED
            )
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val takenIdx = cursor.getColumnIndex(MediaStore.Images.Media.DATE_TAKEN)
                    if (takenIdx >= 0) {
                        val taken = cursor.getLong(takenIdx)
                        if (taken > 0L) return taken
                    }
                    val modIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                    if (modIdx >= 0) {
                        val modSec = cursor.getLong(modIdx)
                        if (modSec > 0L) return modSec * 1000L
                    }
                }
            }
        } catch (_: Exception) {
        }

        // 3. Fallback for file:// URIs
        if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
            val mod = File(uri.path!!).lastModified()
            if (mod > 0L) return mod
        }

        return null
    }

    /**
     * Copies and downscales an image into app-private storage (`filesDir/scans/`)
     * so saved thumbnails are lightweight (~80-150 KB) and survive gallery deletions.
     */
    fun saveCompressedScan(
        context: Context,
        sourceUri: Uri,
        maxDimensionPx: Int = 1280,
        subfolder: String = "scans",
        prefix: String = "scan_"
    ): String? {
        return try {
            val bitmap = decodeScaledBitmap(context, sourceUri, maxDimensionPx) ?: return null
            val rotated = applyExifOrientation(context, sourceUri, bitmap)
            val targetDir = File(context.filesDir, subfolder).apply { mkdirs() }
            val outFile = File(targetDir, "${prefix}${UUID.randomUUID()}.jpg")
            FileOutputStream(outFile).use { out ->
                rotated.compress(Bitmap.CompressFormat.JPEG, 86, out)
            }
            if (rotated !== bitmap) bitmap.recycle()
            rotated.recycle()
            outFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Saves a user-selected vehicle photo locally, preserving PNG alpha transparency if present.
     */
    fun saveVehiclePhoto(context: Context, sourceUri: Uri): String? {
        return try {
            val bitmap = decodeScaledBitmap(context, sourceUri, maxDimensionPx = 1000) ?: return null
            val rotated = applyExifOrientation(context, sourceUri, bitmap)
            val preserveAlpha = rotated.hasAlpha()
            val ext = if (preserveAlpha) "png" else "jpg"
            val targetDir = File(context.filesDir, "vehicles").apply { mkdirs() }
            val previous = targetDir.listFiles().orEmpty()
            val outFile = File(targetDir, "vehicle_${System.currentTimeMillis()}.$ext")
            FileOutputStream(outFile).use { out ->
                if (preserveAlpha) {
                    rotated.compress(Bitmap.CompressFormat.PNG, 100, out)
                } else {
                    rotated.compress(Bitmap.CompressFormat.JPEG, 90, out)
                }
            }
            if (rotated !== bitmap) bitmap.recycle()
            rotated.recycle()
            previous.forEach { if (it.absolutePath != outFile.absolutePath) runCatching { it.delete() } }
            outFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Copies a selected PDF document into app-private storage (`filesDir/vault/`) so it remains
     * accessible offline even if the source file in Downloads is later moved or deleted.
     */
    fun savePdfToVault(
        context: Context,
        sourceUri: Uri,
        subfolder: String = "vault",
        prefix: String = "doc_"
    ): String? {
        return try {
            val targetDir = File(context.filesDir, subfolder).apply { mkdirs() }
            val outFile = File(targetDir, "${prefix}${UUID.randomUUID()}.pdf")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output, bufferSize = 16 * 1024)
                }
            } ?: return null
            if (outFile.length() <= 0L) {
                runCatching { outFile.delete() }
                null
            } else {
                outFile.absolutePath
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Renders up to [maxPages] pages of a PDF URI into crisp white-background RGB bitmaps for offline OCR.
     */
    fun renderPdfPagesForOcr(
        context: Context,
        pdfUri: Uri,
        maxPages: Int = 4,
        targetWidthPx: Int = 1440
    ): List<Bitmap> {
        val bitmaps = mutableListOf<Bitmap>()
        try {
            context.contentResolver.openFileDescriptor(pdfUri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = renderer.pageCount.coerceAtMost(maxPages)
                    for (index in 0 until count) {
                        renderer.openPage(index).use { page ->
                            val aspect = page.height.toFloat() / page.width.coerceAtLeast(1).toFloat()
                            val width = targetWidthPx.coerceAtLeast(720)
                            val height = (width * aspect).toInt().coerceIn(480, 2600)
                            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            Canvas(bmp).drawColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bitmaps.add(bmp)
                        }
                    }
                }
            }
        } catch (_: Exception) {
            bitmaps.forEach { it.recycle() }
            bitmaps.clear()
        }
        return bitmaps
    }

    /**
     * Renders page 1 of a locally stored PDF into a compressed JPEG thumbnail for card previews.
     */
    fun renderPdfFirstPageThumbnail(
        context: Context,
        pdfPath: String,
        subfolder: String = "vault",
        prefix: String = "pdf_thumb_"
    ): String? {
        return try {
            val file = File(pdfPath)
            if (!file.exists()) return null
            val targetDir = File(context.filesDir, subfolder).apply { mkdirs() }
            val outFile = File(targetDir, "${prefix}${UUID.randomUUID()}.jpg")
            android.os.ParcelFileDescriptor.open(file, android.os.ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount <= 0) return null
                    renderer.openPage(0).use { page ->
                        val width = 1080
                        val aspect = page.height.toFloat() / page.width.coerceAtLeast(1).toFloat()
                        val height = (width * aspect).toInt().coerceIn(400, 1800)
                        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        try {
                            Canvas(bmp).drawColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            FileOutputStream(outFile).use { out ->
                                bmp.compress(Bitmap.CompressFormat.JPEG, 86, out)
                            }
                        } finally {
                            bmp.recycle()
                        }
                    }
                }
            }
            outFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun decodeScaledBitmap(context: Context, uri: Uri, maxDimensionPx: Int = 1280): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val width = boundsOpts.outWidth
        val height = boundsOpts.outHeight
        if (width <= 0 || height <= 0) return null

        var inSampleSize = 1
        while (width / inSampleSize > maxDimensionPx * 2 || height / inSampleSize > maxDimensionPx * 2) {
            inSampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val maxSide = maxOf(decoded.width, decoded.height)
        if (maxSide <= maxDimensionPx) return decoded

        val scale = maxDimensionPx.toFloat() / maxSide.toFloat()
        val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
        val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }

    private fun applyExifOrientation(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        val orientation = try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }

        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return bitmap

        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
