# Details & Reader

```kotlin
// Fetch full novel details
val details = ext.getMangaDetails(novel)

// Fetch chapters (standard or paginated)
val chapters = if (ext.supportsPaginatedChapters()) {
    ext.getChapterListPaged(details, page = 1).chapters
} else {
    ext.getChapterList(details)
}

// Read chapter text (joins Text pages)
val chapterText = ext.getChapterText(chapters.first())

// Or inspect raw pages (Text, ImageUrl, etc.)
val rawPages = ext.getPageList(chapters.first())
```
