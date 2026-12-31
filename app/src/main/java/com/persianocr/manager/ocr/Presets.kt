package com.persianocr.manager.ocr

/**
 * حالت آماده: ترکیب موتور و زبان برای یک نوع تصویر.
 * این مقادیر پیش‌فرض‌اند و کاربر می‌تواند پس از انتخاب، تنظیمات را دستی تغییر دهد.
 */
data class OcrPreset(
    val id: String,
    val title: String,
    val engine: String,
    val language: String
)

object OcrPresets {
    val all: List<OcrPreset> = listOf(
        OcrPreset(id = "book", title = "کتاب", engine = "ketab", language = "fa"),
        OcrPreset(id = "receipt", title = "رسید و فاکتور", engine = "tesseract", language = "fa+en"),
        OcrPreset(id = "screenshot", title = "عکس از صفحه گوشی", engine = "ketab", language = "fa")
    )

    fun byId(id: String): OcrPreset? = all.firstOrNull { it.id == id }
}
