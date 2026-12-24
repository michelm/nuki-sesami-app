package com.example.nuki_sesami_app.base

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.core.content.ContextCompat.getString
import com.example.nuki_sesami_app.R
import java.security.GeneralSecurityException
import java.util.concurrent.CopyOnWriteArrayList

class UserPreferences internal constructor(
    private val context: Context? = null,
    private val secretCipher: SecretCipher? = if (context != null) createDefaultSecretCipher() else null
) {
    constructor(context: Context? = null) : this(
        context = context,
        secretCipher = if (context != null) createDefaultSecretCipher() else null
    )

    private val handle: SharedPreferences? = context?.getSharedPreferences(
        getString(context, R.string.preferences_file_key),
        Context.MODE_PRIVATE
    )

    private val credentialsHandle: SharedPreferences? = context?.getSharedPreferences(
        getString(context, R.string.preferences_credentials_file_key),
        Context.MODE_PRIVATE
    )

    private val secretPreferenceKey: String? = context?.let {
        getString(it, R.string.preferences_key_mqtt_password)
    }

    private val observers = CopyOnWriteArrayList<(String, Any) -> Unit>()

    fun subscribe(observer: (String, Any) -> Unit): () -> Unit {
        observers.add(observer)
        return { unsubscribe(observer) }
    }

    fun unsubscribe(observer: (String, Any) -> Unit) {
        observers.remove(observer)
    }

    internal fun observerCount(): Int = observers.size

    private fun notify(key: String, value: Any) {
        observers.forEach {
            it.invoke(key, value) // notifies the observer of the changed value
        }
    }

    private fun isSecretKey(key: String): Boolean {
        return secretPreferenceKey != null && key == secretPreferenceKey
    }

    private fun saveSecret(key: String, value: String) {
        val creds = credentialsHandle
        if (creds != null) {
            val editor = creds.edit()
            if (value.isEmpty()) {
                editor.remove(key)
            } else {
                val encoded = try {
                    secretCipher?.encrypt(value) ?: value
                } catch (e: GeneralSecurityException) {
                    Log.w("prefs", "Failed to encrypt credential; falling back to credentials store", e)
                    value
                }
                editor.putString(key, encoded)
            }
            editor.apply()
        }

        // Remove any legacy plaintext entry from the backed-up preferences file
        if (handle?.contains(key) == true) {
            handle.edit().remove(key).apply()
        }
        notify(key, value)
    }

    private fun loadSecret(key: String, defaultValue: String): String {
        val stored = credentialsHandle?.getString(key, null)
        if (stored != null) {
            val cipher = secretCipher
            return if (cipher != null) {
                cipher.decrypt(stored) ?: defaultValue
            } else {
                stored
            }
        }

        // Seamless migration from legacy plaintext SharedPreferences on sideload upgrade
        val legacy = handle?.getString(key, null)
        if (legacy != null) {
            if (legacy.isNotEmpty()) {
                val encoded = try {
                    secretCipher?.encrypt(legacy) ?: legacy
                } catch (e: GeneralSecurityException) {
                    Log.w("prefs", "Failed to encrypt migrated credential", e)
                    legacy
                }
                credentialsHandle?.edit()?.putString(key, encoded)?.apply()
            }
            handle?.edit()?.remove(key)?.apply()
            return legacy
        }

        return defaultValue
    }

    private fun save(key: String, value: String) {
        if (isSecretKey(key)) {
            saveSecret(key, value)
            return
        }
        val editor = handle?.edit()
        editor?.putString(key, value)
        editor?.apply()
        notify(key, value)
    }

    fun save(key: Int, value: String) {
        if (context != null) {
            save(getString(context, key), value)
        }
    }

    private fun load(key: String, defaultValue: String): String {
        if (isSecretKey(key)) {
            return loadSecret(key, defaultValue)
        }
        return handle?.getString(key, defaultValue) ?: defaultValue
    }

    fun load(key: Int, defaultValue: String): String {
        return if (context != null) {
            load(getString(context, key), defaultValue)
        } else {
            defaultValue
        }
    }

    private fun save(key: String, value: Int) {
        val editor = handle?.edit()
        editor?.putInt(key, value)
        editor?.apply()
        notify(key, value)
    }

    fun save(key: Int, value: Int) {
        if (context != null) {
            save(getString(context, key), value)
        }
    }

    private fun load(key: String, defaultValue: Int): Int {
        val value = handle?.getInt(key, defaultValue)
        return value ?: defaultValue
    }

    fun load(key: Int, defaultValue: Int): Int {
        return if (context != null) {
            load(getString(context, key), defaultValue)
        } else {
            defaultValue
        }
    }

    private fun save(key: String, value: Boolean) {
        val editor = handle?.edit()
        editor?.putBoolean(key, value)
        editor?.apply()
        notify(key, value)
    }

    fun save(key: Int, value: Boolean) {
        if (context != null) {
            save(getString(context, key), value)
        }
    }

    private fun load(key: String, defaultValue: Boolean): Boolean {
        val value = handle?.getBoolean(key, defaultValue)
        return if (value != null) {
            value
        } else {
            defaultValue
        }
    }

    fun load(key: Int, defaultValue: Boolean): Boolean {
        return if (context != null) {
            load(getString(context, key), defaultValue)
        } else {
            defaultValue
        }
    }
}
