@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package com.coffeepeek.core.media

import com.coffeepeek.core.media.image.AuthorizedFrame
import com.coffeepeek.core.media.image.PhotoDisplayPermission
import com.coffeepeek.core.media.image.ProtectedPhotoSession
import com.coffeepeek.core.media.image.SystemPhotoCacheClock
import com.coffeepeek.core.media.image.authorizedPhotoFrames
import com.coffeepeek.core.media.image.isProtectedCheckInPhoto
import com.coffeepeek.core.media.image.isImmutablePhotoVariant
import io.kamel.core.config.ResourceConfigBuilder
import io.kamel.core.getOrNull
import io.ktor.utils.io.toByteArray
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.withContext
import platform.Foundation.NSData
import platform.Foundation.create
import platform.UIKit.UIImage

suspend fun ImageUrlFetcher.loadIosImage(source: ImageUrl): UIImage? = try {
    fetchIosImage(source)
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    null
}

private suspend fun ImageUrlFetcher.fetchIosImage(source: ImageUrl): UIImage? = withContext(Dispatchers.Default) {
    val config = ResourceConfigBuilder(currentCoroutineContext()).build()
    fetch(source, config).mapNotNull { it.getOrNull()?.toByteArray()?.toImage() }.firstOrNull()
}

/** One-shot cache warming never renews a display grant or requests a protected original. */
suspend fun ImageUrlFetcher.prefetchIosImage(source: ImageUrl, canLoad: () -> Boolean) {
    if (!canLoad()) return
    if (!isProtectedCheckInPhoto(source.url)) {
        loadIosImage(source)
        return
    }
    if (!isImmutablePhotoVariant(source.url)) return
    val scope = ProtectedPhotoSession.changes.value
    if (canLoad() && ProtectedPhotoSession.current(scope)) {
        loadIosImage(source.copy(permissionScope = scope, displayPermission = PhotoDisplayPermission(revalidate = false)))
    }
}

/** Renews an authorization before it expires; emits a cleared frame when it does expire, is denied, or the photo access scope changes. */
@OptIn(ExperimentalCoroutinesApi::class)
fun ImageUrlFetcher.observeIosViewerImage(source: ImageUrl, canLoad: () -> Boolean): Flow<UIImage?> = flow {
    if (isProtectedCheckInPhoto(source.url)) {
        var started = false
        emitAll(ProtectedPhotoSession.changes.transformLatest { scope ->
            if (started) emit(null)
            started = true
            emitAll(authorizedFrames(source, scope, canLoad))
        })
    } else {
        val image = if (canLoad()) loadIosImage(source) else null
        emit(image.takeIf { canLoad() })
    }
}

private fun ImageUrlFetcher.authorizedFrames(source: ImageUrl, scope: Any, canLoad: () -> Boolean) =
    authorizedPhotoFrames(SystemPhotoCacheClock, { canLoad() && ProtectedPhotoSession.current(scope) }) { renew ->
        val display = PhotoDisplayPermission(revalidate = renew)
        val image = fetchIosImage(source.copy(permissionScope = scope, displayPermission = display))
        AuthorizedFrame(checkNotNull(image), checkNotNull(display.permission.value))
    }

private fun ByteArray.toImage(): UIImage? {
    if (isEmpty()) return null
    val data = usePinned { pinned -> NSData.create(bytes = pinned.addressOf(0), length = size.toULong()) }
    return UIImage.imageWithData(data)
}
