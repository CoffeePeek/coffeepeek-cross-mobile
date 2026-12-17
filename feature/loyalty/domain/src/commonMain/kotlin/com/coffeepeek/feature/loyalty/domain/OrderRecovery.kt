package com.coffeepeek.feature.loyalty.domain

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

enum class OrderReader { Member, Work }
enum class OrderState { Reserved, Committed, Cancelled, Expired, ReviewRequired }

/** Identity issued before a decision on an existing order. Never regenerate it on timeout. */
data class OrderOperation(
    val orderId: String,
    val requestId: String,
    val reader: OrderReader,
    val accountGeneration: Long,
) {
    init {
        require(orderId.isNotBlank() && requestId.isNotBlank())
    }
}

data class OrderOutcome(val orderId: String, val state: OrderState)

fun interface OrderReaderPort {
    suspend fun read(orderId: String, reader: OrderReader): Result<OrderOutcome>
}

/** Only an indeterminate delivery, not a definitive rejection or a coroutine cancellation. */
class DeliveryUncertain : Exception()

sealed interface OrderResolution {
    val operation: OrderOperation

    data class Unknown(override val operation: OrderOperation) : OrderResolution
    data class Observed(override val operation: OrderOperation, val state: OrderState) : OrderResolution
}

/** Read-only recovery. Observing Reserved is not confirmation of payment. */
class OrderRecovery(
    private val reader: OrderReaderPort,
    private val accountGeneration: () -> Long,
) {
    suspend fun resolve(operation: OrderOperation, result: Result<OrderOutcome>): Result<OrderResolution> {
        ensureCurrent(operation)
        return result.fold(
            onSuccess = { outcome ->
                if (outcome.orderId != operation.orderId) Result.failure(IllegalStateException("Order mismatch"))
                else Result.success(OrderResolution.Observed(operation, outcome.state))
            },
            onFailure = { failure ->
                when (failure) {
                    is CancellationException -> throw failure
                    is DeliveryUncertain -> Result.success(OrderResolution.Unknown(operation))
                    else -> Result.failure(failure)
                }
            },
        )
    }

    suspend fun reconcile(pending: OrderResolution.Unknown): Result<OrderResolution> {
        val operation = pending.operation
        ensureCurrent(operation)
        return resolve(operation, reader.read(operation.orderId, operation.reader))
    }

    private suspend fun ensureCurrent(operation: OrderOperation) {
        currentCoroutineContext().ensureActive()
        if (operation.accountGeneration != accountGeneration()) throw CancellationException("Session changed")
    }
}
