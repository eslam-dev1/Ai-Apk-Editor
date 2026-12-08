package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AppRegistration
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Numbers
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import com.example.domain.model.DecodedFileNode

private enum class QuickEditAction(
    val title: String,
    val icon: ImageVector
) {
    APP_NAME("App Name", Icons.Rounded.DriveFileRenameOutline),
    VERSION("Version", Icons.Rounded.Numbers),
    ICON("App Icon", Icons.Rounded.Image),
    STRING("strings.xml", Icons.Rounded.Translate),
    REMOVE("Remove File", Icons.Rounded.DeleteOutline)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditBottomSheet(
    currentAppName: String,
    currentVersionName: String,
    currentVersionCode: String,
    stringEntries: List<Pair<String, String>>,
    decodedNodes: List<DecodedFileNode>,
    initialRemovePath: String = "",
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onChangeAppName: (String) -> Unit,
    onChangeVersion: (String, String) -> Unit,
    onReplaceIcon: (Uri) -> Unit,
    onEditString: (String, String) -> Unit,
    onRemoveFile: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedActionIndex by remember {
        mutableIntStateOf(if (initialRemovePath.isNotBlank()) QuickEditAction.REMOVE.ordinal else 0)
    }
    val selectedAction = QuickEditAction.entries[selectedActionIndex]

    var appNameInput by remember(currentAppName) { mutableStateOf(currentAppName) }
    var versionNameInput by remember(currentVersionName) { mutableStateOf(currentVersionName) }
    var versionCodeInput by remember(currentVersionCode) { mutableStateOf(currentVersionCode) }
    var pickedIconUri by remember { mutableStateOf<Uri?>(null) }
    var stringKeyInput by remember {
        mutableStateOf(stringEntries.firstOrNull()?.first ?: "app_name")
    }
    var stringValueInput by remember {
        mutableStateOf(stringEntries.firstOrNull()?.second ?: currentAppName)
    }
    var removePathInput by remember(initialRemovePath) { mutableStateOf(initialRemovePath) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            pickedIconUri = uri
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AppRegistration,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "Quick Edit Decoded APK",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "First edit automatically backs up decoded/ for undo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (isBusy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            // 5 Quick Edit action selector chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickEditAction.entries.forEachIndexed { idx, action ->
                    FilterChip(
                        selected = selectedActionIndex == idx,
                        onClick = { selectedActionIndex = idx },
                        label = { Text(action.title) },
                        leadingIcon = {
                            Icon(
                                imageVector = action.icon,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.testTag("edit_action_chip_${action.name.lowercase()}")
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

            when (selectedAction) {
                QuickEditAction.APP_NAME -> {
                    Text(
                        text = "Updates <application android:label> in AndroidManifest.xml and app_name in strings.xml.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = appNameInput,
                        onValueChange = { appNameInput = it },
                        label = { Text("New App Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_app_name_input")
                    )
                    Button(
                        onClick = {
                            onChangeAppName(appNameInput)
                            onDismiss()
                        },
                        enabled = !isBusy && appNameInput.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("apply_app_name_button")
                    ) {
                        Text("Apply App Name")
                    }
                }

                QuickEditAction.VERSION -> {
                    Text(
                        text = "Updates android:versionName and android:versionCode in AndroidManifest.xml.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = versionNameInput,
                        onValueChange = { versionNameInput = it },
                        label = { Text("Version Name (e.g. 2.1.0)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_version_name_input")
                    )
                    OutlinedTextField(
                        value = versionCodeInput,
                        onValueChange = { versionCodeInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Version Code (e.g. 42)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_version_code_input")
                    )
                    Button(
                        onClick = {
                            onChangeVersion(versionNameInput, versionCodeInput)
                            onDismiss()
                        },
                        enabled = !isBusy && versionNameInput.isNotBlank() && versionCodeInput.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("apply_version_button")
                    ) {
                        Text("Apply Version")
                    }
                }

                QuickEditAction.ICON -> {
                    Text(
                        text = "Replaces all mipmap-*/ic_launcher icons (resized per density) and adaptive icon XML foreground if present.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.size(64.dp)
                            ) {
                                if (pickedIconUri != null) {
                                    Image(
                                        painter = rememberAsyncImagePainter(pickedIconUri),
                                        contentDescription = "Selected icon preview",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                } else {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Image,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    imagePickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("pick_icon_image_button")
                            ) {
                                Text(if (pickedIconUri == null) "Choose Image" else "Change Image")
                            }
                        }
                    }

                    Button(
                        onClick = {
                            pickedIconUri?.let { uri ->
                                onReplaceIcon(uri)
                                onDismiss()
                            }
                        },
                        enabled = !isBusy && pickedIconUri != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("apply_icon_button")
                    ) {
                        Text("Replace App Icon")
                    }
                }

                QuickEditAction.STRING -> {
                    Text(
                        text = "Modify an existing <string> or add a new entry inside res/values/strings.xml.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (stringEntries.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            stringEntries.take(15).forEach { (k, v) ->
                                FilterChip(
                                    selected = stringKeyInput == k,
                                    onClick = {
                                        stringKeyInput = k
                                        stringValueInput = v
                                    },
                                    label = {
                                        Text(
                                            text = k,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = stringKeyInput,
                        onValueChange = { stringKeyInput = it },
                        label = { Text("String Key (name)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_string_key_input")
                    )
                    OutlinedTextField(
                        value = stringValueInput,
                        onValueChange = { stringValueInput = it },
                        label = { Text("String Value") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_string_value_input")
                    )
                    Button(
                        onClick = {
                            onEditString(stringKeyInput, stringValueInput)
                            onDismiss()
                        },
                        enabled = !isBusy && stringKeyInput.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("apply_string_button")
                    ) {
                        Text("Save String Entry")
                    }
                }

                QuickEditAction.REMOVE -> {
                    Text(
                        text = "Delete a file or directory inside the decoded APK workspace.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (decodedNodes.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            decodedNodes.take(12).forEach { node ->
                                FilterChip(
                                    selected = removePathInput == node.relativePath,
                                    onClick = { removePathInput = node.relativePath },
                                    label = {
                                        Text(
                                            text = node.relativePath,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = removePathInput,
                        onValueChange = { removePathInput = it },
                        label = { Text("Relative Path (e.g. assets/ads or res/raw/sample.txt)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("remove_path_input")
                    )
                    Button(
                        onClick = {
                            onRemoveFile(removePathInput)
                            onDismiss()
                        },
                        enabled = !isBusy && removePathInput.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("apply_remove_button")
                    ) {
                        Icon(imageVector = Icons.Rounded.DeleteOutline, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Delete From Decoded Tree")
                    }
                }
            }
        }
    }
}
