package com.coffeepeek.feature.shelf.data.scan

/** Module availability and installation do not construct the inference client or process a photo. */
internal interface SubjectModuleCapability {
    suspend fun available(): Boolean
    suspend fun prepare(progress: (Long, Long) -> Unit)
}
