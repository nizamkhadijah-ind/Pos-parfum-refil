package com.sumberbarokah.posparfumrefill.data.local.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Definisi trigger integritas dan constraint domain SQLite sesuai docs/03-DATABASE-SCHEMA.md.
 * Dipasang baik pada onCreate maupun pada migrasi eksplisit 1 -> 2 dan 2 -> 3 agar perilaku identik.
 */
object DatabaseIntegritySql {
    private val COMMON_TRIGGERS: List<String> = listOf(
        // app_user role & is_active
        """
        CREATE TRIGGER IF NOT EXISTS trg_app_user_check_insert
        BEFORE INSERT ON app_user
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: app_user.role')
            WHERE NEW.role NOT IN ('OWNER', 'CASHIER');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: app_user.is_active')
            WHERE NEW.is_active NOT IN (0, 1);
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_app_user_check_update
        BEFORE UPDATE ON app_user
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: app_user.role')
            WHERE NEW.role NOT IN ('OWNER', 'CASHIER');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: app_user.is_active')
            WHERE NEW.is_active NOT IN (0, 1);
        END
        """.trimIndent(),
        // recipe_component percentage 0..100
        """
        CREATE TRIGGER IF NOT EXISTS trg_recipe_component_check_insert
        BEFORE INSERT ON recipe_component
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: recipe_component.percentage')
            WHERE NEW.percentage < 0 OR NEW.percentage > 100;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_recipe_component_check_update
        BEFORE UPDATE ON recipe_component
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: recipe_component.percentage')
            WHERE NEW.percentage < 0 OR NEW.percentage > 100;
        END
        """.trimIndent(),
        // pricing non-negative
        """
        CREATE TRIGGER IF NOT EXISTS trg_item_pricing_check_insert
        BEFORE INSERT ON item_pricing
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: item_pricing.sell_price')
            WHERE NEW.sell_price < 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: item_pricing.price_type')
            WHERE NEW.price_type NOT IN ('SEED_SELL_PER_ML', 'MATERIAL_SELL_PER_ML', 'UNIT_SELL');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_service_pricing_check_insert
        BEFORE INSERT ON service_pricing
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: service_pricing.sell_price_per_unit')
            WHERE NEW.sell_price_per_unit < 0 OR NEW.methanol_ml_per_bottle < 0;
        END
        """.trimIndent(),
        // purchase_line
        """
        CREATE TRIGGER IF NOT EXISTS trg_purchase_line_check_insert
        BEFORE INSERT ON purchase_line
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: purchase_line.quantity')
            WHERE NEW.quantity <= 0 OR NEW.purchase_price_total < 0 OR NEW.allocated_additional_cost < 0 OR NEW.acquisition_cost_total < 0;
        END
        """.trimIndent(),
        // sale_transaction, sale_line, sale_line_component, sale_line_service, payment
        """
        CREATE TRIGGER IF NOT EXISTS trg_sale_transaction_check_insert
        BEFORE INSERT ON sale_transaction
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: sale_transaction.status')
            WHERE NEW.status NOT IN ('SETTLED', 'CANCELLED', 'REFUNDED', 'PARTIALLY_REFUNDED');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: sale_transaction.totals')
            WHERE NEW.gross_total < 0 OR NEW.discount_total < 0 OR NEW.grand_total < 0;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_sale_line_check_insert
        BEFORE INSERT ON sale_line
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: sale_line.quantity')
            WHERE NEW.quantity <= 0 OR NEW.unit_price_snapshot < 0 OR NEW.subtotal < 0 OR NEW.discount_allocated < 0 OR NEW.net_total < 0;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_sale_line_component_check_insert
        BEFORE INSERT ON sale_line_component
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: sale_line_component')
            WHERE NEW.quantity_ml <= 0 OR NEW.percentage_snapshot < 0 OR NEW.percentage_snapshot > 100 OR NEW.billed_amount < 0;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_sale_line_service_check_insert
        BEFORE INSERT ON sale_line_service
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: sale_line_service')
            WHERE NEW.bottle_count <= 0 OR NEW.ml_per_bottle < 0 OR NEW.total_ml < 0 OR NEW.service_price_per_bottle < 0 OR NEW.total_charge < 0;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_payment_check_insert
        BEFORE INSERT ON payment
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: payment.method')
            WHERE NEW.method NOT IN ('CASH', 'TRANSFER', 'QRIS');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: payment.amount')
            WHERE NEW.amount < 0;
        END
        """.trimIndent(),
        // cash_movement & refund checks
        """
        CREATE TRIGGER IF NOT EXISTS trg_cash_movement_check_insert
        BEFORE INSERT ON cash_movement
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: cash_movement')
            WHERE NEW.direction NOT IN ('IN', 'OUT') OR NEW.amount <= 0;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_refund_line_check_insert
        BEFORE INSERT ON refund_line
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: refund_line')
            WHERE NEW.quantity <= 0 OR NEW.refund_amount < 0 OR NEW.restock_quantity < 0;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_refund_payment_check_insert
        BEFORE INSERT ON refund_payment
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: refund_payment')
            WHERE NEW.method NOT IN ('CASH', 'TRANSFER', 'QRIS') OR NEW.amount < 0;
        END
        """.trimIndent(),
        // stock_usage_approval check
        """
        CREATE TRIGGER IF NOT EXISTS trg_stock_usage_approval_check_insert
        BEFORE INSERT ON stock_usage_approval
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: stock_usage_approval')
            WHERE NEW.status NOT IN ('PENDING', 'APPROVED', 'REJECTED') OR NEW.requested_ml <= 0;
        END
        """.trimIndent(),
        // Append-only inventory_ledger
        """
        CREATE TRIGGER IF NOT EXISTS trg_inventory_ledger_no_update
        BEFORE UPDATE ON inventory_ledger
        BEGIN
            SELECT RAISE(ABORT, 'APPEND_ONLY_VIOLATION: inventory_ledger cannot be updated');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_inventory_ledger_no_delete
        BEFORE DELETE ON inventory_ledger
        BEGIN
            SELECT RAISE(ABORT, 'APPEND_ONLY_VIOLATION: inventory_ledger cannot be deleted');
        END
        """.trimIndent(),
        // Append-only audit_log
        """
        CREATE TRIGGER IF NOT EXISTS trg_audit_log_no_update
        BEFORE UPDATE ON audit_log
        BEGIN
            SELECT RAISE(ABORT, 'APPEND_ONLY_VIOLATION: audit_log cannot be updated');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_audit_log_no_delete
        BEFORE DELETE ON audit_log
        BEGIN
            SELECT RAISE(ABORT, 'APPEND_ONLY_VIOLATION: audit_log cannot be deleted');
        END
        """.trimIndent()
    )

    private val V2_INVENTORY_BATCH_TRIGGERS: List<String> = listOf(
        """
        CREATE TRIGGER IF NOT EXISTS trg_inventory_batch_check_insert
        BEFORE INSERT ON inventory_batch
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: inventory_batch.quantity')
            WHERE NEW.initial_quantity <= 0 OR NEW.remaining_quantity < 0 OR NEW.remaining_quantity > NEW.initial_quantity;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_inventory_batch_check_update
        BEFORE UPDATE ON inventory_batch
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: inventory_batch.remaining_quantity')
            WHERE NEW.remaining_quantity < 0 OR NEW.remaining_quantity > NEW.initial_quantity;
        END
        """.trimIndent()
    )

    private val V3_INVENTORY_BATCH_TRIGGERS: List<String> = listOf(
        """
        CREATE TRIGGER IF NOT EXISTS trg_inventory_batch_check_insert
        BEFORE INSERT ON inventory_batch
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: inventory_batch.quantity')
            WHERE NEW.initial_quantity <= 0 OR NEW.remaining_quantity < 0 OR NEW.remaining_quantity > NEW.initial_quantity;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: inventory_batch.cost')
            WHERE NEW.acquisition_cost_total < 0 OR NEW.unit_cost_scaled < 0 OR NEW.remaining_acquisition_cost_total < 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: inventory_batch.remaining_cost_exhausted')
            WHERE NEW.remaining_quantity = 0 AND NEW.remaining_acquisition_cost_total != 0;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_inventory_batch_check_update
        BEFORE UPDATE ON inventory_batch
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: inventory_batch.remaining_quantity')
            WHERE NEW.remaining_quantity < 0 OR NEW.remaining_quantity > NEW.initial_quantity;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: inventory_batch.cost')
            WHERE NEW.acquisition_cost_total < 0 OR NEW.unit_cost_scaled < 0 OR NEW.remaining_acquisition_cost_total < 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: inventory_batch.remaining_cost_exhausted')
            WHERE NEW.remaining_quantity = 0 AND NEW.remaining_acquisition_cost_total != 0;
        END
        """.trimIndent()
    )

    private val V3_ADDITIONAL_TRIGGERS: List<String> = listOf(
        // stock_batch_allocation Rupiah cost & quantity checks
        """
        CREATE TRIGGER IF NOT EXISTS trg_stock_batch_allocation_check_insert
        BEFORE INSERT ON stock_batch_allocation
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: stock_batch_allocation')
            WHERE NEW.quantity <= 0 OR NEW.allocated_cost_total < 0;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_stock_batch_allocation_check_update
        BEFORE UPDATE ON stock_batch_allocation
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: stock_batch_allocation')
            WHERE NEW.quantity <= 0 OR NEW.allocated_cost_total < 0;
        END
        """.trimIndent(),
        // purchase_correction checks
        """
        CREATE TRIGGER IF NOT EXISTS trg_purchase_correction_check_insert
        BEFORE INSERT ON purchase_correction
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: purchase_correction.status')
            WHERE NEW.status NOT IN ('APPLIED', 'REJECTED');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: purchase_correction.reason')
            WHERE LENGTH(TRIM(NEW.reason)) = 0;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_purchase_correction_check_update
        BEFORE UPDATE ON purchase_correction
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: purchase_correction.status')
            WHERE NEW.status NOT IN ('APPLIED', 'REJECTED');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: purchase_correction.reason')
            WHERE LENGTH(TRIM(NEW.reason)) = 0;
        END
        """.trimIndent(),
        // purchase_correction_line checks
        """
        CREATE TRIGGER IF NOT EXISTS trg_purchase_correction_line_check_insert
        BEFORE INSERT ON purchase_correction_line
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: purchase_correction_line.field_code')
            WHERE NEW.field_code NOT IN ('QUANTITY', 'PURCHASE_PRICE_TOTAL');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: purchase_correction_line.quantity')
            WHERE NEW.consumed_quantity_snapshot < 0 OR NEW.remaining_quantity_before < 0 OR NEW.remaining_quantity_after < 0;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_purchase_correction_line_check_update
        BEFORE UPDATE ON purchase_correction_line
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: purchase_correction_line.field_code')
            WHERE NEW.field_code NOT IN ('QUANTITY', 'PURCHASE_PRICE_TOTAL');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: purchase_correction_line.quantity')
            WHERE NEW.consumed_quantity_snapshot < 0 OR NEW.remaining_quantity_before < 0 OR NEW.remaining_quantity_after < 0;
        END
        """.trimIndent()
    )

    private val V4_INVENTORY_BATCH_TRIGGERS: List<String> = listOf(
        """
        CREATE TRIGGER IF NOT EXISTS trg_inventory_batch_check_insert
        BEFORE INSERT ON inventory_batch
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: inventory_batch.quantity')
            WHERE NEW.initial_quantity <= 0 OR NEW.remaining_quantity < 0 OR NEW.remaining_quantity > NEW.initial_quantity;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: inventory_batch.cost')
            WHERE NEW.acquisition_cost_total < 0 OR NEW.unit_cost_scaled < 0 OR NEW.remaining_acquisition_cost_total < 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: inventory_batch.remaining_cost_exhausted')
            WHERE NEW.remaining_quantity = 0 AND NEW.remaining_acquisition_cost_total != 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: inventory_batch.source')
            WHERE NOT (
                (NEW.purchase_line_id IS NOT NULL AND NEW.source_stock_adjustment_id IS NULL)
                OR (NEW.purchase_line_id IS NULL AND NEW.source_stock_adjustment_id IS NOT NULL)
            );
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_inventory_batch_check_update
        BEFORE UPDATE ON inventory_batch
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: inventory_batch.remaining_quantity')
            WHERE NEW.remaining_quantity < 0 OR NEW.remaining_quantity > NEW.initial_quantity;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: inventory_batch.cost')
            WHERE NEW.acquisition_cost_total < 0 OR NEW.unit_cost_scaled < 0 OR NEW.remaining_acquisition_cost_total < 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: inventory_batch.remaining_cost_exhausted')
            WHERE NEW.remaining_quantity = 0 AND NEW.remaining_acquisition_cost_total != 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: inventory_batch.source')
            WHERE NOT (
                (NEW.purchase_line_id IS NOT NULL AND NEW.source_stock_adjustment_id IS NULL)
                OR (NEW.purchase_line_id IS NULL AND NEW.source_stock_adjustment_id IS NOT NULL)
            );
        END
        """.trimIndent()
    )

    private val V4_STOCK_ADJUSTMENT_TRIGGERS: List<String> = listOf(
        """
        CREATE TRIGGER IF NOT EXISTS trg_stock_adjustment_check_insert
        BEFORE INSERT ON stock_adjustment
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: stock_adjustment.direction')
            WHERE NEW.adjustment_direction NOT IN ('IN', 'OUT');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: stock_adjustment.quantity')
            WHERE NEW.quantity <= 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: stock_adjustment.reason_category')
            WHERE NEW.reason_category NOT IN ('DAMAGED', 'LOST', 'EXPIRED', 'RECORDING_ERROR', 'OTHER');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: stock_adjustment.reason_detail')
            WHERE LENGTH(TRIM(NEW.reason_detail)) = 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: stock_adjustment.direction_category')
            WHERE NEW.reason_category IN ('DAMAGED', 'LOST', 'EXPIRED') AND NEW.adjustment_direction = 'IN';
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: stock_adjustment.acquisition_cost_total')
            WHERE (NEW.adjustment_direction = 'OUT' AND NEW.acquisition_cost_total != 0)
               OR (NEW.adjustment_direction = 'IN' AND NEW.acquisition_cost_total <= 0);
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_stock_adjustment_check_update
        BEFORE UPDATE ON stock_adjustment
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: stock_adjustment.direction')
            WHERE NEW.adjustment_direction NOT IN ('IN', 'OUT');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: stock_adjustment.quantity')
            WHERE NEW.quantity <= 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: stock_adjustment.reason_category')
            WHERE NEW.reason_category NOT IN ('DAMAGED', 'LOST', 'EXPIRED', 'RECORDING_ERROR', 'OTHER');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: stock_adjustment.reason_detail')
            WHERE LENGTH(TRIM(NEW.reason_detail)) = 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: stock_adjustment.direction_category')
            WHERE NEW.reason_category IN ('DAMAGED', 'LOST', 'EXPIRED') AND NEW.adjustment_direction = 'IN';
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: stock_adjustment.acquisition_cost_total')
            WHERE (NEW.adjustment_direction = 'OUT' AND NEW.acquisition_cost_total != 0)
               OR (NEW.adjustment_direction = 'IN' AND NEW.acquisition_cost_total <= 0);
        END
        """.trimIndent()
    )

    private val V5_METHANOL_WASH_CONFIG_TRIGGERS: List<String> = listOf(
        """
        CREATE TRIGGER IF NOT EXISTS trg_methanol_wash_config_check_insert
        BEFORE INSERT ON methanol_wash_config
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: methanol_wash_config.enabled')
            WHERE NEW.enabled NOT IN (0, 1);
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: methanol_wash_config.ml_per_bottle')
            WHERE NEW.ml_per_bottle < 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: methanol_wash_config.active_ml')
            WHERE NEW.enabled = 1 AND NEW.ml_per_bottle <= 0;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_methanol_wash_config_check_update
        BEFORE UPDATE ON methanol_wash_config
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: methanol_wash_config.enabled')
            WHERE NEW.enabled NOT IN (0, 1);
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: methanol_wash_config.ml_per_bottle')
            WHERE NEW.ml_per_bottle < 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: methanol_wash_config.active_ml')
            WHERE NEW.enabled = 1 AND NEW.ml_per_bottle <= 0;
        END
        """.trimIndent()
    )

    private val V6_CART_LINE_WASH_TRIGGERS: List<String> = listOf(
        """
        CREATE TRIGGER IF NOT EXISTS trg_cart_line_wash_check_insert
        BEFORE INSERT ON cart_line
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: cart_line.methanol_wash_enabled')
            WHERE NEW.methanol_wash_enabled NOT IN (0, 1);
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: cart_line.methanol_wash_snapshot_negative')
            WHERE NEW.methanol_wash_ml_per_bottle_snapshot < 0
               OR NEW.methanol_wash_bottle_count_snapshot < 0
               OR NEW.methanol_wash_total_ml_snapshot < 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: cart_line.methanol_wash_disabled_nonzero')
            WHERE NEW.methanol_wash_enabled = 0
              AND (NEW.methanol_wash_ml_per_bottle_snapshot != 0
                   OR NEW.methanol_wash_bottle_count_snapshot != 0
                   OR NEW.methanol_wash_total_ml_snapshot != 0);
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: cart_line.methanol_wash_item_type')
            WHERE NEW.methanol_wash_enabled = 1
              AND NEW.item_type NOT IN ('REFILL', 'BOTTLE');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: cart_line.methanol_wash_active_positive')
            WHERE NEW.methanol_wash_enabled = 1
              AND (NEW.methanol_wash_ml_per_bottle_snapshot <= 0
                   OR NEW.methanol_wash_bottle_count_snapshot <= 0);
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: cart_line.methanol_wash_bottle_count')
            WHERE NEW.methanol_wash_enabled = 1
              AND ((NEW.item_type = 'REFILL' AND NEW.methanol_wash_bottle_count_snapshot != 1)
                   OR (NEW.item_type = 'BOTTLE' AND NEW.methanol_wash_bottle_count_snapshot != NEW.quantity));
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: cart_line.methanol_wash_total_ml')
            WHERE NEW.methanol_wash_enabled = 1
              AND NEW.methanol_wash_total_ml_snapshot != NEW.methanol_wash_ml_per_bottle_snapshot * NEW.methanol_wash_bottle_count_snapshot;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_cart_line_wash_check_update
        BEFORE UPDATE ON cart_line
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: cart_line.methanol_wash_enabled')
            WHERE NEW.methanol_wash_enabled NOT IN (0, 1);
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: cart_line.methanol_wash_snapshot_negative')
            WHERE NEW.methanol_wash_ml_per_bottle_snapshot < 0
               OR NEW.methanol_wash_bottle_count_snapshot < 0
               OR NEW.methanol_wash_total_ml_snapshot < 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: cart_line.methanol_wash_disabled_nonzero')
            WHERE NEW.methanol_wash_enabled = 0
              AND (NEW.methanol_wash_ml_per_bottle_snapshot != 0
                   OR NEW.methanol_wash_bottle_count_snapshot != 0
                   OR NEW.methanol_wash_total_ml_snapshot != 0);
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: cart_line.methanol_wash_item_type')
            WHERE NEW.methanol_wash_enabled = 1
              AND NEW.item_type NOT IN ('REFILL', 'BOTTLE');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: cart_line.methanol_wash_active_positive')
            WHERE NEW.methanol_wash_enabled = 1
              AND (NEW.methanol_wash_ml_per_bottle_snapshot <= 0
                   OR NEW.methanol_wash_bottle_count_snapshot <= 0);
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: cart_line.methanol_wash_bottle_count')
            WHERE NEW.methanol_wash_enabled = 1
              AND ((NEW.item_type = 'REFILL' AND NEW.methanol_wash_bottle_count_snapshot != 1)
                   OR (NEW.item_type = 'BOTTLE' AND NEW.methanol_wash_bottle_count_snapshot != NEW.quantity));
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: cart_line.methanol_wash_total_ml')
            WHERE NEW.methanol_wash_enabled = 1
              AND NEW.methanol_wash_total_ml_snapshot != NEW.methanol_wash_ml_per_bottle_snapshot * NEW.methanol_wash_bottle_count_snapshot;
        END
        """.trimIndent()
    )

