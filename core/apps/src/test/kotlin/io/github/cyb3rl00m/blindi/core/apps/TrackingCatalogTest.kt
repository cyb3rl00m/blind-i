package io.github.cyb3rl00m.blindi.core.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackingCatalogTest {
    private fun sys(pkg: String) = RawPackage(pkg, pkg, "1", true, true, true, null, emptyList(), emptyList(), emptyList())

    @Test
    fun scan_findsTelemetry_preselectsIt_butNeverPreselectsGoogleCore() {
        val inv = AppAnalyzer.analyze(
            RawInventory(
                "Xiaomi", "Redmi", "io.github.cyb3rl00m.blindi",
                listOf(sys("com.miui.analytics"), sys("com.google.android.gms"), sys("com.example.unrelated")),
                SystemRoles(), true,
            ),
            0,
        )
        val items = TrackingCatalog.scan(inv.apps)
        assertEquals(listOf("com.miui.analytics", "com.google.android.gms"), items.map { it.packageName })
        assertTrue(items.first().preselected)
        assertFalse(items.last().preselected)
        assertTrue("com.google.android.gms" in TrackingCatalog.expertAllowed)
        assertFalse("com.android.systemui" in TrackingCatalog.expertAllowed)
    }

    @Test
    fun newCatalogEntries_mapToExistingApps() {
        assertEquals("Open Camera", AlternativeCatalog.replacementFor("com.sec.android.app.camera")!!.alternatives.map { AlternativeCatalog.app(it)!!.name }.single())
        assertTrue(AlternativeCatalog.vpnApps.any { it.packageName == "ch.protonvpn.android" })
    }
}
