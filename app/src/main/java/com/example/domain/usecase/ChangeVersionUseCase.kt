package com.example.domain.usecase

import android.content.Context
import com.example.data.model.LogLevel
import com.example.data.repository.DecodedWorkspaceBackupManager
import com.example.data.repository.OperationLogStore
import com.example.data.util.XmlDomHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class ChangeVersionUseCase(
    context: Context
) {
    private val backupManager = DecodedWorkspaceBackupManager(context)

    suspend operator fun invoke(
        newVersionName: String,
        newVersionCode: Long,
        decodedDir: File = backupManager.getDecodedDir()
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmedName = newVersionName.trim()
            require(trimmedName.isNotEmpty()) { "Version name cannot be blank." }
            require(newVersionCode > 0L) { "Version code must be a positive integer." }

            backupManager.ensureBackup(decodedDir)

            val manifestFiles = backupManager.findManifestFiles(decodedDir)
            require(manifestFiles.isNotEmpty()) {
                "AndroidManifest.xml not found in decoded directory."
            }

            var updatedCount = 0
            for (manifestFile in manifestFiles) {
                val doc = XmlDomHelper.parseXml(manifestFile)
                val manifestElement = doc.documentElement
                XmlDomHelper.setAndroidAttribute(manifestElement, "versionName", trimmedName)
                XmlDomHelper.setAndroidAttribute(
                    manifestElement,
                    "versionCode",
                    newVersionCode.toString()
                )
                XmlDomHelper.writeXml(doc, manifestFile)
                updatedCount++
            }

            val summary = "Updated version to $trimmedName ($newVersionCode) in $updatedCount manifest(s)"
            OperationLogStore.log(summary, LogLevel.SUCCESS)
            summary
        }
    }
}
