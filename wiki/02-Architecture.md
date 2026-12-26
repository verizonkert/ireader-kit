# 02. Architecture

`ireader-kit` acts as the runtime host between your Android app and compiled IReader extension APKs.

```
Your Android App (:sample or host app)
        │
        ▼
   IReaderKit (Facade)
   ├── ExtensionRepoClient     ──► Fetches index.min.json & downloads .apk
   ├── ExtensionLoader         ──► DexClassLoader / PathClassLoader
   ├── KitHttpClients          ──► Ktor + OkHttp + CookieJar + BrowserEngine
   └── SharedPrefsPreferenceStore ──► PreferenceStore backed by SharedPreferences
        │
        ▼
   LoadedExtension (wraps Source / CatalogSource / DeepLinkSource)
        │
        ▼
   IReader Extension APK (tachiyomix.extension.Extension)
```

## Module Layout

- `:ireader-kit` — Android library module (`io.github.ireaderkit`), exposes `io.github.ireaderorg:source-api:1.5.3` transitively.
- `:sample` — Jetpack Compose sample application demonstrating catalog browsing, extension loading, novel listing, chapter list, and chapter text reader.
