package org.bxkr.octodiary.watch

import android.content.Context
import android.os.Build
import android.webkit.WebView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.bxkr.octodiary.BuildConfig
import org.bxkr.octodiary.Diary
import org.bxkr.octodiary.isLikelyJwt
import org.bxkr.octodiary.network.NetworkService
import org.bxkr.octodiary.network.interfaces.SecondaryAPI
import org.bxkr.octodiary.sanitizeHttpHeaderToken
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.UUID

sealed class WatchPairingSubmission {
    data class DirectToken(val token: String, val diary: Diary) : WatchPairingSubmission()
    data class AuthCode(val code: String, val state: String?, val diary: Diary) : WatchPairingSubmission()
    data class Invalid(val message: String) : WatchPairingSubmission()
}

/**
 * Pure JVM parser for Wi-Fi pairing submissions and deep-link auth payloads.
 * Accepts either a raw Bearer JWT token or an OAuth/ESIA callback URL containing `code=` or `token=`.
 * Strips whitespace inside PIN input so spaced digits copied from the watch screen ("4 8 2 1") match.
 */
fun parsePairingSubmission(
    pinInput: String?,
    expectedPin: String,
    diaryParam: String?,
    secretInput: String?,
): WatchPairingSubmission {
    val cleanPin = pinInput?.filter { !it.isWhitespace() }.orEmpty()
    val cleanExpected = expectedPin.filter { !it.isWhitespace() }
    if (cleanPin.isEmpty() || cleanPin != cleanExpected) {
        return WatchPairingSubmission.Invalid("Неверный 4-значный PIN с экрана часов.")
    }

    val diary = resolveDiaryParam(diaryParam)
    val rawSecret = secretInput?.trim().orEmpty()
    if (rawSecret.isEmpty()) {
        return WatchPairingSubmission.Invalid("Вставьте Bearer-токен или ссылку редиректа после входа.")
    }

    val unprefixed = if (rawSecret.startsWith("Bearer ", ignoreCase = true)) {
        rawSecret.substring(7).trim()
    } else {
        rawSecret
    }

    // Check if user pasted a callback URL or query/fragment string
    if (unprefixed.contains("://") ||
        unprefixed.contains("code=") ||
        unprefixed.contains("token=") ||
        unprefixed.contains("access_token=")
    ) {
        val params = extractUrlParams(unprefixed)
        val urlToken = params["token"] ?: params["access_token"]
        if (!urlToken.isNullOrBlank()) {
            val clean = sanitizeHttpHeaderToken(urlToken)
            if (isLikelyJwt(clean)) {
                return WatchPairingSubmission.DirectToken(clean, diary)
            }
        }
        val code = params["code"]?.trim()
        if (!code.isNullOrBlank()) {
            val state = params["state"]?.trim()?.takeIf { it.isNotBlank() }
            return WatchPairingSubmission.AuthCode(code = code, state = state, diary = diary)
        }
    }

    val sanitized = sanitizeHttpHeaderToken(unprefixed)
    if (isLikelyJwt(sanitized)) {
        return WatchPairingSubmission.DirectToken(sanitized, diary)
    }

    return WatchPairingSubmission.Invalid(
        "Не удалось распознать JWT-токен или код авторизации. Проверьте вставленную строку."
    )
}

fun resolveDiaryParam(diaryParam: String?): Diary {
    return when (diaryParam?.trim()?.lowercase()) {
        "mes", "mos", "mosru", "moscow", "1" -> Diary.MES
        else -> Diary.MySchool
    }
}

internal fun extractUrlParams(input: String): Map<String, String> {
    val result = LinkedHashMap<String, String>()
    val queryAndFrag = when {
        input.contains('?') -> input.substringAfter('?')
        input.contains('#') -> input.substringAfter('#')
        else -> input
    }
    val segments = queryAndFrag.split('#', '&')
    for (segment in segments) {
        val cleaned = segment.trimStart('?', '/', '#')
        val idx = cleaned.indexOf('=')
        if (idx <= 0) continue
        val key = decodeFormPart(cleaned.substring(0, idx)).trim()
        val value = decodeFormPart(cleaned.substring(idx + 1)).trim()
        if (key.isNotEmpty() && value.isNotEmpty()) {
            result[key] = value
        }
    }
    return result
}

