package com.sumberbarokah.posparfumrefill.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * docs/03-DATABASE-SCHEMA.md 8.1 — discount_policy.
 */
@Entity(
    tableName = "discount_policy",
    foreignKeys = [
        ForeignKey(
            entity = AppUserEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "created_by"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "created_by"])
    ]
)
data class DiscountPolicyEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "discount_type") val discountType: String,
    @ColumnInfo(name = "value") val value: Long,
    @ColumnInfo(name = "conditions_json") val conditionsJson: String,
    @ColumnInfo(name = "starts_at") val startsAt: Long,
    @ColumnInfo(name = "ends_at") val endsAt: Long?,
    @ColumnInfo(name = "is_active") val isActive: Int,
    @ColumnInfo(name = "created_by") val createdBy: String,
    @ColumnInfo(name = "created_at") val createdAt: Long
)

/**
 * docs/03-DATABASE-SCHEMA.md 8.2 — discount_application.
 */
@Entity(
    tableName = "discount_application",
    foreignKeys = [
        ForeignKey(
            entity = SaleTransactionEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "transaction_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = DiscountPolicyEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "discount_policy_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "transaction_id"]),
        Index(value = ["tenant_id", "discount_policy_id"])
    ]
)
data class DiscountApplicationEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "transaction_id") val transactionId: String,
    @ColumnInfo(name = "discount_policy_id") val discountPolicyId: String?,
    @ColumnInfo(name = "policy_name_snapshot") val policyNameSnapshot: String,
    @ColumnInfo(name = "discount_type_snapshot") val discountTypeSnapshot: String,
    @ColumnInfo(name = "value_snapshot") val valueSnapshot: Long,
    @ColumnInfo(name = "conditions_snapshot") val conditionsSnapshot: String?,
    @ColumnInfo(name = "actual_discount") val actualDiscount: Long,
    @ColumnInfo(name = "created_at") val createdAt: Long
)

/**
 * docs/03-DATABASE-SCHEMA.md 8.3 — cash_session.
 */
@Entity(
    tableName = "cash_session",
    foreignKeys = [
        ForeignKey(
            entity = AppUserEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "cashier_user_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "cashier_user_id", "status"])
    ]
)
data class CashSessionEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "cashier_user_id") val cashierUserId: String,
    @ColumnInfo(name = "opened_at") val openedAt: Long,
    @ColumnInfo(name = "opening_cash") val openingCash: Long,
    @ColumnInfo(name = "closed_at") val closedAt: Long?,
    @ColumnInfo(name = "physical_cash") val physicalCash: Long?,
    @ColumnInfo(name = "expected_cash") val expectedCash: Long?,
    @ColumnInfo(name = "variance") val variance: Long?,
    @ColumnInfo(name = "variance_reason") val varianceReason: String?,
    @ColumnInfo(name = "status") val status: String
)

/**
 * docs/03-DATABASE-SCHEMA.md 8.4 — cash_movement.
 */
@Entity(
    tableName = "cash_movement",
    foreignKeys = [
        ForeignKey(
            entity = CashSessionEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "cash_session_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = AppUserEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "actor_user_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = AppUserEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "approved_by"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "cash_session_id"]),
        Index(value = ["tenant_id", "actor_user_id"]),
        Index(value = ["tenant_id", "approved_by"])
    ]
)
data class CashMovementEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "cash_session_id") val cashSessionId: String,
    @ColumnInfo(name = "direction") val direction: String,
    @ColumnInfo(name = "category") val category: String,
    @ColumnInfo(name = "amount") val amount: Long,
    @ColumnInfo(name = "reason") val reason: String,
    @ColumnInfo(name = "actor_user_id") val actorUserId: String,
    @ColumnInfo(name = "approved_by") val approvedBy: String?,
    @ColumnInfo(name = "occurred_at") val occurredAt: Long,
    @ColumnInfo(name = "reference_type") val referenceType: String?,
    @ColumnInfo(name = "reference_id") val referenceId: String?
)

/**
 * docs/03-DATABASE-SCHEMA.md 8.5 — refund.
 */
@Entity(
    tableName = "refund",
    foreignKeys = [
        ForeignKey(
            entity = SaleTransactionEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "transaction_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = AppUserEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "requested_by"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = AppUserEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "approved_by"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "transaction_id"]),
        Index(value = ["tenant_id", "refund_number"], unique = true),
        Index(value = ["tenant_id", "idempotency_key"], unique = true),
        Index(value = ["tenant_id", "requested_by"]),
        Index(value = ["tenant_id", "approved_by"])
    ]
)
data class RefundEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "transaction_id") val transactionId: String,
    @ColumnInfo(name = "refund_number") val refundNumber: String,
    @ColumnInfo(name = "total_amount") val totalAmount: Long,
    @ColumnInfo(name = "reason") val reason: String,
    @ColumnInfo(name = "requested_by") val requestedBy: String,
    @ColumnInfo(name = "approved_by") val approvedBy: String,
    @ColumnInfo(name = "refunded_at") val refundedAt: Long,
    @ColumnInfo(name = "status") val status: String,
    @ColumnInfo(name = "idempotency_key") val idempotencyKey: String
)

/**
 * docs/03-DATABASE-SCHEMA.md 8.5 — refund_line.
 */
@Entity(
    tableName = "refund_line",
    foreignKeys = [
        ForeignKey(
            entity = RefundEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "refund_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = SaleLineEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "sale_line_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "refund_id"]),
        Index(value = ["tenant_id", "sale_line_id"])
    ]
)
data class RefundLineEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "refund_id") val refundId: String,
    @ColumnInfo(name = "sale_line_id") val saleLineId: String,
    @ColumnInfo(name = "quantity") val quantity: Int,
    @ColumnInfo(name = "allocated_discount_refund") val allocatedDiscountRefund: Long,
    @ColumnInfo(name = "refund_amount") val refundAmount: Long,
    @ColumnInfo(name = "restock_quantity") val restockQuantity: Int,
    @ColumnInfo(name = "restock_approved") val restockApproved: Int
)

/**
 * docs/03-DATABASE-SCHEMA.md 8.6 — refund_payment.
 */
@Entity(
    tableName = "refund_payment",
    foreignKeys = [
        ForeignKey(
            entity = RefundEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "refund_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "refund_id"])
    ]
)
data class RefundPaymentEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "refund_id") val refundId: String,
    @ColumnInfo(name = "method") val method: String,
    @ColumnInfo(name = "amount") val amount: Long,
    @ColumnInfo(name = "reference_note") val referenceNote: String?,
    @ColumnInfo(name = "recorded_at") val recordedAt: Long
)
