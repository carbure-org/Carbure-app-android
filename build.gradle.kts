// Build tools only, never in the app: the Bouncy Castle of the Android Gradle plugin (signing of
// the APKs, lint) at a version without the known vulnerabilities of 1.80 (GHSA-9pwp-9qqc-pr26,
// GHSA-qp49-qgx5-5m26), until the plugin ships one
fun ResolutionStrategy.fixedBouncyCastle() = eachDependency {
    if (requested.group == "org.bouncycastle" && requested.name.endsWith("-jdk18on")) {
        useVersion("1.87")
        because("GHSA-9pwp-9qqc-pr26, GHSA-qp49-qgx5-5m26: fixed in 1.85")
    }
}

buildscript {
    configurations.classpath {
        resolutionStrategy.eachDependency {
            if (requested.group == "org.bouncycastle" && requested.name.endsWith("-jdk18on")) {
                useVersion("1.87")
                because("GHSA-9pwp-9qqc-pr26, GHSA-qp49-qgx5-5m26: fixed in 1.85")
            }
        }
    }
}

allprojects {
    configurations.configureEach { resolutionStrategy.fixedBouncyCastle() }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.roborazzi) apply false
}
