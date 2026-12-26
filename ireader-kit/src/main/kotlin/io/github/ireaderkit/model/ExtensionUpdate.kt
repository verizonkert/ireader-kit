package io.github.ireaderkit.model

import ireader.core.source.model.DeepLink

/**
 * Represents an available update for a locally loaded extension.
 */
data class ExtensionUpdate(
    val installed: LoadedExtension,
    val remote: ExtensionEntry,
)

/**
 * Represents a deep-link match resolved against a loaded [LoadedExtension].
 */
data class DeepLinkMatch(
    val extension: LoadedExtension,
    val deepLink: DeepLink,
)
