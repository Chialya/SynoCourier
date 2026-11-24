package de.dasuku.nasbackuptest.security

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyInfo
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import android.util.Base64
import de.dasuku.nasbackuptest.model.BackupConfig
import org.json.JSONObject
import java.security.KeyFactory
import java.security.KeyStore
import java.security.ProviderException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object CredentialVault {
    private const val PREFS_NAME = "nasbackup_secure_store"
    private const val PREF_CONFIG = "encrypted_config"
    private const val KEY_ALIAS = "nasbackup_aes256_gcm_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128

    fun save(context: android.content.Context, config: BackupConfig): String {
        config.validate()
        val key = getOrCreateKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)

        val plainText = config.toJson().toString().toByteArray(Charsets.UTF_8)
        val encrypted = cipher.doFinal(plainText)
        val iv = cipher.iv
        val stored = ByteArray(iv.size + encrypted.size)
        System.arraycopy(iv, 0, stored, 0, iv.size)
        System.arraycopy(encrypted, 0, stored, iv.size, encrypted.size)

        context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
            .edit()
            .putString(PREF_CONFIG, Base64.encodeToString(stored, Base64.NO_WRAP))
            .apply()

        return securityLevel()
    }

    fun load(context: android.content.Context): BackupConfig? {
        val encoded = context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
            .getString(PREF_CONFIG, null) ?: return null

        val stored = Base64.decode(encoded, Base64.NO_WRAP)
        require(stored.size > 12) { "Die verschlüsselte Konfiguration ist beschädigt." }

        val iv = stored.copyOfRange(0, 12)
        val ciphertext = stored.copyOfRange(12, stored.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        val clearText = cipher.doFinal(ciphertext).toString(Charsets.UTF_8)
        return BackupConfig.fromJson(JSONObject(clearText))
    }

    fun securityLevel(): String {
        val key = getOrCreateKey()
        val keyInfo = KeyFactory.getInstance(key.algorithm, "AndroidKeyStore")
            .getKeySpec(key, KeyInfo::class.java)

        return if (Build.VERSION.SDK_INT >= 31) {
            when (keyInfo.securityLevel) {
                KeyProperties.SECURITY_LEVEL_STRONGBOX -> "StrongBox (hardwaregestützt)"
                KeyProperties.SECURITY_LEVEL_TRUSTED_ENVIRONMENT -> "TEE (hardwaregestützt)"
                else -> "Software-Keystore (kein Hardware-Schutz verfügbar)"
            }
        } else if (keyInfo.isInsideSecureHardware) {
            "Hardwaregestützter Android-Keystore"
        } else {
            "Software-Keystore"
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
                // Pixel-Geräte ohne StrongBox müssen mit dem TEE weiterarbeiten können.
            } catch (e: ProviderException) {
                // Einige Keystore-Implementierungen signalisieren fehlende StrongBox
                // über ProviderException. Der normale Android-Keystore wird versucht.
                if (!e.message.orEmpty().contains("StrongBox", ignoreCase = true)) throw e
            }
        }

        return generateKey(useStrongBox = false)
    }

    private fun generateKey(useStrongBox: Boolean): SecretKey {
        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            "AndroidKeyStore"
        )
        val builder = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .setUserAuthenticationRequired(false)

        if (Build.VERSION.SDK_INT >= 28) {
            builder.setIsStrongBoxBacked(useStrongBox)
        }

        generator.init(builder.build())
        return generator.generateKey()
    }
}
