package com.example

import com.example.data.util.XmlDomHelper
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class XmlDomHelperTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `setAndroidAttribute updates android namespace attribute safely`() {
        val manifestFile = tempFolder.newFile("AndroidManifest.xml")
        manifestFile.writeText(
            """
            <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                package="com.example.demo"
                android:versionCode="1"
                android:versionName="1.0">
                <application android:label="Demo" />
            </manifest>
            """.trimIndent()
        )

        val doc = XmlDomHelper.parseXml(manifestFile)
        val root = doc.documentElement
        XmlDomHelper.setAndroidAttribute(root, "versionCode", "42")
        XmlDomHelper.setAndroidAttribute(root, "versionName", "2.4.0")
        XmlDomHelper.writeXml(doc, manifestFile)

        val reparsed = XmlDomHelper.parseXml(manifestFile)
        assertEquals("42", XmlDomHelper.getAndroidAttribute(reparsed.documentElement, "versionCode"))
        assertEquals("2.4.0", XmlDomHelper.getAndroidAttribute(reparsed.documentElement, "versionName"))
    }
}
