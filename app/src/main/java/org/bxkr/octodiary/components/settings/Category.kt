package org.bxkr.octodiary.components.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.bxkr.octodiary.ui.cosmic.KineticLetterText
import org.bxkr.octodiary.ui.theme.amoled.LocalAmoledGlow

@Composable
fun Category(title: String, content: @Composable ColumnScope.() -> Unit) {
    val glow = LocalAmoledGlow.current
    Column {
        KineticLetterText(
            text = title,
            modifier = Modifier.padding(start = 18.dp, top = 14.dp, bottom = 8.dp),
            style = LocalTextStyle.current.copy(fontSize = LocalTextStyle.current.fontSize.times(0.88f)),
            color = glow.primaryGlow,
            fontWeight = FontWeight.Bold
        )
        content()
    }
}