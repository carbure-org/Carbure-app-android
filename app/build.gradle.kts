import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

buildscript {
    dependencies {
        if (file("google-services.json").exists()) {
            classpath(libs.google.services.gradle)
        }
    }
}

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    jacoco
    alias(libs.plugins.detekt)
}

// Firebase (play flavor only) is only wired in once the project's google-services.json has
// been dropped into app/: without it the plugin fails the build, and the app runs without push.
// Without the file (CI of the pull requests, F-Droid), the plugin of Google is not even
// downloaded: nothing to remove from the build files to build foss.
if (file("google-services.json").exists()) {
    pluginManager.apply("com.google.gms.google-services")
}

// Release signing, never committed: the keystore.properties file at the root of the project,
// else the environment of the CI. Without them, the release build is not signed (how F-Droid
// builds foss, before comparing its APK with the one of the GitHub release).
// - play: the upload key (Play App Signing signs the published app): storeFile, storePassword,
//   keyAlias, keyPassword, or ANDROID_KEYSTORE_FILE, ANDROID_KEYSTORE_PASSWORD,
//   ANDROID_KEY_ALIAS, ANDROID_KEY_PASSWORD.
// - foss: its own key, the one F-Droid distributes (reproducible builds): the same names with
//   the prefix foss. (foss.storeFile...) or ANDROID_FOSS_ (ANDROID_FOSS_KEYSTORE_FILE...).
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

fun signingValue(property: String, variable: String): String? =
    keystoreProperties.getProperty(property) ?: System.getenv(variable)

val releaseKeystore = signingValue("storeFile", "ANDROID_KEYSTORE_FILE")
val fossReleaseKeystore = signingValue("foss.storeFile", "ANDROID_FOSS_KEYSTORE_FILE")

android {
    namespace = "org.carbure.app"
    // 37.1: the Compose 1.13 libraries require it
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "org.carbure.app"
        minSdk = 31
        targetSdk = 36
        // Both changed for each release, versionCode + 1: each upload to Google Play needs a
        // greater one. The release workflow checks them against the tag vX.Y.Z, and F-Droid
        // reads them here (literal values)
        versionCode = 111
        versionName = "1.15.1"

        // Device tests (app/src/androidTest), each in its own instrumentation by the orchestrator,
        // with the data of the app cleared before it: every test starts from a fresh install
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        testInstrumentationRunnerArguments["clearPackageData"] = "true"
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
        if (fossReleaseKeystore != null) {
            create("fossRelease") {
                storeFile = file(fossReleaseKeystore)
                storePassword = signingValue("foss.storePassword", "ANDROID_FOSS_KEYSTORE_PASSWORD")
                keyAlias = signingValue("foss.keyAlias", "ANDROID_FOSS_KEY_ALIAS")
                keyPassword = signingValue("foss.keyPassword", "ANDROID_FOSS_KEY_PASSWORD")
            }
        }
    }

    // play: Google Play, push by Firebase Cloud Messaging. foss: F-Droid, without any Google
    // library, so without push (Firebase only in src/play and the play dependencies). Each
    // signs its release with its own key; debug keeps the debug key of its build type.
    flavorDimensions += "distribution"
    productFlavors {
        create("play") {
            dimension = "distribution"
            signingConfig = signingConfigs.findByName("release")
        }
        create("foss") {
            dimension = "distribution"
            signingConfig = signingConfigs.findByName("fossRelease")
        }
    }

    // Neither carries the dependency list encrypted for Google, which F-Droid refuses and whose
    // content cannot be checked
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    buildTypes {
        debug {
            // Records the coverage of the unit tests, read by jacocoUnitTestReport
            enableUnitTestCoverage = true
        }
        release {
            // Signed by the key of the flavor (productFlavors). Reproducible build: no
            // META-INF/version-control-info.textproto (git commit, absent from a source
            // tarball), so the APK only depends on the sources and the tools
            vcsInfo.include = false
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
        execution = "ANDROIDX_TEST_ORCHESTRATOR"
        animationsDisabled = true
    }

    // The fakes of the server, of the session and of the device, shared by the unit tests (JVM)
    // and the device tests (emulator)
    sourceSets {
        getByName("test").java.srcDir("src/sharedTest/java")
        getByName("androidTest").java.srcDir("src/sharedTest/java")
    }
}

// Static analysis: `./gradlew detekt` (in the CI). Default rules of detekt, Kotlin style of
// ktlint (IntelliJ style, .editorconfig) and rules of Compose, with the settings of the project
// in config/detekt/detekt.yml. Any finding fails the build: fix it, or suppress it where it is
// with @Suppress and the reason.
detekt {
    buildUponDefaultConfig = true
    config.setFrom(rootProject.file("config/detekt/detekt.yml"))
    parallel = true
}

tasks.withType<dev.detekt.gradle.Detekt>().configureEach {
    jvmTarget.set("17")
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
// view models, data, network, services and models. Left out: the Compose UI and the wrappers
// of the Android and Firebase platform (checked by the device tests of app/src/androidTest), and the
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
    "**/MfaDialogsKt*.class", "**/LoginFormsKt*.class", "**/ServerLinkDialogKt*.class", "**/AppearanceSectionKt*.class",
    "**/BudgetEditorKt*.class", "**/BudgetGraphKt*.class", "**/BudgetRowKt*.class",
    "**/TransactionRowKt*.class", "**/TransactionListKt*.class", "**/TransactionsTabKt*.class",
    "**/TrendChartKt*.class", "**/MainTab.class", "**/shared/components/**",
    "**/shared/theme/ThemeKt*.class", "**/shared/theme/TypeKt*.class", "**/shared/theme/CarbureText.class",
    // Android and Firebase platform
    "**/MainActivity*.class", "**/ScreenTestActivity*.class", "**/CarbureApplication*.class", "**/CarbureMessagingService*.class",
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
    // Hilt 2.61 reads Kotlin metadata up to 2.4: the version of the build replaces its own
    ksp(libs.kotlin.metadata.jvm)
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

    // Device tests (emulator): Compose screens, start of the app, Keystore, App Links
    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.rules)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    // Espresso, through which Compose waits for the device: the one of the Compose BOM fails on
    // Android 16 and later (InputManager.getInstance removed)
    androidTestImplementation(libs.androidx.test.espresso)
    androidTestUtil(libs.androidx.test.orchestrator)
    constraints {
        // AGP aligns the device tests with the runtime of the app, where concurrent-futures
        // comes at 1.1.0 (profileinstaller) since Compose 1.13; androidx.test 1.7 needs 1.2.0
        implementation(libs.androidx.concurrent.futures)
    }

    detektPlugins(libs.detekt.ktlint)
    detektPlugins(libs.compose.rules.detekt)
    testImplementation(libs.kotlinx.coroutines.test)
}