    private val V7_CENTRAL_CATALOG_TRIGGERS: List<String> = listOf(
        """
        CREATE TRIGGER IF NOT EXISTS trg_tenant_central_catalog_selection_check_insert
        BEFORE INSERT ON tenant_central_catalog_selection
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: tenant_central_catalog_selection.is_selected')
            WHERE NEW.is_selected NOT IN (0, 1);
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: tenant_central_catalog_selection.uuid_empty')
            WHERE LENGTH(TRIM(NEW.central_catalog_item_uuid)) = 0;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_tenant_central_catalog_selection_check_update
        BEFORE UPDATE ON tenant_central_catalog_selection
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: tenant_central_catalog_selection.is_selected')
            WHERE NEW.is_selected NOT IN (0, 1);
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: tenant_central_catalog_selection.uuid_empty')
            WHERE LENGTH(TRIM(NEW.central_catalog_item_uuid)) = 0;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_local_fragrance_profile_central_id_insert
        BEFORE INSERT ON local_fragrance_profile
        FOR EACH ROW
        WHEN NEW.central_catalog_item_id IS NOT NULL AND LENGTH(TRIM(NEW.central_catalog_item_id)) = 0
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_FAILED: local_fragrance_profile.central_catalog_item_id cannot be blank');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_local_fragrance_profile_central_id_update
        BEFORE UPDATE ON local_fragrance_profile
        FOR EACH ROW
        WHEN NEW.central_catalog_item_id IS NOT NULL AND LENGTH(TRIM(NEW.central_catalog_item_id)) = 0
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_FAILED: local_fragrance_profile.central_catalog_item_id cannot be blank');
        END
        """.trimIndent()
    )

    const val V7_LOCAL_PROFILE_CENTRAL_UNIQUE_INDEX_SQL: String =
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_local_fragrance_profile_tenant_id_central_catalog_item_id` " +
            "ON `local_fragrance_profile` (`tenant_id`, `central_catalog_item_id`)"

    val V8_CUSTOMER_TRIGGERS: List<String> = listOf(
        """
        CREATE TRIGGER IF NOT EXISTS trg_customer_profile_check_insert
        BEFORE INSERT ON customer_profile
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_profile.name_empty')
            WHERE LENGTH(TRIM(NEW.name)) = 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_profile.member_number_format')
            WHERE LENGTH(TRIM(NEW.member_number)) < 4 OR NEW.member_number NOT LIKE 'CST%';
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_profile.phone_blank')
            WHERE NEW.phone IS NOT NULL AND LENGTH(TRIM(NEW.phone)) = 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_profile.whatsapp_marketing_consent')
            WHERE NEW.whatsapp_marketing_consent NOT IN (0, 1);
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_profile.is_active')
            WHERE NEW.is_active NOT IN (0, 1);
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_customer_profile_check_update
        BEFORE UPDATE ON customer_profile
        BEGIN
            SELECT RAISE(ABORT, 'IMMUTABLE_COLUMN: customer_profile.member_number')
            WHERE NEW.member_number != OLD.member_number;
            SELECT RAISE(ABORT, 'IMMUTABLE_COLUMN: customer_profile.tenant_id')
            WHERE NEW.tenant_id != OLD.tenant_id;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_profile.name_empty')
            WHERE LENGTH(TRIM(NEW.name)) = 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_profile.phone_blank')
            WHERE NEW.phone IS NOT NULL AND LENGTH(TRIM(NEW.phone)) = 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_profile.whatsapp_marketing_consent')
            WHERE NEW.whatsapp_marketing_consent NOT IN (0, 1);
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_profile.is_active')
            WHERE NEW.is_active NOT IN (0, 1);
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_customer_profile_no_delete
        BEFORE DELETE ON customer_profile
        BEGIN
            SELECT RAISE(ABORT, 'DELETE_PROHIBITED: customer_profile');
        END
        """.trimIndent()
    )

    const val V8_CUSTOMER_PHONE_UNIQUE_INDEX_SQL: String =
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_customer_profile_tenant_id_phone` " +
            "ON `customer_profile` (`tenant_id`, `phone`) WHERE `phone` IS NOT NULL"

    val V9_PROMOTION_LOYALTY_TRIGGERS: List<String> = listOf(
        """
        CREATE TRIGGER IF NOT EXISTS trg_promotion_rule_check_insert
        BEFORE INSERT ON promotion_rule
        BEGIN
            SELECT CASE
                WHEN length(trim(NEW.name)) = 0
                THEN RAISE(ABORT, 'promotion_rule.name must not be blank')
            END;
            SELECT CASE
                WHEN NEW.promotion_type NOT IN (
                    'FIXED_DISCOUNT', 'PERCENTAGE_DISCOUNT', 'PRODUCT_DISCOUNT',
                    'FREE_REFILL', 'BONUS_FRAGRANCE', 'MIN_PURCHASE_GIFT',
                    'BUNDLING', 'LOYALTY_REWARD'
                )
                THEN RAISE(ABORT, 'promotion_rule.promotion_type invalid')
            END;
            SELECT CASE
                WHEN NEW.stacking_policy NOT IN ('NON_STACKABLE', 'STACKABLE')
                THEN RAISE(ABORT, 'promotion_rule.stacking_policy invalid')
            END;
            SELECT CASE
                WHEN NEW.quota IS NOT NULL AND NEW.quota < 0
                THEN RAISE(ABORT, 'promotion_rule.quota must be >= 0')
            END;
            SELECT CASE
                WHEN NEW.is_active NOT IN (0, 1)
                THEN RAISE(ABORT, 'promotion_rule.is_active must be 0 or 1')
            END;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_promotion_rule_check_update
        BEFORE UPDATE ON promotion_rule
        BEGIN
            SELECT CASE
                WHEN NEW.tenant_id != OLD.tenant_id
                THEN RAISE(ABORT, 'promotion_rule.tenant_id is immutable')
            END;
            SELECT CASE
                WHEN length(trim(NEW.name)) = 0
                THEN RAISE(ABORT, 'promotion_rule.name must not be blank')
            END;
            SELECT CASE
                WHEN NEW.stacking_policy NOT IN ('NON_STACKABLE', 'STACKABLE')
                THEN RAISE(ABORT, 'promotion_rule.stacking_policy invalid')
            END;
            SELECT CASE
                WHEN NEW.quota IS NOT NULL AND NEW.quota < 0
                THEN RAISE(ABORT, 'promotion_rule.quota must be >= 0')
            END;
            SELECT CASE
                WHEN NEW.is_active NOT IN (0, 1)
                THEN RAISE(ABORT, 'promotion_rule.is_active must be 0 or 1')
            END;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_promotion_application_no_update
        BEFORE UPDATE ON promotion_application
        BEGIN
            SELECT RAISE(ABORT, 'promotion_application is immutable');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_promotion_application_no_delete
        BEFORE DELETE ON promotion_application
        BEGIN
            SELECT RAISE(ABORT, 'promotion_application cannot be deleted');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_loyalty_point_ledger_check_insert
        BEFORE INSERT ON loyalty_point_ledger
        BEGIN
            SELECT CASE
                WHEN NEW.movement_type NOT IN ('EARN', 'REDEEM', 'REFUND_REVERSAL', 'MANUAL_ADJUSTMENT', 'EXPIRY')
                THEN RAISE(ABORT, 'loyalty_point_ledger.movement_type invalid')
            END;
            SELECT CASE
                WHEN NEW.points_delta = 0
                THEN RAISE(ABORT, 'loyalty_point_ledger.points_delta must not be zero')
            END;
            SELECT CASE
                WHEN length(trim(NEW.reason)) = 0
                THEN RAISE(ABORT, 'loyalty_point_ledger.reason must not be blank')
            END;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_loyalty_point_ledger_no_update
        BEFORE UPDATE ON loyalty_point_ledger
        BEGIN
            SELECT RAISE(ABORT, 'loyalty_point_ledger is append-only');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_loyalty_point_ledger_no_delete
        BEFORE DELETE ON loyalty_point_ledger
        BEGIN
            SELECT RAISE(ABORT, 'loyalty_point_ledger cannot be deleted');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_loyalty_visit_check_insert
        BEFORE INSERT ON loyalty_visit
        BEGIN
            SELECT CASE
                WHEN NEW.visit_status NOT IN ('ACTIVE', 'REVERSED')
                THEN RAISE(ABORT, 'loyalty_visit.visit_status invalid')
            END;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_loyalty_visit_check_update
        BEFORE UPDATE ON loyalty_visit
        BEGIN
            SELECT CASE
                WHEN NEW.tenant_id != OLD.tenant_id OR NEW.customer_id != OLD.customer_id OR NEW.transaction_id != OLD.transaction_id
                THEN RAISE(ABORT, 'loyalty_visit identity columns are immutable')
            END;
            SELECT CASE
                WHEN OLD.visit_status = 'REVERSED' OR NEW.visit_status NOT IN ('ACTIVE', 'REVERSED')
                THEN RAISE(ABORT, 'loyalty_visit cannot be un-reversed')
            END;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_loyalty_visit_no_delete
        BEFORE DELETE ON loyalty_visit
        BEGIN
            SELECT RAISE(ABORT, 'loyalty_visit cannot be deleted');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_loyalty_reward_ledger_check_insert
        BEFORE INSERT ON loyalty_reward_ledger
        BEGIN
            SELECT CASE
                WHEN NEW.reward_type NOT IN ('EARN', 'REDEEM', 'REFUND_REVERSAL', 'MANUAL_ADJUSTMENT')
                THEN RAISE(ABORT, 'loyalty_reward_ledger.reward_type invalid')
            END;
            SELECT CASE
                WHEN NEW.reward_delta = 0
                THEN RAISE(ABORT, 'loyalty_reward_ledger.reward_delta must not be zero')
            END;
            SELECT CASE
                WHEN length(trim(NEW.reason)) = 0
                THEN RAISE(ABORT, 'loyalty_reward_ledger.reason must not be blank')
            END;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_loyalty_reward_ledger_no_update
        BEFORE UPDATE ON loyalty_reward_ledger
        BEGIN
            SELECT RAISE(ABORT, 'loyalty_reward_ledger is append-only');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_loyalty_reward_ledger_no_delete
        BEFORE DELETE ON loyalty_reward_ledger
        BEGIN
            SELECT RAISE(ABORT, 'loyalty_reward_ledger cannot be deleted');
        END
        """.trimIndent()
    )

    val V10_BISI_CONFIG_TRIGGERS: List<String> = listOf(
        """
        CREATE TRIGGER IF NOT EXISTS trg_loyalty_config_check_insert
        BEFORE INSERT ON loyalty_config
        BEGIN
            SELECT CASE
                WHEN NEW.earn_spend_unit_rupiah <= 0
                THEN RAISE(ABORT, 'loyalty_config.earn_spend_unit_rupiah must be > 0')
            END;
            SELECT CASE
                WHEN NEW.points_per_spend_unit < 0
                THEN RAISE(ABORT, 'loyalty_config.points_per_spend_unit must be >= 0')
            END;
            SELECT CASE
                WHEN NEW.redeem_point_value_rupiah < 0
                THEN RAISE(ABORT, 'loyalty_config.redeem_point_value_rupiah must be >= 0')
            END;
            SELECT CASE
                WHEN NEW.reward_points_cost < 0
                THEN RAISE(ABORT, 'loyalty_config.reward_points_cost must be >= 0')
            END;
            SELECT CASE
                WHEN NEW.point_expiry_days IS NOT NULL AND NEW.point_expiry_days <= 0
                THEN RAISE(ABORT, 'loyalty_config.point_expiry_days must be > 0')
            END;
            SELECT CASE
                WHEN NEW.bisi_required_visits <= 0
                THEN RAISE(ABORT, 'loyalty_config.bisi_required_visits must be > 0')
            END;
            SELECT CASE
                WHEN NEW.bisi_max_free_refill_ml IS NOT NULL AND NEW.bisi_max_free_refill_ml <= 0
                THEN RAISE(ABORT, 'loyalty_config.bisi_max_free_refill_ml must be > 0 when configured')
            END;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_loyalty_config_check_update
        BEFORE UPDATE ON loyalty_config
        BEGIN
            SELECT CASE
                WHEN NEW.tenant_id != OLD.tenant_id
                THEN RAISE(ABORT, 'loyalty_config.tenant_id is immutable')
            END;
            SELECT CASE
                WHEN NEW.earn_spend_unit_rupiah <= 0
                THEN RAISE(ABORT, 'loyalty_config.earn_spend_unit_rupiah must be > 0')
            END;
            SELECT CASE
                WHEN NEW.points_per_spend_unit < 0
                THEN RAISE(ABORT, 'loyalty_config.points_per_spend_unit must be >= 0')
            END;
            SELECT CASE
                WHEN NEW.redeem_point_value_rupiah < 0
                THEN RAISE(ABORT, 'loyalty_config.redeem_point_value_rupiah must be >= 0')
            END;
            SELECT CASE
                WHEN NEW.reward_points_cost < 0
                THEN RAISE(ABORT, 'loyalty_config.reward_points_cost must be >= 0')
            END;
            SELECT CASE
                WHEN NEW.point_expiry_days IS NOT NULL AND NEW.point_expiry_days <= 0
                THEN RAISE(ABORT, 'loyalty_config.point_expiry_days must be > 0')
            END;
            SELECT CASE
                WHEN NEW.bisi_required_visits <= 0
                THEN RAISE(ABORT, 'loyalty_config.bisi_required_visits must be > 0')
            END;
            SELECT CASE
                WHEN NEW.bisi_max_free_refill_ml IS NOT NULL AND NEW.bisi_max_free_refill_ml <= 0
                THEN RAISE(ABORT, 'loyalty_config.bisi_max_free_refill_ml must be > 0 when configured')
            END;
        END
        """.trimIndent()
    )

    private val V11_T18_TRIGGERS: List<String> = listOf(
        """
        CREATE TRIGGER IF NOT EXISTS trg_stock_opname_check_insert
        BEFORE INSERT ON stock_opname
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: stock_opname.status')
            WHERE NEW.status NOT IN ('IN_PROGRESS', 'PENDING_APPROVAL', 'APPROVED', 'REJECTED', 'CANCELLED');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: stock_opname.started_at')
            WHERE NEW.started_at <= 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: stock_opname.completed_at')
            WHERE NEW.completed_at IS NOT NULL AND NEW.completed_at < NEW.started_at;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: stock_opname.approved_fields')
            WHERE (NEW.status = 'APPROVED' AND (NEW.approved_by IS NULL OR NEW.approved_at IS NULL OR NEW.completed_at IS NULL))
               OR (NEW.status != 'APPROVED' AND NEW.status != 'REJECTED' AND (NEW.approved_by IS NOT NULL OR NEW.approved_at IS NOT NULL));
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: stock_opname.reason')
            WHERE TRIM(NEW.reason) = '';
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_stock_opname_check_update
        BEFORE UPDATE ON stock_opname
        BEGIN
            SELECT RAISE(ABORT, 'IMMUTABLE_VIOLATION: finalized stock_opname cannot be updated')
            WHERE OLD.status IN ('APPROVED', 'REJECTED', 'CANCELLED');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: stock_opname.status')
            WHERE NEW.status NOT IN ('IN_PROGRESS', 'PENDING_APPROVAL', 'APPROVED', 'REJECTED', 'CANCELLED');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: stock_opname.started_at')
            WHERE NEW.started_at <= 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: stock_opname.completed_at')
            WHERE NEW.completed_at IS NOT NULL AND NEW.completed_at < NEW.started_at;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: stock_opname.approved_fields')
            WHERE (NEW.status = 'APPROVED' AND (NEW.approved_by IS NULL OR NEW.approved_at IS NULL OR NEW.completed_at IS NULL))
               OR (NEW.status != 'APPROVED' AND NEW.status != 'REJECTED' AND (NEW.approved_by IS NOT NULL OR NEW.approved_at IS NOT NULL));
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: stock_opname.reason')
            WHERE TRIM(NEW.reason) = '';
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_stock_opname_no_delete
        BEFORE DELETE ON stock_opname
        BEGIN
            SELECT RAISE(ABORT, 'APPEND_ONLY_VIOLATION: stock_opname history cannot be deleted');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_stock_opname_line_check_insert
        BEFORE INSERT ON stock_opname_line
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: stock_opname_line.system_quantity_snapshot')
            WHERE NEW.system_quantity_snapshot < 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: stock_opname_line.physical_quantity')
            WHERE NEW.physical_quantity IS NOT NULL AND NEW.physical_quantity < 0;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_stock_opname_line_check_update
        BEFORE UPDATE ON stock_opname_line
        BEGIN
            SELECT RAISE(ABORT, 'IMMUTABLE_VIOLATION: finalized stock_opname_line cannot be updated')
            WHERE EXISTS (
                SELECT 1 FROM stock_opname so
                WHERE so.tenant_id = OLD.tenant_id
                  AND so.id = OLD.stock_opname_id
                  AND so.status IN ('APPROVED', 'REJECTED', 'CANCELLED')
            );
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: stock_opname_line.system_quantity_snapshot')
            WHERE NEW.system_quantity_snapshot != OLD.system_quantity_snapshot;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: stock_opname_line.physical_quantity')
            WHERE NEW.physical_quantity IS NOT NULL AND NEW.physical_quantity < 0;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_stock_opname_line_no_delete
        BEFORE DELETE ON stock_opname_line
        BEGIN
            SELECT RAISE(ABORT, 'APPEND_ONLY_VIOLATION: stock_opname_line history cannot be deleted');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_non_sale_stock_out_check_insert
        BEFORE INSERT ON non_sale_stock_out
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: non_sale_stock_out.quantity')
            WHERE NEW.quantity <= 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: non_sale_stock_out.reason_category')
            WHERE NEW.reason_category NOT IN ('DAMAGED_SPILL', 'OPERATIONAL', 'SAMPLE_TESTER', 'LOST', 'OTHER');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: non_sale_stock_out.reason_detail')
            WHERE TRIM(NEW.reason_detail) = '';
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: non_sale_stock_out.approval_fields')
            WHERE (NEW.ledger_id IS NOT NULL AND (NEW.approved_by IS NULL OR NEW.approved_at IS NULL))
               OR (NEW.ledger_id IS NULL AND (NEW.approved_by IS NOT NULL OR NEW.approved_at IS NOT NULL));
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_non_sale_stock_out_check_update
        BEFORE UPDATE ON non_sale_stock_out
        BEGIN
            SELECT RAISE(ABORT, 'IMMUTABLE_VIOLATION: posted non_sale_stock_out cannot be updated')
            WHERE OLD.ledger_id IS NOT NULL OR OLD.approved_by IS NOT NULL;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: non_sale_stock_out.quantity')
            WHERE NEW.quantity != OLD.quantity OR NEW.inventory_item_id != OLD.inventory_item_id OR NEW.reason_category != OLD.reason_category OR NEW.reason_detail != OLD.reason_detail OR NEW.requested_by != OLD.requested_by;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: non_sale_stock_out.approval_fields')
            WHERE (NEW.ledger_id IS NOT NULL AND (NEW.approved_by IS NULL OR NEW.approved_at IS NULL))
               OR (NEW.ledger_id IS NULL AND (NEW.approved_by IS NOT NULL OR NEW.approved_at IS NOT NULL));
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_non_sale_stock_out_no_delete
        BEFORE DELETE ON non_sale_stock_out
        BEGIN
            SELECT RAISE(ABORT, 'APPEND_ONLY_VIOLATION: non_sale_stock_out history cannot be deleted');
        END
        """.trimIndent()
    )

