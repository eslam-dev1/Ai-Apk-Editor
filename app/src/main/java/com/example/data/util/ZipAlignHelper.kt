package com.example.data.util

import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.FilterOutputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

object ZipAlignHelper {
    private const val DEFAULT_ALIGNMENT = 4
    private const val PAGE_ALIGNMENT = 4096
    private const val LOCAL_FILE_HEADER_FIXED_BYTES = 30

    private class CountingOutputStream(out: OutputStream) : FilterOutputStream(out) {
        var bytesWritten: Long = 0L
            private set

        override fun write(b: Int) {
            out.write(b)
            bytesWritten++
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            out.write(b, off, len)
            bytesWritten += len
        }
    }

    fun align(
        inputApk: File,
        outputApk: File,
        checkActive: (() -> Unit)? = null,
        onEntryProcessed: ((processed: Int, total: Int) -> Unit)? = null
    ) {
        require(inputApk.exists() && inputApk.isFile) {
            "Input APK does not exist for zipalign: ${inputApk.absolutePath}"
        }
        outputApk.parentFile?.mkdirs()
        if (outputApk.exists()) {
            outputApk.delete()
        }

        ZipFile(inputApk).use { zip ->
            val allEntries = zip.entries().toList().filterNot { isSignatureEntry(it.name) }
            val total = allEntries.size.coerceAtLeast(1)

            val countingOut = CountingOutputStream(BufferedOutputStream(FileOutputStream(outputApk)))
            ZipOutputStream(countingOut).use { zos ->
                allEntries.forEachIndexed { index, entry ->
                    checkActive?.invoke()
                    val nameBytes = entry.name.toByteArray(StandardCharsets.UTF_8)
                    if (entry.isDirectory) {
                        val dirEntry = ZipEntry(entry.name).apply {
                            method = ZipEntry.STORED
                            size = 0L
                            compressedSize = 0L
                            crc = 0L
                        }
                        zos.putNextEntry(dirEntry)
                        zos.closeEntry()
                    } else if (shouldStoreUncompressed(entry)) {
                        val data = zip.getInputStream(entry).use { it.readBytes() }
                        val crc32 = CRC32().apply { update(data) }.value

                        val alignment = if (entry.name.endsWith(".so", ignoreCase = true)) {
                            PAGE_ALIGNMENT
                        } else {
                            DEFAULT_ALIGNMENT
                        }

                        // Ensure buffered bytes are flushed before checking exact stream offset
                        zos.flush()
                        val currentOffset = countingOut.bytesWritten
                        val headerBase = LOCAL_FILE_HEADER_FIXED_BYTES + nameBytes.size
                        val padding = ((alignment - ((currentOffset + headerBase) % alignment)) % alignment).toInt()

                        val storedEntry = ZipEntry(entry.name).apply {
                            method = ZipEntry.STORED
                            size = data.size.toLong()
                            compressedSize = data.size.toLong()
                            crc = crc32
                            if (padding > 0) {
                                extra = ByteArray(padding)
                            }
                        }
                        zos.putNextEntry(storedEntry)
                        zos.write(data)
                        zos.closeEntry()
                    } else {
                        val deflatedEntry = ZipEntry(entry.name).apply {
                            method = ZipEntry.DEFLATED
                        }
                        zos.putNextEntry(deflatedEntry)
                        zip.getInputStream(entry).use { input ->
                            input.copyTo(zos)
                        }
                        zos.closeEntry()
                    }

                    if (index % 25 == 0 || index == allEntries.lastIndex) {
                        onEntryProcessed?.invoke(index + 1, total)
                    }
                }
            }
        }
    }

    private fun shouldStoreUncompressed(entry: ZipEntry): Boolean {
        return entry.method == ZipEntry.STORED ||
            entry.name.equals("resources.arsc", ignoreCase = true) ||
            entry.name.endsWith(".so", ignoreCase = true)
    }

    private fun isSignatureEntry(name: String): Boolean {
        if (!name.startsWith("META-INF/")) return false
        val upper = name.uppercase()
        return upper == "META-INF/MANIFEST.MF" ||
            upper.endsWith(".SF") ||
            upper.endsWith(".RSA") ||
            upper.endsWith(".DSA") ||
            upper.endsWith(".EC")
    }
}
