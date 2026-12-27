package com.coffeepeek.admin.sandbox.backend

import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.time.Duration
import java.time.Instant
import java.util.UUID

/**
 * Loyalty of [SandboxCity.CAFE]: every seventh drink is free and the card already holds five stamps, so one visit shows a
 * stamp and the next one the gift. The limit lasts a minute instead of three hours. [SandboxCity.LAB] has no program.
 */
internal class SandboxLoyaltyBackend(private val now: () -> Instant = Instant::now) {
    private class Visit(val at: Instant, val answer: JsonObject)

    private var enabled = true
    private var stamps = START_STAMPS
    private var limitUntil: Instant? = null
    private var invited = true
    private var barista = false
    private var shownSince: Instant? = null
    private val visits = linkedMapOf<String, Visit>()

    fun reset(populated: Boolean) {
        enabled = populated
        stamps = START_STAMPS; limitUntil = null
        invited = true; barista = false; shownSince = null
        visits.clear()
    }

    fun handle(path: String, method: HttpMethod, input: JsonObject): Pair<HttpStatusCode, JsonObject>? {
        if (!path.startsWith(ROOT)) return null
        val route = path.removePrefix(ROOT)
        return when {
            !enabled && route.startsWith("work/") -> ok(JsonArray(emptyList()))
            !enabled -> missing()
            method == HttpMethod.Post && route == "visits/scan" -> scan(input.text("shopSlug"), input.text("code"))
            method == HttpMethod.Post && route == "visits" -> confirm(input)
            else -> work(route)
        }
    }

    private fun scan(slug: String?, code: String?): Pair<HttpStatusCode, JsonObject> {
        if (slug != CAFE) return missing()
        val status = when {
            limitUntil?.isAfter(now()) == true -> "LimitActive"
            code == null -> "ScanRequired"
            code == EXPIRED -> "CodeExpired"
            else -> "Ready"
        }
        return ok(buildJsonObject {
            card(SandboxOwnershipBackend.SHOP, CAFE_NAME)
            put("status", status); put("nextResult", if (stamps == THRESHOLD) "Benefit" else "Stamp")
            put("drinks", drinks()); put("suggestedDrinkId", DRINKS.first().first)
            put("visitToken", if (status == "Ready") "sandbox-visit" else null)
            put("nextVisitAtUtc", limitUntil?.takeIf { status == "LimitActive" }?.toString())
            put("serverTime", now().toString())
        })
    }

    private fun confirm(input: JsonObject): Pair<HttpStatusCode, JsonObject> {
        val request = input.text("requestId") ?: return missing()
        visits[request]?.let { return ok(it.answer) }
        if (limitUntil?.isAfter(now()) == true) return conflict("STAMP_LIMIT")
        val treat = stamps == THRESHOLD
        stamps = if (treat) 0 else stamps + 1
        limitUntil = now().plus(LIMIT)
        val answer = buildJsonObject {
            put("visitId", UUID.randomUUID().toString()); card(SandboxOwnershipBackend.SHOP, CAFE_NAME)
            put("result", if (treat) "Benefit" else "Stamp"); put("drink", drink(input.text("drinkId")))
            put("benefitReady", stamps == THRESHOLD)
            put("createdAtUtc", now().toString()); put("nextVisitAtUtc", limitUntil.toString())
        }
        visits[request] = Visit(now(), answer)
        return ok(answer)
    }

    private fun work(route: String): Pair<HttpStatusCode, JsonObject> = when {
        route == "work/access" -> ok(access())
        route == "work/invitations" -> ok(invitations())
        route.startsWith("work/invitations/") -> answer(accepted = route.endsWith("/accept"))
        route.endsWith("/qr") -> qr(route.removePrefix("work/shops/").removeSuffix("/qr"))
        route.endsWith("/shown-visits") -> ok(shownVisits())
        else -> missing()
    }

    private fun access() = buildJsonArray {
        add(workShop(SandboxOwnershipBackend.SHOP, CAFE_NAME, "Owner"))
        if (barista) add(workShop(BAR, BAR_NAME, "Staff"))
    }

