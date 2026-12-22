package org.bxkr.octodiary.widget

import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Coordinates updates across all MySchool Clean Glance home-screen widgets
 * (StatusWidget, ScheduleWidget, GpaWidget).
 */
object WidgetUpdater {
    suspend fun updateAllWidgets(context: Context) {
        val appCtx = context.applicationContext
        runCatching { StatusWidget().updateAll(appCtx) }
        runCatching { ScheduleWidget().updateAll(appCtx) }
        runCatching { GpaWidget().updateAll(appCtx) }
    }

    fun requestImmediateRefresh(context: Context) {
        val appCtx = context.applicationContext
        CoroutineScope(Dispatchers.Default).launch {
            updateAllWidgets(appCtx)
        }
        runCatching {
            appCtx.sendBroadcast(
                Intent(appCtx, StatusWidgetReceiver::class.java).apply {
                    action = StatusWidget.ACTION_REFRESH_WIDGET
                }
            )
        }
    }
}
