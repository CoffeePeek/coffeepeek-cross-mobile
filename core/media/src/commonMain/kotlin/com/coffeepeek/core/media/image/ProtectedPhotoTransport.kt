package com.coffeepeek.core.media.image

import com.coffeepeek.core.media.ImageUrl
import com.coffeepeek.core.session.JwtUtils
import com.coffeepeek.core.session.Session
import io.ktor.client.HttpClient
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.plugins.pluginOrNull
import io.ktor.client.plugins.cache.HttpCache
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.utils.io.readRemaining
import kotlinx.io.readByteArray
import kotlinx.coroutines.sync.withPermit

internal suspend fun protectedVariantBytes(client: HttpClient, data: ImageUrl): ByteArray {
    check(client.pluginOrNull(HttpCache) == null) { "Protected images require an uncached transport" }
    val scope = checkNotNull(data.permissionScope) { "Photo unavailable" }
    val session = ProtectedPhotoSession.session(scope)
    val accessDeadline = session.accessDeadlineMillis()
    check(session == null || accessDeadline != null) { "Photo unavailable" }
    val result = protectedPhotoCache.read(PhotoCacheKey(data.url, scope), accessDeadline,
        { ProtectedPhotoSession.current(scope) }, revalidate = data.displayPermission?.revalidate == true) { etag ->
        retryOnPhotoTimeout { protectedPhotoRequests.withPermit {
            check(ProtectedPhotoSession.current(scope)) { "Photo unavailable" }
            client.prepareGet(data.url) {
                expectSuccess = false
                // Bypass implicit Ktor/platform cache. Only our private byte store owns reuse.
                headers.append(HttpHeaders.CacheControl, "no-cache, no-store")
                etag?.let { headers.append(HttpHeaders.IfNoneMatch, it) }
            }.execute { response ->
            val bytes = if (response.status.value == 200) {
                val type = response.headers[HttpHeaders.ContentType]?.substringBefore(';')?.trim()
                check(type in setOf("image/jpeg", "image/png", "image/webp")) { "Photo unavailable" }
                val channel = response.bodyAsChannel()
                try { channel.readRemaining(8L * 1024 * 1024 + 1).readByteArray().also {
                    check(it.size <= 8 * 1024 * 1024) { "Photo unavailable" }
                } } finally { channel.cancel(null) }
            } else byteArrayOf()
            PhotoTransfer(response.status.value, response.headers, bytes)
            }
        } }
    }
    check(ProtectedPhotoSession.current(scope)) { "Photo unavailable" }
    data.displayPermission?.grant(result.permission, result.reusablePermission)
    return result.bytes
}

internal fun grantOnlinePhoto(data: ImageUrl, requestStart: Long) {
    val scope = checkNotNull(data.permissionScope) { "Photo unavailable" }
    check(ProtectedPhotoSession.current(scope)) { "Photo unavailable" }
    val nowMono = SystemPhotoCacheClock.monotonicMillis()
    val nowWall = SystemPhotoCacheClock.wallMillis()
    val session = ProtectedPhotoSession.session(scope)
    val accessDeadline = session.accessDeadlineMillis()
    check(session == null || accessDeadline != null) { "Photo unavailable" }
    val lifetime = minOf((20_000 - (nowMono - requestStart)).coerceAtLeast(0),
        accessDeadline?.let { (it - nowWall).coerceAtLeast(0) } ?: 20_000)
    check(lifetime > 0) { "Photo unavailable" }
    data.displayPermission?.grant(PhotoPermission(nowMono + lifetime, nowWall + lifetime))
}

private fun Session?.accessDeadlineMillis(): Long? {
    this?.accessTokenExpiresAt?.let { return it.toEpochMilliseconds().takeIf { millis -> millis >= 0 } }
    return this?.accessToken?.let(JwtUtils::extractExp)?.takeIf { it in 0..Long.MAX_VALUE / 1000 }?.times(1000)
}
