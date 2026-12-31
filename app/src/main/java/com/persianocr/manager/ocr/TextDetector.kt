package com.persianocr.manager.ocr

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.graphics.Bitmap
import android.graphics.Rect
import java.nio.FloatBuffer
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * تشخیص خط متن با مدل PP-OCRv6 small (روش DB).
 *
 * مراحل: نقشهٔ احتمال → آستانه → مؤلفه‌های متصل → جعبهٔ محیطی → گسترش (unclip) → ادغام خطوط هم‌تراز.
 * ورودی مدل باید ابعادی مضرب ۳۲ داشته باشد؛ جعبه‌ها به مختصات تصویر اصلی برگردانده می‌شوند.
 */
class TextDetector(
    private val manager: ModelManager,
    private val modelId: String
) {
    private var env: OrtEnvironment? = null
    private var session: OrtSession? = null

    fun isReady(): Boolean = manager.isInstalled(modelId)

    private fun ensureSession(): OrtSession {
        session?.let { return it }
        val ortEnv = OrtEnvironment.getEnvironment()
        val options = OrtSession.SessionOptions()
        options.setIntraOpNumThreads(2)
        val created = ortEnv.createSession(manager.fileFor(modelId).absolutePath, options)
        env = ortEnv
        session = created
        return created
    }

    /** جعبه‌های متن در مختصات تصویر اصلی، به ترتیب بالا به پایین */
    fun detect(bitmap: Bitmap): List<Rect> {
        val srcW = bitmap.width
        val srcH = bitmap.height
        if (srcW <= 0 || srcH <= 0) return emptyList()

        val s = ensureSession()
        val ortEnv = env ?: return emptyList()

        val scale = min(1f, MAX_SIDE.toFloat() / max(srcW, srcH))
        val inW = max(32, (srcW * scale / 32f).roundToInt() * 32)
        val inH = max(32, (srcH * scale / 32f).roundToInt() * 32)
        val scaled = Bitmap.createScaledBitmap(bitmap, inW, inH, true)
        val pixels = IntArray(inW * inH)
        scaled.getPixels(pixels, 0, inW, 0, 0, inW, inH)

        // ترتیب کانال‌ها BGR است؛ میانگین و انحراف ImageNet روی همان ترتیب اعمال می‌شود
        val plane = inW * inH
        val data = FloatArray(3 * plane)
        for (i in 0 until plane) {
            val p = pixels[i]
            val r = ((p shr 16) and 0xFF) / 255f
            val g = ((p shr 8) and 0xFF) / 255f
            val b = (p and 0xFF) / 255f
            data[i] = (b - MEAN[0]) / STD[0]
            data[plane + i] = (g - MEAN[1]) / STD[1]
            data[2 * plane + i] = (r - MEAN[2]) / STD[2]
        }

        var input: OnnxTensor? = null
        var output: OrtSession.Result? = null
        return try {
            input = OnnxTensor.createTensor(
                ortEnv,
                FloatBuffer.wrap(data),
                longArrayOf(1L, 3L, inH.toLong(), inW.toLong())
            )
            output = s.run(mapOf(s.inputNames.first() to input))
            val tensor = output?.get(s.outputNames.first()) as? OnnxTensor ?: return emptyList()

            val shape = tensor.info.shape // [1, 1, oh, ow]
            val oh = shape[2].toInt()
            val ow = shape[3].toInt()
            val boxes = findBoxes(tensor.floatBuffer, ow, oh)

            val sx = srcW.toFloat() / ow
            val sy = srcH.toFloat() / oh
            boxes.map { b ->
                Rect(
                    (b[0] * sx).roundToInt().coerceIn(0, srcW - 1),
                    (b[1] * sy).roundToInt().coerceIn(0, srcH - 1),
                    (b[2] * sx).roundToInt().coerceIn(0, srcW),
                    (b[3] * sy).roundToInt().coerceIn(0, srcH)
                )
            }
                .filter { it.width() >= 8 && it.height() >= 8 }
                .sortedBy { it.top }
        } finally {
            output?.close()
            input?.close()
        }
    }

    private fun findBoxes(prob: FloatBuffer, w: Int, h: Int): List<FloatArray> {
        val n = w * h
        val values = FloatArray(n)
        for (i in 0 until n) values[i] = prob.get(i)

        val visited = BooleanArray(n)
        val stack = IntArray(n)
        val boxes = mutableListOf<FloatArray>()

        for (start in 0 until n) {
            if (visited[start] || values[start] <= PROB_THRESHOLD) continue

            var top = 0
            stack[top++] = start
            visited[start] = true
            var count = 0
            var sum = 0.0
            var left = w
            var right = -1
            var bTop = h
            var bottom = -1

            while (top > 0) {
                val idx = stack[--top]
                val y = idx / w
                val x = idx % w
                count++
                sum += values[idx]
                if (x < left) left = x
                if (x > right) right = x
                if (y < bTop) bTop = y
                if (y > bottom) bottom = y

                for (k in 0 until 4) {
                    val nx = x + DX[k]
                    val ny = y + DY[k]
                    if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue
                    val ni = ny * w + nx
                    if (!visited[ni] && values[ni] > PROB_THRESHOLD) {
                        visited[ni] = true
                        stack[top++] = ni
                    }
                }
            }

            if (count < MIN_PIXELS) continue
            if (sum / count < BOX_THRESHOLD) continue
            val bw = right - left + 1
            val bh = bottom - bTop + 1
            if (bw < 4 || bh < 4) continue

            // گسترش جعبه؛ برای جلوگیری از هم‌پوشانی خطوط، حداکثر یک‌چهارم ارتفاع
            val d = min(bw.toFloat() * bh * UNCLIP / (2f * (bw + bh)), 0.25f * bh)
            boxes.add(floatArrayOf(left - d, bTop - d, right + d, bottom + d))
        }
        return mergeAligned(boxes)
    }

    /** ادغام جعبه‌هایی که روی یک خط هستند و فاصلهٔ افقی کمی دارند */
    private fun mergeAligned(input: MutableList<FloatArray>): List<FloatArray> {
        var changed = true
        while (changed) {
            changed = false
            loop@ for (i in input.indices) {
                for (j in i + 1 until input.size) {
                    val a = input[i]
                    val b = input[j]
                    val ah = a[3] - a[1]
                    val bh = b[3] - b[1]
                    val overlap = min(a[3], b[3]) - max(a[1], b[1])
                    val gap = max(a[0], b[0]) - min(a[2], b[2])
                    if (overlap >= 0.5f * min(ah, bh) && gap <= 1.5f * max(ah, bh)) {
                        input[i] = floatArrayOf(
                            min(a[0], b[0]), min(a[1], b[1]),
                            max(a[2], b[2]), max(a[3], b[3])
                        )
                        input.removeAt(j)
                        changed = true
                        break@loop
                    }
                }
            }
        }
        return input
    }

    fun close() {
        try {
            session?.close()
        } catch (_: Exception) {
        }
        session = null
        env = null
    }

    companion object {
        private const val MAX_SIDE = 960
        private const val PROB_THRESHOLD = 0.2f
        private const val BOX_THRESHOLD = 0.45f
        private const val UNCLIP = 1.4f
        private const val MIN_PIXELS = 20
        private val MEAN = floatArrayOf(0.485f, 0.456f, 0.406f)
        private val STD = floatArrayOf(0.229f, 0.224f, 0.225f)
        private val DX = intArrayOf(1, -1, 0, 0)
        private val DY = intArrayOf(0, 0, 1, -1)
    }
}
