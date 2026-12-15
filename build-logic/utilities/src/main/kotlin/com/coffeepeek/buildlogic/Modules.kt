package com.coffeepeek.buildlogic

/** Actual Gradle paths only; do not register speculative feature modules. */
object Modules {
    const val composeApp = ":composeApp"

    val core = Core
    val feature = Feature

    object Feature {
        val attribution = Attribution
        object Attribution {
            const val api = ":feature:attribution:api"
            const val domain = ":feature:attribution:domain"
            const val data = ":feature:attribution:data"
            const val impl = ":feature:attribution:impl"
        }
        val loyalty = Loyalty
        object Loyalty {
            const val api = ":feature:loyalty:api"
            const val domain = ":feature:loyalty:domain"
            const val data = ":feature:loyalty:data"
            const val impl = ":feature:loyalty:impl"
        }
        val collections = Collections
        object Collections {
            const val api = ":feature:collections:api"
            const val domain = ":feature:collections:domain"
            const val data = ":feature:collections:data"
            const val impl = ":feature:collections:impl"
        }
        val businessOwnership = BusinessOwnership
        object BusinessOwnership {
            const val api = ":feature:business-ownership:api"
            const val domain = ":feature:business-ownership:domain"
            const val data = ":feature:business-ownership:data"
            const val impl = ":feature:business-ownership:impl"
        }

        val appUpdate = AppUpdate
        object AppUpdate {
            const val api = ":feature:app-update:api"
            const val domain = ":feature:app-update:domain"
            const val data = ":feature:app-update:data"
            const val impl = ":feature:app-update:impl"
        }

        val auth = Auth
        object Auth {
            const val api = ":feature:auth:api"
            const val domain = ":feature:auth:domain"
            const val data = ":feature:auth:data"
            const val impl = ":feature:auth:impl"
        }

        val community = Community
        object Community {
            const val api = ":feature:community:api"
            const val domain = ":feature:community:domain"
            const val data = ":feature:community:data"
            const val impl = ":feature:community:impl"
        }

        val contributions = Contributions
        object Contributions {
            const val api = ":feature:contributions:api"
            const val domain = ":feature:contributions:domain"
            const val data = ":feature:contributions:data"
            const val impl = ":feature:contributions:impl"
        }

        val discovery = Discovery
        object Discovery {
            const val api = ":feature:discovery:api"
            const val domain = ":feature:discovery:domain"
            const val data = ":feature:discovery:data"
            const val impl = ":feature:discovery:impl"
        }

        val notifications = Notifications
        object Notifications {
            const val api = ":feature:notifications:api"
            const val domain = ":feature:notifications:domain"
            const val data = ":feature:notifications:data"
            const val impl = ":feature:notifications:impl"
        }

        val authorBlocking = AuthorBlocking
        object AuthorBlocking {
            const val api = ":feature:author-blocking:api"
            const val domain = ":feature:author-blocking:domain"
            const val data = ":feature:author-blocking:data"
            const val impl = ":feature:author-blocking:impl"
        }

        val favorites = Favorites
        val shopReport = ShopReport
        val contentReport = ContentReport
        object ContentReport {
            const val api = ":feature:content-report:api"
            const val domain = ":feature:content-report:domain"
            const val data = ":feature:content-report:data"
            const val impl = ":feature:content-report:impl"
        }
        object Favorites {
            const val domain = ":feature:favorites:domain"
            const val data = ":feature:favorites:data"
        }
        object ShopReport {
            const val api = ":feature:shop-report:api"
            const val domain = ":feature:shop-report:domain"
            const val data = ":feature:shop-report:data"
            const val impl = ":feature:shop-report:impl"
        }

        val shop = Shop
        val roaster = Roaster
        val leaderboard = Leaderboard
        object Leaderboard {
            const val api = ":feature:leaderboard:api"
            const val domain = ":feature:leaderboard:domain"
            const val data = ":feature:leaderboard:data"
            const val impl = ":feature:leaderboard:impl"
        }
        object Roaster {
            const val api = ":feature:roaster:api"
            const val domain = ":feature:roaster:domain"
            const val data = ":feature:roaster:data"
            const val impl = ":feature:roaster:impl"
        }

        val profile = Profile
        object Profile {
            const val api = ":feature:profile:api"
            const val domain = ":feature:profile:domain"
            const val data = ":feature:profile:data"
            const val impl = ":feature:profile:impl"
        }

        val settings = Settings
        object Settings {
            const val api = ":feature:settings:api"
            const val domain = ":feature:settings:domain"
            const val data = ":feature:settings:data"
            const val impl = ":feature:settings:impl"
        }

