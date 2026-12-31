package com.persianocr.manager.ocr

import android.graphics.Bitmap
import android.graphics.Rect
import kotlin.math.max

/** تکهٔ تصویر یک خط به همراه مختصاتش در تصویر اصلی */
data class LineCrop(val bitmap: Bitmap, val box: Rect)

/**
 * جدا کردن خطوط متن از تصویر با روش تصویری ساده (پروفایل افقی نوری).
 *
 * برای متون چاپی تمیز کافی است. برای صفحه‌های پیچیده‌تر، موتور Khatkhan
 * (مدل تشخیص خط حذف شد؛ این روش ساده برای متن چاپی کافی است).
 */
object LineSplitter {

    fun split(bitmap: Bitmap, minLineHeight: Int = 8, gap: Int = 4): List<Bitmap> =
        splitWithBounds(bitmap, minLineHeight, gap).map { it.bitmap }

    fun splitWithBounds(bitmap: Bitmap, minLineHeight: Int = 8, gap: Int = 4): List<LineCrop> {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return emptyList()

        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val rowInk = IntArray(h)
        for (y in 0 until h) {
            var count = 0
            val row = y * w
            for (x in 0 until w) {
                val p = pixels[row + x]
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                val gray = 0.299 * r + 0.587 * g + 0.114 * b
                if (gray < 128.0) count++
            }
            rowInk[y] = count
        }

        val threshold = max(1, (w * 0.004).toInt())
        val result = mutableListOf<LineCrop>()
        var y = 0
        while (y < h) {
            if (rowInk[y] > threshold) {
                var y2 = y
                while (y2 < h) {
                    val near = rowInk[y2] > threshold ||
                        (y2 + gap < h && rowInk[y2 + gap] > threshold)
                    if (!near) break
                    y2++
                }
                val top = y
                val bottom = minOf(h, y2)
                if (bottom - top >= minLineHeight) {
                    result.add(
                        LineCrop(
                            bitmap = Bitmap.createBitmap(bitmap, 0, top, w, bottom - top),
                            box = Rect(0, top, w, bottom)
                        )
                    )
                }
                y = y2
            } else {
                y++
            }
        }
        return result
    }
}
