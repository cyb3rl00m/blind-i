package io.github.cyb3rl00m.blindi.core.model

/**
 * How BLIND-I knows a fact. A status must never claim more certainty than the evidence gives.
 */
enum class Verification {
    /** Reported directly by a public Android platform API. */
    VERIFIED,

    /** Observed indirectly, for example by the presence of a package. */
    DETECTED,

    /** Derived from other facts and may be wrong. */
    INFERRED,

    /** BLIND-I tried to read the value and could not. */
    UNKNOWN,

    /** Not available on this device or Android version, or not implemented yet. */
    UNSUPPORTED,
}

/** BLIND-I's judgement of a finding. Unknown or unsupported findings are always [INFO]. */
enum class Assessment { GOOD, WARNING, CRITICAL, INFO }

/** A system screen that lets the user act on a finding. BLIND-I never changes these settings itself. */
enum class FindingAction { SECURITY_SETTINGS, DEVELOPER_SETTINGS, NETWORK_SETTINGS }

data class Finding(
    val id: String,
    val title: String,
    val value: String,
    val explanation: String,
    val verification: Verification,
    val assessment: Assessment,
    val action: FindingAction? = null,
)

data class DeviceIdentity(
    val manufacturer: String,
    val model: String,
    val androidRelease: String,
    val sdkInt: Int,
)

data class DeviceAudit(
    val device: DeviceIdentity,
    val findings: List<Finding>,
    val scannedAtEpochMillis: Long,
) {
    fun count(assessment: Assessment): Int = findings.count { it.assessment == assessment }
}

/** One change BLIND-I made to the device, kept so the user can review and reverse it. */
data class OperationRecord(
    val id: Long,
    val timestampEpochMillis: Long,
    val packageName: String,
    val action: String,
    val outcome: String,
    val details: String,
)
