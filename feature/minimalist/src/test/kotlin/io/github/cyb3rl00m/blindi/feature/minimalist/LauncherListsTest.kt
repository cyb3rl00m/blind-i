package io.github.cyb3rl00m.blindi.feature.minimalist

import org.junit.Assert.assertEquals
import org.junit.Test

class LauncherListsTest {
    private val apps = listOf(
        LaunchableApp("Signal", "org.thoughtcrime.securesms", "Main"),
        LaunchableApp("camera", "com.example.camera", "Cam"),
        LaunchableApp("Browser", "org.mozilla.fennec_fdroid", "Browser"),
    )

    @Test
    fun visible_sortsCaseInsensitively_hidesAndSearches() {
        assertEquals(listOf("Browser", "camera", "Signal"), LauncherLists.visible(apps, emptySet(), "").map { it.label })
        assertEquals(listOf("Browser", "Signal"), LauncherLists.visible(apps, setOf(apps[1].key), "").map { it.label })
        assertEquals(listOf("Signal"), LauncherLists.visible(apps, emptySet(), "SIG").map { it.label })
    }

    @Test
    fun favorites_keepOrder_skipUninstalled_andAreCapped() {
        val keys = listOf(apps[2].key, "gone/Activity", apps[0].key)
        assertEquals(listOf("Browser", "Signal"), LauncherLists.favorites(apps, keys).map { it.label })
        val many = (1..20).fold(emptyList<String>()) { acc, i -> LauncherLists.toggleFavorite(acc, "p$i/A") }
        assertEquals(LauncherPrefs.MAX_FAVORITES, many.size)
        assertEquals(emptyList<String>(), LauncherLists.toggleFavorite(listOf("x/A"), "x/A"))
    }
}
