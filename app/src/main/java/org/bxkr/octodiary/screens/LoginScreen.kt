package org.bxkr.octodiary.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import org.bxkr.octodiary.federal.FederalScreen
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.bxkr.octodiary.Diary
import org.bxkr.octodiary.LocalAppCustomization
import org.bxkr.octodiary.R
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import org.bxkr.octodiary.ui.cosmic.DraggableLiquidGlassBar
import org.bxkr.octodiary.ui.cosmic.LiquidGlassCard
import org.bxkr.octodiary.ui.cosmic.LiquidGlassDivider
import org.bxkr.octodiary.ui.cosmic.LiquidGlassPrimaryButton
import org.bxkr.octodiary.ui.cosmic.LumMood
import org.bxkr.octodiary.ui.cosmic.MascotLum
import org.bxkr.octodiary.ui.theme.OctoDiaryTheme
import org.bxkr.octodiary.watch.WatchLoginScreen

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LoginScreen(
    modifier: Modifier = Modifier,
) {
    if (LocalAdaptiveMetrics.current.isWatch) {
        WatchLoginScreen(modifier = modifier)
        return
    }
    var federalMode by remember { mutableStateOf(false) }
    if (federalMode) {
        FederalScreen(onBack = { federalMode = false })
        return
    }
    val diaries = remember { Diary.values() }
    val pagerState = rememberPagerState { diaries.size }
    val coroutineScope = rememberCoroutineScope()
    val showMascot = LocalAppCustomization.current.showMascot

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(8.dp))
        DraggableLiquidGlassBar(
            itemCount = diaries.size,
            selectedIndex = pagerState.currentPage,
            onSelect = { idx ->
                coroutineScope.launch {
                    pagerState.animateScrollToPage(idx)
                }
            },
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth(),
            barHeight = 44.dp,
            cornerRadius = 22.dp
        ) { idx, isSelected, lensProximity ->
            val diary = diaries[idx]
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 8.dp)
            ) {
                Icon(
                    diary.icon,
                    stringResource(diary.title),
                    modifier = Modifier.size(16.dp),
                    tint = Color.White.copy(alpha = 0.56f + 0.44f * lensProximity)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(id = diary.title),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = Color.White.copy(alpha = 0.56f + 0.44f * lensProximity),
                    maxLines = 1
                )
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 460.dp)
                .fillMaxWidth()
        ) { page ->
            val diary = diaries[page]
            val context = LocalContext.current
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 16.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (showMascot) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0C0C0C))
                            .border(1.dp, Color(0xFF262626), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        MascotLum(mood = LumMood.IDLE, size = 68.dp)
                    }
                }

                Spacer(Modifier.height(16.dp))

                Text(
                    text = stringResource(id = diary.title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text = stringResource(R.string.privacy_title),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF888888),
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(24.dp))

                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LiquidGlassPrimaryButton(
                        text = stringResource(id = diary.primaryLogInLabel),
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { diary.primaryLogInFunction(context) },
                        leadingIcon = {
                            DiaryIcon(diary)
                        }
                    )

                    Spacer(Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.weight(1f)) { LiquidGlassDivider() }
                        Text(
                            text = stringResource(id = R.string.or),
                            color = Color.White.copy(alpha = 0.48f),
                            modifier = Modifier.padding(horizontal = 12.dp),
                            style = MaterialTheme.typography.labelMedium
                        )
                        Box(Modifier.weight(1f)) { LiquidGlassDivider() }
                    }

                    Spacer(Modifier.height(14.dp))

                    diary.alternativeLogIn(Modifier.fillMaxWidth())
                }
            }
        }

        TextButton(
            onClick = { federalMode = true },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = stringResource(R.string.federal_open),
                color = Color.White.copy(alpha = 0.72f),
                style = MaterialTheme.typography.labelLarge,
            )
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun DiaryIcon(diary: Diary) {
    when (diary) {
        Diary.MES -> {
            Image(
                painter = painterResource(R.drawable.ic_mos_ru),
                contentDescription = stringResource(id = R.string.log_in),
                modifier = Modifier
                    .padding(end = 8.dp)
                    .size(16.dp)
            )
        }
        else -> {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = stringResource(id = R.string.log_in),
                modifier = Modifier
                    .padding(end = 8.dp)
                    .size(17.dp)
            )
        }
    }
}

@Preview
@Composable
fun LoginPreview() {
    OctoDiaryTheme {
        Surface(color = Color.Black) {
            LoginScreen()
        }
    }
}
