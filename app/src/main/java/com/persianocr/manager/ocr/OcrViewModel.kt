package com.persianocr.manager.ocr

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.persianocr.manager.data.AppSettings
import com.persianocr.manager.data.SettingsRepository
import com.persianocr.manager.util.BitmapUtils
import com.persianocr.manager.util.SampleImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ModelUiState(
    val spec: ModelSpec,
    val installed: Boolean = false,
    val downloading: Boolean = false,
    val progress: Int = 0
)

class OcrViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepository = SettingsRepository(application)
    private val modelManager = ModelManager(application)

    val settings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    private val _models = MutableStateFlow(
        ModelCatalog.models.map { ModelUiState(it, modelManager.isInstalled(it.id)) }
    )
    val models: StateFlow<List<ModelUiState>> = _models

    private val _result = MutableStateFlow<OcrResult?>(null)
    val result: StateFlow<OcrResult?> = _result

    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running

    private val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast

    private val engines = mutableMapOf<String, OcrEngine>()

    private fun engine(id: String): OcrEngine = engines.getOrPut(id) {
        val app = getApplication<Application>()
        when (id) {
            "tesseract" -> TesseractEngine(app, modelManager)
            "paddle" -> PaddleEngine(app, modelManager)
            else -> KetabEngine(app, modelManager)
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

    // ---------- OCR ----------

    fun runOcr(bitmap: Bitmap) {
        val engineId = settings.value.engine
        val eng = engine(engineId)
        if (!eng.isReady()) {
            _toast.value = "مدل این موتور نصب نیست — ابتدا از بخش مدل‌ها دانلود کنید"
            return
        }
        _running.value = true
        _result.value = null
        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                try {
                    eng.recognize(bitmap, settings.value.language)
                } catch (e: Exception) {
                    OcrResult("", null, eng.displayName, 0L)
                }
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

    fun loadPdf(uri: Uri) {
        viewModelScope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                BitmapUtils.renderPdfFirstPage(getApplication(), uri)
            }
            if (bitmap == null) {
                _toast.value = "خواندن PDF ممکن نشد"
            } else {
                runOcr(bitmap)
            }
        }
    }

    fun runSample() {
        val bitmap = SampleImage.create(getApplication())
        runOcr(bitmap)
    }

    fun clearResult() {
        _result.value = null
    }

    // ---------- تنظیمات ----------

    fun setEngine(id: String) = viewModelScope.launch { settingsRepository.setEngine(id) }
    fun setLanguage(value: String) = viewModelScope.launch { settingsRepository.setLanguage(value) }
    fun setVariant(value: String) = viewModelScope.launch { settingsRepository.setVariant(value) }
    fun setAutoUpdate(value: Boolean) = viewModelScope.launch { settingsRepository.setAutoUpdate(value) }
    fun setAutoClean(value: Boolean) = viewModelScope.launch { settingsRepository.setAutoClean(value) }
    fun setTheme(value: String) = viewModelScope.launch { settingsRepository.setTheme(value) }

    fun consumeToast() {
        _toast.value = null
    }

    private fun updateModel(id: String, block: (ModelUiState) -> ModelUiState) {
        _models.value = _models.value.map { if (it.spec.id == id) block(it) else it }
    }
}
