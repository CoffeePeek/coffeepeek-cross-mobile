package com.coffeepeek.admin.di.attribution

import androidx.compose.runtime.*
import com.coffeepeek.admin.ui.Navigator
import com.coffeepeek.admin.ui.appLinkScreen
import com.coffeepeek.admin.ui.openPlainAppLink
import com.coffeepeek.admin.utils.ShareHelper
import com.coffeepeek.feature.attribution.api.AttributionFeature
import com.coffeepeek.feature.loyalty.api.LoyaltyScans
import io.ktor.http.Url
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import com.coffeepeek.core.session.SessionReader
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import org.koin.compose.koinInject

/** Placements the share-links endpoint accepts; any other value is rejected and the link goes out untracked. */
internal enum class SharePlacement(val wire: String) {
    Shop("shop_detail"), Coffee("coffee_detail"), Roaster("roaster_detail"),
    Profile("profile"), CheckIn("check_in"), Settings("settings"),
}

internal object AppAttribution {
    var feature: AttributionFeature? = null
    var actionScope: CoroutineScope? = null
    var sessions: SessionReader? = null
    val pending = MutableStateFlow<String?>(null)

    fun open(link: String): Boolean {
        val url = runCatching { Url(link) }.getOrNull() ?: return false
        if (url.protocol.name !in setOf("http", "https") || !url.host.equals("coffeepeek.by", true)) return false
        if (appLinkScreen(link) == null) return false
        pending.value = link
        return true
    }

    suspend fun visible(path: String?) {
        if (path == null) return
        try { feature?.visible(path) }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { /* Attribution must not fail a loaded destination. */ }
    }

    fun shareAction(path: String, placement: SharePlacement, title: String = "") {
        dispatchShare(path, placement) { if (title.isBlank()) it else "$title — $it" }
    }

    private fun dispatchShare(path: String, placement: SharePlacement, render: (String) -> String) {
        val generation = sessions?.accountGeneration()
        val scope = actionScope ?: return ShareHelper.shareText(render("https://coffeepeek.by$path"))
        scope.launch {
            if (sessions?.accountGeneration() != generation) return@launch
            val url = withTimeoutOrNull(3_000) { feature?.share(path, placement.wire)?.getOrNull() } ?: "https://coffeepeek.by$path"
            if (sessions?.accountGeneration() == generation) ShareHelper.shareText(render(url))
        }
    }

    fun shareTextAction(text: String, placement: SharePlacement) {
        val url = Regex("https://coffeepeek\\.by(/[^\\s?#]*)?(?=[\\s?#]|$)").find(text) ?: return ShareHelper.shareText(text)
        dispatchShare(url.groupValues[1].ifEmpty { "/" }, placement) { text.replaceRange(url.range, it) }
    }

    suspend fun shareCaption(text: String, placement: SharePlacement): String? {
        val generation = sessions?.accountGeneration()
        val match = Regex("https://coffeepeek\\.by(/[^\\s?#]*)?(?=[\\s?#]|$)").find(text) ?: return text
        val path = match.groupValues[1].ifEmpty { "/" }
        val url = withTimeoutOrNull(3_000) { feature?.share(path, placement.wire)?.getOrNull() } ?: match.value
        if (sessions?.accountGeneration() != generation) return null
        return text.replaceRange(match.range, url)
    }
}

@Composable
internal fun AttributionAppLinks() {
    val link by AppAttribution.pending.collectAsState()
    val scans = koinInject<LoyaltyScans>()
    val value = link ?: return
    val code = attributionCode(Url(value))
    if (code != null) {
        com.coffeepeek.feature.attribution.impl.AttributionLinkResolver(code, AppAttribution.feature,
            onResolved = { path -> if (AppAttribution.pending.compareAndSet(value, null)) openResolvedLink(path, code) },
            onDismiss = { AppAttribution.pending.compareAndSet(value, null) })
        return
    }
    LaunchedEffect(link) {
        if (AppAttribution.pending.compareAndSet(value, null)) openPlainAppLink(value, scans, Navigator::openAppLink)
    }
}

internal fun attributionCode(url: Url): String? =
    if (url.segments.size == 2 && url.segments[0] == "l") url.segments[1] else url.parameters.getAll("cp_link")?.singleOrNull()

internal fun openResolvedLink(path: String, code: String, open: (Navigator.Screen) -> Unit = Navigator::openAppLink) {
    if (path in setOf("/coffee-shops", "/roasters", "/coffees")) {
        com.coffeepeek.admin.utils.OpenInBrowser.openInBrowser("https://coffeepeek.by$path?cp_link=$code")
    } else appLinkScreen("https://coffeepeek.by$path")?.let(open)
}

@Composable
internal fun AttributionLoaded(path: String?, loaded: Boolean) {
    val lifecycle by androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val visible = com.coffeepeek.admin.analytics.LocalAnalyticsVisible.current
    val ready = com.coffeepeek.admin.analytics.Analytics.service?.state?.collectAsState()?.value?.ready
    LaunchedEffect(path, loaded, lifecycle, visible, ready) {
        if (loaded && visible && lifecycle == androidx.lifecycle.Lifecycle.State.RESUMED) AppAttribution.visible(path)
    }
}
