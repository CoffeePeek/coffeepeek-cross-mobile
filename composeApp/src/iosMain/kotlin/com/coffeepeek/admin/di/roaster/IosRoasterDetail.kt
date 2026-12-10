package com.coffeepeek.admin.di.roaster

import com.coffeepeek.admin.di.media.IosCatalogueMedia
import com.coffeepeek.admin.di.media.IosPhotoViewer
import com.coffeepeek.core.designsystem.component.CoffeePeekPhotoViewerImages
import com.coffeepeek.core.session.SessionReader
import com.coffeepeek.feature.roaster.impl.NativeRoasterDetailHost
import com.coffeepeek.feature.roaster.domain.model.RoasterShelfBag
import com.coffeepeek.feature.roaster.domain.model.RoasterShelfBagImage
import com.coffeepeek.feature.roaster.impl.NativeRoasterDetailSession
import com.coffeepeek.feature.roaster.impl.NativeRoasterDetailState
import com.coffeepeek.feature.roaster.impl.priceText
import com.coffeepeek.feature.settings.api.LanguagePort
import kotlinx.coroutines.launch
import platform.UIKit.UIViewController

class IosRoasterDetail internal constructor(
    private val session: NativeRoasterDetailSession,
    private var host: NativeRoasterDetailHost,
    language: LanguagePort, accounts: SessionReader, private val media: IosCatalogueMedia,
    private val ownership: (() -> Boolean) -> UIViewController?,
    onClose: () -> Unit = {},
) : IosRoasterScreen(language, accounts, media::observeImage, onClose) {
    fun current(): IosRoasterDetailState {
        val state = session.current()
        val active = isCurrent()
        val details = state.details.takeIf { active }
        return IosRoasterDetailState(active, state.loading && active, state.failed && active, details?.id, details?.name,
            details?.about, details?.location?.address, state.instagram.takeIf { active }, state.website.takeIf { active },
            details?.photos?.map { it.url }.orEmpty(), details?.shops?.map { IosRoasterShop(it.slug, it.name, it.photoUrl) }.orEmpty(),
            state.favorite && active, state.photo.takeIf { active }, state.messageKey.takeIf { active }, state.message.takeIf { active },
            state.iosShelf().takeIf { active })
    }
    fun observeState(receive: (IosRoasterDetailState) -> Unit) = observe(session.state) { receive(current()) }
    fun observeEvents() = IosRoasterObservation(scope.launch {
        session.events.collect { event -> guarded { when (event.kind) {
            "back" -> host.onBack()
            "shop" -> host.onOpenShop(event.value)
            "coffee" -> host.onOpenCoffee(event.value)
            "link" -> host.onOpenLink(event.value)
            else -> Unit
        } } }
    })
    fun retry() = guarded(session::retry)
    fun back() = guarded(session::back)
    fun favorite() = guarded { host.onFavoriteFeedback(); session.favorite() }
    fun photo(url: String) = guarded { session.photo(url) }
    fun closePhoto() = guarded(session::closePhoto)
    fun shop(slug: String) = guarded { session.shop(slug) }
    fun coffee(slug: String) = guarded { session.coffee(slug) }
    fun loadMoreCoffees() = guarded(session::loadMoreCoffees)
    fun instagram() = guarded(session::instagram)
    fun website() = guarded(session::website)
    fun dismissMessage() = guarded(session::dismissMessage)
    fun share() = guarded { session.current().details?.address?.canonicalPath?.let(host.onShare) }
    fun makeOwnershipActions() = if (isCurrent()) ownership(::isCurrent) else null
    fun makePhotoViewer(): IosPhotoViewer? {
        val state = current()
        val selected = state.photo ?: return null
        val index = state.photos.indexOf(selected).takeIf { it >= 0 } ?: return null
        return media.viewer(CoffeePeekPhotoViewerImages(state.photos), index) {
            isCurrent() && session.current().photo == selected &&
                session.current().details?.photos?.map { it.url } == state.photos
        }
    }
    internal fun update(next: NativeRoasterDetailHost) { host = next }
}

data class IosRoasterShop(val slug: String, val name: String, val photo: String?)
/** [cutout] is null for a card bag; [photo] is the original (or the cutout's fallback). [price] is the number only. */
data class IosRoasterShelfBag(val slug: String, val name: String, val price: String, val currency: String, val weight: String?,
    val cutout: String?, val photo: String?)
data class IosRoasterCoffeeShelf(val items: List<IosRoasterShelfBag>, val previewItems: List<IosRoasterShelfBag>,
    val hasMore: Boolean, val loadingMore: Boolean, val loadMoreFailed: Boolean)
data class IosRoasterDetailState(
    val active: Boolean, val loading: Boolean, val failed: Boolean, val id: String?, val name: String?,
    val about: String?, val address: String?, val instagram: String?, val website: String?,
    val photos: List<String>, val shops: List<IosRoasterShop>, val favorite: Boolean,
    val photo: String?, val messageKey: String?, val message: String?, val coffeeShelf: IosRoasterCoffeeShelf?,
)

private fun NativeRoasterDetailState.iosShelf() = coffeeShelf?.let { shelf ->
    IosRoasterCoffeeShelf(shelf.items.map { it.ios() }, shelf.previewItems.map { it.ios() }, shelf.hasMore,
        loadingMoreCoffees, loadMoreCoffeesFailed)
}

private fun RoasterShelfBag.ios(): IosRoasterShelfBag {
    val cutout = image as? RoasterShelfBagImage.Cutout
    val photo = cutout?.fallbackUrl ?: (image as? RoasterShelfBagImage.Card)?.url
    return IosRoasterShelfBag(slug, name, priceText(), currency, weightGrams?.toString(), cutout?.url, photo)
}
