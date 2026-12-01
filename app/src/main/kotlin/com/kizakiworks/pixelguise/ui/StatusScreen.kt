package com.kizakiworks.pixelguise.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.net.toUri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kizakiworks.pixelguise.BuildConfig
import com.kizakiworks.pixelguise.R
import com.kizakiworks.pixelguise.service.RootManagers
import com.kizakiworks.pixelguise.ui.components.CrispCard
import com.kizakiworks.pixelguise.ui.components.SectionOverline
import com.kizakiworks.pixelguise.ui.components.StatusTag
import com.kizakiworks.pixelguise.ui.i18n.AppLanguage
import com.kizakiworks.pixelguise.ui.i18n.AppStrings
import com.kizakiworks.pixelguise.ui.i18n.S
import com.kizakiworks.pixelguise.ui.theme.PixelGuiseThemeTokens
import com.kizakiworks.pixelguise.core.profile.ConfigKeys
import com.kizakiworks.pixelguise.core.profile.DeviceProfile

private const val URL_GITHUB_REPO = "https://github.com/kizaki-R/PixelGuise"
private const val URL_GITHUB_RELEASES = "https://github.com/kizaki-R/PixelGuise/releases"
private const val URL_AUTHOR_PROFILE = "https://github.com/kizaki-R"

