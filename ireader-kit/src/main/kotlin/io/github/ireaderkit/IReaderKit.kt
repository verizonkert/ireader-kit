package io.github.ireaderkit

import android.content.Context
import io.github.ireaderkit.http.KitHttpClients
import io.github.ireaderkit.loader.ExtensionLoader
import io.github.ireaderkit.model.BatchItemResult
import io.github.ireaderkit.model.CompatibilityConfig
import io.github.ireaderkit.model.DeepLinkMatch
import io.github.ireaderkit.model.ExtensionEntry
import io.github.ireaderkit.model.ExtensionUpdate
import io.github.ireaderkit.model.LoadedExtension
import io.github.ireaderkit.model.RemoteFileMetadata
import io.github.ireaderkit.prefs.SharedPrefsPreferenceStore
import io.github.ireaderkit.repo.ExtensionRepoClient
import ireader.core.http.HttpClientsInterface
import ireader.core.prefs.PreferenceStore
import ireader.core.source.Dependencies
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Main entry point for using IReader extensions in an Android application.
 */
class IReaderKit(
    context: Context,
    val httpClients: HttpClientsInterface = KitHttpClients(),
    val preferenceStore: PreferenceStore = SharedPrefsPreferenceStore(context.applicationContext),
    val repoClient: ExtensionRepoClient = ExtensionRepoClient(),
    private val extensionsCacheDir: File = File(context.applicationContext.filesDir, "ireader_extensions"),
    val compatibilityConfig: CompatibilityConfig = CompatibilityConfig(),
    val keepPreviousVersions: Int = 1,
) {
    private val appContext = context.applicationContext
    val dependencies: Dependencies = Dependencies(httpClients, preferenceStore)
    private val loader = ExtensionLoader(appContext, dependencies)
    private val loadedCache = ConcurrentHashMap<String, LoadedExtension>()
    private val rollbackHistory = ConcurrentHashMap<String, MutableList<Long>>()
    private val itemLocks = ConcurrentHashMap<String, Mutex>()

    private suspend fun <T> withItemLock(packageName: String, block: suspend () -> T): T {
        val mutex = itemLocks.computeIfAbsent(packageName) { Mutex() }
        return mutex.withLock { block() }
    }

    /**
     * Fetches available extensions from an IReader extension repository (`index.min.json`).
     */
    suspend fun fetchCatalog(
        repoUrl: String = ExtensionRepoClient.DEFAULT_REPO_URL,
        forceRefresh: Boolean = false,
    ): List<ExtensionEntry> = repoClient.fetchIndex(repoUrl, forceRefresh = forceRefresh)

    /**
     * Fetches catalogs from multiple repositories concurrently with per-repo [Result]s.
     */
    suspend fun fetchRepositories(
        repoUrls: List<String>,
        forceRefresh: Boolean = false,
    ): Map<String, Result<List<ExtensionEntry>>> =
        repoClient.fetchRepositories(repoUrls, forceRefresh = forceRefresh)

    /**
     * Performs a pre-download HTTP `HEAD` check for APK metadata (size, `Last-Modified`, `ETag`).
     */
    suspend fun fetchApkMetadata(
        entry: ExtensionEntry,
        repoBaseUrl: String = ExtensionRepoClient.DEFAULT_REPO_URL,
    ): RemoteFileMetadata = repoClient.fetchApkMetadata(entry, repoBaseUrl)

    /**
     * Downloads (if not already cached) and loads an [ExtensionEntry] into a [LoadedExtension]
     * under a per-package lock with automatic rollback if loading the new bundle fails.
     */
    suspend fun loadExtension(
        entry: ExtensionEntry,
        repoBaseUrl: String = ExtensionRepoClient.DEFAULT_REPO_URL,
        forceDownload: Boolean = false,
        onProgress: ((bytesRead: Long, totalBytes: Long?) -> Unit)? = null,
    ): LoadedExtension = withItemLock(entry.pkg) {
        val previous = loadedCache[entry.pkg]
        if (!forceDownload && previous != null && previous.versionCode >= entry.code.toLong()) {
            val isSameBuild = entry.sha256 == null ||
                previous.sha256 == null ||
                entry.sha256.equals(previous.sha256, ignoreCase = true)
            if (isSameBuild) return@withItemLock previous
        }

        val apkFile = apkFileFor(entry.pkg, entry.code.toLong())
        val downloadedFresh = forceDownload || !apkFile.exists()
        if (downloadedFresh) {
            repoClient.downloadApk(
                entry = entry,
                repoBaseUrl = repoBaseUrl,
                destinationFile = apkFile,
                onProgress = onProgress,
            )
        }

        // Evict active runtime instance before loading replacement
        if (previous != null) {
            loadedCache.remove(entry.pkg)
        }

        val loaded = try {
            loader.loadFromApk(apkFile, entry)
        } catch (t: Throwable) {
            // Automatic rollback on broken/corrupt bundle
            if (downloadedFresh && apkFile.exists()) {
                apkFile.setWritable(true)
                apkFile.delete()
            }
            if (previous != null) {
                loadedCache[entry.pkg] = previous
            }
            throw t
        }

        loadedCache[entry.pkg] = loaded

        if (previous != null && previous.versionCode != loaded.versionCode) {
            val prevFile = apkFileFor(entry.pkg, previous.versionCode)
            if (prevFile.exists()) {
                val history = rollbackHistory.computeIfAbsent(entry.pkg) { mutableListOf() }
                history.remove(previous.versionCode)
                history.add(0, previous.versionCode)
                pruneOldVersions(entry.pkg, keepActive = loaded.versionCode, history = history)
            }
        }

        loaded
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
     * When multiple versions of the same package exist, the highest version becomes active and
     * older cached versions are registered for rollback.
     */
    fun loadCached(): List<LoadedExtension> {
        val apkFiles = extensionsCacheDir.listFiles { file ->
            file.isFile && file.extension.equals("apk", ignoreCase = true)
        }.orEmpty()

        val loaded = apkFiles.mapNotNull { file ->
            runCatching { loader.loadFromApk(file) }.getOrNull()
        }.sortedByDescending { it.versionCode }

        val activeByPkg = linkedMapOf<String, LoadedExtension>()
        for (ext in loaded) {
            val existing = activeByPkg[ext.packageName]
            if (existing == null) {
                activeByPkg[ext.packageName] = ext
            } else {
                val history = rollbackHistory.computeIfAbsent(ext.packageName) { mutableListOf() }
                if (ext.versionCode !in history) {
                    history.add(ext.versionCode)
                }
            }
        }
        loadedCache.putAll(activeByPkg)
        return activeByPkg.values.toList()
    }

    /**
     * Checks a single repository [repoUrl] for updates to currently loaded extensions.
     */
    suspend fun checkUpdates(
        repoUrl: String = ExtensionRepoClient.DEFAULT_REPO_URL,
        forceRefresh: Boolean = false,
        installed: Collection<LoadedExtension> = loadedCache.values,
    ): List<ExtensionUpdate> {
        val remoteEntries = fetchCatalog(repoUrl, forceRefresh = forceRefresh)
        return findUpdates(
            remoteEntries = remoteEntries,
            installed = installed,
            repoUrl = repoUrl,
            compatibility = compatibilityConfig,
        )
    }

    /**
     * Checks multiple repositories [repoUrls] for updates, picking the highest compatible
     * version per extension across all reachable repositories.
     */
    suspend fun checkUpdates(
        repoUrls: List<String>,
        forceRefresh: Boolean = false,
        installed: Collection<LoadedExtension> = loadedCache.values,
    ): List<ExtensionUpdate> {
        val results = fetchRepositories(repoUrls, forceRefresh = forceRefresh)
        val repoEntries = results.mapNotNull { (url, res) ->
            res.getOrNull()?.let { url to it }
        }.toMap()
        return findUpdatesMultiRepo(
            repoEntries = repoEntries,
            installed = installed,
            compatibility = compatibilityConfig,
        )
    }

    /**
     * Applies a single [ExtensionUpdate] safely with progress reporting.
     */
    suspend fun update(
        update: ExtensionUpdate,
        onProgress: ((bytesRead: Long, totalBytes: Long?) -> Unit)? = null,
    ): LoadedExtension = loadExtension(
        entry = update.remote,
        repoBaseUrl = update.repoUrl,
        forceDownload = true,
        onProgress = onProgress,
    )

    /**
     * Checks and applies all updates from a single repository, returning per-item results.
     */
    suspend fun updateAll(
        repoUrl: String = ExtensionRepoClient.DEFAULT_REPO_URL,
        includeBreaking: Boolean = false,
        forceRefresh: Boolean = false,
        onProgress: ((packageName: String, bytesRead: Long, totalBytes: Long?) -> Unit)? = null,
    ): List<BatchItemResult<LoadedExtension>> {
        val updates = checkUpdates(repoUrl, forceRefresh = forceRefresh)
        return updateMany(updates, includeBreaking = includeBreaking, onProgress = onProgress)
    }

    /**
     * Checks and applies all updates across multiple repositories, returning per-item results.
     */
    suspend fun updateAll(
        repoUrls: List<String>,
        includeBreaking: Boolean = false,
        forceRefresh: Boolean = false,
        onProgress: ((packageName: String, bytesRead: Long, totalBytes: Long?) -> Unit)? = null,
    ): List<BatchItemResult<LoadedExtension>> {
        val updates = checkUpdates(repoUrls, forceRefresh = forceRefresh)
        return updateMany(updates, includeBreaking = includeBreaking, onProgress = onProgress)
    }

    /**
     * Applies a list of [updates] with partial-failure isolation.
     */
    suspend fun updateMany(
        updates: List<ExtensionUpdate>,
        includeBreaking: Boolean = false,
        onProgress: ((packageName: String, bytesRead: Long, totalBytes: Long?) -> Unit)? = null,
    ): List<BatchItemResult<LoadedExtension>> {
        val filtered = if (includeBreaking) updates else updates.filter { !it.isBreakingChange }
        return filtered.map { item ->
            val pkg = item.remote.pkg
            try {
                val loaded = update(item) { read, total ->
                    onProgress?.invoke(pkg, read, total)
                }
                BatchItemResult.Success(pkg, loaded)
            } catch (t: Throwable) {
                BatchItemResult.Failure(pkg, t)
            }
        }
    }

    /**
     * Returns `true` if at least one previous version is kept on disk for [packageName].
     */
    fun hasPreviousVersion(packageName: String): Boolean =
        getRollbackVersions(packageName).isNotEmpty()

    /**
     * Alias for [hasPreviousVersion].
     */
    fun canRollback(packageName: String): Boolean = hasPreviousVersion(packageName)

    /**
     * Lists available rollback version codes for [packageName] in most-recent-first order.
     */
    fun getRollbackVersions(packageName: String): List<Long> {
        val activeVersion = loadedCache[packageName]?.versionCode
        val fromHistory = rollbackHistory[packageName].orEmpty()
            .filter { it != activeVersion && apkFileFor(packageName, it).exists() }
        if (fromHistory.isNotEmpty()) return fromHistory

        return extensionsCacheDir.listFiles { file ->
            file.isFile && file.name.startsWith("$packageName-v") && file.extension == "apk"
        }.orEmpty()
            .mapNotNull { file ->
                file.name.removePrefix("$packageName-v").removeSuffix(".apk").toLongOrNull()
            }
            .filter { it != activeVersion }
            .sortedDescending()
    }

    /**
     * Rolls back [packageName] to [targetVersionCode] (or the most recent previous version).
     * Reversible: the replaced active version is kept in rollback history so calling `rollback`
     * again swaps forward.
     */
    suspend fun rollback(
        packageName: String,
        targetVersionCode: Long? = null,
    ): LoadedExtension = withItemLock(packageName) {
        val available = getRollbackVersions(packageName)
        val target = targetVersionCode ?: available.firstOrNull()
            ?: error("No previous version available to rollback for $packageName")
        require(target in available) {
            "Requested rollback version $target is not available for $packageName (available: $available)"
        }

        val targetApk = apkFileFor(packageName, target)
        require(targetApk.exists()) {
            "Rollback APK missing: ${targetApk.absolutePath}"
        }

        val current = loadedCache.remove(packageName)
        val rolledBack = try {
            loader.loadFromApk(targetApk)
        } catch (t: Throwable) {
            if (current != null) loadedCache[packageName] = current
            throw t
        }

        loadedCache[packageName] = rolledBack

        val history = rollbackHistory.computeIfAbsent(packageName) { mutableListOf() }
        history.remove(target)
        if (current != null && current.versionCode != rolledBack.versionCode) {
            history.remove(current.versionCode)
            history.add(0, current.versionCode)
        }

        rolledBack
    }

    /**
     * Unloads [packageName] from memory and deletes its cached APK files and rollback backups.
     */
    suspend fun deleteExtension(packageName: String): Boolean = withItemLock(packageName) {
        val removedFromMemory = loadedCache.remove(packageName) != null
        rollbackHistory.remove(packageName)
        val deletedFile = removeCachedItemInternal(packageName, keepVersion = null)
        removedFromMemory || deletedFile
    }

    /**
     * Removes cached APK files for [packageName], optionally keeping [keepVersion].
     */
    suspend fun removeCachedItem(
        packageName: String,
        keepVersion: Long? = null,
    ): Boolean = withItemLock(packageName) {
        removeCachedItemInternal(packageName, keepVersion)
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
     * Clears cached repository indexes (`ETag` / `Last-Modified` / entries).
     */
    fun clearRepositoryCache() {
        repoClient.clearRepositoryCache()
    }

    /**
     * Clears downloaded extension APKs, rollback backups, and loaded instances.
     */
    fun clearDownloadCache() {
        loadedCache.clear()
        rollbackHistory.clear()
        extensionsCacheDir.listFiles()?.forEach { file ->
            file.setWritable(true)
            file.delete()
        }
    }

    /**
     * Clears downloaded extension APKs, loaded instances, and repository index cache.
     */
    fun clearCache() {
        clearDownloadCache()
        clearRepositoryCache()
    }

    private fun apkFileFor(packageName: String, versionCode: Long): File =
        File(extensionsCacheDir, "$packageName-v$versionCode.apk")

    private fun removeCachedItemInternal(packageName: String, keepVersion: Long?): Boolean {
        var deletedAny = false
        extensionsCacheDir.listFiles { file ->
            file.isFile &&
                file.name.startsWith("$packageName-v") &&
                (file.name.endsWith(".apk") || file.name.endsWith(".part") || file.name.endsWith(".etag"))
        }?.forEach { file ->
            if (keepVersion != null && file.name == "$packageName-v$keepVersion.apk") {
                return@forEach
            }
            file.setWritable(true)
            if (file.delete()) {
                deletedAny = true
            }
        }
        if (keepVersion != null) {
            rollbackHistory[packageName]?.retainAll { it == keepVersion }
        }
        return deletedAny
    }

    private fun pruneOldVersions(packageName: String, keepActive: Long, history: MutableList<Long>) {
        val limit = keepPreviousVersions.coerceAtLeast(0)
        while (history.size > limit) {
            val evicted = history.removeAt(history.lastIndex)
            if (evicted != keepActive) {
                val file = apkFileFor(packageName, evicted)
                if (file.exists()) {
                    file.setWritable(true)
                    file.delete()
                }
            }
        }
    }

    companion object {
        /**
         * Matches [remoteEntries] against [installed] extensions, filtering by [compatibility]
         * and detecting version bumps, major semver/explicit breaking changes, and same-version
         * SHA-256 rebuilds.
         */
        fun findUpdates(
            remoteEntries: List<ExtensionEntry>,
            installed: Collection<LoadedExtension>,
            repoUrl: String = ExtensionRepoClient.DEFAULT_REPO_URL,
            compatibility: CompatibilityConfig = CompatibilityConfig(),
        ): List<ExtensionUpdate> = findUpdatesMultiRepo(
            repoEntries = mapOf(repoUrl to remoteEntries),
            installed = installed,
            compatibility = compatibility,
        )

        /**
         * Matches [repoEntries] (keyed by repo URL) against [installed] extensions, picking the
         * highest compatible version per package across all repositories.
         */
        fun findUpdatesMultiRepo(
            repoEntries: Map<String, List<ExtensionEntry>>,
            installed: Collection<LoadedExtension>,
            compatibility: CompatibilityConfig = CompatibilityConfig(),
        ): List<ExtensionUpdate> {
            val bestByPkg = linkedMapOf<String, Pair<String, ExtensionEntry>>()
            for ((repoUrl, entries) in repoEntries) {
                for (entry in entries) {
                    if (!compatibility.isCompatible(entry)) continue
                    val currentBest = bestByPkg[entry.pkg]
                    if (currentBest == null || compareEntries(entry, currentBest.second) > 0) {
                        bestByPkg[entry.pkg] = repoUrl to entry
                    }
                }
            }

            return installed.mapNotNull { ext ->
                val (repoUrl, remote) = bestByPkg[ext.packageName] ?: return@mapNotNull null
                val versionBumped = remote.code.toLong() > ext.versionCode ||
                    (remote.code.toLong() == ext.versionCode &&
                        compareSemver(remote.version, ext.versionName) > 0)

                val rebuild = !versionBumped &&
                    remote.code.toLong() == ext.versionCode &&
                    !remote.sha256.isNullOrBlank() &&
                    !ext.sha256.isNullOrBlank() &&
                    !remote.sha256.equals(ext.sha256, ignoreCase = true)

                if (!versionBumped && !rebuild) return@mapNotNull null

                ExtensionUpdate(
                    installed = ext,
                    remote = remote,
                    repoUrl = repoUrl,
                    oldVersion = ext.versionName,
                    newVersion = remote.version,
                    oldVersionCode = ext.versionCode,
                    newVersionCode = remote.code.toLong(),
                    isBreakingChange = isBreakingChange(ext, remote),
                    isRebuild = rebuild,
                )
            }
        }

        private fun compareEntries(a: ExtensionEntry, b: ExtensionEntry): Int {
            val codeCmp = a.code.compareTo(b.code)
            if (codeCmp != 0) return codeCmp
            return compareSemver(a.version, b.version)
        }

        internal fun isBreakingChange(installed: LoadedExtension, remote: ExtensionEntry): Boolean {
            if (!remote.breakingChangeVersion.isNullOrBlank()) {
                return compareSemver(installed.versionName, remote.breakingChangeVersion) < 0
            }
            val oldMajor = parseSemverParts(installed.versionName).firstOrNull() ?: 0
            val newMajor = parseSemverParts(remote.version).firstOrNull() ?: 0
            return newMajor > oldMajor
        }

        internal fun compareSemver(a: String, b: String): Int {
            val pa = parseSemverParts(a)
            val pb = parseSemverParts(b)
            val len = maxOf(pa.size, pb.size)
            for (i in 0 until len) {
                val va = pa.getOrElse(i) { 0 }
                val vb = pb.getOrElse(i) { 0 }
                if (va != vb) return va.compareTo(vb)
            }
            return 0
        }

        private fun parseSemverParts(version: String): List<Int> =
            version.trim()
                .removePrefix("v")
                .substringBefore('-')
                .split('.')
                .map { it.toIntOrNull() ?: 0 }
    }
}
