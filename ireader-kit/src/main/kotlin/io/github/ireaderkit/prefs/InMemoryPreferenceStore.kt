package io.github.ireaderkit.prefs

import ireader.core.prefs.Preference
import ireader.core.prefs.PreferenceStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule
import java.util.concurrent.ConcurrentHashMap

/**
 * In-memory [PreferenceStore] suitable for tests or ephemeral extension sessions.
 */
class InMemoryPreferenceStore : PreferenceStore {
    private val map = ConcurrentHashMap<String, Any?>()

    override fun getString(key: String, defaultValue: String): Preference<String> =
        entry(key, defaultValue)

    override fun getLong(key: String, defaultValue: Long): Preference<Long> =
        entry(key, defaultValue)

    override fun getInt(key: String, defaultValue: Int): Preference<Int> =
        entry(key, defaultValue)

    override fun getFloat(key: String, defaultValue: Float): Preference<Float> =
        entry(key, defaultValue)

    override fun getBoolean(key: String, defaultValue: Boolean): Preference<Boolean> =
        entry(key, defaultValue)

    override fun getStringSet(key: String, defaultValue: Set<String>): Preference<Set<String>> =
        entry(key, defaultValue)

    override fun <T> getObject(
        key: String,
        defaultValue: T,
        serializer: (T) -> String,
        deserializer: (String) -> T,
    ): Preference<T> = entry(key, defaultValue)

    override fun <T> getJsonObject(
        key: String,
        defaultValue: T,
        serializer: KSerializer<T>,
        serializersModule: SerializersModule,
    ): Preference<T> {
        val json = Json {
            ignoreUnknownKeys = true
            this.serializersModule = serializersModule
        }
        return getObject(
            key = key,
            defaultValue = defaultValue,
            serializer = { json.encodeToString(serializer, it) },
            deserializer = { json.decodeFromString(serializer, it) },
        )
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T> entry(key: String, defaultValue: T): Preference<T> =
        object : Preference<T> {
            private val flow = MutableStateFlow((map[key] as? T) ?: defaultValue)

            override fun key(): String = key

            override fun get(): T = (map[key] as? T) ?: defaultValue

            override fun set(value: T) {
                map[key] = value
                flow.value = value
            }

            override fun isSet(): Boolean = map.containsKey(key)

            override fun delete() {
                map.remove(key)
                flow.value = defaultValue
            }

            override fun defaultValue(): T = defaultValue

            override fun changes(): Flow<T> = flow.asStateFlow()

            override fun stateIn(scope: CoroutineScope): StateFlow<T> =
                flow.stateIn(scope, SharingStarted.Eagerly, get())
        }
}
