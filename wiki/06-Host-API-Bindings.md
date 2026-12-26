# 06. Host API Bindings

IReader extensions expect `ireader.core.source.Dependencies(httpClients, preferences)` at construction time. `ireader-kit` provides default implementations for both.

## HTTP & Browser Bindings (`KitHttpClients`)

`KitHttpClients` implements `ireader.core.http.HttpClientsInterface`:

- `default`: Ktor `HttpClient(OkHttp)` with `HttpCookies`, `HttpTimeout`, and `ContentNegotiation` (kotlinx.serialization JSON).
- `cloudflareClient`: Ktor `HttpClient(OkHttp)` sharing the same `OkHttpClient` and cookie jar.
- `okHttpClient`: Configurable via `okHttpClientBuilder: OkHttpClient.Builder.() -> Unit`.
- `cookieSynchronizer` & `WebViewCookieJar` backed by `AcceptAllCookiesStorage`.
- `browser`: Lazy `BrowserEngine()` instance.

## Preferences (`PreferenceStore`)

- `SharedPrefsPreferenceStore(context, name = "ireader_kit_prefs")`: Persists extension settings (`String`, `Long`, `Int`, `Float`, `Boolean`, `Set<String>`, custom objects, and JSON objects) in Android `SharedPreferences` with reactive `Flow`/`StateFlow` updates.
- `InMemoryPreferenceStore()`: Ephemeral `ConcurrentHashMap`-backed store for tests or temporary sessions.
