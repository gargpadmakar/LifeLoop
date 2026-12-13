package com.example.capture

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

object MediaCaptureHelper {
    private const val MAX_IMAGE_DIM = 1400
    private const val MAX_PDF_BYTES = 12 * 1024 * 1024 // 12 MB safe under 20 MB inline limit

    fun resolveDisplayName(context: Context, uri: Uri, fallback: String): String {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: fallback
    }

    suspend fun loadScaledBitmap(context: Context, uri: Uri): Result<Pair<Bitmap, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val label = resolveDisplayName(context, uri, "Selected image")

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            } ?: error("Unable to open image stream.")

            val maxSide = max(bounds.outWidth, bounds.outHeight)
            var sampleSize = 1
            while (maxSide / sampleSize > MAX_IMAGE_DIM) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: error("Unable to decode image.")

            bitmap to label
        }
    }

    suspend fun readPdfBytes(context: Context, uri: Uri): Result<Pair<ByteArray, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val label = resolveDisplayName(context, uri, "document.pdf")
            val bytes = resolver.openInputStream(uri)?.use { stream ->
                val data = stream.readBytes()
                if (data.size > MAX_PDF_BYTES) {
                    error("PDF exceeds 12 MB limit for inline AI analysis.")
                }
                if (data.isEmpty()) {
                    error("Selected PDF file is empty.")
                }
                data
            } ?: error("Unable to read PDF file.")
            bytes to label
        }
    }
}
