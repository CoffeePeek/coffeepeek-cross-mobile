package com.coffeepeek.admin.sandbox.backend

import com.coffeepeek.core.network.configureApiTransport
import com.coffeepeek.feature.loyalty.api.StaffOrderResult
import com.coffeepeek.feature.loyalty.data.createLoyaltyStaffSessionProvider
import com.coffeepeek.feature.loyalty.domain.OrderState
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.request.HttpRequestData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private const val ORDERS = "/api/loyalty/work/orders"

/** One isolated staff login, with a different synthetic basket for each guest. */
internal class SandboxStaffTill(private var guest: StaffTrial, private val now: () -> Long) {
    private val orderId get() = trialId(1000 + guest.number)
    private val quoteId get() = trialId(2000 + guest.number)
    private val orderPath get() = "$ORDERS/$orderId"
    private val headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
    private var state = OrderState.Reserved
    private var deadline: TrialQuote? = null
    var dropReply = false
    val paths = mutableListOf<String>()

    private val engine = MockEngine { request ->
        val path = request.url.encodedPath
        paths.add("${request.method.value} $path")
        val response = when {
            request.method == HttpMethod.Post && path == "$ORDERS/quotes" -> reserve(request)
            request.method == HttpMethod.Post && path == "$orderPath/confirm" -> decide(request, true)
            request.method == HttpMethod.Post && path == "$orderPath/cancel" -> decide(request, false)
            request.method == HttpMethod.Get && path == orderPath -> outcome()
            else -> error("Unexpected sandbox route")
        }
        respond(response, headers = headers)
    }
    private val http = HttpClient(engine) { configureApiTransport("https://sandbox.coffeepeek.invalid") }
    val sessions = createLoyaltyStaffSessionProvider(http) { "demo-staff" to 1L }

    suspend fun acknowledge(): StaffOrderResult =
        checkNotNull(sessions.open()).acknowledgeTerminalOrder(orderId)

    fun prepareGuest(next: StaffTrial) {
        if (next.number == guest.number) return
        check(next.number == guest.number + 1)
        check(state in setOf(OrderState.Committed, OrderState.Cancelled, OrderState.Expired))
        guest = next
        state = OrderState.Reserved
        deadline = null
        dropReply = false
    }

    fun close() {
        http.close()
        engine.close()
    }

    private fun reserve(request: HttpRequestData): String {
        val basket = guest.intent()
        val body = Json.parseToJsonElement((request.body as TextContent).text).jsonObject
        check(body.getValue("presentationToken").jsonPrimitive.content == basket.presentationToken)
        check(body.getValue("pointId").jsonPrimitive.content == basket.pointId)
        val line = body.getValue("lines").jsonArray.single().jsonObject
        check(line.getValue("quantity").jsonPrimitive.content == guest.count.toString())
        val benefit = body.getValue("selectedBenefit").jsonObject
        check(benefit.getValue("kind").jsonPrimitive.content == basket.selectedBenefit.kind)
        val quote = deadline ?: SandboxStaffOrders.quote(guest, now()).also { deadline = it }
        return """{"isSuccess":true,"data":{"orderId":"$orderId","quoteId":"$quoteId",
            "quoteRevision":1,"state":"Reserved","pointId":"${basket.pointId}",
            "serverTime":"2027-01-01T10:00:00Z","expiresAt":"2027-01-01T10:05:00Z",
            "stampsBefore":4,"stampsAfter":${quote.progress},
            "normalizedLines":[{"freeUnits":${guest.count - quote.paidDrinks}}]}}"""
    }

    private fun decide(request: HttpRequestData, paid: Boolean): String {
        check(state == OrderState.Reserved)
        val body = Json.parseToJsonElement((request.body as TextContent).text).jsonObject
        check(body.getValue("quoteRevision").jsonPrimitive.content == "1")
        if (paid) {
            check(body.getValue("quoteId").jsonPrimitive.content == quoteId)
            check(body.getValue("paymentConfirmed").jsonPrimitive.content == "true")
        }
        val expired = now() >= checkNotNull(deadline).expiresAt
        state = when {
            paid && expired -> OrderState.ReviewRequired
            paid -> OrderState.Committed
            expired -> OrderState.Expired
            else -> OrderState.Cancelled
        }
        if (dropReply) throw HttpRequestTimeoutException(request)
        return outcome()
    }

    fun preview(id: String): TrialQuote {
        check(id == orderId)
        return checkNotNull(deadline)
    }

    private fun outcome() = """{"isSuccess":true,"data":{"orderId":"$orderId","state":"$state"}}"""
}
