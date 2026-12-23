package org.bxkr.octodiary.federal

import android.content.Context
import android.content.SharedPreferences
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * Системный запрос отпечатка пальца (или PIN экрана) через BiometricPrompt.
 * Нужен, чтобы перед повторной авторизацией в Госуслугах подтвердить личность
 * владельца устройства, не храня никаких паролей.
 */
object BiometricGate {
    private const val PREFS = "federal_biometric_v1"
    private const val KEY_ENABLED = "biometric_login_enabled"

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Пользователь может включить биометрический вход в настройках. */
    fun isEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    /** Есть ли на устройстве отпечаток или PIN экрана. */
    fun isAvailable(context: Context): Boolean {
        val manager = BiometricManager.from(context)
        return manager.canAuthenticate(BIOMETRIC_WEAK or DEVICE_CREDENTIAL) == BiometricManager.BIOMETRIC_SUCCESS
    }

    /**
     * Показывает системное окно отпечатка. onSuccess — отпечаток (или PIN) подтверждён,
     * onFail — отмена/ошибка/нет биометрии.
     */
    fun request(activity: FragmentActivity, onSuccess: () -> Unit, onFail: () -> Unit = {}) {
        if (!isAvailable(activity)) {
            onFail()
            return
        }
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    onFail()
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                }
            },
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Вход в Госуслуги")
            .setSubtitle("Подтвердите отпечатком, чтобы обновить сессию")
            .setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
            .build()
        prompt.authenticate(info)
    }

    /** Принудительно показать системный запрос только с биометрией (без PIN) при включённом флаге. */
    fun requestIfEnabled(activity: FragmentActivity, onSuccess: () -> Unit, onFail: () -> Unit = {}) {
        if (!isEnabled(activity)) {
            onSuccess()
            return
        }
        request(activity, onSuccess, onFail)
    }
}
