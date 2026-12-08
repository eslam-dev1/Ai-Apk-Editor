package com.example.aiapkeditor.engine.mods

import org.w3c.dom.Document
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.transform.OutputKeys
import javax.xml.transform.TransformerFactory
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.stream.StreamResult

object ManifestUtils {

    private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"

    fun manifestFile(decodedDir: File): File {
        val rootManifest = File(decodedDir, "AndroidManifest.xml")
        if (rootManifest.exists() && rootManifest.isFile) {
            return rootManifest
        }
        val nestedManifest = File(decodedDir, "resources")
            .takeIf { it.exists() && it.isDirectory }
            ?.listFiles()
            ?.firstOrNull { it.isDirectory && File(it, "AndroidManifest.xml").isFile }
            ?.let { File(it, "AndroidManifest.xml") }
        return nestedManifest ?: rootManifest
    }

    fun load(decodedDir: File): Document {
        return loadFile(manifestFile(decodedDir))
    }

    fun loadFile(manifestFile: File): Document {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
        }
        return factory.newDocumentBuilder().parse(manifestFile).apply {
            documentElement.normalize()
        }
    }

    /** Atomic write: write to .tmp then rename, so a crash can't corrupt the manifest. */
    fun save(decodedDir: File, doc: Document) {
        saveFile(manifestFile(decodedDir), doc)
    }

    fun saveFile(target: File, doc: Document) {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, "${target.name}.tmp")
        try {
            val transformer = TransformerFactory.newInstance().newTransformer().apply {
                setOutputProperty(OutputKeys.INDENT, "yes")
                setOutputProperty(OutputKeys.ENCODING, "utf-8")
                setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "4")
            }
            transformer.transform(DOMSource(doc), StreamResult(tmp))
            if (target.exists() && !target.delete()) {
                throw IllegalStateException("Failed to remove existing ${target.name} before atomic replace")
            }
            if (!tmp.renameTo(target)) {
                throw IllegalStateException("Failed to atomically replace AndroidManifest.xml")
            }
        } catch (t: Throwable) {
            if (tmp.exists()) {
                tmp.delete()
            }
            throw t
        }
    }

    fun androidAttr(element: Element, name: String): String? =
        element.getAttributeNS(ANDROID_NS, name)
            .ifEmpty { element.getAttribute("android:$name") }
            .takeIf { it.isNotEmpty() }

    fun setAndroidAttr(element: Element, name: String, value: String) {
        val root = element.ownerDocument.documentElement
        if (root != null && !root.hasAttribute("xmlns:android")) {
            root.setAttribute("xmlns:android", ANDROID_NS)
        }
        element.setAttributeNS(ANDROID_NS, "android:$name", value)
    }

    fun removeAndroidAttr(element: Element, name: String) {
        element.removeAttributeNS(ANDROID_NS, name)
        if (element.hasAttribute("android:$name")) {
            element.removeAttribute("android:$name")
        }
    }

    fun applicationElement(doc: Document): Element? =
        doc.getElementsByTagName("application").item(0) as? Element

    fun manifestElement(doc: Document): Element = doc.documentElement

    fun listPermissions(decodedDir: File): List<String> {
        val manifest = manifestFile(decodedDir)
        if (!manifest.exists() || !manifest.isFile) return emptyList()
        return runCatching {
            val doc = loadFile(manifest)
            val nodes = doc.getElementsByTagName("uses-permission")
            (0 until nodes.length)
                .mapNotNull { idx ->
                    val el = nodes.item(idx) as? Element ?: return@mapNotNull null
                    androidAttr(el, "name")
                }
                .distinct()
        }.getOrDefault(emptyList())
    }

    fun isDebuggableEnabled(decodedDir: File): Boolean {
        val manifest = manifestFile(decodedDir)
        if (!manifest.exists() || !manifest.isFile) return false
        return runCatching {
            val doc = loadFile(manifest)
            val app = applicationElement(doc) ?: return@runCatching false
            androidAttr(app, "debuggable").equals("true", ignoreCase = true)
        }.getOrDefault(false)
    }
}
