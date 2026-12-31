package com.persianocr.manager.ocr

import android.graphics.Bitmap
import android.graphics.Rect
import java.nio.FloatBuffer
import kotlin.math.exp
import kotlin.math.roundToInt

/** یک خط تشخیص‌داده‌شده؛ box مختصات آن در تصویر اصلی (پیکسل) است */
data class OcrLine(
    val box: Rect,
    val text: String,
    val confidence: Int?
)

data class OcrResult(
    val text: String,
    /** اطمینان ۰ تا ۱۰۰؛ اگر موتور اطمینان ندهد null */
    val confidence: Int?,
    val engineName: String,
    val elapsedMs: Long,
    /** پیام خطای قابل‌فهم؛ اگر null باشد، اجرا بدون خطا بوده است */
    val error: String? = null,
    /** خطوط تشخیص‌داده‌شده (برای هایلایت روی تصویر)؛ ممکن است خالی باشد */
    val lines: List<OcrLine> = emptyList()
)

interface OcrEngine {
    val id: String
    val displayName: String

    /** آیا مدل این موتور نصب شده است؟ */
    fun isReady(): Boolean

    /** اجرای OCR روی یک تصویر؛ language یکی از fa | fa+en | en است */
    fun recognize(bitmap: Bitmap, language: String): OcrResult

    fun close() {}
}

/** ابزارهای مشترک موتورها برای خطا و دیکدینگ */
object OcrSupport {

    fun explain(e: Throwable): String = when (e) {
        is OutOfMemoryError -> "حافظهٔ دستگاه کافی نیست؛ تصویر کوچک‌تری امتحان کنید"
        else -> e.message?.takeIf { it.isNotBlank() } ?: "خطای ناشناخته در موتور"
    }

    fun failure(engineName: String, start: Long, message: String) = OcrResult(
        text = "",
        confidence = null,
        engineName = engineName,
        elapsedMs = System.currentTimeMillis() - start,
        error = message
    )

    fun notInstalled(engineName: String) =
        "مدل «$engineName» نصب نیست. از بخش مدل‌ها دریافت کنید"

    private const val LTR_CHARS = "0-9\u06F0-\u06F9A-Za-z"
    private val LTR_START = Regex("[$LTR_CHARS]")
    private val VISUAL_TOKEN = Regex("[$LTR_CHARS]+(?:[.,/:%\\-][$LTR_CHARS]+)*|[^$LTR_CHARS]+")

    /**
     * مدل‌های PP-OCR و Ketab متن را به ترتیب بصری (چپ‌به‌راست) برمی‌گردانند.
     * بخش‌های فارسی برعکس می‌شوند، ولی عدد و متن انگلیسی ترتیب اصلی خود را حفظ می‌کنند.
     */
    fun visualToLogical(visual: String): String {
        val tokens = VISUAL_TOKEN.findAll(visual).map { it.value }.toList().reversed()
        return tokens.joinToString("") { token ->
            if (LTR_START.containsMatchIn(token.take(1))) token else token.reversed()
        }
    }

    /**
     * دیکدینگ حریصانهٔ CTC برای یک خط.
     * کلاس ۰ blank است؛ charOf کلاس‌های ۱ به بالا را به نویسه تبدیل می‌کند.
     * خروجی: متن خط و میانگین اطمینان (۰ تا ۱۰۰)
     */
    fun ctcGreedy(
        buffer: FloatBuffer,
        lineIndex: Int,
        steps: Int,
        timeSteps: Int,
        classes: Int,
        charOf: (Int) -> String?
    ): Pair<String, Int?> {
        val builder = StringBuilder()
        var confidenceSum = 0.0
        var confidenceCount = 0
        var previous = -1
        for (step in 0 until steps) {
            val base = (lineIndex * timeSteps + step) * classes
            var bestClass = 0
            var bestValue = Float.NEGATIVE_INFINITY
            for (cls in 0 until classes) {
                val value = buffer.get(base + cls)
                if (value > bestValue) {
                    bestValue = value
                    bestClass = cls
                }
            }
            if (bestClass != 0 && bestClass != previous) {
                charOf(bestClass)?.let { builder.append(it) }
            }
            if (bestClass != 0) {
                confidenceSum += exp(bestValue.toDouble())
                confidenceCount++
            }
            previous = bestClass
        }
        val confidence = if (confidenceCount > 0) {
            (confidenceSum / confidenceCount * 100).roundToInt()
        } else null
        return builder.toString() to confidence
    }
}
