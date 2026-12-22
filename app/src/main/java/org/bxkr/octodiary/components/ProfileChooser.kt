package org.bxkr.octodiary.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import org.bxkr.octodiary.watch.watchRotaryScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.R
import org.bxkr.octodiary.audio.CosmicSound
import org.bxkr.octodiary.formatToHumanDate
import org.bxkr.octodiary.fullName
import org.bxkr.octodiary.isDemo
import org.bxkr.octodiary.modalDialogStateLive
import org.bxkr.octodiary.network.interfaces.SecondaryAPI
import org.bxkr.octodiary.parseFromDayOrNull
import org.bxkr.octodiary.screens.navsections.profile.meal.resetMenuState
import org.bxkr.octodiary.screens.navsections.profile.resetWalletState
import org.bxkr.octodiary.ui.cosmic.KineticLetterText
import org.bxkr.octodiary.ui.cosmic.LiquidGlassCard
import org.bxkr.octodiary.ui.theme.amoled.LocalAmoledGlow

@OptIn(ExperimentalGlideComposeApi::class)
@Composable
fun ProfileChooser() {
    val glow = LocalAmoledGlow.current
    val metrics = LocalAdaptiveMetrics.current
    val scroll = rememberScrollState()
    Column(
        Modifier
            .then(if (metrics.isWatch) Modifier.watchRotaryScroll(scroll) else Modifier)
            .verticalScroll(scroll)
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)
    ) {
        KineticLetterText(
            text = stringResource(id = R.string.choose_context_profile),
            modifier = Modifier.padding(bottom = 14.dp),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        val context = LocalContext.current
        val children = if (DataService.hasProfile) DataService.profile.children else emptyList()
        children.forEachIndexed { index, it ->
            val selected = DataService.currentProfile == index
            LiquidGlassCard(
                modifier = Modifier
                    .padding(bottom = 12.dp)
                    .fillMaxWidth(),
                accentGlow = if (selected) glow.waterSurface else glow.glassBorderDim,
                sound = CosmicSound.WaterDrop,
                contentPadding = PaddingValues(14.dp),
                onClick = {
                    modalDialogStateLive.postValue(false)
                    if (DataService.currentProfile != index) {
                        DataService.currentProfile = index
                        DataService.contractId = null
                        resetWalletState()
                        resetMenuState()
                        if (!context.isDemo) {
                            DataService.loadedEverything.value = false
                            DataService.loadingStarted = false
                            DataService.updateAll(context)
                        }
                    }
                }
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlideImage(
                        model = SecondaryAPI.getAvatarUrl(DataService.subsystem, it.contingentGuid),
                        contentDescription = stringResource(id = R.string.image),
                        modifier = Modifier
                            .padding(end = 14.dp)
                            .size(44.dp)
                            .clip(CircleShape)
                    )
                    Column {
                        Text(
                            fullName(it.lastName, it.firstName, it.middleName),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                        Text(
                            it.birthDate.parseFromDayOrNull()?.formatToHumanDate() ?: it.birthDate,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                    }
                }
            }
        }
    }
}