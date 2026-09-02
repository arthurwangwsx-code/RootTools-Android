package com.arthur.roottools.feature.network.tailscale

internal object RootTailscaleDetailSanitizer {
    fun sanitize(detail: String?): String? = detail?.replace(LOGIN_URL, REDACTED_LOGIN_URL)

    private val LOGIN_URL = Regex("https://login\\.tailscale\\.com/a/[A-Za-z0-9_-]+")
    private const val REDACTED_LOGIN_URL = "[redacted Tailscale login URL]"
}
