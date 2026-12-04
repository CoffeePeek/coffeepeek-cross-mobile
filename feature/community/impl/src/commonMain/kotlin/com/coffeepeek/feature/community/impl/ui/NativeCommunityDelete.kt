package com.coffeepeek.feature.community.impl.ui

import com.coffeepeek.feature.community.api.CommunityDeleteActions
import com.coffeepeek.feature.community.api.CommunityDeletePresentation
import com.coffeepeek.feature.community.impl.resources.*

internal suspend fun NativeCommunityResources.deletePresentation(busy: Boolean) = CommunityDeletePresentation(
    text(Res.string.community_delete_question), text(Res.string.community_delete_warning),
    text(if (busy) Res.string.community_deleting else Res.string.community_delete),
    text(Res.string.community_cancel), busy,
)

/** The current rendered confirmation can be accepted once, including before the model processes it. */
internal fun nativeDeleteActions(allowed: () -> Boolean, confirm: () -> Unit, dismiss: () -> Unit): CommunityDeleteActions {
    var consumed = false
    fun perform(action: () -> Unit) {
        if (consumed || !allowed()) return
        consumed = true
        action()
    }
    return CommunityDeleteActions({ perform(confirm) }, { perform(dismiss) })
}
