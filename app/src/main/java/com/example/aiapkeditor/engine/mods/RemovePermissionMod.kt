package com.example.aiapkeditor.engine.mods

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.w3c.dom.Element
import java.io.File

class RemovePermissionMod : ApkModification {
    override val id = "remove_permission"
    override val title = "Remove permission"
    override val description = "Removes a <uses-permission> from the manifest."
    override val requiresUserInput = true

    override suspend fun isApplicable(decodedDir: File): Boolean = withContext(Dispatchers.IO) {
        ManifestUtils.manifestFile(decodedDir).exists()
    }

    override suspend fun apply(
        decodedDir: File,
        input: ModificationInput
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val target = input.textValue?.trim().orEmpty()
            require(target.isNotEmpty()) { "Permission name is empty." }

            val doc = ManifestUtils.load(decodedDir)
            val nodes = doc.getElementsByTagName("uses-permission")
            var removed = 0
            // Iterate backwards — removing nodes while iterating forward skips entries.
            for (i in nodes.length - 1 downTo 0) {
                val el = nodes.item(i) as? Element ?: continue
                if (ManifestUtils.androidAttr(el, "name") == target) {
                    el.parentNode?.removeChild(el)
                    removed++
                }
            }
            if (removed == 0) error("Permission '$target' not found in manifest.")
            ManifestUtils.save(decodedDir, doc)
            Result.success("Removed '$target' ($removed entry/entries).")
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}
