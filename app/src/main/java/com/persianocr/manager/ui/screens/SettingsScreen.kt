package com.persianocr.manager.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.persianocr.manager.ocr.OcrViewModel
import com.persianocr.manager.ui.components.AppBadge
import com.persianocr.manager.ui.components.BadgeKind
import com.persianocr.manager.ui.components.EngineOption
import com.persianocr.manager.ui.components.SectionHeader
import com.persianocr.manager.ui.components.Segmented
import com.persianocr.manager.ui.components.SettingsSwitch

@Composable
fun SettingsScreen(vm: OcrViewModel) {
    val settings by vm.settings.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(10.dp))
        Text("تنظیمات", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(10.dp))

        SettingsGroup {
            SectionHeader(title = "موتور پیش‌فرض")
            EngineOption(
                title = "Ketab OCR",
                subtitle = "دقت بالا روی فارسیِ چاپی · ONNX",
                selected = settings.engine == "ketab",
                onClick = { vm.setEngine("ketab") }
            )
            EngineOption(
                title = "Tesseract 5",
                subtitle = "سبک و سریع · فارسی و انگلیسی هم‌زمان",
                selected = settings.engine == "tesseract",
                onClick = { vm.setEngine("tesseract") }
            )
            EngineOption(
                title = "PaddleOCR",
                subtitle = "چیدمان و جدول · خط عربی/فارسی",
                selected = settings.engine == "paddle",
                onClick = { vm.setEngine("paddle") }
            )
        }

        SettingsGroup {
            SectionHeader(title = "زبان OCR")
            Segmented(
                options = listOf("فارسی", "فارسی + انگلیسی", "انگلیسی"),
                selected = when (settings.language) {
                    "fa" -> "فارسی"
                    "en" -> "انگلیسی"
                    else -> "فارسی + انگلیسی"
                },
                onSelect = { option ->
                    vm.setLanguage(
                        when (option) {
                            "فارسی" -> "fa"
                            "انگلیسی" -> "en"
                            else -> "fa+en"
                        }
                    )
                }
            )
            Spacer(Modifier.height(12.dp))
            SectionHeader(title = "نسخهٔ مدل Tesseract")
            Segmented(
                options = listOf("fast", "standard", "best"),
                selected = settings.tesseractVariant,
                onSelect = { vm.setVariant(it) }
            )
        }

        SettingsGroup {
            SectionHeader(title = "مدیریت مدل‌ها")
            SettingsSwitch(
                title = "به‌روزرسانی خودکار مدل‌ها",
                subtitle = "آخرین نسخهٔ عمومی را در پس‌زمینه بگیر",
                checked = settings.autoUpdate,
                onChange = { vm.setAutoUpdate(it) }
            )
            SettingsSwitch(
                title = "حذف نسخهٔ قدیمی پس از به‌روزرسانی",
                subtitle = "صرفه‌جویی در حافظه",
                checked = settings.autoClean,
                onChange = { vm.setAutoClean(it) }
            )
            SettingsSwitch(
                title = "تم تاریک",
                subtitle = "راحتی در نور کم",
                checked = settings.theme == "dark",
                onChange = { vm.setTheme(if (it) "dark" else "light") }
            )
        }

        SettingsGroup {
            SectionHeader(title = "درباره")
            Row2("نسخهٔ اپ", "۰٫۱٫۰ — نمونهٔ اولیه")
            Row2("فونت", "وزیرمتن (OFL)")
            Row2("مجوز مدل‌ها", "Tesseract و Ketab و PaddleOCR: Apache-2.0")
        }
    }
}

@Composable
private fun SettingsGroup(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
            content()
        }
    }
}

@Composable
private fun Row2(label: String, value: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 18.dp)
        )
    }
}
