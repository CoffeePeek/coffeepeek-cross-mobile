package com.coffeepeek.feature.community.impl

import com.coffeepeek.feature.community.impl.ui.CommunityStoryDelivery
import com.coffeepeek.feature.community.impl.ui.publishCommunityStoryImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class CommunityStoryImagePublicationTest {
    @Test fun imageIsPublishedOnlyAfterWriting() = runTest {
        val events = mutableListOf<String>()
        val result = publishCommunityStoryImage({ events += "written" }, { events += "published" }, { events += "removed" })
        assertEquals(CommunityStoryDelivery.Success, result)
        assertEquals(listOf("written", "published"), events)
    }

    @Test fun failedWriteAndFailedPublicationRemoveThePendingImage() = runTest {
        for (failWriting in listOf(true, false)) {
            var removed = false
            var published = false
            val result = publishCommunityStoryImage(
                write = { if (failWriting) error("storage full") },
                publish = { published = true; error("publication failed") },
                remove = { removed = true },
            )
            assertEquals(CommunityStoryDelivery.Failure, result)
            assertTrue(removed)
            assertEquals(!failWriting, published)
        }
    }

    @Test fun cancellationRemovesPendingImageAndRemainsCancellation() = runTest {
        var removed = false
        var published = false
        assertFailsWith<CancellationException> {
            publishCommunityStoryImage({ throw CancellationException("closed") }, { published = true }, { removed = true })
        }
        assertTrue(removed)
        assertFalse(published)
    }
}
