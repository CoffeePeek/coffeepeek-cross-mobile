package com.coffeepeek.feature.loyalty.domain

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertTrue

class OrderRecoveryTest {
    private val operation = OrderOperation("order", "request", OrderReader.Work, 7L)
    private val lost = Result.failure<OrderOutcome>(DeliveryUncertain())

    @Test
    fun lostReceiptOnlyReadsTheSameOrderAndKeepsRequestId() = runTest {
        val calls = mutableListOf<Pair<String, OrderReader>>()
        val recovery = OrderRecovery({ id, scope ->
            calls += id to scope
            if (calls.size == 1) lost else Result.success(OrderOutcome(id, OrderState.Committed))
        }) { 7L }
        val pending = assertIs<OrderResolution.Unknown>(recovery.resolve(operation, lost).getOrThrow())
        assertTrue(calls.isEmpty())
        val retry = assertIs<OrderResolution.Unknown>(recovery.reconcile(pending).getOrThrow())
        assertSame(operation, retry.operation)
        val resolved = recovery.reconcile(retry).getOrThrow()
        assertEquals(OrderResolution.Observed(operation, OrderState.Committed), resolved)
        assertEquals(List(2) { "order" to OrderReader.Work }, calls)
    }

    @Test
    fun memberReadNeverEscalatesToStaffOrConflatesServerStates() = runTest {
        val member = operation.copy(reader = OrderReader.Member)
        for (state in OrderState.entries) {
            val recovery = OrderRecovery({ id, scope ->
                assertEquals(OrderReader.Member, scope)
                Result.success(OrderOutcome(id, state))
            }) { 7L }
            val result = recovery.reconcile(OrderResolution.Unknown(member))
            assertEquals(OrderResolution.Observed(member, state), result.getOrThrow())
        }
    }

    @Test
    fun wrongOrderAndRejectedRequestsDoNotBecomeUnknownOrSuccess() = runTest {
        val recovery = OrderRecovery({ _, _ -> Result.success(OrderOutcome("other", OrderState.Committed)) }) { 7L }
        assertTrue(recovery.reconcile(OrderResolution.Unknown(operation)).isFailure)
        val denied = IllegalStateException("revoked")
        assertSame(denied, recovery.resolve(operation, Result.failure(denied)).exceptionOrNull())
    }

    @Test
    fun accountSwitchDropsResponsesAndPreventsAnotherRead() = runTest {
        var generation = 7L
        var calls = 0
        val recovery = OrderRecovery({ _, _ ->
            calls++
            generation++
            lost
        }) { generation }
        repeat(2) {
            assertFailsWith<CancellationException> { recovery.reconcile(OrderResolution.Unknown(operation)) }
        }
        assertEquals(1, calls)
    }

    @Test
    fun cancellationIsNeverConvertedToUnknown() = runTest {
        val recovery = OrderRecovery({ _, _ -> throw CancellationException() }) { 7L }
        assertFailsWith<CancellationException> { recovery.reconcile(OrderResolution.Unknown(operation)) }
        assertFailsWith<CancellationException> { recovery.resolve(operation, Result.failure(CancellationException())) }
    }
}
