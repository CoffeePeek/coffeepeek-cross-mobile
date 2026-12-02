package com.coffeepeek.feature.community.impl.ui

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal suspend fun publishCommunityStoryImage(write: suspend () -> Unit, publish: () -> Unit,
    remove: () -> Unit): CommunityStoryDelivery = try {
    write()
    currentCoroutineContext().ensureActive()
    publish()
    CommunityStoryDelivery.Success
} catch (cancelled: CancellationException) {
    runCatching(remove)
    throw cancelled
} catch (_: Exception) {
    runCatching(remove)
    CommunityStoryDelivery.Failure
}
