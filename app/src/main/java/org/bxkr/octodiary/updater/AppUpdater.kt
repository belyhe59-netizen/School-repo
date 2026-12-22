package org.bxkr.octodiary.updater

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import org.bxkr.octodiary.BuildConfig
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class ReleaseInfo(
    val tagName: String,
    val versionName: String,
    val title: String,
    val changelog: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val htmlUrl: String,
)

sealed class UpdateState {
    object Idle : UpdateState()
    object Checking : UpdateState()
    object UpToDate : UpdateState()
    data class Available(val release: ReleaseInfo) : UpdateState()
    data class Downloading(val progress: Float, val downloadedBytes: Long, val totalBytes: Long) : UpdateState()
    data class ReadyToInstall(val apkFile: File, val release: ReleaseInfo) : UpdateState()
    data class Error(val message: String) : UpdateState()
}

object VersionComparator {
    /**
     * Compares semantic versions like "v3.1.0" and "3.0.0".
     * Returns true strictly when [remoteTag] is newer than [currentVersion].
     */
    fun isNewer(remoteTag: String, currentVersion: String): Boolean {
        val rParts = parseVersionParts(remoteTag)
        val cParts = parseVersionParts(currentVersion)
        if (rParts.isEmpty() || cParts.isEmpty()) return false
        val len = maxOf(rParts.size, cParts.size)
        for (i in 0 until len) {
            val r = rParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }

    fun normalizeVersion(tag: String): String =
        tag.trim().removePrefix("v").removePrefix("V").substringBefore('-')

    private fun parseVersionParts(raw: String): List<Int> {
        val clean = normalizeVersion(raw)
        if (clean.isBlank()) return emptyList()
        return clean.split('.').mapNotNull { segment ->
            segment.takeWhile { it.isDigit() }.toIntOrNull()
        }
    }
}

object AppUpdater {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun activeClient(): OkHttpClient =
        org.bxkr.octodiary.network.NetworkService.activeClient()
            .newBuilder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()

    private fun JsonObject.optString(key: String): String? =
        get(key)?.takeIf { it.isJsonPrimitive }?.asString

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private val _dialogVisible = MutableStateFlow(false)
    val dialogVisible: StateFlow<Boolean> = _dialogVisible.asStateFlow()

    @Volatile
    private var startupChecked = false

    val repoHtmlUrl: String
        get() = "https://github.com/${BuildConfig.GITHUB_REPO}"

    fun dismissDialog() {
        _dialogVisible.value = false
    }

    fun showDialog() {
        _dialogVisible.value = true
    }

    fun checkOnceOnStartup() {
        if (BuildConfig.IS_WATCH_BUILD) return
        if (startupChecked) return
        startupChecked = true
        checkForUpdates(manual = false)
    }

    fun checkForUpdates(manual: Boolean = true) {
        if (BuildConfig.IS_WATCH_BUILD) return
        if (_state.value is UpdateState.Checking || _state.value is UpdateState.Downloading) return
        _state.value = UpdateState.Checking
        if (manual) {
            _dialogVisible.value = true
        }

        scope.launch {
            runCatching {
                val apiUrl = "https://api.github.com/repos/${BuildConfig.GITHUB_REPO}/releases/latest"
                val req = Request.Builder()
                    .url(apiUrl)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "MySchoolClean/${BuildConfig.VERSION_NAME}")
                    .build()

                activeClient().newCall(req).execute().use { resp ->
                    if (resp.code() == 404) {
                        _state.value = UpdateState.UpToDate
                        return@use
                    }
                    if (!resp.isSuccessful) {
                        if (manual) {
                            _state.value = UpdateState.Error("GitHub API вернул HTTP ${resp.code()}")
                        } else {
                            _state.value = UpdateState.Idle
                        }
                        return@use
                    }
                    val bodyStr = resp.body()?.string().orEmpty()
                    val release = parseReleaseJson(bodyStr)
                    if (release == null) {
                        _state.value = if (manual) {
                            UpdateState.Error("В релизе не найден APK-файл для установки")
                        } else {
                            UpdateState.Idle
                        }
                        return@use
                    }

                    if (VersionComparator.isNewer(release.tagName, BuildConfig.VERSION_NAME)) {
                        _state.value = UpdateState.Available(release)
                        _dialogVisible.value = true
                    } else {
                        _state.value = UpdateState.UpToDate
                    }
                }
            }.onFailure { err ->
                if (manual) {
                    _state.value = UpdateState.Error(err.localizedMessage ?: "Не удалось проверить обновления")
                } else {
                    _state.value = UpdateState.Idle
                }
            }
        }
    }

