package com.coffeepeek.admin.sandbox.backend

import kotlinx.serialization.json.*
import java.time.LocalDate

/** A fictional café at a real Minsk street, so the bundled map and the shop card agree. */
internal data class SandboxPlace(
    val slug: String, val name: String, val street: String, val lat: Double, val lon: Double, val about: String,
    val photos: List<String>, val rating: Double = 4.5, val wave: Int = 3, val type: String = "CoffeeBar",
    val open: Boolean = true, val new: Boolean = false, val roasters: Set<String> = setOf("sandbox-roaster"),
)

internal data class SandboxAuthor(val id: String, val slug: String, val name: String, val avatar: String, val about: String)

/**
 * The names, photos and people that Sandbox shows. All of them are invented; photos are listed in `src/sandbox/assets/README.md`.
 * [core] and the friend are always served. [places], [authors] and the posts fill the installed app only: contract tests keep the small set.
 */
internal object SandboxCity {
    const val CAFE = "Зерно и двор"
    const val LAB = "Лаборатория вкуса"
    const val BAR = "Вторая чашка"
    const val ROASTER = "Северный обжиг"
    const val LIGHT_ROASTER = "Светлая сторона"
    const val DECAF_ROASTER = "Спокойной ночи"
    const val ETHIOPIA = "Эфиопия Гуджи"
    const val KENYA = "Кения Ньери"
    const val BRAZIL = "Бразилия Серрадо"

    fun photoUrl(file: String) = "/media/photo/$file"

    val core = listOf(
        SandboxPlace("sandbox-cafe", CAFE, "ул. Карла Маркса, 14", 53.8993, 27.5606,
            "Кофейня во дворе с большой барной стойкой. Каждую неделю новое зерно на фильтр, по утрам свежие круассаны.",
            listOf("cafe-bar.jpg", "drink-cappuccino.jpg", "cafe-plants.jpg"), wave = 2),
        SandboxPlace("sandbox-lab", LAB, "ул. Раковская, 21", 53.9050, 27.5477,
            "Маленький бар для тех, кто любит сравнивать: каппинги по субботам и шесть сортов на воронке.",
            listOf("cafe-counter.jpg", "drink-v60.jpg"), type = "Specialty", open = false, new = true),
    )

    val places = core + listOf(
        SandboxPlace("tihaya-gavan", "Тихая гавань", "ул. Старовиленская, 4", 53.9092, 27.5559,
            "Светлый зал у воды, тёплый хлеб и спокойная музыка.", listOf("cafe-sun.jpg", "drink-flat-white.jpg"), 4.8),
        SandboxPlace("krasnyj-stul", "Красный стул", "пр-т Независимости, 44", 53.9095, 27.5764,
            "Высокие окна, картины местных художников и витрина с выпечкой.", listOf("cafe-gallery.jpg", "drink-latte.jpg"), 4.7, 2, "Cafe"),
        SandboxPlace("vtoraya-chashka", BAR, "ул. Октябрьская, 19", 53.8902, 27.5736,
            "Бар в старом цеху: винил, кирпич и эспрессо на смеси недели.", listOf("cafe-loft.jpg", "drink-latte.jpg"), 4.6),
        SandboxPlace("moh", "Мох", "ул. Красная, 11", 53.9138, 27.5771,
            "Живая стена, кожаные диваны и какао на овсяном молоке.", listOf("cafe-green-wall.jpg", "drink-cappuccino.jpg"), 4.9, new = true),
        SandboxPlace("utro", "Утро", "ул. Киселёва, 17", 53.9131, 27.5679,
            "Открываемся в семь. Завтраки до обеда и батч без очереди.", listOf("cafe-hall.jpg", "drink-filter.jpg"), 4.3, 2, "Cafe"),
        SandboxPlace("stupeni", "Ступени", "ул. Зыбицкая, 6", 53.9055, 27.5602,
            "Двенадцать мест, один бариста и фильтр, который меняется каждый день.", listOf("cafe-wood.jpg", "drink-v60.jpg"), 4.7, type = "Specialty"),
        SandboxPlace("polka", "Полка", "ул. Интернациональная, 25", 53.9028, 27.5565,
            "Кофе и книги: одну можно забрать домой, если оставить свою.", listOf("cafe-plants.jpg", "drink-flat-white.jpg"), 4.4, 2, open = false),
        SandboxPlace("sloboda", "Слобода", "ул. Романовская Слобода, 12", 53.9039, 27.5437,
            "Соседская кофейня: здесь помнят, какой кофе вы пьёте.", listOf("cafe-counter.jpg", "drink-cappuccino.jpg"), 4.2, 2),
        SandboxPlace("svet-v-okne", "Свет в окне", "ул. Куйбышева, 45", 53.9189, 27.5747,
            "Бар при обжарке: видно, как жарят зерно, которое сейчас в чашке.", listOf("cafe-sun.jpg", "roastery.jpg"), 4.8, type = "Specialty"),
        SandboxPlace("polustanok", "Полустанок", "ул. Свердлова, 22", 53.8932, 27.5549,
            "Последний хороший капучино перед поездом.", listOf("cafe-wood.jpg", "drink-latte.jpg"), 4.1, 1, "Cafe"),
    )

    val friend = SandboxAuthor(SandboxApplicationBackend.FRIEND_ID, SandboxApplicationBackend.FRIEND_SLUG,
        SandboxApplicationBackend.FRIEND_NAME, "avatar-v60.webp", "Хожу за фильтром по всему городу и записываю, где вкусно.")
    val authors = listOf(friend,
        SandboxAuthor("sandbox-author-kostya", "kostya-moka", "kostya.moka", "avatar-moka.webp", "Дома мока, в городе эспрессо."),
        SandboxAuthor("sandbox-author-mila", "mila-foam", "mila.foam", "avatar-cappuccino.webp", "Ищу лучший капучино Минска."),
        SandboxAuthor("sandbox-author-tim", "tim-cezve", "tim_cezve", "avatar-cezve.webp", "Джезва, специи и никакой спешки."))

