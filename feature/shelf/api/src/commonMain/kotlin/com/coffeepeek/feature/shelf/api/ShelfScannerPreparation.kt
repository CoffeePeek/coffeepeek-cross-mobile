package com.coffeepeek.feature.shelf.api

/**
 * Prepares scanning capabilities in the caller's application lifetime, independently of any scanner screen.
 * Best effort: temporary failures receive bounded retries; a later app start or scanner screen may retry again.
 * Constructing this service performs no I/O. Cancelling [prepare] cancels its pending work.
 */
fun interface ShelfScannerPreparation {
    suspend fun prepare()
}
