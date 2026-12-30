package de.dasuku.synocourier.security

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyInfo
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import android.util.Base64
import de.dasuku.synocourier.model.BackupConfig
import de.dasuku.synocourier.settings.AppSettings
import org.json.JSONObject
import java.security.KeyStore
import java.security.ProviderException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import de.dasuku.synocourier.R
import de.dasuku.synocourier.tr

object CredentialVault {
    private const val PREFS_NAME = "nasbackup_secure_store"
    private const val PREF_CONFIG_LEGACY = "encrypted_config"
    private const val PREF_CONFIG_V2 = "encrypted_config_v2"
    private const val PREF_CONNECTION_TEST_SUCCESSFUL = "connection_test_successful"
    private const val PREF_CONNECTION_TEST_AT = "connection_test_at"
    private const val PREF_LAST_CONTACT_AT = "nas_last_contact_at"
    private const val PREF_LAST_CONTACT_OK = "nas_last_contact_ok"
    private const val KEY_ALIAS = "nasbackup_aes256_gcm_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private val AAD = "de.dasuku.synocourier:encrypted-config:v2".toByteArray(Charsets.UTF_8)

    fun save(
        context: Context,
        config: BackupConfig,
        invalidateConnectionTest: Boolean = false
    ): String {
        config.validate()
        return storeEncryptedConfig(context, config, invalidateConnectionTest)
    }

    fun saveAfterPasswordDeletion(context: Context, config: BackupConfig): String {
        clearSessionCookie(context, config.nasUrl, config.username)
        return saveWithoutValidation(context, config.copy(password = ""), invalidateConnectionTest = true)
    }

    fun saveWithoutValidation(
        context: Context,
        config: BackupConfig,
        invalidateConnectionTest: Boolean = false
    ): String {
        return storeEncryptedConfig(context, config, invalidateConnectionTest)
    }

    fun hasSuccessfulConnectionTest(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(PREF_CONNECTION_TEST_SUCCESSFUL, false)

    fun setSuccessfulConnectionTest(context: Context, successful: Boolean) {
        val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(PREF_CONNECTION_TEST_SUCCESSFUL, successful)
        if (!successful) editor.remove(PREF_CONNECTION_TEST_AT)
        check(editor.commit()) { tr(R.string.verbindungsstatus_konnte_nicht_gespeichert) }
    }

    fun recordConnectionTest(context: Context, successful: Boolean) {
        check(
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(PREF_CONNECTION_TEST_SUCCESSFUL, successful)
                .putLong(PREF_CONNECTION_TEST_AT, System.currentTimeMillis())
                .putLong(PREF_LAST_CONTACT_AT, System.currentTimeMillis())
                .putBoolean(PREF_LAST_CONTACT_OK, successful)
                .commit()
        ) { tr(R.string.verbindungstestergebnis_konnte_nicht) }
    }

    /** Letzter Kontakt zum NAS (Anmeldung bei Test, Backup, Ordnerauswahl …) und ob er geklappt hat. */
    fun recordNasContact(context: Context, successful: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putLong(PREF_LAST_CONTACT_AT, System.currentTimeMillis())
            .putBoolean(PREF_LAST_CONTACT_OK, successful)
            .apply()
    }
    fun lastNasContactAt(context: Context): Long =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getLong(PREF_LAST_CONTACT_AT, 0L)
    fun lastNasContactOk(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(PREF_LAST_CONTACT_OK, false)

    fun connectionTestAt(context: Context): Long =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(PREF_CONNECTION_TEST_AT, 0L)

    fun saveSessionCookie(context: Context, nasUrl: String, username: String, cookie: String) {
        require(cookie.startsWith("id=") && cookie.length > 3) { tr(R.string.dsm_session_cookie_ist_ungueltig) }
        val scope = sessionCookieScope(nasUrl, username)
        val aad = "de.dasuku.synocourier:session-cookie:v1:$scope".toByteArray(Charsets.UTF_8)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        cipher.updateAAD(aad)
        val encrypted = cipher.doFinal(cookie.toByteArray(Charsets.UTF_8))
        val stored = cipher.iv + encrypted
        check(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString("session_cookie_$scope", Base64.encodeToString(stored, Base64.NO_WRAP))
            .commit()) { tr(R.string.dsm_session_cookie_konnte_nicht_gespeichert) }
    }

    fun loadSessionCookie(context: Context, nasUrl: String, username: String): String? {
        val scope = sessionCookieScope(nasUrl, username)
        val encoded = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("session_cookie_$scope", null) ?: return null
        return runCatching {
            val stored = Base64.decode(encoded, Base64.NO_WRAP)
            require(stored.size > 28)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, stored.copyOfRange(0, 12)))
            cipher.updateAAD("de.dasuku.synocourier:session-cookie:v1:$scope".toByteArray(Charsets.UTF_8))
            cipher.doFinal(stored.copyOfRange(12, stored.size)).toString(Charsets.UTF_8)
                .takeIf { it.startsWith("id=") && it.length > 3 }
        }.getOrNull()
    }

