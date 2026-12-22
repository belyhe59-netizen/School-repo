package org.bxkr.octodiary.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import org.bxkr.octodiary.Prefs
import org.bxkr.octodiary.authPrefs
import org.bxkr.octodiary.get
import org.bxkr.octodiary.saveSync
import java.security.KeyStore
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts sensitive authentication secrets (`access_token`, `mos_refresh_token`, `client_secret`)
 * using an Android Keystore AES-256/GCM key with transparent legacy plaintext migration.
 */
object SecureTokenStore {
    const val KEY_ACCESS_TOKEN = "access_token"
    const val KEY_MOS_REFRESH_TOKEN = "mos_refresh_token"
    const val KEY_CLIENT_SECRET = "client_secret"

    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "myschool_clean_auth_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val GCM_IV_BYTES = 12
    private const val ENC_PREFIX = "enc:v1:"

    private val lock = Any()

    @Volatile
    private var cachedKeystoreKey: SecretKey? = null

    fun putSecret(context: Context, key: String, plaintext: String?) {
        putSecret(context.authPrefs, key, plaintext)
    }

    fun putSecret(prefs: Prefs, key: String, plaintext: String?) {
        if (plaintext.isNullOrBlank()) {
            prefs.saveSync(key to null)
            return
        }
        val secretKey = getOrCreateAndroidKeystoreKey()
        val stored = if (secretKey != null) {
            runCatching { encryptWithKey(plaintext, secretKey) }.getOrElse { plaintext }
        } else {
            plaintext
        }
        prefs.saveSync(key to stored)
    }

    fun getSecret(context: Context, key: String): String? =
        getSecret(context.authPrefs, key)

    fun getSecret(prefs: Prefs, key: String): String? {
        val raw = prefs.get<String>(key)?.takeIf { it.isNotBlank() } ?: return null
        if (!raw.startsWith(ENC_PREFIX)) {
            // Transparent legacy plaintext migration into Keystore-encrypted storage
            val secretKey = getOrCreateAndroidKeystoreKey()
            if (secretKey != null) {
                runCatching {
                    val encrypted = encryptWithKey(raw, secretKey)
                    prefs.saveSync(key to encrypted)
                }
            }
            return raw
        }
        val secretKey = getOrCreateAndroidKeystoreKey() ?: return null
        return runCatching { decryptWithKey(raw, secretKey) }.getOrNull()
    }

    fun clearSecrets(context: Context) {
        clearSecrets(context.authPrefs)
    }

    fun clearSecrets(prefs: Prefs) {
        prefs.saveSync(
            KEY_ACCESS_TOKEN to null,
            KEY_MOS_REFRESH_TOKEN to null,
            KEY_CLIENT_SECRET to null,
            "refresh_token" to null
        )
    }

    fun hasAccessToken(context: Context): Boolean = !getSecret(context, KEY_ACCESS_TOKEN).isNullOrBlank()

    internal fun encryptWithKey(plaintext: String, key: SecretKey, provideIv: Boolean = false): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        if (provideIv) {
            val iv = ByteArray(GCM_IV_BYTES)
            SecureRandom().nextBytes(iv)
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        } else {
            cipher.init(Cipher.ENCRYPT_MODE, key)
        }
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.getUrlEncoder().withoutPadding().encodeToString(iv)
        val ctB64 = Base64.getUrlEncoder().withoutPadding().encodeToString(ciphertext)
        return "$ENC_PREFIX$ivB64:$ctB64"
    }

    internal fun decryptWithKey(encoded: String, key: SecretKey): String? {
        if (!encoded.startsWith(ENC_PREFIX)) return encoded
        val body = encoded.removePrefix(ENC_PREFIX)
        val parts = body.split(':')
        if (parts.size != 2) return null
        val iv = runCatching { Base64.getUrlDecoder().decode(parts[0]) }.getOrNull() ?: return null
        val ct = runCatching { Base64.getUrlDecoder().decode(parts[1]) }.getOrNull() ?: return null
        if (iv.size != GCM_IV_BYTES || ct.isEmpty()) return null
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val plainBytes = cipher.doFinal(ct)
        return String(plainBytes, Charsets.UTF_8)
    }

    internal fun generateSoftwareAesKey(): SecretKey {
        val generator = KeyGenerator.getInstance("AES")
        generator.init(256)
        return generator.generateKey()
    }

    private fun getOrCreateAndroidKeystoreKey(): SecretKey? {
        cachedKeystoreKey?.let { return it }
        synchronized(lock) {
            cachedKeystoreKey?.let { return it }
            return runCatching {
                val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
                val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
                val resolved = existing ?: run {
                    val keyGenerator = KeyGenerator.getInstance(
                        KeyProperties.KEY_ALGORITHM_AES,
                        ANDROID_KEYSTORE
                    )
                    val spec = KeyGenParameterSpec.Builder(
                        KEY_ALIAS,
                        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                    )
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setKeySize(256)
                        .build()
                    keyGenerator.init(spec)
                    keyGenerator.generateKey()
                }
                cachedKeystoreKey = resolved
                resolved
            }.getOrNull()
        }
    }
}
