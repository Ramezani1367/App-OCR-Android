package com.persianocr.manager.ocr

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import com.persianocr.manager.util.BitmapUtils
import org.json.JSONArray
import java.nio.FloatBuffer
import java.nio.LongBuffer
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * موتور Ketab OCR — مدل اختصاصی فارسی (ONNX).
 *
 * قرارداد مدل (reader contract 1):
 *   input  image   float32 [N, 1, 48, W]   — خط‌های خاکستری، جوهر=۱ و کاغذ=۰
 *   input  widths  int64   [N]             — عرض هر خط پیش از padding
 *   output logprobs float32 [N, T, C]      — کلاس ۰ همان CTC blank است
 *   output lengths int64   [N]
 * الفبا در metadata با کلید «alphabet» (لیست JSON) خوانده می‌شود.
 */
class KetabEngine(
    private val context: Context,
    private val manager: ModelManager
) : OcrEngine {

    override val id: String = "ketab"
    override val displayName: String = "Ketab OCR"

    private var env: OrtEnvironment? = null
    private var session: OrtSession? = null
    private var alphabet: List<String> = DefaultAlphabets.PERSIAN

    override fun isReady(): Boolean = manager.isInstalled(ModelCatalog.KETAB_READER)

    private fun ensureSession() {
        if (session != null) return
        val file = manager.fileFor(ModelCatalog.KETAB_READER)

        val ortEnv = OrtEnvironment.getEnvironment()
        val options = OrtSession.SessionOptions()
        options.setIntraOpNumThreads(2)
        val ortSession = try {
            ortEnv.createSession(file.absolutePath, options)
        } catch (e: Exception) {
            throw IllegalStateException(
                "فایل مدل خراب است؛ از بخش مدل‌ها حذفش کنید و دوباره دریافت کنید"
            )
        }

        val metadata = ortSession.metadata
        val alphabetJson = metadata.customMetadata["alphabet"]
        if (alphabetJson != null) {
            try {
                val array = JSONArray(alphabetJson)
                if (array.length() > 0) {
                    alphabet = (0 until array.length()).map { array.getString(it) }
                }
            } catch (_: Exception) {
                // الفبای پیش‌فرض باقی می‌ماند
            }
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
        var widthTensor: OnnxTensor? = null
        var result: OrtSession.Result? = null

        return try {
            ensureSession()
            val ortSession = session
                ?: return OcrSupport.failure(displayName, start, "موتور آماده نشد")
            val ortEnv = env
                ?: return OcrSupport.failure(displayName, start, "موتور آماده نشد")

            val lines = LineSplitter.splitWithBounds(bitmap)
            if (lines.isEmpty()) {
                return OcrSupport.failure(
                    displayName, start,
                    "هیچ خط متنی در تصویر پیدا نشد؛ عکس واضح‌تر یا با کنتراست بیشتر امتحان کنید"
                )
            }

            // هر خط یک تکه است؛ شکستن خط‌های بلند باعث خطای بیشتر در فاصله‌ها شد
            val chunks: List<Pair<Int, LineCrop>> = lines.mapIndexed { index, line -> index to line }
            val count = chunks.size

            val lineHeight = 48
            val scaledWidths = chunks.map { (_, crop) ->
                (crop.bitmap.width * lineHeight / crop.bitmap.height.coerceAtLeast(1)).coerceIn(4, 4096)
            }
            val width = scaledWidths.max()
            val paddedWidth = ((width + 3) / 4) * 4

            val imageData = FloatArray(count * lineHeight * paddedWidth)
            val widths = LongArray(count)

            chunks.forEachIndexed { index, (_, crop) ->
                widths[index] = scaledWidths[index].toLong()
                val scaled = Bitmap.createScaledBitmap(crop.bitmap, scaledWidths[index], lineHeight, true)
                val pixels = IntArray(scaled.width * lineHeight)
                scaled.getPixels(pixels, 0, scaled.width, 0, 0, scaled.width, lineHeight)
                for (y in 0 until lineHeight) {
                    val rowBase = (index * lineHeight + y) * paddedWidth
                    for (x in 0 until scaled.width) {
                        val gray = BitmapUtils.grayOf(pixels[y * scaled.width + x])
                        imageData[rowBase + x] = (1.0 - gray).toFloat()
                    }
                }
            }

            imageTensor = OnnxTensor.createTensor(
                ortEnv,
                FloatBuffer.wrap(imageData),
                longArrayOf(count.toLong(), 1L, lineHeight.toLong(), paddedWidth.toLong())
            )
            widthTensor = OnnxTensor.createTensor(
                ortEnv,
                LongBuffer.wrap(widths),
                longArrayOf(count.toLong())
            )
            val inputs = mapOf("image" to imageTensor, "widths" to widthTensor)
            result = ortSession.run(inputs)

            // نکته: Result.get(نام) مقدار Optional برمی‌گرداند، پس باید باز شود
            val logprobs = result.get("logprobs").orElse(null) as? OnnxTensor
                ?: return OcrSupport.failure(displayName, start, "خروجی «logprobs» مدل خوانده نشد")
            val lengths = result.get("lengths").orElse(null) as? OnnxTensor
                ?: return OcrSupport.failure(displayName, start, "خروجی «lengths» مدل خوانده نشد")

            val shape = logprobs.info.shape
            val timeSteps = shape[1].toInt()
            val classes = shape[2].toInt()
            val logprobBuffer = logprobs.floatBuffer
            val lengthBuffer = lengths.longBuffer
            val letters = alphabet

            // متن هر تکه (ترتیب بصری چپ‌به‌راست) و اطمینان آن
            val chunkTexts = ArrayList<String>(count)
            val chunkConfidences = ArrayList<Int?>(count)
            for (i in 0 until count) {
                val steps = min(timeSteps, lengthBuffer.get(i).toInt())
                val (text, confidence) = OcrSupport.ctcGreedy(
                    logprobBuffer, i, steps, timeSteps, classes
                ) { cls -> letters.getOrNull(cls - 1) }
                chunkTexts.add(OcrSupport.visualToLogical(text))
                chunkConfidences.add(confidence)
            }

            // تکه‌های هر خط را از راست به چپ کنار هم می‌گذاریم
            val ocrLines = lines.mapIndexedNotNull { lineIndex, line ->
                val members = chunks.indices.filter { chunks[it].first == lineIndex }
                val text = members.reversed().joinToString("") { chunkTexts[it] }.trim()
                if (text.isEmpty()) return@mapIndexedNotNull null
                val conf = members.mapNotNull { chunkConfidences[it] }
                OcrLine(line.box, text, if (conf.isEmpty()) null else conf.average().roundToInt())
            }
            val known = ocrLines.mapNotNull { it.confidence }

            OcrResult(
                text = ocrLines.joinToString("\n") { it.text },
                confidence = if (known.isEmpty()) null else known.average().roundToInt(),
                engineName = displayName,
                elapsedMs = System.currentTimeMillis() - start,
                error = if (ocrLines.isEmpty()) "مدل متنی در تصویر تشخیص نداد" else null,
                lines = ocrLines
            )
        } catch (e: Throwable) {
            OcrSupport.failure(displayName, start, OcrSupport.explain(e))
        } finally {
            result?.close()
            imageTensor?.close()
            widthTensor?.close()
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
