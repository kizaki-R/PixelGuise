package com.kizakiworks.pixelguise.hook

import com.kizakiworks.pixelguise.core.decision.Mode
import com.kizakiworks.pixelguise.core.probe.ProbeKind
import com.kizakiworks.pixelguise.core.profile.DeviceProfile
import com.kizakiworks.pixelguise.core.profile.FeatureSelection
import com.kizakiworks.pixelguise.core.profile.RuntimeConfig
import com.kizakiworks.pixelguise.hook.hooks.FeatureHook
import com.kizakiworks.pixelguise.hook.hooks.SysPropHook
import com.kizakiworks.pixelguise.hook.report.ProbeSink
import com.kizakiworks.pixelguise.hook.util.CallSite
import com.kizakiworks.pixelguise.hook.util.SafeHook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HookLogicTest {

    private class FakeSink : ProbeSink {
        data class Entry(val kind: ProbeKind, val key: String, val original: String?, val returned: String?)
        val entries = mutableListOf<Entry>()

        override fun record(kind: ProbeKind, key: String, original: String?, returned: String?, captureCaller: Boolean) {
            entries += Entry(kind, key, original, returned)
        }

        override fun recordImmediate(kind: ProbeKind, key: String, original: String?, returned: String?) {
            entries += Entry(kind, key, original, returned)
        }

        override fun flushNow() = Unit
        override fun shutdown() = Unit
    }

    private class FakeCallSite(
        override val args: List<Any?>,
        private val action: () -> Any?,
    ) : CallSite {
        var proceedCalls = 0
        override fun proceed(): Any? {
            proceedCalls += 1
            return action()
        }
    }

    private val sampleProfile = DeviceProfile(
        id = "pixel-2016",
        displayName = "Pixel",
        build = mapOf(
            "MANUFACTURER" to "Google",
            "BRAND" to "google",
            "MODEL" to "Pixel",
            "DEVICE" to "sailfish",
            "PRODUCT" to "sailfish",
            "FINGERPRINT" to "google/sailfish/sailfish:10/QP1A.191005.007.A3/5972272:user/release-keys",
        ),
        systemProps = mapOf(
            "ro.product.model" to "Pixel",
            "ro.vendor.num" to "42",
            "ro.vendor.flag" to "true",
            "ro.vendor.badint" to "not-an-int",
        ),
        features = FeatureSelection(enable = listOf("FLAG_2016")),
    )

    @Test
    fun safeHookFallsBackToOriginalOnHandlerCrash() {
        val sink = FakeSink()
        val site = FakeCallSite(listOf("arg")) { "ORIGINAL_VALUE" }
        val result = SafeHook.executeSafely("test.hook", site, sink) {
            error("simulated bug in hook handler")
        }
        assertEquals("ORIGINAL_VALUE", result)
        assertEquals(1, site.proceedCalls)
        assertTrue(sink.entries.any { it.kind == ProbeKind.HOOK_FAILED && it.key == "test.hook" })
    }

    @Test(expected = IllegalStateException::class)
    fun safeHookRethrowsOriginalMethodException() {
        val sink = FakeSink()
        val site = FakeCallSite(emptyList()) { throw IllegalStateException("app exception") }
        SafeHook.executeSafely("test.hook", site, sink) { it.proceed() }
    }

    @Test
    fun featureHookPreventsReentrantDoubleCountingInDebugObservation() {
        val sink = FakeSink()
        val cfg = RuntimeConfig(
            mode = Mode.OFF,
            debugLogging = true,
            profileId = "pixel-2016",
            configRev = 1,
            captureStack = false,
            profile = sampleProfile,
            catalogFeatures = setOf("FLAG_2016", "FLAG_2020"),
        )
        val hook = FeatureHook({ cfg }, sink)

        val outerSite = FakeCallSite(listOf("FLAG_2016")) {
            val innerSite = FakeCallSite(listOf("FLAG_2016", 0)) { false }
            hook.handle(innerSite, cfg, sink)
        }

        val res = hook.handle(outerSite, cfg, sink)
        assertEquals(false, res)
        assertEquals(1, sink.entries.size)
        assertEquals("FLAG_2016", sink.entries.first().key)
    }

    @Test
    fun featureHookSpoofsQuietlyWhenDebugDisabled() {
        val sink = FakeSink()
        val cfg = RuntimeConfig(
            mode = Mode.ACTIVE,
            debugLogging = false,
            profileId = "pixel-2016",
            configRev = 2,
            captureStack = false,
            profile = sampleProfile,
            catalogFeatures = setOf("FLAG_2016", "FLAG_2020"),
        )
        val hook = FeatureHook({ cfg }, sink)

        assertEquals(true, hook.handle(FakeCallSite(listOf("FLAG_2016")) { false }, cfg, sink))
        assertEquals(false, hook.handle(FakeCallSite(listOf("FLAG_2020")) { true }, cfg, sink))
        assertEquals(true, hook.handle(FakeCallSite(listOf("CAMERA_FLASH")) { true }, cfg, sink))
        assertEquals(0, sink.entries.size)
    }

    @Test
    fun sysPropHookHandlesTypedOverridesAndInvalidFallback() {
        val sink = FakeSink()
        val cfg = RuntimeConfig(
            mode = Mode.ACTIVE,
            debugLogging = true,
            profileId = "pixel-2016",
            configRev = 2,
            captureStack = false,
            profile = sampleProfile,
            catalogFeatures = emptySet(),
        )
        val hook = SysPropHook({ cfg }, sink)

        assertEquals("Pixel", hook.handle(FakeCallSite(listOf("ro.product.model", "")) { "HONOR" }, SysPropHook.ReturnType.STRING, cfg, sink))
        assertEquals(42, hook.handle(FakeCallSite(listOf("ro.vendor.num", 0)) { 7 }, SysPropHook.ReturnType.INT, cfg, sink))
        assertEquals(true, hook.handle(FakeCallSite(listOf("ro.vendor.flag", false)) { false }, SysPropHook.ReturnType.BOOLEAN, cfg, sink))
        assertEquals(99, hook.handle(FakeCallSite(listOf("ro.vendor.badint", 99)) { 99 }, SysPropHook.ReturnType.INT, cfg, sink))
        assertEquals(4, sink.entries.size)
    }
}