    fun saveSessionId(context: Context, nasUrl: String, username: String, sid: String) {
        require(sid.isNotBlank()) { tr(R.string.dsm_session_id_ist_ungueltig) }
        val scope = sessionCookieScope(nasUrl, username)
        val aad = "de.dasuku.synocourier:session-id:v1:$scope".toByteArray(Charsets.UTF_8)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        cipher.updateAAD(aad)
        val encrypted = cipher.doFinal(sid.toByteArray(Charsets.UTF_8))
        val stored = cipher.iv + encrypted
        check(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString("session_id_$scope", Base64.encodeToString(stored, Base64.NO_WRAP))
            .commit()) { tr(R.string.dsm_session_id_konnte_nicht_gespeichert) }
    }

    fun loadSessionId(context: Context, nasUrl: String, username: String): String? {
        val scope = sessionCookieScope(nasUrl, username)
        val encoded = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("session_id_$scope", null) ?: return null
        return runCatching {
            val stored = Base64.decode(encoded, Base64.NO_WRAP)
            require(stored.size > 28)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, stored.copyOfRange(0, 12)))
            cipher.updateAAD("de.dasuku.synocourier:session-id:v1:$scope".toByteArray(Charsets.UTF_8))
            cipher.doFinal(stored.copyOfRange(12, stored.size)).toString(Charsets.UTF_8)
                .takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    fun clearSessionId(context: Context, nasUrl: String, username: String) {
        val scope = sessionCookieScope(nasUrl, username)
        check(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .remove("session_id_$scope").commit()) { tr(R.string.dsm_session_id_konnte_nicht_geloescht_werden) }
    }

    fun clearSessionCookie(context: Context, nasUrl: String, username: String) {
        val scope = sessionCookieScope(nasUrl, username)
        check(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .remove("session_cookie_$scope")
            .remove("session_id_$scope")
            .commit()) { tr(R.string.dsm_sitzung_konnte_nicht_geloescht_werden) }
    }

    /** Löscht alle gespeicherten DSM-Sitzungen (alle Benutzer/Adressen). */
    fun clearAllSessions(context: Context) {
        val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = preferences.edit()
        preferences.all.keys
            .filter { it.startsWith("session_cookie_") || it.startsWith("session_id_") }
            .forEach { editor.remove(it) }
        check(editor.commit()) { tr(R.string.dsm_sitzungen_konnten_nicht_geloescht_werden) }
    }

    fun clearAll(context: Context) {
        val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        check(preferences.edit().clear().commit()) { tr(R.string.gespeicherte_zugangsdaten_und_sessions) }

        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (keyStore.containsAlias(KEY_ALIAS)) keyStore.deleteEntry(KEY_ALIAS)
    }

