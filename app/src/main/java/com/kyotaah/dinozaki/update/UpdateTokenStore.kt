package com.kyotaah.dinozaki.update

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores the user's fine-grained GitHub read token encrypted at rest with an Android Keystore AES key.
 * The token is never written to logs or included in update status messages.
 */
internal object UpdateTokenStore {
    private const val PREFS = "dinozaki_private_updates"
    private const val TOKEN_KEY = "encrypted_github_token"
    private const val KEY_ALIAS = "com.kyotaah.dinozaki.private-update-token"
    private const val IV_BYTES = 12

    @Synchronized
    fun save(context: Context, token: String) {
        val clean = token.trim()
        require(clean.length in 20..512) { "Invalid token length" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(clean.toByteArray(Charsets.UTF_8))
        val combined = cipher.iv + encrypted
        val encoded = Base64.encodeToString(combined, Base64.NO_WRAP)
        check(context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(TOKEN_KEY, encoded).commit())
    }

    @Synchronized
    fun get(context: Context): String? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val encoded = prefs.getString(TOKEN_KEY, null) ?: return null
        return try {
            val bytes = Base64.decode(encoded, Base64.NO_WRAP)
            require(bytes.size > IV_BYTES)
            val iv = bytes.copyOfRange(0, IV_BYTES)
            val ciphertext = bytes.copyOfRange(IV_BYTES, bytes.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8).takeIf { it.isNotBlank() }
        } catch (_: AEADBadTagException) {
            // The GCM authentication tag failed: this ciphertext/key pair is permanently unusable.
            prefs.edit().remove(TOKEN_KEY).apply()
            null
        } catch (_: IllegalArgumentException) {
            // Malformed Base64 or an invalid encrypted-token envelope is permanent corruption.
            prefs.edit().remove(TOKEN_KEY).apply()
            null
        } catch (_: KeyPermanentlyInvalidatedException) {
            // Android explicitly reports that this key can no longer be used.
            prefs.edit().remove(TOKEN_KEY).apply()
            null
        } catch (_: Exception) {
            // Keystore/provider failures can be transient. Preserve the ciphertext for a later retry.
            null
        }
    }

    fun hasToken(context: Context): Boolean = get(context) != null

    @Synchronized
    fun clear(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(TOKEN_KEY).apply()
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .setUserAuthenticationRequired(false)
                .build(),
        )
        return generator.generateKey()
    }
}
