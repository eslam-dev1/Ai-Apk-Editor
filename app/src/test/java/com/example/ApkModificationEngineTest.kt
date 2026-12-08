package com.example

import com.example.aiapkeditor.engine.mods.AllowBackupMod
import com.example.aiapkeditor.engine.mods.AllowCleartextTrafficMod
import com.example.aiapkeditor.engine.mods.ApkModificationRegistry
import com.example.aiapkeditor.engine.mods.ChangeAppNameMod
import com.example.aiapkeditor.engine.mods.ChangePackageNameMod
import com.example.aiapkeditor.engine.mods.ChangeVersionMod
import com.example.aiapkeditor.engine.mods.EditStringResourceMod
import com.example.aiapkeditor.engine.mods.ExtractNativeLibsMod
import com.example.aiapkeditor.engine.mods.ModificationInput
import com.example.aiapkeditor.engine.mods.RemoveDecodedFileMod
import com.example.aiapkeditor.engine.mods.StripAdTrackingPermissionsMod
import com.example.aiapkeditor.engine.mods.ToggleDebuggableMod
import com.example.aiapkeditor.engine.mods.TrustUserCertificatesMod
import com.example.data.util.XmlDomHelper
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.w3c.dom.Element
import java.io.File

class ApkModificationEngineTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createSampleDecodedWorkspace(
        includeAdPermission: Boolean = true,
        includeNativeLib: Boolean = false
    ): File {
        val root = tempFolder.newFolder("decoded_${System.nanoTime()}")
        val adPermLine = if (includeAdPermission) {
            """    <uses-permission android:name="com.google.android.gms.permission.AD_ID" />"""
        } else {
            ""
        }
        File(root, "AndroidManifest.xml").writeText(
            """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                package="com.sample.app"
                android:versionCode="1"
                android:versionName="1.0">
                <uses-permission android:name="android.permission.INTERNET" />
            $adPermLine
                <application android:label="@string/app_name">
                </application>
            </manifest>
            """.trimIndent()
        )
        val stringsFile = File(root, "res/values/strings.xml")
        stringsFile.parentFile?.mkdirs()
        stringsFile.writeText(
            """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <string name="app_name">Sample App</string>
            </resources>
            """.trimIndent()
        )
        if (includeNativeLib) {
            val soFile = File(root, "lib/arm64-v8a/libnative.so")
            soFile.parentFile?.mkdirs()
            soFile.writeText("ELF")
        }
        return root
    }

    @Test
    fun `change app name rejects string resource reference and updates plain label`() = runBlocking {
        val dir = createSampleDecodedWorkspace()
        val mod = ChangeAppNameMod()
        assertTrue(mod.isApplicable(dir))

        val resourceLabelRes = mod.apply(dir, ModificationInput(textValue = "Patched App"))
        assertTrue(resourceLabelRes.isFailure)
        assertTrue(resourceLabelRes.exceptionOrNull()!!.message!!.contains("Edit string resource"))

        val doc = com.example.aiapkeditor.engine.mods.ManifestUtils.load(dir)
        val app = com.example.aiapkeditor.engine.mods.ManifestUtils.applicationElement(doc)!!
        com.example.aiapkeditor.engine.mods.ManifestUtils.setAndroidAttr(app, "label", "Plain App")
        com.example.aiapkeditor.engine.mods.ManifestUtils.save(dir, doc)

        val plainResult = mod.apply(dir, ModificationInput(textValue = "Patched App"))
        assertTrue(plainResult.isSuccess)
        val updatedDoc = XmlDomHelper.parseXml(File(dir, "AndroidManifest.xml"))
        val appEl = updatedDoc.getElementsByTagName("application").item(0) as Element
        assertEquals("Patched App", XmlDomHelper.getAndroidAttribute(appEl, "label"))
    }

    @Test
    fun `change version and package rename return failure instead of throwing on invalid input`() = runBlocking {
        val dir = createSampleDecodedWorkspace()

        val badPkg = ChangePackageNameMod().apply(dir, ModificationInput(textValue = "invalidpkg"))
        assertTrue(badPkg.isFailure)

        val okPkg = ChangePackageNameMod().apply(dir, ModificationInput(textValue = "com.sample.cloned"))
        assertTrue(okPkg.isSuccess)
        val manifestDoc = XmlDomHelper.parseXml(File(dir, "AndroidManifest.xml"))
        assertEquals("com.sample.cloned", manifestDoc.documentElement.getAttribute("package"))

        val emptyVersionRes = ChangeVersionMod().apply(dir, ModificationInput())
        assertTrue(emptyVersionRes.isFailure)

        val badCodeRes = ChangeVersionMod().apply(dir, ModificationInput(intValue = 0))
        assertTrue(badCodeRes.isFailure)

        val versionRes = ChangeVersionMod().apply(
            dir,
            ModificationInput(textValue = "3.2.1", intValue = 32)
        )
        assertTrue(versionRes.isSuccess)
        assertEquals("Updated: versionCode=32, versionName=3.2.1", versionRes.getOrNull())
        val updatedDoc = XmlDomHelper.parseXml(File(dir, "AndroidManifest.xml"))
        assertEquals("3.2.1", XmlDomHelper.getAndroidAttribute(updatedDoc.documentElement, "versionName"))
        assertEquals("32", XmlDomHelper.getAndroidAttribute(updatedDoc.documentElement, "versionCode"))
    }

    @Test
    fun `security and debug mods mutate manifest and network security config`() = runBlocking {
        val dir = createSampleDecodedWorkspace()
        val debugMod = ToggleDebuggableMod()

        assertTrue(debugMod.apply(dir, ModificationInput()).isFailure)
        assertTrue(debugMod.apply(dir, ModificationInput(boolValue = true)).isSuccess)
        assertTrue(AllowCleartextTrafficMod().apply(dir, ModificationInput()).isSuccess)
        assertTrue(AllowBackupMod().apply(dir, ModificationInput()).isSuccess)
        assertTrue(TrustUserCertificatesMod().apply(dir, ModificationInput()).isSuccess)

        val nsc = File(dir, "res/xml/network_security_config.xml")
        assertTrue(nsc.exists())
        assertTrue(nsc.readText().contains("""<certificates src="user" />"""))

        val doc = XmlDomHelper.parseXml(File(dir, "AndroidManifest.xml"))
        val appEl = doc.getElementsByTagName("application").item(0) as Element
        assertEquals("true", XmlDomHelper.getAndroidAttribute(appEl, "debuggable"))
        assertEquals("true", XmlDomHelper.getAndroidAttribute(appEl, "usesCleartextTraffic"))
        assertEquals("true", XmlDomHelper.getAndroidAttribute(appEl, "allowBackup"))
        assertEquals(
            "@xml/network_security_config",
            XmlDomHelper.getAndroidAttribute(appEl, "networkSecurityConfig")
        )

        val disableRes = debugMod.apply(dir, ModificationInput(boolValue = false))
        assertTrue(disableRes.isSuccess)
        assertEquals("Debuggable = false.", disableRes.getOrNull())
        assertEquals(false, com.example.aiapkeditor.engine.mods.ManifestUtils.isDebuggableEnabled(dir))
    }

    @Test
    fun `applicability checks reflect native libs and ad permissions`() = runBlocking {
        val withoutExtras = createSampleDecodedWorkspace(includeAdPermission = false, includeNativeLib = false)
        assertFalse(ExtractNativeLibsMod().isApplicable(withoutExtras))
        assertFalse(StripAdTrackingPermissionsMod().isApplicable(withoutExtras))

        val withExtras = createSampleDecodedWorkspace(includeAdPermission = true, includeNativeLib = true)
        assertTrue(ExtractNativeLibsMod().isApplicable(withExtras))
        assertTrue(StripAdTrackingPermissionsMod().isApplicable(withExtras))

        val stripResult = StripAdTrackingPermissionsMod().apply(withExtras, ModificationInput())
        assertTrue(stripResult.isSuccess)
        assertFalse(StripAdTrackingPermissionsMod().isApplicable(withExtras))

        val extractResult = ExtractNativeLibsMod().apply(withExtras, ModificationInput())
        assertTrue(extractResult.isSuccess)
    }

    @Test
    fun `string resource edit and path traversal rejection work as expected`() = runBlocking {
        val dir = createSampleDecodedWorkspace()
        val strRes = EditStringResourceMod().apply(
            dir,
            ModificationInput(textValue = "api_endpoint=https://example.org")
        )
        assertTrue(strRes.isSuccess)
        assertTrue(File(dir, "res/values/strings.xml").readText().contains("api_endpoint"))

        val traversal = RemoveDecodedFileMod().apply(dir, ModificationInput(textValue = "../outside.txt"))
        assertTrue(traversal.isFailure)

        assertTrue(ApkModificationRegistry.allMods.size >= 10)
    }

    @Test
    fun `manifest utils loads, mutates attributes, removes attributes, and saves atomically`() {
        val dir = createSampleDecodedWorkspace()
        val doc = com.example.aiapkeditor.engine.mods.ManifestUtils.load(dir)
        val manifestEl = com.example.aiapkeditor.engine.mods.ManifestUtils.manifestElement(doc)
        val appEl = com.example.aiapkeditor.engine.mods.ManifestUtils.applicationElement(doc)!!

        assertEquals("1.0", com.example.aiapkeditor.engine.mods.ManifestUtils.androidAttr(manifestEl, "versionName"))
        com.example.aiapkeditor.engine.mods.ManifestUtils.setAndroidAttr(appEl, "debuggable", "true")
        com.example.aiapkeditor.engine.mods.ManifestUtils.removeAndroidAttr(appEl, "label")
        com.example.aiapkeditor.engine.mods.ManifestUtils.save(dir, doc)

        assertFalse(File(dir, "AndroidManifest.xml.tmp").exists())
        val reloaded = com.example.aiapkeditor.engine.mods.ManifestUtils.load(dir)
        val reloadedApp = com.example.aiapkeditor.engine.mods.ManifestUtils.applicationElement(reloaded)!!
        assertEquals("true", com.example.aiapkeditor.engine.mods.ManifestUtils.androidAttr(reloadedApp, "debuggable"))
        assertEquals(null, com.example.aiapkeditor.engine.mods.ManifestUtils.androidAttr(reloadedApp, "label"))
    }

    @Test
    fun `change sdk mod updates uses-sdk and rejects min greater than target`() = runBlocking {
        val dir = createSampleDecodedWorkspace()
        val mod = com.example.aiapkeditor.engine.mods.ChangeSdkMod()
        assertTrue(mod.isApplicable(dir))

        val invalidEmpty = mod.apply(dir, ModificationInput())
        assertTrue(invalidEmpty.isFailure)

        val invalidRange = mod.apply(dir, ModificationInput(intValue = 35, textValue = "28"))
        assertTrue(invalidRange.isFailure)

        val ok = mod.apply(dir, ModificationInput(intValue = 26, textValue = "35"))
        assertTrue(ok.isSuccess)
        assertEquals("SDK updated: min=26, target=35.", ok.getOrNull())

        val doc = com.example.aiapkeditor.engine.mods.ManifestUtils.load(dir)
        val usesSdk = doc.getElementsByTagName("uses-sdk").item(0) as Element
        assertEquals("26", com.example.aiapkeditor.engine.mods.ManifestUtils.androidAttr(usesSdk, "minSdkVersion"))
        assertEquals("35", com.example.aiapkeditor.engine.mods.ManifestUtils.androidAttr(usesSdk, "targetSdkVersion"))
    }

    @Test
    fun `remove permission mod removes matching uses-permission and fails when missing`() = runBlocking {
        val dir = createSampleDecodedWorkspace(includeAdPermission = true)
        val mod = com.example.aiapkeditor.engine.mods.RemovePermissionMod()
        assertTrue(mod.isApplicable(dir))

        assertTrue(mod.apply(dir, ModificationInput(textValue = "")).isFailure)
        assertTrue(mod.apply(dir, ModificationInput(textValue = "android.permission.CAMERA")).isFailure)

        val ok = mod.apply(dir, ModificationInput(textValue = "com.google.android.gms.permission.AD_ID"))
        assertTrue(ok.isSuccess)
        assertEquals("Removed 'com.google.android.gms.permission.AD_ID' (1 entry/entries).", ok.getOrNull())

        val remaining = com.example.aiapkeditor.engine.mods.ManifestUtils.listPermissions(dir)
        assertEquals(listOf("android.permission.INTERNET"), remaining)
    }

    @Test
    fun `modification registry exposes manifest mods and resolves by id`() {
        assertEquals(5, com.example.aiapkeditor.engine.mods.ModificationRegistry.manifestMods.size)
        assertEquals(
            com.example.aiapkeditor.engine.mods.ModificationRegistry.manifestMods,
            com.example.aiapkeditor.engine.mods.ModificationRegistry.all
        )
        assertEquals(
            "change_version",
            com.example.aiapkeditor.engine.mods.ModificationRegistry.byId("change_version")?.id
        )
        assertEquals(
            "toggle_debuggable",
            com.example.aiapkeditor.engine.mods.ModificationRegistry.byId("toggle_debuggable")?.id
        )
        assertEquals(null, com.example.aiapkeditor.engine.mods.ModificationRegistry.byId("missing_mod"))
    }
}
