package com.persianocr.manager.ocr

/**
 * فهرست مدل‌های قابل دانلود.
 *
 * همهٔ مدل‌ها از مخازن عمومی و متن‌باز دانلود می‌شوند؛ هیچ داده‌ای به سرور اپ ارسال نمی‌شود.
 * برای افزودن مدل جدید کافی است یک ورودی به [models] اضافه کنید.
 */
enum class ModelKind { TESSDATA, ONNX }

data class ModelSpec(
    val id: String,
    val engineId: String,
    val title: String,
    val fileName: String,
    val url: String,
    val sizeBytes: Long,
    val kind: ModelKind = ModelKind.ONNX,
    val sha256: String? = null,
    val description: String = ""
)

object ModelCatalog {

    const val TESS_FAST_FAS = "tess_fast_fas"
    const val TESS_FAST_ENG = "tess_fast_eng"
    const val TESS_STANDARD_FAS = "tess_standard_fas"
    const val TESS_BEST_FAS = "tess_best_fas"
    const val KETAB_READER = "ketab_reader"
    const val KETAB_LINES = "ketab_lines"
    const val PADDLE_REC = "paddle_rec"
    const val KHATKHAN_REC = "khatkhan_rec"
    const val KHATKHAN_DET = "khatkhan_det"

    val models: List<ModelSpec> = listOf(
        ModelSpec(
            id = TESS_FAST_FAS,
            engineId = "tesseract",
            title = "Tesseract — فارسی (fas)",
            fileName = "fas.traineddata",
            url = "https://github.com/tesseract-ocr/tessdata_fast/raw/main/fas.traineddata",
            sizeBytes = 431_500,
            kind = ModelKind.TESSDATA,
            description = "نسخهٔ fast — سبک و سریع"
        ),
        ModelSpec(
            id = TESS_FAST_ENG,
            engineId = "tesseract",
            title = "Tesseract — انگلیسی (eng)",
            fileName = "eng.traineddata",
            url = "https://github.com/tesseract-ocr/tessdata_fast/raw/main/eng.traineddata",
            sizeBytes = 4_113_088,
            kind = ModelKind.TESSDATA,
            description = "برای متن‌های دو‌زبانهٔ فارسی + انگلیسی"
        ),
        ModelSpec(
            id = TESS_STANDARD_FAS,
            engineId = "tesseract",
            title = "Tesseract — فارسی (standard)",
            fileName = "fas.traineddata",
            url = "https://github.com/tesseract-ocr/tessdata/raw/main/fas.traineddata",
            sizeBytes = 561_272,
            kind = ModelKind.TESSDATA,
            description = "دقت بهتر از fast"
        ),
        ModelSpec(
            id = TESS_BEST_FAS,
            engineId = "tesseract",
            title = "Tesseract — فارسی (best)",
            fileName = "fas.traineddata",
            url = "https://github.com/tesseract-ocr/tessdata_best/raw/main/fas.traineddata",
            sizeBytes = 3_325_955,
            kind = ModelKind.TESSDATA,
            description = "بالاترین دقت، کندتر"
        ),
        ModelSpec(
            id = KETAB_READER,
            engineId = "ketab",
            title = "Ketab OCR — reader v10",
            fileName = "v10.onnx",
            url = "https://huggingface.co/iw4p/ketab-ocr/resolve/v1.8.1/models/v10.onnx",
            sizeBytes = 23_339_550,
            sha256 = "98208e30cc78d10baa4db833f6152904b70ff36d9690fb96dc310ae23e15d144",
            description = "مدل اختصاصی فارسیِ چاپی (ONNX)"
        ),
        ModelSpec(
            id = KETAB_LINES,
            engineId = "ketab",
            title = "Ketab OCR — line finder",
            fileName = "lines.onnx",
            url = "https://huggingface.co/iw4p/ketab-ocr/resolve/main/book/lines.onnx",
            sizeBytes = 4_826_590,
            description = "جدا کردن خطوط از صفحه"
        ),
        ModelSpec(
            id = PADDLE_REC,
            engineId = "paddle",
            title = "PaddleOCR — تشخیص عربی/فارسی",
            fileName = "inference.onnx",
            url = "https://huggingface.co/itextresearch/itext-arabic_PP-OCRv5_mobile_rec_infer/resolve/main/inference.onnx",
            sizeBytes = 8_025_038,
            description = "PP-OCRv5 با فرهنگ نویسهٔ فارسی (داخل اپ باندل شده)"
        ),
        ModelSpec(
            id = KHATKHAN_REC,
            engineId = "khatkhan",
            title = "Khatkhan — خط چاپی فارسی",
            fileName = "rec.onnx",
            url = "https://huggingface.co/RezaRoustaei/khatkhan/resolve/470f3b989561da06df1c714be7e73b0054ce2355/rec.onnx",
            sizeBytes = 7_999_915,
            sha256 = "a79a712ff9543d36e725a4ca01165cd6b5180f03ba8391a7aa7578e4f3072728",
            description = "خواندن خط‌به‌خط متن چاپی؛ دیکشنری داخل اپ"
        ),
        ModelSpec(
            id = KHATKHAN_DET,
            engineId = "khatkhan",
            title = "Khatkhan — تشخیص خط (PP-OCRv6)",
            fileName = "det.onnx",
            url = "https://huggingface.co/RezaRoustaei/khatkhan/resolve/470f3b989561da06df1c714be7e73b0054ce2355/det/inference.onnx",
            sizeBytes = 9_880_512,
            sha256 = "d73e0058b7a8086bbd57f3d10b8bcd4ff95363f67e06e2762b5e814fe9c9410e",
            description = "یافتن خطوط متن در صفحه؛ دقیق‌تر برای کتاب و روزنامه"
        )
    )

    private val byId: Map<String, ModelSpec> = models.associateBy { it.id }

    fun byId(id: String): ModelSpec? = byId[id]

    fun forEngine(engineId: String): List<ModelSpec> = models.filter { it.engineId == engineId }

    /** مجموع حجم مدل‌های نصب‌شده */
    fun totalInstalledBytes(installed: Set<String>): Long =
        models.filter { it.id in installed }.sumOf { it.sizeBytes }
}
