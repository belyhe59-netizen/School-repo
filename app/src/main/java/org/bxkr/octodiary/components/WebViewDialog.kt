package org.bxkr.octodiary.components

import androidx.compose.ui.platform.LocalContext
import org.bxkr.octodiary.authPrefs
import org.bxkr.octodiary.get

import android.annotation.SuppressLint
import android.content.Context
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.Diary
import org.bxkr.octodiary.R
import org.bxkr.octodiary.security.SecureTokenStore
import org.bxkr.octodiary.watch.hasWatchWebView

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebViewDialog(url: String, onDismissRequest: () -> Unit) {
    var currentUrl by remember { mutableStateOf(url) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    BackHandler {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            onDismissRequest()
        }
    }

    val context = LocalContext.current
    val resolvedSubsystem = remember(context) {
        if (DataService.hasProfile) DataService.subsystem
        else Diary.values().getOrElse(context.authPrefs.get<Int>("subsystem") ?: 0) { Diary.MES }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(
                            if (resolvedSubsystem == Diary.MES) R.string.mes_material
                            else R.string.lesson_materials
                        )
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { onDismissRequest() }) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            stringResource(R.string.back)
                        )
                    }
                },
                actions = {
                    val clipboardManager = LocalClipboardManager.current
                    TooltipBox(
                        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                        tooltip = {
                            PlainTooltip {
                                Text(stringResource(id = R.string.copy_link))
                            }
                        },
                        state = rememberTooltipState()
                    ) {
                        IconButton(onClick = {
                            clipboardManager.setText(AnnotatedString(currentUrl))
                        }) {
                            Icon(
                                Icons.Rounded.Link,
                                stringResource(R.string.copy_link)
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        Surface(
            Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            Column {
                val webViewOk = remember(context) { context.hasWatchWebView() }
                if (!webViewOk) {
                    Text(
                        text = "Встроенный WebView отсутствует на этих часах. Ссылку можно скопировать сверху.",
                        modifier = Modifier.padding(16.dp)
                    )
                } else {
                    AndroidView(
                        factory = {
                            runCatching {
                                it.webViewFactory(url) { newUrl -> currentUrl = newUrl }
                                    .also { wv -> webViewRef = wv }
                            }.getOrElse { _ -> android.view.View(it) }
                        },
                        onRelease = { view ->
                            (view as? WebView)?.let { wv ->
                                runCatching {
                                    wv.stopLoading()
                                    wv.destroy()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun Context.webViewFactory(url: String, urlListener: (String) -> Unit): WebView {
    return WebView(this).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        webViewClient = object : WebViewClient() {
            override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                urlListener(url ?: "")
                super.doUpdateVisitedHistory(view, url, isReload)
            }
        }
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        val sub = if (DataService.hasProfile) DataService.subsystem
        else Diary.values().getOrElse(authPrefs.get<Int>("subsystem") ?: 0) { Diary.MES }
        val tok = DataService.token.ifBlank {
            SecureTokenStore.getSecret(this@webViewFactory, SecureTokenStore.KEY_ACCESS_TOKEN).orEmpty()
        }
        val cookieHost = if (sub == Diary.MES) ".mos.ru" else ".mosreg.ru"
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            if (tok.isNotBlank()) {
                setCookie(cookieHost, "aupd_token=$tok; Secure")
            }
            setCookie(cookieHost, "aupd_current_role=2:1; Secure")
            flush()
        }
        loadUrl(url)
    }
}
