package com.coffeepeek.feature.auth.data

import com.coffeepeek.core.session.Session
import com.coffeepeek.core.network.HttpStatusFailure
import com.coffeepeek.core.session.SessionStore
import com.coffeepeek.feature.auth.api.LocalUserData
import com.coffeepeek.feature.auth.domain.LoginFailure
import com.coffeepeek.feature.auth.domain.classifyLoginFailure
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.HttpResponseValidator
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlin.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The new repository must do what the previous one did: same requests, same persistence order, same sign-out rules. */
class AuthRepositoryImplTest {
    // JWT payloads {"sub":"user-a"} and {"sub":"user-b"}
    private val tokenA = "header.eyJzdWIiOiJ1c2VyLWEifQ.signature"
    private fun success(token: String, refresh: String = "refresh") = """{"isSuccess":true,"data":{"accessToken":"$token","refreshToken":"$refresh","accessTokenExpiresAt":"2030-01-02T03:04:05Z","refreshTokenExpiresAt":"2030-02-02T03:04:05Z"}}"""

    private class Recorded(val method: HttpMethod, val path: String, val query: String, val body: String, val cookie: String?)

    private inner class Fixture(
        previous: Session?,
        localFailure: Throwable? = null,
        private val validateStatus: Boolean = false,
        private val answer: (HttpMethod, String) -> Triple<HttpStatusCode, String, Map<String, String>>,
    ) {
        val log = mutableListOf<String>()
        val requests = mutableListOf<Recorded>()
        val store = Store(previous, log)
        val local = Local(log, localFailure)
        private fun engine(client: String) = MockEngine { request: HttpRequestData ->
            log += "remote:$client:${request.method.value} ${request.url.encodedPath}"
            requests += Recorded(request.method, request.url.encodedPath, request.url.encodedQuery, request.body.toByteArray().decodeToString(), request.headers[HttpHeaders.Cookie])
            val (status, body, extra) = answer(request.method, request.url.encodedPath)
            val headers = io.ktor.http.HeadersBuilder().apply {
                append(HttpHeaders.ContentType, "application/json")
                extra.forEach { (k, v) -> append(k, v) }
            }.build()
            respond(body, status, headers)
        }
        private fun client(name: String) = HttpClient(engine(name)) {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
            HttpResponseValidator {
                validateResponse { response -> if (validateStatus && response.status.value >= 500) throw StatusFailure(response.status.value) }
            }
        }
        val plain = client("plain")
        val repository: com.coffeepeek.feature.auth.domain.AuthRepository = AuthRepositoryImpl(plain, store, local)
        fun close() { plain.close() }
    }

    private fun ok(body: String, extra: Map<String, String> = emptyMap()) = Triple(HttpStatusCode.OK, body, extra)

    @Test fun signInSendsTheNormalizedEmailAndSavesTheSessionWithTheTokenUserId() = runBlocking {
        val f = Fixture(Session("old", "r", "user-a")) { _, _ -> ok(success(tokenA)) }
        val account = f.repository.signIn(" Person@Example.COM ", "  secret1 ").getOrThrow()
        assertEquals("user-a", account.userId)
        assertEquals(listOf("remote:plain:POST /api/tokens/native", "save:user-a"), f.log, "Same user: nothing is cleared")
        val request = f.requests.single()
        assertEquals("""{"email":"person@example.com","password":"  secret1 "}""", request.body)
        assertEquals(Session(tokenA, "refresh", "user-a", Instant.parse("2030-01-02T03:04:05Z"),
            Instant.parse("2030-02-02T03:04:05Z")), f.store.peekSession())
        f.close()
    }

    @Test fun anotherUserOrAGuestHasLocalDataClearedBeforeTheNewSessionIsSaved() = runBlocking {
        for (previous in listOf(Session("old", "r", "user-b"), null)) {
            val f = Fixture(previous) { _, _ -> ok(success(tokenA)) }
            f.repository.signIn("a@example.com", "secret1").getOrThrow()
            assertEquals(listOf("remote:plain:POST /api/tokens/native", "clear", "save:user-a"), f.log, "previous=${previous?.userId}")
            f.close()
        }
    }

