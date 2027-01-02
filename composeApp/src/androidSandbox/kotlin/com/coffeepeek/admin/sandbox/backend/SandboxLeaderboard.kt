package com.coffeepeek.admin.sandbox.backend

import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.*

/** On the first days of a month nobody has a place yet, as the real server answers then. */
internal enum class SandboxRating { Ranked, NewMonth }

/** An invented leaderboard: the city list contains the account (20th this month), the list of all cities ends before it. */
internal class SandboxLeaderboard(private val authors: List<SandboxAuthor>, private val address: (slug: String, path: String) -> JsonObject) {
    private val drinks = listOf("latte", "raf", "filter", "moka", "cortado", "batch", "espresso", "cacao", "aeropress", "tonic")
    private val names = listOf("lev", "zoya", "yan", "nika", "pasha", "ulya", "gleb", "tasya", "roma", "vera", "misha")
    private val avatars = listOf("avatar-v60.webp", "avatar-moka.webp", "avatar-cappuccino.webp", "avatar-cezve.webp")
    val people: List<SandboxAuthor> = names.flatMapIndexed { row, name -> drinks.mapIndexed { column, drink ->
        SandboxAuthor("sandbox-rating-$row-$column", "$drink-$name", "$drink.$name", avatars[(row + column) % avatars.size], "Кофе и длинные прогулки.")
    } }

    fun answer(period: String, city: String?, self: SandboxAuthor?): Pair<HttpStatusCode, JsonObject>? {
        val myPlace = when (period) { "week" -> 2; "month" -> 20; "all" -> 41; else -> return null }
        val inCity = city != null
        val size = if (!inCity) 100 else if (period == "week") 9 else 60
        val others = (people.take(2) + authors.take(1) + people.drop(2)).take(size)
        val rows = if (self != null && inCity) others.toMutableList().apply { add(myPlace - 1, self) } else others
        // Seventh and eighth share one place, and the ninth keeps its own.
        fun actions(index: Int) = 3 + (rows.size - if (index == 7) 6 else index) * (if (period == "all") 4 else 1)
        val items = rows.mapIndexed { index, person -> row(if (index == 7) 7 else index + 1, person, actions(index)) }
        val me = self?.let { if (inCity) items[myPlace - 1] else row(128, it, 1) }
        return HttpStatusCode.OK to buildJsonObject {
            put("period", period); put("startsAtUtc", JsonNull); put("endsAtUtc", JsonNull); put("totalCount", if (inCity) rows.size else 140)
            put("items", JsonArray(items)); put("me", me ?: JsonNull)
        }
    }

    private fun row(rank: Int, person: SandboxAuthor, actions: Int) = buildJsonObject {
        put("rank", rank); put("userName", person.name)
        // Every seventh person has no photo.
        put("avatarUrl", if (rank % 7 == 0) JsonNull else JsonPrimitive(SandboxBackend.BASE_URL + SandboxCity.photoUrl(person.avatar)))
        put("address", address(person.slug, "/users/${person.slug}"))
        put("actions", actions); put("checkIns", actions); put("additions", 0); put("edits", 0)
    }
}
