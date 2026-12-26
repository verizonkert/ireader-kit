# ExtensionLoader

Package: `io.github.ireaderkit.loader`

## Constructor

```kotlin
class ExtensionLoader(
    private val context: Context,
    private val dependencies: Dependencies,
)
```

## Methods

- `fun loadFromApk(apkFile: File, entry: ExtensionEntry? = null): LoadedExtension`
  Marks `apkFile` read-only, parses `PackageInfo`, loads DEX via `DexClassLoader`, and instantiates `source.class` or `tachiyomix.extension.Extension`.
- `fun loadInstalled(): List<LoadedExtension>`
  Scans installed packages matching `ireader.*` or declaring `source.class` metadata and loads them via `PathClassLoader`.

## Constants

- `META_SOURCE_CLASS = "source.class"`
- `DEFAULT_EXTENSION_CLASS = "tachiyomix.extension.Extension"`