internal fun decodeFormPart(raw: String): String {
    return runCatching { URLDecoder.decode(raw, StandardCharsets.UTF_8.name()) }.getOrDefault(raw)
}

fun findLocalWifiIp(): String? {
    return runCatching {
        val candidates = mutableListOf<Pair<Int, String>>()
        val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
        while (interfaces.hasMoreElements()) {
            val iface = interfaces.nextElement()
            if (!iface.isUp || iface.isLoopback || iface.isVirtual) continue
            val name = iface.name.orEmpty().lowercase()
            if (name.startsWith("tun") || name.startsWith("tap") || name.startsWith("ppp")) continue
            val addrs = iface.inetAddresses
            while (addrs.hasMoreElements()) {
                val addr = addrs.nextElement()
                if (addr is Inet4Address && !addr.isLoopbackAddress) {
                    val host = addr.hostAddress ?: continue
                    val score = when {
                        name.startsWith("wlan") || name.startsWith("wifi") -> 100
                        host.startsWith("192.168.") -> 80
                        host.startsWith("10.") -> 70
                        host.startsWith("172.") -> 60
                        else -> 30
                    }
                    candidates += score to host
                }
            }
        }
        candidates.maxByOrNull { it.first }?.second
    }.getOrNull()
}

/**
 * Checks safely whether this Wear OS device has an enabled, usable system WebView provider.
 * Prevents MissingWebViewPackageException crashes on stripped watch firmwares.
 */
fun Context.hasWatchWebView(): Boolean {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val pkg = WebView.getCurrentWebViewPackage()
            if (pkg != null && (pkg.applicationInfo?.enabled != false)) return true
        }
        val pm = packageManager
        val knownProviders = listOf(
            "com.google.android.webview",
            "com.android.webview",
            "com.android.chrome"
        )
        knownProviders.any { name ->
            runCatching {
                val info = pm.getPackageInfo(name, 0)
                info.applicationInfo?.enabled != false
            }.getOrDefault(false)
        }
    } catch (_: Throwable) {
        false
    }
}

/**
 * Lightweight local LAN HTTP server for signing in on Xiaomi Watch 2 from a phone or PC browser.
 * Runs exclusively on local Wi-Fi, requires an ephemeral 4-digit PIN, reuses port 8788 cleanly,
 * and closes automatically when pairing succeeds or the screen is dismissed.
 */
class WatchPairingServer {
    private val random = SecureRandom()
    val pin: String = (1000 + random.nextInt(9000)).toString()
    val stateGuid: String = UUID.randomUUID().toString()

    @Volatile
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null

    @Volatile
    var boundPort: Int = 8788
        private set

    fun start(
        scope: CoroutineScope,
        selectedDiary: () -> Diary,
        onStarted: (ip: String?, port: Int) -> Unit,
        onError: (String) -> Unit,
        onPaired: (WatchPairingSubmission) -> Unit,
        onClientEvent: ((String) -> Unit)? = null,
    ) {
        stop()
        acceptJob = scope.launch(Dispatchers.IO) {
            val socket = openReusableSocket(8788)
                .recoverCatching { openReusableSocket(0).getOrThrow() }
                .getOrElse { err ->
                    onError(err.message ?: "Не удалось открыть локальный порт")
                    return@launch
                }
            serverSocket = socket
            boundPort = socket.localPort
            val ip = findLocalWifiIp()
            onStarted(ip, boundPort)

            while (isActive && !socket.isClosed) {
                val client = try {
                    socket.accept()
                } catch (_: SocketException) {
                    break
                } catch (_: Throwable) {
                    continue
                }
                launch(Dispatchers.IO) {
                    handleClient(client, selectedDiary(), onPaired, onClientEvent)
                }
            }
        }
    }

