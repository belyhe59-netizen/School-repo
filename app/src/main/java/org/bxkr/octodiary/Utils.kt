package org.bxkr.octodiary

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.pm.PackageManager.NameNotFoundException
import android.graphics.Matrix
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.util.Log
import android.webkit.CookieManager
import android.widget.Toast
import androidx.annotation.RawRes
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.reflect.TypeToken
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisGuidelineComponent
import com.patrykandpatrick.vico.compose.common.component.fixed
import com.patrykandpatrick.vico.compose.common.component.rememberLayeredComponent
import com.patrykandpatrick.vico.compose.common.component.rememberShapeComponent
import com.patrykandpatrick.vico.compose.common.component.rememberTextComponent
import com.patrykandpatrick.vico.compose.common.of
import com.patrykandpatrick.vico.compose.common.shape.markerCornered
import com.patrykandpatrick.vico.core.cartesian.CartesianMeasureContext
import com.patrykandpatrick.vico.core.cartesian.HorizontalDimensions
import com.patrykandpatrick.vico.core.cartesian.Insets
import com.patrykandpatrick.vico.core.cartesian.marker.CartesianMarker
import com.patrykandpatrick.vico.core.cartesian.marker.DefaultCartesianMarker
import com.patrykandpatrick.vico.core.common.Dimensions
import com.patrykandpatrick.vico.core.common.component.TextComponent
import com.patrykandpatrick.vico.core.common.copyColor
import com.patrykandpatrick.vico.core.common.shape.Corner
import okhttp3.ResponseBody
import org.bxkr.octodiary.components.MarkConfig
import org.bxkr.octodiary.components.settings.CommonPrefs
import org.bxkr.octodiary.models.marklistsubject.Mark
import org.bxkr.octodiary.models.rankingforsubject.ErrorBody
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.nio.charset.Charset
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.time.OffsetDateTime
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

abstract class Prefs(
    val prefPath: String,
    val ctx: Context,
)

class AuthPrefs(ctx: Context) : Prefs("auth", ctx)
class MainPrefs(ctx: Context) : Prefs("main", ctx)
class NotificationPrefs(ctx: Context) : Prefs("notification", ctx)
class CachePrefs(ctx: Context) : Prefs("cache", ctx)

val Context.authPrefs: AuthPrefs
    get() = AuthPrefs(this)

val Context.mainPrefs: MainPrefs
    get() = MainPrefs(this)

val Context.notificationPrefs: NotificationPrefs
    get() = NotificationPrefs(this)

val Context.cachePrefs: CachePrefs
    get() = CachePrefs(this)

fun getRandomString(length: Int): String {
    val allowedChars = ('A'..'Z') + ('a'..'z') + ('0'..'9') + '_' + '-'
    return (1..length)
        .map { allowedChars.random() }
        .joinToString("")
}

fun hash(string: String): ByteArray {
    val bytes = string.toByteArray()
    val md = MessageDigest.getInstance("SHA-256")
    return md.digest(bytes)
}

@OptIn(ExperimentalEncodingApi::class)
fun encodeToBase64(byteArray: ByteArray): String {
    return Base64.UrlSafe.encode(byteArray).replace("=", "")
}

@OptIn(ExperimentalEncodingApi::class)
fun decodeJwtPayloadMap(jwtSegment: String): Map<String, Any?>? {
    return try {
        val padded = when (jwtSegment.length % 4) {
            2 -> "$jwtSegment=="
            3 -> "$jwtSegment="
            else -> jwtSegment
        }
        val json = Base64.UrlSafe.decode(padded).toString(Charsets.UTF_8)
        val obj = Gson().fromJson(json, JsonObject::class.java) ?: return null
        obj.entrySet().associate { (k, v) ->
            val value: Any? = when {
                v.isJsonNull -> null
                v.isJsonPrimitive -> {
                    val prim = v.asJsonPrimitive
                    when {
                        prim.isBoolean -> prim.asBoolean
                        prim.isNumber -> prim.asNumber
                        else -> prim.asString
                    }
                }
                else -> v.toString()
            }
            k to value
        }
    } catch (_: Throwable) {
        null
    }
}

@OptIn(ExperimentalEncodingApi::class)
inline fun <reified T> decodeFromBase64JsonOrNull(
    string: String,
    charset: Charset = Charsets.UTF_8,
): T? {
    return try {
        Gson().fromJson(
            Base64.UrlSafe.decode(string).toString(charset),
            object : TypeToken<T>() {}.type
        )
    } catch (_: RuntimeException) {
        null
    }
}

