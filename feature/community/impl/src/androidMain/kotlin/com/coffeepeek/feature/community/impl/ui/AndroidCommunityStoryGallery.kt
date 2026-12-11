package com.coffeepeek.feature.community.impl.ui

import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

/** Publish only a complete image; cancellation and failed writes remove the pending item. */
internal suspend fun saveCommunityStoryToGallery(context: Context, png: ByteArray): CommunityStoryDelivery =
    withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "CoffeePeek-checkin-${UUID.randomUUID()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/CoffeePeek")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = checkNotNull(resolver.insert(collection, values))
        publishCommunityStoryImage(
            write = { checkNotNull(resolver.openOutputStream(uri)).use { it.write(png) } },
            publish = { check(resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null) == 1) },
            remove = { resolver.delete(uri, null, null) },
        )
    }
