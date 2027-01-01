package com.coffeepeek.admin.sandbox.backend

import io.ktor.client.request.HttpRequestData
import io.ktor.http.*
import kotlinx.serialization.json.*
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** What `GET /api/v1/app-version` answers. Versions are absolute so they do not depend on the installed Sandbox build. */
internal enum class SandboxUpdatePolicy { UpToDate, Available, Required, Failure }

/** What `GET /api/catalogs/cities` answers: one city (default), several, none, or a server error. */
internal enum class SandboxCities { Single, Several, Empty, Failure }

/** How the account endpoints answer: everything works, or one chosen failure (offline and 5xx come from the scenario chips). */
internal enum class SandboxAuthPolicy { Works, WrongPassword, EmailTaken, RegistrationFailure, RecoveryFailure, UsernameSelectionRequired }

/**
 * What `GET /api/v1/feed` answers. `Single` (default) is one page with the visible public fixtures; the others add 45 generated posts of several authors
 * (some by the blockable friend, some home check-ins) behind a cursor: `Paged` works, `PageFailsOnce` fails the first request for a later page and then recovers,
 * `InvalidCursor` rejects every later page like an expired cursor (the app must restart from the first page), `Empty` has no posts, `Failure` answers 500.
 */
internal enum class SandboxFeed { Single, Paged, PageFailsOnce, InvalidCursor, Empty, Failure }

