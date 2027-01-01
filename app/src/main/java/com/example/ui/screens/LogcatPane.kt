package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material.icons.rounded.WrapText
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.db.SavedFilterEntity
import com.example.data.logcat.LogEntry
import com.example.data.logcat.LogLevel
import com.example.ui.components.MonoBadge
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.logLevelColor
import com.example.ui.viewmodel.LogcatFilterState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogcatPane(
    logs: List<LogEntry>,
    logCounts: Map<LogLevel, Int>,
    filterState: LogcatFilterState,
    savedFilters: List<SavedFilterEntity>,
    selectedEntry: LogEntry?,
    isDarkTheme: Boolean,
    onQueryChange: (String) -> Unit,
    onMinLevelChange: (LogLevel) -> Unit,
    onToggleRegex: () -> Unit,
    onTogglePause: () -> Unit,
    onToggleAutoScroll: () -> Unit,
    onToggleWrapLines: () -> Unit,
    onClearLogs: () -> Unit,
    onEmitTestLog: (LogLevel, String, String) -> Unit,
    onSaveFilter: (String) -> Unit,
    onApplySavedFilter: (SavedFilterEntity) -> Unit,
    onDeleteSavedFilter: (Int) -> Unit,
    onSelectEntry: (LogEntry?) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var showEmitDialog by remember { mutableStateOf(false) }

    LaunchedEffect(logs.size, filterState.autoScroll, filterState.isPaused) {
        if (filterState.autoScroll && !filterState.isPaused && logs.isNotEmpty()) {
            listState.scrollToItem(logs.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Search + Regex + Save Filter row
        OutlinedTextField(
            value = filterState.query,
            onValueChange = onQueryChange,
            placeholder = {
                Text(
                    text = if (filterState.isRegex) "Filter regex (e.g. DroidDock|Error)" else "Search tag, message, or PID...",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
            },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (filterState.query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search", modifier = Modifier.size(16.dp))
                        }
                    }
                    FilterChip(
                        selected = filterState.isRegex,
                        onClick = onToggleRegex,
                        label = {
                            Text(".*", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                        },
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .testTag("logcat_regex_toggle")
                    )
                }
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("logcat_search_input")
        )

        // Severity level chips with live counts
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                LogLevel.VERBOSE,
                LogLevel.DEBUG,
                LogLevel.INFO,
                LogLevel.WARN,
                LogLevel.ERROR
            ).forEach { level ->
                val count = logCounts[level] ?: 0
                val tint = logLevelColor(level, isDarkTheme)
                FilterChip(
                    selected = filterState.minLevel == level,
                    onClick = { onMinLevelChange(level) },
                    label = {
                        Text(
                            text = "${level.code}+ ($count)",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = if (filterState.minLevel == level) tint else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    modifier = Modifier.testTag("logcat_level_${level.code.lowercase()}")
                )
            }
        }

        // Saved filter presets row (when present)
        if (savedFilters.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                savedFilters.forEach { preset ->
                    InputChip(
                        selected = filterState.query == preset.query &&
                            filterState.minLevel.code == preset.minLevel,
                        onClick = { onApplySavedFilter(preset) },
                        label = {
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { onDeleteSavedFilter(preset.id) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Delete preset",
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    )
                }
            }
        }

        // Action toolbar
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onTogglePause,
                    modifier = Modifier.testTag("logcat_pause_btn")
                ) {
                    Icon(
                        if (filterState.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = if (filterState.isPaused) {
                            stringResource(R.string.action_resume_logs)
                        } else {
                            stringResource(R.string.action_pause_logs)
                        },
                        tint = if (filterState.isPaused) MaterialTheme.colorScheme.tertiary
                        else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onToggleAutoScroll,
                    modifier = Modifier.testTag("logcat_autoscroll_btn")
                ) {
                    Icon(
                        Icons.Rounded.VerticalAlignBottom,
                        contentDescription = "Toggle auto-scroll",
                        tint = if (filterState.autoScroll) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onToggleWrapLines,
                    modifier = Modifier.testTag("logcat_wrap_btn")
                ) {
                    Icon(
                        Icons.Rounded.WrapText,
                        contentDescription = "Toggle line wrapping",
                        tint = if (filterState.wrapLines) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = { onSaveFilter(filterState.query.ifBlank { "${filterState.minLevel.label}+" }) },
                    modifier = Modifier.testTag("logcat_save_filter_btn")
                ) {
                    Icon(
                        Icons.Rounded.BookmarkAdd,
                        contentDescription = "Save current filter",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = { showEmitDialog = true },
                    modifier = Modifier.testTag("logcat_emit_btn")
                ) {
                    Icon(
                        Icons.Rounded.BugReport,
                        contentDescription = stringResource(R.string.action_emit_log),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = {
                        val exportText = logs.takeLast(250).joinToString("\n") { it.raw }
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "DroidDock Logcat Export")
                            putExtra(Intent.EXTRA_TEXT, exportText.ifBlank { "No log entries captured." })
                        }
                        context.startActivity(Intent.createChooser(intent, "Share Logcat"))
                    },
                    modifier = Modifier.testTag("logcat_share_btn")
                ) {
                    Icon(
                        Icons.Rounded.Share,
                        contentDescription = stringResource(R.string.action_share_logs),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onClearLogs,
                    modifier = Modifier.testTag("logcat_clear_btn")
                ) {
                    Icon(
                        Icons.Rounded.DeleteSweep,
                        contentDescription = stringResource(R.string.action_clear_logs),
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(4.dp))
                MonoBadge(
                    text = if (filterState.isPaused) "PAUSED • ${logs.size}" else "LIVE • ${logs.size}",
                    contentColor = if (filterState.isPaused) MaterialTheme.colorScheme.tertiary
                    else MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
            }
        }

        // Terminal Logcat Stream Container
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
        ) {
            if (logs.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.BugReport,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = "No matching log entries",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Tap the bug icon to emit a real Logcat line or adjust filters.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(vertical = 6.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(logs, key = { it.id }) { entry ->
                        LogcatRowItem(
                            entry = entry,
                            wrapLines = filterState.wrapLines,
                            isDarkTheme = isDarkTheme,
                            onClick = { onSelectEntry(entry) }
                        )
                    }
                }
            }
        }
    }

    if (showEmitDialog) {
        EmitTestLogDialog(
            onDismiss = { showEmitDialog = false },
            onEmit = { level, tag, message ->
                onEmitTestLog(level, tag, message)
                showEmitDialog = false
                onNotify("Emitted Log.${level.code.lowercase()}($tag)")
            }
        )
    }

    selectedEntry?.let { entry ->
        ModalBottomSheet(onDismissRequest = { onSelectEntry(null) }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = entry.tag,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        color = logLevelColor(entry.level, isDarkTheme)
                    )
                    MonoBadge(
                        text = entry.level.label.uppercase(),
                        contentColor = logLevelColor(entry.level, isDarkTheme)
                    )
                }
                Text(
                    text = "Time: ${entry.timestamp}  •  PID: ${entry.pid}  •  TID: ${entry.tid}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                ) {
                    Text(
                        text = entry.message,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            copyToClipboard(context, "Logcat entry", entry.raw)
                            onNotify("Copied log entry")
                            onSelectEntry(null)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy Line")
                    }
                    TextButton(
                        onClick = {
                            val cmd = "adb logcat -s ${entry.tag}:*"
                            copyToClipboard(context, "adb logcat tag", cmd)
                            onNotify("Copied: $cmd")
                            onSelectEntry(null)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Copy adb -s tag")
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun LogcatRowItem(
    entry: LogEntry,
    wrapLines: Boolean,
    isDarkTheme: Boolean,
    onClick: () -> Unit
) {
    val levelColor = logLevelColor(entry.level, isDarkTheme)
    val shortTime = if (entry.timestamp.length >= 12) entry.timestamp.substringAfter(" ") else entry.timestamp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = shortTime,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Box(
            modifier = Modifier
                .width(18.dp)
                .background(levelColor.copy(alpha = 0.16f), RoundedCornerShape(4.dp))
                .padding(vertical = 1.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = entry.level.code,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = levelColor
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${entry.tag}: ${entry.message}",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                color = if (entry.level.priority >= LogLevel.WARN.priority) levelColor
                else MaterialTheme.colorScheme.onSurface,
                maxLines = if (wrapLines) Int.MAX_VALUE else 1,
                overflow = if (wrapLines) TextOverflow.Clip else TextOverflow.Ellipsis
            )
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
}

@Composable
private fun EmitTestLogDialog(
    onDismiss: () -> Unit,
    onEmit: (LogLevel, String, String) -> Unit
) {
    var selectedLevel by remember { mutableStateOf(LogLevel.INFO) }
    var tagText by remember { mutableStateOf("DroidDock.Test") }
    var messageText by remember { mutableStateOf("Layout inflation completed in 14ms") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Emit Real Logcat Entry") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        LogLevel.VERBOSE,
                        LogLevel.DEBUG,
                        LogLevel.INFO,
                        LogLevel.WARN,
                        LogLevel.ERROR
                    ).forEach { lvl ->
                        FilterChip(
                            selected = selectedLevel == lvl,
                            onClick = { selectedLevel = lvl },
                            label = { Text(lvl.code) }
                        )
                    }
                }
                OutlinedTextField(
                    value = tagText,
                    onValueChange = { tagText = it },
                    label = { Text("Tag") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = messageText,
                    onValueChange = { messageText = it },
                    label = { Text("Message") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onEmit(selectedLevel, tagText, messageText) },
                modifier = Modifier.testTag("emit_log_confirm_btn")
            ) {
                Text("Emit")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
