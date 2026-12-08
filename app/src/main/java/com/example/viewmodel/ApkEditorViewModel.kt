package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.data.ai.CodingModelCatalog
import com.example.data.ai.CodingModelOption
import com.example.data.ai.LocalModelInfo
import com.example.data.model.ApkInfo
import com.example.data.model.LogItem
import com.example.data.model.LogLevel
import com.example.data.model.QuickEditConfig
import com.example.data.repository.AiAssistantRepository
import com.example.data.repository.AiProvider
import com.example.data.repository.ApkDecompileRepository
import com.example.data.repository.ApkInfoRepository
import com.example.data.repository.DecodedWorkspaceBackupManager
import com.example.data.repository.LogRepository
import com.example.domain.model.DecodedFileNode
import com.example.aiapkeditor.engine.mods.ApkModification
import com.example.aiapkeditor.engine.mods.ApkModificationRegistry
import com.example.aiapkeditor.engine.mods.ModApplicability
import com.example.aiapkeditor.engine.mods.ModificationInput
import com.example.domain.usecase.ChangeAppNameUseCase
import com.example.domain.usecase.ChangeVersionUseCase
import com.example.domain.usecase.EditStringUseCase
import com.example.domain.usecase.RemoveFileUseCase
import com.example.domain.usecase.ReplaceIconUseCase
import com.example.domain.usecase.RunModificationUseCase
import com.example.domain.usecase.UndoEditsUseCase
import com.example.worker.BuildWorker
import com.example.worker.DecompileWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface DecompileUiState {
    data object Idle : DecompileUiState
    data class Running(
        val progress: Int,
        val stage: String,
        val detail: String
    ) : DecompileUiState

    data class Completed(
        val outputDir: String,
        val fileTree: List<DecodedFileNode>
    ) : DecompileUiState

    data class Error(
        val message: String,
        val stackTrace: String
    ) : DecompileUiState
}

sealed interface BuildUiState {
    data object Idle : BuildUiState
    data class Running(
        val progress: Int,
        val stage: String,
        val detail: String
    ) : BuildUiState

    data class Completed(
        val signedApkPath: String,
        val savedUriString: String,
        val fileName: String,
        val fileSizeBytes: Long,
        val showDialog: Boolean = true
    ) : BuildUiState

    data class Error(
        val stage: String,
        val message: String,
        val stackTrace: String
    ) : BuildUiState
}

class ApkEditorViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val infoRepository = ApkInfoRepository(application)
    private val decompileRepository = ApkDecompileRepository(application)
    private val backupManager = DecodedWorkspaceBackupManager(application)
    private val workManager = WorkManager.getInstance(application)

    private val changeAppNameUseCase = ChangeAppNameUseCase(application)
    private val changeVersionUseCase = ChangeVersionUseCase(application)
    private val replaceIconUseCase = ReplaceIconUseCase(application)
    private val editStringUseCase = EditStringUseCase(application)
    private val removeFileUseCase = RemoveFileUseCase(application)
    private val runModificationUseCase = RunModificationUseCase(application)
    private val undoEditsUseCase = UndoEditsUseCase(application)
    private val aiRepository = AiAssistantRepository(application)

    private val _apkInfo = MutableStateFlow<ApkInfo?>(null)
    val apkInfo: StateFlow<ApkInfo?> = _apkInfo.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    val logs: StateFlow<List<LogItem>> = LogRepository.logs

    private val _quickEditConfig = MutableStateFlow(QuickEditConfig())
    val quickEditConfig: StateFlow<QuickEditConfig> = _quickEditConfig.asStateFlow()

    private val _aiResponse = MutableStateFlow("")
    val aiResponse: StateFlow<String> = _aiResponse.asStateFlow()

    private val _isAiLoading = MutableStateFlow(false)
    val isAiLoading: StateFlow<Boolean> = _isAiLoading.asStateFlow()

    private val _selectedAiProvider = MutableStateFlow(AiProvider.GEMINI)
    val selectedAiProvider: StateFlow<AiProvider> = _selectedAiProvider.asStateFlow()

    private val _selectedCodingModel = MutableStateFlow(
        CodingModelCatalog.defaultOptionFor(AiProvider.GEMINI)
    )
    val selectedCodingModel: StateFlow<CodingModelOption> = _selectedCodingModel.asStateFlow()

    private val _localModelInfo = MutableStateFlow<LocalModelInfo?>(aiRepository.getLocalModelInfo())
    val localModelInfo: StateFlow<LocalModelInfo?> = _localModelInfo.asStateFlow()

    private val _isImportingModel = MutableStateFlow(false)
    val isImportingModel: StateFlow<Boolean> = _isImportingModel.asStateFlow()

    private val _decompileState = MutableStateFlow<DecompileUiState>(DecompileUiState.Idle)
    val decompileState: StateFlow<DecompileUiState> = _decompileState.asStateFlow()

    private val _buildState = MutableStateFlow<BuildUiState>(BuildUiState.Idle)
    val buildState: StateFlow<BuildUiState> = _buildState.asStateFlow()

    private val _expandedFolders = MutableStateFlow<Set<String>>(emptySet())
    val expandedFolders: StateFlow<Set<String>> = _expandedFolders.asStateFlow()

    private val _previewFileTitle = MutableStateFlow<String?>(null)
    val previewFileTitle: StateFlow<String?> = _previewFileTitle.asStateFlow()

    private val _previewFileContent = MutableStateFlow<String?>(null)
    val previewFileContent: StateFlow<String?> = _previewFileContent.asStateFlow()

    private val _isModified = MutableStateFlow(false)
    val isModified: StateFlow<Boolean> = _isModified.asStateFlow()

    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    private val _isEditInProgress = MutableStateFlow(false)
    val isEditInProgress: StateFlow<Boolean> = _isEditInProgress.asStateFlow()

    private val _editFeedbackMessage = MutableStateFlow<String?>(null)
    val editFeedbackMessage: StateFlow<String?> = _editFeedbackMessage.asStateFlow()

    private val _stringEntries = MutableStateFlow<List<Pair<String, String>>>(emptyList())
    val stringEntries: StateFlow<List<Pair<String, String>>> = _stringEntries.asStateFlow()

    private val _availableMods = MutableStateFlow<List<ModApplicability>>(emptyList())
    val availableMods: StateFlow<List<ModApplicability>> = _availableMods.asStateFlow()

    private val _declaredPermissions = MutableStateFlow<List<String>>(emptyList())
    val declaredPermissions: StateFlow<List<String>> = _declaredPermissions.asStateFlow()

    private val _isDebuggableEnabled = MutableStateFlow(false)
    val isDebuggableEnabled: StateFlow<Boolean> = _isDebuggableEnabled.asStateFlow()

    private var decompileObserveJob: Job? = null
    private var buildObserveJob: Job? = null

    init {
        LogRepository.init(application)
        if (LogRepository.logs.value.isEmpty()) {
            addLog("AI APK Editor workspace initialized.", LogLevel.SUCCESS)
        }
    }

    fun loadApkFromPath(apkPath: String) {
        if (apkPath.isBlank()) return
        if (_apkInfo.value?.filePath == apkPath) return

        viewModelScope.launch {
            _isLoading.value = true
            _decompileState.value = DecompileUiState.Idle
            _buildState.value = BuildUiState.Idle
            _isModified.value = false
            _canUndo.value = false
            _stringEntries.value = emptyList()
            _declaredPermissions.value = emptyList()
            _isDebuggableEnabled.value = false
            addLog("Loading cached APK from path: $apkPath", LogLevel.INFO)
            val result = infoRepository.parseApkFromPath(apkPath)
            result.fold(
                onSuccess = { info ->
                    _apkInfo.value = info
                    _quickEditConfig.value = QuickEditConfig(
                        newAppName = info.appName,
                        newVersionName = info.versionName,
                        newVersionCode = info.versionCode.toString()
                    )
                    addLog(
                        "Workspace ready: ${info.packageName} v${info.versionName} (${info.fileEntries.size} archive entries)",
                        LogLevel.SUCCESS
                    )
                },
                onFailure = { error ->
                    addLog(
                        message = "Failed to load cached APK: ${error.localizedMessage}",
                        level = LogLevel.ERROR,
                        detail = error.stackTraceToString()
                    )
                }
            )
            _isLoading.value = false
        }
    }

    fun startDecompile() {
        val currentApk = _apkInfo.value
        if (currentApk == null) {
            addLog("Cannot decompile: No APK loaded in workspace.", LogLevel.ERROR)
            _decompileState.value = DecompileUiState.Error(
                message = "No APK file loaded in workspace.",
                stackTrace = ""
            )
            return
        }

        _isModified.value = false
        _canUndo.value = false
        _stringEntries.value = emptyList()
        _buildState.value = BuildUiState.Idle

        val outputDir = decompileRepository.getDefaultDecodedDir().absolutePath
        val inputData = workDataOf(
            DecompileWorker.KEY_INPUT_APK_PATH to currentApk.filePath,
            DecompileWorker.KEY_OUTPUT_DIR_PATH to outputDir
        )

        val request = OneTimeWorkRequestBuilder<DecompileWorker>()
            .setInputData(inputData)
            .build()

        _decompileState.value = DecompileUiState.Running(
            progress = 0,
            stage = "Queued",
            detail = "Scheduling APKEditor-ng background worker…"
        )

        workManager.enqueueUniqueWork(
            DecompileWorker.UNIQUE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )

        decompileObserveJob?.cancel()
        decompileObserveJob = viewModelScope.launch {
            workManager.getWorkInfoByIdFlow(request.id).collect { workInfo ->
                if (workInfo == null) return@collect
                when (workInfo.state) {
                    WorkInfo.State.ENQUEUED -> {
                        _decompileState.value = DecompileUiState.Running(
                            progress = 0,
                            stage = "Queued",
                            detail = "Waiting for WorkManager execution…"
                        )
                    }

                    WorkInfo.State.RUNNING -> {
                        val progress = workInfo.progress.getInt(DecompileWorker.KEY_PROGRESS, 5)
                        val stage = workInfo.progress.getString(DecompileWorker.KEY_STAGE)
                            ?: "Decompiling…"
                        val detail = workInfo.progress.getString(DecompileWorker.KEY_DETAIL)
                            ?: "Decoding APK structure with APKEditor-ng…"
                        _decompileState.value = DecompileUiState.Running(progress, stage, detail)
                    }

                    WorkInfo.State.SUCCEEDED -> {
                        val outDirPath = workInfo.outputData.getString(DecompileWorker.KEY_OUTPUT_DIR)
                            ?: outputDir
                        val tree = decompileRepository.scanDecodedDirectory(File(outDirPath))
                        _expandedFolders.value = emptySet()
                        _decompileState.value = DecompileUiState.Completed(
                            outputDir = outDirPath,
                            fileTree = tree
                        )
                        refreshStringEntries()
                        refreshModApplicability()
                    }

                    WorkInfo.State.FAILED -> {
                        val errorMsg = workInfo.outputData.getString(DecompileWorker.KEY_ERROR_MESSAGE)
                            ?: "APK decompilation failed."
                        val trace = workInfo.outputData.getString(DecompileWorker.KEY_ERROR_STACKTRACE)
                            ?: ""
                        _decompileState.value = DecompileUiState.Error(
                            message = errorMsg,
                            stackTrace = trace
                        )
                    }

                    WorkInfo.State.CANCELLED -> {
                        addLog("Decompilation job was cancelled.", LogLevel.WARN)
                        _decompileState.value = DecompileUiState.Idle
                    }

                    WorkInfo.State.BLOCKED -> Unit
                }
            }
        }
    }

    fun cancelDecompile() {
        addLog("Cancelling decompilation worker…", LogLevel.WARN)
        workManager.cancelUniqueWork(DecompileWorker.UNIQUE_WORK_NAME)
        decompileObserveJob?.cancel()
        _decompileState.value = DecompileUiState.Idle
    }

    fun buildDefaultOutputFileName(): String {
        val rawName = _apkInfo.value?.fileName
            ?.removeSuffix(".apk")
            ?.removeSuffix(".APK")
            ?.replace(Regex("[^A-Za-z0-9._-]"), "_")
            ?.takeIf { it.isNotBlank() }
            ?: "app"
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return "${rawName}_edited_${timestamp}.apk"
    }

    fun startBuildAndSign(outputUri: Uri) {
        val decodedDir = decompileRepository.getDefaultDecodedDir().absolutePath
        val minSdk = _apkInfo.value?.minSdkVersion ?: 26

        val inputData = workDataOf(
            BuildWorker.KEY_OUTPUT_URI to outputUri.toString(),
            BuildWorker.KEY_DECODED_DIR_PATH to decodedDir,
            BuildWorker.KEY_MIN_SDK to minSdk
        )

        val request = OneTimeWorkRequestBuilder<BuildWorker>()
            .setInputData(inputData)
            .build()

        _buildState.value = BuildUiState.Running(
            progress = 0,
            stage = "Queued",
            detail = "Scheduling rebuild, zipalign & sign worker…"
        )

        workManager.enqueueUniqueWork(
            BuildWorker.UNIQUE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )

        buildObserveJob?.cancel()
        buildObserveJob = viewModelScope.launch {
            workManager.getWorkInfoByIdFlow(request.id).collect { workInfo ->
                if (workInfo == null) return@collect
                when (workInfo.state) {
                    WorkInfo.State.ENQUEUED -> {
                        _buildState.value = BuildUiState.Running(
                            progress = 0,
                            stage = "Queued",
                            detail = "Waiting for WorkManager execution…"
                        )
                    }

                    WorkInfo.State.RUNNING -> {
                        val progress = workInfo.progress.getInt(BuildWorker.KEY_PROGRESS, 5)
                        val stage = workInfo.progress.getString(BuildWorker.KEY_STAGE) ?: "Rebuilding"
                        val detail = workInfo.progress.getString(BuildWorker.KEY_DETAIL)
                            ?: "Processing APK…"
                        _buildState.value = BuildUiState.Running(progress, stage, detail)
                    }

                    WorkInfo.State.SUCCEEDED -> {
                        val signedPath = workInfo.outputData.getString(BuildWorker.KEY_SIGNED_APK_PATH)
                            .orEmpty()
                        val savedUri = workInfo.outputData.getString(BuildWorker.KEY_SAVED_URI)
                            ?: outputUri.toString()
                        val fileName = workInfo.outputData.getString(BuildWorker.KEY_FILE_NAME)
                            ?: buildDefaultOutputFileName()
                        val fileSize = workInfo.outputData.getLong(BuildWorker.KEY_FILE_SIZE, 0L)
                        _buildState.value = BuildUiState.Completed(
                            signedApkPath = signedPath,
                            savedUriString = savedUri,
                            fileName = fileName,
                            fileSizeBytes = fileSize,
                            showDialog = true
                        )
                    }

                    WorkInfo.State.FAILED -> {
                        val stage = workInfo.outputData.getString(BuildWorker.KEY_ERROR_STAGE) ?: "Build"
                        val msg = workInfo.outputData.getString(BuildWorker.KEY_ERROR_MESSAGE)
                            ?: "Build failed."
                        val trace = workInfo.outputData.getString(BuildWorker.KEY_ERROR_STACKTRACE)
                            .orEmpty()
                        _buildState.value = BuildUiState.Error(stage, msg, trace)
                    }

                    WorkInfo.State.CANCELLED -> {
                        addLog("APK build job was cancelled.", LogLevel.WARN)
                        _buildState.value = BuildUiState.Idle
                    }

                    WorkInfo.State.BLOCKED -> Unit
                }
            }
        }
    }

    fun cancelBuild() {
        addLog("Cancelling APK build worker…", LogLevel.WARN)
        workManager.cancelUniqueWork(BuildWorker.UNIQUE_WORK_NAME)
        buildObserveJob?.cancel()
        _buildState.value = BuildUiState.Idle
    }

    fun dismissBuildSuccessDialog() {
        val current = _buildState.value
        if (current is BuildUiState.Completed) {
            _buildState.value = current.copy(showDialog = false)
        }
    }

    fun reopenBuildSuccessDialog() {
        val current = _buildState.value
        if (current is BuildUiState.Completed) {
            _buildState.value = current.copy(showDialog = true)
        }
    }

    fun applyAppNameChange(newAppName: String) {
        runEditAction {
            changeAppNameUseCase(newAppName).onSuccess {
                _quickEditConfig.update { cfg -> cfg.copy(newAppName = newAppName.trim()) }
                _apkInfo.update { info -> info?.copy(appName = newAppName.trim()) }
            }
        }
    }

    fun applyVersionChange(newVersionName: String, newVersionCodeText: String) {
        val code = newVersionCodeText.trim().toLongOrNull()
        if (code == null || code <= 0L) {
            _editFeedbackMessage.value = "Version code must be a valid positive number."
            return
        }
        runEditAction {
            changeVersionUseCase(newVersionName, code).onSuccess {
                _quickEditConfig.update { cfg ->
                    cfg.copy(
                        newVersionName = newVersionName.trim(),
                        newVersionCode = code.toString()
                    )
                }
                _apkInfo.update { info ->
                    info?.copy(versionName = newVersionName.trim(), versionCode = code)
                }
            }
        }
    }

    fun applyIconReplacement(imageUri: Uri) {
        runEditAction {
            replaceIconUseCase(imageUri).onSuccess {
                _quickEditConfig.update { cfg -> cfg.copy(newIconUri = imageUri.toString()) }
            }
        }
    }

    fun applyStringEdit(key: String, newValue: String) {
        runEditAction {
            editStringUseCase(key, newValue)
        }
    }

    fun removeDecodedEntry(relativePath: String) {
        runEditAction {
            removeFileUseCase(relativePath)
        }
    }

    fun applyEngineModification(
        mod: ApkModification,
        input: ModificationInput = ModificationInput()
    ) {
        runEditAction {
            runModificationUseCase(mod, input).onSuccess {
                if (mod.id == "change_package_name") {
                    val newPkg = input.textValue?.trim().orEmpty()
                    if (newPkg.isNotEmpty()) {
                        _apkInfo.update { info -> info?.copy(packageName = newPkg) }
                    }
                } else if (mod.id == "change_app_name") {
                    val newName = input.textValue?.trim().orEmpty()
                    if (newName.isNotEmpty()) {
                        _quickEditConfig.update { cfg -> cfg.copy(newAppName = newName) }
                        _apkInfo.update { info -> info?.copy(appName = newName) }
                    }
                } else if (mod.id == "change_sdk") {
                    val newMin = input.intValue
                    val newTarget = input.textValue?.trim()?.toIntOrNull()
                    _apkInfo.update { info ->
                        info?.copy(
                            minSdkVersion = newMin ?: info.minSdkVersion,
                            targetSdkVersion = newTarget ?: info.targetSdkVersion
                        )
                    }
                }
            }
        }
    }

    fun applyEngineModificationById(
        modId: String,
        input: ModificationInput = ModificationInput()
    ) {
        val mod = ApkModificationRegistry.findById(modId)
        if (mod == null) {
            _editFeedbackMessage.value = "Unknown modification: $modId"
            return
        }
        applyEngineModification(mod, input)
    }

    fun undoAllEdits() {
        viewModelScope.launch {
            _isEditInProgress.value = true
            undoEditsUseCase().fold(
                onSuccess = { restored ->
                    if (restored) {
                        _isModified.value = false
                        _canUndo.value = false
                        _apkInfo.value?.filePath?.let { path ->
                            infoRepository.parseApkFromPath(path).onSuccess { original ->
                                _apkInfo.value = original
                                _quickEditConfig.value = QuickEditConfig(
                                    newAppName = original.appName,
                                    newVersionName = original.versionName,
                                    newVersionCode = original.versionCode.toString()
                                )
                            }
                        }
                        refreshDecodedTree()
                        refreshStringEntries()
                        refreshModApplicability()
                        _editFeedbackMessage.value = "Reverted all edits from backup."
                    } else {
                        _editFeedbackMessage.value = "No backup snapshot available to undo."
                    }
                },
                onFailure = { error ->
                    val msg = error.localizedMessage ?: "Failed to undo edits."
                    addLog(msg, LogLevel.ERROR, error.stackTraceToString())
                    _editFeedbackMessage.value = msg
                }
            )
            _isEditInProgress.value = false
        }
    }

    fun clearEditFeedback() {
        _editFeedbackMessage.value = null
    }

    private fun runEditAction(block: suspend () -> Result<String>) {
        viewModelScope.launch {
            _isEditInProgress.value = true
            val result = block()
            result.fold(
                onSuccess = { summary ->
                    _isModified.value = true
                    _canUndo.value = backupManager.hasBackup()
                    refreshDecodedTree()
                    refreshStringEntries()
                    refreshModApplicability()
                    _editFeedbackMessage.value = summary
                },
                onFailure = { error ->
                    val msg = error.localizedMessage ?: "Edit operation failed."
                    addLog(msg, LogLevel.ERROR, error.stackTraceToString())
                    _editFeedbackMessage.value = msg
                }
            )
            _isEditInProgress.value = false
        }
    }

    private suspend fun refreshDecodedTree() {
        val currentState = _decompileState.value
        val dir = if (currentState is DecompileUiState.Completed) {
            File(currentState.outputDir)
        } else {
            decompileRepository.getDefaultDecodedDir()
        }
        if (dir.exists()) {
            val updatedTree = decompileRepository.scanDecodedDirectory(dir)
            _decompileState.value = DecompileUiState.Completed(
                outputDir = dir.absolutePath,
                fileTree = updatedTree
            )
        }
    }

    private fun refreshStringEntries() {
        viewModelScope.launch {
            _stringEntries.value = editStringUseCase.readStrings()
        }
    }

    private fun refreshModApplicability() {
        viewModelScope.launch {
            _availableMods.value = runModificationUseCase.inspectMods()
            _declaredPermissions.value = runModificationUseCase.readDeclaredPermissions()
            _isDebuggableEnabled.value = runModificationUseCase.isDebuggableEnabled()
        }
    }

    fun toggleFolder(relativePath: String) {
        _expandedFolders.update { current ->
            if (relativePath in current) current - relativePath else current + relativePath
        }
    }

    fun collapseAllFolders() {
        _expandedFolders.value = emptySet()
    }

    fun openFilePreview(node: DecodedFileNode) {
        if (node.isDirectory) return
        viewModelScope.launch {
            _previewFileTitle.value = node.relativePath
            _previewFileContent.value = withContext(Dispatchers.IO) {
                try {
                    val file = File(node.path)
                    if (!file.exists()) {
                        "File not found."
                    } else if (file.length() > 256_000) {
                        file.bufferedReader().use { reader ->
                            val buffer = CharArray(16_384)
                            val read = reader.read(buffer)
                            if (read > 0) {
                                String(buffer, 0, read) + "\n\n… [Truncated preview for large file]"
                            } else {
                                "[Empty file]"
                            }
                        }
                    } else {
                        val ext = file.extension.lowercase()
                        val textExts = setOf(
                            "xml", "json", "txt", "smali", "properties", "pro", "mf", "sf", "cfg", "yml", "yaml"
                        )
                        if (ext in textExts || file.name.equals("AndroidManifest.xml", ignoreCase = true)) {
                            file.readText()
                        } else {
                            "[Binary file: ${node.name} (${node.size} bytes)]"
                        }
                    }
                } catch (e: Exception) {
                    "Unable to read file: ${e.localizedMessage}"
                }
            }
        }
    }

    fun closeFilePreview() {
        _previewFileTitle.value = null
        _previewFileContent.value = null
    }

    fun updateQuickEdit(config: QuickEditConfig) {
        _quickEditConfig.value = config
    }

    fun selectAiProvider(provider: AiProvider) {
        _selectedAiProvider.value = provider
        _selectedCodingModel.value = CodingModelCatalog.defaultOptionFor(provider)
    }

    fun selectCodingModel(option: CodingModelOption) {
        _selectedCodingModel.value = option
    }

    fun isAiProviderConfigured(provider: AiProvider): Boolean {
        return aiRepository.isProviderConfigured(provider)
    }

    fun importLocalModel(uri: Uri) {
        viewModelScope.launch {
            _isImportingModel.value = true
            addLog("Importing local MediaPipe LLM model…", LogLevel.INFO)
            aiRepository.importLocalModel(uri).fold(
                onSuccess = { info ->
                    _localModelInfo.value = info
                    _selectedAiProvider.value = AiProvider.LOCAL_MEDIAPIPE
                    _editFeedbackMessage.value = "Loaded local model: ${info.fileName}"
                },
                onFailure = { error ->
                    val msg = error.localizedMessage ?: "Failed to import local model."
                    addLog(msg, LogLevel.ERROR, error.stackTraceToString())
                    _editFeedbackMessage.value = msg
                }
            )
            _isImportingModel.value = false
        }
    }

    fun askAi(prompt: String) {
        if (prompt.isBlank()) return
        val provider = _selectedAiProvider.value
        val modelOption = _selectedCodingModel.value
        val apkContext = buildString {
            _apkInfo.value?.let { info ->
                appendLine("App Name: ${info.appName}")
                appendLine("Package: ${info.packageName}")
                appendLine("Version: ${info.versionName} (${info.versionCode})")
                appendLine("Modified: ${_isModified.value}")
            }
            val dec = _decompileState.value
            if (dec is DecompileUiState.Completed) {
                appendLine("Decompiled entries: ${dec.fileTree.size}")
            }
            _previewFileTitle.value?.let { title ->
                appendLine("Last previewed file: $title")
            }
        }.trim()

        viewModelScope.launch {
            _isAiLoading.value = true
            addLog(
                "AI Query [${provider.displayName} • ${modelOption.displayName}]: $prompt",
                LogLevel.INFO
            )
            val result = aiRepository.ask(
                provider = provider,
                userPrompt = prompt,
                apkContext = apkContext,
                modelId = modelOption.id
            )
            result.fold(
                onSuccess = { answer ->
                    _aiResponse.value = answer
                    addLog(
                        "AI Response received [${provider.displayName} • ${modelOption.displayName}].",
                        LogLevel.SUCCESS
                    )
                },
                onFailure = { error ->
                    val msg = error.localizedMessage ?: "AI request failed."
                    _aiResponse.value = "AI Assistant error (${provider.displayName}): $msg"
                    addLog("AI Error [${provider.displayName}]: $msg", LogLevel.ERROR, error.stackTraceToString())
                }
            )
            _isAiLoading.value = false
        }
    }

    override fun onCleared() {
        super.onCleared()
        aiRepository.close()
    }

    fun addLog(message: String, level: LogLevel = LogLevel.INFO, detail: String? = null) {
        LogRepository.log(message, level, detail)
    }

    fun clearLogs() {
        LogRepository.clear()
    }
}
