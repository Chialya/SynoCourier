package de.dasuku.synocourier.security

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyInfo
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import android.util.Base64
import de.dasuku.synocourier.model.BackupConfig
import org.json.JSONObject
import java.security.KeyStore
import java.security.ProviderException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec

object CredentialVault {
    private const val PREFS_NAME = "nasbackup_secure_store"
    private const val PREF_CONFIG_LEGACY = "encrypted_config"
    private const val PREF_CONFIG_V2 = "encrypted_config_v2"
    private const val PREF_CONNECTION_TEST_SUCCESSFUL = "connection_test_successful"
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
        check(
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(PREF_CONNECTION_TEST_SUCCESSFUL, successful)
                .commit()
        ) { "Verbindungsstatus konnte nicht gespeichert werden." }
    }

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
        }
        check(editor.commit()) { "NAS-Konfiguration konnte nicht gespeichert werden." }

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
            require(stored.size > 12 + 16) { "Die verschlüsselte Konfiguration ist unvollständig." }

            val iv = stored.copyOfRange(0, 12)
            val ciphertext = stored.copyOfRange(12, stored.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            if (useAad) cipher.updateAAD(AAD)
            val clearText = cipher.doFinal(ciphertext).toString(Charsets.UTF_8)
            BackupConfig.fromJson(JSONObject(clearText))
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
                    2 -> "StrongBox (hardwaregestützt)"
                    1 -> "TEE (hardwaregestützt)"
                    else -> "Software-Keystore"
                }
            } else {
                val hardwareBacked = keyInfo.javaClass
                    .getMethod("isInsideSecureHardware")
                    .invoke(keyInfo) as Boolean
                if (hardwareBacked) {
                    "Hardwaregestützter Android-Keystore"
                } else {
                    "Software-Keystore"
                }
            }
        }.getOrElse {
            "Android Keystore aktiv (Hardwarestatus nicht ermittelbar: ${it.javaClass.simpleName})"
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