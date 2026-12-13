import com.coffeepeek.buildlogic.api
import com.coffeepeek.buildlogic.implementation
import com.coffeepeek.buildlogic.module

plugins {
    id("com.coffeepeek.kmp.shared-library")
}

android.namespace = "com.coffeepeek.feature.loyalty.impl"

dependencies {
    api(project(module.feature.loyalty.domain))
    api(project(module.feature.loyalty.api))
    implementation(libs.kotlinx.coroutines.core)
}
