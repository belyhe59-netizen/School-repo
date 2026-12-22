package org.bxkr.octodiary.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import org.bxkr.octodiary.BuildConfig
import org.bxkr.octodiary.R
import org.bxkr.octodiary.ui.cosmic.LiquidGlassButton
import org.bxkr.octodiary.ui.cosmic.LiquidGlassCard
import org.bxkr.octodiary.ui.cosmic.LiquidGlassPrimaryButton
import org.bxkr.octodiary.ui.cosmic.LiquidGlassSurface
import org.bxkr.octodiary.ui.theme.amoled.LocalAmoledGlow
import org.bxkr.octodiary.updater.AppUpdater
import org.bxkr.octodiary.updater.UpdateState
import java.util.Locale

private fun formatMegabytes(bytes: Long): String {
    if (bytes <= 0L) return ""
    val mb = bytes / (1024f * 1024f)
    return String.format(Locale.US, "%.1f МБ", mb)
}

@Composable
fun UpdateDialog() {
    val visible by AppUpdater.dialogVisible.collectAsState()
    if (!visible) return

    val state by AppUpdater.state.collectAsState()
    val context = LocalContext.current
    val glow = LocalAmoledGlow.current

    Dialog(onDismissRequest = {
        if (state !is UpdateState.Downloading) AppUpdater.dismissDialog()
    }) {
        LiquidGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            accentGlow = glow.primaryGlow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = glow.waterSurface,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = "Обновление приложения",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                }

                Spacer(Modifier.height(14.dp))

                when (val s = state) {
                    UpdateState.Idle, UpdateState.Checking -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = glow.primaryGlow,
                                strokeWidth = 2.5.dp
                            )
                            Text(
                                text = "Проверяем релизы на GitHub…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }

                    UpdateState.UpToDate -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "Установлена актуальная версия ${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        LiquidGlassButton(
                            text = stringResource(R.string.close),
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { AppUpdater.dismissDialog() }
                        )
                    }

                    is UpdateState.Available -> {
                        val sizeText = formatMegabytes(s.release.apkSizeBytes)
                        Text(
                            text = "Доступна новая версия ${s.release.versionName}" +
                                if (sizeText.isNotEmpty()) " ($sizeText)" else "",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = glow.waterSurface
                        )
                        if (s.release.changelog.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = s.release.changelog,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.80f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(110.dp)
                                    .verticalScroll(rememberScrollState())
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        LiquidGlassPrimaryButton(
                            text = "Скачать и установить",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { AppUpdater.downloadAndInstall(context, s.release) },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Download,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .padding(end = 6.dp)
                                        .size(18.dp)
                                )
                            }
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { AppUpdater.dismissDialog() }) {
                                Text("Позже", color = Color.White.copy(alpha = 0.65f))
                            }
                        }
                    }

                    is UpdateState.Downloading -> {
                        Text(
                            text = "Загрузка APK: ${(s.progress * 100).toInt()}%",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White
                        )
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { s.progress.coerceIn(0.02f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp),
                            color = glow.waterSurface,
                            trackColor = Color.White.copy(alpha = 0.12f)
                        )
                        val downloadedMb = formatMegabytes(s.downloadedBytes)
                        val totalMb = formatMegabytes(s.totalBytes)
                        if (totalMb.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "$downloadedMb / $totalMb",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.65f)
                            )
                        }
                    }

                    is UpdateState.ReadyToInstall -> {
                        Text(
                            text = "Обновление ${s.release.versionName} загружено и готово к установке. Если Android попросит разрешение на установку из этого источника — разрешите и нажмите ещё раз.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        Spacer(Modifier.height(16.dp))
                        LiquidGlassPrimaryButton(
                            text = "Установить APK",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { AppUpdater.installApkFile(context, s.apkFile) }
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { AppUpdater.dismissDialog() }) {
                                Text(stringResource(R.string.close), color = Color.White.copy(alpha = 0.65f))
                            }
                        }
                    }

                    is UpdateState.Error -> {
                        Text(
                            text = s.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LiquidGlassButton(
                                text = stringResource(R.string.close),
                                modifier = Modifier.weight(1f),
                                onClick = { AppUpdater.dismissDialog() }
                            )
                            LiquidGlassPrimaryButton(
                                text = stringResource(R.string.try_again),
                                modifier = Modifier.weight(1f),
                                onClick = { AppUpdater.checkForUpdates(manual = true) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UpdateStatusCard(modifier: Modifier = Modifier) {
    val state by AppUpdater.state.collectAsState()
    val context = LocalContext.current
    val glow = LocalAmoledGlow.current

    LiquidGlassCard(
        modifier = modifier.fillMaxWidth(),
        accentGlow = glow.waterSurface
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = null,
                    tint = glow.waterSurface,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Автообновление GitHub",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    val subtitle = when (val s = state) {
                        UpdateState.Checking -> "Проверка релизов…"
                        UpdateState.UpToDate -> "Актуальная версия ${BuildConfig.VERSION_NAME}"
                        is UpdateState.Available -> "Доступна версия ${s.release.versionName}"
                        is UpdateState.Downloading -> "Скачивание ${(s.progress * 100).toInt()}%"
                        is UpdateState.ReadyToInstall -> "Готово к установке ${s.release.versionName}"
                        is UpdateState.Error -> s.message
                        UpdateState.Idle -> BuildConfig.GITHUB_REPO
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.68f)
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        when (val s = state) {
            is UpdateState.Available -> {
                LiquidGlassPrimaryButton(
                    text = "Обновить до ${s.release.versionName}",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { AppUpdater.downloadAndInstall(context, s.release) }
                )
            }
            is UpdateState.ReadyToInstall -> {
                LiquidGlassPrimaryButton(
                    text = "Установить APK",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { AppUpdater.installApkFile(context, s.apkFile) }
                )
            }
            else -> {
                LiquidGlassButton(
                    text = if (s is UpdateState.Checking) "Проверяем…" else "Проверить обновления",
                    enabled = s !is UpdateState.Checking && s !is UpdateState.Downloading,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { AppUpdater.checkForUpdates(manual = true) }
                )
            }
        }
    }
}
