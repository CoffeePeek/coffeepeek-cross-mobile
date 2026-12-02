package com.coffeepeek.feature.community.impl

import com.coffeepeek.feature.community.impl.post.PostState
import com.coffeepeek.feature.community.impl.ui.*
import kotlin.test.*

class NativeCommunityDeleteTest {
    @Test fun oneConfirmationCannotSubmitTwiceOrCancelAfterSubmission() {
        val calls = mutableListOf<String>()
        val actions = nativeDeleteActions({ true }, { calls += "confirm" }, { calls += "dismiss" })
        actions.confirm()
        actions.confirm()
        actions.dismiss()
        assertEquals(listOf("confirm"), calls)
    }

    @Test fun dismissedOrReplacedConfirmationCannotDeleteAReopenedEntry() {
        val original = PostState(post = post(slug = "me"), showDeleteConfirmation = true)
        var latest = original
        var deletes = 0
        val actions = nativeDeleteActions({ latest === original }, { deletes++ }, {})
        latest = original.copy(showDeleteConfirmation = false)
        latest = latest.copy(showDeleteConfirmation = true)
        actions.confirm()
        assertEquals(0, deletes)
    }

    @Test fun hiddenOrRevokedOwnerCannotAcceptAConfirmation() {
        var started = false
        var current = true
        var deletes = 0
        val actions = nativeDeleteActions({ started && current }, { deletes++ }, {})
        actions.confirm()
        started = true
        current = false
        actions.confirm()
        assertEquals(0, deletes)
    }

    @Test fun detailBlocksDismissalAndShowsProgressOnlyDuringDelete() {
        val texts = NativePostDetailTexts("Title", "Back", "Loading", "Error", "Body", "Unavailable", "Body", "Retry", "Deleting")
        val pending = nativePostDetailState(PostState(showDeleteConfirmation = true), null, texts)
        val deleting = nativePostDetailState(PostState(isDeleting = true), null, texts)
        assertFalse(pending.dismissAllowed)
        assertFalse(deleting.dismissAllowed)
        assertEquals("Deleting", deleting.loadingLabel)
        assertTrue(nativePostDetailState(PostState(), null, texts).dismissAllowed)
    }
}
