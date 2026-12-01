package com.kizakiworks.pixelguise.service

import android.content.Context

object FrameworkManager {
    /** 獨立安裝的 LSPosed 管理器；需與 AndroidManifest.xml 的 `<queries>` 一致。 */
    private const val STANDALONE_PACKAGE = "org.lsposed.manager"

    /** 與 LSPosed 模組的 action.sh 相同：以撥號祕密代碼喚起寄生模式管理器（需 Root）。 */
    private const val SECRET_CODE_COMMAND =
        "am broadcast -a android.telephony.action.SECRET_CODE -d android_secret_code://5776733 android"

    enum class OpenResult { MANAGER, ROOT_MANAGER, UNAVAILABLE }

    /** 會執行 su，請在背景執行緒呼叫。 */
    fun open(context: Context): OpenResult {
        val standalone = context.packageManager.getLaunchIntentForPackage(STANDALONE_PACKAGE)
        if (standalone != null && runCatching { context.startActivity(standalone) }.isSuccess) {
            return OpenResult.MANAGER
        }
        val openedByRoot = runCatching {
            val process = ProcessBuilder("su", "-c", SECRET_CODE_COMMAND)
                .redirectErrorStream(true)
                .start()
            process.inputStream.bufferedReader().use { it.readText() }
            process.waitFor() == 0
        }.getOrDefault(false)
        if (openedByRoot) return OpenResult.MANAGER

        // 沒有 Root 授權：帶使用者到 Root 管理器，從 LSPosed 模組開啟
        return if (RootManagers.openFirstInstalled(context)) OpenResult.ROOT_MANAGER else OpenResult.UNAVAILABLE
    }
}
