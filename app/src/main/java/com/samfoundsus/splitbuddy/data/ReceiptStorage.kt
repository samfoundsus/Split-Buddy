package com.samfoundsus.splitbuddy.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

/**
 * Manages app-private receipt photos inside filesDir/receipts/.
 * Uses zero-permission Android Photo Picker Uris as input and compresses JPEGs for fast backups.
 */
object ReceiptStorage {

    private const val RECEIPTS_DIR = "receipts"
    private const val MAX_DIMENSION = 1400
    private const val JPEG_QUALITY = 80

    fun receiptsDir(context: Context): File {
        return File(context.filesDir, RECEIPTS_DIR).apply { mkdirs() }
    }

    fun fileFor(context: Context, fileName: String?): File? {
        if (fileName.isNullOrBlank()) return null
        val sanitized = File(fileName).name
        val file = File(receiptsDir(context), sanitized)
        return file.takeIf { it.exists() }
    }

    suspend fun saveFromUri(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, boundsOpts)
            }
            val sampleSize = computeInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, MAX_DIMENSION)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return@runCatching null

            val scaled = scaleDownIfNeeded(decoded, MAX_DIMENSION)
            val fileName = "receipt_${UUID.randomUUID()}.jpg"
            val dest = File(receiptsDir(context), fileName)
            dest.outputStream().use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            }
            if (scaled !== decoded) decoded.recycle()
            scaled.recycle()
            fileName
        }.getOrNull()
    }

    fun deleteFile(context: Context, fileName: String?) {
        if (fileName.isNullOrBlank()) return
        runCatching {
            val file = File(receiptsDir(context), File(fileName).name)
            if (file.exists()) file.delete()
        }
    }

    fun readAsBase64Map(context: Context, fileNames: Collection<String>): Map<String, String> {
        val map = mutableMapOf<String, String>()
        for (rawName in fileNames.distinct()) {
            val file = fileFor(context, rawName) ?: continue
            runCatching {
                val bytes = file.readBytes()
                if (bytes.isNotEmpty() && bytes.size <= 3_500_000) {
                    map[file.name] = Base64.encodeToString(bytes, Base64.NO_WRAP)
                }
            }
        }
        return map
    }

    fun writeFromBase64Map(context: Context, receiptFiles: Map<String, String>) {
        if (receiptFiles.isEmpty()) return
        val dir = receiptsDir(context)
        receiptFiles.forEach { (rawName, base64) ->
            val safeName = File(rawName).name
            if (safeName.isNotBlank() && base64.isNotBlank()) {
                runCatching {
                    val bytes = Base64.decode(base64, Base64.DEFAULT)
                    if (bytes.isNotEmpty()) {
                        File(dir, safeName).writeBytes(bytes)
                    }
                }
            }
        }
    }

    private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        while (width / inSampleSize > maxDim * 2 || height / inSampleSize > maxDim * 2) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val maxSide = maxOf(bitmap.width, bitmap.height)
        if (maxSide <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxSide.toFloat()
        val targetW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }
}
