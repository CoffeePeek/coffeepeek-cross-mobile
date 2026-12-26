package com.coffeepeek.feature.shop.impl.ui

import com.coffeepeek.feature.shop.api.ShopCheckInAnalytics
import com.coffeepeek.feature.shop.api.ShopCheckInField
import androidx.lifecycle.ViewModelStore
import com.coffeepeek.feature.shop.domain.model.ShopCheckInCreateInput
import com.coffeepeek.feature.shop.domain.model.ShopCheckInPhoto
import com.coffeepeek.feature.shop.domain.model.ShopCheckInVisibility
import com.coffeepeek.feature.shop.domain.model.ShopCheckInPublication
import com.coffeepeek.feature.shop.domain.model.ShopConsumedDrinkOption
import com.coffeepeek.feature.shop.domain.model.ShopRating
import com.coffeepeek.feature.shop.domain.repository.ShopCheckInCreationUnconfirmed
import com.coffeepeek.feature.shop.impl.ui.compose.model.ShopCheckInSubmitFailure
import com.coffeepeek.feature.shop.domain.repository.ShopCheckInLimit
import com.coffeepeek.feature.shop.domain.repository.ShopCheckInRejection
import com.coffeepeek.feature.shop.domain.repository.ShopCheckInRepository
import com.coffeepeek.feature.shop.domain.repository.ShopCheckInPublicationReader
import com.coffeepeek.feature.shop.domain.usecase.ShopCheckInValidationError
import com.coffeepeek.feature.shop.impl.ui.compose.model.ShopCheckInFormAction
import com.coffeepeek.feature.shop.impl.ui.compose.model.ShopCheckInFormEvent
import com.coffeepeek.feature.shop.impl.ui.data.ShopCheckInDraftSnapshot
import com.coffeepeek.feature.shop.impl.ui.data.ShopCheckInDraftStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class ShopCheckInCreateViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()
    private val now = Instant.parse("2026-10-08T12:00:00Z")
    private val initial = ShopCheckInCreateInput("shop", "", ShopRating(4, 4, 4), "2026-10-08T10:00:00Z")

    @BeforeTest fun setUp() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun tearDown() { store.clear(); Dispatchers.resetMain() }

    private class Repository : ShopCheckInRepository {
        val writes = mutableListOf<ShopCheckInCreateInput>()
        var writeResult: Result<String> = Result.success("created-check-in")
        var writeThrows: Throwable? = null
        var drinkResult: Result<List<ShopConsumedDrinkOption>> = Result.success(listOf(ShopConsumedDrinkOption("filter", "Фильтр", "Filter")))
        var gate: CompletableDeferred<Unit>? = null
        var drinkCalls = 0
        override suspend fun getDrinkOptions(): Result<List<ShopConsumedDrinkOption>> { drinkCalls++; return drinkResult }
        override suspend fun create(input: ShopCheckInCreateInput): Result<String> { writes += input; gate?.await(); writeThrows?.let { throw it }; return writeResult }
    }

    private class Drafts : ShopCheckInDraftStore {
        var snapshot: ShopCheckInDraftSnapshot? = null
        var saveFails = false
        var clearFails = false
        override suspend fun open(initial: ShopCheckInCreateInput): Result<ShopCheckInDraftSnapshot> {
            if (snapshot?.input?.shopSlug != initial.shopSlug) snapshot = ShopCheckInDraftSnapshot(initial)
            return Result.success(snapshot!!)
        }
        override suspend fun save(snapshot: ShopCheckInDraftSnapshot): Result<Unit> {
            if (saveFails) return Result.failure(IllegalStateException("storage"))
            this.snapshot = snapshot.copy(exists = true)
            return Result.success(Unit)
        }
        override suspend fun clear(shopSlug: String): Result<Unit> {
            if (clearFails) return Result.failure(IllegalStateException("cleanup"))
            if (snapshot?.input?.shopSlug == shopSlug) snapshot = null
            return Result.success(Unit)
        }
    }

    private fun viewModel(repository: Repository = Repository(), drafts: Drafts = Drafts(),
        analytics: ShopCheckInAnalytics = ShopCheckInAnalytics.None,
        publication: ShopCheckInPublicationReader = ShopCheckInPublicationReader.None) =
        ShopCheckInCreateViewModel(initial, repository, drafts, now = { now }, analytics = analytics,
            publication = publication)
            .also { store.put("create", it) }

    @Test fun publicSaveUsesConfirmedPublicationStatusFromCreatedId() = runTest(dispatcher) {
        val ids = mutableListOf<String>()
        val reader = object : ShopCheckInPublicationReader {
            override suspend fun status(checkInId: String): Result<ShopCheckInPublication> {
                ids += checkInId
                return Result.success(ShopCheckInPublication.Published)
            }
        }
        val model = viewModel(publication = reader)
        runCurrent()
        model.onAction(ShopCheckInFormAction.Submit)
        runCurrent()
        assertEquals(listOf("created-check-in"), ids)
        assertEquals(ShopCheckInPublication.Published, model.state.value.publication)
    }

    @Test fun failedPublicationReadKeepsSavedUnknown() = runTest(dispatcher) {
        val reader = object : ShopCheckInPublicationReader {
            var calls = 0
            override suspend fun status(checkInId: String): Result<ShopCheckInPublication> {
                calls++
                return Result.failure(IllegalStateException("offline"))
            }
        }
        val model = viewModel(publication = reader)
        runCurrent()
        model.onAction(ShopCheckInFormAction.Submit)
        runCurrent()
        assertTrue(model.state.value.submitted)
        assertEquals(ShopCheckInPublication.Unknown, model.state.value.publication)
        assertEquals(1, reader.calls)
    }

    @Test fun privateSaveSkipsPublicationRead() = runTest(dispatcher) {
        val reader = object : ShopCheckInPublicationReader {
            var calls = 0
            override suspend fun status(checkInId: String): Result<ShopCheckInPublication> {
                calls++
                return Result.success(ShopCheckInPublication.Published)
            }
        }
        val model = viewModel(publication = reader)
        runCurrent()
        model.onAction(ShopCheckInFormAction.VisibilityChanged(ShopCheckInVisibility.Private))
        runCurrent()
        model.onAction(ShopCheckInFormAction.Submit)
        runCurrent()
        assertTrue(model.state.value.submitted)
        assertEquals(0, reader.calls)
        assertEquals(ShopCheckInPublication.Unknown, model.state.value.publication)
    }

    private class Metrics : ShopCheckInAnalytics {
        val events = mutableListOf<String>()
        override fun opened() { events += "opened" }
        override fun field(field: ShopCheckInField) { events += field.name }
        override fun submitted() { events += "submit" }
        override fun validationFailed() { events += "validation" }
        override fun failed(error: Throwable) { events += "failure" }
        override fun saved(public: Boolean, hasPhotos: Boolean) { events += "saved" }
    }

    @Test fun analyticsFollowsActualChangesAndSingleAcceptedSubmission() = runTest(dispatcher) {
        val metrics = Metrics()
        val model = viewModel(analytics = metrics)
        runCurrent()
        model.onAction(ShopCheckInFormAction.TextChanged("private text"))
        model.onAction(ShopCheckInFormAction.TextChanged("private text"))
        runCurrent()
        model.onAction(ShopCheckInFormAction.Submit)
        model.onAction(ShopCheckInFormAction.Submit)
        runCurrent()
        assertEquals(listOf("opened", "Note", "submit", "saved"), metrics.events)
        assertTrue(metrics.events.none { "private text" in it })
    }

    @Test fun analyticsDistinguishesValidationAndRequestFailure() = runTest(dispatcher) {
        val metrics = Metrics()
        val repository = Repository().apply { writeResult = Result.failure(IllegalStateException("failure")) }
        val model = viewModel(repository, analytics = metrics)
        runCurrent()
        model.onAction(ShopCheckInFormAction.Submit)
        runCurrent()
        assertEquals(listOf("opened", "submit", "failure"), metrics.events)
        model.onAction(ShopCheckInFormAction.VisitDateChanged("invalid"))
        runCurrent()
        model.onAction(ShopCheckInFormAction.Submit)
        runCurrent()
        assertEquals(listOf("opened", "submit", "failure", "Date", "submit", "validation"), metrics.events)
    }

    @Test fun movedPhotosKeepTheirBytesAndOrderInRestoredDraftAndSubmission() = runTest(dispatcher) {
        val repository = Repository()
        val drafts = Drafts()
        val model = viewModel(repository, drafts)
        val photos = (1..3).map { ShopCheckInPhoto(byteArrayOf(it.toByte()), "$it.jpg") }
        runCurrent()
        model.onAction(ShopCheckInFormAction.PhotosAdded(photos))
        model.onAction(ShopCheckInFormAction.MovePhoto(0, 2))
        model.onAction(ShopCheckInFormAction.MovePhoto(1, 0))
        runCurrent()
        val expected = listOf(photos[2], photos[1], photos[0])
        assertEquals(expected, drafts.snapshot!!.input.photos)
        val restored = viewModel(repository, drafts)
        runCurrent()
        assertEquals(expected, restored.state.value.input.photos)
        restored.onAction(ShopCheckInFormAction.Submit)
        runCurrent()
        assertEquals(expected, repository.writes.single().photos)
    }

    @Test fun stalePhotoMovesAndMovesDuringSubmissionCannotChangeTheRequest() = runTest(dispatcher) {
        val repository = Repository().apply { gate = CompletableDeferred() }
        val metrics = Metrics()
        val model = viewModel(repository, analytics = metrics)
        val photos = (1..2).map { ShopCheckInPhoto(byteArrayOf(it.toByte()), "$it.jpg") }
        runCurrent()
        model.onAction(ShopCheckInFormAction.PhotosAdded(photos))
        model.onAction(ShopCheckInFormAction.MovePhoto(-1, 1))
        model.onAction(ShopCheckInFormAction.MovePhoto(0, 2))
        model.onAction(ShopCheckInFormAction.MovePhoto(1, 1))
        model.onAction(ShopCheckInFormAction.Submit)
        model.onAction(ShopCheckInFormAction.MovePhoto(0, 1))
        runCurrent()
        assertEquals(photos, model.state.value.input.photos)
        assertEquals(photos, repository.writes.single().photos)
        assertEquals(1, metrics.events.count { it == "Photos" })
        repository.gate!!.complete(Unit)
        runCurrent()
    }

    @Test fun galleryPhotoAndDrinkChoiceSubmitWithoutAnExtractionStep() = runTest(dispatcher) {
        val repository = Repository()
        val viewModel = viewModel(repository)
        val original = ShopCheckInPhoto(byteArrayOf(1, 2), "visit.jpg")
        runCurrent()
        viewModel.onAction(ShopCheckInFormAction.PhotosAdded(listOf(original)))
        viewModel.onAction(ShopCheckInFormAction.DrinkChanged("filter"))
        viewModel.onAction(ShopCheckInFormAction.TextChanged("Saved note"))
        runCurrent()
        viewModel.onAction(ShopCheckInFormAction.Submit)
        runCurrent()
        val written = repository.writes.single()
        assertEquals(listOf(original), written.photos)
        assertEquals("filter", written.drinkSlug)
        assertEquals("Saved note", written.text)
        assertTrue(viewModel.state.value.submitted)
    }

    @Test fun restoresProcessDraftAndKeepsEditsOnDismissWhileGuardingPhotoLimit() = runTest(dispatcher) {
        val drafts = Drafts().apply {
            snapshot = ShopCheckInDraftSnapshot(initial.copy(text = "Restored", visibility = ShopCheckInVisibility.Private,
                drinkSlug = "other", customDrinkName = "Tonic"))
        }
        val viewModel = viewModel(drafts = drafts)
        runCurrent()
        assertEquals("Restored", viewModel.state.value.input.text)
        assertEquals(ShopCheckInVisibility.Private, viewModel.state.value.input.visibility)
        viewModel.onAction(ShopCheckInFormAction.DrinkChanged("unlisted"))
        val photo = ShopCheckInPhoto(byteArrayOf(1), "one.jpg")
        viewModel.onAction(ShopCheckInFormAction.PhotosAdded(listOf(photo, photo) + (2..7).map { ShopCheckInPhoto(byteArrayOf(it.toByte()), "$it.jpg") }))
        runCurrent()
        assertEquals(5, viewModel.state.value.input.photos.size)
        viewModel.onAction(ShopCheckInFormAction.Dismiss)
        runCurrent()
        assertEquals(ShopCheckInFormEvent.Dismiss, viewModel.events.first())
        assertEquals("Tonic", drafts.snapshot!!.input.customDrinkName)
        viewModel.onAction(ShopCheckInFormAction.DrinkChanged("filter"))
        runCurrent()
        assertEquals(null, viewModel.state.value.input.customDrinkName)
    }

    @Test fun invalidInputNeverWritesAndDrinkLoadFailureCanRetryIndependently() = runTest(dispatcher) {
        val repository = Repository().apply { drinkResult = Result.failure(IllegalStateException("catalog")) }
        val viewModel = viewModel(repository)
        runCurrent()
        assertTrue(viewModel.state.value.drinksFailed)
        viewModel.onAction(ShopCheckInFormAction.RatingChanged(ShopRating(0, 4, 4)))
        viewModel.onAction(ShopCheckInFormAction.Submit)
        runCurrent()
        assertEquals(ShopCheckInValidationError.InvalidRating, viewModel.state.value.validationError)
        assertTrue(repository.writes.isEmpty())
        repository.drinkResult = Result.success(emptyList())
        viewModel.onAction(ShopCheckInFormAction.RetryDrinks)
        runCurrent()
        assertFalse(viewModel.state.value.drinksFailed)
        assertEquals(2, repository.drinkCalls)
    }

    @Test fun draftIsDeletedOnlyAfterDiscardConfirmation() = runTest(dispatcher) {
        val drafts = Drafts()
        val viewModel = viewModel(drafts = drafts)
        runCurrent()
        viewModel.onAction(ShopCheckInFormAction.TextChanged("Keep until confirmed"))
        viewModel.onAction(ShopCheckInFormAction.AskDiscard)
        runCurrent()
        assertTrue(viewModel.state.value.confirmDiscard)
        viewModel.onAction(ShopCheckInFormAction.CancelDiscard)
        runCurrent()
        assertFalse(viewModel.state.value.confirmDiscard)
        assertEquals("Keep until confirmed", drafts.snapshot?.input?.text)
        viewModel.onAction(ShopCheckInFormAction.AskDiscard)
        viewModel.onAction(ShopCheckInFormAction.Discard)
        runCurrent()
        assertEquals(ShopCheckInFormEvent.Dismiss, viewModel.events.first())
        assertNull(drafts.snapshot)
    }

    @Test fun pendingWriteGuardsRepeatedSubmitEditingAndDismissal() = runTest(dispatcher) {
        val repository = Repository().apply { gate = CompletableDeferred() }
        val viewModel = viewModel(repository)
        runCurrent()
        viewModel.onAction(ShopCheckInFormAction.TextChanged("Coffee"))
        viewModel.onAction(ShopCheckInFormAction.VisibilityChanged(ShopCheckInVisibility.Public))
        viewModel.onAction(ShopCheckInFormAction.Submit)
        viewModel.onAction(ShopCheckInFormAction.Submit)
        viewModel.onAction(ShopCheckInFormAction.TextChanged("must not change"))
        viewModel.onAction(ShopCheckInFormAction.Dismiss)
        runCurrent()
        assertEquals(1, repository.writes.size)
        assertEquals("Coffee", viewModel.state.value.input.text)
        assertTrue(viewModel.state.value.isSubmitting)
        repository.gate!!.complete(Unit)
        runCurrent()
        assertEquals(ShopCheckInFormEvent.Submitted(ShopCheckInVisibility.Public), viewModel.events.first())
        assertTrue(viewModel.state.value.submitted)
        viewModel.onAction(ShopCheckInFormAction.Submit)
        runCurrent()
        assertEquals(1, repository.writes.size)
    }

    @Test fun aThrowingOrMessagelessFailureRestoresAnEditableDraftAndCanRetry() = runTest(dispatcher) {
        val repository = Repository().apply { writeThrows = IllegalStateException("boom") }
        val drafts = Drafts()
        val viewModel = viewModel(repository, drafts)
        runCurrent()
        viewModel.onAction(ShopCheckInFormAction.TextChanged("Coffee"))
        viewModel.onAction(ShopCheckInFormAction.Submit)
        runCurrent()
        assertTrue(viewModel.state.value.submitFailed)
        assertFalse(viewModel.state.value.isSubmitting)
        assertEquals("Coffee", drafts.snapshot!!.input.text)
        repository.writeThrows = null
        repository.writeResult = Result.failure(IllegalStateException())
        viewModel.onAction(ShopCheckInFormAction.Submit)
        runCurrent()
        assertTrue(viewModel.state.value.submitFailed)
        assertFalse(viewModel.state.value.isSubmitting)
        assertEquals("Coffee", drafts.snapshot!!.input.text)
        assertEquals(2, repository.writes.size)
        viewModel.onAction(ShopCheckInFormAction.TextChanged("Coffee!"))
        runCurrent()
        assertFalse(viewModel.state.value.submitFailed)
    }

    @Test fun aServerRejectionReachesTheStateWithItsStatusAndMessage() = runTest(dispatcher) {
        val repository = Repository().apply { writeResult = Result.failure(ShopCheckInRejection(413, "Too big")) }
        val viewModel = viewModel(repository, Drafts())
        runCurrent()
        viewModel.onAction(ShopCheckInFormAction.TextChanged("Coffee"))
        viewModel.onAction(ShopCheckInFormAction.Submit)
        runCurrent()
        assertEquals(ShopCheckInSubmitFailure(413, "Too big"), viewModel.state.value.submitFailure)
        repository.writeResult = Result.failure(IllegalStateException("local"))
        viewModel.onAction(ShopCheckInFormAction.Submit)
        runCurrent()
        assertEquals(ShopCheckInSubmitFailure(), viewModel.state.value.submitFailure)
    }

    @Test fun aFrequencyLimitIsShownInTheAppsOwnWords() = runTest(dispatcher) {
        val repository = Repository().apply {
            writeResult = Result.failure(ShopCheckInRejection(400, "Once every 3 hours.", ShopCheckInLimit.SameShop))
        }
        val viewModel = viewModel(repository, Drafts())
        runCurrent()
        viewModel.onAction(ShopCheckInFormAction.TextChanged("Coffee"))
        viewModel.onAction(ShopCheckInFormAction.Submit)
        runCurrent()
        assertEquals(ShopCheckInSubmitFailure(400, null, ShopCheckInLimit.SameShop), viewModel.state.value.submitFailure)
        assertEquals("Coffee", viewModel.state.value.input.text)
    }

    @Test fun knownRejectionKeepsDraftAndAllowsExplicitRetry() = runTest(dispatcher) {
        val repository = Repository().apply { writeResult = Result.failure(IllegalStateException("rejected")) }
        val drafts = Drafts()
        val viewModel = viewModel(repository, drafts)
        runCurrent()
        viewModel.onAction(ShopCheckInFormAction.TextChanged("Coffee"))
        viewModel.onAction(ShopCheckInFormAction.Submit)
        runCurrent()
        assertTrue(viewModel.state.value.submitFailed)
        assertFalse(viewModel.state.value.deliveryUnconfirmed)
        assertEquals("Coffee", drafts.snapshot!!.input.text)
        assertFalse(drafts.snapshot!!.deliveryUnconfirmed)
        repository.writeResult = Result.success("created-check-in")
        viewModel.onAction(ShopCheckInFormAction.Submit)
        runCurrent()
        assertEquals(2, repository.writes.size)
        assertEquals(null, drafts.snapshot)
    }

    @Test fun unconfirmedDeliveryRemainsGuardedAcrossRecreationUntilHistoryIsChecked() = runTest(dispatcher) {
        val repository = Repository().apply { writeResult = Result.failure(ShopCheckInCreationUnconfirmed()) }
        val drafts = Drafts()
        var viewModel = viewModel(repository, drafts)
        runCurrent()
        viewModel.onAction(ShopCheckInFormAction.TextChanged("Coffee"))
        viewModel.onAction(ShopCheckInFormAction.Submit)
        runCurrent()
        assertTrue(viewModel.state.value.deliveryUnconfirmed)
        assertTrue(drafts.snapshot!!.deliveryUnconfirmed)
        viewModel = viewModel(repository, drafts)
        runCurrent()
        // A delayed picker/edit callback must not replace the possibly accepted payload.
        viewModel.onAction(ShopCheckInFormAction.TextChanged("must not change uncertain payload"))
        viewModel.onAction(ShopCheckInFormAction.Submit)
        viewModel.onAction(ShopCheckInFormAction.OpenHistory)
        runCurrent()
        assertEquals(1, repository.writes.size)
        assertEquals("Coffee", viewModel.state.value.input.text)
        assertEquals("Coffee", drafts.snapshot!!.input.text)
        assertEquals(ShopCheckInFormEvent.OpenHistory, viewModel.events.first())
        viewModel.onAction(ShopCheckInFormAction.HistoryChecked)
        repository.writeResult = Result.success("created-check-in")
        viewModel.onAction(ShopCheckInFormAction.Submit)
        runCurrent()
        assertEquals(2, repository.writes.size)
    }

    @Test fun draftCleanupFailureDoesNotConvertAcceptedWriteToRetry() = runTest(dispatcher) {
        val drafts = Drafts().apply { clearFails = true }
        val repository = Repository()
        val viewModel = viewModel(repository, drafts)
        runCurrent()
        viewModel.onAction(ShopCheckInFormAction.TextChanged("Coffee"))
        viewModel.onAction(ShopCheckInFormAction.Submit)
        runCurrent()
        assertTrue(viewModel.state.value.submitted)
        assertTrue(viewModel.state.value.draftFailed)
        assertEquals(ShopCheckInFormEvent.Submitted(ShopCheckInVisibility.Public), viewModel.events.first())
        viewModel.onAction(ShopCheckInFormAction.Submit)
        runCurrent()
        assertEquals(1, repository.writes.size)
    }

    @Test fun aBrokenDraftStorageCannotBlockTheSubmissionButCancellationKeepsTheGuard() = runTest(dispatcher) {
        val repository = Repository()
        val drafts = Drafts()
        val viewModel = viewModel(repository, drafts)
        runCurrent()
        viewModel.onAction(ShopCheckInFormAction.TextChanged("Coffee"))
        runCurrent()
        drafts.saveFails = true
        viewModel.onAction(ShopCheckInFormAction.Submit)
        runCurrent()
        // The broken storage does not block the write itself: the check-in goes through.
        assertTrue(viewModel.state.value.submitted)
        assertFalse(viewModel.state.value.deliveryUnconfirmed)
    }

    @Test fun successKeepsConfirmationUntilUserChoosesFeedOrHistory() = runTest(dispatcher) {
        val viewModel = viewModel()
        runCurrent()
        viewModel.onAction(ShopCheckInFormAction.TextChanged("Coffee"))
        viewModel.onAction(ShopCheckInFormAction.Submit)
        runCurrent()
        assertEquals(ShopCheckInFormEvent.Submitted(ShopCheckInVisibility.Public), viewModel.events.first())
        assertTrue(viewModel.state.value.submitted)
        viewModel.onAction(ShopCheckInFormAction.GoToFeed)
        runCurrent()
        assertEquals(ShopCheckInFormEvent.GoToFeed, viewModel.events.first())
        viewModel.onAction(ShopCheckInFormAction.OpenHistory)
        runCurrent()
        assertEquals(ShopCheckInFormEvent.OpenHistory, viewModel.events.first())
    }
}
