package com.coffeepeek.feature.community.impl.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import kotlinx.coroutines.*
import java.io.File
import java.util.UUID

@Composable
internal actual fun rememberCommunityStorySender(): CommunityStorySender? {
    val context = LocalContext.current
    return remember(context) { CommunityStorySender { png, caption, target ->
        if (target == CommunityStoryDestination.Save) saveCommunityStoryToGallery(context, png)
        else shareStoryImage(context, png, caption, target)
    } }
}

private suspend fun shareStoryImage(context: Context, png: ByteArray, caption: String,
    target: CommunityStoryDestination): CommunityStoryDelivery {
    val uri = withContext(Dispatchers.IO) { storyFileUri(context, png) }
    if (target == CommunityStoryDestination.Instagram && openInstagramStory(context, uri)) return CommunityStoryDelivery.Success
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, caption)
        clipData = ClipData.newUri(context.contentResolver, null, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION))
    return CommunityStoryDelivery.Success
}

private fun storyFileUri(context: Context, bytes: ByteArray): Uri {
    val directory = File(context.cacheDir, "shared-collections").apply { check(isDirectory || mkdirs()) }
    val cutoff = System.currentTimeMillis() - 172_800_000L
    directory.listFiles()?.filter { it.name.startsWith("checkin-") && it.lastModified() < cutoff }?.forEach { it.delete() }
    val file = File(directory, "checkin-${UUID.randomUUID()}.png").apply { writeBytes(bytes) }
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

private fun openInstagramStory(context: Context, uri: Uri): Boolean {
    val appId = context.packageManager.getApplicationInfo(context.packageName, android.content.pm.PackageManager.GET_META_DATA)
        .metaData?.getString("com.coffeepeek.STORY_APP_ID") ?: return false
    val story = Intent("com.instagram.share.ADD_TO_STORY").apply {
        setPackage("com.instagram.android")
        setDataAndType(uri, "image/png")
        putExtra("source_application", appId)
        clipData = ClipData.newUri(context.contentResolver, null, uri)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return try { context.startActivity(story); true
    } catch (_: android.content.ActivityNotFoundException) { false }
}
