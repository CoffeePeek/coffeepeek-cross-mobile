package com.coffeepeek.feature.ownership.impl

import androidx.lifecycle.ViewModelStore
import com.coffeepeek.feature.ownership.domain.model.*
import com.coffeepeek.feature.ownership.domain.repository.BusinessOwnershipRepository
import com.coffeepeek.feature.ownership.impl.ui.OwnershipViewModel
import com.coffeepeek.feature.ownership.impl.ui.compose.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.*
import kotlin.test.*

private val original = BusinessProfile("business", BusinessKind.Roaster, 7, "Name")
private val sampleClaim = OwnershipClaim("claim", BusinessKind.Roaster, "business", "Name", "slug", "contact", "proof", ClaimStatus.Approved, "2026-10-28", null, null, false)
private class Account : OwnershipAccount {
    val value = MutableStateFlow<String?>("user")
    override fun current() = value.value
    override fun observe() = value
}
private class TestShelf : com.coffeepeek.feature.ownership.domain.repository.OwnerShelfRepository {
    val pack = ShopPack("kenya", "Kenya", 250, false)
    var loaded = ShopShelf(8, listOf(pack))
    var writes = 0
    var failure: OwnershipProblem? = null
    var lookup: suspend (String, Int) -> Result<PackPage> = { _, page ->
        Result.success(PackPage(listOf(pack, pack.copy(weight = page * 500, available = true)), page < 2))
    }
    override suspend fun read(shopId: String) = Result.success(loaded)
    override suspend fun replace(shopId: String, shelf: ShopShelf): Result<ShopShelf> {
        assertEquals("business", shopId)
        writes++
        failure?.let { return Result.failure(OwnershipFailure(it)) }
        assertEquals(loaded.revision, shelf.revision)
        loaded = shelf.copy(revision = shelf.revision + 1)
        return Result.success(loaded)
    }
    override suspend fun search(query: String, page: Int) = lookup(query, page)
}

