package com.sumberbarokah.posparfumrefill.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * docs/03-DATABASE-SCHEMA.md 7.1 — cart.
 */
@Entity(
    tableName = "cart",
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
data class CartEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "cashier_user_id") val cashierUserId: String,
    @ColumnInfo(name = "status") val status: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)

/**
 * docs/03-DATABASE-SCHEMA.md 7.2 — cart_line.
 */
@Entity(
    tableName = "cart_line",
    foreignKeys = [
        ForeignKey(
            entity = CartEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "cart_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = ProductCatalogEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "product_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = InventoryItemEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "inventory_item_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = RefillRecipeEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "recipe_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "cart_id"]),
        Index(value = ["tenant_id", "product_id"]),
        Index(value = ["tenant_id", "inventory_item_id"]),
        Index(value = ["tenant_id", "recipe_id"])
    ]
)
data class CartLineEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "cart_id") val cartId: String,
    @ColumnInfo(name = "line_order") val lineOrder: Int,
    @ColumnInfo(name = "item_type") val itemType: String,
    @ColumnInfo(name = "product_id") val productId: String,
    @ColumnInfo(name = "inventory_item_id") val inventoryItemId: String?,
    @ColumnInfo(name = "quantity") val quantity: Int,
    @ColumnInfo(name = "unit_type") val unitType: String,
    @ColumnInfo(name = "unit_price_snapshot") val unitPriceSnapshot: Long,
    @ColumnInfo(name = "subtotal") val subtotal: Long,
    @ColumnInfo(name = "recipe_id") val recipeId: String?,
    @ColumnInfo(name = "container_capacity_ml") val containerCapacityMl: Int?,
    @ColumnInfo(name = "actual_fill_ml") val actualFillMl: Int?,
    @ColumnInfo(name = "methanol_wash_enabled", defaultValue = "0") val methanolWashEnabled: Int,
    @ColumnInfo(name = "customer_label") val customerLabel: String?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "methanol_wash_service_code") val methanolWashServiceCode: String? = null,
    @ColumnInfo(name = "methanol_wash_service_name_snapshot") val methanolWashServiceNameSnapshot: String? = null,
    @ColumnInfo(name = "methanol_wash_ml_per_bottle_snapshot", defaultValue = "0") val methanolWashMlPerBottleSnapshot: Int = 0,
    @ColumnInfo(name = "methanol_wash_bottle_count_snapshot", defaultValue = "0") val methanolWashBottleCountSnapshot: Int = 0,
    @ColumnInfo(name = "methanol_wash_total_ml_snapshot", defaultValue = "0") val methanolWashTotalMlSnapshot: Int = 0
)

/**
 * docs/03-DATABASE-SCHEMA.md 7.3 — checkout_attempt.
 */
@Entity(
    tableName = "checkout_attempt",
    foreignKeys = [
        ForeignKey(
            entity = CartEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "cart_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "idempotency_key"], unique = true),
        Index(value = ["tenant_id", "cart_id"])
    ]
)
data class CheckoutAttemptEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "cart_id") val cartId: String,
    @ColumnInfo(name = "idempotency_key") val idempotencyKey: String,
    @ColumnInfo(name = "payload_hash") val payloadHash: String,
    @ColumnInfo(name = "status") val status: String,
    @ColumnInfo(name = "result_transaction_id") val resultTransactionId: String?,
    @ColumnInfo(name = "error_code") val errorCode: String?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)

/**
 * docs/03-DATABASE-SCHEMA.md 7.4 — sale_transaction.
 * customer_id nullable tanpa FK karena customer_profile adalah MVP Lanjutan.
 */
@Entity(
    tableName = "sale_transaction",
    foreignKeys = [
        ForeignKey(
            entity = CartEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "cart_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = CheckoutAttemptEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "checkout_attempt_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = AppUserEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "cashier_user_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "transaction_number"], unique = true),
        Index(value = ["tenant_id", "checkout_attempt_id"], unique = true),
        Index(value = ["tenant_id", "settled_at"]),
        Index(value = ["tenant_id", "cart_id"]),
        Index(value = ["tenant_id", "cashier_user_id"])
    ]
)
data class SaleTransactionEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "transaction_number") val transactionNumber: String,
    @ColumnInfo(name = "cart_id") val cartId: String,
    @ColumnInfo(name = "checkout_attempt_id") val checkoutAttemptId: String,
    @ColumnInfo(name = "customer_id") val customerId: String?,
    @ColumnInfo(name = "customer_member_number_snapshot") val customerMemberNumberSnapshot: String?,
    @ColumnInfo(name = "customer_name_snapshot") val customerNameSnapshot: String?,
    @ColumnInfo(name = "customer_contact_snapshot") val customerContactSnapshot: String?,
    @ColumnInfo(name = "cashier_user_id") val cashierUserId: String,
    @ColumnInfo(name = "cashier_name_snapshot") val cashierNameSnapshot: String,
    @ColumnInfo(name = "store_name_snapshot") val storeNameSnapshot: String,
    @ColumnInfo(name = "store_address_snapshot") val storeAddressSnapshot: String?,
    @ColumnInfo(name = "store_phone_snapshot") val storePhoneSnapshot: String?,
    @ColumnInfo(name = "status") val status: String,
    @ColumnInfo(name = "gross_total") val grossTotal: Long,
    @ColumnInfo(name = "discount_total") val discountTotal: Long,
    @ColumnInfo(name = "grand_total") val grandTotal: Long,
    @ColumnInfo(name = "settled_at") val settledAt: Long,
    @ColumnInfo(name = "created_at") val createdAt: Long
)

