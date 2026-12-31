package com.persianocr.manager.ocr

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import com.persianocr.manager.util.BitmapUtils
import java.nio.FloatBuffer
import kotlin.math.roundToInt

/**
 * موتور خواندن خط بر پایهٔ PP-OCRv5 (ONNX).
 *
 * استفاده می‌شود برای:
 *  - PaddleOCR (مدل عربی/فارسی، فرهنگ نویسهٔ داخل assets)
 *  - Khatkhan (همان معماری، با فرهنگ نویسهٔ خودش و تشخیص خط اختصاصی)
 *
 * ورودی:  float32 [N, 3, 48, W] با ترتیب کانال BGR و نرمال‌سازی (px/255 − 0.5) / 0.5
 * خروجی:  float32 [N, T, C] که C = اندازهٔ فرهنگ + ۲
 *        کلاس ۰ = CTC blank، کلاس‌های ۱..n = نویسه‌های فرهنگ، کلاس آخر = فاصله
 *
 * اگر [detModelId] داده شود و مدلش نصب باشد، خطوط با آن پیدا می‌شوند؛ وگرنه با روش ساده.
 */
class PaddleEngine(
    private val context: Context,
    private val manager: ModelManager,
    engineId: String = "paddle",
    private val label: String = "PaddleOCR",
    private val modelId: String = ModelCatalog.PADDLE_REC,
    private val dictAsset: String = "paddle_dict.txt",
    detModelId: String? = null
) : OcrEngine {

    override val id: String = engineId
    override val displayName: String = label

    private var env: OrtEnvironment? = null
    private var session: OrtSession? = null
    private var dictionary: List<String> = emptyList()
    private val detector: TextDetector? = detModelId?.let { TextDetector(manager, it) }

    override fun isReady(): Boolean = manager.isInstalled(modelId)

    private fun loadDictionary(): List<String> {
        if (dictionary.isNotEmpty()) return dictionary
        dictionary = try {
            context.assets.open(dictAsset).bufferedReader()
                .readLines()
                .filter { it.isNotEmpty() }
        } catch (e: Exception) {
            emptyList()
        }
        return dictionary
    }

    private fun ensureSession() {
        if (session != null) return
        val ortEnv = OrtEnvironment.getEnvironment()
        val options = OrtSession.SessionOptions()
        options.setIntraOpNumThreads(2)
        val ortSession = try {
            ortEnv.createSession(manager.fileFor(modelId).absolutePath, options)
        } catch (e: Exception) {
            throw IllegalStateException(
                "فایل مدل خراب است؛ از بخش مدل‌ها حذفش کنید و دوباره دریافت کنید"
            )
        }
        env = ortEnv
        session = ortSession
    }

    /** خطوط متن: با مدل تشخیص اگر نصب باشد، وگرنه با روش تصویری ساده */
    private fun findLines(bitmap: Bitmap): List<LineCrop> {
        val det = detector
        if (det != null && det.isReady()) {
            try {
                val rects = det.detect(bitmap)
                if (rects.isNotEmpty()) {
                    return rects.map { r -> cropOf(bitmap, r) }
                }
            } catch (_: Exception) {
                // در صورت خطای تشخیص، روش ساده استفاده می‌شود
            }
        }
        return LineSplitter.splitWithBounds(bitmap)
    }

    private fun cropOf(bitmap: Bitmap, r: Rect): LineCrop =
        LineCrop(Bitmap.createBitmap(bitmap, r.left, r.top, r.width(), r.height()), r)

    override fun recognize(bitmap: Bitmap, language: String): OcrResult {
        val start = System.currentTimeMillis()
        if (!isReady()) {
            return OcrSupport.failure(displayName, start, OcrSupport.notInstalled(displayName))
        }

        var imageTensor: OnnxTensor? = null
        var result: OrtSession.Result? = null

        return try {
            ensureSession()
            val ortSession = session
                ?: return OcrSupport.failure(displayName, start, "موتور آماده نشد")
            val ortEnv = env
                ?: return OcrSupport.failure(displayName, start, "موتور آماده نشد")
            val dict = loadDictionary()
            if (dict.isEmpty()) {
                return OcrSupport.failure(displayName, start, "فرهنگ نویسه‌های «$displayName» پیدا نشد")
            }

            val crops = findLines(bitmap)
            if (crops.isEmpty()) {
                return OcrResult("", null, displayName, System.currentTimeMillis() - start)
            }

            val lineHeight = 48
            val maxWidth = 2048
            // عرض هر خط متناسب با ارتفاع ۴۸ محاسبه می‌شود تا نسبت ابعاد حفظ شود
            val scaledWidths = crops.map { crop ->
                (crop.bitmap.width * lineHeight / crop.bitmap.height.coerceAtLeast(1))
                    .coerceIn(4, maxWidth)
            }
            val width = scaledWidths.max()
            val count = crops.size

            // [N, 3, 48, W] — کانال BGR
            val imageData = FloatArray(count * 3 * lineHeight * width)

            crops.forEachIndexed { index, crop ->
                val scaled = Bitmap.createScaledBitmap(crop.bitmap, scaledWidths[index], lineHeight, true)
                val pixels = IntArray(scaled.width * lineHeight)
                scaled.getPixels(pixels, 0, scaled.width, 0, 0, scaled.width, lineHeight)
                for (y in 0 until lineHeight) {
                    val rowBase = ((index * 3) * lineHeight + y) * width
                    for (x in 0 until scaled.width) {
                        val p = pixels[y * scaled.width + x]
                        val b = (p and 0xFF) / 255.0
                        val g = ((p shr 8) and 0xFF) / 255.0
                        val r = ((p shr 16) and 0xFF) / 255.0
                        val offset = rowBase + x
                        imageData[offset] = ((b - 0.5) / 0.5).toFloat()
                        imageData[offset + lineHeight * width] = ((g - 0.5) / 0.5).toFloat()
                        imageData[offset + 2 * lineHeight * width] = ((r - 0.5) / 0.5).toFloat()
                    }
                }
            }

            imageTensor = OnnxTensor.createTensor(
                ortEnv,
                FloatBuffer.wrap(imageData),
                longArrayOf(count.toLong(), 3L, lineHeight.toLong(), width.toLong())
            )

            val inputName = ortSession.inputNames.firstOrNull() ?: "x"
            val input: OnnxTensor = imageTensor
            result = ortSession.run(mapOf(inputName to input))

            // خروجی اول مدل (اندیس ۰)
            val output = result.get(0) as? OnnxTensor
                ?: return OcrSupport.failure(displayName, start, "خروجی مدل خوانده نشد")

            val shape = output.info.shape
            val timeSteps = shape[1].toInt()
            val classes = shape[2].toInt()
            val buffer = output.floatBuffer

            val texts = ArrayList<String>(count)
            val confidences = ArrayList<Int?>(count)
            for (i in 0 until count) {
                val (text, confidence) = OcrSupport.ctcGreedy(
                    buffer, i, timeSteps, timeSteps, classes
                ) { cls -> if (cls <= dict.size) dict[cls - 1] else " " }
                texts.add(text.trim())
                confidences.add(confidence)
            }

            val lines = crops.mapIndexedNotNull { i, crop ->
                if (texts[i].isEmpty()) null else OcrLine(crop.box, texts[i], confidences[i])
            }
            val known = confidences.filterNotNull()

            OcrResult(
                text = lines.joinToString("\n") { it.text },
                confidence = if (known.isEmpty()) null else known.average().roundToInt(),
                engineName = displayName,
                elapsedMs = System.currentTimeMillis() - start,
                lines = lines
            )
        } catch (e: Throwable) {
            OcrSupport.failure(displayName, start, OcrSupport.explain(e))
        } finally {
            result?.close()
            imageTensor?.close()
        }
    }

    override fun close() {
        try {
            session?.close()
        } catch (_: Exception) {
        }
        session = null
        env = null
        detector?.close()
    }
}
