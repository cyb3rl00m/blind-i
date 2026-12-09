package io.github.cyb3rl00m.blindi.feature.vault

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PassphrasePolicyTest {
    @Test
    fun shortPinsAndMismatches_areRejected() {
        assertNotNull(PassphrasePolicy.problem("1234", "1234"))
        assertNotNull(PassphrasePolicy.problem("12345678", "12345678"))
        assertNotNull(PassphrasePolicy.problem("blue river stone", "blue river stones"))
        assertNull(PassphrasePolicy.problem("blue river stone", "blue river stone"))
        assertNull(PassphrasePolicy.problem("123456789012", "123456789012"))
    }
}
