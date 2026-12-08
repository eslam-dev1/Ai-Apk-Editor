package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.data.model.LogItem
import com.example.data.model.LogLevel
import com.example.viewmodel.LogViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogScreen(
    logViewModel: LogViewModel = viewModel(),
    standalone: Boolean = true,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val filteredLogs by logViewModel.filteredLogs.collectAsStateWithLifecycle()
    val selectedLevel by logViewModel.selectedLevel.collectAsStateWithLifecycle()
    val autoScrollEnabled by logViewModel.autoScrollEnabled.collectAsStateWithLifecycle()
    val fileLoggingEnabled by logViewModel.fileLoggingEnabled.collectAsStateWithLifecycle()

    val copyLogsToClipboard = {
        val text = logViewModel.getClipboardText()
        if (text.isBlank()) {
            Toast.makeText(context, "No logs to copy.", Toast.LENGTH_SHORT).show()
        } else {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("AI APK Editor Logs", text))
            Toast.makeText(context, context.getString(R.string.logs_copied_toast), Toast.LENGTH_SHORT).show()
        }
    }

    if (standalone) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Terminal,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.logs_screen_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    },
                    navigationIcon = {
                        if (onBack != null) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("logs_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back"
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = copyLogsToClipboard,
                            modifier = Modifier.testTag("copy_logs_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = stringResource(R.string.copy_logs)
                            )
                        }
                        IconButton(
                            onClick = { logViewModel.clearLogs() },
                            modifier = Modifier.testTag("clear_logs_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = stringResource(R.string.clear_logs)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
            }
        ) { innerPadding ->
            LogScreenContent(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp),
                logs = filteredLogs,
                selectedLevel = selectedLevel,
                autoScrollEnabled = autoScrollEnabled,
                fileLoggingEnabled = fileLoggingEnabled,
                logFilePath = logViewModel.getLogFilePath(),
                showInlineActions = false,
                onSelectLevel = { logViewModel.setLevelFilter(it) },
                onToggleAutoScroll = { logViewModel.toggleAutoScroll() },
                onToggleFileLogging = { logViewModel.toggleFileLogging() },
                onCopyLogs = copyLogsToClipboard,
                onClearLogs = { logViewModel.clearLogs() }
            )
        }
    } else {
        LogScreenContent(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            logs = filteredLogs,
            selectedLevel = selectedLevel,
            autoScrollEnabled = autoScrollEnabled,
            fileLoggingEnabled = fileLoggingEnabled,
            logFilePath = logViewModel.getLogFilePath(),
            showInlineActions = true,
            onSelectLevel = { logViewModel.setLevelFilter(it) },
            onToggleAutoScroll = { logViewModel.toggleAutoScroll() },
            onToggleFileLogging = { logViewModel.toggleFileLogging() },
            onCopyLogs = copyLogsToClipboard,
            onClearLogs = { logViewModel.clearLogs() }
        )
    }
}

@Composable
private fun LogScreenContent(
    modifier: Modifier,
    logs: List<LogItem>,
    selectedLevel: LogLevel?,
    autoScrollEnabled: Boolean,
    fileLoggingEnabled: Boolean,
    logFilePath: String?,
    showInlineActions: Boolean,
    onSelectLevel: (LogLevel?) -> Unit,
    onToggleAutoScroll: () -> Unit,
    onToggleFileLogging: () -> Unit,
    onCopyLogs: () -> Unit,
    onClearLogs: () -> Unit
) {
    val listState = rememberLazyListState()

    LaunchedEffect(logs.size, autoScrollEnabled) {
        if (autoScrollEnabled && logs.isNotEmpty()) {
            listState.animateScrollToItem(logs.lastIndex)
        }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Live Operation Terminal (${logs.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (!logFilePath.isNullOrBlank() && fileLoggingEnabled) {
                    Text(
                        text = logFilePath,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (showInlineActions) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onCopyLogs,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("copy_logs_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = stringResource(R.string.copy_logs)
                        )
                    }
                    TextButton(
                        onClick = onClearLogs,
                        modifier = Modifier.testTag("clear_logs_button")
                    ) {
                        Text(stringResource(R.string.clear_logs))
                    }
                }
            }
        }

        // Level Filters & Utility Toggles
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = selectedLevel == null,
                onClick = { onSelectLevel(null) },
                label = { Text("All") }
            )
            FilterChip(
                selected = selectedLevel == LogLevel.INFO,
                onClick = {
                    onSelectLevel(if (selectedLevel == LogLevel.INFO) null else LogLevel.INFO)
                },
                label = { Text("Info") }
            )
            FilterChip(
                selected = selectedLevel == LogLevel.WARN,
                onClick = {
                    onSelectLevel(if (selectedLevel == LogLevel.WARN) null else LogLevel.WARN)
                },
                label = { Text("Warn") }
            )
            FilterChip(
                selected = selectedLevel == LogLevel.ERROR,
                onClick = {
                    onSelectLevel(if (selectedLevel == LogLevel.ERROR) null else LogLevel.ERROR)
                },
                label = { Text("Error") }
            )
            FilterChip(
                selected = autoScrollEnabled,
                onClick = onToggleAutoScroll,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.VerticalAlignBottom,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text(stringResource(R.string.auto_scroll_label)) }
            )
            FilterChip(
                selected = fileLoggingEnabled,
                onClick = onToggleFileLogging,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.SaveAlt,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text(stringResource(R.string.file_logging_label)) }
            )
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .testTag("log_terminal_card"),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF090E1A))
        ) {
            if (logs.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No matching operation logs yet.",
                        color = Color(0xFF94A3B8),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
                        .testTag("log_entries_list"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(logs, key = { it.id }) { log ->
                        LogEntryRow(log = log)
                    }
                }
            }
        }
    }
}

@Composable
private fun LogEntryRow(log: LogItem) {
    var expanded by remember(log.id) { mutableStateOf(log.level == LogLevel.ERROR) }

    val levelColor = when (log.level) {
        LogLevel.SUCCESS -> Color(0xFF34D399)
        LogLevel.ERROR -> Color(0xFFF87171)
        LogLevel.WARN -> Color(0xFFFBBF24)
        LogLevel.INFO -> Color(0xFF22D3EE)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (!log.detail.isNullOrBlank()) {
                    Modifier.clickable { expanded = !expanded }
                } else {
                    Modifier
                }
            )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = levelColor.copy(alpha = 0.16f)
            ) {
                Text(
                    text = log.level.name,
                    color = levelColor,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }

            Text(
                text = "[${log.timestamp}] ${log.message}",
                color = levelColor,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                modifier = Modifier.weight(1f)
            )

            if (!log.detail.isNullOrBlank()) {
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = "Toggle stack trace",
                    tint = Color(0xFF94A3B8),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        AnimatedVisibility(visible = expanded && !log.detail.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFF111827),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
            ) {
                Text(
                    text = log.detail.orEmpty(),
                    color = Color(0xFFE2E8F0),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    modifier = Modifier
                        .padding(10.dp)
                        .horizontalScroll(rememberScrollState())
                )
            }
        }

        HorizontalDivider(
            color = Color.White.copy(alpha = 0.06f),
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}
