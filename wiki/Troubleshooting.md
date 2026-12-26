# Troubleshooting

## `UnsupportedClassVersionError` in Unit Tests

`io.github.ireaderorg:source-api:1.5.3` is compiled for Java 21. Run Gradle with JDK 21:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat :ireader-kit:testDebugUnitTest --no-daemon
```

## `SecurityException: Writable dex file is not allowed` (Android 14+)

Android 14+ rejects `DexClassLoader` on writable APK files. `ExtensionLoader.loadFromApk()` calls `apkFile.setReadOnly()` automatically; if you copy APKs manually before calling `loadFromApk()`, ensure the file is writable only during copy.

## `Unable to load IReader Source`

- Verify the APK is a compiled Android IReader extension (not a Kotlin/JS bundle).
- Check that the APK contains `tachiyomix.extension.Extension` or `<meta-data android:name="source.class" ... />`.
