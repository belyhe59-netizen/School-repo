package org.bxkr.octodiary.screens.navsections.daybook

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.bxkr.octodiary.R
import org.bxkr.octodiary.modalDialogStateLive
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import org.bxkr.octodiary.watch.watchRotaryScroll
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayChooser() {
    val datePickerState = rememberDatePickerState()
    val metrics = LocalAdaptiveMetrics.current
    val scroll = rememberScrollState()
    Column(
        Modifier
            .fillMaxWidth()
            .then(if (metrics.isWatch) Modifier.watchRotaryScroll(scroll) else Modifier)
            .verticalScroll(scroll)
    ) {
        DatePicker(state = datePickerState)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(onClick = { modalDialogStateLive.postValue(false) }) {
                Text(text = stringResource(id = R.string.cancel))
            }
            TextButton(onClick = {
                val selectedDate = datePickerState.selectedDateMillis
                if (selectedDate != null) {
                    daySelectedLive.postValue(Date(selectedDate))
                    modalDialogStateLive.postValue(false)
                }
            }) {
                Text(text = stringResource(id = R.string.select))
            }
        }
    }
}
