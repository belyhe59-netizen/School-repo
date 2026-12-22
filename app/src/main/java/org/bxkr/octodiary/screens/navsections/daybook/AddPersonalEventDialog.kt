package org.bxkr.octodiary.screens.navsections.daybook

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.bxkr.octodiary.R
import org.bxkr.octodiary.formatToDay
import org.bxkr.octodiary.modalDialogStateLive
import org.bxkr.octodiary.models.localevents.LocalEventsStore
import org.bxkr.octodiary.models.localevents.PersonalEvent
import java.util.Date

@Composable
fun AddPersonalEventDialog(initialDate: Date = daySelectedLive.value ?: Date()) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(initialDate.formatToDay()) }
    var startTime by remember { mutableStateOf("15:00") }
    var endTime by remember { mutableStateOf("16:00") }
    var place by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val timeRegex = remember { Regex("""^([01]\d|2[0-3]):[0-5]\d$""") }
    val dateRegex = remember { Regex("""^\d{4}-\d{2}-\d{2}$""") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = stringResource(R.string.add_personal_event),
            style = MaterialTheme.typography.titleLarge
        )
        OutlinedTextField(
            value = title,
            onValueChange = { title = it; errorMsg = null },
            label = { Text(stringResource(R.string.event_title)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = date,
            onValueChange = { date = it; errorMsg = null },
            label = { Text(stringResource(R.string.event_date_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = startTime,
                onValueChange = { startTime = it; errorMsg = null },
                label = { Text(stringResource(R.string.start_time)) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = endTime,
                onValueChange = { endTime = it; errorMsg = null },
                label = { Text(stringResource(R.string.end_time)) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        OutlinedTextField(
            value = place,
            onValueChange = { place = it },
            label = { Text(stringResource(R.string.lesson_location)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text(stringResource(R.string.event_note)) },
            maxLines = 3,
            modifier = Modifier.fillMaxWidth()
        )
        if (errorMsg != null) {
            Text(
                text = errorMsg!!,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { modalDialogStateLive.postValue(false) }) {
                Text(stringResource(R.string.cancel))
            }
            Button(onClick = {
                when {
                    title.isBlank() -> errorMsg = context.getString(R.string.event_title_required)
                    !dateRegex.matches(date.trim()) -> errorMsg = context.getString(R.string.invalid_date_format)
                    !timeRegex.matches(startTime.trim()) || !timeRegex.matches(endTime.trim()) ->
                        errorMsg = context.getString(R.string.invalid_time_format)
                    else -> {
                        LocalEventsStore.addOrUpdate(
                            context,
                            PersonalEvent(
                                title = title.trim(),
                                date = date.trim(),
                                startTime = startTime.trim(),
                                endTime = endTime.trim(),
                                place = place.trim(),
                                description = description.trim()
                            )
                        )
                        updatedScheduleLive.postValue(!(updatedScheduleLive.value ?: false))
                        modalDialogStateLive.postValue(false)
                    }
                }
            }) {
                Text(stringResource(R.string.add))
            }
        }
    }
}
