package com.kizakiworks.pixelguise.hook.hooks

import com.kizakiworks.pixelguise.core.decision.FeatureDecider
import com.kizakiworks.pixelguise.core.decision.FeatureDecision
import com.kizakiworks.pixelguise.core.probe.ProbeKind
import com.kizakiworks.pixelguise.core.profile.RuntimeConfig
import com.kizakiworks.pixelguise.hook.report.ProbeSink
import com.kizakiworks.pixelguise.hook.util.CallSite
import com.kizakiworks.pixelguise.hook.util.Reflect
import com.kizakiworks.pixelguise.hook.util.SafeHook
import io.github.libxposed.api.XposedInterface

class FeatureHook(
    private val configProvider: () -> RuntimeConfig,
    private val sink: ProbeSink,
) {
    private val inHook = ThreadLocal.withInitial { false }

    fun install(xposed: XposedInterface, classLoader: ClassLoader): List<XposedInterface.HookHandle> {
        val handles = mutableListOf<XposedInterface.HookHandle>()
        val apmClass = Reflect.findClassOrNull("android.app.ApplicationPackageManager", classLoader)
            ?: Reflect.findClassOrNull("android.app.ApplicationPackageManager")
        if (apmClass == null) {
            sink.recordImmediate(
                kind = ProbeKind.HOOK_FAILED,
                key = "FeatureHook.class",
                original = "android.app.ApplicationPackageManager",
                returned = "ClassNotFound",
            )
            return handles
        }

        val m1 = Reflect.findDeclaredMethodOrNull(apmClass, "hasSystemFeature", String::class.java)
        val m2 = Reflect.findDeclaredMethodOrNull(
            apmClass,
            "hasSystemFeature",
            String::class.java,
            Int::class.javaPrimitiveType!!,
        )

        if (m1 != null) {
            SafeHook.install(xposed, m1, "pixelguise.hasSystemFeature.1", sink) { site ->
                handle(site, configProvider(), sink)
            }?.let { handles += it }
        }
        if (m2 != null) {
            SafeHook.install(xposed, m2, "pixelguise.hasSystemFeature.2", sink) { site ->
                handle(site, configProvider(), sink)
            }?.let { handles += it }
        }
        return handles
    }

    internal fun handle(site: CallSite, config: RuntimeConfig, sink: ProbeSink?): Any? {
        if (!config.shouldInstallHooks || inHook.get() == true) {
            return site.proceed()
        }
        inHook.set(true)
        try {
            val featureName = site.arg(0) as? String
            val enableSet = config.profile?.features?.enable?.toSet().orEmpty()
            val decider = FeatureDecider(config.mode, config.debugLogging, enableSet, config.catalogFeatures)
            val decision = decider.decide(featureName)

            val original = site.proceed()
            val returned = when (decision) {
                FeatureDecision.Passthrough -> original
                is FeatureDecision.Override -> decision.value
            }

            if (featureName != null && decider.shouldRecord(featureName, decision)) {
                sink?.record(
                    kind = ProbeKind.FEATURE,
                    key = featureName,
                    original = original?.toString(),
                    returned = returned?.toString(),
                    captureCaller = config.captureStack,
                )
            }
            return returned
        } finally {
            inHook.set(false)
        }
    }
}
