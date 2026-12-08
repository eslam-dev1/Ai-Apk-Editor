package com.example.domain.usecase

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.net.Uri
import com.example.data.model.LogLevel
import com.example.data.repository.DecodedWorkspaceBackupManager
import com.example.data.repository.OperationLogStore
import com.example.data.util.XmlDomHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.w3c.dom.Element
import java.io.File
import java.io.FileOutputStream

class ReplaceIconUseCase(
    private val context: Context
) {
    private val backupManager = DecodedWorkspaceBackupManager(context)

    private val densitySizes = mapOf(
        "mdpi" to 48,
        "hdpi" to 72,
        "xhdpi" to 96,
        "xxhdpi" to 144,
        "xxxhdpi" to 192
    )

    suspend operator fun invoke(
        imageUri: Uri,
        decodedDir: File = backupManager.getDecodedDir()
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val sourceBitmap = decodeSampledBitmap(imageUri, maxDim = 512)
                ?: throw IllegalArgumentException("Unable to decode the selected image.")

            try {
                backupManager.ensureBackup(decodedDir)

                val resDirs = backupManager.findResDirectories(decodedDir)
                require(resDirs.isNotEmpty()) {
                    "No res/ directory found in decoded APK."
                }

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

                        // Handle adaptive icon XML files in mipmap-anydpi-v26 or similar
                        val xmlTargets = dir.listFiles()?.filter { file ->
                            file.isFile && file.extension.equals("xml", ignoreCase = true) &&
                                (file.name.contains("ic_launcher", ignoreCase = true))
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

                val summary =
                    "Replaced $replacedCount launcher icon bitmap(s) and updated $updatedAdaptiveCount adaptive XML(s)"
                OperationLogStore.log(summary, LogLevel.SUCCESS)
                summary
            } finally {
                sourceBitmap.recycle()
            }
        }
    }

    private fun updateAdaptiveIconXml(
        xmlFile: File,
        resDir: File,
        sourceBitmap: Bitmap
    ): Boolean {
        return try {
            val doc = XmlDomHelper.parseXml(xmlFile)
            if (doc.documentElement.tagName != "adaptive-icon") {
                return false
            }

            // Save padded 432x432 foreground PNG into drawable-xxxhdpi/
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

            val root = doc.documentElement
            val fgNodes = doc.getElementsByTagName("foreground")
            if (fgNodes.length > 0) {
                val fgEl = fgNodes.item(0) as Element
                XmlDomHelper.setAndroidAttribute(
                    fgEl,
                    "drawable",
                    "@drawable/ic_launcher_foreground_custom"
                )
            } else {
                val fgEl = doc.createElement("foreground")
                XmlDomHelper.setAndroidAttribute(
                    fgEl,
                    "drawable",
                    "@drawable/ic_launcher_foreground_custom"
                )
                root.appendChild(fgEl)
            }

            XmlDomHelper.writeXml(doc, xmlFile)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun decodeSampledBitmap(uri: Uri, maxDim: Int): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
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
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        }
    }

    private fun resolveDensitySize(folderName: String): Int {
        for ((key, size) in densitySizes) {
            if (folderName.contains(key, ignoreCase = true)) {
                return size
            }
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
        if (scaled !== source) {
            scaled.recycle()
        }
        return output
    }

    private fun createAdaptiveForegroundBitmap(source: Bitmap, canvasSize: Int): Bitmap {
        val output = Bitmap.createBitmap(canvasSize, canvasSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val safeZoneSize = (canvasSize * 66f / 108f).toInt()
        val offset = (canvasSize - safeZoneSize) / 2
        val scaled = Bitmap.createScaledBitmap(source, safeZoneSize, safeZoneSize, true)
        canvas.drawBitmap(scaled, offset.toFloat(), offset.toFloat(), Paint(Paint.ANTI_ALIAS_FLAG))
        if (scaled !== source) {
            scaled.recycle()
        }
        return output
    }
}
