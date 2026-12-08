package com.example.data.repository

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class DecodedWorkspaceBackupManager(
    private val context: Context
) {
    companion object {
        private const val WORK_DIR_NAME = "apk_work"
        private const val DECODED_DIR_NAME = "decoded"
        private const val BACKUP_DIR_NAME = "decoded_backup"
    }

    fun getDecodedDir(): File = File(File(context.filesDir, WORK_DIR_NAME), DECODED_DIR_NAME)

    fun getBackupDir(): File = File(File(context.filesDir, WORK_DIR_NAME), BACKUP_DIR_NAME)

    fun hasBackup(): Boolean {
        val backup = getBackupDir()
        return backup.exists() && backup.isDirectory && (backup.listFiles()?.isNotEmpty() == true)
    }

    suspend fun ensureBackup(decodedDir: File = getDecodedDir()) = withContext(Dispatchers.IO) {
        require(decodedDir.exists() && decodedDir.isDirectory) {
            "Decoded folder does not exist. Please decompile the APK first."
        }
        val backupDir = getBackupDir()
        if (!hasBackup()) {
            if (backupDir.exists()) {
                backupDir.deleteRecursively()
            }
            decodedDir.copyRecursively(backupDir, overwrite = true)
        }
    }

    suspend fun restoreBackup(decodedDir: File = getDecodedDir()): Boolean = withContext(Dispatchers.IO) {
        val backupDir = getBackupDir()
        if (!hasBackup()) return@withContext false

        if (decodedDir.exists()) {
            decodedDir.deleteRecursively()
        }
        val copied = backupDir.copyRecursively(decodedDir, overwrite = true)
        if (copied) {
            backupDir.deleteRecursively()
        }
        copied
    }

    suspend fun clearBackup() = withContext(Dispatchers.IO) {
        val backupDir = getBackupDir()
        if (backupDir.exists()) {
            backupDir.deleteRecursively()
        }
    }

    fun findManifestFiles(decodedDir: File): List<File> {
        val manifests = mutableListOf<File>()
        val rootManifest = File(decodedDir, "AndroidManifest.xml")
        if (rootManifest.exists() && rootManifest.isFile) {
            manifests.add(rootManifest)
        }
        val resourcesDir = File(decodedDir, "resources")
        if (resourcesDir.exists() && resourcesDir.isDirectory) {
            resourcesDir.listFiles()?.filter { it.isDirectory }?.forEach { pkgDir ->
                val pkgManifest = File(pkgDir, "AndroidManifest.xml")
                if (pkgManifest.exists() && pkgManifest.isFile) {
                    manifests.add(pkgManifest)
                }
            }
        }
        return manifests
    }

    fun findResDirectories(decodedDir: File): List<File> {
        val resDirs = mutableListOf<File>()
        val rootRes = File(decodedDir, "res")
        if (rootRes.exists() && rootRes.isDirectory) {
            resDirs.add(rootRes)
        }
        val resourcesDir = File(decodedDir, "resources")
        if (resourcesDir.exists() && resourcesDir.isDirectory) {
            resourcesDir.listFiles()?.filter { it.isDirectory }?.forEach { pkgDir ->
                val pkgRes = File(pkgDir, "res")
                if (pkgRes.exists() && pkgRes.isDirectory) {
                    resDirs.add(pkgRes)
                }
            }
        }
        return resDirs
    }

    fun findStringsFiles(decodedDir: File): List<File> {
        return findResDirectories(decodedDir)
            .map { File(it, "values/strings.xml") }
            .filter { it.exists() && it.isFile }
    }
}
