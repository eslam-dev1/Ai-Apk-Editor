package com.example.aiapkeditor.mods

import com.example.aiapkeditor.engine.mods.ChangeAppNameMod
import com.example.aiapkeditor.engine.mods.ModificationInput
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ChangeAppNameModTest {

    @get:Rule val tmp = TemporaryFolder()

    private fun writeManifest(dir: File, label: String? = "OldName") {
        val labelAttr = if (label != null) """android:label="$label"""" else ""
        File(dir, "AndroidManifest.xml").writeText(
            """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                package="com.test.app">
                <application $labelAttr />
            </manifest>
            """.trimIndent()
        )
    }

    @Test
    fun `changes plain label`() = runBlocking {
        val dir = tmp.newFolder()
        writeManifest(dir, "OldName")

        val result = ChangeAppNameMod().apply(
            dir,
            ModificationInput(textValue = "NewName")
        )

        assertTrue(result.isSuccess)
        val out = File(dir, "AndroidManifest.xml").readText()
        assertTrue(out.contains("android:label=\"NewName\""))
    }

    @Test
    fun `fails on string resource label`() = runBlocking {
        val dir = tmp.newFolder()
        writeManifest(dir, "@string/app_name")

        val result = ChangeAppNameMod().apply(
            dir,
            ModificationInput(textValue = "NewName")
        )

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()!!.message!!.contains("Edit string resource"))
    }

    @Test
    fun `fails on empty input`() = runBlocking {
        val dir = tmp.newFolder()
        writeManifest(dir)
        val result = ChangeAppNameMod().apply(dir, ModificationInput(textValue = "  "))
        assertTrue(result.isFailure)
    }
}