fun Prefs.save(vararg addPrefs: Pair<String, Any?>) {
    ctx.getSharedPreferences(prefPath, Context.MODE_PRIVATE).edit {
        addPrefs.forEach { (key, value) ->
            when (value) {
                is String -> putString(key, value)
                is Boolean -> putBoolean(key, value)
                is Int -> putInt(key, value)
                is Long -> putLong(key, value)
                is Float -> putFloat(key, value)
                null -> remove(key)
                else -> {}
            }
        }
    }
}

fun Prefs.saveSync(vararg addPrefs: Pair<String, Any?>) {
    ctx.getSharedPreferences(prefPath, Context.MODE_PRIVATE).edit(commit = true) {
        addPrefs.forEach { (key, value) ->
            when (value) {
                is String -> putString(key, value)
                is Boolean -> putBoolean(key, value)
                is Int -> putInt(key, value)
                is Long -> putLong(key, value)
                is Float -> putFloat(key, value)
                null -> remove(key)
                else -> {}
            }
        }
    }
}

inline fun <reified T> Prefs.get(prefId: String): T? {
    return runCatching {
        ctx.getSharedPreferences(prefPath, Context.MODE_PRIVATE).run {
            if (!contains(prefId)) return@runCatching null
            @Suppress("UNCHECKED_CAST")
            when (T::class) {
                String::class -> getString(prefId, "") as T
                Boolean::class -> getBoolean(prefId, false) as T
                Int::class -> getInt(prefId, -1) as T
                Long::class -> getLong(prefId, -1L) as T
                Float::class -> getFloat(prefId, -1F) as T
                else -> null
            }
        }
    }.getOrNull()
}

fun Prefs.clear() {
    ctx.getSharedPreferences(prefPath, Context.MODE_PRIVATE).edit {
        clear()
    }
}

val Prefs.raw: SharedPreferences
    get() = ctx.getSharedPreferences(prefPath, Context.MODE_PRIVATE)

inline fun <reified T> Call<T>.baseEnqueue(
    noinline errorFunction: ((errorBody: ResponseBody, httpCode: Int, className: String?) -> Unit) = { _, _, _ -> },
    noinline noConnectionFunction: ((t: Throwable, className: String?) -> Unit) = { _, _ -> },
    noinline function: (body: T) -> Unit,
) {
    try {
        enqueue(object : Callback<T> {
            override fun onResponse(
                call: Call<T>,
                response: Response<T>,
            ) {
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    try {
                        function(body)
                    } catch (t: Throwable) {
                        noConnectionFunction(t, T::class.simpleName)
                    }
                } else {
                    val errBody = response.errorBody()
                    if (errBody != null) {
                        runCatching { errorFunction(errBody, response.code(), T::class.simpleName) }
                            .onFailure { noConnectionFunction(it, T::class.simpleName) }
                    } else {
                        noConnectionFunction(
                            IllegalStateException("HTTP ${response.code()} with empty body"),
                            T::class.simpleName
                        )
                    }
                }
            }

            override fun onFailure(call: Call<T>, t: Throwable) {
                noConnectionFunction(t, T::class.simpleName)
            }
        })
    } catch (t: Throwable) {
        noConnectionFunction(t, T::class.simpleName)
    }
}

inline fun <reified T> Call<T>.baseEnqueueOrNull(
    noinline errorFunction: ((errorBody: ResponseBody, httpCode: Int, className: String?) -> Unit) = { _, _, _ -> },
    noinline noConnectionFunction: ((t: Throwable, className: String?) -> Unit) = { _, _ -> },
    noinline function: (body: T?) -> Unit,
) {
    try {
        enqueue(object : Callback<T> {
            override fun onResponse(
                call: Call<T>,
                response: Response<T>,
            ) {
                val body = response.body()
                if (response.isSuccessful) {
                    try {
                        function(body)
                    } catch (t: Throwable) {
                        noConnectionFunction(t, T::class.simpleName)
                    }
                } else {
                    val errBody = response.errorBody()
                    if (errBody != null) {
                        runCatching { errorFunction(errBody, response.code(), T::class.simpleName) }
                            .onFailure { noConnectionFunction(it, T::class.simpleName) }
                    } else {
                        noConnectionFunction(
                            IllegalStateException("HTTP ${response.code()}"),
                            T::class.simpleName
                        )
                    }
                }
            }

            override fun onFailure(call: Call<T>, t: Throwable) {
                noConnectionFunction(t, T::class.simpleName)
            }
        })
    } catch (t: Throwable) {
        noConnectionFunction(t, T::class.simpleName)
    }
}

