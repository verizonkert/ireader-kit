# Extension Preferences

By default `IReaderKit` uses `SharedPrefsPreferenceStore(context)`, which persists preferences in Android `SharedPreferences`.

To use a custom `SharedPreferences` file name or an in-memory store (for tests):

```kotlin
// Custom SharedPreferences file
val prefs = SharedPrefsPreferenceStore(context, name = "my_extension_prefs")
val kit = IReaderKit(context, preferenceStore = prefs)

// Ephemeral in-memory store
val testKit = IReaderKit(context, preferenceStore = InMemoryPreferenceStore())
```
