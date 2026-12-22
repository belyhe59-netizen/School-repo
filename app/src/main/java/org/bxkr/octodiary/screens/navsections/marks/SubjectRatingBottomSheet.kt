package org.bxkr.octodiary.screens.navsections.marks

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import org.bxkr.octodiary.watch.watchRotaryLazyScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.R
import org.bxkr.octodiary.components.ErrorMessage
import org.bxkr.octodiary.components.RankingMemberCard
import org.bxkr.octodiary.fullName
import org.bxkr.octodiary.getDemoProperty
import org.bxkr.octodiary.isDemo
import org.bxkr.octodiary.models.rankingforsubject.RankingForSubject
import org.bxkr.octodiary.ui.cosmic.KineticLetterText
import org.bxkr.octodiary.ui.cosmic.LiquidGlassDivider
import org.bxkr.octodiary.ui.cosmic.OrganicAppear
import org.bxkr.octodiary.ui.theme.amoled.LocalAmoledGlow

@Composable
fun SubjectRatingBottomSheet(subjectId: Long, subjectName: String) {
    var ranking by remember(subjectId) { mutableStateOf<List<RankingForSubject>?>(null) }
    var errorText by remember(subjectId) { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val glow = LocalAmoledGlow.current
    LaunchedEffect(subjectId) {
        ranking = null
        errorText = null
        if (context.isDemo) {
            ranking =
                context.getDemoProperty<List<RankingForSubject>>(R.raw.demo_ranking_for_subject)
        } else {
            DataService.getRankingForSubject(subjectId, { errorText = it }) { ranking = it }
        }
    }

    Box(
        Modifier
            .heightIn(220.dp, Int.MAX_VALUE.dp)
            .fillMaxWidth()
            .padding(14.dp)
    ) {
        if (ranking != null && DataService.hasProfile) {
            val currentChild = DataService.profile.children.getOrNull(DataService.currentProfile)
                ?: DataService.profile.children.firstOrNull()
                ?: return@Box
            Column(Modifier.fillMaxWidth()) {
                KineticLetterText(
                    text = subjectName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    triggerKey = subjectId
                )
                Text(
                    text = stringResource(R.string.based_on_current_marks),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.70f),
                    modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
                )
                LiquidGlassDivider(accentGlow = glow.primaryGlow)
                Spacer(Modifier.height(10.dp))
                val subRankListState = rememberLazyListState()
                val subRankMetrics = LocalAdaptiveMetrics.current
                LazyColumn(
                    state = subRankListState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (subRankMetrics.isWatch) Modifier.watchRotaryLazyScroll(subRankListState) else Modifier)
                ) {
                    itemsIndexed(ranking!!) { idx, item ->
                        val isSelf = item.personId == currentChild.contingentGuid
                        val memberName = remember(item.personId, isSelf) {
                            if (isSelf) {
                                currentChild.run { fullName(lastName, firstName, middleName) }
                            } else {
                                DataService.classMembers.firstOrNull { classMember ->
                                    item.personId == classMember.personId
                                }?.user?.run {
                                    fullName(lastName, firstName, middleName)
                                }
                            }
                        }

                        OrganicAppear(visible = true, index = idx.coerceAtMost(8)) {
                            RankingMemberCard(
                                rankPlace = item.rank.rankPlace,
                                average = item.rank.averageMarkFive,
                                memberName = memberName ?: item.personId,
                                highlighted = isSelf,
                                isAnonymized = memberName == null
                            )
                        }
                    }
                }
            }
        } else if (errorText != null) {
            ErrorMessage(Modifier.align(Alignment.Center), errorText!!)
        } else {
            CircularProgressIndicator(Modifier.align(Alignment.Center), color = glow.waterSurface)
        }
    }
}
