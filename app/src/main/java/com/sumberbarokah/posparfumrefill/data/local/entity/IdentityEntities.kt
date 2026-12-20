package com.sumberbarokah.posparfumrefill.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UserRole

/**
 * docs/03-DATABASE-SCHEMA.md 3.1 — tenant.
 * Tenant ID immutable; tidak menyimpan versi skema database.
 */
@Entity(
    tableName = "tenant",
    indices = [
        Index(value = ["tenant_code"], unique = true)
    ]
)
data class TenantEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_code") val tenantCode: String,
    @ColumnInfo(name = "store_name") val storeName: String,
    @ColumnInfo(name = "owner_name") val ownerName: String,
    @ColumnInfo(name = "whatsapp") val whatsapp: String,
    @ColumnInfo(name = "status") val status: TenantStatus,
    @ColumnInfo(name = "registered_at") val registeredAt: Long,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)

/**
 * docs/03-DATABASE-SCHEMA.md 3.2 — store_profile (1:1 dengan tenant).
 */
@Entity(
    tableName = "store_profile",
    foreignKeys = [
        ForeignKey(
            entity = TenantEntity::class,
            parentColumns = ["id"],
            childColumns = ["tenant_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id"], unique = true),
        Index(value = ["tenant_id", "id"], unique = true)
    ]
)
data class StoreProfileEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "store_address") val storeAddress: String?,
    @ColumnInfo(name = "store_phone") val storePhone: String?,
    @ColumnInfo(name = "store_whatsapp") val storeWhatsapp: String?,
    @ColumnInfo(name = "receipt_store_name") val receiptStoreName: String?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)

/**
 * docs/03-DATABASE-SCHEMA.md 3.3 — app_user.
 */
@Entity(
    tableName = "app_user",
    foreignKeys = [
        ForeignKey(
            entity = TenantEntity::class,
            parentColumns = ["id"],
            childColumns = ["tenant_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true)
    ]
)
data class AppUserEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "display_name") val displayName: String,
    @ColumnInfo(name = "role") val role: UserRole,
    @ColumnInfo(name = "is_active") val isActive: Int,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)

/**
 * docs/03-DATABASE-SCHEMA.md 3.4 — user_credential.
 * Hanya menyimpan hash KDF, salt, dan parameter KDF; toString menyembunyikan BLOB.
 */
@Entity(
    tableName = "user_credential",
    foreignKeys = [
        ForeignKey(
            entity = AppUserEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "user_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "user_id"], unique = true)
    ]
)
data class UserCredentialEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "user_id") val userId: String,
    @ColumnInfo(name = "pin_hash", typeAffinity = ColumnInfo.BLOB) val pinHash: ByteArray,
    @ColumnInfo(name = "salt", typeAffinity = ColumnInfo.BLOB) val salt: ByteArray,
    @ColumnInfo(name = "kdf_name") val kdfName: String,
    @ColumnInfo(name = "kdf_parameters") val kdfParameters: String,
    @ColumnInfo(name = "failed_attempts") val failedAttempts: Int,
    @ColumnInfo(name = "locked_until") val lockedUntil: Long?,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is UserCredentialEntity) return false
        return id == other.id &&
            tenantId == other.tenantId &&
            userId == other.userId &&
            pinHash.contentEquals(other.pinHash) &&
            salt.contentEquals(other.salt) &&
            kdfName == other.kdfName &&
            kdfParameters == other.kdfParameters &&
            failedAttempts == other.failedAttempts &&
            lockedUntil == other.lockedUntil &&
            updatedAt == other.updatedAt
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
        result = 31 * result + (lockedUntil?.hashCode() ?: 0)
        result = 31 * result + updatedAt.hashCode()
        return result
    }

    override fun toString(): String =
        "UserCredentialEntity(id=$id, tenantId=$tenantId, userId=$userId, " +
            "kdfName=$kdfName, kdfParameters=$kdfParameters, failedAttempts=$failedAttempts, " +
            "lockedUntil=$lockedUntil, pinHash=[REDACTED], salt=[REDACTED])"
}

/**
 * docs/03-DATABASE-SCHEMA.md 3.5 — user_permission.
 */
@Entity(
    tableName = "user_permission",
    foreignKeys = [
        ForeignKey(
            entity = AppUserEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "user_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = AppUserEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "updated_by"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "user_id", "permission_code"], unique = true),
        Index(value = ["tenant_id", "updated_by"])
    ]
)
data class UserPermissionEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "user_id") val userId: String,
    @ColumnInfo(name = "permission_code") val permissionCode: String,
    @ColumnInfo(name = "is_allowed") val isAllowed: Int,
    @ColumnInfo(name = "updated_by") val updatedBy: String,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)

/**
 * docs/03-DATABASE-SCHEMA.md 3.6 — device_binding.
 */
