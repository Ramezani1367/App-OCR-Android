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
        val tess = TessBaseAPI()
        val lang = when (language) {
            "fa" -> "fas"
            "en" -> "eng"
            else -> "fas+eng"
        }
        val initialized = try {
            tess.init(manager.tesseractDataPath(), lang)
        } catch (e: Throwable) {
            false
        }
        if (!initialized) {
            tess.recycle()
            return OcrResult("", null, displayName, 0L)
        }
        return try {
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
            OcrResult("", null, displayName, System.currentTimeMillis() - start)
        } finally {
            try {
                tess.recycle()
            } catch (_: Exception) {
            }
        }
    }

    override fun close() {
        // TessBaseAPI در هر فراخوانی recycle می‌شود؛ چیزی برای بستن باقی نمی‌ماند
    }
}