    /**
     * Trigger historis v12 (commit e248e88e / parent e94d42f9^, identityHash 9b215d51b9c2f058738bd7cc7a1fa7e3).
     * Dipasang khusus oleh MIGRATION_11_12 agar jalur upgrade historis v11 -> v12 -> v13 tetap akurat.
     */
    val V12_LEGACY_CRM_TRIGGERS: List<String> = listOf(
        """
        CREATE TRIGGER IF NOT EXISTS trg_customer_fragrance_preference_check_insert
        BEFORE INSERT ON customer_fragrance_preference
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_fragrance_preference.preference_type')
            WHERE NEW.preference_type NOT IN ('LIKES', 'AVOIDS', 'FAMILY', 'CHARACTER', 'INTENSITY', 'CONTEXT');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_fragrance_preference.content_required')
            WHERE NEW.product_id IS NULL AND (NEW.preference_text IS NULL OR LENGTH(TRIM(NEW.preference_text)) = 0);
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_customer_fragrance_preference_check_update
        BEFORE UPDATE ON customer_fragrance_preference
        BEGIN
            SELECT RAISE(ABORT, 'IMMUTABLE_COLUMN: customer_fragrance_preference.tenant_id')
            WHERE NEW.tenant_id != OLD.tenant_id;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_fragrance_preference.preference_type')
            WHERE NEW.preference_type NOT IN ('LIKES', 'AVOIDS', 'FAMILY', 'CHARACTER', 'INTENSITY', 'CONTEXT');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_fragrance_preference.content_required')
            WHERE NEW.product_id IS NULL AND (NEW.preference_text IS NULL OR LENGTH(TRIM(NEW.preference_text)) = 0);
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_customer_segment_check_insert
        BEFORE INSERT ON customer_segment
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_segment.segment_name_empty')
            WHERE LENGTH(TRIM(NEW.segment_name)) = 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_segment.is_active')
            WHERE NEW.is_active NOT IN (0, 1);
            SELECT RAISE(ABORT, 'UNIQUE_CONSTRAINT_FAILED: customer_segment.segment_name')
            WHERE EXISTS (
                SELECT 1 FROM customer_segment
                WHERE tenant_id = NEW.tenant_id
                  AND LOWER(TRIM(segment_name)) = LOWER(TRIM(NEW.segment_name))
            );
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_customer_segment_check_update
        BEFORE UPDATE ON customer_segment
        BEGIN
            SELECT RAISE(ABORT, 'IMMUTABLE_COLUMN: customer_segment.tenant_id')
            WHERE NEW.tenant_id != OLD.tenant_id;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_segment.segment_name_empty')
            WHERE LENGTH(TRIM(NEW.segment_name)) = 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_segment.is_active')
            WHERE NEW.is_active NOT IN (0, 1);
            SELECT RAISE(ABORT, 'UNIQUE_CONSTRAINT_FAILED: customer_segment.segment_name')
            WHERE EXISTS (
                SELECT 1 FROM customer_segment
                WHERE tenant_id = NEW.tenant_id
                  AND id != OLD.id
                  AND LOWER(TRIM(segment_name)) = LOWER(TRIM(NEW.segment_name))
            );
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_customer_segment_no_delete
        BEFORE DELETE ON customer_segment
        BEGIN
            SELECT RAISE(ABORT, 'DELETE_PROHIBITED: customer_segment');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_customer_segment_member_immutable
        BEFORE UPDATE ON customer_segment_member
        BEGIN
            SELECT RAISE(ABORT, 'IMMUTABLE_COLUMN: customer_segment_member')
            WHERE NEW.tenant_id != OLD.tenant_id
               OR NEW.segment_id != OLD.segment_id
               OR NEW.customer_id != OLD.customer_id;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_customer_import_job_check_insert
        BEFORE INSERT ON customer_import_job
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_import_job.file_format')
            WHERE NEW.file_format NOT IN ('CSV', 'XLSX');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_import_job.status')
            WHERE NEW.status NOT IN ('COMPLETED', 'PARTIAL', 'FAILED');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_import_job.counts')
            WHERE NEW.total_rows < 0 OR NEW.imported_count < 0 OR NEW.skipped_count < 0 OR NEW.failed_count < 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_import_job.fingerprint_empty')
            WHERE LENGTH(TRIM(NEW.file_fingerprint)) = 0;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_customer_import_job_check_update
        BEFORE UPDATE ON customer_import_job
        BEGIN
            SELECT RAISE(ABORT, 'IMMUTABLE_COLUMN: customer_import_job.identity')
            WHERE NEW.tenant_id != OLD.tenant_id
               OR NEW.file_fingerprint != OLD.file_fingerprint
               OR NEW.file_format != OLD.file_format;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_import_job.status')
            WHERE NEW.status NOT IN ('COMPLETED', 'PARTIAL', 'FAILED');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_import_job.counts')
            WHERE NEW.total_rows < 0 OR NEW.imported_count < 0 OR NEW.skipped_count < 0 OR NEW.failed_count < 0;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_customer_import_job_no_delete
        BEFORE DELETE ON customer_import_job
        BEGIN
            SELECT RAISE(ABORT, 'DELETE_PROHIBITED: customer_import_job');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_customer_import_row_check_insert
        BEFORE INSERT ON customer_import_row
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_import_row.row_state')
            WHERE NEW.row_state NOT IN ('IMPORTED', 'SKIPPED_DUPLICATE', 'FAILED');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_import_row.row_number')
            WHERE NEW.row_number <= 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_import_row.attempt_count')
            WHERE NEW.attempt_count <= 0;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_customer_import_row_check_update
        BEFORE UPDATE ON customer_import_row
        BEGIN
            SELECT RAISE(ABORT, 'IMMUTABLE_COLUMN: customer_import_row.identity')
            WHERE NEW.tenant_id != OLD.tenant_id
               OR NEW.job_id != OLD.job_id
               OR NEW.row_number != OLD.row_number;
            SELECT RAISE(ABORT, 'IMMUTABLE_ROW: customer_import_row already finalized')
            WHERE OLD.row_state IN ('IMPORTED', 'SKIPPED_DUPLICATE');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_import_row.row_state')
            WHERE NEW.row_state NOT IN ('IMPORTED', 'SKIPPED_DUPLICATE', 'FAILED');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_import_row.attempt_count')
            WHERE NEW.attempt_count < OLD.attempt_count;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_customer_import_row_no_delete
        BEFORE DELETE ON customer_import_row
        BEGIN
            SELECT RAISE(ABORT, 'DELETE_PROHIBITED: customer_import_row');
        END
        """.trimIndent()
    )

    val V12_CRM_TRIGGERS: List<String> = listOf(
        """
        CREATE TRIGGER IF NOT EXISTS trg_customer_fragrance_preference_check_insert
        BEFORE INSERT ON customer_fragrance_preference
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_fragrance_preference.preference_type')
            WHERE NEW.preference_type NOT IN ('LIKES', 'AVOIDS', 'FAMILY', 'CHARACTER', 'INTENSITY', 'CONTEXT');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_fragrance_preference.preference_value_empty')
            WHERE LENGTH(TRIM(NEW.preference_value)) = 0;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_customer_fragrance_preference_check_update
        BEFORE UPDATE ON customer_fragrance_preference
        BEGIN
            SELECT RAISE(ABORT, 'IMMUTABLE_COLUMN: customer_fragrance_preference.identity')
            WHERE NEW.tenant_id != OLD.tenant_id
               OR NEW.created_by != OLD.created_by
               OR NEW.created_at != OLD.created_at;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_fragrance_preference.preference_type')
            WHERE NEW.preference_type NOT IN ('LIKES', 'AVOIDS', 'FAMILY', 'CHARACTER', 'INTENSITY', 'CONTEXT');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_fragrance_preference.preference_value_empty')
            WHERE LENGTH(TRIM(NEW.preference_value)) = 0;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_customer_segment_check_insert
        BEFORE INSERT ON customer_segment
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_segment.segment_name_empty')
            WHERE LENGTH(TRIM(NEW.segment_name)) = 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_segment.is_active')
            WHERE NEW.is_active NOT IN (0, 1);
            SELECT RAISE(ABORT, 'UNIQUE_CONSTRAINT_FAILED: customer_segment.segment_name')
            WHERE EXISTS (
                SELECT 1 FROM customer_segment
                WHERE tenant_id = NEW.tenant_id
                  AND LOWER(TRIM(segment_name)) = LOWER(TRIM(NEW.segment_name))
            );
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_customer_segment_check_update
        BEFORE UPDATE ON customer_segment
        BEGIN
            SELECT RAISE(ABORT, 'IMMUTABLE_COLUMN: customer_segment.identity')
            WHERE NEW.tenant_id != OLD.tenant_id
               OR NEW.created_by != OLD.created_by
               OR NEW.created_at != OLD.created_at;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_segment.segment_name_empty')
            WHERE LENGTH(TRIM(NEW.segment_name)) = 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_segment.is_active')
            WHERE NEW.is_active NOT IN (0, 1);
            SELECT RAISE(ABORT, 'UNIQUE_CONSTRAINT_FAILED: customer_segment.segment_name')
            WHERE EXISTS (
                SELECT 1 FROM customer_segment
                WHERE tenant_id = NEW.tenant_id
                  AND id != OLD.id
                  AND LOWER(TRIM(segment_name)) = LOWER(TRIM(NEW.segment_name))
            );
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_customer_segment_no_delete
        BEFORE DELETE ON customer_segment
        BEGIN
            SELECT RAISE(ABORT, 'DELETE_PROHIBITED: customer_segment');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_customer_segment_member_immutable
        BEFORE UPDATE ON customer_segment_member
        BEGIN
            SELECT RAISE(ABORT, 'IMMUTABLE_COLUMN: customer_segment_member')
            WHERE NEW.tenant_id != OLD.tenant_id
               OR NEW.segment_id != OLD.segment_id
               OR NEW.customer_id != OLD.customer_id
               OR NEW.created_by != OLD.created_by
               OR NEW.created_at != OLD.created_at;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_customer_import_batch_check_insert
        BEFORE INSERT ON customer_import_batch
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_import_batch.status')
            WHERE NEW.status NOT IN ('PREVIEWED', 'PROCESSING', 'COMPLETED', 'PARTIAL');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_import_batch.counts')
            WHERE NEW.total_rows < 0 OR NEW.success_rows < 0 OR NEW.failed_rows < 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_import_batch.fingerprint_empty')
            WHERE LENGTH(TRIM(NEW.file_fingerprint)) = 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_import_batch.file_name_snapshot_empty')
            WHERE LENGTH(TRIM(NEW.file_name_snapshot)) = 0;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_customer_import_batch_check_update
        BEFORE UPDATE ON customer_import_batch
        BEGIN
            SELECT RAISE(ABORT, 'IMMUTABLE_COLUMN: customer_import_batch.identity')
            WHERE NEW.tenant_id != OLD.tenant_id
               OR NEW.file_fingerprint != OLD.file_fingerprint
               OR NEW.created_by != OLD.created_by
               OR NEW.created_at != OLD.created_at;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_import_batch.status')
            WHERE NEW.status NOT IN ('PREVIEWED', 'PROCESSING', 'COMPLETED', 'PARTIAL');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_import_batch.counts')
            WHERE NEW.total_rows < 0 OR NEW.success_rows < 0 OR NEW.failed_rows < 0;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_customer_import_batch_no_delete
        BEFORE DELETE ON customer_import_batch
        BEGIN
            SELECT RAISE(ABORT, 'DELETE_PROHIBITED: customer_import_batch');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_customer_import_row_check_insert
        BEFORE INSERT ON customer_import_row
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_import_row.status')
            WHERE NEW.status NOT IN ('PENDING', 'IMPORTED', 'FAILED', 'SKIPPED_DUPLICATE');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_import_row.source_row_number')
            WHERE NEW.source_row_number <= 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_import_row.row_fingerprint_empty')
            WHERE LENGTH(TRIM(NEW.row_fingerprint)) = 0;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_customer_import_row_check_update
        BEFORE UPDATE ON customer_import_row
        BEGIN
            SELECT RAISE(ABORT, 'IMMUTABLE_COLUMN: customer_import_row.identity')
            WHERE NEW.tenant_id != OLD.tenant_id
               OR NEW.batch_id != OLD.batch_id
               OR NEW.source_row_number != OLD.source_row_number;
            SELECT RAISE(ABORT, 'IMMUTABLE_ROW: customer_import_row already finalized')
            WHERE OLD.status IN ('IMPORTED', 'SKIPPED_DUPLICATE');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_import_row.status')
            WHERE NEW.status NOT IN ('PENDING', 'IMPORTED', 'FAILED', 'SKIPPED_DUPLICATE');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: customer_import_row.row_fingerprint_empty')
            WHERE LENGTH(TRIM(NEW.row_fingerprint)) = 0;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_customer_import_row_no_delete
        BEFORE DELETE ON customer_import_row
        BEGIN
            SELECT RAISE(ABORT, 'DELETE_PROHIBITED: customer_import_row');
        END
        """.trimIndent()
    )

    private val V13_BLEND_ASSISTANT_TRIGGERS: List<String> = listOf(
        """
        CREATE TRIGGER IF NOT EXISTS trg_perfume_blend_formula_check_insert
        BEFORE INSERT ON perfume_blend_formula
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: perfume_blend_formula.formula_name')
            WHERE LENGTH(TRIM(NEW.formula_name)) = 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: perfume_blend_formula.status')
            WHERE NEW.status NOT IN ('ACTIVE', 'ARCHIVED');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: perfume_blend_formula.latest_version_number')
            WHERE NEW.latest_version_number < 1;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_perfume_blend_formula_check_update
        BEFORE UPDATE ON perfume_blend_formula
        BEGIN
            SELECT RAISE(ABORT, 'IMMUTABLE_COLUMN: perfume_blend_formula.identity')
            WHERE NEW.id != OLD.id
               OR NEW.tenant_id != OLD.tenant_id
               OR NEW.customer_id != OLD.customer_id
               OR NEW.created_by != OLD.created_by
               OR NEW.created_at != OLD.created_at;
            SELECT RAISE(ABORT, 'IMMUTABLE_COLUMN: perfume_blend_formula.latest_version_number_monotonic')
            WHERE NEW.latest_version_number < OLD.latest_version_number;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: perfume_blend_formula.formula_name')
            WHERE LENGTH(TRIM(NEW.formula_name)) = 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: perfume_blend_formula.status')
            WHERE NEW.status NOT IN ('ACTIVE', 'ARCHIVED');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_perfume_blend_formula_no_delete
        BEFORE DELETE ON perfume_blend_formula
        BEGIN
            SELECT RAISE(ABORT, 'DELETE_PROHIBITED: perfume_blend_formula');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_perfume_blend_formula_version_check_insert
        BEFORE INSERT ON perfume_blend_formula_version
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: perfume_blend_formula_version.version_number')
            WHERE NEW.version_number < 1;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: perfume_blend_formula_version.formula_name_snapshot')
            WHERE LENGTH(TRIM(NEW.formula_name_snapshot)) = 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: perfume_blend_formula_version.target_total_ml')
            WHERE NEW.target_total_ml IS NOT NULL AND NEW.target_total_ml <= 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: perfume_blend_formula_version.experiment_disclaimer_snapshot')
            WHERE LENGTH(TRIM(NEW.experiment_disclaimer_snapshot)) = 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: perfume_blend_formula_version.idempotency_key')
            WHERE LENGTH(TRIM(NEW.idempotency_key)) = 0;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_perfume_blend_formula_version_no_update
        BEFORE UPDATE ON perfume_blend_formula_version
        BEGIN
            SELECT RAISE(ABORT, 'APPEND_ONLY_VIOLATION: perfume_blend_formula_version');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_perfume_blend_formula_version_no_delete
        BEFORE DELETE ON perfume_blend_formula_version
        BEGIN
            SELECT RAISE(ABORT, 'DELETE_PROHIBITED: perfume_blend_formula_version');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_perfume_blend_formula_component_check_insert
        BEFORE INSERT ON perfume_blend_formula_component
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: perfume_blend_formula_component.component_order')
            WHERE NEW.component_order < 1;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: perfume_blend_formula_component.source_type')
            WHERE NEW.source_type NOT IN ('LOCAL_PRODUCT', 'CENTRAL_CATALOG');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: perfume_blend_formula_component.source_ref')
            WHERE NOT (
                (NEW.source_type = 'LOCAL_PRODUCT' AND NEW.product_id IS NOT NULL AND NEW.central_catalog_item_id IS NULL)
                OR (NEW.source_type = 'CENTRAL_CATALOG' AND NEW.central_catalog_item_id IS NOT NULL AND LENGTH(TRIM(NEW.central_catalog_item_id)) > 0)
            );
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: perfume_blend_formula_component.aroma_name_snapshot')
            WHERE LENGTH(TRIM(NEW.aroma_name_snapshot)) = 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: perfume_blend_formula_component.percentage')
            WHERE NEW.percentage < 1 OR NEW.percentage > 100;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: perfume_blend_formula_component.calculated_ml')
            WHERE NEW.calculated_ml IS NOT NULL AND NEW.calculated_ml < 0;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_perfume_blend_formula_component_no_update
        BEFORE UPDATE ON perfume_blend_formula_component
        BEGIN
            SELECT RAISE(ABORT, 'APPEND_ONLY_VIOLATION: perfume_blend_formula_component');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_perfume_blend_formula_component_no_delete
        BEFORE DELETE ON perfume_blend_formula_component
        BEGIN
            SELECT RAISE(ABORT, 'DELETE_PROHIBITED: perfume_blend_formula_component');
        END
        """.trimIndent()
    )

    private val V14_ESSENTIAL_OIL_TRIGGERS: List<String> = listOf(
        """
        CREATE TRIGGER IF NOT EXISTS trg_essential_oil_ingredient_check_insert
        BEFORE INSERT ON essential_oil_ingredient
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_ingredient.common_name')
            WHERE LENGTH(TRIM(NEW.common_name)) = 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_ingredient.status')
            WHERE NEW.status NOT IN ('ACTIVE', 'ARCHIVED');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_essential_oil_ingredient_check_update
        BEFORE UPDATE ON essential_oil_ingredient
        BEGIN
            SELECT RAISE(ABORT, 'IMMUTABLE_COLUMN: essential_oil_ingredient.identity')
            WHERE NEW.id != OLD.id
               OR NEW.tenant_id != OLD.tenant_id
               OR NEW.created_by != OLD.created_by
               OR NEW.created_at != OLD.created_at;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_ingredient.common_name')
            WHERE LENGTH(TRIM(NEW.common_name)) = 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_ingredient.status')
            WHERE NEW.status NOT IN ('ACTIVE', 'ARCHIVED');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_essential_oil_ingredient_no_delete
        BEFORE DELETE ON essential_oil_ingredient
        BEGIN
            SELECT RAISE(ABORT, 'DELETE_PROHIBITED: essential_oil_ingredient');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_essential_oil_safety_reference_check_insert
        BEFORE INSERT ON essential_oil_safety_reference
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_safety_reference.source_type')
            WHERE NEW.source_type NOT IN ('SUPPLIER_SDS', 'SUPPLIER_TECHNICAL', 'OFFICIAL_STANDARD', 'OTHER');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_safety_reference.publisher_name')
            WHERE LENGTH(TRIM(NEW.publisher_name)) = 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_safety_reference.iff_prohibited')
            WHERE UPPER(TRIM(NEW.publisher_name)) = 'IFF'
               OR UPPER(TRIM(NEW.publisher_name)) LIKE 'INTERNATIONAL FLAVORS & FRAGRANCES%';
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_safety_reference.document_title')
            WHERE LENGTH(TRIM(NEW.document_title)) = 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_safety_reference.review_status')
            WHERE NEW.review_status NOT IN ('INCOMPLETE', 'UNREVIEWED', 'REVIEWED', 'CONFLICT');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_essential_oil_safety_reference_check_update
        BEFORE UPDATE ON essential_oil_safety_reference
        BEGIN
            SELECT RAISE(ABORT, 'IMMUTABLE_COLUMN: essential_oil_safety_reference.identity')
            WHERE NEW.id != OLD.id
               OR NEW.tenant_id != OLD.tenant_id
               OR NEW.ingredient_id != OLD.ingredient_id
               OR NEW.created_by != OLD.created_by
               OR NEW.created_at != OLD.created_at;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_safety_reference.source_type')
            WHERE NEW.source_type NOT IN ('SUPPLIER_SDS', 'SUPPLIER_TECHNICAL', 'OFFICIAL_STANDARD', 'OTHER');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_safety_reference.publisher_name')
            WHERE LENGTH(TRIM(NEW.publisher_name)) = 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_safety_reference.iff_prohibited')
            WHERE UPPER(TRIM(NEW.publisher_name)) = 'IFF'
               OR UPPER(TRIM(NEW.publisher_name)) LIKE 'INTERNATIONAL FLAVORS & FRAGRANCES%';
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_safety_reference.document_title')
            WHERE LENGTH(TRIM(NEW.document_title)) = 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_safety_reference.review_status')
            WHERE NEW.review_status NOT IN ('INCOMPLETE', 'UNREVIEWED', 'REVIEWED', 'CONFLICT');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_essential_oil_safety_reference_no_delete
        BEFORE DELETE ON essential_oil_safety_reference
        BEGIN
            SELECT RAISE(ABORT, 'DELETE_PROHIBITED: essential_oil_safety_reference');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_essential_oil_formula_check_insert
        BEFORE INSERT ON essential_oil_formula
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_formula.formula_name')
            WHERE LENGTH(TRIM(NEW.formula_name)) = 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_formula.formula_type')
            WHERE NEW.formula_type NOT IN ('BLENDING', 'LAYERING');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_formula.exposure_context')
            WHERE NEW.exposure_context NOT IN ('TOPICAL', 'INHALATION', 'DIFFUSION', 'OTHER', 'UNSPECIFIED');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_formula.status')
            WHERE NEW.status NOT IN ('ACTIVE', 'ARCHIVED');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_formula.latest_version_number')
            WHERE NEW.latest_version_number < 1;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_essential_oil_formula_check_update
        BEFORE UPDATE ON essential_oil_formula
        BEGIN
            SELECT RAISE(ABORT, 'IMMUTABLE_COLUMN: essential_oil_formula.identity')
            WHERE NEW.id != OLD.id
               OR NEW.tenant_id != OLD.tenant_id
               OR NEW.formula_type != OLD.formula_type
               OR NEW.created_by != OLD.created_by
               OR NEW.created_at != OLD.created_at;
            SELECT RAISE(ABORT, 'IMMUTABLE_COLUMN: essential_oil_formula.latest_version_number_monotonic')
            WHERE NEW.latest_version_number < OLD.latest_version_number;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_formula.formula_name')
            WHERE LENGTH(TRIM(NEW.formula_name)) = 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_formula.exposure_context')
            WHERE NEW.exposure_context NOT IN ('TOPICAL', 'INHALATION', 'DIFFUSION', 'OTHER', 'UNSPECIFIED');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_formula.status')
            WHERE NEW.status NOT IN ('ACTIVE', 'ARCHIVED');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_essential_oil_formula_no_delete
        BEFORE DELETE ON essential_oil_formula
        BEGIN
            SELECT RAISE(ABORT, 'DELETE_PROHIBITED: essential_oil_formula');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_essential_oil_formula_version_check_insert
        BEFORE INSERT ON essential_oil_formula_version
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_formula_version.version_number')
            WHERE NEW.version_number < 1;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_formula_version.formula_name_snapshot')
            WHERE LENGTH(TRIM(NEW.formula_name_snapshot)) = 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_formula_version.formula_type_snapshot')
            WHERE NEW.formula_type_snapshot NOT IN ('BLENDING', 'LAYERING');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_formula_version.exposure_context_snapshot')
            WHERE NEW.exposure_context_snapshot NOT IN ('TOPICAL', 'INHALATION', 'DIFFUSION', 'OTHER', 'UNSPECIFIED');
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_formula_version.target_total_ml')
            WHERE NEW.target_total_ml IS NOT NULL AND NEW.target_total_ml <= 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_formula_version.layering_target_ml_must_be_null')
            WHERE NEW.formula_type_snapshot = 'LAYERING' AND NEW.target_total_ml IS NOT NULL;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_formula_version.safety_notice_snapshot')
            WHERE LENGTH(TRIM(NEW.safety_notice_snapshot)) = 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_formula_version.idempotency_key')
            WHERE LENGTH(TRIM(NEW.idempotency_key)) = 0;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_essential_oil_formula_version_no_update
        BEFORE UPDATE ON essential_oil_formula_version
        BEGIN
            SELECT RAISE(ABORT, 'APPEND_ONLY_VIOLATION: essential_oil_formula_version');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_essential_oil_formula_version_no_delete
        BEFORE DELETE ON essential_oil_formula_version
        BEGIN
            SELECT RAISE(ABORT, 'DELETE_PROHIBITED: essential_oil_formula_version');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_essential_oil_formula_component_check_insert
        BEFORE INSERT ON essential_oil_formula_component
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_formula_component.component_order')
            WHERE NEW.component_order < 1;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_formula_component.common_name_snapshot')
            WHERE LENGTH(TRIM(NEW.common_name_snapshot)) = 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_formula_component.percentage')
            WHERE NEW.percentage IS NOT NULL AND (NEW.percentage < 1 OR NEW.percentage > 100);
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_formula_component.calculated_volume_ml')
            WHERE NEW.calculated_volume_ml IS NOT NULL AND NEW.calculated_volume_ml < 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_formula_component.safety_status_snapshot')
            WHERE LENGTH(TRIM(NEW.safety_status_snapshot)) = 0;
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_formula_component.layering_metrics_must_be_null')
            WHERE EXISTS (
                SELECT 1 FROM essential_oil_formula_version v
                WHERE v.tenant_id = NEW.tenant_id
                  AND v.id = NEW.formula_version_id
                  AND v.formula_type_snapshot = 'LAYERING'
            ) AND (NEW.percentage IS NOT NULL OR NEW.calculated_volume_ml IS NOT NULL);
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: essential_oil_formula_component.blending_percentage_required')
            WHERE EXISTS (
                SELECT 1 FROM essential_oil_formula_version v
                WHERE v.tenant_id = NEW.tenant_id
                  AND v.id = NEW.formula_version_id
                  AND v.formula_type_snapshot = 'BLENDING'
            ) AND NEW.percentage IS NULL;
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_essential_oil_formula_component_no_update
        BEFORE UPDATE ON essential_oil_formula_component
        BEGIN
            SELECT RAISE(ABORT, 'APPEND_ONLY_VIOLATION: essential_oil_formula_component');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_essential_oil_formula_component_no_delete
        BEFORE DELETE ON essential_oil_formula_component
        BEGIN
            SELECT RAISE(ABORT, 'DELETE_PROHIBITED: essential_oil_formula_component');
        END
        """.trimIndent()
    )

