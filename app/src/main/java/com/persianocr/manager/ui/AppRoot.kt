package com.persianocr.manager.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.persianocr.manager.ocr.OcrResult
import com.persianocr.manager.ocr.OcrViewModel
import com.persianocr.manager.ui.screens.HomeScreen
import com.persianocr.manager.util.OcrText
import com.persianocr.manager.ui.screens.ModelsScreen
import com.persianocr.manager.ui.screens.SettingsScreen
import com.persianocr.manager.ui.theme.PersianOcrTheme
import kotlinx.coroutines.delay

@Composable
fun AppRoot(vm: OcrViewModel = viewModel()) {
    val settings by vm.settings.collectAsState()
    val result by vm.result.collectAsState()
    val toast by vm.toast.collectAsState()

    val dark = when (settings.theme) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }

    PersianOcrTheme(darkTheme = dark) {
        var screen by remember { mutableStateOf(0) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            Scaffold(
                containerColor = Color.Transparent,
                bottomBar = { AppBottomBar(current = screen, onSelect = { screen = it }) }
            ) { padding ->
                Box(modifier = Modifier.padding(padding)) {
                    when (screen) {
                        0 -> HomeScreen(vm, onOpenSettings = { screen = 2 })
                        1 -> ModelsScreen(vm)
                        else -> SettingsScreen(vm)
                    }
                }
            }

            result?.let { current ->
                ResultOverlay(result = current, onDismiss = { vm.clearResult() })
            }

            toast?.let { message ->
                LaunchedEffect(message) {
                    delay(1800)
                    vm.consumeToast()
                }
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(bottom = 100.dp)
                    ) {
                        Text(
                            text = message,
                            color = MaterialTheme.colorScheme.surface,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppBottomBar(current: Int, onSelect: (Int) -> Unit) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp
    ) {
        NavigationBarItem(
            selected = current == 0,
            onClick = { onSelect(0) },
            icon = { Icon(Icons.Rounded.Home, contentDescription = null) },
            label = { Text("خانه") }
        )
        NavigationBarItem(
            selected = current == 1,
            onClick = { onSelect(1) },
            icon = { Icon(Icons.Rounded.Layers, contentDescription = null) },
            label = { Text("مدل‌ها") }
        )
        NavigationBarItem(
            selected = current == 2,
            onClick = { onSelect(2) },
            icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
            label = { Text("تنظیمات") }
        )
    }
}

@Composable
private fun ResultOverlay(result: OcrResult, onDismiss: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .pointerInput(Unit) {
                detectTapGestures { onDismiss() }
            },
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectTapGestures { }
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(44.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(MaterialTheme.colorScheme.outline)
                        .align(Alignment.CenterHorizontally)
                )
                Spacer(Modifier.height(14.dp))
                Text("متن استخراج‌شده", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                Text(
                    text = OcrText.normalize(result.text).ifEmpty { "متنی یافت نشد" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (result.confidence != null) {
                        Text(
                            text = "اطمینان: ${com.persianocr.manager.util.Format.faDigits(result.confidence!!)}٪",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                        Spacer(Modifier.width(12.dp))
                    }
                    Text(
                        text = "${result.engineName} · ${com.persianocr.manager.util.Format.faDigits(result.elapsedMs.toString())} میلی‌ثانیه",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { clipboard.setText(AnnotatedString(OcrText.forShare(result.text))) }) {
                        Text("کپی متن")
                    }
                    OutlinedButton(onClick = { shareText(context, OcrText.forShare(result.text)) }) {
                        Text("اشتراک")
                    }
                    TextButton(onClick = onDismiss) {
                        Text("بستن")
                    }
                }
            }
        }
    }
}

private fun shareText(context: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "اشتراک‌گذاری متن"))
}
