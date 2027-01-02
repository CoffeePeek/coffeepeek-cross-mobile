package com.coffeepeek.admin.sandbox.backend

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.mock.*
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.*
import io.ktor.http.content.OutgoingContent
import io.ktor.util.date.GMTDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.*
import com.coffeepeek.core.network.HttpClientFactory
import java.io.IOException
import java.time.LocalDate
import java.util.UUID

internal enum class SandboxScenario { Ready, Slow, Offline, ServerError, SaveError, UploadError }

/**
 * Stateful HTTP fixture only. Both engines have no network delegate, even for unknown URLs.
 * [bagCard] draws a fixture bag's front and [photoFile] reads a bundled photo; without them (tests) every image is the sample.
 * [wholeCity] adds the places, people and posts of [SandboxCity] to the small set that the contract tests count.
 */
internal class SandboxBackend(private val samplePhoto: ByteArray,
    private val today: LocalDate = LocalDate.now(), private val engineDispatcher: CoroutineDispatcher? = null,
    shelfAccount: () -> String? = { null },
    private val photoFile: (String) -> ByteArray? = { null },
    private val wholeCity: Boolean = false,
    private val bagCard: (SandboxBagCard) -> ByteArray = { samplePhoto }) {
    companion object {
        const val BASE_URL = "https://sandbox.coffeepeek.invalid"
        /** Days before today with a home preparation; the first three are the small set. */
        private val HOME_DAYS = listOf(0L, 0L, 1L, 3L, 4L, 7L, 9L, 13L, 16L)
        private val HOME_NOTES = listOf("Лучшая чашка недели: персик и жасмин.", "Помол чуть крупнее, и смородина стала ярче.", "Перелил на десять секунд, но всё равно вкусно.")
        private val SELF = SandboxAuthor(SandboxApplicationBackend.SELF_ID, "sandbox", "Sandbox", SandboxApplicationBackend.OWN_AVATAR, "")
    }
    @Volatile var scenario = SandboxScenario.Ready
    private val lock = Any()
    private val rows = linkedMapOf<String, JsonObject>()
    private val shopRows = mutableListOf<JsonObject>()
    private val images = mutableMapOf<String, ByteArray>()
    private val reservations = mutableSetOf<String>()
    private val uploaded = mutableSetOf<String>()
    private val application = SandboxApplicationBackend(today, shopRows,
        homePosts = { rows.values.map { read(it).asSandboxHomePost() } }, shelfAccount = shelfAccount, wholeCity = wholeCity) { key, size ->
        key in uploaded && images["/media/$key"]?.size?.toLong() == size
    }
    val contentReportCount get() = synchronized(lock) { application.submittedReports.size }
    private val shelf = SandboxShelfBackend(today) { it in uploaded }
    private val shelfProfile = SandboxShelfProfileBackend(shelf, application::publicProfileAvailable)
    /** Settings fixtures (see [SandboxApplicationBackend]); [reset] returns both to their defaults. */
    var updatePolicy: SandboxUpdatePolicy
        get() = application.updatePolicy
        set(value) { application.updatePolicy = value }
    var cities: SandboxCities
        get() = application.cities
        set(value) { application.cities = value }
    var rating: SandboxRating
        get() = application.rating
        set(value) { application.rating = value }
    var authPolicy: SandboxAuthPolicy
        get() = application.authPolicy
        set(value) { application.authPolicy = value }
    var feed: SandboxFeed
        get() = application.feed
        set(value) { application.feed = value }
    var discovery: SandboxDiscovery
        get() = application.discovery
        set(value) { application.discovery = value }
    var editorial: SandboxEditorialCollections
        get() = application.editorial
        set(value) { application.editorial = value }
    var contributions: SandboxContributions
        get() = application.contributions
        set(value) { application.contributions = value }
    private fun apiEngine() = mockEngine { request ->
        val mode = scenario
        if (mode == SandboxScenario.Slow) delay(900)
        if (mode == SandboxScenario.Offline) throw IOException("Sandbox offline scenario")
        if (request.url.host == "sandbox.coffeepeek.invalid" && request.url.encodedPath.startsWith("/upload/")) {
            val accepted = synchronized(lock) { acceptUpload(request) }
            return@mockEngine respond("", if (accepted) HttpStatusCode.OK else HttpStatusCode.BadRequest)
        }
        collectionCover(request, mode)?.let { (status, bytes) ->
            return@mockEngine respond(bytes, status, headersOf(HttpHeaders.ContentType to listOf("image/jpeg"),
                HttpHeaders.CacheControl to listOf("private, no-store")))
        }
        publicShelfCard(request, mode)?.let { (status, bytes) ->
            return@mockEngine respond(bytes, status, headersOf(HttpHeaders.ContentType to listOf("image/jpeg"),
                HttpHeaders.CacheControl to listOf("no-store"), "X-Content-Type-Options" to listOf("nosniff")))
        }
        if (request.url.host == "sandbox.coffeepeek.invalid" && request.url.encodedPath.startsWith("/media/")) {
            val bytes = photo(request.url.toString())
            return@mockEngine respond(bytes ?: byteArrayOf(), if (bytes == null) HttpStatusCode.NotFound else HttpStatusCode.OK,
                headersOf(HttpHeaders.ContentType, "image/png"))
        }
        shelfCardPath.matchEntire(request.url.encodedPath)?.takeIf { request.method == HttpMethod.Get }?.let { match ->
            val bytes = synchronized(lock) { shelfCard(mode, match.groupValues[1], match.groupValues[2]) }
            return@mockEngine respond(bytes ?: byteArrayOf(), if (bytes == null) HttpStatusCode.NotFound else HttpStatusCode.OK,
                headersOf(HttpHeaders.ContentType to listOf("image/jpeg"), HttpHeaders.CacheControl to listOf("private, no-store")))
        }
        protectedPhotoPath.matchEntire(request.url.encodedPath)?.takeIf { request.method == HttpMethod.Get }?.let { match ->
            val (status, headers, bytes) = synchronized(lock) { protectedPhoto(request, mode, match.groupValues[1]) }
            return@mockEngine respond(bytes, status, headers)
        }
        if (request.url.encodedPath == "/api/Photos/ownership-evidence" && request.method == HttpMethod.Post) {
            val id = UUID.randomUUID().toString()
            val valid = mode != SandboxScenario.UploadError && request.body is io.ktor.client.request.forms.MultiPartFormDataContent
            if (valid) synchronized(lock) {
                application.registerOwnershipEvidence(id)
                images["/ownership-evidence/$id"] = samplePhoto.copyOf()
            }
            return@mockEngine respond(buildJsonObject {
                put("isSuccess", valid)
                putJsonObject("data") { put("photoId", id); put("storageKey", "ownership-evidence/$id") }
            }.toString(), if (valid) HttpStatusCode.OK else HttpStatusCode.BadRequest,
                headersOf(HttpHeaders.ContentType, "application/json"))
        }
        ownershipEvidencePath.matchEntire(request.url.encodedPath)?.let { match ->
            val available = application.ownershipEvidenceAvailable(match.groupValues[1], match.groupValues[2])
            return@mockEngine respond(if (available) samplePhoto else byteArrayOf(),
                if (available) HttpStatusCode.OK else HttpStatusCode.NotFound,
                headersOf(HttpHeaders.ContentType to listOf("image/png"), HttpHeaders.CacheControl to listOf("private, no-store")))
        }
        synchronized(lock) { jsonResponse(request, mode) }.let { (status, payload, headers) ->
            respond(payload.toString(), status, headers)
        }
    }

    private fun jsonResponse(request: HttpRequestData, mode: SandboxScenario): Triple<HttpStatusCode, JsonObject, Headers> {
        val before = application.collectionMembershipState(request)
        val (status, payload) = handle(request, mode)
        val after = application.collectionMembershipState(request)
        val headers = HeadersBuilder().apply {
            append(HttpHeaders.ContentType, "application/json")
            if (request.url.encodedPath.startsWith(SandboxEditorialCollectionsBackend.ROOT) ||
                SandboxOwnerCoffeeShelf.matches(request.url.encodedPath)) append(HttpHeaders.CacheControl, "no-store")
            if (status.isSuccess() && before != null && after != null) {
                append("X-CoffeePeek-Is-Favorite", after.isFavorite.toString())
                append("X-CoffeePeek-Membership-Changed", (before.collectionIds != after.collectionIds).toString())
            }
        }
        return Triple(status, payload, headers.build())
    }
    private val ownershipEvidencePath = Regex("/api/owner/ownership-claims/([^/]+)/photos/([^/]+)")
    private val collectionCoverPath = Regex("/api/v1/(saved-collections|favorite-collections)/[^/]+/cover/[^/]+")

    private fun collectionCover(request: HttpRequestData, mode: SandboxScenario): Pair<HttpStatusCode, ByteArray>? {
        if (request.url.host != "sandbox.coffeepeek.invalid") return null
        if (request.method != HttpMethod.Get || !collectionCoverPath.matches(request.url.encodedPath)) return null
        if (mode == SandboxScenario.ServerError) return HttpStatusCode.InternalServerError to byteArrayOf()
        val bytes = synchronized(lock) {
            application.collectionCoverKey(request.url.encodedPath, request.headers[SandboxSavedCollectionsBackend.OWNER])
                ?.let { images["/media/$it"]?.copyOf() }
        }
        return (if (bytes == null) HttpStatusCode.NotFound else HttpStatusCode.OK) to (bytes ?: byteArrayOf())
    }
    private val protectedPhotoPath = Regex("/api/v1/check-ins/([^/]+)/photos/[^/]+(?:/variants/[A-Za-z0-9_-]+/[1-9][0-9]*/[a-z]+\\.[a-z]+)?")
    private val publicShelfPhotoPath = Regex("/api/v1/profiles/[^/]+/shelf/bags/[^/]+/photos/[^/]+")

    private fun publicShelfCard(request: HttpRequestData, mode: SandboxScenario): Pair<HttpStatusCode, ByteArray>? {
        if (request.url.host != "sandbox.coffeepeek.invalid" || request.method != HttpMethod.Get ||
            !publicShelfPhotoPath.matches(request.url.encodedPath)) return null
        if (mode == SandboxScenario.ServerError) return HttpStatusCode.InternalServerError to byteArrayOf()
        val bytes = synchronized(lock) { shelfProfile.cardKey(request.url.encodedPath)?.let { images["/media/$it"]?.copyOf() } }
        return (if (bytes == null) HttpStatusCode.NotFound else HttpStatusCode.OK) to (bytes ?: byteArrayOf())
    }
    // Protected media requires revalidation, and a blocked author's photo disappears.
    private fun protectedPhoto(request: HttpRequestData, mode: SandboxScenario, checkInId: String): Triple<HttpStatusCode, Headers, ByteArray> {
        val etag = "\"sandbox-photo\""
        val headers = headersOf(
            HttpHeaders.ContentType to listOf("image/png"),
            HttpHeaders.ETag to listOf(etag),
            HttpHeaders.Date to listOf(GMTDate().toHttpDate()),
            HttpHeaders.CacheControl to listOf("private, no-cache, max-age=20"),
        )
        return when {
            mode == SandboxScenario.ServerError -> Triple(HttpStatusCode.InternalServerError, Headers.Empty, byteArrayOf())
            !application.protectedPhotoAvailable(checkInId) -> Triple(HttpStatusCode.NotFound, Headers.Empty, byteArrayOf())
            request.headers[HttpHeaders.IfNoneMatch] == etag ->
                Triple(HttpStatusCode.NotModified, headers, byteArrayOf())
            else -> Triple(HttpStatusCode.OK, headers, images["/media/sample"] ?: byteArrayOf())
        }
    }
    private val shelfCardPath = Regex("${SandboxShelfBackend.ROOT}/bags/([^/]+)/photos/([^/]+)")
    // Owner-only shelf card: gone with its bag or after a "Переснять" replacement.
    private fun shelfCard(mode: SandboxScenario, bagId: String, photoId: String): ByteArray? =
        if (mode == SandboxScenario.ServerError) null else shelf.cardKey(bagId, photoId)?.let { images["/media/$it"]?.copyOf() }
    private fun mockEngine(handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData) =
        MockEngine(MockEngineConfig().apply {
            engineDispatcher?.let { dispatcher = it }
            addHandler(handler)
        })

    private fun uploadEngine() = mockEngine { request ->
        val accepted = synchronized(lock) { acceptUpload(request) }
        respond("", if (accepted) HttpStatusCode.OK else HttpStatusCode.BadRequest)
    }

    private fun acceptUpload(request: HttpRequestData): Boolean {
        val key = request.url.encodedPath.removePrefix("/upload/")
        val bytes = (request.body as? OutgoingContent.ByteArrayContent)?.bytes()
        if (scenario == SandboxScenario.UploadError || request.url.host != "sandbox.coffeepeek.invalid" ||
            request.method != HttpMethod.Put || key !in reservations || bytes == null || bytes.isEmpty() ||
            request.headers[HttpHeaders.Authorization] != null || request.headers[HttpHeaders.Cookie] != null) return false
        images["/media/$key"] = bytes.copyOf()
        uploaded += key
        return true
    }
    val gateway: HttpClient = HttpClientFactory(apiEngine()).api(BASE_URL)
    val uploader: HttpClient = HttpClientFactory(uploadEngine()).upload()

    fun apiClient(configure: HttpClientConfig<*>.() -> Unit): HttpClient = HttpClient(apiEngine()) { configure() }
    fun uploadClient(configure: HttpClientConfig<*>.() -> Unit): HttpClient = HttpClient(uploadEngine()) { configure() }

    init { reset(populated = true) }

    fun reset(populated: Boolean) = synchronized(lock) {
        rows.clear(); shopRows.clear(); images.clear(); reservations.clear(); uploaded.clear()
        images["/media/sample"] = samplePhoto.copyOf()
        scenario = SandboxScenario.Ready
        if (populated) repeat(if (wholeCity) HOME_DAYS.size else 3) { index ->
            val id = UUID.randomUUID().toString()
            rows[id] = homeFixture(id, index)
        }
        if (populated) shopRows += cafeVisit()
        if (populated && wholeCity) shopRows += SandboxCity.ownVisits(today, SELF)
        application.reset(populated)
        shelf.reset(populated)
        shelfProfile.reset()
        shelf.fixtureCards.forEach { (key, front) -> images["/media/$key"] = bagCard(front) }
        SandboxApplicationBackend.COFFEES.entries.forEachIndexed { index, (slug, name) ->
            images["/media/coffee-$slug"] = bagCard(SandboxBagCard(name, SandboxCity.ROASTER, "250 г", index))
        }
    }

    private fun cafeVisit() = buildJsonObject {
        put("id", UUID.randomUUID().toString()); put("shopName", SandboxCity.CAFE); put("username", "Sandbox")
        put("authorId", SandboxApplicationBackend.SELF_ID)
        putJsonObject("author") { put("slug", "sandbox"); put("canonicalPath", "/users/sandbox"); put("revision", 0); put("isAlias", false) }
        putJsonObject("shop") { put("slug", "sandbox-cafe"); put("canonicalPath", "/coffee-shops/sandbox-cafe"); put("revision", 0); put("isAlias", false) }
        put("createdAt", "${today}T07:00:00Z"); put("visitedAt", "${today}T07:00:00Z")
        put("note", "Капучино у окна, пока льёт дождь. Вернусь за фильтром."); put("visibility", "Public"); put("moderationState", "Approved")
        putJsonObject("rating") { put("coffee", 4); put("service", 5); put("place", 4) }
        putJsonArray("photos") { add(buildJsonObject { put("url", "/media/sample"); put("sortIndex", 0) }) }
    }

    private fun homeFixture(id: String, index: Int): JsonObject = buildJsonObject {
        val day = today.minusDays(HOME_DAYS[index])
        put("id", id); put("preparedOn", day.toString()); put("preparedAtUtc", "${day}T${(8 + index % 3).toString().padStart(2, '0')}:00:00Z")
        put("createdAtUtc", "${day}T08:00:00Z"); put("beanName", SandboxApplicationBackend.COFFEES.values.elementAt(index % 3))
        put("brewMethodCode", "hario-v60"); put("doseGrams", 18); put("brewDurationSeconds", 180)
        put("tasteScore", 4); put("text", HOME_NOTES[index % HOME_NOTES.size])
        put("visibility", "Private"); put("moderationState", "NotSubmitted")
        // Likes kept after the author hid the entry again; public rows would change the feed fixtures.
        put("helpfulCount", if (index == 1) 3 else 0); put("isHelpfulByCurrentUser", index == 1)
        val photo = if (index % 3 == 0) "home-brew.jpg" else "drink-filter.jpg"
        putJsonArray("photos") { if (index == 0 || wholeCity && index % 2 == 0) add(buildJsonObject { put("id", photo); put("url", SandboxCity.photoUrl(photo)) }) }
    }

    fun photo(url: String): ByteArray? = synchronized(lock) {
        val parsed = runCatching { Url(url) }.getOrNull() ?: return@synchronized null
        if (parsed.host != "sandbox.coffeepeek.invalid") return@synchronized null
        val file = parsed.encodedPath.substringAfter("/media/photo/", "")
        if (file.isNotEmpty()) photoFile(file) ?: samplePhoto.copyOf() else images[parsed.encodedPath]?.copyOf()
    }

    private fun handle(request: HttpRequestData, mode: SandboxScenario): Pair<HttpStatusCode, JsonObject> {
        if (request.url.host != "sandbox.coffeepeek.invalid") return fail(HttpStatusCode.Forbidden)
        if (mode == SandboxScenario.ServerError) return fail(HttpStatusCode.InternalServerError)
        val path = request.url.encodedPath
        if (mode == SandboxScenario.SaveError && request.method in listOf(HttpMethod.Post, HttpMethod.Put, HttpMethod.Patch, HttpMethod.Delete) &&
            !path.endsWith("/search") && path != "/api/v1/coffee-shops/map" && !path.startsWith("/api/Photos/")) return fail(HttpStatusCode.ServiceUnavailable)
        val home = "/api/v1/check-ins/home"
        deleteHomePost(request)?.let { return it }
        if (path == "/api/v1/check-ins/mine" && request.method == HttpMethod.Get) {
            val filtered = shopRows.filter { row ->
                val date = java.time.Instant.parse(row.getValue("visitedAt").jsonPrimitive.content)
                (request.url.parameters["from"]?.let { date >= java.time.Instant.parse(it) } != false) &&
                    (request.url.parameters["to"]?.let { date < java.time.Instant.parse(it) } != false)
            }
            val page = request.url.parameters["pageNumber"]?.toIntOrNull() ?: 1
            val size = request.url.parameters["pageSize"]?.toIntOrNull() ?: 20
            if (page !in 1..10000 || size !in 1..100) return fail(HttpStatusCode.BadRequest)
            return ok(buildJsonObject { put("totalCount", filtered.size); put("items", JsonArray(filtered.drop((page - 1) * size).take(size))) })
        }
        if (path.startsWith("/api/Photos/") && request.method == HttpMethod.Post) {
            val body = body(request) as? JsonArray ?: return fail(HttpStatusCode.BadRequest)
            if (path == "/api/Photos/collection-cover") return reserveCollectionCovers(request, body)
            return ok(JsonArray(body.map {
                val key = UUID.randomUUID().toString(); reservations += key
                buildJsonObject { put("storageKey", key); put("uploadUrl", "$BASE_URL/upload/$key") }
            }))
        }
        val matching = rows.values.filter { row ->
            val date = row.getValue("preparedOn").jsonPrimitive.content
            (request.url.parameters["from"]?.let { date >= it } != false) &&
                (request.url.parameters["to"]?.let { date <= it } != false) &&
                (request.url.parameters["shelfBagId"]?.let { row["shelfBagId"]?.jsonPrimitive?.contentOrNull == it } != false)
        }.sortedByDescending { it.getValue("preparedAtUtc").jsonPrimitive.content }
        if (request.method == HttpMethod.Get && path == "$home/calendar") return ok(JsonArray(
            matching.groupBy { it.getValue("preparedOn").jsonPrimitive.content }.map { (date, entries) ->
                buildJsonObject { put("preparedOn", date); put("brewCount", entries.size) }
            }))
        if (request.method == HttpMethod.Get && path == home) {
            val page = request.url.parameters["pageNumber"]?.toIntOrNull() ?: 1
            val size = request.url.parameters["pageSize"]?.toIntOrNull() ?: 20
            if (page !in 1..10000 || size !in 1..100) return fail(HttpStatusCode.BadRequest)
            return ok(buildJsonObject { put("totalCount", matching.size); put("items", JsonArray(matching.drop((page - 1) * size).take(size).map(::read))) })
        }
        if (request.method == HttpMethod.Post && path == home) {
            val input = body(request) as? JsonObject ?: return fail(HttpStatusCode.BadRequest)
            if (bagMissing(input, null)) return fail(HttpStatusCode.NotFound)
            val id = UUID.randomUUID().toString()
            val row = update(id, input, null) ?: return fail(HttpStatusCode.BadRequest)
            rows[id] = row
            return ok(row)
        }
        if (path.startsWith("$home/")) {
            val id = path.removePrefix("$home/")
            val existing = rows[id] ?: return fail(HttpStatusCode.NotFound)
            return when (request.method) {
                HttpMethod.Get -> ok(read(existing))
                HttpMethod.Delete -> { rows.remove(id); ok(JsonNull) }
                HttpMethod.Put -> {
                    val input = body(request) as? JsonObject ?: return fail(HttpStatusCode.BadRequest)
                    if (bagMissing(input, existing)) return fail(HttpStatusCode.NotFound)
                    val row = update(id, input, existing) ?: return fail(HttpStatusCode.BadRequest)
                    rows[id] = row; ok(row)
                }
                else -> fail(HttpStatusCode.MethodNotAllowed)
            }
        }
        val input = body(request) as? JsonObject ?: buildJsonObject {}
        shelfProfile.handle(request, input)?.let { return it }
        shelf.handle(path, request.method, request.url.parameters, input)?.let { return it }
        return application.handle(request, body(request)) ?: fail(HttpStatusCode.NotFound) // Never fall back to a live transport.
    }

    /** The shared post menu deletes Home records through the same ID as their owner history. */
    private fun deleteHomePost(request: HttpRequestData): Pair<HttpStatusCode, JsonObject>? {
        val prefix = "/api/v1/check-ins/"
        val path = request.url.encodedPath
        if (request.method != HttpMethod.Delete || !path.startsWith(prefix)) return null
        val id = path.removePrefix(prefix)
        if ('/' in id || rows.remove(id) == null) return null
        return ok(JsonNull)
    }

    private fun update(id: String, input: JsonObject, existing: JsonObject?): JsonObject? {
        val instant = input["preparedAt"]?.jsonPrimitive?.content ?: return null
        val date = input["preparedOn"]?.jsonPrimitive?.contentOrNull ?: instant.take(10)
        val photos = (input["photos"] as? JsonArray).orEmpty().map { uploadedPhoto(it) ?: return null }
        val bag = bagBean(input, existing)
        return buildJsonObject {
            existing?.forEach { (key, value) -> put(key, value) }
            input.forEach { (key, value) -> if (key !in setOf("photos", "drinkPhoto", "preparedAt", "showShelfBag")) put(key, value) }
            put("id", id); put("preparedOn", date); put("preparedAtUtc", instant)
            put("createdAtUtc", existing?.get("createdAtUtc") ?: JsonPrimitive(instant))
            put("beanName", bag?.get("beanName") ?: beanName(input, existing))
            put("shelfBagId", input["shelfBagId"] ?: JsonNull)
            put("shelfBagPhoto", bagCard(id, input, existing))
            put("roasterName", bag?.get("roasterName") ?: JsonNull)
            bag?.let { put("coffeeProductId", it.getValue("coffeeProductId")) }
            if (input["coffeeProductSlug"]?.jsonPrimitive?.contentOrNull == "sandbox-ethiopia")
                put("coffeeProductId", "22222222-2222-4222-8222-222222222222")
            put("drink", drink(input))
            if (existing == null) put("photos", JsonArray(photos))
            val visibility = input["visibility"]?.jsonPrimitive?.content ?: "Private"
            put("visibility", visibility); put("moderationState", if (visibility == "Public") "Pending" else "NotSubmitted")
        }
    }

    /** Like the server: the same bag keeps the entry's snapshots, another bag supplies its current bean. */
    private fun bagBean(input: JsonObject, existing: JsonObject?): Map<String, JsonElement>? {
        val bagId = input["shelfBagId"]?.jsonPrimitive?.contentOrNull ?: return null
        val kept = existing?.takeIf { it["shelfBagId"]?.jsonPrimitive?.contentOrNull == bagId }
            ?: return shelf.bean(bagId)
        return listOf("coffeeProductId", "beanName", "roasterName").associateWith { kept[it] ?: JsonNull }
    }

    /**
     * Like the server: showing the same bag keeps the entry's copy of its card, otherwise a fresh copy of the bag's current
     * card is made; hiding it, another bag or no bag drops the old copy's bytes.
     */
    private fun bagCard(id: String, input: JsonObject, existing: JsonObject?): JsonElement {
        val bagId = input["shelfBagId"]?.jsonPrimitive?.contentOrNull
        val show = bagId != null && input["showShelfBag"]?.jsonPrimitive?.booleanOrNull != false
        val current = existing?.get("shelfBagPhoto")?.takeUnless { it is JsonNull }?.jsonObject
        if (show && current != null && existing["shelfBagId"]?.jsonPrimitive?.contentOrNull == bagId) return current
        current?.get("id")?.jsonPrimitive?.content?.let { images.remove("/media/$it") }
        val bytes = bagId?.takeIf { show }?.let(shelf::cardKey)?.let { images["/media/$it"] } ?: return JsonNull
        val copy = "bag-copy-$id-${UUID.randomUUID()}"
        images["/media/$copy"] = bytes.copyOf()
        return buildJsonObject { put("id", copy); put("url", "/media/$copy") }
    }

    /** The catalogue slug is resolved on every read, never stored. */
    private fun read(row: JsonObject) = JsonObject(row + ("coffeeProductSlug" to
        JsonPrimitive(SandboxShelfBackend.productSlug(row["coffeeProductId"]?.jsonPrimitive?.contentOrNull))))

    private fun bagMissing(input: JsonObject, existing: JsonObject?): Boolean =
        input["shelfBagId"]?.jsonPrimitive?.contentOrNull != null && bagBean(input, existing) == null

    private fun beanName(input: JsonObject, existing: JsonObject?): JsonElement = when {
        input["coffeeProductSlug"]?.jsonPrimitive?.contentOrNull == "sandbox-ethiopia" -> JsonPrimitive(SandboxCity.ETHIOPIA)
        input["coffeeProductId"]?.jsonPrimitive?.contentOrNull != null && input["coffeeProductId"] == existing?.get("coffeeProductId") ->
            existing?.get("beanName") ?: JsonNull
        else -> input["customBeanName"] ?: JsonNull
    }

    private fun drink(input: JsonObject): JsonElement {
        val name = input["customDrinkName"]?.jsonPrimitive?.contentOrNull ?: return JsonNull
        return buildJsonObject { put("nameRu", name); put("slug", "other") }
    }

    private fun uploadedPhoto(value: JsonElement): JsonObject? {
        val key = (value as? JsonObject)?.get("storageKey")?.jsonPrimitive?.content ?: return null
        if (key !in uploaded) return null
        return buildJsonObject { put("id", key); put("url", "/media/$key") }
    }

    private fun body(request: HttpRequestData) = (request.body as? OutgoingContent.ByteArrayContent)?.bytes()
        ?.decodeToString()?.let { runCatching { Json.parseToJsonElement(it) }.getOrNull() }

    private fun reserveCollectionCovers(request: HttpRequestData, body: JsonArray): Pair<HttpStatusCode, JsonObject> {
        val result = application.reserveCollectionCovers(request.headers[SandboxSavedCollectionsBackend.OWNER], body)
        if (result.first.isSuccess()) (result.second["data"] as? JsonArray)?.forEach {
            it.jsonObject["storageKey"]?.jsonPrimitive?.contentOrNull?.let(reservations::add)
        }
        return result
    }
    private fun ok(data: JsonElement) = HttpStatusCode.OK to buildJsonObject { put("isSuccess", true); put("data", data) }
    private fun fail(status: HttpStatusCode) = status to buildJsonObject { put("isSuccess", false); put("data", JsonNull) }
    fun close() { gateway.close(); uploader.close() }
}
