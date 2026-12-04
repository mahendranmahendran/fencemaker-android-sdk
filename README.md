# Fencemaker Android SDK

GPS tracking for Android apps that report to Fencemaker. It wraps `org.traccar:traccar-client-sdk`
and runs tracking in a foreground service.

| Module | Contains | Needs Compose |
| --- | --- | --- |
| `:sdk` | `FencemakerTracker`, `FencemakerPairing`, `FencemakerStatus` | No |
| `:sdk-compose` (optional) | `FencemakerTheme`, `FencemakerStatusChip`, `FencemakerPermissionCard` | Yes |

**Minimum Android SDK:** 24

## Install

The SDK is not published to a Maven repository yet, so these coordinates are placeholders:

```kotlin
dependencies {
    implementation("app.fencemaker:sdk:<version>")
    implementation("app.fencemaker:sdk-compose:<version>") // optional
}
```

Until then, check this repository out next to your project and use a Gradle composite build
in your `settings.gradle.kts`:

```kotlin
includeBuild("../fencemaker-android-sdk") {
    dependencySubstitution {
        substitute(module("app.fencemaker:sdk")).using(project(":sdk"))
        substitute(module("app.fencemaker:sdk-compose")).using(project(":sdk-compose"))
    }
}
```

and depend on `app.fencemaker:sdk` / `app.fencemaker:sdk-compose` without a version.

## Use

The `deviceId` must already be provisioned with Fencemaker; unregistered devices are rejected.
Your app is responsible for requesting the runtime location and notification permissions.

```kotlin
FencemakerTracker.init(context, deviceId) // once, e.g. in Application.onCreate()
FencemakerTracker.start()
val status = FencemakerTracker.getStatus() // suspend; poll when you need it
FencemakerTracker.stop()
```

The server endpoint and ping interval are not configurable.

## Build and test

```
./gradlew build
```

## License

Proprietary; see [LICENSE](LICENSE). Third-party notices are in [NOTICE.md](NOTICE.md).
