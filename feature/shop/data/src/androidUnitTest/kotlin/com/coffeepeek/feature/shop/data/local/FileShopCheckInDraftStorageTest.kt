package com.coffeepeek.feature.shop.data.local

import com.coffeepeek.feature.shop.domain.model.ShopCheckInCreateInput
import com.coffeepeek.feature.shop.domain.model.ShopCheckInPhoto
import com.coffeepeek.feature.shop.domain.model.ShopRating
import com.coffeepeek.feature.shop.domain.repository.SavedShopCheckInDraft
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import okio.ByteString.Companion.toByteString
import okio.Path.Companion.toPath
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class FileShopCheckInDraftStorageTest {
    private val root = Files.createTempDirectory("shop-check-in-drafts").toFile()

    @AfterTest fun cleanUp() { root.deleteRecursively() }

    @Test fun typingDoesNotRehashPhotosAndANewPhotoIsHashedOnce() = runBlocking {
        val hashed = mutableListOf<ByteArray>()
        val storage = FileShopCheckInDraftStorage(root.path.toPath(), draftFileSystem,
            sha256 = { hashed += it; it.toByteString().sha256().hex() })
        val first = ShopCheckInPhoto(byteArrayOf(1, 2, 3), "first.jpg")
        val input = ShopCheckInCreateInput("slug", "", ShopRating(4, 4, 4), "2026-10-09T12:00:00Z", photos = listOf(first))
        storage.save("owner", SavedShopCheckInDraft("shop", input))
        storage.save("owner", SavedShopCheckInDraft("shop", input.copy(text = "Good")))
        storage.save("owner", SavedShopCheckInDraft("shop", input.copy(text = "Good coffee")))
        assertEquals(1, hashed.size)

        val second = ShopCheckInPhoto(byteArrayOf(4, 5), "second.jpg")
        val withSecond = input.copy(text = "Good coffee", photos = listOf(first, second))
        storage.save("owner", SavedShopCheckInDraft("shop", withSecond))
        assertEquals(2, hashed.size)
        assertSame(second.bytes, hashed.last())
        assertEquals(withSecond, storage.read("owner", "shop")?.input)
    }
}