    @Test fun googleSignInUsesItsEndpointAndPersistsTheSameWay() = runBlocking {
        val f = Fixture(Session("old", "r", "user-b")) { _, _ -> ok(success(tokenA)) }
        assertFalse(f.repository.signInWithGoogle("google-id-token").getOrThrow().accountCreated)
        assertEquals(listOf("remote:plain:POST /api/tokens/google/login", "clear", "save:user-a"), f.log)
        assertEquals("""{"idToken":"google-id-token"}""", f.requests.single().body)
        f.close()
    }

    @Test fun bothSocialEndpointsForwardServerConfirmedAccountCreation() = runBlocking {
        val payload = """{"isSuccess":true,"data":{"accessToken":"$tokenA","refreshToken":"refresh","accountCreated":true}}"""
        val f = Fixture(null) { _, _ -> ok(payload) }
        assertTrue(f.repository.signInWithGoogle("google-id-token").getOrThrow().accountCreated)
        assertTrue(f.repository.signInWithApple("challenge", "identity").getOrThrow().accountCreated)
        f.close()
    }

    @Test fun nativePasswordLoginIgnoresCookiesAndUsesTheBodyToken() = runBlocking {
        val f = Fixture(null) { _, _ -> ok(success(tokenA, refresh = "from-body"), mapOf("Set-Cookie" to "refreshToken=from%2Dcookie; Path=/; HttpOnly")) }
        f.repository.signIn("a@example.com", "secret1").getOrThrow()
        assertEquals("from-body", f.store.peekSession()?.refreshToken)
        assertNull(f.requests.single().cookie)
        f.close()
    }

    @Test fun aRejectedSignInKeepsTheServerMessageAndChangesNothingLocally() = runBlocking {
        val f = Fixture(Session("old", "r", "user-b")) { _, _ -> ok("""{"isSuccess":false,"message":"Invalid credentials"}""") }
        val error = f.repository.signIn("a@example.com", "bad").exceptionOrNull()
        assertEquals("Invalid credentials", error?.message)
        assertEquals(listOf("remote:plain:POST /api/tokens/native"), f.log)
        assertEquals("old", f.store.peekSession()?.accessToken)
        val blank = Fixture(null) { _, _ -> ok("""{"isSuccess":false}""") }
        assertEquals("The server returned an invalid response", blank.repository.signIn("a@example.com", "bad").exceptionOrNull()?.message)
        f.close(); blank.close()
    }

    @Test fun incompleteNativeLoginNeverClearsOrReplacesThePreviousAccount() = runBlocking {
        for (field in listOf("accessToken", "refreshToken", "accessTokenExpiresAt", "refreshTokenExpiresAt")) {
            val missing = success(tokenA).replace(Regex("\"$field\":\"[^\"]*\",?"), "").replace(",}", "}")
            assertInvalidNativeLogin(missing)
            val blank = success(tokenA).replace(Regex("\"$field\":\"[^\"]*\""), "\"$field\":\"\"")
            assertInvalidNativeLogin(blank)
        }
        assertInvalidNativeLogin(success(tokenA).replace("2030-02-02T03:04:05Z", "invalid"))
    }

    private suspend fun assertInvalidNativeLogin(body: String) {
        val old = Session("old", "old-refresh", "previous")
        val f = Fixture(old) { _, _ -> ok(body, mapOf("Set-Cookie" to "refreshToken=cookie-fallback")) }
        try {
            val failure = assertNotNull(f.repository.signIn("a@example.com", "secret1").exceptionOrNull())
            assertFalse(failure.message.orEmpty().contains(tokenA))
            assertEquals(old, f.store.peekSession())
            assertTrue(f.log.none { it == "clear" || it.startsWith("save:") })
        } finally { f.close() }
    }

