# KitHttpClients

Package: `io.github.ireaderkit.http`

Implements `ireader.core.http.HttpClientsInterface`.

## Constructor

```kotlin
class KitHttpClients(
    override val config: NetworkConfig = NetworkConfig(),
    override val sslConfig: SSLConfiguration = SSLConfiguration(),
    okHttpClientBuilder: OkHttpClient.Builder.() -> Unit = {},
)
```

## Properties

- `okHttpClient: OkHttpClient`
- `default: io.ktor.client.HttpClient`
- `cloudflareClient: io.ktor.client.HttpClient`
- `browser: BrowserEngine`
- `cookieSynchronizer: CookieSynchronizer`
- `config: NetworkConfig`
- `sslConfig: SSLConfiguration`
