# IReaderKit Wiki

**IReaderKit** is an Android Kotlin library for fetching, loading, and executing [IReader](https://github.com/IReaderorg/IReader-extensions) novel extensions dynamically inside any Android application.

## What You Can Do With IReaderKit

- Fetch extension catalogs (`index.min.json`) from IReader extension repositories.
- Download and dynamically load extension `.apk` files at runtime via `DexClassLoader` (with Android 14+ read-only dex compliance) or scan installed extension APKs via `PathClassLoader`.
- Provide the `ireader.core.source.Dependencies` runtime bridge (`KitHttpClients` + `PreferenceStore`) without coupling your app to the full IReader app codebase.
- Browse popular/latest novels, run title or multi-filter searches, fetch novel details, chapter lists (including paginated chapters), recommendations, and chapter text, plus resolve deep links.

## Quick Links

- New to the library? Start with [01. Introduction](01-Introduction) and [03. Installation & Setup](03-Installation-and-Setup).
- Looking for code snippets? Check [Quick Start](Example-Quick-Start) and [API Reference](API-Reference).