    internal fun parseReleaseJson(json: String): ReleaseInfo? {
        if (json.isBlank()) return null
        val obj = runCatching { Gson().fromJson(json, JsonObject::class.java) }.getOrNull() ?: return null
        val tagName = obj.optString("tag_name")?.takeIf { it.isNotBlank() } ?: return null
        val assets: JsonArray = obj.getAsJsonArray("assets") ?: JsonArray()
        val apkAsset = assets.firstOrNull { el ->
            if (!el.isJsonObject) return@firstOrNull false
            val name = el.asJsonObject.optString("name").orEmpty()
            name.endsWith(".apk", ignoreCase = true) &&
                !name.contains("watch", ignoreCase = true) &&
                !name.contains("wear", ignoreCase = true)
        }?.asJsonObject ?: return null

        val downloadUrl = apkAsset.optString("browser_download_url")?.takeIf { it.isNotBlank() }
            ?: return null
        val sizeBytes = apkAsset.get("size")?.takeIf { it.isJsonPrimitive }?.asLong ?: 0L

        return ReleaseInfo(
            tagName = tagName,
            versionName = VersionComparator.normalizeVersion(tagName),
            title = obj.optString("name")?.takeIf { it.isNotBlank() } ?: "Версия $tagName",
            changelog = obj.optString("body")?.trim().orEmpty(),
            apkDownloadUrl = downloadUrl,
            apkSizeBytes = sizeBytes,
            htmlUrl = obj.optString("html_url")?.takeIf { it.isNotBlank() } ?: repoHtmlUrl
        )
    }

    fun downloadAndInstall(context: Context, release: ReleaseInfo) {
        if (_state.value is UpdateState.Downloading) return
        val appContext = context.applicationContext
        _state.value = UpdateState.Downloading(0f, 0L, release.apkSizeBytes)

        scope.launch {
            runCatching {
                val updatesDir = File(appContext.cacheDir, "updates").apply {
                    if (!exists()) mkdirs()
                }
                updatesDir.listFiles()?.forEach { runCatching { it.delete() } }

                val outFile = File(updatesDir, "myschool-update-${release.versionName}.apk")
                val req = Request.Builder()
                    .url(release.apkDownloadUrl)
                    .header("User-Agent", "MySchoolClean/${BuildConfig.VERSION_NAME}")
                    .build()

                activeClient().newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("Ошибка скачивания HTTP ${resp.code()}")
                    }
                    val body = resp.body() ?: throw IllegalStateException("Пустой ответ при загрузке APK")
                    val total = body.contentLength().takeIf { it > 0L } ?: release.apkSizeBytes
                    var downloaded = 0L
                    val buf = ByteArray(16 * 1024)

                    body.byteStream().use { input ->
                        FileOutputStream(outFile).use { output ->
                            while (true) {
                                val read = input.read(buf)
                                if (read == -1) break
                                output.write(buf, 0, read)
                                downloaded += read
                                val prog = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                                _state.value = UpdateState.Downloading(prog, downloaded, total)
                            }
                            output.flush()
                        }
                    }
                }

                // Verify PK zip magic bytes so HTML errors are never passed to package installer
                val magic = ByteArray(2)
                val readBytes = outFile.inputStream().use { it.read(magic) }
                if (readBytes != 2 || magic[0] != 'P'.code.toByte() || magic[1] != 'K'.code.toByte()) {
                    outFile.delete()
                    throw IllegalStateException("Скачанный файл не является корректным APK")
                }

                _state.value = UpdateState.ReadyToInstall(outFile, release)
                installApkFile(appContext, outFile)
            }.onFailure { err ->
                _state.value = UpdateState.Error(err.localizedMessage ?: "Ошибка загрузки обновления")
            }
        }
    }

    fun installApkFile(context: Context, apkFile: File): Boolean {
        if (!apkFile.exists()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(settingsIntent) }
            return false
        }

        val apkUri = FileProvider.getUriForFile(
            context,
            "${BuildConfig.APPLICATION_ID}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(installIntent)
            true
        }.getOrDefault(false)
    }
}
