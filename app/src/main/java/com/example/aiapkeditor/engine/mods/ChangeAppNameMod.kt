package com.example.aiapkeditor.engine.mods

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class ChangeAppNameMod : ApkModification {
    override val id = "change_app_name"
    override val title = "Change app name"
    override val description = "Updates a plain android:label on <application>."
    override val requiresUserInput = true

    override suspend fun isApplicable(decodedDir: File): Boolean = withContext(Dispatchers.IO) {
        ManifestUtils.manifestFile(decodedDir).exists()
    }

    override suspend fun apply(
        decodedDir: File,
        input: ModificationInput
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val trimmed = input.textValue?.trim().orEmpty()
            require(trimmed.isNotEmpty()) { "App name cannot be blank." }

            val doc = ManifestUtils.load(decodedDir)
            val app = ManifestUtils.applicationElement(doc)
                ?: error("No <application> element.")

            val currentLabel = ManifestUtils.androidAttr(app, "label").orEmpty()
            if (currentLabel.startsWith("@string/")) {
                error("Label points to $currentLabel. Edit string resource instead.")
            }

            ManifestUtils.setAndroidAttr(app, "label", trimmed)
            ManifestUtils.save(decodedDir, doc)
            Result.success("App name updated to \"$trimmed\".")
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}
