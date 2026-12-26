package io.github.ireaderkit.repo

import io.github.ireaderkit.model.ExtensionEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException

/**
 * Fetches IReader extension repository indexes (`index.min.json`) and downloads extension APKs.
 */
class ExtensionRepoClient(
    private val httpClient: OkHttpClient = OkHttpClient(),
    private val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    },
) {
    /**
     * Fetches the extension catalog from `<repoBaseUrl>/index.min.json` (or a direct `index.min.json` URL).
     */
    suspend fun fetchIndex(
        repoUrl: String = DEFAULT_REPO_URL,
    ): List<ExtensionEntry> = withContext(Dispatchers.IO) {
        val indexUrl = if (repoUrl.endsWith(".json")) {
            repoUrl
        } else {
            "${repoUrl.trimEnd('/')}/index.min.json"
        }

        val request = Request.Builder()
            .url(indexUrl)
            .get()
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Failed to fetch extension index ($indexUrl): HTTP ${response.code}")
            }
            val body = response.body.string()
            json.decodeFromString<List<ExtensionEntry>>(body)
        }
    }

    /**
     * Downloads an extension APK to [destinationFile] and returns it.
     */
    suspend fun downloadApk(
        entry: ExtensionEntry,
        repoBaseUrl: String = DEFAULT_REPO_URL,
        destinationFile: File,
    ): File = withContext(Dispatchers.IO) {
        val url = entry.apkUrl(repoBaseUrl)
        val request = Request.Builder()
            .url(url)
            .get()
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Failed to download APK ($url): HTTP ${response.code}")
            }
            val body = response.body
            destinationFile.parentFile?.mkdirs()
            body.byteStream().use { input ->
                destinationFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
        }
        destinationFile
    }

    companion object {
        const val DEFAULT_REPO_URL =
            "https://raw.githubusercontent.com/IReaderorg/IReader-extensions/repo"
    }
}
