package org.bxkr.octodiary.screens.navsections.profile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.R
import org.bxkr.octodiary.models.persondata.Document
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import org.bxkr.octodiary.ui.cosmic.LiquidGlassCard
import org.bxkr.octodiary.ui.theme.enterTransition
import org.bxkr.octodiary.ui.theme.exitTransition
import org.bxkr.octodiary.watch.watchRotaryLazyScroll

@Composable
fun Documents() {
    if (!DataService.hasPersonData) return
    val metrics = LocalAdaptiveMetrics.current
    val clipboardManager = LocalClipboardManager.current
    val listState = rememberLazyListState()
    val snils = if (DataService.hasProfile) {
        (DataService.profile.children.getOrNull(DataService.currentProfile)
            ?: DataService.profile.children.firstOrNull())?.snils
    } else null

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
            Text(
                text = stringResource(R.string.documents),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
        if (!snils.isNullOrBlank()) {
            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(14.dp),
                    onClick = { clipboardManager.setText(AnnotatedString(snils)) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.snils_t),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.65f)
                        )
                        Text(
                            text = snils,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = Color.White
                        )
                    }
                }
            }
        }
        items(DataService.personData.documents) { doc ->
            DocumentCard(document = doc)
        }
    }
}

@Composable
fun DocumentCard(document: Document) {
    var isExpanded by remember { mutableStateOf(false) }
    var rotation by remember { mutableFloatStateOf(0f) }
    val rotationAnim by animateFloatAsState(
        targetValue = rotation,
        animationSpec = tween(350),
        label = "rotate_anim"
    )

    val clipboardManager = LocalClipboardManager.current
    val copy: (String) -> Unit = remember {
        { clipboardManager.setText(AnnotatedString(it)) }
    }

    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(14.dp),
        onClick = {
            isExpanded = !isExpanded
            rotation += 180f
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = document.documentType.name,
                modifier = Modifier.weight(1f),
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
                    modifier = Modifier.rotate(rotationAnim),
                    tint = Color.White
                )
            }
        }
        AnimatedVisibility(
            visible = isExpanded,
            exit = exitTransition,
            enter = enterTransition
        ) {
            Column(
                modifier = Modifier
                    .padding(top = 10.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                document.displayData.forEach {
                    if (it.value != null) {
                        NameAndValueText(stringResource(it.key), it.value!!) { copy(it.value!!) }
                    }
                }
            }
        }
    }
}