    val CHECK_AND_APPEND_ONLY_TRIGGERS: List<String> =
        COMMON_TRIGGERS +
            V4_INVENTORY_BATCH_TRIGGERS +
            V3_ADDITIONAL_TRIGGERS +
            V4_STOCK_ADJUSTMENT_TRIGGERS +
            V5_METHANOL_WASH_CONFIG_TRIGGERS +
            V6_CART_LINE_WASH_TRIGGERS +
            V7_CENTRAL_CATALOG_TRIGGERS +
            V8_CUSTOMER_TRIGGERS +
            V9_PROMOTION_LOYALTY_TRIGGERS +
            V10_BISI_CONFIG_TRIGGERS +
            V11_T18_TRIGGERS +
            V12_CRM_TRIGGERS +
            V13_BLEND_ASSISTANT_TRIGGERS +
            V14_ESSENTIAL_OIL_TRIGGERS

    fun installV2Triggers(db: SupportSQLiteDatabase) {
        (COMMON_TRIGGERS + V2_INVENTORY_BATCH_TRIGGERS).forEach { sql ->
            db.execSQL(sql)
        }
    }

    fun installV3Triggers(db: SupportSQLiteDatabase) {
        db.execSQL("DROP TRIGGER IF EXISTS trg_inventory_batch_check_insert")
        db.execSQL("DROP TRIGGER IF EXISTS trg_inventory_batch_check_update")
        (V3_INVENTORY_BATCH_TRIGGERS + V3_ADDITIONAL_TRIGGERS).forEach { sql ->
            db.execSQL(sql)
        }
    }

    fun installV4Triggers(db: SupportSQLiteDatabase) {
        db.execSQL("DROP TRIGGER IF EXISTS trg_inventory_batch_check_insert")
        db.execSQL("DROP TRIGGER IF EXISTS trg_inventory_batch_check_update")
        db.execSQL("DROP TRIGGER IF EXISTS trg_stock_adjustment_check_insert")
        db.execSQL("DROP TRIGGER IF EXISTS trg_stock_adjustment_check_update")
        (V4_INVENTORY_BATCH_TRIGGERS + V4_STOCK_ADJUSTMENT_TRIGGERS).forEach { sql ->
            db.execSQL(sql)
        }
    }

    fun installV5Triggers(db: SupportSQLiteDatabase) {
        db.execSQL("DROP TRIGGER IF EXISTS trg_methanol_wash_config_check_insert")
        db.execSQL("DROP TRIGGER IF EXISTS trg_methanol_wash_config_check_update")
        V5_METHANOL_WASH_CONFIG_TRIGGERS.forEach { sql ->
            db.execSQL(sql)
        }
    }

    fun installV6Triggers(db: SupportSQLiteDatabase) {
        db.execSQL("DROP TRIGGER IF EXISTS trg_cart_line_wash_check_insert")
        db.execSQL("DROP TRIGGER IF EXISTS trg_cart_line_wash_check_update")
        V6_CART_LINE_WASH_TRIGGERS.forEach { sql ->
            db.execSQL(sql)
        }
    }

    fun installV7TriggersAndIndices(db: SupportSQLiteDatabase) {
        db.execSQL("DROP TRIGGER IF EXISTS trg_tenant_central_catalog_selection_check_insert")
        db.execSQL("DROP TRIGGER IF EXISTS trg_tenant_central_catalog_selection_check_update")
        V7_CENTRAL_CATALOG_TRIGGERS.forEach { sql ->
            db.execSQL(sql)
        }
        db.execSQL(V7_LOCAL_PROFILE_CENTRAL_UNIQUE_INDEX_SQL)
    }

    fun installV8TriggersAndIndices(db: SupportSQLiteDatabase) {
        db.execSQL("DROP TRIGGER IF EXISTS trg_customer_profile_check_insert")
        db.execSQL("DROP TRIGGER IF EXISTS trg_customer_profile_check_update")
        db.execSQL("DROP TRIGGER IF EXISTS trg_customer_profile_no_delete")
        V8_CUSTOMER_TRIGGERS.forEach { sql ->
            db.execSQL(sql)
        }
        db.execSQL(V8_CUSTOMER_PHONE_UNIQUE_INDEX_SQL)
    }

    fun installV9Triggers(db: SupportSQLiteDatabase) {
        listOf(
            "trg_promotion_rule_check_insert",
            "trg_promotion_rule_check_update",
            "trg_promotion_application_no_update",
            "trg_promotion_application_no_delete",
            "trg_loyalty_point_ledger_check_insert",
            "trg_loyalty_point_ledger_no_update",
            "trg_loyalty_point_ledger_no_delete",
            "trg_loyalty_visit_check_insert",
            "trg_loyalty_visit_check_update",
            "trg_loyalty_visit_no_delete",
            "trg_loyalty_reward_ledger_check_insert",
            "trg_loyalty_reward_ledger_no_update",
            "trg_loyalty_reward_ledger_no_delete"
        ).forEach { name -> db.execSQL("DROP TRIGGER IF EXISTS $name") }
        V9_PROMOTION_LOYALTY_TRIGGERS.forEach { sql ->
            db.execSQL(sql)
        }
    }

    fun installV10Triggers(db: SupportSQLiteDatabase) {
        listOf(
            "trg_loyalty_config_check_insert",
            "trg_loyalty_config_check_update"
        ).forEach { name -> db.execSQL("DROP TRIGGER IF EXISTS $name") }
        V10_BISI_CONFIG_TRIGGERS.forEach { sql ->
            db.execSQL(sql)
        }
    }

    fun installV11Triggers(db: SupportSQLiteDatabase) {
        V11_T18_TRIGGERS.forEach { sql ->
            db.execSQL(sql)
        }
    }

    fun dropAllV12Triggers(db: SupportSQLiteDatabase) {
        listOf(
            "trg_customer_fragrance_preference_check_insert",
            "trg_customer_fragrance_preference_check_update",
            "trg_customer_segment_check_insert",
            "trg_customer_segment_check_update",
            "trg_customer_segment_no_delete",
            "trg_customer_segment_member_immutable",
            "trg_customer_import_job_check_insert",
            "trg_customer_import_job_check_update",
            "trg_customer_import_job_no_delete",
            "trg_customer_import_batch_check_insert",
            "trg_customer_import_batch_check_update",
            "trg_customer_import_batch_no_delete",
            "trg_customer_import_row_check_insert",
            "trg_customer_import_row_check_update",
            "trg_customer_import_row_no_delete"
        ).forEach { name -> db.execSQL("DROP TRIGGER IF EXISTS $name") }
    }

    fun installV12LegacyTriggers(db: SupportSQLiteDatabase) {
        dropAllV12Triggers(db)
        V12_LEGACY_CRM_TRIGGERS.forEach { sql ->
            db.execSQL(sql)
        }
    }

    fun installV12Triggers(db: SupportSQLiteDatabase) {
        dropAllV12Triggers(db)
        V12_CRM_TRIGGERS.forEach { sql ->
            db.execSQL(sql)
        }
    }

    fun installV13Triggers(db: SupportSQLiteDatabase) {
        listOf(
            "trg_perfume_blend_formula_check_insert",
            "trg_perfume_blend_formula_check_update",
            "trg_perfume_blend_formula_no_delete",
            "trg_perfume_blend_formula_version_check_insert",
            "trg_perfume_blend_formula_version_no_update",
            "trg_perfume_blend_formula_version_no_delete",
            "trg_perfume_blend_formula_component_check_insert",
            "trg_perfume_blend_formula_component_no_update",
            "trg_perfume_blend_formula_component_no_delete"
        ).forEach { name -> db.execSQL("DROP TRIGGER IF EXISTS $name") }
        V13_BLEND_ASSISTANT_TRIGGERS.forEach { sql ->
            db.execSQL(sql)
        }
    }

    fun installV14Triggers(db: SupportSQLiteDatabase) {
        listOf(
            "trg_essential_oil_ingredient_check_insert",
            "trg_essential_oil_ingredient_check_update",
            "trg_essential_oil_ingredient_no_delete",
            "trg_essential_oil_safety_reference_check_insert",
            "trg_essential_oil_safety_reference_check_update",
            "trg_essential_oil_safety_reference_no_delete",
            "trg_essential_oil_formula_check_insert",
            "trg_essential_oil_formula_check_update",
            "trg_essential_oil_formula_no_delete",
            "trg_essential_oil_formula_version_check_insert",
            "trg_essential_oil_formula_version_no_update",
            "trg_essential_oil_formula_version_no_delete",
            "trg_essential_oil_formula_component_check_insert",
            "trg_essential_oil_formula_component_no_update",
            "trg_essential_oil_formula_component_no_delete"
        ).forEach { name -> db.execSQL("DROP TRIGGER IF EXISTS $name") }
        V14_ESSENTIAL_OIL_TRIGGERS.forEach { sql ->
            db.execSQL(sql)
        }
    }

    fun installTriggers(db: SupportSQLiteDatabase) {
        CHECK_AND_APPEND_ONLY_TRIGGERS.forEach { sql ->
            db.execSQL(sql)
        }
        db.execSQL(V7_LOCAL_PROFILE_CENTRAL_UNIQUE_INDEX_SQL)
        db.execSQL(V8_CUSTOMER_PHONE_UNIQUE_INDEX_SQL)
    }

    fun seedSchemaMetadata(db: SupportSQLiteDatabase, schemaVersion: Int, migrationState: String) {
        val now = System.currentTimeMillis()
        db.execSQL(
            "INSERT OR REPLACE INTO app_metadata (`key`, `value`, `updated_at`) VALUES (?, ?, ?)",
            arrayOf<Any>(DatabaseMigrations.METADATA_KEY_SCHEMA_VERSION, schemaVersion.toString(), now)
        )
        db.execSQL(
            "INSERT OR REPLACE INTO app_metadata (`key`, `value`, `updated_at`) VALUES (?, ?, ?)",
            arrayOf<Any>(DatabaseMigrations.METADATA_KEY_MIGRATION_STATE, migrationState, now)
        )
    }
}

/**
 * Registri migrasi Room eksplisit.
 * Dilarang menggunakan fallbackToDestructiveMigration().
 */
object DatabaseMigrations {
    const val INITIAL_SCHEMA_VERSION = 1
    const val SCHEMA_VERSION_2 = 2
    const val SCHEMA_VERSION_3 = 3
    const val SCHEMA_VERSION_4 = 4
    const val SCHEMA_VERSION_5 = 5
    const val SCHEMA_VERSION_6 = 6
    const val SCHEMA_VERSION_7 = 7
    const val SCHEMA_VERSION_8 = 8
    const val SCHEMA_VERSION_9 = 9
    const val SCHEMA_VERSION_10 = 10
    const val SCHEMA_VERSION_11 = 11
    const val SCHEMA_VERSION_12 = 12
    const val SCHEMA_VERSION_13 = 13
    const val CURRENT_SCHEMA_VERSION = 14

    const val METADATA_KEY_SCHEMA_VERSION = "schema_version"
    const val METADATA_KEY_MIGRATION_STATE = "migration_state"
    const val MIGRATION_STATE_READY = "READY"
    const val MIGRATION_STATE_MIGRATING = "MIGRATING"

