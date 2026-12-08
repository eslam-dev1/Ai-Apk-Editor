package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Switch
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.aiapkeditor.engine.mods.ModApplicability
import com.example.aiapkeditor.engine.mods.ModificationInput
import com.example.data.ai.CodingModelCatalog
import com.example.data.ai.CodingModelOption
import com.example.data.ai.LocalModelInfo
import com.example.data.model.LogItem
import com.example.data.model.LogLevel
import com.example.data.repository.AiProvider
import com.example.domain.model.DecodedFileNode
import com.example.ui.components.BuildSuccessDialog
import com.example.ui.components.EditBottomSheet
import com.example.ui.components.openContainingFolder
import com.example.ui.components.shareBuiltApk
import com.example.viewmodel.ApkEditorViewModel
import com.example.viewmodel.BuildUiState
import com.example.viewmodel.DecompileUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkspaceScreen(
    viewModel: ApkEditorViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Files", "Quick Edit", "AI Assistant", "Rebuild", "Logs")

    val apkInfo by viewModel.apkInfo.collectAsStateWithLifecycle()
    val quickEdit by viewModel.quickEditConfig.collectAsStateWithLifecycle()
    val aiResponse by viewModel.aiResponse.collectAsStateWithLifecycle()
    val isAiLoading by viewModel.isAiLoading.collectAsStateWithLifecycle()
    val selectedAiProvider by viewModel.selectedAiProvider.collectAsStateWithLifecycle()
    val selectedCodingModel by viewModel.selectedCodingModel.collectAsStateWithLifecycle()
    val localModelInfo by viewModel.localModelInfo.collectAsStateWithLifecycle()
    val isImportingModel by viewModel.isImportingModel.collectAsStateWithLifecycle()
    val decompileState by viewModel.decompileState.collectAsStateWithLifecycle()
    val buildState by viewModel.buildState.collectAsStateWithLifecycle()
    val expandedFolders by viewModel.expandedFolders.collectAsStateWithLifecycle()
    val previewTitle by viewModel.previewFileTitle.collectAsStateWithLifecycle()
    val previewContent by viewModel.previewFileContent.collectAsStateWithLifecycle()
    val isModified by viewModel.isModified.collectAsStateWithLifecycle()
    val canUndo by viewModel.canUndo.collectAsStateWithLifecycle()
    val isEditInProgress by viewModel.isEditInProgress.collectAsStateWithLifecycle()
    val editFeedback by viewModel.editFeedbackMessage.collectAsStateWithLifecycle()
    val stringEntries by viewModel.stringEntries.collectAsStateWithLifecycle()
    val availableMods by viewModel.availableMods.collectAsStateWithLifecycle()
    val declaredPermissions by viewModel.declaredPermissions.collectAsStateWithLifecycle()
    val isDebuggableEnabled by viewModel.isDebuggableEnabled.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var aiPrompt by remember { mutableStateOf("") }
    var showEditSheet by remember { mutableStateOf(false) }
    var sheetInitialRemovePath by remember { mutableStateOf("") }
    var packageNameInput by remember(apkInfo?.packageName) {
        mutableStateOf(apkInfo?.packageName.orEmpty())
    }
    var minSdkInput by remember(apkInfo?.minSdkVersion) {
        mutableStateOf(apkInfo?.minSdkVersion?.toString().orEmpty())
    }
    var targetSdkInput by remember(apkInfo?.targetSdkVersion) {
        mutableStateOf(apkInfo?.targetSdkVersion?.toString().orEmpty())
    }
    var permissionToRemoveInput by remember { mutableStateOf("") }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(editFeedback) {
        val msg = editFeedback
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearEditFeedback()
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.startDecompile()
    }

    val triggerDecompile = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                viewModel.startDecompile()
            } else {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            viewModel.startDecompile()
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")
    ) { uri: Uri? ->
        uri?.let {
            viewModel.startBuildAndSign(it)
        }
    }

    val buildNotificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        saveLauncher.launch(viewModel.buildDefaultOutputFileName())
    }

    val triggerBuildExport = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                saveLauncher.launch(viewModel.buildDefaultOutputFileName())
            } else {
                buildNotificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            saveLauncher.launch(viewModel.buildDefaultOutputFileName())
        }
    }

    val completedBuild = buildState as? BuildUiState.Completed
    if (completedBuild != null && completedBuild.showDialog) {
        BuildSuccessDialog(
            fileName = completedBuild.fileName,
            fileSizeBytes = completedBuild.fileSizeBytes,
            signedApkPath = completedBuild.signedApkPath,
            savedUriString = completedBuild.savedUriString,
            onDismiss = { viewModel.dismissBuildSuccessDialog() }
        )
    }

    if (showEditSheet) {
        val nodes = (decompileState as? DecompileUiState.Completed)?.fileTree.orEmpty()
        EditBottomSheet(
            currentAppName = quickEdit.newAppName.ifBlank { apkInfo?.appName.orEmpty() },
            currentVersionName = quickEdit.newVersionName.ifBlank { apkInfo?.versionName.orEmpty() },
            currentVersionCode = quickEdit.newVersionCode.ifBlank {
                (apkInfo?.versionCode ?: 1L).toString()
            },
            stringEntries = stringEntries,
            decodedNodes = nodes,
            initialRemovePath = sheetInitialRemovePath,
            isBusy = isEditInProgress,
            onDismiss = {
                showEditSheet = false
                sheetInitialRemovePath = ""
            },
            onChangeAppName = { viewModel.applyAppNameChange(it) },
            onChangeVersion = { vName, vCode -> viewModel.applyVersionChange(vName, vCode) },
            onReplaceIcon = { uri -> viewModel.applyIconReplacement(uri) },
            onEditString = { key, value -> viewModel.applyStringEdit(key, value) },
            onRemoveFile = { path -> viewModel.removeDecodedEntry(path) }
        )
    }

    if (previewTitle != null && previewContent != null) {
        AlertDialog(
            onDismissRequest = { viewModel.closeFilePreview() },
            title = {
                Text(
                    text = previewTitle.orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                ) {
                    Text(
                        text = previewContent.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .padding(12.dp)
                            .verticalScroll(rememberScrollState())
                            .horizontalScroll(rememberScrollState())
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.closeFilePreview() }) {
                    Text("Close")
                }
            }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = apkInfo?.appName ?: "Workspace",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (isModified) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.22f),
                                    modifier = Modifier.testTag("modified_badge")
                                ) {
                                    Text(
                                        text = "Modified",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.tertiary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        if (apkInfo != null) {
                            Text(
                                text = "${apkInfo?.packageName.orEmpty()} • v${apkInfo?.versionName.orEmpty()}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    if (canUndo) {
                        IconButton(
                            onClick = { viewModel.undoAllEdits() },
                            enabled = !isEditInProgress,
                            modifier = Modifier.testTag("undo_edits_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Undo,
                                contentDescription = "Undo all edits"
                            )
                        }
                    }
                    if (decompileState is DecompileUiState.Completed) {
                        IconButton(
                            onClick = {
                                sheetInitialRemovePath = ""
                                showEditSheet = true
                            },
                            modifier = Modifier.testTag("topbar_edit_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Open Quick Edit sheet"
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        },
        floatingActionButton = {
            if (decompileState is DecompileUiState.Completed && selectedTab in listOf(0, 1)) {
                FloatingActionButton(
                    onClick = {
                        sheetInitialRemovePath = ""
                        showEditSheet = true
                    },
                    modifier = Modifier.testTag("open_edit_sheet_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit APK"
                    )
                }
            }
        },
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { index, title ->
                    NavigationBarItem(
                        icon = {
                            when (index) {
                                0 -> Icon(Icons.Default.Folder, contentDescription = null)
                                1 -> Icon(Icons.Default.Edit, contentDescription = null)
                                2 -> Icon(Icons.Default.AutoAwesome, contentDescription = null)
                                3 -> Icon(Icons.Default.Build, contentDescription = null)
                                else -> Icon(Icons.Default.Terminal, contentDescription = null)
                            }
                        },
                        label = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        selected = selectedTab == index,
                        onClick = { selectedTab = index }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> {
                    DecompileAndFilesTab(
                        decompileState = decompileState,
                        expandedFolders = expandedFolders,
                        searchQuery = searchQuery,
                        isModified = isModified,
                        canUndo = canUndo,
                        onSearchChange = { searchQuery = it },
                        onDecompileClick = triggerDecompile,
                        onCancelDecompile = { viewModel.cancelDecompile() },
                        onOpenEditSheet = {
                            sheetInitialRemovePath = ""
                            showEditSheet = true
                        },
                        onUndoEdits = { viewModel.undoAllEdits() },
                        onToggleFolder = { viewModel.toggleFolder(it) },
                        onCollapseAll = { viewModel.collapseAllFolders() },
                        onFileClick = { viewModel.openFilePreview(it) },
                        onDeleteNode = { node ->
                            sheetInitialRemovePath = node.relativePath
                            showEditSheet = true
                        },
                        onOpenLogs = { selectedTab = 4 }
                    )
                }

                1 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Quick APK Modifications",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (decompileState is DecompileUiState.Completed) {
                                FilledTonalButton(
                                    onClick = {
                                        sheetInitialRemovePath = ""
                                        showEditSheet = true
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("All 5 Edits")
                                }
                            }
                        }

                        if (decompileState !is DecompileUiState.Completed) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Decompile the APK first in the Files tab to modify AndroidManifest.xml, strings.xml, and icons.",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Button(onClick = { selectedTab = 0 }) {
                                        Text("Go to Files & Decompile")
                                    }
                                }
                            }
                        } else {
                            OutlinedTextField(
                                value = quickEdit.newAppName,
                                onValueChange = { viewModel.updateQuickEdit(quickEdit.copy(newAppName = it)) },
                                label = { Text("App Name (Label)") },
                                modifier = Modifier.fillMaxWidth()
                            )

                            Button(
                                onClick = { viewModel.applyAppNameChange(quickEdit.newAppName) },
                                enabled = !isEditInProgress && quickEdit.newAppName.isNotBlank(),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Apply App Name to Manifest & strings.xml")
                            }

                            HorizontalDivider()

                            OutlinedTextField(
                                value = quickEdit.newVersionName,
                                onValueChange = { viewModel.updateQuickEdit(quickEdit.copy(newVersionName = it)) },
                                label = { Text("Version Name") },
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = quickEdit.newVersionCode,
                                onValueChange = {
                                    viewModel.updateQuickEdit(
                                        quickEdit.copy(newVersionCode = it.filter { ch -> ch.isDigit() })
                                    )
                                },
                                label = { Text("Version Code") },
                                modifier = Modifier.fillMaxWidth()
                            )

                            Button(
                                onClick = {
                                    viewModel.applyVersionChange(
                                        quickEdit.newVersionName,
                                        quickEdit.newVersionCode
                                    )
                                },
                                enabled = !isEditInProgress &&
                                    quickEdit.newVersionName.isNotBlank() &&
                                    quickEdit.newVersionCode.isNotBlank(),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Apply Version to AndroidManifest.xml")
                            }

                            if (canUndo) {
                                OutlinedButton(
                                    onClick = { viewModel.undoAllEdits() },
                                    enabled = !isEditInProgress,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                                        contentDescription = null
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Undo All Edits (Restore Backup)")
                                }
                            }

                            HorizontalDivider()

                            Text(
                                text = "Stateless APK Mod Engine",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )

                            OutlinedTextField(
                                value = packageNameInput,
                                onValueChange = { packageNameInput = it },
                                label = { Text("Package Name (for Clone / Rename)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("rename_package_input")
                            )

                            FilledTonalButton(
                                onClick = {
                                    viewModel.applyEngineModificationById(
                                        modId = "change_package_name",
                                        input = ModificationInput(textValue = packageNameInput)
                                    )
                                },
                                enabled = !isEditInProgress && packageNameInput.isNotBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("apply_package_rename_button")
                            ) {
                                Text("Rename Package ID")
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = minSdkInput,
                                    onValueChange = { ch -> minSdkInput = ch.filter { it.isDigit() } },
                                    label = { Text("minSdk") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("min_sdk_input")
                                )
                                OutlinedTextField(
                                    value = targetSdkInput,
                                    onValueChange = { ch -> targetSdkInput = ch.filter { it.isDigit() } },
                                    label = { Text("targetSdk") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("target_sdk_input")
                                )
                            }

                            FilledTonalButton(
                                onClick = {
                                    viewModel.applyEngineModificationById(
                                        modId = "change_sdk",
                                        input = ModificationInput(
                                            intValue = minSdkInput.trim().toIntOrNull(),
                                            textValue = targetSdkInput.trim().takeIf { it.isNotEmpty() }
                                        )
                                    )
                                },
                                enabled = !isEditInProgress &&
                                    (minSdkInput.isNotBlank() || targetSdkInput.isNotBlank()),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("apply_sdk_levels_button")
                            ) {
                                Text("Update SDK Levels")
                            }

                            if (declaredPermissions.isNotEmpty()) {
                                Text(
                                    text = "Declared Manifest Permissions",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    declaredPermissions.forEach { perm ->
                                        FilterChip(
                                            selected = permissionToRemoveInput == perm,
                                            onClick = { permissionToRemoveInput = perm },
                                            label = {
                                                Text(
                                                    text = perm.substringAfterLast('.'),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            modifier = Modifier.testTag(
                                                "declared_permission_chip_${perm.substringAfterLast('.').lowercase()}"
                                            )
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = permissionToRemoveInput,
                                onValueChange = { permissionToRemoveInput = it },
                                label = { Text("Permission to Remove (e.g. android.permission.CAMERA)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("remove_permission_input")
                            )

                            FilledTonalButton(
                                onClick = {
                                    viewModel.applyEngineModificationById(
                                        modId = "remove_permission",
                                        input = ModificationInput(textValue = permissionToRemoveInput)
                                    )
                                    permissionToRemoveInput = ""
                                },
                                enabled = !isEditInProgress && permissionToRemoveInput.isNotBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("remove_permission_button")
                            ) {
                                Text("Remove Permission")
                            }

                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("toggle_debuggable_card"),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Toggle debuggable",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "Adds or removes android:debuggable on <application>.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = isDebuggableEnabled,
                                        onCheckedChange = { enable ->
                                            viewModel.applyEngineModificationById(
                                                modId = "toggle_debuggable",
                                                input = ModificationInput(boolValue = enable)
                                            )
                                        },
                                        enabled = !isEditInProgress,
                                        modifier = Modifier.testTag("toggle_debuggable_switch")
                                    )
                                }
                            }

                            val toggleMods = availableMods.filter { !it.mod.requiresUserInput }
                            toggleMods.forEach { entry ->
                                StatelessModCard(
                                    entry = entry,
                                    isBusy = isEditInProgress,
                                    onApply = {
                                        viewModel.applyEngineModification(
                                            mod = entry.mod,
                                            input = ModificationInput(boolValue = true)
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                2 -> {
                    val modelPickerLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.OpenDocument()
                    ) { uri: Uri? ->
                        uri?.let { viewModel.importLocalModel(it) }
                    }

                    AiAssistantTab(
                        selectedProvider = selectedAiProvider,
                        selectedModel = selectedCodingModel,
                        isProviderConfigured = viewModel.isAiProviderConfigured(selectedAiProvider),
                        localModelInfo = localModelInfo,
                        isImportingModel = isImportingModel,
                        aiPrompt = aiPrompt,
                        aiResponse = aiResponse,
                        isAiLoading = isAiLoading,
                        onSelectProvider = { viewModel.selectAiProvider(it) },
                        onSelectModel = { viewModel.selectCodingModel(it) },
                        onPickLocalModel = { modelPickerLauncher.launch(arrayOf("*/*")) },
                        onPromptChange = { aiPrompt = it },
                        onAskAi = {
                            viewModel.askAi(aiPrompt)
                            aiPrompt = ""
                        }
                    )
                }

                3 -> {
                    RebuildAndSignTab(
                        isDecompiled = decompileState is DecompileUiState.Completed,
                        isModified = isModified,
                        buildState = buildState,
                        onGoToDecompile = { selectedTab = 0 },
                        onRebuildAndSave = triggerBuildExport,
                        onCancelBuild = { viewModel.cancelBuild() },
                        onOpenLogs = { selectedTab = 4 },
                        onReopenSuccessDialog = { viewModel.reopenBuildSuccessDialog() }
                    )
                }

                4 -> {
                    LogScreen(standalone = false)
                }
            }
        }
    }
}

@Composable
private fun RebuildAndSignTab(
    isDecompiled: Boolean,
    isModified: Boolean,
    buildState: BuildUiState,
    onGoToDecompile: () -> Unit,
    onRebuildAndSave: () -> Unit,
    onCancelBuild: () -> Unit,
    onOpenLogs: () -> Unit,
    onReopenSuccessDialog: () -> Unit
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Build,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp)
                    )
                    Column {
                        Text(
                            text = "Rebuild, Zipalign & Sign",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isModified) {
                                "Workspace has pending edits ready to compile."
                            } else {
                                "Packages decoded workspace into a signed APK."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                BuildStepLabel("01", "Rebuild decoded folder → unsigned APK (APKEditor-ng)")
                BuildStepLabel("02", "Zipalign entries (4B data / 4KB .so page boundary)")
                BuildStepLabel("03", "Sign via apksig (v1+v2+v3) with keystore.jks")
                BuildStepLabel("04", "Save to destination via SAF CreateDocument")
            }
        }

        if (!isDecompiled) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Decompile required before rebuilding",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Decompile the APK in the Files tab first so APKEditor-ng can rebuild from filesDir/apk_work/decoded/.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(onClick = onGoToDecompile, modifier = Modifier.fillMaxWidth()) {
                        Text("Go to Files Tab")
                    }
                }
            }
        } else {
            when (buildState) {
                is BuildUiState.Idle -> {
                    Button(
                        onClick = onRebuildAndSave,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("rebuild_apk_button"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Rebuild, Align & Save APK", style = MaterialTheme.typography.labelLarge)
                    }
                }

                is BuildUiState.Running -> {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("build_progress_card"),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = buildState.stage,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${buildState.progress}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (buildState.progress > 0) {
                                LinearProgressIndicator(
                                    progress = { buildState.progress / 100f },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                )
                            }
                            Text(
                                text = buildState.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                OutlinedButton(
                                    onClick = onCancelBuild,
                                    modifier = Modifier.testTag("cancel_build_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Cancel,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.cancel_operation))
                                }
                            }
                        }
                    }
                }

                is BuildUiState.Error -> {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("build_error_card"),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${buildState.stage} Failed",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                            Text(
                                text = buildState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onOpenLogs,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = stringResource(R.string.view_stack_trace_logs),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Button(onClick = onRebuildAndSave) {
                                    Text("Retry")
                                }
                            }
                        }
                    }
                }

                is BuildUiState.Completed -> {
                    val formattedSize = remember(buildState.fileSizeBytes) {
                        Formatter.formatShortFileSize(context, buildState.fileSizeBytes)
                    }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("build_completed_card"),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = "Last Build Succeeded",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "${buildState.fileName} ($formattedSize)",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VerifiedUser,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Zipaligned & signed with keystore.jks",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        openContainingFolder(context, buildState.savedUriString)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FolderOpen,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Open folder")
                                }
                                Button(
                                    onClick = {
                                        shareBuiltApk(
                                            context,
                                            buildState.signedApkPath,
                                            buildState.savedUriString,
                                            buildState.fileName
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Share")
                                }
                            }
                            TextButton(
                                onClick = onReopenSuccessDialog,
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Text("Show Details")
                            }
                        }
                    }

                    Button(
                        onClick = onRebuildAndSave,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("rebuild_again_apk_button"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Rebuild & Export Again")
                    }
                }
            }
        }
    }
}

