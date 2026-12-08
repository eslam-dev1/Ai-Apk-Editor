package com.example.aiapkeditor.engine.mods

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.w3c.dom.Element
import java.io.File

class AllowCleartextTrafficMod : ApkModification {
    override val id: String = "allow_cleartext_traffic"
    override val title: String = "Allow Cleartext HTTP Traffic"
    override val description: String =
        "Sets android:usesCleartextTraffic=\"true\" so unencrypted HTTP requests are permitted."
    override val requiresUserInput: Boolean = false

    override suspend fun isApplicable(decodedDir: File): Boolean = withContext(Dispatchers.IO) {
        DecodedApkLocator.isDecodedWorkspace(decodedDir)
    }

    override suspend fun apply(
        decodedDir: File,
        input: ModificationInput
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val enabled = input.boolValue ?: true
            val count = DecodedApkLocator.setBooleanAppAttribute(
                decodedDir,
                "usesCleartextTraffic",
                enabled
            )
            Result.success("Set android:usesCleartextTraffic=\"$enabled\" in $count manifest(s)")
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}

class AllowBackupMod : ApkModification {
    override val id: String = "allow_backup"
    override val title: String = "Enable App Backup"
    override val description: String =
        "Sets android:allowBackup=\"true\" on <application> in AndroidManifest.xml."
    override val requiresUserInput: Boolean = false

    override suspend fun isApplicable(decodedDir: File): Boolean = withContext(Dispatchers.IO) {
        DecodedApkLocator.isDecodedWorkspace(decodedDir)
    }

    override suspend fun apply(
        decodedDir: File,
        input: ModificationInput
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val enabled = input.boolValue ?: true
            val count = DecodedApkLocator.setBooleanAppAttribute(decodedDir, "allowBackup", enabled)
            Result.success("Set android:allowBackup=\"$enabled\" in $count manifest(s)")
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}

class TrustUserCertificatesMod : ApkModification {
    override val id: String = "trust_user_certs"
    override val title: String = "Trust User CA Certificates"
    override val description: String =
        "Adds res/xml/network_security_config.xml trusting user-installed CAs for HTTPS inspection."
    override val requiresUserInput: Boolean = false

    override suspend fun isApplicable(decodedDir: File): Boolean = withContext(Dispatchers.IO) {
        DecodedApkLocator.isDecodedWorkspace(decodedDir) &&
            DecodedApkLocator.findResDirectories(decodedDir).isNotEmpty()
    }

    override suspend fun apply(
        decodedDir: File,
        input: ModificationInput
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val manifests = DecodedApkLocator.findManifestFiles(decodedDir)
            require(manifests.isNotEmpty()) { "AndroidManifest.xml not found in decoded directory." }

            val resDirs = DecodedApkLocator.findResDirectories(decodedDir)
            require(resDirs.isNotEmpty()) { "No res/ directory found in decoded APK." }

            val configXmlContent = """
                <?xml version="1.0" encoding="utf-8"?>
                <network-security-config>
                    <base-config cleartextTrafficPermitted="true">
                        <trust-anchors>
                            <certificates src="system" />
                            <certificates src="user" />
                        </trust-anchors>
                    </base-config>
                </network-security-config>
            """.trimIndent() + "\n"

            var writtenConfigs = 0
            for (resDir in resDirs) {
                val xmlFile = File(resDir, "xml/network_security_config.xml")
                xmlFile.parentFile?.mkdirs()
                xmlFile.writeText(configXmlContent)
                writtenConfigs++
            }

            var updatedManifests = 0
            for (manifest in manifests) {
                val doc = ManifestUtils.loadFile(manifest)
                val appEl = ManifestUtils.applicationElement(doc)
                    ?: throw IllegalStateException("<application> tag not found in ${manifest.name}.")
                ManifestUtils.setAndroidAttr(
                    appEl,
                    "networkSecurityConfig",
                    "@xml/network_security_config"
                )
                ManifestUtils.saveFile(manifest, doc)
                updatedManifests++
            }

            Result.success(
                "Configured user CA trust ($writtenConfigs config XML, $updatedManifests manifest)"
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}

class ExtractNativeLibsMod : ApkModification {
    override val id: String = "extract_native_libs"
    override val title: String = "Extract Native Libraries"
    override val description: String =
        "Sets android:extractNativeLibs=\"true\" when .so libraries exist in lib/."
    override val requiresUserInput: Boolean = false

    override suspend fun isApplicable(decodedDir: File): Boolean = withContext(Dispatchers.IO) {
        DecodedApkLocator.isDecodedWorkspace(decodedDir) &&
            DecodedApkLocator.hasNativeLibraries(decodedDir)
    }

    override suspend fun apply(
        decodedDir: File,
        input: ModificationInput
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val enabled = input.boolValue ?: true
            val count = DecodedApkLocator.setBooleanAppAttribute(
                decodedDir,
                "extractNativeLibs",
                enabled
            )
            Result.success("Set android:extractNativeLibs=\"$enabled\" in $count manifest(s)")
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}

class StripAdTrackingPermissionsMod : ApkModification {
    override val id: String = "strip_ad_permissions"
    override val title: String = "Strip Ad & Tracking Permissions"
    override val description: String =
        "Removes AD_ID and AdServices tracking <uses-permission> declarations from AndroidManifest.xml."
    override val requiresUserInput: Boolean = false

    private val trackingPermissions = setOf(
        "com.google.android.gms.permission.AD_ID",
        "android.permission.ACCESS_ADSERVICES_ATTRIBUTION",
        "android.permission.ACCESS_ADSERVICES_AD_ID",
        "android.permission.ACCESS_ADSERVICES_TOPICS",
        "android.permission.ACCESS_ADSERVICES_CUSTOM_AUDIENCE"
    )

    override suspend fun isApplicable(decodedDir: File): Boolean = withContext(Dispatchers.IO) {
        val manifests = DecodedApkLocator.findManifestFiles(decodedDir)
        manifests.any { manifest ->
            runCatching {
                val doc = ManifestUtils.loadFile(manifest)
                val perms = doc.getElementsByTagName("uses-permission")
                (0 until perms.length).any { idx ->
                    val el = perms.item(idx) as? Element ?: return@any false
                    ManifestUtils.androidAttr(el, "name") in trackingPermissions
                }
            }.getOrDefault(false)
        }
    }

    override suspend fun apply(
        decodedDir: File,
        input: ModificationInput
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val manifests = DecodedApkLocator.findManifestFiles(decodedDir)
            require(manifests.isNotEmpty()) { "AndroidManifest.xml not found in decoded directory." }

            var removedCount = 0
            for (manifest in manifests) {
                val doc = ManifestUtils.loadFile(manifest)
                val perms = doc.getElementsByTagName("uses-permission")
                val toRemove = mutableListOf<Element>()
                for (i in 0 until perms.length) {
                    val el = perms.item(i) as? Element ?: continue
                    val permName = ManifestUtils.androidAttr(el, "name")
                    if (permName in trackingPermissions) {
                        toRemove.add(el)
                    }
                }
                if (toRemove.isNotEmpty()) {
                    toRemove.forEach { it.parentNode?.removeChild(it) }
                    ManifestUtils.saveFile(manifest, doc)
                    removedCount += toRemove.size
                }
            }

            if (removedCount == 0) {
                Result.success("No ad or tracking permissions found to remove.")
            } else {
                Result.success("Removed $removedCount ad/tracking permission(s) from manifest")
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}
