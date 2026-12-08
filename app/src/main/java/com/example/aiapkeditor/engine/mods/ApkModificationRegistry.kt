package com.example.aiapkeditor.engine.mods

import java.io.File

data class ModApplicability(
    val mod: ApkModification,
    val isApplicable: Boolean
)

/**
 * Central stateless registry of all [ApkModification] implementations.
 */
object ApkModificationRegistry {

    private val extraMods: List<ApkModification> = listOf(
        ChangePackageNameMod(),
        EditStringResourceMod(),
        ReplaceLauncherIconMod(),
        RemoveDecodedFileMod(),
        AllowCleartextTrafficMod(),
        AllowBackupMod(),
        TrustUserCertificatesMod(),
        ExtractNativeLibsMod(),
        StripAdTrackingPermissionsMod()
    )

    val allMods: List<ApkModification> = ModificationRegistry.all + extraMods

    fun findById(id: String): ApkModification? =
        ModificationRegistry.byId(id) ?: allMods.firstOrNull { it.id == id }

    suspend fun getApplicableMods(decodedDir: File): List<ApkModification> {
        return allMods.filter { mod ->
            runCatching { mod.isApplicable(decodedDir) }.getOrDefault(false)
        }
    }

    suspend fun inspectAll(decodedDir: File): List<ModApplicability> {
        return allMods.map { mod ->
            val applicable = runCatching { mod.isApplicable(decodedDir) }.getOrDefault(false)
            ModApplicability(mod = mod, isApplicable = applicable)
        }
    }
}
