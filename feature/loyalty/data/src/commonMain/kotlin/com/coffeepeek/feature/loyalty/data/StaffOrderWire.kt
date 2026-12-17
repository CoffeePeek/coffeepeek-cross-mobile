package com.coffeepeek.feature.loyalty.data

import com.coffeepeek.core.network.authorizeWhile
import com.coffeepeek.core.network.disableAuthorizationReplay
import com.coffeepeek.core.network.envelopeData
import com.coffeepeek.feature.loyalty.api.StaffBasket
import com.coffeepeek.feature.loyalty.api.StaffReservation
import com.coffeepeek.feature.loyalty.domain.OrderOutcome
import com.coffeepeek.feature.loyalty.domain.OrderState
import io.ktor.client.HttpClient
import io.ktor.client.request.*
import io.ktor.client.statement.HttpResponse
import io.ktor.http.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*
import kotlin.time.Instant

private const val ORDERS = "/api/loyalty/work/orders"

internal class StaffOrderWire(private val client: HttpClient, private val authorized: () -> Boolean) {
    suspend fun quote(attempt: HoldAttempt): StaffReservation {
        val dto = post("$ORDERS/quotes", attempt.body).read<ReservationDto>()
        return dto.reservation(attempt.pointId)
    }

    suspend fun decide(reservation: StaffReservation, requestId: String, paid: Boolean): OrderOutcome {
        val suffix = if (paid) "confirm" else "cancel"
        val body = buildJsonObject {
            put("requestId", requestId)
            put("quoteRevision", reservation.quoteRevision)
            if (paid) {
                put("quoteId", reservation.quoteId)
                put("paymentConfirmed", true)
            }
        }
        return post("$ORDERS/${reservation.orderId}/$suffix", body).outcome(reservation.orderId)
    }

    suspend fun read(orderId: String): OrderOutcome =
        client.get("$ORDERS/$orderId") { leased() }.outcome(orderId)

    private suspend fun post(path: String, body: JsonObject): HttpResponse = client.post(path) {
        leased()
        disableAuthorizationReplay()
        contentType(ContentType.Application.Json)
        setBody(body)
    }

    private fun HttpRequestBuilder.leased() {
        authorizeWhile(authorized)
        header(HttpHeaders.CacheControl, "no-cache, no-store")
    }
}

internal class HoldAttempt(val pointId: String, val body: JsonObject)

internal fun StaffBasket.toAttempt(requestId: String, clientOrderId: String): HoldAttempt = HoldAttempt(pointId, buildJsonObject {
    put("requestId", requestId)
    put("clientOrderId", clientOrderId)
    put("pointId", pointId)
    put("presentationToken", presentationToken)
    put("lines", JsonArray(lines.map { line ->
        buildJsonObject {
            put("lineId", line.lineId)
            put("drinkDefinitionId", line.drinkDefinitionId)
            put("quantity", line.quantity)
        }
    }))
    putJsonObject("selectedBenefit") {
        put("kind", selectedBenefit.kind)
        selectedBenefit.lineId?.let { put("lineId", it) }
        selectedBenefit.couponId?.let { put("couponId", it) }
    }
})

internal class OrderHttpFailure(val status: Int) : Exception("Loyalty order request failed")

private suspend inline fun <reified T> HttpResponse.read(): T {
    if (status != HttpStatusCode.OK) throw OrderHttpFailure(status.value)
    return envelopeData<T> { OrderHttpFailure(status.value) }
}

private suspend fun HttpResponse.outcome(expected: String): OrderOutcome {
    val dto = read<OutcomeDto>()
    require(dto.orderId.equals(expected, ignoreCase = true))
    return OrderOutcome(expected, OrderState.valueOf(dto.state))
}

@Serializable
private data class OutcomeDto(val orderId: String, val state: String)

@Serializable
private data class ReservationDto(
    val orderId: String,
    val quoteId: String,
    val quoteRevision: Int,
    val state: String,
    val pointId: String,
    val expiresAt: String,
    val serverTime: String,
    val stampsBefore: Int,
    val stampsAfter: Int,
    val normalizedLines: List<NormalizedLineDto> = emptyList(),
) {
    fun reservation(expectedPoint: String): StaffReservation {
        require(state == "Reserved" && pointId.equals(expectedPoint, ignoreCase = true))
        require(orderId.validId() && quoteId.validId() && quoteRevision > 0)
        require(stampsBefore >= 0 && stampsAfter >= 0)
        return StaffReservation(
            orderId, quoteId, quoteRevision, pointId,
            Instant.parse(serverTime).toEpochMilliseconds(), Instant.parse(expiresAt).toEpochMilliseconds(),
            stampsBefore, stampsAfter, normalizedLines.sumOf { it.freeUnits },
        )
    }
}

@Serializable private data class NormalizedLineDto(val freeUnits: Int)