@Composable
private fun BuildStepLabel(step: String, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
        ) {
            Text(
                text = step,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun DecompileAndFilesTab(
    decompileState: DecompileUiState,
    expandedFolders: Set<String>,
    searchQuery: String,
    isModified: Boolean,
    canUndo: Boolean,
    onSearchChange: (String) -> Unit,
    onDecompileClick: () -> Unit,
    onCancelDecompile: () -> Unit,
    onOpenEditSheet: () -> Unit,
    onUndoEdits: () -> Unit,
    onToggleFolder: (String) -> Unit,
    onCollapseAll: () -> Unit,
    onFileClick: (DecodedFileNode) -> Unit,
    onDeleteNode: (DecodedFileNode) -> Unit,
    onOpenLogs: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when (decompileState) {
            is DecompileUiState.Idle -> {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.decompile_card_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.decompile_card_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onDecompileClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("decompile_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(imageVector = Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.decompile_button),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            is DecompileUiState.Running -> {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("decompile_progress_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = decompileState.stage,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${decompileState.progress}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        if (decompileState.progress > 0) {
                            LinearProgressIndicator(
                                progress = { decompileState.progress / 100f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                            )
                        }

                        Text(
                            text = decompileState.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            OutlinedButton(
                                onClick = onCancelDecompile,
                                modifier = Modifier.testTag("cancel_decompile_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Cancel,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.cancel_operation))
                            }
                        }
                    }
                }
            }

            is DecompileUiState.Error -> {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("decompile_error_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Decompilation Failed",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        Text(
                            text = decompileState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onOpenLogs,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("view_error_logs_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.view_stack_trace_logs),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Button(
                                onClick = onDecompileClick,
                                modifier = Modifier.testTag("retry_decompile_button")
                            ) {
                                Text("Retry")
                            }
                        }
                    }
                }
            }

            is DecompileUiState.Completed -> {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Decoded Tree (${decompileState.fileTree.size} entries)",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                    if (isModified) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.2f)
                                        ) {
                                            Text(
                                                text = "MODIFIED",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.tertiary,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = decompileState.outputDir,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row {
                                IconButton(onClick = onCollapseAll) {
                                    Icon(
                                        imageVector = Icons.Rounded.UnfoldLess,
                                        contentDescription = "Collapse all folders"
                                    )
                                }
                                IconButton(
                                    onClick = onDecompileClick,
                                    modifier = Modifier.testTag("re_decompile_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = stringResource(R.string.re_decompile_button)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = onOpenEditSheet,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("files_tab_edit_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Quick Edit")
                            }

                            if (canUndo) {
                                OutlinedButton(
                                    onClick = onUndoEdits,
                                    modifier = Modifier.testTag("files_tab_undo_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Undo")
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    label = { Text("Filter decoded files...") },
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true
                )

                val visibleNodes = remember(decompileState.fileTree, expandedFolders, searchQuery) {
                    if (searchQuery.isNotBlank()) {
                        decompileState.fileTree.filter {
                            it.relativePath.contains(searchQuery, ignoreCase = true)
                        }
                    } else {
                        decompileState.fileTree.filter { node ->
                            isNodeVisible(node, expandedFolders)
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("decoded_file_tree_list"),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(
                        items = visibleNodes,
                        key = { it.relativePath }
                    ) { node ->
                        DecodedFileTreeRow(
                            node = node,
                            isExpanded = node.relativePath in expandedFolders,
                            showFullPath = searchQuery.isNotBlank(),
                            onClick = {
                                if (node.isDirectory) {
                                    onToggleFolder(node.relativePath)
                                } else {
                                    onFileClick(node)
                                }
                            },
                            onDeleteClick = { onDeleteNode(node) }
                        )
                    }
                }
            }
        }
    }
}

private fun isNodeVisible(node: DecodedFileNode, expandedFolders: Set<String>): Boolean {
    if (node.parentRelativePath.isEmpty()) return true
    var currentParent = node.parentRelativePath
    while (currentParent.isNotEmpty()) {
        if (currentParent !in expandedFolders) return false
        currentParent = currentParent.substringBeforeLast('/', "")
    }
    return true
}

@Composable
private fun DecodedFileTreeRow(
    node: DecodedFileNode,
    isExpanded: Boolean,
    showFullPath: Boolean,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val context = LocalContext.current
    val indentDp = if (showFullPath) 0.dp else (node.depth * 16).dp
    val fileSizeText = remember(node.size) {
        if (node.isDirectory) {
            "${node.childCount} items"
        } else {
            Formatter.formatShortFileSize(context, node.size)
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = indentDp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (node.isDirectory) {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
        } else {
            MaterialTheme.colorScheme.surface
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (node.isDirectory) {
                Icon(
                    imageVector = if (isExpanded) {
                        Icons.Rounded.KeyboardArrowDown
                    } else {
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = if (isExpanded) Icons.Rounded.FolderOpen else Icons.Rounded.Folder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Spacer(modifier = Modifier.width(22.dp))
                val ext = node.name.substringAfterLast('.', "").lowercase()
                val icon = when (ext) {
                    "xml", "smali", "json" -> Icons.Rounded.Code
                    "png", "jpg", "jpeg", "webp" -> Icons.Rounded.Image
                    else -> Icons.Rounded.Description
                }
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (showFullPath) node.relativePath else node.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (node.isDirectory) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            Text(
                text = fileSizeText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete ${node.name}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun AiAssistantTab(
    selectedProvider: AiProvider,
    selectedModel: CodingModelOption,
    isProviderConfigured: Boolean,
    localModelInfo: LocalModelInfo?,
    isImportingModel: Boolean,
    aiPrompt: String,
    aiResponse: String,
    isAiLoading: Boolean,
    onSelectProvider: (AiProvider) -> Unit,
    onSelectModel: (CodingModelOption) -> Unit,
    onPickLocalModel: () -> Unit,
    onPromptChange: (String) -> Unit,
    onAskAi: () -> Unit
) {
    val context = LocalContext.current
    var providerMenuExpanded by remember { mutableStateOf(false) }
    var modelMenuExpanded by remember { mutableStateOf(false) }
    val availableModels = remember(selectedProvider) {
        CodingModelCatalog.modelsFor(selectedProvider)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Multi-Engine AI Assistant",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = selectedProvider.badgeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        // Provider selector DropdownMenu
        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedCard(
                onClick = { providerMenuExpanded = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_provider_dropdown_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = when (selectedProvider) {
                            AiProvider.GEMINI -> Icons.Default.AutoAwesome
                            AiProvider.OPENROUTER -> Icons.Rounded.Code
                            AiProvider.GROQ -> Icons.Rounded.Speed
                            AiProvider.LOCAL_MEDIAPIPE -> Icons.Rounded.Memory
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "AI Provider",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = selectedProvider.displayName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = selectedProvider.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ArrowDropDown,
                        contentDescription = "Choose AI provider"
                    )
                }
            }

            DropdownMenu(
                expanded = providerMenuExpanded,
                onDismissRequest = { providerMenuExpanded = false },
                modifier = Modifier.fillMaxWidth(0.9f)
            ) {
                AiProvider.entries.forEach { provider ->
                    val isSelected = provider == selectedProvider
                    DropdownMenuItem(
                        modifier = Modifier.testTag("ai_provider_option_${provider.name.lowercase()}"),
                        leadingIcon = {
                            Icon(
                                imageVector = when (provider) {
                                    AiProvider.GEMINI -> Icons.Default.AutoAwesome
                                    AiProvider.OPENROUTER -> Icons.Rounded.Code
                                    AiProvider.GROQ -> Icons.Rounded.Speed
                                    AiProvider.LOCAL_MEDIAPIPE -> Icons.Rounded.Memory
                                },
                                contentDescription = null,
                                tint = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        },
                        text = {
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = provider.displayName,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            text = provider.badgeLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = provider.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        trailingIcon = {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected provider",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        onClick = {
                            providerMenuExpanded = false
                            onSelectProvider(provider)
                        }
                    )
                }
            }
        }

        // Coding model selector DropdownMenu for OpenRouter & Groq (includes Auto-Best)
        if (selectedProvider == AiProvider.OPENROUTER || selectedProvider == AiProvider.GROQ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedCard(
                    onClick = { modelMenuExpanded = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("coding_model_dropdown_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Coding Model",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.tertiaryContainer
                                ) {
                                    Text(
                                        text = selectedModel.badge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = selectedModel.displayName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = selectedModel.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ArrowDropDown,
                            contentDescription = "Choose coding model"
                        )
                    }
                }

                DropdownMenu(
                    expanded = modelMenuExpanded,
                    onDismissRequest = { modelMenuExpanded = false },
                    modifier = Modifier.fillMaxWidth(0.9f)
                ) {
                    availableModels.forEach { option ->
                        val isSelected = option.id == selectedModel.id
                        DropdownMenuItem(
                            modifier = Modifier.testTag(
                                "coding_model_option_${option.id.replace("/", "_")}"
                            ),
                            text = {
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = option.displayName,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (option.isAuto) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant
                                            }
                                        ) {
                                            Text(
                                                text = option.badge,
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = option.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            trailingIcon = {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected model",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            },
                            onClick = {
                                modelMenuExpanded = false
                                onSelectModel(option)
                            }
                        )
                    }
                }
            }
        }

        if (selectedProvider == AiProvider.LOCAL_MEDIAPIPE) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Memory,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = localModelInfo?.let {
                                    "${it.fileName} (${Formatter.formatShortFileSize(context, it.sizeBytes)})"
                                } ?: "No .task or .bin model imported",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "MediaPipe GenAI supports .task/.bin bundles. (.gguf requires native llama.cpp JNI .so)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onPickLocalModel,
                        enabled = !isImportingModel,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("load_local_model_button")
                    ) {
                        if (isImportingModel) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Importing model…")
                        } else {
                            Text(if (localModelInfo == null) "Load Model (.task / .bin)" else "Replace Local Model")
                        }
                    }
                }
            }
        } else if (!isProviderConfigured) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
            ) {
                Text(
                    text = "${selectedProvider.displayName} API key is missing. Configure " +
                        "${if (selectedProvider == AiProvider.GROQ) "GROQ_API_KEY" else "OPENROUTER_API_KEY"} " +
                        "in the AI Studio Secrets panel or local .env.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        OutlinedTextField(
            value = aiPrompt,
            onValueChange = onPromptChange,
            label = { Text("Ask ${selectedProvider.displayName} about manifest, smali, or resources…") },
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = onAskAi,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ask_ai_button"),
            enabled = !isAiLoading && aiPrompt.isNotBlank()
        ) {
            if (isAiLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
            } else {
                Text("Ask ${selectedProvider.displayName}")
            }
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "AI Response (${selectedProvider.displayName} • ${selectedModel.displayName}):",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = aiResponse.ifEmpty { "AI suggestions will appear here..." },
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun StatelessModCard(
    entry: ModApplicability,
    isBusy: Boolean,
    onApply: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("stateless_mod_card_${entry.mod.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (entry.isApplicable) {
                MaterialTheme.colorScheme.surfaceVariant
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = entry.mod.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (entry.isApplicable) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    ) {
                        Text(
                            text = if (entry.isApplicable) "Ready" else "N/A",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (entry.isApplicable) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = entry.mod.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            FilledTonalButton(
                onClick = onApply,
                enabled = entry.isApplicable && !isBusy,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("apply_mod_${entry.mod.id}")
            ) {
                Text("Apply")
            }
        }
    }
}
