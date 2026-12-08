package com.example.aiapkeditor.engine.mods

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.w3c.dom.Element
import java.io.File

class ChangeSdkMod : ApkModification {
    override val id = "change_sdk"
    override val title = "Change SDK levels"
    override val description = "Updates minSdk / targetSdk. Use with care."
    override val requiresUserInput = true

    override suspend fun isApplicable(decodedDir: File): Boolean = withContext(Dispatchers.IO) {
        ManifestUtils.manifestFile(decodedDir).exists()
    }

    override suspend fun apply(
        decodedDir: File,
        input: ModificationInput
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val newMin = input.intValue
            val newTarget = input.textValue?.trim()?.toIntOrNull()
            require(newMin != null || newTarget != null) {
                "Provide minSdk and/or targetSdk."
            }
            if (newMin != null) {
                require(newMin > 0) { "minSdk must be > 0." }
            }
            if (newTarget != null) {
                require(newTarget > 0) { "targetSdk must be > 0." }
            }
            if (newMin != null && newTarget != null && newMin > newTarget) {
                error("minSdk ($newMin) cannot be greater than targetSdk ($newTarget).")
            }

            val doc = ManifestUtils.load(decodedDir)
            val manifest = ManifestUtils.manifestElement(doc)
            val usesSdk = doc.getElementsByTagName("uses-sdk").item(0) as? Element
                ?: doc.createElement("uses-sdk").also { manifest.appendChild(it) }

            if (newMin != null) {
                ManifestUtils.setAndroidAttr(usesSdk, "minSdkVersion", newMin.toString())
            }
            if (newTarget != null) {
                ManifestUtils.setAndroidAttr(usesSdk, "targetSdkVersion", newTarget.toString())
            }
            ManifestUtils.save(decodedDir, doc)
            Result.success(
                "SDK updated: min=${newMin ?: "unchanged"}, target=${newTarget ?: "unchanged"}."
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}
