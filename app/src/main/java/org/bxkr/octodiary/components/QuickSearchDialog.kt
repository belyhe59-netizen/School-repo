package org.bxkr.octodiary.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.LocalNotesStore
import org.bxkr.octodiary.NavSection
import org.bxkr.octodiary.navControllerLive
import org.bxkr.octodiary.navigateToNavSection
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import org.bxkr.octodiary.watch.WatchFullScreenModal
import org.bxkr.octodiary.watch.watchRotaryLazyScroll

private data class QuickSearchHit(
    val title: String,
    val subtitle: String,
    val badge: String,
    val targetSection: NavSection,
)

@Composable
fun QuickSearchDialog(
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }

    val allItems = remember(DataService.eventCalendar, DataService.homeworks, DataService.marksSubject) {
        buildList {
            DataService.eventCalendar.distinctBy { it.subjectName ?: it.title }.forEach { ev ->
                val title = ev.subjectName ?: ev.title ?: return@forEach
                add(QuickSearchHit(title, "Урок · каб. ${ev.roomNumber ?: "—"}", "Урок", NavSection.Daybook))
            }
            DataService.homeworks.take(40).forEach { hw ->
                val subj = hw.subjectName.orEmpty()
                val text = hw.homework.orEmpty()
                if (subj.isNotBlank() || text.isNotBlank()) {
                    add(QuickSearchHit(subj.ifBlank { "Задание" }, text.ifBlank { "Без текста" }, "ДЗ", NavSection.Homeworks))
                }
            }
            DataService.marksSubject.forEach { sm ->
                val avg = sm.currentPeriod?.value ?: "—"
                add(QuickSearchHit(sm.subjectName, "Средний балл: $avg", "Предмет", NavSection.Marks))
            }
            LocalNotesStore.loadAllNotes(context).forEach { (_, note) ->
                add(QuickSearchHit("Личная заметка", note, "Заметка", NavSection.Daybook))
            }
        }
    }

    val filtered = remember(query, allItems) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) allItems.take(12)
        else allItems.filter {
            it.title.lowercase().contains(q) || it.subtitle.lowercase().contains(q)
        }.take(20)
    }

    val metrics = LocalAdaptiveMetrics.current
    if (metrics.isWatch) {
        val listState = androidx.compose.foundation.lazy.rememberLazyListState()
        WatchFullScreenModal(title = "Поиск", onDismiss = onDismiss) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .padding(
                        top = metrics.roundTopPadding + 6.dp,
                        bottom = metrics.roundBottomPadding,
                        start = 12.dp,
                        end = 12.dp
                    )
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Поиск...", style = MaterialTheme.typography.labelSmall) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Color(0xFF888888)) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.White,
                        unfocusedBorderColor = Color(0xFF262626),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .watchRotaryLazyScroll(listState),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    items(filtered) { hit ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF121212))
                                .border(0.75.dp, Color(0xFF222222), RoundedCornerShape(10.dp))
                                .clickable {
                                    navControllerLive.value?.let { navigateToNavSection(it, hit.targetSection) }
                                    onDismiss()
                                }
                                .padding(horizontal = 9.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(hit.title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(hit.subtitle, style = MaterialTheme.typography.labelSmall, color = Color(0xFF9A9A9A), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
        return
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF0A0A0A))
                .border(1.dp, Color(0xFF262626), RoundedCornerShape(18.dp))
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Быстрый поиск", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = Color.White)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Закрыть", tint = Color(0xFFA3A3A3))
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Предмет, задание, заметка...") },
                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Color(0xFF888888)) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.White,
                    unfocusedBorderColor = Color(0xFF262626),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(filtered) { hit ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF121212))
                            .border(0.75.dp, Color(0xFF222222), RoundedCornerShape(10.dp))
                            .clickable {
                                navControllerLive.value?.let { navigateToNavSection(it, hit.targetSection) }
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(hit.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(hit.subtitle, style = MaterialTheme.typography.labelSmall, color = Color(0xFF888888), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(hit.badge, style = MaterialTheme.typography.labelSmall, color = Color(0xFFA3A3A3))
                    }
                }
            }
        }
    }
}
