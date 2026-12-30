package com.persianocr.manager.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.core.content.res.ResourcesCompat
import com.persianocr.manager.R

/**
 * ساخت یک تصویر نمونه با متن فارسی برای آزمایش موتورها بدون نیاز به دوربین.
 */
object SampleImage {

    fun create(context: Context): Bitmap {
        val width = 1000
        val height = 720
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 52f
            typeface = ResourcesCompat.getFont(context, R.font.vazirmatn_regular)
            textAlign = Paint.Align.RIGHT
        }

        val lines = listOf(
            "نمونهٔ خروجی سند فارسی",
            "این متن برای آزمایش موتور OCR ساخته شده است.",
            "نیم‌فاصله و ارقام ۱۲۳۴ نیز در کنار هم می‌آیند.",
            "کتابخانهٔ مدل‌ها به‌صورت کاملاً آفلاین روی دستگاه کار می‌کند."
        )

        var y = 150f
        lines.forEach { line ->
            canvas.drawText(line, (width - 80).toFloat(), y, paint)
            y += 115f
        }
        return bitmap
    }
}
