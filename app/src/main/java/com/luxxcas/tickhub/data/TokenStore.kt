package com.luxxcas.tickhub.data

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.luxxcas.tickhub.util.AppLogger
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores the OAuth access token encrypted at rest using Android Keystore directly.
 * Never logs or exposes the token.
 *
 * The AES-256-GCM master key is generated inside Android Keystore (hardware-backed
 * on supported devices) and cannot be extracted. Each save uses a fresh random GCM
 * IV; only `iv:ciphertext` is written to a plain SharedPreferences file. No
 * third-party crypto library is involved.
 *
 * If Keystore becomes unavailable at any point (device migration / corrupted keys /
 * locked keyguard), degrades to a transient in-memory token: never persists in
 * plaintext, never crashes. The user is asked to sign in again on next launch.
 */
class TokenStore(context: Context) {

    private val appContext = context.applicationContext

    fun getToken(): String? {
        ensureInitialized(appContext)
        val stored = synchronized(prefsLock) {
            runCatching { encryptedPrefs?.getString(KEY_TOKEN, null) }
                .getOrElse { demote(); null }
        }
        return (stored?.let { unsealOrClear(it) } ?: transientToken)?.takeIf { it.isNotBlank() }
    }

    /** Returns true if the token was securely persisted; false means Keystore is
     *  unavailable and the token lives only in process memory (lost on restart). */
    fun saveToken(token: String): Boolean {
        ensureInitialized(appContext)
        val p = synchronized(prefsLock) { encryptedPrefs }
        if (p == null) {
            transientToken = token
            return false
        }
        val sealed = runCatching { seal(token) }.getOrNull()
        if (sealed == null) {
            demote()
            transientToken = token
            return false
        }
        // commit() synchronously persists: apply() failures happen on a background
        // thread, so the caller would never see them.
        return try {
            if (p.edit().putString(KEY_TOKEN, sealed).commit()) {
                transientToken = null
                true
            } else {
                demote()
                transientToken = token
                false
            }
        } catch (e: Exception) {
            demote()
            transientToken = token
            false
        }
    }

    /** Synchronous clear — guarantees the token is gone before logout returns. */
    fun clearSync() {
        try {
            synchronized(prefsLock) {
                // demote() 会把 encryptedPrefs 置空，但磁盘上可能仍有旧密文；
                // 登出必须直接删掉它，否则下次进程重启会重新读到旧 token。
                val prefs = encryptedPrefs
                    ?: appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                prefs.edit().remove(KEY_TOKEN).commit()
            }
        } catch (e: Exception) {
            demote()
        } finally {
            // Must happen even if the Keystore write threw.
            transientToken = null
        }
    }

    companion object {
        private const val KEY_TOKEN = "github_access_token"
        private const val PREFS_NAME = "tickhub_token_store"
        private const val KEY_ALIAS = "tickhub_token_aes_gcm"
        private const val GCM_TAG_BITS = 128
        // Keystore/SharedPreferences setup is expensive; RunTrackerWorker constructs
        // a TokenStore every 5s poll. Cache ONE instance per process.
        @Volatile
        private var cachedContext: Context? = null
        @Volatile
        private var encryptedPrefs: SharedPreferences? = null
        private val prefsLock = Any()

        // Keystore-unavailable fallback is PROCESS-WIDE, not per-instance:
        // VMs / DispatchEngine / RunTrackerWorker / BootReceiver each construct
        // their own TokenStore — an instance field lost the token for all
        // background paths. Lost on process death (never written to disk).
        @Volatile
        private var transientToken: String? = null

        private fun demote() {
            // Once Keystore/SharedPreferences start failing, stop using them for
            // the rest of this process. cachedContext stays set so initialization
            // does not keep rebuilding an expensive, failing key.
            synchronized(prefsLock) { encryptedPrefs = null }
            AppLogger.e("TokenStore", "Keystore unavailable at runtime, token will be transient")
        }

        private fun ensureInitialized(context: Context) {
            cachedContext?.let { return }
            synchronized(prefsLock) {
                if (cachedContext != null) return@synchronized
                val appCtx = context.applicationContext
                val result = runCatching {
                    val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    getOrCreateKey() // fail fast if Keystore is unavailable
                    prefs
                }.getOrElse {
                    AppLogger.e("TokenStore", "Keystore unavailable, token will be transient", it)
                    null
                }
                encryptedPrefs = result
                cachedContext = appCtx
            }
        }

        private fun getOrCreateKey(): SecretKey {
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                // User authentication is NOT required: background alarms must read
                // the token while the device is locked.
                .setUserAuthenticationRequired(false)
                .build()
            generator.init(spec)
            return generator.generateKey()
        }

        private fun seal(plain: String): String {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val iv = cipher.iv
            val body = cipher.doFinal(plain.toByteArray(StandardCharsets.UTF_8))
            return TokenCipherFormat.pack(iv, body)
        }

        private fun unseal(sealed: String): String {
            val (iv, body) = TokenCipherFormat.unpack(sealed)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            return String(cipher.doFinal(body), StandardCharsets.UTF_8)
        }

        private fun unsealOrClear(sealed: String): String? = runCatching { unseal(sealed) }
            .getOrElse {
                // Corrupted/rotated key: clear the unreadable ciphertext so the
                // next launch cleanly asks for sign-in instead of failing forever.
                AppLogger.e("TokenStore", "stored token unreadable, clearing", it)
                try { encryptedPrefs?.edit()?.remove(KEY_TOKEN)?.commit() } catch (_: Exception) { }
                null
            }
    }
}

/**
 * `iv:ciphertext` 密文格式的纯编解码（无 Android 依赖，可 JVM 单测）。
 * 使用标准无换行 Base64，与 Android Keystore 的 AES-256-GCM 输出一致。
 */
internal object TokenCipherFormat {
    const val IV_BYTES = 12

    fun pack(iv: ByteArray, ciphertext: ByteArray): String =
        java.util.Base64.getEncoder().encodeToString(iv) + ":" +
            java.util.Base64.getEncoder().encodeToString(ciphertext)

    fun unpack(sealed: String): Pair<ByteArray, ByteArray> {
        val parts = sealed.split(':', limit = 2)
        require(parts.size == 2) { "missing iv:ciphertext separator" }
        val iv = java.util.Base64.getDecoder().decode(parts[0])
        val body = java.util.Base64.getDecoder().decode(parts[1])
        require(iv.size == IV_BYTES) { "invalid GCM IV length" }
        return iv to body
    }
}
