package com.example.domain.usecase

import android.content.Context
import com.example.data.model.LogLevel
import com.example.data.repository.DecodedWorkspaceBackupManager
import com.example.data.repository.OperationLogStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class RemoveFileUseCase(
    context: Context
) {
    private val backupManager = DecodedWorkspaceBackupManager(context)

    suspend operator fun invoke(
        targetRelativePath: String,
        decodedDir: File = backupManager.getDecodedDir()
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanRel = targetRelativePath.trim().trimStart('/')
            require(cleanRel.isNotEmpty()) { "Please specify a file or folder path to remove." }

            backupManager.ensureBackup(decodedDir)

            val rootCanonical = decodedDir.canonicalFile
            val targetFile = File(rootCanonical, cleanRel).canonicalFile

            require(targetFile.path.startsWith(rootCanonical.path + File.separator)) {
                "Invalid target path: must stay inside the decoded workspace."
            }
            require(targetFile.exists()) {
                "Target not found in decoded folder: $cleanRel"
            }

            val isDir = targetFile.isDirectory
            val deleted = if (isDir) targetFile.deleteRecursively() else targetFile.delete()
            check(deleted) { "Failed to delete $cleanRel" }

            val summary = "Removed ${if (isDir) "folder" else "file"}: $cleanRel"
            OperationLogStore.log(summary, LogLevel.WARN)
            summary
        }
    }
}
