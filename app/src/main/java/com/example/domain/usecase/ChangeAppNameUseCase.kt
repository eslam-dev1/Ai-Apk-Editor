package com.example.domain.usecase

import android.content.Context
import com.example.data.model.LogLevel
import com.example.data.repository.DecodedWorkspaceBackupManager
import com.example.data.repository.OperationLogStore
import com.example.data.util.XmlDomHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.w3c.dom.Element
import java.io.File

class ChangeAppNameUseCase(
    context: Context
) {
    private val backupManager = DecodedWorkspaceBackupManager(context)

    suspend operator fun invoke(
        newAppName: String,
        decodedDir: File = backupManager.getDecodedDir()
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = newAppName.trim()
            require(trimmed.isNotEmpty()) { "App name cannot be blank." }

            backupManager.ensureBackup(decodedDir)

            val manifestFiles = backupManager.findManifestFiles(decodedDir)
            require(manifestFiles.isNotEmpty()) {
                "AndroidManifest.xml not found in decoded directory."
            }

            var referencedStringKey: String? = null
            var updatedManifests = 0

            for (manifestFile in manifestFiles) {
                val doc = XmlDomHelper.parseXml(manifestFile)
                val appNodes = doc.getElementsByTagName("application")
                if (appNodes.length > 0) {
                    val appElement = appNodes.item(0) as Element
                    val currentLabel = XmlDomHelper.getAndroidAttribute(appElement, "label")
                    if (currentLabel.startsWith("@string/")) {
                        referencedStringKey = currentLabel.removePrefix("@string/")
                    }
                    XmlDomHelper.setAndroidAttribute(appElement, "label", trimmed)
                    XmlDomHelper.writeXml(doc, manifestFile)
                    updatedManifests++
                }
            }

            val stringsFiles = backupManager.findStringsFiles(decodedDir).toMutableList()
            if (stringsFiles.isEmpty()) {
                val firstRes = backupManager.findResDirectories(decodedDir).firstOrNull()
                if (firstRes != null) {
                    val created = File(firstRes, "values/strings.xml").apply {
                        parentFile?.mkdirs()
                        writeText("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>\n</resources>\n")
                    }
                    stringsFiles.add(created)
                }
            }

            var updatedStrings = 0
            for (stringsFile in stringsFiles) {
                val doc = XmlDomHelper.parseXml(stringsFile)
                val resources = doc.documentElement
                val keysToUpdate = linkedSetOf("app_name")
                referencedStringKey?.takeIf { it.isNotBlank() }?.let { keysToUpdate.add(it) }

                for (key in keysToUpdate) {
                    upsertStringElement(doc, resources, key, trimmed)
                }
                XmlDomHelper.writeXml(doc, stringsFile)
                updatedStrings++
            }

            val summary = "Updated app name to \"$trimmed\" ($updatedManifests manifest, $updatedStrings strings.xml)"
            OperationLogStore.log(summary, LogLevel.SUCCESS)
            summary
        }
    }

    private fun upsertStringElement(
        doc: org.w3c.dom.Document,
        resources: Element,
        key: String,
        value: String
    ) {
        val stringNodes = doc.getElementsByTagName("string")
        for (i in 0 until stringNodes.length) {
            val node = stringNodes.item(i) as? Element ?: continue
            if (node.getAttribute("name") == key) {
                node.textContent = value
                return
            }
        }
        val newNode = doc.createElement("string").apply {
            setAttribute("name", key)
            textContent = value
        }
        resources.appendChild(newNode)
    }
}
