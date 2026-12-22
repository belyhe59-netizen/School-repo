package org.bxkr.octodiary.domain

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.bxkr.octodiary.LocalNotesStore

data class FocusTimerState(
    val totalMinutes: Int = 25,
    val remainingSec: Int = 25 * 60,
    val running: Boolean = false,
    val linkedTitle: String? = null,
    val completedToday: Int = 0,
    val focusedMinutesToday: Int = 0,
    val streakDays: Int = 0,
    val finishedPulse: Int = 0,
) {
    val formattedTime: String
        get() {
            val mm = (remainingSec / 60).toString().padStart(2, '0')
            val ss = (remainingSec % 60).toString().padStart(2, '0')
            return "$mm:$ss"
        }
}

/**
 * Persistent app-scoped Focus Timer controller so sessions keep running across
 * sheet dismissal and tab navigation, with daily session & streak statistics.
 */
object FocusTimerController {
    val PRESETS_MIN = listOf(15, 25, 45, 60)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickJob: Job? = null

    private val _state = MutableStateFlow(FocusTimerState())
    val state: StateFlow<FocusTimerState> = _state.asStateFlow()

    fun hydrate(context: Context) {
        val stats = LocalNotesStore.loadFocusStats(context)
        val cur = _state.value
        _state.value = cur.copy(
            completedToday = stats.sessionsToday,
            focusedMinutesToday = stats.minutesToday,
            streakDays = stats.streakDays
        )
    }

    fun setLinkedTitle(title: String?) {
        if (!title.isNullOrBlank()) {
            _state.value = _state.value.copy(linkedTitle = title)
        }
    }

    fun selectPreset(minutes: Int) {
        val safeMin = minutes.coerceIn(1, 180)
        tickJob?.cancel()
        tickJob = null
        _state.value = _state.value.copy(
            totalMinutes = safeMin,
            remainingSec = safeMin * 60,
            running = false
        )
    }

    fun toggleStartPause(context: Context, linkedTitle: String? = null) {
        val appCtx = context.applicationContext
        val cur = _state.value
        val resolvedTitle = linkedTitle?.takeIf { it.isNotBlank() } ?: cur.linkedTitle
        if (cur.running) {
            tickJob?.cancel()
            tickJob = null
            _state.value = cur.copy(running = false, linkedTitle = resolvedTitle)
            return
        }
        val startSec = if (cur.remainingSec <= 0) cur.totalMinutes * 60 else cur.remainingSec
        _state.value = cur.copy(
            remainingSec = startSec,
            running = true,
            linkedTitle = resolvedTitle
        )
        tickJob?.cancel()
        tickJob = scope.launch {
            while (_state.value.running && _state.value.remainingSec > 0) {
                delay(1000L)
                val latest = _state.value
                if (!latest.running) break
                val next = (latest.remainingSec - 1).coerceAtLeast(0)
                if (next == 0) {
                    val updatedStats = LocalNotesStore.recordFocusSession(appCtx, latest.totalMinutes)
                    _state.value = latest.copy(
                        remainingSec = 0,
                        running = false,
                        completedToday = updatedStats.sessionsToday,
                        focusedMinutesToday = updatedStats.minutesToday,
                        streakDays = updatedStats.streakDays,
                        finishedPulse = latest.finishedPulse + 1
                    )
                    break
                } else {
                    _state.value = latest.copy(remainingSec = next)
                }
            }
        }
    }

    fun reset() {
        tickJob?.cancel()
        tickJob = null
        val cur = _state.value
        _state.value = cur.copy(
            running = false,
            remainingSec = cur.totalMinutes * 60
        )
    }

    fun clearAll(context: Context) {
        tickJob?.cancel()
        tickJob = null
        LocalNotesStore.clearFocusStats(context)
        _state.value = FocusTimerState()
    }
}
