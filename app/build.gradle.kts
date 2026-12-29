import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.androidx.room)
}

// The one place to change the version. CLAUDE.md explains when to raise which part.
val versionMajor = 0
val versionMinor = 15
val versionFix = 15

// Open Library asks who is calling. The address is private, so it is only in local.properties.
val openLibraryContact = providers
    .fileContents(rootProject.layout.projectDirectory.file("local.properties")).asText
    .map { Properties().apply { load(it.reader()) }.getProperty("openLibrary.contact").orEmpty().trim() }
    .getOrElse("")
require(openLibraryContact.none { it == '"' || it == '\\' || it.isISOControl() }) { "openLibrary.contact is not an address" }

android {
    namespace = "app.shelf.books"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "app.shelf.books"
        minSdk = 36
        targetSdk = 37
        versionCode = versionMajor * 10000 + versionMinor * 100 + versionFix + 1
        // Zeros are dropped from the end only: 1.3.0 is "1.3", 0.10.0 is "0.10".
        versionName = "$versionMajor.$versionMinor.$versionFix".removeSuffix(".0").removeSuffix(".0")

        buildConfigField("String", "OPEN_LIBRARY_CONTACT", "\"$openLibraryContact\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        buildConfig = true
        compose = true
    }
    testOptions {
        // Screen tests run on the computer with Robolectric, so they need the app's resources.
        unitTests.isIncludeAndroidResources = true
    }
}

room {
    // A record of the tables for every database version. Migration tests need it, so it is committed.
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.compose)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.work.runtime)
    implementation(libs.coil.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.zxing.cpp)
    ksp(libs.androidx.room.compiler)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.junit)
    testImplementation(libs.androidx.work.testing)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
