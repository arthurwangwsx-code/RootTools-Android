package com.arthur.roottools.core.root

/** Known manager packages are discovery hints, never evidence of Root authorization. */
object MagiskManagerPackages {
    const val OFFICIAL = "com.topjohnwu.magisk"
    const val ALPHA = "io.github.vvb2060.magisk"
    val supported = listOf(OFFICIAL, ALPHA)
    fun firstInstalled(isInstalled: (String) -> Boolean): String? = supported.firstOrNull(isInstalled)
}
