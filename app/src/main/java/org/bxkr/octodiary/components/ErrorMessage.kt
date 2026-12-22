package org.bxkr.octodiary.components

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.bxkr.octodiary.R
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics

@Composable
fun ErrorMessage(modifier: Modifier = Modifier, errorText: String) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val copiedLabel = stringResource(R.string.copied_to_clipboard)
    val isWatch = LocalAdaptiveMetrics.current.isWatch
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            Icons.Rounded.Warning,
            stringResource(R.string.error_occurred),
            Modifier.size(if (isWatch) 26.dp else 64.dp),
            MaterialTheme.colorScheme.secondary
        )
        if (isWatch) Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.error_occurred),
            style = if (isWatch) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center
        )
        if (isWatch) Spacer(Modifier.height(3.dp))
        Text(
            errorText,
            Modifier
                .padding(horizontal = if (isWatch) 8.dp else 16.dp)
                .clickable {
                    clipboardManager.setText(AnnotatedString(errorText))
                    Toast.makeText(context, copiedLabel, Toast.LENGTH_SHORT).show()
                },
            style = if (isWatch) MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp, lineHeight = 13.sp)
            else MaterialTheme.typography.bodyMedium,
            maxLines = if (isWatch) 4 else Int.MAX_VALUE,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        OutlinedButton(
            onClick = {
                clipboardManager.setText(AnnotatedString(errorText))
                Toast.makeText(context, copiedLabel, Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.padding(if (isWatch) 6.dp else 16.dp),
            contentPadding = if (isWatch) PaddingValues(horizontal = 10.dp, vertical = 4.dp)
            else ButtonDefaults.ButtonWithIconContentPadding,
        ) {
            Icon(
                Icons.Rounded.ContentCopy,
                stringResource(id = R.string.copy_error),
                Modifier.size(if (isWatch) 13.dp else ButtonDefaults.IconSize)
            )
            Spacer(Modifier.size(if (isWatch) 4.dp else ButtonDefaults.IconSpacing))
            Text(
                stringResource(R.string.copy_error),
                style = if (isWatch) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge
            )
        }
    }
}