    private class Visit(val author: Int, val slug: String, val daysAgo: Long, val hour: Int, val drink: Pair<String, String>,
        val photos: List<String>, val likes: Int, val text: String, val score: Int = 5)

    private val filter = "Фильтр" to "Filter"
    private val cappuccino = "Капучино" to "Cappuccino"
    private val flatWhite = "Флэт уайт" to "Flat white"

    private val visits = listOf(
        Visit(2, "moh", 0, 5, cappuccino, listOf("drink-cappuccino.jpg", "cafe-green-wall.jpg"), 14,
            "Нашла идеальный капучино: плотная пенка, сладкое молоко, и сердечко не поплыло до последнего глотка."),
        Visit(1, "stupeni", 0, 4, filter, listOf("drink-v60.jpg"), 9, "Кения на воронке: чёрная смородина и томат. Попросите сварить послабее."),
        Visit(3, "tihaya-gavan", 1, 16, flatWhite, listOf("cafe-sun.jpg", "drink-flat-white.jpg"), 21,
            "После обеда сюда заходит солнце. Лучшее место у стены, розетка есть."),
        Visit(0, "svet-v-okne", 1, 12, filter, listOf("roastery.jpg"), 17, "Попали на обжарку. Пахнет хлебом и карамелью, дали попробовать зерно прямо из барабана."),
        Visit(2, "krasnyj-stul", 2, 9, cappuccino, listOf("cafe-gallery.jpg"), 8, "Миндальный круассан и капучино. В выходные лучше прийти до десяти.", 4),
        Visit(1, "sandbox-cafe", 2, 8, "Эспрессо" to "Espresso", listOf("cafe-bar.jpg"), 6, "Эспрессо на Бразилии: орех, какао, без кислинки. Бариста рассказал, как подобрать помол для моки.", 4),
        Visit(3, "vtoraya-chashka", 3, 17, "Латте" to "Latte", listOf("drink-latte.jpg", "cafe-loft.jpg"), 11, "Винил, кирпич и латте в стакане. Вечером приглушают свет, работать уже темно."),
        Visit(0, "utro", 4, 6, "Батч" to "Batch brew", listOf("drink-filter.jpg"), 5, "Семь утра, батч уже готов. Спасибо!"),
        Visit(2, "polka", 5, 13, flatWhite, listOf("drink-flat-white.jpg"), 7, "Забрала домой Короткевича, оставила детектив. Кофе ровный, без сюрпризов.", 4),
        Visit(1, "polustanok", 6, 7, cappuccino, emptyList(), 3, "За десять минут до поезда успели. Больше ничего и не нужно.", 4),
        Visit(3, "sloboda", 8, 10, "Американо" to "Americano", listOf("cafe-counter.jpg"), 4, "Со второго раза вспомнили, что я без сахара."),
    )

    /** What the signed-in tester has drunk before today, oldest last. */
    private val ownVisits = listOf(
        Visit(0, "tihaya-gavan", 2, 9, flatWhite, listOf("drink-flat-white.jpg"), 3, "Флэт уайт с видом на реку."),
        Visit(0, "stupeni", 5, 15, filter, listOf("drink-v60.jpg"), 0, "Гуджи на воронке, жасмин и персик."),
        Visit(0, "sandbox-cafe", 8, 8, cappuccino, listOf("drink-cappuccino.jpg"), 1, "Капучино с собой и круассан."),
        Visit(0, "krasnyj-stul", 12, 12, "Латте" to "Latte", listOf("cafe-gallery.jpg"), 0, "Встреча у окна, просидели два часа.", 4),
        Visit(0, "vtoraya-chashka", 19, 18, filter, emptyList(), 0, "Зашли на пластинку, остались на фильтр."),
    )

    fun posts(today: LocalDate): List<JsonObject> = visits.mapIndexed { index, visit -> row("sandbox-city-$index", authors[visit.author], visit, today) }

    fun ownVisits(today: LocalDate, self: SandboxAuthor): List<JsonObject> =
        ownVisits.mapIndexed { index, visit -> row("sandbox-own-$index", self, visit, today) }

    private fun row(id: String, author: SandboxAuthor, visit: Visit, today: LocalDate) = buildJsonObject {
        val time = "${today.minusDays(visit.daysAgo)}T${visit.hour.toString().padStart(2, '0')}:${id.length + visit.likes}:00Z"
        put("id", id); put("shopName", places.first { it.slug == visit.slug }.name); put("shop", address(visit.slug, "/coffee-shops/${visit.slug}"))
        put("username", author.name); put("authorId", author.id); put("author", address(author.slug, "/users/${author.slug}"))
        put("authorAvatarUrl", photoUrl(author.avatar))
        put("createdAtUtc", time); put("visitedAt", time); put("text", visit.text); put("note", visit.text)
        put("visibility", "Public"); put("moderationState", "Approved")
        put("drinkNameRu", visit.drink.first); put("drinkNameEn", visit.drink.second)
        put("helpfulCount", visit.likes); put("isHelpfulByCurrentUser", false)
        putJsonObject("rating") { put("coffee", visit.score); put("service", 5); put("place", visit.score) }
        putJsonArray("photos") { visit.photos.forEachIndexed { index, file ->
            add(buildJsonObject { put("url", photoUrl(file)); put("sortIndex", index) })
        } }
    }

    private fun address(slug: String, path: String) = buildJsonObject {
        put("slug", slug); put("canonicalPath", path); put("revision", 0); put("isAlias", false)
    }
}
