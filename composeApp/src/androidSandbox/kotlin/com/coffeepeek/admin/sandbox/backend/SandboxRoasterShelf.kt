package com.coffeepeek.admin.sandbox.backend

import io.ktor.http.HttpStatusCode
import io.ktor.http.Parameters
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/**
 * Roaster coffee shelves (`coffeeShelf` of the detail and `GET /api/roasters/{slug}/coffees`): the first 9 bags,
 * then pages of up to 18, each with up to 3 preview bags. [SandboxCity.ROASTER] has 32 bags (cutouts, cards, one cutout
 * that cannot load, one bag without a photo), Light Lab 4, Decaf none. Bags open the existing Sandbox coffees.
 */
internal object SandboxRoasterShelf {
    const val VERSION = "sandbox-shelf-v1"
    private const val INITIAL = 9
    private const val PREVIEW = 3
    private val counts = mapOf("sandbox-roaster" to 32, "sandbox-light" to 4)
    private val origins = listOf("Бразилия", "Бурунди", "Гватемала", "Гондурас", "Йемен", "Кения", "Колумбия", "Коста-Рика",
        "Мексика", "Никарагуа", "Панама", "Перу", "Руанда", "Сальвадор", "Уганда", "Эфиопия")

    fun detail(slug: String): JsonObject = buildJsonObject {
        val total = counts[slug] ?: 0
        put("totalAvailableCount", total); put("initialLimit", INITIAL); put("pageSize", 18)
        put("hasMore", total > INITIAL); put("shelfVersion", VERSION)
        put("items", bags(0, INITIAL, total)); put("previewItems", bags(INITIAL, PREVIEW, total))
    }

    /** The page, or the contract's 400 (no version after the first page) and 409 (another version) with no data. */
    fun page(slug: String, parameters: Parameters): Pair<HttpStatusCode, JsonObject?> {
        val total = counts[slug] ?: 0
        val offset = (parameters["offset"]?.toIntOrNull() ?: 0).coerceAtLeast(0)
        val limit = (parameters["limit"]?.toIntOrNull() ?: 18).coerceIn(1, 36)
        val version = parameters["shelfVersion"]
        if (offset > 0 && version.isNullOrBlank()) return HttpStatusCode.BadRequest to null
        if (version != null && version != VERSION) return HttpStatusCode.Conflict to null
        return HttpStatusCode.OK to buildJsonObject {
            put("items", bags(offset, limit, total)); put("previewItems", bags(offset + limit, PREVIEW, total))
            put("totalAvailableCount", total); put("offset", offset); put("limit", limit)
            put("hasMore", offset + limit < total); put("shelfVersion", VERSION)
        }
    }

    private fun bags(from: Int, count: Int, total: Int) = JsonArray((from until minOf(from + count, total)).map(::bag))

    private fun bag(index: Int) = buildJsonObject {
        val process = if (index % 2 == 0) "Мытая" else "Натуральная"
        val coffee = if (index % 2 == 0) "sandbox-ethiopia" else "sandbox-brazil"
        put("id", "00000000-0000-4000-8000-%012d".format(index)); put("slug", coffee)
        put("canonicalPath", "/coffees/$coffee"); put("name", "${origins[index / 2 % origins.size]} ${index / 2 + 1}")
        put("subtitle", "${origins[index / 2 % origins.size]} · $process")
        putJsonObject("image") { image(index) }
        put("minPrice", 28 + index % 7 * 2.5); put("currency", "BYN")
        put("weightGrams", if (index % 5 == 4) null else 250)
    }

    private fun kotlinx.serialization.json.JsonObjectBuilder.image(index: Int) {
        val cutout = SandboxBackend.BASE_URL + SandboxCity.photoUrl("coffee-bag.webp")
        val photo = "${SandboxBackend.BASE_URL}/media/coffee-${if (index % 2 == 0) "sandbox-ethiopia" else "sandbox-brazil"}"
        when {
            index == 5 -> { put("presentation", "cutout"); put("cutoutUrl", "${SandboxBackend.BASE_URL}/media/missing-cutout"); put("fallbackUrl", photo); put("aspectRatio", .72) }
            index % 3 == 0 -> { put("presentation", "cutout"); put("cutoutUrl", cutout); put("fallbackUrl", photo); put("aspectRatio", .72) }
            index == 7 -> { put("presentation", "card"); put("fallbackUrl", null as String?) }
            else -> { put("presentation", "card"); put("fallbackUrl", photo) }
        }
    }
}
