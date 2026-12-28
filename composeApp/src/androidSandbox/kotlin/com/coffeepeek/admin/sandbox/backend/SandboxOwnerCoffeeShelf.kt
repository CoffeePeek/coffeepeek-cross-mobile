package com.coffeepeek.admin.sandbox.backend

import io.ktor.client.request.HttpRequestData
import io.ktor.http.*
import kotlinx.serialization.json.*

/** Only the fake café's own stock. Does not write personal shelves or published roaster offers. */
internal class SandboxOwnerCoffeeShelf(
    private val account: () -> String?,
    private val isOwner: (String) -> Boolean,
    private val shopRevision: (String) -> Long?,
    private val bumpShopRevision: (String) -> Unit,
    private val coffeeName: (String, Int) -> String?,
) {
    private val shelves = mutableMapOf<String, List<Pack>>()

    fun publicShelf(slug: String): JsonObject = buildJsonObject {
        val id = SandboxOwnershipBackend.SHOP.takeIf { slug == "sandbox-cafe" }
        val packs = id?.let { shelves[it] }.orEmpty().filter { it.available }
        put("shelfVersion", packs.hashCode().toUInt().toString(16).padStart(64, '0'))
        putJsonArray("items") {
            packs.forEach { pack ->
                add(buildJsonObject {
                    put("coffeeSlug", pack.slug)
                    put("coffeeName", pack.name)
                    put("weightGrams", pack.grams)
                    put("roasterName", SandboxCity.ROASTER)
                })
            }
        }
    }

    fun validateProposal(slug: String, payload: JsonObject): HttpStatusCode? {
        if (account() == null) return HttpStatusCode.Unauthorized
        val patch = payload["coffeeShelf"] as? JsonObject ?: return HttpStatusCode.BadRequest
        val current = publicShelf(slug)
        if (patch["shelfVersion"] != current["shelfVersion"]) return HttpStatusCode.Conflict
        val changes = parseItems(patch) ?: return HttpStatusCode.BadRequest
        if (changes.isEmpty()) return HttpStatusCode.BadRequest
        val visible = current.getValue("items").jsonArray.map {
            it.jsonObject.getValue("coffeeSlug").jsonPrimitive.content to it.jsonObject.getValue("weightGrams").jsonPrimitive.int
        }
        return HttpStatusCode.BadRequest.takeIf { changes.any { it.available == ((it.slug to it.grams) in visible) } }
    }

    fun reset() = shelves.clear()

    fun handle(request: HttpRequestData, input: JsonObject): Pair<HttpStatusCode, JsonObject>? {
        val id = path.matchEntire(request.url.encodedPath)?.groupValues?.get(1) ?: return null
        val owner = account() ?: return response(HttpStatusCode.Unauthorized)
        if (!isOwner(owner)) return response(HttpStatusCode.NotFound)
        val revision = shopRevision(id) ?: return response(HttpStatusCode.NotFound)
        return when (request.method) {
            HttpMethod.Get -> success(id, revision)
            HttpMethod.Put -> replace(id, revision, request.headers[HttpHeaders.IfMatch], input)
            else -> response(HttpStatusCode.MethodNotAllowed)
        }
    }

    private fun replace(id: String, revision: Long, ifMatch: String?, input: JsonObject): Pair<HttpStatusCode, JsonObject> {
        if (ifMatch == null) return response(HttpStatusCode(428, "Precondition Required"))
        val requested = revisionHeader.matchEntire(ifMatch)?.groupValues?.get(1)?.toLongOrNull()
            ?: return response(HttpStatusCode.BadRequest)
        if (revision != requested) return response(HttpStatusCode.Conflict)
        val items = parseItems(input) ?: return response(HttpStatusCode.BadRequest)
        if (items == shelves[id].orEmpty()) return success(id, revision)
        shelves[id] = items
        bumpShopRevision(id)
        return success(id, checkNotNull(shopRevision(id)))
    }

    private fun parseItems(input: JsonObject): List<Pack>? {
        val rows = input["items"] as? JsonArray ?: return null
        if (rows.size > 100) return null
        val items = rows.map { pack(it as? JsonObject ?: return null) ?: return null }
        if (items.distinctBy { it.slug to it.grams }.size != items.size) return null
        return items.sortedWith(compareBy(Pack::slug, Pack::grams))
    }

    private fun pack(row: JsonObject): Pack? {
        val slug = (row["coffeeSlug"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return null
        val grams = (row["weightGrams"] as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull ?: return null
        val available = (row["isAvailable"] as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull ?: return null
        val name = coffeeName(slug, grams) ?: return null
        return Pack(slug, name, grams, available)
    }

    private fun success(id: String, revision: Long) = response(HttpStatusCode.OK, buildJsonObject {
        put("revision", revision)
        putJsonArray("items") { shelves[id].orEmpty().forEach { add(it.json()) } }
    })

    private fun response(status: HttpStatusCode, data: JsonElement = JsonNull) = status to buildJsonObject {
        put("isSuccess", status.isSuccess())
        put("data", data)
    }

    private data class Pack(val slug: String, val name: String, val grams: Int, val available: Boolean) {
        fun json() = buildJsonObject {
            put("coffeeSlug", slug)
            put("coffeeName", name)
            put("weightGrams", grams)
            put("isAvailable", available)
        }
    }

    companion object {
        private val path = Regex("/api/owner/coffee-shops/([^/]+)/coffee-shelf")
        private val revisionHeader = Regex(""""([0-9]+)"""")
        fun matches(value: String) = path.matches(value)
    }
}
