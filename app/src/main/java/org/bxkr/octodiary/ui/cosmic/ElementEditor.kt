package org.bxkr.octodiary.ui.cosmic

import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.bxkr.octodiary.CustomizationPrefs
import org.bxkr.octodiary.ElementOverride
import org.bxkr.octodiary.LocalAppCustomization
import kotlin.math.roundToInt

class ElementEditState {
    var isEditMode by mutableStateOf(false)
    var selectedElementId by mutableStateOf<String?>(null)
    var selectedElementLabel by mutableStateOf("")

    fun enterEditMode() {
        isEditMode = true
    }

    fun exitEditMode() {
        isEditMode = false
        selectedElementId = null
        selectedElementLabel = ""
    }

    fun select(id: String, label: String) {
        selectedElementId = id
        selectedElementLabel = label
    }
}

val LocalElementEditState = compositionLocalOf { ElementEditState() }

/**
 * Makes any UI element individually movable, resizable, and hideable/removable
 * via [CustomizationPrefs] when interactive Screen Edit Mode is active.
 */
fun Modifier.editableElement(
    id: String,
    label: String,
): Modifier = composed {
    val context = LocalContext.current
    val custom = LocalAppCustomization.current
    val editState = LocalElementEditState.current
    val override = custom.elementOverrides[id] ?: ElementOverride()

    if (!override.visible && !editState.isEditMode) {
        return@composed this.layout { _, _ ->
            layout(0, 0) {}
        }
    }

    var liveDragOffset by remember(id, override.offsetX, override.offsetY) { mutableStateOf(Offset.Zero) }
    val isSelected = editState.isEditMode && editState.selectedElementId == id
    val baseMod = this
        .graphicsLayer {
            translationX = (override.offsetX + liveDragOffset.x).coerceIn(-600f, 600f)
            translationY = (override.offsetY + liveDragOffset.y).coerceIn(-900f, 900f)
            scaleX = override.scale.coerceIn(0.5f, 1.6f)
            scaleY = override.scale.coerceIn(0.5f, 1.6f)
        }
        .then(
            if (!override.visible && editState.isEditMode) Modifier.alpha(0.32f) else Modifier
        )

    if (!editState.isEditMode) {
        baseMod
    } else {
        val flushDrag = {
            if (liveDragOffset != Offset.Zero) {
                val delta = liveDragOffset
                liveDragOffset = Offset.Zero
                CustomizationPrefs.update(context) { cur ->
                    val prev = cur.elementOverrides[id] ?: ElementOverride()
                    val next = prev.copy(
                        offsetX = (prev.offsetX + delta.x).coerceIn(-600f, 600f),
                        offsetY = (prev.offsetY + delta.y).coerceIn(-900f, 900f)
                    )
                    cur.copy(elementOverrides = cur.elementOverrides + (id to next))
                }
            }
        }
        baseMod
            .drawBehind {
                drawRoundRect(
                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.45f),
                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                    style = Stroke(
                        width = if (isSelected) 2.2.dp.toPx() else 1.2.dp.toPx(),
                        pathEffect = if (isSelected) null else PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )
                )
            }
            .clickable { editState.select(id, label) }
            .pointerInput(id, editState.isEditMode) {
                detectDragGestures(
                    onDragStart = { editState.select(id, label) },
                    onDragEnd = flushDrag,
                    onDragCancel = flushDrag,
                    onDrag = { change, dragAmount ->
                        change.consume()
                        liveDragOffset += dragAmount
                    }
                )
            }
    }
}

@Composable
fun ElementEditInspectorOverlay(
    modifier: Modifier = Modifier,
) {
    val editState = LocalElementEditState.current
    if (!editState.isEditMode) return

    val context = LocalContext.current
    val custom = LocalAppCustomization.current
    val selId = editState.selectedElementId
    val selOverride = if (selId != null) custom.elementOverrides[selId] ?: ElementOverride() else null

    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xF50A0A0A))
                .border(1.dp, Color.White.copy(alpha = 0.42f), RoundedCornerShape(18.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (selId != null) editState.selectedElementLabel else "Редактор экрана",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    Text(
                        text = if (selId != null) "Перетаскивай элемент пальцем или меняй размер" else "Нажми на любой элемент или перетащи его",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.65f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (custom.elementOverrides.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.Black)
                                .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                                .clickable {
                                    CustomizationPrefs.update(context) { cur -> cur.copy(elementOverrides = emptyMap()) }
                                    editState.select("", "")
                                    editState.selectedElementId = null
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Сброс всех",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White)
                            .clickable { editState.exitEditMode() }
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Готово",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.Black
                        )
                    }
                }
            }

            if (selId != null && selOverride != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Размер: ${(selOverride.scale * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = Color.White
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.Black)
                                .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                                .clickable {
                                    CustomizationPrefs.update(context) { cur ->
                                        val prev = cur.elementOverrides[selId] ?: ElementOverride()
                                        cur.copy(elementOverrides = cur.elementOverrides + (selId to prev.copy(visible = !prev.visible)))
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (selOverride.visible) "Скрыть" else "Показать",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.Black)
                                .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                                .clickable {
                                    CustomizationPrefs.update(context) { cur ->
                                        cur.copy(elementOverrides = cur.elementOverrides - selId)
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "Сброс",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                }
                Slider(
                    value = selOverride.scale.coerceIn(0.55f, 1.50f),
                    valueRange = 0.55f..1.50f,
                    onValueChange = { v ->
                        CustomizationPrefs.update(context) { cur ->
                            val prev = cur.elementOverrides[selId] ?: ElementOverride()
                            cur.copy(elementOverrides = cur.elementOverrides + (selId to prev.copy(scale = v)))
                        }
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                    )
                )
            }
        }
    }
}
