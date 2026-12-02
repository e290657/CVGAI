package com.cvgai.app.data.local

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * 密钥安全存储：Android Keystore 主密钥 + EncryptedSharedPreferences。
 * 红线：Key 本体只进加密存储；Room/DataStore/日志/导出文件一律不出现。
 */
class SecureKeyStore(context: Context) {

    private val masterKey = MasterKey.Builder(context.applicationContext)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val prefs = EncryptedSharedPreferences.create(
        context.applicationContext,
        "cvgai_secure_prefs",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    private fun keyName(providerId: String): String = "api_key_$providerId"

    fun saveApiKey(providerId: String, key: CharArray) {
        val chars = key.copyOf()
        try {
            prefs.edit().putString(keyName(providerId), chars.concatToString()).apply()
        } finally {
            chars.fill('\u0000')
        }
    }

    fun hasApiKey(providerId: String): Boolean = prefs.contains(keyName(providerId))

    fun useApiKey(providerId: String, block: (CharArray) -> Unit) {
        val stored = prefs.getString(keyName(providerId), null) ?: return
        val chars = stored.toCharArray()
        try {
            block(chars)
        } finally {
            chars.fill('\u0000')
        }
    }

    fun maskedApiKey(providerId: String): String {
        if (!hasApiKey(providerId)) return ""
        val raw = prefs.getString(keyName(providerId), null).orEmpty()
        return if (raw.length <= 4) "****" else "****" + raw.takeLast(4)
    }

    fun clearApiKey(providerId: String) {
        prefs.edit().remove(keyName(providerId)).apply()
    }
}
