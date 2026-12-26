# 09. Source API

`LoadedExtension` wraps `ireader.core.source.Source` and `ireader.core.source.CatalogSource` with suspend helpers:

| Method | Description |
| --- | --- |
| `getListings()` | Available `Listing` tabs exposed by the source |
| `getPopular(page)` | Fetches the first listing (typically Popular) |
| `getLatest(page)` | Fetches the second listing (typically Latest, falls back to first) |
| `getMangaList(listing, page)` | Fetches a specific `Listing` page |
| `search(query, page)` | Populates `Filter.Title` and runs search |
| `search(filters, page)` | Runs search with a custom `List<Filter<*>>` |
| `getMangaDetails(manga)` | Fetches full novel metadata (author, description, cover, status) |
| `getChapterList(manga)` | Fetches the full chapter list |
| `supportsPaginatedChapters()` | Checks if the source paginates chapters |
| `getChapterListPaged(manga, page)` | Fetches a page of chapters |
| `getRecommendations(manga)` | Fetches recommended novels |
| `getPageList(chapter)` | Fetches raw `List<Page>` |
| `getChapterText(chapter)` | Joins all `Text` pages into paragraphs |
| `matchesUrl(url)` | Checks `source.getRegex()` against `url` |
| `handleDeepLink(url)` | Resolves `url` via `DeepLinkSource.handleLink(url)` |
