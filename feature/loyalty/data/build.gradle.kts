import com.coffeepeek.buildlogic.api
import com.coffeepeek.buildlogic.implementation
import com.coffeepeek.buildlogic.module

plugins {
    id("com.coffeepeek.kmp.shared-library")
    alias(libs.plugins.kotlin.serialization)
}

android.namespace = "com.coffeepeek.feature.loyalty.data"

dependencies {
    api(project(module.feature.loyalty.domain))
    api(libs.ktor.client.core)
    implementation(project(module.core.network))
    implementation(libs.kotlinx.serialization.json)
}
