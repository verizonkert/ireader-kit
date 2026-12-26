# 10. Data Models & Types

## IReaderKit Models

- `ExtensionEntry` — Parsed entry from `index.min.json` (`pkg`, `apk`, `name`, `id`, `lang`, `code`, `version`, `description`, `nsfw`, `sourceDir`).
- `LoadedExtension` — Instantiated extension (`packageName`, `name`, `lang`, `id`, `versionName`, `versionCode`, `source`, `entry`).
- `ExtensionUpdate` — Pair of `installed: LoadedExtension` and `remote: ExtensionEntry`.
- `DeepLinkMatch` — Pair of `extension: LoadedExtension` and `deepLink: DeepLink`.

## `ireader.core.source.model` Types (via `source-api`)

- `MangaInfo` — Novel/book metadata (`key`, `title`, `author`, `description`, `genres`, `status`, `cover`).
- `MangasPageInfo` — Paginated result (`mangas: List<MangaInfo>`, `hasNextPage: Boolean`).
- `ChapterInfo` — Chapter metadata (`key`, `name`, `dateUpload`, `number`, `scanlator`).
- `ChaptersPageInfo` — Paginated chapter result.
- `Page` — Sealed hierarchy including `Text`, `ImageUrl`, `ImageBase64`, `PageUrl`, `MovieUrl`, `Subtitle`.
- `Listing`, `Filter`, `Command`, `DeepLink`, `RecommendationInfo`.