    private fun invitations() = buildJsonArray {
        if (invited) add(buildJsonObject {
            put("invitationId", "sandbox-invitation"); put("shopId", BAR); put("shopName", BAR_NAME)
            put("expiresAtUtc", now().plus(Duration.ofDays(7)).toString())
        })
    }

    private fun answer(accepted: Boolean): Pair<HttpStatusCode, JsonObject> {
        if (!invited) return conflict("INVITATION_UNAVAILABLE")
        invited = false; barista = accepted
        return ok(invitations())
    }

    private fun qr(shop: String): Pair<HttpStatusCode, JsonObject> {
        if (shop != SandboxOwnershipBackend.SHOP && !(barista && shop == BAR)) return missing()
        val since = shownSince
        if (since == null || since.plus(GUESTS_FORGOTTEN).isBefore(now())) shownSince = now()
        return ok(buildJsonObject {
            put("shopId", shop); put("shopName", if (shop == BAR) BAR_NAME else CAFE_NAME)
            put("url", link(CAFE, UUID.randomUUID().toString()))
            put("refreshAtUtc", now().plusSeconds(60).toString()); put("expiresAtUtc", now().plusSeconds(90).toString())
            put("serverTime", now().toString())
        })
    }

    /** Two imaginary guests scan the QR soon after it appears. */
    private fun shownVisits() = buildJsonArray {
        val since = shownSince ?: return@buildJsonArray
        listOf(20L to "Benefit", 8L to "Stamp").forEach { (seconds, result) ->
            val at = since.plusSeconds(seconds)
            if (!at.isAfter(now())) add(buildJsonObject {
                put("visitId", "sandbox-shown-$at"); put("result", result); put("drink", drink(DRINKS.last().first))
                rule(if (result == "Benefit") 0 else 4); put("createdAtUtc", at.toString())
            })
        }
    }

    private fun kotlinx.serialization.json.JsonObjectBuilder.card(shop: String, name: String) {
        put("shopId", shop); put("shopName", name); rule(stamps)
    }

    private fun kotlinx.serialization.json.JsonObjectBuilder.rule(collected: Int) {
        put("stamps", collected); put("stampsNeeded", THRESHOLD)
        put("benefitKind", "FreeDrink"); put("discountPercent", JsonNull)
    }

    private fun workShop(id: String, name: String, role: String) = buildJsonObject {
        put("shopId", id); put("displayName", name); put("role", role)
    }

    private fun drinks() = buildJsonArray { DRINKS.forEach { add(drink(it.first)) } }
    private fun drink(id: String?) = DRINKS.first { it.first == id || id == null }.let { (slug, ru, en) ->
        buildJsonObject { put("drinkId", slug); put("slug", slug); put("nameRu", ru); put("nameEn", en) }
    }

    private fun JsonObject.text(name: String) = get(name)?.jsonPrimitive?.contentOrNull
    private fun ok(data: JsonElement) = HttpStatusCode.OK to buildJsonObject { put("isSuccess", true); put("data", data) }
    private fun missing() = HttpStatusCode.NotFound to refusal("RESOURCE_NOT_FOUND")
    private fun conflict(code: String) = HttpStatusCode.Conflict to refusal(code)
    private fun refusal(code: String) = buildJsonObject { put("isSuccess", false); put("data", JsonNull); put("errorCode", code) }

    companion object {
        const val ROOT = "/api/loyalty/"
        const val CAFE = "sandbox-cafe"
        const val PHONE = "phone"
        const val PRINTED = "printed"
        const val EXPIRED = "expired"
        fun link(slug: String, code: String) = "https://coffeepeek.by/coffee-shops/$slug?checkin=1&qr=$code"

        private const val CAFE_NAME = SandboxCity.CAFE
        private const val BAR = "44444444-4444-4444-8444-444444444444"
        private const val BAR_NAME = SandboxCity.BAR
        private const val START_STAMPS = 5
        private const val THRESHOLD = 6
        private val LIMIT = Duration.ofMinutes(1)
        private val GUESTS_FORGOTTEN = Duration.ofMinutes(3)
        private val DRINKS = listOf(Triple("cappuccino", "Капучино", "Cappuccino"), Triple("flat-white", "Флэт уайт", "Flat white"),
            Triple("filter", "Фильтр-кофе", "Filter coffee"))
    }
}
