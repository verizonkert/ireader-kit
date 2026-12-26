# ExtensionRepoClient

Package: `io.github.ireaderkit.repo`

## Constructor

```kotlin
class ExtensionRepoClient(
    private val httpClient: OkHttpClient = OkHttpClient(),
    private val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    },
)
```

## Methods

- `suspend fun fetchIndex(repoUrl: String = DEFAULT_REPO_URL): List<ExtensionEntry>`
- `suspend fun downloadApk(entry: ExtensionEntry, repoBaseUrl: String = DEFAULT_REPO_URL, destinationFile: File): File`

## Constants

- `DEFAULT_REPO_URL = "https://raw.githubusercontent.com/IReaderorg/IReader-extensions/repo"`
