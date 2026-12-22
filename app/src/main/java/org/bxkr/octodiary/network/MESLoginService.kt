package org.bxkr.octodiary.network

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalContext
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.Diary
import org.bxkr.octodiary.authPrefs
import org.bxkr.octodiary.authWebViewRequestLive
import org.bxkr.octodiary.baseEnqueue
import org.bxkr.octodiary.components.AuthWebViewRequest
import org.bxkr.octodiary.encodeToBase64
import org.bxkr.octodiary.get
import org.bxkr.octodiary.getRandomString
import org.bxkr.octodiary.hash
import org.bxkr.octodiary.mainPrefs
import org.bxkr.octodiary.models.auth.RegisterBody
import org.bxkr.octodiary.models.auth.SchoolAuthBody
import org.bxkr.octodiary.models.auth.UserAuthenticationForMobileRequest
import org.bxkr.octodiary.network.NetworkService.MESAPIConfig
import org.bxkr.octodiary.network.interfaces.SchoolSessionAPI
import org.bxkr.octodiary.save
import org.bxkr.octodiary.saveSync
import org.bxkr.octodiary.screens.CallbackType
import org.bxkr.octodiary.security.SecureTokenStore
import org.bxkr.octodiary.widget.WidgetUpdater

object MESLoginService {
    fun logInWithMosRu(context: Context, onError: ((String) -> Unit)? = null) {
        val issueCall = NetworkService.mosAuthApi().register(
            body = RegisterBody(
                softwareId = MESAPIConfig.SOFTWARE_ID,
                deviceType = MESAPIConfig.DEVICE_TYPE,
                softwareStatement = MESAPIConfig.MOCK_SOFTWARE_STATEMENT
            ),
            authHeader = MESAPIConfig.AUTH_ISSUER_SECRET
        )
        issueCall.baseEnqueue(
            errorFunction = { errorBody, httpCode, className ->
                val msg = "$httpCode: ${runCatching { errorBody.string() }.getOrDefault("")}"
                Log.e(className ?: "MESLoginService", msg)
                onError?.invoke(msg)
            },
            noConnectionFunction = { t, className ->
                Log.e(className ?: "MESLoginService", t.message ?: "Connection error")
                onError?.invoke(t.message ?: "Connection error")
            }
        ) { body ->
            val codeVerifier = getRandomString(80)
            val codeChallenge = encodeToBase64(hash(codeVerifier))
            context.authPrefs.saveSync(
                "code_verifier" to codeVerifier,
                "client_id" to body.clientId,
                "pending_diary" to Diary.MES.ordinal
            )
            SecureTokenStore.putSecret(context, SecureTokenStore.KEY_CLIENT_SECRET, body.clientSecret)
            val openUri = Uri.parse(NetworkService.BaseUrl.MOS_AUTH + "sps/oauth/ae")
                .buildUpon()
                .appendQueryParameter("scope", MESAPIConfig.SCOPE)
                .appendQueryParameter("access_type", MESAPIConfig.ACCESS_TYPE)
                .appendQueryParameter("response_type", MESAPIConfig.RESPONSE_TYPE)
                .appendQueryParameter("client_id", body.clientId)
                .appendQueryParameter("redirect_uri", MESAPIConfig.REDIRECT_URI)
                .appendQueryParameter("prompt", MESAPIConfig.PROMPT)
                .appendQueryParameter("code_challenge", codeChallenge)
                .appendQueryParameter("code_challenge_method", MESAPIConfig.CODE_CHALLENGE_METHOD)
                .appendQueryParameter("bip_action_hint", MESAPIConfig.BIP_ACTION_HINT)
                .build()
            authWebViewRequestLive.postValue(
                AuthWebViewRequest(
                    url = openUri.toString(),
                    diary = Diary.MES,
                    expectedCallback = CallbackType.MosRu
                )
            )
        }
    }

