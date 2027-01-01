package io.github.ireaderkit.model

import ireader.core.source.CatalogSource
import ireader.core.source.DeepLinkSource
import ireader.core.source.Source
import ireader.core.source.model.ChapterInfo
import ireader.core.source.model.ChaptersPageInfo
import ireader.core.source.model.DeepLink
import ireader.core.source.model.Filter
import ireader.core.source.model.Listing
import ireader.core.source.model.MangaInfo
import ireader.core.source.model.MangasPageInfo
import ireader.core.source.model.Page
import ireader.core.source.model.RecommendationInfo
import ireader.core.source.model.Text

/**
 * Represents a loaded and instantiated IReader extension ready to execute queries.
 */
data class LoadedExtension(
    val packageName: String,
    val name: String,
    val lang: String,
    val id: Long,
    val versionName: String,
    val versionCode: Long,
    val source: Source,
    val entry: ExtensionEntry? = null,
    val sha256: String? = null,
) {
    val catalogSource: CatalogSource?
        get() = source as? CatalogSource

    fun getListings(): List<Listing> = catalogSource?.getListings().orEmpty()

    suspend fun getMangaList(listing: Listing, page: Int = 1): MangasPageInfo {
        val catalog = catalogSource
            ?: error("Extension '$name' ($packageName) does not implement CatalogSource")
        return catalog.getMangaList(listing, page)
    }

    suspend fun getPopular(page: Int = 1): MangasPageInfo {
        val listings = getListings()
        val listing = listings.firstOrNull()
            ?: error("Extension '$name' ($packageName) exposes no listings")
        return getMangaList(listing, page)
    }

    suspend fun getLatest(page: Int = 1): MangasPageInfo {
        val listings = getListings()
        val listing = listings.getOrNull(1) ?: listings.firstOrNull()
            ?: error("Extension '$name' ($packageName) exposes no listings")
        return getMangaList(listing, page)
    }

    suspend fun search(query: String, page: Int = 1): MangasPageInfo {
        val catalog = catalogSource
            ?: error("Extension '$name' ($packageName) does not implement CatalogSource")
        val titleFilter = catalog.getFilters().filterIsInstance<Filter.Title>().firstOrNull()
            ?: Filter.Title()
        titleFilter.value = query
        return search(listOf(titleFilter), page)
    }

    suspend fun search(filters: List<Filter<*>>, page: Int = 1): MangasPageInfo {
        val catalog = catalogSource
            ?: error("Extension '$name' ($packageName) does not implement CatalogSource")
        return catalog.getMangaList(filters, page)
    }

    suspend fun getMangaDetails(manga: MangaInfo): MangaInfo =
        source.getMangaDetails(manga, emptyList())

    suspend fun getChapterList(manga: MangaInfo): List<ChapterInfo> =
        source.getChapterList(manga, emptyList())

    fun supportsPaginatedChapters(): Boolean = source.supportsPaginatedChapters()

    suspend fun getChapterListPaged(manga: MangaInfo, page: Int = 1): ChaptersPageInfo =
        source.getChapterListPaged(manga, page, emptyList())

    suspend fun getRecommendations(manga: MangaInfo): List<RecommendationInfo> =
        source.getRecommendations(manga, emptyList())

    suspend fun getPageList(chapter: ChapterInfo): List<Page> =
        source.getPageList(chapter, emptyList())

    /**
     * Convenience helper that joins all [Text] pages of a chapter into readable paragraphs.
     */
    suspend fun getChapterText(chapter: ChapterInfo): String =
        getPageList(chapter)
            .filterIsInstance<Text>()
            .joinToString(separator = "\n\n") { it.text }

    /**
     * Returns `true` if the source's URL regex matches [url].
     */
    fun matchesUrl(url: String): Boolean {
        val pattern = source.getRegex().pattern
        return pattern.isNotEmpty() && source.getRegex().containsMatchIn(url)
    }

    /**
     * Resolves [url] via [DeepLinkSource.handleLink] if this extension supports deep links.
     */
    fun handleDeepLink(url: String): DeepLink? {
        val deepLinkSource = source as? DeepLinkSource ?: return null
        return runCatching { deepLinkSource.handleLink(url) }.getOrNull()
    }
}
