package com.persianocr.manager.ocr

import android.content.Context
import android.graphics.Bitmap
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File

/**
 * موتور Tesseract 5 — برای متون فارسی و انگلیسی.
 * مدل‌ها از مخازن tessdata_fast / tessdata / tessdata_best دانلود می‌شوند.
 */
class TesseractEngine(
    private val context: Context,
    private val manager: ModelManager
) : OcrEngine {

    override val id: String = "tesseract"
    override val displayName: String = "Tesseract 5"

    override fun isReady(): Boolean {
        val dir = File(manager.tesseractDataPath(), "tessdata")
        return dir.listFiles()?.any { it.name.endsWith(".traineddata") } == true
    }

    override fun recognize(bitmap: Bitmap, language: String): OcrResult {
        val start = System.currentTimeMillis()
        if (!isReady()) {
            return OcrSupport.failure(displayName, start, OcrSupport.notInstalled(displayName))
        }

        val lang = when (language) {
            "fa" -> "fas"
            "en" -> "eng"
            else -> "fas+eng"
        }
        val tess = TessBaseAPI()
        return try {
            val initialized = tess.init(manager.tesseractDataPath(), lang)
            if (!initialized) {
                return OcrSupport.failure(
                    displayName, start,
                    "داده‌های زبان «$lang» برای Tesseract پیدا نشد"
                )
            }
            tess.setImage(bitmap)
            val text = tess.getUTF8Text() ?: ""
            val confidence = tess.meanConfidence()
            OcrResult(
                text = text.trim(),
                confidence = if (confidence in 0..100) confidence else null,
                engineName = displayName,
                elapsedMs = System.currentTimeMillis() - start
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
