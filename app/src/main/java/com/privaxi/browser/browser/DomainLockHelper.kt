package com.privaxi.browser.browser

import android.net.Uri
import java.net.URLEncoder
import java.util.Locale

object DomainLockHelper {

    private val TWO_PART_TLDS = setOf(
        "co.uk", "org.uk", "ac.uk", "gov.uk",
        "com.cn", "net.cn", "org.cn", "gov.cn", "edu.cn",
        "com.tw", "net.tw", "org.tw", "edu.tw", "gov.tw",
        "com.hk", "net.hk", "org.hk", "edu.hk",
        "co.jp", "ne.jp", "or.jp", "ac.jp",
        "com.au", "net.au", "org.au",
        "com.sg", "com.my", "co.kr", "co.nz", "co.in", "com.br"
    )

    private val INTERNAL_SCHEMES = setOf("http", "https", "about", "blob", "data")
    private val IPV4_REGEX = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")

    fun normalizeUrl(rawInput: String): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return "about:blank"

        val lower = trimmed.lowercase(Locale.ROOT)
        if (lower.startsWith("http://") || lower.startsWith("https://") || lower == "about:blank") {
            return trimmed
        }

        val hasWhitespace = trimmed.any { it.isWhitespace() }
        val looksLikeHost = !hasWhitespace && (
            trimmed.contains(".") ||
                lower.startsWith("localhost") ||
                lower.startsWith("127.0.0.1")
            )

        return if (looksLikeHost) {
            "https://$trimmed"
        } else {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            "https://www.google.com/search?q=$encoded"
        }
    }

    fun extractRegistrableDomain(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val host = runCatching { Uri.parse(url).host?.lowercase(Locale.ROOT) }.getOrNull()
            ?.trimEnd('.')
            ?.takeIf { it.isNotBlank() }
            ?: return null

        if (host == "localhost" || IPV4_REGEX.matches(host) || host.contains(":")) {
            return host
        }

        val parts = host.split(".")
        if (parts.size <= 2) return host

        val lastTwo = "${parts[parts.size - 2]}.${parts[parts.size - 1]}"
        return if (lastTwo in TWO_PART_TLDS && parts.size >= 3) {
            "${parts[parts.size - 3]}.$lastTwo"
        } else {
            lastTwo
        }
    }

    fun isExternalAppScheme(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val scheme = runCatching { Uri.parse(url).scheme?.lowercase(Locale.ROOT) }.getOrNull()
            ?: return false
        return scheme !in INTERNAL_SCHEMES && scheme != "javascript"
    }

    fun isAllowedByLock(targetUrl: String?, lockedDomain: String?): Boolean {
        if (lockedDomain.isNullOrBlank()) return true
        if (targetUrl.isNullOrBlank()) return false

        val uri = runCatching { Uri.parse(targetUrl) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return false

        if (scheme == "about" || scheme == "blob" || scheme == "data") {
            return true
        }
        if (scheme != "http" && scheme != "https") {
            return false
        }

        val targetDomain = extractRegistrableDomain(targetUrl) ?: return false
        return targetDomain.equals(lockedDomain, ignoreCase = true)
    }

    fun formatBlockedTarget(url: String): String {
        val uri = runCatching { Uri.parse(url) }.getOrNull()
        val scheme = uri?.scheme?.lowercase(Locale.ROOT)
        val host = uri?.host
        return when {
            !host.isNullOrBlank() && (scheme == "http" || scheme == "https") -> host
            !scheme.isNullOrBlank() && scheme !in INTERNAL_SCHEMES -> "外部应用 ($scheme://)"
            else -> url.take(40)
        }
    }
}
