package com.persianocr.manager.ocr

/** خلاصهٔ مقایسهٔ موتورها: کدام سریع‌ترین و کدام با بیشترین اطمینان بوده */
data class ComparisonSummary(
    val fastestEngine: String?,
    val mostConfidentEngine: String?,
    val successCount: Int
)

object CompareRanking {

    /**
     * فقط نتیجه‌های موفق (بدون خطا و با متن) در نظر گرفته می‌شوند.
     * توجه: اطمینان هر موتور با روش خودش محاسبه می‌شود، پس مقایسهٔ مستقیم عددها دقیق نیست.
     */
    fun summarize(results: List<OcrResult>): ComparisonSummary {
        val ok = results.filter { it.error == null && it.text.isNotBlank() }
        return ComparisonSummary(
            fastestEngine = ok.minByOrNull { it.elapsedMs }?.engineName,
            mostConfidentEngine = ok
                .mapNotNull { r -> r.confidence?.let { r to it } }
                .maxByOrNull { it.second }?.first?.engineName,
            successCount = ok.size
        )
    }
}
