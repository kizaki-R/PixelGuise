package com.kizakiworks.pixelguise.core.profile

import com.kizakiworks.pixelguise.core.decision.Mode
import kotlinx.serialization.Serializable

object ConfigKeys {
    const val TARGET_PACKAGE = "com.google.android.apps.photos"
    const val PREFS_GROUP = "config"
    const val REMOTE_USER_PROFILES_FILE = "profiles.user.json"
    const val LOG_TAG = "PixelGuise"
    const val LOG_PREFIX = "PIXELGUISE|"

    const val KEY_MODE = "mode"
    const val KEY_DEBUG_LOGGING = "debug.enabled"
    const val KEY_PROFILE_ID = "profileId"
    const val KEY_CONFIG_REV = "configRev"
    const val KEY_CAPTURE_STACK = "probe.captureStack"
    const val KEY_PROFILE_JSON = "profileJson"
    const val KEY_CATALOG_JSON = "catalogJson"

    const val SUPPORTED_SCHEMA_VERSION = 1
}

@Serializable
data class CatalogFeature(
    val name: String,
    val group: String,
    val since: Int? = null,
    val source: String = "observed",
)

@Serializable
data class FeatureCatalog(
    val schemaVersion: Int = ConfigKeys.SUPPORTED_SCHEMA_VERSION,
    val updated: String,
    val features: List<CatalogFeature>,
) {
    fun featureNames(): Set<String> = features.mapTo(LinkedHashSet()) { it.name }
}

@Serializable
data class FeatureSelection(
    val enable: List<String> = emptyList(),
)

@Serializable
data class VerificationRecord(
    val photosVersion: String? = null,
    val date: String? = null,
    val result: String = "unknown",
)

@Serializable
data class DeviceProfile(
    val id: String,
    val displayName: String,
    val summary: String = "",
    val intent: List<String> = emptyList(),
    val build: Map<String, String>,
    val systemProps: Map<String, String> = emptyMap(),
    val features: FeatureSelection = FeatureSelection(),
    val source: String = "",
    val verified: VerificationRecord = VerificationRecord(),
)

@Serializable
data class ProfileBundle(
    val schemaVersion: Int = ConfigKeys.SUPPORTED_SCHEMA_VERSION,
    val profiles: List<DeviceProfile>,
)

data class RuntimeConfig(
    val mode: Mode,
    val debugLogging: Boolean,
    val profileId: String,
    val configRev: Int,
    val captureStack: Boolean,
    val profile: DeviceProfile?,
    val catalogFeatures: Set<String>,
) {
    val shouldInstallHooks: Boolean
        get() = mode == Mode.ACTIVE || debugLogging
}
