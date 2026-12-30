package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream

/**
 * Encodes profile images into a compact data URI that can be stored in one Google Sheet cell.
 * The encoded payload is kept below the Sheets 50,000-character cell limit.
 */
object ProfilePhotoEncoder {
    fun encode(context: Context, uri: Uri): String? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sampleSize = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sampleSize > 640) sampleSize *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val source = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null
            val scale = minOf(1f, 320f / maxOf(source.width, source.height))
            val bitmap = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    source,
                    (source.width * scale).toInt().coerceAtLeast(1),
                    (source.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else source

            var result: String? = null
            for (quality in listOf(72, 64, 56, 48, 40)) {
                val output = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)
                val encoded = Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
                if (encoded.length <= 44_000) {
                    result = "data:image/jpeg;base64," + encoded
                    break
                }
            }
            if (bitmap !== source) bitmap.recycle()
            source.recycle()
            result
        } catch (_: Exception) {
            null
        }
    }
}
