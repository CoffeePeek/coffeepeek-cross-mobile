package com.coffeepeek.core.session

import platform.Security.errSecAuthFailed
import platform.Security.errSecInteractionNotAllowed
import platform.Security.errSecItemNotFound
import platform.Security.errSecSuccess
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class KeychainDeleteStatusTest {
    @Test fun aRemovedOrAlreadyMissingItemIsAHandledLogout() {
        assertTrue(keychainDeleteSucceeded(errSecSuccess))
        assertTrue(keychainDeleteSucceeded(errSecItemNotFound))
    }

    @Test fun aRealStorageFailureIsNotAHandledLogout() {
        assertFalse(keychainDeleteSucceeded(errSecInteractionNotAllowed))
        assertFalse(keychainDeleteSucceeded(errSecAuthFailed))
    }

    @Test fun aSavedSessionIsChangedInPlaceAndAddedOnlyWhenMissing() {
        assertEquals(errSecSuccess, keychainReplace({ errSecSuccess }, { error("Unexpected add") }))
        assertEquals(errSecAuthFailed, keychainReplace({ errSecAuthFailed }, { error("Unexpected add") }))
        assertEquals(errSecSuccess, keychainReplace({ errSecItemNotFound }, { errSecSuccess }))
    }
}
