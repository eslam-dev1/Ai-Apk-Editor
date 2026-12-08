package com.example.data.util

import org.w3c.dom.Document
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.transform.OutputKeys
import javax.xml.transform.TransformerFactory
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.stream.StreamResult

object XmlDomHelper {
    const val ANDROID_NS = "http://schemas.android.com/apk/res/android"

    fun parseXml(file: File): Document {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
        }
        return factory.newDocumentBuilder().parse(file).apply {
            documentElement.normalize()
        }
    }

    fun writeXml(document: Document, outputFile: File) {
        val transformer = TransformerFactory.newInstance().newTransformer().apply {
            setOutputProperty(OutputKeys.INDENT, "yes")
            setOutputProperty(OutputKeys.ENCODING, "UTF-8")
            setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "4")
        }
        outputFile.parentFile?.mkdirs()
        transformer.transform(DOMSource(document), StreamResult(outputFile))
    }

    fun setAndroidAttribute(element: Element, localName: String, value: String) {
        val root = element.ownerDocument.documentElement
        if (!root.hasAttribute("xmlns:android")) {
            root.setAttribute("xmlns:android", ANDROID_NS)
        }
        if (element.hasAttributeNS(ANDROID_NS, localName)) {
            element.setAttributeNS(ANDROID_NS, "android:$localName", value)
        } else {
            element.setAttribute("android:$localName", value)
        }
    }

    fun getAndroidAttribute(element: Element, localName: String): String {
        val nsVal = element.getAttributeNS(ANDROID_NS, localName)
        return if (nsVal.isNotEmpty()) nsVal else element.getAttribute("android:$localName")
    }
}
