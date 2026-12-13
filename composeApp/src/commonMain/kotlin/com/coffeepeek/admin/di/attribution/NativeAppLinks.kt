package com.coffeepeek.admin.di.attribution

import com.coffeepeek.admin.ui.Navigator
import com.coffeepeek.admin.ui.appLinkScreen
import com.coffeepeek.feature.attribution.domain.validAttributionCode
import com.coffeepeek.feature.attribution.domain.validCanonicalAttributionPath
import io.ktor.http.Url
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine

/** Swift can deliver a URL before setup. A native root has no AttributionAppLinks composition. */
internal suspend fun observeNativeAppLinks(
    readiness: Flow<Long?>,
    isCurrent: (Long) -> Boolean,
    onFailure: () -> Unit,
    pending: MutableStateFlow<String?> = AppAttribution.pending,
    resolve: suspend (String) -> String? = { AppAttribution.feature?.open(it)?.getOrNull() },
    open: (Navigator.Screen) -> Unit = Navigator::openAppLink,
) {
    combine(pending, readiness) { link, generation -> link to generation }.collectLatest { (link, generation) ->
        if (link == null || generation == null || !isCurrent(generation)) return@collectLatest
        val code = attributionCode(Url(link))
        val path = code?.takeIf(::validAttributionCode)?.let { resolve(it) }?.takeIf(::validCanonicalAttributionPath)
        currentCoroutineContext().ensureActive()
        if (!isCurrent(generation) || !pending.compareAndSet(link, null)) return@collectLatest
        when {
            code == null -> appLinkScreen(link)?.let(open)
            path != null -> openResolvedLink(path, code, open)
            else -> onFailure()
        }
    }
}
