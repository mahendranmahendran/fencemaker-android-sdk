plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "app.fencemaker.sdk"
    compileSdk = 37

    defaultConfig {
        // Floor follows org.traccar:traccar-client-sdk (minSdk 24 in its 1.1.3 manifest).
        minSdk = 24
        consumerProguardFiles("consumer-rules.pro")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        // java.time.Instant is in the public API; minSdk 24 predates it (API 26).
        isCoreLibraryDesugaringEnabled = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    // implementation, not api: the Traccar dependency stays hidden behind FencemakerTracker.
    implementation(libs.traccar.client.sdk)
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(libs.junit)
    testImplementation(libs.mockk)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.org.json)
    implementation(libs.androidx.core.ktx)
}
