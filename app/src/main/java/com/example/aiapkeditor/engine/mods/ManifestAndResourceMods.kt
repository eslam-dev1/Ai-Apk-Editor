package com.example.aiapkeditor.engine.mods

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import com.example.data.util.XmlDomHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.w3c.dom.Element
import java.io.File
import java.io.FileOutputStream

class ChangePackageNameMod : ApkModification {
    override val id: String = "change_package_name"
    override val title: String = "Rename Package ID"
    override val description: String =
        "Updates the manifest package attribute so the APK can be installed alongside the original."
    override val requiresUserInput: Boolean = true

    private val packageRegex = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+$")

    override suspend fun isApplicable(decodedDir: File): Boolean = withContext(Dispatchers.IO) {
        DecodedApkLocator.isDecodedWorkspace(decodedDir)
    }

    override suspend fun apply(
        decodedDir: File,
        input: ModificationInput
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val newPackage = input.textValue?.trim().orEmpty()
            require(packageRegex.matches(newPackage)) {
                "Invalid package name \"$newPackage\". Use reverse-domain format like com.example.clone."
            }

            val manifests = DecodedApkLocator.findManifestFiles(decodedDir)
            require(manifests.isNotEmpty()) { "AndroidManifest.xml not found in decoded directory." }

            var updated = 0
            for (manifest in manifests) {
                val doc = ManifestUtils.loadFile(manifest)
                ManifestUtils.manifestElement(doc).setAttribute("package", newPackage)
                ManifestUtils.saveFile(manifest, doc)
                updated++
            }
            Result.success("Renamed manifest package to \"$newPackage\" ($updated manifest(s))")
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}

class EditStringResourceMod : ApkModification {
    override val id: String = "edit_string_resource"
    override val title: String = "Edit or Add String Resource"
    override val description: String =
        "Upserts a <string> entry in res/values/strings.xml using key=value input."
    override val requiresUserInput: Boolean = true

    override suspend fun isApplicable(decodedDir: File): Boolean = withContext(Dispatchers.IO) {
        DecodedApkLocator.isDecodedWorkspace(decodedDir) &&
            DecodedApkLocator.findResDirectories(decodedDir).isNotEmpty()
    }

    override suspend fun apply(
        decodedDir: File,
        input: ModificationInput
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val raw = input.textValue.orEmpty()
            val eqIndex = raw.indexOf('=')
            require(eqIndex > 0) { "Provide string edit in key=value format." }
            val key = raw.substring(0, eqIndex).trim()
            val value = raw.substring(eqIndex + 1)
            require(key.isNotEmpty()) { "String resource key cannot be blank." }

            val stringsFiles = DecodedApkLocator.findStringsFiles(decodedDir).toMutableList()
            if (stringsFiles.isEmpty()) {
                val firstRes = DecodedApkLocator.findResDirectories(decodedDir).firstOrNull()
                    ?: throw IllegalStateException("No res/ directory found in decoded APK.")
                val created = File(firstRes, "values/strings.xml").apply {
                    parentFile?.mkdirs()
                    writeText("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>\n</resources>\n")
                }
                stringsFiles.add(created)
            }

            var updated = 0
            for (stringsFile in stringsFiles) {
                val doc = XmlDomHelper.parseXml(stringsFile)
                DecodedApkLocator.upsertStringElement(doc, doc.documentElement, key, value)
                XmlDomHelper.writeXml(doc, stringsFile)
                updated++
            }
            Result.success("Updated string \"$key\" = \"$value\" in $updated strings.xml file(s)")
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}

class RemoveDecodedFileMod : ApkModification {
    override val id: String = "remove_decoded_file"
    override val title: String = "Remove File or Folder"
    override val description: String =
        "Deletes a file or directory inside decodedDir safely."
    override val requiresUserInput: Boolean = true

    override suspend fun isApplicable(decodedDir: File): Boolean = withContext(Dispatchers.IO) {
        decodedDir.exists() && decodedDir.isDirectory
    }