@Entity(
    tableName = "device_binding",
    foreignKeys = [
        ForeignKey(
            entity = TenantEntity::class,
            parentColumns = ["id"],
            childColumns = ["tenant_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "binding_status"])
    ]
)
data class DeviceBindingEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "device_fingerprint") val deviceFingerprint: String,
    @ColumnInfo(name = "binding_status") val bindingStatus: String,
    @ColumnInfo(name = "bound_at") val boundAt: Long,
    @ColumnInfo(name = "revoked_at") val revokedAt: Long?,
    @ColumnInfo(name = "authorization_reference") val authorizationReference: String,
    @ColumnInfo(name = "created_at") val createdAt: Long
)

/**
 * docs/03-DATABASE-SCHEMA.md 3.7 — license_state.
 * Tidak menyimpan private signing key.
 */
@Entity(
    tableName = "license_state",
    foreignKeys = [
        ForeignKey(
            entity = TenantEntity::class,
            parentColumns = ["id"],
            childColumns = ["tenant_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true)
    ]
)
data class LicenseStateEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "plan_code") val planCode: PlanCode,
    @ColumnInfo(name = "subscription_status") val subscriptionStatus: SubscriptionStatus,
    @ColumnInfo(name = "demo_started_at") val demoStartedAt: Long?,
    @ColumnInfo(name = "demo_expires_at") val demoExpiresAt: Long?,
    @ColumnInfo(name = "paid_period_started_at") val paidPeriodStartedAt: Long?,
    @ColumnInfo(name = "paid_period_expires_at") val paidPeriodExpiresAt: Long?,
    @ColumnInfo(name = "grace_expires_at") val graceExpiresAt: Long?,
    @ColumnInfo(name = "recovery_mode") val recoveryMode: Int,
    @ColumnInfo(name = "last_verified_at") val lastVerifiedAt: Long,
    @ColumnInfo(name = "last_trusted_time") val lastTrustedTime: Long,
    @ColumnInfo(name = "last_sequence") val lastSequence: Long,
    @ColumnInfo(name = "last_payload", typeAffinity = ColumnInfo.BLOB) val lastPayload: ByteArray?,
    @ColumnInfo(name = "last_signature", typeAffinity = ColumnInfo.BLOB) val lastSignature: ByteArray?,
    @ColumnInfo(name = "clock_anomaly") val clockAnomaly: Int,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LicenseStateEntity) return false
        return id == other.id &&
            tenantId == other.tenantId &&
            planCode == other.planCode &&
            subscriptionStatus == other.subscriptionStatus &&
            demoStartedAt == other.demoStartedAt &&
            demoExpiresAt == other.demoExpiresAt &&
            paidPeriodStartedAt == other.paidPeriodStartedAt &&
            paidPeriodExpiresAt == other.paidPeriodExpiresAt &&
            graceExpiresAt == other.graceExpiresAt &&
            recoveryMode == other.recoveryMode &&
            lastVerifiedAt == other.lastVerifiedAt &&
            lastTrustedTime == other.lastTrustedTime &&
            lastSequence == other.lastSequence &&
            ((lastPayload == null && other.lastPayload == null) ||
                (lastPayload != null && other.lastPayload != null && lastPayload.contentEquals(other.lastPayload))) &&
            ((lastSignature == null && other.lastSignature == null) ||
                (lastSignature != null && other.lastSignature != null && lastSignature.contentEquals(other.lastSignature))) &&
            clockAnomaly == other.clockAnomaly &&
            updatedAt == other.updatedAt
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + tenantId.hashCode()
        result = 31 * result + planCode.hashCode()
        result = 31 * result + subscriptionStatus.hashCode()
        result = 31 * result + lastSequence.hashCode()
        result = 31 * result + (lastPayload?.contentHashCode() ?: 0)
        result = 31 * result + (lastSignature?.contentHashCode() ?: 0)
        result = 31 * result + updatedAt.hashCode()
        return result
    }

    override fun toString(): String =
        "LicenseStateEntity(id=$id, tenantId=$tenantId, planCode=$planCode, " +
            "subscriptionStatus=$subscriptionStatus, lastSequence=$lastSequence, " +
            "clockAnomaly=$clockAnomaly, lastPayload=[REDACTED], lastSignature=[REDACTED])"
}

/**
 * docs/03-DATABASE-SCHEMA.md 3.8 — used_license_challenge.
 */
@Entity(
    tableName = "used_license_challenge",
    foreignKeys = [
        ForeignKey(
            entity = TenantEntity::class,
            parentColumns = ["id"],
            childColumns = ["tenant_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "challenge_id"], unique = true),
        Index(value = ["tenant_id", "sequence_number"], unique = true)
    ]
)
data class UsedLicenseChallengeEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "challenge_id") val challengeId: String,
    @ColumnInfo(name = "sequence_number") val sequenceNumber: Long,
    @ColumnInfo(name = "used_at") val usedAt: Long,
    @ColumnInfo(name = "payload_hash") val payloadHash: String
)
