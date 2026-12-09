package io.github.cyb3rl00m.blindi.core.shizuku

import android.os.Bundle
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess

/**
 * Shizuku user service. Shizuku starts this class in its own process with shell (ADB) or root
 * identity. It only runs argument lists produced by [PrivilegedCommands]; it never invokes a shell.
 */
class PrivilegedService : IPrivilegedService.Stub() {

    override fun destroy() {
        exitProcess(0)
    }

    override fun uid(): Int = android.os.Process.myUid()

    override fun disablePackage(packageName: String, userId: Int) = execute { PrivilegedCommands.disable(packageName, userId) }

    override fun enablePackage(packageName: String, userId: Int) = execute { PrivilegedCommands.enable(packageName, userId) }

    override fun uninstallForUser(packageName: String, userId: Int) =
        execute { PrivilegedCommands.uninstallForUser(packageName, userId) }

    override fun restorePackage(packageName: String, userId: Int) = execute { PrivilegedCommands.restore(packageName, userId) }

    override fun revokePermission(packageName: String, permission: String, userId: Int) =
        execute { PrivilegedCommands.revoke(packageName, permission, userId) }

    override fun setSuspended(packageName: String, suspended: Boolean, userId: Int) =
        execute { PrivilegedCommands.suspend(packageName, suspended, userId) }

    override fun forceStop(packageName: String, userId: Int) = execute { PrivilegedCommands.forceStop(packageName, userId) }

    override fun setPrivateDns(mode: String, hostname: String?): Bundle {
        val commands = try {
            PrivilegedCommands.privateDns(PrivilegedCommands.PrivateDnsMode.valueOf(mode), hostname)
        } catch (e: IllegalArgumentException) {
            return result(-1, e.message.orEmpty())
        }
        val outputs = StringBuilder()
        for (command in commands) {
            val (exit, output) = exec(command)
            outputs.append(output)
            if (exit != 0) return result(exit, outputs.toString())
        }
        return result(0, outputs.toString())
    }

    private inline fun execute(build: () -> List<String>): Bundle {
        val command = try {
            build()
        } catch (e: IllegalArgumentException) {
            return result(-1, e.message.orEmpty())
        }
        val (exit, output) = exec(command)
        return result(exit, output)
    }

    private fun exec(command: List<String>): Pair<Int, String> = try {
        val process = ProcessBuilder(command).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().use { it.readText().take(MAX_OUTPUT) }
        if (!process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            -2 to "Timed out"
        } else {
            process.exitValue() to output.trim()
        }
    } catch (e: Exception) {
        -3 to (e.message ?: e.javaClass.simpleName)
    }

    private fun result(exit: Int, output: String) = Bundle().apply {
        putInt(KEY_EXIT, exit)
        putString(KEY_OUTPUT, output)
    }

    companion object {
        const val KEY_EXIT = "exit"
        const val KEY_OUTPUT = "output"
        private const val MAX_OUTPUT = 8_192
        private const val TIMEOUT_SECONDS = 30L
    }
}
