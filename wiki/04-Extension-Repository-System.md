# 04. Extension Repository System

IReader extension repositories publish a minified JSON catalog at `<repoBaseUrl>/index.min.json`.

## Default Repository

`ExtensionRepoClient.DEFAULT_REPO_URL`:

```
https://raw.githubusercontent.com/IReaderorg/IReader-extensions/repo
```

## Fetching the Catalog

```kotlin
val kit = IReaderKit(context)
val entries: List<ExtensionEntry> = kit.fetchCatalog()
```

You can also pass a custom repository URL or a direct `.json` URL:

```kotlin
val entries = kit.fetchCatalog("https://example.com/my-repo/index.min.json")
```

## APK & Icon URL Resolution

Given a `repoBaseUrl`:
- `entry.apkUrl(repoBaseUrl)` -> `<repoBaseUrl>/apk/<entry.apk>`
- `entry.iconUrl(repoBaseUrl)` -> `<repoBaseUrl>/icon/<entry.apk without .apk>.png`
