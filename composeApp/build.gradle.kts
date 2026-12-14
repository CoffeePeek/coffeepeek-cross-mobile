import java.net.URI
import com.coffeepeek.buildlogic.module
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import com.coffeepeek.buildlogic.VerifyApkRuntimeClassesTask
import com.android.build.api.artifact.SingleArtifact
import com.coffeepeek.config.Config
import com.coffeepeek.config.PrintValueTask
import org.gradle.api.provider.Provider
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlin.serialization)
    id("com.google.gms.google-services") version "4.5.0" apply false
}

if (providers.gradleProperty("loyaltyLocal").orNull != "true" &&
    listOf("google-services.json", "src/debug/google-services.json", "src/release/google-services.json")
        .any { file(it).isFile }) apply(plugin = "com.google.gms.google-services")

// Existing external UI regressions retain compile-only access to moved internals.
// No test cases, Activity, APK host or instrumentation execution are added.
val mediaTestBuildDirectory = project(":core:media").layout.buildDirectory
tasks.withType<KotlinCompile>().configureEach {
    if (name.endsWith("AndroidTestKotlinAndroid")) {
        // A local value keeps the filter free of script references, which the configuration cache cannot store.
        val mediaBuildPath = mediaTestBuildDirectory.get().asFile.toPath()
        friendPaths.from(libraries.filter { it.toPath().startsWith(mediaBuildPath) })
    }
}

