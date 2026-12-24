package com.example.nuki_sesami_app

import android.content.Context
import com.example.nuki_sesami_app.base.AesGcmSecretCipher
import com.example.nuki_sesami_app.base.UserPreferences
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CredentialSecurityTest {
    private fun generateAesKey(): SecretKey {
        val generator = KeyGenerator.getInstance("AES")
        generator.init(256)
        return generator.generateKey()
    }

    @Test
    fun aesGcmSecretCipherRoundTripAndTamperRejection() {
        val key = generateAesKey()
        val otherKey = generateAesKey()
        val cipher = AesGcmSecretCipher { key }
        val otherCipher = AesGcmSecretCipher { otherKey }

        val first = cipher.encrypt("s3cr3t-p@ssw0rd-β")
        val second = cipher.encrypt("s3cr3t-p@ssw0rd-β")

        assertTrue(first.startsWith("v1:"))
        assertTrue(second.startsWith("v1:"))
        assertNotEquals("Each encryption must use a fresh random IV", first, second)
        assertFalse(first.contains("s3cr3t"))

        assertEquals("s3cr3t-p@ssw0rd-β", cipher.decrypt(first))
        assertEquals("s3cr3t-p@ssw0rd-β", cipher.decrypt(second))

        // Tampered, wrong-key, unprefixed, or invalid base64 payloads must fail cleanly
        assertNull(otherCipher.decrypt(first))
        assertNull(cipher.decrypt("not-prefixed"))
        assertNull(cipher.decrypt("v1:%%%invalid-base64%%%"))
        val tampered = first.dropLast(1) + if (first.last() == 'A') 'B' else 'A'
        assertNull(cipher.decrypt(tampered))
    }

    @Test
    fun userPreferencesEncryptsPasswordInCredentialsFileOnly() {
        val app = RuntimeEnvironment.getApplication()
        val key = generateAesKey()
        val cipher = AesGcmSecretCipher { key }
        val prefs = UserPreferences(app, cipher)

        prefs.save(R.string.preferences_key_mqtt_password, "super-secret")

        val mainFile = app.getSharedPreferences(
            app.getString(R.string.preferences_file_key),
            Context.MODE_PRIVATE
        )
        val credsFile = app.getSharedPreferences(
            app.getString(R.string.preferences_credentials_file_key),
            Context.MODE_PRIVATE
        )
        val passwordKey = app.getString(R.string.preferences_key_mqtt_password)

        assertFalse("Password must not be stored in backed-up shared preferences", mainFile.contains(passwordKey))
        val rawStored = credsFile.getString(passwordKey, null)
        assertNotNull(rawStored)
        assertTrue(rawStored!!.startsWith("v1:"))
        assertFalse(rawStored.contains("super-secret"))
        assertEquals("super-secret", prefs.load(R.string.preferences_key_mqtt_password, ""))

        // Clearing password removes credential entry
        prefs.save(R.string.preferences_key_mqtt_password, "")
        assertFalse(credsFile.contains(passwordKey))
        assertEquals("", prefs.load(R.string.preferences_key_mqtt_password, ""))
    }

    @Test
    fun userPreferencesMigratesLegacyPlaintextPasswordOnFirstLoad() {
        val app = RuntimeEnvironment.getApplication()
        val mainFile = app.getSharedPreferences(
            app.getString(R.string.preferences_file_key),
            Context.MODE_PRIVATE
        )
        val credsFile = app.getSharedPreferences(
            app.getString(R.string.preferences_credentials_file_key),
            Context.MODE_PRIVATE
        )
        val passwordKey = app.getString(R.string.preferences_key_mqtt_password)

        // Simulate legacy pre-upgrade install with plaintext password in main prefs
        mainFile.edit().putString(passwordKey, "legacy-password").apply()
        credsFile.edit().clear().apply()

        val key = generateAesKey()
        val prefs = UserPreferences(app, AesGcmSecretCipher { key })

        assertEquals("legacy-password", prefs.load(R.string.preferences_key_mqtt_password, ""))
        assertFalse("Legacy plaintext password must be deleted after migration", mainFile.contains(passwordKey))
        val migratedRaw = credsFile.getString(passwordKey, null)
        assertNotNull(migratedRaw)
        assertTrue(migratedRaw!!.startsWith("v1:"))
        assertNotEquals("legacy-password", migratedRaw)
        assertEquals("legacy-password", prefs.load(R.string.preferences_key_mqtt_password, ""))
    }

    @Test
    fun userPreferencesReturnsDefaultWhenStoredCiphertextIsCorrupted() {
        val app = RuntimeEnvironment.getApplication()
        val credsFile = app.getSharedPreferences(
            app.getString(R.string.preferences_credentials_file_key),
            Context.MODE_PRIVATE
        )
        val passwordKey = app.getString(R.string.preferences_key_mqtt_password)
        credsFile.edit().putString(passwordKey, "v1:corrupted-payload").apply()

        val prefs = UserPreferences(app, AesGcmSecretCipher { generateAesKey() })
        assertEquals("fallback", prefs.load(R.string.preferences_key_mqtt_password, "fallback"))
    }
}
