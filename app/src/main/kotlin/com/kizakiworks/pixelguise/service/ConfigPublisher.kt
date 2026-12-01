package com.kizakiworks.pixelguise.service

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.kizakiworks.pixelguise.core.decision.Mode
import com.kizakiworks.pixelguise.core.profile.ConfigKeys
import com.kizakiworks.pixelguise.core.profile.DeviceProfile
import com.kizakiworks.pixelguise.core.profile.FeatureCatalog
import com.kizakiworks.pixelguise.core.profile.ProfileParser
import com.kizakiworks.pixelguise.core.profile.ProfileValidator

/** 內建預設機型；需存在於 assets/profiles/profiles.json。 */
const val DEFAULT_PROFILE_ID = "pixel-xl-2016"

data class PublishedConfigState(
    val mode: Mode = Mode.OFF,
    val debugLogging: Boolean = false,
    val profileId: String = DEFAULT_PROFILE_ID,
    val configRev: Int = 0,
    val captureStack: Boolean = true,
    val syncedToRemote: Boolean = false,
) {
    val spoofEnabled: Boolean get() = mode == Mode.ACTIVE
}

class ConfigPublisher(context: Context) {
    private val localPrefs: SharedPreferences =
        context.getSharedPreferences("pixelguise_local_config", Context.MODE_PRIVATE)

    fun loadCurrentState(): PublishedConfigState {
        val remote = ServiceRepo.getRemotePreferences(ConfigKeys.PREFS_GROUP)
        val source = remote ?: localPrefs
        return PublishedConfigState(
            mode = Mode.parseOrDefault(source.getString(ConfigKeys.KEY_MODE, null), fallback = Mode.OFF),
            debugLogging = source.getBoolean(ConfigKeys.KEY_DEBUG_LOGGING, false),
            profileId = source.getString(ConfigKeys.KEY_PROFILE_ID, DEFAULT_PROFILE_ID) ?: DEFAULT_PROFILE_ID,
            configRev = source.getInt(ConfigKeys.KEY_CONFIG_REV, 0),
            captureStack = source.getBoolean(ConfigKeys.KEY_CAPTURE_STACK, true),
            syncedToRemote = remote != null,
        )
    }

    fun publish(
        mode: Mode,
        debugLogging: Boolean,
        profile: DeviceProfile?,
        catalog: FeatureCatalog,
        captureStack: Boolean,
    ): Result<PublishedConfigState> {
        if (profile != null) {
            val validation = ProfileValidator.validateProfile(profile, catalog)
            if (!validation.isValid) {
                val msg = validation.issues.joinToString("\n") { "${it.field}: ${it.message}" }
                return Result.failure(IllegalArgumentException("機型驗證失敗：\n$msg"))
            }
        } else if (mode == Mode.ACTIVE) {
            return Result.failure(IllegalArgumentException("啟用偽裝前必須選定有效機型"))
        }

        val current = loadCurrentState()
        val nextRev = current.configRev + 1
        val profileJson = profile?.let { ProfileParser.encodeProfile(it, pretty = false) } ?: ""
        val catalogJson = ProfileParser.encodeCatalog(catalog, pretty = false)
        val profileId = profile?.id ?: ""

        writeToPrefs(localPrefs, mode, debugLogging, profileId, nextRev, captureStack, profileJson, catalogJson)
        val remote = ServiceRepo.getRemotePreferences(ConfigKeys.PREFS_GROUP)
        val synced = if (remote != null) {
            writeToPrefs(remote, mode, debugLogging, profileId, nextRev, captureStack, profileJson, catalogJson)
            true
        } else {
            false
        }

        return Result.success(
            PublishedConfigState(
                mode = mode,
                debugLogging = debugLogging,
                profileId = profileId,
                configRev = nextRev,
                captureStack = captureStack,
                syncedToRemote = synced,
            ),
        )
    }

    private fun writeToPrefs(
        prefs: SharedPreferences,
        mode: Mode,
        debugLogging: Boolean,
        profileId: String,
        configRev: Int,
        captureStack: Boolean,
        profileJson: String,
        catalogJson: String,
    ) {
        prefs.edit {
            putString(ConfigKeys.KEY_MODE, mode.name)
            putBoolean(ConfigKeys.KEY_DEBUG_LOGGING, debugLogging)
            putString(ConfigKeys.KEY_PROFILE_ID, profileId)
            putInt(ConfigKeys.KEY_CONFIG_REV, configRev)
            putBoolean(ConfigKeys.KEY_CAPTURE_STACK, captureStack)
            putString(ConfigKeys.KEY_PROFILE_JSON, profileJson)
            putString(ConfigKeys.KEY_CATALOG_JSON, catalogJson)
        }
    }
}
