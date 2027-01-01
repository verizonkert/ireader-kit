package io.github.ireaderkit.repo

import io.github.ireaderkit.model.ExtensionEntry
import io.github.ireaderkit.model.RemoteFileMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipInputStream

/**
 * Thrown when a downloaded extension APK fails SHA-256 checksum verification.
 */
class ChecksumMismatchException(
    val expectedSha256: String,
    val actualSha256: String,
) : IOException("SHA-256 mismatch: expected $expectedSha256, got $actualSha256")

/**
 * Fetches IReader extension repository indexes (`index.min.json`), performs `HEAD` metadata
 * lookups, and downloads extension APKs with atomic staging, `Range` resume, retries, and
 * checksum/size/Zip-Slip guards.
 */
class ExtensionRepoClient(
    private val httpClient: OkHttpClient = OkHttpClient(),
    private val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    },
) {
    private data class CachedRepoIndex(
        val entries: List<ExtensionEntry>,
        val eTag: String? = null,
        val lastModified: String? = null,
    )

    private val repoCache = ConcurrentHashMap<String, CachedRepoIndex>()

    /**
     * Fetches the extension catalog from `<repoBaseUrl>/index.min.json` (or a direct `.json` URL).
     *
     * Supports HTTP conditional caching (`ETag` / `Last-Modified` / `304 Not Modified`) unless
     * [forceRefresh] is `true` (which sends `CacheControl.FORCE_NETWORK`).
     */
    suspend fun fetchIndex(
        repoUrl: String = DEFAULT_REPO_URL,
        forceRefresh: Boolean = false,
    ): List<ExtensionEntry> = withContext(Dispatchers.IO) {
        val indexUrl = resolveIndexUrl(repoUrl)
        val cached = if (forceRefresh) null else repoCache[indexUrl]

        val requestBuilder = Request.Builder()
            .url(indexUrl)
            .get()

        if (forceRefresh) {
            requestBuilder.cacheControl(CacheControl.FORCE_NETWORK)
        } else if (cached != null) {
            cached.eTag?.let { requestBuilder.header("If-None-Match", it) }
            cached.lastModified?.let { requestBuilder.header("If-Modified-Since", it) }
        }

        httpClient.newCall(requestBuilder.build()).execute().use { response ->
            if (response.code == 304 && cached != null) {
                return@withContext cached.entries
            }
            if (!response.isSuccessful) {
                throw IOException("Failed to fetch extension index ($indexUrl): HTTP ${response.code}")
            }
            val body = response.body.string()
            val entries = json.decodeFromString<List<ExtensionEntry>>(body)
            repoCache[indexUrl] = CachedRepoIndex(
                entries = entries,
                eTag = response.header("ETag"),
                lastModified = response.header("Last-Modified"),
            )
            entries
        }
    }

    /**
     * Fetches indexes from multiple [repoUrls] concurrently, returning a per-URL [Result] so
     * individual repository failures do not abort the rest.
     */
    suspend fun fetchRepositories(
        repoUrls: List<String>,
        forceRefresh: Boolean = false,
    ): Map<String, Result<List<ExtensionEntry>>> = coroutineScope {
        repoUrls.distinct().map { url ->
            async {
                url to runCatching { fetchIndex(url, forceRefresh = forceRefresh) }
            }
        }.awaitAll().toMap()
    }

    /**
     * Clears cached repository indexes and conditional HTTP validators (`ETag` / `Last-Modified`).
     */
    fun clearRepositoryCache() {
        repoCache.clear()
    }

    /**
     * Performs a pre-download HTTP `HEAD` request to retrieve size, `Last-Modified`, and `ETag`.
     * Gracefully falls back with `supportsHead = false` when the server returns `405` or `501`.
     */
    suspend fun fetchApkMetadata(
        entry: ExtensionEntry,
        repoBaseUrl: String = DEFAULT_REPO_URL,
    ): RemoteFileMetadata = withContext(Dispatchers.IO) {
        validateRelativeFileName(entry.apk)
        val url = entry.apkUrl(repoBaseUrl)
        val request = Request.Builder()
            .url(url)
            .head()
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (response.code == 405 || response.code == 501) {
                return@withContext RemoteFileMetadata(supportsHead = false)
            }
            if (!response.isSuccessful) {
                throw IOException("Failed to fetch APK metadata ($url): HTTP ${response.code}")
            }
            RemoteFileMetadata(
                contentLength = response.header("Content-Length")?.toLongOrNull(),
                lastModified = response.header("Last-Modified"),
                eTag = response.header("ETag"),
                supportsHead = true,
            )
        }
    }

    /**
     * Downloads an extension APK atomically via a `.part` temp file, with optional `Range` resume,
     * `416` recovery, retries, size bounds, Zip-Slip/entry-count checks, and SHA-256 verification.
     */
    suspend fun downloadApk(
        entry: ExtensionEntry,
        repoBaseUrl: String = DEFAULT_REPO_URL,
        destinationFile: File,
        expectedSha256: String? = entry.sha256,
        maxBytes: Long = DEFAULT_MAX_DOWNLOAD_BYTES,
        maxArchiveEntries: Int = DEFAULT_MAX_ARCHIVE_ENTRIES,
        maxRetries: Int = DEFAULT_MAX_RETRIES,
        retryDelayMs: Long = DEFAULT_RETRY_DELAY_MS,
        onProgress: ((bytesRead: Long, totalBytes: Long?) -> Unit)? = null,
    ): File = withContext(Dispatchers.IO) {
        validateRelativeFileName(entry.apk)
        val parentDir = destinationFile.parentFile
        if (parentDir != null) {
            parentDir.mkdirs()
            val canonicalParent = parentDir.canonicalPath
            val canonicalDest = destinationFile.canonicalPath
            if (!canonicalDest.startsWith(canonicalParent + File.separator) && canonicalDest != canonicalParent) {
                throw SecurityException("Destination escapes target directory: ${destinationFile.path}")
            }
        }

        val url = entry.apkUrl(repoBaseUrl)
        val partFile = File(destinationFile.parentFile, "${destinationFile.name}.part")
        val validatorFile = File(destinationFile.parentFile, "${destinationFile.name}.part.etag")

        var attempt = 0
        var lastError: IOException? = null
        while (attempt <= maxRetries) {
            try {
                downloadIntoPart(
                    url = url,
                    partFile = partFile,
                    validatorFile = validatorFile,
                    maxBytes = maxBytes,
                    onProgress = onProgress,
                )

                if (!expectedSha256.isNullOrBlank()) {
                    val actual = sha256Hex(partFile)
                    if (!actual.equals(expectedSha256.trim(), ignoreCase = true)) {
                        partFile.delete()
                        validatorFile.delete()
                        throw ChecksumMismatchException(expectedSha256.trim(), actual)
                    }
                }

                validateZipArchive(partFile, maxArchiveEntries)

                if (destinationFile.exists()) {
                    destinationFile.setWritable(true)
                    destinationFile.delete()
                }
                if (!partFile.renameTo(destinationFile)) {
                    partFile.copyTo(destinationFile, overwrite = true)
                    partFile.delete()
                }
                validatorFile.delete()
                return@withContext destinationFile
            } catch (e: ChecksumMismatchException) {
                throw e
            } catch (e: SecurityException) {
                partFile.delete()
                validatorFile.delete()
                throw e
            } catch (e: IOException) {
                lastError = e
                attempt++
                if (attempt <= maxRetries && retryDelayMs > 0) {
                    delay(retryDelayMs)
                }
            }
        }

        throw lastError ?: IOException("Failed to download APK from $url")
    }

    private fun downloadIntoPart(
        url: String,
        partFile: File,
        validatorFile: File,
        maxBytes: Long,
        onProgress: ((bytesRead: Long, totalBytes: Long?) -> Unit)?,
    ) {
        var resetRange = false
        while (true) {
            val existingBytes = if (!resetRange && partFile.exists()) partFile.length() else 0L
            if (existingBytes > maxBytes) {
                partFile.delete()
                validatorFile.delete()
                throw IOException("Partial download exceeds maxBytes ($maxBytes)")
            }

            val requestBuilder = Request.Builder().url(url).get()
            if (existingBytes > 0L) {
                requestBuilder.header("Range", "bytes=$existingBytes-")
                if (validatorFile.exists()) {
                    val validator = validatorFile.readText().trim()
                    if (validator.isNotEmpty()) {
                        requestBuilder.header("If-Range", validator)
                    }
                }
            }

            httpClient.newCall(requestBuilder.build()).execute().use { response ->
                if (response.code == 416 && existingBytes > 0L && !resetRange) {
                    partFile.delete()
                    validatorFile.delete()
                    resetRange = true
                    return@use
                }
                if (!response.isSuccessful && response.code != 206) {
                    throw IOException("Failed to download APK ($url): HTTP ${response.code}")
                }

                val isAppend = response.code == 206 && existingBytes > 0L
                val contentLength = response.header("Content-Length")?.toLongOrNull()
                val totalBytes = when {
                    isAppend && contentLength != null -> existingBytes + contentLength
                    !isAppend -> contentLength
                    else -> null
                }

                if (totalBytes != null && totalBytes > maxBytes) {
                    partFile.delete()
                    validatorFile.delete()
                    throw IOException("Download size ($totalBytes) exceeds maxBytes ($maxBytes)")
                }

                val validator = response.header("ETag") ?: response.header("Last-Modified")
                if (!validator.isNullOrBlank()) {
                    validatorFile.writeText(validator)
                }

                if (!isAppend && partFile.exists()) {
                    partFile.delete()
                }

                var bytesRead = if (isAppend) existingBytes else 0L
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                response.body.byteStream().use { input ->
                    FileOutputStream(partFile, isAppend).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            bytesRead += read
                            if (bytesRead > maxBytes) {
                                throw IOException("Downloaded bytes ($bytesRead) exceeded maxBytes ($maxBytes)")
                            }
                            output.write(buffer, 0, read)
                            onProgress?.invoke(bytesRead, totalBytes)
                        }
                    }
                }
                return
            }
        }
    }

    private fun resolveIndexUrl(repoUrl: String): String =
        if (repoUrl.endsWith(".json")) repoUrl else "${repoUrl.trimEnd('/')}/index.min.json"

    companion object {
        const val DEFAULT_REPO_URL =
            "https://raw.githubusercontent.com/IReaderorg/IReader-extensions/repov2"
        const val DEFAULT_MAX_DOWNLOAD_BYTES = 50L * 1024L * 1024L // 50 MB
        const val DEFAULT_MAX_ARCHIVE_ENTRIES = 10_000
        const val DEFAULT_MAX_RETRIES = 2
        const val DEFAULT_RETRY_DELAY_MS = 500L

        internal fun validateRelativeFileName(fileName: String) {
            if (fileName.isBlank() ||
                fileName.contains("..") ||
                fileName.contains('/') ||
                fileName.contains('\\')
            ) {
                throw SecurityException("Unsafe extension file name: $fileName")
            }
        }

        internal fun validateZipArchive(archiveFile: File, maxEntries: Int) {
            ZipInputStream(archiveFile.inputStream().buffered()).use { zis ->
                var count = 0
                while (true) {
                    val entry = zis.nextEntry ?: break
                    count++
                    if (count > maxEntries) {
                        throw SecurityException("Archive entry count exceeds limit ($maxEntries)")
                    }
                    val name = entry.name
                    if (name.startsWith("/") || name.startsWith("\\") || name.contains("..")) {
                        throw SecurityException("Zip Slip detected in archive entry: $name")
                    }
                }
            }
        }

        fun sha256Hex(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            file.inputStream().buffered().use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    digest.update(buffer, 0, read)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
