import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    jacoco
}

// Firebase (play flavor only) is only wired in once the project's google-services.json has
// been dropped into app/: without it the plugin fails the build, and the app runs without push.
if (file("google-services.json").exists()) {
    pluginManager.apply(libs.plugins.google.services.get().pluginId)
}

// Release signing with the upload key (Play App Signing signs the published app): the
// keystore.properties file at the root of the project (storeFile, storePassword, keyAlias,
// keyPassword; never committed), else the environment of the CI (ANDROID_KEYSTORE_FILE,
// ANDROID_KEYSTORE_PASSWORD, ANDROID_KEY_ALIAS, ANDROID_KEY_PASSWORD). Without any of them,
// the release build is not signed.
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

fun signingValue(property: String, variable: String): String? =
    keystoreProperties.getProperty(property) ?: System.getenv(variable)

val releaseKeystore = signingValue("storeFile", "ANDROID_KEYSTORE_FILE")

android {
    namespace = "org.carbure.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "org.carbure.app"
        minSdk = 31
        targetSdk = 36
        // Both changed for each release, versionCode + 1: each upload to Google Play needs a
        // greater one. The release workflow checks them against the tag vX.Y.Z, and F-Droid
        // reads them here (literal values)
        versionCode = 109
        versionName = "1.14.2"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // play: Google Play, push by Firebase Cloud Messaging. foss: F-Droid, without any Google
    // library, so without push (Firebase only in src/play and the play dependencies)
    flavorDimensions += "distribution"
    productFlavors {
        create("play") { dimension = "distribution" }
        create("foss") { dimension = "distribution" }
    }

    // F-Droid refuses APKs carrying the dependency list encrypted for Google Play; the App
    // Bundle keeps it, for the SDK warnings of the Play Console
    dependenciesInfo {
        includeInApk = false
        includeInBundle = true
    }

    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = file(releaseKeystore)
                storePassword = signingValue("storePassword", "ANDROID_KEYSTORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "ANDROID_KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "ANDROID_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            // Records the coverage of the unit tests, read by jacocoUnitTestReport
            enableUnitTestCoverage = true
        }
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

// Server compatibility tests (e2e/run.sh, see e2e/README.md): the URL of the test server is
// given by -Pcarbure.e2e.server; without it ServerCompatibilityTest is skipped. The URL is an
// input of the task, so a run without server is never taken for one with.
tasks.withType<Test>().configureEach {
    val e2eServer = providers.gradleProperty("carbure.e2e.server").orElse("")
    inputs.property("carbureE2eServer", e2eServer)
    systemProperty("carbure.e2e.server", e2eServer.get())
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
        // Annotations of constructor properties (@StringRes, @ApplicationContext) apply to the
        // parameter and the property, the coming default of Kotlin
        freeCompilerArgs.add("-Xannotation-default-target=param-property")
    }
}

// The foss flavor is for F-Droid, which refuses the proprietary libraries of Google:
// `./gradlew checkFossDependencies` fails if its release build depends on one
androidComponents {
    onVariants(selector().withFlavor("distribution" to "foss").withBuildType("release")) { variant ->
        val modules = variant.runtimeConfiguration.incoming.artifacts.resolvedArtifacts.map { artifacts ->
            artifacts.map { it.id.componentIdentifier.displayName }
        }
        tasks.register("checkFossDependencies") {
            group = "verification"
            description = "Fails if the foss release build depends on a proprietary library of Google."
            doLast {
                val nonFree = Regex("^com\\.google\\.(firebase|android\\.gms|android\\.play)[.:]|play-services")
                val found = modules.get().filter { nonFree.containsMatchIn(it) }
                check(found.isEmpty()) { "The foss flavor depends on Google libraries: $found" }
                println("foss release: ${modules.get().size} libraries, none of Google's proprietary ones")
            }
        }
    }
}

