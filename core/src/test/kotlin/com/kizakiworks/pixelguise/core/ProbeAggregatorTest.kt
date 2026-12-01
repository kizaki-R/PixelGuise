package com.kizakiworks.pixelguise.core

import com.kizakiworks.pixelguise.core.decision.Mode
import com.kizakiworks.pixelguise.core.probe.DiagnosticContext
import com.kizakiworks.pixelguise.core.probe.ProbeAggregator
import com.kizakiworks.pixelguise.core.probe.ProbeEvent
import com.kizakiworks.pixelguise.core.probe.ProbeKind
import com.kizakiworks.pixelguise.core.probe.ProbeMetadata
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProbeAggregatorTest {
    private val meta = ProbeMetadata(
        photosVersionName = "7.0.0",
        photosVersionCode = 70000L,
        frameworkName = "LSPosed",
        frameworkVersion = "2.2.1",
        frameworkVersionCode = 7912L,
        apiVersion = 102,
        androidSdk = 37,
        mode = Mode.ACTIVE,
        debugLogging = true,
        profileId = "pixel-2016",
        configRev = 3,
    )

    @Test
    fun deduplicatesAndFlushesOnThresholds() {
        var now = 1_000L
        val agg = ProbeAggregator(maxPendingEvents = 3, flushIntervalMs = 5_000L, clockMs = { now })

        assertTrue(agg.isFirstOccurrence(ProbeKind.FEATURE, "FLAG_A"))
        assertNull(agg.record(ProbeEvent(1_000L, ProbeKind.FEATURE, "FLAG_A", "false", "false", "caller1")) { meta })
        assertFalse(agg.isFirstOccurrence(ProbeKind.FEATURE, "FLAG_A"))

        now = 2_000L
        assertNull(agg.record(ProbeEvent(2_000L, ProbeKind.FEATURE, "FLAG_A", "false", "false", null)) { meta })

        now = 3_000L
        val batch = agg.record(ProbeEvent(3_000L, ProbeKind.SYSPROP, "ro.product.model", "X", "X", null)) { meta }
        assertNotNull(batch)
        assertEquals(2, batch!!.entries.size)
        val flagA = batch.entries.first { it.key == "FLAG_A" }
        assertEquals(2, flagA.count)
        assertEquals("caller1", flagA.caller)
    }

    @Test
    fun formatsIssueReportWithErrorsFirst() {
        val agg = ProbeAggregator(maxPendingEvents = 10, flushIntervalMs = 5_000L, clockMs = { 10_000L })
        agg.record(ProbeEvent(10_000L, ProbeKind.FEATURE, "PIXEL_EXPERIENCE", "false", "true", null)) { meta }
        agg.record(ProbeEvent(10_001L, ProbeKind.HOOK_FAILED, "Build.MODEL", null, "IllegalAccessException", null)) { meta }
        val batch = agg.flushIfNonEmpty(meta)!!

        val logLine = "2026-11-30 I/PixelGuise: " + ProbeAggregator.formatLogLine(batch)
        val parsed = ProbeAggregator.parseJsonLines(logLine)
        assertEquals(1, parsed.size)

        val merged = ProbeAggregator.mergeEntries(parsed)
        // HOOK_FAILED must sort first
        assertEquals(ProbeKind.HOOK_FAILED, merged.first().kind)

        val report = ProbeAggregator.formatIssueReport(
            DiagnosticContext(
                appVersion = "1.0.0 (10000)",
                androidRelease = "17",
                androidSdk = 37,
                deviceModel = "TEST-DEVICE",
                frameworkSummary = "LSPosed 2.2.1 (API 102)",
                frameworkConnected = true,
                photosInScope = true,
                photosVersion = "7.0.0 (70000)",
                spoofEnabled = true,
                debugLogging = true,
                profileId = "pixel-2016",
                configRev = 3,
            ),
            parsed,
        )
        assertTrue(report.contains("錯誤線索（HOOK_FAILED：1 項）"))
        assertTrue(report.contains("Build.MODEL"))
        assertTrue(report.contains("PIXEL_EXPERIENCE"))
    }
}
