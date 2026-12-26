# API Reference

Core classes and interfaces in `io.github.ireaderkit`:

- [IReaderKit](API-IReaderKit) — Main entry point and extension lifecycle manager.
- [ExtensionLoader](API-ExtensionLoader) — `DexClassLoader` / `PathClassLoader` APK loader.
- [ExtensionRepoClient](API-ExtensionRepoClient) — Repository `index.min.json` and APK downloader.
- [LoadedExtension](API-LoadedExtension) — Wrapper around `Source`, `CatalogSource`, and `DeepLinkSource`.
- [KitHttpClients](API-KitHttpClients) — `HttpClientsInterface` implementation.
- [PreferenceStore](API-PreferenceStore) — `SharedPrefsPreferenceStore` and `InMemoryPreferenceStore`.
- [Data Models Reference](API-Data-Models-Reference) — `ExtensionEntry`, `ExtensionUpdate`, `DeepLinkMatch`, and `source-api` models.
- [Extension Metadata Reference](API-Extension-Metadata-Reference) — Manifest & KSP conventions.
- [Repository Format Reference](API-Repository-Format-Reference) — `index.min.json` schema.
