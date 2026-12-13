package com.coffeepeek.feature.contributions.data.repository

import com.coffeepeek.feature.contributions.data.backend.ChangeRequestDto
import com.coffeepeek.feature.contributions.data.mapper.toDomain
import com.coffeepeek.feature.contributions.domain.model.ChangeRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** /mine has the public address; moderator detail can return only internal IDs.
 * Keep just the route per request for the current login. Never navigate by an aggregate ID.
 */
internal class ChangeShopAddresses(val scope: () -> Pair<String, Long>?) {
    private data class Snapshot(val owner: Pair<String, Long>, val routes: Map<String, String>)
    private val snapshot = MutableStateFlow<Snapshot?>(null)

    fun remember(owner: Pair<String, Long>?, items: List<ChangeRequest>) {
        if (owner == null || owner != scope()) return
        snapshot.update { previous ->
            if (owner != scope()) return@update previous
            val routes = previous?.takeIf { it.owner == owner }?.routes.orEmpty().toMutableMap()
            for (item in items) {
                val key = item.id.lowercase()
                routes.remove(key)
                if (item.shopSlug.isNotBlank()) routes[key] = item.shopSlug
            }
            while (routes.size > MAX_ROUTES) routes.remove(routes.keys.first())
            Snapshot(owner, routes)
        }
    }

    fun detail(owner: Pair<String, Long>?, dto: ChangeRequestDto): ChangeRequest {
        val request = dto.toDomain()
        if (!dto.omitsShop || owner == null || owner != scope() ||
            !owner.first.equals(dto.submittedByUserId, ignoreCase = true)) return request
        val slug = snapshot.value?.takeIf { it.owner == owner }?.routes?.get(request.id.lowercase())
        return if (slug == null) request else request.copy(shopSlug = slug)
    }

    private companion object { const val MAX_ROUTES = 256 }
}
