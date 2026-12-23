package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

object ImageCompressor {
    const val DATA_URI_PREFIX = "data:image/jpeg;base64,"
    const val MAX_PORTFOLIO_PHOTO_BYTES = 190_000
    const val MAX_PORTFOLIO_PHOTO_CHARS = 335_000
    const val MAX_CATALOG_PHOTO_BYTES = 220_000
    const val MAX_CATALOG_PHOTO_CHARS = 335_000

    /**
     * Reads an image URI selected via the zero-permission Android Photo Picker,
     * corrects EXIF orientation, downsamples & compresses it to a crisp JPEG,
     * and encodes it as a Firestore-safe base64 data URI string.
     */
    suspend fun compressToDataUri(
        context: Context,
        uri: Uri,
        maxDimension: Int = 720,
        maxBytes: Int = MAX_PORTFOLIO_PHOTO_BYTES,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver

            // 1. Read bounds only to compute a safe inSampleSize and avoid OOM on large camera shots
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            } ?: throw IllegalStateException("Could not open selected photo.")

            val rawWidth = bounds.outWidth
            val rawHeight = bounds.outHeight
            require(rawWidth > 0 && rawHeight > 0) { "Selected file is not a valid image." }

            var sampleSize = 1
            while (max(rawWidth / sampleSize, rawHeight / sampleSize) > maxDimension * 2) {
                sampleSize *= 2
            }

            // 2. Decode sampled bitmap
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: throw IllegalStateException("Unable to decode selected photo.")

            // 3. Apply EXIF orientation if present
            val orientation = try {
                resolver.openInputStream(uri)?.use { stream ->
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL
            } catch (_: Exception) {
                ExifInterface.ORIENTATION_NORMAL
            }

            val oriented = applyOrientation(decoded, orientation)
            if (oriented !== decoded) decoded.recycle()

            // 4. Downscale and compress iteratively until within maxBytes
            var working = scaleDownIfNeeded(oriented, maxDimension)
            if (working !== oriented) oriented.recycle()

            try {
                val out = ByteArrayOutputStream()
                val qualities = intArrayOf(78, 66, 54, 44, 34)
                var resultBytes: ByteArray? = null

                for (attempt in 0..2) {
                    for (quality in qualities) {
                        out.reset()
                        working.compress(Bitmap.CompressFormat.JPEG, quality, out)
                        if (out.size() <= maxBytes) {
                            resultBytes = out.toByteArray()
                            break
                        }
                    }
                    if (resultBytes != null) break

                    // Still too large — step resolution down by 25% and retry
                    val nextMax = (max(working.width, working.height) * 0.75f).toInt().coerceAtLeast(320)
                    val smaller = scaleDownIfNeeded(working, nextMax)
                    if (smaller === working) {
                        resultBytes = out.toByteArray()
                        break
                    }
                    working.recycle()
                    working = smaller
                }

                val bytes = resultBytes ?: throw IllegalStateException("Photo is too large to upload.")
                val encoded = DATA_URI_PREFIX + Base64.encodeToString(bytes, Base64.NO_WRAP)
                require(encoded.length <= MAX_PORTFOLIO_PHOTO_CHARS) {
                    "Photo could not be compressed enough. Try a different image."
                }
                encoded
            } finally {
                if (!working.isRecycled) working.recycle()
            }
        }
    }

    /**
     * Converts a stored photo string (`data:image/jpeg;base64,...` or `https://...`)
     * into a Coil-compatible image model (`ByteArray` or `String`).
     */
    fun toCoilModel(raw: String): Any? {
        if (raw.isBlank()) return null
        return if (raw.startsWith("data:image/")) {
            val base64Part = raw.substringAfter(",", missingDelimiterValue = "")
            if (base64Part.isBlank()) null
            else try {
                Base64.decode(base64Part, Base64.DEFAULT)
            } catch (_: IllegalArgumentException) {
                null
            }
        } else {
            raw
        }
    }

    private fun scaleDownIfNeeded(source: Bitmap, maxDimension: Int): Bitmap {
        val longest = max(source.width, source.height)
        if (longest <= maxDimension) return source
        val scale = maxDimension.toFloat() / longest.toFloat()
        val targetW = (source.width * scale).toInt().coerceAtLeast(1)
        val targetH = (source.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    private fun applyOrientation(source: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return source
        }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }
}