// Coverage of the unit tests on the logic of the app (play flavor, the one with all the code):
// view models, data, network, services and models. Left out: the Compose UI (covered by the
// screen checks, not by JVM tests), the wrappers of the Android and Firebase platform, and the
// code generated by Hilt and kotlinx.serialization. `./gradlew jacocoUnitTestCoverageCheck`
// fails under 90 % of the lines.
val coverageExclusions = listOf(
    // Generated
    "**/R.class", "**/R\$*.class", "**/BuildConfig.*",
    "**/*\$\$serializer.class", "**/*_Factory*.class", "**/*_HiltModules*.class",
    "**/*_MembersInjector.class", "**/Hilt_*.class", "**/Dagger*.class",
    // Compose UI: screens, components, theme, navigation routes and layout constants
    "**/ComposableSingletons*.class", "**/*ScreenKt*.class", "**/*ScreensKt*.class",
    "**/CarbureAppKt*.class", "**/*Route.class", "**/*Route\$*.class", "**/*Layout.class",
    "**/MfaDialogsKt*.class", "**/ServerLinkDialogKt*.class", "**/AppearanceSectionKt*.class",
    "**/BudgetEditorKt*.class", "**/BudgetGraphKt*.class", "**/BudgetRowKt*.class",
    "**/TransactionRowKt*.class", "**/TransactionListKt*.class", "**/TransactionsTabKt*.class",
    "**/TrendChartKt*.class", "**/MainTab.class", "**/shared/components/**",
    "**/shared/theme/ThemeKt*.class", "**/shared/theme/TypeKt*.class", "**/shared/theme/CarbureText.class",
    // Android and Firebase platform
    "**/MainActivity*.class", "**/CarbureApplication*.class", "**/CarbureMessagingService*.class",
    "**/FirebasePushProvider*.class", "**/PushModule*.class",
    "**/DeviceService*.class", "**/KeystoreCredentialStore*.class", "**/SystemBiometricAuthService*.class",
    "**/NetworkModule*.class", "**/ServicesModule*.class", "**/FeedbackKt*.class",
)

val coverageClasses = layout.buildDirectory.dir("tmp/kotlin-classes/playDebug").map {
    fileTree(it) { exclude(coverageExclusions) }
}
val coverageSources = listOf("src/main/java", "src/play/java")
val coverageData = layout.buildDirectory.file("outputs/unit_test_code_coverage/playDebugUnitTest/testPlayDebugUnitTest.exec")

val jacocoUnitTestReport = tasks.register<JacocoReport>("jacocoUnitTestReport") {
    group = "verification"
    description = "Coverage report of the debug unit tests on the logic of the app."
    dependsOn("testPlayDebugUnitTest")
    classDirectories.setFrom(coverageClasses)
    sourceDirectories.setFrom(coverageSources)
    executionData.setFrom(coverageData)
    reports {
        html.required = true
        xml.required = true
    }
}

tasks.register<JacocoCoverageVerification>("jacocoUnitTestCoverageCheck") {
    group = "verification"
    description = "Fails when the unit tests cover less than 90 % of the lines of the logic of the app."
    dependsOn(jacocoUnitTestReport)
    // The classes are read where the Kotlin plugin writes them: if that folder moves (built-in
    // Kotlin of AGP 10), fail instead of passing without measuring anything
    doFirst {
        check(!coverageClasses.get().isEmpty) {
            "No compiled class under build/tmp/kotlin-classes/playDebug: update coverageClasses"
        }
    }
    classDirectories.setFrom(coverageClasses)
    sourceDirectories.setFrom(coverageSources)
    executionData.setFrom(coverageData)
    violationRules {
        rule {
            limit {
                counter = "LINE"
                minimum = "0.90".toBigDecimal()
            }
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.fragment)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.biometric)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)

    // Push of the play flavor: never in foss (checkFossDependencies)
    "playImplementation"(platform(libs.firebase.bom))
    "playImplementation"(libs.firebase.messaging)
    "playImplementation"(libs.kotlinx.coroutines.play.services)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
