package com.kizakiworks.pixelguise.hook.hooks

import com.kizakiworks.pixelguise.core.decision.PropDecider
import com.kizakiworks.pixelguise.core.decision.PropDecision
import com.kizakiworks.pixelguise.core.probe.ProbeKind
import com.kizakiworks.pixelguise.core.profile.RuntimeConfig
import com.kizakiworks.pixelguise.hook.report.ProbeSink
import com.kizakiworks.pixelguise.hook.util.CallSite
import com.kizakiworks.pixelguise.hook.util.Reflect
import com.kizakiworks.pixelguise.hook.util.SafeHook
import io.github.libxposed.api.XposedInterface

class SysPropHook(
    private val configProvider: () -> RuntimeConfig,
    private val sink: ProbeSink,
) {
    private val inHook = ThreadLocal.withInitial { false }

    enum class ReturnType {
        STRING,
        INT,
        LONG,
        BOOLEAN,
    }

    fun install(xposed: XposedInterface, classLoader: ClassLoader): List<XposedInterface.HookHandle> {
        val handles = mutableListOf<XposedInterface.HookHandle>()
        val spClass = Reflect.findClassOrNull("android.os.SystemProperties", classLoader)
            ?: Reflect.findClassOrNull("android.os.SystemProperties")
        if (spClass == null) {
            sink.recordImmediate(
                kind = ProbeKind.HOOK_FAILED,
                key = "SysPropHook.class",
                original = "android.os.SystemProperties",
                returned = "ClassNotFound",
            )
            return handles
        }

        val targets = listOf(
            Triple("pixelguise.sysprop.get1", ReturnType.STRING, Reflect.findDeclaredMethodOrNull(spClass, "get", String::class.java)),
            Triple("pixelguise.sysprop.get2", ReturnType.STRING, Reflect.findDeclaredMethodOrNull(spClass, "get", String::class.java, String::class.java)),
            Triple("pixelguise.sysprop.getInt", ReturnType.INT, Reflect.findDeclaredMethodOrNull(spClass, "getInt", String::class.java, Int::class.javaPrimitiveType!!)),
            Triple("pixelguise.sysprop.getLong", ReturnType.LONG, Reflect.findDeclaredMethodOrNull(spClass, "getLong", String::class.java, Long::class.javaPrimitiveType!!)),
            Triple("pixelguise.sysprop.getBoolean", ReturnType.BOOLEAN, Reflect.findDeclaredMethodOrNull(spClass, "getBoolean", String::class.java, Boolean::class.javaPrimitiveType!!)),
        )

        for ((hookId, returnType, method) in targets) {
            if (method == null) continue
            SafeHook.install(xposed, method, hookId, sink) { site ->
                handle(site, returnType, configProvider(), sink)
            }?.let { handles += it }
        }
        return handles
    }

    internal fun handle(
        site: CallSite,
        returnType: ReturnType,
        config: RuntimeConfig,
        sink: ProbeSink?,
    ): Any? {
        if (!config.shouldInstallHooks || inHook.get() == true) {
            return site.proceed()
        }
        inHook.set(true)
        try {
            val key = site.arg(0) as? String
            val overrides = config.profile?.systemProps.orEmpty()
            val decider = PropDecider(config.mode, config.debugLogging, overrides)
            val decision = decider.decide(key)

            val original = site.proceed()
            val returned: Any? = when (decision) {
                PropDecision.Passthrough -> original
                is PropDecision.Override -> convertOverride(decision.value, returnType, original)
            }

            if (key != null && decider.shouldRecord(key, decision)) {
                sink?.record(
                    kind = ProbeKind.SYSPROP,
                    key = key,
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

    private fun convertOverride(raw: String, returnType: ReturnType, fallback: Any?): Any? = when (returnType) {
        ReturnType.STRING -> raw
        ReturnType.INT -> PropDecider.parseIntOrNull(raw) ?: fallback
        ReturnType.LONG -> PropDecider.parseLongOrNull(raw) ?: fallback
        ReturnType.BOOLEAN -> PropDecider.parseBooleanOrNull(raw) ?: fallback
    }
}
