package org.bxkr.octodiary.screens.navsections.profile.meal

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.SetMeal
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.R
import org.bxkr.octodiary.modalDialogStateLive
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import org.bxkr.octodiary.ui.cosmic.CosmicWaterBackdrop
import org.bxkr.octodiary.ui.cosmic.DraggableLiquidGlassBar
import org.bxkr.octodiary.ui.cosmic.KineticLetterText
import org.bxkr.octodiary.ui.cosmic.LiquidGlassIconButton
import org.bxkr.octodiary.ui.theme.enterTransition
import org.bxkr.octodiary.ui.theme.enterTransition1
import org.bxkr.octodiary.ui.theme.enterTransition2
import org.bxkr.octodiary.ui.theme.exitTransition
import org.bxkr.octodiary.ui.theme.exitTransition1
import org.bxkr.octodiary.ui.theme.exitTransition2
import org.bxkr.octodiary.watch.WatchFullScreenModal
import java.util.Locale

@Composable
fun MealDialog(
    onDismiss: () -> Unit = { modalDialogStateLive.postValue(false) },
) {
    val metrics = LocalAdaptiveMetrics.current
    val balanceLabel = remember(DataService.hasMealBalance, DataService.mealBalance, DataService.dataVersion.intValue) {
        if (!DataService.hasMealBalance) null else {
            val kopeks = DataService.mealBalance.balance.toLong()
            if (kopeks % 100L == 0L) "${kopeks / 100L} ₽"
            else String.format(Locale.US, "%.2f ₽", kopeks / 100.0)
        }
    }

    if (metrics.isWatch) {
        WatchFullScreenModal(
            title = stringResource(R.string.meal),
            onDismiss = onDismiss
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        top = metrics.roundTopPadding + 4.dp,
                        bottom = metrics.roundBottomPadding,
                        start = 6.dp,
                        end = 6.dp
                    )
            ) {
                Meal(balanceLabel = balanceLabel, compact = true)
            }
        }
        return
    }

    Dialog(
        properties = DialogProperties(usePlatformDefaultWidth = false),
        onDismissRequest = onDismiss
    ) {
        CosmicWaterBackdrop {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LiquidGlassIconButton(onClick = onDismiss) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                stringResource(R.string.back),
                                Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        KineticLetterText(
                            text = stringResource(R.string.meal),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    if (!balanceLabel.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xFF111111))
                                .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(50))
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = balanceLabel,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color.White
                            )
                        }
                    }
                }
                Meal(balanceLabel = null, compact = false)
            }
        }
    }
}

enum class MealScreens {
    CurrentMenu,
    DiningHistory
}

@Composable
private fun Meal(
    balanceLabel: String?,
    compact: Boolean,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        var isMainScreen by remember { mutableStateOf(true) }
        var currentMenuItemScreen by remember { mutableStateOf<@Composable () -> Unit>({}) }
        var currentTitle by remember { mutableStateOf("") }
        var currentScreen by remember { mutableStateOf(MealScreens.CurrentMenu) }

        if (compact && !balanceLabel.isNullOrBlank()) {
            Text(
                text = "Баланс: $balanceLabel",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = Color.White.copy(alpha = 0.78f),
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 4.dp)
            )
        }

        val tabs = MealScreens.values()
        DraggableLiquidGlassBar(
            itemCount = tabs.size,
            selectedIndex = currentScreen.ordinal,
            onSelect = { idx ->
                tabs.getOrNull(idx)?.let {
                    currentScreen = it
                    isMainScreen = true
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compact) 8.dp else 16.dp, vertical = 4.dp),
            barHeight = if (compact) 32.dp else 42.dp,
            cornerRadius = if (compact) 16.dp else 21.dp
        ) { idx, isSelected, _ ->
            val scr = tabs[idx]
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (scr == MealScreens.CurrentMenu) Icons.Rounded.SetMeal else Icons.Rounded.History,
                    contentDescription = null,
                    tint = if (isSelected) Color.White else Color.White.copy(alpha = 0.56f),
                    modifier = Modifier.size(if (compact) 13.dp else 16.dp)
                )
                Spacer(Modifier.width(if (compact) 4.dp else 6.dp))
                Text(
                    text = stringResource(
                        if (scr == MealScreens.CurrentMenu) R.string.meal_dining_menu else R.string.food_history
                    ),
                    style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.58f),
                    maxLines = 1
                )
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            Column(Modifier.fillMaxSize()) {
                AnimatedVisibility(
                    isMainScreen, enter = enterTransition2, exit = exitTransition2
                ) {
                    Crossfade(
                        currentScreen,
                        label = "meal_screens_anim"
                    ) { screen ->
                        when (screen) {
                            MealScreens.CurrentMenu -> CurrentMenu {
                                isMainScreen = false
                                currentTitle = it.name + " - " + it.humanPrice
                                currentMenuItemScreen = {
                                    MenuItem(
                                        it, enterTransition, exitTransition
                                    )
                                }
                            }

                            MealScreens.DiningHistory -> DiningHistory()
                        }
                    }
                }
            }
            Column(Modifier.fillMaxSize()) {
                AnimatedVisibility(
                    visible = !isMainScreen,
                    enter = enterTransition1,
                    exit = exitTransition1
                ) {
                    MenuItemLayout(title = currentTitle, screen = currentMenuItemScreen) {
                        isMainScreen = true
                        currentMenuItemScreen = {}
                        currentTitle = ""
                    }
                }
            }
        }
    }
}
