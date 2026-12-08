package com.example.aiapkeditor.engine.mods

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class ChangeVersionMod : ApkModification {
    override val id = "change_version"
    override val title = "Change version"
    override val description = "Updates versionName and/or versionCode."
    override val requiresUserInput = true

    override suspend fun isApplicable(decodedDir: File): Boolean = withContext(Dispatchers.IO) {
        ManifestUtils.manifestFile(decodedDir).exists()
    }

    override suspend fun apply(
        decodedDir: File,
        input: ModificationInput
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val newCode = input.intValue
            val newName = input.textValue?.trim()?.takeIf { it.isNotEmpty() }
            require(newCode != null || newName != null) {
                "Provide at least versionCode or versionName."
            }

            val doc = ManifestUtils.load(decodedDir)
            val manifest = ManifestUtils.manifestElement(doc)

            val changes = mutableListOf<String>()
            if (newCode != null) {
                require(newCode > 0) { "versionCode must be > 0." }
                ManifestUtils.setAndroidAttr(manifest, "versionCode", newCode.toString())
                changes += "versionCode=$newCode"
            }
            if (newName != null) {
                ManifestUtils.setAndroidAttr(manifest, "versionName", newName)
                changes += "versionName=$newName"
            }
            ManifestUtils.save(decodedDir, doc)
            Result.success("Updated: ${changes.joinToString(", ")}")
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}
