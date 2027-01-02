package com.coffeepeek.feature.profile.impl.ui.model

import com.coffeepeek.feature.profile.api.ProfileWantToTryShop

/** [shops] is null until the server answers: an unknown list is neither empty nor counted. */
internal data class WantToTryState(
    val shops: List<ProfileWantToTryShop>? = null,
    val isOpen: Boolean = false,
    val isLoading: Boolean = true,
    val removing: Set<String> = emptySet(),
    val removeFailed: Boolean = false,
)

internal sealed interface WantToTryAction {
    data object Open : WantToTryAction
    data object Close : WantToTryAction
    data object Retry : WantToTryAction
    data class Remove(val slug: String) : WantToTryAction
}
