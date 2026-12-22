package org.bxkr.octodiary.network

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.ui.platform.LocalContext
import org.bxkr.octodiary.Diary
import org.bxkr.octodiary.Screen
import org.bxkr.octodiary.authPrefs
import org.bxkr.octodiary.authWebViewRequestLive
import org.bxkr.octodiary.baseEnqueue
import org.bxkr.octodiary.components.AuthWebViewRequest
import org.bxkr.octodiary.get
import org.bxkr.octodiary.mainPrefs
import org.bxkr.octodiary.network.NetworkService.MySchoolAPIConfig.LOGIN_PASSWORD_TEMPLATE
import org.bxkr.octodiary.network.interfaces.SecondaryAPI
import org.bxkr.octodiary.sanitizeHttpHeaderToken
import org.bxkr.octodiary.saveSync
import org.bxkr.octodiary.screenLive
import org.bxkr.octodiary.screens.CallbackType
import org.bxkr.octodiary.security.SecureTokenStore
import org.bxkr.octodiary.widget.WidgetUpdater
import java.util.UUID

object MySchoolLoginService {
    fun logInWithEsia(context: Context, diary: Diary) {
        val guid = UUID.randomUUID().toString()
        context.authPrefs.saveSync(
            "state" to guid,
            "pending_diary" to diary.ordinal
        )
        val url = NetworkService.MySchoolAPIConfig.run {
            ESIA_AUTH_URL_TEMPLATE.format(
                SecondaryAPI.getBaseUrl(diary), REDIRECT_URI, guid
            )
        }
        authWebViewRequestLive.postValue(
            AuthWebViewRequest(
                url = url,
                diary = diary,
                expectedCallback = CallbackType.Esia
            )
        )
    }

    @Composable
    fun EsiaExchangeToken(
        code: String,
        stateOverride: String?,
        diaryHint: Diary?,
        hasToken: MutableState<Boolean>,
        onError: (String) -> Unit = {},
    ) {
        val context = LocalContext.current
        LaunchedEffect(code, stateOverride) {
            val savedState = stateOverride?.takeIf { it.isNotBlank() }
                ?: context.authPrefs.get<String>("state")
            if (savedState.isNullOrBlank()) {
                onError("Потерян state авторизации; попробуйте войти снова.")
                return@LaunchedEffect
            }
            val resolvedDiary = diaryHint ?: context.authPrefs.get<Int>("pending_diary")
                ?.let { Diary.values().getOrNull(it) }
                ?: Diary.MySchool

            NetworkService.secondaryApi(SecondaryAPI.getBaseUrl(resolvedDiary)).esiaExchangeToken(
                code = code,
                state = savedState
            ).baseEnqueue(
                errorFunction = { errorBody, httpCode, _ ->
                    val detail = runCatching { errorBody.string() }.getOrDefault("")
                    onError("Ошибка обмена кода (HTTP $httpCode)${if (detail.isNotBlank()) ": $detail" else ""}")
                },
                noConnectionFunction = { t, _ ->
                    onError(t.message ?: "Ошибка сети при входе")
                }
            ) { exchange ->
                val jwt = sanitizeHttpHeaderToken(exchange.token)
                if (jwt.isBlank()) {
                    onError("Сервер вернул пустой токен авторизации")
                    return@baseEnqueue
                }
                context.authPrefs.saveSync(
                    "auth" to true,
                    "subsystem" to resolvedDiary.ordinal,
                    "pending_diary" to null,
                    "state" to null
                )
                SecureTokenStore.putSecret(context, SecureTokenStore.KEY_ACCESS_TOKEN, jwt)
                context.mainPrefs.saveSync(
                    "first_launch" to false,
                    "demo" to false
                )
                runCatching { WidgetUpdater.requestImmediateRefresh(context) }
                hasToken.value = true
            }
        }
    }

    fun saveDirectTokenAndOpen(
        context: Context,
        token: String,
        diary: Diary,
    ) {
        val cleanToken = sanitizeHttpHeaderToken(token)
        if (cleanToken.isBlank()) {
            screenLive.value = Screen.Login
            return
        }
        context.authPrefs.saveSync(
            "auth" to true,
            "subsystem" to diary.ordinal,
            "pending_diary" to null,
            "state" to null
        )
        SecureTokenStore.putSecret(context, SecureTokenStore.KEY_ACCESS_TOKEN, cleanToken)
        context.mainPrefs.saveSync(
            "first_launch" to false,
            "demo" to false
        )
        runCatching { WidgetUpdater.requestImmediateRefresh(context) }
        screenLive.value = Screen.MainNav
    }

    fun logInWithPassword(
        context: Context,
        demo: Boolean = false,
        demoDiary: Diary = Diary.MySchool,
    ) {
        if (demo) {
            return context.logInDemo(demoDiary)
        }
        val guid = UUID.randomUUID().toString()
        context.authPrefs.saveSync(
            "state" to guid,
            "pending_diary" to Diary.MySchool.ordinal
        )
        authWebViewRequestLive.postValue(
            AuthWebViewRequest(
                url = LOGIN_PASSWORD_TEMPLATE.format(guid),
                diary = Diary.MySchool,
                expectedCallback = CallbackType.Esia
            )
        )
    }

    private fun Context.logInDemo(diary: Diary) {
        authPrefs.saveSync(
            "auth" to true,
            "subsystem" to diary.ordinal
        )
        SecureTokenStore.putSecret(this, SecureTokenStore.KEY_ACCESS_TOKEN, "demo_token")
        mainPrefs.saveSync(
            "first_launch" to false,
            "demo" to true
        )
        screenLive.postValue(Screen.MainNav)
    }
}
