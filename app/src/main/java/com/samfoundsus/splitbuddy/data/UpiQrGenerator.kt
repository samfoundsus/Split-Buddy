package com.samfoundsus.splitbuddy.data

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.math.BigDecimal
import java.math.RoundingMode
import java.net.URLEncoder

/**
 * Generates standard NPCI UPI payment URIs and crisp scannable QR bitmaps using ZXing.
 */
object UpiQrGenerator {

    fun buildUpiUri(
        upiId: String,
        payeeName: String,
        amountInrMinor: Long,
        note: String
    ): String {
        val cleanVpa = upiId.trim()
        val encodedName = URLEncoder.encode(payeeName.trim().ifEmpty { "Split Buddy" }, "UTF-8")
        val amountMajor = BigDecimal.valueOf(amountInrMinor)
            .divide(BigDecimal(100), 2, RoundingMode.HALF_UP)
            .toPlainString()
        val cleanNote = URLEncoder.encode(note.trim().ifEmpty { "Split Buddy settle up" }, "UTF-8")
        return "upi://pay?pa=$cleanVpa&pn=$encodedName&am=$amountMajor&cu=INR&tn=$cleanNote"
    }

    fun generateQrBitmap(content: String, sizePx: Int = 640): Bitmap? {
        return runCatching {
            val hints = mapOf(
                EncodeHintType.MARGIN to 2,
                EncodeHintType.CHARACTER_SET to "UTF-8"
            )
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val width = matrix.width
            val height = matrix.height
            val pixels = IntArray(width * height)
            for (y in 0 until height) {
                val offset = y * width
                for (x in 0 until width) {
                    pixels[offset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
                }
            }
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, width, 0, 0, width, height)
            }
        }.getOrNull()
    }
}
