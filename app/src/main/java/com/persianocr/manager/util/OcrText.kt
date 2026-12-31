package com.persianocr.manager.util

/**
 * آماده‌سازی متن OCR برای نمایش، کپی و اشتراک.
 *
 * - حروف عربیِ «ي» و «ك» به «ی» و «ک» فارسی تبدیل می‌شوند.
 * - فاصلهٔ انتهای خطوط حذف می‌شود.
 * - برای اشتراک/کپی، به هر خطی که حروف فارسی دارد نشانهٔ RLM (U+200F) اضافه می‌شود
 *   تا در برنامه‌های دیگر از راست به چپ نمایش داده شود، حتی اگر با عدد یا انگلیسی شروع شود.
 */
object OcrText {

    private const val RLM = '\u200F'

    fun normalize(raw: String): String =
        raw.replace('\u064A', '\u06CC')   // ي → ی
            .replace('\u0643', '\u06A9')  // ك → ک
            .lines()
            .joinToString("\n") { it.trimEnd() }
            .trim()

    fun forShare(raw: String): String =
        normalize(raw).lines().joinToString("\n") { line ->
            if (line.any { it in '\u0600'..'\u06FF' }) "$RLM$line" else line
        }
}
