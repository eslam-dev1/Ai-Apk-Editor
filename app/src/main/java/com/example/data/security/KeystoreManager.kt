package com.example.data.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.Date

data class SigningCredentials(
    val privateKey: PrivateKey,
    val certificates: List<X509Certificate>,
    val keystoreFile: File
)

class KeystoreManager(
    private val context: Context
) {
    companion object {
        private const val KEYSTORE_FILE_NAME = "keystore.jks"
        private const val PREFS_NAME = "apk_editor_secure_keystore_prefs"
        private const val KEY_STORE_PASSWORD = "keystore_password"
        private const val KEY_ALIAS = "ai_apk_editor_signing_key"
        private const val PASSWORD_CHARS =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789!@#%^&*"
    }

    suspend fun getOrCreateSigningCredentials(): SigningCredentials = withContext(Dispatchers.IO) {
        val keystoreFile = File(context.filesDir, KEYSTORE_FILE_NAME)
        val prefs = getEncryptedPrefs()
        val existingPassword = prefs.getString(KEY_STORE_PASSWORD, null)

        if (keystoreFile.exists() && !existingPassword.isNullOrBlank()) {
            try {
                return@withContext loadKeystore(keystoreFile, existingPassword.toCharArray())
            } catch (_: Exception) {
                // Regenerate if existing keystore cannot be unlocked or is corrupt
                keystoreFile.delete()
            }
        }

        val newPassword = generateRandomPassword(24)
        prefs.edit().putString(KEY_STORE_PASSWORD, newPassword).apply()
        generateAndSaveKeystore(keystoreFile, newPassword.toCharArray())
    }

    @Suppress("DEPRECATION")
    private fun getEncryptedPrefs(): SharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        return EncryptedSharedPreferences.create(
            context,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    private fun loadKeystore(keystoreFile: File, password: CharArray): SigningCredentials {
        val keyStore = KeyStore.getInstance("PKCS12")
        FileInputStream(keystoreFile).use { fis ->
            keyStore.load(fis, password)
        }
        val privateKey = keyStore.getKey(KEY_ALIAS, password) as? PrivateKey
            ?: throw IllegalStateException("Signing private key missing from keystore.")
        val certChain = keyStore.getCertificateChain(KEY_ALIAS)
            ?.mapNotNull { it as? X509Certificate }
            ?.takeIf { it.isNotEmpty() }
            ?: listOf(
                keyStore.getCertificate(KEY_ALIAS) as? X509Certificate
                    ?: throw IllegalStateException("Signing certificate missing from keystore.")
            )
        return SigningCredentials(
            privateKey = privateKey,
            certificates = certChain,
            keystoreFile = keystoreFile
        )
    }

    private fun generateAndSaveKeystore(
        keystoreFile: File,
        password: CharArray
    ): SigningCredentials {
        val kpg = KeyPairGenerator.getInstance("RSA")
        kpg.initialize(2048, SecureRandom())
        val keyPair = kpg.generateKeyPair()

        val now = System.currentTimeMillis()
        val notBefore = Date(now - 24L * 60L * 60L * 1000L)
        val notAfter = Date(now + 25L * 365L * 24L * 60L * 60L * 1000L)
        val serial = BigInteger(64, SecureRandom()).abs().max(BigInteger.ONE)
        val subject = X500Name("CN=AI APK Editor, O=OnDevice Studio, C=US")

        val certBuilder = JcaX509v3CertificateBuilder(
            subject,
            serial,
            notBefore,
            notAfter,
            subject,
            keyPair.public
        )
        val contentSigner = JcaContentSignerBuilder("SHA256withRSA").build(keyPair.private)
        val certHolder = certBuilder.build(contentSigner)
        val certificate = JcaX509CertificateConverter().getCertificate(certHolder)

        val keyStore = KeyStore.getInstance("PKCS12")
        keyStore.load(null, password)
        keyStore.setKeyEntry(KEY_ALIAS, keyPair.private, password, arrayOf(certificate))

        keystoreFile.parentFile?.mkdirs()
        FileOutputStream(keystoreFile).use { fos ->
            keyStore.store(fos, password)
        }

        return SigningCredentials(
            privateKey = keyPair.private,
            certificates = listOf(certificate),
            keystoreFile = keystoreFile
        )
    }

    private fun generateRandomPassword(length: Int): String {
        val random = SecureRandom()
        return buildString(length) {
            repeat(length) {
                append(PASSWORD_CHARS[random.nextInt(PASSWORD_CHARS.length)])
            }
        }
    }
}
