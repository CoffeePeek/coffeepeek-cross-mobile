import com.coffeepeek.buildlogic.api
import com.coffeepeek.buildlogic.implementation
import com.coffeepeek.buildlogic.module

plugins {
    id("com.coffeepeek.kmp.shared-library")
    id("com.coffeepeek.kmp.android-compose-library")
}

android.namespace = "com.coffeepeek.feature.loyalty.impl"

dependencies {
    api(project(module.feature.loyalty.domain))
    api(project(module.feature.loyalty.api))
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.compose.runtime)
    implementation(libs.compose.components.resources)
    implementation(libs.compose.components.ui.tooling.preview)
}

kotlin {
    sourceSets.androidMain.dependencies {
        implementation(project(":core:design-system"))
        implementation(libs.androidx.camera.camera2)
        implementation(libs.androidx.camera.lifecycle)
        implementation(libs.androidx.camera.view)
        implementation(libs.androidx.activity.compose)
        implementation(libs.androidx.lifecycle.runtimeCompose)
        implementation("com.google.zxing:core:3.5.3")
    }
}
