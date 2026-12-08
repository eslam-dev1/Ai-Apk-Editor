package com.example.domain.usecase

import android.content.Context
import com.example.data.model.LogLevel
import com.example.data.repository.DecodedWorkspaceBackupManager
import com.example.data.repository.OperationLogStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class UndoEditsUseCase(
    context: Context
) {
    private val backupManager = DecodedWorkspaceBackupManager(context)

    suspend operator fun invoke(): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val restored = backupManager.restoreBackup()
            if (restored) {
                OperationLogStore.log(
                    "Undid all edits by restoring decoded workspace backup.",
                    LogLevel.INFO
                )
            } else {
                OperationLogStore.log("No backup snapshot available to restore.", LogLevel.WARN)
            }
            restored
        }
    }
}
