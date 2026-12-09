package io.github.cyb3rl00m.blindi.core.apps

import io.github.cyb3rl00m.blindi.core.model.Assessment
import io.github.cyb3rl00m.blindi.core.model.DeviceAudit
import io.github.cyb3rl00m.blindi.core.model.DeviceIdentity
import io.github.cyb3rl00m.blindi.core.model.Finding
import io.github.cyb3rl00m.blindi.core.model.PermissionGroup
import io.github.cyb3rl00m.blindi.core.model.RiskClass
import io.github.cyb3rl00m.blindi.core.model.TrackerCategory
import io.github.cyb3rl00m.blindi.core.model.Vendor
import io.github.cyb3rl00m.blindi.core.model.Verification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppsLogicTest {

    private val own = "io.github.cyb3rl00m.blindi"

    private fun raw(
        pkg: String,
        system: Boolean = false,
        permissions: List<Pair<String, Boolean>> = emptyList(),
        components: List<String>? = emptyList(),
        meta: List<String> = emptyList(),
        enabled: Boolean = true,
    ) = RawPackage(pkg, pkg, "1", system, enabled, true, null, permissions, components, meta)

    private fun inventory(vararg packages: RawPackage, manufacturer: String = "samsung", roles: SystemRoles = SystemRoles()) =
        AppAnalyzer.analyze(RawInventory(manufacturer, manufacturer, own, packages.toList(), roles, true), 0)

    @Test
    fun vendorDetection_coversRequestedBrands() {
        assertEquals(Vendor.SAMSUNG, Vendors.detect("samsung", "samsung"))
        assertEquals(Vendor.XIAOMI, Vendors.detect("Xiaomi", "Redmi"))
        assertEquals(Vendor.XIAOMI, Vendors.detect("Xiaomi", "POCO"))
        assertEquals(Vendor.GOOGLE, Vendors.detect("Google", "google"))
        assertEquals(Vendor.MOTOROLA, Vendors.detect("motorola", "motorola"))
        assertEquals(Vendor.OPPO, Vendors.detect("OPPO", "OPPO"))
        assertEquals(Vendor.OPPO, Vendors.detect("realme", "realme"))
        assertEquals(Vendor.VIVO, Vendors.detect("vivo", "iQOO"))
        assertEquals(Vendor.OTHER, Vendors.detect("Fairphone", "Fairphone"))
    }

    @Test
    fun manufacturerEntries_neverApplyToOtherManufacturers() {
        val onSamsung = PackageCatalog.classify("com.miui.analytics", true, Vendor.SAMSUNG, SystemRoles(), own)
        assertEquals(RiskClass.UNKNOWN, onSamsung.risk)
        val onXiaomi = PackageCatalog.classify("com.miui.analytics", true, Vendor.XIAOMI, SystemRoles(), own)
        assertEquals(RiskClass.SAFE_CANDIDATE, onXiaomi.risk)
    }

    @Test
    fun playServicesAndCoreComponents_areAlwaysCritical() {
        for (vendor in Vendor.entries) {
            assertEquals(RiskClass.CRITICAL, PackageCatalog.classify("com.google.android.gms", true, vendor, SystemRoles(), own).risk)
            assertEquals(RiskClass.CRITICAL, PackageCatalog.classify("com.android.providers.telephony", true, vendor, SystemRoles(), own).risk)
        }
    }

    @Test
    fun liveSystemRoles_overrideCatalog() {
        val roles = SystemRoles(launcher = "com.sec.android.app.launcher", sms = "com.google.android.apps.messaging", inputMethod = "com.google.android.inputmethod.latin")
        assertEquals(RiskClass.CRITICAL, PackageCatalog.classify("com.google.android.apps.messaging", true, Vendor.SAMSUNG, roles, own).risk)
        assertEquals(RiskClass.CRITICAL, PackageCatalog.classify("com.google.android.inputmethod.latin", true, Vendor.SAMSUNG, roles, own).risk)
        assertEquals(RiskClass.CRITICAL, PackageCatalog.classify(own, false, Vendor.SAMSUNG, roles, own).risk)
    }

    @Test
    fun googleDialer_isCriticalOnPixelOnly() {
        assertEquals(RiskClass.CRITICAL, PackageCatalog.classify("com.google.android.dialer", true, Vendor.GOOGLE, SystemRoles(), own).risk)
        assertEquals(RiskClass.REVIEW, PackageCatalog.classify("com.google.android.dialer", true, Vendor.MOTOROLA, SystemRoles(), own).risk)
    }

    @Test
    fun nameContainingGoogle_isNotARemovalRecommendation() {
        val c = PackageCatalog.classify("com.google.android.something.unlisted", true, Vendor.GOOGLE, SystemRoles(), own)
        assertEquals(RiskClass.UNKNOWN, c.risk)
    }

    @Test
    fun catalog_hasNoDuplicatePackagePerVendor() {
        val keys = PackageCatalog.entries.flatMap { e -> (e.vendors.ifEmpty { setOf(null) }).map { e.packageName to it } }
        assertEquals(keys.size, keys.toSet().size)
    }

    @Test
    fun catalog_coversEveryRequestedManufacturer() {
        listOf(Vendor.SAMSUNG, Vendor.XIAOMI, Vendor.MOTOROLA, Vendor.OPPO, Vendor.VIVO).forEach { vendor ->
            assertTrue("$vendor", PackageCatalog.entries.any { vendor in it.vendors })
        }
        assertTrue(Vendor.entries.all { Vendors.privateDnsPath(it).isNotBlank() && Vendors.shizukuNotes(it).isNotBlank() })
    }

    @Test
    fun trackerDetection_reportsEvidence() {
        val matches = TrackerCatalog.detect(
            listOf("com.google.android.gms.ads.AdActivity", "com.example.MainActivity", "com.appsflyer.SingleInstallBroadcastReceiver"),
            listOf("com.facebook.sdk.ApplicationId"),
        )
        assertEquals(setOf("Google AdMob", "AppsFlyer", "Facebook SDK"), matches.map { it.name }.toSet())
        assertTrue(matches.first { it.name == "Facebook SDK" }.evidence.single().startsWith("Meta-data"))
        assertTrue(TrackerCatalog.detect(listOf("com.example.Analytics"), emptyList()).isEmpty())
    }

    @Test
    fun analyzer_groupsPermissionsAndFlagsBroadAccess() {
        val inv = inventory(
            raw(
                "com.example.chat",
                permissions = listOf(
                    "android.permission.READ_SMS" to true,
                    "android.permission.CAMERA" to false,
                    "android.permission.INTERNET" to true,
                ),
            ),
            raw("com.example.clean"),
        )
        val chat = inv.apps.first { it.packageName == "com.example.chat" }
        assertEquals(setOf(PermissionGroup.SMS), chat.grantedGroups)
        assertTrue(chat.requestsInternet)
        assertEquals(listOf("SMS granted"), SensitivePermissions.excessiveReasons(chat))
        assertTrue(SensitivePermissions.excessiveReasons(inv.apps.first { it.packageName == "com.example.clean" }).isEmpty())
    }

    @Test
    fun analyzer_marksUnreadableComponentsUnknown() {
        val inv = inventory(raw("com.example.locked", components = null))
        assertEquals(Verification.UNKNOWN, inv.apps.single().trackerScan)
    }

    @Test
    fun score_isNullWithoutData_andExcludesUnknowns() {
        assertNull(PrivacyScoreCalculator.calculate(null, null).value)

        val audit = DeviceAudit(
            DeviceIdentity("samsung", "SM", "16", 36),
            listOf(
                Finding("screen_lock", "Screen lock", "set", "", Verification.VERIFIED, Assessment.GOOD),
                Finding("encryption", "Encryption", "?", "", Verification.UNKNOWN, Assessment.INFO),
            ),
            0,
        )
        val score = PrivacyScoreCalculator.calculate(audit, null)
        assertEquals(100, score.value)
        assertEquals(15, score.max)
        assertFalse(score.components.first { it.id == "encryption" }.included)
    }

    @Test
    fun score_penalisesTrackersAndGoogle() {
        val inv = inventory(
            raw("com.google.android.gms", system = true),
            raw("com.google.android.youtube", system = true),
            raw("com.example.ads", components = listOf("com.google.android.gms.ads.AdActivity")),
            raw("com.example.clean"),
        )
        val score = PrivacyScoreCalculator.calculate(null, inv)
        val google = score.components.first { it.id == "google" }
        assertEquals(15 - 5 - 1, google.earned)
        val trackers = score.components.first { it.id == "trackers" }
        assertEquals(8, trackers.earned) // 1 of 2 apps: 15 * 0.5 rounded
        assertEquals(TrackerCategory.ADVERTISING, inv.apps.first { it.packageName == "com.example.ads" }.trackers.single().category)
    }

    @Test
    fun report_containsScoreTableAndDisclaimer() {
        val md = PrivacyReport.markdown(null, inventory(raw("com.example.clean")), "today")
        assertTrue(md.contains("not a guarantee"))
        assertTrue(md.contains("| Tracker SDKs |"))
    }
}
