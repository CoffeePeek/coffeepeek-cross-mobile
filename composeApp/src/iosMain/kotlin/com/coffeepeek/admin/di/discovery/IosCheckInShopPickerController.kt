package com.coffeepeek.admin.di.discovery

import com.coffeepeek.admin.di.media.IosCatalogueMedia
import com.coffeepeek.core.session.SessionReader
import com.coffeepeek.feature.settings.api.LanguagePort
import platform.UIKit.UIViewController

object IosCheckInShopPickerControllers {
    private lateinit var makeController: (IosCheckInShopPicker) -> UIViewController
    fun configure(factory: (IosCheckInShopPicker) -> UIViewController) { makeController = factory }
    internal fun controller(source: IosCheckInShopPicker) = makeController(source)
}

internal class IosNativeCheckInShopPickerFactory(private val factory: NativeCheckInShopPickerSessionFactory,
    private val accounts: SessionReader, private val language: LanguagePort, private val media: IosCatalogueMedia,
    private val homeCheckIn: ((saved: Boolean) -> Unit) -> Unit,
) {
    fun controller() = IosCheckInShopPickerControllers.controller(IosCheckInShopPicker(factory, accounts, language, media, homeCheckIn))
}
