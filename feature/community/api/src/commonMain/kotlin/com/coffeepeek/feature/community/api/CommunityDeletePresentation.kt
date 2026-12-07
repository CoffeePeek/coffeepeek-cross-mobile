package com.coffeepeek.feature.community.api

/** Author-confirmed deletion; the feature retains the entry identity and mutation state. */
data class CommunityDeletePresentation(
    val title: String, val warning: String, val submitLabel: String, val cancelLabel: String, val busy: Boolean,
)

class CommunityDeleteActions(val confirm: () -> Unit, val dismiss: () -> Unit)
