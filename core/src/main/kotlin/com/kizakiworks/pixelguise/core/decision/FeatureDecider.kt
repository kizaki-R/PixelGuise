package com.kizakiworks.pixelguise.core.decision

sealed interface FeatureDecision {
    data object Passthrough : FeatureDecision
    data class Override(val value: Boolean) : FeatureDecision
}

class FeatureDecider(
    private val mode: Mode,
    private val debugLogging: Boolean,
    private val enableFeatures: Set<String>,
    private val catalogFeatures: Set<String>,
) {
    fun decide(featureName: String?): FeatureDecision {
        if (featureName.isNullOrBlank()) return FeatureDecision.Passthrough
        return when (mode) {
            Mode.OFF -> FeatureDecision.Passthrough
            Mode.ACTIVE -> when {
                featureName in enableFeatures -> FeatureDecision.Override(true)
                featureName in catalogFeatures -> FeatureDecision.Override(false)
                else -> FeatureDecision.Passthrough
            }
        }
    }

    /**
     * Records queries when debug logging is enabled:
     * - OFF + debugLogging: records all feature queries (passthrough observation for bug triage).
     * - ACTIVE + debugLogging: records all feature queries (both overridden and passthrough).
     * - debugLogging == false: no routine per-call logging to minimize overhead.
     */
    fun shouldRecord(featureName: String?, decision: FeatureDecision): Boolean {
        if (featureName.isNullOrBlank() || !debugLogging) return false
        return when (mode) {
            Mode.OFF -> true
            Mode.ACTIVE -> true
        }
    }
}
