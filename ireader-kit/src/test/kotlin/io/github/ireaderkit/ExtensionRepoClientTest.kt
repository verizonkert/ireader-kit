package io.github.ireaderkit

import io.github.ireaderkit.model.ExtensionEntry
import io.github.ireaderkit.repo.ChecksumMismatchException
import io.github.ireaderkit.repo.ExtensionRepoClient
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ExtensionRepoClientTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createValidZipBytes(entryName: String = "classes.dex", content: ByteArray = "dex".toByteArray()): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry(entryName))
            zos.write(content)
            zos.closeEntry()
        }
        return baos.toByteArray()
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private val sampleEntry = ExtensionEntry(
        pkg = "ireader.allnovelfull.en",
        apk = "ireader-en-allnovelfull-v1.2.apk",
        name = "AllNovelFull",
        id = 3273374795580060030,
        lang = "en",
        code = 2,
        version = "1.2",
        description = "",
        nsfw = false,
        sourceDir = "main",
    )

    @Test
    fun `fetchIndex parses IReader index_min_json entries and supports conditional 304 and forceRefresh`() = runTest {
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

        var callCount = 0
        var sawIfNoneMatch = false
        var sawNoCacheOnForce = false

        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                callCount++
                val req = chain.request()
                val ifNoneMatch = req.header("If-None-Match")
                val cacheControl = req.header("Cache-Control").orEmpty()

                if (cacheControl.contains("no-cache")) {
                    sawNoCacheOnForce = true
                }

                if (ifNoneMatch == "\"v1\"") {
                    sawIfNoneMatch = true
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(304)
                        .message("Not Modified")
                        .body("".toResponseBody(null))
                        .build()
                } else {
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .header("ETag", "\"v1\"")
                        .body(sampleJson.toResponseBody("application/json".toMediaType()))
                        .build()
                }
            }
            .build()

        val repoClient = ExtensionRepoClient(httpClient = client)
        val first = repoClient.fetchIndex("https://example.com/repo")
        assertEquals(1, first.size)
        assertEquals("ireader.allnovelfull.en", first.first().pkg)

        // Second call uses ETag -> 304 Not Modified
        val second = repoClient.fetchIndex("https://example.com/repo")
        assertTrue(sawIfNoneMatch)
        assertEquals(1, second.size)

        // Force refresh bypasses conditional cache
        val third = repoClient.fetchIndex("https://example.com/repo", forceRefresh = true)
        assertTrue(sawNoCacheOnForce)
        assertEquals(1, third.size)
        assertEquals(3, callCount)

        // Clear repo cache
        repoClient.clearRepositoryCache()
    }

    @Test
    fun `fetchRepositories returns partial-failure-safe results`() = runTest {
        val json = """[{"pkg":"ireader.a.en","apk":"a.apk","name":"A","id":1,"lang":"en","code":1,"version":"1.0"}]"""
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val url = chain.request().url.toString()
                if (url.contains("good")) {
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(json.toResponseBody("application/json".toMediaType()))
                        .build()
                } else {
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(500)
                        .message("Server Error")
                        .body("".toResponseBody(null))
                        .build()
                }
            }
            .build()

        val repoClient = ExtensionRepoClient(httpClient = client)
        val results = repoClient.fetchRepositories(
            listOf("https://good.example/repo", "https://bad.example/repo"),
        )
        assertTrue(results["https://good.example/repo"]!!.isSuccess)
        assertTrue(results["https://bad.example/repo"]!!.isFailure)
    }

    @Test
    fun `fetchApkMetadata parses HEAD and gracefully handles 405`() = runTest {
        var return405 = false
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                if (return405) {
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(405)
                        .message("Method Not Allowed")
                        .body("".toResponseBody(null))
                        .build()
                } else {
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .header("Content-Length", "12345")
                        .header("ETag", "\"abc\"")
                        .header("Last-Modified", "Wed, 01 Jan 2025 00:00:00 GMT")
                        .body("".toResponseBody(null))
                        .build()
                }
            }
            .build()

        val repoClient = ExtensionRepoClient(httpClient = client)
        val meta = repoClient.fetchApkMetadata(sampleEntry, "https://example.com/repo")
        assertTrue(meta.supportsHead)
        assertEquals(12345L, meta.contentLength)
        assertEquals("\"abc\"", meta.eTag)

        return405 = true
        val fallback = repoClient.fetchApkMetadata(sampleEntry, "https://example.com/repo")
        assertFalse(fallback.supportsHead)
    }

    @Test
    fun `downloadApk supports Range 206 resume, 416 recovery, SHA-256 verification, and progress`() = runTest {
        val fullBytes = createValidZipBytes("classes.dex", ByteArray(256) { it.toByte() })
        val expectedHash = sha256(fullBytes)
        val dest = File(tempFolder.root, "test.apk")
        val part = File(tempFolder.root, "test.apk.part")

        // Seed stale oversized .part to test 416 recovery first
        part.writeBytes(ByteArray(999))

        var saw416 = false
        var saw206 = false
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val range = chain.request().header("Range")
                if (range == "bytes=999-") {
                    saw416 = true
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(416)
                        .message("Range Not Satisfiable")
                        .body("".toResponseBody(null))
                        .build()
                } else if (range != null && range.startsWith("bytes=")) {
                    saw206 = true
                    val start = range.removePrefix("bytes=").removeSuffix("-").toInt()
                    val slice = fullBytes.copyOfRange(start, fullBytes.size)
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(206)
                        .message("Partial Content")
                        .header("Content-Length", slice.size.toString())
                        .body(slice.toResponseBody("application/vnd.android.package-archive".toMediaType()))
                        .build()
                } else {
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .header("Content-Length", fullBytes.size.toString())
                        .body(fullBytes.toResponseBody("application/vnd.android.package-archive".toMediaType()))
                        .build()
                }
            }
            .build()

        val repoClient = ExtensionRepoClient(httpClient = client)
        var lastRead = 0L
        repoClient.downloadApk(
            entry = sampleEntry,
            repoBaseUrl = "https://example.com/repo",
            destinationFile = dest,
            expectedSha256 = expectedHash,
            onProgress = { read, _ -> lastRead = read },
        )

        assertTrue(saw416)
        assertFalse(saw206)
        assertTrue(dest.exists())
        assertFalse(part.exists())
        assertEquals(fullBytes.size.toLong(), lastRead)

        // Now test 206 resume directly
        dest.delete()
        val split = fullBytes.size / 2
        part.writeBytes(fullBytes.copyOfRange(0, split))
        repoClient.downloadApk(
            entry = sampleEntry,
            repoBaseUrl = "https://example.com/repo",
            destinationFile = dest,
            expectedSha256 = expectedHash,
        )
        assertTrue(saw206)
        assertTrue(dest.exists())
        assertEquals(expectedHash, ExtensionRepoClient.sha256Hex(dest))
    }

    @Test(expected = ChecksumMismatchException::class)
    fun `downloadApk deletes bad file on SHA-256 mismatch`() = runTest {
        val fullBytes = createValidZipBytes()
        val dest = File(tempFolder.root, "bad.apk")
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(fullBytes.toResponseBody(null))
                    .build()
            }
            .build()

        val repoClient = ExtensionRepoClient(httpClient = client)
        try {
            repoClient.downloadApk(
                entry = sampleEntry,
                repoBaseUrl = "https://example.com/repo",
                destinationFile = dest,
                expectedSha256 = "0000000000000000",
                maxRetries = 0,
            )
        } finally {
            assertFalse(dest.exists())
            assertFalse(File(tempFolder.root, "bad.apk.part").exists())
        }
    }

    @Test
    fun `downloadApk retries on transient IOException and rejects Zip Slip`() = runTest {
        val validBytes = createValidZipBytes()
        var attempts = 0
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                attempts++
                if (attempts == 1) throw IOException("transient")
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(validBytes.toResponseBody(null))
                    .build()
            }
            .build()

        val dest = File(tempFolder.root, "retry.apk")
        val repoClient = ExtensionRepoClient(httpClient = client)
        repoClient.downloadApk(
            entry = sampleEntry,
            repoBaseUrl = "https://example.com/repo",
            destinationFile = dest,
            maxRetries = 1,
            retryDelayMs = 1L,
        )
        assertEquals(2, attempts)
        assertTrue(dest.exists())

        // Zip Slip rejection
        val slipBytes = createValidZipBytes("../evil.dex")
        val slipClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(slipBytes.toResponseBody(null))
                    .build()
            }
            .build()
        val slipRepo = ExtensionRepoClient(httpClient = slipClient)
        var threwSecurity = false
        try {
            slipRepo.downloadApk(
                entry = sampleEntry,
                repoBaseUrl = "https://example.com/repo",
                destinationFile = File(tempFolder.root, "slip.apk"),
                maxRetries = 0,
            )
        } catch (_: SecurityException) {
            threwSecurity = true
        }
        assertTrue(threwSecurity)
    }
}
