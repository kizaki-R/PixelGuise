package dev.pixelguise.app.ui

import android.app.Application
import android.content.Context
import android.widget.Toast
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.pixelguise.app.BuildConfig
import dev.pixelguise.app.service.FrameworkManager
import dev.pixelguise.app.service.ConfigPublisher
import dev.pixelguise.app.service.FrameworkSnapshot
import dev.pixelguise.app.service.ProbeImporter
import dev.pixelguise.app.service.ProfileRepository
import dev.pixelguise.app.service.PublishedConfigState
import dev.pixelguise.app.service.RunningTargetInfo
import dev.pixelguise.app.service.ServiceRepo
import dev.pixelguise.app.ui.i18n.AppLanguage
import dev.pixelguise.app.ui.i18n.stringsFor
import dev.pixelguise.core.decision.Mode
import dev.pixelguise.core.probe.DiagnosticContext
import dev.pixelguise.core.probe.ProbeAggregatedEntry
import dev.pixelguise.core.probe.ProbeAggregator
import dev.pixelguise.core.probe.ProbeBatch
import dev.pixelguise.core.probe.ProbeKind
import dev.pixelguise.core.profile.CatalogFeature
import dev.pixelguise.core.profile.ConfigKeys
import dev.pixelguise.core.profile.DeviceProfile
import dev.pixelguise.core.profile.FeatureCatalog
import dev.pixelguise.core.profile.ProfileParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PhotosAppStatus(
    val installed: Boolean = false,
    val versionName: String = "",
    val versionCode: Long = 0L,
)

