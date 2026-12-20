package com.sumberbarokah.posparfumrefill.data.local.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Definisi trigger integritas dan constraint domain SQLite sesuai docs/03-DATABASE-SCHEMA.md.
 * Dipasang baik pada onCreate maupun pada migrasi eksplisit 1 -> 2 agar perilaku identik.
 */
object DatabaseIntegritySql {
    val CHECK_AND_APPEND_ONLY_TRIGGERS: List<String> = listOf(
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
        // purchase_line & inventory_batch quantities
        """
        CREATE TRIGGER IF NOT EXISTS trg_purchase_line_check_insert
        BEFORE INSERT ON purchase_line
        BEGIN
            SELECT RAISE(ABORT, 'CHECK_CONSTRAINT_FAILED: purchase_line.quantity')
            WHERE NEW.quantity <= 0 OR NEW.purchase_price_total < 0 OR NEW.allocated_additional_cost < 0 OR NEW.acquisition_cost_total < 0;
        END
        """.trimIndent(),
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

    fun installTriggers(db: SupportSQLiteDatabase) {
        CHECK_AND_APPEND_ONLY_TRIGGERS.forEach { sql ->
            db.execSQL(sql)
        }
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
    const val CURRENT_SCHEMA_VERSION = 2

    const val METADATA_KEY_SCHEMA_VERSION = "schema_version"
    const val METADATA_KEY_MIGRATION_STATE = "migration_state"
    const val MIGRATION_STATE_READY = "READY"
    const val MIGRATION_STATE_MIGRATING = "MIGRATING"

    /**
     * Migrasi eksplisit 1 -> 2:
     * - Menambahkan index query minimum sesuai docs/03-DATABASE-SCHEMA.md Bagian 12
     *   tanpa mengubah/menghapus data historis.
     * - Memasang trigger CHECK dan append-only untuk inventory_ledger & audit_log.
     * - Memperbarui app_metadata.schema_version = '2' dan migration_state = 'READY'.
     */
    val MIGRATION_1_2: Migration = object : Migration(INITIAL_SCHEMA_VERSION, CURRENT_SCHEMA_VERSION) {
        override fun migrate(db: SupportSQLiteDatabase) {
            DatabaseIntegritySql.seedSchemaMetadata(db, CURRENT_SCHEMA_VERSION, MIGRATION_STATE_MIGRATING)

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

            DatabaseIntegritySql.installTriggers(db)
            DatabaseIntegritySql.seedSchemaMetadata(db, CURRENT_SCHEMA_VERSION, MIGRATION_STATE_READY)
        }
    }

    val ALL_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2)
}
