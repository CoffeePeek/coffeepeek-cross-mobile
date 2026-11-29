@file:OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)

package com.coffeepeek.feature.community.impl.ui

import com.coffeepeek.core.designsystem.component.coffeePeekNativeDrawableImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getDrawableResourceBytes
import org.jetbrains.compose.resources.getSystemResourceEnvironment
import platform.UIKit.UIImage

/** The native story uses the same brew artwork and ordering as the Compose poster. */
suspend fun nativeCommunityStoryBrewImages(): List<UIImage> {
    val environment = getSystemResourceEnvironment()
    return communityStoryBrewArtwork().map { resource ->
        val bytes = getDrawableResourceBytes(environment, resource)
        withContext(Dispatchers.Default) { coffeePeekNativeDrawableImage(bytes, 96f, 1f) }
    }
}