/** Local fixture contracts for the existing app, not an alternative implementation of its UI. */
internal class SandboxApplicationBackend(private val today: LocalDate, private val visits: MutableList<JsonObject>,
    private val homePosts: () -> List<JsonObject> = { emptyList() },
    shelfAccount: () -> String? = { null },
    private val wholeCity: Boolean = false,
    uploadedCover: (String, Long) -> Boolean = { _, _ -> false }) {
    companion object {
        const val SELF_ID = "sandbox-author-self"
        const val FRIEND_ID = "sandbox-author-friend"
        const val FRIEND_SLUG = "sandbox-friend"
        const val FRIEND_NAME = "anya.filter"
        const val OWN_AVATAR = "avatar-cup.webp"
        const val FRIEND_VISIT_ID = "sandbox-friend-visit"
        const val FRIEND_PHOTO_ID = "sandbox-friend-photo"
        const val RESEND_WINDOW_SECONDS = 60L
        private val COFFEE_ABOUT = mapOf(
            "sandbox-ethiopia" to "Жасмин, персик и чёрный чай. Мытая обработка, лучше всего раскрывается на воронке.",
            "sandbox-kenya" to "Чёрная смородина, грейпфрут и тростниковый сахар. Для тех, кто любит яркую кислотность.",
            "sandbox-brazil" to "Фундук, какао и карамель. Плотное тело, хорош в эспрессо и с молоком.",
        )
        val COFFEES = mapOf("sandbox-ethiopia" to SandboxCity.ETHIOPIA, "sandbox-kenya" to SandboxCity.KENYA, "sandbox-brazil" to SandboxCity.BRAZIL)
        private val DETAIL_FIELDS = listOf("city", "instagram", "threads", "telegram")
        private const val ABOUT = "пью фильтр по утрам"
    }
    private val places = (if (wholeCity) SandboxCity.places else SandboxCity.core).associateBy { it.slug }
    private val shopNames = places.mapValues { it.value.name }
    private val authors = if (wholeCity) SandboxCity.authors else listOf(SandboxCity.friend)
    private val leaderboard = SandboxLeaderboard(authors, ::address)
    private val contentReports = SandboxContentReportsBackend()
    val submittedReports get() = contentReports.records
    private val ownershipStore = SandboxOwnershipBackend(today)
    private val ownerCoffeeShelf = SandboxOwnerCoffeeShelf(shelfAccount, ::isSandboxOwner,
        ownershipStore::shopRevision, ownershipStore::bumpShopRevision, ::shelfCoffeeName)
    private val contributionStore = SandboxContributionsBackend(today, shopNames.keys, ownerCoffeeShelf::validateProposal)
    private val notificationStore = SandboxNotificationsBackend(today)
    private val loyaltyStore = SandboxLoyaltyBackend()
    private val discoveryStore = SandboxDiscoveryBackend({ populated }, { favorites }, places.values.toList(), ::photo, ::address, ::catalog)
    private val editorialStore = SandboxEditorialCollectionsBackend(today, { populated }, ::photo, ::address)
    private val wantToTry = plannedShops().toMutableList()
    private val favorites = linkedSetOf("coffee_shop:sandbox-cafe", "roaster:sandbox-roaster", "drink:cappuccino")
    private val collectionStore = SandboxCollectionsBackend(today, ::collectionFavorites)
    private val savedCollections = SandboxSavedCollectionsBackend(today, ::collectionAvailable, uploadedCover,
        initialFavorites = { owner -> if (isSandboxOwner(owner)) collectionFavorites() else JsonArray(emptyList()) },
        favoritesChanged = ::synchronizeCollectionFavorites)
    private var username = "Sandbox"
    private var usernameConfirmed = false
    private var about = ABOUT
    private var populated = true
    private var ownDetails = initialDetails()
    // Other authors' public visits live apart from the account's own rows, so history/calendar never include them.
    private val others = mutableListOf<JsonObject>()
    private val blocked = linkedSetOf<String>()
    private var blocksRevision = 0
    private val followers = if (wholeCity) authors.drop(1) else emptyList()
    private val following = mutableSetOf<String>()
    private var deletionRequest: JsonObject? = null
    // Settings fixtures: chosen from the Sandbox controls, kept across scenario changes and cleared by reset().
    @Volatile var updatePolicy = SandboxUpdatePolicy.UpToDate
    @Volatile var cities = SandboxCities.Single
    @Volatile var rating = SandboxRating.Ranked
    @Volatile var authPolicy = SandboxAuthPolicy.Works
    @Volatile var feed = SandboxFeed.Single
    var discovery: SandboxDiscovery
        get() = discoveryStore.mode
        set(value) { discoveryStore.mode = value }
    var editorial: SandboxEditorialCollections
        get() = editorialStore.mode
        set(value) { editorialStore.mode = value }
    var contributions: SandboxContributions
        get() = contributionStore.mode
        set(value) = contributionStore.select(value, populated)
    private var laterPageFailed = false
    private val nativeRefreshTokens = mutableSetOf<String>()
    fun reset(populated: Boolean) {
        contentReports.clear()
        nativeRefreshTokens.clear()
        updatePolicy = SandboxUpdatePolicy.UpToDate; cities = SandboxCities.Single; rating = SandboxRating.Ranked; authPolicy = SandboxAuthPolicy.Works
        feed = SandboxFeed.Single; laterPageFailed = false; generated = null
        this.populated = populated
        contributionStore.reset(populated)
        notificationStore.reset(populated)
        loyaltyStore.reset(populated)
        ownerCoffeeShelf.reset()
        ownershipStore.reset(populated)
        discoveryStore.reset()
        resetAuthors(populated); deletionRequest = null
        username = "Sandbox"
        usernameConfirmed = false
        about = ABOUT; ownDetails = initialDetails()
        favorites.clear(); resetWantToTry()
        resetCollections()
        if (populated) favorites += listOf("coffee_shop:sandbox-cafe", "roaster:sandbox-roaster", "drink:cappuccino")
    }

    private fun resetAuthors(populated: Boolean) {
        others.clear(); blocked.clear(); blocksRevision++; following.clear()
        if (populated) others += friendVisit()
        if (populated && wholeCity) { others += SandboxCity.posts(today); following += FRIEND_SLUG }
    }

    private fun plannedShops() = if (wholeCity) places.keys.filter { it != "sandbox-cafe" }.take(4) else emptyList()

    private fun resetWantToTry() {
        wantToTry.clear()
        if (populated) wantToTry += plannedShops()
    }

    /** Newest first, coffee shops only; `null` leaves the path to the other routes. */
    private fun wantToTry(path: String, method: HttpMethod): Pair<HttpStatusCode, JsonObject>? {
        if (path == "/api/v1/want-to-try" && method == HttpMethod.Get)
            return ok(JsonArray(wantToTry.map { favoriteRow("coffee_shop:$it") }))
        if (!path.startsWith("/api/v1/want-to-try/")) return null
        val slug = path.substringAfterLast('/')
        wantToTry -= slug
        if (method == HttpMethod.Put) {
            if (slug !in shopNames) return HttpStatusCode.NotFound to failure("Coffee shop not found.")
            wantToTry.add(0, slug)
        }
        return HttpStatusCode.NoContent to envelope(JsonNull)
    }

    private fun resetCollections() {
        collectionStore.reset()
        savedCollections.reset()
        editorialStore.reset()
    }

    fun registerOwnershipEvidence(id: String) = ownershipStore.registerEvidence(id)
    fun ownershipEvidenceAvailable(claimId: String, photoId: String) = ownershipStore.evidenceAvailable(claimId, photoId)

    fun reserveCollectionCovers(owner: String?, input: JsonArray) = savedCollections.reserve(owner, input)
    fun collectionCoverKey(path: String, owner: String?) = savedCollections.coverKey(path, owner)

    fun collectionMembershipState(request: HttpRequestData): SandboxCollectionMembershipState? {
        val prefix = "/api/v1/saved-collections/membership/"
        if (request.method != HttpMethod.Put || !request.url.encodedPath.startsWith(prefix)) return null
        val owner = request.headers[SandboxSavedCollectionsBackend.OWNER]?.takeIf { it.isNotBlank() } ?: return null
        val target = request.url.encodedPath.removePrefix(prefix).replace('/', ':')
        val selected = savedCollections.selectedCollectionIds(owner, target)
        val favorite = selected.isNotEmpty() || (isSandboxOwner(owner) && target in favorites)
        return SandboxCollectionMembershipState(selected, favorite)
    }

    private fun isSandboxOwner(owner: String) = owner == "sandbox" || owner == SandboxSavedCollectionsBackend.LOCAL_ACCOUNT

    private fun synchronizeCollectionFavorites(owner: String, affected: Set<String>, selected: Set<String>) {
        if (!isSandboxOwner(owner)) return
        favorites.removeAll(affected)
        favorites += selected.intersect(affected)
    }

    fun publicProfileAvailable(slug: String): Boolean = when (slug) {
        "sandbox" -> true
        else -> authors.any { it.slug == slug && it.id !in blocked }
    }

    fun handle(request: HttpRequestData, body: JsonElement?): Pair<HttpStatusCode, JsonObject>? {
        val path = request.url.encodedPath.lowercase()
        val method = request.method
        val input = body as? JsonObject ?: buildJsonObject {}
        if (path == "/api/v1/profiles/$FRIEND_SLUG/collection" && FRIEND_ID in blocked)
            return HttpStatusCode.NotFound to envelope(JsonNull, false)
        collectionsResponse(request, path, method, input)?.let { return it }
        (notificationStore.handle(path, method, input) ?: loyaltyStore.handle(path, method, input))?.let { return it }
        handleOwnership(request, input)?.let { return it }
        if (path == "/api/v1/me/blocks" && method == HttpMethod.Get) return blockPage(request)
        if (path.startsWith("/api/v1/me/blocks/") && method in listOf(HttpMethod.Put, HttpMethod.Delete)) {
            val id = path.removePrefix("/api/v1/me/blocks/")
            if (id == SELF_ID) return HttpStatusCode.BadRequest to envelope(JsonNull, false)
            if (authors.none { it.id == id }) return HttpStatusCode.NotFound to envelope(JsonNull, false)
            val changed = if (method == HttpMethod.Put) blocked.add(id) else blocked.remove(id)
            if (changed) blocksRevision++
            return ok(buildJsonObject { put("authorId", id); put("isBlocked", method == HttpMethod.Put) })
        }
        contributionStore.handle(path, method, request, input)?.let { return it }
        discoveryStore.handle(path, method, request, input)?.let { return it }
        authRoute(path, method, input)?.let { return it }
        if (path == "/api/users/me" && method == HttpMethod.Get) return ok(profile())
        if (path == "/api/users/me/username" && method == HttpMethod.Patch) return selectUsername(input)
        if (path == "/api/users/me/username-selection" && method == HttpMethod.Put) return selectUsername(input)
        if (path == "/api/users/me/about" && method == HttpMethod.Patch) {
            val requested = input["about"]?.jsonPrimitive?.contentOrNull.orEmpty()
            if (requested.length > 600) return HttpStatusCode.BadRequest to failure("Описание слишком длинное")
            about = requested; return ok(JsonNull)
        }
        if (path == "/api/users/me/details" && method == HttpMethod.Patch) {
            DETAIL_FIELDS.forEach { field -> input[field]?.jsonPrimitive?.contentOrNull?.let { ownDetails += field to it.trim() } }
            return ok(ownDetails.toDetails())
        }
        if (path == "/api/users/me/avatar" && method == HttpMethod.Patch) return ok(JsonNull)
        // DELETE only requests deletion (the account stays active until the e-mailed link is confirmed); the request is kept in RAM.
        if (path == "/api/users/me" && method == HttpMethod.Delete) {
            val request = buildJsonObject {
                put("requestId", UUID.randomUUID().toString()); put("status", "Pending")
                put("expiresAtUtc", Instant.now().plusSeconds(24 * 3600).toString())
                put("resendAvailableAtUtc", Instant.now().plusSeconds(RESEND_WINDOW_SECONDS).toString())
            }
            deletionRequest = request
            return ok(request)
        }
        if (path == "/api/users/me/deletion-request" && method == HttpMethod.Get) {
            return deletionRequest?.let(::ok) ?: (HttpStatusCode.NotFound to envelope(JsonNull, false))
        }
        if (path.startsWith("/api/users/") && path.endsWith("/follow") && method in listOf(HttpMethod.Put, HttpMethod.Delete)) {
            return follow(path.removePrefix("/api/users/").removeSuffix("/follow"), method == HttpMethod.Put)
        }
        if (path.startsWith("/api/users/") && method == HttpMethod.Get) {
            val slug = path.removePrefix("/api/users/").substringBefore('/')
            val author = personOf(slug)
            if (author == null && slug != "sandbox") return HttpStatusCode.NotFound to envelope(JsonNull, false)
            if (path.endsWith("/check-ins")) return ok(page(JsonArray(if (author != null) postsOf(author).filter(::visible) else visits)))
            if (path.endsWith("/followers") || path.endsWith("/following"))
                return connections(if (author != null) emptyList() else if (path.endsWith("/following")) authors.filter { it.slug in following } else followers, request)
            return if (author != null) HttpStatusCode.OK to buildJsonObject { put("data", authorProfile(author)); put("address", address(slug, "/users/$slug")) }
            else HttpStatusCode.OK to buildJsonObject { put("data", profile()); put("address", address("sandbox", "/users/sandbox")) }
        }
        if (path.startsWith("/api/v1/profiles/") && path.endsWith("/favorites"))
            return ok(if (path == "/api/v1/profiles/sandbox/favorites") favoriteRows() else JsonArray(emptyList()))
        if (path.startsWith("/api/v1/profiles/") && path.endsWith("/activity")) {
            val year = request.url.parameters["year"]?.toIntOrNull() ?: today.year
            val month = request.url.parameters["month"]?.toIntOrNull() ?: today.monthValue
            val slug = path.removePrefix("/api/v1/profiles/").substringBefore('/')
            return ok(activity(slug, year, month, request.url.parameters["timeZone"] ?: "UTC"))
        }
        if (path == "/api/v1/activity-leaderboard" && method == HttpMethod.Get) return leaderboard(request)
        wantToTry(path, method)?.let { return it }
        if (path == "/api/v1/favorites" && method == HttpMethod.Get) return ok(favoriteRows())
        if (path.startsWith("/api/v1/favorites/") && method in listOf(HttpMethod.Put, HttpMethod.Delete)) {
            val parts = path.removePrefix("/api/v1/favorites/").split("/", limit = 2)
            if (parts.size != 2 || parts[0] !in listOf("coffee_shop", "roaster", "drink")) return null
            val key = parts.joinToString(":")
            if (parts[0] == "drink") {
                if (method == HttpMethod.Put) favorites += key else favorites -= key
            } else if (!savedCollections.setLegacyFavorite(request.headers[SandboxSavedCollectionsBackend.OWNER]
                    ?: SandboxSavedCollectionsBackend.LOCAL_ACCOUNT, parts[0], parts[1], method == HttpMethod.Put))
                return HttpStatusCode.NotFound to envelope(JsonNull, false)
            return HttpStatusCode.NoContent to envelope(JsonNull)
        }
        if (path == "/api/v1/coffee-shops/search" && method == HttpMethod.Post) return ok(buildJsonObject {
            val query = input["q"]?.jsonPrimitive?.contentOrNull
            val filters = input["filters"] as? JsonObject ?: buildJsonObject {}
            val items = JsonArray(shops(query).filter { element ->
                val row = element.jsonObject
                (filters["isOpen"]?.jsonPrimitive?.booleanOrNull != true || row["isOpen"]?.jsonPrimitive?.boolean == true) &&
                    (filters["isNew"]?.jsonPrimitive?.booleanOrNull != true || row["isNew"]?.jsonPrimitive?.boolean == true) &&
                    (filters["visitedOnly"]?.jsonPrimitive?.booleanOrNull != true || row["isVisited"]?.jsonPrimitive?.boolean == true) &&
                    (filters["favoritesOnly"]?.jsonPrimitive?.booleanOrNull != true || row["isFavorite"]?.jsonPrimitive?.boolean == true)
            }.map { searchCard(it.jsonObject, filters["origin"] as? JsonObject) })
            put("items", items); put("totalItems", items.size); put("totalPages", 1); put("currentPage", 1)
        })
        if (path.startsWith("/api/coffeeshops/") && method == HttpMethod.Get) {
            return publicShop(path.removePrefix("/api/coffeeshops/"))
        }
        if (path == "/api/map" && method == HttpMethod.Get) return ok(buildJsonObject { putJsonArray("shops") {
            if (populated) add(buildJsonObject { put("address", address("sandbox-cafe", "/coffee-shops/sandbox-cafe")); put("latitude", 53.9); put("longitude", 27.56); put("title", SandboxCity.CAFE) })
        } })
        if ((path == "/api/roasters" || path.startsWith("/api/roasters/")) && method == HttpMethod.Get) return roaster(path, request.url.parameters)
        if (path == "/api/catalogs/cities") return when (cities) {
            SandboxCities.Failure -> HttpStatusCode.InternalServerError to envelope(JsonNull, false)
            SandboxCities.Empty -> ok(JsonArray(emptyList()))
            SandboxCities.Single -> ok(JsonArray(listOf(city("minsk", "Минск"))))
            SandboxCities.Several -> ok(JsonArray(listOf(city("minsk", "Минск"), city("brest", "Брест"), city("grodno", "Гродно"))))
        }
        if (path == "/api/v1/app-version" && method == HttpMethod.Get) return appVersion()
        if (path == "/api/catalogs/drinks") return ok(checkInDrinks())
        if (path == "/api/menu/drinks") return ok(buildJsonObject { put("drinks", drinks()) })
        if (path == "/api/catalogs/brew-methods") return ok(JsonArray(listOf(catalog("hario-v60", "Hario V60"), catalog("aeropress", "AeroPress"))))
        if (path == "/api/catalogs/equipments") return ok(JsonArray(if (populated) listOf(catalog("espresso-machine", "Эспрессо-машина"), catalog("grinder", "Кофемолка")) else emptyList()))
        if (path == "/api/catalogs/beans") return ok(JsonArray(if (populated) listOf(catalog("arabica", "Арабика"), catalog("robusta", "Робуста")) else emptyList()))
        if (path == "/api/catalogs/shop-tags") return ok(JsonArray(if (populated) listOf(catalog("wifi", "Wi-Fi"), catalog("pets", "Можно с животными")) else emptyList()))
        if (path.startsWith("/api/catalogs/") && method == HttpMethod.Get) return ok(JsonArray(emptyList()))
        if (path == "/api/v1/catalogs/coffee-filter-values") return ok(if (populated) coffeeFilterGroups() else JsonArray(emptyList()))
        if (path == "/api/v1/coffees/search") return ok(buildJsonObject {
            val query = input["q"]?.jsonPrimitive?.content.orEmpty().trim()
            val filters = input["filters"] as? JsonObject ?: buildJsonObject {}
            val rows = if (!populated) emptyList() else coffees().filter { row -> coffeeMatches(row, query, filters) }
            put("items", JsonArray(rows)); put("currentPage", 1); put("totalPages", 1); put("totalCount", rows.size)
        })
        if (path.startsWith("/api/v1/coffees/") && method == HttpMethod.Get) {
            if (!populated) return null
            return coffees().firstOrNull { it["address"]!!.jsonObject["slug"]!!.jsonPrimitive.content == path.substringAfterLast('/') }?.let(::ok)
        }
        val checkInId = path.removePrefix("/api/v1/check-ins/").takeIf { path.startsWith("/api/v1/check-ins/") && '/' !in it && it !in setOf("home", "mine") }
        if (checkInId != null && method == HttpMethod.Get) return checkIn(checkInId)
        if (checkInId != null && method == HttpMethod.Delete) return deleteCheckIn(checkInId)
        if (path == "/api/v1/feed") return feedPage(request)
        if (path == "/api/v1/check-ins" && method == HttpMethod.Post) {
            val shopSlug = (input["coffeeShopSlug"] as? JsonPrimitive)?.contentOrNull?.takeIf(shopNames::containsKey)
                ?: return HttpStatusCode.BadRequest to envelope(JsonNull, false)
            val id = UUID.randomUUID().toString()
            val row = visit(id, shopSlug, input)
            visits += row
            wantToTry -= shopSlug
            return ok(row)
        }
        if (path.startsWith("/api/v1/check-ins/") && method in listOf(HttpMethod.Put, HttpMethod.Delete, HttpMethod.Post)) {
            return mutateCheckIn(path, method, input)
        }
        if (path.endsWith("/mine") && path.startsWith("/api/moderation")) return ok(page(JsonArray(emptyList())))
        if (method == HttpMethod.Post && path == "/api/shopissuereports") {
            return ok(buildJsonObject { put("id", UUID.randomUUID().toString()); put("status", "Pending") })
        }
        return null // An unimplemented contract is an error, never a fabricated successful write.
    }

    private fun publicShop(route: String): Pair<HttpStatusCode, JsonObject>? {
        val slug = route.removeSuffix("/coffee-shelf")
        if (slug !in shopNames) return null
        return ok(if (slug == route) shop(slug) else ownerCoffeeShelf.publicShelf(slug))
    }

    private fun deleteCheckIn(id: String): Pair<HttpStatusCode, JsonObject> {
        val source = if (visits.any { it["id"]?.jsonPrimitive?.content == id }) visits else generatedFeed
        val own = source.firstOrNull { it["id"]?.jsonPrimitive?.content == id && it["authorId"]?.jsonPrimitive?.content == SELF_ID }
            ?: return HttpStatusCode.NotFound to failure("Check-in not found.")
        source.remove(own)
        return ok(JsonNull)
    }

    private fun mutateCheckIn(path: String, method: HttpMethod, input: JsonObject): Pair<HttpStatusCode, JsonObject>? {
        val id = path.removePrefix("/api/v1/check-ins/").substringBefore('/')
        val old = visits.firstOrNull { it["id"]?.jsonPrimitive?.content == id }
            ?: others.firstOrNull { it["id"]?.jsonPrimitive?.content == id && visible(it) && (path.endsWith("/helpful") || path.endsWith("/reports")) }
            ?: generatedFeed.firstOrNull { it["id"]?.jsonPrimitive?.content == id && visible(it) && (path.endsWith("/helpful") || path.endsWith("/reports")) }
            ?: return null
        if (path.endsWith("/helpful")) return when (method) {
            HttpMethod.Put, HttpMethod.Delete -> setHelpful(old, method == HttpMethod.Put)
            else -> HttpStatusCode.MethodNotAllowed to envelope(JsonNull, false)
        }
        if (path.endsWith("/reports")) return contentReports.submit(method, id,
            old in visits || old["authorId"]?.jsonPrimitive?.content == SELF_ID, input["text"]?.jsonPrimitive?.content.orEmpty())
        if (method == HttpMethod.Delete) {
            visits.remove(old)
            return ok(JsonNull)
        }
        val updated = JsonObject(old + input)
        visits[visits.indexOf(old)] = updated
        return ok(updated)
    }

    private fun collectionsResponse(request: HttpRequestData, path: String, method: HttpMethod, input: JsonObject): Pair<HttpStatusCode, JsonObject>? =
        editorialStore.handle(request) ?: savedCollections.handle(request, input) ?: collectionStore.handle(path, method, input)

    /** Photo availability for protected check-in image URLs: a blocked author's media is not served. */
    fun protectedPhotoAvailable(checkInId: String): Boolean =
        (visits + others).firstOrNull { it["id"]?.jsonPrimitive?.content == checkInId }?.let(::visible) == true

    /** Like the real read of a shared post: the account's own visit always, another author's only when published and not blocked; otherwise 404. */
    private fun checkIn(id: String): Pair<HttpStatusCode, JsonObject> {
        val own = (visits + homePosts()).firstOrNull { it["id"]?.jsonPrimitive?.content == id }
        val public = (others + generatedFeed).firstOrNull { it["id"]?.jsonPrimitive?.content == id && visible(it) && isPublished(it) }
        return (own ?: public)?.let(::ok) ?: (HttpStatusCode.NotFound to failure("Check-in not found."))
    }

    private fun feedItem(row: JsonObject) = buildJsonObject {
        val date = row["createdAtUtc"] ?: JsonPrimitive(today.toString() + "T07:00:00Z")
        put("publishedAtUtc", if (isPublished(row)) date else JsonNull)
        put("feedPositionAtUtc", date)
        put("checkIn", row)
    }

    private fun feedRows(request: HttpRequestData): List<JsonObject> {
        val owner = request.headers[SandboxSavedCollectionsBackend.OWNER]
        val signedIn = owner?.let(::isSandboxOwner) == true || request.headers[HttpHeaders.Authorization] == "Bearer " + accessToken()
        val ownPending = request.url.parameters["includeOwnPending"] == "true" && signedIn
        val own = (visits + homePosts()).filter {
            isPublished(it) || ownPending && it["visibility"]?.jsonPrimitive?.content == "Public" &&
                it["moderationState"]?.jsonPrimitive?.content == "Pending"
        }
        return (own + others.filter { visible(it) && isPublished(it) })
            .sortedByDescending { it["createdAtUtc"]?.jsonPrimitive?.content.orEmpty() }
    }

    /** Page size and cursor are validated like the real endpoint; the cursor is the offset into the visible fixtures. */
    private fun feedPage(request: HttpRequestData): Pair<HttpStatusCode, JsonObject> {
        if (feed == SandboxFeed.Failure) return HttpStatusCode.InternalServerError to failure("Не удалось загрузить ленту")
        fun page(rows: List<JsonObject>, next: String?) = ok(buildJsonObject {
            put("items", JsonArray(rows.map(::feedItem))); put("nextCursor", next?.let(::JsonPrimitive) ?: JsonNull)
        })
        if (feed == SandboxFeed.Empty) return page(emptyList(), null)
        val base = feedRows(request)
        if (feed == SandboxFeed.Single) return page(base, null)
        val size = request.url.parameters["pageSize"]?.toIntOrNull()?.takeIf { it in 1..100 } ?: 20
        val cursor = request.url.parameters["cursor"]
        val offset = cursor?.let { it.toIntOrNull()?.takeIf { value -> value >= 0 } ?: return HttpStatusCode.BadRequest to failure("Лента изменилась. Обновите её с начала") } ?: 0
        if (cursor != null && feed == SandboxFeed.InvalidCursor) return HttpStatusCode.BadRequest to failure("Cursor expired")
        if (cursor != null && feed == SandboxFeed.PageFailsOnce && !laterPageFailed) {
            laterPageFailed = true
            return HttpStatusCode.ServiceUnavailable to failure("Не удалось загрузить ленту")
        }
        val all = base + generatedFeed.filter(::visible)
        return page(all.drop(offset).take(size), if (offset + size < all.size) (offset + size).toString() else null)
    }

    /** 45 public posts by the blockable friend (every third) and two other authors; every fifth is a home preparation, every tenth with its shelf bag. */
    private var generated: MutableList<JsonObject>? = null
    private val generatedFeed: MutableList<JsonObject> get() = generated ?: buildGeneratedFeed().also { generated = it }
    private fun buildGeneratedFeed(): MutableList<JsonObject> =
        (1..45).map { index ->
            val friend = index % 3 == 0
            val slug = if (friend) FRIEND_SLUG else "sandbox-reader-${index % 3}"
            val authorId = if (friend) FRIEND_ID else "sandbox-author-reader-${index % 3}"
            val home = index % 5 == 0
            buildJsonObject {
                put("id", "sandbox-feed-$index"); put("shopName", SandboxCity.CAFE); put("username", if (friend) FRIEND_NAME else "coffee.reader${index % 3}")
                put("authorId", authorId); put("author", address(slug, "/users/$slug"))
                put("authorAvatarUrl", SandboxCity.photoUrl(if (friend) SandboxCity.friend.avatar else "avatar-chemex.webp"))
                put("shop", address("sandbox-cafe", "/coffee-shops/sandbox-cafe"))
                put("createdAtUtc", "${today}T05:${(59 - index).toString().padStart(2, '0')}:00Z"); put("visitedAt", "${today}T05:00:00Z")
                put("text", "Запись ленты номер $index"); put("visibility", "Public"); put("moderationState", "Approved")
                put("helpfulCount", index % 4); put("isHelpfulByCurrentUser", false)
                putJsonObject("rating") { put("coffee", 4); put("service", 4); put("place", 5) }
                if (home) {
                    put("kind", "Home")
                    putJsonObject("home") {
                        put("preparedOn", today.toString()); put("brewMethodCode", "hario-v60"); put("beanName", "${SandboxCity.ETHIOPIA}, партия $index"); put("doseGrams", 15.0); put("brewDurationSeconds", 150); put("tasteScore", 4)
                        // Every tenth shows its shelf bag; half of those are a catalogue coffee the card opens.
                        if (index % 10 == 0) { put("roasterName", SandboxCity.ROASTER); put("coffeeProductSlug", if (index % 20 == 0) null else "sandbox-ethiopia") }
                    }
                    if (index % 10 == 0) put("shelfBagPhotoUrl", SandboxCity.photoUrl("coffee-bag.webp"))
                }
            }
        }.toMutableList()
    private fun visible(row: JsonObject) = row["authorId"]?.jsonPrimitive?.contentOrNull !in blocked
    private fun blockPage(request: HttpRequestData): Pair<HttpStatusCode, JsonObject> {
        val size = request.url.parameters["pageSize"]?.toIntOrNull()
        val offset = request.url.parameters["cursor"]?.let { it.toIntOrNull() ?: return HttpStatusCode.BadRequest to envelope(JsonNull, false) } ?: 0
        if (size == null || size !in 1..100 || offset < 0) return HttpStatusCode.BadRequest to envelope(JsonNull, false)
        val all = blocked.toList()
        return ok(buildJsonObject {
            putJsonArray("items") { all.drop(offset).take(size).forEach { id ->
                add(buildJsonObject {
                    val author = authors.first { it.id == id }
                    put("authorId", id); put("userName", author.name); put("avatarUrl", SandboxCity.photoUrl(author.avatar))
                    put("address", address(author.slug, "/users/${author.slug}"))
                })
            } }
            put("nextCursor", if (offset + size < all.size) JsonPrimitive((offset + size).toString()) else JsonNull)
            put("revision", "$blocksRevision")
        })
    }
    private fun follow(slug: String, follow: Boolean): Pair<HttpStatusCode, JsonObject> = when {
        slug == "sandbox" -> HttpStatusCode.BadRequest to failure("Нельзя подписаться на себя")
        authors.none { it.slug == slug } -> HttpStatusCode.NotFound to envelope(JsonNull, false)
        else -> {
            if (follow) following += slug else following -= slug
            HttpStatusCode.OK to buildJsonObject { put("followersCount", if (follow) 1 else 0); put("isFollowing", follow) }
        }
    }
    private fun connections(people: List<SandboxAuthor>, request: HttpRequestData) = HttpStatusCode.OK to buildJsonObject {
        put("totalCount", people.size)
        put("page", request.url.parameters["page"]?.toIntOrNull() ?: 1)
        put("pageSize", request.url.parameters["pageSize"]?.toIntOrNull() ?: 20)
        putJsonArray("items") { people.forEach { person -> add(buildJsonObject {
            put("userName", person.name); put("avatarUrl", SandboxBackend.BASE_URL + SandboxCity.photoUrl(person.avatar))
            put("address", address(person.slug, "/users/${person.slug}"))
        }) } }
    }
    private fun personOf(slug: String) = authors.firstOrNull { it.slug == slug } ?: leaderboard.people.firstOrNull { it.slug == slug }
    private fun leaderboard(request: HttpRequestData): Pair<HttpStatusCode, JsonObject> {
        val city = request.url.parameters["city"]
        val own = city == null || city == ownDetails["city"]
        val self = SandboxAuthor(SELF_ID, "sandbox", username, OWN_AVATAR, about).takeIf { populated && own }
        val period = request.url.parameters["period"] ?: "month"
        val nobody = !populated || city != null && city != "Минск" || period == "month" && rating == SandboxRating.NewMonth
        if (nobody) return HttpStatusCode.OK to buildJsonObject { put("items", JsonArray(emptyList())) }
        return leaderboard.answer(period, city, self) ?: (HttpStatusCode.BadRequest to failure("Неизвестный период"))
    }
    private fun postsOf(author: SandboxAuthor) = others.filter { it["authorId"]?.jsonPrimitive?.contentOrNull == author.id }
    private fun authorProfile(author: SandboxAuthor) = buildJsonObject {
        val followed = author.slug in following
        put("authorId", author.id); put("userName", author.name); put("about", author.about)
        put("avatarUrl", SandboxBackend.BASE_URL + SandboxCity.photoUrl(author.avatar)); put("checkInCount", postsOf(author).size)
        put("addedShopsCount", 0); put("addedRoastersCount", 0); put("followersCount", if (followed) 1 else 0); put("isFollowing", followed)
        put("isBlockedByViewer", author.id in blocked)
        if (author == SandboxCity.friend) putFutureProfile(3, 6, "instagram", "threads", "telegram")
        put("address", address(author.slug, "/users/${author.slug}")); put("createdAtUtc", "${today}T07:00:00Z")
    }
    /** Fields the real server does not send yet; the small contract set stays without them. */
    private fun JsonObjectBuilder.putFutureProfile(rank: Int, wantToTry: Int, vararg networks: String) {
        if (!wholeCity || !populated) return
        if (rating == SandboxRating.Ranked) put("leaderboardRank", rank)
        put("wantToTryCount", wantToTry); put("city", "Минск")
        networks.forEach { put(it, if (it == "telegram") "sandbox_coffeepeek" else "sandbox.coffeepeek") }
    }
    private fun Map<String, String>.toDetails() = JsonObject(filterValues(String::isNotEmpty).mapValues { JsonPrimitive(it.value) })
    private fun initialDetails() =
        if (wholeCity && populated) mapOf("city" to "Минск", "instagram" to "sandbox.coffeepeek") else emptyMap()
    private fun activity(slug: String, year: Int, month: Int, timeZone: String) = buildJsonObject {
        val prefix = "%04d-%02d".format(year, month)
        val author = personOf(slug)
        val dates = (author?.let(::postsOf) ?: visits).mapNotNull { it["visitedAt"]?.jsonPrimitive?.contentOrNull?.take(10) }
        // Older visits exist only as days: enough for the weekly streak without a long list of rows.
        val earlier = if (wholeCity && populated && author == null) (1L..11L).map { today.minusWeeks(it).toString() } else emptyList()
        val days = (dates + earlier).filter { it.startsWith(prefix) }
            .groupingBy { it }.eachCount().toSortedMap()
        put("year", year); put("month", month); put("timeZone", timeZone)
        put("activeDays", days.size); put("totalCheckIns", days.values.sum())
        putJsonArray("days") { days.forEach { (date, count) -> add(buildJsonObject { put("date", date); put("checkInCount", count) }) } }
    }
    private fun friendVisit() = buildJsonObject {
        put("id", FRIEND_VISIT_ID); put("shopName", SandboxCity.CAFE); put("username", FRIEND_NAME)
        put("authorId", FRIEND_ID); put("author", address(FRIEND_SLUG, "/users/$FRIEND_SLUG"))
        put("authorAvatarUrl", SandboxCity.photoUrl(SandboxCity.friend.avatar)); put("shop", address("sandbox-cafe", "/coffee-shops/sandbox-cafe"))
        put("createdAtUtc", "${today}T06:00:00Z"); put("visitedAt", "${today}T06:00:00Z")
        put("text", "Батч на Эфиопии: бергамот и мёд. Взяла второй."); put("visibility", "Public"); put("moderationState", "Approved")
        put("drinkNameRu", "Батч"); put("drinkNameEn", "Batch brew")
        put("helpfulCount", 2); put("isHelpfulByCurrentUser", false)
        putJsonObject("rating") { put("coffee", 5); put("service", 4); put("place", 5) }
        // Protected delivery shape: an owner-scoped original plus immutable feed/detail variants.
        val original = "/api/v1/check-ins/$FRIEND_VISIT_ID/photos/$FRIEND_PHOTO_ID"
        putJsonArray("photos") { add(buildJsonObject {
            put("url", original); put("sortIndex", 0)
            putJsonArray("variants") { listOf("thumb", "feed", "detail").forEach { purpose ->
                add(buildJsonObject {
                    put("purpose", purpose); put("url", "$original/variants/$purpose/1/$purpose.png")
                    put("contentType", "image/png"); put("width", 1080); put("height", 721); put("sizeBytes", 3)
                })
            } }
        }) }
    }

    private fun setHelpful(visit: JsonObject, helpful: Boolean): Pair<HttpStatusCode, JsonObject> {
        val previous = visit["isHelpfulByCurrentUser"]?.jsonPrimitive?.booleanOrNull == true
        val delta = when {
            previous == helpful -> 0
            helpful -> 1
            else -> -1
        }
        val count = ((visit["helpfulCount"]?.jsonPrimitive?.intOrNull ?: 0) + delta).coerceAtLeast(0)
        val source = when {
            visit in visits -> visits
            visit in others -> others
            else -> generatedFeed
        }
        source[source.indexOf(visit)] = JsonObject(visit + mapOf(
            "isHelpfulByCurrentUser" to JsonPrimitive(helpful), "helpfulCount" to JsonPrimitive(count)))
        return ok(buildJsonObject { put("isHelpful", helpful); put("helpfulCount", count) })
    }

    private fun isPublished(visit: JsonObject) = visit["visibility"]?.jsonPrimitive?.content == "Public" &&
        visit["moderationState"]?.jsonPrimitive?.content == "Approved"

    private fun profile() = buildJsonObject {
        put("usernameSelectionRequired", authPolicy == SandboxAuthPolicy.UsernameSelectionRequired && !usernameConfirmed)
        put("authorId", SELF_ID); put("userName", username); put("email", "sandbox@example.invalid"); put("about", about)
        put("avatarUrl", SandboxBackend.BASE_URL + SandboxCity.photoUrl(OWN_AVATAR)); put("checkInCount", visits.size)
        put("addedShopsCount", 0); put("addedRoastersCount", 0); put("followersCount", followers.size); put("isFollowing", false)
        // The place is counted within the city, so it needs one.
        if (wholeCity && populated) {
            put("wantToTryCount", wantToTry.size)
            if (!ownDetails["city"].isNullOrEmpty() && rating == SandboxRating.Ranked) put("leaderboardRank", 20)
        }
        ownDetails.toDetails().forEach { (field, value) -> put(field, value) }
        put("address", address("sandbox", "/users/sandbox")); put("createdAtUtc", "${today}T07:00:00Z")
    }
    private fun searchCard(row: JsonObject, origin: JsonObject?) = buildJsonObject {
        val keys = listOf("address", "name", "city", "addressLine", "coverPhoto", "rating", "checkInCount", "isOpen", "isVisited", "isFavorite", "tags")
        keys.forEach { key -> row[key]?.let { put(key, it) } }
        if (origin != null) row["distanceMeters"]?.let { put("distanceMeters", it) }
    }

    private fun shops(query: String?) = JsonArray(if (!populated) emptyList() else
        shopNames.keys.map(::shop).filter { query.isNullOrBlank() || it["name"].toString().contains(query, true) })
    private fun shop(slug: String) = buildJsonObject {
        val place = places.getValue(slug)
        val shopVisits = visits.filter { it["shop"]?.jsonObject?.get("slug")?.jsonPrimitive?.contentOrNull == slug }
        val publicVisits = (shopVisits + others.filter { it["shop"]?.jsonObject?.get("slug")?.jsonPrimitive?.contentOrNull == slug })
            .filter(::isPublished)
        put("address", address(slug, "/coffee-shops/$slug")); put("name", shopNames.getValue(slug))
        put("description", place.about)
        put("city", address("minsk", "/cities/minsk")); put("rating", place.rating); put("checkInCount", publicVisits.size)
        put("isOpen", place.open); put("isNew", place.new); put("isVisited", shopVisits.isNotEmpty())
        put("isFavorite", "coffee_shop:$slug" in favorites); put("coffeeWave", discoveryStore.waveFor(slug)); put("type", "CoffeeShop")
        put("addressLine", place.street); put("distanceMeters", 250)
        putJsonObject("location") { put("address", place.street); put("latitude", place.lat); put("longitude", place.lon) }
        putJsonArray("photos") { place.photos.forEach { add(photo(it)) } }; put("coverPhoto", photo(place.photos.first()))
        put("roasters", JsonArray(listOf(catalog("sandbox-roaster", SandboxCity.ROASTER))))
        if (slug != "sandbox-lab") putShopFeatures()
        // Counters above stay server aggregates; only the visible cards are filtered.
        put("checkIns", JsonArray(publicVisits.filter(::visible))); put("userCheckIns", JsonArray(shopVisits))
        putJsonObject("menu") { put("inputRevision", 0); put("currency", "BYN"); put("photos", JsonArray(listOf(photo("drink-latte.jpg")))); put("items", drinks()) }
        // UTC, as on the server: 08:00–23:00 in Minsk, and an earlier evening for the places that are always closed here.
        putJsonArray("schedules") { (1..7).forEach { day -> add(buildJsonObject { put("dayOfWeek", day); putJsonArray("intervals") { add(buildJsonObject { put("openTime", "05:00:00"); put("closeTime", if (place.open) "20:00:00" else "17:00:00") }) } }) } }
    }

    private fun JsonObjectBuilder.putShopFeatures() {
        putJsonArray("brewMethods") {
            add(catalog("espresso", "Эспрессо"))
            add(catalog("v60", "V60"))
            add(catalog("aeropress", "Аэропресс"))
        }
        putJsonArray("tags") {
            add(catalog("wifi", "Wi-Fi"))
            add(catalog("pets", "Можно с животными"))
            add(catalog("plant-milk", "Растительное молоко"))
            add(catalog("bakery", "Выпечка"))
        }
    }

    /** The roaster catalogue, a detail with its coffee shelf, or a shelf page; null for an unknown roaster. */
    private fun roaster(path: String, parameters: Parameters): Pair<HttpStatusCode, JsonObject>? {
        if (path == "/api/roasters") return ok(JsonArray(if (populated) roasters() else emptyList()))
        val slug = path.removePrefix("/api/roasters/").removeSuffix("/coffees")
        val row = roasters().firstOrNull { it["address"]!!.jsonObject["slug"]!!.jsonPrimitive.content == slug }
        if (!populated || row == null) return null
        if (!path.endsWith("/coffees")) return ok(JsonObject(row + ("coffeeShelf" to SandboxRoasterShelf.detail(slug))))
        val (status, data) = SandboxRoasterShelf.page(slug, parameters)
        return status to (data?.let(::envelope) ?: failure(status.description))
    }

    // Three synthetic roasters: full data (tags, contacts, shops with and without photos), partial data, and bare.
    private fun roasters() = listOf(
        roasterRow("sandbox-roaster", SandboxCity.ROASTER, about = "Жарим небольшими партиями по вторникам и пятницам. На пачке всегда стоит дата.", withPhotos = true,
            tags = listOf("light" to "Светлая обжарка", "decaf" to "Декаф"), shops = listOf("sandbox-cafe" to true, "sandbox-lab" to false),
            instagram = "@sandbox.roaster", site = "sandbox-roaster.example/about", location = "Минск, ул. Октябрьская, 5", products = 12),
        roasterRow("sandbox-light", SandboxCity.LIGHT_ROASTER, about = "Светлая обжарка под фильтр", withPhotos = false,
            tags = listOf("light" to "Светлая обжарка"), shops = listOf("sandbox-cafe" to true),
            instagram = null, site = "https://light.sandbox.invalid", location = null, products = 4),
        roasterRow("sandbox-decaf", SandboxCity.DECAF_ROASTER, about = null, withPhotos = false,
            tags = listOf("decaf" to "Декаф"), shops = emptyList(), instagram = null, site = null, location = null, products = 0),
    )
    private fun roasterRow(slug: String, name: String, about: String?, withPhotos: Boolean, tags: List<Pair<String, String>>,
        shops: List<Pair<String, Boolean>>, instagram: String?, site: String?, location: String?, products: Int) = buildJsonObject {
        put("address", address(slug, "/roasters/$slug")); put("name", name)
        about?.let { put("about", it) }
        put("coffeeShopsCount", shops.size); put("coffeeProductsCount", products); put("availableCoffeeProducts", products / 2)
        if (withPhotos) { put("photoUrl", SandboxBackend.BASE_URL + SandboxCity.photoUrl("roastery.jpg")); put("coverPhoto", photo("roastery.jpg")) }
        putJsonArray("tags") { tags.forEachIndexed { index, (tag, label) ->
            add(buildJsonObject { put("slug", tag); put("name", label); put("sortOrder", index + 1) })
        } }
        location?.let { putJsonObject("location") { put("address", it); put("latitude", 53.8902); put("longitude", 27.5736) } }
        if (instagram != null || site != null) putJsonObject("contact") { instagram?.let { put("instagramLink", it) }; site?.let { put("siteLink", it) } }
        put("photos", JsonArray(if (withPhotos) listOf(photo("roastery.jpg"), photo("home-brew.jpg")) else emptyList()))
        putJsonArray("shops") { shops.forEach { (shopSlug, hasPhoto) -> add(roasterShop(shopSlug, hasPhoto)) } }
    }
    // Only some shops carry a cover photo, so the app's shop-photo enrichment is exercised.
    private fun roasterShop(slug: String, withPhoto: Boolean) = buildJsonObject {
        put("address", address(slug, "/coffee-shops/$slug")); put("name", shopNames.getValue(slug))
        if (withPhoto) put("coverPhoto", photo(places.getValue(slug).photos.first()))
    }
    // Three synthetic coffees with distinct tastes/roasts/availability, so filters, offers and "similar" are exercised.
    private fun coffees() = listOf(
        coffeeRow("sandbox-ethiopia", SandboxCity.ETHIOPIA, "ET" to "Эфиопия", listOf("fruity" to "Фруктовый", "floral" to "Цветочный"), "light",
            listOf(coffeeOffer(45.0, 250, "InStock", "Кофейный прилавок", "ethiopia"), coffeeOffer(80.0, 500, "PreOrder", "Кофейный прилавок", "ethiopia-500"))),
        coffeeRow("sandbox-kenya", SandboxCity.KENYA, "KE" to "Кения", listOf("fruity" to "Фруктовый"), "light",
            listOf(coffeeOffer(52.5, 250, "OutOfStock", "Кофейный прилавок", "kenya"))),
        coffeeRow("sandbox-brazil", SandboxCity.BRAZIL, "BR" to "Бразилия", listOf("nutty" to "Ореховый"), "medium",
            listOf(coffeeOffer(38.0, 1000, "InStock", "Магазин обжарщика", "brazil"))),
    )
    private fun handleOwnership(request: HttpRequestData, input: JsonObject) =
        ownerCoffeeShelf.handle(request, input) ?: ownershipStore.handle(request, input)

    private fun shelfCoffeeName(slug: String, grams: Int): String? {
        if (!populated || grams <= 0) return null
        return coffees().firstOrNull { row ->
            row.getValue("address").jsonObject.getValue("slug").jsonPrimitive.content == slug &&
                row.getValue("offers").jsonArray.any { offer ->
                    offer.jsonObject.getValue("weightGrams").jsonPrimitive.intOrNull == grams
                }
        }?.getValue("name")?.jsonPrimitive?.content
    }
    private fun coffeeOffer(price: Double, grams: Int, availability: String, seller: String, key: String) = buildJsonObject {
        put("price", price); put("currency", "BYN"); put("weightGrams", grams); put("offerKey", key)
        put("availability", availability); put("sellerName", seller); put("sourceUrl", "https://seller.sandbox.invalid/$key")
        put("grind", "Beans"); put("availabilityScope", "Seller"); put("checkedAtUtc", "${today}T06:00:00Z")
    }
    private fun coffeeRow(slug: String, name: String, country: Pair<String, String>, tastes: List<Pair<String, String>>, roast: String, offers: List<JsonObject>) = buildJsonObject {
        put("address", address(slug, "/coffees/$slug")); put("name", name)
        putJsonObject("roaster") { put("name", SandboxCity.ROASTER); put("address", address("sandbox-roaster", "/roasters/sandbox-roaster")) }
        val pack = mediaPhoto("coffee-$slug")
        put("coverPhoto", pack); put("photos", JsonArray(listOf(pack))); put("description", COFFEE_ABOUT.getValue(slug))
        putJsonArray("countries") { add(buildJsonObject { put("code", country.first); put("nameRu", country.second) }) }
        putJsonObject("classification") { putJsonArray("tasteGroups") { tastes.forEach { add(it.first) } }; put("roastLevel", roast) }
        put("offers", JsonArray(offers)); put("productKind", "Coffee"); put("productForm", "Beans")
        putJsonArray("tasteDescriptors") { tastes.forEach { add(it.second) } }; put("catalogCheckedAtUtc", "${today}T06:00:00Z")
    }
    private fun coffeeMatches(row: JsonObject, query: String, filters: JsonObject): Boolean {
        val name = row["name"]!!.jsonPrimitive.content
        val classification = row["classification"]!!.jsonObject
        fun selected(code: String) = (filters[code] as? JsonArray).orEmpty().map { it.jsonPrimitive.content }
        val tastes = classification["tasteGroups"]!!.jsonArray.map { it.jsonPrimitive.content }
        val roast = classification["roastLevel"]!!.jsonPrimitive.content
        val inStock = row["offers"]!!.jsonArray.any { it.jsonObject["availability"]?.jsonPrimitive?.content == "InStock" }
        return (query.isBlank() || name.contains(query, true)) &&
            (selected("taste").isEmpty() || selected("taste").any { it in tastes }) &&
            (selected("roast").isEmpty() || roast in selected("roast")) &&
            (filters["availableOnly"]?.jsonPrimitive?.booleanOrNull != true || inStock)
    }
    private fun coffeeFilterGroups() = JsonArray(listOf(
        buildJsonObject { put("code", "taste"); put("name", "Вкус"); putJsonArray("values") {
            add(buildJsonObject { put("code", "fruity"); put("name", "Фруктовый"); put("sortOrder", 1) })
            add(buildJsonObject { put("code", "floral"); put("name", "Цветочный"); put("sortOrder", 2) })
            add(buildJsonObject { put("code", "nutty"); put("name", "Ореховый"); put("sortOrder", 3) })
        } },
        buildJsonObject { put("code", "roast"); put("name", "Обжарка"); putJsonArray("values") {
            add(buildJsonObject { put("code", "light"); put("name", "Светлая"); put("sortOrder", 1) })
            add(buildJsonObject { put("code", "medium"); put("name", "Средняя"); put("sortOrder", 2) })
        } },
    ))
    private fun collectionFavorites() = collectionPlaces(favorites)

    private fun collectionAvailable(): JsonArray {
        val shops = shopNames.keys.map { "coffee_shop:$it" }
        val discovery = (1..SandboxDiscoveryBackend.EXTRA_SHOPS).map { "coffee_shop:discovery-$it" }
        val roasters = roasters().mapNotNull { value ->
            (value["address"] as? JsonObject)?.get("slug")?.jsonPrimitive?.contentOrNull?.let { "roaster:$it" }
        }
        return collectionPlaces((favorites + shops + discovery + roasters).distinct())
    }

    private fun collectionPlaces(keys: Iterable<String>) = JsonArray(keys.map { key ->
        val row = favoriteRow(key)
        val kind = row["kind"]?.jsonPrimitive?.content
        val slug = (row["address"] as? JsonObject)?.get("slug")?.jsonPrimitive?.content
        val details = if (kind == "coffee_shop" && slug in shopNames) shop(slug!!)
            else roasters().firstOrNull { (it["address"] as? JsonObject)?.get("slug")?.jsonPrimitive?.content == slug }
        buildJsonObject {
            row.forEach { (key, item) -> put(key, item) }
            val location = details?.get("location") as? JsonObject
            location?.get("address")?.let { put("streetAddress", it) }
            if (kind == "coffee_shop") {
                details?.get("rating")?.let { put("rating", it) }
                details?.get("checkInCount")?.let { put("checkInCount", it) }
            }
        }
    })

    private fun favoriteRows() = JsonArray(favorites.map(::favoriteRow))

    private fun favoriteRow(key: String): JsonObject {
        val (kind, slug) = key.split(':', limit = 2)
        return buildJsonObject {
            put("kind", kind); put("createdAtUtc", "${today}T07:00:00Z"); put("name", when (kind) {
                "coffee_shop" -> shopNames[slug] ?: discoveryStore.nameOf(slug) ?: SandboxCity.CAFE
                "roaster" -> roasters().firstOrNull { it["address"]!!.jsonObject["slug"]!!.jsonPrimitive.content == slug }?.get("name")?.jsonPrimitive?.content ?: SandboxCity.ROASTER
                else -> "Капучино"
            }); put("coverPhoto", photo(favoritePhoto(kind, slug)))
            if (kind == "drink") putJsonObject("drink") { put("slug", slug) }
            else put("address", address(slug, if (kind == "roaster") "/roasters/$slug" else "/coffee-shops/$slug"))
        }
    }
    private fun favoritePhoto(kind: String, slug: String) = when (kind) {
        "coffee_shop" -> places[slug]?.photos?.first() ?: "cafe-hall.jpg"
        "roaster" -> "roastery.jpg"
        else -> "drink-cappuccino.jpg"
    }
    private fun visit(id: String, shopSlug: String, input: JsonObject) = buildJsonObject {
        input.forEach { (key, value) -> if (key != "drinkPhoto") put(key, value) }
        put("id", id); put("shop", address(shopSlug, "/coffee-shops/$shopSlug")); put("shopName", shopNames.getValue(shopSlug))
        put("author", address("sandbox", "/users/sandbox")); put("username", username)
        put("createdAtUtc", "${today}T07:00:00Z"); put("visitedAt", input["visitedAt"] ?: JsonPrimitive("${today}T07:00:00Z"))
        val visibility = input["visibility"]?.jsonPrimitive?.content ?: "Private"
        put("visibility", visibility); put("moderationState", if (visibility == "Public") "Pending" else "NotSubmitted")
        putJsonArray("photos") { (input["photos"] as? JsonArray).orEmpty().forEach { value ->
            val original = value.jsonObject
            val key = original["storageKey"]?.jsonPrimitive?.content ?: return@forEach
            add(JsonObject(original + mapOf("id" to JsonPrimitive(key), "url" to JsonPrimitive("/media/$key"))))
        } }
    }
    private fun drinks() = JsonArray(listOf(Triple("cappuccino", "Капучино" to "Cappuccino", 8), Triple("espresso", "Эспрессо" to "Espresso", 5),
        Triple("flat-white", "Флэт уайт" to "Flat white", 9), Triple("filter", "Фильтр-кофе" to "Filter coffee", 10)).map { (slug, name, price) ->
        buildJsonObject { put("slug", slug); put("nameRu", name.first); put("nameEn", name.second); put("category", "Coffee"); put("price", price) }
    })
    private fun checkInDrinks() = buildJsonArray {
        val options = listOf(
            Triple("espresso", "Эспрессо", "Espresso"),
            Triple("americano", "Американо", "Americano"),
            Triple("cappuccino", "Капучино", "Cappuccino"),
            Triple("flat-white", "Флэт уайт", "Flat white"),
            Triple("filter", "Фильтр-кофе", "Filter coffee"),
            Triple("espresso-tonic", "Эспрессо-тоник", "Espresso tonic"),
            Triple("hot-chocolate", "Горячий шоколад", "Hot chocolate"),
            Triple("tea", "Чай", "Tea"),
        )
        options.forEach { (slug, nameRu, nameEn) ->
            add(buildJsonObject { put("slug", slug); put("nameRu", nameRu); put("nameEn", nameEn) })
        }
    }
    private fun photo(file: String) = mediaPhoto("photo/$file")
    private fun mediaPhoto(path: String) = buildJsonObject { put("id", path.substringAfterLast('/')); put("url", "/media/$path"); put("fullUrl", "${SandboxBackend.BASE_URL}/media/$path") }
    private fun catalog(slug: String, name: String) = buildJsonObject { put("slug", slug); put("name", name); put("address", address(slug, "/catalog/$slug")) }
    private fun city(slug: String, name: String) = buildJsonObject {
        put("address", address(slug, "/cities/$slug")); put("name", name)
    }

    private fun appVersion(): Pair<HttpStatusCode, JsonObject> {
        val url = "https://sandbox.coffeepeek.invalid/downloads/coffeepeek.apk"
        fun policy(version: Long, minimum: Long) = ok(buildJsonObject { put("versionCode", version); put("minVersionCode", minimum); put("url", url) })
        return when (updatePolicy) {
            SandboxUpdatePolicy.UpToDate -> policy(1, 0)
            SandboxUpdatePolicy.Available -> policy(999_999_999, 0)
            SandboxUpdatePolicy.Required -> policy(999_999_999, 999_999_999)
            SandboxUpdatePolicy.Failure -> HttpStatusCode.ServiceUnavailable to envelope(JsonNull, false)
        }
    }

    private fun address(slug: String, path: String) = buildJsonObject {
        put("slug", slug); put("canonicalPath", path); put("revision", 0); put("isAlias", false)
    }
    private fun page(items: JsonArray) = buildJsonObject { put("items", items); put("totalCount", items.size); put("currentPage", 1); put("totalPages", 1) }
    // Sign-in, registration and password recovery. Only the e-mail/password path exists: OAuth is blocked like every external service.
    private fun authRoute(path: String, method: HttpMethod, input: JsonObject): Pair<HttpStatusCode, JsonObject>? = when {
        path == "/api/tokens/native" -> nativeTokens(method, input)
        path.startsWith("/api/tokens/") -> HttpStatusCode.ServiceUnavailable to failure("OAuth is disabled in offline Sandbox")
        (path == "/api/users" || path == "/api/users/native") && method == HttpMethod.Post ->
            if (authPolicy == SandboxAuthPolicy.RegistrationFailure) HttpStatusCode.BadRequest to failure("Registration rejected") else issueNativeTokens()
        path == "/api/users/exists" && method == HttpMethod.Get -> ok(JsonPrimitive(authPolicy == SandboxAuthPolicy.EmailTaken))
        path == "/api/users/password/forgot" && method == HttpMethod.Post ->
            if (authPolicy == SandboxAuthPolicy.RecoveryFailure) HttpStatusCode.InternalServerError to failure("Recovery unavailable") else ok(JsonNull)
        else -> null
    }

    private fun nativeTokens(method: HttpMethod, input: JsonObject): Pair<HttpStatusCode, JsonObject>? {
        val refresh = (input["refreshToken"] as? JsonPrimitive)?.contentOrNull
        return when (method) {
            HttpMethod.Post -> if (authPolicy == SandboxAuthPolicy.WrongPassword) {
                HttpStatusCode.Unauthorized to failure("Invalid credentials")
            } else issueNativeTokens()
            HttpMethod.Put -> if (refresh != null && (nativeRefreshTokens.remove(refresh) || refresh == "sandbox-local-only")) issueNativeTokens()
                else HttpStatusCode.Unauthorized to failure("Refresh rejected")
            HttpMethod.Delete -> {
                refresh?.let(nativeRefreshTokens::remove)
                HttpStatusCode.NoContent to envelope(JsonNull)
            }
            else -> null
        }
    }

    private fun issueNativeTokens(): Pair<HttpStatusCode, JsonObject> {
        val refresh = UUID.randomUUID().toString().also { nativeRefreshTokens += it }
        return ok(buildJsonObject {
            put("accessToken", accessToken())
            put("refreshToken", refresh)
            put("accessTokenExpiresAt", "2100-01-01T00:00:00Z")
            put("refreshTokenExpiresAt", "2100-01-02T00:00:00Z")
        })
    }

    // A JWT whose subject is the Sandbox account, so the real session code derives the same user id as the local session.
    private fun accessToken(): String {
        val encoder = java.util.Base64.getUrlEncoder().withoutPadding()
        fun part(json: String) = encoder.encodeToString(json.toByteArray())
        val payload = buildJsonObject {
            put("sub", "11111111-1111-4111-8111-111111111111"); put("exp", 4102444800); put("name", username)
        }
        return "${part("""{"alg":"none"}""")}.${part(payload.toString())}.sandbox"
    }

    private fun selectUsername(input: JsonObject): Pair<HttpStatusCode, JsonObject> {
        val requested = input["username"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (!com.coffeepeek.feature.auth.domain.isValidSelectedUsername(requested))
            return HttpStatusCode.BadRequest to failure("Invalid username")
        if (requested.equals("taken", ignoreCase = true) || authors.any { it.name.equals(requested, ignoreCase = true) }) return HttpStatusCode.Conflict to failure("Username already exists.")
        username = requested
        usernameConfirmed = true
        return ok(buildJsonObject { put("username", username); put("usernameSelectionRequired", false)
            put("address", address("sandbox", "/users/sandbox")) })
    }

    private fun envelope(data: JsonElement, success: Boolean = true) = buildJsonObject { put("isSuccess", success); put("data", data) }
    private fun failure(message: String) = buildJsonObject { put("isSuccess", false); put("data", JsonNull); put("message", message) }
    private fun ok(data: JsonElement) = HttpStatusCode.OK to envelope(data)
}