inline fun <reified T> Call<T>.extendedEnqueue(
    noinline errorFunction: ((errorBody: ResponseBody, httpCode: Int, className: String?) -> Unit) = { _, _, _ -> },
    noinline noConnectionFunction: ((t: Throwable) -> Unit) = {},
    noinline function: (response: Response<T>) -> Unit,
) = enqueue(object : Callback<T> {
    override fun onResponse(
        call: Call<T>,
        response: Response<T>,
    ) {
        val body = response.body()
        if (response.isSuccessful && body != null) {
            function(response)
        } else {
            val errBody = response.errorBody()
            if (errBody != null) {
                errorFunction(errBody, response.code(), T::class.simpleName)
            } else {
                noConnectionFunction(IllegalStateException("HTTP ${response.code()}"))
            }
        }
    }

    override fun onFailure(call: Call<T>, t: Throwable) {
        noConnectionFunction(t)
    }
})

internal fun formatPortalHttpError(httpCode: Int, rawErrorBody: String): String {
    val trimmed = rawErrorBody.trim()
    val lower = trimmed.lowercase()
    val looksLikeHtmlOrWaf = lower.contains("<!doctype") ||
        lower.contains("<html") ||
        lower.contains("qrator") ||
        lower.contains("nginx") ||
        lower.contains("cloudflare") ||
        lower.contains("<title>")

    if (httpCode == 403) {
        return if (looksLikeHtmlOrWaf) {
            "Портал отклонил запрос (HTTP 403). Если включен VPN, смените маршрут в Настройках сети или отключите VPN."
        } else {
            "Доступ запрещен сервером (HTTP 403). Попробуйте обновить позже или войдите заново."
        }
    }

    val extracted = if (!looksLikeHtmlOrWaf && trimmed.startsWith("{")) {
        runCatching {
            val obj = Gson().fromJson(trimmed, JsonObject::class.java)
            listOf("message", "description", "detail", "error").firstNotNullOfOrNull { key ->
                obj?.get(key)?.takeIf { it.isJsonPrimitive }?.asString?.trim()?.takeIf { it.isNotBlank() }
            }
        }.getOrNull()
    } else {
        null
    }

    val cleanDetail = (extracted ?: if (looksLikeHtmlOrWaf) "" else trimmed.replace(Regex("<[^>]+>"), " "))
        .replace(Regex("\\s+"), " ")
        .trim()
        .take(140)

    return if (cleanDetail.isNotBlank()) {
        "Ошибка сервера (HTTP $httpCode): $cleanDetail"
    } else {
        "Ошибка сервера (HTTP $httpCode)"
    }
}

fun DataService.baseErrorFunction(errorBody: ResponseBody, httpCode: Int, className: String?) {
    val errText = runCatching { errorBody.string() }.getOrDefault("")
    if (httpCode == 401) {
        tokenExpirationHandler?.invoke()
        markLoadFinished()
    } else {
        Log.w("DataService", "Error in $className (HTTP $httpCode): $errText")
        loadError.value = formatPortalHttpError(httpCode, errText)
        markLoadFinished()
    }
}

fun DataService.baseInternalExceptionFunction(t: Throwable, className: String?) {
    Log.e("DataService", "Exception in $className: ${t.message}", t)
    loadError.value = "${className ?: "Request"}: ${t.localizedMessage ?: "Ошибка соединения"}"
    markLoadFinished()
}

/** Formats [Date] to yyyy-MM-dd format [String] **/
fun Date.formatToDay(): String = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(this)

/** Safely parses yyyy-MM-dd format [String] to [Date] **/
fun String?.parseFromDayOrNull(): Date? {
    val raw = this?.takeIf { it.isNotBlank() } ?: return null
    return runCatching {
        SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply { isLenient = false }.parse(raw.take(10))
    }.getOrNull()
}

/** Parses yyyy-MM-dd format [String] to [Date] with safe fallback **/
fun String?.parseFromDay(): Date = parseFromDayOrNull() ?: Date(0)

