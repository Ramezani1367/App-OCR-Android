package com.persianocr.manager.ocr

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.persianocr.manager.data.AppSettings
import com.persianocr.manager.data.HistoryEntry
import com.persianocr.manager.data.HistoryStore
import com.persianocr.manager.data.SettingsRepository
import com.persianocr.manager.util.BitmapUtils
import com.persianocr.manager.util.DocxWriter
import com.persianocr.manager.util.Format
import com.persianocr.manager.util.SampleImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.min
import kotlin.math.roundToInt

data class ModelUiState(
    val spec: ModelSpec,
    val installed: Boolean = false,
    val downloading: Boolean = false,
    val progress: Int = 0
)

data class BatchProgress(val done: Int, val total: Int)

enum class ExportFormat { TXT, DOCX }

class OcrViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepository = SettingsRepository(application)
    private val modelManager = ModelManager(application)
    private val historyStore = HistoryStore(application)

    /** موتورهایی که در صفحهٔ مقایسه اجرا می‌شوند */
    private val comparisonEngines = listOf("ketab", "khatkhan", "tesseract", "paddle")
    val comparisonEngineCount: Int get() = comparisonEngines.size

    val settings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    private val _models = MutableStateFlow(
        ModelCatalog.models.map { ModelUiState(it, modelManager.isInstalled(it.id)) }
    )
    val models: StateFlow<List<ModelUiState>> = _models

    private val _result = MutableStateFlow<OcrResult?>(null)
    val result: StateFlow<OcrResult?> = _result

    /** تصویری که OCR روی آن انجام شده؛ برای هایلایت خطوط */
    private val _sourceImage = MutableStateFlow<Bitmap?>(null)
    val sourceImage: StateFlow<Bitmap?> = _sourceImage

    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running

    private val _progress = MutableStateFlow<BatchProgress?>(null)
    val progress: StateFlow<BatchProgress?> = _progress

    private val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast

    private val _history = MutableStateFlow(historyStore.load())
    val history: StateFlow<List<HistoryEntry>> = _history

    private val _comparison = MutableStateFlow<List<OcrResult>>(emptyList())
    val comparison: StateFlow<List<OcrResult>> = _comparison

    private val _comparing = MutableStateFlow(false)
    val comparing: StateFlow<Boolean> = _comparing

    private val engines = mutableMapOf<String, OcrEngine>()

    private fun engine(id: String): OcrEngine = engines.getOrPut(id) {
        val app = getApplication<Application>()
        when (id) {
            "tesseract" -> TesseractEngine(app, modelManager) {
                ModelCatalog.tesseractSpecId(settings.value.tesseractVariant)
            }
            "paddle" -> PaddleEngine(app, modelManager)
            "khatkhan" -> PaddleEngine(
                context = app,
                manager = modelManager,
                engineId = "khatkhan",
                label = "Khatkhan",
                modelId = ModelCatalog.KHATKHAN_REC,
                dictAsset = "khatkhan_dict.txt"
            )
            else -> KetabEngine(app, modelManager)
        }
    }

    /** اجرای OCR با موتور و زبان انتخابی؛ خطا به‌صورت پیام قابل‌فهم در نتیجه برمی‌گردد */
    private suspend fun recognizeSafely(eng: OcrEngine, bitmap: Bitmap, language: String): OcrResult {
        val start = System.currentTimeMillis()
        return try {
            eng.recognize(bitmap, language)
        } catch (e: Throwable) {
            OcrSupport.failure(eng.displayName, start, OcrSupport.explain(e))
        }
    }

    // ---------- مدل‌ها ----------

    fun download(spec: ModelSpec) {
        val current = _models.value.firstOrNull { it.spec.id == spec.id } ?: return
        if (current.downloading) return
        updateModel(spec.id) { it.copy(downloading = true, progress = 0) }
        viewModelScope.launch {
            try {
                modelManager.download(spec) { percent ->
                    updateModel(spec.id) { it.copy(progress = percent) }
                }
                updateModel(spec.id) { it.copy(installed = true, downloading = false, progress = 100) }
                _toast.value = "مدل «${spec.title}» نصب شد"
            } catch (e: Exception) {
                updateModel(spec.id) { it.copy(downloading = false, progress = 0) }
                _toast.value = "خطا در دانلود: ${e.message}"
            }
        }
    }

    fun remove(spec: ModelSpec) {
        modelManager.delete(spec.id)
        updateModel(spec.id) { it.copy(installed = false, downloading = false, progress = 0) }
        _toast.value = "مدل «${spec.title}» حذف شد"
    }

    fun checkUpdates() {
        viewModelScope.launch {
            _toast.value = "در حال بررسی مخازن مدل…"
            val updates = withContext(Dispatchers.IO) {
                ModelCatalog.models.count { spec ->
                    val installed = _models.value.firstOrNull { it.spec.id == spec.id }?.installed ?: false
                    if (!installed) return@count false
                    val remote = modelManager.remoteSize(spec)
                    remote != null && remote != spec.sizeBytes
                }
            }
            _toast.value = if (updates == 0) "همهٔ مدل‌ها به‌روز هستند" else "$updates مدل نسخهٔ جدید دارند"
        }
    }

    /** زمان آخرین استفاده از موتور برای نمایش در صفحهٔ مدل‌ها */
    fun engineLastUsed(engineId: String): Long? = modelManager.engineLastUsed(engineId)

    /**
     * حذف مدل‌های موتورهایی که بیش از [days] روز استفاده نشده‌اند.
     * موتور انتخاب‌شده و موتورهایی که هرگز استفاده نشده‌اند حذف نمی‌شوند.
     */
    fun removeUnused(days: Int = 30) {
        viewModelScope.launch {
            val threshold = System.currentTimeMillis() - days * 24L * 60 * 60 * 1000
            val selected = settings.value.engine
            val toRemove = _models.value.filter { state ->
                state.installed &&
                    state.spec.engineId != selected &&
                    (modelManager.engineLastUsed(state.spec.engineId)?.let { it < threshold } ?: false)
            }
            if (toRemove.isEmpty()) {
                _toast.value = "مدل بی‌استفاده‌ای برای حذف نیست"
                return@launch
            }
            withContext(Dispatchers.IO) {
                toRemove.forEach { modelManager.delete(it.spec.id) }
            }
            val removedIds = toRemove.map { it.spec.id }.toSet()
            _models.value = _models.value.map {
                if (it.spec.id in removedIds) it.copy(installed = false, progress = 0) else it
            }
            _toast.value = "${Format.faDigits(toRemove.size.toString())} مدل بی‌استفاده حذف شد"
        }
    }

    private fun updateModel(id: String, block: (ModelUiState) -> ModelUiState) {
        _models.value = _models.value.map { if (it.spec.id == id) block(it) else it }
    }

    // ---------- ورودی‌ها ----------

    /** اجرای OCR روی یک تصویر با موتور فعال */
    fun runOcr(bitmap: Bitmap) {
        val engineId = settings.value.engine
        val eng = engine(engineId)
        _sourceImage.value = bitmap
        if (!eng.isReady()) {
            _result.value = OcrSupport.failure(
                eng.displayName,
                System.currentTimeMillis(),
                OcrSupport.notInstalled(eng.displayName)
            )
            return
        }
        modelManager.markEngineUsed(engineId)
        _running.value = true
        _result.value = null
        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                recognizeSafely(eng, bitmap, settings.value.language)
            }
            _result.value = result
            _running.value = false
        }
    }

    fun loadImage(uri: Uri) {
        viewModelScope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                BitmapUtils.decode(getApplication(), uri)
            }
            if (bitmap == null) {
                _toast.value = "خواندن تصویر ممکن نشد"
            } else {
                runOcr(bitmap)
            }
        }
    }

    /** چند تصویر به‌صورت دسته‌ای؛ یک تصویر مثل حالت عادی اجرا می‌شود */
    fun loadImages(uris: List<Uri>) {
        if (uris.isEmpty()) return
        if (uris.size == 1) {
            loadImage(uris[0])
            return
        }
        val app = getApplication<Application>()
        runBatch(
            uris.mapIndexed { i, uri ->
                "تصویر ${Format.faDigits((i + 1).toString())}" to { BitmapUtils.decode(app, uri) }
            }
        )
    }

    /** PDF: یک صفحه مثل حالت عادی؛ چند صفحه به‌صورت دسته‌ای */
    fun loadPdf(uri: Uri) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val count = withContext(Dispatchers.IO) { BitmapUtils.pdfPageCount(app, uri) }
            when {
                count <= 0 -> _toast.value = "خواندن PDF ممکن نشد"
                count == 1 -> {
                    val bitmap = withContext(Dispatchers.IO) { BitmapUtils.renderPdfPage(app, uri, 0) }
                    if (bitmap == null) _toast.value = "خواندن PDF ممکن نشد" else runOcr(bitmap)
                }
                else -> runBatch(
                    (0 until min(count, MAX_PDF_PAGES)).map { i ->
                        "صفحهٔ ${Format.faDigits((i + 1).toString())}" to {
                            BitmapUtils.renderPdfPage(app, uri, i)
                        }
                    }
                )
            }
        }
    }

    fun runSample() {
        runOcr(SampleImage.create(getApplication()))
    }

    /** پردازش پشت‌سرهم؛ متن همهٔ صفحه‌ها در یک نتیجه جمع می‌شود */
    private fun runBatch(items: List<Pair<String, () -> Bitmap?>>) {
        val engineId = settings.value.engine
        val eng = engine(engineId)
        modelManager.markEngineUsed(engineId)
        _sourceImage.value = null
        _result.value = null
        _running.value = true
        viewModelScope.launch {
            val start = System.currentTimeMillis()
            val parts = mutableListOf<String>()
            val confidences = mutableListOf<Int>()
            var firstError: String? = null
            val multi = items.size > 1

            if (!eng.isReady()) {
                _running.value = false
                _result.value = OcrSupport.failure(
                    eng.displayName, start, OcrSupport.notInstalled(eng.displayName)
                )
                return@launch
            }

            items.forEachIndexed { index, (label, load) ->
                _progress.value = BatchProgress(index, items.size)
                val bitmap = withContext(Dispatchers.IO) { load() }
                if (bitmap == null) {
                    if (firstError == null) firstError = "خواندن «$label» ممکن نشد"
                    return@forEachIndexed
                }
                val r = withContext(Dispatchers.Default) {
                    recognizeSafely(eng, bitmap, settings.value.language)
                }
                if (r.error != null) {
                    if (firstError == null) firstError = r.error
                } else if (r.text.isNotEmpty()) {
                    parts.add(if (multi) "— $label —\n${r.text}" else r.text)
                    r.confidence?.let { confidences.add(it) }
                }
            }

            _progress.value = null
            _running.value = false
            _result.value = OcrResult(
                text = parts.joinToString("\n\n"),
                confidence = if (confidences.isEmpty()) null else confidences.average().roundToInt(),
                engineName = eng.displayName,
                elapsedMs = System.currentTimeMillis() - start,
                error = if (parts.isEmpty()) (firstError ?: "متنی یافت نشد") else null
            )
        }
    }

    // ---------- صفحهٔ تست و مقایسهٔ موتورها ----------

    fun compareUri(uri: Uri) {
        viewModelScope.launch {
            val bitmap = withContext(Dispatchers.IO) { BitmapUtils.decode(getApplication(), uri) }
            if (bitmap == null) _toast.value = "خواندن تصویر ممکن نشد" else runComparison(bitmap)
        }
    }

    /** بستن پنل مقایسه؛ هنگام اجرا بسته نمی‌شود */
    fun clearComparison() {
        if (_comparing.value) return
        _comparison.value = emptyList()
    }

    fun compareSample() {
        runComparison(SampleImage.create(getApplication()))
    }

    private fun runComparison(bitmap: Bitmap) {
        _comparing.value = true
        _comparison.value = emptyList()
        viewModelScope.launch {
            val results = mutableListOf<OcrResult>()
            for (id in comparisonEngines) {
                val eng = engine(id)
                if (!eng.isReady()) {
                    results.add(
                        OcrSupport.failure(
                            eng.displayName,
                            System.currentTimeMillis(),
                            OcrSupport.notInstalled(eng.displayName)
                        )
                    )
                } else {
                    modelManager.markEngineUsed(id)
                    results.add(withContext(Dispatchers.Default) {
                        recognizeSafely(eng, bitmap, settings.value.language)
                    })
                }
                _comparison.value = results.toList()
            }
            _comparing.value = false
        }
    }

    // ---------- تاریخچه و خروجی ----------

    fun saveToHistory(text: String, engineName: String) {
        if (text.isBlank()) return
        _history.value = historyStore.add(engineName, text)
        _toast.value = "در تاریخچه ذخیره شد"
    }

    fun removeHistory(id: Long) {
        _history.value = historyStore.remove(id)
    }

    fun clearHistory() {
        _history.value = historyStore.clear()
    }

    /** نوشتن متن در فایلی که کاربر در مرورگر فایل انتخاب کرده است */
    fun exportTo(uri: Uri, text: String, format: ExportFormat) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    val stream = getApplication<Application>().contentResolver.openOutputStream(uri)
                    stream?.use { out ->
                        val bytes = when (format) {
                            // BOM برای اینکه ویندوز و ویرایشگرها فارسی را درست تشخیص دهند
                            ExportFormat.TXT -> byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) +
                                text.toByteArray(Charsets.UTF_8)
                            ExportFormat.DOCX -> DocxWriter.write(text)
                        }
                        out.write(bytes)
                    }
                    stream != null
                } catch (e: Exception) {
                    false
                }
            }
            _toast.value = if (ok) "فایل ذخیره شد" else "ذخیرهٔ فایل ناموفق بود"
        }
    }

    // ---------- حالت‌های آماده ----------

    fun applyPreset(id: String) {
        val preset = OcrPresets.byId(id) ?: return
        viewModelScope.launch {
            settingsRepository.applyPreset(preset)
            _toast.value = "حالت «${preset.title}» فعال شد"
        }
    }

    // ---------- تنظیمات ----------

    fun setEngine(id: String) = viewModelScope.launch { settingsRepository.setEngine(id) }
    fun setLanguage(value: String) = viewModelScope.launch { settingsRepository.setLanguage(value) }
    fun setVariant(value: String) = viewModelScope.launch { settingsRepository.setVariant(value) }
    fun setTheme(value: String) = viewModelScope.launch { settingsRepository.setTheme(value) }

    fun clearResult() {
        _result.value = null
        _sourceImage.value = null
    }

    fun consumeToast() {
        _toast.value = null
    }

    companion object {
        private const val MAX_PDF_PAGES = 30
    }
}
