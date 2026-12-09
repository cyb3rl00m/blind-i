package io.github.cyb3rl00m.blindi.core.flows

import android.content.Context
import android.os.SystemClock
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.cyb3rl00m.blindi.core.vault.Lockout
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.inject.Inject
import javax.inject.Singleton

/** PIN rules and hashing. Plain JVM code, so it is unit-tested directly. */
object PinHash {
    const val ITERATIONS = 120_000

    fun problem(pin: String, confirm: String): String? = when {
        pin.length !in 4..12 || pin.any { it !in '0'..'9' } -> "Use 4 to 12 digits."
        pin.toSet().size == 1 || "0123456789".contains(pin) || "9876543210".contains(pin) -> "Too easy to guess. Avoid repeated or consecutive digits."
        pin != confirm -> "The PINs do not match."
        else -> null
    }

    fun hash(pin: String, salt: ByteArray, iterations: Int = ITERATIONS): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    fun matches(pin: String, salt: ByteArray, iterations: Int, expected: ByteArray): Boolean =
        MessageDigest.isEqual(hash(pin, salt, iterations), expected)
}

enum class LockMode(val label: String) { PIN("PIN only"), PIN_OR_BIOMETRIC("PIN or fingerprint") }

sealed interface PinResult {
    data object Ok : PinResult
    data class Wrong(val failures: Int, val lockedUntil: Long) : PinResult
    data class LockedOut(val until: Long) : PinResult
}

/**
 * One PIN for BLIND-I's own lock and for App Lock. Only a salted PBKDF2 hash is stored.
 * Whether BLIND-I is unlocked right now lives in memory only, so a killed process starts locked.
 */
@Singleton
class LockStore @Inject constructor(@param:ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences("lock", Context.MODE_PRIVATE)

    val hasPin: Boolean get() = prefs.contains(KEY_HASH)

    var blindiLockEnabled: Boolean
        get() = hasPin && prefs.getBoolean(KEY_BLINDI, false)
        set(value) = prefs.edit().putBoolean(KEY_BLINDI, value).apply()

    var blindiMode: LockMode
        get() = LockMode.entries.firstOrNull { it.name == prefs.getString(KEY_BLINDI_MODE, null) } ?: LockMode.PIN_OR_BIOMETRIC
        set(value) = prefs.edit().putString(KEY_BLINDI_MODE, value.name).apply()

    var appsMode: LockMode
        get() = LockMode.entries.firstOrNull { it.name == prefs.getString(KEY_APPS_MODE, null) } ?: LockMode.PIN_OR_BIOMETRIC
        set(value) = prefs.edit().putString(KEY_APPS_MODE, value.name).apply()

    var lockedApps: Set<String>
        get() = prefs.getStringSet(KEY_APPS, emptySet()).orEmpty().toSet()
        set(value) = prefs.edit().putStringSet(KEY_APPS, value).apply()

    /** Locked apps that are open right now; relocked when the screen turns off. Kept on disk so a restart still relocks them. */
    var openApps: Set<String>
        get() = prefs.getStringSet(KEY_OPEN, emptySet()).orEmpty().toSet()
        set(value) = prefs.edit().putStringSet(KEY_OPEN, value).apply()

    fun setPin(pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        prefs.edit()
            .putString(KEY_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(KEY_HASH, Base64.encodeToString(PinHash.hash(pin, salt), Base64.NO_WRAP))
            .putInt(KEY_ITER, PinHash.ITERATIONS)
            .putInt(KEY_FAILS, 0).putLong(KEY_UNTIL, 0)
            .apply()
    }

    /** Slow on purpose (PBKDF2); call off the main thread. */
    fun check(pin: String): PinResult {
        val now = System.currentTimeMillis()
        val until = prefs.getLong(KEY_UNTIL, 0)
        if (until > now) return PinResult.LockedOut(until)
        val salt = Base64.decode(prefs.getString(KEY_SALT, "") ?: "", Base64.NO_WRAP)
        val hash = Base64.decode(prefs.getString(KEY_HASH, "") ?: "", Base64.NO_WRAP)
        if (PinHash.matches(pin, salt, prefs.getInt(KEY_ITER, PinHash.ITERATIONS), hash)) {
            prefs.edit().putInt(KEY_FAILS, 0).putLong(KEY_UNTIL, 0).apply()
            return PinResult.Ok
        }
        val fails = prefs.getInt(KEY_FAILS, 0) + 1
        val lockedUntil = now + Lockout.delayMs(fails)
        prefs.edit().putInt(KEY_FAILS, fails).putLong(KEY_UNTIL, lockedUntil).apply()
        return PinResult.Wrong(fails, lockedUntil)
    }

    fun removePin() {
        prefs.edit().remove(KEY_HASH).remove(KEY_SALT).remove(KEY_ITER).putBoolean(KEY_BLINDI, false).apply()
        _locked.value = false
    }

    private val _locked = MutableStateFlow(blindiLockEnabled)
    val locked: StateFlow<Boolean> = _locked.asStateFlow()
    @Volatile private var backgroundAt = 0L

    fun unlock() {
        _locked.value = false
    }

    fun movedToBackground() {
        backgroundAt = SystemClock.elapsedRealtime()
    }

    /** Short trips to a file picker or Android's own dialogs do not lock BLIND-I. */
    fun returnedToForeground() {
        if (blindiLockEnabled && backgroundAt != 0L && SystemClock.elapsedRealtime() - backgroundAt > GRACE_MS) _locked.value = true
    }

    private companion object {
        const val GRACE_MS = 30_000L
        const val KEY_HASH = "pin_hash"
        const val KEY_SALT = "pin_salt"
        const val KEY_ITER = "pin_iter"
        const val KEY_FAILS = "pin_fails"
        const val KEY_UNTIL = "pin_until"
        const val KEY_BLINDI = "blindi_lock"
        const val KEY_BLINDI_MODE = "blindi_mode"
        const val KEY_APPS_MODE = "apps_mode"
        const val KEY_APPS = "locked_apps"
        const val KEY_OPEN = "open_apps"
    }
}
