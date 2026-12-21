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

    val CHECK_AND_APPEND_ONLY_TRIGGERS: List<String> =
        COMMON_TRIGGERS + V3_INVENTORY_BATCH_TRIGGERS + V3_ADDITIONAL_TRIGGERS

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
    const val SCHEMA_VERSION_2 = 2
    const val CURRENT_SCHEMA_VERSION = 3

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
    val MIGRATION_2_3: Migration = object : Migration(SCHEMA_VERSION_2, CURRENT_SCHEMA_VERSION) {
        override fun migrate(db: SupportSQLiteDatabase) {
            validateLegacyInventoryStateReadOnly(db)

            DatabaseIntegritySql.seedSchemaMetadata(db, CURRENT_SCHEMA_VERSION, MIGRATION_STATE_MIGRATING)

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

            DatabaseIntegritySql.seedSchemaMetadata(db, CURRENT_SCHEMA_VERSION, MIGRATION_STATE_READY)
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

    val ALL_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3)
}
