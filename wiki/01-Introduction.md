# 01. Introduction

## Why IReaderKit?

IReader extensions in [IReaderorg/IReader-extensions](https://github.com/IReaderorg/IReader-extensions) are compiled as standalone Android `.apk` packages that depend on `io.github.ireaderorg:source-api` (`compileOnly`). To run those extensions inside another Android app, the host app must:

1. Fetch the repository index (`index.min.json`) and download extension APKs.
2. Provide the runtime `Dependencies` (`HttpClientsInterface` and `PreferenceStore`).
3. Load the extension's `tachiyomix.extension.Extension` (or `source.class`) entrypoint using an Android `ClassLoader`.
4. Expose a clean Kotlin Coroutines API for browsing, searching, and reading.

**IReaderKit** packages all of this into a single Android library module (`:ireader-kit`).

## Key Features

- **Repository Client (`ExtensionRepoClient`)**: Parses `index.min.json` and downloads APKs.
- **Dynamic Loader (`ExtensionLoader`)**: Loads downloaded `.apk` files via `DexClassLoader` and installed APKs via `PathClassLoader`.
- **Host Bindings**: `KitHttpClients` (Ktor + OkHttp + cookie jar + `BrowserEngine`) and `SharedPrefsPreferenceStore` / `InMemoryPreferenceStore`.
- **Lifecycle Management**: Startup reload (`loadCached()`), update checks (`checkUpdates()`), single-extension removal (`deleteExtension()`), and deep-link matching (`resolveDeepLink()`).
