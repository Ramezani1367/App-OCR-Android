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
import kotlin.math.exp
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
        if (!file.exists()) return

        val ortEnv = OrtEnvironment.getEnvironment()
        val options = OrtSession.SessionOptions()
        options.setIntraOpNumThreads(2)
        val ortSession = ortEnv.createSession(file.absolutePath, options)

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
        ensureSession()
        val ortSession = session ?: return OcrResult("", null, displayName, 0L)
        val ortEnv = env ?: return OcrResult("", null, displayName, 0L)

        val lines = LineSplitter.split(bitmap)
        if (lines.isEmpty()) {
            return OcrResult("", null, displayName, System.currentTimeMillis() - start)
        }

        val lineHeight = 48
        val maxWidth = 2048
        val width = lines.maxOf { it.width }.coerceIn(4, maxWidth)
        val paddedWidth = ((width + 3) / 4) * 4
        val count = lines.size

        val imageData = FloatArray(count * lineHeight * paddedWidth)
        val widths = LongArray(count)

        lines.forEachIndexed { index, line ->
            widths[index] = line.width.toLong()
            val scaled = Bitmap.createScaledBitmap(line, line.width, lineHeight, true)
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

        var imageTensor: OnnxTensor? = null
        var widthTensor: OnnxTensor? = null
        var result: OrtSession.Result? = null

        return try {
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
            result = ortSession.run(mapOf("image" to imageTensor, "widths" to widthTensor))

            val logprobs = result?.get("logprobs") as? OnnxTensor
                ?: return OcrResult("", null, displayName, System.currentTimeMillis() - start)
            val lengths = result.get("lengths") as? OnnxTensor
                ?: return OcrResult("", null, displayName, System.currentTimeMillis() - start)

            val shape = logprobs.info.shape
            val timeSteps = shape[1].toInt()
            val classes = shape[2].toInt()
            val logprobBuffer = logprobs.floatBuffer
            val lengthBuffer = lengths.longBuffer

            val builder = StringBuilder()
            var confidenceSum = 0.0
            var confidenceCount = 0

            for (i in 0 until count) {
                val validSteps = min(timeSteps, lengthBuffer.get(i).toInt())
                var previous = -1
                for (step in 0 until validSteps) {
                    val base = (i * timeSteps + step) * classes
                    var bestClass = 0
                    var bestValue = Float.NEGATIVE_INFINITY
                    for (cls in 0 until classes) {
                        val value = logprobBuffer.get(base + cls)
                        if (value > bestValue) {
                            bestValue = value
                            bestClass = cls
                        }
                    }
                    if (bestClass != 0 && bestClass != previous) {
                        val index = bestClass - 1
                        if (index in alphabet.indices) builder.append(alphabet[index])
                    }
                    if (bestClass != 0) {
                        confidenceSum += exp(bestValue.toDouble())
                        confidenceCount++
                    }
                    previous = bestClass
                }
                builder.append('\n')
            }

            val confidence = if (confidenceCount > 0) {
                (confidenceSum / confidenceCount * 100).roundToInt()
            } else null

            OcrResult(
                text = builder.toString().trim(),
                confidence = confidence,
                engineName = displayName,
                elapsedMs = System.currentTimeMillis() - start
            )
        } catch (e: Throwable) {
            OcrResult("", null, displayName, System.currentTimeMillis() - start)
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