/**
 * docs/03-DATABASE-SCHEMA.md 7.5 — sale_line.
 */
@Entity(
    tableName = "sale_line",
    foreignKeys = [
        ForeignKey(
            entity = SaleTransactionEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "transaction_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = CartLineEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "source_cart_line_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = ProductCatalogEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "product_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "transaction_id"]),
        Index(value = ["tenant_id", "source_cart_line_id"]),
        Index(value = ["tenant_id", "product_id"])
    ]
)
data class SaleLineEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "transaction_id") val transactionId: String,
    @ColumnInfo(name = "source_cart_line_id") val sourceCartLineId: String,
    @ColumnInfo(name = "line_order") val lineOrder: Int,
    @ColumnInfo(name = "item_type") val itemType: String,
    @ColumnInfo(name = "product_id") val productId: String?,
    @ColumnInfo(name = "item_name_snapshot") val itemNameSnapshot: String,
    @ColumnInfo(name = "quantity") val quantity: Int,
    @ColumnInfo(name = "unit_type") val unitType: String,
    @ColumnInfo(name = "unit_price_snapshot") val unitPriceSnapshot: Long,
    @ColumnInfo(name = "subtotal") val subtotal: Long,
    @ColumnInfo(name = "discount_allocated") val discountAllocated: Long,
    @ColumnInfo(name = "net_total") val netTotal: Long,
    @ColumnInfo(name = "created_at") val createdAt: Long
)

/**
 * docs/03-DATABASE-SCHEMA.md 7.6 — sale_line_component.
 */
@Entity(
    tableName = "sale_line_component",
    foreignKeys = [
        ForeignKey(
            entity = SaleLineEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "sale_line_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = RefillRecipeEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "recipe_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = InventoryItemEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "inventory_item_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "sale_line_id"]),
        Index(value = ["tenant_id", "recipe_id"]),
        Index(value = ["tenant_id", "inventory_item_id"])
    ]
)
data class SaleLineComponentEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "sale_line_id") val saleLineId: String,
    @ColumnInfo(name = "recipe_id") val recipeId: String?,
    @ColumnInfo(name = "recipe_version") val recipeVersion: Int?,
    @ColumnInfo(name = "inventory_item_id") val inventoryItemId: String,
    @ColumnInfo(name = "component_name_snapshot") val componentNameSnapshot: String,
    @ColumnInfo(name = "percentage_snapshot") val percentageSnapshot: Int,
    @ColumnInfo(name = "quantity_ml") val quantityMl: Int,
    @ColumnInfo(name = "sell_price_per_ml_snapshot") val sellPricePerMlSnapshot: Long,
    @ColumnInfo(name = "billed_amount") val billedAmount: Long,
    @ColumnInfo(name = "unit_cost_scaled_snapshot") val unitCostScaledSnapshot: Long,
    @ColumnInfo(name = "cost_amount") val costAmount: Long,
    @ColumnInfo(name = "component_order") val componentOrder: Int
)

/**
 * docs/03-DATABASE-SCHEMA.md 7.7 — sale_line_service.
 */
@Entity(
    tableName = "sale_line_service",
    foreignKeys = [
        ForeignKey(
            entity = SaleLineEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "sale_line_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = InventoryItemEntity::class,
            parentColumns = ["tenant_id", "id"],
            childColumns = ["tenant_id", "inventory_item_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "sale_line_id"]),
        Index(value = ["tenant_id", "inventory_item_id"])
    ]
)
data class SaleLineServiceEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "sale_line_id") val saleLineId: String,
    @ColumnInfo(name = "service_code") val serviceCode: String,
    @ColumnInfo(name = "service_name_snapshot") val serviceNameSnapshot: String,
    @ColumnInfo(name = "inventory_item_id") val inventoryItemId: String,
    @ColumnInfo(name = "bottle_count") val bottleCount: Int,
    @ColumnInfo(name = "ml_per_bottle") val mlPerBottle: Int,
    @ColumnInfo(name = "total_ml") val totalMl: Int,
    @ColumnInfo(name = "service_price_per_bottle") val servicePricePerBottle: Long,
    @ColumnInfo(name = "total_charge") val totalCharge: Long,
    @ColumnInfo(name = "unit_cost_scaled_snapshot") val unitCostScaledSnapshot: Long,
    @ColumnInfo(name = "cost_amount") val costAmount: Long
)

/**
 * docs/03-DATABASE-SCHEMA.md 7.8 — payment.
 */
@Entity(
    tableName = "payment",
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
            childColumns = ["tenant_id", "recorded_by"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["tenant_id", "id"], unique = true),
        Index(value = ["tenant_id", "transaction_id"]),
        Index(value = ["tenant_id", "recorded_by"])
    ]
)
data class PaymentEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "tenant_id") val tenantId: String,
    @ColumnInfo(name = "transaction_id") val transactionId: String,
    @ColumnInfo(name = "method") val method: String,
    @ColumnInfo(name = "amount") val amount: Long,
    @ColumnInfo(name = "reference_note") val referenceNote: String?,
    @ColumnInfo(name = "status") val status: String,
    @ColumnInfo(name = "recorded_by") val recordedBy: String,
    @ColumnInfo(name = "recorded_at") val recordedAt: Long
)
