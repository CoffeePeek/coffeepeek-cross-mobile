package com.coffeepeek.feature.attribution.data

import com.coffeepeek.feature.attribution.domain.*
import io.ktor.http.Parameters
import io.ktor.http.parseQueryString
import kotlinx.serialization.json.*

internal fun attributionContext(identity: AttributionIdentity) = buildJsonObject {
    put("platform", identity.platform)
    put("appVersion", identity.appVersion.take(64))
    put("environment", identity.environment)
    put("permissionBasis", "account_preference")
    put("permissionPolicyVersion", "acquisition-v1")
    put("sdkDistinctId", identity.sdkDistinctId)
    identity.sessionId?.let { put("sessionId", it) }
}

internal fun attributionEntry(entry: AttributionEntry) = buildJsonObject {
    when (entry) {
        is AttributionEntry.Link -> { put("kind", "tracked_link"); put("code", entry.code) }
        is AttributionEntry.ExplicitCode -> { put("kind", "explicit_code"); put("code", entry.code) }
        is AttributionEntry.Handoff -> {
            put("kind", "handoff")
            put("handoffToken", entry.token)
            put("transport", entry.transport)
        }
        is AttributionEntry.Store -> {
            put("kind", "external")
            put("landingPath", "/")
            putJsonObject("utm") {
                put("source", entry.source)
                put("medium", entry.medium)
                entry.campaign?.let { put("campaign", it) }
            }
        }
        AttributionEntry.Unknown -> { put("kind", "external"); put("landingPath", "/") }
    }
}

internal fun attributionDestination(path: String): JsonObject {
    require(validCanonicalAttributionPath(path))
    val parts = path.trim('/').split('/')
    return buildJsonObject {
        when {
            path == "/" -> put("kind", "home")
            parts.size == 1 && parts[0] in setOf("coffee-shops", "roasters", "coffees") -> {
                put("kind", "catalog")
                put("catalog", if (parts[0] == "coffee-shops") "shops" else parts[0])
            }
            parts.size == 2 -> putEntityDestination(parts[0], parts[1])
            else -> error("Unsupported share destination")
        }
    }
}

private fun JsonObjectBuilder.putEntityDestination(kind: String, slug: String) {
    require(slug.isNotBlank() && slug !in setOf(".", ".."))
    if (kind == "check-ins") {
        require(slug.matches(Regex("[a-fA-F0-9]{8}(-[a-fA-F0-9]{4}){3}-[a-fA-F0-9]{12}")))
        put("kind", "check_in")
        put("id", slug)
        return
    }
    val entity = mapOf("coffee-shops" to "coffee_shop", "shops" to "coffee_shop", "roasters" to "roaster", "coffees" to "coffee", "users" to "user")[kind]
    require(entity != null)
    put("kind", "entity")
    put("entityType", entity)
    put("slug", slug)
}

internal fun JsonObject.text(key: String): String = requireNotNull(get(key)?.jsonPrimitive?.contentOrNull)

/** Never allow a server response to turn the system share action into an external redirect. */
internal fun validatedShareUrl(value: String): String {
    require(value.startsWith("https://coffeepeek.by/l/"))
    require(validAttributionCode(value.removePrefix("https://coffeepeek.by/l/")))
    return value
}

private val referrerSources = setOf("instagram", "threads", "telegram", "google", "yandex", "bing", "partner", "newsletter", "offline")
private val referrerMedia = setOf("organic_social", "paid_social", "organic_search", "paid_search", "referral", "email", "qr")
private val referrerCampaign = Regex("[a-z][a-z0-9_]{0,63}")

/** Our own handoff wins; otherwise only values the backend dictionary knows leave the device. */
internal fun entryFromReferrer(value: String): AttributionEntry? {
    if (value.length > 8192) return null
    val query = parseQueryString(value)
    if ("cp_handoff" in query) return query.getAll("cp_handoff")?.singleOrNull()
        ?.takeIf { it.length in 1..4096 && it.none(Char::isISOControl) }
        ?.let { AttributionEntry.Handoff(it, "play_referrer") }
    return storeEntry(query)
}

private fun storeEntry(query: Parameters): AttributionEntry.Store? {
    val source = query["utm_source"]?.lowercase()
    val medium = query["utm_medium"]?.lowercase()
    val campaign = query["utm_campaign"]?.takeIf(referrerCampaign::matches)
    return when {
        "gclid" in query || (source == "google" && medium in setOf("cpc", "ppc")) ->
            AttributionEntry.Store("google", "paid_search", campaign)
        // Google Play's own value for a visit it cannot tie to an outside link.
        source == "google-play" -> AttributionEntry.Store("google_play", "unknown")
        source in referrerSources && medium in referrerMedia ->
            AttributionEntry.Store(requireNotNull(source), requireNotNull(medium), campaign)
        else -> null
    }
}
