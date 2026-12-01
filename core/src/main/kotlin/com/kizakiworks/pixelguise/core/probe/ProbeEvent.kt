package com.kizakiworks.pixelguise.core.probe

import com.kizakiworks.pixelguise.core.decision.Mode
import kotlinx.serialization.Serializable

@Serializable
enum class ProbeKind {
    FEATURE,
    SYSPROP,
    BUILD_SNAPSHOT,
    HOOK_FAILED,
    MODULE_LOADED,
}

@Serializable
data class ProbeEvent(
    val t: Long,
    val kind: ProbeKind,
    val key: String,
    val original: String? = null,
    val returned: String? = null,
    val caller: String? = null,
)

@Serializable
data class ProbeAggregatedEntry(
    val kind: ProbeKind,
    val key: String,
    val count: Int,
    val firstSeenMs: Long,
    val lastSeenMs: Long,
    val original: String? = null,
    val returned: String? = null,
    val caller: String? = null,
)

@Serializable
data class ProbeMetadata(
    val photosVersionName: String? = null,
    val photosVersionCode: Long? = null,
    val frameworkName: String = "unknown",
    val frameworkVersion: String = "unknown",
    val frameworkVersionCode: Long = 0L,
    val apiVersion: Int = 0,
    val androidSdk: Int = 0,
    val mode: Mode = Mode.OFF,
    val debugLogging: Boolean = false,
    val profileId: String = "",
    val configRev: Int = 0,
)

@Serializable
data class ProbeBatch(
    val flushedAtMs: Long,
    val metadata: ProbeMetadata,
    val entries: List<ProbeAggregatedEntry>,
)
