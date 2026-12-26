package io.github.ireaderkit.prefs

import android.content.Context
import android.content.SharedPreferences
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

/**
 * Android [SharedPreferences]-backed implementation of IReader's [PreferenceStore].
 */
class SharedPrefsPreferenceStore(
    private val prefs: SharedPreferences,
) : PreferenceStore {

    constructor(
        context: Context,
        name: String = "ireader_kit_prefs",
    ) : this(context.getSharedPreferences(name, Context.MODE_PRIVATE))

    override fun getString(key: String, defaultValue: String): Preference<String> =
        SharedPrefEntry(
            key = key,
            defaultValue = defaultValue,
            reader = { prefs.getString(key, defaultValue) ?: defaultValue },
            writer = { edit().putString(key, it).apply() },
        )

    override fun getLong(key: String, defaultValue: Long): Preference<Long> =
        SharedPrefEntry(
            key = key,
            defaultValue = defaultValue,
            reader = { prefs.getLong(key, defaultValue) },
            writer = { edit().putLong(key, it).apply() },
        )

    override fun getInt(key: String, defaultValue: Int): Preference<Int> =
        SharedPrefEntry(
            key = key,
            defaultValue = defaultValue,
            reader = { prefs.getInt(key, defaultValue) },
            writer = { edit().putInt(key, it).apply() },
        )

    override fun getFloat(key: String, defaultValue: Float): Preference<Float> =
        SharedPrefEntry(
            key = key,
            defaultValue = defaultValue,
            reader = { prefs.getFloat(key, defaultValue) },
            writer = { edit().putFloat(key, it).apply() },
        )

    override fun getBoolean(key: String, defaultValue: Boolean): Preference<Boolean> =
        SharedPrefEntry(
            key = key,
            defaultValue = defaultValue,
            reader = { prefs.getBoolean(key, defaultValue) },
            writer = { edit().putBoolean(key, it).apply() },
        )

    override fun getStringSet(key: String, defaultValue: Set<String>): Preference<Set<String>> =
        SharedPrefEntry(
            key = key,
            defaultValue = defaultValue,
            reader = { prefs.getStringSet(key, defaultValue) ?: defaultValue },
            writer = { edit().putStringSet(key, it).apply() },
        )

    override fun <T> getObject(
        key: String,
        defaultValue: T,
        serializer: (T) -> String,
        deserializer: (String) -> T,
    ): Preference<T> = SharedPrefEntry(
        key = key,
        defaultValue = defaultValue,
        reader = {
            val raw = prefs.getString(key, null)
            if (raw != null) deserializer(raw) else defaultValue
        },
        writer = { edit().putString(key, serializer(it)).apply() },
    )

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

    private fun edit(): SharedPreferences.Editor = prefs.edit()

    private inner class SharedPrefEntry<T>(
        private val key: String,
        private val defaultValue: T,
        private val reader: () -> T,
        private val writer: (T) -> Unit,
    ) : Preference<T> {
        private val flow = MutableStateFlow(reader())

        override fun key(): String = key

        override fun get(): T = reader()

        override fun set(value: T) {
            writer(value)
            flow.value = value
        }

        override fun isSet(): Boolean = prefs.contains(key)

        override fun delete() {
            prefs.edit().remove(key).apply()
            flow.value = defaultValue
        }

        override fun defaultValue(): T = defaultValue

        override fun changes(): Flow<T> = flow.asStateFlow()

        override fun stateIn(scope: CoroutineScope): StateFlow<T> =
            flow.stateIn(scope, SharingStarted.Eagerly, get())
    }
}
