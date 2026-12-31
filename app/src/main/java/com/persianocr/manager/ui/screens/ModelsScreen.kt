package com.persianocr.manager.ui.screens

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.persianocr.manager.ocr.ModelUiState
import com.persianocr.manager.ocr.OcrViewModel
import com.persianocr.manager.ui.components.AppBadge
import com.persianocr.manager.ui.components.AppCard
import com.persianocr.manager.ui.components.BadgeKind
import com.persianocr.manager.ui.components.IconTile
import com.persianocr.manager.ui.components.ProgressTrack
import com.persianocr.manager.ui.components.ScreenTitle
import com.persianocr.manager.ui.components.SectionHeader
import com.persianocr.manager.ui.components.TitleSubtitle
import com.persianocr.manager.util.Format

/** ترتیب و نام نمایشی گروه‌های موتور در صفحهٔ مدل‌ها */
private val engineGroups = listOf(
    "ketab" to "Ketab OCR",
    "khatkhan" to "Khatkhan",
    "tesseract" to "Tesseract 5",
    "paddle" to "PaddleOCR"
)

@Composable
fun ModelsScreen(vm: OcrViewModel) {
    val models by vm.models.collectAsState()
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ScreenTitle(
                title = "کتابخانهٔ مدل‌ها",
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(onClick = { vm.checkUpdates() }) {
                Text("به‌روزرسانی", style = MaterialTheme.typography.labelMedium)
            }
        }

        val installedBytes = models.filter { it.installed }.sumOf { it.spec.sizeBytes }
        AppCard(modifier = Modifier.padding(top = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TitleSubtitle(
                    title = "فضای اشغال‌شده",
                    subtitle = Format.bytes(installedBytes),
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { vm.removeUnused(30) }) {
                    Text("حذف بی‌استفاده", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        engineGroups.forEach { (engineId, engineName) ->
            val items = models.filter { it.spec.engineId == engineId }
            if (items.isNotEmpty()) {
                SectionHeader(title = engineName)
                Text(
                    text = lastUsedText(vm.engineLastUsed(engineId)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                items.forEach { state ->
                    ModelRow(
                        state = state,
                        onDownload = { vm.download(state.spec) },
                        onDelete = { vm.remove(state.spec) }
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
        }

        SectionHeader(title = "اپ‌های خارجی")
        ExternalApp(
            title = "abc OCR",
            onOpen = { openApp(context, "dev.abcapps.ocr") }
        )
        Spacer(Modifier.height(8.dp))
        ExternalApp(
            title = "IMG2TXT",
            onOpen = { openApp(context, "com.softwarepharaoh.img2txt.persian") }
        )
        Spacer(Modifier.height(16.dp))
    }
}

private fun lastUsedText(timestamp: Long?): String {
    if (timestamp == null) return "هنوز استفاده نشده"
    val days = ((System.currentTimeMillis() - timestamp) / 86_400_000L).toInt()
    return when (days) {
        0 -> "آخرین استفاده: امروز"
        1 -> "آخرین استفاده: دیروز"
        else -> "آخرین استفاده: ${Format.faDigits(days.toString())} روز پیش"
    }
}

@Composable
private fun ModelRow(
    state: ModelUiState,
    onDownload: () -> Unit,
    onDelete: () -> Unit
) {
    AppCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IconTile(icon = Icons.Rounded.Layers, size = 34.dp)
            TitleSubtitle(
                title = state.spec.title,
                subtitle = Format.bytes(state.spec.sizeBytes),
                modifier = Modifier.weight(1f)
            )
            when {
                state.installed -> AppBadge("نصب‌شده", BadgeKind.OK)
                state.downloading -> AppBadge("${Format.faDigits(state.progress)}٪", BadgeKind.WARN)
                else -> AppBadge("نصب نشده", BadgeKind.NEUTRAL)
            }
        }

        if (state.downloading) {
            Spacer(Modifier.height(12.dp))
            ProgressTrack(progress = state.progress / 100f)
        }

        if (state.installed) {
            TextButton(onClick = onDelete) {
                Text("حذف مدل", color = MaterialTheme.colorScheme.error)
            }
        } else if (!state.downloading) {
            TextButton(onClick = onDownload) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.size(6.dp))
                Text("دریافت و نصب")
            }
        }
    }
}

@Composable
private fun ExternalApp(title: String, onOpen: () -> Unit) {
    AppCard(onClick = onOpen) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IconTile(icon = Icons.Rounded.Storage, size = 34.dp)
            TitleSubtitle(
                title = title,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "باز کردن",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

private fun openApp(context: Context, packageName: String) {
    try {
        val intent: Intent? = context.packageManager.getLaunchIntentForPackage(packageName)
        if (intent != null) {
            context.startActivity(intent)
        }
    } catch (_: Exception) {
    }
}
