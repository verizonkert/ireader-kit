package io.github.ireaderkit.http

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.cookies.HttpCookies
import io.ktor.serialization.kotlinx.json.json
import ireader.core.http.AcceptAllCookiesStorage
import ireader.core.http.BrowserEngine
import ireader.core.http.CookieSynchronizer
import ireader.core.http.HttpClientsInterface
import ireader.core.http.NetworkConfig
import ireader.core.http.SSLConfiguration
import ireader.core.http.WebViewCookieJar
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Default [HttpClientsInterface] implementation for running IReader extensions inside any Android app.
 */
class KitHttpClients(
    override val config: NetworkConfig = NetworkConfig(),
    override val sslConfig: SSLConfiguration = SSLConfiguration(),
    okHttpClientBuilder: OkHttpClient.Builder.() -> Unit = {},
) : HttpClientsInterface {

    private val cookiesStorage = AcceptAllCookiesStorage()
    private val webViewCookieJar = WebViewCookieJar(cookiesStorage)
    override val cookieSynchronizer: CookieSynchronizer =
        CookieSynchronizer(webViewCookieJar, cookiesStorage).also {
            webViewCookieJar.setCookieSynchronizer(it)
        }

    override val browser: BrowserEngine by lazy { BrowserEngine() }

    val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(config.connectTimeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(config.readTimeoutMinutes, TimeUnit.MINUTES)
            .callTimeout(config.callTimeoutMinutes, TimeUnit.MINUTES)
            .cookieJar(webViewCookieJar)
            .apply { sslConfig.applyTo(this) }
            .apply(okHttpClientBuilder)
            .build()
    }

    override val default: HttpClient by lazy { buildKtorClient() }

    override val cloudflareClient: HttpClient by lazy { buildKtorClient() }

    private fun buildKtorClient(): HttpClient = HttpClient(OkHttp) {
        engine {
            preconfigured = okHttpClient
        }
        install(HttpCookies) {
            storage = cookiesStorage
        }
        install(HttpTimeout) {
            connectTimeoutMillis = config.connectTimeoutSeconds * 1000L
            socketTimeoutMillis = config.readTimeoutMinutes * 60_000L
            requestTimeoutMillis = config.callTimeoutMinutes * 60_000L
        }
        install(ContentNegotiation) {
            json(
                Json {
                    ignoreUnknownKeys = true
                    isLenient = true
                }
            )
        }
    }
}
