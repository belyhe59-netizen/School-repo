package org.bxkr.octodiary.screens.navsections.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import org.bxkr.octodiary.watch.watchRotaryLazyScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.R
import org.bxkr.octodiary.components.RankingMemberCard
import org.bxkr.octodiary.fullName
import org.bxkr.octodiary.models.classranking.RankingMember
import org.bxkr.octodiary.ui.cosmic.KineticLetterText
import org.bxkr.octodiary.ui.cosmic.LiquidGlassCard
import org.bxkr.octodiary.ui.cosmic.OrganicAppear
import org.bxkr.octodiary.ui.theme.amoled.LocalAmoledGlow
import java.util.Locale

@Composable
fun RankingList() {
    val glow = LocalAmoledGlow.current
    if (!DataService.hasProfile) return
    val child = DataService.profile.children.getOrNull(DataService.currentProfile)
        ?: DataService.profile.children.firstOrNull()
        ?: return
    val sorted = remember(DataService.ranking) {
        DataService.ranking.sortedBy { it.rank.rankPlace }
    }

    val selfIdx = remember(sorted, child.contingentGuid) {
        sorted.indexOfFirst { it.personId == child.contingentGuid }
    }
    val selfEntry = sorted.getOrNull(selfIdx)
    val aboveEntry = if (selfIdx > 0) sorted.getOrNull(selfIdx - 1) else null

    val resolveName: (RankingMember) -> String? = remember(child) {
        { rm ->
            if (rm.personId != child.contingentGuid) {
                DataService.classMembers.firstOrNull { cm -> rm.personId == cm.personId }?.fio
            } else {
                fullName(child.lastName, child.firstName, child.middleName)
            }
        }
    }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            KineticLetterText(
                text = stringResource(R.string.rating_galaxy_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Icon(Icons.Rounded.EmojiEvents, null, tint = Color.White)
        }

        // Personal rank momentum / gap analyzer widget
        if (selfEntry != null) {
            LiquidGlassCard(
                accentGlow = glow.waterSurface,
                contentPadding = PaddingValues(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.rating_place, selfEntry.rank.rankPlace),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        val gapText = if (aboveEntry != null) {
                            val diff = (aboveEntry.rank.averageMarkFive - selfEntry.rank.averageMarkFive)
                                .coerceAtLeast(0.0)
                            stringResource(
                                R.string.rating_gap_to_next_t,
                                String.format(Locale.US, "%.2f", diff),
                                aboveEntry.rank.rankPlace
                            )
                        } else {
                            stringResource(R.string.rating_leader_badge)
                        }
                        Text(
                            text = gapText,
                            style = MaterialTheme.typography.labelSmall,
                            color = glow.waterSurface
                        )
                    }
                    Text(
                        text = String.format(Locale.US, "%.2f", selfEntry.rank.averageMarkFive),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = glow.waterSurface
                    )
                }
            }
        }

        // Top 3 Crystal Orbital Podium
        if (sorted.size >= 3) {
            val topThree = listOf(sorted[1], sorted[0], sorted[2]) // 2nd - 1st - 3rd visual podium
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                topThree.forEach { member ->
                    val place = member.rank.rankPlace
                    val medalColor = when (place) {
                        1 -> Color.White
                        2 -> Color(0xFFD4D4D4)
                        else -> Color(0xFFA3A3A3)
                    }
                    val podiumHeight = if (place == 1) 118.dp else 100.dp
                    val display = resolveName(member)
                    LiquidGlassCard(
                        modifier = Modifier
                            .weight(1f)
                            .height(podiumHeight),
                        accentGlow = medalColor,
                        contentPadding = PaddingValues(10.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(medalColor.copy(alpha = 0.22f))
                                    .border(1.2.dp, medalColor, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "#$place",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = medalColor
                                )
                            }
                            Text(
                                text = display ?: stringResource(R.string.secret_star_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = String.format(Locale.US, "%.2f", member.rank.averageMarkFive),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = medalColor
                            )
                        }
                    }
                }
            }
        }

        val rankingListState = rememberLazyListState()
        val rankingMetrics = LocalAdaptiveMetrics.current
        LazyColumn(
            state = rankingListState,
            modifier = Modifier
                .fillMaxWidth()
                .then(if (rankingMetrics.isWatch) Modifier.watchRotaryLazyScroll(rankingListState) else Modifier)
        ) {
            itemsIndexed(sorted) { idx, rankingMember ->
                val memberName = remember(rankingMember.personId) { resolveName(rankingMember) }
                OrganicAppear(visible = true, index = idx.coerceAtMost(8)) {
                    RankingMemberCard(
                        rankPlace = rankingMember.rank.rankPlace,
                        average = rankingMember.rank.averageMarkFive,
                        memberName = memberName ?: rankingMember.personId,
                        highlighted = rankingMember.personId == child.contingentGuid,
                        isAnonymized = memberName == null
                    )
                }
            }
        }
    }
}
