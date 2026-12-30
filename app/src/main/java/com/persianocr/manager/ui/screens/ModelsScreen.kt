package com.persianocr.manager.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.persianocr.manager.ocr.ModelUiState
import com.persianocr.manager.ocr.OcrViewModel
import com.persianocr.manager.ui.components.AppBadge
import com.persianocr.manager.ui.components.BadgeKind
import com.persianocr.manager.ui.components.ProgressTrack
import com.persianocr.manager.ui.components.SectionHeader
import com.persianocr.manager.util.Format

private data class Source(val name: String, val url: String)

private val sources = listOf(
    Source("Tessdata (Tesseract)", "github.com/tesseract-ocr/tessdata"),
    Source("Ketab OCR", "huggingface.co/iw4p/ketab-ocr"),
    Source("PaddleOCR (ONNX)", "huggingface.co/itextresearch")
)

@Composable
fun ModelsScreen(vm: OcrViewModel) {
    val models by vm.models.collectAsState()
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "کتابخانهٔ مدل‌ها",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(onClick = { vm.checkUpdates() }) {
                Text("بررسی به‌روزرسانی‌ها")
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "مدل‌ها از مخازن عمومی و متن‌باز دانلود می‌شوند؛ صحت آن‌ها روی دستگاه بررسی و در حافظهٔ خصوصی اپ کش می‌شود.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))

        models.forEach { state ->
            ModelRow(
                state = state,
                onDownload = { vm.download(state.spec) },
                onDelete = { vm.remove(state.spec) }
            )
        }

        SectionHeader(title = "منابع مدل")
        sources.forEach { source ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        source.name,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        source.url,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        SectionHeader(title = "اپ‌های نصب‌شده (موتور خارجی)")
        ExternalApp(
            title = "abc OCR",
            packageName = "dev.abcapps.ocr",
            onOpen = { openApp(context, "dev.abcapps.ocr") }
        )
        ExternalApp(
            title = "IMG2TXT",
            packageName = "com.softwarepharaoh.img2txt.persian",
            onOpen = { openApp(context, "com.softwarepharaoh.img2txt.persian") }
        )
    }
}

@Composable
private fun ModelRow(
    state: ModelUiState,
    onDownload: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Layers,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Box(Modifier.weight(1f)) {
                    Text(state.spec.title, style = MaterialTheme.typography.labelLarge)
                    Text(
                        "${state.spec.description} · ${Format.bytes(state.spec.sizeBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 16.dp)
                    )
                }
                when {
                    state.installed -> AppBadge("نصب‌شده", BadgeKind.OK)
                    state.downloading -> AppBadge("${Format.faDigits(state.progress)}٪", BadgeKind.WARN)
                    else -> AppBadge("دانلود", BadgeKind.BRAND)
                }
            }

            if (state.downloading) {
                Spacer(Modifier.height(10.dp))
                ProgressTrack(progress = state.progress / 100f)
            }

            if (state.installed) {
                TextButton(onClick = onDelete) {
                    Text("حذف مدل", color = MaterialTheme.colorScheme.error)
                }
            } else if (!state.downloading) {
                TextButton(onClick = onDownload) {
                    Icon(
                        Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("دریافت و نصب")
                }
            }
        }
    }
}

@Composable
private fun ExternalApp(title: String, packageName: String, onOpen: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                Icons.Rounded.Storage,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Box(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelLarge)
                Text(
                    "مدل بسته — فقط با اپ خودش",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AppBadge("نصب نشده", BadgeKind.NEUTRAL)
            TextButton(onClick = onOpen) {
                Text(
                    "باز کردن",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

private fun openApp(context: android.content.Context, packageName: String) {
    try {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
        if (intent != null) {
            context.startActivity(intent)
        }
    } catch (_: Exception) {
    }
}
