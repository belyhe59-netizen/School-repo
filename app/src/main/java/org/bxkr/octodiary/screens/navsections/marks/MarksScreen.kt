package org.bxkr.octodiary.screens.navsections.marks

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.MutableLiveData
import org.bxkr.octodiary.CustomizationPrefs
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.LocalAppCustomization
import org.bxkr.octodiary.MarksViewMode
import org.bxkr.octodiary.contentDependentActionIconLive
import org.bxkr.octodiary.showFilterLive
import org.bxkr.octodiary.ui.cosmic.DraggableLiquidGlassBar
import org.bxkr.octodiary.ui.cosmic.LiquidGlassPill
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics

val scrollToSubjectIdLive = MutableLiveData<Long?>(null)

@Composable
fun MarksScreen() {
    val scrollToSubjectId by scrollToSubjectIdLive.observeAsState()
    LaunchedEffect(Unit) {
        showFilterLive.postValue(true)
        contentDependentActionIconLive.postValue(Icons.AutoMirrored.Rounded.Sort)
    }
    var currentTab by remember {
        mutableStateOf(
            if (scrollToSubjectId != null) MarksScreenTab.BySubject else MarksScreenTab.ByDate
        )
    }
    LaunchedEffect(scrollToSubjectId) {
        if (scrollToSubjectId != null) {
            currentTab = MarksScreenTab.BySubject
        }
    }
    val watchMetrics = LocalAdaptiveMetrics.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = if (watchMetrics.isWatch) watchMetrics.roundTopPadding + 2.dp else 0.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (DataService.marksSubject.isNotEmpty()) {
            val tabs = MarksScreenTab.values()
            DraggableLiquidGlassBar(
                itemCount = tabs.size,
                selectedIndex = currentTab.ordinal,
                onSelect = { idx ->
                    tabs.getOrNull(idx)?.let { currentTab = it }
                },
                modifier = if (watchMetrics.isWatch) {
                    Modifier
                        .widthIn(max = 156.dp)
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                } else {
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                },
                barHeight = if (watchMetrics.isWatch) 30.dp else 44.dp,
                cornerRadius = if (watchMetrics.isWatch) 15.dp else 22.dp
            ) { idx, isSelected, _ ->
                val tab = tabs[idx]
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = if (watchMetrics.isWatch) 2.dp else 4.dp)
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = stringResource(tab.title),
                        tint = if (isSelected) Color.White else Color.White.copy(alpha = 0.56f),
                        modifier = Modifier.size(if (watchMetrics.isWatch) 13.dp else 16.dp)
                    )
                    if (!watchMetrics.isWatch) {
                        Spacer(Modifier.width(5.dp))
                        val tabLabel = when (tab) {
                            MarksScreenTab.ByDate -> "Обзор"
                            MarksScreenTab.BySubject -> stringResource(id = tab.title)
                            MarksScreenTab.Finals -> stringResource(id = tab.title)
                        }
                        Text(
                            text = tabLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.58f),
                            maxLines = 1
                        )
                    }
                }
            }
        }
        val marksViewMode = LocalAppCustomization.current.marksViewMode
        AnimatedContent(
            targetState = currentTab,
            transitionSpec = {
                fadeIn(tween(220)) togetherWith fadeOut(tween(160))
            },
            label = "marks_tab_anim"
        ) { tab ->
            when (tab) {
                MarksScreenTab.ByDate -> {
                    when (marksViewMode) {
                        MarksViewMode.SOLAR_3D, MarksViewMode.CUSTOM -> CosmicSolarMarks(
                            onOpenSubjectTab = { subjectId ->
                                scrollToSubjectIdLive.value = subjectId
                                currentTab = MarksScreenTab.BySubject
                            }
                        )
                        MarksViewMode.LIST -> MarksByDate()
                    }
                }
                MarksScreenTab.BySubject -> MarksBySubject(scrollToSubjectId)
                MarksScreenTab.Finals -> FinalsScreen(
                    onOpenSubject = { subjectId ->
                        scrollToSubjectIdLive.value = subjectId
                        currentTab = MarksScreenTab.BySubject
                    }
                )
            }
        }
    }
}