data class MainUiState(
    val language: AppLanguage = AppLanguage.ZH_TW,
    val framework: FrameworkSnapshot = FrameworkSnapshot(),
    val photosStatus: PhotosAppStatus = PhotosAppStatus(),
    val config: PublishedConfigState = PublishedConfigState(),
    val catalog: FeatureCatalog? = null,
    val profiles: List<DeviceProfile> = emptyList(),
    val probeBatches: List<ProbeBatch> = emptyList(),
    val probeEntries: List<ProbeAggregatedEntry> = emptyList(),
    val selectedProbeKind: ProbeKind? = null,
    val probeFilterQuery: String = "",
    val catalogDraftFeatures: List<CatalogFeature> = emptyList(),
    val snackbarMessage: String? = null,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val uiPrefs = application.getSharedPreferences("pixelguise_ui_prefs", Context.MODE_PRIVATE)
    private val profileRepo = ProfileRepository(application)
    private val configPublisher = ConfigPublisher(application)

    private val _uiState = MutableStateFlow(
        MainUiState(language = loadSavedLanguage()),
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            ServiceRepo.snapshot.collect { snap ->
                _uiState.update { it.copy(framework = snap) }
                if (snap.connected) {
                    val refreshed = configPublisher.loadCurrentState()
                    _uiState.update { it.copy(config = refreshed) }
                }
            }
        }
        reloadAll()
    }

    private fun loadSavedLanguage(): AppLanguage {
        val saved = uiPrefs.getString("app_language", null)
        return AppLanguage.fromCode(saved) ?: AppLanguage.systemDefault()
    }

    fun setLanguage(lang: AppLanguage) {
        uiPrefs.edit { putString("app_language", lang.code) }
        _uiState.update { it.copy(language = lang) }
    }

    fun reloadAll() {
        ServiceRepo.refresh()
        val catalog = runCatching { profileRepo.loadCatalog() }.getOrNull()
        val profiles = runCatching { profileRepo.loadMergedProfiles() }.getOrDefault(emptyList())
        val config = configPublisher.loadCurrentState()
        val photos = queryPhotosAppStatus()
        _uiState.update {
            it.copy(
                photosStatus = photos,
                config = config,
                catalog = catalog,
                profiles = profiles,
            )
        }
    }

    fun setSpoofEnabled(enabled: Boolean) {
        val state = _uiState.value
        val s = stringsFor(state.language)
        val catalog = state.catalog ?: return postMessage("catalog.json unavailable")
        val selectedProfile = state.profiles.firstOrNull { it.id == state.config.profileId }
            ?: state.profiles.firstOrNull()
        val nextMode = if (enabled) Mode.ACTIVE else Mode.OFF
        configPublisher.publish(nextMode, state.config.debugLogging, selectedProfile, catalog, state.config.captureStack)
            .onSuccess { published ->
                _uiState.update { it.copy(config = published) }
                val syncNote = if (published.syncedToRemote) s.syncedToFrameworkNote else s.savedLocallyNote
                val label = if (enabled) s.spoofTurnedOn else s.spoofTurnedOff
                postMessage("$label (rev ${published.configRev}) · $syncNote")
            }
            .onFailure { err -> postMessage(err.message ?: "Publish failed") }
    }

    fun setDebugLogging(enabled: Boolean) {
        val state = _uiState.value
        val s = stringsFor(state.language)
        val catalog = state.catalog ?: return postMessage("catalog.json unavailable")
        val selectedProfile = state.profiles.firstOrNull { it.id == state.config.profileId }
            ?: state.profiles.firstOrNull()
        configPublisher.publish(state.config.mode, enabled, selectedProfile, catalog, state.config.captureStack)
            .onSuccess { published ->
                _uiState.update { it.copy(config = published) }
                postMessage("${if (enabled) s.debugTurnedOn else s.debugTurnedOff} (rev ${published.configRev})")
            }
            .onFailure { err -> postMessage(err.message ?: "Update failed") }
    }

    fun toggleCaptureStack(enabled: Boolean) {
        val state = _uiState.value
        val s = stringsFor(state.language)
        val catalog = state.catalog ?: return
        val selectedProfile = state.profiles.firstOrNull { it.id == state.config.profileId }
        configPublisher.publish(state.config.mode, state.config.debugLogging, selectedProfile, catalog, enabled)
            .onSuccess { published ->
                _uiState.update { it.copy(config = published) }
                postMessage("${if (enabled) s.stackTurnedOn else s.stackTurnedOff} (rev ${published.configRev})")
            }
            .onFailure { err -> postMessage(err.message ?: "Update failed") }
    }

    fun selectProfile(profile: DeviceProfile) {
        val state = _uiState.value
        val s = stringsFor(state.language)
        val catalog = state.catalog ?: return postMessage("catalog.json unavailable")
        configPublisher.publish(state.config.mode, state.config.debugLogging, profile, catalog, state.config.captureStack)
            .onSuccess { published ->
                _uiState.update { it.copy(config = published) }
                val hint = if (published.spoofEnabled) s.restartPhotosHint else ""
                postMessage("${s.switchedProfilePrefix}${profile.displayName}$hint")
            }
            .onFailure { err -> postMessage(err.message ?: "Switch profile failed") }
    }

    fun importProfilesJson(rawJson: String) {
        val catalog = _uiState.value.catalog ?: return postMessage("catalog.json unavailable")
        profileRepo.importUserProfilesJson(rawJson, catalog)
            .onSuccess { merged ->
                _uiState.update { it.copy(profiles = merged) }
                postMessage("Imported (${merged.size})")
            }
            .onFailure { err -> postMessage(err.message ?: "Import failed") }
    }

    fun exportProfilesJson(): String = profileRepo.exportAllProfilesJson()

    fun requestScope() {
        val s = stringsFor(_uiState.value.language)
        ServiceRepo.requestPhotosScope { ok, _ ->
            postMessage(if (ok) s.scopeApprovedMsg else s.scopeFailedMsg)
        }
    }

    fun hotReloadTarget(target: RunningTargetInfo) {
        ServiceRepo.hotReload(target) { _, msg -> postMessage(msg) }
    }

    fun openFrameworkManager() {
        val s = stringsFor(_uiState.value.language)
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { FrameworkManager.open(getApplication()) }
            val msg = when (result) {
                FrameworkManager.OpenResult.MANAGER -> s.frameworkOpened
                FrameworkManager.OpenResult.ROOT_MANAGER -> s.frameworkViaRootManager
                FrameworkManager.OpenResult.UNAVAILABLE -> s.frameworkOpenManually
            }
            Toast.makeText(getApplication(), msg, Toast.LENGTH_LONG).show()
        }
    }

    /** @param openRootManager 沒有 Root 時呼叫；回傳是否成功開啟管理器。 */
    fun forceStopPhotos(openRootManager: () -> Boolean) {
        val s = stringsFor(_uiState.value.language)
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { ProbeImporter.forceStopPhotosViaRoot() }
            res.onSuccess {
                postMessage(s.photosRestartedSuccess)
            }.onFailure {
                // su 指令結束（含使用者拒絕授權視窗）後才會走到這裡
                // 用系統 Toast：跳到管理器後仍看得到，外觀由系統繪製（圓角）
                val msg = if (openRootManager()) s.rootGrantInManager else s.rootManagerMissing
                Toast.makeText(getApplication(), msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    fun importProbeFromText(raw: String) {
        ProbeImporter.importFromText(raw)
            .onSuccess { batches ->
                val merged = ProbeAggregator.mergeEntries(batches)
                _uiState.update { it.copy(probeBatches = batches, probeEntries = merged) }
                val errorCount = merged.count { it.kind == ProbeKind.HOOK_FAILED }
                val errHint = if (errorCount > 0) " ($errorCount HOOK_FAILED)" else ""
                postMessage("${batches.size} batches / ${merged.size} events$errHint")
            }
            .onFailure { postMessage(stringsFor(_uiState.value.language).probeParseFailed) }
    }

    fun importProbeViaRoot() {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { ProbeImporter.importFromPhotosDataViaRoot() }
            res.onSuccess { batches ->
                val merged = ProbeAggregator.mergeEntries(batches)
                _uiState.update { it.copy(probeBatches = batches, probeEntries = merged) }
                postMessage("${batches.size} batches / ${merged.size} events")
            }.onFailure {
                postMessage(stringsFor(_uiState.value.language).rootReadFailed)
            }
        }
    }

    fun setProbeKindFilter(kind: ProbeKind?) {
        _uiState.update { it.copy(selectedProbeKind = kind) }
    }

    fun setProbeQuery(query: String) {
        _uiState.update { it.copy(probeFilterQuery = query) }
    }

    fun addFeatureToCatalogDraft(featureName: String) {
        val known = _uiState.value.catalog?.featureNames().orEmpty()
        if (featureName in known) {
            postMessage("Already in catalog.json")
            return
        }
        val current = _uiState.value.catalogDraftFeatures
        if (current.any { it.name == featureName }) return
        val item = CatalogFeature(
            name = featureName,
            group = "observed",
            since = null,
            source = "observed",
        )
        _uiState.update { it.copy(catalogDraftFeatures = current + item) }
        postMessage("+ $featureName")
    }

    fun buildCatalogDraftJson(): String {
        val base = _uiState.value.catalog
        val combined = (base?.features.orEmpty() + _uiState.value.catalogDraftFeatures).distinctBy { it.name }
        val catalog = FeatureCatalog(
            schemaVersion = ConfigKeys.SUPPORTED_SCHEMA_VERSION,
            updated = base?.updated ?: "2026-11-30",
            features = combined,
        )
        return ProfileParser.encodeCatalog(catalog, pretty = true)
    }

    fun buildIssueReportMarkdown(): String {
        val s = _uiState.value
        val fwSummary = if (s.framework.connected) {
            "${s.framework.frameworkName} ${s.framework.frameworkVersion} (API ${s.framework.apiVersion})"
        } else {
            "not connected"
        }
        val photosSummary = if (s.photosStatus.installed) {
            "${s.photosStatus.versionName} (${s.photosStatus.versionCode})"
        } else {
            "not installed"
        }
        val ctx = DiagnosticContext(
            appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
            androidRelease = Build.VERSION.RELEASE,
            androidSdk = Build.VERSION.SDK_INT,
            deviceModel = Build.MODEL,
            frameworkSummary = fwSummary,
            frameworkConnected = s.framework.connected,
            photosInScope = s.framework.isPhotosInScope,
            photosVersion = photosSummary,
            spoofEnabled = s.config.spoofEnabled,
            debugLogging = s.config.debugLogging,
            profileId = s.config.profileId,
            configRev = s.config.configRev,
        )
        return ProbeAggregator.formatIssueReport(ctx, s.probeBatches)
    }

    fun notify(msg: String) {
        postMessage(msg)
    }

    fun clearMessage() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun postMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    private fun queryPhotosAppStatus(): PhotosAppStatus {
        val pm = getApplication<Application>().packageManager
        return runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(ConfigKeys.TARGET_PACKAGE, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(ConfigKeys.TARGET_PACKAGE, 0)
            }
            PhotosAppStatus(
                installed = true,
                versionName = info.versionName ?: "unknown",
                versionCode = info.longVersionCode,
            )
        }.getOrDefault(PhotosAppStatus(installed = false))
    }
}
