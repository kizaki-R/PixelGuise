package com.kizakiworks.pixelguise.service

import android.content.SharedPreferences
import android.os.ParcelFileDescriptor
import com.kizakiworks.pixelguise.core.profile.ConfigKeys
import io.github.libxposed.service.HookedTarget
import io.github.libxposed.service.HotReloadResult
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicBoolean

data class RunningTargetInfo(
    val pid: Int,
    val uid: Int,
    val processName: String,
    val state: String,
    val loadedVersionCode: Long,
    internal val raw: HookedTarget,
)

data class FrameworkSnapshot(
    val connected: Boolean = false,
    val frameworkName: String = "未連線（請於 LSPosed / Vector 啟用模組）",
    val frameworkVersion: String = "-",
    val frameworkVersionCode: Long = 0L,
    val apiVersion: Int = 0,
    val supportsRemote: Boolean = false,
    val scope: List<String> = emptyList(),
    val runningTargets: List<RunningTargetInfo> = emptyList(),
    val lastError: String? = null,
) {
    val isPhotosInScope: Boolean
        get() = ConfigKeys.TARGET_PACKAGE in scope
}

object ServiceRepo {
    private val initialized = AtomicBoolean(false)

    @Volatile
    private var service: XposedService? = null

    private val _snapshot = MutableStateFlow(FrameworkSnapshot())
    val snapshot: StateFlow<FrameworkSnapshot> = _snapshot.asStateFlow()

    fun init() {
        if (!initialized.compareAndSet(false, true)) return
        XposedServiceHelper.registerListener(object : XposedServiceHelper.OnServiceListener {
            override fun onServiceBind(svc: XposedService) {
                service = svc
                refresh()
            }

            override fun onServiceDied(svc: XposedService) {
                if (service === svc) {
                    service = null
                }
                _snapshot.value = FrameworkSnapshot(
                    connected = false,
                    lastError = "XposedService 連線已中斷",
                )
            }
        })
    }

    fun refresh() {
        val svc = service
        if (svc == null) {
            _snapshot.value = FrameworkSnapshot(connected = false)
            return
        }
        runCatching {
            val api = svc.apiVersion
            val props = svc.frameworkProperties
            val supportsRemote = (props and XposedService.PROP_CAP_REMOTE) != 0L
            val targets = if (svc.apiVersion >= XposedService.API_102) {
                runCatching {
                    svc.runningTargets.map { t ->
                        RunningTargetInfo(
                            pid = t.pid,
                            uid = t.uid,
                            processName = t.processName,
                            state = t.state.name,
                            loadedVersionCode = t.loadedVersionCode,
                            raw = t,
                        )
                    }
                }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
            FrameworkSnapshot(
                connected = true,
                frameworkName = svc.frameworkName,
                frameworkVersion = svc.frameworkVersion,
                frameworkVersionCode = svc.frameworkVersionCode,
                apiVersion = api,
                supportsRemote = supportsRemote,
                scope = svc.scope,
                runningTargets = targets,
                lastError = null,
            )
        }.onSuccess {
            _snapshot.value = it
        }.onFailure { err ->
            // 呼叫失敗（例如模組已被停用）就不能再沿用舊的「已連線」狀態
            _snapshot.value = FrameworkSnapshot(connected = false, lastError = err.message)
        }
    }

    fun getRemotePreferences(group: String = ConfigKeys.PREFS_GROUP): SharedPreferences? {
        val svc = service ?: return null
        return runCatching { svc.getRemotePreferences(group) }.getOrNull()
    }

    fun requestPhotosScope(onComplete: (Boolean, String) -> Unit) {
        val svc = service
        if (svc == null) {
            onComplete(false, "尚未連線至 XposedService")
            return
        }
        runCatching {
            svc.requestScope(
                listOf(ConfigKeys.TARGET_PACKAGE),
                object : XposedService.OnScopeEventListener {
                    override fun onScopeRequestApproved(approved: MutableList<String>) {
                        refresh()
                        onComplete(true, "已核准 scope: ${approved.joinToString()}")
                    }

                    override fun onScopeRequestFailed(message: String) {
                        refresh()
                        onComplete(false, "請求 scope 失敗: $message")
                    }
                },
            )
        }.onFailure { err ->
            onComplete(false, "請求 scope 例外: ${err.message}")
        }
    }

    fun hotReload(target: RunningTargetInfo, onComplete: (Boolean, String) -> Unit) {
        val svc = service
        if (svc == null) {
            onComplete(false, "尚未連線至 XposedService")
            return
        }
        if (svc.apiVersion < XposedService.API_102) {
            onComplete(false, "框架 API 版本低於 102，不支援 Hot Reload")
            return
        }
        runCatching {
            svc.hotReloadModule(target.raw, null) { _, result: HotReloadResult ->
                refresh()
                val ok = result.status() == HotReloadResult.Status.SUCCEEDED
                onComplete(ok, "Hot Reload (${target.processName}): ${result.status()} ${result.message().orEmpty()}".trim())
            }
        }.onFailure { err ->
            onComplete(false, "Hot Reload 失敗: ${err.message}")
        }
    }

    fun readRemoteFile(name: String): String? {
        val svc = service ?: return null
        return runCatching {
            if (name !in svc.listRemoteFiles()) return@runCatching null
            svc.openRemoteFile(name).use { pfd ->
                FileInputStream(pfd.fileDescriptor).bufferedReader().use { it.readText() }
            }
        }.getOrNull()
    }

    fun writeRemoteFile(name: String, content: String): Result<Unit> {
        val svc = service ?: return Result.failure(IllegalStateException("XposedService 未連線"))
        return runCatching {
            val pfd: ParcelFileDescriptor = svc.openRemoteFile(name)
            pfd.use {
                FileOutputStream(it.fileDescriptor).use { fos ->
                    fos.channel.truncate(0)
                    fos.write(content.toByteArray(Charsets.UTF_8))
                    fos.flush()
                }
            }
        }
    }
}
