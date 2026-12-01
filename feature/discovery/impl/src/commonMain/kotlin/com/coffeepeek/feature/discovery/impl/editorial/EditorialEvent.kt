package com.coffeepeek.feature.discovery.impl.editorial

sealed interface EditorialEvent {
    data class OpenCollection(val slug: String) : EditorialEvent
    data class OpenCatalog(val citySlug: String?) : EditorialEvent
    data class OpenShop(val slug: String) : EditorialEvent
    data object SignIn : EditorialEvent
    data class Share(val canonicalPath: String) : EditorialEvent
}
