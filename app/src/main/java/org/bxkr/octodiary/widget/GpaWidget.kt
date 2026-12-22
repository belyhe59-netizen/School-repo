package org.bxkr.octodiary.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import org.bxkr.octodiary.CustomizationPrefs
import org.bxkr.octodiary.MainActivity
import org.bxkr.octodiary.cachePrefs
import org.bxkr.octodiary.domain.AcademicInsightsEngine
import org.bxkr.octodiary.domain.GradeRadarEngine
import org.bxkr.octodiary.domain.GradeRadarItem
import org.bxkr.octodiary.domain.GradeRadarStatus
import org.bxkr.octodiary.get
import org.bxkr.octodiary.getFromJson
import org.bxkr.octodiary.mainPrefs
import org.bxkr.octodiary.models.events.Event
import org.bxkr.octodiary.models.homeworks2.Homework
import org.bxkr.octodiary.models.marklistsubject.MarkListSubjectItem
import java.util.Locale

data class GpaWidgetModel(
    val gpaText: String,
    val thresholdLabel: String,
    val activeHomeworksCount: Int,
    val upcomingTestsCount: Int,
    val radarItems: List<GradeRadarItem>,
)

fun buildGpaWidgetModel(
    subjects: List<MarkListSubjectItem>,
    events: List<Event>,
    homeworks: List<Homework>,
    fiveThreshold: Double = GradeRadarEngine.FIVE_THRESHOLD,
    fourThreshold: Double = GradeRadarEngine.FOUR_THRESHOLD,
    nowMs: Long = System.currentTimeMillis(),
): GpaWidgetModel {
    val gpa = GradeRadarEngine.computeOverallGpa(subjects)
    val radar = GradeRadarEngine.compute(
        subjects = subjects,
        limit = 3,
        fiveThreshold = fiveThreshold,
        fourThreshold = fourThreshold,
    )
    val activeHw = homeworks.count { !it.isDone }
    val tests = AcademicInsightsEngine.extractUpcomingTests(
        events = events,
        homeworks = homeworks,
        nowMs = nowMs,
        horizonDays = 14,
    )
    return GpaWidgetModel(
        gpaText = gpa?.let { GradeRadarEngine.formatAverage(it) } ?: "--",
        thresholdLabel = String.format(Locale.US, "5 >= %.2f", fiveThreshold.coerceIn(4.50, 4.90)),
        activeHomeworksCount = activeHw,
        upcomingTestsCount = tests.size,
        radarItems = radar,
    )
}

class GpaWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val cache = context.cachePrefs
        val hasAccount = cache.get<String>("marksSubject") != null || cache.get<String>("profile") != null
        val subjects = cache.getFromJson<List<MarkListSubjectItem>>("marksSubject").orEmpty()
        val events = cache.getFromJson<List<Event>>("eventCalendar").orEmpty()
        val homeworks = cache.getFromJson<List<Homework>>("homeworks").orEmpty()
        val custom = CustomizationPrefs.state(context).value
        val nowMs = context.mainPrefs.get<Long>("widget_date") ?: System.currentTimeMillis()
        val model = buildGpaWidgetModel(
            subjects = subjects,
            events = events,
            homeworks = homeworks,
            fiveThreshold = custom.gpaFiveThreshold,
            fourThreshold = custom.gpaFourThreshold,
            nowMs = nowMs,
        )

        provideContent {
            if (!hasAccount) {
                GpaWidgetEmpty("Войдите в аккаунт MySchool Clean")
            } else {
                GpaWidgetContent(model)
            }
        }
    }
}

class GpaWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = GpaWidget()
}

@Composable
private fun GpaWidgetContent(model: GpaWidgetModel) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(WIDGET_BG)
            .cornerRadius(16.dp)
            .clickable(actionStartActivity<MainActivity>())
            .padding(14.dp)
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                MonoText(
                    text = "СРЕДНИЙ БАЛЛ",
                    color = WIDGET_TEXT_MUTED,
                    fontSizeSp = 10f,
                    fontWeight = FontWeight.Bold
                )
                Row(verticalAlignment = Alignment.Vertical.Bottom) {
                    MonoText(
                        text = model.gpaText,
                        color = WIDGET_TEXT_PRIMARY,
                        fontSizeSp = 24f,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(GlanceModifier.width(6.dp))
                    MonoText(
                        text = model.thresholdLabel,
                        color = WIDGET_TEXT_MUTED,
                        fontSizeSp = 10f,
                        modifier = GlanceModifier.padding(bottom = 3.dp)
                    )
                }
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

        Spacer(GlanceModifier.height(6.dp))

        Row(modifier = GlanceModifier.fillMaxWidth()) {
            Box(
                modifier = GlanceModifier
                    .defaultWeight()
                    .background(WIDGET_SURFACE)
                    .cornerRadius(8.dp)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                MonoText(
                    text = "ДЗ: ${model.activeHomeworksCount}",
                    color = WIDGET_TEXT_PRIMARY,
                    fontSizeSp = 11f,
                    fontWeight = FontWeight.Medium
                )
            }
            Spacer(GlanceModifier.width(6.dp))
            Box(
                modifier = GlanceModifier
                    .defaultWeight()
                    .background(WIDGET_SURFACE)
                    .cornerRadius(8.dp)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                MonoText(
                    text = "КР: ${model.upcomingTestsCount}",
                    color = if (model.upcomingTestsCount > 0) WIDGET_ACCENT_RED else WIDGET_TEXT_SECONDARY,
                    fontSizeSp = 11f,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        if (model.radarItems.isNotEmpty()) {
            Spacer(GlanceModifier.height(8.dp))
            model.radarItems.forEach { item ->
                val avgColor = when (item.status) {
                    GradeRadarStatus.AT_RISK -> WIDGET_ACCENT_RED
                    GradeRadarStatus.STEP_TO_UPGRADE -> WIDGET_TEXT_PRIMARY
                    GradeRadarStatus.STABLE -> WIDGET_TEXT_SECONDARY
                }
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.Vertical.CenterVertically
                ) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        MonoText(
                            text = item.subjectName,
                            color = WIDGET_TEXT_PRIMARY,
                            fontSizeSp = 11f,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                        MonoText(
                            text = item.hintRu,
                            color = if (item.status == GradeRadarStatus.AT_RISK) WIDGET_ACCENT_RED else WIDGET_TEXT_MUTED,
                            fontSizeSp = 9f,
                            maxLines = 1
                        )
                    }
                    Spacer(GlanceModifier.width(6.dp))
                    MonoText(
                        text = GradeRadarEngine.formatAverage(item.average),
                        color = avgColor,
                        fontSizeSp = 12f,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun GpaWidgetEmpty(message: String) {
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(WIDGET_BG)
            .cornerRadius(16.dp)
            .clickable(actionStartActivity<MainActivity>())
            .padding(14.dp),
        contentAlignment = Alignment.Center
    ) {
        MonoText(text = message, color = WIDGET_TEXT_SECONDARY, fontSizeSp = 12f, maxLines = 2)
    }
}
