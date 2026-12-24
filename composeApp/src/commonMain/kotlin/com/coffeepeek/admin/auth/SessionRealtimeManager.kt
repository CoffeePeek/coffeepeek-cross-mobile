package com.coffeepeek.admin.auth

import coffeepeek.composeapp.generated.resources.Res
import coffeepeek.composeapp.generated.resources.local_data_cleanup_error
import coffeepeek.composeapp.generated.resources.session_end_all_revoked
import coffeepeek.composeapp.generated.resources.session_end_default
import coffeepeek.composeapp.generated.resources.session_end_password_changed
import coffeepeek.composeapp.generated.resources.session_end_password_reset
import coffeepeek.composeapp.generated.resources.session_end_revoked
import coffeepeek.composeapp.generated.resources.session_end_user_blocked
import coffeepeek.composeapp.generated.resources.session_end_user_deleted
import com.coffeepeek.admin.utils.ErrorHandler
import com.coffeepeek.admin.ui.Navigator
import com.coffeepeek.admin.session.UserSessionCleaner
import com.coffeepeek.core.session.Session
import com.coffeepeek.core.session.SessionReader
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.http.HttpHeaders
import io.ktor.http.encodeURLParameter
import io.ktor.http.isSuccess
import io.ktor.websocket.Frame
import io.ktor.websocket.WebSocketSession
import io.ktor.websocket.readText
import io.ktor.websocket.send
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

private const val DEFAULT_REALTIME_SESSION_URL = "https://api.coffeepeek.by/realtime/session"
private const val FORCE_LOGOUT_METHOD = "ForceLogout"
private const val RECORD_SEPARATOR = '\u001e'
private const val PING = "{\"type\":6}$RECORD_SEPARATOR"

/**
 * Minimal SignalR JSON client for session revocation events; each platform starts it once its Koin graph is ready.
 * The server-facing protocol is deliberately limited to negotiate, handshake, keepalive,
 * close and the ForceLogout invocation that the application consumes.
 */
class SessionRealtimeManager(
    private val sessionRepository: SessionReader,
    private val userSessionCleaner: UserSessionCleaner,
    httpClient: HttpClient,
    private val baseUrl: String,
) {
    /** Same engine and authentication; only this connection needs WebSockets. */
    private val httpClient = httpClient.config { install(WebSockets) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val connectionMutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true }

    private var connectionJob: Job? = null
    private var activeAccessToken: String? = null
    private var started = false

    fun start() {
        if (started) return
        started = true
        sessionRepository.observeSession()
            .map(::activeAccessTokenOrNull)
            .distinctUntilChanged()
            .onEach(::replaceConnection)
            .launchIn(scope)
    }

    private fun activeAccessTokenOrNull(session: Session?): String? =
        session?.accessToken?.takeIf { sessionRepository.isActiveSession(session) && it.isNotBlank() }

    private suspend fun replaceConnection(accessToken: String?) {
        connectionMutex.withLock {
            if (activeAccessToken == accessToken && connectionJob?.isActive == true) return
            connectionJob?.cancelAndJoin()
            connectionJob = null
            activeAccessToken = accessToken
            if (accessToken != null) {
                connectionJob = scope.launch { connectWithRetry(accessToken) }
            }
        }
    }

    private suspend fun connectWithRetry(accessToken: String) = reconnectSession(
        isCurrent = { scope.isActive && activeAccessToken == accessToken },
        connect = { onConnected -> connectOnce(accessToken, onConnected) },
        pause = { failures -> delay(reconnectDelayMillis(failures)) },
    )

    private suspend fun connectOnce(accessToken: String, onConnected: () -> Unit) {
        val hubUrl = resolveRealtimeSessionUrl(baseUrl)
        val socketUrl = hubUrl.replaceFirst("https://", "wss://").replaceFirst("http://", "ws://")
        val connectionToken = negotiate(hubUrl, accessToken)
        httpClient.webSocket(
            urlString = "$socketUrl?id=${connectionToken.encodeURLParameter()}",
            request = { headers.append(HttpHeaders.Authorization, "Bearer $accessToken") },
        ) {
            onConnected()
            send(Frame.Text("{\"protocol\":\"json\",\"version\":1}$RECORD_SEPARATOR"))
            for (frame in incoming) {
                if (frame is Frame.Text) frame.readText().split(RECORD_SEPARATOR).filter(String::isNotBlank)
                    .forEach { message -> handleMessage(message) }
            }
        }
    }

    private suspend fun negotiate(hubUrl: String, accessToken: String): String {
        val negotiate = httpClient.post("$hubUrl/negotiate") {
            parameter("negotiateVersion", 1)
            bearerAuth(accessToken)
        }
        if (!negotiate.status.isSuccess()) {
            error("SignalR negotiate failed: ${negotiate.status.value}")
        }
        val payload = json.decodeFromString<NegotiateResponse>(negotiate.body())
        return payload.connectionToken ?: payload.connectionId
            ?: error("SignalR negotiate response has no connection token")
    }

    private suspend fun WebSocketSession.handleMessage(raw: String) {
        val message = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull() ?: return
        when (message["type"]?.jsonPrimitive?.intOrNull) {
            1 -> handleInvocation(message)
            // The server drops a client that stays silent, so its ping is answered.
            6 -> send(PING)
            7 -> error(message["error"]?.jsonPrimitive?.contentOrNull ?: "SignalR connection closed")
        }
    }

    private suspend fun handleInvocation(message: JsonObject) {
        val target = message["target"]?.jsonPrimitive?.contentOrNull ?: return
        if (!target.equals(FORCE_LOGOUT_METHOD, ignoreCase = true)) return
        val payload = message["arguments"]
            ?.jsonArray
            ?.firstOrNull()
            ?.let { runCatching { json.decodeFromJsonElement<ForceLogoutPayload>(it) }.getOrNull() }
        val reason = payload?.reason?.trim()
        activeAccessToken = null
        val cleanupFailure = try {
            userSessionCleaner.clear()
            null
        } catch (cancellation: kotlinx.coroutines.CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            error
        }
        if (reason == "user_deleted") {
            GoogleAuth.signOut()
            Navigator.openLoginAfterSessionEnd()
        }
        val message = getString(forceLogoutMessage(reason))
        ErrorHandler.showError(
            if (cleanupFailure == null) message
            else "$message ${getString(Res.string.local_data_cleanup_error)}.",
        )
    }

    fun close() {
        started = false
        activeAccessToken = null
        scope.cancel()
    }
}

private fun forceLogoutMessage(reason: String?): StringResource = when (reason?.trim()) {
    "session_revoked" -> Res.string.session_end_revoked
    "all_sessions_revoked" -> Res.string.session_end_all_revoked
    "user_blocked" -> Res.string.session_end_user_blocked
    "user_deleted" -> Res.string.session_end_user_deleted
    "password_changed" -> Res.string.session_end_password_changed
    "password_reset" -> Res.string.session_end_password_reset
    else -> Res.string.session_end_default
}

private fun resolveRealtimeSessionUrl(baseUrl: String): String {
    val normalized = baseUrl.trim().trimEnd('/')
    if (normalized.isBlank()) return DEFAULT_REALTIME_SESSION_URL
    return "$normalized/realtime/session"
}

@Serializable
private data class NegotiateResponse(
    val connectionToken: String? = null,
    val connectionId: String? = null,
)

@Serializable
private data class ForceLogoutPayload(
    val reason: String? = null,
    val occurredAtUtc: String? = null,
)
