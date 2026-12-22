package org.bxkr.octodiary.widget

import android.content.Context
import androidx.annotation.Keep
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.text.FontStyle
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDefaults
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider

internal val WIDGET_BG = ColorProvider(Color(0xFF000000))
internal val WIDGET_SURFACE = ColorProvider(Color(0xFF101010))
internal val WIDGET_SURFACE_ACTIVE = ColorProvider(Color(0xFFFFFFFF))
internal val WIDGET_TEXT_PRIMARY = ColorProvider(Color(0xFFFFFFFF))
internal val WIDGET_TEXT_SECONDARY = ColorProvider(Color(0xB3FFFFFF))
internal val WIDGET_TEXT_MUTED = ColorProvider(Color(0x80FFFFFF))
internal val WIDGET_TEXT_ON_ACTIVE = ColorProvider(Color(0xFF000000))
internal val WIDGET_ACCENT_RED = ColorProvider(Color(0xFFE55353))

@Composable
fun ThemedText(
    text: String,
    modifier: GlanceModifier = GlanceModifier,
    style: TextStyle = TextDefaults.defaultTextStyle,
    maxLines: Int = Int.MAX_VALUE,
    fontStyle: FontStyle = FontStyle.Normal,
) {
    Text(text, modifier, style.copy(color = WIDGET_TEXT_PRIMARY, fontStyle = fontStyle), maxLines)
}

@Composable
internal fun MonoText(
    text: String,
    modifier: GlanceModifier = GlanceModifier,
    color: ColorProvider = WIDGET_TEXT_PRIMARY,
    fontSizeSp: Float = 12f,
    fontWeight: FontWeight = FontWeight.Normal,
    maxLines: Int = 1,
) {
    Text(
        text = text,
        modifier = modifier,
        style = TextStyle(
            color = color,
            fontSize = fontSizeSp.sp,
            fontWeight = fontWeight,
        ),
        maxLines = maxLines,
    )
}

fun androidx.compose.ui.text.TextStyle.toGlanceStyle(): TextStyle = TextStyle(
    fontSize = fontSize,
    fontWeight = fontWeight?.run {
        when (weight) {
            500 -> FontWeight.Medium
            700 -> FontWeight.Bold
            else -> FontWeight.Normal
        }
    },
)

/**
 * Formats room/location cleanly without repeating identical roomName + roomNumber (e.g., "ИТ-3 ИТ-3").
 */
internal fun formatWidgetRoom(
    roomName: String?,
    roomNumber: String?,
    place: String? = null,
): String {
    val name = roomName?.trim().orEmpty()
    val num = roomNumber?.trim().orEmpty()
    val fallback = place?.trim().orEmpty()
    return when {
        num.isNotBlank() && name.isNotBlank() -> {
            if (name.equals(num, ignoreCase = true) || name.equals("Кабинет", ignoreCase = true)) {
                "Каб. $num"
            } else {
                "$name $num"
            }
        }
        num.isNotBlank() -> "Каб. $num"
        name.isNotBlank() -> name
        fallback.isNotBlank() -> fallback
        else -> ""
    }
}

@Keep
class RefreshWidgetsAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        WidgetUpdater.updateAllWidgets(context)
    }
}
