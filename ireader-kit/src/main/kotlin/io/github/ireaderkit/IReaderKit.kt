package io.github.ireaderkit

import android.content.Context
import io.github.ireaderkit.http.KitHttpClients
import io.github.ireaderkit.loader.ExtensionLoader
import io.github.ireaderkit.model.DeepLinkMatch
import io.github.ireaderkit.model.ExtensionEntry
import io.github.ireaderkit.model.ExtensionUpdate
import io.github.ireaderkit.model.LoadedExtension
import io.github.ireaderkit.prefs.SharedPrefsPreferenceStore
import io.github.ireaderkit.repo.ExtensionRepoClient
import ireader.core.http.HttpClientsInterface
import ireader.core.prefs.PreferenceStore
import ireader.core.source.Dependencies
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Main entry point for using IReader extensions in an Android application.
 *
 * Example:
 * ```kotlin
 * val kit = IReaderKit(context)
 * val catalog = kit.fetchCatalog()
 * val ext = kit.loadExtension(catalog.first())
 * val popular = ext.getPopular(page = 1)
 * ```
 */
class IReaderKit(
    context: Context,
    val httpClients: HttpClientsInterface = KitHttpClients(),
    val preferenceStore: PreferenceStore = SharedPrefsPreferenceStore(context.applicationContext),
    val repoClient: ExtensionRepoClient = ExtensionRepoClient(),
    private val extensionsCacheDir: File = File(context.applicationContext.filesDir, "ireader_extensions"),
) {
    private val appContext = context.applicationContext
    val dependencies: Dependencies = Dependencies(httpClients, preferenceStore)
    private val loader = ExtensionLoader(appContext, dependencies)
    private val loadedCache = ConcurrentHashMap<String, LoadedExtension>()

    /**
     * Fetches available extensions from an IReader extension repository (`index.min.json`).
     */
    suspend fun fetchCatalog(
        repoUrl: String = ExtensionRepoClient.DEFAULT_REPO_URL,
    ): List<ExtensionEntry> = repoClient.fetchIndex(repoUrl)

    /**
     * Downloads (if not already cached) and loads an [ExtensionEntry] into a [LoadedExtension].
     */
    suspend fun loadExtension(
        entry: ExtensionEntry,
        repoBaseUrl: String = ExtensionRepoClient.DEFAULT_REPO_URL,
        forceDownload: Boolean = false,
    ): LoadedExtension {
        if (!forceDownload) {
            loadedCache[entry.pkg]?.let { cached ->
                if (cached.versionCode >= entry.code.toLong()) return cached
            }
        }

        val apkFile = File(extensionsCacheDir, "${entry.pkg}-v${entry.code}.apk")
        if (forceDownload || !apkFile.exists()) {
            if (apkFile.exists()) {
                apkFile.setWritable(true)
                apkFile.delete()
            }
            repoClient.downloadApk(entry, repoBaseUrl, apkFile)
        }

        return loader.loadFromApk(apkFile, entry).also {
            loadedCache[entry.pkg] = it
        }
    }

    /**
     * Loads an extension directly from a local `.apk` file.
     */
    fun loadFromApk(apkFile: File, entry: ExtensionEntry? = null): LoadedExtension =
        loader.loadFromApk(apkFile, entry).also {
            loadedCache[it.packageName] = it
        }

    /**
     * Discovers and loads IReader extensions installed on the device as Android packages.
     */
    fun loadInstalled(): List<LoadedExtension> =
        loader.loadInstalled().onEach { loadedCache[it.packageName] = it }

    /**
     * Returns a previously loaded extension by its package name, if present.
     */
    fun getLoaded(packageName: String): LoadedExtension? = loadedCache[packageName]

    /**
     * Returns all currently loaded extensions.
     */
    fun getAllLoaded(): List<LoadedExtension> = loadedCache.values.toList()

    /**
     * Reloads previously downloaded extension APKs from [extensionsCacheDir] (e.g., on app startup).
     * When multiple versions of the same package exist, only the highest version is kept.
     */
    fun loadCached(): List<LoadedExtension> {
        val apkFiles = extensionsCacheDir.listFiles { file ->
            file.isFile && file.extension.equals("apk", ignoreCase = true)
        }.orEmpty()

        val loaded = apkFiles.mapNotNull { file ->
            runCatching { loader.loadFromApk(file) }.getOrNull()
        }

        val latestByPkg = linkedMapOf<String, LoadedExtension>()
        for (ext in loaded) {
            val existing = latestByPkg[ext.packageName]
            if (existing == null || ext.versionCode > existing.versionCode) {
                latestByPkg[ext.packageName] = ext
            }
        }
        loadedCache.putAll(latestByPkg)
        return latestByPkg.values.toList()
    }

    /**
     * Checks [repoUrl] for updates to any currently loaded extensions.
     */
    suspend fun checkUpdates(
        repoUrl: String = ExtensionRepoClient.DEFAULT_REPO_URL,
    ): List<ExtensionUpdate> {
        val remoteEntries = fetchCatalog(repoUrl)
        return findUpdates(remoteEntries, loadedCache.values)
    }

    /**
     * Unloads [packageName] from memory and deletes its cached APK files from disk.
     *
     * @return `true` if the extension was unloaded or at least one cached APK was deleted.
     */
    fun deleteExtension(packageName: String): Boolean {
        val removedFromMemory = loadedCache.remove(packageName) != null
        var deletedFile = false
        extensionsCacheDir.listFiles { file ->
            file.isFile && file.name.startsWith("$packageName-v") && file.extension == "apk"
        }?.forEach { file ->
            file.setWritable(true)
            if (file.delete()) {
                deletedFile = true
            }
        }
        return removedFromMemory || deletedFile
    }

    /**
     * Resolves a web [url] against all loaded extensions that implement `DeepLinkSource`.
     */
    fun resolveDeepLink(url: String): DeepLinkMatch? {
        for (ext in loadedCache.values) {
            val deepLink = ext.handleDeepLink(url)
            if (deepLink != null) {
                return DeepLinkMatch(extension = ext, deepLink = deepLink)
            }
        }
        return null
    }

    /**
     * Clears cached loaded extensions and downloaded APKs.
     */
    fun clearCache() {
        loadedCache.clear()
        extensionsCacheDir.listFiles()?.forEach { file ->
            file.setWritable(true)
            file.delete()
        }
    }

    companion object {
        /**
         * Pure helper that matches [remoteEntries] against [installed] extensions and returns
         * entries with a higher `code` than the installed `versionCode`.
         */
        fun findUpdates(
            remoteEntries: List<ExtensionEntry>,
            installed: Collection<LoadedExtension>,
        ): List<ExtensionUpdate> {
            val remoteByPkg = remoteEntries.associateBy { it.pkg }
            return installed.mapNotNull { ext ->
                val remote = remoteByPkg[ext.packageName] ?: return@mapNotNull null
                if (remote.code.toLong() > ext.versionCode) {
                    ExtensionUpdate(installed = ext, remote = remote)
                } else {
                    null
                }
            }
        }
    }
}
