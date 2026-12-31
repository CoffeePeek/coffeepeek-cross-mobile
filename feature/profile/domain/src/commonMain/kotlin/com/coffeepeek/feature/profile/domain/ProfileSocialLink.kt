package com.coffeepeek.feature.profile.domain

enum class ProfileSocialNetwork(internal val profileUrl: String) {
    Instagram("https://www.instagram.com/"),
    Threads("https://www.threads.com/@"),
    TikTok("https://www.tiktok.com/@"),
}

/** Built from a username only, so a profile can never point outside the three supported networks. */
data class ProfileSocialLink internal constructor(val network: ProfileSocialNetwork, val username: String) {
    val url: String get() = network.profileUrl + username
}

private val socialUsername = Regex("[A-Za-z0-9._]{1,30}")

/** What the owner typed or pasted, reduced to a username: a pasted profile address leaves its last part. */
fun profileSocialUsername(input: String): String {
    val address = input.trim().substringBefore('?').substringBefore('#')
    val path = address.trimEnd('/')
    // An address typed letter by letter comes through here too: without its slash "https:/" could never go on.
    if (address.endsWith('/') && '/' !in path) return address
    return path.substringAfterLast('/').removePrefix("@")
}

/** Accepts `name` and `@name`; anything else, including a full address, is ignored. */
fun profileSocialLink(network: ProfileSocialNetwork, username: String?): ProfileSocialLink? =
    username?.trim()?.removePrefix("@")?.takeIf(socialUsername::matches)?.let { ProfileSocialLink(network, it) }
