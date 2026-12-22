package org.bxkr.octodiary.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.bxkr.octodiary.Diary
import org.bxkr.octodiary.R
import org.bxkr.octodiary.Screen
import org.bxkr.octodiary.components.ErrorMessage
import org.bxkr.octodiary.network.MESLoginService.MosExchangeToken
import org.bxkr.octodiary.network.MySchoolLoginService.EsiaExchangeToken
import org.bxkr.octodiary.screenLive
import org.bxkr.octodiary.ui.cosmic.InlineLoadingIndicator
import org.bxkr.octodiary.ui.cosmic.LiquidGlassPrimaryButton

data class AuthCallbackPayload(
    val code: String,
    val state: String?,
    val type: CallbackType,
    val diary: Diary,
)

@Composable
fun CallbackScreen(
    code: String,
    state: String?,
    type: CallbackType,
    diary: Diary?,
) {
    val hasToken = remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    if (!hasToken.value && errorText == null) {
        when (type) {
            CallbackType.MosRu -> MosExchangeToken(code, hasToken) { errorText = it }
            CallbackType.Esia -> EsiaExchangeToken(code, state, diary, hasToken) { errorText = it }
        }
    }

    LaunchedEffect(hasToken.value) {
        if (hasToken.value) {
            screenLive.value = Screen.MainNav
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color.Transparent
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            when {
                errorText != null -> {
                    ErrorMessage(errorText = errorText!!)
                    Spacer(Modifier.height(16.dp))
                    LiquidGlassPrimaryButton(
                        text = stringResource(R.string.back),
                        modifier = Modifier.fillMaxWidth(0.75f),
                        onClick = { screenLive.value = Screen.Login }
                    )
                }
                !hasToken.value -> {
                    InlineLoadingIndicator(label = "Loading")
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.exchanging_code_to_token),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

enum class CallbackType(val host: String) {
    MosRu("oauth2redirect"),
    Esia("authRegionRedirect")
}
