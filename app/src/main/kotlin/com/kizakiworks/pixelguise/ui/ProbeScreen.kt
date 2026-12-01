package com.kizakiworks.pixelguise.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kizakiworks.pixelguise.ui.components.CrispCard
import com.kizakiworks.pixelguise.ui.components.SectionOverline
import com.kizakiworks.pixelguise.ui.components.StatusTag
import com.kizakiworks.pixelguise.ui.i18n.S
import com.kizakiworks.pixelguise.ui.theme.PixelGuiseThemeTokens
import com.kizakiworks.pixelguise.core.probe.ProbeAggregatedEntry
import com.kizakiworks.pixelguise.core.probe.ProbeKind

@Composable
fun ProbeScreen(
    state: MainUiState,
    onToggleDebugLogging: (Boolean) -> Unit,
    onToggleCaptureStack: (Boolean) -> Unit,
    onImportText: (String) -> Unit,
    onImportViaRoot: () -> Unit,
    onSelectKind: (ProbeKind?) -> Unit,
    onQueryChange: (String) -> Unit,
    onAddToCatalogDraft: (String) -> Unit,
    onBuildCatalogDraftJson: () -> String,
    onBuildIssueReport: () -> String,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    val ext = PixelGuiseThemeTokens.extended
    val s = S
    var showPasteDialog by remember { mutableStateOf(false) }
    var pasteText by remember { mutableStateOf("") }

    val knownCatalog = remember(state.catalog) { state.catalog?.featureNames().orEmpty() }
    val errorCount = remember(state.probeEntries) {
        state.probeEntries.count { it.kind == ProbeKind.HOOK_FAILED }
    }
    val filtered = remember(state.probeEntries, state.selectedProbeKind, state.probeFilterQuery) {
        val q = state.probeFilterQuery.trim().lowercase()
        state.probeEntries.filter { entry ->
            val kindOk = state.selectedProbeKind == null || entry.kind == state.selectedProbeKind
            val queryOk = q.isEmpty() ||
                entry.key.lowercase().contains(q) ||
                entry.original.orEmpty().lowercase().contains(q) ||
                entry.returned.orEmpty().lowercase().contains(q)
            kindOk && queryOk
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = pageBottomPadding()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Diagnostics & User Bug Report Export
        item(key = "debug_controls") {
            CrispCard(modifier = Modifier.fillMaxWidth()) {
                SectionOverline(
                    title = s.sectionDiagnostics,
                    modifier = Modifier.fillMaxWidth(),
                    trailing = if (errorCount > 0) "$errorCount ${s.debugErrorsSuffix}" else s.debugReady,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(s.enableDebugTitle, style = MaterialTheme.typography.titleSmall)
                        Text(
                            s.enableDebugDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.inkMuted,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = state.config.debugLogging,
                        onCheckedChange = onToggleDebugLogging,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ext.onAccent,
                            checkedTrackColor = ext.accent,
                        ),
                    )
                }

                HorizontalDivider(color = ext.hairline)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(s.captureStackTitle, style = MaterialTheme.typography.titleSmall)
                        Text(
                            s.captureStackDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.inkMuted,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = state.config.captureStack,
                        enabled = state.config.debugLogging,
                        onCheckedChange = onToggleCaptureStack,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ext.onAccent,
                            checkedTrackColor = ext.accent,
                        ),
                    )
                }

                HorizontalDivider(color = ext.hairline)

                Button(
                    onClick = {
                        val report = onBuildIssueReport()
                        copyToClipboard(context, "PixelGuise Bug Report", report)
                        onNotify(s.copiedIssueReport)
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.inkPrimary,
                        contentColor = ext.cardSurface,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.BugReport, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(s.copyIssueReport)
                }
            }
        }

        // 2. Clues & Logs Workbench
        item(key = "log_tools") {
            CrispCard(modifier = Modifier.fillMaxWidth()) {
                SectionOverline(
                    title = s.sectionLogs,
                    modifier = Modifier.fillMaxWidth(),
                    trailing = "${state.probeBatches.size} BATCH · ${state.probeEntries.size} ITEMS",
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { showPasteDialog = true },
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(s.pasteLog)
                    }
                    OutlinedButton(
                        onClick = onImportViaRoot,
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(s.rootReadJsonl)
                    }
                    if (state.catalogDraftFeatures.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                copyToClipboard(context, "PixelGuise Catalog Draft", onBuildCatalogDraftJson())
                                onNotify(s.copiedCatalogDraft)
                            },
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text("${s.draftPrefix}${state.catalogDraftFeatures.size}")
                        }
                    }
                }

                OutlinedTextField(
                    value = state.probeFilterQuery,
                    onValueChange = onQueryChange,
                    placeholder = {
                        Text(
                            text = s.searchPlaceholder,
                            maxLines = 1,
                            style = MaterialTheme.typography.bodyMedium,
                            color = ext.inkMuted,
                        )
                    },
                    textStyle = MaterialTheme.typography.bodyMedium,
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = ext.inkMuted) },
                    trailingIcon = {
                        if (state.probeFilterQuery.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(Icons.Rounded.Clear, contentDescription = s.clearSearchDesc)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val chipColors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ext.inkPrimary,
                        selectedLabelColor = ext.cardSurface,
                    )
                    FilterChip(
                        selected = state.selectedProbeKind == ProbeKind.HOOK_FAILED,
                        onClick = {
                            onSelectKind(if (state.selectedProbeKind == ProbeKind.HOOK_FAILED) null else ProbeKind.HOOK_FAILED)
                        },
                        label = { Text("${s.filterErrorClues} $errorCount") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ext.statusError,
                            selectedLabelColor = Color.White,
                        ),
                    )
                    FilterChip(
                        selected = state.probeFilterQuery.equals("PIXEL", ignoreCase = true),
                        onClick = {
                            onQueryChange(if (state.probeFilterQuery.equals("PIXEL", ignoreCase = true)) "" else "PIXEL")
                        },
                        label = { Text("PIXEL") },
                        colors = chipColors,
                    )
                    FilterChip(
                        selected = state.selectedProbeKind == null,
                        onClick = { onSelectKind(null) },
                        label = { Text("${s.filterAll} ${state.probeEntries.size}") },
                        colors = chipColors,
                    )
                    ProbeKind.entries.filter { it != ProbeKind.HOOK_FAILED }.forEach { kind ->
                        val count = state.probeEntries.count { it.kind == kind }
                        FilterChip(
                            selected = state.selectedProbeKind == kind,
                            onClick = { onSelectKind(kind) },
                            label = { Text("${kind.name} $count") },
                            colors = chipColors,
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item(key = "empty") {
                CrispCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = s.noLogsTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = ext.inkSecondary,
                    )
                    Text(
                        text = s.noLogsDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.inkMuted,
                    )
                }
            }
        } else {
            items(filtered, key = { "${it.kind}:${it.key}" }) { entry ->
                ProbeEntryRow(
                    entry = entry,
                    isKnownFeature = entry.key in knownCatalog,
                    onAddToCatalogDraft = { onAddToCatalogDraft(entry.key) },
                )
            }
        }
    }

    if (showPasteDialog) {
        AlertDialog(
            onDismissRequest = { showPasteDialog = false },
            title = { Text(s.pasteDialogTitle) },
            text = {
                OutlinedTextField(
                    value = pasteText,
                    onValueChange = { pasteText = it },
                    textStyle = PixelGuiseThemeTokens.monoStyle,
                    minLines = 6,
                    maxLines = 12,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onImportText(pasteText)
                        showPasteDialog = false
                    },
                ) {
                    Text(s.parseImport)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPasteDialog = false }) {
                    Text(s.cancel)
                }
            },
        )
    }
}