@Composable
fun StatusScreen(
    state: MainUiState,
    onOpenDebug: () -> Unit,
    onOpenFramework: () -> Unit,
    onToggleSpoof: (Boolean) -> Unit,
    onSelectProfile: (DeviceProfile) -> Unit,
    onImportProfilesJson: (String) -> String?,
    onExportProfilesJson: () -> String,
    onNotify: (String) -> Unit,
    onRequestScope: () -> Unit,
    onForceStopPhotos: (openRootManager: () -> Boolean) -> Unit,
) {
    val context = LocalContext.current
    val ext = PixelGuiseThemeTokens.extended
    val s = S
    val activeProfile = state.profiles.firstOrNull { it.id == state.config.profileId }
        ?: state.profiles.firstOrNull()

    var dropdownExpanded by remember { mutableStateOf(false) }
    var detailsExpanded by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    var importError by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = pageBottomPadding()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. PRIMARY HERO: PixelGuise Spoofing Switch & Profile Selector
        item(key = "spoof_primary") {
            CrispCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = if (state.config.spoofEnabled) ext.accent.copy(alpha = 0.55f) else ext.hairline,
                contentPadding = 18.dp,
            ) {
                SectionOverline(
                    title = s.sectionSpoofing,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = s.enableSpoofingTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = ext.inkPrimary,
                        )
                        Text(
                            text = when {
                                state.config.spoofEnabled -> s.spoofActiveDesc
                                state.config.debugLogging -> s.spoofOffWithDebugDesc
                                else -> s.spoofOffDesc
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.inkMuted,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = state.config.spoofEnabled,
                        onCheckedChange = onToggleSpoof,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ext.onAccent,
                            checkedTrackColor = ext.accent,
                        ),
                    )
                }

                HorizontalDivider(color = ext.hairline)

                // In-Place Extending Profile Selector (seamless single rounded container)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = s.profileSelectorLabel,
                        style = MaterialTheme.typography.titleSmall,
                        color = ext.inkSecondary,
                    )

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = ext.subtleSurface,
                        border = BorderStroke(
                            width = 1.dp,
                            color = when {
                                dropdownExpanded -> ext.accent
                                state.config.spoofEnabled -> ext.accent.copy(alpha = 0.65f)
                                else -> ext.hairline
                            },
                        ),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // Header row (current selection)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { dropdownExpanded = !dropdownExpanded }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = activeProfile?.let { localizedProfileName(it, state.language) } ?: s.selectProfilePlaceholder,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = ext.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val benefit = activeProfile?.intent?.firstOrNull()?.let { humanizeIntent(it, s) } ?: "-"
                                    Text(
                                        text = benefit,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (activeProfile?.intent?.contains("unlimited-original-backup") == true) {
                                            ext.accent
                                        } else {
                                            ext.inkMuted
                                        },
                                    )
                                }
                                Icon(
                                    imageVector = if (dropdownExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = s.selectProfilePlaceholder,
                                    tint = if (dropdownExpanded) ext.accent else ext.inkMuted,
                                )
                            }

                            // Seamless extending options list inside the exact same rounded frame
                            AnimatedVisibility(visible = dropdownExpanded) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(ext.cardSurface),
                                ) {
                                    HorizontalDivider(color = ext.hairline)
                                    state.profiles.forEachIndexed { idx, profile ->
                                        val isCurrent = profile.id == activeProfile?.id
                                        val benefit = profile.intent.firstOrNull()?.let { humanizeIntent(it, s) } ?: profile.summary
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(if (isCurrent) ext.accentSoft else ext.cardSurface)
                                                .clickable {
                                                    dropdownExpanded = false
                                                    onSelectProfile(profile)
                                                }
                                                .padding(horizontal = 14.dp, vertical = 11.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(1.dp),
                                            ) {
                                                Text(
                                                    text = localizedProfileName(profile, state.language),
                                                    style = MaterialTheme.typography.bodyMedium.copy(
                                                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                                    ),
                                                    color = if (isCurrent) ext.accent else ext.inkPrimary,
                                                )
                                                Text(
                                                    text = benefit,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = ext.inkMuted,
                                                )
                                            }
                                            if (isCurrent) {
                                                Icon(
                                                    Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = ext.accent,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                        if (idx < state.profiles.lastIndex) {
                                            HorizontalDivider(
                                                color = ext.hairline.copy(alpha = 0.6f),
                                                modifier = Modifier.padding(horizontal = 14.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 標題列與展開內容包成同一個項目：間距放在動畫內容裡，
                    // 否則 spacedBy 的 8dp 會在收合結束時瞬間消失，看起來抽一下。
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { detailsExpanded = !detailsExpanded }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (detailsExpanded) s.detailsCollapse else s.detailsExpand,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = ext.inkMuted,
                            )
                            Icon(
                                imageVector = if (detailsExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = ext.inkMuted,
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        AnimatedVisibility(visible = detailsExpanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ext.subtleSurface)
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text("FINGERPRINT", style = MaterialTheme.typography.labelSmall, color = ext.inkMuted)
                                Text(
                                    text = activeProfile?.build?.get("FINGERPRINT").orEmpty(),
                                    style = PixelGuiseThemeTokens.monoStyle,
                                    color = ext.inkPrimary,
                                )
                                Text(
                                    text = "MODEL=${activeProfile?.build?.get("MODEL")} · DEVICE=${activeProfile?.build?.get("DEVICE")} · CATALOG=${state.catalog?.features?.size ?: 0}",
                                    style = PixelGuiseThemeTokens.monoStyle,
                                    color = ext.inkMuted,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            importError = null
                                            showImportDialog = true
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    ) {
                                        Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text(s.importCustom)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val json = onExportProfilesJson()
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("PixelGuise Profiles", json))
                                            onNotify(s.copiedProfilesJson)
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    ) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text(s.exportJson)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. COMPACT HORIZONTAL ENVIRONMENT & GOOGLE PHOTOS CARD
        item(key = "env_compact") {
            CompactEnvironmentCard(
                state = state,
                onOpenDebug = onOpenDebug,
                onOpenFramework = onOpenFramework,
                onRequestScope = onRequestScope,
                onOpenPlayStore = { openGooglePhotosInPlayStore(context) },
                onOpenPhotosSettings = {
                    openPhotosAppSettings(context)
                },
                onOpenPhotos = { openPhotosApp(context) },
                onForceStopPhotos = {
                    onForceStopPhotos { RootManagers.openFirstInstalled(context) }
                },
            )
        }

        // 3. UNIFIED FAMILY FOOTER: GitHub · Version · Author
        item(key = "app_footer") {
            AppFooter(
                versionName = BuildConfig.VERSION_NAME,
                onOpenGithub = { openExternalUrl(context, URL_GITHUB_REPO) },
                onOpenReleases = { openExternalUrl(context, URL_GITHUB_RELEASES) },
                onOpenAuthor = { openExternalUrl(context, URL_AUTHOR_PROFILE) },
            )
        }
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = {
                importError = null
                showImportDialog = false
            },
            title = { Text(s.importDialogTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = importText,
                        onValueChange = {
                            importText = it
                            if (importError != null) importError = null
                        },
                        placeholder = { Text(s.importDialogHint) },
                        textStyle = PixelGuiseThemeTokens.monoStyle,
                        isError = importError != null,
                        minLines = 6,
                        maxLines = 12,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    importError?.let { errText ->
                        Text(
                            text = errText,
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.statusError,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val err = onImportProfilesJson(importText)
                        if (err == null) {
                            importText = ""
                            importError = null
                            showImportDialog = false
                        } else {
                            importError = err
                        }
                    },
                ) {
                    Text(s.importConfirm)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        importError = null
                        showImportDialog = false
                    },
                ) {
                    Text(s.cancel)
                }
            },
        )
    }
}

@Composable
private fun CompactEnvironmentCard(
    state: MainUiState,
    onOpenDebug: () -> Unit,
    onOpenFramework: () -> Unit,
    onRequestScope: () -> Unit,
    onOpenPlayStore: () -> Unit,
    onOpenPhotosSettings: () -> Unit,
    onForceStopPhotos: () -> Unit,
    onOpenPhotos: () -> Unit,
) {
    val ext = PixelGuiseThemeTokens.extended
    val s = S
    val fwConnected = state.framework.connected
    val photosInstalled = state.photosStatus.installed
    val photosDisabled = state.photosStatus.isDisabled
    val photosUsable = state.photosStatus.isUsable

    CrispCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
        // Header row with the debug entry
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = s.sectionEnvironment,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = ext.inkMuted,
            )
            // 除錯記錄開著時以強調色與小圓點提醒
            val logging = state.config.debugLogging
            IconButton(
                onClick = onOpenDebug,
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(if (logging) ext.accent.copy(alpha = 0.12f) else Color.Transparent),
            ) {
                Box {
                    Icon(
                        Icons.Rounded.BugReport,
                        contentDescription = if (logging) "${s.debugEntryTitle} · ${s.debugTurnedOn}" else s.debugEntryTitle,
                        tint = if (logging) ext.accent else ext.inkMuted,
                        modifier = Modifier.size(18.dp),
                    )
                    if (logging) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(ext.accent),
                        )
                    }
                }
            }
        }

        // Compact 3-column horizontal strip: Framework | System | Config Sync
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(ext.subtleSurface)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Col 1: Framework
            // 未啟用時整欄可點，跳到 LSPosed 管理器
            Column(
                modifier = Modifier
                    .weight(1.2f)
                    .clip(RoundedCornerShape(6.dp))
                    .then(if (fwConnected) Modifier else Modifier.clickable(onClick = onOpenFramework)),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (fwConnected) ext.statusOk else ext.statusWarn),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(s.frameworkLabel, style = MaterialTheme.typography.labelSmall, color = ext.inkMuted)
                }
                Text(
                    text = if (fwConnected) "${state.framework.frameworkName} ${state.framework.frameworkVersion}" else s.frameworkStandby,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (fwConnected) ext.inkPrimary else ext.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (fwConnected) "API ${state.framework.apiVersion}" else "API 101–102",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.inkMuted,
                )
            }

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(34.dp)
                    .background(ext.hairline),
            )

            // Col 2: System
            Column(modifier = Modifier.weight(1.25f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(s.systemLabel, style = MaterialTheme.typography.labelSmall, color = ext.inkMuted)
                Text(
                    text = "Android ${Build.VERSION.RELEASE}",
                    style = MaterialTheme.typography.titleSmall,
                    color = ext.inkPrimary,
                    maxLines = 1,
                )
                Text(
                    text = "API ${Build.VERSION.SDK_INT} · ${Build.MODEL}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(34.dp)
                    .background(ext.hairline),
            )

            // Col 3: Sync
            Column(modifier = Modifier.weight(0.75f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(s.syncLabel, style = MaterialTheme.typography.labelSmall, color = ext.inkMuted)
                Text(
                    text = if (state.config.syncedToRemote) s.syncedStatus else s.localCacheStatus,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (state.config.syncedToRemote) ext.statusOk else ext.inkSecondary,
                    maxLines = 1,
                )
                Text(
                    text = "rev ${state.config.configRev}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.inkMuted,
                )
            }
        }

        // Dynamic Google Photos Status Row (not installed → Play Store; disabled → App Settings)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .then(
                    when {
                        !photosInstalled -> Modifier.clickable(onClick = onOpenPlayStore)
                        photosDisabled -> Modifier.clickable(onClick = onOpenPhotosSettings)
                        else -> Modifier
                    },
                ),
            shape = RoundedCornerShape(12.dp),
            color = when {
                !photosInstalled -> ext.accentSoft
                photosDisabled -> ext.statusWarnSoft.copy(alpha = 0.45f)
                else -> ext.subtleSurface
            },
            border = BorderStroke(
                width = 1.dp,
                color = when {
                    !photosInstalled -> ext.accent.copy(alpha = 0.35f)
                    photosDisabled -> ext.statusWarn.copy(alpha = 0.40f)
                    else -> ext.hairline
                },
            ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = s.photosTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = ext.inkPrimary,
                            )
                            StatusTag(
                                text = when {
                                    !photosInstalled -> s.photosNotInstalled
                                    photosDisabled -> s.photosDisabled
                                    else -> s.photosInstalled
                                },
                                containerColor = if (photosUsable) ext.statusOkSoft else ext.statusWarnSoft,
                                contentColor = if (photosUsable) ext.statusOk else ext.statusWarn,
                                dotColor = if (photosUsable) ext.statusOk else ext.statusWarn,
                            )
                            if (photosUsable) {
                                val scoped = fwConnected && state.framework.isPhotosInScope
                                StatusTag(
                                    text = if (scoped) s.scopeActive else s.scopeMissing,
                                    containerColor = if (scoped) ext.statusOkSoft else ext.statusWarnSoft,
                                    contentColor = if (scoped) ext.statusOk else ext.statusWarn,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = when {
                                    !photosInstalled -> ConfigKeys.TARGET_PACKAGE
                                    photosDisabled -> s.photosDisabledHint
                                    else -> "v${state.photosStatus.versionName}"
                                },
                                modifier = Modifier.weight(1f),
                                style = if (photosDisabled) MaterialTheme.typography.bodySmall else PixelGuiseThemeTokens.monoStyle,
                                color = if (photosDisabled) ext.statusWarn else ext.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (photosUsable) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    PhotosActionButton(Icons.Rounded.Settings, s.appSettingsDesc, onOpenPhotosSettings)
                                    PhotosActionButton(Icons.Rounded.PowerSettingsNew, s.forceStopDesc, onForceStopPhotos)
                                    PhotosActionButton(Icons.AutoMirrored.Rounded.OpenInNew, s.openPhotosDesc, onOpenPhotos)
                                }
                            }
                        }
                    }

                    if (!photosInstalled) {
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onOpenPlayStore),
                            shape = RoundedCornerShape(8.dp),
                            color = ext.accent,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Download,
                                    contentDescription = null,
                                    tint = ext.onAccent,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = s.openPlayStore,
                                    color = ext.onAccent,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    } else if (photosDisabled) {
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onOpenPhotosSettings),
                            shape = RoundedCornerShape(8.dp),
                            color = ext.statusWarn,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Settings,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = s.enablePhotosAction,
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                }

                // Request Scope button (only relevant once Google Photos is installed, enabled, and not yet in scope)
                if (fwConnected && photosUsable && !state.framework.isPhotosInScope) {
                    Button(
                        onClick = onRequestScope,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.accent,
                            contentColor = ext.onAccent,
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(s.requestPhotosScope, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun AppFooter(
    versionName: String,
    onOpenGithub: () -> Unit,
    onOpenReleases: () -> Unit,
    onOpenAuthor: () -> Unit,
) {
    val ext = PixelGuiseThemeTokens.extended
    val s = S

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 1. GitHub repository pill
        Surface(
            modifier = Modifier
                .clip(CircleShape)
                .semantics { contentDescription = s.footerGithubDesc }
                .clickable(onClick = onOpenGithub),
            shape = CircleShape,
            color = ext.cardSurface,
            border = BorderStroke(1.dp, ext.hairline),
        ) {
            Row(
                modifier = Modifier
                    .height(38.dp)
                    .padding(start = 12.dp, end = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_github),
                    contentDescription = null,
                    tint = ext.inkPrimary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = s.footerGithubLabel,
                    color = ext.inkPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }

        // 2. Version pill (opens GitHub Releases — zero network permission)
        Surface(
            modifier = Modifier
                .clip(CircleShape)
                .semantics { contentDescription = s.footerReleasesDesc }
                .clickable(onClick = onOpenReleases),
            shape = CircleShape,
            color = ext.cardSurface,
            border = BorderStroke(1.dp, ext.hairline),
        ) {
            Box(
                modifier = Modifier
                    .height(38.dp)
                    .padding(horizontal = 13.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "v$versionName",
                    color = ext.inkSecondary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }

        // 3. Author profile pill
        Surface(
            modifier = Modifier
                .clip(CircleShape)
                .semantics { contentDescription = s.footerAuthorDesc }
                .clickable(onClick = onOpenAuthor),
            shape = CircleShape,
            color = ext.cardSurface,
            border = BorderStroke(1.dp, ext.hairline),
        ) {
            Row(
                modifier = Modifier
                    .height(38.dp)
                    .padding(start = 12.dp, end = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_author),
                    contentDescription = null,
                    tint = ext.accent,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = s.footerAuthorLabel,
                    color = ext.inkPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}

private fun openExternalUrl(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, url.toUri()).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

@Composable
private fun PhotosActionButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    val ext = PixelGuiseThemeTokens.extended
    IconButton(
        onClick = onClick,
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = ext.cardSurface,
            contentColor = ext.inkSecondary,
        ),
        modifier = Modifier.size(32.dp),
    ) {
        Icon(icon, contentDescription = description, modifier = Modifier.size(16.dp))
    }
}

/** 開啟目標 App；取不到啟動入口（例如已停用）時改開系統資訊頁。 */
private fun openPhotosApp(context: Context) {
    val intent = context.packageManager.getLaunchIntentForPackage(ConfigKeys.TARGET_PACKAGE)
    if (intent == null || runCatching { context.startActivity(intent) }.isFailure) {
        openPhotosAppSettings(context)
    }
}

private fun openPhotosAppSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", ConfigKeys.TARGET_PACKAGE, null),
    ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

private fun openGooglePhotosInPlayStore(context: Context) {
    val pkg = ConfigKeys.TARGET_PACKAGE
    val playStorePkg = "com.android.vending"
    val candidates = listOf(
        // 1. Force Google Play Store directly via market:// (never falls into OEM app stores)
        Intent(Intent.ACTION_VIEW, "market://details?id=$pkg".toUri()).apply {
            setPackage(playStorePkg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        },
        // 2. Force Google Play Store via https://
        Intent(Intent.ACTION_VIEW, "https://play.google.com/store/apps/details?id=$pkg".toUri()).apply {
            setPackage(playStorePkg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        },
        // 3. Fallback to web browser only (intentionally never sends unpackaged market://)
        Intent(Intent.ACTION_VIEW, "https://play.google.com/store/apps/details?id=$pkg".toUri()).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        },
    )
    for (intent in candidates) {
        try {
            context.startActivity(intent)
            return
        } catch (_: ActivityNotFoundException) {
            // Try next fallback
        } catch (_: SecurityException) {
            // Try next fallback
        }
    }
}

private fun humanizeIntent(intent: String, s: AppStrings): String = when (intent) {
    "unlimited-original-backup" -> s.benefitUnlimitedOriginal
    "unlimited-storage-saver-backup" -> s.benefitUnlimitedSaver
    else -> intent
}

private fun localizedProfileName(profile: DeviceProfile, lang: AppLanguage): String {
    if (lang != AppLanguage.EN) return profile.displayName
    val model = profile.build["MODEL"] ?: return profile.displayName
    val device = profile.build["DEVICE"] ?: return model
    val gen = when (profile.id) {
        "pixel-xl-2016" -> "Gen 1"
        "pixel-5-2020" -> "Gen 5"
        else -> null
    }
    return if (gen != null) "$model ($gen · $device)" else "$model ($device)"
}
