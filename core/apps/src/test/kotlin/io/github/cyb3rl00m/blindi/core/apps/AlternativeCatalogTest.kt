package io.github.cyb3rl00m.blindi.core.apps

import io.github.cyb3rl00m.blindi.core.model.InstalledApp
import io.github.cyb3rl00m.blindi.core.model.PackageClassification
import io.github.cyb3rl00m.blindi.core.model.RiskClass
import io.github.cyb3rl00m.blindi.core.model.Verification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlternativeCatalogTest {

    @Test
    fun everyMappedAlternative_existsInCatalog() {
        AlternativeCatalog.replacements.flatMap { it.alternatives }.forEach {
            assertTrue(it, AlternativeCatalog.app(it) != null)
        }
    }

    @Test
    fun sourceAvailableApps_areNotLabelledOpenSource() {
        assertFalse(AlternativeCatalog.app("org.futo.inputmethod.latin")!!.openSource)
        assertTrue(AlternativeCatalog.apps.filter { it.openSource }.all { it.license.isNotBlank() && it.repository.startsWith("https://") })
    }

    @Test
    fun storePages_pointOnlyToFdroidOrOfficialSites() {
        AlternativeCatalog.apps.forEach { app ->
            if (app.source == DistributionSource.FDROID) assertEquals("https://f-droid.org/packages/${app.packageName}/", app.storePage)
            else assertTrue(app.storePage.startsWith("https://"))
        }
    }

    @Test
    fun suggestions_onlyForActiveMappedApps() {
        fun app(pkg: String, enabled: Boolean = true) = InstalledApp(
            pkg, pkg, null, true, enabled, true, null, false, emptyList(), emptyList(), Verification.VERIFIED, false,
            PackageClassification(RiskClass.SAFE_CANDIDATE, null, "", "", true),
        )
        val s = AlternativeCatalog.suggestions(
            listOf(app("com.google.android.apps.photos"), app("com.google.android.youtube", enabled = false), app("com.example.other")),
        )
        assertEquals(listOf("com.google.android.apps.photos"), s.map { it.installed.packageName })
        assertEquals("Fossify Gallery", s.single().alternatives.single().name)
    }
}
