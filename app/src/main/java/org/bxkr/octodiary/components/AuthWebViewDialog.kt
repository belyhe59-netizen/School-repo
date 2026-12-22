package org.bxkr.octodiary.components

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Message
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.bxkr.octodiary.Diary
import org.bxkr.octodiary.R
import org.bxkr.octodiary.isLikelyJwt
import org.bxkr.octodiary.screens.CallbackType
import org.bxkr.octodiary.ui.cosmic.LiquidGlassCard
import org.bxkr.octodiary.ui.cosmic.LiquidGlassIconButton
import org.bxkr.octodiary.ui.cosmic.LiquidGlassPrimaryButton
import org.bxkr.octodiary.ui.theme.amoled.LocalAmoledGlow
import org.bxkr.octodiary.watch.hasWatchWebView
import java.util.concurrent.atomic.AtomicBoolean

data class AuthWebViewRequest(
    val url: String,
    val diary: Diary,
    val expectedCallback: CallbackType,
)

/**
 * In-app OAuth WebView so `dnevnik-mes://` / `rt.schoolboy.app://` and portal callbacks
 * are intercepted cleanly without conflicting OS intent filters.
 */
@Composable
fun AuthWebViewDialog(
    request: AuthWebViewRequest,
    onAuthCode: (code: String, state: String?, type: CallbackType, diary: Diary) -> Unit,
    onDirectToken: (token: String, diary: Diary) -> Unit,
    onDismiss: () -> Unit,
) {
    var progress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var pageError by remember { mutableStateOf<String?>(null) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    BackHandler {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            onDismiss()
        }
    }

    Scaffold(
        containerColor = Color.Black,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black)
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LiquidGlassIconButton(onClick = onDismiss) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.close),
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.auth),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                            Text(
                                text = stringResource(request.diary.title),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.6f)
                            )
                        }
                    }
                    LiquidGlassIconButton(
                        onClick = {
                            pageError = null
                            webViewRef?.reload()
                        }
                    ) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = "Refresh",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (isLoading) {
                    LinearProgressIndicator(
                        progress = { (progress / 100f).coerceIn(0.05f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = Color.White,
                        trackColor = Color.White.copy(alpha = 0.08f)
                    )
                }
            }
        }
    ) { padding ->
        Box(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .background(Color.Black)
        ) {
            val ctx = LocalContext.current
            val webViewAvailable = remember(ctx) { ctx.hasWatchWebView() }
            if (!webViewAvailable) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "WebView недоступен на часах",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Используйте «Вход по Wi-Fi» с телефона или введите Bearer-токен.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                        Spacer(Modifier.height(12.dp))
                        LiquidGlassPrimaryButton(
                            text = stringResource(R.string.close),
                            modifier = Modifier.fillMaxWidth(),
                            onClick = onDismiss
                        )
                    }
                }
            } else {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { viewCtx ->
                        runCatching {
                            createAuthWebView(
                                ctx = viewCtx,
                                request = request,
                                onProgress = { p, loading ->
                                    progress = p
                                    isLoading = loading
                                },
                                onError = { err -> pageError = err },
                                onAuthCode = onAuthCode,
                                onDirectToken = onDirectToken
                            ).also { webViewRef = it }
                        }.getOrElse { err ->
                            pageError = "Не удалось открыть WebView: ${err.message ?: "нет компонента"}"
                            android.view.View(viewCtx)
                        }
                    },
                    onRelease = { view ->
                        (view as? WebView)?.let { wv ->
                            runCatching {
                                wv.stopLoading()
                                wv.destroy()
                            }
                        }
                    }
                )
            }

            pageError?.let { err ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xE6000000))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Ошибка загрузки страницы входа",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                        Spacer(Modifier.height(16.dp))
                        LiquidGlassPrimaryButton(
                            text = stringResource(R.string.try_again),
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                pageError = null
                                webViewRef?.loadUrl(request.url)
                            }
                        )
                    }
                }
            }
        }
    }
}

private fun parseParamsFromFragment(fragment: String?): Map<String, String> {
    if (fragment.isNullOrBlank()) return emptyMap()
    val clean = fragment.substringAfter('?', fragment).trimStart('#', '/')
    return clean.split('&')
        .mapNotNull { part ->
            val idx = part.indexOf('=')
            if (idx <= 0) return@mapNotNull null
            val key = Uri.decode(part.substring(0, idx))
            val value = Uri.decode(part.substring(idx + 1))
            key to value
        }
        .toMap()
}

private fun extractParam(uri: Uri, fragmentMap: Map<String, String>, name: String): String? {
    return uri.getQueryParameter(name)?.takeIf { it.isNotBlank() }
        ?: fragmentMap[name]?.takeIf { it.isNotBlank() }
}

