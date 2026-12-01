package com.kizakiworks.pixelguise.core.decision

sealed interface PropDecision {
    data object Passthrough : PropDecision
    data class Override(val value: String) : PropDecision
}

class PropDecider(
    private val mode: Mode,
    private val debugLogging: Boolean,
    private val overrides: Map<String, String>,
) {
    companion object {
        val OBSERVED_PREFIXES = listOf(
            "ro.product.",
            "ro.build.",
            "ro.vendor.",
            "ro.soc.",
            "ro.hardware",
        )

        fun isObservedKey(key: String?): Boolean {
            if (key.isNullOrBlank()) return false
            return OBSERVED_PREFIXES.any { prefix -> key.startsWith(prefix) }
        }

        fun parseBooleanOrNull(raw: String): Boolean? = when (raw.trim().lowercase()) {
            "1", "y", "yes", "true", "on" -> true
            "0", "n", "no", "false", "off" -> false
            else -> null
        }

        fun parseIntOrNull(raw: String): Int? = raw.trim().toIntOrNull()

        fun parseLongOrNull(raw: String): Long? = raw.trim().toLongOrNull()
    }

    fun decide(key: String?): PropDecision {
        if (key.isNullOrBlank()) return PropDecision.Passthrough
        return when (mode) {
            Mode.OFF -> PropDecision.Passthrough
            Mode.ACTIVE -> overrides[key]?.let { PropDecision.Override(it) } ?: PropDecision.Passthrough
        }
    }

    fun shouldRecord(key: String?, decision: PropDecision): Boolean {
        if (key.isNullOrBlank() || !debugLogging) return false
        return decision is PropDecision.Override || isObservedKey(key)
    }
}
