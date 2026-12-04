plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "app.fencemaker.sdk.compose"
    compileSdk = 37

    defaultConfig {
        minSdk = 24
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        // FencemakerStatus exposes java.time.Instant; minSdk 24 predates it (API 26).
        isCoreLibraryDesugaringEnabled = true
    }
}

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    // The composables take and read FencemakerStatus, so :sdk is part of this module's public surface.
    api(project(":sdk"))

    // Compose is exposed because the public composables take Modifier/Color; hosts must be able to see them.
    api(platform(libs.androidx.compose.bom))
    api(libs.androidx.compose.ui)
    api(libs.androidx.compose.foundation)
    api(libs.androidx.compose.material3)

    implementation(libs.kotlinx.coroutines.core)
}

dependencies {
    testImplementation(libs.junit)
}
