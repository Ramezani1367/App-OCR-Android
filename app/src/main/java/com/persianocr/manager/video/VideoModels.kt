package com.persianocr.manager.video

/** یک زیرنویس زمان‌بندی‌شده که از ویدیو استخراج شده است */
data class SubtitleSegment(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

/**
 * ناحیه‌ای از قاب که باید OCR شود.
 *
 * @param top نسبت فاصلهٔ بالای ناحیه از بالای قاب (۰ تا ۱)
 * @param height نسبت ارتفاع ناحیه به ارتفاع قاب
 */
data class BandPreset(
    val title: String,
    val subtitle: String,
    val top: Float,
    val height: Float
)

object VideoPresets {

    val bands: List<BandPreset> = listOf(
        BandPreset("نوار پایین", "تیتر و تیکر پایین صفحه", 0.74f, 0.26f),
        BandPreset("نیمهٔ پایین", "زیرنویس بزرگ‌تر یا چندخطی", 0.60f, 0.40f),
        BandPreset("تمام قاب", "وقتی جای زیرنویس ثابت نیست", 0.0f, 1.0f)
    )

    /** نرخ نمونه‌برداری: میلی‌ثانیه بین دو فریم */
    val rates: List<Pair<String, Long>> = listOf(
        "سریع" to 1000L,
        "معمولی" to 500L,
        "دقیق" to 330L
    )
}

/** وضعیت استخراج زیرنویس از ویدیو برای UI */
data class VideoOcrState(
    val running: Boolean = false,
    /** ۰ تا ۱۰۰؛ ۱- یعنی نامعلوم (مدت فایل در دسترس نیست) */
    val progress: Int = 0,
    val stage: String = "",
    val segments: List<SubtitleSegment> = emptyList(),
    val fileName: String = "",
    val error: String? = null
)