/** Formats [Date] to d MMMM format [String] **/
@ReadOnlyComposable
@Composable
fun Date.formatToHumanDay(): String =
    SimpleDateFormat("d MMMM", LocalConfiguration.current.locales[0]).format(this)

/** Formats [Date] to dd MMMM format [String] **/
@ReadOnlyComposable
@Composable
fun Date.formatToLongHumanDay(includeYear: Boolean = true): String =
    SimpleDateFormat("dd MMMM" + if (includeYear) " yyyy" else "", LocalConfiguration.current.locales[0]).format(this)

/** Formats [Date] to dd.MM.yyyy format [String] **/
@ReadOnlyComposable
@Composable
fun Date.formatToHumanDate(): String =
    SimpleDateFormat("dd.MM.yyyy", LocalConfiguration.current.locales[0]).format(this)

/** Formats [Date] to EEEE format [String] (takes context from composition) **/
@ReadOnlyComposable
@Composable
fun Date.formatToWeekday(): String =
    SimpleDateFormat("EEEE", LocalConfiguration.current.locales[0]).format(this)

/** Formats [Date] to EEEE format [String] (takes context as an argument) **/
fun Date.formatToWeekday(ctx: Context): String =
    SimpleDateFormat("EEEE", ctx.resources.configuration.locales[0]).format(this)

/** Safely parses ISO-8601 [OffsetDateTime] string to [Date] **/
fun String?.parseLongDateOrNull(): Date? {
    val raw = this?.takeIf { it.isNotBlank() } ?: return null
    return runCatching {
        Date(OffsetDateTime.parse(raw).toInstant().toEpochMilli())
    }.getOrNull() ?: raw.parseSimpleLongDateOrNull() ?: raw.parseFromDayOrNull()
}

/** Parses [String] of [OffsetDateTime] (very long with TZ) to [Date] **/
fun String?.parseLongDate(): Date = parseLongDateOrNull() ?: Date(0)

/** Safely parses long date without TZ to [Date] **/
fun String?.parseSimpleLongDateOrNull(): Date? {
    val raw = this?.takeIf { it.isNotBlank() } ?: return null
    return runCatching {
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.ROOT).parse(raw.take(19))
    }.getOrNull()
}

/** Parses [String] of long date without TZ to [Date] **/
fun String?.parseSimpleLongDate(): Date = parseSimpleLongDateOrNull() ?: Date(0)

/** Formats [Date] to human time [String] **/
fun Date.formatToTime(): String = SimpleDateFormat("HH:mm", Locale.ROOT).format(this)

/** Formats [Date] to human date [String] **/
@ReadOnlyComposable
@Composable
fun Date.formatToLongHumanDate(): String =
    SimpleDateFormat("d MMMM yyyy H:mm", LocalConfiguration.current.locales[0]).format(this)

/** Formats [Date] to human date [String] without time **/
@ReadOnlyComposable
@Composable
fun Date.formatToLongHumanDateNoTime(): String =
    SimpleDateFormat("d MMMM yyyy", LocalConfiguration.current.locales[0]).format(this)

/** Formats [Date] to human date [String] with joiner **/
@ReadOnlyComposable
@Composable
fun Date.formatToLongHumanDate(joiner: String): String =
    SimpleDateFormat("d MMMM yyyy '$joiner' H:mm", LocalConfiguration.current.locales[0]).format(
        this
    )

/** Parses [String] of long date without TZ and then formats it to human date [String] **/
@ReadOnlyComposable
@Composable
fun parseSimpleLongAndFormatToLong(toFormat: String, joiner: String): String =
    SimpleDateFormat("d MMMM yyyy '$joiner' H:mm", LocalConfiguration.current.locales[0]).format(
        toFormat.parseSimpleLongDate()
    )

val Date.weekOfYear: Int
    get() =
        Calendar.getInstance().run {
            time = this@weekOfYear
            get(Calendar.WEEK_OF_YEAR)
        }

