package com.kizakiworks.pixelguise.hook.hooks

import android.os.Build
import android.util.Log
import com.kizakiworks.pixelguise.core.decision.Mode
import com.kizakiworks.pixelguise.core.probe.ProbeKind
import com.kizakiworks.pixelguise.core.profile.ConfigKeys
import com.kizakiworks.pixelguise.core.profile.DeviceProfile
import com.kizakiworks.pixelguise.hook.report.ProbeSink
import com.kizakiworks.pixelguise.hook.util.Reflect
import io.github.libxposed.api.XposedInterface

object BuildPatcher {
    val PATCHABLE_FIELDS = listOf(
        "MANUFACTURER",
        "BRAND",
        "MODEL",
        "DEVICE",
        "PRODUCT",
        "FINGERPRINT",
    )

    fun snapshot(sink: ProbeSink) {
        for (fieldName in PATCHABLE_FIELDS) {
            val value = Reflect.getStaticFieldString(Build::class.java, fieldName).getOrNull()
            sink.record(
                kind = ProbeKind.BUILD_SNAPSHOT,
                key = "Build.$fieldName",
                original = value,
                returned = value,
                captureCaller = false,
            )
        }
        sink.record(
            kind = ProbeKind.BUILD_SNAPSHOT,
            key = "Build.VERSION.SDK_INT",
            original = Build.VERSION.SDK_INT.toString(),
            returned = Build.VERSION.SDK_INT.toString(),
            captureCaller = false,
        )
    }

    fun applyIfActive(
        mode: Mode,
        debugLogging: Boolean,
        profile: DeviceProfile?,
        xposed: XposedInterface,
        sink: ProbeSink,
    ) {
        if (mode != Mode.ACTIVE || profile == null) return

        var patchedCount = 0
        val usedStrategies = LinkedHashSet<String>()
        for (fieldName in PATCHABLE_FIELDS) {
            val targetValue = profile.build[fieldName] ?: continue
            val result = Reflect.setStaticFieldStringDetailed(Build::class.java, fieldName, targetValue)
            result.onSuccess { outcome ->
                patchedCount += 1
                usedStrategies += outcome.strategy
                if (debugLogging) {
                    sink.record(
                        kind = ProbeKind.BUILD_SNAPSHOT,
                        key = "Build.$fieldName",
                        original = outcome.previous,
                        returned = targetValue,
                        captureCaller = false,
                    )
                }
            }.onFailure { err ->
                xposed.log(
                    Log.ERROR,
                    ConfigKeys.LOG_TAG,
                    "Failed to patch Build.$fieldName: ${err.message}",
                    err,
                )
                sink.recordImmediate(
                    kind = ProbeKind.HOOK_FAILED,
                    key = "Build.$fieldName",
                    original = null,
                    returned = "${err.javaClass.simpleName}: ${err.message}",
                )
            }
        }
        xposed.log(
            Log.INFO,
            ConfigKeys.LOG_TAG,
            "BuildPatcher applied $patchedCount/${PATCHABLE_FIELDS.size} fields (strategies=$usedStrategies) for profile=${profile.id}",
        )
    }
}
