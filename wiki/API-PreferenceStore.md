# PreferenceStore

Package: `io.github.ireaderkit.prefs`

## Implementations

### `SharedPrefsPreferenceStore`

```kotlin
class SharedPrefsPreferenceStore(
    private val prefs: SharedPreferences,
) : PreferenceStore {
    constructor(context: Context, name: String = "ireader_kit_prefs")
}
```

### `InMemoryPreferenceStore`

```kotlin
class InMemoryPreferenceStore : PreferenceStore
```

Both implement `getString`, `getLong`, `getInt`, `getFloat`, `getBoolean`, `getStringSet`, `getObject`, and `getJsonObject` from `ireader.core.prefs.PreferenceStore`.