@SuppressLint("SetJavaScriptEnabled")
private fun createAuthWebView(
    ctx: android.content.Context,
    request: AuthWebViewRequest,
    onProgress: (Int, Boolean) -> Unit,
    onError: (String) -> Unit,
    onAuthCode: (String, String?, CallbackType, Diary) -> Unit,
    onDirectToken: (String, Diary) -> Unit,
): WebView {
    val handled = AtomicBoolean(false)
    var activePopup: WebView? = null

    return WebView(ctx).apply {
        addOnAttachStateChangeListener(object : android.view.View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: android.view.View) {}
            override fun onViewDetachedFromWindow(v: android.view.View) {
                runCatching { activePopup?.destroy() }
                activePopup = null
            }
        })
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.databaseEnabled = true
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
        settings.javaScriptCanOpenWindowsAutomatically = true
        settings.setSupportMultipleWindows(true)
        // Strip "; wv" marker so ESIA/Gosuslugi/kauth treats this as mobile browser
        settings.userAgentString = settings.userAgentString
            .replace("; wv)", ")")
            .replace("Version/4.0 ", "")

        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(this, true)

        webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                onProgress(newProgress, newProgress < 100)
            }

            override fun onCloseWindow(window: WebView?) {
                runCatching { window?.destroy() }
                if (activePopup === window) activePopup = null
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?,
            ): Boolean {
                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                runCatching { activePopup?.destroy() }
                val tempWebView = WebView(ctx).apply {
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            w: WebView?,
                            req: WebResourceRequest?,
                        ): Boolean {
                            val popupUrl = req?.url?.toString()
                            if (!popupUrl.isNullOrBlank()) {
                                view?.loadUrl(popupUrl)
                            }
                            runCatching { w?.destroy() }
                            if (activePopup === w) activePopup = null
                            return true
                        }
                    }
                }
                activePopup = tempWebView
                transport.webView = tempWebView
                resultMsg.sendToTarget()
                return true
            }
        }

        webViewClient = object : WebViewClient() {
            private fun tryIntercept(uri: Uri?): Boolean {
                uri ?: return false
                val scheme = uri.scheme?.lowercase() ?: return false
                val host = uri.host?.lowercase().orEmpty()
                val path = uri.path?.lowercase().orEmpty()
                val fragmentMap = parseParamsFromFragment(uri.fragment)

                android.util.Log.d("AuthWebView", "Navigate: $scheme://$host$path")

                val isCustomRedirect = scheme == "dnevnik-mes" || scheme == "rt.schoolboy.app"

                // CRITICAL: Do NOT intercept HTTPS intermediate callbacks like
                // https://authedu.mosreg.ru/v3/auth/esia/callback?code=...
                // Let the server process them and issue the final dnevnik-mes:// redirect.
                if (isCustomRedirect) {
                    val directToken = extractParam(uri, fragmentMap, "token")
                        ?: extractParam(uri, fragmentMap, "access_token")
                    val code = extractParam(uri, fragmentMap, "code")
                    val state = extractParam(uri, fragmentMap, "state")
                    val authErr = extractParam(uri, fragmentMap, "error_description")
                        ?: extractParam(uri, fragmentMap, "error")

                    if (!directToken.isNullOrBlank() && isLikelyJwt(directToken)) {
                        if (handled.compareAndSet(false, true)) {
                            cookieManager.flush()
                            onDirectToken(directToken, request.diary)
                        }
                        return true
                    }

                    if (!code.isNullOrBlank()) {
                        val callbackType = CallbackType.values().firstOrNull {
                            it.host.equals(host, ignoreCase = true)
                        } ?: request.expectedCallback
                        if (handled.compareAndSet(false, true)) {
                            cookieManager.flush()
                            onAuthCode(code, state, callbackType, request.diary)
                        }
                        return true
                    }

                    if (!authErr.isNullOrBlank()) {
                        onError("Сервер авторизации вернул ошибку: $authErr")
                        return true
                    }

                    // Swallow unhandled custom scheme without launching external activity
                    return true
                }

                // On HTTPS portal redirects, ONLY intercept if a complete JWT token is explicitly returned
                if ((scheme == "http" || scheme == "https") &&
                    (host == "mosreg.ru" || host.endsWith(".mosreg.ru") ||
                        host == "mos.ru" || host.endsWith(".mos.ru") ||
                        host == "localhost")
                ) {
                    val directToken = extractParam(uri, fragmentMap, "token")
                        ?: extractParam(uri, fragmentMap, "access_token")
                    if (!directToken.isNullOrBlank() && isLikelyJwt(directToken)) {
                        if (handled.compareAndSet(false, true)) {
                            cookieManager.flush()
                            onDirectToken(directToken, request.diary)
                        }
                        return true
                    }
                    return false
                }

                if (scheme != "http" && scheme != "https") {
                    val safeSchemes = setOf("gosuslugi", "esia", "dnevnik-mes")
                    if (scheme in safeSchemes) {
                        runCatching {
                            ctx.startActivity(Intent(Intent.ACTION_VIEW, uri))
                        }
                    }
                    return true
                }
                return false
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                req: WebResourceRequest?,
            ): Boolean {
                return tryIntercept(req?.url)
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                onProgress(15, true)
                url?.let {
                    runCatching { Uri.parse(it) }.getOrNull()?.let { uri ->
                        if (tryIntercept(uri)) {
                            view?.stopLoading()
                        }
                    }
                }
                super.onPageStarted(view, url, favicon)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                onProgress(100, false)
                CookieManager.getInstance().flush()
                super.onPageFinished(view, url)
            }

            override fun onReceivedError(
                view: WebView?,
                req: WebResourceRequest?,
                error: WebResourceError?,
            ) {
                if (req?.isForMainFrame == true) {
                    val failedScheme = req.url?.scheme?.lowercase()
                    if (failedScheme != "dnevnik-mes" && failedScheme != "rt.schoolboy.app") {
                        onError("${error?.description ?: "Не удалось загрузить страницу"} (${error?.errorCode ?: -1})")
                    }
                }
            }

            override fun onReceivedHttpError(
                view: WebView?,
                req: WebResourceRequest?,
                errorResponse: WebResourceResponse?,
            ) {
                if (req?.isForMainFrame == true && (errorResponse?.statusCode ?: 200) >= 500) {
                    onError("Сервер авторизации временно недоступен (HTTP ${errorResponse?.statusCode})")
                }
            }
        }

        loadUrl(request.url)
    }
}
