import com.coffeepeek.buildlogic.androidImplementation
import com.coffeepeek.buildlogic.api
import com.coffeepeek.buildlogic.implementation
import com.coffeepeek.buildlogic.module
import com.coffeepeek.buildlogic.testImplementation

plugins {
    id("com.coffeepeek.kmp.shared-library")
    alias(libs.plugins.kotlin.serialization)
}

android.namespace = "com.coffeepeek.feature.shelf.data"
// Dart uppercases Windows environment keys, including ORG_GRADLE_PROJECT suffixes.
val xcrossBuild = providers.gradleProperty("coffeepeekXcross").map(String::toBoolean)
    .orElse(providers.environmentVariable("COFFEEPEEK_XCROSS").map { it == "1" })
    .orElse(false).get()

dependencies {
    api(project(module.feature.shelf.domain))
    implementation(project(module.core.network))
    implementation(libs.ktor.client.core)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.core)
    // ML Kit owns subject segmentation on GMS devices; ONNX retains explicit no-GMS fallback and optional repair.
    androidImplementation(libs.onnxruntime.android)
    androidImplementation(libs.mlkit.subject.segmentation)
    androidImplementation(libs.tesseract)
    androidImplementation(libs.play.services.base)
    androidImplementation(libs.kotlinx.coroutines.play.services)

    testImplementation(libs.kotlin.test)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.ktor.client.content.negotiation)
    testImplementation(libs.ktor.serialization.kotlinx.json)
    testImplementation("io.ktor:ktor-client-mock:${libs.versions.ktor.get()}")
}

kotlin {
    // Model downloads on iOS use a plain client of their own: never the API client with its session headers.
    // Scanner model downloads on Android use a plain client of their own: never the API client with its session headers.
    sourceSets.androidMain.dependencies { implementation(libs.ktor.client.okhttp) }
    sourceSets.iosMain.dependencies { implementation(libs.ktor.client.darwin) }
    sourceSets.iosMain.get().kotlin.srcDir(if (xcrossBuild) "src/iosXcrossMain/kotlin" else "src/iosOnnxMain/kotlin")
    if (!xcrossBuild) swiftPMDependencies {
        // ONNX Runtime's Objective-C API for iosMain, through a local package that adds the linker settings it lacks.
        localSwiftPackage(
            directory = layout.projectDirectory.dir("ShelfOnnxRuntime"),
            products = listOf("ShelfOnnxRuntime"),
            importedClangModules = listOf("OnnxRuntimeBindings"),
        )
    }
}
