package io.github.ireaderkit.model

import io.github.ireaderkit.repo.ExtensionRepoClient
import ireader.core.source.model.DeepLink

/**
 * Represents an available update for a locally loaded extension.
 */
data class ExtensionUpdate(
    val installed: LoadedExtension,
    val remote: ExtensionEntry,
    val repoUrl: String = ExtensionRepoClient.DEFAULT_REPO_URL,
    val oldVersion: String = installed.versionName,
    val newVersion: String = remote.version,
    val oldVersionCode: Long = installed.versionCode,
    val newVersionCode: Long = remote.code.toLong(),
    val isBreakingChange: Boolean = false,
    val isRebuild: Boolean = false,
)

/**
 * Represents a deep-link match resolved against a loaded [LoadedExtension].
 */
data class DeepLinkMatch(
    val extension: LoadedExtension,
    val deepLink: DeepLink,
)

/**
 * Pre-download HTTP `HEAD` metadata for an extension APK.
 */
data class RemoteFileMetadata(
    val contentLength: Long? = null,
    val lastModified: String? = null,
    val eTag: String? = null,
    val supportsHead: Boolean = true,
)

/**
 * Partial-failure-safe result for batch repository or extension update operations.
 */
sealed class BatchItemResult<out T> {
    abstract val packageName: String

    data class Success<out T>(
        override val packageName: String,
        val value: T,
    ) : BatchItemResult<T>()

    data class Failure(
        override val packageName: String,
        val error: Throwable,
    ) : BatchItemResult<Nothing>()
}

/**
 * Host app compatibility constraints used to filter extensions by `minAppVersion`,
 * `maxAppVersion`, and `extensionLib`.
 */
data class CompatibilityConfig(
    val appVersion: Int? = null,
    val supportedExtensionLibs: Set<String> = emptySet(),
) {
    fun isCompatible(entry: ExtensionEntry): Boolean {
        if (appVersion != null) {
            val min = entry.minAppVersion
            val max = entry.maxAppVersion
            if (min != null && appVersion < min) return false
            if (max != null && appVersion > max) return false
        }
        val lib = entry.extensionLib
        if (!lib.isNullOrBlank() && supportedExtensionLibs.isNotEmpty() && lib !in supportedExtensionLibs) {
            return false
        }
        return true
    }
}