    @Test fun nativeLoginTemporaryHttpFailureNeverPublishesSuccessfulLookingBody() = runBlocking {
        for (status in listOf(HttpStatusCode.TooManyRequests, HttpStatusCode.ServiceUnavailable)) {
            val f = Fixture(null) { _, _ -> Triple(status, success(tokenA), emptyMap()) }
            try {
                assertTrue(f.repository.signIn("a@example.com", "secret1").isFailure)
                assertNull(f.store.peekSession())
                assertTrue(f.log.none { it == "clear" || it.startsWith("save:") })
            } finally { f.close() }
        }
    }

    @Test fun googleBodyPairDoesNotRequireNativeExpiryFields() = runBlocking {
        val body = """{"isSuccess":true,"data":{"accessToken":"$tokenA","refreshToken":"social-refresh"}}"""
        val f = Fixture(null) { _, _ -> ok(body) }
        try {
            f.repository.signInWithGoogle("identity", analyticsEnabled = false).getOrThrow()
            assertEquals(Session(tokenA, "social-refresh", "user-a"), f.store.peekSession())
            assertEquals("""{"idToken":"identity","analyticsEnabled":false}""", f.requests.single().body)
        } finally { f.close() }
    }

    @Test fun googleInitialExchangeReadsItsServerCookieThenLogsOutThroughNativeJson() = runBlocking {
        val body = """{"isSuccess":true,"data":{"accessToken":"$tokenA","accessTokenExpiresAt":"2030-01-02T03:04:05Z"}}"""
        val f = Fixture(null) { _, _ -> ok(body, mapOf("Set-Cookie" to "refreshToken=google%2Frefresh; Path=/api/tokens; HttpOnly")) }
        try {
            f.repository.signInWithGoogle("identity").getOrThrow()
            assertEquals("google/refresh", f.store.peekSession()?.refreshToken)
            assertEquals(Instant.parse("2030-01-02T03:04:05Z"), f.store.peekSession()?.accessTokenExpiresAt)
            assertNull(f.store.peekSession()?.refreshTokenExpiresAt)
            f.repository.signOut().getOrThrow()
            val logout = f.requests.last()
            assertEquals("/api/tokens/native", logout.path)
            assertEquals(HttpMethod.Delete, logout.method)
            assertEquals("""{"refreshToken":"google/refresh"}""", logout.body)
            assertNull(logout.cookie)
        } finally { f.close() }
    }

    @Test fun googleWithoutAnyRefreshCredentialDoesNotReplaceAnAccount() = runBlocking {
        val old = Session("old", "refresh-old", "previous")
        val body = """{"isSuccess":true,"data":{"accessToken":"$tokenA"}}"""
        val f = Fixture(old) { _, _ -> ok(body) }
        try {
            assertTrue(f.repository.signInWithGoogle("identity").isFailure)
            assertEquals(old, f.store.peekSession())
            assertTrue(f.log.none { it == "clear" || it.startsWith("save:") })
        } finally { f.close() }
    }

    @Test fun explicitNewsletterConsentDoesNotDependOnAnalytics() = runBlocking {
        val f = Fixture(null) { _, _ -> ok(success(tokenA)) }
        try {
            val account = f.repository.register("Coffee User", "user@example.com", "password1", analyticsEnabled = false, newsletterConsent = true).getOrThrow()
            assertEquals("user-a", account.userId)
            assertEquals(listOf("remote:plain:POST /api/Users/native", "clear", "save:user-a"), f.log)
            assertEquals("""{"email":"user@example.com","password":"password1","userName":"Coffee User","analyticsEnabled":false,"newsletterConsent":true}""", f.requests.single().body)
        } finally { f.close() }
    }

