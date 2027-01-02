package com.coffeepeek.admin.di.profile

import com.coffeepeek.core.designsystem.component.coffeePeekNativeVectorImage
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.feature.profile.domain.ProfileSocialNetwork
import com.coffeepeek.feature.profile.domain.PublicProfile
import com.coffeepeek.admin.utils.utcIsoToLocalDateTime
import com.coffeepeek.feature.checkinhistory.impl.ProfileActivitySnapshot
import com.coffeepeek.feature.profile.impl.NativeWantToTrySnapshot
import com.coffeepeek.feature.profile.impl.OwnProfileCheckInSnapshot
import com.coffeepeek.feature.profile.impl.OwnProfileSnapshot
import platform.UIKit.UIImage

data class IosOwnProfileState(
    val active: Boolean,
    val identity: IosOwnProfileIdentity?,
    val loading: Boolean,
    val refreshing: Boolean,
    val failed: Boolean,
    val refreshFailed: Boolean,
    val checkInsLoading: Boolean,
    val checkInsFailed: Boolean,
    val checkIns: List<IosOwnProfileCheckIn>,
    val connections: IosPublicProfileConnections,
    val moreCheckIns: Boolean = false,
    val loadingMoreCheckIns: Boolean = false,
    val moreCheckInsFailed: Boolean = false,
    val selectedDate: String? = null,
    val wantToTry: IosProfileWantToTry = IosProfileWantToTry(),
)

/** The owner's private plan. [known] is false until the server answers, so an unread list is not shown as empty. */
data class IosProfileWantToTry(val open: Boolean = false, val known: Boolean = false, val loading: Boolean = false,
    val removeFailed: Boolean = false, val shops: List<IosProfileWantToTryShop> = emptyList())

data class IosProfileWantToTryShop(val slug: String, val name: String, val photo: String?, val removing: Boolean)

data class IosOwnProfileIdentity(
    val name: String,
    val about: String?,
    val avatar: String?,
    val checkIns: Int,
    val shops: Int,
    val roasters: Int,
    val followers: Int,
    val canOpenFollowers: Boolean,
    val following: Int? = null,
    val city: String? = null,
    val socials: List<IosProfileSocial> = emptyList(),
    /** Numbers below are null while unknown; their cards are then absent. */
    val streakWeeks: Int? = null,
    val rank: Int? = null,
    val wantToTry: Int? = null,
    val favorites: Int? = null,
) {
    /** A template image: the outlined pin Android shows, which SF Symbols lack. */
    val cityIcon: UIImage get() = profileCityIcon
}

/** [icon] is a template image: these networks have no SF Symbol. */
data class IosProfileSocial(val network: String, val username: String, val url: String, val icon: UIImage)

data class IosOwnProfileCheckIn(
    val id: String, val name: String, val avatar: String?, val shop: String, val shopSlug: String?,
    val home: Boolean, val note: String, val date: String, val drink: String?, val helpfulCount: Int,
    val liked: Boolean, val score: String?, val photos: List<IosOwnProfilePhoto>, val brew: IosOwnProfileBrew?,
)

data class IosOwnProfilePhoto(val url: String?, val canOpen: Boolean, val fallbackUrl: String?)

data class IosOwnProfileBrew(
    val bean: String?, val roaster: String?, val method: String?, val dose: String?,
    val seconds: Int, val taste: Int, val cover: String?, val coffee: String?,
)

data class IosOwnProfileFollower(val slug: String, val name: String, val avatar: String?)

data class IosOwnProfileActivity(
    val expanded: Boolean, val year: Int, val month: Int, val loading: Boolean, val failed: Boolean,
    val selected: String?, val canGoNext: Boolean, val canGoPrevious: Boolean,
    val days: List<IosOwnProfileDay>,
)

data class IosOwnProfileDay(
    val date: String?, val photo: String?, val shopCount: Long, val homeCount: Int,
    val selected: Boolean, val today: Boolean, val enabled: Boolean,
)

internal fun OwnProfileSnapshot.iosState(): IosOwnProfileState {
    return IosOwnProfileState(active, iosIdentity(), loading || publicLoading && !hasContent, refreshing,
        failed || publicFailed && !hasContent, refreshFailed || publicFailed && hasContent,
        false, false, emptyList(),
        IosPublicProfileConnections(connectionsOpen,
            connectionKind != com.coffeepeek.feature.profile.domain.PublicProfileConnectionKind.Following,
            connectionsLoading, connectionsFailed, moreConnections,
            connections.map { IosOwnProfileFollower(it.slug, it.userName, it.avatarUrl) }))
}

