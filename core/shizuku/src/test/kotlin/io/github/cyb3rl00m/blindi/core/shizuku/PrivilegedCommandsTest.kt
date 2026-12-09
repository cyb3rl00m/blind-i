package io.github.cyb3rl00m.blindi.core.shizuku

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivilegedCommandsTest {

    @Test
    fun disable_buildsFixedArgumentList() {
        assertEquals(
            listOf("/system/bin/pm", "disable-user", "--user", "0", "com.miui.analytics"),
            PrivilegedCommands.disable("com.miui.analytics", 0),
        )
        assertEquals(
            listOf("/system/bin/pm", "uninstall", "-k", "--user", "10", "com.facebook.appmanager"),
            PrivilegedCommands.uninstallForUser("com.facebook.appmanager", 10),
        )
    }

    @Test
    fun injectionAttempts_areRejected() {
        val hostile = listOf(
            "com.example; reboot", "com.example && rm -rf /", "com.example\nreboot", "\$(reboot)", "com example",
            "-k", "--user", "", "com.", ".com.example", "com..example", "a".repeat(300) + ".b",
        )
        hostile.forEach { name ->
            assertFalse(name, PrivilegedCommands.isValidPackage(name))
            assertThrows(IllegalArgumentException::class.java) { PrivilegedCommands.disable(name, 0) }
        }
    }

    @Test
    fun protectedPackages_cannotBeDisabledOrRemoved_butCanBeEnabled() {
        for (pkg in PrivilegedCommands.protectedPackages.filter { it.contains('.') }) {
            assertThrows(IllegalArgumentException::class.java) { PrivilegedCommands.disable(pkg, 0) }
            assertThrows(IllegalArgumentException::class.java) { PrivilegedCommands.uninstallForUser(pkg, 0) }
            PrivilegedCommands.enable(pkg, 0)
        }
        assertThrows(IllegalArgumentException::class.java) { PrivilegedCommands.disable("android", 0) }
    }

    @Test
    fun privateDns_validatesHostname() {
        val cmds = PrivilegedCommands.privateDns(PrivilegedCommands.PrivateDnsMode.HOSTNAME, "dns.quad9.net")
        assertEquals("dns.quad9.net", cmds.first().last())
        assertEquals("hostname", cmds.last().last())
        assertThrows(IllegalArgumentException::class.java) {
            PrivilegedCommands.privateDns(PrivilegedCommands.PrivateDnsMode.HOSTNAME, "evil host;reboot")
        }
        assertEquals(1, PrivilegedCommands.privateDns(PrivilegedCommands.PrivateDnsMode.OFF, null).size)
    }

    @Test
    fun outputWithFailureText_isNotSuccess() {
        assertTrue(PrivilegedCommands.looksSuccessful(0, "Package com.x new state: disabled-user"))
        assertFalse(PrivilegedCommands.looksSuccessful(0, "Failure [DELETE_FAILED_INTERNAL_ERROR]"))
        assertFalse(PrivilegedCommands.looksSuccessful(255, ""))
        assertFalse(PrivilegedCommands.looksSuccessful(0, "java.lang.SecurityException: Shell cannot change component state"))
    }
}