    @Test fun registrationNormalizesTheEmailPersistsTheSessionAndReportsARejection() = runBlocking {
        for (enabled in listOf(true, false)) {
            val f = Fixture(Session("old", "r", "user-b")) { _, _ -> ok(success(tokenA)) }
            val account = f.repository.register("Coffee User", " USER@Example.com ", "password1", enabled).getOrThrow()
            assertEquals("user-a", account.userId)
            assertEquals(listOf("remote:plain:POST /api/Users/native", "clear", "save:user-a"), f.log)
            assertEquals("""{"email":"user@example.com","password":"password1","userName":"Coffee User","analyticsEnabled":$enabled}""", f.requests.single().body)
            assertEquals(Session(tokenA, "refresh", "user-a", Instant.parse("2030-01-02T03:04:05Z"),
                Instant.parse("2030-02-02T03:04:05Z")), f.store.peekSession())
            f.close()
        }
        val rejected = Fixture(Session("old", "r", "user-b")) { _, _ -> ok("""{"isSuccess":false,"message":"Email already registered"}""") }
        assertEquals("Email already registered", rejected.repository.register("Coffee User", "user@example.com", "password1").exceptionOrNull()?.message)
        assertEquals(listOf("remote:plain:POST /api/Users/native"), rejected.log)
        assertEquals("old", rejected.store.peekSession()?.accessToken)
        rejected.close()
    }

    @Test fun passwordLoginDistinguishesTheTwoUnauthorizedResponses() = runBlocking {
        val cases = mapOf(
            "Email is not confirmed" to LoginFailure.EmailNotConfirmed,
            "Invalid credentials" to LoginFailure.WrongCredentials,
        )
        for ((message, expected) in cases) {
            val f = Fixture(null) { _, _ ->
                val error = """{"isSuccess":false,"message":"$message","errorCode":"UNAUTHORIZED"}"""
                Triple(HttpStatusCode.Unauthorized, error, emptyMap())
            }
            val error = assertNotNull(f.repository.signIn("a@example.com", "secret1").exceptionOrNull())
            assertEquals(expected, classifyLoginFailure(error.message))
            assertNull(f.store.peekSession())
            f.close()
        }
    }

    @Test fun theEmailCheckTreats404AsFreeAndOtherwiseReadsTheEnvelope() = runBlocking {
        val taken = Fixture(null) { _, _ -> ok("""{"isSuccess":true,"data":true}""") }
        assertEquals(true, taken.repository.isEmailTaken(" Taken@Example.com ").getOrThrow())
        assertEquals("email=taken%40example.com", taken.requests.single().query)
        val free = Fixture(null) { _, _ -> ok("""{"isSuccess":true,"data":false}""") }
        assertEquals(false, free.repository.isEmailTaken("free@example.com").getOrThrow())
        val missing = Fixture(null) { _, _ -> Triple(HttpStatusCode.NotFound, "{}", emptyMap()) }
        assertEquals(false, missing.repository.isEmailTaken("free@example.com").getOrThrow())
        val failed = Fixture(null) { _, _ -> ok("""{"isSuccess":false,"data":true}""") }
        assertEquals(false, failed.repository.isEmailTaken("x@example.com").getOrThrow())
        taken.close(); free.close(); missing.close(); failed.close()
    }

    @Test fun passwordResetNormalizesTheEmailAndFailsOnHttpOrApplicationErrors() = runBlocking {
        val f = Fixture(null) { _, _ -> ok("""{"isSuccess":true}""") }
        assertTrue(f.repository.requestPasswordReset(" USER@Example.com ").isSuccess)
        assertEquals("/api/Users/password/forgot", f.requests.single().path)
        assertEquals("""{"email":"user@example.com"}""", f.requests.single().body)
        val http = Fixture(null) { _, _ -> Triple(HttpStatusCode.ServiceUnavailable, "{}", emptyMap()) }
        assertTrue(http.repository.requestPasswordReset("user@example.com").isFailure)
        val rejected = Fixture(null) { _, _ -> ok("""{"isSuccess":false}""") }
        assertTrue(rejected.repository.requestPasswordReset("user@example.com").isFailure)
        f.close(); http.close(); rejected.close()
    }

    @Test fun signOutCleansLocalDataFirstThenSendsTheRefreshTokenAndSucceeds() = runBlocking {
        val f = Fixture(Session("old", "refresh-me", "user-a")) { _, _ -> ok("""{"isSuccess":true}""") }
        assertTrue(f.repository.signOut().isSuccess)
        assertEquals(listOf("clear", "remote:plain:DELETE /api/tokens/native"), f.log)
        assertEquals("""{"refreshToken":"refresh-me"}""", f.requests.single().body)
        assertNull(f.requests.single().cookie)
        f.close()
    }

