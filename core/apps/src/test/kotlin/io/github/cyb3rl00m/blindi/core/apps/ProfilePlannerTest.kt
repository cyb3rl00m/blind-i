package io.github.cyb3rl00m.blindi.core.apps

import io.github.cyb3rl00m.blindi.core.model.AppInventory
import io.github.cyb3rl00m.blindi.core.model.RiskClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfilePlannerTest {

    private val own = "io.github.cyb3rl00m.blindi"

    private fun xiaomiInventory(roles: SystemRoles = SystemRoles()): AppInventory {
        fun sys(pkg: String) = RawPackage(pkg, pkg, "1", true, true, true, null, emptyList(), emptyList(), emptyList())
        return AppAnalyzer.analyze(
            RawInventory(
                "Xiaomi", "Redmi", own,
                listOf(
                    sys("com.miui.analytics"), sys("com.miui.msa.global"), sys("com.google.android.youtube"),
                    sys("com.google.android.gms"), sys("com.miui.securitycenter"), sys("com.xiaomi.joyose"),
                    sys("com.miui.unknown.thing"), sys("com.google.android.apps.messaging"),
                ),
                roles, true,
            ),
            0,
        )
    }

    private fun disabled(plan: ProfilePlan) = plan.items.mapNotNull { (it.action as? PlanAction.DisablePackage)?.packageName }.toSet()

    @Test
    fun profiles_neverTouchCriticalUnknownOrRoleHolders() {
        val inv = xiaomiInventory(SystemRoles(sms = "com.google.android.apps.messaging"))
        for (profile in PrivacyProfile.entries) {
            val pkgs = disabled(ProfilePlanner.plan(profile, inv, null, shizukuReady = true, sdkInt = 34))
            assertFalse(profile.name, "com.google.android.gms" in pkgs)
            assertFalse(profile.name, "com.miui.securitycenter" in pkgs)
            assertFalse(profile.name, "com.miui.unknown.thing" in pkgs)
            assertFalse(profile.name, "com.google.android.apps.messaging" in pkgs)
        }
    }

    @Test
    fun profilesEscalate_andUncertainItemsAreNotPreselected() {
        val inv = xiaomiInventory()
        val balanced = disabled(ProfilePlanner.plan(PrivacyProfile.BALANCED, inv, null, true, 34))
        val strict = disabled(ProfilePlanner.plan(PrivacyProfile.STRICT, inv, null, true, 34))
        val max = ProfilePlanner.plan(PrivacyProfile.MAXIMUM, inv, null, true, 34)

        assertEquals(setOf("com.miui.analytics", "com.miui.msa.global"), balanced)
        assertTrue("com.google.android.youtube" in strict)
        val joyose = max.items.first { it.id == "disable:com.xiaomi.joyose" }
        assertEquals(Reversibility.UNCERTAIN, joyose.reversibility)
        assertFalse(joyose.preselected)
        assertEquals(RiskClass.REVIEW, inv.apps.first { it.packageName == "com.xiaomi.joyose" }.classification.risk)
    }

    @Test
    fun withoutShizuku_changesAreListedAsUnsupported_notDropped() {
        val plan = ProfilePlanner.plan(PrivacyProfile.STRICT, xiaomiInventory(), null, shizukuReady = false, sdkInt = 34)
        assertTrue(plan.changes.isEmpty())
        assertTrue(plan.unsupported.isNotEmpty())
        assertTrue(plan.unsupported.all { it.unsupportedReason!!.contains("Shizuku") })
    }

    @Test
    fun samsungPackages_areNotProposedOnXiaomi() {
        fun sys(pkg: String) = RawPackage(pkg, pkg, "1", true, true, true, null, emptyList(), emptyList(), emptyList())
        val inv = AppAnalyzer.analyze(RawInventory("Xiaomi", "Xiaomi", own, listOf(sys("com.samsung.android.bixby.agent")), SystemRoles(), true), 0)
        assertTrue(disabled(ProfilePlanner.plan(PrivacyProfile.MAXIMUM, inv, null, true, 34)).isEmpty())
    }
}
