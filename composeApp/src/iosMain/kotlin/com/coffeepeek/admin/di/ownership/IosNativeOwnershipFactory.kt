package com.coffeepeek.admin.di.ownership

import com.coffeepeek.admin.di.media.IosCatalogueMedia
import com.coffeepeek.admin.ui.Navigator
import com.coffeepeek.admin.utils.IosNativePhotoPicker
import com.coffeepeek.feature.ownership.api.BusinessOwnershipEntry
import com.coffeepeek.feature.ownership.impl.NativeOwnershipPhoto
import com.coffeepeek.feature.ownership.impl.createIosOwnershipSession
import com.coffeepeek.feature.settings.api.LanguagePort
import kotlinx.coroutines.*
import platform.UIKit.UIViewController

/** Application assembly; the feature owns account guards, drafts and writes. */
internal class IosNativeOwnershipFactory(private val entry: BusinessOwnershipEntry,
    private val language: LanguagePort, private val media: IosCatalogueMedia) {
    fun controller(tab: Boolean, kind: String?, slug: String?, id: String?): UIViewController {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        lateinit var screen: IosOwnershipScreen
        val photos = IosNativePhotoPicker(scope) { screen.photoHost() }
        val session = createIosOwnershipSession(entry, tab, kind, slug, id,
            photos = { maximum, receive -> photos.show(false, maximum) { selected ->
                receive(selected.map { NativeOwnershipPhoto(it.fileName, it.contentType, it.bytes) })
            } }, onClose = Navigator::popBack, onLogin = { Navigator.navigate(Navigator.Screen.Auth) },
            onDispose = { photos.close(); scope.cancel() })
        screen = IosOwnershipScreen(session, language, media)
        return ownershipFactory(screen)
    }
}
