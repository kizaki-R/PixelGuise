package com.kizakiworks.pixelguise.service

import android.content.Context

object RootManagers {
    /**
     * 常見 Root 管理器套件名。清單必須與 AndroidManifest.xml 的 `<queries>` 一致；
     * 改過套件名的管理器（例如隱藏後的 Magisk）偵測不到。
     */
    val PACKAGES = listOf(
        "me.weishu.kernelsu",
        "com.rifsxd.ksunext",
        "com.sukisu.ultra",
        "me.bmax.apatch",
        "com.topjohnwu.magisk",
    )

    /** 開啟第一個可啟動的 Root 管理器；沒有任何一個可開啟時回傳 false。 */
    fun openFirstInstalled(context: Context): Boolean = PACKAGES.any { pkg ->
        val intent = context.packageManager.getLaunchIntentForPackage(pkg)
        intent != null && runCatching { context.startActivity(intent) }.isSuccess
    }
}
