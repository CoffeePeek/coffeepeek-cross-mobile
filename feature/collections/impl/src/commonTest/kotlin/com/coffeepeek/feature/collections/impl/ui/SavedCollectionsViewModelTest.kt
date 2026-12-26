package com.coffeepeek.feature.collections.impl.ui

import com.coffeepeek.feature.collections.domain.model.*
import com.coffeepeek.feature.collections.impl.ui.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.test.*
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class SavedCollectionsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val saved = SavedTestRepository()
    private val snapshots = SavedTestSnapshots()
    private val account = SavedTestAccount()
    private val target = SavedCollectionTarget(CollectionPlaceKind.CoffeeShop, "shop")
    private val cover get() = CollectionCoverInput(byteArrayOf(1, 2, 3), "image/jpeg", "cover.jpg")

    @BeforeTest fun before() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun after() { Dispatchers.resetMain() }

    @Test fun emptyPrivateListIsCreatedWithoutExportingOrChangingGlobalFavorites() = runTest(dispatcher) {
        val vm = model(SavedCollectionsMode.Editor)
        runCurrent()
        vm.onAction(SavedCollectionsAction.Title(" My list "))
        vm.onAction(SavedCollectionsAction.Save)
        runCurrent()
        assertEquals(1, saved.creates)
        assertEquals("created", vm.state.value.collection?.summary?.id)
        assertEquals(SavedCollectionVisibility.Private, vm.state.value.collection?.summary?.visibility)
        assertTrue(vm.state.value.collection?.places.orEmpty().isEmpty())
        assertFalse(vm.state.value.hasEdits())
        assertEquals(0, snapshots.creates)
        assertEquals(0, snapshots.favoriteReads)
        assertEquals(0, saved.itemWrites)
    }

    @Test fun coverFailureKeepsDraftWithoutCreatingAnEmptyList() = runTest(dispatcher) {
        val vm = model(SavedCollectionsMode.Editor)
        runCurrent()
        saved.uploadFailure = true
        vm.onAction(SavedCollectionsAction.Title("Cover list"))
        vm.onAction(SavedCollectionsAction.CoverPicked(cover, vm.state.value.accountVersion))
        vm.onAction(SavedCollectionsAction.Save)
        runCurrent()
        assertNull(vm.state.value.collection)
        assertEquals(0, saved.creates)
        assertNotNull(vm.state.value.coverInput)
        assertEquals(SavedCollectionsFailure.Save, vm.state.value.failure)
        saved.uploadFailure = false
        vm.onAction(SavedCollectionsAction.Save)
        runCurrent()
        assertEquals(1, saved.creates)
        assertEquals(2, saved.uploads)
        assertNull(vm.state.value.coverInput)
        assertNull(vm.state.value.failure)
    }

    @Test fun metadataConflictRetainsDraftUntilExplicitReload() = runTest(dispatcher) {
        val vm = model(SavedCollectionsMode.Editor, "private")
        runCurrent()
        saved.updateFailure = SavedCollectionConflict()
        vm.onAction(SavedCollectionsAction.Title("Unsaved title"))
        vm.onAction(SavedCollectionsAction.Save)
        runCurrent()
        assertEquals("Unsaved title", vm.state.value.title)
        assertEquals(SavedCollectionsFailure.Conflict, vm.state.value.failure)
        assertEquals(0, saved.creates)
        saved.value = privateList.copy(summary = privateList.summary.copy(title = "Other device", revision = 3))
        vm.onAction(SavedCollectionsAction.Reload)
        runCurrent()
        assertEquals("Other device", vm.state.value.title)
        assertEquals(3L, vm.state.value.collection?.summary?.revision)
    }

    @Test fun changedAccountErasesInputAndRejectsAnOldGalleryCallback() = runTest(dispatcher) {
        val vm = model(SavedCollectionsMode.Editor)
        runCurrent()
        val version = vm.state.value.accountVersion
        vm.onAction(SavedCollectionsAction.CoverPicked(cover, version))
        runCurrent()
        val retained = checkNotNull(vm.state.value.coverInput).bytes
        account.owner.value = "second"
        runCurrent()
        assertTrue(retained.all { it == 0.toByte() })
        vm.onAction(SavedCollectionsAction.CoverPicked(cover, version))
        runCurrent()
        assertNull(vm.state.value.coverInput)
        assertEquals(0, saved.uploads)
    }

    @Test fun freshPickerMembershipsAreReadyWithoutStartingAnotherLoad() = runTest(dispatcher) {
        saved.cachedLists = listOf(privateList.summary.copy(containsItem = true))
        saved.cachedListsFresh = true
        saved.mineGate = CompletableDeferred()
        val vm = model(SavedCollectionsMode.Picker)
        assertTrue(vm.state.value.membershipsLoaded)
        assertEquals(setOf("private"), vm.state.value.memberships)
        assertFalse(vm.state.value.loading)
        assertFalse(vm.state.value.refreshing)
        runCurrent()
        assertEquals(0, saved.mineReads)
        assertEquals(0, account.loads)
    }

    @Test fun staleMembershipCardsStayDisabledUntilTheTargetIsRevalidated() = runTest(dispatcher) {
        saved.cachedLists = listOf(privateList.summary.copy(containsItem = true))
        saved.lists = listOf(privateList.summary)
        saved.mineGate = CompletableDeferred()
        val vm = model(SavedCollectionsMode.Picker)
        assertFalse(vm.state.value.membershipsLoaded)
        assertTrue(vm.state.value.refreshing)
        vm.onAction(SavedCollectionsAction.CommitMemberships)
        runCurrent()
        assertEquals(0, saved.membershipWrites)
        saved.mineGate!!.complete(Unit)
        runCurrent()
        assertTrue(vm.state.value.membershipsLoaded)
        assertTrue(vm.state.value.memberships.isEmpty())
    }

    @Test fun doneWithoutChangesClosesWithoutLoadingReadingOrWriting() = runTest(dispatcher) {
        val vm = model(SavedCollectionsMode.Picker)
        val events = mutableListOf<SavedCollectionsEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.collect { events += it } }
        runCurrent()
        val reads = saved.mineReads
        saved.mineGate = CompletableDeferred()
        vm.onAction(SavedCollectionsAction.CommitMemberships)
        runCurrent()
        assertTrue(SavedCollectionsEvent.Back in events)
        assertFalse(vm.state.value.busy)
        assertFalse(vm.state.value.loading)
        assertEquals(reads, saved.mineReads)
        assertEquals(0, saved.membershipWrites)
    }

    @Test fun revertingTheDraftSelectionDoesNotPersistAnything() = runTest(dispatcher) {
        saved.lists = listOf(privateList.summary.copy(containsItem = true))
        val vm = model(SavedCollectionsMode.Picker)
        runCurrent()
        vm.onAction(SavedCollectionsAction.ToggleMembership("private"))
        vm.onAction(SavedCollectionsAction.ToggleMembership("private"))
        vm.onAction(SavedCollectionsAction.CommitMemberships)
        runCurrent()
        assertEquals(setOf("private"), vm.state.value.memberships)
        assertEquals(1, saved.mineReads)
        assertEquals(0, saved.membershipWrites)
        assertFalse(vm.state.value.busy)
    }

    @Test fun confirmedRemovalUpdatesTheBaselineAndReopensFromFreshCache() = runTest(dispatcher) {
        saved.lists = listOf(privateList.summary.copy(containsItem = true))
        val vm = model(SavedCollectionsMode.Picker)
        runCurrent()
        vm.onAction(SavedCollectionsAction.ToggleMembership("private"))
        vm.onAction(SavedCollectionsAction.CommitMemberships)
        runCurrent()
        assertTrue(vm.state.value.memberships.isEmpty())
        assertFalse(vm.state.value.lists.single().containsItem)
        val reads = saved.mineReads
        val reopened = model(SavedCollectionsMode.Picker)
        runCurrent()
        assertTrue(reopened.state.value.membershipsLoaded)
        assertTrue(reopened.state.value.memberships.isEmpty())
        assertFalse(reopened.state.value.refreshing)
        assertEquals(reads, saved.mineReads)
    }

    @Test fun failedMembershipWriteKeepsTheDraftAndRetryUsesTheOriginalBaseline() = runTest(dispatcher) {
        saved.lists = listOf(privateList.summary.copy(containsItem = true))
        saved.membershipFailure = IllegalStateException("Offline")
        val vm = model(SavedCollectionsMode.Picker)
        runCurrent()
        vm.onAction(SavedCollectionsAction.ToggleMembership("private"))
        vm.onAction(SavedCollectionsAction.CommitMemberships)
        runCurrent()
        assertEquals(SavedCollectionsFailure.Membership, vm.state.value.failure)
        assertTrue(vm.state.value.memberships.isEmpty())
        assertTrue(vm.state.value.lists.single().containsItem)
        saved.membershipFailure = null
        vm.onAction(SavedCollectionsAction.CommitMemberships)
        runCurrent()
        assertEquals(2, saved.membershipWrites)
        assertTrue(saved.sentMemberships.isEmpty())
        assertFalse(vm.state.value.lists.single().containsItem)
    }

    @Test fun cancelDoesNotWriteMembershipOrRollbackGlobalFavorite() = runTest(dispatcher) {
        val vm = model(SavedCollectionsMode.Picker)
        runCurrent()
        vm.onAction(SavedCollectionsAction.ToggleMembership("public"))
        vm.onAction(SavedCollectionsAction.Back)
        runCurrent()
        assertEquals(0, saved.membershipWrites)
        assertEquals(0, saved.creates)
        assertEquals(0, snapshots.creates)
        assertEquals(0, snapshots.favoriteReads)
    }

    @Test fun aSlowPickerLoadExposesLoadingAndCanBeCancelledWithoutWriting() = runTest(dispatcher) {
        saved.mineGate = CompletableDeferred()
        val vm = model(SavedCollectionsMode.Picker)
        val events = mutableListOf<SavedCollectionsEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.collect { events += it } }
        runCurrent()
        assertTrue(vm.state.value.loading)
        assertFalse(vm.state.value.membershipsLoaded)
        vm.onAction(SavedCollectionsAction.CommitMemberships)
        vm.onAction(SavedCollectionsAction.Back)
        runCurrent()
        assertTrue(SavedCollectionsEvent.Back in events)
        assertEquals(0, saved.membershipWrites)
        assertEquals(0, saved.creates)
        saved.mineGate!!.complete(Unit)
        runCurrent()
        assertFalse(vm.state.value.membershipsLoaded)
    }

    @Test fun membershipSelectionIsSentOnceAsAnAtomicSet() = runTest(dispatcher) {
        saved.membershipGate = CompletableDeferred()
        val vm = model(SavedCollectionsMode.Picker)
        runCurrent()
        vm.onAction(SavedCollectionsAction.ToggleMembership("private"))
        vm.onAction(SavedCollectionsAction.ToggleMembership("public"))
        vm.onAction(SavedCollectionsAction.CommitMemberships)
        runCurrent()
        vm.onAction(SavedCollectionsAction.CommitMemberships)
        runCurrent()
        assertEquals(1, saved.membershipWrites)
        assertEquals(setOf("private", "public"), saved.sentMemberships)
        assertEquals(target, saved.sentTarget)
        saved.membershipGate!!.complete(Unit)
        runCurrent()
    }

    @Test fun profileSettingRejectsPrivateListsAndSupportsNone() = runTest(dispatcher) {
        val vm = model(SavedCollectionsMode.Preference)
        runCurrent()
        vm.onAction(SavedCollectionsAction.Feature("private"))
        runCurrent()
        assertEquals(0, saved.featureWrites)
        vm.onAction(SavedCollectionsAction.Feature(null))
        runCurrent()
        assertNull(vm.state.value.featuredId)
        assertEquals(1, saved.featureWrites)
        assertEquals(0, snapshots.favoriteReads)
    }

    @Test fun preferenceRefreshClearsTheTitleOfACollectionMadePrivateElsewhere() = runTest(dispatcher) {
        val vm = model(SavedCollectionsMode.Preference)
        runCurrent()
        assertEquals("public", vm.state.value.featuredId)
        saved.lists = listOf(publicList.summary.copy(visibility = SavedCollectionVisibility.Private))
        saved.featuredIdValue = null
        vm.onAction(SavedCollectionsAction.Reload)
        runCurrent()
        assertNull(vm.state.value.featuredId)
        assertTrue(vm.state.value.lists.none { it.visibility == SavedCollectionVisibility.Public })
    }

    @Test fun featuredRefreshDropsStalePublicContentBeforeTheRequestCompletes() = runTest(dispatcher) {
        val vm = model(SavedCollectionsMode.Featured)
        runCurrent()
        assertNotNull(vm.state.value.collection)
        saved.featuredGate = CompletableDeferred()
        saved.featuredValue = null
        vm.onAction(SavedCollectionsAction.Reload)
        runCurrent()
        assertNull(vm.state.value.collection)
        saved.featuredGate!!.complete(Unit)
        runCurrent()
        assertNull(vm.state.value.collection)
        assertEquals(0, account.loads)
        assertEquals(0, snapshots.favoriteReads)
    }

    @Test fun privateListExportOmitsLinksAndAccountChangeInvalidatesItsCompletion() = runTest(dispatcher) {
        val vm = model(SavedCollectionsMode.Editor, "private")
        val events = mutableListOf<SavedCollectionsEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.collect { events += it } }
        runCurrent()
        vm.onAction(SavedCollectionsAction.ShareLink)
        vm.onAction(SavedCollectionsAction.ShareImages)
        runCurrent()
        assertTrue(events.none { it is SavedCollectionsEvent.Share })
        val export = events.filterIsInstance<SavedCollectionsEvent.Export>().single()
        assertTrue(export.value.url.isBlank())
        assertTrue(vm.isCurrentExport(export.epoch, export.value.id))
        account.owner.value = null
        runCurrent()
        assertFalse(vm.isCurrentExport(export.epoch, export.value.id))
    }

    @Test fun anonymousListReadNeverLoadsPrivateAccountOrFavorites() = runTest(dispatcher) {
        val vm = model(SavedCollectionsMode.Public, "public")
        runCurrent()
        assertEquals(publicList, vm.state.value.collection)
        assertEquals(0, account.loads)
        assertEquals(0, snapshots.favoriteReads)
        vm.onAction(SavedCollectionsAction.Save)
        runCurrent()
        assertEquals(0, saved.creates)
        assertEquals(0, saved.updates)
    }

    @Test fun pendingGalleryPreparationCannotPublishThePreviousCover() = runTest(dispatcher) {
        val vm = model(SavedCollectionsMode.Editor)
        runCurrent()
        vm.onAction(SavedCollectionsAction.Title("Waiting for cover"))
        vm.onAction(SavedCollectionsAction.CoverPreparing(true, vm.state.value.accountVersion))
        vm.onAction(SavedCollectionsAction.Save)
        runCurrent()
        assertEquals(0, saved.creates)
    }

    @Test fun aPrivatePosterNeverCarriesAnAccidentallyProvidedCanonicalLink() {
        val value = privateList.copy(summary = privateList.summary.copy(url = "https://fixture.invalid/private"))
        assertTrue(value.toSharedPoster().url.isBlank())
    }

    @Test fun aFailedPickerLoadCannotAccidentallyClearAllMemberships() = runTest(dispatcher) {
        saved.mineFailure = IllegalStateException("Offline")
        val vm = model(SavedCollectionsMode.Picker)
        runCurrent()
        vm.onAction(SavedCollectionsAction.CommitMemberships)
        runCurrent()
        assertEquals(SavedCollectionsFailure.Load, vm.state.value.failure)
        assertEquals(0, saved.membershipWrites)
    }

    @Test fun failedPickerLoadCannotCreateThenReplaceUnknownMemberships() = runTest(dispatcher) {
        saved.lists = listOf(privateList.summary.copy(containsItem = true))
        saved.mineFailure = IllegalStateException("Offline")
        val vm = model(SavedCollectionsMode.Picker)
        runCurrent()
        vm.onAction(SavedCollectionsAction.QuickTitle("New list"))
        vm.onAction(SavedCollectionsAction.CreateQuick)
        vm.onAction(SavedCollectionsAction.Title("Clears transient failure"))
        vm.onAction(SavedCollectionsAction.CommitMemberships)
        runCurrent()
        assertFalse(vm.state.value.membershipsLoaded)
        assertNull(vm.state.value.quickTitle)
        assertEquals(0, saved.creates)
        assertEquals(0, saved.membershipWrites)
        assertTrue(saved.lists.single().containsItem)
    }

    @Test fun successfulPickerRetryPreservesLoadedMembershipsWhenCreatingAList() = runTest(dispatcher) {
        saved.mineFailure = IllegalStateException("Offline")
        val vm = model(SavedCollectionsMode.Picker)
        runCurrent()
        saved.mineFailure = null
        saved.lists = listOf(privateList.summary.copy(containsItem = true))
        vm.onAction(SavedCollectionsAction.Reload)
        runCurrent()
        assertTrue(vm.state.value.membershipsLoaded)
        vm.onAction(SavedCollectionsAction.QuickTitle("New list"))
        vm.onAction(SavedCollectionsAction.CreateQuick)
        runCurrent()
        vm.onAction(SavedCollectionsAction.CommitMemberships)
        runCurrent()
        assertEquals(1, saved.creates)
        assertEquals(1, saved.membershipWrites)
        assertEquals(setOf("private", "created"), saved.sentMemberships)
    }

    @Test fun successfulEmptyPickerLoadAllowsFirstListCreation() = runTest(dispatcher) {
        saved.lists = emptyList()
        val vm = model(SavedCollectionsMode.Picker)
        runCurrent()
        assertTrue(vm.state.value.membershipsLoaded)
        vm.onAction(SavedCollectionsAction.QuickTitle("First list"))
        vm.onAction(SavedCollectionsAction.CreateQuick)
        runCurrent()
        vm.onAction(SavedCollectionsAction.CommitMemberships)
        runCurrent()
        assertEquals(1, saved.creates)
        assertEquals(setOf("created"), saved.sentMemberships)
    }

    @Test fun aGalleryResultAfterCancelCannotRepopulateTheHiddenDraft() = runTest(dispatcher) {
        val vm = model(SavedCollectionsMode.Editor)
        runCurrent()
        val version = vm.state.value.accountVersion
        vm.onAction(SavedCollectionsAction.Back)
        vm.onAction(SavedCollectionsAction.CoverPicked(cover, version))
        runCurrent()
        assertNull(vm.state.value.coverInput)
        assertEquals(0, saved.uploads)
    }

    @Test fun cancelledLoadForTheSameAccountIsAnErrorInsteadOfAnEmptyLibrary() = runTest(dispatcher) {
        saved.mineFailure = CancellationException("Interrupted load")
        val vm = model(SavedCollectionsMode.Library)
        runCurrent()
        assertFalse(vm.state.value.loading)
        assertEquals(SavedCollectionsFailure.Load, vm.state.value.failure)
        assertTrue(vm.state.value.lists.isEmpty())
    }

    @Test fun cancelledCoverSaveRetainsDraftWithoutCreatingAList() = runTest(dispatcher) {
        saved.uploadError = CancellationException("Interrupted upload")
        val vm = model(SavedCollectionsMode.Editor)
        runCurrent()
        vm.onAction(SavedCollectionsAction.Title("Pending cover"))
        vm.onAction(SavedCollectionsAction.CoverPicked(cover, vm.state.value.accountVersion))
        vm.onAction(SavedCollectionsAction.Save)
        runCurrent()
        assertNull(vm.state.value.collection)
        assertEquals(0, saved.creates)
        assertEquals(SavedCollectionsFailure.Save, vm.state.value.failure)
        assertNotNull(vm.state.value.coverInput)
        assertFalse(vm.state.value.busy)
    }

    @Test fun editorLoadsOnlyItsOwnItemsWithoutImportingFavorites() = runTest(dispatcher) {
        val vm = model(SavedCollectionsMode.Editor, "private")
        runCurrent()
        assertEquals(privateList.places, vm.state.value.places)
        assertEquals(0, snapshots.favoriteReads)
    }

    @Test fun publishingEditsTheSameListAndDoesNotReplaceItsMemberships() = runTest(dispatcher) {
        val vm = model(SavedCollectionsMode.Editor, "private")
        runCurrent()
        val addedElsewhere = savedShop.copy(slug = "new-shop")
        saved.value = privateList.copy(places = listOf(savedShop, addedElsewhere))
        vm.onAction(SavedCollectionsAction.Visibility(SavedCollectionVisibility.Public))
        vm.onAction(SavedCollectionsAction.Save)
        runCurrent()
        assertEquals("private", vm.state.value.collection?.summary?.id)
        assertEquals(SavedCollectionVisibility.Public, vm.state.value.visibility)
        assertEquals(listOf(savedShop, addedElsewhere), vm.state.value.places)
        assertEquals(0, saved.creates)
        assertEquals(0, saved.itemWrites)
    }

    @Test fun libraryMovesPublishedCollectionInsteadOfKeepingPrivateCopy() = runTest(dispatcher) {
        val vm = model(SavedCollectionsMode.Library)
        runCurrent()
        saved.lists = listOf(privateList.summary.copy(visibility = SavedCollectionVisibility.Public))
        saved.changes.emit(Unit)
        runCurrent()
        assertEquals(listOf("private"), vm.state.value.lists.map { it.id })
        assertTrue(vm.state.value.lists.all { it.visibility == SavedCollectionVisibility.Public })
    }

    @Test fun mutationDuringLibraryLoadSchedulesARefreshAfterTheStaleRead() = runTest(dispatcher) {
        saved.mineGate = CompletableDeferred()
        val vm = model(SavedCollectionsMode.Library)
        runCurrent()
        saved.lists = listOf(publicList.summary)
        saved.changes.emit(Unit)
        runCurrent()
        saved.mineGate!!.complete(Unit)
        runCurrent()
        assertEquals(listOf(publicList.summary), vm.state.value.lists)
        assertEquals(2, saved.mineReads)
    }

    @Test fun pickerPreservesMembershipAddedElsewhereWhileItWasOpen() = runTest(dispatcher) {
        saved.lists = listOf(privateList.summary.copy(containsItem = true), publicList.summary)
        val vm = model(SavedCollectionsMode.Picker)
        runCurrent()
        vm.onAction(SavedCollectionsAction.ToggleMembership("private"))
        runCurrent()
        saved.lists = saved.lists.map { it.copy(containsItem = true) }
        vm.onAction(SavedCollectionsAction.CommitMemberships)
        runCurrent()
        assertEquals(setOf("public"), saved.sentMemberships)
    }

    @Test fun cachedLibraryAppearsBeforeFirstCoroutineAndRefreshesWithoutBlockingLoader() = runTest(dispatcher) {
        saved.cachedLists = listOf(privateList.summary)
        saved.mineGate = CompletableDeferred()
        val vm = model(SavedCollectionsMode.Library)
        assertEquals(listOf(privateList.summary), vm.state.value.lists)
        assertTrue(vm.state.value.listsLoaded)
        assertFalse(vm.state.value.loading)
        saved.lists = listOf(publicList.summary)
        runCurrent()
        assertTrue(vm.state.value.refreshing)
        saved.mineGate!!.complete(Unit)
        runCurrent()
        assertEquals(listOf(publicList.summary), vm.state.value.lists)
        assertFalse(vm.state.value.refreshing)
    }

    @Test fun recreatedLibraryUsesPreviousSuccessfulOwnerReadInItsFirstFrame() = runTest(dispatcher) {
        val first = model(SavedCollectionsMode.Library)
        runCurrent()
        assertTrue(first.state.value.listsLoaded)
        saved.mineGate = CompletableDeferred()
        val reopened = model(SavedCollectionsMode.Library)
        assertEquals(first.state.value.lists, reopened.state.value.lists)
        assertFalse(reopened.state.value.loading)
        assertTrue(reopened.state.value.refreshing)
        runCurrent()
        saved.mineGate!!.complete(Unit)
        runCurrent()
    }

    @Test fun cachedEmptyLibrarySkipsInitialLoadingAndCanRefreshInBackground() = runTest(dispatcher) {
        saved.cachedLists = emptyList()
        saved.mineGate = CompletableDeferred()
        val vm = model(SavedCollectionsMode.Library)
        assertTrue(vm.state.value.listsLoaded)
        assertFalse(vm.state.value.loading)
        assertTrue(vm.state.value.lists.isEmpty())
        runCurrent()
        assertTrue(vm.state.value.refreshing)
        saved.mineGate!!.complete(Unit)
        runCurrent()
        assertEquals(saved.lists, vm.state.value.lists)
    }

    @Test fun cachedPreferenceKeepsSelectedListDuringBackgroundRefresh() = runTest(dispatcher) {
        saved.cachedLists = listOf(publicList.summary)
        saved.cachedFeaturedValue = SavedCollectionFeaturedSelection("public")
        saved.mineGate = CompletableDeferred()
        val vm = model(SavedCollectionsMode.Preference)
        assertEquals("public", vm.state.value.featuredId)
        assertTrue(vm.state.value.listsLoaded)
        assertFalse(vm.state.value.loading)
        runCurrent()
        assertTrue(vm.state.value.refreshing)
        saved.mineGate!!.complete(Unit)
        runCurrent()
        assertEquals("public", vm.state.value.featuredId)
    }

    @Test fun cachedExplicitlyHiddenPreferenceIsReadyWithoutFalseToggleFlash() = runTest(dispatcher) {
        saved.cachedLists = listOf(publicList.summary)
        saved.cachedFeaturedValue = SavedCollectionFeaturedSelection(null)
        val vm = model(SavedCollectionsMode.Preference)
        assertNull(vm.state.value.featuredId)
        assertTrue(vm.state.value.listsLoaded)
        assertFalse(vm.state.value.loading)
        assertTrue(vm.state.value.refreshing)
    }

    @Test fun listCacheWithoutFeaturedSelectionStillNeedsInitialPreferenceLoad() = runTest(dispatcher) {
        saved.cachedLists = listOf(publicList.summary)
        saved.mineGate = CompletableDeferred()
        val vm = model(SavedCollectionsMode.Preference)
        assertFalse(vm.state.value.listsLoaded)
        assertTrue(vm.state.value.loading)
        saved.mineGate!!.complete(Unit)
        runCurrent()
    }

    @Test fun failedPreferenceRefreshKeepsCachedSelectionAndLists() = runTest(dispatcher) {
        saved.cachedLists = listOf(publicList.summary)
        saved.cachedFeaturedValue = SavedCollectionFeaturedSelection("public")
        saved.featuredFailure = IllegalStateException("Offline")
        val vm = model(SavedCollectionsMode.Preference)
        runCurrent()
        assertEquals("public", vm.state.value.featuredId)
        assertEquals(listOf(publicList.summary), vm.state.value.lists)
        assertTrue(vm.state.value.listsLoaded)
        assertFalse(vm.state.value.loading)
        assertEquals(SavedCollectionsFailure.Load, vm.state.value.failure)
    }

    @Test fun failedBackgroundRefreshKeepsCachedCardsAndReportsError() = runTest(dispatcher) {
        saved.cachedLists = listOf(privateList.summary)
        saved.mineFailure = IllegalStateException("Offline")
        val vm = model(SavedCollectionsMode.Library)
        runCurrent()
        assertEquals(listOf(privateList.summary), vm.state.value.lists)
        assertTrue(vm.state.value.listsLoaded)
        assertFalse(vm.state.value.loading)
        assertEquals(SavedCollectionsFailure.Load, vm.state.value.failure)
        assertIs<SavedOwnerProfileContent.Lists>(savedOwnerProfileContent(vm.state.value))
    }

    @Test fun accountSwitchClearsCachedOwnerCardsDuringPendingRefresh() = runTest(dispatcher) {
        saved.cachedLists = listOf(privateList.summary)
        saved.mineGate = CompletableDeferred()
        val vm = model(SavedCollectionsMode.Library)
        runCurrent()
        account.owner.value = "second"
        runCurrent()
        assertTrue(vm.state.value.lists.isEmpty())
        assertFalse(vm.state.value.listsLoaded)
        assertNull(saved.cachedMine())
        account.owner.value = null
        runCurrent()
        assertFalse(vm.state.value.signedIn)
        assertTrue(vm.state.value.lists.isEmpty())
    }

    @Test fun mutationDuringCachedRefreshQueuesAnotherRead() = runTest(dispatcher) {
        saved.cachedLists = listOf(privateList.summary)
        saved.mineGate = CompletableDeferred()
        val vm = model(SavedCollectionsMode.Library)
        runCurrent()
        saved.changes.emit(Unit)
        runCurrent()
        saved.lists = listOf(publicList.summary)
        saved.mineGate!!.complete(Unit)
        runCurrent()
        assertEquals(2, saved.mineReads)
        assertEquals(listOf(publicList.summary), vm.state.value.lists)
    }

    @Test fun existingCollectionOpensForReadingAndDiscardRestoresTheSavedVersion() = runTest(dispatcher) {
        val vm = model(SavedCollectionsMode.Editor, "private")
        runCurrent()
        assertFalse(vm.state.value.editing)
        vm.onAction(SavedCollectionsAction.StartEditing)
        runCurrent()
        assertTrue(vm.state.value.editing)
        assertFalse(vm.state.value.hasUnsavedInput())
        val version = vm.state.value.accountVersion
        vm.onAction(SavedCollectionsAction.Title("Draft"))
        vm.onAction(SavedCollectionsAction.TogglePlace(savedShop.key))
        vm.onAction(SavedCollectionsAction.CoverPicked(cover, version))
        runCurrent()
        assertTrue(vm.state.value.hasUnsavedInput())
        val retained = checkNotNull(vm.state.value.coverInput).bytes
        vm.onAction(SavedCollectionsAction.DiscardEdits)
        vm.onAction(SavedCollectionsAction.CoverPicked(cover, version))
        runCurrent()
        assertFalse(vm.state.value.editing)
        assertFalse(vm.state.value.hasEdits())
        assertEquals("Private", vm.state.value.title)
        assertTrue(retained.all { it == 0.toByte() })
        assertNull(vm.state.value.coverInput)
        assertEquals(0, saved.updates + saved.itemWrites + saved.uploads)
    }

    @Test fun untouchedNewCollectionHasNothingToDiscard() = runTest(dispatcher) {
        val vm = model(SavedCollectionsMode.Editor)
        runCurrent()
        assertFalse(vm.state.value.hasUnsavedInput())
        vm.onAction(SavedCollectionsAction.Title("Weekend"))
        runCurrent()
        assertTrue(vm.state.value.hasUnsavedInput())
    }

    @Test fun pullToRefreshReadsTheLibraryAgain() = runTest(dispatcher) {
        val vm = model(SavedCollectionsMode.Library)
        runCurrent()
        val reads = saved.mineReads
        vm.onAction(SavedCollectionsAction.Refresh)
        runCurrent()
        assertEquals(reads + 1, saved.mineReads)
        assertFalse(vm.state.value.refreshing)
    }

    private fun model(mode: SavedCollectionsMode, id: String? = null): SavedCollectionsViewModel {
        saved.currentOwner = { account.currentId() }
        return SavedCollectionsViewModel(saved, snapshots, account, mode, id, target.takeIf { mode == SavedCollectionsMode.Picker },
            "author".takeIf { mode == SavedCollectionsMode.Featured })
    }
}
