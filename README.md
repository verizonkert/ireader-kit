# ireader-kit

An Android Kotlin library for fetching, loading, updating, and running [IReader](https://github.com/IReaderorg/IReader-extensions) extensions dynamically inside any Android app.

## Features

- **Repository Client (`ExtensionRepoClient`)**:
  - Fetches `index.min.json` from `IReaderorg/IReader-extensions` (`repov2` by default) or custom repositories.
  - HTTP conditional caching (`ETag` / `If-None-Match`, `Last-Modified` / `If-Modified-Since`, `304 Not Modified`), `forceRefresh`, and `clearRepositoryCache()`.
  - Multi-repo concurrent fetch (`fetchRepositories`) with partial-failure-safe `Result`s.
  - Pre-download HTTP `HEAD` metadata (`fetchApkMetadata`) with graceful `405` / `501` fallback.
- **Resilient Downloading & Caching**:
  - Atomic `.part` temp-file downloads, HTTP `Range` / `206` resume (`If-Range`), and `416` recovery.
  - Optional SHA-256 verification, automatic retries on transient `IOException`, bounded size & archive entry limits, Zip-Slip / path-traversal protection, and `onProgress(bytesRead, totalBytes)` callbacks.
- **Dynamic APK Loader (`ExtensionLoader`)**:
  - Loads downloaded APKs via `DexClassLoader` (Android 14+ read-only DEX compliant) or installed packages via `PathClassLoader`, instantiating `tachiyomix.extension.Extension` / `source.class` with `ireader.core.source.Dependencies`.
- **Safe Replacement, Updates & Rollback (`IReaderKit`)**:
  - Per-package `Mutex` locks, automatic rollback on corrupt/broken bundles, reversible & multi-version manual `rollback()`, and backup cleanup on `deleteExtension()`.
  - Single & multi-repo `checkUpdates()`, compatibility filtering (`CompatibilityConfig`), breaking-change & SHA-256 rebuild detection, and `update()` / `updateMany()` / `updateAll()` with `BatchItemResult`.
- **Runtime Bridge**:
  - `KitHttpClients`: `HttpClientsInterface` backed by Ktor + OkHttp + cookie jar + `BrowserEngine`.
  - `SharedPrefsPreferenceStore` & `InMemoryPreferenceStore`: `PreferenceStore` implementations.

## Installation (JitPack)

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

Add the dependency:

```kotlin
dependencies {
    implementation("com.github.verizonkert:ireader-kit:0.2.0")
}
```

## Quick Start

```kotlin
val kit = IReaderKit(context)

// 1. Load previously cached extensions on startup
kit.loadCached()

// 2. Fetch extension catalog (supports forceRefresh = true)
val catalog = kit.fetchCatalog()

// 3. Download & load an extension with progress
val ext = kit.loadExtension(catalog.first()) { bytesRead, totalBytes ->
    // Update progress UI
}

// 4. Browse, search, and read
val popular = ext.getPopular(page = 1)
val novel = popular.mangas.first()
val chapters = ext.getChapterList(novel)
val text = ext.getChapterText(chapters.first())

// 5. Check & apply updates (excluding breaking changes by default)
val updates = kit.checkUpdates()
val results = kit.updateMany(updates, includeBreaking = false)
```

## Modules

- `:ireader-kit` — Android library module (`minSdk = 26`, `compileSdk = 37`, JDK 21)

## License

Licensed under the [Apache License, Version 2.0](LICENSE).
