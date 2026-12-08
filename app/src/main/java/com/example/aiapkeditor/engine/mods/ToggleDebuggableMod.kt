package com.example.aiapkeditor.engine.mods

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class ToggleDebuggableMod : ApkModification {
    override val id = "toggle_debuggable"
    override val title = "Toggle debuggable"
    override val description = "Adds or removes android:debuggable on <application>."
    override val requiresUserInput = true

    override suspend fun isApplicable(decodedDir: File): Boolean = withContext(Dispatchers.IO) {
        ManifestUtils.manifestFile(decodedDir).exists()
    }

    override suspend fun apply(
        decodedDir: File,
        input: ModificationInput
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val enable = input.boolValue
                ?: error("boolValue (true/false) is required.")

            val doc = ManifestUtils.load(decodedDir)
            val app = ManifestUtils.applicationElement(doc)
                ?: error("No <application> element.")
            if (enable) {
                ManifestUtils.setAndroidAttr(app, "debuggable", "true")
            } else {
                ManifestUtils.removeAndroidAttr(app, "debuggable")
            }
            ManifestUtils.save(decodedDir, doc)
            Result.success("Debuggable = $enable.")
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}
