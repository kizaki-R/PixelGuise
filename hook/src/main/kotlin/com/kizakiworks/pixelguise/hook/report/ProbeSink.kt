package com.kizakiworks.pixelguise.hook.report

import android.util.Log
import com.kizakiworks.pixelguise.core.probe.ProbeAggregator
import com.kizakiworks.pixelguise.core.probe.ProbeBatch
import com.kizakiworks.pixelguise.core.probe.ProbeEvent
import com.kizakiworks.pixelguise.core.probe.ProbeKind
import com.kizakiworks.pixelguise.core.probe.ProbeMetadata
import com.kizakiworks.pixelguise.core.profile.ConfigKeys
import io.github.libxposed.api.XposedInterface
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

interface ProbeSink {
    fun record(
        kind: ProbeKind,
        key: String,
        original: String?,
        returned: String?,
        captureCaller: Boolean,
    )

    fun recordImmediate(
        kind: ProbeKind,
        key: String,
        original: String?,
        returned: String?,
    )

    fun flushNow()
    fun shutdown()
}

class XposedProbeSink(
    private val xposed: XposedInterface,
    private val metadataProvider: () -> ProbeMetadata,
    private val jsonlFileProvider: () -> File?,
) : ProbeSink {

    private val aggregator = ProbeAggregator()
    private val fileErrorLogged = AtomicBoolean(false)
    private val fileLock = Any()
    private val schedulerRef = AtomicReference<ScheduledExecutorService?>()

    init {
        val exec = Executors.newSingleThreadScheduledExecutor { r ->
            Thread(r, "PixelGuise-ProbeFlush").apply { isDaemon = true }
        }
        schedulerRef.set(exec)
        exec.scheduleWithFixedDelay(
            { runCatching { flushNow() } },
            5L,
            5L,
            TimeUnit.SECONDS,
        )
    }

    override fun record(
        kind: ProbeKind,
        key: String,
        original: String?,
        returned: String?,
        captureCaller: Boolean,
    ) {
        val caller = if (captureCaller && aggregator.isFirstOccurrence(kind, key)) {
            captureTargetCaller()
        } else {
            null
        }
        val event = ProbeEvent(
            t = System.currentTimeMillis(),
            kind = kind,
            key = key,
            original = original,
            returned = returned,
            caller = caller,
        )
        val batch = aggregator.record(event, metadataProvider)
        if (batch != null) {
            emitBatch(batch)
        }
    }

    override fun recordImmediate(
        kind: ProbeKind,
        key: String,
        original: String?,
        returned: String?,
    ) {
        val now = System.currentTimeMillis()
        val entry = com.kizakiworks.pixelguise.core.probe.ProbeAggregatedEntry(
            kind = kind,
            key = key,
            count = 1,
            firstSeenMs = now,
            lastSeenMs = now,
            original = original,
            returned = returned,
            caller = null,
        )
        emitBatch(
            ProbeBatch(
                flushedAtMs = now,
                metadata = metadataProvider(),
                entries = listOf(entry),
            ),
        )
    }

    override fun flushNow() {
        val batch = aggregator.flushIfNonEmpty(metadataProvider()) ?: return
        emitBatch(batch)
    }

    override fun shutdown() {
        flushNow()
        schedulerRef.getAndSet(null)?.shutdownNow()
    }

    private fun emitBatch(batch: ProbeBatch) {
        val logLine = ProbeAggregator.formatLogLine(batch)
        runCatching {
            xposed.log(Log.INFO, ConfigKeys.LOG_TAG, logLine)
        }
        val file = runCatching { jsonlFileProvider() }.getOrNull() ?: return
        synchronized(fileLock) {
            runCatching {
                file.parentFile?.mkdirs()
                file.appendText(ProbeAggregator.formatJsonLine(batch) + "\n")
            }.onFailure { t ->
                if (fileErrorLogged.compareAndSet(false, true)) {
                    xposed.log(
                        Log.WARN,
                        ConfigKeys.LOG_TAG,
                        "Unable to write probe jsonl (${file.name}): ${t.message}",
                    )
                }
            }
        }
    }

    private fun captureTargetCaller(): String? {
        val frames = Thread.currentThread().stackTrace
        val filtered = ArrayList<String>(8)
        for (frame in frames) {
            val cls = frame.className
            if (cls.startsWith(ConfigKeys.TARGET_PACKAGE)) {
                filtered += "${cls}.${frame.methodName}"
                if (filtered.size >= 8) break
            }
        }
        return if (filtered.isEmpty()) null else filtered.joinToString(" <- ")
    }
}
