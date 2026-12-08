package com.example.aiapkeditor.engine.mods

import com.example.data.util.XmlDomHelper
import org.w3c.dom.Document
import org.w3c.dom.Element
import java.io.File

/**
 * Stateless helper utilities to locate manifest, resource, and library directories
 * inside an APKEditor-ng or Apktool decoded workspace.
 */
internal object DecodedApkLocator {

    fun isDecodedWorkspace(decodedDir: File): Boolean {
        return decodedDir.exists() &&
            decodedDir.isDirectory &&
            findManifestFiles(decodedDir).isNotEmpty()
    }

    fun findManifestFiles(decodedDir: File): List<File> {
        if (!decodedDir.exists() || !decodedDir.isDirectory) return emptyList()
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
        if (!decodedDir.exists() || !decodedDir.isDirectory) return emptyList()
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

    fun hasNativeLibraries(decodedDir: File): Boolean {
        if (!decodedDir.exists() || !decodedDir.isDirectory) return false
        val rootLib = File(decodedDir, "lib")
        val rootRootLib = File(decodedDir, "root/lib")
        return hasSoFiles(rootLib) || hasSoFiles(rootRootLib)
    }

    private fun hasSoFiles(dir: File): Boolean {
        if (!dir.exists() || !dir.isDirectory) return false
        return dir.walkTopDown().any { it.isFile && it.extension.equals("so", ignoreCase = true) }
    }

    fun upsertStringElement(
        doc: Document,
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

    fun setBooleanAppAttribute(
        decodedDir: File,
        attributeLocalName: String,
        enabled: Boolean
    ): Int {
        val manifests = findManifestFiles(decodedDir)
        require(manifests.isNotEmpty()) {
            "AndroidManifest.xml not found in decoded directory."
        }
        var updatedCount = 0
        for (manifest in manifests) {
            val doc = ManifestUtils.loadFile(manifest)
            val appEl = ManifestUtils.applicationElement(doc)
                ?: throw IllegalStateException("<application> tag not found in ${manifest.name}.")
            ManifestUtils.setAndroidAttr(appEl, attributeLocalName, enabled.toString())
            ManifestUtils.saveFile(manifest, doc)
            updatedCount++
        }
        return updatedCount
    }
}
