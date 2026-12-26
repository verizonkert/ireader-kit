# 12. Security & Limitations

## Security Considerations

- **Dynamic Code Execution**: Extension APKs are loaded dynamically using `DexClassLoader` / `PathClassLoader` inside your app's process. Only load extension APKs from trusted repositories.
- **Android 14+ Read-Only DEX**: `ExtensionLoader.loadFromApk()` calls `apkFile.setReadOnly()` before creating `DexClassLoader` to satisfy Android 14+ security restrictions.
- **No Built-in Signature Verification**: `ireader-kit` does not verify APK signing certificates or SHA-256 checksums before loading. Add signature/hash checks in your host app if loading untrusted APKs.

## Current Limitations

- **Cloudflare Interactive Challenges**: `KitHttpClients` uses a default `BrowserEngine()` without a host WebView challenge UI. Sites requiring interactive Cloudflare Turnstile/IUAM solving need a custom `CloudflareBypassHandler` or WebView integration.
- **APK Extensions Only**: Kotlin/JS extension bundles are not supported.
- **No Persistence / Reader UI**: Library favorites, reading progress, offline chapter storage, and TTS are left to the host application.