@Composable
private fun ProbeEntryRow(
    entry: ProbeAggregatedEntry,
    isKnownFeature: Boolean,
    onAddToCatalogDraft: () -> Unit,
) {
    val ext = PixelGuiseThemeTokens.extended
    val s = S
    val isError = entry.kind == ProbeKind.HOOK_FAILED
    val accent: Color = when (entry.kind) {
        ProbeKind.FEATURE -> ext.accent
        ProbeKind.SYSPROP -> ext.inkSecondary
        ProbeKind.BUILD_SNAPSHOT -> ext.statusOk
        ProbeKind.HOOK_FAILED -> ext.statusError
        ProbeKind.MODULE_LOADED -> ext.statusWarn
    }
    val wasModified = entry.original != entry.returned

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = ext.cardSurface,
        border = BorderStroke(
            width = 1.dp,
            color = when {
                isError -> ext.statusError.copy(alpha = 0.55f)
                wasModified -> ext.accent.copy(alpha = 0.45f)
                else -> ext.hairline
            },
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(if (wasModified && !isError) ext.accent else accent),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusTag(
                        text = entry.kind.name,
                        containerColor = if (isError) ext.statusErrorSoft else ext.subtleSurface,
                        contentColor = accent,
                        monospace = true,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (wasModified && !isError) {
                            StatusTag(
                                text = "OVERRIDDEN",
                                containerColor = ext.accentSoft,
                                contentColor = ext.accent,
                                monospace = true,
                            )
                        }
                        Text(
                            text = "×${entry.count}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.inkMuted,
                        )
                    }
                }

                Text(
                    text = entry.key,
                    style = PixelGuiseThemeTokens.monoStyle.copy(fontWeight = FontWeight.SemiBold),
                    color = ext.inkPrimary,
                )

                Text(
                    text = if (isError) {
                        entry.returned ?: "unknown error"
                    } else {
                        "${entry.original ?: "null"}  →  ${entry.returned ?: "null"}"
                    },
                    style = PixelGuiseThemeTokens.monoStyle,
                    color = when {
                        isError -> ext.statusError
                        wasModified -> ext.accent
                        else -> ext.inkMuted
                    },
                )

                entry.caller?.let { caller ->
                    Text(
                        text = caller,
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.inkMuted,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(ext.subtleSurface)
                            .padding(8.dp),
                    )
                }

                if (entry.kind == ProbeKind.FEATURE && !isKnownFeature) {
                    TextButton(
                        onClick = onAddToCatalogDraft,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.addToCatalogDraft)
                    }
                }
            }
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}