private fun OwnProfileSnapshot.iosIdentity(): IosOwnProfileIdentity? {
    val own = identity ?: return null
    val public = publicProfile
    return IosOwnProfileIdentity(displayName.orEmpty(), public?.about ?: own.about,
        iosProfileAvatarUrl(public?.avatarUrl, own.avatarUrl), public?.stats?.checkIns ?: own.checkInCount,
        public?.stats?.coffeeShops ?: own.addedShopsCount, public?.stats?.roasters ?: own.addedRoastersCount,
        public?.stats?.followers ?: own.followersCount, public != null, followingCount,
        public?.city, public?.iosSocials().orEmpty(), public?.stats?.streakWeeks, public?.stats?.leaderboardRank,
        public?.stats?.wantToTry, favoritesCount)
}

/** The owner's card counts the live list, so a change shows before the public number is read again. */
internal fun IosOwnProfileState.withWantToTry(list: NativeWantToTrySnapshot) = copy(
    identity = identity?.copy(wantToTry = list.shops?.size ?: identity.wantToTry),
    wantToTry = if (!active) IosProfileWantToTry() else IosProfileWantToTry(list.open, list.shops != null, list.loading, list.removeFailed,
        list.shops.orEmpty().map { IosProfileWantToTryShop(it.slug, it.name, it.photoUrl, it.slug in list.removing) }),
)

internal fun PublicProfile.iosSocials() = socialLinks.map {
    IosProfileSocial(it.network.name, it.username, it.url, it.network.nativeIcon())
}

internal fun ProfileSocialNetwork.nativeIcon() = socialIcons.getOrPut(this) { coffeePeekNativeVectorImage(icon(), 22f) }

internal val profileCityIcon by lazy { coffeePeekNativeVectorImage(CoffeePeekIcons.Location, 22f) }
private val socialIcons = mutableMapOf<ProfileSocialNetwork, UIImage>()

private fun ProfileSocialNetwork.icon() = when (this) {
    ProfileSocialNetwork.Instagram -> CoffeePeekIcons.Instagram
    ProfileSocialNetwork.Threads -> CoffeePeekIcons.Threads
    ProfileSocialNetwork.Telegram -> CoffeePeekIcons.Telegram
}

internal fun OwnProfileCheckInSnapshot.iosCheckIn(
    language: String, fallbackName: String, fallbackAvatar: String?,
): IosOwnProfileCheckIn {
    val row = checkIn
    val name = row.authorName.ifBlank { fallbackName }
    val avatar = iosProfileAvatarUrl(row.authorAvatarUrl, fallbackAvatar)
    return IosOwnProfileCheckIn(row.id, name, avatar, row.venue, row.coffeeShopSlug, row.isHome, row.note,
        utcIsoToLocalDateTime(row.createdAt), drinkName(language), row.helpfulCount, row.isHelpfulByCurrentUser,
        row.scores?.let { (kotlin.math.round(it.average * 10) / 10).toString() },
        originalPhotos.indices.map { IosOwnProfilePhoto(displayPhoto(it), canOpenPhoto(it), fallbackPhoto(it)) }, brew())
}

private fun OwnProfileCheckInSnapshot.brew(): IosOwnProfileBrew? = checkIn.preparation?.let { value ->
    IosOwnProfileBrew(value.beanName, value.roasterName, value.brewMethodCode, value.doseGrams?.toString(),
        value.brewDurationSeconds ?: -1, value.tasteScore ?: -1, value.shelfBagCardUrl, value.coffeeProductSlug)
}

/** An empty response field must not mask the current profile's already loaded avatar. */
internal fun iosProfileAvatarUrl(issued: String?, fallback: String?): String? =
    issued?.takeIf(String::isNotBlank) ?: fallback?.takeIf(String::isNotBlank)

internal fun ProfileActivitySnapshot.iosActivity(expanded: Boolean) = IosOwnProfileActivity(expanded, year, month, loading,
    failed, selected, canGoNext, canGoPrevious,
    days.map { IosOwnProfileDay(it.date, it.photo, it.shopCount, it.homeCount, it.selected, it.today, it.enabled) })