    /**
     * Migrasi eksplisit 1 -> 2:
     * - Menambahkan index query minimum sesuai docs/03-DATABASE-SCHEMA.md Bagian 12
     *   tanpa mengubah/menghapus data historis.
     * - Memasang trigger CHECK v2 dan append-only untuk inventory_ledger & audit_log.
     * - Memperbarui app_metadata.schema_version = '2' dan migration_state = 'READY'.
     */
    val MIGRATION_1_2: Migration = object : Migration(INITIAL_SCHEMA_VERSION, SCHEMA_VERSION_2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            DatabaseIntegritySql.seedSchemaMetadata(db, SCHEMA_VERSION_2, MIGRATION_STATE_MIGRATING)

            val queryIndices = listOf(
                "CREATE INDEX IF NOT EXISTS `index_product_alias_tenant_id_normalized_alias` ON `product_alias` (`tenant_id`, `normalized_alias`)",
                "CREATE INDEX IF NOT EXISTS `index_inventory_item_tenant_id_inventory_category` ON `inventory_item` (`tenant_id`, `inventory_category`)",
                "CREATE INDEX IF NOT EXISTS `index_inventory_batch_tenant_id_inventory_item_id_received_at` ON `inventory_batch` (`tenant_id`, `inventory_item_id`, `received_at`)",
                "CREATE INDEX IF NOT EXISTS `index_inventory_ledger_tenant_id_inventory_item_id_occurred_at` ON `inventory_ledger` (`tenant_id`, `inventory_item_id`, `occurred_at`)",
                "CREATE INDEX IF NOT EXISTS `index_sale_transaction_tenant_id_settled_at` ON `sale_transaction` (`tenant_id`, `settled_at`)",
                "CREATE INDEX IF NOT EXISTS `index_discount_application_tenant_id_transaction_id` ON `discount_application` (`tenant_id`, `transaction_id`)",
                "CREATE INDEX IF NOT EXISTS `index_sale_line_tenant_id_transaction_id` ON `sale_line` (`tenant_id`, `transaction_id`)",
                "CREATE INDEX IF NOT EXISTS `index_payment_tenant_id_transaction_id` ON `payment` (`tenant_id`, `transaction_id`)",
                "CREATE INDEX IF NOT EXISTS `index_refund_tenant_id_transaction_id` ON `refund` (`tenant_id`, `transaction_id`)",
                "CREATE INDEX IF NOT EXISTS `index_cash_session_tenant_id_cashier_user_id_status` ON `cash_session` (`tenant_id`, `cashier_user_id`, `status`)",
                "CREATE INDEX IF NOT EXISTS `index_audit_log_tenant_id_occurred_at` ON `audit_log` (`tenant_id`, `occurred_at`)"
            )
            queryIndices.forEach { sql -> db.execSQL(sql) }

            DatabaseIntegritySql.installV2Triggers(db)
            DatabaseIntegritySql.seedSchemaMetadata(db, SCHEMA_VERSION_2, MIGRATION_STATE_READY)
        }
    }

    /**
     * Migrasi eksplisit 2 -> 3 (T06-01):
     * - Menambahkan inventory_batch.remaining_acquisition_cost_total (INTEGER Rupiah, DEFAULT 0).
     * - Mengganti stock_batch_allocation.allocated_cost_scaled menjadi allocated_cost_total (INTEGER Rupiah).
     * - Menambahkan tabel purchase_correction dan purchase_correction_line sesuai docs/03-DATABASE-SCHEMA.md 6.3.1 & 6.3.2.
     * - Strategi fail-safe data legacy:
     *   1. Semua validasi dijalankan READ-ONLY sebelum ada DDL/UPDATE agar DB v2 tetap utuh bila batal.
     *   2. Bila terdapat baris stock_batch_allocation legacy (allocated_cost_scaled), migrasi dibatalkan
     *      dengan error eksplisit karena nilai Rupiah historis tidak dapat dibuktikan tanpa menebak skala.
     *   3. Bila terdapat inventory_batch dengan 0 < remaining_quantity < initial_quantity tanpa alokasi
     *      historis Rupiah yang dapat diverifikasi, migrasi dibatalkan.
     *   4. Bila terdapat kuantitas atau biaya negatif/tidak konsisten, migrasi dibatalkan.
     *   5. Backfill tanpa alokasi historis: remaining_quantity = 0 -> 0; remaining_quantity = initial_quantity -> acquisition_cost_total.
     */
    val MIGRATION_2_3: Migration = object : Migration(SCHEMA_VERSION_2, SCHEMA_VERSION_3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            validateLegacyInventoryStateReadOnly(db)

            DatabaseIntegritySql.seedSchemaMetadata(db, SCHEMA_VERSION_3, MIGRATION_STATE_MIGRATING)

            // 1. Add remaining_acquisition_cost_total to inventory_batch & backfill deterministically
            db.execSQL(
                "ALTER TABLE `inventory_batch` ADD COLUMN `remaining_acquisition_cost_total` INTEGER NOT NULL DEFAULT 0"
            )
            db.execSQL(
                """
                UPDATE `inventory_batch`
                SET `remaining_acquisition_cost_total` = CASE
                    WHEN `remaining_quantity` = 0 THEN 0
                    ELSE `acquisition_cost_total`
                END
                """.trimIndent()
            )

            // 2. Replace verified-empty legacy stock_batch_allocation (allocated_cost_scaled -> allocated_cost_total)
            db.execSQL("DROP TABLE `stock_batch_allocation`")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `stock_batch_allocation` (`id` TEXT NOT NULL, `tenant_id` TEXT NOT NULL, `inventory_ledger_id` TEXT NOT NULL, `batch_id` TEXT NOT NULL, `quantity` INTEGER NOT NULL, `allocated_cost_total` INTEGER NOT NULL, `created_at` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`tenant_id`, `inventory_ledger_id`) REFERENCES `inventory_ledger`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`tenant_id`, `batch_id`) REFERENCES `inventory_batch`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT )"
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_stock_batch_allocation_tenant_id_id` ON `stock_batch_allocation` (`tenant_id`, `id`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_stock_batch_allocation_tenant_id_inventory_ledger_id` ON `stock_batch_allocation` (`tenant_id`, `inventory_ledger_id`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_stock_batch_allocation_tenant_id_batch_id` ON `stock_batch_allocation` (`tenant_id`, `batch_id`)"
            )

            // 3. Create purchase_correction & purchase_correction_line
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `purchase_correction` (`id` TEXT NOT NULL, `tenant_id` TEXT NOT NULL, `purchase_id` TEXT NOT NULL, `correction_number` TEXT NOT NULL, `reason` TEXT NOT NULL, `status` TEXT NOT NULL, `old_supplier_snapshot` TEXT, `new_supplier_snapshot` TEXT, `old_notes` TEXT, `new_notes` TEXT, `created_by` TEXT NOT NULL, `created_at` INTEGER NOT NULL, `applied_at` INTEGER, PRIMARY KEY(`id`), FOREIGN KEY(`tenant_id`, `purchase_id`) REFERENCES `purchase`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`tenant_id`, `created_by`) REFERENCES `app_user`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT )"
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_purchase_correction_tenant_id_id` ON `purchase_correction` (`tenant_id`, `id`)"
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_purchase_correction_tenant_id_correction_number` ON `purchase_correction` (`tenant_id`, `correction_number`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_purchase_correction_tenant_id_purchase_id` ON `purchase_correction` (`tenant_id`, `purchase_id`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_purchase_correction_tenant_id_created_by` ON `purchase_correction` (`tenant_id`, `created_by`)"
            )

            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `purchase_correction_line` (`id` TEXT NOT NULL, `tenant_id` TEXT NOT NULL, `purchase_correction_id` TEXT NOT NULL, `purchase_line_id` TEXT NOT NULL, `inventory_batch_id` TEXT NOT NULL, `field_code` TEXT NOT NULL, `old_value` TEXT NOT NULL, `new_value` TEXT NOT NULL, `quantity_delta` INTEGER NOT NULL DEFAULT 0, `consumed_quantity_snapshot` INTEGER NOT NULL, `remaining_quantity_before` INTEGER NOT NULL, `remaining_quantity_after` INTEGER NOT NULL, `remaining_inventory_value_delta` INTEGER NOT NULL DEFAULT 0, `consumed_cogs_delta` INTEGER NOT NULL DEFAULT 0, `ledger_id` TEXT, `created_at` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`tenant_id`, `purchase_correction_id`) REFERENCES `purchase_correction`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`tenant_id`, `purchase_line_id`) REFERENCES `purchase_line`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`tenant_id`, `inventory_batch_id`) REFERENCES `inventory_batch`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`tenant_id`, `ledger_id`) REFERENCES `inventory_ledger`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT )"
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_purchase_correction_line_tenant_id_id` ON `purchase_correction_line` (`tenant_id`, `id`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_purchase_correction_line_tenant_id_purchase_correction_id` ON `purchase_correction_line` (`tenant_id`, `purchase_correction_id`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_purchase_correction_line_tenant_id_purchase_line_id` ON `purchase_correction_line` (`tenant_id`, `purchase_line_id`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_purchase_correction_line_tenant_id_inventory_batch_id` ON `purchase_correction_line` (`tenant_id`, `inventory_batch_id`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_purchase_correction_line_tenant_id_ledger_id` ON `purchase_correction_line` (`tenant_id`, `ledger_id`)"
            )

            // 4. Upgrade triggers to v3 rules & verify post-migration invariants
            DatabaseIntegritySql.installV3Triggers(db)
            verifyPostMigrationInvariants(db)

            DatabaseIntegritySql.seedSchemaMetadata(db, SCHEMA_VERSION_3, MIGRATION_STATE_READY)
        }

        private fun validateLegacyInventoryStateReadOnly(db: SupportSQLiteDatabase) {
            val legacyAllocationCount = db.query("SELECT COUNT(*) FROM `stock_batch_allocation`").use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else 0L
            }
            if (legacyAllocationCount > 0L) {
                throw IllegalStateException(
                    "MIGRATION_2_3_ABORTED: Incompatible legacy stock_batch_allocation data ($legacyAllocationCount rows) " +
                        "uses allocated_cost_scaled whose integer Rupiah value and scale cannot be proven. " +
                        "Database v2 preserved intact without modification."
                )
            }

            db.query(
                "SELECT `id`, `initial_quantity`, `remaining_quantity`, `acquisition_cost_total`, `unit_cost_scaled` FROM `inventory_batch`"
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    val batchId = cursor.getString(0)
                    val initialQty = cursor.getInt(1)
                    val remainingQty = cursor.getInt(2)
                    val acquisitionCostTotal = cursor.getLong(3)
                    val unitCostScaled = cursor.getLong(4)

                    if (initialQty <= 0 || remainingQty < 0 || remainingQty > initialQty) {
                        throw IllegalStateException(
                            "MIGRATION_2_3_ABORTED: Invalid quantity on inventory_batch($batchId): " +
                                "initial=$initialQty, remaining=$remainingQty."
                        )
                    }
                    if (acquisitionCostTotal < 0L || unitCostScaled < 0L) {
                        throw IllegalStateException(
                            "MIGRATION_2_3_ABORTED: Negative cost on inventory_batch($batchId): " +
                                "acquisition_cost_total=$acquisitionCostTotal, unit_cost_scaled=$unitCostScaled."
                        )
                    }
                    if (remainingQty > 0 && remainingQty < initialQty) {
                        throw IllegalStateException(
                            "MIGRATION_2_3_ABORTED: Partially consumed inventory_batch($batchId) " +
                                "(remaining=$remainingQty < initial=$initialQty) has no provable Rupiah " +
                                "stock_batch_allocation history. Cannot safely backfill remaining_acquisition_cost_total."
                        )
                    }
                }
            }
        }

        private fun verifyPostMigrationInvariants(db: SupportSQLiteDatabase) {
            val invalidCostCount = db.query(
                """
                SELECT COUNT(*) FROM `inventory_batch`
                WHERE `remaining_acquisition_cost_total` < 0
                   OR (`remaining_quantity` = 0 AND `remaining_acquisition_cost_total` != 0)
                """.trimIndent()
            ).use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else 0L
            }
            if (invalidCostCount > 0L) {
                throw IllegalStateException(
                    "MIGRATION_2_3_ABORTED: Post-migration invariant failed for $invalidCostCount inventory_batch rows."
                )
            }
        }
    }

    /**
     * Migrasi eksplisit 3 -> 4 (T06 Stock Adjustment Core):
     * - Menambahkan `stock_adjustment.acquisition_cost_total` (INTEGER Rupiah, DEFAULT 0).
     * - Mengubah `inventory_batch` secara non-destruktif agar `purchase_line_id` nullable,
     *   menambahkan `source_stock_adjustment_id` (TEXT NULL) dengan FK `DEFERRABLE INITIALLY DEFERRED`
     *   ke `stock_adjustment(tenant_id, id)` serta unique index `(tenant_id, source_stock_adjustment_id)`.
     * - Memasang trigger v4 untuk penegakan XOR sumber batch (`purchase_line_id` XOR `source_stock_adjustment_id`)
     *   dan aturan kategori/arah/biaya `stock_adjustment`.
     * - Fail-safe: validasi read-only dijalankan sebelum DDL; bila ditemukan data v3 yang tidak valid
     *   (mis. `stock_adjustment` IN tanpa dasar biaya atau `inventory_batch` korup), migrasi dibatalkan utuh.
     */
    val MIGRATION_3_4: Migration = object : Migration(SCHEMA_VERSION_3, SCHEMA_VERSION_4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            val batchCountBefore = validateV3StateReadOnly(db)

            DatabaseIntegritySql.seedSchemaMetadata(db, SCHEMA_VERSION_4, MIGRATION_STATE_MIGRATING)

            // 1. Add acquisition_cost_total to stock_adjustment
            db.execSQL(
                "ALTER TABLE `stock_adjustment` ADD COLUMN `acquisition_cost_total` INTEGER NOT NULL DEFAULT 0"
            )

            // 2. Non-destructively rebuild inventory_batch (purchase_line_id NULL + source_stock_adjustment_id FK DEFERRED)
            db.execSQL("PRAGMA defer_foreign_keys = ON")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `inventory_batch_new` (`id` TEXT NOT NULL, `tenant_id` TEXT NOT NULL, `inventory_item_id` TEXT NOT NULL, `purchase_line_id` TEXT, `received_at` INTEGER NOT NULL, `expiry_date` INTEGER, `initial_quantity` INTEGER NOT NULL, `remaining_quantity` INTEGER NOT NULL, `unit_type` TEXT NOT NULL, `acquisition_cost_total` INTEGER NOT NULL, `unit_cost_scaled` INTEGER NOT NULL, `remaining_acquisition_cost_total` INTEGER NOT NULL DEFAULT 0, `created_at` INTEGER NOT NULL, `source_stock_adjustment_id` TEXT, PRIMARY KEY(`id`), FOREIGN KEY(`tenant_id`, `inventory_item_id`) REFERENCES `inventory_item`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`tenant_id`, `purchase_line_id`) REFERENCES `purchase_line`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`tenant_id`, `source_stock_adjustment_id`) REFERENCES `stock_adjustment`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT DEFERRABLE INITIALLY DEFERRED)"
            )
            db.execSQL(
                """
                INSERT INTO `inventory_batch_new` (
                    `id`, `tenant_id`, `inventory_item_id`, `purchase_line_id`,
                    `received_at`, `expiry_date`, `initial_quantity`, `remaining_quantity`,
                    `unit_type`, `acquisition_cost_total`, `unit_cost_scaled`,
                    `remaining_acquisition_cost_total`, `created_at`, `source_stock_adjustment_id`
                )
                SELECT
                    `id`, `tenant_id`, `inventory_item_id`, `purchase_line_id`,
                    `received_at`, `expiry_date`, `initial_quantity`, `remaining_quantity`,
                    `unit_type`, `acquisition_cost_total`, `unit_cost_scaled`,
                    `remaining_acquisition_cost_total`, `created_at`, NULL
                FROM `inventory_batch`
                """.trimIndent()
            )
            db.execSQL("DROP TABLE `inventory_batch`")
            db.execSQL("ALTER TABLE `inventory_batch_new` RENAME TO `inventory_batch`")
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_inventory_batch_tenant_id_id` ON `inventory_batch` (`tenant_id`, `id`)"
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_inventory_batch_tenant_id_purchase_line_id` ON `inventory_batch` (`tenant_id`, `purchase_line_id`)"
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_inventory_batch_tenant_id_source_stock_adjustment_id` ON `inventory_batch` (`tenant_id`, `source_stock_adjustment_id`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_inventory_batch_tenant_id_inventory_item_id_received_at` ON `inventory_batch` (`tenant_id`, `inventory_item_id`, `received_at`)"
            )

            // 3. Install v4 triggers & verify invariants + foreign keys
            DatabaseIntegritySql.installV4Triggers(db)
            verifyPostMigrationInvariants(db, batchCountBefore)

            DatabaseIntegritySql.seedSchemaMetadata(db, SCHEMA_VERSION_4, MIGRATION_STATE_READY)
        }

        private fun validateV3StateReadOnly(db: SupportSQLiteDatabase): Long {
            var batchCount = 0L
            db.query(
                """
                SELECT `id`, `purchase_line_id`, `initial_quantity`, `remaining_quantity`,
                       `acquisition_cost_total`, `unit_cost_scaled`, `remaining_acquisition_cost_total`
                FROM `inventory_batch`
                """.trimIndent()
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    batchCount++
                    val batchId = cursor.getString(0)
                    val purchaseLineId = cursor.getString(1)
                    val initialQty = cursor.getInt(2)
                    val remainingQty = cursor.getInt(3)
                    val acquisitionCost = cursor.getLong(4)
                    val unitCostScaled = cursor.getLong(5)
                    val remainingCost = cursor.getLong(6)

                    if (purchaseLineId.isNullOrBlank()) {
                        throw IllegalStateException(
                            "MIGRATION_3_4_ABORTED: v3 inventory_batch($batchId) missing purchase_line_id."
                        )
                    }
                    if (initialQty <= 0 || remainingQty < 0 || remainingQty > initialQty) {
                        throw IllegalStateException(
                            "MIGRATION_3_4_ABORTED: Invalid quantity on inventory_batch($batchId): " +
                                "initial=$initialQty, remaining=$remainingQty."
                        )
                    }
                    if (acquisitionCost < 0L || unitCostScaled < 0L || remainingCost < 0L ||
                        (remainingQty == 0 && remainingCost != 0L)
                    ) {
                        throw IllegalStateException(
                            "MIGRATION_3_4_ABORTED: Invalid cost on inventory_batch($batchId)."
                        )
                    }
                }
            }

            db.query(
                """
                SELECT `id`, `adjustment_direction`, `quantity`, `reason_category`, `reason_detail`
                FROM `stock_adjustment`
                """.trimIndent()
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    val adjId = cursor.getString(0)
                    val direction = cursor.getString(1)
                    val quantity = cursor.getInt(2)
                    val category = cursor.getString(3)
                    val reasonDetail = cursor.getString(4)

                    if (direction == "IN") {
                        throw IllegalStateException(
                            "MIGRATION_3_4_ABORTED: Existing v3 IN stock_adjustment($adjId) lacks provable acquisition cost."
                        )
                    }
                    if (direction != "OUT" || quantity <= 0 ||
                        category !in setOf("DAMAGED", "LOST", "EXPIRED", "RECORDING_ERROR", "OTHER") ||
                        reasonDetail.isNullOrBlank()
                    ) {
                        throw IllegalStateException(
                            "MIGRATION_3_4_ABORTED: Invalid existing v3 stock_adjustment($adjId)."
                        )
                    }
                }
            }
            return batchCount
        }

        private fun verifyPostMigrationInvariants(db: SupportSQLiteDatabase, expectedBatchCount: Long) {
            val batchCountAfter = db.query("SELECT COUNT(*) FROM `inventory_batch`").use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else 0L
            }
            if (batchCountAfter != expectedBatchCount) {
                throw IllegalStateException(
                    "MIGRATION_3_4_ABORTED: inventory_batch row count changed ($expectedBatchCount -> $batchCountAfter)."
                )
            }

            val invalidBatchCount = db.query(
                """
                SELECT COUNT(*) FROM `inventory_batch`
                WHERE NOT (
                    (`purchase_line_id` IS NOT NULL AND `source_stock_adjustment_id` IS NULL)
                    OR (`purchase_line_id` IS NULL AND `source_stock_adjustment_id` IS NOT NULL)
                )
                   OR `initial_quantity` <= 0
                   OR `remaining_quantity` < 0
                   OR `remaining_quantity` > `initial_quantity`
                   OR `acquisition_cost_total` < 0
                   OR `unit_cost_scaled` < 0
                   OR `remaining_acquisition_cost_total` < 0
                   OR (`remaining_quantity` = 0 AND `remaining_acquisition_cost_total` != 0)
                """.trimIndent()
            ).use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else 0L
            }
            if (invalidBatchCount > 0L) {
                throw IllegalStateException(
                    "MIGRATION_3_4_ABORTED: Post-migration batch invariant failed for $invalidBatchCount rows."
                )
            }

            val invalidAdjustmentCount = db.query(
                """
                SELECT COUNT(*) FROM `stock_adjustment`
                WHERE `adjustment_direction` NOT IN ('IN', 'OUT')
                   OR `quantity` <= 0
                   OR `reason_category` NOT IN ('DAMAGED', 'LOST', 'EXPIRED', 'RECORDING_ERROR', 'OTHER')
                   OR LENGTH(TRIM(`reason_detail`)) = 0
                   OR (`reason_category` IN ('DAMAGED', 'LOST', 'EXPIRED') AND `adjustment_direction` = 'IN')
                   OR (`adjustment_direction` = 'OUT' AND `acquisition_cost_total` != 0)
                   OR (`adjustment_direction` = 'IN' AND `acquisition_cost_total` <= 0)
                """.trimIndent()
            ).use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else 0L
            }
            if (invalidAdjustmentCount > 0L) {
                throw IllegalStateException(
                    "MIGRATION_3_4_ABORTED: Post-migration stock_adjustment invariant failed for $invalidAdjustmentCount rows."
                )
            }

            db.query("PRAGMA foreign_key_check").use { cursor ->
                if (cursor.moveToFirst()) {
                    val table = cursor.getString(0)
                    val rowId = cursor.getLong(1)
                    val parent = cursor.getString(2)
                    throw IllegalStateException(
                        "MIGRATION_3_4_ABORTED: Foreign key violation on table=$table rowid=$rowId parent=$parent."
                    )
                }
            }
        }
    }

    /**
     * Migrasi eksplisit 4 -> 5:
     * - Menambahkan tabel methanol_wash_config sesuai docs/03-DATABASE-SCHEMA.md 4.6
     *   (tanpa kolom harga jual/biaya layanan karena cuci botol selalu gratis).
     * - Memasang trigger CHECK untuk enabled (0/1), ml_per_bottle (>= 0), dan active_ml (enabled=1 -> ml_per_bottle > 0).
     * - Tidak mengubah tabel service_pricing, T06, ataupun data transaksi historis.
     */
    val MIGRATION_4_5: Migration = object : Migration(SCHEMA_VERSION_4, SCHEMA_VERSION_5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            DatabaseIntegritySql.seedSchemaMetadata(db, SCHEMA_VERSION_5, MIGRATION_STATE_MIGRATING)

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `methanol_wash_config` (
                    `id` TEXT NOT NULL,
                    `tenant_id` TEXT NOT NULL,
                    `enabled` INTEGER NOT NULL,
                    `ml_per_bottle` INTEGER NOT NULL,
                    `updated_by` TEXT,
                    `created_at` INTEGER NOT NULL,
                    `updated_at` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`tenant_id`) REFERENCES `tenant`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_methanol_wash_config_tenant_id` ON `methanol_wash_config` (`tenant_id`)"
            )

            DatabaseIntegritySql.installV5Triggers(db)

            db.query("PRAGMA foreign_key_check").use { cursor ->
                if (cursor.moveToFirst()) {
                    val table = cursor.getString(0)
                    val rowId = cursor.getLong(1)
                    val parent = cursor.getString(2)
                    throw IllegalStateException(
                        "MIGRATION_4_5_ABORTED: Foreign key violation on table=$table rowid=$rowId parent=$parent."
                    )
                }
            }

            DatabaseIntegritySql.seedSchemaMetadata(db, SCHEMA_VERSION_5, MIGRATION_STATE_READY)
        }
    }

    /**
     * Migrasi eksplisit 5 -> 6 (T07 Persistensi Snapshot Cuci Botol Metanol pada cart_line):
     * - Menambahkan 5 kolom snapshot cuci botol metanol secara non-destruktif pada tabel cart_line:
     *   methanol_wash_service_code, methanol_wash_service_name_snapshot,
     *   methanol_wash_ml_per_bottle_snapshot, methanol_wash_bottle_count_snapshot,
     *   methanol_wash_total_ml_snapshot.
     * - Memasang trigger CHECK v6 untuk memastikan konsistensi snapshot, tipe item, dan anti-nilai negatif.
     * - Tidak mengubah atau menghapus data keranjang, transaksi, katalog, ataupun stok historis.
     */
    val MIGRATION_5_6: Migration = object : Migration(SCHEMA_VERSION_5, SCHEMA_VERSION_6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            DatabaseIntegritySql.seedSchemaMetadata(db, SCHEMA_VERSION_6, MIGRATION_STATE_MIGRATING)

            val cartLineCountBefore = db.query("SELECT COUNT(*) FROM `cart_line`").use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else 0L
            }

            db.execSQL(
                "ALTER TABLE `cart_line` ADD COLUMN `methanol_wash_service_code` TEXT"
            )
            db.execSQL(
                "ALTER TABLE `cart_line` ADD COLUMN `methanol_wash_service_name_snapshot` TEXT"
            )
            db.execSQL(
                "ALTER TABLE `cart_line` ADD COLUMN `methanol_wash_ml_per_bottle_snapshot` INTEGER NOT NULL DEFAULT 0"
            )
            db.execSQL(
                "ALTER TABLE `cart_line` ADD COLUMN `methanol_wash_bottle_count_snapshot` INTEGER NOT NULL DEFAULT 0"
            )
            db.execSQL(
                "ALTER TABLE `cart_line` ADD COLUMN `methanol_wash_total_ml_snapshot` INTEGER NOT NULL DEFAULT 0"
            )

            DatabaseIntegritySql.installV6Triggers(db)

            val cartLineCountAfter = db.query("SELECT COUNT(*) FROM `cart_line`").use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else 0L
            }
            if (cartLineCountAfter != cartLineCountBefore) {
                throw IllegalStateException(
                    "MIGRATION_5_6_ABORTED: cart_line row count changed ($cartLineCountBefore -> $cartLineCountAfter)."
                )
            }

            db.query("PRAGMA foreign_key_check").use { cursor ->
                if (cursor.moveToFirst()) {
                    val table = cursor.getString(0)
                    val rowId = cursor.getLong(1)
                    val parent = cursor.getString(2)
                    throw IllegalStateException(
                        "MIGRATION_5_6_ABORTED: Foreign key violation on table=$table rowid=$rowId parent=$parent."
                    )
                }
            }

            DatabaseIntegritySql.seedSchemaMetadata(db, SCHEMA_VERSION_6, MIGRATION_STATE_READY)
        }
    }

    /**
     * Migrasi eksplisit 6 -> 7 (T15 Katalog Pusat Tertanam Premium):
     * - Menambahkan tabel `tenant_central_catalog_selection` (composite PK tenant_id + central_catalog_item_uuid,
     *   FK ke tenant(id) ON DELETE RESTRICT).
     * - Memasang trigger CHECK untuk `is_selected IN (0, 1)` dan UUID non-kosong.
     * - Memasang partial UNIQUE index `(tenant_id, central_catalog_item_id) WHERE central_catalog_item_id IS NOT NULL`
     *   pada `local_fragrance_profile` secara non-destruktif.
     * - Tidak menyalin atau menghapus data transaksi, katalog lokal, resep, maupun stok historis.
     */
    val MIGRATION_6_7: Migration = object : Migration(SCHEMA_VERSION_6, SCHEMA_VERSION_7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            val duplicateCount = db.query(
                """
                SELECT COUNT(*) FROM (
                    SELECT `tenant_id`, `central_catalog_item_id`, COUNT(*) AS c
                    FROM `local_fragrance_profile`
                    WHERE `central_catalog_item_id` IS NOT NULL
                    GROUP BY `tenant_id`, `central_catalog_item_id`
                    HAVING c > 1
                )
                """.trimIndent()
            ).use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else 0L
            }
            if (duplicateCount > 0L) {
                throw IllegalStateException(
                    "MIGRATION_6_7_ABORTED: Found $duplicateCount duplicate non-null (tenant_id, central_catalog_item_id) pairs in local_fragrance_profile."
                )
            }

            DatabaseIntegritySql.seedSchemaMetadata(db, SCHEMA_VERSION_7, MIGRATION_STATE_MIGRATING)

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `tenant_central_catalog_selection` (
                    `tenant_id` TEXT NOT NULL,
                    `central_catalog_item_uuid` TEXT NOT NULL,
                    `is_selected` INTEGER NOT NULL DEFAULT 1,
                    `selected_at` INTEGER NOT NULL,
                    `updated_at` INTEGER NOT NULL,
                    PRIMARY KEY(`tenant_id`, `central_catalog_item_uuid`),
                    FOREIGN KEY(`tenant_id`) REFERENCES `tenant`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_tenant_central_catalog_selection_tenant_id_is_selected` " +
                    "ON `tenant_central_catalog_selection` (`tenant_id`, `is_selected`)"
            )

            DatabaseIntegritySql.installV7TriggersAndIndices(db)

            db.query("PRAGMA foreign_key_check").use { cursor ->
                if (cursor.moveToFirst()) {
                    val table = cursor.getString(0)
                    val rowId = cursor.getLong(1)
                    val parent = cursor.getString(2)
                    throw IllegalStateException(
                        "MIGRATION_6_7_ABORTED: Foreign key violation on table=$table rowid=$rowId parent=$parent."
                    )
                }
            }

            DatabaseIntegritySql.seedSchemaMetadata(db, SCHEMA_VERSION_7, MIGRATION_STATE_READY)
        }
    }

    /**
     * Migrasi eksplisit 7 -> 8 (T16 Profil Pelanggan dan Member):
     * - Menambahkan tabel `customer_profile` sesuai docs/03-DATABASE-SCHEMA.md §9.1.
     * - Memasang index `UNIQUE(tenant_id, id)`, `UNIQUE(tenant_id, member_number)`,
     *   index `(tenant_id, name)`, dan partial unique index `(tenant_id, phone) WHERE phone IS NOT NULL`.
     * - Memasang trigger CHECK, immutability `member_number`/`tenant_id`, dan larangan DELETE permanen.
     * - Tidak mengubah atau menghapus transaksi, pembayaran, stok, katalog, maupun snapshot historis.
     */
    val MIGRATION_7_8: Migration = object : Migration(SCHEMA_VERSION_7, SCHEMA_VERSION_8) {
        override fun migrate(db: SupportSQLiteDatabase) {
            DatabaseIntegritySql.seedSchemaMetadata(db, SCHEMA_VERSION_8, MIGRATION_STATE_MIGRATING)

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `customer_profile` (
                    `id` TEXT NOT NULL,
                    `tenant_id` TEXT NOT NULL,
                    `member_number` TEXT NOT NULL,
                    `name` TEXT NOT NULL,
                    `phone` TEXT,
                    `address` TEXT,
                    `whatsapp_marketing_consent` INTEGER NOT NULL DEFAULT 0,
                    `is_active` INTEGER NOT NULL DEFAULT 1,
                    `merged_into_customer_id` TEXT,
                    `created_at` INTEGER NOT NULL,
                    `updated_at` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`tenant_id`) REFERENCES `tenant`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_customer_profile_tenant_id_id` " +
                    "ON `customer_profile` (`tenant_id`, `id`)"
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_customer_profile_tenant_id_member_number` " +
                    "ON `customer_profile` (`tenant_id`, `member_number`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_customer_profile_tenant_id_name` " +
                    "ON `customer_profile` (`tenant_id`, `name`)"
            )

            DatabaseIntegritySql.installV8TriggersAndIndices(db)

            db.query("PRAGMA foreign_key_check").use { cursor ->
                if (cursor.moveToFirst()) {
                    val table = cursor.getString(0)
                    val rowId = cursor.getLong(1)
                    val parent = cursor.getString(2)
                    throw IllegalStateException(
                        "MIGRATION_7_8_ABORTED: Foreign key violation on table=$table rowid=$rowId parent=$parent."
                    )
                }
            }

            DatabaseIntegritySql.seedSchemaMetadata(db, SCHEMA_VERSION_8, MIGRATION_STATE_READY)
        }
    }

    /**
     * Migrasi eksplisit 8 -> 9 (T17 Promotion Engine, Poin Loyalitas, dan Program BISI):
     * - Menambahkan tabel `promotion_rule`, `promotion_application`, `loyalty_config`,
     *   `loyalty_point_ledger`, `loyalty_visit`, dan `loyalty_reward_ledger`.
     * - Memasang index tenant-scoped, unique idempotency constraint, dan trigger append-only.
     * - Tidak mengubah/menghapus transaksi, diskon T08, refund T11, atau profil pelanggan T16.
     */
    val MIGRATION_8_9: Migration = object : Migration(SCHEMA_VERSION_8, SCHEMA_VERSION_9) {
        override fun migrate(db: SupportSQLiteDatabase) {
            DatabaseIntegritySql.seedSchemaMetadata(db, SCHEMA_VERSION_9, MIGRATION_STATE_MIGRATING)

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `promotion_rule` (
                    `id` TEXT NOT NULL,
                    `tenant_id` TEXT NOT NULL,
                    `name` TEXT NOT NULL,
                    `promotion_type` TEXT NOT NULL,
                    `conditions_json` TEXT NOT NULL,
                    `benefit_json` TEXT NOT NULL,
                    `priority` INTEGER NOT NULL DEFAULT 0,
                    `stacking_policy` TEXT NOT NULL DEFAULT 'NON_STACKABLE',
                    `quota` INTEGER,
                    `starts_at` INTEGER NOT NULL,
                    `ends_at` INTEGER,
                    `is_active` INTEGER NOT NULL DEFAULT 1,
                    `created_by` TEXT NOT NULL,
                    `created_at` INTEGER NOT NULL,
                    `updated_at` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`tenant_id`) REFERENCES `tenant`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`tenant_id`, `created_by`) REFERENCES `app_user`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_promotion_rule_tenant_id_id` ON `promotion_rule` (`tenant_id`, `id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_promotion_rule_tenant_id_is_active_starts_at` ON `promotion_rule` (`tenant_id`, `is_active`, `starts_at`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_promotion_rule_tenant_id_created_by` ON `promotion_rule` (`tenant_id`, `created_by`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `promotion_application` (
                    `id` TEXT NOT NULL,
                    `tenant_id` TEXT NOT NULL,
                    `transaction_id` TEXT NOT NULL,
                    `promotion_rule_id` TEXT,
                    `promotion_name_snapshot` TEXT NOT NULL,
                    `type_snapshot` TEXT NOT NULL,
                    `conditions_snapshot` TEXT NOT NULL,
                    `benefit_snapshot` TEXT NOT NULL,
                    `actual_discount` INTEGER NOT NULL DEFAULT 0,
                    `reward_reference` TEXT,
                    `customer_id` TEXT,
                    `created_at` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`tenant_id`, `transaction_id`) REFERENCES `sale_transaction`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`tenant_id`, `promotion_rule_id`) REFERENCES `promotion_rule`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_promotion_application_tenant_id_id` ON `promotion_application` (`tenant_id`, `id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_promotion_application_tenant_id_transaction_id` ON `promotion_application` (`tenant_id`, `transaction_id`)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_promotion_application_tenant_id_transaction_id_promotion_rule_id` ON `promotion_application` (`tenant_id`, `transaction_id`, `promotion_rule_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_promotion_application_tenant_id_promotion_rule_id_customer_id` ON `promotion_application` (`tenant_id`, `promotion_rule_id`, `customer_id`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `loyalty_config` (
                    `tenant_id` TEXT NOT NULL,
                    `points_enabled` INTEGER NOT NULL DEFAULT 0,
                    `earn_spend_unit_rupiah` INTEGER NOT NULL DEFAULT 10000,
                    `points_per_spend_unit` INTEGER NOT NULL DEFAULT 1,
                    `redeem_point_value_rupiah` INTEGER NOT NULL DEFAULT 0,
                    `reward_catalog_label` TEXT,
                    `reward_points_cost` INTEGER NOT NULL DEFAULT 0,
                    `point_expiry_days` INTEGER,
                    `bisi_enabled` INTEGER NOT NULL DEFAULT 1,
                    `bisi_required_visits` INTEGER NOT NULL DEFAULT 10,
                    `bisi_reward_label` TEXT NOT NULL DEFAULT 'Gratis 1x Refill (BISI)',
                    `updated_by` TEXT,
                    `updated_at` INTEGER NOT NULL,
                    PRIMARY KEY(`tenant_id`),
                    FOREIGN KEY(`tenant_id`) REFERENCES `tenant`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `loyalty_point_ledger` (
                    `id` TEXT NOT NULL,
                    `tenant_id` TEXT NOT NULL,
                    `customer_id` TEXT NOT NULL,
                    `transaction_id` TEXT,
                    `movement_type` TEXT NOT NULL,
                    `points_delta` INTEGER NOT NULL,
                    `reason` TEXT NOT NULL,
                    `actor_user_id` TEXT NOT NULL,
                    `occurred_at` INTEGER NOT NULL,
                    `expires_at` INTEGER,
                    `idempotency_key` TEXT NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`tenant_id`, `customer_id`) REFERENCES `customer_profile`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`tenant_id`, `transaction_id`) REFERENCES `sale_transaction`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`tenant_id`, `actor_user_id`) REFERENCES `app_user`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_loyalty_point_ledger_tenant_id_id` ON `loyalty_point_ledger` (`tenant_id`, `id`)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_loyalty_point_ledger_tenant_id_idempotency_key` ON `loyalty_point_ledger` (`tenant_id`, `idempotency_key`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_loyalty_point_ledger_tenant_id_customer_id_occurred_at` ON `loyalty_point_ledger` (`tenant_id`, `customer_id`, `occurred_at`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_loyalty_point_ledger_tenant_id_transaction_id` ON `loyalty_point_ledger` (`tenant_id`, `transaction_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_loyalty_point_ledger_tenant_id_actor_user_id` ON `loyalty_point_ledger` (`tenant_id`, `actor_user_id`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `loyalty_visit` (
                    `id` TEXT NOT NULL,
                    `tenant_id` TEXT NOT NULL,
                    `customer_id` TEXT NOT NULL,
                    `transaction_id` TEXT NOT NULL,
                    `visit_status` TEXT NOT NULL,
                    `created_at` INTEGER NOT NULL,
                    `reversed_at` INTEGER,
                    `reversal_refund_id` TEXT,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`tenant_id`, `customer_id`) REFERENCES `customer_profile`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`tenant_id`, `transaction_id`) REFERENCES `sale_transaction`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_loyalty_visit_tenant_id_id` ON `loyalty_visit` (`tenant_id`, `id`)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_loyalty_visit_tenant_id_transaction_id` ON `loyalty_visit` (`tenant_id`, `transaction_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_loyalty_visit_tenant_id_customer_id_visit_status` ON `loyalty_visit` (`tenant_id`, `customer_id`, `visit_status`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `loyalty_reward_ledger` (
                    `id` TEXT NOT NULL,
                    `tenant_id` TEXT NOT NULL,
                    `customer_id` TEXT NOT NULL,
                    `program_code` TEXT NOT NULL DEFAULT 'BISI',
                    `reward_type` TEXT NOT NULL,
                    `reward_delta` INTEGER NOT NULL,
                    `reward_label_snapshot` TEXT NOT NULL,
                    `source_transaction_id` TEXT,
                    `source_refund_id` TEXT,
                    `cycle_number` INTEGER,
                    `reason` TEXT NOT NULL,
                    `actor_user_id` TEXT NOT NULL,
                    `occurred_at` INTEGER NOT NULL,
                    `idempotency_key` TEXT NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`tenant_id`, `customer_id`) REFERENCES `customer_profile`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`tenant_id`, `source_transaction_id`) REFERENCES `sale_transaction`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`tenant_id`, `actor_user_id`) REFERENCES `app_user`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_loyalty_reward_ledger_tenant_id_id` ON `loyalty_reward_ledger` (`tenant_id`, `id`)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_loyalty_reward_ledger_tenant_id_idempotency_key` ON `loyalty_reward_ledger` (`tenant_id`, `idempotency_key`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_loyalty_reward_ledger_tenant_id_customer_id_program_code_occurred_at` ON `loyalty_reward_ledger` (`tenant_id`, `customer_id`, `program_code`, `occurred_at`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_loyalty_reward_ledger_tenant_id_source_transaction_id` ON `loyalty_reward_ledger` (`tenant_id`, `source_transaction_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_loyalty_reward_ledger_tenant_id_actor_user_id` ON `loyalty_reward_ledger` (`tenant_id`, `actor_user_id`)")

            DatabaseIntegritySql.installV9Triggers(db)

            db.query("PRAGMA foreign_key_check").use { cursor ->
                if (cursor.moveToFirst()) {
                    val table = cursor.getString(0)
                    val rowId = cursor.getLong(1)
                    val parent = cursor.getString(2)
                    throw IllegalStateException(
                        "MIGRATION_8_9_ABORTED: Foreign key violation on table=$table rowid=$rowId parent=$parent."
                    )
                }
            }

            DatabaseIntegritySql.seedSchemaMetadata(db, SCHEMA_VERSION_9, MIGRATION_STATE_READY)
        }
    }

    /**
     * Migrasi eksplisit 9 -> 10 (Revisi T17 BISI Volume Limit & Snapshot Ledger):
     * - Menambahkan `loyalty_config.bisi_max_free_refill_ml` (INTEGER NULL, default NULL; tidak mengisi default angka).
     * - Menambahkan snapshot batas volume & alokasi ml gratis/berbayar pada `loyalty_reward_ledger`.
     * - Memasang trigger CHECK untuk memastikan nilai non-null `bisi_max_free_refill_ml` > 0.
     */
    val MIGRATION_9_10: Migration = object : Migration(SCHEMA_VERSION_9, SCHEMA_VERSION_10) {
        override fun migrate(db: SupportSQLiteDatabase) {
            DatabaseIntegritySql.seedSchemaMetadata(db, SCHEMA_VERSION_10, MIGRATION_STATE_MIGRATING)

            db.execSQL(
                "ALTER TABLE `loyalty_config` ADD COLUMN `bisi_max_free_refill_ml` INTEGER"
            )
            db.execSQL(
                "ALTER TABLE `loyalty_reward_ledger` ADD COLUMN `bisi_max_free_refill_ml_snapshot` INTEGER"
            )
            db.execSQL(
                "ALTER TABLE `loyalty_reward_ledger` ADD COLUMN `free_refill_ml_snapshot` INTEGER"
            )
            db.execSQL(
                "ALTER TABLE `loyalty_reward_ledger` ADD COLUMN `total_refill_ml_snapshot` INTEGER"
            )
            db.execSQL(
                "ALTER TABLE `loyalty_reward_ledger` ADD COLUMN `paid_excess_ml_snapshot` INTEGER"
            )

            DatabaseIntegritySql.installV10Triggers(db)

            db.query("PRAGMA foreign_key_check").use { cursor ->
                if (cursor.moveToFirst()) {
                    val table = cursor.getString(0)
                    val rowId = cursor.getLong(1)
                    val parent = cursor.getString(2)
                    throw IllegalStateException(
                        "MIGRATION_9_10_ABORTED: Foreign key violation on table=$table rowid=$rowId parent=$parent."
                    )
                }
            }

            DatabaseIntegritySql.seedSchemaMetadata(db, SCHEMA_VERSION_10, MIGRATION_STATE_READY)
        }
    }

    /**
     * Migrasi eksplisit 10 -> 11 (T18 Stock Opname & Non-Sale Stock Out):
     * - Menambahkan tabel `stock_opname`, `stock_opname_line`, dan `non_sale_stock_out`
     *   persis sesuai docs/03-DATABASE-SCHEMA.md 6.8 & 6.9 dengan composite foreign key tenant-scoped.
     * - Memasang trigger CHECK, immutability, dan append-only untuk T18.
     * - Non-destructive: tidak mengubah atau menghapus data historis T01-T17.
     */
    val MIGRATION_10_11: Migration = object : Migration(SCHEMA_VERSION_10, SCHEMA_VERSION_11) {
        override fun migrate(db: SupportSQLiteDatabase) {
            DatabaseIntegritySql.seedSchemaMetadata(db, SCHEMA_VERSION_11, MIGRATION_STATE_MIGRATING)

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `stock_opname` (
                    `id` TEXT NOT NULL,
                    `tenant_id` TEXT NOT NULL,
                    `started_at` INTEGER NOT NULL,
                    `completed_at` INTEGER,
                    `status` TEXT NOT NULL,
                    `created_by` TEXT NOT NULL,
                    `approved_by` TEXT,
                    `approved_at` INTEGER,
                    `reason` TEXT NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`tenant_id`) REFERENCES `tenant`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`tenant_id`, `created_by`) REFERENCES `app_user`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`tenant_id`, `approved_by`) REFERENCES `app_user`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_stock_opname_tenant_id_id` ON `stock_opname` (`tenant_id`, `id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_opname_tenant_id_status_started_at` ON `stock_opname` (`tenant_id`, `status`, `started_at`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_opname_tenant_id_created_by` ON `stock_opname` (`tenant_id`, `created_by`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_opname_tenant_id_approved_by` ON `stock_opname` (`tenant_id`, `approved_by`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `stock_opname_line` (
                    `id` TEXT NOT NULL,
                    `tenant_id` TEXT NOT NULL,
                    `stock_opname_id` TEXT NOT NULL,
                    `inventory_item_id` TEXT NOT NULL,
                    `system_quantity_snapshot` INTEGER NOT NULL,
                    `physical_quantity` INTEGER,
                    `variance` INTEGER,
                    `reconciled_quantity` INTEGER,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`tenant_id`, `stock_opname_id`) REFERENCES `stock_opname`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`tenant_id`, `inventory_item_id`) REFERENCES `inventory_item`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_stock_opname_line_tenant_id_id` ON `stock_opname_line` (`tenant_id`, `id`)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_stock_opname_line_tenant_id_stock_opname_id_inventory_item_id` ON `stock_opname_line` (`tenant_id`, `stock_opname_id`, `inventory_item_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_opname_line_tenant_id_inventory_item_id` ON `stock_opname_line` (`tenant_id`, `inventory_item_id`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `non_sale_stock_out` (
                    `id` TEXT NOT NULL,
                    `tenant_id` TEXT NOT NULL,
                    `inventory_item_id` TEXT NOT NULL,
                    `quantity` INTEGER NOT NULL,
                    `reason_category` TEXT NOT NULL,
                    `reason_detail` TEXT NOT NULL,
                    `requested_by` TEXT NOT NULL,
                    `approved_by` TEXT,
                    `approved_at` INTEGER,
                    `ledger_id` TEXT,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`tenant_id`, `inventory_item_id`) REFERENCES `inventory_item`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`tenant_id`, `requested_by`) REFERENCES `app_user`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`tenant_id`, `approved_by`) REFERENCES `app_user`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`tenant_id`, `ledger_id`) REFERENCES `inventory_ledger`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_non_sale_stock_out_tenant_id_id` ON `non_sale_stock_out` (`tenant_id`, `id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_non_sale_stock_out_tenant_id_inventory_item_id` ON `non_sale_stock_out` (`tenant_id`, `inventory_item_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_non_sale_stock_out_tenant_id_requested_by` ON `non_sale_stock_out` (`tenant_id`, `requested_by`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_non_sale_stock_out_tenant_id_approved_by` ON `non_sale_stock_out` (`tenant_id`, `approved_by`)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_non_sale_stock_out_tenant_id_ledger_id` ON `non_sale_stock_out` (`tenant_id`, `ledger_id`)")

            DatabaseIntegritySql.installV11Triggers(db)

            db.query("PRAGMA foreign_key_check").use { cursor ->
                if (cursor.moveToFirst()) {
                    val table = cursor.getString(0)
                    val rowId = cursor.getLong(1)
                    val parent = cursor.getString(2)
                    throw IllegalStateException(
                        "MIGRATION_10_11_ABORTED: Foreign key violation on table=$table rowid=$rowId parent=$parent."
                    )
                }
            }

            DatabaseIntegritySql.seedSchemaMetadata(db, SCHEMA_VERSION_11, MIGRATION_STATE_READY)
        }
    }

    /**
     * Migrasi eksplisit 11 -> 12 (skema historis v12 — commit e248e88e / parent e94d42f9^,
     * identityHash 9b215d51b9c2f058738bd7cc7a1fa7e3):
     * - Menambahkan `customer_fragrance_preference` (`preference_text`), `customer_segment`,
     *   `customer_segment_member`, `customer_import_job`, dan `customer_import_row` historis.
     * - Perubahan revisi CRM T19 diterapkan secara non-destruktif pada MIGRATION_12_13
     *   agar schema historis `12.json` tetap identik dan jalur migrasi berurutan.
     */
    val MIGRATION_11_12: Migration = object : Migration(SCHEMA_VERSION_11, SCHEMA_VERSION_12) {
        override fun migrate(db: SupportSQLiteDatabase) {
            DatabaseIntegritySql.seedSchemaMetadata(db, SCHEMA_VERSION_12, MIGRATION_STATE_MIGRATING)

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `customer_fragrance_preference` (
                    `id` TEXT NOT NULL,
                    `tenant_id` TEXT NOT NULL,
                    `customer_id` TEXT NOT NULL,
                    `product_id` TEXT,
                    `preference_text` TEXT,
                    `preference_type` TEXT NOT NULL,
                    `created_at` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`tenant_id`) REFERENCES `tenant`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`tenant_id`, `customer_id`) REFERENCES `customer_profile`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`tenant_id`, `product_id`) REFERENCES `product_catalog`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_customer_fragrance_preference_tenant_id_id` ON `customer_fragrance_preference` (`tenant_id`, `id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_fragrance_preference_tenant_id_customer_id_created_at` ON `customer_fragrance_preference` (`tenant_id`, `customer_id`, `created_at`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_fragrance_preference_tenant_id_product_id` ON `customer_fragrance_preference` (`tenant_id`, `product_id`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `customer_segment` (
                    `id` TEXT NOT NULL,
                    `tenant_id` TEXT NOT NULL,
                    `segment_name` TEXT NOT NULL,
                    `description` TEXT,
                    `is_active` INTEGER NOT NULL DEFAULT 1,
                    `created_at` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`tenant_id`) REFERENCES `tenant`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_customer_segment_tenant_id_id` ON `customer_segment` (`tenant_id`, `id`)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_customer_segment_tenant_id_segment_name` ON `customer_segment` (`tenant_id`, `segment_name`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `customer_segment_member` (
                    `id` TEXT NOT NULL,
                    `tenant_id` TEXT NOT NULL,
                    `segment_id` TEXT NOT NULL,
                    `customer_id` TEXT NOT NULL,
                    `created_at` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`tenant_id`, `segment_id`) REFERENCES `customer_segment`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`tenant_id`, `customer_id`) REFERENCES `customer_profile`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_customer_segment_member_tenant_id_id` ON `customer_segment_member` (`tenant_id`, `id`)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_customer_segment_member_tenant_id_segment_id_customer_id` ON `customer_segment_member` (`tenant_id`, `segment_id`, `customer_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_segment_member_tenant_id_customer_id` ON `customer_segment_member` (`tenant_id`, `customer_id`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `customer_import_job` (
                    `id` TEXT NOT NULL,
                    `tenant_id` TEXT NOT NULL,
                    `file_fingerprint` TEXT NOT NULL,
                    `file_name` TEXT NOT NULL,
                    `file_format` TEXT NOT NULL,
                    `column_mapping_json` TEXT NOT NULL,
                    `status` TEXT NOT NULL,
                    `total_rows` INTEGER NOT NULL,
                    `imported_count` INTEGER NOT NULL,
                    `skipped_count` INTEGER NOT NULL,
                    `failed_count` INTEGER NOT NULL,
                    `created_by` TEXT NOT NULL,
                    `created_at` INTEGER NOT NULL,
                    `updated_at` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`tenant_id`) REFERENCES `tenant`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`tenant_id`, `created_by`) REFERENCES `app_user`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_customer_import_job_tenant_id_id` ON `customer_import_job` (`tenant_id`, `id`)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_customer_import_job_tenant_id_file_fingerprint` ON `customer_import_job` (`tenant_id`, `file_fingerprint`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_import_job_tenant_id_created_by` ON `customer_import_job` (`tenant_id`, `created_by`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_import_job_tenant_id_created_at` ON `customer_import_job` (`tenant_id`, `created_at`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `customer_import_row` (
                    `id` TEXT NOT NULL,
                    `tenant_id` TEXT NOT NULL,
                    `job_id` TEXT NOT NULL,
                    `row_number` INTEGER NOT NULL,
                    `row_state` TEXT NOT NULL,
                    `raw_name` TEXT,
                    `raw_phone` TEXT,
                    `raw_address` TEXT,
                    `failure_reason` TEXT,
                    `created_customer_id` TEXT,
                    `attempt_count` INTEGER NOT NULL DEFAULT 1,
                    `updated_at` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`tenant_id`, `job_id`) REFERENCES `customer_import_job`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`tenant_id`, `created_customer_id`) REFERENCES `customer_profile`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_customer_import_row_tenant_id_id` ON `customer_import_row` (`tenant_id`, `id`)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_customer_import_row_tenant_id_job_id_row_number` ON `customer_import_row` (`tenant_id`, `job_id`, `row_number`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_import_row_tenant_id_job_id_row_state` ON `customer_import_row` (`tenant_id`, `job_id`, `row_state`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_import_row_tenant_id_created_customer_id` ON `customer_import_row` (`tenant_id`, `created_customer_id`)")

            DatabaseIntegritySql.installV12LegacyTriggers(db)

            db.query("PRAGMA foreign_key_check").use { cursor ->
                if (cursor.moveToFirst()) {
                    val table = cursor.getString(0)
                    val rowId = cursor.getLong(1)
                    val parent = cursor.getString(2)
                    throw IllegalStateException(
                        "MIGRATION_11_12_ABORTED: Foreign key violation on table=$table rowid=$rowId parent=$parent."
                    )
                }
            }

            DatabaseIntegritySql.seedSchemaMetadata(db, SCHEMA_VERSION_12, MIGRATION_STATE_READY)
        }
    }

    /**
     * Migrasi eksplisit 12 -> 13 (Revisi CRM T19 + T21 Perfume Blend Assistant):
     * - Meningkatkan secara non-destruktif 5 tabel T19 dari schema historis v12
     *   (identityHash 9b215d51b9c2f058738bd7cc7a1fa7e3) ke kontrak schema v13
     *   (`13.json`, identityHash c7c3227b948d1feeba775e761f94ecf1) tanpa mengubah `13.json`.
     * - Tetap aman untuk database dev v12 yang sudah terlanjur menggunakan kontrak T19 revisi
     *   (commit e94d42f9).
     * - Menambahkan tabel `perfume_blend_formula`, `perfume_blend_formula_version`,
     *   dan `perfume_blend_formula_component` yang terisolasi penuh dari tabel POS.
     * - Memasang trigger CHECK, monotonic version counter, append-only version & component,
     *   serta larangan DELETE permanen.
     */
    val MIGRATION_12_13: Migration = object : Migration(SCHEMA_VERSION_12, SCHEMA_VERSION_13) {
        override fun migrate(db: SupportSQLiteDatabase) {
            DatabaseIntegritySql.seedSchemaMetadata(db, SCHEMA_VERSION_13, MIGRATION_STATE_MIGRATING)

            upgradeHistoricalV12CrmIfNeeded(db)

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `perfume_blend_formula` (
                    `id` TEXT NOT NULL,
                    `tenant_id` TEXT NOT NULL,
                    `customer_id` TEXT NOT NULL,
                    `formula_name` TEXT NOT NULL,
                    `status` TEXT NOT NULL DEFAULT 'ACTIVE',
                    `latest_version_number` INTEGER NOT NULL,
                    `created_by` TEXT NOT NULL,
                    `updated_by` TEXT NOT NULL,
                    `created_at` INTEGER NOT NULL,
                    `updated_at` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`tenant_id`) REFERENCES `tenant`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`tenant_id`, `customer_id`) REFERENCES `customer_profile`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`tenant_id`, `created_by`) REFERENCES `app_user`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`tenant_id`, `updated_by`) REFERENCES `app_user`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_perfume_blend_formula_tenant_id_id` ON `perfume_blend_formula` (`tenant_id`, `id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_perfume_blend_formula_tenant_id_customer_id_updated_at` ON `perfume_blend_formula` (`tenant_id`, `customer_id`, `updated_at`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_perfume_blend_formula_tenant_id_created_by` ON `perfume_blend_formula` (`tenant_id`, `created_by`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_perfume_blend_formula_tenant_id_updated_by` ON `perfume_blend_formula` (`tenant_id`, `updated_by`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `perfume_blend_formula_version` (
                    `id` TEXT NOT NULL,
                    `tenant_id` TEXT NOT NULL,
                    `formula_id` TEXT NOT NULL,
                    `version_number` INTEGER NOT NULL,
                    `formula_name_snapshot` TEXT NOT NULL,
                    `target_total_ml` INTEGER,
                    `test_notes` TEXT,
                    `experiment_disclaimer_snapshot` TEXT NOT NULL,
                    `idempotency_key` TEXT NOT NULL,
                    `created_by` TEXT NOT NULL,
                    `created_at` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`tenant_id`, `formula_id`) REFERENCES `perfume_blend_formula`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`tenant_id`, `created_by`) REFERENCES `app_user`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_perfume_blend_formula_version_tenant_id_id` ON `perfume_blend_formula_version` (`tenant_id`, `id`)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_perfume_blend_formula_version_tenant_id_formula_id_version_number` ON `perfume_blend_formula_version` (`tenant_id`, `formula_id`, `version_number`)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_perfume_blend_formula_version_tenant_id_idempotency_key` ON `perfume_blend_formula_version` (`tenant_id`, `idempotency_key`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_perfume_blend_formula_version_tenant_id_created_by` ON `perfume_blend_formula_version` (`tenant_id`, `created_by`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `perfume_blend_formula_component` (
                    `id` TEXT NOT NULL,
                    `tenant_id` TEXT NOT NULL,
                    `formula_version_id` TEXT NOT NULL,
                    `component_order` INTEGER NOT NULL,
                    `source_type` TEXT NOT NULL,
                    `product_id` TEXT,
                    `central_catalog_item_id` TEXT,
                    `aroma_name_snapshot` TEXT NOT NULL,
                    `brand_snapshot` TEXT,
                    `fragrance_family_snapshot` TEXT,
                    `top_notes_snapshot` TEXT,
                    `middle_notes_snapshot` TEXT,
                    `base_notes_snapshot` TEXT,
                    `overall_notes_snapshot` TEXT,
                    `percentage` INTEGER NOT NULL,
                    `calculated_ml` INTEGER,
                    `created_at` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`tenant_id`, `formula_version_id`) REFERENCES `perfume_blend_formula_version`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`tenant_id`, `product_id`) REFERENCES `product_catalog`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_perfume_blend_formula_component_tenant_id_id` ON `perfume_blend_formula_component` (`tenant_id`, `id`)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_perfume_blend_formula_component_tenant_id_formula_version_id_component_order` ON `perfume_blend_formula_component` (`tenant_id`, `formula_version_id`, `component_order`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_perfume_blend_formula_component_tenant_id_product_id` ON `perfume_blend_formula_component` (`tenant_id`, `product_id`)")

            DatabaseIntegritySql.installV13Triggers(db)

            db.query("PRAGMA foreign_key_check").use { cursor ->
                if (cursor.moveToFirst()) {
                    val table = cursor.getString(0)
                    val rowId = cursor.getLong(1)
                    val parent = cursor.getString(2)
                    throw IllegalStateException(
                        "MIGRATION_12_13_ABORTED: Foreign key violation on table=$table rowid=$rowId parent=$parent."
                    )
                }
            }

            DatabaseIntegritySql.seedSchemaMetadata(db, SCHEMA_VERSION_13, MIGRATION_STATE_READY)
        }
    }

    /**
     * Migrasi eksplisit 13 -> 14 (T22 Essential Oil Assistant):
     * - Menambahkan tabel `essential_oil_ingredient`, `essential_oil_safety_reference`,
     *   `essential_oil_formula`, `essential_oil_formula_version`, dan `essential_oil_formula_component`
     *   yang terisolasi penuh dari tabel POS (`refill_recipe`, `recipe_component`, `cart`,
     *   `sale_transaction`, `inventory_batch`, `inventory_ledger`).
     * - Memasang trigger CHECK, larangan IFF sebagai sumber keselamatan essential oil,
     *   monotonic version counter, append-only version & component, aturan LAYERING NULL metrics,
     *   serta larangan DELETE permanen.
     * - Non-destructive: tidak mengubah atau menghapus data historis T01-T21.
     */
    val MIGRATION_13_14: Migration = object : Migration(SCHEMA_VERSION_13, CURRENT_SCHEMA_VERSION) {
        override fun migrate(db: SupportSQLiteDatabase) {
            DatabaseIntegritySql.seedSchemaMetadata(db, CURRENT_SCHEMA_VERSION, MIGRATION_STATE_MIGRATING)

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `essential_oil_ingredient` (
                    `id` TEXT NOT NULL,
                    `tenant_id` TEXT NOT NULL,
                    `common_name` TEXT NOT NULL,
                    `botanical_name` TEXT,
                    `inci_name` TEXT,
                    `synonyms` TEXT,
                    `origin_info` TEXT,
                    `plant_part` TEXT,
                    `extraction_method` TEXT,
                    `aroma_character` TEXT,
                    `supplier_name` TEXT,
                    `brand_name` TEXT,
                    `ingredient_notes` TEXT,
                    `status` TEXT NOT NULL DEFAULT 'ACTIVE',
                    `created_by` TEXT NOT NULL,
                    `updated_by` TEXT NOT NULL,
                    `created_at` INTEGER NOT NULL,
                    `updated_at` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`tenant_id`) REFERENCES `tenant`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`tenant_id`, `created_by`) REFERENCES `app_user`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`tenant_id`, `updated_by`) REFERENCES `app_user`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_essential_oil_ingredient_tenant_id_id` ON `essential_oil_ingredient` (`tenant_id`, `id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_essential_oil_ingredient_tenant_id_common_name` ON `essential_oil_ingredient` (`tenant_id`, `common_name`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_essential_oil_ingredient_tenant_id_status_common_name` ON `essential_oil_ingredient` (`tenant_id`, `status`, `common_name`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_essential_oil_ingredient_tenant_id_created_by` ON `essential_oil_ingredient` (`tenant_id`, `created_by`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_essential_oil_ingredient_tenant_id_updated_by` ON `essential_oil_ingredient` (`tenant_id`, `updated_by`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `essential_oil_safety_reference` (
                    `id` TEXT NOT NULL,
                    `tenant_id` TEXT NOT NULL,
                    `ingredient_id` TEXT NOT NULL,
                    `source_type` TEXT NOT NULL,
                    `publisher_name` TEXT NOT NULL,
                    `document_title` TEXT NOT NULL,
                    `document_version` TEXT,
                    `published_at` INTEGER,
                    `reviewed_at` INTEGER,
                    `reference_locator` TEXT,
                    `source_url` TEXT,
                    `review_status` TEXT NOT NULL,
                    `review_notes` TEXT,
                    `created_by` TEXT NOT NULL,
                    `created_at` INTEGER NOT NULL,
                    `updated_at` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`tenant_id`, `ingredient_id`) REFERENCES `essential_oil_ingredient`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`tenant_id`, `created_by`) REFERENCES `app_user`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_essential_oil_safety_reference_tenant_id_id` ON `essential_oil_safety_reference` (`tenant_id`, `id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_essential_oil_safety_reference_tenant_id_ingredient_id_review_status` ON `essential_oil_safety_reference` (`tenant_id`, `ingredient_id`, `review_status`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_essential_oil_safety_reference_tenant_id_created_by` ON `essential_oil_safety_reference` (`tenant_id`, `created_by`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `essential_oil_formula` (
                    `id` TEXT NOT NULL,
                    `tenant_id` TEXT NOT NULL,
                    `formula_name` TEXT NOT NULL,
                    `formula_type` TEXT NOT NULL,
                    `intended_purpose` TEXT,
                    `exposure_context` TEXT NOT NULL,
                    `status` TEXT NOT NULL DEFAULT 'ACTIVE',
                    `latest_version_number` INTEGER NOT NULL,
                    `created_by` TEXT NOT NULL,
                    `updated_by` TEXT NOT NULL,
                    `created_at` INTEGER NOT NULL,
                    `updated_at` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`tenant_id`) REFERENCES `tenant`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`tenant_id`, `created_by`) REFERENCES `app_user`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`tenant_id`, `updated_by`) REFERENCES `app_user`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_essential_oil_formula_tenant_id_id` ON `essential_oil_formula` (`tenant_id`, `id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_essential_oil_formula_tenant_id_status_updated_at` ON `essential_oil_formula` (`tenant_id`, `status`, `updated_at`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_essential_oil_formula_tenant_id_created_by` ON `essential_oil_formula` (`tenant_id`, `created_by`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_essential_oil_formula_tenant_id_updated_by` ON `essential_oil_formula` (`tenant_id`, `updated_by`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `essential_oil_formula_version` (
                    `id` TEXT NOT NULL,
                    `tenant_id` TEXT NOT NULL,
                    `formula_id` TEXT NOT NULL,
                    `version_number` INTEGER NOT NULL,
                    `formula_name_snapshot` TEXT NOT NULL,
                    `formula_type_snapshot` TEXT NOT NULL,
                    `intended_purpose_snapshot` TEXT,
                    `exposure_context_snapshot` TEXT NOT NULL,
                    `target_total_ml` INTEGER,
                    `formula_notes` TEXT,
                    `test_notes` TEXT,
                    `safety_notice_snapshot` TEXT NOT NULL,
                    `idempotency_key` TEXT NOT NULL,
                    `created_by` TEXT NOT NULL,
                    `created_at` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`tenant_id`, `formula_id`) REFERENCES `essential_oil_formula`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`tenant_id`, `created_by`) REFERENCES `app_user`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_essential_oil_formula_version_tenant_id_id` ON `essential_oil_formula_version` (`tenant_id`, `id`)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_essential_oil_formula_version_tenant_id_formula_id_version_number` ON `essential_oil_formula_version` (`tenant_id`, `formula_id`, `version_number`)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_essential_oil_formula_version_tenant_id_idempotency_key` ON `essential_oil_formula_version` (`tenant_id`, `idempotency_key`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_essential_oil_formula_version_tenant_id_created_by` ON `essential_oil_formula_version` (`tenant_id`, `created_by`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `essential_oil_formula_component` (
                    `id` TEXT NOT NULL,
                    `tenant_id` TEXT NOT NULL,
                    `formula_version_id` TEXT NOT NULL,
                    `ingredient_id` TEXT NOT NULL,
                    `component_order` INTEGER NOT NULL,
                    `common_name_snapshot` TEXT NOT NULL,
                    `botanical_name_snapshot` TEXT,
                    `inci_name_snapshot` TEXT,
                    `origin_info_snapshot` TEXT,
                    `plant_part_snapshot` TEXT,
                    `extraction_method_snapshot` TEXT,
                    `aroma_character_snapshot` TEXT,
                    `percentage` INTEGER,
                    `calculated_volume_ml` INTEGER,
                    `safety_status_snapshot` TEXT NOT NULL,
                    `safety_reference_snapshot` TEXT,
                    `created_at` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`tenant_id`, `formula_version_id`) REFERENCES `essential_oil_formula_version`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`tenant_id`, `ingredient_id`) REFERENCES `essential_oil_ingredient`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_essential_oil_formula_component_tenant_id_id` ON `essential_oil_formula_component` (`tenant_id`, `id`)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_essential_oil_formula_component_tenant_id_formula_version_id_component_order` ON `essential_oil_formula_component` (`tenant_id`, `formula_version_id`, `component_order`)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_essential_oil_formula_component_tenant_id_formula_version_id_ingredient_id` ON `essential_oil_formula_component` (`tenant_id`, `formula_version_id`, `ingredient_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_essential_oil_formula_component_tenant_id_ingredient_id` ON `essential_oil_formula_component` (`tenant_id`, `ingredient_id`)")

            DatabaseIntegritySql.installV14Triggers(db)

            db.query("PRAGMA foreign_key_check").use { cursor ->
                if (cursor.moveToFirst()) {
                    val table = cursor.getString(0)
                    val rowId = cursor.getLong(1)
                    val parent = cursor.getString(2)
                    throw IllegalStateException(
                        "MIGRATION_13_14_ABORTED: Foreign key violation on table=$table rowid=$rowId parent=$parent."
                    )
                }
            }

            DatabaseIntegritySql.seedSchemaMetadata(db, CURRENT_SCHEMA_VERSION, MIGRATION_STATE_READY)
        }
    }

    private fun upgradeHistoricalV12CrmIfNeeded(db: SupportSQLiteDatabase) {
        val hasLegacyImportJob = tableExists(db, "customer_import_job")
        val hasLegacyPreferenceText = columnExists(db, "customer_fragrance_preference", "preference_text")
        val missingPreferenceCreatedBy = !columnExists(db, "customer_fragrance_preference", "created_by")
        val missingSegmentCreatedBy = !columnExists(db, "customer_segment", "created_by")
        val missingSegmentMemberCreatedBy = !columnExists(db, "customer_segment_member", "created_by")
        val hasLegacyImportRowJobId = columnExists(db, "customer_import_row", "job_id")

        val needsLegacyUpgrade = hasLegacyImportJob ||
            hasLegacyPreferenceText ||
            missingPreferenceCreatedBy ||
            missingSegmentCreatedBy ||
            missingSegmentMemberCreatedBy ||
            hasLegacyImportRowJobId

        if (!needsLegacyUpgrade) {
            DatabaseIntegritySql.installV12Triggers(db)
            return
        }

        // Pastikan seluruh tenant yang memiliki data CRM historis memiliki app_user valid
        // untuk backfill kolom NOT NULL created_by (composite FK tenant-scoped).
        val missingActorTenants = queryLong(
            db,
            """
            SELECT COUNT(*) FROM (
                SELECT DISTINCT tenant_id FROM customer_fragrance_preference
                UNION
                SELECT DISTINCT tenant_id FROM customer_segment
                UNION
                SELECT DISTINCT tenant_id FROM customer_segment_member
            ) t
            WHERE NOT EXISTS (
                SELECT 1 FROM app_user u WHERE u.tenant_id = t.tenant_id
            )
            """.trimIndent()
        )
        if (missingActorTenants > 0L) {
            throw IllegalStateException(
                "MIGRATION_12_13_ABORTED: Found $missingActorTenants tenant(s) with legacy T19 CRM rows but no tenant-scoped app_user for created_by backfill."
            )
        }

        val prefCountBefore = queryLong(db, "SELECT COUNT(*) FROM customer_fragrance_preference")
        val segmentCountBefore = queryLong(db, "SELECT COUNT(*) FROM customer_segment")
        val segmentMemberCountBefore = queryLong(db, "SELECT COUNT(*) FROM customer_segment_member")
        val importJobCountBefore = if (hasLegacyImportJob) {
            queryLong(db, "SELECT COUNT(*) FROM customer_import_job")
        } else {
            queryLong(db, "SELECT COUNT(*) FROM customer_import_batch")
        }
        val importRowCountBefore = queryLong(db, "SELECT COUNT(*) FROM customer_import_row")

        DatabaseIntegritySql.dropAllV12Triggers(db)

        // 1. Rebuild customer_fragrance_preference (preference_text -> preference_value, +updated_at, +created_by)
        db.execSQL("DROP TABLE IF EXISTS temp._tmp_cfp")
        db.execSQL(
            """
            CREATE TEMP TABLE _tmp_cfp AS
            SELECT
                p.id AS id,
                p.tenant_id AS tenant_id,
                p.customer_id AS customer_id,
                p.product_id AS product_id,
                p.preference_type AS preference_type,
                COALESCE(
                    NULLIF(TRIM(p.preference_text), ''),
                    (SELECT NULLIF(TRIM(pc.product_name), '')
                     FROM product_catalog pc
                     WHERE pc.tenant_id = p.tenant_id AND pc.id = p.product_id),
                    NULLIF(TRIM(p.preference_type), ''),
                    'PREFERENCE'
                ) AS preference_value,
                p.created_at AS created_at,
                p.created_at AS updated_at,
                (SELECT u.id
                 FROM app_user u
                 WHERE u.tenant_id = p.tenant_id
                 ORDER BY CASE
                     WHEN u.role = 'OWNER' AND u.is_active = 1 THEN 0
                     WHEN u.role = 'OWNER' THEN 1
                     WHEN u.is_active = 1 THEN 2
                     ELSE 3
                 END, u.created_at ASC, u.id ASC
                 LIMIT 1) AS created_by
            FROM customer_fragrance_preference p
            """.trimIndent()
        )
        db.execSQL("DROP TABLE customer_fragrance_preference")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `customer_fragrance_preference` (
                `id` TEXT NOT NULL,
                `tenant_id` TEXT NOT NULL,
                `customer_id` TEXT NOT NULL,
                `product_id` TEXT,
                `preference_type` TEXT NOT NULL,
                `preference_value` TEXT NOT NULL,
                `created_at` INTEGER NOT NULL,
                `updated_at` INTEGER NOT NULL,
                `created_by` TEXT NOT NULL,
                PRIMARY KEY(`id`),
                FOREIGN KEY(`tenant_id`) REFERENCES `tenant`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                FOREIGN KEY(`tenant_id`, `customer_id`) REFERENCES `customer_profile`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                FOREIGN KEY(`tenant_id`, `product_id`) REFERENCES `product_catalog`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                FOREIGN KEY(`tenant_id`, `created_by`) REFERENCES `app_user`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT
            )
            """.trimIndent()
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_customer_fragrance_preference_tenant_id_id` ON `customer_fragrance_preference` (`tenant_id`, `id`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_fragrance_preference_tenant_id_customer_id_created_at` ON `customer_fragrance_preference` (`tenant_id`, `customer_id`, `created_at`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_fragrance_preference_tenant_id_product_id` ON `customer_fragrance_preference` (`tenant_id`, `product_id`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_fragrance_preference_tenant_id_created_by` ON `customer_fragrance_preference` (`tenant_id`, `created_by`)")
        db.execSQL(
            """
            INSERT INTO `customer_fragrance_preference` (
                `id`, `tenant_id`, `customer_id`, `product_id`,
                `preference_type`, `preference_value`, `created_at`, `updated_at`, `created_by`
            )
            SELECT
                id, tenant_id, customer_id, product_id,
                preference_type, preference_value, created_at, updated_at, created_by
            FROM temp._tmp_cfp
            """.trimIndent()
        )
        db.execSQL("DROP TABLE temp._tmp_cfp")

        // 2. Rebuild customer_segment & customer_segment_member bersama agar child FK tetap utuh
        db.execSQL("DROP TABLE IF EXISTS temp._tmp_csm")
        db.execSQL("DROP TABLE IF EXISTS temp._tmp_cs")
        db.execSQL(
            """
            CREATE TEMP TABLE _tmp_cs AS
            SELECT
                s.id AS id,
                s.tenant_id AS tenant_id,
                s.segment_name AS segment_name,
                s.description AS description,
                s.is_active AS is_active,
                s.created_at AS created_at,
                s.created_at AS updated_at,
                (SELECT u.id
                 FROM app_user u
                 WHERE u.tenant_id = s.tenant_id
                 ORDER BY CASE
                     WHEN u.role = 'OWNER' AND u.is_active = 1 THEN 0
                     WHEN u.role = 'OWNER' THEN 1
                     WHEN u.is_active = 1 THEN 2
                     ELSE 3
                 END, u.created_at ASC, u.id ASC
                 LIMIT 1) AS created_by
            FROM customer_segment s
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TEMP TABLE _tmp_csm AS
            SELECT
                m.id AS id,
                m.tenant_id AS tenant_id,
                m.segment_id AS segment_id,
                m.customer_id AS customer_id,
                m.created_at AS created_at,
                (SELECT u.id
                 FROM app_user u
                 WHERE u.tenant_id = m.tenant_id
                 ORDER BY CASE
                     WHEN u.role = 'OWNER' AND u.is_active = 1 THEN 0
                     WHEN u.role = 'OWNER' THEN 1
                     WHEN u.is_active = 1 THEN 2
                     ELSE 3
                 END, u.created_at ASC, u.id ASC
                 LIMIT 1) AS created_by
            FROM customer_segment_member m
            """.trimIndent()
        )
        db.execSQL("DROP TABLE customer_segment_member")
        db.execSQL("DROP TABLE customer_segment")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `customer_segment` (
                `id` TEXT NOT NULL,
                `tenant_id` TEXT NOT NULL,
                `segment_name` TEXT NOT NULL,
                `description` TEXT,
                `is_active` INTEGER NOT NULL DEFAULT 1,
                `created_at` INTEGER NOT NULL,
                `updated_at` INTEGER NOT NULL,
                `created_by` TEXT NOT NULL,
                PRIMARY KEY(`id`),
                FOREIGN KEY(`tenant_id`) REFERENCES `tenant`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                FOREIGN KEY(`tenant_id`, `created_by`) REFERENCES `app_user`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT
            )
            """.trimIndent()
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_customer_segment_tenant_id_id` ON `customer_segment` (`tenant_id`, `id`)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_customer_segment_tenant_id_segment_name` ON `customer_segment` (`tenant_id`, `segment_name`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_segment_tenant_id_created_by` ON `customer_segment` (`tenant_id`, `created_by`)")
        db.execSQL(
            """
            INSERT INTO `customer_segment` (
                `id`, `tenant_id`, `segment_name`, `description`,
                `is_active`, `created_at`, `updated_at`, `created_by`
            )
            SELECT
                id, tenant_id, segment_name, description,
                is_active, created_at, updated_at, created_by
            FROM temp._tmp_cs
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `customer_segment_member` (
                `id` TEXT NOT NULL,
                `tenant_id` TEXT NOT NULL,
                `segment_id` TEXT NOT NULL,
                `customer_id` TEXT NOT NULL,
                `created_at` INTEGER NOT NULL,
                `created_by` TEXT NOT NULL,
                PRIMARY KEY(`id`),
                FOREIGN KEY(`tenant_id`, `segment_id`) REFERENCES `customer_segment`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                FOREIGN KEY(`tenant_id`, `customer_id`) REFERENCES `customer_profile`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                FOREIGN KEY(`tenant_id`, `created_by`) REFERENCES `app_user`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT
            )
            """.trimIndent()
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_customer_segment_member_tenant_id_id` ON `customer_segment_member` (`tenant_id`, `id`)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_customer_segment_member_tenant_id_segment_id_customer_id` ON `customer_segment_member` (`tenant_id`, `segment_id`, `customer_id`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_segment_member_tenant_id_customer_id` ON `customer_segment_member` (`tenant_id`, `customer_id`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_segment_member_tenant_id_created_by` ON `customer_segment_member` (`tenant_id`, `created_by`)")
        db.execSQL(
            """
            INSERT INTO `customer_segment_member` (
                `id`, `tenant_id`, `segment_id`, `customer_id`, `created_at`, `created_by`
            )
            SELECT
                id, tenant_id, segment_id, customer_id, created_at, created_by
            FROM temp._tmp_csm
            """.trimIndent()
        )
        db.execSQL("DROP TABLE temp._tmp_csm")
        db.execSQL("DROP TABLE temp._tmp_cs")

        // 3. Migrate customer_import_job -> customer_import_batch & rebuild customer_import_row
        // Raw PII (raw_name, raw_phone, raw_address) sengaja tidak disalin sesuai Addendum T19.
        db.execSQL("DROP TABLE IF EXISTS temp._tmp_cir")
        db.execSQL("DROP TABLE IF EXISTS temp._tmp_cib")
        if (hasLegacyImportJob) {
            db.execSQL(
                """
                CREATE TEMP TABLE _tmp_cib AS
                SELECT
                    j.id AS id,
                    j.tenant_id AS tenant_id,
                    j.file_fingerprint AS file_fingerprint,
                    CASE
                        WHEN LENGTH(TRIM(j.file_name)) = 0 THEN 'legacy_import'
                        ELSE j.file_name
                    END AS file_name_snapshot,
                    CASE
                        WHEN j.status IN ('PREVIEWED', 'PROCESSING', 'COMPLETED', 'PARTIAL') THEN j.status
                        ELSE 'PARTIAL'
                    END AS status,
                    j.total_rows AS total_rows,
                    j.imported_count AS success_rows,
                    j.failed_count AS failed_rows,
                    j.created_by AS created_by,
                    j.created_at AS created_at,
                    j.updated_at AS completed_at
                FROM customer_import_job j
                """.trimIndent()
            )
        } else {
            db.execSQL(
                """
                CREATE TEMP TABLE _tmp_cib AS
                SELECT
                    id, tenant_id, file_fingerprint, file_name_snapshot, status,
                    total_rows, success_rows, failed_rows, created_by, created_at, completed_at
                FROM customer_import_batch
                """.trimIndent()
            )
        }
        if (hasLegacyImportRowJobId) {
            db.execSQL(
                """
                CREATE TEMP TABLE _tmp_cir AS
                SELECT
                    r.id AS id,
                    r.tenant_id AS tenant_id,
                    r.job_id AS batch_id,
                    r.row_number AS source_row_number,
                    'legacy:' || r.id || ':' || r.row_number AS row_fingerprint,
                    r.created_customer_id AS customer_id,
                    CASE
                        WHEN r.row_state IN ('PENDING', 'IMPORTED', 'FAILED', 'SKIPPED_DUPLICATE') THEN r.row_state
                        ELSE 'FAILED'
                    END AS status,
                    CASE
                        WHEN r.row_state = 'FAILED' THEN 'LEGACY_IMPORT_FAILED'
                        WHEN r.row_state = 'SKIPPED_DUPLICATE' THEN 'IMPORT_DUPLICATE_SKIPPED'
                        ELSE NULL
                    END AS error_code,
                    r.failure_reason AS error_summary,
                    r.updated_at AS processed_at
                FROM customer_import_row r
                """.trimIndent()
            )
        } else {
            db.execSQL(
                """
                CREATE TEMP TABLE _tmp_cir AS
                SELECT
                    id, tenant_id, batch_id, source_row_number, row_fingerprint,
                    customer_id, status, error_code, error_summary, processed_at
                FROM customer_import_row
                """.trimIndent()
            )
        }
        db.execSQL("DROP TABLE customer_import_row")
        if (hasLegacyImportJob) {
            db.execSQL("DROP TABLE customer_import_job")
        } else {
            db.execSQL("DROP TABLE customer_import_batch")
        }
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `customer_import_batch` (
                `id` TEXT NOT NULL,
                `tenant_id` TEXT NOT NULL,
                `file_fingerprint` TEXT NOT NULL,
                `file_name_snapshot` TEXT NOT NULL,
                `status` TEXT NOT NULL,
                `total_rows` INTEGER NOT NULL,
                `success_rows` INTEGER NOT NULL DEFAULT 0,
                `failed_rows` INTEGER NOT NULL DEFAULT 0,
                `created_by` TEXT NOT NULL,
                `created_at` INTEGER NOT NULL,
                `completed_at` INTEGER,
                PRIMARY KEY(`id`),
                FOREIGN KEY(`tenant_id`) REFERENCES `tenant`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                FOREIGN KEY(`tenant_id`, `created_by`) REFERENCES `app_user`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT
            )
            """.trimIndent()
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_customer_import_batch_tenant_id_id` ON `customer_import_batch` (`tenant_id`, `id`)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_customer_import_batch_tenant_id_file_fingerprint` ON `customer_import_batch` (`tenant_id`, `file_fingerprint`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_import_batch_tenant_id_created_by` ON `customer_import_batch` (`tenant_id`, `created_by`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_import_batch_tenant_id_created_at` ON `customer_import_batch` (`tenant_id`, `created_at`)")
        db.execSQL(
            """
            INSERT INTO `customer_import_batch` (
                `id`, `tenant_id`, `file_fingerprint`, `file_name_snapshot`, `status`,
                `total_rows`, `success_rows`, `failed_rows`, `created_by`, `created_at`, `completed_at`
            )
            SELECT
                id, tenant_id, file_fingerprint, file_name_snapshot, status,
                total_rows, success_rows, failed_rows, created_by, created_at, completed_at
            FROM temp._tmp_cib
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `customer_import_row` (
                `id` TEXT NOT NULL,
                `tenant_id` TEXT NOT NULL,
                `batch_id` TEXT NOT NULL,
                `source_row_number` INTEGER NOT NULL,
                `row_fingerprint` TEXT NOT NULL,
                `customer_id` TEXT,
                `status` TEXT NOT NULL,
                `error_code` TEXT,
                `error_summary` TEXT,
                `processed_at` INTEGER,
                PRIMARY KEY(`id`),
                FOREIGN KEY(`tenant_id`, `batch_id`) REFERENCES `customer_import_batch`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                FOREIGN KEY(`tenant_id`, `customer_id`) REFERENCES `customer_profile`(`tenant_id`, `id`) ON UPDATE NO ACTION ON DELETE RESTRICT
            )
            """.trimIndent()
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_customer_import_row_tenant_id_id` ON `customer_import_row` (`tenant_id`, `id`)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_customer_import_row_tenant_id_batch_id_source_row_number` ON `customer_import_row` (`tenant_id`, `batch_id`, `source_row_number`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_import_row_tenant_id_batch_id_status` ON `customer_import_row` (`tenant_id`, `batch_id`, `status`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_import_row_tenant_id_customer_id` ON `customer_import_row` (`tenant_id`, `customer_id`)")
        db.execSQL(
            """
            INSERT INTO `customer_import_row` (
                `id`, `tenant_id`, `batch_id`, `source_row_number`, `row_fingerprint`,
                `customer_id`, `status`, `error_code`, `error_summary`, `processed_at`
            )
            SELECT
                id, tenant_id, batch_id, source_row_number, row_fingerprint,
                customer_id, status, error_code, error_summary, processed_at
            FROM temp._tmp_cir
            """.trimIndent()
        )
        db.execSQL("DROP TABLE temp._tmp_cir")
        db.execSQL("DROP TABLE temp._tmp_cib")

        val prefCountAfter = queryLong(db, "SELECT COUNT(*) FROM customer_fragrance_preference")
        val segmentCountAfter = queryLong(db, "SELECT COUNT(*) FROM customer_segment")
        val segmentMemberCountAfter = queryLong(db, "SELECT COUNT(*) FROM customer_segment_member")
        val importBatchCountAfter = queryLong(db, "SELECT COUNT(*) FROM customer_import_batch")
        val importRowCountAfter = queryLong(db, "SELECT COUNT(*) FROM customer_import_row")

        if (prefCountBefore != prefCountAfter ||
            segmentCountBefore != segmentCountAfter ||
            segmentMemberCountBefore != segmentMemberCountAfter ||
            importJobCountBefore != importBatchCountAfter ||
            importRowCountBefore != importRowCountAfter
        ) {
            throw IllegalStateException(
                "MIGRATION_12_13_ABORTED: Row count mismatch during T19 upgrade " +
                    "(pref=$prefCountBefore->$prefCountAfter, " +
                    "seg=$segmentCountBefore->$segmentCountAfter, " +
                    "segMember=$segmentMemberCountBefore->$segmentMemberCountAfter, " +
                    "batch=$importJobCountBefore->$importBatchCountAfter, " +
                    "row=$importRowCountBefore->$importRowCountAfter)."
            )
        }

        if (tableExists(db, "customer_import_job")) {
            throw IllegalStateException("MIGRATION_12_13_ABORTED: Legacy customer_import_job still exists.")
        }

        DatabaseIntegritySql.installV12Triggers(db)
    }

    private fun tableExists(db: SupportSQLiteDatabase, table: String): Boolean =
        db.query("SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?", arrayOf(table)).use { cursor ->
            cursor.moveToFirst()
        }

    private fun columnExists(db: SupportSQLiteDatabase, table: String, column: String): Boolean =
        db.query("PRAGMA table_info(`$table`)").use { cursor ->
            val nameIdx = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) {
                if (cursor.getString(nameIdx) == column) return true
            }
            false
        }

    private fun queryLong(db: SupportSQLiteDatabase, sql: String): Long =
        db.query(sql).use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        }

    val ALL_MIGRATIONS: Array<Migration> = arrayOf(
        MIGRATION_1_2,
        MIGRATION_2_3,
        MIGRATION_3_4,
        MIGRATION_4_5,
        MIGRATION_5_6,
        MIGRATION_6_7,
        MIGRATION_7_8,
        MIGRATION_8_9,
        MIGRATION_9_10,
        MIGRATION_10_11,
        MIGRATION_11_12,
        MIGRATION_12_13,
        MIGRATION_13_14
    )
}
