package com.example.aiapkeditor.engine.mods

object ModificationRegistry {

    /** Manifest category. */
    val manifestMods: List<ApkModification> = listOf(
        ChangeAppNameMod(),
        ChangeVersionMod(),
        ChangeSdkMod(),
        RemovePermissionMod(),
        ToggleDebuggableMod()
    )

    val all: List<ApkModification> = manifestMods

    fun byId(id: String): ApkModification? = all.firstOrNull { it.id == id }
}
