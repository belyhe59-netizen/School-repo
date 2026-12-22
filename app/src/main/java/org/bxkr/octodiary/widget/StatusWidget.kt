package org.bxkr.octodiary.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.widget.RemoteViews
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ColumnScope
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.wrapContentHeight
import androidx.glance.text.FontStyle
import androidx.glance.text.FontWeight
import androidx.glance.text.TextAlign
import androidx.glance.unit.ColorProvider
import org.bxkr.octodiary.CachePrefs
import org.bxkr.octodiary.MainActivity
import org.bxkr.octodiary.R
import org.bxkr.octodiary.cachePrefs
import org.bxkr.octodiary.formatToDay
import org.bxkr.octodiary.formatToTime
import org.bxkr.octodiary.formatToWeekday
import org.bxkr.octodiary.get
import org.bxkr.octodiary.getFromJson
import org.bxkr.octodiary.getRussianWeekdayOnFormat
import org.bxkr.octodiary.mainPrefs
import org.bxkr.octodiary.models.events.Event
import org.bxkr.octodiary.parseLongDateOrNull
import org.bxkr.octodiary.ui.theme.Typography
import org.bxkr.octodiary.widget.StatusWidget.Companion.setUpdateFor
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class StatusWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val cache = context.cachePrefs
        provideContent {
            when {
                cache.get<String>("eventCalendar") == null -> NoAccountFound()
                else -> Content(cache)
            }
        }
    }

    companion object {
        const val ACTION_REFRESH_WIDGET = "org.bxkr.octodiary.widget.ACTION_REFRESH"

        fun Context.setUpdateFor(date: Date) {
            if (date.time <= System.currentTimeMillis() + 5_000L) {
                WidgetUpdater.requestImmediateRefresh(this)
                return
            }
            val alarmManager = getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(this, StatusWidgetReceiver::class.java).apply {
                action = ACTION_REFRESH_WIDGET
            }
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC,
                date.time,
                PendingIntent.getBroadcast(
                    this,
                    0,
                    intent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            )
        }
    }
}

@Composable
private fun Content(cache: CachePrefs) {
    val context = LocalContext.current
    val date = Date(context.mainPrefs.get<Long>("widget_date") ?: System.currentTimeMillis())

    val events = (cache.getFromJson<List<Event>>("eventCalendar") ?: emptyList())
        .filter { it.cancelled != true }
    val currentEvent = events.firstOrNull {
        val start = it.startAt.parseLongDateOrNull()?.time ?: return@firstOrNull false
        val finish = it.finishAt.parseLongDateOrNull()?.time ?: return@firstOrNull false
        start <= date.time && finish > date.time
    }
    val nearestStartingEvent = events
        .mapNotNull { ev -> ev.startAt.parseLongDateOrNull()?.time?.let { ev to it } }
        .filter { (_, startMs) -> startMs > date.time }
        .minByOrNull { (_, startMs) -> startMs - date.time }
        ?.first
    val nearestStartTime = nearestStartingEvent?.startAt?.parseLongDateOrNull()
    val timeTillNextEvent = nearestStartTime?.let { it.time - date.time }

    val updateWidgetAt = when {
        currentEvent != null -> currentEvent.finishAt.parseLongDateOrNull()
        nearestStartTime != null -> nearestStartTime
        else -> null
    }
    if (updateWidgetAt != null && updateWidgetAt.time > System.currentTimeMillis() + 5_000L) {
        context.setUpdateFor(updateWidgetAt)
    }

    Column(
        GlanceModifier.fillMaxSize()
            .background(WIDGET_BG)
            .cornerRadius(16.dp)
            .clickable(actionStartActivity<MainActivity>())
    ) {
        Column(GlanceModifier.padding(14.dp).fillMaxSize()) {
            when {
                currentEvent != null -> CurrentEvent(currentEvent, nearestStartingEvent)
                timeTillNextEvent != null -> NextEvent(
                    timeTillNextEvent,
                    nearestStartingEvent,
                    events
                )
                else -> Holidays()
            }
        }
    }
}

@Composable
private fun Holidays() {
    Header(stringRes(R.string.holidays))
    Box(GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Image(
            ImageProvider(R.drawable.rounded_weekend_24),
            contentDescription = stringRes(R.string.no_event),
            colorFilter = ColorFilter.tint(ColorProvider(Color(0xFFFFFFFF)))
        )
    }
}

