package com.kizakiworks.pixelguise.service

import com.kizakiworks.pixelguise.core.probe.ProbeAggregator
import com.kizakiworks.pixelguise.core.probe.ProbeBatch
import com.kizakiworks.pixelguise.core.profile.ConfigKeys

object ProbeImporter {
    fun importFromText(raw: String): Result<List<ProbeBatch>> {
        val batches = ProbeAggregator.parseJsonLines(raw)
        return if (batches.isEmpty()) {
            Result.failure(IllegalArgumentException("未解析到任何 PixelGuise 偵測記錄（請確認包含 PIXELGUISE| 或 JSONL 內容）"))
        } else {
            Result.success(batches)
        }
    }

    fun importFromPhotosDataViaRoot(): Result<List<ProbeBatch>> = runCatching {
        val cmd = arrayOf(
            "su",
            "-c",
            "cat /data/user/0/${ConfigKeys.TARGET_PACKAGE}/files/pixelguise/probe-*.jsonl 2>/dev/null",
        )
        val process = ProcessBuilder(*cmd)
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().use { it.readText() }
        val exitCode = process.waitFor()
        if (exitCode != 0 && output.isBlank()) {
            error("無法透過 root 讀取相簿偵測記錄（exit=$exitCode，可能尚未有記錄或未授予 root 權限）")
        }
        val batches = ProbeAggregator.parseJsonLines(output)
        if (batches.isEmpty()) {
            error("相簿目錄內尚無有效的 probe-*.jsonl 記錄")
        }
        batches
    }

    fun forceStopPhotosViaRoot(): Result<String> = runCatching {
        val process = ProcessBuilder("su", "-c", "am force-stop ${ConfigKeys.TARGET_PACKAGE}")
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
        val exitCode = process.waitFor()
        if (exitCode != 0) {
            error("am force-stop 失敗 (exit=$exitCode): $output")
        }
        "已強制停止 ${ConfigKeys.TARGET_PACKAGE}"
    }
}
