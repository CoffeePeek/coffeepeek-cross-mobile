package com.coffeepeek.feature.discovery.domain.model

class EditorialCollectionFailure(
    val kind: EditorialCollectionFailureKind,
    message: String? = null,
) : Exception(message)

enum class EditorialCollectionFailureKind { Unavailable, InvalidCursor, Other }