kotlin {
    androidTarget {
        compilerOptions {
            jvmTarget.set(JvmTarget.fromTarget(Config.JVM_VERSION))
        }
    }

    listOf(
        iosArm64(),
        iosSimulatorArm64(),
    ).forEach { iosTarget ->
        // Fail the build instead of shipping runtime IrLinkageError stubs to TestFlight.
        iosTarget.compilerOptions.freeCompilerArgs.add("-Xpartial-linkage-loglevel=ERROR")
        iosTarget.binaries.framework {
            baseName = "ComposeApp"
            isStatic = true
        }
    }

    sourceSets {
        androidMain.dependencies {
            // The shelf's own camera: viewfinder and capture behind the ShelfCamera port.
            implementation(libs.androidx.camera.camera2)
            implementation(libs.androidx.camera.lifecycle)
            implementation(libs.androidx.camera.view)
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.concurrent.futures)
            implementation(libs.androidx.appcompat)
            implementation(libs.androidx.core.splashscreen)
            implementation(libs.androidx.exifinterface)
            implementation(libs.maplibre.android)
            implementation(libs.play.services.auth)
            // Match Espresso's annotations under Android's consistent runtime/test resolution.
            implementation(libs.errorprone.annotations)
            implementation(project.dependencies.platform(libs.firebase.bom))
            implementation(libs.firebase.messaging)
            implementation(libs.signalr)
            implementation(libs.slf4j.nop)
            implementation(libs.ktor.client.okhttp)
        }
        commonMain.dependencies {
            implementation(project(module.feature.attribution.api))
            implementation(project(module.feature.attribution.domain))
            implementation(project(module.feature.attribution.data))
            implementation(project(module.feature.attribution.impl))
            implementation(project(module.feature.loyalty.api))
            implementation(project(module.feature.loyalty.domain))
            implementation(project(module.feature.loyalty.data))
            implementation(project(module.feature.loyalty.impl))
            implementation(project(module.feature.homePreparation.impl))
            implementation(project(module.feature.homePreparation.data))
            implementation(project(module.feature.homePreparation.domain))
            implementation(project(module.feature.homePreparation.api))
            implementation(project(module.feature.checkInHistory.impl))
            implementation(project(module.feature.checkInHistory.data))
            implementation(project(module.feature.checkInHistory.domain))
            implementation(project(module.feature.checkInHistory.api))
            implementation(project(module.feature.shop.impl))
            implementation(project(module.feature.shop.data))
            implementation(project(module.feature.shop.domain))
            implementation(project(module.feature.shop.api))
            implementation(project(module.feature.shopReport.impl))
            implementation(project(module.feature.shopReport.data))
            implementation(project(module.feature.shopReport.api))
            implementation(project(module.feature.leaderboard.api))
            implementation(project(module.feature.leaderboard.domain))
            implementation(project(module.feature.leaderboard.data))
            implementation(project(module.feature.leaderboard.impl))
            implementation(project(module.feature.collections.api))
            implementation(project(module.feature.collections.domain))
            implementation(project(module.feature.collections.data))
            implementation(project(module.feature.collections.impl))
            // Shelf, catalogue and home check-ins, composed on both platforms; the iOS scanner runs ONNX Runtime through shelf data.
            implementation(project(module.feature.shelf.api))
            implementation(project(module.feature.shelf.domain))
            implementation(project(module.feature.shelf.data))
            implementation(project(module.feature.shelf.impl))
            implementation(project(module.feature.coffee.api))
            implementation(project(module.feature.coffee.domain))
            implementation(project(module.feature.coffee.data))
            implementation(project(module.feature.coffee.impl))
            implementation(project(module.feature.profile.impl))
            implementation(project(module.feature.businessOwnership.api))
            implementation(project(module.feature.businessOwnership.domain))
            implementation(project(module.feature.businessOwnership.data))
            implementation(project(module.feature.businessOwnership.impl))
            implementation(project(module.feature.profile.api))
            implementation(project(module.feature.profile.domain))
            implementation(project(module.feature.profile.data))
            implementation(project(module.feature.settings.api))
            implementation(project(module.feature.settings.domain))
            implementation(project(module.feature.settings.data))
            implementation(project(module.feature.settings.impl))
            implementation(project(module.feature.roaster.api))
            implementation(project(module.feature.roaster.domain))
            implementation(project(module.feature.roaster.data))
            implementation(project(module.feature.roaster.impl))
            implementation(project(module.core.designSystem))
            implementation(project(module.core.session))
            implementation(project(module.core.datetime))
            implementation(libs.kotlinx.datetime)
            implementation(project(module.feature.favorites.domain))
            implementation(libs.posthog.kmp)
            implementation(project(module.core.database))
            implementation(project(module.core.network))
            implementation(project(module.feature.appUpdate.api))
            implementation(project(module.feature.auth.api))
            implementation(project(module.feature.community.api))
            implementation(project(module.feature.community.domain))
            implementation(project(module.feature.community.data))
            implementation(project(module.feature.community.impl))
            implementation(project(module.feature.contentReport.api))
            implementation(project(module.feature.contentReport.domain))
            implementation(project(module.feature.contentReport.data))
            implementation(project(module.feature.contentReport.impl))
            implementation(project(module.feature.contributions.api))
            implementation(project(module.feature.contributions.domain))
            implementation(project(module.feature.contributions.data))
            implementation(project(module.feature.contributions.impl))
            implementation(project(module.feature.discovery.api))
            implementation(project(module.feature.discovery.domain))
            implementation(project(module.feature.discovery.data))
            implementation(project(module.feature.favorites.data))
            implementation(project(module.feature.discovery.impl))
            implementation(project(module.feature.auth.domain))
            implementation(project(module.feature.auth.data))
            implementation(project(module.feature.auth.impl))
            implementation(project(module.feature.appUpdate.domain))
            implementation(project(module.feature.appUpdate.data))
            implementation(project(module.feature.appUpdate.impl))
            implementation(project(module.feature.authorBlocking.api))
            implementation(project(module.feature.authorBlocking.impl))
            implementation(project(module.feature.notifications.api))
            implementation(project(module.feature.notifications.impl))
            implementation(project(module.feature.notifications.data))
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(libs.compose.material3)
            implementation(compose.ui)
            implementation(libs.compose.ui.backhandler)
            implementation(compose.components.resources)
            implementation(compose.components.uiToolingPreview)
            implementation(compose.preview)
            implementation(libs.phosphor.icon)
            implementation(libs.haze)

            implementation(libs.androidx.navigation)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)

            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.websockets)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kamel)
            implementation(project(module.core.media))
            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.ktor.client.mock)
        }
        androidUnitTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
        }
        // Test the exact sandbox transport without adding it to the live APK or requiring a new test variant.
        androidUnitTest {
            kotlin.srcDir("src/androidSandbox/kotlin/com/coffeepeek/admin/sandbox/backend")
            kotlin.srcDir("src/androidSandbox/kotlin/com/coffeepeek/admin/sandbox/di")
            kotlin.srcDir("src/androidSandbox/kotlin/com/coffeepeek/admin/sandbox/packscan/geometry")
            kotlin.srcDir("src/androidSandbox/kotlin/com/coffeepeek/admin/sandbox/packscan/imaging")
        }
        androidInstrumentedTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.androidx.compose.ui.test.junit4)
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.room.runtime)
            implementation(libs.androidx.testExt.junit)
            implementation(libs.androidx.test.runner)
            implementation(libs.androidx.espresso.core)
        }
    }
}