private class Repository : BusinessOwnershipRepository {
    override val shelf = TestShelf()
    var reads = 0
    var submissions = 0
    var saves = 0
    var submitResult: suspend () -> Result<OwnershipClaim> = { Result.success(sampleClaim) }
    var profileResult: suspend () -> Result<BusinessProfile> = { Result.success(original) }
    var saveResult: suspend () -> Result<BusinessProfile> = { Result.success(original.copy(revision = 8)) }
    override suspend fun claims(page: Int): Result<BusinessPage<OwnershipClaim>> {
        reads++
        return Result.success(BusinessPage(listOf(sampleClaim), 1, page, 20))
    }
    override suspend fun claim(id: String) = Result.success(sampleClaim)
    override suspend fun submit(input: ClaimSubmission): Result<OwnershipClaim> {
        submissions++
        return submitResult()
    }
    override suspend fun businesses(kind: BusinessKind, page: Int) = Result.success(BusinessPage(listOf(OwnedBusiness("business", kind, "Name")), 1, page, 20))
    override suspend fun profile(kind: BusinessKind, id: String) = profileResult()
    override suspend fun save(original: BusinessProfile, draft: ProfileDraft): Result<BusinessProfile> {
        saves++
        return saveResult()
    }
}
@OptIn(ExperimentalCoroutinesApi::class)
class OwnershipViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()
    @BeforeTest fun before() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun after() {
        store.clear()
        Dispatchers.resetMain()
    }
    private fun model(repository: Repository = Repository(), account: Account = Account(), businessTab: Boolean = false) =
        OwnershipViewModel(repository, account, businessTab = businessTab).also { store.put("model", it) }
    private fun TestScope.edit(model: OwnershipViewModel) {
        model.onAction(OwnershipAction.OpenBusiness(BusinessKind.Roaster, "business"))
        runCurrent()
        model.onAction(OwnershipAction.ProfileText(ProfileField.Name, "Unsaved draft"))
        runCurrent()
    }
    private fun TestScope.tab(repository: Repository, account: Account = Account()): IosOwnershipSession {
        val model = model(repository, account, businessTab = true)
        runCurrent()
        return IosOwnershipSession(model, account, true, false, {}, { null }, { _, _ -> }, { _, _ -> })
    }
    private fun TestScope.send(tab: IosOwnershipSession, command: String, value: String = "") {
        tab.shelf("business", command, value, tab.current().generation)
        runCurrent()
    }

    @Test fun sluglessOwnerCanAddOnlyCatalogPacksToggleRemoveAndClearFromNativeTab() = runTest(dispatcher) {
        val repository = Repository()
        val tab = tab(repository)
        send(tab, "open")
        send(tab, "query", "kenya")
        send(tab, "search")
        send(tab, "next")
        assertEquals(listOf(500, 1000), tab.current().shelf?.results?.map { it.weight })
        send(tab, "add", "kenya:750")
        assertFalse(checkNotNull(tab.current().shelf).dirty)
        send(tab, "add", "kenya:500")
        send(tab, "add", "kenya:500")
        send(tab, "toggle", "kenya:250")
        send(tab, "save")
        assertTrue(repository.shelf.loaded.items.all { it.available })
        assertEquals(2, repository.shelf.loaded.items.size)
        send(tab, "remove", "kenya:500")
        send(tab, "remove", "kenya:250")
        send(tab, "save")
        assertTrue(repository.shelf.loaded.items.isEmpty())
        assertEquals(0, repository.saves)
    }

    @Test fun staleRevisionProtectsDirtyShelfUntilExplicitReload() = runTest(dispatcher) {
        val repository = Repository()
        val tab = tab(repository)
        send(tab, "open")
        send(tab, "toggle", "kenya:250")
        repository.shelf.failure = OwnershipProblem.Conflict
        send(tab, "save")
        send(tab, "save")
        assertEquals(1, repository.shelf.writes)
        assertEquals("Conflict", tab.current().shelf?.problem)
        assertTrue(checkNotNull(tab.current().shelf).dirty)
        send(tab, "reload")
        assertFalse(checkNotNull(tab.current().shelf).dirty)
        repository.shelf.failure = OwnershipProblem.NotFound
        send(tab, "remove", "kenya:250")
        send(tab, "save")
        assertFalse(checkNotNull(tab.current().shelf).loaded)
        assertTrue(checkNotNull(tab.current().shelf).items.isEmpty())
    }

    @Test fun oldSearchAndOldNativeGenerationCannotExposePacksAfterLogout() = runTest(dispatcher) {
        val account = Account()
        val repository = Repository()
        val gate = CompletableDeferred<Result<PackPage>>()
        repository.shelf.lookup = { _, _ -> withContext(NonCancellable) { gate.await() } }
        val tab = tab(repository, account)
        val generation = tab.current().generation
        tab.shelf("foreign", "open", "", generation)
        runCurrent()
        assertNull(tab.current().shelf)
        send(tab, "open")
        send(tab, "search")
        account.value.value = "someone-else"
        assertNull(tab.current().shelf)
        runCurrent()
        gate.complete(Result.success(PackPage(listOf(repository.shelf.pack), false)))
        tab.shelf("business", "open", "", generation)
        runCurrent()
        assertNull(tab.current().shelf)
    }

    @Test fun guestsNeverReadClaimsOrOwnedBusinesses() = runTest(dispatcher) {
        val repository = Repository()
        val account = Account().apply { value.value = null }
        val model = model(repository, account)
        runCurrent()
        model.onAction(OwnershipAction.Refresh)
        runCurrent()
        assertEquals(0, repository.reads)
        assertNull(model.state.value.account)
    }
    @Test fun sessionChangesImmediatelyRemovePrivateStateAndDrafts() = runTest(dispatcher) {
        val account = Account()
        val model = model(account = account)
        runCurrent()
        edit(model)
        account.value.value = null
        runCurrent()
        assertNull(model.state.value.profile)
        assertNull(model.state.value.draft)
        assertNull(model.state.value.claims)
        assertNull(model.state.value.account)
    }
    @Test fun businessTabLoadsProfileDetailsForItsCards() = runTest(dispatcher) {
        val model = model(businessTab = true)
        runCurrent()
        assertEquals(2, model.state.value.cardProfiles.size)
        assertEquals("Name", model.state.value.cardProfiles[BusinessKind.CoffeeShop to "business"]?.name)
        assertEquals("Name", model.state.value.cardProfiles[BusinessKind.Roaster to "business"]?.name)
    }
    @Test fun oldCardProfilesCannotReturnAfterAnAccountChange() = runTest(dispatcher) {
        val response = CompletableDeferred<Result<BusinessProfile>>()
        val account = Account()
        val repository = Repository().apply { profileResult = { withContext(NonCancellable) { response.await() } } }
        val model = model(repository, account, businessTab = true)
        runCurrent()
        assertTrue(model.state.value.shops.isNotEmpty())
        account.value.value = null
        runCurrent()
        response.complete(Result.success(original))
        runCurrent()
        assertTrue(model.state.value.cardProfiles.isEmpty())
        assertNull(model.state.value.account)
    }
    @Test fun invalidSubmissionDoesNotCallTheRepository() = runTest(dispatcher) {
        val repository = Repository()
        val model = model(repository)
        runCurrent()
        model.onAction(OwnershipAction.NewClaim)
        model.onAction(OwnershipAction.Submit)
        runCurrent()
        assertEquals(0, repository.submissions)
        assertEquals(OwnershipProblem.Validation, model.state.value.problem)
    }
    @Test fun conflictsKeepDraftAndBlockSavingUntilExplicitReload() = runTest(dispatcher) {
        val repository = Repository().apply { saveResult = { Result.failure(OwnershipFailure(OwnershipProblem.Conflict)) } }
        val model = model(repository)
        runCurrent()
        edit(model)
        model.onAction(OwnershipAction.AskSave)
        runCurrent()
        model.onAction(OwnershipAction.Save)
        runCurrent()
        assertEquals("Unsaved draft", model.state.value.draft?.name)
        assertTrue(model.state.value.reloadRequired)
        model.onAction(OwnershipAction.ProfileText(ProfileField.Name, "Another draft"))
        runCurrent()
        assertEquals(OwnershipProblem.Conflict, model.state.value.problem)
        model.onAction(OwnershipAction.AskSave)
        model.onAction(OwnershipAction.Save)
        runCurrent()
        assertEquals(1, repository.saves)
    }
    @Test fun duplicateSaveWhileARequestIsPendingDoesNotRepeatIt() = runTest(dispatcher) {
        val response = CompletableDeferred<Result<BusinessProfile>>()
        val repository = Repository().apply { saveResult = { response.await() } }
        val model = model(repository)
        runCurrent()
        edit(model)
        model.onAction(OwnershipAction.AskSave)
        runCurrent()
        model.onAction(OwnershipAction.Save)
        model.onAction(OwnershipAction.Save)
        runCurrent()
        assertEquals(1, repository.saves)
        response.complete(Result.success(original.copy(revision = 8)))
        runCurrent()
        assertTrue(model.state.value.saved)
    }
    @Test fun aSuccessfulWriteNotifiesTheProfileEvenWhenLaterDraftFeedbackIsCleared() = runTest(dispatcher) {
        val model = model()
        runCurrent()
        edit(model)
        val notification = async(start = CoroutineStart.UNDISPATCHED) { model.events.first() }
        model.onAction(OwnershipAction.AskSave)
        runCurrent()
        model.onAction(OwnershipAction.Save)
        runCurrent()
        assertEquals(OwnershipEvent.ProfileSaved, notification.await())
        model.onAction(OwnershipAction.ProfileText(ProfileField.Name, "Another draft"))
        runCurrent()
        assertFalse(model.state.value.saved)
        model.onAction(OwnershipAction.AskReload)
        runCurrent()
        model.onAction(OwnershipAction.Reload)
        runCurrent()
        assertFalse(model.state.value.saved)
    }
    @Test fun revokedAccessClearsEditorAndDoesNotLeaveSaveEnabled() = runTest(dispatcher) {
        val repository = Repository().apply { saveResult = { Result.failure(OwnershipFailure(OwnershipProblem.NotFound)) } }
        val model = model(repository)
        runCurrent()
        edit(model)
        model.onAction(OwnershipAction.AskSave)
        runCurrent()
        model.onAction(OwnershipAction.Save)
        runCurrent()
        assertNull(model.state.value.profile)
        assertNull(model.state.value.draft)
        assertEquals(OwnershipProblem.NotFound, model.state.value.problem)
    }
    @Test fun backingOutOfAnEditedProfileRequiresDiscardConfirmation() = runTest(dispatcher) {
        val model = model()
        runCurrent()
        edit(model)
        model.onAction(OwnershipAction.Back)
        runCurrent()
        assertTrue(model.state.value.confirmDiscard)
        assertEquals(OwnershipDestination.Editor, model.state.value.destination)
        model.onAction(OwnershipAction.CancelConfirmation)
        runCurrent()
        assertEquals("Unsaved draft", model.state.value.draft?.name)
    }
    @Test fun partiallyEnteredClaimRequiresDiscardConfirmation() = runTest(dispatcher) {
        val model = model()
        runCurrent()
        model.onAction(OwnershipAction.NewClaim)
        model.onAction(OwnershipAction.ClaimText(ClaimField.Contact, "contact"))
        runCurrent()
        model.onAction(OwnershipAction.Back)
        runCurrent()
        assertTrue(model.state.value.confirmDiscard)
        assertEquals(OwnershipDestination.Submit, model.state.value.destination)
        model.onAction(OwnershipAction.CancelConfirmation)
        runCurrent()
        assertEquals("contact", model.state.value.submission.contact)
    }
    @Test fun anOldPhotoPickerResultCannotCrossAccountGenerations() = runTest(dispatcher) {
        val account = Account()
        val model = model(account = account)
        runCurrent()
        val generation = model.state.value.generation
        account.value.value = "another-user"
        runCurrent()
        edit(model)
        model.onAction(OwnershipAction.AddPhotos(generation, listOf(BusinessPhoto("old", fileName = "private.jpg", bytes = byteArrayOf(1)))))
        runCurrent()
        assertTrue(model.state.value.draft!!.photos.isEmpty())
    }
    @Test fun cancelledLookupsCannotRestoreOldAccountData() = runTest(dispatcher) {
        val response = CompletableDeferred<Result<BusinessProfile>>()
        val account = Account()
        val repository = Repository().apply { profileResult = { withContext(NonCancellable) { response.await() } } }
        val model = model(repository, account)
        runCurrent()
        model.onAction(OwnershipAction.OpenBusiness(BusinessKind.Roaster, "business"))
        runCurrent()
        account.value.value = null
        runCurrent()
        response.complete(Result.success(original))
        runCurrent()
        assertNull(model.state.value.profile)
        assertNull(model.state.value.draft)
        assertNull(model.state.value.account)
    }
    @Test fun duplicateSubmissionIsGuardedWhilePending() = runTest(dispatcher) {
        val response = CompletableDeferred<Result<OwnershipClaim>>()
        val repository = Repository().apply { submitResult = { response.await() } }
        val model = model(repository)
        runCurrent()
        model.onAction(OwnershipAction.NewClaim)
        model.onAction(OwnershipAction.ClaimText(ClaimField.Slug, "example"))
        model.onAction(OwnershipAction.ClaimText(ClaimField.Contact, "contact"))
        model.onAction(OwnershipAction.ClaimText(ClaimField.Evidence, "proof"))
        runCurrent()
        model.onAction(OwnershipAction.Submit)
        model.onAction(OwnershipAction.Submit)
        runCurrent()
        assertEquals(1, repository.submissions)
        response.complete(Result.success(sampleClaim))
        runCurrent()
        assertEquals(OwnershipDestination.Claim, model.state.value.destination)
    }
    @Test fun approvedHistoryDoesNotInventCurrentOwnership() = runTest(dispatcher) {
        val model = model()
        runCurrent()
        model.onAction(OwnershipAction.OpenClaim("claim"))
        runCurrent()
        assertEquals(ClaimStatus.Approved, model.state.value.selectedClaim?.status)
        assertFalse(model.state.value.selectedClaim!!.hasCurrentAccess)
    }
}