    override suspend fun apply(
        decodedDir: File,
        input: ModificationInput
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val cleanRel = input.textValue?.trim()?.trimStart('/').orEmpty()
            require(cleanRel.isNotEmpty()) { "Please specify a relative path to remove." }

            val rootCanonical = decodedDir.canonicalFile
            val targetFile = File(rootCanonical, cleanRel).canonicalFile
            require(targetFile.path.startsWith(rootCanonical.path + File.separator)) {
                "Invalid target path: must stay inside the decoded workspace."
            }
            require(targetFile.exists()) { "Target not found in decoded folder: $cleanRel" }

            val isDir = targetFile.isDirectory
            val deleted = if (isDir) targetFile.deleteRecursively() else targetFile.delete()
            check(deleted) { "Failed to delete $cleanRel" }

            Result.success("Removed ${if (isDir) "folder" else "file"}: $cleanRel")
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}

class ReplaceLauncherIconMod : ApkModification {
    override val id: String = "replace_launcher_icon"
    override val title: String = "Replace Launcher Icon"
    override val description: String =
        "Replaces mipmap-*/ic_launcher icons and adaptive XML foreground from an image file."
    override val requiresUserInput: Boolean = true

    private val densitySizes = mapOf(
        "mdpi" to 48,
        "hdpi" to 72,
        "xhdpi" to 96,
        "xxhdpi" to 144,
        "xxxhdpi" to 192
    )

    override suspend fun isApplicable(decodedDir: File): Boolean = withContext(Dispatchers.IO) {
        DecodedApkLocator.isDecodedWorkspace(decodedDir) &&
            DecodedApkLocator.findResDirectories(decodedDir).isNotEmpty()
    }