@Composable
private fun ColumnScope.CurrentEvent(
    currentEvent: Event,
    nearestStartingEvent: Event?,
) {
    val context = LocalContext.current
    val date = Date(context.mainPrefs.get<Long>("widget_date") ?: System.currentTimeMillis())
    Header(stringRes(R.string.at_lesson_now))
    Column(GlanceModifier.fillMaxWidth().defaultWeight().padding(top = 6.dp)) {
        ThemedText(
            text = currentEvent.subjectName ?: currentEvent.title ?: stringRes(R.string.event),
            style = Typography.titleMedium.toGlanceStyle(),
            maxLines = 2
        )
        MonoText(
            text = stringRes(
                R.string.time_from_to,
                currentEvent.startAt.parseLongDateOrNull()?.formatToTime() ?: "--:--",
                currentEvent.finishAt.parseLongDateOrNull()?.formatToTime() ?: "--:--"
            ),
            color = WIDGET_TEXT_SECONDARY,
            fontSizeSp = 12f
        )
        val roomLabel = formatWidgetRoom(currentEvent.roomName, currentEvent.roomNumber, currentEvent.place)
        if (roomLabel.isNotBlank()) {
            MonoText(text = roomLabel, color = WIDGET_TEXT_SECONDARY, fontSizeSp = 12f)
        }
        val finishMs = currentEvent.finishAt.parseLongDateOrNull()?.time ?: date.time
        val remoteViews = RemoteViews(context.packageName, R.layout.widget_chronometer)
        remoteViews.setTextColor(R.id.chronometer, android.graphics.Color.WHITE)
        remoteViews.setChronometer(
            R.id.chronometer,
            SystemClock.elapsedRealtime() - (date.time - finishMs),
            stringRes(R.string.s_till_the_end),
            true
        )
        remoteViews.setChronometerCountDown(R.id.chronometer, true)
        AndroidRemoteViews(remoteViews)
    }
    Column(
        GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.Vertical.Bottom
    ) {
        val nextStart = nearestStartingEvent?.startAt?.parseLongDateOrNull()
        if (nearestStartingEvent != null && nextStart != null && nextStart.formatToDay() == date.formatToDay()) {
            MonoText(
                text = stringRes(resId = R.string.next_event, nextStart.formatToTime()),
                color = WIDGET_TEXT_MUTED,
                fontSizeSp = 11f
            )
            ThemedText(
                text = nearestStartingEvent.subjectName
                    ?: nearestStartingEvent.title ?: stringRes(R.string.event),
                style = Typography.titleSmall.toGlanceStyle(),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun NextEvent(
    timeTillNextEvent: Long,
    nearestStartingEvent: Event,
    events: List<Event>,
) {
    val context = LocalContext.current
    val date = Date(context.mainPrefs.get<Long>("widget_date") ?: System.currentTimeMillis())
    if (timeTillNextEvent <= 40 * 60 * 1000) {
        Header(stringRes(R.string.break_label))
        val nearestStartParsed = nearestStartingEvent.startAt.parseLongDateOrNull() ?: date
        MonoText(
            text = stringRes(resId = R.string.next_event, nearestStartParsed.formatToTime()),
            color = WIDGET_TEXT_SECONDARY,
            fontSizeSp = 12f,
            modifier = GlanceModifier.padding(top = 6.dp)
        )
        val remoteViews = RemoteViews(context.packageName, R.layout.widget_chronometer)
        remoteViews.setTextColor(R.id.chronometer, android.graphics.Color.WHITE)
        remoteViews.setChronometer(
            R.id.chronometer,
            SystemClock.elapsedRealtime() - (date.time - nearestStartParsed.time),
            stringRes(R.string.s_till_the_start),
            true
        )
        remoteViews.setChronometerCountDown(R.id.chronometer, true)
        AndroidRemoteViews(remoteViews, GlanceModifier.wrapContentHeight())
        val roomLabel = formatWidgetRoom(
            nearestStartingEvent.roomName,
            nearestStartingEvent.roomNumber,
            nearestStartingEvent.place
        )
        if (roomLabel.isNotBlank()) {
            MonoText(text = roomLabel, color = WIDGET_TEXT_SECONDARY, fontSizeSp = 12f)
        }
        ThemedText(
            text = nearestStartingEvent.subjectName
                ?: nearestStartingEvent.title ?: stringRes(R.string.event),
            style = Typography.titleSmall.toGlanceStyle(),
            modifier = GlanceModifier.padding(bottom = 10.dp),
            maxLines = 2
        )
        val entries = nearestStartingEvent.homework?.entries.orEmpty()
        if (entries.isNotEmpty()) {
            ThemedText(
                stringRes(R.string.homework),
                style = Typography.titleSmall.toGlanceStyle()
            )
            LazyColumn {
                items(entries) {
                    ThemedText(it.description, fontStyle = FontStyle.Italic, maxLines = 2)
                }
            }
        }
    } else {
        Header(stringRes(R.string.rest))
        val nearestStartParsed = nearestStartingEvent.startAt.parseLongDateOrNull() ?: date
        val locale = context.resources.configuration.locales[0]
        val onTime =
            if (nearestStartParsed.formatToDay() != date.formatToDay()) {
                if (locale.language == Locale.forLanguageTag("ru").language) Calendar.getInstance()
                    .apply { time = nearestStartParsed }
                    .getRussianWeekdayOnFormat() else nearestStartParsed.formatToWeekday(context)
            } else {
                stringRes(R.string.today_lowercase)
            }
        MonoText(
            text = stringRes(R.string.when_to_go, onTime, nearestStartParsed.formatToTime()),
            color = WIDGET_TEXT_SECONDARY,
            fontSizeSp = 12f,
            modifier = GlanceModifier.padding(top = 6.dp)
        )
        val dayEvents = nearestStartParsed.formatToDay().let { targetDay ->
            events.filter { ev ->
                ev.startAt.parseLongDateOrNull()?.formatToDay() == targetDay
            }
        }
        LazyColumn(GlanceModifier.padding(top = 8.dp)) {
            items(dayEvents) { event ->
                val time = event.startAt.parseLongDateOrNull()?.formatToTime() ?: "--:--"
                val name = event.subjectName ?: event.title ?: stringRes(R.string.event)
                val place = formatWidgetRoom(event.roomName, event.roomNumber, event.place)
                ThemedText(
                    stringRes(R.string.widget_lesson_desc_template, time, name, place),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun Header(title: String) {
    val context = LocalContext.current
    val editedDate = context.mainPrefs.get<Long>("widget_date")?.let { Date(it) }
    val format = "dd.MM, H:mm"
    Row(
        GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        Row(
            GlanceModifier.defaultWeight(),
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_app_crest_round),
                contentDescription = stringRes(resId = R.string.app_name),
                modifier = GlanceModifier.size(22.dp).padding(end = 4.dp),
                contentScale = ContentScale.Fit
            )
            ThemedText(text = title, style = Typography.titleMedium.toGlanceStyle(), maxLines = 1)
        }
        Row(
            horizontalAlignment = Alignment.Horizontal.End,
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            if (editedDate == null) {
                val clockViews = RemoteViews(context.packageName, R.layout.widget_textclock)
                clockViews.setTextColor(R.id.textClock, android.graphics.Color.WHITE)
                AndroidRemoteViews(clockViews, GlanceModifier.padding(end = 6.dp))
            } else {
                MonoText(
                    text = SimpleDateFormat(format, Locale.ROOT).format(editedDate),
                    color = WIDGET_TEXT_SECONDARY,
                    fontSizeSp = 11f,
                    modifier = GlanceModifier.padding(end = 6.dp)
                )
            }
            Box(
                modifier = GlanceModifier
                    .background(WIDGET_SURFACE)
                    .cornerRadius(8.dp)
                    .clickable(actionRunCallback<RefreshWidgetsAction>())
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                MonoText(
                    text = "ОБН",
                    color = WIDGET_TEXT_SECONDARY,
                    fontSizeSp = 9f,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun stringRes(@StringRes resId: Int, vararg formatArgs: Any) =
    LocalContext.current.getString(resId, *formatArgs)

@Composable
private fun stringRes(@StringRes resId: Int) = LocalContext.current.getString(resId)

@Composable
private fun NoAccountFound() {
    Box(
        GlanceModifier.fillMaxSize()
            .background(WIDGET_BG)
            .cornerRadius(16.dp)
            .clickable(actionStartActivity<MainActivity>()),
        Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.Horizontal.CenterHorizontally) {
            Image(
                ImageProvider(R.drawable.rounded_person_add_24),
                contentDescription = stringRes(R.string.log_in),
                colorFilter = ColorFilter.tint(ColorProvider(Color(0xFFFFFFFF)))
            )
            ThemedText(
                stringRes(R.string.no_account_found_please_log_in),
                style = Typography.titleSmall.toGlanceStyle()
                    .copy(textAlign = TextAlign.Center),
            )
        }
    }
}
