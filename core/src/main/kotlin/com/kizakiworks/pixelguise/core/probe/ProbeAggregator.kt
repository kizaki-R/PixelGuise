package com.kizakiworks.pixelguise.core.probe

import com.kizakiworks.pixelguise.core.profile.ConfigKeys
import com.kizakiworks.pixelguise.core.profile.ProfileParser
import kotlinx.serialization.encodeToString

data class DiagnosticContext(
    val appVersion: String,
    val androidRelease: String,
    val androidSdk: Int,
    val deviceModel: String,
    val frameworkSummary: String,
    val frameworkConnected: Boolean,
    val photosInScope: Boolean,
    val photosVersion: String,
    val spoofEnabled: Boolean,
    val debugLogging: Boolean,
    val profileId: String,
    val configRev: Int,
)

class ProbeAggregator(
    private val maxPendingEvents: Int = DEFAULT_MAX_PENDING_EVENTS,
    private val flushIntervalMs: Long = DEFAULT_FLUSH_INTERVAL_MS,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {
    companion object {
        const val DEFAULT_MAX_PENDING_EVENTS = 200
        const val DEFAULT_FLUSH_INTERVAL_MS = 5_000L

        fun formatLogLine(batch: ProbeBatch): String =
            ConfigKeys.LOG_PREFIX + ProfileParser.compactJson.encodeToString(batch)

        fun formatJsonLine(batch: ProbeBatch): String =
            ProfileParser.compactJson.encodeToString(batch)

        fun parseJsonLines(raw: String): List<ProbeBatch> {
            val result = mutableListOf<ProbeBatch>()
            raw.lineSequence().forEach { rawLine ->
                val line = rawLine.trim()
                if (line.isEmpty()) return@forEach
                val jsonPart = when {
                    line.contains(ConfigKeys.LOG_PREFIX) -> line.substringAfter(ConfigKeys.LOG_PREFIX).trim()
                    line.startsWith("{") -> line
                    else -> return@forEach
                }
                runCatching {
                    ProfileParser.compactJson.decodeFromString<ProbeBatch>(jsonPart)
                }.onSuccess { result += it }
            }
            return result
        }

        fun mergeEntries(batches: List<ProbeBatch>): List<ProbeAggregatedEntry> {
            val merged = LinkedHashMap<Pair<ProbeKind, String>, ProbeAggregatedEntry>()
            for (batch in batches) {
                for (entry in batch.entries) {
                    val mapKey = entry.kind to entry.key
                    val existing = merged[mapKey]
                    if (existing == null) {
                        merged[mapKey] = entry
                    } else {
                        merged[mapKey] = existing.copy(
                            count = existing.count + entry.count,
                            firstSeenMs = minOf(existing.firstSeenMs, entry.firstSeenMs),
                            lastSeenMs = maxOf(existing.lastSeenMs, entry.lastSeenMs),
                            returned = entry.returned ?: existing.returned,
                            caller = existing.caller ?: entry.caller,
                        )
                    }
                }
            }
            return merged.values.sortedWith(
                compareBy<ProbeAggregatedEntry>(
                    { if (it.kind == ProbeKind.HOOK_FAILED) 0 else it.kind.ordinal + 1 },
                    { -it.count },
                    { it.key },
                ),
            )
        }

        fun formatMarkdownSummary(batches: List<ProbeBatch>): String {
            val sb = StringBuilder()
            sb.appendLine("# PixelGuise 除錯診斷摘要")
            sb.appendLine()
            val latestMeta = batches.lastOrNull()?.metadata
            if (latestMeta != null) {
                sb.appendLine("- 相簿版本：`${latestMeta.photosVersionName ?: "unknown"}` (`${latestMeta.photosVersionCode ?: 0}`)")
                sb.appendLine("- 框架：`${latestMeta.frameworkName} ${latestMeta.frameworkVersion}` (API `${latestMeta.apiVersion}`)")
                sb.appendLine("- Android SDK：`${latestMeta.androidSdk}`")
                sb.appendLine("- 狀態 / 除錯 / 機型 / rev：`${latestMeta.mode}` / `debug=${latestMeta.debugLogging}` / `${latestMeta.profileId.ifBlank { "none" }}` / `${latestMeta.configRev}`")
                sb.appendLine()
            }
            appendEntriesTable(sb, mergeEntries(batches))
            return sb.toString()
        }

        /**
         * Builds a privacy-safe diagnostic report suitable for pasting into a bug report / GitHub Issue.
         */
        fun formatIssueReport(context: DiagnosticContext, batches: List<ProbeBatch>): String {
            val sb = StringBuilder()
            sb.appendLine("## PixelGuise 問題回報診斷報告")
            sb.appendLine()
            sb.appendLine("### 環境資訊")
            sb.appendLine("- PixelGuise：`${context.appVersion}`")
            sb.appendLine("- Android：`${context.androidRelease}` (API `${context.androidSdk}`) · `${context.deviceModel}`")
            sb.appendLine("- Xposed 框架：`${context.frameworkSummary}` (connected=`${context.frameworkConnected}`, photosInScope=`${context.photosInScope}`)")
            sb.appendLine("- Google 相簿：`${context.photosVersion}`")
            sb.appendLine("- 設定：`spoof=${context.spoofEnabled}`, `debug=${context.debugLogging}`, `profile=${context.profileId}`, `rev=${context.configRev}`")
            sb.appendLine()

            val merged = mergeEntries(batches)
            val errors = merged.filter { it.kind == ProbeKind.HOOK_FAILED }
            if (errors.isNotEmpty()) {
                sb.appendLine("### 錯誤線索（HOOK_FAILED：${errors.size} 項）")
                errors.forEach { e ->
                    sb.appendLine("- `${e.key}` (×${e.count}): `${e.returned ?: "unknown"}`")
                }
                sb.appendLine()
            }

            if (merged.isEmpty()) {
                sb.appendLine("### 觀測事件")
                sb.appendLine("_尚未匯入 PIXELGUISE| 記錄。請先開啟除錯記錄並重啟 Google 相簿後再匯入。_")
            } else {
                sb.appendLine("### 觀測事件摘要（共 ${merged.size} 筆）")
                appendEntriesTable(sb, merged)
            }
            return sb.toString()
        }

        private fun appendEntriesTable(sb: StringBuilder, entries: List<ProbeAggregatedEntry>) {
            sb.appendLine("| Kind | Key | Count | Original | Returned |")
            sb.appendLine("|---|---|---:|---|---|")
            for (e in entries) {
                sb.appendLine(
                    "| ${e.kind} | `${e.key}` | ${e.count} | `${e.original ?: "null"}` | `${e.returned ?: "null"}` |",
                )
            }
        }
    }

    private data class MutableBucket(
        val kind: ProbeKind,
        val key: String,
        var count: Int,
        val firstSeenMs: Long,
        var lastSeenMs: Long,
        var original: String?,
        var returned: String?,
        val caller: String?,
    ) {
        fun toImmutable() = ProbeAggregatedEntry(
            kind = kind,
            key = key,
            count = count,
            firstSeenMs = firstSeenMs,
            lastSeenMs = lastSeenMs,
            original = original,
            returned = returned,
            caller = caller,
        )
    }

    private val lock = Any()
    private val buckets = LinkedHashMap<Pair<ProbeKind, String>, MutableBucket>()
    private val seenKeys = HashSet<Pair<ProbeKind, String>>()
    private var pendingEventCount = 0
    private var lastFlushMs = clockMs()

    fun isFirstOccurrence(kind: ProbeKind, key: String): Boolean = synchronized(lock) {
        (kind to key) !in seenKeys
    }

    fun record(event: ProbeEvent, metadataProvider: () -> ProbeMetadata): ProbeBatch? = synchronized(lock) {
        val mapKey = event.kind to event.key
        seenKeys.add(mapKey)
        val existing = buckets[mapKey]
        if (existing == null) {
            buckets[mapKey] = MutableBucket(
                kind = event.kind,
                key = event.key,
                count = 1,
                firstSeenMs = event.t,
                lastSeenMs = event.t,
                original = event.original,
                returned = event.returned,
                caller = event.caller,
            )
        } else {
            existing.count += 1
            existing.lastSeenMs = maxOf(existing.lastSeenMs, event.t)
            existing.original = event.original ?: existing.original
            existing.returned = event.returned ?: existing.returned
        }
        pendingEventCount += 1

        val now = clockMs()
        if (pendingEventCount >= maxPendingEvents || (now - lastFlushMs) >= flushIntervalMs) {
            flushLocked(now, metadataProvider())
        } else {
            null
        }
    }

    fun flushIfNonEmpty(metadata: ProbeMetadata): ProbeBatch? = synchronized(lock) {
        if (buckets.isEmpty()) return null
        flushLocked(clockMs(), metadata)
    }

    private fun flushLocked(nowMs: Long, metadata: ProbeMetadata): ProbeBatch {
        val entries = buckets.values.map { it.toImmutable() }
        buckets.clear()
        pendingEventCount = 0
        lastFlushMs = nowMs
        return ProbeBatch(
            flushedAtMs = nowMs,
            metadata = metadata,
            entries = entries,
        )
    }
}
