package com.persianocr.manager.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.persianocr.manager.ocr.OcrViewModel
import com.persianocr.manager.ui.components.AppCard
import com.persianocr.manager.ui.components.EngineOption
import com.persianocr.manager.ui.components.InfoRow
import com.persianocr.manager.ui.components.ScreenTitle
import com.persianocr.manager.ui.components.SectionHeader
import com.persianocr.manager.ui.components.Segmented
import com.persianocr.manager.ui.components.SettingsSwitch
import com.persianocr.manager.ui.components.ThinLine

@Composable
fun SettingsScreen(vm: OcrViewModel) {
    val settings by vm.settings.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        ScreenTitle(title = "تنظیمات")

        SectionHeader(title = "موتور پیش‌فرض")
        AppCard {
            EngineOption(
                title = "Ketab OCR",
                selected = settings.engine == "ketab",
                onClick = { vm.setEngine("ketab") }
            )
            ThinLine(Modifier.padding(vertical = 4.dp))
            EngineOption(
                title = "Tesseract 5",
                selected = settings.engine == "tesseract",
                onClick = { vm.setEngine("tesseract") }
            )
            ThinLine(Modifier.padding(vertical = 4.dp))
            EngineOption(
                title = "Khatkhan",
                selected = settings.engine == "khatkhan",
                onClick = { vm.setEngine("khatkhan") }
            )
            ThinLine(Modifier.padding(vertical = 4.dp))
            EngineOption(
                title = "PaddleOCR",
                selected = settings.engine == "paddle",
                onClick = { vm.setEngine("paddle") }
            )
        }

        SectionHeader(title = "زبان و مدل")
        AppCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "زبان متن",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "نسخهٔ مدل Tesseract",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Segmented(
                    options = listOf("fast", "standard", "best"),
                    selected = settings.tesseractVariant,
                    onSelect = { vm.setVariant(it) }
                )
            }
        }

        SectionHeader(title = "مدیریت مدل‌ها")
        AppCard {
            Column {
                SettingsSwitch(
                    title = "به‌روزرسانی خودکار مدل‌ها",
                    checked = settings.autoUpdate,
                    onChange = { vm.setAutoUpdate(it) }
                )
                ThinLine()
                SettingsSwitch(
                    title = "حذف نسخهٔ قدیمی پس از به‌روزرسانی",
                    checked = settings.autoClean,
                    onChange = { vm.setAutoClean(it) }
                )
            }
        }

        SectionHeader(title = "ظاهر")
        AppCard {
            SettingsSwitch(
                title = "تم تاریک",
                checked = settings.theme == "dark",
                onChange = { vm.setTheme(if (it) "dark" else "light") }
            )
        }

        SectionHeader(title = "درباره")
        AppCard {
            Column {
                InfoRow(label = "نسخهٔ اپ", value = "۰٫۱٫۰")
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