    override suspend fun apply(
        decodedDir: File,
        input: ModificationInput
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val imageFile = input.fileValue
                ?: throw IllegalArgumentException("Please select an image file for the launcher icon.")
            require(imageFile.exists() && imageFile.isFile) {
                "Icon image file does not exist: ${imageFile.absolutePath}"
            }

            val resDirs = DecodedApkLocator.findResDirectories(decodedDir)
            require(resDirs.isNotEmpty()) { "No res/ directory found in decoded APK." }

            val sourceBitmap = decodeSampledBitmap(imageFile, maxDim = 512)
                ?: throw IllegalArgumentException("Unable to decode image file: ${imageFile.name}")

            try {
                var replacedCount = 0
                var updatedAdaptiveCount = 0

                for (resDir in resDirs) {
                    val mipmapDirs = resDir.listFiles()
                        ?.filter { it.isDirectory && it.name.startsWith("mipmap-") }
                        ?: emptyList()

                    var foundRasterInRes = false
                    for (dir in mipmapDirs) {
                        val size = resolveDensitySize(dir.name)
                        val launcherTargets = dir.listFiles()?.filter { file ->
                            file.isFile && (
                                file.name.equals("ic_launcher.png", ignoreCase = true) ||
                                    file.name.equals("ic_launcher.webp", ignoreCase = true) ||
                                    file.name.equals("ic_launcher_round.png", ignoreCase = true) ||
                                    file.name.equals("ic_launcher_round.webp", ignoreCase = true)
                                )
                        } ?: emptyList()

                        for (target in launcherTargets) {
                            foundRasterInRes = true
                            val isRound = target.name.contains("round", ignoreCase = true)
                            val scaled = scaleSquareBitmap(sourceBitmap, size, roundCrop = isRound)
                            try {
                                val pngTarget = if (target.extension.equals("webp", ignoreCase = true)) {
                                    target.delete()
                                    File(dir, target.nameWithoutExtension + ".png")
                                } else {
                                    target
                                }
                                FileOutputStream(pngTarget).use { out ->
                                    scaled.compress(Bitmap.CompressFormat.PNG, 100, out)
                                }
                                replacedCount++
                            } finally {
                                scaled.recycle()
                            }
                        }

                        val xmlTargets = dir.listFiles()?.filter { file ->
                            file.isFile &&
                                file.extension.equals("xml", ignoreCase = true) &&
                                file.name.contains("ic_launcher", ignoreCase = true)
                        } ?: emptyList()

                        for (xmlFile in xmlTargets) {
                            if (updateAdaptiveIconXml(xmlFile, resDir, sourceBitmap)) {
                                updatedAdaptiveCount++
                            }
                        }
                    }

                    if (!foundRasterInRes) {
                        for ((qualifier, size) in densitySizes) {
                            val mipmapDir = File(resDir, "mipmap-$qualifier").apply { mkdirs() }
                            val squareBmp = scaleSquareBitmap(sourceBitmap, size, roundCrop = false)
                            val roundBmp = scaleSquareBitmap(sourceBitmap, size, roundCrop = true)
                            try {
                                FileOutputStream(File(mipmapDir, "ic_launcher.png")).use { out ->
                                    squareBmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                                }
                                FileOutputStream(File(mipmapDir, "ic_launcher_round.png")).use { out ->
                                    roundBmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                                }
                                replacedCount += 2
                            } finally {
                                squareBmp.recycle()
                                roundBmp.recycle()
                            }
                        }
                    }
                }

                Result.success(
                    "Replaced $replacedCount launcher icon bitmap(s) and updated $updatedAdaptiveCount adaptive XML(s)"
                )
            } finally {
                sourceBitmap.recycle()
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private fun updateAdaptiveIconXml(
        xmlFile: File,
        resDir: File,
        sourceBitmap: Bitmap
    ): Boolean {
        return try {
            val doc = XmlDomHelper.parseXml(xmlFile)
            if (doc.documentElement.tagName != "adaptive-icon") return false

            val fgDir = File(resDir, "drawable-xxxhdpi").apply { mkdirs() }
            val fgFile = File(fgDir, "ic_launcher_foreground_custom.png")
            val fgBitmap = createAdaptiveForegroundBitmap(sourceBitmap, canvasSize = 432)
            try {
                FileOutputStream(fgFile).use { out ->
                    fgBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
            } finally {
                fgBitmap.recycle()
            }

            val fgNodes = doc.getElementsByTagName("foreground")
            if (fgNodes.length > 0) {
                val fgEl = fgNodes.item(0) as Element
                XmlDomHelper.setAndroidAttribute(fgEl, "drawable", "@drawable/ic_launcher_foreground_custom")
            } else {
                val fgEl = doc.createElement("foreground")
                XmlDomHelper.setAndroidAttribute(fgEl, "drawable", "@drawable/ic_launcher_foreground_custom")
                doc.documentElement.appendChild(fgEl)
            }

            XmlDomHelper.writeXml(doc, xmlFile)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun decodeSampledBitmap(file: File, maxDim: Int): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null
        var sampleSize = 1
        while (boundsOpts.outWidth / sampleSize > maxDim * 2 ||
            boundsOpts.outHeight / sampleSize > maxDim * 2
        ) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
    }

    private fun resolveDensitySize(folderName: String): Int {
        for ((key, size) in densitySizes) {
            if (folderName.contains(key, ignoreCase = true)) return size
        }
        return 192
    }

    private fun scaleSquareBitmap(source: Bitmap, size: Int, roundCrop: Boolean): Bitmap {
        val scaled = Bitmap.createScaledBitmap(source, size, size, true)
        if (!roundCrop) return scaled

        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rect = Rect(0, 0, size, size)
        canvas.drawARGB(0, 0, 0, 0)
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(scaled, rect, rect, paint)
        if (scaled !== source) scaled.recycle()
        return output
    }

    private fun createAdaptiveForegroundBitmap(source: Bitmap, canvasSize: Int): Bitmap {
        val output = Bitmap.createBitmap(canvasSize, canvasSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val safeZoneSize = (canvasSize * 66f / 108f).toInt()
        val offset = (canvasSize - safeZoneSize) / 2
        val scaled = Bitmap.createScaledBitmap(source, safeZoneSize, safeZoneSize, true)
        canvas.drawBitmap(scaled, offset.toFloat(), offset.toFloat(), Paint(Paint.ANTI_ALIAS_FLAG))
        if (scaled !== source) scaled.recycle()
        return output
    }
}
