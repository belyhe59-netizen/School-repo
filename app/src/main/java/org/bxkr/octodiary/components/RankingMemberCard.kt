package org.bxkr.octodiary.components

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.bxkr.octodiary.R
import org.bxkr.octodiary.audio.CosmicSound
import org.bxkr.octodiary.ui.cosmic.LiquidGlassCard
import org.bxkr.octodiary.ui.theme.amoled.LocalAmoledGlow
import java.util.Locale

@Composable
fun RankingMemberCard(
    rankPlace: Int,
    average: Double,
    memberName: String,
    highlighted: Boolean,
    isAnonymized: Boolean,
) {
    val glow = LocalAmoledGlow.current
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    var nameShown by remember { mutableStateOf(!isAnonymized) }

    val tierColor = when (rankPlace) {
        1 -> Color.White
        2 -> Color(0xFFD4D4D4)
        3 -> Color(0xFFA3A3A3)
        else -> if (highlighted) glow.waterSurface else glow.primaryGlow
    }

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        shape = RoundedCornerShape(18.dp),
        accentGlow = tierColor,
        sound = if (isAnonymized) CosmicSound.StarChime else CosmicSound.SoftTap,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        onClick = {
            if (isAnonymized) {
                nameShown = !nameShown
                if (nameShown) {
                    clipboardManager.setText(AnnotatedString(memberName))
                    Toast.makeText(context, context.getString(R.string.copied_to_clipboard), Toast.LENGTH_SHORT).show()
                }
            }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(tierColor.copy(alpha = if (highlighted || rankPlace <= 3) 0.25f else 0.12f))
                            .border(1.dp, tierColor.copy(alpha = 0.65f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = rankPlace.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = tierColor
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    AnimatedVisibility(!nameShown) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = tierColor, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                stringResource(R.string.show_student_id),
                                color = tierColor,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    AnimatedVisibility(nameShown) {
                        Text(
                            text = memberName,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium,
                            color = if (highlighted) Color.White else Color.White.copy(alpha = 0.90f),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                Text(
                    text = String.format(Locale.US, "%.2f", average),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = tierColor
                )
            }
            LinearProgressIndicator(
                progress = { (average.toFloat() / 5.0f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape),
                color = tierColor,
                trackColor = Color.White.copy(alpha = 0.08f)
            )
        }
    }
}
