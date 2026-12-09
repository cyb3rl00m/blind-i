package io.github.cyb3rl00m.blindi.core.shizuku

/**
 * Builds the argument lists for every privileged operation BLIND-I supports.
 *
 * Arguments are passed to ProcessBuilder as a list, never through a shell, so no character in a
 * package name can start another command. Inputs are still validated strictly (defence in depth),
 * and a small set of packages that would break the phone or BLIND-I's own restore path is refused.
 */
object PrivilegedCommands {
    private const val PM = "/system/bin/pm"
    private const val SETTINGS = "/system/bin/settings"
    private const val AM = "/system/bin/am"

    private val identifier = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$")
    private val hostname = Regex("^(?=.{1,253}$)([A-Za-z0-9]([A-Za-z0-9-]{0,61}[A-Za-z0-9])?\\.)+[A-Za-z]{2,63}$")

    /**
     * Never disabled or removed by BLIND-I, whatever the catalog or the user says. Google Play Services
     * is not listed: users may disable it on purpose (it stays restorable with pm enable).
     */
    val protectedPackages = setOf(
        "android", "com.android.systemui", "com.android.settings", "com.android.shell", "com.android.phone",
        "com.android.server.telecom", "moe.shizuku.privileged.api", "io.github.cyb3rl00m.blindi",
    )

    enum class PrivateDnsMode(val value: String) { OFF("off"), AUTOMATIC("opportunistic"), HOSTNAME("hostname") }

    fun isValidPackage(name: String): Boolean = name.length <= 255 && identifier.matches(name)
    fun isValidHostname(name: String): Boolean = hostname.matches(name)

    private fun pkg(name: String): String {
        require(isValidPackage(name)) { "Invalid package name" }
        return name
    }

    private fun changeable(name: String): String {
        require(pkg(name) !in protectedPackages) { "BLIND-I does not change $name" }
        return name
    }

    private fun user(id: Int): String {
        require(id in 0..9_999) { "Invalid user id" }
        return id.toString()
    }

    fun disable(packageName: String, userId: Int) = listOf(PM, "disable-user", "--user", user(userId), changeable(packageName))
    fun enable(packageName: String, userId: Int) = listOf(PM, "enable", "--user", user(userId), pkg(packageName))

    /** `-k` keeps the app's data so the package can be restored with [restore]. */
    fun uninstallForUser(packageName: String, userId: Int) =
        listOf(PM, "uninstall", "-k", "--user", user(userId), changeable(packageName))

    fun restore(packageName: String, userId: Int) = listOf(PM, "install-existing", "--user", user(userId), pkg(packageName))

    /** Suspended apps cannot start; App Lock suspends locked apps until they are unlocked in BLIND-I. */
    fun suspend(packageName: String, suspended: Boolean, userId: Int) =
        listOf(PM, if (suspended) "suspend" else "unsuspend", "--user", user(userId), changeable(packageName))

    /** Ends every process of the app, so nothing of it stays in memory. */
    fun forceStop(packageName: String, userId: Int) = listOf(AM, "force-stop", "--user", user(userId), changeable(packageName))

    fun revoke(packageName: String, permission: String, userId: Int): List<String> {
        require(identifier.matches(permission)) { "Invalid permission name" }
        return listOf(PM, "revoke", "--user", user(userId), changeable(packageName), permission)
    }

    fun privateDns(mode: PrivateDnsMode, host: String?): List<List<String>> = when (mode) {
        PrivateDnsMode.HOSTNAME -> {
            require(host != null && isValidHostname(host)) { "Invalid hostname" }
            listOf(
                listOf(SETTINGS, "put", "global", "private_dns_specifier", host),
                listOf(SETTINGS, "put", "global", "private_dns_mode", mode.value),
            )
        }
        else -> listOf(listOf(SETTINGS, "put", "global", "private_dns_mode", mode.value))
    }

    /** `pm` sometimes exits 0 while printing a failure; treat those as failures. */
    fun looksSuccessful(exit: Int, output: String): Boolean =
        exit == 0 && listOf("Failure", "Error", "Exception", "not allowed", "Unknown package").none { output.contains(it, ignoreCase = true) }
}
