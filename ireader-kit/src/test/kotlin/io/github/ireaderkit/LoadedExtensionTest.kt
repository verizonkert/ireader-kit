package io.github.ireaderkit

import io.github.ireaderkit.model.CompatibilityConfig
import io.github.ireaderkit.model.ExtensionEntry
import io.github.ireaderkit.model.LoadedExtension
import ireader.core.source.CatalogSource
import ireader.core.source.DeepLinkSource
import ireader.core.source.model.ChapterInfo
import ireader.core.source.model.Command
import ireader.core.source.model.DeepLink
import ireader.core.source.model.Filter
import ireader.core.source.model.Listing
import ireader.core.source.model.MangaInfo
import ireader.core.source.model.MangasPageInfo
import ireader.core.source.model.Page
import ireader.core.source.model.Text
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LoadedExtensionTest {

    private class FakeCatalogSource : CatalogSource, DeepLinkSource {
        override val id: Long = 42L
        override val name: String = "FakeSource"
        override val lang: String = "en"

        private val popularListing = object : Listing("Popular") {}
        private val latestListing = object : Listing("Latest") {}

        override fun getRegex(): Regex = Regex("https://fake\\.example/novel/.*")
        override fun findMangaKey(url: String): String? =
            if (url.startsWith("https://fake.example/novel/")) url.removePrefix("https://fake.example") else null

        override fun handleLink(url: String): DeepLink? {
            val key = findMangaKey(url) ?: return null
            return DeepLink.Manga(key)
        }

        override fun getListings(): List<Listing> = listOf(popularListing, latestListing)
        override fun getFilters(): List<Filter<*>> = listOf(Filter.Title())
        override fun getCommands(): List<Command<*>> = emptyList()

        override suspend fun getMangaList(sort: Listing?, page: Int): MangasPageInfo {
            val title = if (sort == latestListing) "Latest Novel" else "Popular Novel"
            return MangasPageInfo(
                mangas = listOf(MangaInfo(key = "/novel/1", title = title)),
                hasNextPage = false,
            )
        }

        override suspend fun getMangaList(filters: List<Filter<*>>, page: Int): MangasPageInfo {
            val query = filters.filterIsInstance<Filter.Title>().firstOrNull()?.value.orEmpty()
            return MangasPageInfo(
                mangas = listOf(MangaInfo(key = "/search/1", title = "Result: $query")),
                hasNextPage = false,
            )
        }

        override suspend fun getMangaDetails(manga: MangaInfo, commands: List<Command<*>>): MangaInfo =
            manga.copy(author = "Author")

        override suspend fun getChapterList(manga: MangaInfo, commands: List<Command<*>>): List<ChapterInfo> =
            listOf(ChapterInfo(key = "/ch/1", name = "Chapter 1"))

        override suspend fun getPageList(chapter: ChapterInfo, commands: List<Command<*>>): List<Page> =
            listOf(Text("Paragraph one."), Text("Paragraph two."))
    }

    @Test
    fun `LoadedExtension delegates popular, latest, search, and chapter text`() = runTest {
        val ext = LoadedExtension(
            packageName = "ireader.fake.en",
            name = "FakeSource",
            lang = "en",
            id = 42L,
            versionName = "1.0",
            versionCode = 1L,
            source = FakeCatalogSource(),
        )

        assertEquals("Popular Novel", ext.getPopular().mangas.first().title)
        assertEquals("Latest Novel", ext.getLatest().mangas.first().title)
        assertEquals("Result: dragon", ext.search("dragon").mangas.first().title)
        assertEquals(
            "Result: custom",
            ext.search(listOf(Filter.Title().apply { value = "custom" })).mangas.first().title,
        )
        assertEquals("Paragraph one.\n\nParagraph two.", ext.getChapterText(ChapterInfo(key = "/ch/1", name = "Chapter 1")))
        assertTrue(ext.matchesUrl("https://fake.example/novel/abc"))
        assertFalse(ext.matchesUrl("https://other.example/novel/abc"))
        assertEquals("/novel/abc", ext.handleDeepLink("https://fake.example/novel/abc")?.key)
        assertNull(ext.handleDeepLink("https://other.example/novel/abc"))
    }

    @Test
    fun `findUpdates returns only extensions with higher remote version code`() {
        val ext1 = LoadedExtension(
            packageName = "ireader.fake.en",
            name = "FakeSource",
            lang = "en",
            id = 42L,
            versionName = "1.0",
            versionCode = 1L,
            source = FakeCatalogSource(),
        )
        val ext2 = ext1.copy(packageName = "ireader.uptodate.en", versionName = "1.3", versionCode = 3L)

        val remote = listOf(
            ExtensionEntry(
                pkg = "ireader.fake.en",
                apk = "ireader-en-fake-v1.2.apk",
                name = "FakeSource",
                id = 42L,
                lang = "en",
                code = 2,
                version = "1.2",
            ),
            ExtensionEntry(
                pkg = "ireader.uptodate.en",
                apk = "ireader-en-uptodate-v1.3.apk",
                name = "UpToDate",
                id = 43L,
                lang = "en",
                code = 3,
                version = "1.3",
            ),
        )

        val updates = IReaderKit.findUpdates(remote, listOf(ext1, ext2))
        assertEquals(1, updates.size)
        assertEquals("ireader.fake.en", updates.first().installed.packageName)
        assertEquals(2, updates.first().remote.code)
    }

    @Test
    fun `findUpdatesMultiRepo picks highest compatible version, detects breaking changes and sha256 rebuilds`() {
        val installed = LoadedExtension(
            packageName = "ireader.fake.en",
            name = "FakeSource",
            lang = "en",
            id = 42L,
            versionName = "1.2.0",
            versionCode = 2L,
            source = FakeCatalogSource(),
            sha256 = "aaaa",
        )
        val rebuildInstalled = installed.copy(
            packageName = "ireader.rebuild.en",
            versionName = "1.0.0",
            versionCode = 1L,
            sha256 = "oldhash",
        )

        val repo1 = listOf(
            ExtensionEntry(
                pkg = "ireader.fake.en",
                apk = "fake-1.3.apk",
                name = "Fake",
                id = 42L,
                lang = "en",
                code = 3,
                version = "1.3.0",
                minAppVersion = 10,
            ),
            ExtensionEntry(
                pkg = "ireader.rebuild.en",
                apk = "rebuild-1.0.apk",
                name = "Rebuild",
                id = 44L,
                lang = "en",
                code = 1,
                version = "1.0.0",
                sha256 = "newhash",
            ),
        )
        val repo2 = listOf(
            ExtensionEntry(
                pkg = "ireader.fake.en",
                apk = "fake-2.0.apk",
                name = "Fake",
                id = 42L,
                lang = "en",
                code = 5,
                version = "2.0.0",
                minAppVersion = 10,
                maxAppVersion = 20,
            ),
            // Incompatible (minAppVersion = 99) -> should be ignored
            ExtensionEntry(
                pkg = "ireader.fake.en",
                apk = "fake-3.0.apk",
                name = "Fake",
                id = 42L,
                lang = "en",
                code = 9,
                version = "3.0.0",
                minAppVersion = 99,
            ),
        )

        val updates = IReaderKit.findUpdatesMultiRepo(
            repoEntries = mapOf("https://repo1" to repo1, "https://repo2" to repo2),
            installed = listOf(installed, rebuildInstalled),
            compatibility = CompatibilityConfig(appVersion = 15),
        )

        assertEquals(2, updates.size)
        val fakeUpdate = updates.first { it.installed.packageName == "ireader.fake.en" }
        assertEquals("https://repo2", fakeUpdate.repoUrl)
        assertEquals("2.0.0", fakeUpdate.newVersion)
        assertTrue(fakeUpdate.isBreakingChange)
        assertFalse(fakeUpdate.isRebuild)

        val rebuildUpdate = updates.first { it.installed.packageName == "ireader.rebuild.en" }
        assertTrue(rebuildUpdate.isRebuild)
        assertFalse(rebuildUpdate.isBreakingChange)
    }
}
