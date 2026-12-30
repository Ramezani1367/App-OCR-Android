package com.persianocr.manager.ocr

import android.graphics.Bitmap

data class OcrResult(
    val text: String,
    /** اطمینان ۰ تا ۱۰۰؛ اگر موتور اطمینان ندهند null */
    val confidence: Int?,
    val engineName: String,
    val elapsedMs: Long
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
