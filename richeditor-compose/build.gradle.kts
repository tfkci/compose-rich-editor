@file:OptIn(ExperimentalWasmDsl::class)

import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.androidLibrary)
    alias(libs.plugins.bcv)
    id("module.publication")
}

kotlin {
    explicitApi()
    applyDefaultHierarchyTemplate()

    androidTarget {
        publishLibraryVariants("release")
        @OptIn(ExperimentalKotlinGradlePluginApi::class)
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    jvm("desktop") {
        @OptIn(ExperimentalKotlinGradlePluginApi::class)
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    js {
        browser {
            testTask {
                enabled = false
            }
        }
    }

    wasmJs {
        browser {
            testTask {
                enabled = true
            }
        }
    }

    iosArm64()
    iosSimulatorArm64()

    sourceSets.commonMain.dependencies {
        implementation(libs.compose.runtime)
        implementation(libs.compose.foundation)
        implementation(libs.compose.material)
        implementation(libs.compose.material3)

        // HTML parsing library
        implementation(libs.ksoup.html)
        implementation(libs.ksoup.entities)

        // Markdown parsing library
        implementation(libs.jetbrains.markdown)
    }

    // androidx.compose.ui.platform.AndroidClipboard is an `internal` class up to ui 1.11 but a public interface
    // from ui 1.12. Foundation 1.12's text-selection toolbar calls Clipboard.nativeClipboard, which only accepts
    // AndroidClipboard instances, so the Android clipboard wrapper has to implement it. Android consumers
    // therefore need ui >= 1.12 (Gradle's consistent resolution forbids a compile-only override).
    sourceSets.androidMain.dependencies {
        implementation("androidx.compose.ui:ui-android:1.12.1")
    }

    sourceSets.named("androidUnitTest").configure {
        dependencies {
            implementation(kotlin("test"))
            implementation("androidx.compose.ui:ui-android:1.12.1")
        }
    }

    sourceSets.commonTest.dependencies {
        implementation(kotlin("test"))
        implementation(libs.compose.ui.test)
    }

    sourceSets.named("desktopTest").dependencies {
        implementation(libs.compose.ui.test.junit4)
        implementation(compose.desktop.currentOs)
    }
}

android {
    namespace = "com.mohamedrejeb.richeditor.compose"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        minSdk = libs.versions.android.minSdk.get().toInt()
        consumerProguardFile("proguard-rules.pro")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

apiValidation {
    @OptIn(kotlinx.validation.ExperimentalBCVApi::class)
    klib {
        enabled = true
    }
}
// ui 1.12 (needed to implement AndroidClipboard, see androidMain dependencies) declares minAgpVersion 9.1, but this
// library is still built with AGP 8.x. The check only guards apps that dex those dependencies; consumers (Daynote)
// build with AGP 9, so skip it for this library module.
tasks.matching { it.name.matches(Regex("check.*AarMetadata")) }.configureEach { enabled = false }
