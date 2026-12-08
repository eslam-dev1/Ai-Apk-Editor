package com.example.aiapkeditor.engine.mods

import java.io.File

/**
 * Common contract for every APK modification.
 * Implementations MUST be stateless — all state lives in decodedDir.
 */
interface ApkModification {
    val id: String
    val title: String
    val description: String
    val requiresUserInput: Boolean

    /** Returns true if this mod makes sense for the given decoded APK. */
    suspend fun isApplicable(decodedDir: File): Boolean

    /**
     * Applies the mod to the decoded files.
     * @return Result.success with a human-readable summary, or Result.failure
     *         with a clear error message. Never throws.
     */
    suspend fun apply(
        decodedDir: File,
        input: ModificationInput
    ): Result<String>
}

data class ModificationInput(
    val textValue: String? = null,
    val fileValue: File? = null,
    val intValue: Int? = null,
    val boolValue: Boolean? = null
)
