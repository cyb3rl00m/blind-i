package io.github.cyb3rl00m.blindi.feature.apps

import io.github.cyb3rl00m.blindi.core.model.InstalledApp
import io.github.cyb3rl00m.blindi.core.model.PackageClassification
import io.github.cyb3rl00m.blindi.core.model.RiskClass
import io.github.cyb3rl00m.blindi.core.model.Verification
import org.junit.Assert.assertEquals
import org.junit.Test

class AppFilterTest {

    private fun app(pkg: String, system: Boolean, risk: RiskClass, enabled: Boolean = true) = InstalledApp(
        pkg, pkg.substringAfterLast('.'), "1", system, enabled, true, null, false, emptyList(), emptyList(),
        Verification.VERIFIED, pkg.startsWith("com.google."), PackageClassification(risk, null, "", "", true),
    )

    private val apps = listOf(
        app("com.example.notes", false, RiskClass.USER_APP),
        app("com.google.android.youtube", true, RiskClass.SAFE_CANDIDATE),
        app("com.google.android.gms", true, RiskClass.CRITICAL),
        app("com.miui.analytics", true, RiskClass.SAFE_CANDIDATE, enabled = false),
    )

    @Test
    fun safeFilter_onlyShowsEnabledSafeCandidates() {
        assertEquals(listOf("com.google.android.youtube"), filterApps(apps, AppFilter.SAFE, "").map { it.packageName })
    }

    @Test
    fun search_matchesLabelOrPackage() {
        assertEquals(listOf("com.google.android.gms"), filterApps(apps, AppFilter.ALL, "GMS").map { it.packageName })
        assertEquals(2, filterApps(apps, AppFilter.GOOGLE, "").size)
        assertEquals(listOf("com.miui.analytics"), filterApps(apps, AppFilter.DISABLED, "").map { it.packageName })
    }
}