    private fun openReusableSocket(port: Int): Result<ServerSocket> = runCatching {
        ServerSocket().apply {
            reuseAddress = true
            bind(InetSocketAddress(port))
        }
    }

    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
    }

    private fun handleClient(
        socket: Socket,
        defaultDiary: Diary,
        onPaired: (WatchPairingSubmission) -> Unit,
        onClientEvent: ((String) -> Unit)?,
    ) {
        socket.use { client ->
            client.soTimeout = 10_000
            val remoteIp = runCatching { client.inetAddress?.hostAddress }.getOrNull().orEmpty()
            val input = BufferedInputStream(client.getInputStream())
            val requestBytes = readHttpRequest(input)
            if (requestBytes.isEmpty()) return

            val rawText = String(requestBytes, StandardCharsets.UTF_8)
            val headerEnd = rawText.indexOf("\r\n\r\n")
            val headerPart = if (headerEnd >= 0) rawText.substring(0, headerEnd) else rawText
            val bodyPart = if (headerEnd >= 0) rawText.substring(headerEnd + 4) else ""

            val lines = headerPart.lineSequence().toList()
            val requestLine = lines.firstOrNull().orEmpty()
            val parts = requestLine.split(' ')
            val method = parts.getOrNull(0)?.uppercase().orEmpty()
            val path = parts.getOrNull(1)?.substringBefore('?').orEmpty()
            val wantsJson = lines.any { line ->
                line.startsWith("Accept:", ignoreCase = true) &&
                    line.contains("application/json", ignoreCase = true)
            }

            val esiaUrl = NetworkService.MySchoolAPIConfig.run {
                ESIA_AUTH_URL_TEMPLATE.format(
                    SecondaryAPI.getBaseUrl(defaultDiary),
                    REDIRECT_URI,
                    stateGuid
                )
            }

            when {
                method == "GET" && path == "/ping" -> {
                    val version = runCatching { BuildConfig.VERSION_NAME }.getOrDefault("9.0.0-watch")
                    val diaryKey = if (defaultDiary == Diary.MES) "mes" else "myschool"
                    val json = """{"app":"myschool-watch","version":"${escapeJson(version)}","port":$boundPort,"status":"ready","diary":"$diaryKey"}"""
                    sendResponse(client, 200, "OK", "application/json; charset=utf-8", json)
                }
                method == "GET" && (path == "/" || path == "/index.html") -> {
                    onClientEvent?.invoke(
                        if (remoteIp.isNotBlank()) "Открыта форма входа ($remoteIp)" else "Открыта форма входа"
                    )
                    sendHtml(client, 200, "OK", buildPairingHtml(defaultDiary, esiaUrl, null, false))
                }
                method == "POST" && path == "/pair" -> {
                    val form = parseFormBody(bodyPart)
                    val submission = parsePairingSubmission(
                        pinInput = form["pin"],
                        expectedPin = pin,
                        diaryParam = form["diary"],
                        secretInput = form["secret"]
                    )
                    when (submission) {
                        is WatchPairingSubmission.Invalid -> {
                            onClientEvent?.invoke("Отклонено: ${submission.message}")
                            if (wantsJson) {
                                val json = """{"ok":false,"error":"${escapeJson(submission.message)}"}"""
                                sendResponse(client, 400, "Bad Request", "application/json; charset=utf-8", json)
                            } else {
                                sendHtml(
                                    client,
                                    400,
                                    "Bad Request",
                                    buildPairingHtml(defaultDiary, esiaUrl, submission.message, false)
                                )
                            }
                        }
                        is WatchPairingSubmission.DirectToken,
                        is WatchPairingSubmission.AuthCode -> {
                            val okMsg = "Данные переданы на часы Wear OS. Можно закрыть эту вкладку."
                            onClientEvent?.invoke("Сессия получена от устройства")
                            if (wantsJson) {
                                val json = """{"ok":true,"message":"${escapeJson(okMsg)}"}"""
                                sendResponse(client, 200, "OK", "application/json; charset=utf-8", json)
                            } else {
                                sendHtml(
                                    client,
                                    200,
                                    "OK",
                                    buildPairingHtml(defaultDiary, esiaUrl, okMsg, true)
                                )
                            }
                            onPaired(submission)
                        }
                    }
                }
                else -> {
                    if (wantsJson) {
                        sendResponse(client, 404, "Not Found", "application/json; charset=utf-8", """{"ok":false,"error":"Not Found"}""")
                    } else {
                        sendHtml(
                            client,
                            404,
                            "Not Found",
                            buildPairingHtml(defaultDiary, esiaUrl, "Страница не найдена.", false)
                        )
                    }
                }
            }
        }
    }

    private fun readHttpRequest(input: BufferedInputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(4096)
        var headerEndIdx = -1
        var contentLength = 0
        val maxBytes = 64 * 1024

        while (out.size() < maxBytes) {
            val read = input.read(buf)
            if (read <= 0) break
            out.write(buf, 0, read)
            val current = out.toByteArray()
            if (headerEndIdx < 0) {
                headerEndIdx = findHeaderEnd(current)
                if (headerEndIdx >= 0) {
                    val headers = String(current, 0, headerEndIdx, StandardCharsets.ISO_8859_1)
                    val clLine = headers.lineSequence().firstOrNull {
                        it.startsWith("Content-Length:", ignoreCase = true)
                    }
                    contentLength = clLine?.substringAfter(':')?.trim()?.toIntOrNull()?.coerceIn(0, 48 * 1024) ?: 0
                }
            }
            if (headerEndIdx >= 0) {
                val bodySize = current.size - (headerEndIdx + 4)
                if (bodySize >= contentLength) break
            }
        }
        return out.toByteArray()
    }

    private fun findHeaderEnd(bytes: ByteArray): Int {
        for (i in 0 until bytes.size - 3) {
            if (bytes[i] == '\r'.code.toByte() &&
                bytes[i + 1] == '\n'.code.toByte() &&
                bytes[i + 2] == '\r'.code.toByte() &&
                bytes[i + 3] == '\n'.code.toByte()
            ) {
                return i
            }
        }
        return -1
    }

    private fun parseFormBody(body: String): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        for (pair in body.split('&')) {
            val idx = pair.indexOf('=')
            if (idx <= 0) continue
            val k = decodeFormPart(pair.substring(0, idx))
            val v = decodeFormPart(pair.substring(idx + 1))
            map[k] = v
        }
        return map
    }

    private fun sendHtml(socket: Socket, code: Int, reason: String, html: String) {
        sendResponse(socket, code, reason, "text/html; charset=utf-8", html)
    }

    private fun sendResponse(socket: Socket, code: Int, reason: String, contentType: String, body: String) {
        val bodyBytes = body.toByteArray(StandardCharsets.UTF_8)
        val headers = buildString {
            append("HTTP/1.1 ").append(code).append(' ').append(reason).append("\r\n")
            append("Content-Type: ").append(contentType).append("\r\n")
            append("Content-Length: ").append(bodyBytes.size).append("\r\n")
            append("Connection: close\r\n")
            append("Cache-Control: no-store\r\n\r\n")
        }.toByteArray(StandardCharsets.ISO_8859_1)
        val out = socket.getOutputStream()
        out.write(headers)
        out.write(bodyBytes)
        out.flush()
    }

    private fun escapeHtml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun escapeJson(text: String): String = text
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("\n", "\\n")
        .replace("\r", "")

    private fun buildPairingHtml(
        defaultDiary: Diary,
        esiaUrl: String,
        notice: String?,
        success: Boolean,
    ): String {
        val msSelected = if (defaultDiary == Diary.MySchool) "selected" else ""
        val mesSelected = if (defaultDiary == Diary.MES) "selected" else ""
        val noticeBlock = if (!notice.isNullOrBlank()) {
            val borderColor = if (success) "#ffffff" else "#e55353"
            """<div class="notice" style="border-color:$borderColor">${escapeHtml(notice)}</div>"""
        } else {
            ""
        }

        return """<!DOCTYPE html>
<html lang="ru">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width, initial-scale=1" />
<title>MySchool Watch - Wi-Fi вход</title>
<style>
  * { box-sizing: border-box; }
  body {
    margin: 0; padding: 24px 16px;
    background: #000000; color: #ffffff;
    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
    display: flex; justify-content: center;
  }
  .card {
    width: 100%; max-width: 440px;
    border: 1px solid #262626; border-radius: 20px;
    padding: 20px; background: #0a0a0a;
  }
  .tag {
    font-family: monospace; font-size: 11px; letter-spacing: 0.14em;
    color: #9a9a9a; text-transform: uppercase;
  }
  h1 { margin: 8px 0 6px; font-size: 20px; font-weight: 600; }
  p { margin: 0 0 16px; font-size: 13px; line-height: 1.45; color: #b5b5b5; }
  label { display: block; font-size: 12px; color: #cccccc; margin: 12px 0 6px; }
  input, select, textarea {
    width: 100%; padding: 11px 12px;
    border-radius: 12px; border: 1px solid #303030;
    background: #000000; color: #ffffff; font-size: 14px;
    outline: none;
  }
  input:focus, select:focus, textarea:focus { border-color: #ffffff; }
  textarea { min-height: 104px; font-family: monospace; font-size: 12px; resize: vertical; }
  button {
    width: 100%; margin-top: 16px; padding: 13px;
    border-radius: 999px; border: 1px solid #ffffff;
    background: #ffffff; color: #000000;
    font-size: 14px; font-weight: 600; cursor: pointer;
  }
  .link-btn {
    display: block; text-align: center; text-decoration: none;
    margin-top: 10px; padding: 10px;
    border-radius: 999px; border: 1px solid #333333;
    color: #ffffff; font-size: 13px;
  }
  .notice {
    border: 1px solid #ffffff; border-radius: 12px;
    padding: 12px; margin-bottom: 14px; font-size: 13px; line-height: 1.4;
  }
</style>
</head>
<body>
  <div class="card">
    <div class="tag">MYSCHOOL WATCH · WEAR OS</div>
    <h1>Вход с телефона или ПК</h1>
    <p>Самый быстрый способ: откройте <b>MySchool Clean</b> на телефоне или ПК -> Настройки -> <b>Часы Wear OS</b> -> «Найти часы» и введите 4-значный PIN с экрана часов. Либо отправьте JWT-токен / ссылку редиректа через форму ниже.</p>
    $noticeBlock
    <form method="POST" action="/pair">
      <label for="pin">PIN с экрана часов</label>
      <input id="pin" name="pin" type="text" inputmode="numeric" maxlength="8" placeholder="0000" required />

      <label for="diary">Платформа дневника</label>
      <select id="diary" name="diary">
        <option value="myschool" $msSelected>Моя Школа (МО / регионы)</option>
        <option value="mes" $mesSelected>МЭШ (Москва)</option>
      </select>

      <label for="secret">JWT-токен или ссылка редиректа (dnevnik-mes://...)</label>
      <textarea id="secret" name="secret" placeholder="eyJhbGciOi... или dnevnik-mes://authRegionRedirect?code=..." required></textarea>

      <button type="submit">Отправить на часы</button>
    </form>
    <a class="link-btn" href="${escapeHtml(esiaUrl)}" target="_blank" rel="noopener">Открыть страницу входа Госуслуг</a>
  </div>
</body>
</html>"""
    }
}
