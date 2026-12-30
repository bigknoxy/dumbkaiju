package io.github.bigknoxy.dumbkaiju.terminal

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores SSH credentials encrypted with an Android Keystore AES/GCM key.
 */
class HerdrSecretStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun savePrivateKey(pem: String) {
        if (pem.isBlank()) {
            prefs.edit().remove(KEY_PRIVATE_KEY).apply()
        } else {
            writeSecret(KEY_PRIVATE_KEY, pem)
        }
    }

    fun getPrivateKey(): String? = readSecret(KEY_PRIVATE_KEY)

    fun savePublicKey(publicKey: String) {
        if (publicKey.isBlank()) {
            prefs.edit().remove(KEY_PUBLIC_KEY).apply()
        } else {
            prefs.edit().putString(KEY_PUBLIC_KEY, publicKey.trim()).apply()
        }
    }

    fun getPublicKey(): String? = prefs.getString(KEY_PUBLIC_KEY, null)

    fun savePassphrase(passphrase: String) {
        if (passphrase.isEmpty()) {
            prefs.edit().remove(KEY_PASSPHRASE).apply()
        } else {
            writeSecret(KEY_PASSPHRASE, passphrase)
        }
    }

    fun getPassphrase(): String? = readSecret(KEY_PASSPHRASE)

    fun savePassword(password: String) {
        if (password.isEmpty()) {
            prefs.edit().remove(KEY_PASSWORD).apply()
        } else {
            writeSecret(KEY_PASSWORD, password)
        }
    }

    fun getPassword(): String? = readSecret(KEY_PASSWORD)

    fun hasPrivateKey(): Boolean = prefs.contains(KEY_PRIVATE_KEY)

    fun hasPassword(): Boolean = prefs.contains(KEY_PASSWORD)

    fun clearSecrets() {
        prefs.edit().clear().apply()
    }

    private fun writeSecret(key: String, plaintext: String) {
        val encrypted = encrypt(plaintext) ?: return
        prefs.edit().putString(key, encrypted).apply()
    }

    private fun readSecret(key: String): String? {
        val stored = prefs.getString(key, null) ?: return null
        return decrypt(stored)
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) {
            return existing.secretKey
        }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encrypt(plaintext: String): String? {
        return runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
            val encodedIv = Base64.encodeToString(iv, Base64.NO_WRAP)
            val encodedCiphertext = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
            "$encodedIv:$encodedCiphertext"
        }.getOrNull()
    }

    private fun decrypt(stored: String): String? {
        return runCatching {
            val separator = stored.indexOf(':')
            if (separator <= 0) return@runCatching null
            val iv = Base64.decode(stored.substring(0, separator), Base64.NO_WRAP)
            val ciphertext = Base64.decode(stored.substring(separator + 1), Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        }.getOrNull()
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "dumbkaiju_herdr_ssh_key"
        const val PREFS_NAME = "dumbkaiju_herdr_secrets"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val KEY_PRIVATE_KEY = "ssh_private_key"
        const val KEY_PUBLIC_KEY = "ssh_public_key"
        const val KEY_PASSPHRASE = "ssh_passphrase"
        const val KEY_PASSWORD = "ssh_password"
    }
}
