# Custom OkHttp & Cloudflare

You can customize the underlying `OkHttpClient` (for custom User-Agent, logging, disk cache, or proxy) when creating `KitHttpClients`:

```kotlin
val httpClients = KitHttpClients(
    okHttpClientBuilder = {
        addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("User-Agent", "Mozilla/5.0 ...")
                .build()
            chain.proceed(request)
        }
    }
)

val kit = IReaderKit(
    context = context,
    httpClients = httpClients,
)
```

For sites requiring interactive Cloudflare Turnstile/IUAM solving, provide a custom `HttpClientsInterface` implementation with your own `CloudflareBypassHandler` / WebView solver.
