package org.bxkr.octodiary.screens.navsections.profile

import android.annotation.SuppressLint
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Wallet
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.MutableLiveData
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.Diary
import org.bxkr.octodiary.FeaturePrefs
import org.bxkr.octodiary.NavSection
import org.bxkr.octodiary.R
import org.bxkr.octodiary.audio.CosmicSound
import org.bxkr.octodiary.baseEnqueueOrNull
import org.bxkr.octodiary.domain.GradeRadarEngine
import org.bxkr.octodiary.fullName
import org.bxkr.octodiary.launchPickerLive
import org.bxkr.octodiary.launchUrlLive
import org.bxkr.octodiary.modalBottomSheetContentLive
import org.bxkr.octodiary.modalBottomSheetStateLive
import org.bxkr.octodiary.modalDialogContentLive
import org.bxkr.octodiary.modalDialogStateLive
import org.bxkr.octodiary.models.profile.Children
import org.bxkr.octodiary.navControllerLive
import org.bxkr.octodiary.navigateToNavSection
import org.bxkr.octodiary.network.NetworkService
import org.bxkr.octodiary.screens.navsections.dashboard.RankingList
import org.bxkr.octodiary.screens.navsections.dashboard.VisitsList
import org.bxkr.octodiary.screens.navsections.marks.FinalsScreen
import org.bxkr.octodiary.screens.navsections.profile.meal.MealDialog
import org.bxkr.octodiary.showFilterLive
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import org.bxkr.octodiary.ui.cosmic.KineticLetterText
import org.bxkr.octodiary.ui.cosmic.LiquidGlassCard
import org.bxkr.octodiary.ui.cosmic.LiquidGlassPill
import org.bxkr.octodiary.ui.cosmic.OrganicAppear
import org.bxkr.octodiary.ui.theme.amoled.LocalAmoledGlow
import org.bxkr.octodiary.watch.watchRotaryScroll
import java.util.Locale

val avatarTriggerLive = MutableLiveData(false)
val avatarLoadingLive = MutableLiveData(false)

@Composable
fun ProfileScreen2() {
    if (!DataService.hasProfile) return
    val child = DataService.profile.children.getOrNull(DataService.currentProfile)
        ?: DataService.profile.children.firstOrNull()
        ?: return
    val watchMetrics = LocalAdaptiveMetrics.current
    val scrollState = rememberScrollState()
    var showMealOverlay by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .then(if (watchMetrics.isWatch) Modifier.watchRotaryScroll(scrollState) else Modifier)
            .verticalScroll(scrollState)
            .padding(
                top = if (watchMetrics.isWatch) watchMetrics.roundTopPadding + 4.dp else 0.dp,
                bottom = if (watchMetrics.isWatch) watchMetrics.roundBottomPadding + 10.dp else 110.dp
            )
    ) {
        ShortProfileInfo(child)
        QuickProfileStatsRow(child)
        Cards(onOpenMeal = {
            if (DataService.subsystem == Diary.MES) {
                showMealOverlay = true
            } else {
                launchUrlLive.postValue(Uri.parse(NetworkService.MySchoolAPIConfig.FOOD_URI))
            }
        })
    }

    if (showMealOverlay) {
        MealDialog(onDismiss = { showMealOverlay = false })
    }
}

