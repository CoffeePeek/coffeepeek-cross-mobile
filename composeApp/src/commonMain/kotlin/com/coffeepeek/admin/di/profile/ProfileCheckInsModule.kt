package com.coffeepeek.admin.di.profile

import com.coffeepeek.feature.community.api.PublicAuthorPosts
import com.coffeepeek.feature.community.data.repository.createPublicAuthorPosts
import com.coffeepeek.feature.discovery.api.PublicDiscoveryCatalogs
import com.coffeepeek.feature.profile.api.ProfileCheckInLikes
import com.coffeepeek.feature.profile.api.ProfileCitiesPort
import com.coffeepeek.feature.profile.api.ProfileWantToTryPort
import com.coffeepeek.feature.profile.api.PublicCheckInsPort
import com.coffeepeek.feature.profile.data.repository.createPublicProfileCheckIns
import org.koin.dsl.module

internal fun profileCheckInsModule() = module {
    single<PublicAuthorPosts> { createPublicAuthorPosts(get()) }
    single<PublicCheckInsPort> { createPublicProfileCheckIns(get()) }
    single {
        val catalogs = get<PublicDiscoveryCatalogs>()
        ProfileCitiesPort { catalogs.cities().map { cities -> cities.map { it.name }.distinct() } }
    }
    single<ProfileWantToTryPort> { profileWantToTry(get()) }
    single<ProfileCheckInLikes> { AppProfileCheckInLikes(get(), get(), get()) }
}
