// AGP compiles Kotlin itself, with the newest version it finds here.
buildscript { dependencies { classpath(libs.kotlin.gradle) } }

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.spotless) apply false
}