        val coffee = Coffee
        object Coffee {
            const val api = ":feature:coffee:api"
            const val domain = ":feature:coffee:domain"
            const val data = ":feature:coffee:data"
            const val impl = ":feature:coffee:impl"
        }

        object Shop {
            const val api = ":feature:shop:api"
            const val domain = ":feature:shop:domain"
            const val data = ":feature:shop:data"
            const val impl = ":feature:shop:impl"
        }

        val shelf = Shelf
        object Shelf {
            const val api = ":feature:shelf:api"
            const val domain = ":feature:shelf:domain"
            const val data = ":feature:shelf:data"
            const val impl = ":feature:shelf:impl"
        }

        val checkInHistory = CheckInHistory
        val homePreparation = HomePreparation
        object HomePreparation {
            const val api = ":feature:home-check-in:api"
            const val domain = ":feature:home-check-in:domain"
            const val data = ":feature:home-check-in:data"
            const val impl = ":feature:home-check-in:impl"
        }

        object CheckInHistory {
            const val api = ":feature:check-in-history:api"
            const val domain = ":feature:check-in-history:domain"
            const val data = ":feature:check-in-history:data"
            const val impl = ":feature:check-in-history:impl"
        }
    }

    object Core {
        const val network = ":core:network"
        const val database = ":core:database"
        const val designSystem = ":core:design-system"
        const val presentation = ":core:presentation"
        const val datetime = ":core:datetime"
        const val session = ":core:session"
        const val media = ":core:media"
    }

    val all: List<String> = listOf(
        composeApp,
        feature.attribution.api,
        feature.attribution.domain,
        feature.attribution.data,
        feature.attribution.impl,
        feature.loyalty.api,
        feature.loyalty.domain,
        feature.loyalty.data,
        feature.loyalty.impl,
        feature.businessOwnership.api,
        feature.businessOwnership.domain,
        feature.businessOwnership.data,
        feature.businessOwnership.impl,
        core.network,
        core.database,
        core.designSystem,
        core.presentation,
        core.datetime,
        core.session,
        core.media,
        feature.favorites.domain,
        feature.favorites.data,
        feature.shopReport.api,
        feature.shopReport.domain,
        feature.shopReport.data,
        feature.shopReport.impl,
        feature.contentReport.api,
        feature.contentReport.domain,
        feature.contentReport.data,
        feature.contentReport.impl,
        feature.shop.api,
        feature.shop.domain,
        feature.shop.data,
        feature.shop.impl,
        feature.roaster.domain,
        feature.roaster.api,
        feature.roaster.data,
        feature.roaster.impl,
        feature.leaderboard.api,
        feature.leaderboard.domain,
        feature.leaderboard.data,
        feature.leaderboard.impl,
        feature.profile.domain,
        feature.profile.api,
        feature.profile.data,
        feature.profile.impl,
        feature.settings.domain,
        feature.settings.data,
        feature.settings.api,
        feature.settings.impl,
        feature.coffee.domain,
        feature.coffee.data,
        feature.coffee.api,
        feature.coffee.impl,
        feature.checkInHistory.domain,
        feature.checkInHistory.api,
        feature.checkInHistory.data,
        feature.checkInHistory.impl,
        feature.homePreparation.domain,
        feature.homePreparation.api,
        feature.homePreparation.data,
        feature.homePreparation.impl,
        feature.appUpdate.domain,
        feature.appUpdate.api,
        feature.appUpdate.data,
        feature.appUpdate.impl,
        feature.auth.domain,
        feature.auth.api,
        feature.auth.data,
        feature.auth.impl,
        feature.community.domain,
        feature.community.api,
        feature.community.data,
        feature.community.impl,
        feature.contributions.domain,
        feature.contributions.api,
        feature.contributions.data,
        feature.contributions.impl,
        feature.discovery.domain,
        feature.discovery.api,
        feature.discovery.data,
        feature.discovery.impl,
        feature.authorBlocking.domain,
        feature.authorBlocking.api,
        feature.authorBlocking.data,
        feature.authorBlocking.impl,
        feature.notifications.domain,
        feature.notifications.api,
        feature.notifications.data,
        feature.notifications.impl,
        feature.shelf.api,
        feature.shelf.domain,
        feature.shelf.data,
        feature.shelf.impl,
        feature.collections.api,
        feature.collections.domain,
        feature.collections.data,
        feature.collections.impl,
    )
}

/** DSL alias: implementation(project(module.core.network)). */
val module: Modules = Modules
