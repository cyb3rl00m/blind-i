package io.github.cyb3rl00m.blindi.core.vault

/** Passphrase rules. A PIN alone is weak against offline guessing, so digits-only needs more length. */
object PassphrasePolicy {
    const val MIN_LENGTH = 8
    const val MIN_DIGITS_ONLY = 12

    fun problem(passphrase: String, confirm: String): String? = when {
        passphrase.length < MIN_LENGTH -> "Use at least $MIN_LENGTH characters."
        passphrase.all { it.isDigit() } && passphrase.length < MIN_DIGITS_ONLY ->
            "A number-only PIN is easy to guess offline. Use words, or at least $MIN_DIGITS_ONLY digits."
        passphrase != confirm -> "The passphrases do not match."
        else -> null
    }
}
