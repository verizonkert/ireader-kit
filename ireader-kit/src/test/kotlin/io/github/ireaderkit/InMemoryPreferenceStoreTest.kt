package io.github.ireaderkit

import io.github.ireaderkit.prefs.InMemoryPreferenceStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InMemoryPreferenceStoreTest {

    @Test
    fun `read write delete and flow updates work`() = runTest {
        val store = InMemoryPreferenceStore()
        val pref = store.getString("base_url", "https://default.example")

        assertFalse(pref.isSet())
        assertEquals("https://default.example", pref.get())

        pref.set("https://custom.example")
        assertTrue(pref.isSet())
        assertEquals("https://custom.example", pref.get())
        assertEquals("https://custom.example", pref.changes().first())

        pref.delete()
        assertFalse(pref.isSet())
        assertEquals("https://default.example", pref.get())
    }
}
