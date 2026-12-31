package com.persianocr.manager.ocr

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * مدیریت دانلود، نصب و حذف مدل‌ها.
 *
 * مدل‌ها در حافظهٔ خصوصی اپ نگهداری می‌شوند:
 *  - Tesseract:  filesDir/tesseract/<specId>/tessdata/<fileName>  (هر نسخه پوشهٔ جدا دارد)
 *  - ONNX:       filesDir/models/<engineId>/<fileName>
 */
class ModelManager(private val context: Context) {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    private val modelsRoot: File
        get() = File(context.filesDir, "models").apply { mkdirs() }

    fun fileFor(id: String): File {
        val spec = ModelCatalog.byId(id) ?: return File(modelsRoot, id)
        return when (spec.kind) {
            ModelKind.TESSDATA -> File(File(context.filesDir, "tesseract/${spec.id}/tessdata"), spec.fileName)
            ModelKind.ONNX -> File(File(modelsRoot, spec.engineId), spec.fileName)
        }
    }

    private val usagePrefs by lazy {
        context.getSharedPreferences("model_usage", Context.MODE_PRIVATE)
    }

    /** ثبت زمان آخرین استفاده از یک موتور */
    fun markEngineUsed(engineId: String) {
        usagePrefs.edit().putLong(engineId, System.currentTimeMillis()).apply()
    }

    /** زمان آخرین استفاده از موتور (میلی‌ثانیه)، یا null اگر هرگز استفاده نشده */
    fun engineLastUsed(engineId: String): Long? =
        if (usagePrefs.contains(engineId)) usagePrefs.getLong(engineId, 0L) else null

    fun isInstalled(id: String): Boolean = fileFor(id).exists()

    fun installedIds(): Set<String> = ModelCatalog.models.filter { isInstalled(it.id) }.map { it.id }.toSet()

    fun delete(id: String) {
        fileFor(id).delete()
    }

    /**
     * مسیر datapath برای Tesseract با نسخهٔ مشخص.
     * مدل انگلیسی (eng) در پوشهٔ همین نسخه کپی می‌شود تا هر دو زبان کنار هم باشند.
     */
    fun tesseractDataPath(specId: String): String {
        val root = File(context.filesDir, "tesseract/$specId")
        val eng = ModelCatalog.byId(ModelCatalog.TESS_FAST_ENG)
        if (eng != null && isInstalled(eng.id)) {
            val target = File(root, "tessdata/${eng.fileName}")
            if (!target.exists()) {
                target.parentFile?.mkdirs()
                fileFor(eng.id).copyTo(target, overwrite = true)
            }
        }
        return root.absolutePath
    }

    /**
     * دانلود مدل به‌صورت جریانی با گزارش درصد پیشرفت.
     * در صورت داشتن sha256، صحت فایل بررسی می‌شود.
     */
    suspend fun download(spec: ModelSpec, onProgress: (Int) -> Unit = {}): File =
        withContext(Dispatchers.IO) {
            val target = fileFor(spec.id)
            target.parentFile?.mkdirs()
            val part = File(target.absolutePath + ".part")
            part.delete()

            val request = Request.Builder().url(spec.url).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("دانلود ناموفق: HTTP ${response.code}")
                val body = response.body ?: throw IOException("پاسخ خالی از سرور")
                val total = body.contentLength()
                body.byteStream().use { input ->
                    part.outputStream().use { out ->
                        val buffer = ByteArray(64 * 1024)
                        var read: Int
                        var copied = 0L
                        var last = -1
                        while (input.read(buffer).also { read = it } >= 0) {
                            out.write(buffer, 0, read)
                            copied += read
                            if (total > 0) {
                                val percent = (copied * 100 / total).toInt()
                                if (percent != last) {
                                    last = percent
                                    onProgress(percent)
                                }
                            }
                        }
                    }
                }
            }

            spec.sha256?.let { expected ->
                val actual = sha256Of(part)
                if (!actual.equals(expected, ignoreCase = true)) {
                    part.delete()
                    throw IOException("عدم تطابق SHA-256 مدل «${spec.title}»")
                }
            }

            if (target.exists()) target.delete()
            if (!part.renameTo(target)) {
                part.delete()
                throw IOException("نمی‌توان مدل را نصب کرد")
            }
            target
        }

    /** دانلود فقط اگر مدل نصب نباشد */
    suspend fun ensure(id: String, onProgress: (Int) -> Unit = {}): File? {
        if (isInstalled(id)) return fileFor(id)
        val spec = ModelCatalog.byId(id) ?: return null
        return download(spec, onProgress)
    }

    /** بررسی نسخهٔ جدید مدل بر اساس اندازهٔ فایل روی سرور */
    suspend fun remoteSize(spec: ModelSpec): Long? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url(spec.url).head().build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                response.header("Content-Length")?.toLongOrNull()
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun sha256Of(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            var read: Int
            while (input.read(buffer).also { read = it } >= 0) digest.update(buffer, 0, read)
        }
        return digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xFF) }
    }
}
