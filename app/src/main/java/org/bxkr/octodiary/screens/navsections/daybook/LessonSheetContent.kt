package org.bxkr.octodiary.screens.navsections.daybook

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.LocalNotesStore
import org.bxkr.octodiary.R
import org.bxkr.octodiary.components.ErrorMessage
import org.bxkr.octodiary.components.MarkComp
import org.bxkr.octodiary.components.WebViewDialog
import org.bxkr.octodiary.formatToHumanDay
import org.bxkr.octodiary.fullName
import org.bxkr.octodiary.getDemoProperty
import org.bxkr.octodiary.getMarkConfig
import org.bxkr.octodiary.isDemo
import org.bxkr.octodiary.models.lesson2.LessonResponse
import org.bxkr.octodiary.openUri
import org.bxkr.octodiary.parseFromDayOrNull
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import org.bxkr.octodiary.ui.cosmic.LiquidGlassCard
import org.bxkr.octodiary.ui.cosmic.LiquidGlassDivider
import org.bxkr.octodiary.ui.cosmic.LiquidGlassPill
import org.bxkr.octodiary.watch.watchRotaryScroll
import org.bxkr.octodiary.webViewDialogLive

private val NothingRed = Color(0xFFE55353)

internal fun isControlPresent(control: Any?): Boolean {
    if (control == null) return false
    return when (control) {
        is Boolean -> control
        is Number -> control.toDouble() != 0.0
        is String -> control.isNotBlank() &&
            !control.equals("false", ignoreCase = true) &&
            !control.equals("null", ignoreCase = true) &&
            control.trim() != "0"
        is Collection<*> -> control.isNotEmpty()
        is Map<*, *> -> control.isNotEmpty()
        else -> control.toString().isNotBlank()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LessonSheetContent(lessonId: Long) {
    var lessonInfo by remember(lessonId) { mutableStateOf<LessonResponse?>(null) }
    var errorText by remember(lessonId) { mutableStateOf<String?>(null) }
    val doneOverrides = remember(lessonId) { mutableStateMapOf<Long, Boolean>() }
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val metrics = LocalAdaptiveMetrics.current

    LaunchedEffect(lessonId) {
        lessonInfo = null
        errorText = null
        if (context.isDemo) {
            lessonInfo = context.getDemoProperty<LessonResponse>(R.raw.demo_lesson_info).sanitized()
        } else {
            DataService.getLessonInfo(lessonId, { errorText = it }) {
                lessonInfo = it.sanitized()
            }
        }
    }

    val scrollState = rememberScrollState()
    Box(
        Modifier
            .heightIn(192.dp, Int.MAX_VALUE.dp)
            .fillMaxWidth()
            .then(if (metrics.isWatch) Modifier.watchRotaryScroll(scrollState) else Modifier)
            .verticalScroll(scrollState)
    ) {
        val info = lessonInfo
        if (info != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(if (metrics.isWatch) 8.dp else 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = info.subjectName,
                    style = if (metrics.isWatch) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                // Status badges: Missed lesson / Control work
                val hasControl = isControlPresent(info.control)
                if (info.isMissedLesson || hasControl) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (info.isMissedLesson) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0xFF2B1010))
                                    .border(1.dp, NothingRed, RoundedCornerShape(50))
                                    .padding(horizontal = 9.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "Пропуск урока",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NothingRed
                                )
                            }
                        }
                        if (hasControl) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0xFF2B1010))
                                    .border(1.dp, NothingRed, RoundedCornerShape(50))
                                    .padding(horizontal = 9.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "Контрольная работа",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NothingRed
                                )
                            }
                        }
                    }
                }

                // Meta card: teacher, room, date/time, topic & theme
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(12.dp)
                ) {
                    val teacherName = info.teacher?.let {
                        fullName(it.lastName, it.firstName, it.middleName)
                    }?.takeIf { it.isNotBlank() }
                    if (teacherName != null) {
                        Text(
                            text = teacherName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = Color.White
                        )
                    }
                    if (!info.roomNumber.isNullOrBlank()) {
                        Text(
                            text = "${stringResource(R.string.lesson_location)}: ${info.roomNumber}${info.buildingName?.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }
                    Text(
                        text = stringResource(
                            id = R.string.date_weekday,
                            info.date.parseFromDayOrNull()?.formatToHumanDay() ?: info.date,
                            stringResource(id = R.string.time_from_to, info.beginTime, info.endTime)
                        ),
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                        color = Color.White.copy(alpha = 0.65f)
                    )
                    val topic = info.details?.lessonTopic?.trim()?.takeIf { it.isNotBlank() }
                    val themeTitle = (info.details?.theme?.title as? String)?.trim()?.takeIf { it.isNotBlank() }
                    if (topic != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${stringResource(R.string.lesson_topic)}: $topic",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                    }
                    if (themeTitle != null && themeTitle != topic) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${stringResource(R.string.topic)}: $themeTitle",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                    }
                    if (info.comment is String && info.comment.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = info.comment,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.75f)
                        )
                    }
                }

                // Lesson additional materials / tests
                val lessonMaterials = info.details?.additionalMaterials.orEmpty()
                if (lessonMaterials.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.lesson_materials),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        lessonMaterials.forEach { mat ->
                            val matTitle = (mat.title as? String)?.takeIf { it.isNotBlank() }
                                ?: mat.typeName.ifBlank { stringResource(R.string.lesson_materials) }
                            LiquidGlassPill(
                                selected = false,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                                onClick = {
                                    val directUrl = mat.urls.firstNotNullOfOrNull { raw ->
                                        when (raw) {
                                            is String -> raw.takeIf { it.startsWith("http") }
                                            is Map<*, *> -> raw["url"]?.toString()?.takeIf { it.startsWith("http") }
                                            else -> null
                                        }
                                    }
                                    if (!directUrl.isNullOrBlank()) {
                                        context.openUri(directUrl)
                                    } else {
                                        Toast.makeText(context, matTitle, Toast.LENGTH_SHORT).show()
                                    }
                                }
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.MenuBook, null, Modifier.size(14.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = matTitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Homeworks with inline done toggle & attachments
                if (info.lessonHomeworks.isNotEmpty()) {
                    LiquidGlassDivider()
                    Text(
                        text = stringResource(R.string.homework),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.80f)
                    )
                    info.lessonHomeworks.forEach { homework ->
                        val isDone = doneOverrides[homework.homeworkEntryStudentId] ?: homework.isDone
                        LiquidGlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(12.dp)
                        ) {
                            Text(
                                text = homework.homework,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        clipboardManager.setText(AnnotatedString(homework.homework))
                                        Toast.makeText(context, context.getString(R.string.copied_to_clipboard), Toast.LENGTH_SHORT).show()
                                    }
                            )
                            org.bxkr.octodiary.components.GdzQuickPillsRow(
                                subjectName = info.subjectName,
                                homeworkText = homework.homework,
                                maxInlineTasks = 4,
                                showCatalogWhenNoNumbers = true
                            )
                            Spacer(Modifier.height(8.dp))
                            LiquidGlassPill(
                                selected = isDone,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                onClick = {
                                    val next = !isDone
                                    doneOverrides[homework.homeworkEntryStudentId] = next
                                    if (context.isDemo) {
                                        DataService.homeworks = DataService.homeworks.map { item ->
                                            if (item.homeworkEntryStudentId == homework.homeworkEntryStudentId) {
                                                item.copy(isDone = next)
                                            } else item
                                        }
                                    } else {
                                        DataService.setHomeworkDoneState(
                                            homeworkId = homework.homeworkEntryStudentId,
                                            state = next,
                                            onError = { err ->
                                                doneOverrides[homework.homeworkEntryStudentId] = !next
                                                Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                                            }
                                        ) {
                                            DataService.homeworks = DataService.homeworks.map { item ->
                                                if (item.homeworkEntryStudentId == homework.homeworkEntryStudentId) {
                                                    item.copy(isDone = next)
                                                } else item
                                            }
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = if (isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = stringResource(if (isDone) R.string.hw_status_done else R.string.hw_mark_done),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }

                            if (homework.additionalMaterials.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    homework.additionalMaterials.forEach { material ->
                                        LiquidGlassPill(
                                            selected = false,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                                            onClick = {
                                                if (material.type == "attachments" || context.isDemo) {
                                                    val link = material.urls.firstOrNull { it.type == "file_link" }?.url
                                                        ?: material.urls.firstOrNull()?.url
                                                    if (!link.isNullOrBlank()) {
                                                        context.openUri(link)
                                                    } else {
                                                        Toast.makeText(context, context.getString(R.string.unsupported_url), Toast.LENGTH_SHORT).show()
                                                    }
                                                } else {
                                                    DataService.getLaunchUrl(
                                                        homeworkId = homework.homeworkEntryId,
                                                        materialId = material.uuid ?: "",
                                                        onError = { err ->
                                                            Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                                                        }
                                                    ) { url ->
                                                        webViewDialogLive.postValue {
                                                            WebViewDialog(url) {
                                                                webViewDialogLive.postValue(null)
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        ) {
                                            Icon(
                                                material.icon,
                                                stringResource(id = R.string.image),
                                                Modifier.size(14.dp)
                                            )
                                            Spacer(Modifier.width(5.dp))
                                            Text(
                                                material.title,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Marks
                val safeMarks = info.marks.orEmpty()
                if (safeMarks.isNotEmpty()) {
                    val markConfig = getMarkConfig()
                    Text(
                        text = stringResource(R.string.marks),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.80f)
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(safeMarks) {
                            MarkComp(it, subjectId = info.subjectId, markConfig = markConfig)
                        }
                    }
                }

                // Local note editor
                if (!metrics.isWatch) {
                    val noteKey = "lesson:$lessonId"
                    var noteDraft by remember(noteKey) {
                        mutableStateOf(LocalNotesStore.getNote(context, noteKey))
                    }
                    OutlinedTextField(
                        value = noteDraft,
                        onValueChange = { txt ->
                            noteDraft = txt
                            LocalNotesStore.setNote(context, noteKey, txt)
                        },
                        label = { Text("Личная заметка") },
                        minLines = 1,
                        maxLines = 3,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.White,
                            unfocusedBorderColor = Color(0xFF2A2A2A),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedLabelColor = Color.White,
                            unfocusedLabelColor = Color(0xFF888888)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
        } else if (errorText == null) {
            CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
        } else {
            ErrorMessage(Modifier.align(Alignment.Center), errorText!!)
        }
    }
}
