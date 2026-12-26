# 11. Development & Testing

## Running Unit Tests

Host unit tests use JUnit 4, `kotlinx-coroutines-test`, and OkHttp interceptors. Because `source-api:1.5.3` targets Java 21 bytecode, run Gradle with JDK 21:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat :ireader-kit:testDebugUnitTest --no-daemon
```

## Test Suites

- `ExtensionRepoClientTest` — Verifies `index.min.json` deserialization and APK/icon URL resolution.
- `InMemoryPreferenceStoreTest` — Verifies `PreferenceStore` read, write, delete, and `Flow` emissions.
- `LoadedExtensionTest` — Verifies `LoadedExtension` delegation (`getPopular`, `getLatest`, `search`, `getChapterText`, `matchesUrl`, `handleDeepLink`) and `IReaderKit.findUpdates`.

## Sample App

Build the `:sample` Jetpack Compose app:

```powershell
.\gradlew.bat :sample:assembleDebug --no-daemon
```
