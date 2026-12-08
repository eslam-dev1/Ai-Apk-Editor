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

class EditStringUseCase(
    context: Context
) {
    private val backupManager = DecodedWorkspaceBackupManager(context)

    suspend fun readStrings(
        decodedDir: File = backupManager.getDecodedDir()
    ): List<Pair<String, String>> = withContext(Dispatchers.IO) {
        val results = linkedMapOf<String, String>()
        for (stringsFile in backupManager.findStringsFiles(decodedDir)) {
            runCatching {
                val doc = XmlDomHelper.parseXml(stringsFile)
                val nodes = doc.getElementsByTagName("string")
                for (i in 0 until nodes.length) {
                    val el = nodes.item(i) as? Element ?: continue
                    val key = el.getAttribute("name")
                    if (key.isNotBlank() && !results.containsKey(key)) {
                        results[key] = el.textContent ?: ""
                    }
                }
            }
        }
        results.entries.map { it.key to it.value }
    }

    suspend operator fun invoke(
        key: String,
        newValue: String,
        decodedDir: File = backupManager.getDecodedDir()
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = key.trim()
            require(cleanKey.isNotEmpty()) { "String key cannot be blank." }

            backupManager.ensureBackup(decodedDir)

            val stringsFiles = backupManager.findStringsFiles(decodedDir).toMutableList()
            if (stringsFiles.isEmpty()) {
                val firstRes = backupManager.findResDirectories(decodedDir).firstOrNull()
                    ?: throw IllegalStateException("No res/values/strings.xml found in decoded APK.")
                val created = File(firstRes, "values/strings.xml").apply {
                    parentFile?.mkdirs()
                    writeText("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>\n</resources>\n")
                }
                stringsFiles.add(created)
            }

            var updated = 0
            for (stringsFile in stringsFiles) {
                val doc = XmlDomHelper.parseXml(stringsFile)
                val nodes = doc.getElementsByTagName("string")
                var found = false
                for (i in 0 until nodes.length) {
                    val el = nodes.item(i) as? Element ?: continue
                    if (el.getAttribute("name") == cleanKey) {
                        el.textContent = newValue
                        found = true
                        break
                    }
                }
                if (!found) {
                    val newEl = doc.createElement("string").apply {
                        setAttribute("name", cleanKey)
                        textContent = newValue
                    }
                    doc.documentElement.appendChild(newEl)
                }
                XmlDomHelper.writeXml(doc, stringsFile)
                updated++
            }

            val summary = "Updated string \"$cleanKey\" = \"$newValue\" in $updated strings.xml file(s)"
            OperationLogStore.log(summary, LogLevel.SUCCESS)
            summary
        }
    }
}
