import com.coffeepeek.buildlogic.api
import com.coffeepeek.buildlogic.implementation
import com.coffeepeek.buildlogic.module
import com.coffeepeek.buildlogic.testImplementation

plugins {
    id("com.coffeepeek.kmp.shared-library")
    id("com.coffeepeek.kmp.android-compose-library")
}

android.namespace = "com.coffeepeek.feature.loyalty.impl"

dependencies {
    api(project(module.feature.loyalty.domain))
    api(project(module.feature.loyalty.api))
    api(project(module.core.presentation))
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.datetime)
    implementation(libs.compose.runtime)
    implementation(libs.compose.components.resources)
    implementation(libs.compose.components.ui.tooling.preview)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.kotlinx.coroutines.test)
}

kotlin {
    sourceSets.androidMain.dependencies {
        implementation(project(":core:design-system"))
        implementation(libs.androidx.camera.camera2)
        implementation(libs.androidx.camera.lifecycle)
        implementation(libs.androidx.camera.view)
        implementation(libs.androidx.activity.compose)
        implementation(libs.androidx.lifecycle.runtimeCompose)
        implementation(libs.androidx.lifecycle.viewmodelCompose)
        implementation("com.google.zxing:core:3.5.3")
    }
}
