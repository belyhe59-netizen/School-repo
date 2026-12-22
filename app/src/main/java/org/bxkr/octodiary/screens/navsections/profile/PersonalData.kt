package org.bxkr.octodiary.screens.navsections.profile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.R
import org.bxkr.octodiary.formatToHumanDate
import org.bxkr.octodiary.fullName
import org.bxkr.octodiary.parseFromDayOrNull
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import org.bxkr.octodiary.ui.cosmic.LiquidGlassCard
import org.bxkr.octodiary.watch.watchRotaryLazyScroll

@Composable
fun PersonalData() {
    if (!DataService.hasProfile) return
    val child = DataService.profile.children.getOrNull(DataService.currentProfile)
        ?: DataService.profile.children.firstOrNull()
        ?: return
    val metrics = LocalAdaptiveMetrics.current
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val listState = rememberLazyListState()

    var snilsShown by remember { mutableStateOf(false) }
    var snilsCopied by remember { mutableStateOf(false) }
    var representativesExpanded by remember { mutableStateOf(true) }
    var rotation by remember { mutableFloatStateOf(180f) }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (metrics.isWatch) Modifier.watchRotaryLazyScroll(listState) else Modifier),
        contentPadding = PaddingValues(
            start = if (metrics.isWatch) 10.dp else 16.dp,
            end = if (metrics.isWatch) 10.dp else 16.dp,
            top = if (metrics.isWatch) metrics.roundTopPadding + 4.dp else 16.dp,
            bottom = if (metrics.isWatch) metrics.roundBottomPadding + 8.dp else 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = fullName(child.lastName, child.firstName, child.middleName),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    val birthFormatted = child.birthDate.parseFromDayOrNull()?.formatToHumanDate() ?: child.birthDate
                    Text(
                        text = stringResource(R.string.birth_date_t, birthFormatted),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                    val safeSnils = child.snils?.takeIf { it.isNotBlank() }
                    if (safeSnils != null) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.snils_t),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.65f)
                            )
                            AnimatedVisibility(!snilsShown) {
                                Text(
                                    text = stringResource(R.string.show),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    modifier = Modifier.clickable {
                                        if (!snilsCopied) {
                                            clipboardManager.setText(AnnotatedString(safeSnils))
                                            snilsCopied = true
                                        }
                                        snilsShown = true
                                    }
                                )
                            }
                            AnimatedVisibility(snilsShown) {
                                Text(
                                    text = safeSnils,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White,
                                    modifier = Modifier.clickable {
                                        clipboardManager.setText(AnnotatedString(safeSnils))
                                        snilsShown = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (child.representatives.isNotEmpty()) {
            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(14.dp),
                    onClick = {
                        representativesExpanded = !representativesExpanded
                        rotation += 180f
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${stringResource(R.string.representatives)} (${child.representatives.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF141414))
                                .border(0.75.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.ArrowDropDown,
                                stringResource(R.string.expand),
                                modifier = Modifier.rotate(
                                    animateFloatAsState(
                                        targetValue = rotation,
                                        animationSpec = tween(350),
                                        label = "rotate_anim"
                                    ).value
                                ),
                                tint = Color.White
                            )
                        }
                    }
                }
            }
            if (representativesExpanded) {
                items(child.representatives) { rep ->
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = fullName(rep.lastName, rep.firstName, rep.middleName),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium,
                                color = Color.White
                            )
                            val safePhone = rep.phone?.takeIf { p -> p.isNotBlank() }
                            if (safePhone != null) {
                                Text(
                                    text = stringResource(R.string.phone_t, safePhone),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.72f),
                                    modifier = Modifier.clickable {
                                        clipboardManager.setText(
                                            AnnotatedString(
                                                context.getString(R.string.phone_minimized_t, safePhone)
                                            )
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
