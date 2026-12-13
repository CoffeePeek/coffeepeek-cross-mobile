package com.coffeepeek.feature.ownership.data.repository

import com.coffeepeek.feature.ownership.data.backend.*
import com.coffeepeek.feature.ownership.data.mapper.*
import com.coffeepeek.feature.ownership.domain.model.*
import com.coffeepeek.feature.ownership.domain.repository.BusinessOwnershipRepository
import com.coffeepeek.core.network.requestResult
import com.coffeepeek.feature.ownership.domain.repository.OwnerShelfRepository
import io.ktor.client.HttpClient
import io.ktor.client.plugins.ResponseException
import kotlinx.coroutines.CancellationException

/** Stores new gallery photos through presigned URLs; the owner must stay signed in while they upload. */
fun createBusinessPhotoUploader(client: HttpClient, uploadClient: HttpClient, account: OwnershipAccount): BusinessPhotoUploader =
    object : BusinessPhotoUploader {
        private val backend = PhotoUploadBackend(client, uploadClient)
        override suspend fun upload(kind: BusinessKind, photos: List<BusinessPhoto>): Result<List<BusinessPhoto>> = requestResult {
            val owner = account.current() ?: throw OwnershipFailure(OwnershipProblem.SignedOut)
            val uploaded = backend.upload(kind, photos)
            if (owner != account.current()) throw OwnershipFailure(OwnershipProblem.SignedOut)
            uploaded
        }
    }

fun createBusinessOwnershipRepository(client: HttpClient, uploader: BusinessPhotoUploader, account: OwnershipAccount,
    catalog: suspend (String, Int) -> Result<PackPage>): BusinessOwnershipRepository =
    OwnershipRepository(OwnershipBackend(client), uploader, account, catalog)

private class OwnershipRepository(private val backend: OwnershipBackend, private val uploader: BusinessPhotoUploader, private val account: OwnershipAccount,
    catalog: suspend (String, Int) -> Result<PackPage>) : BusinessOwnershipRepository {
    override val shelf = object : OwnerShelfRepository {
        override suspend fun read(shopId: String) = scoped { backend.shelf(shopId).domain() }
        override suspend fun replace(shopId: String, shelf: ShopShelf) = scoped { backend.replaceShelf(shopId, shelf).domain() }
        override suspend fun search(query: String, page: Int) = scoped { catalog(query, page).getOrThrow() }
    }
    override suspend fun claims(page: Int) = scoped { backend.claims(page).domain { it.domain() } }
    override suspend fun claim(id: String) = scoped {
        val claim = backend.claim(id).domain()
        claim.copy(evidencePhotos = claim.evidencePhotoIds.map { photoId ->
            val bytes = backend.evidence(id, photoId)
            BusinessPhoto(photoId, id = photoId, fileName = "proof", bytes = bytes, size = bytes.size.toLong())
        })
    }
    override suspend fun submit(input: ClaimSubmission) = scoped { owner ->
        val valid = input.validated()
        val photos = valid.photos.map { photo ->
            checkAccount(owner)
            val uploaded = backend.uploadEvidence(photo)
            photo.copy(id = uploaded.photoId, storageKey = uploaded.storageKey, bytes = null)
        }
        checkAccount(owner)
        backend.submit(valid.copy(photos = photos)).domain().copy(evidencePhotos = valid.photos)
    }
    override suspend fun businesses(kind: BusinessKind, page: Int) = scoped {
        if (kind == BusinessKind.Roaster) backend.roasters(page).domain { OwnedBusiness(it.id, kind, it.name, it.publicSlug) }
        else backend.shops().items.map { OwnedBusiness(it.id, kind, it.name, it.publicSlug) }.let { BusinessPage(it, it.size, 1, maxOf(1, it.size)) }
    }
    override suspend fun profile(kind: BusinessKind, id: String) = scoped { backend.profile(kind, id).domain(kind) }
    override suspend fun save(original: BusinessProfile, draft: ProfileDraft) = scoped { owner ->
        val edited = draft.applyTo(original)
        val fresh = draft.photos.filter { it.bytes != null }
        val uploads = if (fresh.isEmpty()) emptyList() else uploader.upload(original.kind, fresh).getOrThrow()
        checkAccount(owner)
        check(uploads.size == fresh.size)
        val replacements = fresh.zip(uploads).associate { it.first.key to it.second }
        val photos = draft.photos.map { replacements[it.key] ?: it }
        backend.write(edited, if (draft.photos == original.photos) null else photos)
        checkAccount(owner)
        finishSave(original, photos, owner)
    }
    private suspend fun finishSave(original: BusinessProfile, photos: List<BusinessPhoto>, owner: String): BusinessProfile = try {
        if (original.kind == BusinessKind.CoffeeShop) saveShopGallery(original, photos, owner)
        checkAccount(owner)
        backend.profile(original.kind, original.id).domain(original.kind)
    } catch (cancelled: CancellationException) { throw cancelled }
    catch (failure: OwnershipFailure) {
        if (failure.problem == OwnershipProblem.SignedOut) throw failure
        throw OwnershipFailure(OwnershipProblem.PartialSave)
    }
    catch (_: Exception) { throw OwnershipFailure(OwnershipProblem.PartialSave) }

    private suspend fun saveShopGallery(original: BusinessProfile, photos: List<BusinessPhoto>, owner: String) {
        if (photos == original.photos) return
        checkAccount(owner)
        val originalKeys = original.photos.map { it.storageKey }.toSet()
        val added = photos.filter { it.storageKey !in originalKeys }
        val attached = if (added.isEmpty()) original else backend.addPhotos(original.id, added).domain(original.kind)
        checkAccount(owner)
        val kept = photos.map { it.storageKey }.toSet()
        val removedIds = original.photos.filter { it.storageKey !in kept }.map { checkNotNull(it.id) }
        if (removedIds.isNotEmpty()) backend.removePhotos(original.id, removedIds)
        checkAccount(owner)
        val idsByKey = attached.photos.associate { it.storageKey to checkNotNull(it.id) }
        backend.orderPhotos(original.id, photos.map { checkNotNull(idsByKey[it.storageKey]) })
    }
    private fun checkAccount(owner: String) {
        if (account.current() != owner) throw OwnershipFailure(OwnershipProblem.SignedOut)
    }
    private suspend fun <T> scoped(block: suspend (String) -> T): Result<T> = result {
        val owner = account.current() ?: throw OwnershipFailure(OwnershipProblem.SignedOut)
        val value = block(owner)
        checkAccount(owner)
        value
    }
}
private suspend fun <T> result(block: suspend () -> T): Result<T> = requestResult {
    try { block() } catch (failure: ResponseException) { throw problem(failure.response.status.value) }
}
