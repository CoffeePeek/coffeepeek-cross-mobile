package com.coffeepeek.admin.sandbox.backend

import com.coffeepeek.feature.contributions.data.repository.createContributionsRepository
import com.coffeepeek.feature.contributions.domain.model.ChangeDraft
import com.coffeepeek.feature.contributions.domain.model.ShelfDelta
import com.coffeepeek.feature.contributions.domain.model.ShelfPatch
import com.coffeepeek.feature.contributions.domain.model.ModerationStatus
import com.coffeepeek.admin.di.ownership.packPage
import com.coffeepeek.feature.coffee.data.repository.createCoffeeRepository
import com.coffeepeek.feature.coffee.impl.createCoffeePicker
import com.coffeepeek.feature.ownership.data.repository.createBusinessOwnershipRepository
import com.coffeepeek.feature.ownership.data.repository.createBusinessPhotoUploader
import com.coffeepeek.feature.ownership.domain.model.*
import io.ktor.client.call.body
import io.ktor.client.plugins.ResponseException
import io.ktor.client.request.*
import io.ktor.http.*
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.*
import kotlin.test.*

class SandboxOwnerCoffeeShelfTest {
    @Test fun moderatedProposalDoesNotPublishAndCannotSurviveOwnerChanges() = runTest {
        withShelfBackend {
            val guest = com.coffeepeek.feature.shop.data.repository.createShopDetailsRepository(gateway, "https://example.com/") { 0 }
            val client = createContributionsRepository(gateway, uploader) { 0 }
            val visible = guest.getCoffeeShelf("sandbox-cafe").getOrThrow()
            val draft = ChangeDraft.CoffeeShelf("sandbox-cafe", ShelfPatch(visible.version, listOf(ShelfDelta("sandbox-kenya", 250, true))))
            val pending = client.submitChange(draft).getOrThrow()
            assertEquals(ModerationStatus.Pending, pending.status)
            assertEquals(draft.patch, pending.payload.coffeeShelf)
            assertEquals(visible, guest.getCoffeeShelf("sandbox-cafe").getOrThrow())
            replace(shelf().revision, pack("sandbox-kenya", 250, true))
            assertTrue(client.submitChange(draft).isFailure)
        }
    }

    @Test fun onlyAvailableBranchPacksArePublicAndRemovingOneRefreshesTheGuestShelf() = runTest {
        withShelfBackend {
            val guest = com.coffeepeek.feature.shop.data.repository.createShopDetailsRepository(gateway, "https://example.com/") { 0 }
            val saved = replace(shelf().revision, pack("sandbox-kenya", 250, true))
            val visible = guest.getCoffeeShelf("sandbox-cafe").getOrThrow()
            assertEquals("sandbox-kenya", visible.coffees.single().slug)
            assertEquals(listOf(250), visible.coffees.single().grams)
            replace(saved.revision, pack("sandbox-kenya", 250, false))
            val hidden = guest.getCoffeeShelf("sandbox-cafe").getOrThrow()
            assertTrue(hidden.coffees.isEmpty())
            assertNotEquals(visible.version, hidden.version)
        }
    }

    @Test fun productionPickerAndOwnerClientCanStockAnOfflinePackAndDetectProfileChanges() = runTest {
        withShelfBackend {
            val picker = createCoffeePicker(createCoffeeRepository(gateway))
            val account = object : OwnershipAccount {
                override fun current() = "sandbox"
                override fun observe() = kotlinx.coroutines.flow.flowOf(current())
            }
            val photos = createBusinessPhotoUploader(gateway, uploader, account)
            val client = createBusinessOwnershipRepository(gateway, photos, account, picker::packPage).shelf
            val shop = SandboxOwnershipBackend.SHOP
            val original = client.read(shop).getOrThrow()
            val pack = client.search("Кения", 1).getOrThrow().items.single { it.slug == "sandbox-kenya" }
            assertEquals(250, pack.weight)
            val saved = client.replace(shop, original.copy(items = listOf(pack))).getOrThrow()
            assertTrue(saved.items.single().available)
            assertEquals(saved, client.read(shop).getOrThrow())
            val stale = client.replace(shop, original).exceptionOrNull() as OwnershipFailure
            assertEquals(OwnershipProblem.Conflict, stale.problem)
        }
    }


