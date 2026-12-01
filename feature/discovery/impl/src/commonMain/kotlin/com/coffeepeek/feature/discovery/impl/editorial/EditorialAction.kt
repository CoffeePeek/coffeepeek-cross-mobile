package com.coffeepeek.feature.discovery.impl.editorial

sealed interface EditorialAction {
    data class Context(val citySlug: String?, val locale: String, val active: Boolean) : EditorialAction
    data object Refresh : EditorialAction
    data object LoadMore : EditorialAction
    data class GlobalOnly(val enabled: Boolean) : EditorialAction
    data class SelectCity(val slug: String?) : EditorialAction
    data class OpenCollection(val slug: String) : EditorialAction
    data object OpenCatalog : EditorialAction
    data class OpenShop(val slug: String) : EditorialAction
    data class Favorite(val slug: String) : EditorialAction
    data object Share : EditorialAction
    data object DismissFavoriteFailure : EditorialAction
}
