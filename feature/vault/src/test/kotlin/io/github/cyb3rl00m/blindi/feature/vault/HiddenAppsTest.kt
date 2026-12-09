package io.github.cyb3rl00m.blindi.feature.vault

import org.junit.Assert.assertEquals
import org.junit.Test

class HiddenAppsTest {
    @Test
    fun roundTripsAndCleansSeparators() {
        val apps = mapOf("org.example.chat" to "Chat", "com.bank.app" to "My\tBank\nApp")
        val decoded = HiddenApps.decode(HiddenApps.encode(apps))
        assertEquals(mapOf("org.example.chat" to "Chat", "com.bank.app" to "My Bank App"), decoded)
    }

    @Test
    fun emptyListDecodesToEmpty() {
        assertEquals(emptyMap<String, String>(), HiddenApps.decode(HiddenApps.encode(emptyMap())))
    }
}
