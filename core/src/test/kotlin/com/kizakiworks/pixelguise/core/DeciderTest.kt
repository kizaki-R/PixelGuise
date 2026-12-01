package com.kizakiworks.pixelguise.core

import com.kizakiworks.pixelguise.core.decision.FeatureDecider
import com.kizakiworks.pixelguise.core.decision.FeatureDecision
import com.kizakiworks.pixelguise.core.decision.Mode
import com.kizakiworks.pixelguise.core.decision.PropDecider
import com.kizakiworks.pixelguise.core.decision.PropDecision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeciderTest {
    private val catalog = setOf("FLAG_2016", "FLAG_2020", "FLAG_2024")
    private val enable = setOf("FLAG_2016")

    @Test
    fun featureDeciderFourQuadrantTruthTable() {
        // 1. OFF + debug=false: passthrough, no logging
        val offQuiet = FeatureDecider(Mode.OFF, debugLogging = false, enable, catalog)
        assertEquals(FeatureDecision.Passthrough, offQuiet.decide("FLAG_2016"))
        assertFalse(offQuiet.shouldRecord("FLAG_2016", FeatureDecision.Passthrough))

        // 2. OFF + debug=true: passthrough, records all queries for bug triage
        val offDebug = FeatureDecider(Mode.OFF, debugLogging = true, enable, catalog)
        assertEquals(FeatureDecision.Passthrough, offDebug.decide("FLAG_2016"))
        assertEquals(FeatureDecision.Passthrough, offDebug.decide("UNKNOWN"))
        assertTrue(offDebug.shouldRecord("FLAG_2016", FeatureDecision.Passthrough))
        assertTrue(offDebug.shouldRecord("UNKNOWN", FeatureDecision.Passthrough))

        // 3. ACTIVE + debug=false: spoofs flags, no routine per-call logging
        val activeQuiet = FeatureDecider(Mode.ACTIVE, debugLogging = false, enable, catalog)
        assertEquals(FeatureDecision.Override(true), activeQuiet.decide("FLAG_2016"))
        assertEquals(FeatureDecision.Override(false), activeQuiet.decide("FLAG_2020"))
        assertEquals(FeatureDecision.Passthrough, activeQuiet.decide("CAMERA_FLASH"))
        assertFalse(activeQuiet.shouldRecord("FLAG_2016", FeatureDecision.Override(true)))

        // 4. ACTIVE + debug=true: spoofs flags AND records queries
        val activeDebug = FeatureDecider(Mode.ACTIVE, debugLogging = true, enable, catalog)
        assertEquals(FeatureDecision.Override(true), activeDebug.decide("FLAG_2016"))
        assertTrue(activeDebug.shouldRecord("FLAG_2016", FeatureDecision.Override(true)))
        assertTrue(activeDebug.shouldRecord("CAMERA_FLASH", FeatureDecision.Passthrough))
    }

    @Test
    fun propDeciderWhitelistAndOverrides() {
        val overrides = mapOf("ro.product.model" to "Pixel", "ro.vendor.test" to "1")

        val offDebug = PropDecider(Mode.OFF, debugLogging = true, overrides)
        assertEquals(PropDecision.Passthrough, offDebug.decide("ro.product.model"))
        assertTrue(offDebug.shouldRecord("ro.product.model", PropDecision.Passthrough))
        assertFalse(offDebug.shouldRecord("persist.sys.timezone", PropDecision.Passthrough))

        val activeQuiet = PropDecider(Mode.ACTIVE, debugLogging = false, overrides)
        assertEquals(PropDecision.Override("Pixel"), activeQuiet.decide("ro.product.model"))
        assertFalse(activeQuiet.shouldRecord("ro.product.model", PropDecision.Override("Pixel")))

        val activeDebug = PropDecider(Mode.ACTIVE, debugLogging = true, overrides)
        assertEquals(PropDecision.Override("Pixel"), activeDebug.decide("ro.product.model"))
        assertTrue(activeDebug.shouldRecord("ro.product.model", PropDecision.Override("Pixel")))

        assertEquals(true, PropDecider.parseBooleanOrNull("1"))
        assertEquals(false, PropDecider.parseBooleanOrNull("false"))
        assertNull(PropDecider.parseBooleanOrNull("maybe"))
        assertEquals(42, PropDecider.parseIntOrNull("42"))
        assertNull(PropDecider.parseIntOrNull("abc"))
    }
}
