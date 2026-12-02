@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.coffeepeek.admin.di.community

import com.coffeepeek.admin.di.media.IosCatalogueMedia
import com.coffeepeek.admin.locator.Constants
import com.coffeepeek.core.media.ImageUrlFetcher
import com.coffeepeek.core.session.SessionReader
import com.coffeepeek.feature.community.api.*
import com.coffeepeek.feature.community.impl.ui.nativeCommunityStoryBrewImages
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import platform.UIKit.*

private var storyFactory: ((IosCommunityStory) -> UIViewController)? = null

internal fun configureNativeCommunityStories(factory: (IosCommunityStory) -> UIViewController) { storyFactory = factory }

internal fun presentCommunityStory(source: CommunityStorySource, fetcher: ImageUrlFetcher, accounts: SessionReader) {
    val factory = storyFactory ?: return
    var presenter = UIApplication.sharedApplication.keyWindow?.rootViewController ?: return
    while (presenter.presentedViewController != null) presenter = requireNotNull(presenter.presentedViewController)
    val story = IosCommunityStory(source, IosCatalogueMedia(fetcher, Constants.BASE_URL), accounts)
    presenter.presentViewController(factory(story), true, null)
}

class IosCommunityStoryState internal constructor(val active: Boolean)
class IosCommunityStoryPage internal constructor(page: CommunityStoryPage) {
    val note = page.note
    val photos = page.photos
    val photoHeight = page.photoHeight
}

/** Platform adapter only: feature values and liveness, existing protected image service, no second store. */
class IosCommunityStory internal constructor(source: CommunityStorySource, private val media: IosCatalogueMedia,
    private val accounts: SessionReader) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var data: CommunityStory? = source.story
    private var valid = source.isCurrent
    private val accountGeneration = accounts.accountGeneration()
    private val state = MutableStateFlow(IosCommunityStoryState(true))
    private var activeObserver: ((IosCommunityStoryState) -> Unit)? = null
    init { scope.launch { source.active.collect { if (!it) close() } } }
    val key get() = data?.key.orEmpty()
    val author get() = data?.author.orEmpty()
    val avatar get() = data?.avatar
    val date get() = data?.date.orEmpty()
    val title get() = data?.title.orEmpty()
    val bagUrl get() = data?.coffeeBag?.imageUrl
    val roaster get() = data?.coffeeBag?.roaster
    val rating get() = data?.rating
    val drink get() = data?.drink
    val caption get() = data?.caption.orEmpty()
    val photos get() = data?.photos.orEmpty()
    fun current() = IosCommunityStoryState(state.value.active && valid() && accounts.accountGeneration() == accountGeneration)
    fun observe(onState: (IosCommunityStoryState) -> Unit): IosCommunityCardObservation {
        activeObserver = onState
        onState(current())
        return IosCommunityCardObservation(scope.launch { state.collect(onState) })
    }
    fun page(availableHeight: Double, measure: (String) -> Double): IosCommunityStoryPage? =
        data?.let { IosCommunityStoryPage(communityStoryPage(it, true, availableHeight, measure)) }

    fun label(key: String): String = data?.labels?.let { labels ->
        when (key) {
            "title" -> labels.title
            "light" -> labels.light
            "dark" -> labels.dark
            "instagram" -> labels.instagram
            "save" -> labels.save
            "more" -> labels.more
            "close" -> labels.close
            "loading" -> labels.loading
            "failed" -> labels.failed
            "saved" -> labels.saved
            "retry" -> labels.retry
            "previous" -> labels.previous
            "next" -> labels.next
            "lightPattern" -> labels.lightPattern
            "darkPattern" -> labels.darkPattern
            "authorRating" -> labels.authorRating
            else -> ""
        }
    }.orEmpty()

    fun loadBrewImages(onImages: (List<UIImage>) -> Unit) = IosCommunityCardObservation(scope.launch {
        try {
            val images = nativeCommunityStoryBrewImages()
            if (current().active) onImages(images)
        } catch (cancelled: CancellationException) { throw cancelled
        } catch (_: Exception) { if (current().active) onImages(emptyList()) }
    })

    fun loadImage(url: String, onImage: (UIImage?) -> Unit) = IosCommunityCardObservation(scope.launch {
        try { media.observeImage(url) { current().active }.collect { onImage(it.takeIf { current().active }) }
        } catch (cancelled: CancellationException) { onImage(null); throw cancelled
        } catch (_: Exception) { onImage(null) }
    })

    fun close() {
        if (data == null) return
        data = null
        valid = { false }
        state.value = IosCommunityStoryState(false)
        activeObserver?.invoke(state.value)
        activeObserver = null
        scope.cancel()
    }
}
