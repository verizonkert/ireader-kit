# 08. Extension Management

`IReaderKit` provides lifecycle methods for managing cached and loaded extensions:

## Startup Reload

```kotlin
val cachedExtensions: List<LoadedExtension> = kit.loadCached()
```

Scans `extensionsCacheDir` (`filesDir/ireader_extensions`) for `.apk` files, keeps the highest `versionCode` per `packageName`, and populates the in-memory cache.

## Update Checking

```kotlin
val updates: List<ExtensionUpdate> = kit.checkUpdates()
for (update in updates) {
    // Download & replace with newer version
    kit.loadExtension(update.remote, forceDownload = true)
}
```

## Removing Extensions

- **Single extension**: `kit.deleteExtension("ireader.allnovelfull.en")` removes it from memory and deletes its cached `.apk` files.
- **All extensions**: `kit.clearCache()` clears all loaded extensions and cached `.apk` files.

## Querying Loaded Extensions

- `kit.getLoaded(packageName)`
- `kit.getAllLoaded()`
