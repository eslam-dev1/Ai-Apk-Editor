package com.example.domain.usecase

import android.content.Context
import com.example.aiapkeditor.engine.mods.ApkModification
import com.example.aiapkeditor.engine.mods.ApkModificationRegistry
import com.example.aiapkeditor.engine.mods.ModApplicability
import com.example.aiapkeditor.engine.mods.ModificationInput
import com.example.data.model.LogLevel
import com.example.data.repository.DecodedWorkspaceBackupManager
import com.example.data.repository.OperationLogStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class RunModificationUseCase(
    context: Context
) {
    private val backupManager = DecodedWorkspaceBackupManager(context)

    suspend fun inspectMods(
        decodedDir: File = backupManager.getDecodedDir()
    ): List<ModApplicability> = withContext(Dispatchers.IO) {
        ApkModificationRegistry.inspectAll(decodedDir)
    }

    suspend fun readDeclaredPermissions(
        decodedDir: File = backupManager.getDecodedDir()
    ): List<String> = withContext(Dispatchers.IO) {
        com.example.aiapkeditor.engine.mods.ManifestUtils.listPermissions(decodedDir)
    }

    suspend fun isDebuggableEnabled(
        decodedDir: File = backupManager.getDecodedDir()
    ): Boolean = withContext(Dispatchers.IO) {
        com.example.aiapkeditor.engine.mods.ManifestUtils.isDebuggableEnabled(decodedDir)
    }

    suspend operator fun invoke(
        mod: ApkModification,
        input: ModificationInput = ModificationInput(),
        decodedDir: File = backupManager.getDecodedDir()
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            backupManager.ensureBackup(decodedDir)
        }.fold(
            onSuccess = {
                val result = mod.apply(decodedDir, input)
                result.onSuccess { summary ->
                    OperationLogStore.log("[${mod.id}] $summary", LogLevel.SUCCESS)
                }.onFailure { err ->
                    OperationLogStore.log(
                        "[${mod.id}] Failed: ${err.localizedMessage}",
                        LogLevel.ERROR,
                        err.stackTraceToString()
                    )
                }
                result
            },
            onFailure = { backupError ->
                Result.failure(backupError)
            }
        )
    }
}
