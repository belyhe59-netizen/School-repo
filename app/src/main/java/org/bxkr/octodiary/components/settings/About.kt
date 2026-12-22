package org.bxkr.octodiary.components.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import org.bxkr.octodiary.BuildConfig
import org.bxkr.octodiary.R
import org.bxkr.octodiary.components.ChangelogDialog
import org.bxkr.octodiary.components.UpdateStatusCard
import org.bxkr.octodiary.openUri
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import org.bxkr.octodiary.ui.cosmic.KineticLetterText
import org.bxkr.octodiary.ui.cosmic.LiquidGlassCard
import org.bxkr.octodiary.ui.cosmic.OrganicAppear
import org.bxkr.octodiary.ui.theme.amoled.LocalAmoledGlow
import org.bxkr.octodiary.updater.AppUpdater

@Composable
fun About() {
    var isChangelogDialogShown by remember { mutableStateOf(false) }
    val glow = LocalAmoledGlow.current
    val context = LocalContext.current
    val metrics = LocalAdaptiveMetrics.current
    val isWatchMode = BuildConfig.IS_WATCH_BUILD || metrics.isWatch
    val pad = if (isWatchMode) 10.dp else 16.dp

    Column(Modifier.padding(pad), verticalArrangement = Arrangement.spacedBy(if (isWatchMode) 10.dp else 12.dp)) {
        OrganicAppear(visible = true, index = 0) {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentGlow = glow.primaryGlow
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (isWatchMode) 42.dp else 64.dp)
                            .clip(CircleShape)
                            .border(
                                width = 1.dp,
                                brush = Brush.verticalGradient(
                                    listOf(
                                        Color.White.copy(alpha = 0.40f),
                                        glow.waterSurface.copy(alpha = 0.25f)
                                    )
                                ),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_app_crest_round),
                            contentDescription = stringResource(R.string.app_name),
                            modifier = Modifier
                                .size(if (isWatchMode) 34.dp else 54.dp)
                                .clip(CircleShape)
                        )
                    }
                    Column(Modifier.padding(start = if (isWatchMode) 12.dp else 16.dp)) {
                        KineticLetterText(
                            text = stringResource(id = R.string.app_name),
                            style = if (isWatchMode) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                "v${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                            if (!isWatchMode) {
                                Text(
                                    stringResource(R.string.changes_label),
                                    Modifier.clickable { isChangelogDialogShown = true },
                                    textDecoration = TextDecoration.Underline,
                                    color = glow.waterSurface,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    "GitHub",
                                    Modifier.clickable { context.openUri(AppUpdater.repoHtmlUrl) },
                                    textDecoration = TextDecoration.Underline,
                                    color = glow.primaryGlow,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        }

        if (isWatchMode) {
            OrganicAppear(visible = true, index = 1) {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentGlow = glow.waterSurface
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Watch,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier
                                .padding(end = 10.dp)
                                .size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Wear OS · Smart Watch Edition",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Сборка для круглых AMOLED-часов (Xiaomi Watch 2 и др.): циферблат урока, калькулятор балла, 3D-планеты с зумом коронкой и Wi-Fi сопряжение без навязчивых автообновлений.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.78f)
                            )
                        }
                    }
                }
            }
        } else {
            OrganicAppear(visible = true, index = 1) {
                UpdateStatusCard()
            }
        }

        OrganicAppear(visible = true, index = 2) {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentGlow = glow.secondaryGlow
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = glow.secondaryGlow,
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .size(if (isWatchMode) 20.dp else 24.dp)
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.privacy_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.privacy_summary),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.80f)
                        )
                    }
                }
            }
        }
    }

    if (!isWatchMode) {
        AnimatedVisibility(isChangelogDialogShown) {
            ChangelogDialog { isChangelogDialogShown = false }
        }
    }
}
