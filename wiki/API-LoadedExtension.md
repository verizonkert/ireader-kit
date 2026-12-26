# LoadedExtension

Package: `io.github.ireaderkit.model`

## Properties

- `packageName: String`
- `name: String`
- `lang: String`
- `id: Long`
- `versionName: String`
- `versionCode: Long`
- `source: Source`
- `entry: ExtensionEntry?`
- `catalogSource: CatalogSource?`

## Methods

- `fun getListings(): List<Listing>`
- `suspend fun getMangaList(listing: Listing, page: Int = 1): MangasPageInfo`
- `suspend fun getPopular(page: Int = 1): MangasPageInfo`
- `suspend fun getLatest(page: Int = 1): MangasPageInfo`
- `suspend fun search(query: String, page: Int = 1): MangasPageInfo`
- `suspend fun search(filters: List<Filter<*>>, page: Int = 1): MangasPageInfo`
- `suspend fun getMangaDetails(manga: MangaInfo): MangaInfo`
- `suspend fun getChapterList(manga: MangaInfo): List<ChapterInfo>`
- `fun supportsPaginatedChapters(): Boolean`
- `suspend fun getChapterListPaged(manga: MangaInfo, page: Int = 1): ChaptersPageInfo`
- `suspend fun getRecommendations(manga: MangaInfo): List<RecommendationInfo>`
- `suspend fun getPageList(chapter: ChapterInfo): List<Page>`
- `suspend fun getChapterText(chapter: ChapterInfo): String`
- `fun matchesUrl(url: String): Boolean`
- `fun handleDeepLink(url: String): DeepLink?`
