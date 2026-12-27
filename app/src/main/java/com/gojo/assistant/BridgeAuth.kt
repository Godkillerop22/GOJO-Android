package com.gojo.assistant

import android.content.Context
import android.util.Base64
import java.security.SecureRandom

object BridgeAuth {
    private const val prefsName = "gojo_bridge"
    private const val tokenName = "token"

    fun get(context: Context): String {
        val prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        return prefs.getString(tokenName, null) ?: regenerate(context)
    }

    fun regenerate(context: Context): String {
        val bytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val token = Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        context.getSharedPreferences(prefsName, Context.MODE_PRIVATE).edit().putString(tokenName, token).apply()
        return token
    }
}
