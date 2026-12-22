package org.bxkr.octodiary.watch

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.bxkr.octodiary.Diary
import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Validates that [host] is strictly a private RFC1918 IPv4 LAN address
 * so watch pairing traffic never leaves the local Wi-Fi network.
 */
fun isPrivateLanIpv4(host: String): Boolean {
    val parts = host.trim().split('.')
    if (parts.size != 4) return false
    val octets = parts.map { it.toIntOrNull() ?: return false }
    if (octets.any { it !in 0..255 }) return false
    val a = octets[0]
    val b = octets[1]
    return a == 10 ||
        (a == 192 && b == 168) ||
        (a == 172 && b in 16..31)
}

/**
 * Parses user-supplied watch endpoint inputs like `"192.168.0.74"`,
 * `"http://192.168.0.74:8788/"`, or `"192.168.0.74:43219"` into a validated
 * private LAN `(host, port)` pair. Returns `null` if invalid or non-private.
 */
fun parseWatchHostAndPort(rawHost: String, defaultPort: Int = 8788): Pair<String, Int>? {
    val stripped = rawHost.trim()
        .removePrefix("http://")
        .removePrefix("https://")
        .substringBefore('/')
        .substringBefore('?')
        .trim()
    if (stripped.isEmpty()) return null

    val hostPart: String
    val portPart: Int
    val colonIdx = stripped.lastIndexOf(':')
    if (colonIdx > 0) {
        hostPart = stripped.substring(0, colonIdx).trim()
        val parsedPort = stripped.substring(colonIdx + 1).trim().toIntOrNull() ?: return null
        if (parsedPort !in 1..65535) return null
        portPart = parsedPort
    } else {
        hostPart = stripped
        portPart = defaultPort.coerceIn(1, 65535)
    }
    if (!isPrivateLanIpv4(hostPart)) return null
    return hostPart to portPart
}

data class WatchPingStatus(
    val host: String,
    val port: Int,
    val version: String?,
)

object WatchCompanionClient {
    /**
     * Scans the active local /24 Wi-Fi subnet in parallel for a running MySchool Watch
     * pairing server (`GET /ping` on [port], default 8788).
     */
    suspend fun discoverWatchIpOnLan(port: Int = 8788): String? = withContext(Dispatchers.IO) {
        val myIp = findLocalWifiIp() ?: return@withContext null
        if (!isPrivateLanIpv4(myIp)) return@withContext null
        val prefix = myIp.substringBeforeLast('.')
        val myLastOctet = myIp.substringAfterLast('.').toIntOrNull() ?: -1

        coroutineScope {
            val found = (1..254)
                .filter { it != myLastOctet }
                .chunked(48)
            for (batch in found) {
                val results = batch.map { last ->
                    async(Dispatchers.IO) {
                        val candidate = "$prefix.$last"
                        if (probeWatchPing(candidate, port) != null) candidate else null
                    }
                }.awaitAll()
                val hit = results.firstOrNull { it != null }
                if (hit != null) return@coroutineScope hit
            }
            null
        }
    }

    /**
     * Directly checks whether a MySchool Watch pairing server is reachable at [host]:[port].
     */
    suspend fun probeWatchEndpoint(host: String, port: Int = 8788): WatchPingStatus? = withContext(Dispatchers.IO) {
        val (cleanHost, cleanPort) = parseWatchHostAndPort(host, port) ?: return@withContext null
        probeWatchPing(cleanHost, cleanPort)
    }

    private fun probeWatchPing(ip: String, port: Int): WatchPingStatus? {
        return runCatching {
            Socket().use { s ->
                s.connect(InetSocketAddress(ip, port), 300)
                s.soTimeout = 400
                val req = "GET /ping HTTP/1.1\r\nHost: $ip:$port\r\nAccept: application/json\r\nConnection: close\r\n\r\n"
                s.getOutputStream().write(req.toByteArray(StandardCharsets.US_ASCII))
                s.getOutputStream().flush()
                val buf = ByteArray(512)
                val n = s.getInputStream().read(buf)
                if (n <= 0) return null
                val resp = String(buf, 0, n, StandardCharsets.UTF_8)
                if (!resp.contains("myschool-watch")) return null
                val versionMatch = Regex(""""version"\s*:\s*"([^"]+)"""").find(resp)
                WatchPingStatus(host = ip, port = port, version = versionMatch?.groupValues?.getOrNull(1))
            }
        }.getOrNull()
    }

    /**
     * Pushes the currently signed-in phone session directly to the Wear OS watch over LAN Wi-Fi.
     * Supports host inputs with optional scheme/port, validates RFC1918 LAN safety,
     * and performs one fast automatic retry on transient Wi-Fi wake-up errors.
     */
    suspend fun pushAccountToWatch(
        host: String,
        port: Int = 8788,
        pin: String,
        diary: Diary,
        token: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        val parsed = parseWatchHostAndPort(host, port)
            ?: return@withContext Result.failure(
                IllegalArgumentException("Укажите локальный Wi-Fi IP часов (например, 192.168.0.74)")
            )
        val (cleanHost, resolvedPort) = parsed
        val cleanPin = pin.filter { !it.isWhitespace() }
        if (cleanPin.length < 4) {
            return@withContext Result.failure(IllegalArgumentException("Введите 4-значный PIN с экрана часов"))
        }
        if (token.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Нет активного токена для передачи"))
        }

        val diaryKey = if (diary == Diary.MES) "mes" else "myschool"
        val enc = StandardCharsets.UTF_8.name()
        val body = "pin=${URLEncoder.encode(cleanPin, enc)}" +
            "&diary=${URLEncoder.encode(diaryKey, enc)}" +
            "&secret=${URLEncoder.encode(token, enc)}"
        val bodyBytes = body.toByteArray(StandardCharsets.UTF_8)

        var lastError: Throwable? = null
        repeat(2) { attempt ->
            val attemptResult = runCatching {
                val conn = (URL("http://$cleanHost:$resolvedPort/pair").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 5000
                    readTimeout = 8000
                    doOutput = true
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=utf-8")
                    setRequestProperty("Content-Length", bodyBytes.size.toString())
                }
                try {
                    conn.outputStream.use { it.write(bodyBytes) }
                    val code = conn.responseCode
                    if (code in 200..299) {
                        "Аккаунт передан на часы ($cleanHost)"
                    } else {
                        val errBody = runCatching {
                            conn.errorStream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }
                        }.getOrNull().orEmpty()
                        val parsedErr = Regex(""""error"\s*:\s*"([^"]+)"""").find(errBody)?.groupValues?.getOrNull(1)
                        val detail = parsedErr ?: "Часы отклонили вход (HTTP $code). Проверьте PIN."
                        throw IllegalArgumentException(detail)
                    }
                } finally {
                    conn.disconnect()
                }
            }
            if (attemptResult.isSuccess) return@withContext attemptResult
            val err = attemptResult.exceptionOrNull()
            lastError = err
            // Do not retry logical validation failures (e.g. wrong PIN); retry once on transient I/O
            if (err !is IOException || attempt == 1) {
                return@withContext Result.failure(err ?: IllegalStateException("Ошибка передачи на часы"))
            }
            delay(280L)
        }
        Result.failure(lastError ?: IllegalStateException("Не удалось подключиться к часам ($cleanHost:$resolvedPort)"))
    }
}
