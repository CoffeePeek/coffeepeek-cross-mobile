package com.coffeepeek.feature.collections.domain.repository

import com.coffeepeek.feature.collections.domain.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/** Owner-managed lists; application composition refreshes the server heart projection after changes. */
interface SavedCollectionsRepository {
    /** Successful owner mutations invalidate account-scoped projections. */
    fun observeChanges(): Flow<Unit> = emptyFlow()
    /** Only the mutations that can add or remove a place; renaming or featuring a list keeps every heart as is. */
    fun observeItemChanges(): Flow<Unit> = observeChanges()
    /** Last successful owner read for the active account; null means no verified snapshot. */
    fun cachedMine(target: SavedCollectionTarget? = null): List<SavedCollectionSummary>? = null
    /** Confirmed owner/target snapshot still within the cache lifetime; null requires a read before editing memberships. */
    fun cachedFreshMine(target: SavedCollectionTarget? = null): List<SavedCollectionSummary>? = null
    /** Null means not loaded; a selection with null collectionId means explicitly hidden. */
    fun cachedFeatured(): SavedCollectionFeaturedSelection? = null
    suspend fun mine(target: SavedCollectionTarget? = null): Result<List<SavedCollectionSummary>>
    /** Explicit refresh/retry bypasses the owner library cache. */
    suspend fun refreshMine(target: SavedCollectionTarget? = null): Result<List<SavedCollectionSummary>> = mine(target)
    suspend fun owned(id: String): Result<SavedCollection>
    suspend fun public(id: String): Result<SavedCollection>
    suspend fun create(metadata: SavedCollectionMetadata): Result<SavedCollection>
    suspend fun update(id: String, metadata: SavedCollectionMetadata, revision: Long): Result<SavedCollection>
    suspend fun replaceItems(id: String, places: List<CollectionPlace>, revision: Long): Result<SavedCollection>
    suspend fun memberships(target: SavedCollectionTarget, collectionIds: Set<String>): Result<List<SavedCollectionSummary>>
    suspend fun changeMemberships(target: SavedCollectionTarget, added: Set<String>, removed: Set<String>): Result<SavedCollectionMembershipResult> {
        if (added.isEmpty() && removed.isEmpty()) return Result.success(
            SavedCollectionMembershipResult(cachedMine(target).orEmpty(), membershipChanged = false))
        val result = mine(target)
        val lists = result.getOrNull() ?: return result.map { SavedCollectionMembershipResult(it) }
        val current = lists.filter { it.containsItem }.map { it.id }.toSet()
        return memberships(target, (current + added) - removed).map { SavedCollectionMembershipResult(it) }
    }
    suspend fun delete(id: String): Result<Unit>
    suspend fun featuredId(): Result<String?>
    suspend fun setFeatured(id: String?): Result<Unit>
    suspend fun featured(profileSlug: String): Result<SavedCollection?>
    suspend fun uploadCover(input: CollectionCoverInput): Result<CollectionCoverUpload>
    suspend fun cover(collectionId: String, cover: SavedCollectionCover): Result<ByteArray>
}