val gitCommitCount: Provider<Int> = providers.exec {
    commandLine("git", "rev-list", "--count", "HEAD")
}.standardOutput.asText.map { it.trim().toIntOrNull() ?: 1 }

val appVersionConfig = providers.fileContents(
    rootProject.layout.projectDirectory.file("iosApp/Configuration/Shared.xcconfig")
).asText
val appBuildNumberOffset = appVersionConfig.map { config ->
    Regex("(?m)^BUILD_NUMBER_OFFSET = ([0-9]+)$")
        .find(config)?.groupValues?.get(1)?.toInt() ?: error("BUILD_NUMBER_OFFSET is required")
}
val appVersionCode: Provider<Int> = gitCommitCount.zip(appBuildNumberOffset) { count, offset -> count + offset }
val appVersionName: Provider<String> = appVersionConfig.map { config ->
    Regex("(?m)^MARKETING_VERSION = ([0-9]+\\.[0-9]+\\.[0-9]+)$")
        .find(config)?.groupValues?.get(1) ?: error("MARKETING_VERSION must use major.minor.patch")
}

tasks.register<PrintValueTask>("printVersionName") {
    group = "versioning"
    description = "Prints the Android version name."
    value.set(appVersionName)
}

tasks.register<PrintValueTask>("printVersionCode") {
    group = "versioning"
    description = "Prints the Android version code."
    value.set(appVersionCode.map(Int::toString))
}

val releaseKeystorePath = providers.environmentVariable("ANDROID_KEYSTORE_PATH")
val releaseKeystorePassword = providers.environmentVariable("ANDROID_KEYSTORE_PASSWORD")
val releaseKeyAlias = providers.environmentVariable("ANDROID_KEY_ALIAS")
val releaseKeyPassword = providers.environmentVariable("ANDROID_KEY_PASSWORD")
val releaseSigningConfigured = listOf(
    releaseKeystorePath,
    releaseKeystorePassword,
    releaseKeyAlias,
    releaseKeyPassword,
).all { !it.orNull.isNullOrBlank() }

val localPropertiesContent: Provider<String> = providers.fileContents(
    rootProject.layout.projectDirectory.file("local.properties")
).asText

fun localProperty(key: String): Provider<String> = localPropertiesContent.map { content ->
    Properties().apply { load(content.reader()) }.getProperty(key, "")
}.orElse("")

val googleWebClientId: Provider<String> = localProperty("GOOGLE_WEB_CLIENT_ID")
val apiBaseUrl: Provider<String> = providers.gradleProperty("apiBaseUrl").orElse(localProperty("API_BASE_URL"))
// Opt-in only: separate installation and storage when pointing at a private test backend.
val loyaltyLocal = providers.gradleProperty("loyaltyLocal").orNull == "true"
val loyaltyPilotQaUrl = providers.gradleProperty("loyaltyPilotQaUrl").orNull
require(!loyaltyLocal || loyaltyPilotQaUrl == null) { "Local and hosted Loyalty pilots are separate builds." }
if (loyaltyPilotQaUrl != null) {
    val endpoint = URI(loyaltyPilotQaUrl)
    require(endpoint.scheme == "https" && !endpoint.host.isNullOrBlank() &&
        endpoint.host.lowercase() !in setOf("api.coffeepeek.by", "coffeepeek.by") &&
        endpoint.rawUserInfo == null && endpoint.rawQuery == null && endpoint.rawFragment == null &&
        endpoint.path in setOf("", "/") && loyaltyPilotQaUrl == apiBaseUrl.get()) {
        "Loyalty pilot requires a private HTTPS origin matching -PapiBaseUrl; production is not supported."
    }
}
val postHogProjectToken: Provider<String> = providers.environmentVariable("POSTHOG_PROJECT_TOKEN")
    .orElse(localProperty("POSTHOG_PROJECT_TOKEN"))
    .map { value ->
        value.trim().also { require(it.isEmpty() || it.matches(Regex("phc_[A-Za-z0-9_-]+"))) {
            "POSTHOG_PROJECT_TOKEN must be a PostHog project ingestion token"
        } }
    }

