package com.agustincantero.myexpenses.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

interface CredentialsRepository {
    suspend fun get(): Credentials?
    suspend fun save(credentials: Credentials)
}

private val Context.credentialsDataStore by preferencesDataStore(name = "credentials")

class CredentialsStore(private val context: Context) : CredentialsRepository {
    private val cipher = KeystoreCipher(alias = "credentials")

    override suspend fun get(): Credentials? {
        val prefs = context.credentialsDataStore.data.first()
        val url = prefs[URL]?.let(::decryptOrNull) ?: return null
        val key = prefs[KEY]?.let(::decryptOrNull) ?: return null
        return Credentials(url, key)
    }

    override suspend fun save(credentials: Credentials) {
        context.credentialsDataStore.edit { prefs ->
            prefs[URL] = cipher.encrypt(credentials.url.trim())
            prefs[KEY] = cipher.encrypt(credentials.key.trim())
        }
    }

    // If the Keystore key was lost (for example after restoring the phone), it is treated as if there were no credentials.
    private fun decryptOrNull(value: String): String? = runCatching { cipher.decrypt(value) }.getOrNull()

    private companion object {
        val URL = stringPreferencesKey("url")
        val KEY = stringPreferencesKey("key")
    }
}
