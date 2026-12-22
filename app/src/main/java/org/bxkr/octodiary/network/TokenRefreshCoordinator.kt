package org.bxkr.octodiary.network

import android.content.Context
import kotlinx.coroutines.suspendCancellableCoroutine
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.Diary
import org.bxkr.octodiary.authPrefs
import org.bxkr.octodiary.baseEnqueue
import org.bxkr.octodiary.get
import org.bxkr.octodiary.jwtRemainingSeconds
import org.bxkr.octodiary.network.MESLoginService.refreshToken
import org.bxkr.octodiary.network.interfaces.SecondaryAPI
import org.bxkr.octodiary.sanitizeHttpHeaderToken
import org.bxkr.octodiary.security.SecureTokenStore
import kotlin.coroutines.resume

/**
 * Single-flight coordinator for access token refreshes so parallel foreground / background
 * requests never fire overlapping refresh calls or race on rotated refresh tokens.
 */
object TokenRefreshCoordinator {
    private val lock = Any()
    private var inFlight = false
    private val waiters = mutableListOf<(String?) -> Unit>()

    /**
     * Refreshes the active access token if needed (or when [force] is true).
     * Concurrent callers join the same in-flight refresh request.
     */
    fun refreshIfNeeded(
        context: Context,
        force: Boolean = false,
        onComplete: (String?) -> Unit,
    ) {
        val currentRaw = DataService.token.ifBlank {
            SecureTokenStore.getSecret(context, SecureTokenStore.KEY_ACCESS_TOKEN).orEmpty()
        }
        val cleanToken = sanitizeHttpHeaderToken(currentRaw)
        if (cleanToken.isNotEmpty() && cleanToken != currentRaw) {
            DataService.token = cleanToken
            SecureTokenStore.putSecret(context, SecureTokenStore.KEY_ACCESS_TOKEN, cleanToken)
        }
        if (cleanToken.isBlank()) {
            onComplete(null)
            return
        }

        val remainingSec = cleanToken.jwtRemainingSeconds()
        if (!force && remainingSec != null && remainingSec > 6 * 3600L) {
            onComplete(cleanToken)
            return
        }

        val shouldStart: Boolean
        synchronized(lock) {
            waiters.add(onComplete)
            if (inFlight) {
                shouldStart = false
            } else {
                inFlight = true
                shouldStart = true
            }
        }
        if (!shouldStart) return

        val finish: (String?) -> Unit = { resolved ->
            val callbacks: List<(String?) -> Unit>
            synchronized(lock) {
                callbacks = waiters.toList()
                waiters.clear()
                inFlight = false
            }
            callbacks.forEach { cb -> runCatching { cb(resolved) } }
        }

        val subsystemOrdinal = context.authPrefs.get<Int>("subsystem")
        val diary = subsystemOrdinal?.let { Diary.values().getOrNull(it) } ?: DataService.subsystem

        if (diary == Diary.MES) {
            context.refreshToken {
                val updated = DataService.token.ifBlank {
                    SecureTokenStore.getSecret(context, SecureTokenStore.KEY_ACCESS_TOKEN).orEmpty()
                }.ifBlank { cleanToken }
                finish(updated)
            }
        } else {
            val api = NetworkService.secondaryApi(SecondaryAPI.getBaseUrl(diary))
            api.refreshToken("Bearer $cleanToken").baseEnqueue(
                errorFunction = { _, _, _ -> finish(cleanToken) },
                noConnectionFunction = { _, _ -> finish(cleanToken) }
            ) { raw ->
                val refreshed = DataService.parseRefreshedToken(raw)
                if (!refreshed.isNullOrBlank()) {
                    DataService.token = refreshed
                    SecureTokenStore.putSecret(context, SecureTokenStore.KEY_ACCESS_TOKEN, refreshed)
                    finish(refreshed)
                } else {
                    finish(cleanToken)
                }
            }
        }
    }

    suspend fun refreshSuspend(context: Context, force: Boolean = false): String? =
        suspendCancellableCoroutine { cont ->
            refreshIfNeeded(context, force) { token ->
                if (cont.isActive) {
                    cont.resume(token)
                }
            }
        }
}