android {
    namespace = Config.APPLICATION_ID
    // compileSdk stays at 37 (above targetSdk) for modern AndroidX/UI behaviour; lower only with a dependency audit.
    compileSdk = 37

    buildFeatures {
        buildConfig = true
    }

    defaultConfig {
        applicationId = Config.APPLICATION_ID
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        minSdk = Config.MIN_SDK
        targetSdk = Config.TARGET_SDK
        versionCode = appVersionCode.get()
        versionName = appVersionName.get()
        buildConfigField("boolean", "LOYALTY_PILOT", "false")
        buildConfigField("boolean", "LOYALTY_LOCAL", "false")
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"${googleWebClientId.get()}\"")
        buildConfigField("String", "API_BASE_URL", "\"${apiBaseUrl.get()}\"")
        buildConfigField("boolean", "POSTHOG_ENABLE_DEV", providers.gradleProperty("posthogEnableDev").map { (it == "true").toString() }.getOrElse("false"))
        buildConfigField("String", "POSTHOG_PROJECT_TOKEN", "\"${postHogProjectToken.get()}\"")
        // Shelf scanner models, downloaded on the first scan; files must match the size and SHA-256 pinned in ShelfScannerFiles.kt.
        buildConfigField("String", "SHELF_SEGMENTER_URL", "\"https://github.com/danielgatis/rembg/releases/download/v0.0.0/u2netp.onnx\"")
        buildConfigField("String", "SHELF_INPAINTER_URL", "\"https://huggingface.co/andraniksargsyan/migan/resolve/main/migan_pipeline_v2.onnx\"")
    }
    // Both offered languages must be available offline to the in-app picker in Play installs.
    bundle { language { enableSplit = false } }
    packaging {
        jniLibs {
            // Keep every supported ABI, but compress large scanner/map libraries in the APK.
            // Android extracts them at install time; this trades installed disk usage for download size.
            useLegacyPackaging = true
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    flavorDimensions += "delivery"
    productFlavors {
        create("play") {
            dimension = "delivery"
            buildConfigField("boolean", "APK_UPDATES_ENABLED", "false")
        }
        create("direct") {
            dimension = "delivery"
            buildConfigField("boolean", "APK_UPDATES_ENABLED", "true")
        }
    }
    signingConfigs {
        if (releaseSigningConfigured) {
            create("release") {
                storeFile = file(releaseKeystorePath.get())
                storePassword = releaseKeystorePassword.get()
                keyAlias = releaseKeyAlias.get()
                keyPassword = releaseKeyPassword.get()
            }
        }
    }
    sourceSets.getByName("debug") {
        if (loyaltyLocal) manifest.srcFile("src/loyaltyLocal/AndroidManifest.xml")
    }
    buildTypes {
        getByName("debug") {
            applicationIdSuffix = when { loyaltyLocal -> ".loyalty.local"; loyaltyPilotQaUrl != null -> ".loyalty.qa"; else -> ".debug" }
            versionNameSuffix = when { loyaltyLocal -> "-loyalty-local"; loyaltyPilotQaUrl != null -> "-loyalty-qa"; else -> "-debug" }
            if (loyaltyLocal) {
                buildConfigField("boolean", "LOYALTY_LOCAL", "true")
                buildConfigField("boolean", "APK_UPDATES_ENABLED", "false")
                buildConfigField("String", "API_BASE_URL", "\"https://loyalty.local.invalid\"")
                buildConfigField("String", "POSTHOG_PROJECT_TOKEN", "\"\"")
            }
            if (loyaltyPilotQaUrl != null) {
                buildConfigField("boolean", "LOYALTY_PILOT", "true")
                buildConfigField("boolean", "APK_UPDATES_ENABLED", "false")
                buildConfigField("String", "POSTHOG_PROJECT_TOKEN", "\"\"")
            }
            // Distribution uses a stable signing key; local builds keep the usual debug key.
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
            // Normal backend/session, but no release OAuth flow in debug builds.
            buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"\"")
        }
        create("sandbox") {
            initWith(getByName("debug"))
            buildConfigField("boolean", "LOYALTY_PILOT", "false")
            buildConfigField("boolean", "LOYALTY_LOCAL", "false")
            applicationIdSuffix = ".sandbox"
            versionNameSuffix = "-sandbox"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "debug"
            buildConfigField("boolean", "APK_UPDATES_ENABLED", "false")
            buildConfigField("String", "API_BASE_URL", "\"https://sandbox.coffeepeek.invalid\"")
            buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"\"")
            buildConfigField("String", "POSTHOG_PROJECT_TOKEN", "\"\"")
            buildConfigField("boolean", "POSTHOG_ENABLE_DEV", "false")
        }
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }
    compileOptions {
        sourceCompatibility = Config.JAVA_VERSION
        targetCompatibility = Config.JAVA_VERSION
    }
}

