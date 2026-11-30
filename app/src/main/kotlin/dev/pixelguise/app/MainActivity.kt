package dev.pixelguise.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.pixelguise.app.ui.MainViewModel
import dev.pixelguise.app.ui.ProbeScreen
import dev.pixelguise.app.ui.StatusScreen
import dev.pixelguise.app.ui.components.PixelGuiseEmblem
import dev.pixelguise.app.ui.components.StatusTag
import dev.pixelguise.app.ui.i18n.AppLanguage
import dev.pixelguise.app.ui.i18n.LocalStrings
import dev.pixelguise.app.ui.i18n.S
import dev.pixelguise.app.ui.i18n.stringsFor
import dev.pixelguise.app.ui.theme.PixelGuiseTheme
import dev.pixelguise.app.ui.theme.PixelGuiseThemeTokens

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

private data class NavDestination(
    val index: Int,
    val label: String,
    val icon: ImageVector,
)

@Composable
private fun PixelGuiseRoot(vm: MainViewModel = viewModel()) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Dynamically re-detect Google Photos installation/version & framework scope whenever returning to foreground.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                vm.reloadAll()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.clearMessage()
    }

    val appStrings = remember(state.language) { stringsFor(state.language) }

    CompositionLocalProvider(LocalStrings provides appStrings) {
        val s = S
        val destinations = remember(s) {
            listOf(
                NavDestination(0, s.tabHome, Icons.Rounded.Tune),
                NavDestination(1, s.tabDebug, Icons.Rounded.BugReport),
            )
        }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(bottom = 78.dp),
                )
            },
            topBar = {
                PixelGuiseHeader(
                    spoofEnabled = state.config.spoofEnabled,
                    language = state.language,
                    onSelectLanguage = vm::setLanguage,
                )
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(160)) togetherWith fadeOut(animationSpec = tween(120))
                    },
                    label = "main_tabs",
                ) { tab ->
                    when (tab) {
                        0 -> StatusScreen(
                            state = state,
                            onRefresh = vm::reloadAll,
                            onToggleSpoof = vm::setSpoofEnabled,
                            onSelectProfile = vm::selectProfile,
                            onImportProfilesJson = vm::importProfilesJson,
                            onExportProfilesJson = vm::exportProfilesJson,
                            onNotify = vm::notify,
                            onRequestScope = vm::requestScope,
                            onForceStopPhotos = { fallback -> vm.forceStopPhotos(fallback) },
                        )
                        1 -> ProbeScreen(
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
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(92.dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.90f),
                                    MaterialTheme.colorScheme.background,
                                ),
                            ),
                        ),
                )

                CompactFloatingBar(
                    destinations = destinations,
                    selectedIndex = selectedTab,
                    onSelect = { selectedTab = it },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 14.dp),
                )
            }
        }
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
                border = BorderStroke(1.dp, ext.hairline),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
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

            DropdownMenu(
                expanded = langMenuOpen,
                onDismissRequest = { langMenuOpen = false },
                containerColor = ext.cardSurface,
            ) {
                AppLanguage.entries.forEach { option ->
                    val selected = option == language
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = option.nativeLabel,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = ext.inkPrimary,
                            )
                        },
                        trailingIcon = {
                            if (selected) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = ext.accent)
                            }
                        },
                        onClick = {
                            langMenuOpen = false
                            onSelectLanguage(option)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactFloatingBar(
    destinations: List<NavDestination>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = PixelGuiseThemeTokens.extended

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = ext.dockSurface,
        border = BorderStroke(1.dp, ext.dockHairline),
        shadowElevation = 8.dp,
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            destinations.forEach { dest ->
                val isSelected = dest.index == selectedIndex
                val bg by animateColorAsState(
                    targetValue = if (isSelected) ext.dockActiveBg else Color.Transparent,
                    label = "bar_bg_${dest.index}",
                )
                val fg by animateColorAsState(
                    targetValue = if (isSelected) ext.dockActiveFg else ext.dockInactiveFg,
                    label = "bar_fg_${dest.index}",
                )

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(bg)
                        .clickable { onSelect(dest.index) }
                        .padding(horizontal = 24.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = dest.icon,
                        contentDescription = dest.label,
                        tint = fg,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = dest.label,
                        color = fg,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        ),
                    )
                }
            }
        }
    }
}
