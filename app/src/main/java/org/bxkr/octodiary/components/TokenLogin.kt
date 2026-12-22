package org.bxkr.octodiary.components

import org.bxkr.octodiary.sanitizeHttpHeaderToken
import org.bxkr.octodiary.saveSync

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import org.bxkr.octodiary.watch.watchRotaryScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.bxkr.octodiary.Diary
import org.bxkr.octodiary.R
import org.bxkr.octodiary.Screen
import org.bxkr.octodiary.authPrefs
import org.bxkr.octodiary.formatToLongHumanDate
import org.bxkr.octodiary.jwtPayload
import org.bxkr.octodiary.mainPrefs
import org.bxkr.octodiary.modalDialogStateLive
import org.bxkr.octodiary.save
import org.bxkr.octodiary.screenLive
import org.bxkr.octodiary.security.SecureTokenStore
import org.bxkr.octodiary.ui.cosmic.KineticLetterText
import org.bxkr.octodiary.ui.cosmic.LiquidGlassButton
import org.bxkr.octodiary.widget.StatusWidget.Companion.setUpdateFor
import java.util.Date

@Composable
fun TokenLogin() {
    val metrics = LocalAdaptiveMetrics.current
    val scroll = rememberScrollState()
    Column(
        Modifier
            .then(if (metrics.isWatch) Modifier.watchRotaryScroll(scroll) else Modifier)
            .verticalScroll(scroll)
            .padding(20.dp)
    ) {
        KineticLetterText(
            text = stringResource(id = R.string.log_in_by_token),
            modifier = Modifier.padding(bottom = 4.dp),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Text(
            stringResource(R.string.token_auth_warning),
            Modifier.alpha(.75f),
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White
        )
        Spacer(Modifier.height(16.dp))
        var tokenValue by remember { mutableStateOf("") }
        val clipboardManager = LocalClipboardManager.current
        OutlinedTextField(
            tokenValue,
            { tokenValue = it },
            Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.token)) },
            singleLine = true,
            trailingIcon = {
                IconButton(onClick = {
                    tokenValue = clipboardManager.getText()?.text ?: tokenValue
                }) {
                    Icon(
                        Icons.Rounded.ContentPaste,
                        stringResource(R.string.paste)
                    )
                }
            }
        )
        if (tokenValue.isNotBlank()) {
            Spacer(Modifier.height(16.dp))
            val payload = tokenValue.trim().jwtPayload
            val iss = payload?.get("iss")?.toString()
            val expSeconds = when (val expVal = payload?.get("exp")) {
                is Number -> expVal.toLong()
                is String -> expVal.toLongOrNull()
                else -> null
            }
            if (payload != null && !iss.isNullOrBlank() && expSeconds != null) {
                val issuer = when (iss) {
                    "https://school.mos.ru" -> Diary.MES
                    "https://authedu.mosreg.ru" -> Diary.MySchool
                    else -> null
                }
                val expirationDate = Date(expSeconds * 1000L).formatToLongHumanDate()
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        stringResource(
                            R.string.token_description,
                            issuer?.let { stringResource(it.title) } ?: iss,
                            expirationDate
                        ),
                        color = Color.White
                    )
                    if (issuer != null) {
                        val context = LocalContext.current
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            LiquidGlassButton(
                                text = stringResource(R.string.log_in),
                                onClick = {
                                    context.logInByToken(tokenValue.trim(), issuer)
                                    modalDialogStateLive.postValue(false)
                                }
                            )
                        }
                    }
                }
            } else {
                Text(stringResource(R.string.invalid_token), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

fun Context.logInByToken(token: String, subsystem: Diary) {
    val cleanToken = sanitizeHttpHeaderToken(token)
    authPrefs.saveSync(
        "auth" to true,
        "subsystem" to subsystem.ordinal
    )
    SecureTokenStore.putSecret(this, SecureTokenStore.KEY_ACCESS_TOKEN, cleanToken)
    mainPrefs.saveSync(
        "first_launch" to false,
        "demo" to false
    )
    screenLive.postValue(Screen.MainNav)
    runCatching { setUpdateFor(Date()) }
}
