package com.persianocr.manager.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.persianocr.manager.ocr.OcrPresets
import com.persianocr.manager.ocr.OcrViewModel
import com.persianocr.manager.ui.components.AppBadge
import com.persianocr.manager.ui.components.AppCard
import com.persianocr.manager.ui.components.BadgeKind
import com.persianocr.manager.ui.components.IconTile
import com.persianocr.manager.ui.components.ScreenTitle
import com.persianocr.manager.ui.components.SectionHeader
import com.persianocr.manager.ui.components.TitleSubtitle

private val engineNames = mapOf(
    "ketab" to ("Ketab OCR" to "مدل اختصاصی فارسی · دقت بالا"),
    "tesseract" to ("Tesseract 5" to "سبک و سریع · فارسی و انگلیسی"),
    "paddle" to ("PaddleOCR" to "چیدمان و جدول · خط عربی"),
    "khatkhan" to ("Khatkhan" to "خط چاپی فارسی · سبک")
)

@Composable
fun HomeScreen(vm: OcrViewModel, onOpenSettings: () -> Unit) {
    val settings by vm.settings.collectAsState()
    val models by vm.models.collectAsState()
    val running by vm.running.collectAsState()

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { vm.loadImage(it) }
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    val pendingCamera = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<android.net.Uri?>(null) }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        if (saved) pendingCamera.value?.let { vm.loadImage(it) }
    }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { vm.loadPdf(it) }
    }
    val compareLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { vm.compareUri(it) }
    }

    val engineTitle = engineNames[settings.engine]?.first ?: "Ketab OCR"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        ScreenTitle(title = "متنِ عکس را بگیرید")

        Spacer(Modifier.height(16.dp))

        // کارت موتور فعال
        AppCard(onClick = onOpenSettings) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                IconTile(icon = Icons.Rounded.Bolt, filled = true)
                TitleSubtitle(
                    title = "موتور فعال: $engineTitle",
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronLeft,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // حالت‌های آماده
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OcrPresets.all.forEach { preset ->
                FilterChip(
                    selected = settings.preset == preset.id,
                    onClick = { vm.applyPreset(preset.id) },
                    label = {
                        Text(preset.title, style = MaterialTheme.typography.labelMedium)
                    }
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // اقدام‌های ورودی
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HomeAction(
                label = "دوربین",
                icon = Icons.Rounded.CameraAlt,
                modifier = Modifier.weight(1f)
            ) { launchCamera(context, pendingCamera, cameraLauncher) }
            HomeAction(
                label = "گالری",
                icon = Icons.Rounded.PhotoLibrary,
                modifier = Modifier.weight(1f)
            ) { galleryLauncher.launch("image/*") }
            HomeAction(
                label = "PDF",
                icon = Icons.Rounded.PictureAsPdf,
                modifier = Modifier.weight(1f)
            ) { pdfLauncher.launch("application/pdf") }
            HomeAction(
                label = "مقایسه",
                icon = Icons.Rounded.Layers,
                modifier = Modifier.weight(1f)
            ) { compareLauncher.launch("image/*") }
        }

        Spacer(Modifier.height(12.dp))

        Button(
            onClick = { vm.runSample() },
            enabled = !running,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (running) "در حال استخراج…" else "آزمایش با تصویر نمونه")
        }

        // وضعیت موتورها
        SectionHeader(
            title = "موتورهای نصب‌شده",
            action = "مدیریت",
            onAction = onOpenSettings
        )

        models.groupBy { it.spec.engineId }.forEach { (engineId, items) ->
            val installedCount = items.count { it.installed }
            val name = engineNames[engineId]?.first ?: engineId
            AppCard(modifier = Modifier.padding(bottom = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IconTile(icon = Icons.Rounded.Layers, size = 34.dp)
                    TitleSubtitle(
                        title = name,
                        subtitle = "$installedCount از ${items.size} مدل نصب شده",
                        modifier = Modifier.weight(1f)
                    )
                    AppBadge(
                        text = if (installedCount > 0) "فعال" else "نصب نشده",
                        kind = if (installedCount > 0) BadgeKind.OK else BadgeKind.NEUTRAL
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun HomeAction(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    AppCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = 14.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconTile(icon = icon, size = 40.dp)
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/** عکس کامل دوربین را در فایل کش می‌گیرد تا کیفیت بندانگشتی نداشته باشد */
private fun launchCamera(
    context: android.content.Context,
    pending: androidx.compose.runtime.MutableState<android.net.Uri?>,
    launcher: androidx.activity.result.ActivityResultLauncher<android.net.Uri>
) {
    val file = java.io.File(context.cacheDir, "camera/capture.jpg").apply { parentFile?.mkdirs() }
    val uri = androidx.core.content.FileProvider.getUriForFile(
        context, context.packageName + ".fileprovider", file
    )
    pending.value = uri
    launcher.launch(uri)
}
