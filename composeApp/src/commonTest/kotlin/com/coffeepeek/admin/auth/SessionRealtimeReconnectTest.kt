package com.coffeepeek.admin.auth

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue

class SessionRealtimeReconnectTest {
    @Test fun transportFailureRetriesWhileSessionIsCurrent() = runTest {
        var attempts = 0
        var pauses = 0
        reconnectSession(
            isCurrent = { attempts < 2 },
            connect = { attempts++; error("Transport disconnected") },
            pause = { pauses++ },
        )
        assertEquals(2, attempts)
        assertEquals(1, pauses)
    }

    @Test fun normalDisconnectAlsoRetries() = runTest {
        var attempts = 0
        var pauses = 0
        reconnectSession({ attempts < 2 }, { attempts++ }, { pauses++ })
        assertEquals(2, attempts)
        assertEquals(1, pauses)
    }

    @Test fun cancellationEscapesWithoutRetryOrPause() = runTest {
        val cancellation = CancellationException("Connection replaced")
        var pauses = 0
        val actual = assertFailsWith<CancellationException> {
            reconnectSession({ true }, { throw cancellation }, { pauses++ })
        }
        assertSame(cancellation, actual)
        assertEquals(0, pauses)
    }

    @Test fun aSuccessfulConnectionStartsTheDelaysOver() = runTest {
        var attempts = 0
        val failures = mutableListOf<Int>()
        reconnectSession({ attempts < 5 }, { connected -> if (++attempts == 3) connected(); error("Lost") }, { failures += it })
        assertEquals(listOf(0, 1, 0, 1), failures)
    }

    @Test fun delaysGrowToOneMinuteAndNeverBecomeATightLoop() {
        repeat(50) {
            assertTrue(reconnectDelayMillis(0) in 2_500L..5_000L)
            assertTrue(reconnectDelayMillis(2) in 10_000L..20_000L)
            assertTrue(reconnectDelayMillis(1_000) in 30_000L..60_000L)
        }
    }

    @Test fun obsoleteSessionDoesNotOpenConnection() = runTest {
        reconnectSession({ false }, { error("Unexpected connection") }, { error("Unexpected retry") })
    }
}
