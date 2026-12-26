# 05. Extension Runtime & APK Loading

`ExtensionLoader` handles loading IReader extensions from two sources:

## 1. Downloaded / Local APK (`DexClassLoader`)

1. Marks the `.apk` file read-only (`apkFile.setReadOnly()`) before loading, as required on Android 14+ (API 34+).
2. Reads `PackageInfo` (`GET_META_DATA`) using `PackageManager.getPackageArchiveInfo`.
3. Loads the APK bytecode with `DexClassLoader`, storing optimized dex files under `context.codeCacheDir/ireader_kit_dex`.
4. Instantiates the entrypoint class and wraps it in `LoadedExtension`.

## 2. Installed Device Packages (`PathClassLoader`)

`ExtensionLoader.loadInstalled()` scans installed Android packages whose package name starts with `ireader.` or whose manifest declares `<meta-data android:name="source.class" ... />`, and loads them via `PathClassLoader`.

## Entrypoint Resolution Order

1. `<meta-data android:name="source.class" />` from `AndroidManifest.xml` (supports relative `.ClassName` prefixed with `packageName`).
2. Default IReader KSP-generated entrypoint: `tachiyomix.extension.Extension`.

For each candidate, `ExtensionLoader` tries:
1. Constructor `(ireader.core.source.Dependencies)`
2. Zero-argument constructor `()`
