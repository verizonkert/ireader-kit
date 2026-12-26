package io.github.ireaderkit

import io.github.ireaderkit.model.ExtensionEntry
import io.github.ireaderkit.repo.ExtensionRepoClient
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ExtensionRepoClientTest {

    @Test
    fun `fetchIndex parses IReader index_min_json entries`() = runTest {
        val sampleJson = """
            [
              {
                "pkg": "ireader.allnovelfull.en",
                "apk": "ireader-en-allnovelfull-v1.2.apk",
                "name": "AllNovelFull",
                "id": 3273374795580060030,
                "lang": "en",
                "code": 2,
                "version": "1.2",
                "description": "",
                "nsfw": false,
                "sourceDir": "main"
              }
            ]
        """.trimIndent()

        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(sampleJson.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val repoClient = ExtensionRepoClient(httpClient = client)
        val entries = repoClient.fetchIndex("https://example.com/repo")

        assertEquals(1, entries.size)
        val entry = entries.first()
        assertEquals("ireader.allnovelfull.en", entry.pkg)
        assertEquals("AllNovelFull", entry.name)
        assertEquals(3273374795580060030L, entry.id)
        assertEquals("en", entry.lang)
        assertEquals(2, entry.code)
        assertFalse(entry.nsfw)
        assertEquals(
            "https://example.com/repo/apk/ireader-en-allnovelfull-v1.2.apk",
            entry.apkUrl("https://example.com/repo/"),
        )
        assertEquals(
            "https://example.com/repo/icon/ireader-en-allnovelfull-v1.2.png",
            entry.iconUrl("https://example.com/repo/"),
        )
    }
}
