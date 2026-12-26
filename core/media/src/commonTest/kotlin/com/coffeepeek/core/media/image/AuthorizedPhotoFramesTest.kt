package com.coffeepeek.core.media.image

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class AuthorizedPhotoFramesTest {
    private val frames = mutableListOf<Pair<Long, String?>>()
    private var allowed = true

    private fun TestScope.observe(load: suspend (Int, Boolean) -> AuthorizedFrame<String>) {
        val clock = object : PhotoCacheClock {
            override fun wallMillis() = currentTime
            override fun monotonicMillis() = currentTime
        }
        var loads = 0
        backgroundScope.launch {
            authorizedPhotoFrames(clock, { allowed }) { renew -> load(++loads, renew) }.collect { frames += currentTime to it }
        }
    }

    private fun assertFrames(vararg expected: Pair<Long, String?>) = assertEquals(expected.toList(), frames)

    private fun TestScope.frame(name: String, millis: Long) =
        AuthorizedFrame(name, PhotoPermission(currentTime + millis, currentTime + millis))

    @Test fun renewalReplacesTheVisiblePhotoWithoutAnEmptyFrame() = runTest {
        observe { number, _ -> delay(500); frame("photo$number", 20_000) }
        advanceTimeBy(60_000)
        assertEquals(listOf<String?>("photo1", "photo2", "photo3", "photo4"), frames.map { it.second })
    }

    @Test fun slowRenewalStillHidesThePhotoAtItsDeadline() = runTest {
        observe { number, _ -> if (number > 1) delay(10_000); frame("photo$number", 20_000) }
        advanceTimeBy(29_000)
        assertFrames(0L to "photo1", 20_000L to null, 28_000L to "photo2")
    }

    @Test fun deniedRenewalHidesThePhotoAtOnceAndIsNotRetried() = runTest {
        var loads = 0
        observe { number, _ -> loads++; if (number > 1) throw PhotoAccessDenied(); frame("photo", 20_000) }
        advanceTimeBy(60_000)
        assertFrames(0L to "photo", 18_000L to null)
        assertEquals(2, loads)
    }

    @Test fun failedRenewalIsRetriedWhileThePhotoIsStillAllowed() = runTest {
        observe { number, _ -> if (number == 2) error("offline"); frame("photo$number", 20_000) }
        advanceTimeBy(20_500)
        assertFrames(0L to "photo1", 19_000L to "photo3")
    }

    @Test fun offlinePhotoIsHiddenAtItsDeadlineAndRetriesEnd() = runTest {
        var loads = 0
        observe { number, _ -> loads++; if (number > 1) error("offline"); frame("photo", 20_000) }
        advanceTimeBy(120_000)
        assertFrames(0L to "photo", 20_000L to null)
        assertEquals(5, loads)
    }

    @Test fun firstFailureReportsAnEmptyFrameWithoutRetrying() = runTest {
        var loads = 0
        observe { _, _ -> loads++; error("offline") }
        advanceTimeBy(60_000)
        assertFrames(0L to null)
        assertEquals(1, loads)
    }

    @Test fun nearlyExpiredCachedPermissionIsRenewedBeforeThePhotoIsShown() = runTest {
        observe { _, renew -> if (renew) { delay(1_000); frame("renewed", 20_000) } else frame("cached", 300) }
        advanceTimeBy(5_000)
        assertFrames(1_000L to "renewed")
    }

    @Test fun losingAccessHidesThePhotoEvenDuringARenewal() = runTest {
        observe { number, _ -> if (number > 1) delay(60_000); frame("photo", 20_000) }
        advanceTimeBy(18_500)
        allowed = false
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(listOf("photo", null), frames.map { it.second })
        assertEquals(true, frames.last().first < 20_000)
    }
}
