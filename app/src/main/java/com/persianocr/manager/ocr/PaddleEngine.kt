package com.persianocr.manager.ocr

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import com.persianocr.manager.util.BitmapUtils
import java.nio.FloatBuffer
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * موتور PaddleOCR (PP-OCRv5) — مدل عربی/فارسی.
 *
 * ورودی:  float32 [N, 3, 48, W] با ترتیب کانال BGR و نرمال‌سازی (px/255 − 0.5) / 0.5
 * خروجی:  float32 [N, T, C] که C = اندازهٔ فرهنگ + ۲
 *        کلاس ۰ = CTC blank، کلاس‌های ۱..n = نویسه‌های فرهنگ، کلاس آخر = فاصله
 * فرهنگ نویسه به‌صورت فایل متنی در assets باندل شده است.
 */
class PaddleEngine(
    private val context: Context,
    private val manager: ModelManager
) : OcrEngine {

    override val id: String = "paddle"
    override val displayName: String = "PaddleOCR"

    private var env: OrtEnvironment? = null
    private var session: OrtSession? = null
    private var dictionary: List<String> = emptyList()

    override fun isReady(): Boolean = manager.isInstalled(ModelCatalog.PADDLE_REC)

    private fun loadDictionary(): List<String> {
        if (dictionary.isNotEmpty()) return dictionary
        dictionary = try {
            context.assets.open("paddle_dict.txt").bufferedReader()
                .readLines()
                .map { it }
                .filter { it.isNotEmpty() }
        } catch (e: Exception) {
            emptyList()
        }
        return dictionary
    }

    private fun ensureSession() {
        if (session != null) return
        val file = manager.fileFor(ModelCatalog.PADDLE_REC)
        if (!file.exists()) return

        val ortEnv = OrtEnvironment.getEnvironment()
        val options = OrtSession.SessionOptions()
        options.setIntraOpNumThreads(2)
        val ortSession = ortEnv.createSession(file.absolutePath, options)

        env = ortEnv
        session = ortSession
    }

    override fun recognize(bitmap: Bitmap, language: String): OcrResult {
        val start = System.currentTimeMillis()
        ensureSession()
        val ortSession = session ?: return OcrResult("", null, displayName, 0L)
        val ortEnv = env ?: return OcrResult("", null, displayName, 0L)
        val dict = loadDictionary()
        if (dict.isEmpty()) return OcrResult("", null, displayName, 0L)

        val lines = LineSplitter.split(bitmap)
        if (lines.isEmpty()) {
            return OcrResult("", null, displayName, System.currentTimeMillis() - start)
        }

        val lineHeight = 48
        val maxWidth = 2048
        val width = lines.maxOf { it.width }.coerceIn(4, maxWidth)
        val count = lines.size

        // [N, 3, 48, W] — کانال BGR
        val imageData = FloatArray(count * 3 * lineHeight * width)

        lines.forEachIndexed { index, line ->
            val scaled = Bitmap.createScaledBitmap(line, line.width, lineHeight, true)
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

        var imageTensor: OnnxTensor? = null
        var result: OrtSession.Result? = null

        return try {
            imageTensor = OnnxTensor.createTensor(
                ortEnv,
                FloatBuffer.wrap(imageData),
                longArrayOf(count.toLong(), 3L, lineHeight.toLong(), width.toLong())
            )

            val inputName = ortSession.inputNames.firstOrNull() ?: "x"
            result = ortSession.run(mapOf(inputName to imageTensor))

            val outputName = ortSession.outputNames.firstOrNull() ?: "fetch_name_0"
            val output = result?.get(outputName) as? OnnxTensor
                ?: return OcrResult("", null, displayName, System.currentTimeMillis() - start)

            val shape = output.info.shape
            val timeSteps = shape[1].toInt()
            val classes = shape[2].toInt()
            val buffer = output.floatBuffer

            val builder = StringBuilder()
            var confidenceSum = 0.0
            var confidenceCount = 0

            for (i in 0 until count) {
                var previous = -1
                for (step in 0 until timeSteps) {
                    val base = (i * timeSteps + step) * classes
                    var bestClass = 0
                    var bestValue = Float.NEGATIVE_INFINITY
                    for (cls in 0 until classes) {
                        val value = buffer.get(base + cls)
                        if (value > bestValue) {
                            bestValue = value
                            bestClass = cls
                        }
                    }
                    if (bestClass != 0 && bestClass != previous) {
                        when {
                            bestClass <= dict.size -> builder.append(dict[bestClass - 1])
                            else -> builder.append(' ')
                        }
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
