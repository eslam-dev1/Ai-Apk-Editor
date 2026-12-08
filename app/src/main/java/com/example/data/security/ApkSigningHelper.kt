package com.example.data.security

import com.android.apksig.ApkSigner
import java.io.File

object ApkSigningHelper {
    fun signApk(
        inputApk: File,
        outputApk: File,
        credentials: SigningCredentials,
        minSdkVersion: Int = 26
    ) {
        require(inputApk.exists() && inputApk.isFile) {
            "Aligned APK not found for signing: ${inputApk.absolutePath}"
        }
        outputApk.parentFile?.mkdirs()
        if (outputApk.exists()) {
            outputApk.delete()
        }

        val signerConfig = ApkSigner.SignerConfig.Builder(
            "CERT",
            credentials.privateKey,
            credentials.certificates
        ).build()

        val apkSigner = ApkSigner.Builder(listOf(signerConfig))
            .setInputApk(inputApk)
            .setOutputApk(outputApk)
            .setMinSdkVersion(minSdkVersion.coerceAtLeast(21))
            .setV1SigningEnabled(true)
            .setV2SigningEnabled(true)
            .setV3SigningEnabled(true)
            .build()

        apkSigner.sign()
    }
}
