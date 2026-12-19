package com.aistudio.posparfum.domain.auth

import com.aistudio.posparfum.domain.model.DeviceId
import com.aistudio.posparfum.domain.model.TenantId
import com.aistudio.posparfum.domain.model.UserId
import com.aistudio.posparfum.domain.model.UserRole
import com.aistudio.posparfum.domain.result.DomainResult
import com.aistudio.posparfum.domain.session.LicenseEntitlementSnapshot

/**
 * Representasi record user sesuai docs/03-DATABASE-SCHEMA.md 3.3 (app_user).
 */
data class AuthUserRecord(
    val id: UserId,
    val tenantId: TenantId,
    val displayName: String,
    val role: UserRole,
    val isActive: Boolean,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long
)

/**
 * Representasi credential sesuai docs/03-DATABASE-SCHEMA.md 3.4 (user_credential).
 * Hanya menyimpan pin_hash, salt, dan metadata KDF; tidak pernah menyimpan PIN plaintext.
 */
data class UserCredentialRecord(
    val id: String,
    val tenantId: TenantId,
    val userId: UserId,
    val pinHash: ByteArray,
    val salt: ByteArray,
    val kdfName: String,
    val kdfParameters: String,
    val failedAttempts: Int = 0,
    val lockedUntilEpochMillis: Long? = null,
    val updatedAtEpochMillis: Long
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is UserCredentialRecord) return false
        return id == other.id &&
            tenantId == other.tenantId &&
            userId == other.userId &&
            pinHash.contentEquals(other.pinHash) &&
            salt.contentEquals(other.salt) &&
            kdfName == other.kdfName &&
            kdfParameters == other.kdfParameters &&
            failedAttempts == other.failedAttempts &&
            lockedUntilEpochMillis == other.lockedUntilEpochMillis &&
            updatedAtEpochMillis == other.updatedAtEpochMillis
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + tenantId.hashCode()
        result = 31 * result + userId.hashCode()
        result = 31 * result + pinHash.contentHashCode()
        result = 31 * result + salt.contentHashCode()
        result = 31 * result + kdfName.hashCode()
        result = 31 * result + kdfParameters.hashCode()
        result = 31 * result + failedAttempts
        result = 31 * result + (lockedUntilEpochMillis?.hashCode() ?: 0)
        result = 31 * result + updatedAtEpochMillis.hashCode()
        return result
    }

    override fun toString(): String =
        "UserCredentialRecord(id=$id, tenantId=${tenantId.value}, userId=${userId.value}, " +
            "kdfName=$kdfName, kdfParameters=$kdfParameters, failedAttempts=$failedAttempts, " +
            "lockedUntilEpochMillis=$lockedUntilEpochMillis, pinHash=[REDACTED], salt=[REDACTED])"
}

/**
 * Representasi override permission per user sesuai docs/03-DATABASE-SCHEMA.md 3.5 (user_permission).
 */
data class UserPermissionOverride(
    val tenantId: TenantId,
    val userId: UserId,
    val permissionCode: String,
    val isAllowed: Boolean
)

/**
 * Konteks tenant, perangkat, dan lisensi yang sudah diverifikasi oleh lapisan aplikasi.
 */
data class VerifiedAuthContext(
    val tenantId: TenantId,
    val deviceId: DeviceId,
    val licenseState: LicenseEntitlementSnapshot
)

/**
 * Kebijakan lockout progresif untuk mitigasi brute-force PIN.
 * - 5..9 kegagalan: 30 detik
 * - 10..14 kegagalan: 5 menit
 * - >= 15 kegagalan: 30 menit
 */
data class LockoutPolicy(
    val firstThreshold: Int = 5,
    val firstDurationMillis: Long = 30_000L,
    val secondThreshold: Int = 10,
    val secondDurationMillis: Long = 300_000L,
    val thirdThreshold: Int = 15,
    val thirdDurationMillis: Long = 1_800_000L
) {
    fun lockoutDurationMillis(failedAttempts: Int): Long? = when {
        failedAttempts >= thirdThreshold -> thirdDurationMillis
        failedAttempts >= secondThreshold -> secondDurationMillis
        failedAttempts >= firstThreshold -> firstDurationMillis
        else -> null
    }
}

/**
 * Metadata parameter PBKDF2 eksplisit yang dapat disimpan dan diidentifikasi ulang.
 */
data class KdfParameters(
    val iterations: Int,
    val saltLengthBytes: Int,
    val hashLengthBits: Int
) {
    fun toMetadataString(): String =
        "iterations=$iterations;saltBytes=$saltLengthBytes;hashBits=$hashLengthBits"

    companion object {
        const val MIN_ITERATIONS = 10_000
        const val MAX_ITERATIONS = 1_000_000
        const val MIN_SALT_BYTES = 16
        const val MAX_SALT_BYTES = 128
        const val REQUIRED_HASH_BITS = 256

        fun parse(raw: String): KdfParameters? {
            if (raw.isBlank()) return null
            val entries = raw.split(';')
                .mapNotNull { part ->
                    val idx = part.indexOf('=')
                    if (idx <= 0 || idx == part.lastIndex) return@mapNotNull null
                    part.substring(0, idx).trim() to part.substring(idx + 1).trim()
                }
                .toMap()

            val iterations = entries["iterations"]?.toIntOrNull() ?: return null
            val saltBytes = entries["saltBytes"]?.toIntOrNull() ?: return null
            val hashBits = entries["hashBits"]?.toIntOrNull() ?: return null

            if (iterations !in MIN_ITERATIONS..MAX_ITERATIONS) return null
            if (saltBytes !in MIN_SALT_BYTES..MAX_SALT_BYTES) return null
            if (hashBits != REQUIRED_HASH_BITS) return null

            return KdfParameters(
                iterations = iterations,
                saltLengthBytes = saltBytes,
                hashLengthBits = hashBits
            )
        }
    }
}

/**
 * Output derivasi hash PIN yang aman (redacted toString).
 */
data class PinHashOutput(
    val pinHash: ByteArray,
    val salt: ByteArray,
    val kdfName: String,
    val kdfParameters: String
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PinHashOutput) return false
        return pinHash.contentEquals(other.pinHash) &&
            salt.contentEquals(other.salt) &&
            kdfName == other.kdfName &&
            kdfParameters == other.kdfParameters
    }

    override fun hashCode(): Int {
        var result = pinHash.contentHashCode()
        result = 31 * result + salt.contentHashCode()
        result = 31 * result + kdfName.hashCode()
        result = 31 * result + kdfParameters.hashCode()
        return result
    }

    override fun toString(): String =
        "PinHashOutput(kdfName=$kdfName, kdfParameters=$kdfParameters, pinHash=[REDACTED], salt=[REDACTED])"
}

/**
 * Abstraksi jam untuk pengujian deterministik lockout progresif.
 */
fun interface ClockProvider {
    fun nowEpochMillis(): Long
}

/**
 * Kontrak domain untuk validasi, derivasi, dan verifikasi PIN.
 */
interface PinHasher {
    fun validatePinFormat(pin: CharArray): DomainResult<Unit>
    suspend fun hashPin(pin: CharArray): DomainResult<PinHashOutput>
    suspend fun verifyPin(
        pin: CharArray,
        expectedHash: ByteArray,
        salt: ByteArray,
        kdfName: String,
        kdfParameters: String
    ): DomainResult<Boolean>
}
