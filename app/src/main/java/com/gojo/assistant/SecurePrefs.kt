package com.gojo.assistant

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec

object SecurePrefs {
    private const val prefsName = "gojo_secure"
    private const val valuePrefix = "secret_"

    fun saveApiKey(context: Context, value: String) = saveSecret(context, "provider_api_key", value)

    fun readApiKey(context: Context): String? = readSecret(context, "provider_api_key")

    fun saveSecret(context: Context, name: String, value: String) {
        require(name.matches(Regex("[a-z0-9_]{1,48}"))) { "Invalid secret name" }
        val keyName = preferenceKey(name)
        val prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        if (value.isBlank()) {
            prefs.edit().remove(keyName).apply()
            return
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey(aliasFor(name)))
        val payload = cipher.iv + cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        prefs.edit().putString(keyName, Base64.encodeToString(payload, Base64.NO_WRAP)).apply()
    }

    fun readSecret(context: Context, name: String): String? {
        require(name.matches(Regex("[a-z0-9_]{1,48}"))) { "Invalid secret name" }
        val encoded = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
            .getString(preferenceKey(name), null) ?: return null
        val payload = Base64.decode(encoded, Base64.NO_WRAP)
        require(payload.size > 12) { "Stored secret data is invalid" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(aliasFor(name)), GCMParameterSpec(128, payload.copyOfRange(0, 12)))
        return String(cipher.doFinal(payload.copyOfRange(12, payload.size)), Charsets.UTF_8)
    }

    private fun preferenceKey(name: String) = if (name == "provider_api_key") "provider_key" else valuePrefix + name

    private fun aliasFor(name: String): String {
        if (name == "provider_api_key") return "gojo_provider_key_v1"
        val digest = MessageDigest.getInstance("SHA-256").digest(name.toByteArray(Charsets.UTF_8))
        return "gojo_secret_" + digest.take(12).joinToString("") { "%02x".format(it) }
    }

    private fun getOrCreateKey(alias: String): java.security.Key {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        store.getKey(alias, null)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .build())
        return generator.generateKey()
    }
}
