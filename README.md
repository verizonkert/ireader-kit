# ireader-kit

An Android Kotlin library for loading and running [IReader](https://github.com/IReaderorg/IReader-extensions) extensions dynamically inside any Android app.

## Features

- **Repository Client (`ExtensionRepoClient`)**: Fetches `index.min.json` catalogs and downloads extension APKs.
- **Dynamic APK Loader (`ExtensionLoader`)**: Loads downloaded or installed IReader extension APKs via `DexClassLoader` / `PathClassLoader` (Android 14+ read-only dex compliant) and instantiates `tachiyomix.extension.Extension` / `source.class` with `ireader.core.source.Dependencies`.
- **Runtime Bridge**:
  - `KitHttpClients`: `HttpClientsInterface` backed by Ktor + OkHttp + cookie jar + `BrowserEngine`.
  - `SharedPrefsPreferenceStore` & `InMemoryPreferenceStore`: `PreferenceStore` implementations.
- **Ergonomic Kotlin API (`IReaderKit` & `LoadedExtension`)**: `fetchCatalog()`, `loadExtension()`, `getPopular()`, `getLatest()`, `search()`, `getMangaDetails()`, `getChapterList()`, `getChapterText()`.

## Installation (JitPack / Local)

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
    implementation("com.github.verizonkert:ireader-kit:0.1.0")
}
```

## Quick Start

```kotlin
val kit = IReaderKit(context)

// 1. Fetch extension catalog
val catalog = kit.fetchCatalog()

// 2. Download & load an extension
val ext = kit.loadExtension(catalog.first())

// 3. Browse, inspect, and read
val popular = ext.getPopular(page = 1)
val novel = popular.mangas.first()
val chapters = ext.getChapterList(novel)
val text = ext.getChapterText(chapters.first())
```

## Modules

- `:ireader-kit` — Android library module (`minSdk = 26`, `compileSdk = 37`)
