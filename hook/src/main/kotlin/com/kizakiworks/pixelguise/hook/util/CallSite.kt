package com.kizakiworks.pixelguise.hook.util

import io.github.libxposed.api.XposedInterface

/**
 * Abstraction over [XposedInterface.Chain] so hook logic can be unit-tested on the JVM without ART.
 */
interface CallSite {
    val args: List<Any?>
    fun arg(index: Int): Any? = args.getOrNull(index)
    fun proceed(): Any?
}

class XposedCallSite(
    private val chain: XposedInterface.Chain,
) : CallSite {
    override val args: List<Any?>
        get() = chain.args

    override fun arg(index: Int): Any? =
        if (index in 0 until chain.args.size) chain.getArg(index) else null

    override fun proceed(): Any? = chain.proceed()
}
