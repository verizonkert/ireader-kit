# IReaderKit

Package: `io.github.ireaderkit`

## Constructor

```kotlin
class IReaderKit(
    context: Context,
    val httpClients: HttpClientsInterface = KitHttpClients(),
    val preferenceStore: PreferenceStore = SharedPrefsPreferenceStore(context.applicationContext),
    val repoClient: ExtensionRepoClient = ExtensionRepoClient(),
    private val extensionsCacheDir: File = File(context.applicationContext.filesDir, "ireader_extensions"),
)
```

## Methods

- `suspend fun fetchCatalog(repoUrl: String = ExtensionRepoClient.DEFAULT_REPO_URL): List<ExtensionEntry>`
- `suspend fun loadExtension(entry: ExtensionEntry, repoBaseUrl: String = ExtensionRepoClient.DEFAULT_REPO_URL, forceDownload: Boolean = false): LoadedExtension`
- `fun loadFromApk(apkFile: File, entry: ExtensionEntry? = null): LoadedExtension`
- `fun loadInstalled(): List<LoadedExtension>`
- `fun loadCached(): List<LoadedExtension>`
- `fun getLoaded(packageName: String): LoadedExtension?`
- `fun getAllLoaded(): List<LoadedExtension>`
- `suspend fun checkUpdates(repoUrl: String = ExtensionRepoClient.DEFAULT_REPO_URL): List<ExtensionUpdate>`
- `fun deleteExtension(packageName: String): Boolean`
- `fun resolveDeepLink(url: String): DeepLinkMatch?`
- `fun clearCache()`

## Companion

- `fun findUpdates(remoteEntries: List<ExtensionEntry>, installed: Collection<LoadedExtension>): List<ExtensionUpdate>`
