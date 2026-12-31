package com.persianocr.manager.ocr

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import java.nio.FloatBuffer
import kotlin.math.roundToInt

/**
 * موتور خواندن خط بر پایهٔ PP-OCR (ONNX) برای PaddleOCR و Khatkhan.
 *
 * ورودی:  float32 [N, 3, 48, W] با ترتیب کانال BGR و نرمال‌سازی (px/255 − 0.5) / 0.5
 * خروجی:  float32 [N, T, C] که C = اندازهٔ فرهنگ + ۲
 *         کلاس ۰ = CTC blank، کلاس‌های ۱..n = نویسه‌های فرهنگ، کلاس آخر = فاصله
 *
 * خطوط با روش تصویری ساده ([LineSplitter]) جدا می‌شوند.
 */
class PaddleEngine(
    private val context: Context,
    private val manager: ModelManager,
    engineId: String = "paddle",
    private val label: String = "PaddleOCR",
    private val modelId: String = ModelCatalog.PADDLE_REC,
    private val dictAsset: String = "paddle_dict.txt"
) : OcrEngine {

    override val id: String = engineId
    override val displayName: String = label

    private var env: OrtEnvironment? = null
    private var session: OrtSession? = null
    private var dictionary: List<String> = emptyList()

    override fun isReady(): Boolean = manager.isInstalled(modelId)

    private fun loadDictionary(): List<String> {
        if (dictionary.isNotEmpty()) return dictionary
        dictionary = try {
            context.assets.open(dictAsset).bufferedReader().useLines { lines ->
                lines.filter { it.isNotEmpty() }.toList()
            }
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

            val crops = LineSplitter.splitWithBounds(bitmap)
            if (crops.isEmpty()) {
                return OcrSupport.failure(
                    displayName, start,
                    "هیچ خط متنی در تصویر پیدا نشد؛ عکس واضح‌تر یا با کنتراست بیشتر امتحان کنید"
                )
            }

            val lineHeight = 48
            val scaledWidths = crops.map { crop ->
                (crop.bitmap.width * lineHeight / crop.bitmap.height.coerceAtLeast(1)).coerceIn(4, 2048)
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
                    val rowBase = (index * 3 * lineHeight + y) * width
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

            val tensor = OnnxTensor.createTensor(
                ortEnv,
                FloatBuffer.wrap(imageData),
                longArrayOf(count.toLong(), 3L, lineHeight.toLong(), width.toLong())
            )
            imageTensor = tensor

            val inputName = ortSession.inputNames.firstOrNull() ?: "x"
            val runOutput = ortSession.run(mapOf(inputName to tensor))
            result = runOutput

            // خروجی اول مدل (اندیس ۰)؛ Result.get(اندیس) مستقیم مقدار را برمی‌گرداند
            val output = runOutput.get(0) as? OnnxTensor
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
                // خروجی PP-OCR به ترتیب بصری است؛ قبل از نمایش باید برگردانده شود
                texts.add(OcrSupport.visualToLogical(text).trim())
                confidences.add(confidence)
            }

            val lines = crops.mapIndexedNotNull { i, crop ->
                if (texts[i].isEmpty()) null else OcrLine(crop.box, texts[i], confidences[i])
            }
            val known = lines.mapNotNull { it.confidence }

            OcrResult(
                text = lines.joinToString("\n") { it.text },
                confidence = if (known.isEmpty()) null else known.average().roundToInt(),
                engineName = displayName,
                elapsedMs = System.currentTimeMillis() - start,
                error = if (lines.isEmpty()) "مدل متنی در تصویر تشخیص نداد" else null,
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
    }
}