    private fun sessionCookieScope(nasUrl: String, username: String): String =
        java.security.MessageDigest.getInstance("SHA-256")
            .digest("$nasUrl|$username".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun storeEncryptedConfig(
        context: Context,
        config: BackupConfig,
        invalidateConnectionTest: Boolean = false
    ): String {
        val key = getOrCreateKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        cipher.updateAAD(AAD)

        val plainText = config.toJson().toString().toByteArray(Charsets.UTF_8)
        val encrypted = cipher.doFinal(plainText)
        val iv = cipher.iv
        val stored = ByteArray(iv.size + encrypted.size)
        System.arraycopy(iv, 0, stored, 0, iv.size)
        System.arraycopy(encrypted, 0, stored, iv.size, encrypted.size)

        val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(PREF_CONFIG_V2, Base64.encodeToString(stored, Base64.NO_WRAP))
            .remove(PREF_CONFIG_LEGACY)
        if (invalidateConnectionTest) {
            editor.putBoolean(PREF_CONNECTION_TEST_SUCCESSFUL, false)
            editor.remove(PREF_CONNECTION_TEST_AT)
        }
        check(editor.commit()) { tr(R.string.nas_konfiguration_konnte_nicht_gespeichert) }

        return securityLevel()
    }

    fun load(context: Context): BackupConfig? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = prefs.getString(PREF_CONFIG_V2, null)
        if (current != null) return decrypt(context, current, useAad = true)

        // Migration of existing installations: the old AES-GCM blob had no AAD.
        // The legacy value is removed only after the authenticated v2 value was saved.
        val legacy = prefs.getString(PREF_CONFIG_LEGACY, null) ?: return null
        val config = decrypt(context, legacy, useAad = false) ?: return null
        save(context, config)
        return config
    }

    private fun decrypt(context: Context, encoded: String, useAad: Boolean): BackupConfig? {
        return try {
            val stored = Base64.decode(encoded, Base64.NO_WRAP)
            require(stored.size > 12 + 16) { tr(R.string.die_verschluesselte_konfiguration_ist) }

            val iv = stored.copyOfRange(0, 12)
            val ciphertext = stored.copyOfRange(12, stored.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            if (useAad) cipher.updateAAD(AAD)
            val clearText = cipher.doFinal(ciphertext).toString(Charsets.UTF_8)
            val json = JSONObject(clearText)
            AppSettings.migrateLegacySchedule(context, json)
            BackupConfig.fromJson(json)
        } catch (_: Exception) {
            null
        }
    }

    fun securityLevel(): String {
        val key = getOrCreateKey()
        return runCatching {
            val keyInfo = SecretKeyFactory.getInstance(key.algorithm, "AndroidKeyStore")
                .getKeySpec(key, KeyInfo::class.java)
            if (Build.VERSION.SDK_INT >= 31) {
                // Reflection avoids compile-time dependence on KeyInfo API additions.
                when (keyInfo.javaClass.getMethod("getSecurityLevel").invoke(keyInfo) as Int) {
                    2 -> tr(R.string.strongbox_hardwaregestuetzt)
                    1 -> tr(R.string.tee_hardwaregestuetzt)
                    else -> tr(R.string.software_keystore)
                }
            } else {
                val hardwareBacked = keyInfo.javaClass
                    .getMethod("isInsideSecureHardware")
                    .invoke(keyInfo) as Boolean
                if (hardwareBacked) {
                    tr(R.string.hardwaregestuetzter_android_keystore)
                } else {
                    tr(R.string.software_keystore)
                }
            }
        }.getOrElse {
            tr(R.string.android_keystore_aktiv_hardwarestatus_nicht, it.javaClass.simpleName)
        }
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        if (Build.VERSION.SDK_INT >= 28) {
            try {
                return generateKey(useStrongBox = true)
            } catch (_: StrongBoxUnavailableException) {
                // Use the TEE when StrongBox is not present or unavailable.
            } catch (_: ProviderException) {
                // Some Android providers report StrongBox failures as ProviderException.
            }
        }
        return generateKey(useStrongBox = false)
    }

    private fun generateKey(useStrongBox: Boolean): SecretKey {
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        val builder = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .setUserAuthenticationRequired(false)

        if (Build.VERSION.SDK_INT >= 28) builder.setIsStrongBoxBacked(useStrongBox)
        generator.init(builder.build())
        return generator.generateKey()
    }
}