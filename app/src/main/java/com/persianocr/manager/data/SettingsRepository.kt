package com.persianocr.manager.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.persianocr.manager.ocr.OcrPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.dataStore by preferencesDataStore(name = "settings")

/**
 * تنظیمات ذخیره‌شدهٔ اپ.
 *
 * @param engine شناسهٔ موتور پیش‌فرض (ketab | khatkhan | tesseract | paddle)
 * @param language زبان OCR (fa | fa+en | en)
 * @param tesseractVariant نسخهٔ مدل Tesseract (fast | standard | best)
 * @param preset شناسهٔ حالت آماده فعال؛ خالی یعنی تنظیم دستی
 * @param theme system | light | dark
 */
data class AppSettings(
    val engine: String = "ketab",
    val language: String = "fa",
    val tesseractVariant: String = "fast",
    val preset: String = "",
    val theme: String = "system"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val ENGINE = stringPreferencesKey("engine")
        val LANGUAGE = stringPreferencesKey("language")
        val VARIANT = stringPreferencesKey("tesseract_variant")
        val PRESET = stringPreferencesKey("preset")
        val THEME = stringPreferencesKey("theme")
    }

    val settings: Flow<AppSettings> = context.dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { p ->
            AppSettings(
                engine = p[Keys.ENGINE] ?: "ketab",
                language = p[Keys.LANGUAGE] ?: "fa",
                tesseractVariant = p[Keys.VARIANT] ?: "fast",
                preset = p[Keys.PRESET] ?: "",
                theme = p[Keys.THEME] ?: "system"
            )
        }

    /** تغییر دستی موتور یا زبان، حالت آماده را خنثی می‌کند */
    suspend fun setEngine(value: String) = context.dataStore.edit {
        it[Keys.ENGINE] = value
        it.remove(Keys.PRESET)
    }

    suspend fun setLanguage(value: String) = context.dataStore.edit {
        it[Keys.LANGUAGE] = value
        it.remove(Keys.PRESET)
    }

    suspend fun applyPreset(preset: OcrPreset) = context.dataStore.edit {
        it[Keys.ENGINE] = preset.engine
        it[Keys.LANGUAGE] = preset.language
        it[Keys.PRESET] = preset.id
    }

    suspend fun setVariant(value: String) = context.dataStore.edit { it[Keys.VARIANT] = value }
    suspend fun setTheme(value: String) = context.dataStore.edit { it[Keys.THEME] = value }
}
