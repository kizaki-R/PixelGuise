package com.kizakiworks.pixelguise.hook.util

import android.util.Log
import com.kizakiworks.pixelguise.core.probe.ProbeKind
import com.kizakiworks.pixelguise.core.profile.ConfigKeys
import com.kizakiworks.pixelguise.hook.report.ProbeSink
import io.github.libxposed.api.XposedInterface
import java.lang.reflect.Executable

object SafeHook {
    fun install(
        xposed: XposedInterface,
        executable: Executable,
        hookId: String,
        sink: ProbeSink,
        handler: (CallSite) -> Any?,
    ): XposedInterface.HookHandle? {
        return try {
            val builder = xposed.hook(executable)
                .setPriority(XposedInterface.PRIORITY_DEFAULT)
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
            if (xposed.apiVersion >= XposedInterface.API_102) {
                builder.setId(hookId)
            }
            builder.intercept { chain ->
                val callSite = XposedCallSite(chain)
                executeSafely(hookId, callSite, sink, handler)
            }
        } catch (t: Throwable) {
            xposed.log(Log.ERROR, ConfigKeys.LOG_TAG, "Failed to install hook $hookId on $executable", t)
            sink.recordImmediate(
                kind = ProbeKind.HOOK_FAILED,
                key = hookId,
                original = executable.toString(),
                returned = "${t.javaClass.simpleName}: ${t.message}",
            )
            null
        }
    }

    /**
     * Pure-JVM testable guard: never lets handler errors crash the target process.
     * Any exception thrown by the original method itself (inside [CallSite.proceed]) is rethrown untouched.
     */
    fun executeSafely(
        hookId: String,
        callSite: CallSite,
        sink: ProbeSink?,
        handler: (CallSite) -> Any?,
    ): Any? {
        var proceeded = false
        var originalResult: Any? = null
        var originalThrowable: Throwable? = null

        val trackedSite = object : CallSite {
            override val args: List<Any?> get() = callSite.args
            override fun arg(index: Int): Any? = callSite.arg(index)
            override fun proceed(): Any? {
                if (proceeded) return originalResult
                proceeded = true
                return try {
                    callSite.proceed().also { originalResult = it }
                } catch (t: Throwable) {
                    originalThrowable = t
                    throw t
                }
            }
        }

        return try {
            handler(trackedSite)
        } catch (t: Throwable) {
            if (originalThrowable != null && t === originalThrowable) {
                throw t
            }
            sink?.recordImmediate(
                kind = ProbeKind.HOOK_FAILED,
                key = hookId,
                original = null,
                returned = "${t.javaClass.simpleName}: ${t.message}",
            )
            if (proceeded) originalResult else callSite.proceed()
        }
    }
}