kotlin.applyDefaultHierarchyTemplate()
kotlin.sourceSets {
    val androidSandbox = create("androidSandbox") {
        dependsOn(getByName("androidMain"))
        dependencies {
            implementation(libs.ktor.client.mock)
            // Coffee-pack scan probe: U2-Net-p and MI-GAN run on ONNX Runtime; the models are pushed to the device, not bundled.
            implementation(libs.onnxruntime.android)
        }
    }
    matching { it.name in setOf("androidDirectSandbox", "androidPlaySandbox") }.all {
        dependsOn(androidSandbox)
    }
}

// The website/Firebase channel ships one APK for ARM phones. Keep x86 native
// libraries in Debug for emulators and in the Play bundle for ChromeOS devices.
androidComponents.beforeVariants(androidComponents.selector().withName("playDebug")) {
    if (loyaltyLocal) it.enable = false
}

androidComponents.onVariants(androidComponents.selector().withName("directRelease")) { variant ->
    variant.packaging.jniLibs.excludes.addAll("**/x86/**", "**/x86_64/**")
}

// Reuse the app graph with isolated ports, never the production Application/services.
androidComponents.onVariants(androidComponents.selector().withBuildType("sandbox")) { variant ->
    tasks.matching { it.name == "process${variant.name.replaceFirstChar { it.uppercaseChar() }}GoogleServices" }
        .configureEach { enabled = false }
    val runtimeVerification = tasks.register<VerifyApkRuntimeClassesTask>("verify${variant.name.replaceFirstChar { it.uppercaseChar() }}RuntimeClasses") {
        apkDirectory.set(variant.artifacts.get(SingleArtifact.APK))
        requiredClasses.set(listOf("com.coffeepeek.admin.sandbox.SandboxActivity",
            "com.coffeepeek.admin.di.favorites.ServerFavoritesModuleKt",
            "com.coffeepeek.core.session.SessionReader",
            "com.coffeepeek.core.session.SessionStore",
            "com.coffeepeek.core.media.ImageUrlFetcher",
            "com.coffeepeek.core.media.ImageEnvironment",
            "com.coffeepeek.core.designsystem.component.CoffeePeekImageKt",
            "com.coffeepeek.core.designsystem.component.CoffeePeekPhotoViewerKt",
            "com.coffeepeek.core.designsystem.component.CoffeePeekBrandedImageKt",
            "com.coffeepeek.core.designsystem.component.CoffeePeekLoadErrorContentKt",
            "com.coffeepeek.core.designsystem.component.CoffeePeekPriceLevelSliderKt",
            "com.coffeepeek.feature.shop.api.PublicShopPreviews",
            "com.coffeepeek.feature.shop.api.PublicShopPreview",
            "com.coffeepeek.feature.shop.data.repository.PublicShopPreviewsFactoryKt",
            "com.coffeepeek.feature.roaster.api.PublicRoasterCatalog",
            "com.coffeepeek.feature.roaster.data.repository.PublicRoasterCatalogFactoryKt",
            "com.coffeepeek.feature.discovery.api.MapOpeningHours",
            "com.coffeepeek.core.designsystem.component.CoffeePeekPhotoSourceSheetKt",
            "com.coffeepeek.core.designsystem.component.CoffeePeekMapControlButtonKt",
            "com.coffeepeek.feature.contributions.api.ContributionPhotoPicker",
            "com.coffeepeek.feature.contributions.api.ContributionMapCanvas",
            "com.coffeepeek.feature.contributions.impl.AddShopEntryImplKt",
            "com.coffeepeek.feature.contributions.impl.AddRoasterEntryImplKt",
            "com.coffeepeek.feature.contributions.impl.ChangeEditorEntryImplKt",
            "com.coffeepeek.feature.contributions.impl.ui.map.ContributionMapPickerKt",
            "com.coffeepeek.admin.di.contributions.AppContributionPhotoPicker",
            "com.coffeepeek.feature.authorblocking.api.AuthorBlockingEntry",
            "com.coffeepeek.feature.authorblocking.impl.AuthorBlockingApiImplKt",
            "com.coffeepeek.admin.di.ownership.BusinessOwnershipModuleKt",
            "com.coffeepeek.feature.ownership.impl.BusinessOwnershipEntryImplKt",
            "com.coffeepeek.feature.ownership.impl.ui.OwnershipViewModel",
            "com.coffeepeek.admin.sandbox.backend.SandboxBackend", "com.coffeepeek.admin.sandbox.SandboxApplication",
            "com.coffeepeek.feature.homecheckin.data.repository.HomePreparationRepositoryFactoryKt",
            "com.coffeepeek.admin.ui.Navigator",
            "com.coffeepeek.admin.di.leaderboard.LeaderboardModuleKt",
            "com.coffeepeek.feature.leaderboard.impl.LeaderboardEntryImplKt",
            "com.coffeepeek.feature.leaderboard.data.repository.LeaderboardRepositoryFactoryKt"))
    }
    val manifest = variant.artifacts.get(SingleArtifact.MERGED_MANIFEST)
    val verification = tasks.register("verify${variant.name.replaceFirstChar { it.uppercaseChar() }}Isolation") {
        inputs.file(manifest)
        doLast {
            val xml = manifest.get().asFile.readText()
            check("android.permission.INTERNET" !in xml) { "Sandbox must not have network permission" }
            check("com.coffeepeek.admin.MainActivity" !in xml) { "Sandbox must not launch the production root" }
            check("com.coffeepeek.admin.CoffeePeekApplication" !in xml) { "Sandbox must not start production DI/services" }
            check("com.google.firebase.provider.FirebaseInitProvider" !in xml) { "Sandbox must not initialize Firebase" }
            check("com.coffeepeek.admin.notifications.CoffeePeekMessagingService" !in xml) { "Sandbox must not start production push" }
            check("com.coffeepeek.admin.sandbox.SandboxActivity" in xml) { "Missing Sandbox entry" }
            check("com.coffeepeek.admin.sandbox.SandboxApplication" in xml) { "Missing isolated Sandbox bootstrap" }
        }
    }
    tasks.matching { it.name == "assemble${variant.name.replaceFirstChar { it.uppercaseChar() }}" }.configureEach {
        finalizedBy(verification, runtimeVerification)
    }
}

