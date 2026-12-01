package com.kizakiworks.pixelguise.core.decision

import kotlinx.serialization.Serializable

@Serializable
enum class Mode {
    OFF,
    ACTIVE,
    ;

    val isSpoofing: Boolean get() = this == ACTIVE

    companion object {
        fun parseOrDefault(raw: String?, fallback: Mode = OFF): Mode {
            if (raw.isNullOrBlank()) return fallback
            return when (raw.trim().uppercase()) {
                "ACTIVE", "SPOOF", "ON", "TRUE" -> ACTIVE
                "OFF", "PROBE", "FALSE" -> OFF
                else -> fallback
            }
        }
    }
}
