package io.github.ireaderkit.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Represents an extension entry in an IReader extension repository's `index.min.json`.
 */
@Serializable
data class ExtensionEntry(
    val pkg: String,
    val apk: String,
    val name: String,
    val id: Long,
    val lang: String,
    val code: Int,
    val version: String,
    val description: String = "",
    val nsfw: Boolean = false,
    @SerialName("sourceDir")
    val sourceDir: String = "main",
    val assetsDir: String = "",
    val sha256: String? = null,
    val minAppVersion: Int? = null,
    val maxAppVersion: Int? = null,
    val extensionLib: String? = null,
    val breakingChangeVersion: String? = null,
) {
    /**
     * Resolves the download URL for this extension's APK given a repository base URL.
     */
    fun apkUrl(repoBaseUrl: String): String {
        val base = repoBaseUrl.trimEnd('/')
        return "$base/apk/$apk"
    }

    /**
     * Resolves the icon URL for this extension given a repository base URL.
     */
    fun iconUrl(repoBaseUrl: String): String {
        val base = repoBaseUrl.trimEnd('/')
        val iconName = apk.removeSuffix(".apk") + ".png"
        return "$base/icon/$iconName"
    }
}
