package com.kizakiworks.pixelguise

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.PatternMatcher
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kizakiworks.pixelguise.ui.MainViewModel
import com.kizakiworks.pixelguise.ui.ProbeScreen
import com.kizakiworks.pixelguise.ui.StatusScreen
import com.kizakiworks.pixelguise.ui.components.PixelGuiseEmblem
import com.kizakiworks.pixelguise.ui.components.StatusTag
import com.kizakiworks.pixelguise.ui.i18n.AppLanguage
import com.kizakiworks.pixelguise.ui.i18n.LocalStrings
import com.kizakiworks.pixelguise.ui.i18n.S
import com.kizakiworks.pixelguise.ui.i18n.stringsFor
import com.kizakiworks.pixelguise.ui.theme.PixelGuiseTheme
import com.kizakiworks.pixelguise.ui.theme.PixelGuiseThemeTokens
import com.kizakiworks.pixelguise.core.profile.ConfigKeys

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PixelGuiseTheme {
                PixelGuiseRoot()
            }
        }
    }
}

@Composable
private fun PixelGuiseRoot(vm: MainViewModel = viewModel()) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    var showDebug by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Re-detect on every return to foreground, and while visible whenever the target app is
    // installed, updated or removed (e.g. from the other half of a split screen).
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val packageReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                vm.reloadAll()
            }
        }
        var registered = false
        fun unregister() {
            if (registered) {
                context.unregisterReceiver(packageReceiver)
                registered = false
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> if (!registered) {
                    ContextCompat.registerReceiver(
                        context,
                        packageReceiver,
                        targetPackageFilter(),
                        ContextCompat.RECEIVER_NOT_EXPORTED,
                    )
                    registered = true
                }
                Lifecycle.Event.ON_RESUME -> vm.reloadAll()
                Lifecycle.Event.ON_STOP -> unregister()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            unregister()
        }
    }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.clearMessage()
    }

    val appStrings = remember(state.language) { stringsFor(state.language) }

    CompositionLocalProvider(LocalStrings provides appStrings) {
        val ext = PixelGuiseThemeTokens.extended
        BackHandler(enabled = showDebug) { showDebug = false }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) { data ->
                    Snackbar(
                        snackbarData = data,
                        shape = RoundedCornerShape(14.dp),
                        containerColor = ext.inkPrimary,
                        contentColor = ext.cardSurface,
                        actionColor = ext.accent,
                    )
                }
            },
            topBar = {
                if (showDebug) {
                    DebugHeader(onBack = { showDebug = false })
                } else {
                    PixelGuiseHeader(
                        spoofEnabled = state.config.spoofEnabled,
                        language = state.language,
                        onSelectLanguage = vm::setLanguage,
                    )
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                AnimatedContent(
                    targetState = showDebug,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(160)) togetherWith fadeOut(animationSpec = tween(120))
                    },
                    label = "main_pages",
                ) { debug ->
                    if (debug) {
                        ProbeScreen(
                            state = state,
                            onToggleDebugLogging = vm::setDebugLogging,
                            onToggleCaptureStack = vm::toggleCaptureStack,
                            onImportText = vm::importProbeFromText,
                            onImportViaRoot = vm::importProbeViaRoot,
                            onSelectKind = vm::setProbeKindFilter,
                            onQueryChange = vm::setProbeQuery,
                            onAddToCatalogDraft = vm::addFeatureToCatalogDraft,
                            onBuildCatalogDraftJson = vm::buildCatalogDraftJson,
                            onBuildIssueReport = vm::buildIssueReportMarkdown,
                            onNotify = vm::notify,
                        )
                    } else {
                        StatusScreen(
                            state = state,
                            onOpenDebug = { showDebug = true },
                            onOpenFramework = vm::openFrameworkManager,
                            onToggleSpoof = vm::setSpoofEnabled,
                            onSelectProfile = vm::selectProfile,
                            onImportProfilesJson = vm::importProfilesJson,
                            onExportProfilesJson = vm::exportProfilesJson,
                            onNotify = vm::notify,
                            onRequestScope = vm::requestScope,
                            onForceStopPhotos = vm::forceStopPhotos,
                        )
                    }
                }
            }
        }
    }
}