@SuppressLint("UnusedContentLambdaTargetStateParameter")
@OptIn(ExperimentalGlideComposeApi::class)
@Composable
private fun ShortProfileInfo(child: Children) {
    val trigger = avatarTriggerLive.observeAsState()
    val glow = LocalAmoledGlow.current
    val metrics = LocalAdaptiveMetrics.current
    val isWatch = metrics.isWatch

    val onAvatarClick = {
        avatarLoadingLive.value = false
        modalDialogContentLive.value = {
            val loading by avatarLoadingLive.observeAsState(false)
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                KineticLetterText(
                    text = stringResource(R.string.avatar),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )
                Spacer(Modifier.height(16.dp))
                AnimatedVisibility(loading) {
                    Column(
                        Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = Color.White)
                    }
                }
                AnimatedVisibility(!loading) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        LiquidGlassPill(
                            selected = true,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                avatarLoadingLive.value = true
                                launchPickerLive.value?.invoke()
                            }
                        ) {
                            Text(stringResource(R.string.choose_from_gallery))
                        }
                        if (DataService.hasAvatars && DataService.avatars.isNotEmpty()) {
                            LiquidGlassPill(
                                accentGlow = MaterialTheme.colorScheme.error,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    avatarLoadingLive.value = true
                                    DataService.run {
                                        val guid = if (hasProfile) {
                                            profile.children.getOrNull(currentProfile)?.contingentGuid
                                        } else null
                                        if (guid == null) {
                                            avatarLoadingLive.postValue(false)
                                            return@run
                                        }
                                        secondaryApi.deleteAvatar(
                                            "Bearer $token",
                                            guid,
                                            avatars.first().id.toString()
                                        ).baseEnqueueOrNull(
                                            errorFunction = { _, _, _ ->
                                                avatarLoadingLive.postValue(false)
                                            },
                                            noConnectionFunction = { _, _ ->
                                                avatarLoadingLive.postValue(false)
                                            }
                                        ) {
                                            updateAvatars {
                                                avatarLoadingLive.postValue(false)
                                                modalDialogStateLive.postValue(false)
                                                avatarTriggerLive.value =
                                                    avatarTriggerLive.value?.not() ?: true
                                            }
                                        }
                                    }
                                }
                            ) {
                                Text(stringResource(R.string.delete), color = Color(0xFFE55353))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = { modalDialogStateLive.postValue(false) },
                        enabled = !loading
                    ) {
                        Text(stringResource(R.string.cancel))
                    }
                }
            }
        }
        modalDialogStateLive.postValue(true)
    }

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (isWatch) 10.dp else 14.dp, vertical = if (isWatch) 4.dp else 8.dp),
        accentGlow = glow.waterSurface,
        contentPadding = PaddingValues(if (isWatch) 10.dp else 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .padding(end = if (isWatch) 10.dp else 16.dp)
                    .size(if (isWatch) 46.dp else 76.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    if (size.minDimension <= 1f) return@Canvas
                    drawCircle(
                        brush = Brush.sweepGradient(
                            listOf(
                                Color.White.copy(alpha = 0.25f),
                                Color.White.copy(alpha = 0.65f),
                                Color.White.copy(alpha = 0.20f),
                                Color.White.copy(alpha = 0.25f)
                            )
                        ),
                        radius = size.minDimension * 0.48f,
                        style = Stroke(width = 1.8f)
                    )
                }
                val imgSize = if (isWatch) 38.dp else 64.dp
                AnimatedContent(trigger.value, label = "avatar_anim") {
                    val avatars = if (DataService.hasAvatars) DataService.avatars else emptyList()
                    if (avatars.isNotEmpty()) {
                        GlideImage(
                            avatars.first().url.let { string -> Uri.parse(string) },
                            stringResource(R.string.avatar),
                            Modifier
                                .clip(CircleShape)
                                .clickable(enabled = !isWatch) { onAvatarClick() }
                                .size(imgSize),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Image(
                            painter = painterResource(R.drawable.ic_app_crest_round),
                            contentDescription = stringResource(R.string.app_name),
                            modifier = Modifier
                                .size(imgSize)
                                .clip(CircleShape)
                                .clickable(enabled = !isWatch) { onAvatarClick() },
                            contentScale = ContentScale.Crop
                        )
                    }
                }
            }
            Column(Modifier.weight(1f)) {
                KineticLetterText(
                    text = if (isWatch) "${child.firstName} ${child.lastName}" else fullName(child.lastName, child.firstName, child.middleName),
                    style = if (isWatch) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    triggerKey = child.contingentGuid
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = child.school.shortName,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = if (isWatch) 1 else 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                LiquidGlassPill(
                    selected = true,
                    accentGlow = glow.primaryGlow,
                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 3.dp),
                    onClick = { openBottomSheet { ClassInfo() } }
                ) {
                    Text(
                        stringResource(R.string.class_t, child.className),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickProfileStatsRow(child: Children) {
    val metrics = LocalAdaptiveMetrics.current
    val dataVersion = DataService.dataVersion.intValue
    val gpa = remember(DataService.hasMarksSubject, DataService.marksSubject, dataVersion) {
        if (!DataService.hasMarksSubject) null
        else GradeRadarEngine.computeOverallGpa(DataService.marksSubject)?.let {
            String.format(Locale.US, "%.2f", it)
        }
    }
    val rank = remember(DataService.hasRanking, DataService.ranking, child.contingentGuid, dataVersion) {
        if (DataService.hasRanking) {
            DataService.ranking.firstOrNull { it.personId == child.contingentGuid }?.rank?.rankPlace
        } else null
    }
    val activeHw = remember(DataService.hasHomeworks, DataService.homeworks, dataVersion) {
        if (DataService.hasHomeworks) DataService.homeworks.count { !it.isDone } else 0
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (metrics.isWatch) 10.dp else 14.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(if (metrics.isWatch) 5.dp else 8.dp)
    ) {
        LiquidGlassCard(
            modifier = Modifier.weight(1f),
            sound = CosmicSound.CosmicChime,
            contentPadding = PaddingValues(if (metrics.isWatch) 7.dp else 10.dp),
            onClick = { openBottomSheet { PortfolioAnalyticsSheet() } }
        ) {
            Text(
                gpa ?: "—",
                style = (if (metrics.isWatch) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium).copy(
                    fontFamily = FontFamily.Monospace,
                    fontFeatureSettings = "tnum"
                ),
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
            Text(
                stringResource(R.string.overall_gpa),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.65f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (rank != null) {
            LiquidGlassCard(
                modifier = Modifier.weight(1f),
                sound = CosmicSound.StarChime,
                contentPadding = PaddingValues(if (metrics.isWatch) 7.dp else 10.dp),
                onClick = { openBottomSheet { RankingList() } }
            ) {
                Text(
                    "#$rank",
                    style = (if (metrics.isWatch) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium).copy(
                        fontFamily = FontFamily.Monospace,
                        fontFeatureSettings = "tnum"
                    ),
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
                Text(
                    stringResource(R.string.rating),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.65f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        LiquidGlassCard(
            modifier = Modifier.weight(1f),
            sound = CosmicSound.StarChime,
            contentPadding = PaddingValues(if (metrics.isWatch) 7.dp else 10.dp),
            onClick = {
                showFilterLive.postValue(true)
                navControllerLive.value?.let { navigateToNavSection(it, NavSection.Homeworks) }
            }
        ) {
            Text(
                activeHw.toString(),
                style = (if (metrics.isWatch) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium).copy(
                    fontFamily = FontFamily.Monospace,
                    fontFeatureSettings = "tnum"
                ),
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
            Text(
                stringResource(R.string.hw_status_active),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.65f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private data class BentoProfileItem(
    val titleRes: Int,
    val subtitle: String? = null,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

@Composable
private fun Cards(onOpenMeal: () -> Unit) {
    val context = LocalContext.current
    val featureConfig by FeaturePrefs.state(context).collectAsState()
    val metrics = LocalAdaptiveMetrics.current
    val dataVersion = DataService.dataVersion.intValue
    val is77 = remember(DataService.subsystem) { DataService.subsystem == Diary.MES }

    val balanceSubtitle = remember(DataService.hasMealBalance, DataService.mealBalance, dataVersion, is77) {
        if (is77 && DataService.hasMealBalance) {
            val kopeks = DataService.mealBalance.balance.toLong()
            if (kopeks % 100L == 0L) "${kopeks / 100L} ₽"
            else String.format(Locale.US, "%.2f ₽", kopeks / 100.0)
        } else null
    }

    val items = buildList<BentoProfileItem> {
        add(BentoProfileItem(R.string.personal_data, null, Icons.Rounded.Person) { openBottomSheet { PersonalData() } })
        add(BentoProfileItem(R.string.class_label, null, Icons.Rounded.Group) { openBottomSheet { ClassInfo() } })
        add(BentoProfileItem(R.string.school_and_teachers, null, Icons.Rounded.School) { openBottomSheet { School() } })
        add(BentoProfileItem(R.string.portfolio_and_analytics, null, Icons.Rounded.BarChart) { openBottomSheet { PortfolioAnalyticsSheet() } })
        if (featureConfig.showModuleVisits) {
            add(BentoProfileItem(R.string.attendance_title, null, Icons.Rounded.DirectionsWalk) { openBottomSheet { VisitsList() } })
        }
        add(BentoProfileItem(R.string.finals, null, Icons.Rounded.FactCheck) { openBottomSheet { FinalsScreen() } })
        add(BentoProfileItem(R.string.curriculum_title, null, Icons.Rounded.MenuBook) { openBottomSheet { CurriculumSheet() } })
        if (featureConfig.showModuleHolidays) {
            add(BentoProfileItem(R.string.periods_and_holidays, null, Icons.Rounded.CalendarMonth) { openBottomSheet { PeriodsAndHolidaysSheet() } })
        }
        if (featureConfig.showModuleExams && isExamsNotEmpty()) {
            add(BentoProfileItem(R.string.exam_results, null, Icons.Rounded.Grade) { openBottomSheet { ExamResults() } })
        }
        if (featureConfig.showModuleMeals && is77) {
            add(BentoProfileItem(R.string.wallet, balanceSubtitle, Icons.Rounded.Wallet) { openBottomSheet { Wallet() } })
        }
        if (featureConfig.showModuleMeals) {
            add(BentoProfileItem(R.string.meal, balanceSubtitle, Icons.Rounded.Restaurant, onOpenMeal))
        }
        add(BentoProfileItem(R.string.documents, null, Icons.Rounded.Description) { openBottomSheet { Documents() } })
    }

    val columns = if (metrics.isWatch) 1 else 2
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (metrics.isWatch) 10.dp else 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(if (metrics.isWatch) 7.dp else 10.dp)
    ) {
        items.chunked(columns).forEachIndexed { rowIdx, group ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                group.forEachIndexed { colIdx, item ->
                    OrganicAppear(
                        visible = true,
                        index = (rowIdx * columns + colIdx).coerceAtMost(8),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (metrics.isWatch) {
                            LiquidGlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                sound = CosmicSound.WaterDrop,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                onClick = item.onClick
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = stringResource(item.titleRes),
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = stringResource(item.titleRes),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Medium,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (!item.subtitle.isNullOrBlank()) {
                                        Text(
                                            text = item.subtitle,
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                            color = Color.White.copy(alpha = 0.72f)
                                        )
                                    }
                                }
                            }
                        } else {
                            LiquidGlassCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(98.dp),
                                shape = RoundedCornerShape(20.dp),
                                sound = CosmicSound.WaterDrop,
                                contentPadding = PaddingValues(14.dp),
                                onClick = item.onClick
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = item.icon,
                                            contentDescription = stringResource(item.titleRes),
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        if (!item.subtitle.isNullOrBlank()) {
                                            Text(
                                                text = item.subtitle,
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                                color = Color.White.copy(alpha = 0.72f)
                                            )
                                        }
                                    }
                                    Text(
                                        text = stringResource(item.titleRes),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
                if (columns == 2 && group.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

private fun isExamsNotEmpty(): Boolean = DataService.hasGovExams && DataService.govExams.data.isNotEmpty()

private fun openBottomSheet(content: @Composable () -> Unit) {
    modalBottomSheetStateLive.postValue(true)
    modalBottomSheetContentLive.postValue(content)
}
