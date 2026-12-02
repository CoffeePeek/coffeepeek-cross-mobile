package com.coffeepeek.admin.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.coffeepeek.admin.di.discovery.iosEditorialCollectionsContent
import com.coffeepeek.admin.ui.component.NativeEditorControllerHost

@Composable
internal actual fun PlatformEditorialCollectionsContent(citySlug: String?, slug: String?, modifier: Modifier): Boolean {
    val create = iosEditorialCollectionsContent(citySlug, slug)
    val controller = remember(citySlug, slug, create) { create() }
    NativeEditorControllerHost(controller, modifier)
    return true
}
