package com.sumberbarokah.posparfumrefill.domain.auth

import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import java.security.MessageDigest
import java.security.SecureRandom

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
    val licenseState: LicenseEntitlementSnapshot,
    val deviceFingerprint: String? = null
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

/**
 * Bukti otorisasi kriptografis satu kali pakai untuk bootstrap credential OWNER pertama.
 * Terikat pada tenantId, ownerUserId, masa berlaku, dan token acak 32-byte.
 */
class BootstrapAuthorizationProof(
    val tenantId: TenantId,
    val ownerUserId: UserId,
    token: ByteArray,
    val expiresAtEpochMillis: Long
) {
    private val tokenBytes: ByteArray = token.copyOf()

    fun tokenCopy(): ByteArray = tokenBytes.copyOf()

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is BootstrapAuthorizationProof) return false
        return tenantId == other.tenantId &&
            ownerUserId == other.ownerUserId &&
            expiresAtEpochMillis == other.expiresAtEpochMillis &&
            tokenBytes.contentEquals(other.tokenBytes)
    }

    override fun hashCode(): Int {
        var result = tenantId.hashCode()
        result = 31 * result + ownerUserId.hashCode()
        result = 31 * result + expiresAtEpochMillis.hashCode()
        result = 31 * result + tokenBytes.contentHashCode()
        return result
    }

    override fun toString(): String =
        "BootstrapAuthorizationProof(tenantId=${tenantId.value}, ownerUserId=${ownerUserId.value}, " +
            "expiresAtEpochMillis=$expiresAtEpochMillis, token=[REDACTED])"
}

/**
 * Kontrak verifikator otorisasi bootstrap OWNER tepercaya.
 * Mencegah jalur bootstrap dibuka dengan flag boolean sederhana yang dapat dipalsukan caller.
 */
interface OwnerBootstrapAuthorizer {
    fun verify(
        proof: BootstrapAuthorizationProof,
        tenantId: TenantId,
        ownerUserId: UserId,
        nowEpochMillis: Long
    ): DomainResult<Unit>

    fun markConsumed(proof: BootstrapAuthorizationProof)
}

/**
 * Implementasi OwnerBootstrapAuthorizer berbasis token kriptografis 32-byte satu kali pakai.
 * Hanya menyimpan hash SHA-256 token sehingga token mentah tidak ditahan di memori verifikator.
 */
class SingleUseBootstrapAuthorizer(
    private val secureRandom: SecureRandom = SecureRandom()
) : OwnerBootstrapAuthorizer {

    private data class IssuedProofEntry(
        val tenantId: TenantId,
        val ownerUserId: UserId,
        val expiresAtEpochMillis: Long,
        val tokenDigest: ByteArray,
        var consumed: Boolean = false
    )

    private val lock = Any()
    private val issuedEntries = mutableListOf<IssuedProofEntry>()

    fun issueProof(
        tenantId: TenantId,
        ownerUserId: UserId,
        expiresAtEpochMillis: Long
    ): BootstrapAuthorizationProof {
        val rawToken = ByteArray(TOKEN_LENGTH_BYTES)
        secureRandom.nextBytes(rawToken)
        val digest = sha256(rawToken)
        synchronized(lock) {
            issuedEntries.add(
                IssuedProofEntry(
                    tenantId = tenantId,
                    ownerUserId = ownerUserId,
                    expiresAtEpochMillis = expiresAtEpochMillis,
                    tokenDigest = digest
                )
            )
        }
        return try {
            BootstrapAuthorizationProof(
                tenantId = tenantId,
                ownerUserId = ownerUserId,
                token = rawToken,
                expiresAtEpochMillis = expiresAtEpochMillis
            )
        } finally {
            rawToken.fill(0)
        }
    }

    override fun verify(
        proof: BootstrapAuthorizationProof,
        tenantId: TenantId,
        ownerUserId: UserId,
        nowEpochMillis: Long
    ): DomainResult<Unit> {
        if (proof.tenantId != tenantId) {
            return DomainResult.Failure(
                code = ErrorCode.TENANT_MISMATCH,
                safeMessage = "Bukti otorisasi bootstrap tidak sesuai dengan toko target.",
                retryable = false
            )
        }
        if (proof.ownerUserId != ownerUserId) {
            return rejectedProofFailure()
        }
        if (proof.expiresAtEpochMillis < nowEpochMillis) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Bukti otorisasi bootstrap sudah kedaluwarsa.",
                retryable = false
            )
        }

        val rawToken = proof.tokenCopy()
        if (rawToken.size < MIN_TOKEN_LENGTH_BYTES) {
            rawToken.fill(0)
            return rejectedProofFailure()
        }
        val providedDigest = sha256(rawToken)
        rawToken.fill(0)

        synchronized(lock) {
            val matched = findMatchingEntry(providedDigest) ?: return rejectedProofFailure()
            if (matched.consumed) {
                return DomainResult.Failure(
                    code = ErrorCode.PERMISSION_DENIED,
                    safeMessage = "Bukti otorisasi bootstrap sudah digunakan.",
                    retryable = false
                )
            }
            if (matched.tenantId != tenantId || matched.ownerUserId != ownerUserId) {
                return rejectedProofFailure()
            }
            if (matched.expiresAtEpochMillis != proof.expiresAtEpochMillis || matched.expiresAtEpochMillis < nowEpochMillis) {
                return DomainResult.Failure(
                    code = ErrorCode.PERMISSION_DENIED,
                    safeMessage = "Bukti otorisasi bootstrap sudah kedaluwarsa.",
                    retryable = false
                )
            }
            return DomainResult.Success(Unit)
        }
    }

    override fun markConsumed(proof: BootstrapAuthorizationProof) {
        val rawToken = proof.tokenCopy()
        val providedDigest = sha256(rawToken)
        rawToken.fill(0)
        synchronized(lock) {
            val matched = findMatchingEntry(providedDigest) ?: return
            matched.consumed = true
        }
    }

    private fun findMatchingEntry(providedDigest: ByteArray): IssuedProofEntry? {
        var found: IssuedProofEntry? = null
        for (entry in issuedEntries) {
            if (MessageDigest.isEqual(entry.tokenDigest, providedDigest)) {
                found = entry
            }
        }
        return found
    }

    private fun sha256(input: ByteArray): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(input)

    private fun rejectedProofFailure(): DomainResult.Failure = DomainResult.Failure(
        code = ErrorCode.PERMISSION_DENIED,
        safeMessage = "Otorisasi bootstrap pemilik tidak valid.",
        retryable = false
    )

    companion object {
        const val TOKEN_LENGTH_BYTES = 32
        const val MIN_TOKEN_LENGTH_BYTES = 32
    }
}

