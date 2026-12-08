package com.example.domain.model

data class DecodedFileNode(
    val path: String,
    val relativePath: String,
    val parentRelativePath: String,
    val name: String,
    val isDirectory: Boolean,
    val size: Long,
    val depth: Int,
    val childCount: Int = 0
)

sealed interface DecompileProgress {
    data class Started(val apkPath: String) : DecompileProgress
    data class Progress(
        val percent: Int,
        val stage: String,
        val detail: String = ""
    ) : DecompileProgress

    data class Completed(
        val outputDir: String,
        val totalFiles: Int,
        val fileTree: List<DecodedFileNode>
    ) : DecompileProgress

    data class Failed(
        val message: String,
        val stackTrace: String
    ) : DecompileProgress
}