    @Composable
    fun MosExchangeToken(
        code: String,
        hasToken: MutableState<Boolean>,
        onError: (String) -> Unit = {},
    ) {
        val context = LocalContext.current
        LaunchedEffect(code) {
            val prefs = context.getSharedPreferences("auth", Context.MODE_PRIVATE)
            val codeVerifier = prefs.getString("code_verifier", "").orEmpty()
            val clientId = prefs.getString("client_id", "").orEmpty()
            val clientSecret = SecureTokenStore.getSecret(context, SecureTokenStore.KEY_CLIENT_SECRET).orEmpty()
            if (codeVerifier.isBlank() || clientId.isBlank() || clientSecret.isBlank()) {
                onError("Missing OAuth state; please try logging in again.")
                return@LaunchedEffect
            }

            val authHeader = okhttp3.Credentials.basic(clientId, clientSecret, Charsets.UTF_8)

            val exchangeCall = NetworkService.mosAuthApi().tokenExchange(
                grantType = MESAPIConfig.GRANT_TYPE_CODE,
                redirectUri = MESAPIConfig.REDIRECT_URI,
                code = code,
                codeVerifier = codeVerifier,
                authHeader = authHeader
            )
            exchangeCall.baseEnqueue(
                errorFunction = { errorBody, httpCode, _ ->
                    onError("HTTP $httpCode: ${runCatching { errorBody.string() }.getOrDefault("")}")
                },
                noConnectionFunction = { t, _ ->
                    onError(t.message ?: "Network error")
                }
            ) { body ->
                SecureTokenStore.putSecret(context, SecureTokenStore.KEY_MOS_REFRESH_TOKEN, body.refreshToken)
                mosToMesToken(
                    context = context,
                    mosToken = body.accessToken,
                    hasToken = hasToken,
                    onError = onError
                )
            }
        }
    }

    private fun mosToMesToken(
        context: Context,
        mosToken: String,
        hasToken: MutableState<Boolean> = mutableStateOf(false),
        onError: (String) -> Unit = {},
        onSet: () -> Unit = {},
    ) {
        val schoolAuthCall =
            NetworkService.schoolSessionApi(SchoolSessionAPI.getBaseUrl(Diary.MES)).mosTokenToMes(
                SchoolAuthBody(
                    UserAuthenticationForMobileRequest(
                        mosAccessToken = mosToken
                    )
                )
            )
        schoolAuthCall.baseEnqueue(
            errorFunction = { errorBody, httpCode, _ ->
                onError("HTTP $httpCode: ${runCatching { errorBody.string() }.getOrDefault("")}")
            },
            noConnectionFunction = { t, _ ->
                onError(t.message ?: "Network error")
            }
        ) { body ->
            val token = body.userAuthenticationForMobileResponse.meshAccessToken
            context.authPrefs.saveSync(
                "auth" to true,
                "subsystem" to Diary.MES.ordinal
            )
            SecureTokenStore.putSecret(context, SecureTokenStore.KEY_ACCESS_TOKEN, token)
            context.mainPrefs.saveSync(
                "first_launch" to false,
                "demo" to false
            )
            hasToken.value = true
            onSet()
            runCatching { WidgetUpdater.requestImmediateRefresh(context) }
        }
    }

    /**
     * Refreshes MES token strictly using local `authPrefs` (never syncs credentials to remote server).
     */
    fun Context.refreshToken(onUpdated: () -> Unit) {
        val prefs = getSharedPreferences("auth", Context.MODE_PRIVATE)
        val clientId = prefs.getString("client_id", null)
        val clientSecret = SecureTokenStore.getSecret(this, SecureTokenStore.KEY_CLIENT_SECRET)
        val refreshToken = SecureTokenStore.getSecret(this, SecureTokenStore.KEY_MOS_REFRESH_TOKEN)

        if (clientId.isNullOrBlank() || clientSecret.isNullOrBlank() || refreshToken.isNullOrBlank()) {
            onUpdated()
            return
        }

        val authHeader = okhttp3.Credentials.basic(clientId, clientSecret, Charsets.UTF_8)
        val exchangeCall = NetworkService.mosAuthApi().tokenExchange(
            grantType = MESAPIConfig.GRANT_TYPE_REFRESH,
            refreshToken = refreshToken,
            authHeader = authHeader
        )
        exchangeCall.baseEnqueue(
            errorFunction = { _, _, _ -> onUpdated() },
            noConnectionFunction = { _, _ -> onUpdated() }
        ) { body ->
            SecureTokenStore.putSecret(this@refreshToken, SecureTokenStore.KEY_MOS_REFRESH_TOKEN, body.refreshToken)
            mosToMesToken(
                context = this@refreshToken,
                mosToken = body.accessToken,
                onError = { onUpdated() },
                onSet = {
                    val newToken = SecureTokenStore.getSecret(this@refreshToken, SecureTokenStore.KEY_ACCESS_TOKEN)
                    if (!newToken.isNullOrBlank()) {
                        DataService.token = newToken
                    }
                    onUpdated()
                }
            )
        }
    }
}
