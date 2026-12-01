package com.kizakiworks.pixelguise.hook

import android.content.pm.ApplicationInfo
import android.os.Build
import android.util.Log
import com.kizakiworks.pixelguise.core.decision.Mode
import com.kizakiworks.pixelguise.core.probe.ProbeKind
import com.kizakiworks.pixelguise.core.probe.ProbeMetadata
import com.kizakiworks.pixelguise.core.profile.ConfigKeys
import com.kizakiworks.pixelguise.hook.hooks.BuildPatcher
import com.kizakiworks.pixelguise.hook.hooks.FeatureHook
import com.kizakiworks.pixelguise.hook.hooks.SysPropHook
import com.kizakiworks.pixelguise.hook.report.ProbeSink
import com.kizakiworks.pixelguise.hook.report.XposedProbeSink
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

class ModuleEntry : XposedModule() {

    private val hooksInstalled = AtomicBoolean(false)
    private val buildPatched = AtomicBoolean(false)
    private val activeHandles = CopyOnWriteArrayList<XposedInterface.HookHandle>()

    @Volatile
    private var configLoader: ConfigLoader? = null

    @Volatile
    private var probeSink: ProbeSink? = null

    @Volatile
    private var targetDataDir: String? = null

    @Volatile
    private var targetVersionName: String? = null

    @Volatile
    private var targetVersionCode: Long? = null

    override fun onModuleLoaded(param: XposedModuleInterface.ModuleLoadedParam) {
        log(
            Log.INFO,
            ConfigKeys.LOG_TAG,
            "Module loaded in process=${param.processName} (framework=$frameworkName $frameworkVersion/$frameworkVersionCode, api=$apiVersion, sdk=${Build.VERSION.SDK_INT})",
        )
    }

    override fun onPackageLoaded(param: XposedModuleInterface.PackageLoadedParam) {
        if (!isTargetMainPackage(param.packageName, param.isFirstPackage)) return
        val loader = ensureLoader()
        val cfg = loader.current()
        captureAppInfo(param.applicationInfo)
        val sink = ensureSink(loader)
        if (cfg.mode == Mode.ACTIVE && buildPatched.compareAndSet(false, true)) {
            BuildPatcher.applyIfActive(cfg.mode, cfg.debugLogging, cfg.profile, this, sink)
        }
    }

    override fun onPackageReady(param: XposedModuleInterface.PackageReadyParam) {
        if (!isTargetMainPackage(param.packageName, param.isFirstPackage)) return

        val loader = ensureLoader()
        val cfg = loader.current()
        captureAppInfo(param.applicationInfo)
        val sink = ensureSink(loader)

        if (!cfg.shouldInstallHooks) {
            log(Log.INFO, ConfigKeys.LOG_TAG, "Spoof=OFF & Debug=OFF; skipping hooks for ${param.packageName}")
            return
        }

        if (cfg.mode == Mode.ACTIVE && buildPatched.compareAndSet(false, true)) {
            BuildPatcher.applyIfActive(cfg.mode, cfg.debugLogging, cfg.profile, this, sink)
        } else if (cfg.debugLogging) {
            BuildPatcher.snapshot(sink)
        }

        if (hooksInstalled.compareAndSet(false, true)) {
            val featureHandles = FeatureHook(loader::current, sink).install(this, param.classLoader)
            val propHandles = SysPropHook(loader::current, sink).install(this, param.classLoader)
            activeHandles.addAll(featureHandles)
            activeHandles.addAll(propHandles)
            log(
                Log.INFO,
                ConfigKeys.LOG_TAG,
                "Hooks installed for ${param.packageName}: feature=${featureHandles.size}, sysprop=${propHandles.size}, mode=${cfg.mode}, debug=${cfg.debugLogging}, profile=${cfg.profileId}, rev=${cfg.configRev}",
            )
            if (cfg.debugLogging) {
                sink.recordImmediate(
                    kind = ProbeKind.MODULE_LOADED,
                    key = param.packageName,
                    original = "feature=${featureHandles.size},sysprop=${propHandles.size}",
                    returned = "mode=${cfg.mode},debug=${cfg.debugLogging},rev=${cfg.configRev}",
                )
            }
        }
    }

    override fun onHotReloading(param: XposedModuleInterface.HotReloadingParam): Boolean {
        log(Log.INFO, ConfigKeys.LOG_TAG, "Hot reloading: shutting down old generation resources")
        configLoader?.stopWatching()
        probeSink?.shutdown()
        return true
    }

    override fun onHotReloaded(param: XposedModuleInterface.HotReloadedParam) {
        param.oldHookHandles.forEach { runCatching { it.unhook() } }
        activeHandles.clear()
        hooksInstalled.set(false)
        val loader = ensureLoader()
        val sink = ensureSink(loader)
        val cfg = loader.current()
        if (cfg.shouldInstallHooks) {
            val cl = javaClass.classLoader ?: ClassLoader.getSystemClassLoader()
            activeHandles.addAll(FeatureHook(loader::current, sink).install(this, cl))
            activeHandles.addAll(SysPropHook(loader::current, sink).install(this, cl))
            hooksInstalled.set(true)
        }
        log(
            Log.INFO,
            ConfigKeys.LOG_TAG,
            "Hot reloaded in process=${param.processName}, activeHooks=${activeHandles.size}",
        )
    }

    private fun isTargetMainPackage(packageName: String, isFirstPackage: Boolean): Boolean =
        packageName == ConfigKeys.TARGET_PACKAGE && isFirstPackage

    private fun ensureLoader(): ConfigLoader {
        configLoader?.let { return it }
        val created = ConfigLoader(this)
        created.loadAndWatch()
        configLoader = created
        return created
    }

    private fun ensureSink(loader: ConfigLoader): ProbeSink {
        probeSink?.let { return it }
        val created = XposedProbeSink(
            xposed = this,
            metadataProvider = {
                val cfg = loader.current()
                ProbeMetadata(
                    photosVersionName = targetVersionName,
                    photosVersionCode = targetVersionCode,
                    frameworkName = runCatching { frameworkName }.getOrDefault("unknown"),
                    frameworkVersion = runCatching { frameworkVersion }.getOrDefault("unknown"),
                    frameworkVersionCode = runCatching { frameworkVersionCode }.getOrDefault(0L),
                    apiVersion = runCatching { apiVersion }.getOrDefault(0),
                    androidSdk = Build.VERSION.SDK_INT,
                    mode = cfg.mode,
                    debugLogging = cfg.debugLogging,
                    profileId = cfg.profileId,
                    configRev = cfg.configRev,
                )
            },
            jsonlFileProvider = {
                val dir = targetDataDir ?: return@XposedProbeSink null
                val ver = targetVersionCode ?: 0L
                File(File(dir, "files/pixelguise"), "probe-$ver.jsonl")
            },
        )
        probeSink = created
        return created
    }

    private fun captureAppInfo(appInfo: ApplicationInfo) {
        targetDataDir = appInfo.dataDir
        if (targetVersionCode == null) {
            targetVersionCode = runCatching {
                val field = ApplicationInfo::class.java.getDeclaredField("longVersionCode")
                field.isAccessible = true
                (field.get(appInfo) as? Long) ?: 0L
            }.getOrDefault(0L)
        }
    }
}