fun Activity.logOut(reason: String? = null) {
    Log.i("LogOuter", "Logged out: ${reason ?: "unknown"}")
    runCatching {
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = PendingIntent.getBroadcast(
            this,
            0,
            Intent(this, UpdateReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }
    runCatching {
        org.bxkr.octodiary.work.DiarySyncWorker.cancel(this)
    }
    org.bxkr.octodiary.security.SecureTokenStore.clearSecrets(this)
    authPrefs.saveSync(
        "auth" to false,
        "client_id" to null,
        "state" to null,
        "pending_diary" to null
    )
    mainPrefs.saveSync(
        "first_launch" to true,
        "has_pin" to false,
        "pin" to null,
        "demo" to null
    )
    runCatching {
        CookieManager.getInstance().apply {
            removeAllCookies(null)
            flush()
        }
    }
    cachePrefs.clear()
    notificationPrefs.clear()
    LocalNotesStore.clearNotes(this)
    org.bxkr.octodiary.domain.FocusTimerController.clearAll(this)
    DataService.reset()
    modalBottomSheetStateLive.postValue(false)
    modalDialogStateLive.postValue(false)
    webViewDialogLive.postValue(null)
    authWebViewRequestLive.postValue(null)
    screenLive.postValue(Screen.Login)
}

object PinSecurity {
    private const val KEY_PIN = "pin"
    private const val KEY_PIN_SALT = "pin_salt"

    private fun sha256Hex(salt: String, pin: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest("$salt:$pin".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun savePin(prefs: Prefs, pin: String) {
        val salt = getRandomString(16)
        val hashed = "sha256:${sha256Hex(salt, pin)}"
        prefs.saveSync(
            KEY_PIN_SALT to salt,
            KEY_PIN to hashed
        )
    }

    fun verifyPin(prefs: Prefs, input: String): Boolean {
        val stored = prefs.get<String>(KEY_PIN) ?: return false
        return if (stored.startsWith("sha256:")) {
            val salt = prefs.get<String>(KEY_PIN_SALT) ?: return false
            stored == "sha256:${sha256Hex(salt, input)}"
        } else {
            val matches = stored == input
            if (matches) {
                savePin(prefs, input)
            }
            matches
        }
    }
}

fun PackageManager.isPackageInstalled(packageName: String): Boolean {
    return try {
        getPackageInfo(packageName, 0)
        true
    } catch (_: NameNotFoundException) {
        false
    }
}

val CloverShape: Shape = object : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val baseWidth = 200f
        val baseHeight = 200f

        val path = Path().apply {
            moveTo(12f, 100f)
            cubicTo(12f, 76f, 0f, 77.6142f, 0f, 50f)
            cubicTo(0f, 22.3858f, 22.3858f, 0f, 50f, 0f)
            cubicTo(77.6142f, 0f, 76f, 12f, 100f, 12f)
            cubicTo(124f, 12f, 122.3858f, 0f, 150f, 0f)
            cubicTo(177.6142f, 0f, 200f, 22.3858f, 200f, 50f)
            cubicTo(200f, 77.6142f, 188f, 76f, 188f, 100f)
            cubicTo(188f, 124f, 200f, 122.3858f, 200f, 150f)
            cubicTo(200f, 177.6142f, 177.6142f, 200f, 150f, 200f)
            cubicTo(122.3858f, 200f, 124f, 188f, 100f, 188f)
            cubicTo(76f, 188f, 77.6142f, 200f, 50f, 200f)
            cubicTo(22.3858f, 200f, 0f, 177.6142f, 0f, 150f)
            cubicTo(0f, 122.3858f, 12f, 124f, 12f, 100f)
            close()
        }

        return Outline.Generic(
            path
                .asAndroidPath()
                .apply {
                    transform(Matrix().apply {
                        setScale(size.width / baseWidth, size.height / baseHeight)
                    })
                }
                .asComposePath()
        )
    }
}

fun Calendar.getRussianWeekdayOnFormat(): String =
    when (get(Calendar.DAY_OF_WEEK)) {
        Calendar.TUESDAY -> "во вторник"
        Calendar.WEDNESDAY -> "в среду"
        Calendar.FRIDAY -> "в пятницу"
        Calendar.SATURDAY -> "в субботу"
        else -> "в ${getDisplayName(Calendar.DAY_OF_WEEK, Calendar.LONG, Locale.forLanguageTag("ru"))}"
    }

fun errorListenerForMessage(errorListener: (String) -> Unit): (errorBody: ResponseBody, httpCode: Int, className: String?) -> Unit {
    return { errorBody: ResponseBody, _, _ ->
        val contents = runCatching { errorBody.string() }.getOrDefault("")
        try {
            val body = Gson().fromJson(contents, ErrorBody::class.java)
            errorListener(body?.message ?: contents)
        } catch (_: Throwable) {
            errorListener(contents)
        }
    }
}

val String.jwtPayload: Map<String, Any?>?
    get() = split(".").getOrNull(1)?.let { decodeJwtPayloadMap(it) }

/** Strips non-HTTP-header characters (newlines, spaces, non-ASCII) from auth tokens. */
fun sanitizeHttpHeaderToken(raw: String?): String =
    raw?.trim()?.filter { it.code in 0x21..0x7E }.orEmpty()

fun isLikelyJwt(candidate: String): Boolean {
    val trimmed = candidate.trim()
    if (trimmed.length < 40) return false
    if (trimmed.any { it.isWhitespace() || it == '<' || it == '>' }) return false
    val parts = trimmed.split('.')
    if (parts.size != 3) return false
    return parts.all { it.isNotEmpty() }
}

fun String.jwtRemainingSeconds(): Long? {
    val expVal = jwtPayload?.get("exp") ?: return null
    val expSec = when (expVal) {
        is Number -> expVal.toLong()
        is String -> expVal.toLongOrNull()
        else -> null
    } ?: return null
    return expSec - (System.currentTimeMillis() / 1000L)
}

fun String.isJwtExpired(): Boolean? {
    val remaining = jwtRemainingSeconds() ?: return null
    return remaining < 0L
}

fun <T> sumLists(list: List<List<T>?>): List<T> {
    val result = mutableListOf<T>()
    list.forEach { if (it != null) result.addAll(it) }
    return result
}

fun getWeekday(date: Date): Int = Calendar.getInstance().run {
    time = date
    get(Calendar.DAY_OF_WEEK)
}

fun Date.isDateBetween(range: List<Long>): Boolean {
    if (range.size < 2) return false
    val startCal = Calendar.getInstance().apply {
        timeInMillis = range[0]
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val endCal = Calendar.getInstance().apply {
        timeInMillis = range[1]
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
    }
    return time in startCal.timeInMillis..endCal.timeInMillis
}

@Composable
fun rememberMarker(
    labelPosition: DefaultCartesianMarker.LabelPosition = DefaultCartesianMarker.LabelPosition.AroundPoint,
    showIndicator: Boolean = true,
): CartesianMarker {
    val labelBackgroundShape =
        com.patrykandpatrick.vico.core.common.shape.Shape.markerCornered(Corner.FullyRounded)
    val labelBackground =
        rememberShapeComponent(labelBackgroundShape, MaterialTheme.colorScheme.surfaceVariant)
            .setShadow(
                radius = 4f,
                dy = 2f,
                applyElevationOverlay = true,
            )
    val label =
        rememberTextComponent(
            color = MaterialTheme.colorScheme.onSurface,
            background = labelBackground,
            padding = Dimensions.of(8.dp, 4.dp),
            typeface = Typeface.MONOSPACE,
            textAlignment = Layout.Alignment.ALIGN_CENTER,
            minWidth = TextComponent.MinWidth.fixed(40.dp),
        )
    val indicatorFrontComponent = rememberShapeComponent(
        com.patrykandpatrick.vico.core.common.shape.Shape.Pill,
        MaterialTheme.colorScheme.surfaceVariant
    )
    val indicatorCenterComponent =
        rememberShapeComponent(com.patrykandpatrick.vico.core.common.shape.Shape.Pill)
    val indicatorRearComponent =
        rememberShapeComponent(com.patrykandpatrick.vico.core.common.shape.Shape.Pill)
    val indicator =
        rememberLayeredComponent(
            rear = indicatorRearComponent,
            front =
            rememberLayeredComponent(
                rear = indicatorCenterComponent,
                front = indicatorFrontComponent,
                padding = Dimensions.of(5.dp),
            ),
            padding = Dimensions.of(10.dp),
        )
    val guideline = rememberAxisGuidelineComponent()
    return remember(label, labelPosition, indicator, showIndicator, guideline) {
        @SuppressLint("RestrictedApi")
        object : DefaultCartesianMarker(
            label = label,
            labelPosition = labelPosition,
            indicator = if (showIndicator) indicator else null,
            indicatorSizeDp = 36f,
            setIndicatorColor =
            if (showIndicator) {
                { color ->
                    indicatorRearComponent.color = color.copyColor(alpha = .15f)
                    indicatorCenterComponent.color = color
                    indicatorCenterComponent.setShadow(radius = 12f, color = color)
                }
            } else {
                null
            },
            guideline = guideline,
        ) {
            override fun getInsets(
                context: CartesianMeasureContext,
                outInsets: Insets,
                horizontalDimensions: HorizontalDimensions,
            ) {
                with(context) {
                    outInsets.top = (1.4f * 4f - 2f).pixels
                    if (labelPosition == LabelPosition.AroundPoint) return
                    outInsets.top += label.getHeight(context) + labelBackgroundShape.tickSizeDp.pixels
                }
            }
        }
    }
}

var Context.isDemo
    get() = mainPrefs.get<Boolean>("demo") ?: false
    set(value) = mainPrefs.save("demo" to value)

inline fun <reified T> Context.getDemoProperty(@RawRes propertyRes: Int): T {
    val text =
        resources.openRawResource(propertyRes).bufferedReader(Charsets.UTF_8).use { it.readText() }
    return Gson().fromJson(text, object : TypeToken<T>() {}.type)
}

val demoScheduleDate = Date(1710190800000)

fun Context.openUri(uri: String) {
    runCatching {
        val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(uri)).apply {
            if (this@openUri !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        ContextCompat.startActivity(this, browserIntent, null)
    }.onFailure {
        Toast.makeText(this, getString(R.string.unsupported_url), Toast.LENGTH_SHORT).show()
    }
}

inline fun <reified T> CachePrefs.getFromJson(key: String): T? {
    val raw = this.get<String>(key) ?: return null
    if (raw.isBlank()) return null
    return runCatching {
        Gson().fromJson<T>(raw, object : TypeToken<T>() {}.type)
    }.getOrNull()
}

fun convertToRoman(number: Int): String {
    val numbers = linkedMapOf(
        1000 to "M",
        900 to "CM",
        500 to "D",
        400 to "CD",
        100 to "C",
        90 to "XC",
        50 to "L",
        40 to "XL",
        10 to "X",
        9 to "IX",
        5 to "V",
        4 to "IV",
        1 to "I"
    )
    for (i in numbers.keys) {
        if (number >= i) {
            return numbers[i] + convertToRoman(number - i)
        }
    }
    return ""
}

@Composable
fun getMarkConfig(): MarkConfig {
    val context = LocalContext.current
    return MarkConfig(
        hideDefaultWeight = context.mainPrefs.get(CommonPrefs.hideDefaultWeight.prefKey) ?: true,
        markHighlighting = context.mainPrefs.get(CommonPrefs.markHighlighting.prefKey) ?: true
    )
}

@Composable
fun areBreaksShown(): Boolean {
    val context = LocalContext.current
    return context.mainPrefs.get(CommonPrefs.breaks.prefKey) ?: true
}

@Composable
fun Int.pxToDp() = with(LocalDensity.current) { this@pxToDp.toDp() }

inline fun <reified T> String.fromJson(): T? = runCatching {
    Gson().fromJson<T>(this, object : TypeToken<T>() {}.type)
}.getOrNull()

operator fun <T> Iterable<T>.times(count: Int): List<T> {
    val safeCount = count.coerceIn(0, 100)
    return List(safeCount) { this }.flatten()
}

fun simpleMark(value: Int, weight: Int = 1) = Mark(
    comment = null,
    commentExists = false,
    controlFormName = "CALC",
    createdAt = null,
    criteria = null,
    date = "01-01-1970",
    id = (-100000..0).random().toLong(),
    isExam = false,
    isPoint = false,
    originalGradeSystemType = "5",
    pointDate = null,
    updatedAt = null,
    value = value.toString(),
    values = null,
    weight = weight.coerceIn(1, 100)
)

@Composable
fun TextWithIcon(icon: ImageVector, text: @Composable () -> Unit) {
    Row(Modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(imageVector = icon, contentDescription = "", modifier = Modifier.padding(end = 8.dp))
        text.invoke()
    }
}

@Composable
fun TextWithIcon(icon: ImageVector, text: String) {
    TextWithIcon(icon) { Text(text) }
}

inline fun <reified Original> jsonSaver() = Saver<Original, String>(
    save = { Gson().toJson(it) },
    restore = { it.fromJson() }
)

fun fullName(lastName: String?, firstName: String?, middleName: String?): String =
    listOfNotNull(
        lastName?.takeIf { it.isNotBlank() },
        firstName?.takeIf { it.isNotBlank() },
        middleName?.takeIf { it.isNotBlank() }
    ).joinToString(" ")
