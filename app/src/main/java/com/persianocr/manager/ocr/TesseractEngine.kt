package com.persianocr.manager.ocr

import android.content.Context
import android.graphics.Bitmap
import com.googlecode.tesseract.android.TessBaseAPI

/**
 * موتور Tesseract 5 — برای متون فارسی و انگلیسی.
 *
 * @param variantProvider شناسهٔ مدل فارسی (fast/standard/best) را از تنظیمات فعلی می‌خواند.
 */
class TesseractEngine(
    private val context: Context,
    private val manager: ModelManager,
    private val variantProvider: () -> String
) : OcrEngine {

    override val id: String = "tesseract"
    override val displayName: String = "Tesseract 5"

    private fun persianSpec(): String = ModelCatalog.tesseractSpecId(variantProvider())

    override fun isReady(): Boolean = manager.isInstalled(persianSpec())

    override fun recognize(bitmap: Bitmap, language: String): OcrResult {
        val start = System.currentTimeMillis()
        val persian = persianSpec()
        if (!manager.isInstalled(persian)) {
            return OcrSupport.failure(displayName, start, OcrSupport.notInstalled(displayName))
        }

        val needsEnglish = language != "fa"
        if (needsEnglish && !manager.isInstalled(ModelCatalog.TESS_FAST_ENG)) {
            return OcrSupport.failure(
                displayName, start,
                "مدل انگلیسی Tesseract نصب نیست. از بخش مدل‌ها «انگلیسی (eng)» را دریافت کنید"
            )
        }

        val lang = when (language) {
            "en" -> "eng"
            "fa+en" -> "fas+eng"
            else -> "fas"
        }
        val tess = TessBaseAPI()
        return try {
            val initialized = tess.init(manager.tesseractDataPath(persian), lang)
            if (!initialized) {
                return OcrSupport.failure(
                    displayName, start,
                    "داده‌های زبان «$lang» برای Tesseract پیدا نشد؛ مدل را دوباره نصب کنید"
                )
            }
            tess.setImage(bitmap)
            val text = tess.getUTF8Text() ?: ""
            val confidence = tess.meanConfidence()
            OcrResult(
                text = text.trim(),
                confidence = if (confidence in 0..100) confidence else null,
                engineName = displayName,
                elapsedMs = System.currentTimeMillis() - start,
                error = if (text.isBlank()) "متنی در تصویر پیدا نشد" else null
            )
        } catch (e: Throwable) {
            OcrSupport.failure(displayName, start, OcrSupport.explain(e))
        } finally {
            try {
                tess.recycle()
            } catch (_: Exception) {
            }
        }
    }
}