    @Test fun aFailedServerSignOutIsIgnoredBecauseLocalCleanupIsAuthoritative() = runBlocking {
        val f = Fixture(Session("old", "refresh-me", "user-a")) { _, _ -> Triple(HttpStatusCode.InternalServerError, "{}", emptyMap()) }
        assertTrue(f.repository.signOut().isSuccess)
        assertTrue(f.log.contains("remote:plain:DELETE /api/tokens/native"))
        f.close()
    }

    @Test fun aCleanupFailureIsReportedButTheServerSignOutStillRuns() = runBlocking {
        val f = Fixture(Session("old", "refresh-me", "user-a"), IllegalStateException("cannot clear favorites")) { _, _ -> ok("""{"isSuccess":true}""") }
        val result = f.repository.signOut()
        assertFalse(result.isSuccess)
        assertEquals("cannot clear favorites", result.exceptionOrNull()?.message)
        assertTrue(f.log.contains("remote:plain:DELETE /api/tokens/native"))
        f.close()
    }

    @Test fun signOutWithoutASessionOnlyCleansLocalData() = runBlocking {
        val f = Fixture(null) { _, _ -> ok("""{"isSuccess":true}""") }
        assertTrue(f.repository.signOut().isSuccess)
        assertTrue(f.requests.isEmpty())
        assertEquals(listOf("clear"), f.log)
        f.close()
    }

    @Test fun appleChallengeKeepsTheServerNonceAndIdUnchanged() = runBlocking {
        val f = Fixture(null) { _, _ -> ok("""{"isSuccess":true,"data":{"challengeId":"challenge","nonce":"nonce-+="}}""") }
        val challenge = f.repository.beginAppleSignIn().getOrThrow()
        assertEquals("challenge", challenge.challengeId)
        assertEquals("nonce-+=", challenge.nonce)
        assertEquals(HttpMethod.Post, f.requests.single().method)
        assertEquals("/api/tokens/apple/challenge", f.requests.single().path)
        assertTrue(f.log.none { it == "clear" || it.startsWith("save:") })
        f.close()
    }

    @Test fun appleExchangesTheChallengeThenUsesTheSameAccountCleanupAndSessionStore() = runBlocking {
        val accessExpiry = "2030-01-02T03:04:05Z"
        val f = Fixture(Session("old", "old-refresh", "another")) { _, _ ->
            ok("""{"isSuccess":true,"data":{"accessToken":"$tokenA","refreshToken":"refresh","accessTokenExpiresAt":"$accessExpiry"}}""")
        }
        assertEquals("user-a", f.repository.signInWithApple("challenge", "identity").getOrThrow().userId)
        assertEquals(listOf("remote:plain:POST /api/tokens/apple/login", "clear", "save:user-a"), f.log)
        assertEquals("""{"challengeId":"challenge","idToken":"identity"}""", f.requests.single().body)
        assertEquals(Session(tokenA, "refresh", "user-a", accessTokenExpiresAt = Instant.parse(accessExpiry)), f.store.peekSession())
        f.close()
    }

    @Test fun aPasswordResetRequestKeepsCancellation() = runBlocking {
        val f = Fixture(null) { _, _ -> throw CancellationException("cancel reset") }
        assertFailsWith<CancellationException> { f.repository.requestPasswordReset("user@example.com") }
        f.close()
    }

    @Test fun aPascalCaseAppleEnvelopeIsStillAccepted() = runBlocking {
        val f = Fixture(null) { _, _ -> ok("""{"IsSuccess":true,"Data":{"accessToken":"$tokenA","refreshToken":"refresh"}}""") }
        assertEquals("user-a", f.repository.signInWithApple("challenge", "identity").getOrThrow().userId)
        assertEquals(Session(tokenA, "refresh", "user-a"), f.store.peekSession())
        f.close()
    }

