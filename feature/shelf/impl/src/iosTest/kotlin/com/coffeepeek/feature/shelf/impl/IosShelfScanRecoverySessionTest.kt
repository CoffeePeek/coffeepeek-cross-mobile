package com.coffeepeek.feature.shelf.impl

import com.coffeepeek.feature.shelf.api.ShelfCoffeeSearch
import com.coffeepeek.feature.shelf.domain.model.BagScannerReadiness
import com.coffeepeek.feature.shelf.impl.ui.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.*
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class IosShelfScanRecoverySessionTest {
    private val dispatcher = StandardTestDispatcher()
    @BeforeTest fun before() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun after() { Dispatchers.resetMain() }

    @Test fun cameraFailureKeepsItsMessageOnTheCameraSnapshot() = runTest(dispatcher) {
        val session = session()
        try {
            runCurrent()
            session.action("camera")
            session.action("photoFailed")
            runCurrent()
            assertEquals("Camera", session.current().step)
            assertEquals("PhotoUnreadable", session.current().message)
            session.action("dismiss")
            runCurrent()
            assertNull(session.current().message)
        } finally { session.close() }
    }

    @Test fun manualCornersAreEditableBeforeAutomaticModelsAreDownloaded() = runTest(dispatcher) {
        val session = session()
        try {
            runCurrent()
            session.photo(byteArrayOf(9), false)
            session.action("editBounds")
            runCurrent()
            assertEquals("Crop", session.current().step)
            session.moveCorner(0, 0.12f, 0.2f)
            runCurrent()
            assertEquals(0.12f, session.current().cropFrame.first().x)
            assertEquals(0.2f, session.current().cropFrame.first().y)
            assertTrue(session.current().cropValid)
            session.action("applyBounds")
            advanceUntilIdle()
            assertEquals("Manual", session.current().scanMode)
            assertEquals("Form", session.current().step)
        } finally { session.close() }
    }

    @Test fun originalPhotoCanReachTheFormWithoutPreparingTheScanner() = runTest(dispatcher) {
        val session = session()
        try {
            runCurrent()
            session.photo(byteArrayOf(9), false)
            session.action("useOriginal")
            advanceUntilIdle()
            assertEquals("Original", session.current().scanMode)
            assertEquals("Form", session.current().step)
            assertEquals("DownloadFailed", session.current().scanner)
            assertFalse(session.current().repaired)
        } finally { session.close() }
    }

    @Test fun closingWithAPhotoRequiresAnExplicitDiscardDecision() = runTest(dispatcher) {
        val session = session()
        val events = mutableListOf<Boolean>()
        val observation = session.events { events += it }
        try {
            runCurrent()
            session.photo(byteArrayOf(9), false)
            session.action("close")
            runCurrent()
            assertTrue(session.current().confirmDiscard)
            assertTrue(events.isEmpty())
            session.action("confirmClose")
            runCurrent()
            assertEquals(listOf(false), events)
        } finally { observation.cancel(); session.close() }
    }

    private fun session() = IosShelfAddSession(ShelfAddViewModel(
        FakeShelfRepository(emptyList()), FakeBagScanner(BagScannerReadiness.NeedsDownload(100)).apply {
            prepareGate = { awaitCancellation() }
        },
        ShelfCoffeeSearch { Result.success(emptyList()) }, ShelfArrivals(), testCalendar(),
    ))
}
