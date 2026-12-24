package com.coffeepeek.admin.auth

import com.coffeepeek.admin.session.UserSessionCleaner
import com.coffeepeek.core.session.Session
import com.coffeepeek.core.session.SessionStore
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals

class SessionRealtimeManagerTest {
    /** Without the WebSockets plugin the client negotiated forever and never opened the socket. */
    @Test fun negotiationIsFollowedByAnAuthorizedSocketRequest() = runTest {
        val socket = CompletableDeferred<Pair<String, String?>>()
        val client = HttpClient(MockEngine { request ->
            if (request.url.protocol.name == "wss") {
                socket.complete(request.url.toString() to request.headers[HttpHeaders.Authorization])
                error("No socket in this test")
            }
            respond("""{"connectionToken":"a b"}""")
        })
        val sessions = SignedInStore()
        val manager = SessionRealtimeManager(sessions, UserSessionCleaner(sessions, {}, {}), client, "https://api.example.com/")
        try {
            manager.start()
            val (url, authorization) = withContext(Dispatchers.Default) { withTimeout(5_000) { socket.await() } }
            assertEquals("wss://api.example.com/realtime/session?id=a%20b", url)
            assertEquals("Bearer access", authorization)
        } finally { manager.close(); client.close() }
    }
}

private class SignedInStore : SessionStore {
    private val session = Session("access", userId = "reader")
    override fun peekSession() = session
    override fun applySession(session: Session?) = Unit
    override fun isActiveSession(session: Session?) = session == this.session
    override suspend fun getSession() = session
    override suspend fun persistSession(session: Session?) = Unit
    override suspend fun saveSession(session: Session?) = Unit
    override suspend fun warmCache() = Unit
    override fun observeSession() = flowOf(session)
    override suspend fun isLoggedIn() = true
}
