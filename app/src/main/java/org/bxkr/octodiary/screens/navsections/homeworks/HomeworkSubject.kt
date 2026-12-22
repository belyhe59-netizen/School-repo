package org.bxkr.octodiary.screens.navsections.homeworks

import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.R
import org.bxkr.octodiary.isDemo
import org.bxkr.octodiary.models.homeworks2.Homework

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeworkSubject(homeworks: List<Homework>) {
    if (homeworks.isEmpty()) return
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val copiedMsg = stringResource(R.string.copied_to_clipboard)
    Column {
        Text(
            homeworks.first().subjectName,
            Modifier.padding(top = 16.dp, start = 16.dp, end = 16.dp),
            style = MaterialTheme.typography.titleMedium
        )
        homeworks.forEach { hw ->
            var isDone by rememberSaveable(hw.homeworkEntryStudentId) { mutableStateOf(hw.isDone) }
            var expanded by remember(hw.homeworkEntryStudentId) { mutableStateOf(false) }
            Column(
                Modifier
                    .combinedClickable(
                        onClick = { expanded = !expanded },
                        onLongClick = {
                            clipboardManager.setText(AnnotatedString(hw.description))
                            Toast.makeText(context, copiedMsg, Toast.LENGTH_SHORT).show()
                        }
                    )
                    .padding(start = 8.dp, end = 16.dp, bottom = 16.dp)
            ) {
                Column(Modifier.padding(start = 8.dp)) {
                    if (hw.materials.isNotEmpty()) {
                        val learnCount = hw.materials.count { it.selectedMode == "learn" }
                        if (learnCount > 0) {
                            Text(
                                stringResource(R.string.learn_t, learnCount),
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        val execCount = hw.materials.count { it.selectedMode == "execute" }
                        if (execCount > 0) {
                            Text(
                                stringResource(R.string.do_t, execCount),
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(isDone, { state ->
                        val previous = isDone
                        isDone = state
                        if (context.isDemo) return@Checkbox
                        DataService.setHomeworkDoneState(
                            homeworkId = hw.homeworkEntryStudentId,
                            state = state,
                            onError = { err ->
                                isDone = previous
                                Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            DataService.homeworks = DataService.homeworks.map { item ->
                                if (item.homeworkEntryStudentId == hw.homeworkEntryStudentId) {
                                    item.copy(isDone = state)
                                } else item
                            }
                        }
                    })
                    Text(
                        hw.description,
                        Modifier.animateContentSize(),
                        maxLines = if (!expanded) 3 else Int.MAX_VALUE,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