dependencies {
    debugImplementation(compose.uiTooling)
    // Plain Compose test host: no MainActivity startup/splash or real root navigation.
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

// Debug variants are not minified: startup DI classes must exist as definitions in the APK.
androidComponents {
    onVariants(selector().withBuildType("debug")) { variant ->
        val variantName = variant.name.replaceFirstChar { it.uppercaseChar() }
        val verification = tasks.register<VerifyApkRuntimeClassesTask>("verify${variantName}RuntimeClasses") {
            group = "verification"
            description = "Checks startup class definitions inside the ${variant.name} APK."
            apkDirectory.set(variant.artifacts.get(SingleArtifact.APK))
            forbiddenClassPrefixes.set(listOf("com.coffeepeek.admin.sandbox.", "io.ktor.client.engine.mock."))
            requiredClasses.set(listOf(
                    "com.coffeepeek.admin.di.favorites.ServerFavoritesModuleKt",
                "com.coffeepeek.core.session.SessionReader",
                "com.coffeepeek.core.session.SessionStore",
                "com.coffeepeek.core.media.ImageUrlFetcher",
                "com.coffeepeek.core.media.ImageEnvironment",
                "com.coffeepeek.core.designsystem.component.CoffeePeekImageKt",
                "com.coffeepeek.core.designsystem.component.CoffeePeekPhotoViewerKt",
                "com.coffeepeek.core.designsystem.component.CoffeePeekBrandedImageKt",
                "com.coffeepeek.core.designsystem.component.CoffeePeekLoadErrorContentKt",
                "com.coffeepeek.core.designsystem.component.CoffeePeekPriceLevelSliderKt",
                "com.coffeepeek.feature.shop.api.PublicShopPreviews",
                "com.coffeepeek.feature.shop.api.PublicShopPreview",
                "com.coffeepeek.feature.shop.data.repository.PublicShopPreviewsFactoryKt",
                "com.coffeepeek.feature.roaster.api.PublicRoasterCatalog",
                "com.coffeepeek.feature.roaster.data.repository.PublicRoasterCatalogFactoryKt",
                "com.coffeepeek.feature.discovery.api.MapOpeningHours",
                "com.coffeepeek.core.designsystem.component.CoffeePeekPhotoSourceSheetKt",
                "com.coffeepeek.core.designsystem.component.CoffeePeekMapControlButtonKt",
                "com.coffeepeek.feature.contributions.api.ContributionPhotoPicker",
                "com.coffeepeek.feature.contributions.api.ContributionMapCanvas",
                "com.coffeepeek.feature.contributions.impl.AddShopEntryImplKt",
                "com.coffeepeek.feature.contributions.impl.AddRoasterEntryImplKt",
                "com.coffeepeek.feature.contributions.impl.ChangeEditorEntryImplKt",
                "com.coffeepeek.feature.contributions.impl.ui.map.ContributionMapPickerKt",
                "com.coffeepeek.admin.di.contributions.AppContributionPhotoPicker",
                "com.coffeepeek.feature.authorblocking.api.AuthorBlockingEntry",
                "com.coffeepeek.feature.authorblocking.impl.AuthorBlockingApiImplKt",
                "com.coffeepeek.core.session.DefaultSessionStore",
                "com.coffeepeek.admin.auth.SessionRealtimeManager",
                "com.coffeepeek.admin.di.ownership.BusinessOwnershipModuleKt",
                "com.coffeepeek.feature.ownership.impl.BusinessOwnershipEntryImplKt",
                "com.coffeepeek.feature.ownership.impl.ui.OwnershipViewModel",
                "com.coffeepeek.admin.di.roaster.RoasterModuleKt",
                "com.coffeepeek.admin.di.leaderboard.LeaderboardModuleKt",
                "com.coffeepeek.feature.leaderboard.impl.LeaderboardEntryImplKt",
                "com.coffeepeek.feature.leaderboard.data.repository.LeaderboardRepositoryFactoryKt",
                "com.coffeepeek.admin.di.roaster.FeatureRoasterScreenRenderer",
                "com.coffeepeek.admin.di.community.FeatureCommunityScreenRenderer",
                "com.coffeepeek.admin.di.community.CommunityFeatureScreenRendererKt",
                "com.coffeepeek.feature.community.impl.CommunityEntryImplKt",
                "com.coffeepeek.admin.di.discovery.FeatureDiscoveryScreenRenderer",
                "com.coffeepeek.admin.di.discovery.FeatureDiscoveryScreenRendererKt",
                "com.coffeepeek.feature.discovery.impl.DiscoveryEntriesImplKt",
                "com.coffeepeek.feature.discovery.api.CheckInShopPickerEntry",
                "com.coffeepeek.feature.contentreport.api.ContentReportEntry",
                "com.coffeepeek.feature.contentreport.data.repository.ContentReportRepositoryFactoryKt",
                "com.coffeepeek.feature.contentreport.impl.ContentReportApiImplKt",
                "com.coffeepeek.admin.di.contentreport.FeatureContentReportRenderer",
                "com.coffeepeek.feature.checkinhistory.api.ProfileHistoryEntry",
                "com.coffeepeek.feature.checkinhistory.impl.ProfileHistoryApiImplKt",
                "com.coffeepeek.admin.di.checkinhistory.FeatureProfileActivityRenderer",
                "com.coffeepeek.core.designsystem.component.CoffeePeekActivityWeekKt",
                "com.coffeepeek.feature.discovery.impl.CheckInShopPickerApiImplKt",
                "com.coffeepeek.admin.di.discovery.FeatureCheckInShopPickerRenderer",
                "com.coffeepeek.admin.di.discovery.CheckInShopPickerNavigation",
                "com.coffeepeek.admin.di.favorites.ServerFavoriteShopsRepository",
                "com.coffeepeek.admin.di.coffee.FeatureCoffeeScreenRenderer",
                "com.coffeepeek.admin.di.coffee.CoffeeCatalogueScreenRendererKt",
                "com.coffeepeek.admin.di.coffee.CoffeeModuleKt",
                "com.coffeepeek.feature.coffee.impl.CoffeeListApiImplKt",
                "com.coffeepeek.feature.coffee.impl.CoffeeDetailApiImplKt",
                "com.coffeepeek.admin.di.profile.FeatureOwnProfileScreenRenderer",
                "com.coffeepeek.admin.di.profile.FeaturePublicProfileScreenRenderer",
                "com.coffeepeek.admin.di.profile.FeatureAccountScreenRenderer",
                "com.coffeepeek.feature.profile.impl.OwnProfileEntryImplKt",
                "com.coffeepeek.feature.profile.impl.PublicProfileEntryImplKt",
                "com.coffeepeek.feature.profile.impl.EditProfileEntryImplKt",
                "com.coffeepeek.feature.roaster.impl.RoasterEntryImplsKt",
                "com.coffeepeek.feature.roaster.data.repository.RoasterRepositoryFactoryKt",
                "com.coffeepeek.feature.favorites.data.repository.RemoteAccountFavorites",
                "com.coffeepeek.admin.di.shop.ShopCheckInModuleKt",
                "com.coffeepeek.admin.di.shop.FeatureShopCheckInFormRenderer",
                "com.coffeepeek.admin.di.shop.FeatureShopDetailScreenRenderer",
                "com.coffeepeek.admin.di.shop.FeatureShopCheckInListScreenRenderer",
                "com.coffeepeek.admin.di.FeatureShopReportScreenRenderer",
                "com.coffeepeek.admin.di.FeatureShopMenuGalleryScreenRenderer",
                "com.coffeepeek.admin.di.shop.SessionShopCheckInEntry",
                "com.coffeepeek.admin.di.shop.ShopCheckInSession",
                "com.coffeepeek.feature.shop.api.ShopCheckInCreateEntry",
                "com.coffeepeek.feature.shop.domain.repository.ShopCheckInRepository",
                "com.coffeepeek.feature.shop.data.repository.ShopCheckInRepositoryFactoryKt",
                "com.coffeepeek.feature.shop.impl.ShopCheckInCreateApiImplKt",
                "com.coffeepeek.admin.di.checkinhistory.CheckInHistoryModuleKt",
                "com.coffeepeek.admin.di.checkinhistory.AppCheckInHistoryCalendar",
                "com.coffeepeek.admin.di.checkinhistory.FeatureHomeCheckInDetailRenderer",
                "com.coffeepeek.feature.profile.api.OwnProfileHistory",
                "com.coffeepeek.admin.di.checkinhistory.CheckInHistorySession",
                "com.coffeepeek.admin.di.checkinhistory.HistoryHomeBridge",
                "com.coffeepeek.admin.di.checkinhistory.HistoryHomeEditorFactoryKt",
                "com.coffeepeek.feature.checkinhistory.data.repository.CheckInHistoryRepositoryFactoryKt",
                "com.coffeepeek.feature.checkinhistory.impl.HistoryCalendarProviderFactoryKt",
                "com.coffeepeek.feature.checkinhistory.impl.ui.CombinedHistoryViewModel",
                "com.coffeepeek.feature.homecheckin.data.repository.HomePreparationRepositoryFactoryKt",
                "com.coffeepeek.admin.di.checkinhistory.HomeHistoryReaderAdapter",
                "com.coffeepeek.feature.homecheckin.domain.repository.HomePreparationReader",
                "com.coffeepeek.feature.homecheckin.domain.model.HomePreparation",
                "com.coffeepeek.feature.homecheckin.api.HomeCheckInEditorEntry",
                "com.coffeepeek.feature.homecheckin.api.HomeCheckInDetailEntry",
                "com.coffeepeek.feature.homecheckin.impl.HomeCheckInEditorApiImplKt",
                "com.coffeepeek.feature.homecheckin.impl.HomeCheckInApiImplKt",
                "com.coffeepeek.feature.homecheckin.impl.ui.HomeCheckInEditorViewModel",
                "com.coffeepeek.admin.di.homecheckin.HomeCheckInEditorKt",
                "com.coffeepeek.admin.di.homecheckin.AppHomeCheckInRepository",
                "com.coffeepeek.admin.di.homecheckin.AppHomeCheckInPhotoPicker",
                "com.coffeepeek.admin.ui.screen.checkins.CheckInCreateFlowRenderer",
                "com.coffeepeek.admin.di.homecheckin.HomeCheckInModuleKt",
                "com.coffeepeek.admin.di.homecheckin.FeatureCheckInCreateFlowRenderer",
                "com.coffeepeek.admin.di.CheckInRendererFactories",
                "com.coffeepeek.admin.di.CheckInRendererFactoriesKt",
                "com.coffeepeek.admin.di.homecheckin.GlobalCheckInFlow",
                "com.coffeepeek.feature.homecheckin.api.CheckInCreatePickerEntry",
                "com.coffeepeek.feature.homecheckin.impl.CheckInCreatePickerApiImplKt",
                "com.coffeepeek.feature.checkinhistory.domain.repository.HomeHistoryReader",
            ))
        }
        tasks.matching { it.name == "assemble$variantName" }.configureEach { finalizedBy(verification) }
    }
}