    @Test fun outOfStockOnlinePackCanBeAddedToggledAndClearedWithoutChangingCatalog() = runTest {
        withShelfBackend {
            val catalogPath = "/api/v1/coffees/sandbox-kenya"
            val catalog = gateway.get(catalogPath).body<JsonObject>()
            val initial = shelf()
            assertTrue(initial.items.isEmpty())
            val before = initial.revision
            val added = replace(before, pack("sandbox-kenya", 250, true))
            assertEquals(before + 1, added.revision)
            assertEquals(SandboxCity.KENYA, added.items.single().jsonObject["coffeeName"]?.jsonPrimitive?.content)
            val toggled = replace(added.revision, pack("sandbox-kenya", 250, false))
            assertFalse(toggled.items.single().jsonObject.getValue("isAvailable").jsonPrimitive.boolean)
            assertEquals(toggled, replace(toggled.revision, pack("sandbox-kenya", 250, false)))
            val cleared = replace(toggled.revision)
            assertTrue(cleared.items.isEmpty())
            assertEquals(cleared, shelf())
            assertEquals(catalog, gateway.get(catalogPath).body<JsonObject>())
        }
    }

    @Test fun shelfRejectsMissingStaleMalformedDuplicateAndUnknownWeights() = runTest {
        withShelfBackend {
            val before = shelf()
            assertEquals(428, rejected { replace(null) }.value)
            assertEquals(HttpStatusCode.BadRequest, rejected { writeShelf("not-a-revision", emptyList()) })
            val ethiopia = pack("sandbox-ethiopia", 250, true)
            assertEquals(HttpStatusCode.BadRequest, rejected { replace(before.revision, ethiopia, ethiopia) })
            assertEquals(HttpStatusCode.BadRequest, rejected { replace(before.revision, pack("sandbox-ethiopia", 200, true)) })
            assertEquals(HttpStatusCode.BadRequest, rejected { replace(before.revision, pack("unknown", 250, true)) })
            assertEquals(before, shelf())
            val current = replace(before.revision, ethiopia)
            assertEquals(HttpStatusCode.Conflict, rejected { replace(before.revision, ethiopia) })
            assertEquals(current, shelf())
        }
    }

    @Test fun shelfRejectsOtherAccountsAndNeverLeaksThePriorOwnersDraft() = runTest {
        var account: String? = "sandbox"
        withShelfBackend({ account }) {
            val before = shelf()
            val saved = replace(before.revision, pack("sandbox-ethiopia", 500, true))
            account = null
            assertEquals(HttpStatusCode.Unauthorized, rejected { shelf() })
            account = "other-fixture"
            assertEquals(HttpStatusCode.NotFound, rejected { shelf() })
            assertEquals(HttpStatusCode.NotFound, rejected { replace(saved.revision) })
            account = "sandbox"
            val unknownShop = shelfPath.replace(SandboxOwnershipBackend.SHOP, SandboxOwnershipBackend.ROASTER)
            assertEquals(HttpStatusCode.NotFound, rejected { gateway.get(unknownShop) })
            assertEquals(saved, shelf())
        }
    }
}

private val shelfPath = "/api/owner/coffee-shops/${SandboxOwnershipBackend.SHOP}/coffee-shelf"
private val JsonObject.revision: Long get() = getValue("revision").jsonPrimitive.long
private val JsonObject.items: JsonArray get() = getValue("items").jsonArray

private suspend fun SandboxBackend.shelf() = gateway.get(shelfPath).body<JsonObject>().getValue("data").jsonObject

private suspend fun SandboxBackend.replace(revision: Long?, vararg items: JsonObject): JsonObject =
    writeShelf(revision?.let { "\"$it\"" }, items.toList())

private suspend fun SandboxBackend.writeShelf(ifMatch: String?, items: List<JsonObject>): JsonObject =
    gateway.put(shelfPath) {
        if (ifMatch != null) header(HttpHeaders.IfMatch, ifMatch)
        contentType(ContentType.Application.Json)
        setBody(buildJsonObject { put("items", JsonArray(items)) })
    }.body<JsonObject>().getValue("data").jsonObject

private fun pack(slug: String, grams: Int, available: Boolean) = buildJsonObject {
    put("coffeeSlug", slug)
    put("weightGrams", grams)
    put("isAvailable", available)
}

private suspend inline fun rejected(action: () -> Unit): HttpStatusCode =
    assertFailsWith<ResponseException> { action() }.response.status

private suspend fun withShelfBackend(account: () -> String? = { "sandbox" }, block: suspend SandboxBackend.() -> Unit) {
    val backend = SandboxBackend(byteArrayOf(1), shelfAccount = account)
    try { backend.block() } finally {
        backend.gateway.close()
        backend.uploader.close()
    }
}
