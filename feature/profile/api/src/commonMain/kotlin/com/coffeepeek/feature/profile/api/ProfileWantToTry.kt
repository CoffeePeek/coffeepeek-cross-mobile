package com.coffeepeek.feature.profile.api

import kotlinx.coroutines.flow.Flow

data class ProfileWantToTryShop(val slug: String, val name: String, val photoUrl: String?)

/** The owner's private "want to try" list; only its size is public. */
interface ProfileWantToTryPort {
    /** Emits confirmed answers only, so nothing arrives while the first request runs. */
    fun observe(): Flow<Result<List<ProfileWantToTryShop>>>
    suspend fun refresh(): Result<Unit>
    suspend fun remove(shop: ProfileWantToTryShop): Result<Unit>
}