/** 只接收目標 App 的安裝、更新、移除與啟停廣播。 */
private fun targetPackageFilter(): IntentFilter = IntentFilter().apply {
    addAction(Intent.ACTION_PACKAGE_ADDED)
    addAction(Intent.ACTION_PACKAGE_REPLACED)
    addAction(Intent.ACTION_PACKAGE_REMOVED)
    addAction(Intent.ACTION_PACKAGE_CHANGED)
    addDataScheme("package")
    addDataSchemeSpecificPart(ConfigKeys.TARGET_PACKAGE, PatternMatcher.PATTERN_LITERAL)
}

@Composable
private fun DebugHeader(onBack: () -> Unit) {
    val ext = PixelGuiseThemeTokens.extended
    val s = S
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 8.dp, vertical = 12.dp)
            .height(34.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = s.backDesc,
                tint = ext.inkPrimary,
            )
        }
        Text(
            text = s.debugEntryTitle,
            style = MaterialTheme.typography.titleLarge,
            color = ext.inkPrimary,
        )
    }
}

@Composable
private fun PixelGuiseHeader(
    spoofEnabled: Boolean,
    language: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
) {
    val ext = PixelGuiseThemeTokens.extended
    val s = S
    var langMenuOpen by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PixelGuiseEmblem(size = 34.dp)
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                color = ext.inkPrimary,
            )
            StatusTag(
                text = if (spoofEnabled) "ON" else "OFF",
                containerColor = if (spoofEnabled) ext.accent else ext.subtleSurface,
                contentColor = if (spoofEnabled) ext.onAccent else ext.inkMuted,
                dotColor = if (spoofEnabled) Color.White else ext.inkMuted,
                monospace = true,
            )
        }

        // Top-right Language Switcher (繁體中文 / 简体中文 / English)
        Box {
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { langMenuOpen = true },
                shape = RoundedCornerShape(10.dp),
                color = ext.cardSurface,
                border = BorderStroke(1.dp, if (langMenuOpen) ext.accent else ext.hairline),
            ) {
                Row(
                    // 與左側 34dp 標誌同高
                    modifier = Modifier
                        .height(34.dp)
                        .padding(horizontal = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Language,
                        contentDescription = s.languageMenuTitle,
                        tint = ext.inkSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = language.shortLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.inkPrimary,
                    )
                }
            }

            LanguageMenu(
                expanded = langMenuOpen,
                selected = language,
                onDismiss = { langMenuOpen = false },
                onSelect = { option ->
                    langMenuOpen = false
                    onSelectLanguage(option)
                },
            )
        }
    }
}

/** 緊湊圓角語言選單：與卡片同一套圓角、細框線與強調色。 */
@Composable
private fun LanguageMenu(
    expanded: Boolean,
    selected: AppLanguage,
    onDismiss: () -> Unit,
    onSelect: (AppLanguage) -> Unit,
) {
    val ext = PixelGuiseThemeTokens.extended
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        offset = DpOffset(x = 0.dp, y = 6.dp),
        shape = RoundedCornerShape(14.dp),
        containerColor = ext.cardSurface,
        border = BorderStroke(1.dp, ext.hairline),
        tonalElevation = 0.dp,
        shadowElevation = 6.dp,
    ) {
        // DropdownMenu 本身上下各留 8dp，左右用同樣的內距
        Column(
            modifier = Modifier
                .width(128.dp)
                .padding(horizontal = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            AppLanguage.entries.forEach { option ->
                val isSelected = option == selected
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) ext.accent.copy(alpha = 0.10f) else Color.Transparent)
                        .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(option) }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = option.nativeLabel,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) ext.accent else ext.inkPrimary,
                    )
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = ext.accent,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}
