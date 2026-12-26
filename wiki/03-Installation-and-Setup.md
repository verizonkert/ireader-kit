# 03. Installation & Setup

## Requirements

- **minSdk**: `26` (required by `io.github.ireaderorg:source-api-android:1.5.3`)
- **compileSdk**: `37`
- **JDK**: `21` (for host unit tests and JitPack builds)
- **Kotlin**: `2.5.0` (matches `source-api:1.5.3` metadata)

## Gradle Setup (JitPack)

Add JitPack to `settings.gradle.kts`:

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
    }
}
```

Add the library dependency in your app module's `build.gradle.kts`:

```kotlin
dependencies {
    implementation("com.github.ireaderkit:ireader-kit:0.1.0")
}
```

## Android Manifest Permissions

`:ireader-kit` declares `android.permission.INTERNET` in its library manifest, which merges automatically into your app.

## Local Build

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat :ireader-kit:assembleRelease :sample:assembleDebug
```
