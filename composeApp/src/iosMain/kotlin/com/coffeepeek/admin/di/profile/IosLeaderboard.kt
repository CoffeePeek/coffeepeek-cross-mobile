package com.coffeepeek.admin.di.profile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.coffeepeek.admin.di.media.IosCatalogueMedia
import com.coffeepeek.admin.locator.Constants
import com.coffeepeek.admin.ui.Navigator
import com.coffeepeek.core.media.ImageUrlFetcher
import com.coffeepeek.feature.authorblocking.api.AuthorVisibility
import com.coffeepeek.feature.profile.api.ProfileAccountPort
import com.coffeepeek.feature.profile.domain.ActivityLeaderboardData
import com.coffeepeek.feature.profile.domain.LeaderboardPeriod
import com.coffeepeek.feature.profile.domain.LeaderboardPerson
import com.coffeepeek.feature.profile.impl.NativeLeaderboardSession
import com.coffeepeek.feature.profile.impl.NativeLeaderboardSnapshot
import com.coffeepeek.feature.profile.impl.createNativeLeaderboardSession
import com.coffeepeek.feature.settings.api.LanguagePort
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import platform.UIKit.UIImage
import platform.UIKit.UIViewController

data class IosLeaderboardPerson(val rank: Int, val name: String, val avatar: String?, val slug: String, val actions: Int)

/** [people] is null while the list loads and after a failure; [period] is "week", "month" or "all_time". */
data class IosLeaderboardState(val city: String?, val inCity: Boolean, val period: String,
    val people: List<IosLeaderboardPerson>?, val mySlug: String?, val pinnedMe: IosLeaderboardPerson?, val failed: Boolean)

object IosLeaderboardControllers {
    private lateinit var factory: (IosLeaderboard) -> UIViewController
    fun configure(factory: (IosLeaderboard) -> UIViewController) { this.factory = factory }
    internal fun controller(source: IosLeaderboard) = factory(source)
}

/** The session follows the account itself; the app owns navigation and images. */
class IosLeaderboard internal constructor(private val session: NativeLeaderboardSession, private val language: LanguagePort,
    private val media: IosCatalogueMedia) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    fun languageTag() = language.current().languageTag
    fun current() = session.current().iosState()
    fun observe(onState: (IosLeaderboardState) -> Unit, onLanguage: (String) -> Unit): IosOwnProfileObservation = IosOwnProfileObservation(
        scope.launch { session.state.collect { onState(it.iosState()) } },
        scope.launch { language.observe().collect { onLanguage(it.languageTag) } },
    )

    fun back() = Navigator.popBack()
    fun selectCity(inCity: Boolean) = session.selectCity(inCity)
    fun selectPeriod(key: String) { LeaderboardPeriod.entries.firstOrNull { it.key == key }?.let(session::selectPeriod) }
    fun retry() = session.retry()
    fun openUser(slug: String) {
        val person = shown().firstOrNull { it.slug == slug } ?: return
        Navigator.navigate(Navigator.Screen.UserProfile(person.slug, person.userName, person.avatarUrl))
    }

    fun loadImage(url: String, onImage: (UIImage?) -> Unit): IosOwnProfileObservation = IosOwnProfileObservation(scope.launch {
        fun canLoad() = shown().any { it.avatarUrl == url }
        media.observeImage(url, ::canLoad).collect { image -> onImage(image.takeIf { canLoad() }) }
    })

    fun close() {
        scope.cancel()
        session.close()
    }

    private fun shown(): List<LeaderboardPerson> = session.current().run { people.orEmpty() + listOfNotNull(pinnedMe) }
}

internal fun iosLeaderboardController(city: String?, data: ActivityLeaderboardData, accounts: ProfileAccountPort,
    visibility: AuthorVisibility, language: LanguagePort, media: IosCatalogueMedia): UIViewController =
    IosLeaderboardControllers.controller(IosLeaderboard(
        createNativeLeaderboardSession(city, data, accounts, AppProfileAuthorVisibility(visibility)), language, media))

@Composable
internal fun iosLeaderboardContent(): (String?) -> UIViewController {
    val data = koinInject<ActivityLeaderboardData>()
    val accounts = koinInject<ProfileAccountPort>()
    val visibility = koinInject<AuthorVisibility>()
    val language = koinInject<LanguagePort>()
    val fetcher = koinInject<ImageUrlFetcher>()
    val media = remember(fetcher) { IosCatalogueMedia(fetcher, Constants.BASE_URL) }
    return { city -> iosLeaderboardController(city, data, accounts, visibility, language, media) }
}

private val LeaderboardPeriod.key get() = when (this) {
    LeaderboardPeriod.Week -> "week"
    LeaderboardPeriod.Month -> "month"
    LeaderboardPeriod.AllTime -> "all_time"
}

private fun LeaderboardPerson.iosPerson() = IosLeaderboardPerson(rank, "@${userName.trimStart('@')}", avatarUrl, slug, actions)
private fun NativeLeaderboardSnapshot.iosState() = IosLeaderboardState(city, inCity, period.key,
    people?.map(LeaderboardPerson::iosPerson), mySlug, pinnedMe?.iosPerson(), failed)