    @Test fun rejectedOrIncompleteAppleResponsesNeverClearOrReplaceAnAccount() = runBlocking {
        val replies = listOf("{}", "not-json", """{"isSuccess":false}""",
            """{"isSuccess":true,"data":{"accessToken":""}}""", success(tokenA, refresh = ""))
        for (reply in replies) {
            val old = Session("old", "old-refresh", "previous")
            val f = Fixture(old) { _, _ -> ok(reply) }
            assertTrue(f.repository.signInWithApple("challenge", "identity").isFailure)
            assertEquals(old, f.store.peekSession())
            assertTrue(f.log.none { it == "clear" || it.startsWith("save:") })
            f.close()
        }
    }

    @Test fun appleHttpRejectionKeepsTheExistingAsiStatusDiagnostic() = runBlocking {
        val f = Fixture(null) { _, _ -> Triple(HttpStatusCode.Unauthorized, """{"isSuccess":false,"message":"Rejected"}""", emptyMap()) }
        val failure = f.repository.signInWithApple("challenge", "identity").exceptionOrNull()
        assertTrue(failure?.message.orEmpty().contains("[ASI-H401]"))
        assertNull(f.store.peekSession())
        f.close()
    }

    @Test fun anIncompleteAppleChallengeFailsBeforeAuthorization() = runBlocking {
        val f = Fixture(null) { _, _ -> ok("""{"isSuccess":true,"data":{"challengeId":"","nonce":"nonce"}}""") }
        assertTrue(f.repository.beginAppleSignIn().isFailure)
        assertNull(f.store.peekSession())
        f.close()
    }

    @Test fun appleKeepsHttpStatusEvenWhenTheSharedValidatorThrowsBeforeReadingTheBody() = runBlocking {
        val f = Fixture(null, validateStatus = true) { _, _ -> Triple(HttpStatusCode.ServiceUnavailable, "{}", emptyMap()) }
        val failure = f.repository.signInWithApple("challenge", "identity").exceptionOrNull()
        assertTrue(failure?.message.orEmpty().contains("[ASI-H503]"))
        assertNull(f.store.peekSession())
        f.close()
    }

    @Test fun appleTransportCancellationNeverClearsOrPublishesASession() = runBlocking {
        val f = Fixture(null) { _, _ -> throw CancellationException("cancelled") }
        assertFailsWith<CancellationException> { f.repository.signInWithApple("challenge", "identity") }
        assertTrue(f.log.none { it == "clear" || it.startsWith("save:") })
        f.close()
    }

    @Test fun appleCannotPublishTheNewSessionWhenPreviousAccountCleanupFails() = runBlocking {
        val old = Session("old", "refresh-old", "previous")
        val f = Fixture(old, localFailure = IllegalStateException("cleanup")) { _, _ -> ok(success(tokenA)) }
        assertTrue(f.repository.signInWithApple("challenge", "identity").isFailure)
        assertEquals(old, f.store.peekSession())
        assertTrue(f.log.none { it.startsWith("save:") })
        f.close()
    }

    private class StatusFailure(override val statusCode: Int) : Exception("Unavailable"), HttpStatusFailure

    private class Store(initial: Session?, private val log: MutableList<String>) : SessionStore {
        private val state = MutableStateFlow(initial)
        override fun peekSession() = state.value
        override fun applySession(session: Session?) { state.value = session }
        override fun isActiveSession(session: Session?) = session != null
        override fun observeSession(): Flow<Session?> = state
        override suspend fun getSession() = state.value
        override suspend fun persistSession(session: Session?) = applySession(session)
        override suspend fun saveSession(session: Session?) { log += "save:${session?.userId}"; applySession(session) }
        override suspend fun warmCache() = Unit
        override suspend fun isLoggedIn() = state.value != null
    }

    private class Local(private val log: MutableList<String>, private val failure: Throwable?) : LocalUserData {
        override suspend fun clear() { log += "clear"; failure?.let { throw it } }
    }
}
