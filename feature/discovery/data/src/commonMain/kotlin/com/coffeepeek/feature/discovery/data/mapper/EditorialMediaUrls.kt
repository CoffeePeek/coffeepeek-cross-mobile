package com.coffeepeek.feature.discovery.data.mapper

import io.ktor.http.Url
import io.ktor.http.URLProtocol
import io.ktor.http.hostWithPortIfSpecified

/** Only explicit HTTP(S) sources and API-origin absolute paths can become image requests. */
internal class EditorialMediaUrls(apiBaseUrl: String) {
    private val base = Url(apiBaseUrl)
    private val origin = "${base.protocol.name}://${base.hostWithPortIfSpecified}"

    init {
        require(apiBaseUrl.hasExplicitHttpAuthority() && base.isPublicHttpSource())
    }

    fun resolve(raw: String?): String? {
        val value = raw?.trim()?.takeIf(String::isNotBlank) ?: return null
        if (value.startsWith("//") || '\\' in value || value.any(Char::isISOControl)) return null
        if (!value.startsWith('/') && !value.hasExplicitHttpAuthority()) return null
        val absolute = if (value.startsWith('/')) origin + value else value
        val url = runCatching { Url(absolute) }.getOrNull() ?: return null
        return url.takeIf { it.isPublicHttpSource() }?.toString()
    }
}

private fun Url.isPublicHttpSource(): Boolean =
    protocol in setOf(URLProtocol.HTTP, URLProtocol.HTTPS) && host.isNotBlank() && user == null && password == null

private fun String.hasExplicitHttpAuthority(): Boolean {
    if (!startsWith("http://", true) && !startsWith("https://", true)) return false
    return substringAfter("://").substringBefore('/').substringBefore('?').substringBefore('#').isNotBlank()
}
