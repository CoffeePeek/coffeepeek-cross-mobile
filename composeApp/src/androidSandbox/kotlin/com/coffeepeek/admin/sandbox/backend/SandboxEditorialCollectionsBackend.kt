package com.coffeepeek.admin.sandbox.backend

import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.*
import java.time.LocalDate
import java.util.UUID

/** Local published documents; changing the revision invalidates old item cursors. */
internal enum class SandboxEditorialCollections { Seeded, Empty, Hidden, UpdatedRevision }

private data class EditorialFixture(
    val slug: String, val titleRu: String, val titleBe: String?, val city: String?, val shops: List<String>,
)

private data class EditorialCursor(val context: String, val offset: Int)

/** Public reads only: no account, favorites, personal collections or outbound transport. */
internal class SandboxEditorialCollectionsBackend(
    private val today: LocalDate,
    private val populated: () -> Boolean,
    private val photo: (file: String) -> JsonObject,
    private val address: (String, String) -> JsonObject,
) {
    companion object { const val ROOT = "/api/v1/editorial-collections" }
    @Volatile var mode = SandboxEditorialCollections.Seeded
    private val cursors = mutableMapOf<String, EditorialCursor>()
    private val fixtures = listOf(
        EditorialFixture("sandbox-filter", "За фильтром", "Па фільтр", "minsk", listOf("sandbox-cafe", "sandbox-lab")),
        EditorialFixture("sandbox-breakfast", "На завтрак", "На сняданак", null, listOf("sandbox-lab", "sandbox-cafe")),
        EditorialFixture("sandbox-work", "С кофе за работой", "З кавай за працай", "minsk", listOf("sandbox-cafe")),
        EditorialFixture("sandbox-routes", "Кофейные маршруты", null, null, listOf("sandbox-cafe", "sandbox-lab")),
    )
    private val revision get() = if (mode == SandboxEditorialCollections.UpdatedRevision) 2 else 1

    fun reset() {
        mode = SandboxEditorialCollections.Seeded
        cursors.clear()
    }

    fun handle(request: HttpRequestData): Pair<HttpStatusCode, JsonObject>? {
        val path = request.url.encodedPath
        if (path != ROOT && !path.startsWith("$ROOT/")) return null
        if (request.method != HttpMethod.Get) return failure(HttpStatusCode.MethodNotAllowed)
        val locale = request.url.parameters["locale"] ?: "ru"
        if (locale !in setOf("ru", "be")) return failure(HttpStatusCode.BadRequest, "INVALID_LOCALE")
        if (path == ROOT) return collections(request, locale)
        val parts = path.removePrefix("$ROOT/").split('/')
        val fixture = visible().firstOrNull { it.slug == parts.first() } ?: return failure(HttpStatusCode.NotFound)
        val context = "items:${fixture.slug}:$revision:$locale"
        val rows = shops(fixture).map { item(it, locale) }
        if (parts.size == 2 && parts.last() == "items") return page(request, rows, context)
        if (parts.size != 1) return failure(HttpStatusCode.NotFound)
        val page = page(request, rows, context)
        if (page.first != HttpStatusCode.OK) return page
        return ok(JsonObject(summary(fixture, locale) + page.second.getValue("data").jsonObject))
    }

    private fun visible(): List<EditorialFixture> = when {
        !populated() || mode == SandboxEditorialCollections.Empty -> emptyList()
        mode == SandboxEditorialCollections.Hidden -> fixtures.filterNot { it.slug == "sandbox-filter" }
        else -> fixtures
    }

    private fun collections(request: HttpRequestData, locale: String): Pair<HttpStatusCode, JsonObject> {
        val city = request.url.parameters["citySlug"]
        if (city != null && city !in setOf("minsk", "brest", "grodno"))
            return failure(HttpStatusCode.BadRequest, "INVALID_CITY")
        val includeGlobal = request.url.parameters["includeGlobal"]?.toBooleanStrictOrNull() ?: true
        val selected = visible().filter { if (city == null) it.city == null else it.city == city || includeGlobal && it.city == null }
        return page(request, selected.map { summary(it, locale) }, "feed:$city:$includeGlobal:$locale")
    }

    private fun page(request: HttpRequestData, rows: List<JsonObject>, context: String): Pair<HttpStatusCode, JsonObject> {
        val limit = request.url.parameters["limit"]?.toIntOrNull() ?: if (request.url.encodedPath == ROOT) 2 else 20
        if (limit !in 1..50) return failure(HttpStatusCode.BadRequest, "INVALID_PAGE_SIZE")
        val requested = request.url.parameters["cursor"]
        val cursor = requested?.let(cursors::get)
        if (requested != null && (cursor == null || cursor.context != context))
            return failure(HttpStatusCode.BadRequest, "INVALID_CURSOR")
        val offset = cursor?.offset ?: 0
        val next = (offset + limit).takeIf { it < rows.size }?.let { token(context, it) }
        return ok(buildJsonObject {
            put("items", JsonArray(rows.drop(offset).take(limit)))
            put("nextCursor", next?.let(::JsonPrimitive) ?: JsonNull)
        })
    }

    private fun token(context: String, offset: Int): String {
        val value = UUID.randomUUID().toString()
        cursors[value] = EditorialCursor(context, offset)
        return value
    }

    private val covers = mapOf("sandbox-filter" to "drink-v60.jpg", "sandbox-breakfast" to "drink-flat-white.jpg",
        "sandbox-work" to "cafe-wood.jpg", "sandbox-routes" to "cafe-gallery.jpg")

    private fun summary(fixture: EditorialFixture, locale: String) = buildJsonObject {
        put("id", "editorial-${fixture.slug}")
        put("slug", fixture.slug)
        put("canonicalPath", "/picks/${fixture.slug}")
        put("title", if (locale == "be") fixture.titleBe ?: fixture.titleRu else fixture.titleRu)
        put("description", if (locale == "be") "Выбар рэдакцыі coffeepeek" else "Выбор редакции coffeepeek")
        put("scope", if (fixture.city == null) "Global" else "City")
        put("cityId", fixture.city?.let(::JsonPrimitive) ?: JsonNull)
        put("cityName", fixture.city?.let { JsonPrimitive("Минск") } ?: JsonNull)
        put("cover", buildJsonObject {
            val file = covers.getOrDefault(fixture.slug, "cafe-hall.jpg")
            put("url", SandboxCity.photoUrl(file))
            put("thumbnailUrl", SandboxCity.photoUrl(file))
        })
        put("visibleShopCount", fixture.shops.size)
        put("publishedRevisionId", "published-${fixture.slug}-$revision")
        put("publishedAtUtc", "${today}T08:00:00Z")
    }

    private fun shops(fixture: EditorialFixture) =
        if (mode == SandboxEditorialCollections.UpdatedRevision) fixture.shops.reversed() else fixture.shops

    private fun item(slug: String, locale: String) = buildJsonObject {
        val cafe = slug == "sandbox-cafe"
        val place = SandboxCity.core.first { it.slug == slug }
        put("shopId", if (cafe) "11111111-1111-4111-8111-111111111111" else "22222222-2222-4222-8222-222222222222")
        put("address", address(slug, "/coffee-shops/$slug"))
        put("name", place.name)
        put("coverPhoto", photo(place.photos.first()))
        put("rating", if (cafe) 4.7 else 4.5)
        put("checkInCount", if (cafe) 12 else 8)
        put("isOpen", if (cafe) JsonPrimitive(true) else JsonNull)
        put("cityName", "Минск")
        put("streetAddress", place.street)
        put("note", note(locale))
    }

    private fun note(locale: String): String = when {
        mode == SandboxEditorialCollections.UpdatedRevision && locale == "be" -> "Абноўлены выбар рэдакцыі"
        mode == SandboxEditorialCollections.UpdatedRevision -> "Обновлённый выбор редакции"
        locale == "be" -> "Раім паспрабаваць фільтр"
        else -> "Советуем попробовать фильтр"
    }

    private fun ok(data: JsonElement) = HttpStatusCode.OK to buildJsonObject {
        put("isSuccess", true)
        put("data", data)
    }

    private fun failure(status: HttpStatusCode, code: String? = null) = status to buildJsonObject {
        put("isSuccess", false)
        put("data", JsonNull)
        put("errorCode", code?.let(::JsonPrimitive) ?: JsonNull)
    }
}
