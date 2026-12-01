package com.kizakiworks.pixelguise.hook

import android.content.SharedPreferences
import android.util.Log
import com.kizakiworks.pixelguise.core.decision.Mode
import com.kizakiworks.pixelguise.core.profile.ConfigKeys
import com.kizakiworks.pixelguise.core.profile.ProfileParser
import com.kizakiworks.pixelguise.core.profile.RuntimeConfig
import io.github.libxposed.api.XposedInterface
import java.util.concurrent.atomic.AtomicReference

class ConfigLoader(
    private val xposed: XposedInterface,
) {
    private val currentRef = AtomicReference(defaultConfig())
    private var prefs: SharedPreferences? = null
    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null
    private var initialProfileId: String = ""

    fun current(): RuntimeConfig = currentRef.get()

    fun loadAndWatch(onReloaded: (RuntimeConfig, Boolean) -> Unit = { _, _ -> }): RuntimeConfig {
        val loaded = runCatching {
            val remotePrefs = xposed.getRemotePreferences(ConfigKeys.PREFS_GROUP)
            prefs = remotePrefs
            val cfg = parsePrefs(remotePrefs)
            initialProfileId = cfg.profileId
            currentRef.set(cfg)

            val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { sp, changedKey ->
                val updated = parsePrefs(sp)
                currentRef.set(updated)
                val needsRestart = updated.profileId != initialProfileId
                xposed.log(
                    Log.INFO,
                    ConfigKeys.LOG_TAG,
                    "Config updated (key=$changedKey, mode=${updated.mode}, debug=${updated.debugLogging}, profile=${updated.profileId}, rev=${updated.configRev}, needsRestart=$needsRestart)",
                )
                onReloaded(updated, needsRestart)
            }
            listener = prefListener
            remotePrefs.registerOnSharedPreferenceChangeListener(prefListener)
            cfg
        }.getOrElse { t ->
            xposed.log(
                Log.WARN,
                ConfigKeys.LOG_TAG,
                "RemotePreferences unavailable, falling back to safe OFF+debug mode: ${t.message}",
            )
            defaultConfig().also { currentRef.set(it) }
        }
        return loaded
    }

    fun stopWatching() {
        val p = prefs
        val l = listener
        if (p != null && l != null) {
            runCatching { p.unregisterOnSharedPreferenceChangeListener(l) }
        }
        listener = null
        prefs = null
    }

    private fun parsePrefs(sp: SharedPreferences): RuntimeConfig {
        val mode = Mode.parseOrDefault(sp.getString(ConfigKeys.KEY_MODE, null), fallback = Mode.OFF)
        val debugLogging = sp.getBoolean(ConfigKeys.KEY_DEBUG_LOGGING, false)
        val profileId = sp.getString(ConfigKeys.KEY_PROFILE_ID, "") ?: ""
        val configRev = sp.getInt(ConfigKeys.KEY_CONFIG_REV, 0)
        val captureStack = sp.getBoolean(ConfigKeys.KEY_CAPTURE_STACK, true)

        val profileJson = sp.getString(ConfigKeys.KEY_PROFILE_JSON, null)
        val profile = if (!profileJson.isNullOrBlank()) {
            ProfileParser.parseSingleProfile(profileJson).getOrNull()
        } else {
            null
        }

        val catalogJson = sp.getString(ConfigKeys.KEY_CATALOG_JSON, null)
        val catalogFeatures = if (!catalogJson.isNullOrBlank()) {
            ProfileParser.parseCatalog(catalogJson).getOrNull()?.featureNames().orEmpty()
        } else {
            emptySet()
        }

        val effectiveMode = if (mode == Mode.ACTIVE && profile == null) Mode.OFF else mode

        return RuntimeConfig(
            mode = effectiveMode,
            debugLogging = debugLogging,
            profileId = profileId,
            configRev = configRev,
            captureStack = captureStack,
            profile = profile,
            catalogFeatures = catalogFeatures,
        )
    }

    private fun defaultConfig(): RuntimeConfig = RuntimeConfig(
        mode = Mode.OFF,
        debugLogging = false,
        profileId = "",
        configRev = 0,
        captureStack = true,
        profile = null,
        catalogFeatures = emptySet(),
    )
}
