package com.sumberbarokah.posparfumrefill.platform.backup

import androidx.sqlite.db.SupportSQLiteDatabase
import com.sumberbarokah.posparfumrefill.data.local.migration.DatabaseMigrations
import com.sumberbarokah.posparfumrefill.data.repository.AuditHashChain
import com.sumberbarokah.posparfumrefill.domain.backup.BackupMetadata
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode

data class StagingValidationOutcome(
    val tenantId: TenantId,
    val schemaVersion: Int,
    val deviceFingerprintMatched: Boolean,
    val requiresDeviceReauthorization: Boolean,
    val checksPassed: List<String>
)

/**
 * Validator menyeluruh database staging SEBELUM swap atomik ke database aktif.
 * Memeriksa:
 * 1. PRAGMA integrity_check == "ok"
 * 2. Kompatibilitas versi skema & migrasi eksplisit non-destruktif
 * 3. Identitas tenant & larangan menimpa lintas tenant
 * 4. PRAGMA foreign_key_check kosong
 * 5. Konsistensi relasi tenant_id pada tabel inti
 * 6. Konsistensi inventory_batch, inventory_ledger, & stock_batch_allocation (FIFO)
 * 7. Konsistensi sale_transaction, payment, refund, & refund_payment
 * 8. Keutuhan rantai hash SHA-256 audit_log
 * 9. Pemeriksaan device_binding (bila berbeda perangkat, binding dinonaktifkan agar
 *    perangkat baru TIDAK pernah aktif otomatis — wajib otorisasi QR Platform Administrator).
 */
class RoomStagingDatabaseValidator(
    private val snapshotBridge: DatabaseSnapshotBridge
) {
    fun validateAndPrepareStaging(
        stagingDb: SupportSQLiteDatabase,
        metadata: BackupMetadata,
        activeTenantId: TenantId?,
        currentDeviceFingerprint: String,
        revokedAtEpochMillis: Long
    ): DomainResult<StagingValidationOutcome> {
        val passed = mutableListOf<String>()

        // 1. SQLite integrity check
        val integrityOk = stagingDb.query("PRAGMA integrity_check").use { cursor ->
            cursor.moveToFirst() && cursor.getString(0).equals("ok", ignoreCase = true)
        }
        if (!integrityOk) {
            return fail("Pemeriksaan integritas SQLite pada staging backup gagal.")
        }
        passed.add("integrity_check")

        // 2. Schema compatibility & explicit non-destructive migration
        val migratedVersionResult = snapshotBridge.migrateStagingIfNeeded(
            stagingDb = stagingDb,
            targetVersion = DatabaseMigrations.CURRENT_SCHEMA_VERSION
        )
        if (migratedVersionResult is DomainResult.Failure) return migratedVersionResult
        val finalSchemaVersion = (migratedVersionResult as DomainResult.Success).data

        val metaSchemaVersion = stagingDb.query(
            "SELECT `value` FROM `app_metadata` WHERE `key` = ? LIMIT 1",
            arrayOf(DatabaseMigrations.METADATA_KEY_SCHEMA_VERSION)
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0)?.toIntOrNull() else null
        }
        if (metaSchemaVersion == null || metaSchemaVersion != finalSchemaVersion) {
            return fail("Versi skema metadata tidak cocok dengan struktur database staging.")
        }
        if (metadata.schemaVersion > DatabaseMigrations.CURRENT_SCHEMA_VERSION) {
            return fail("Metadata backup menunjukkan versi skema lebih baru dari aplikasi ini.")
        }
        passed.add("schema_compatibility")

        // 3. Tenant identity & cross-tenant protection
        val tenants = mutableListOf<String>()
        stagingDb.query("SELECT `id` FROM `tenant` ORDER BY `created_at` ASC").use { cursor ->
            while (cursor.moveToNext()) {
                tenants.add(cursor.getString(0))
            }
        }
        if (tenants.isEmpty()) {
            return fail("Data toko (tenant) tidak ditemukan dalam backup.")
        }
        if (tenants.size > 1) {
            return fail("Backup memuat lebih dari satu tenant dan tidak didukung pada aplikasi ini.")
        }
        val stagingTenantId = tenants.single()
        if (stagingTenantId != metadata.tenantId) {
            return fail("Identitas tenant pada database staging tidak cocok dengan header backup.")
        }
        if (activeTenantId != null && activeTenantId.value != stagingTenantId) {
            return DomainResult.Failure(
                code = ErrorCode.TENANT_MISMATCH,
                safeMessage = "Backup berasal dari toko berbeda. Pemulihan lintas tenant ditolak untuk menjaga isolasi data.",
                retryable = false
            )
        }
        passed.add("tenant_identity")

        // 4. Foreign keys check
        val fkViolation = stagingDb.query("PRAGMA foreign_key_check").use { cursor ->
            cursor.moveToFirst()
        }
        if (fkViolation) {
            return fail("Relasi foreign key pada backup tidak valid.")
        }
        passed.add("foreign_keys")

        // 5. Tenant-scoped relation check on critical tables
        val tenantCheckFailure = verifyTenantScoping(stagingDb, stagingTenantId)
        if (tenantCheckFailure != null) return fail(tenantCheckFailure)
        passed.add("tenant_relations")

        // 6. Inventory ledger & FIFO stock_batch_allocation invariants
        val inventoryFailure = verifyInventoryAndFifoConsistency(stagingDb, stagingTenantId)
        if (inventoryFailure != null) return fail(inventoryFailure)
        passed.add("inventory_ledger_fifo")

        // 7. Transactions, payments, and refunds consistency
        val txFailure = verifyTransactionsPaymentsRefunds(stagingDb, stagingTenantId)
        if (txFailure != null) return fail(txFailure)
        passed.add("transactions_payments_refunds")

        // 8. Audit log SHA-256 hash-chain verification
        val auditFailure = verifyAuditHashChain(stagingDb, stagingTenantId)
        if (auditFailure != null) return fail(auditFailure)
        passed.add("audit_hash_chain")

        // 9. Device binding check: restoring onto a new device MUST NOT authorize it!
        val activeBindings = mutableListOf<Pair<String, String>>()
        stagingDb.query(
            "SELECT `id`, `device_fingerprint` FROM `device_binding` WHERE `tenant_id` = ? AND `binding_status` = 'ACTIVE'",
            arrayOf(stagingTenantId)
        ).use { cursor ->
            while (cursor.moveToNext()) {
                activeBindings.add(cursor.getString(0) to cursor.getString(1))
            }
        }
        val matched = activeBindings.size == 1 && activeBindings.single().second == currentDeviceFingerprint
        val requiresReauth = !matched
        if (requiresReauth && activeBindings.isNotEmpty()) {
            // Deactivate foreign device bindings inside staging DB so the new device is NEVER active automatically.
            stagingDb.execSQL(
                "UPDATE `device_binding` SET `binding_status` = 'REVOKED', `revoked_at` = ? WHERE `tenant_id` = ? AND `binding_status` = 'ACTIVE'",
                arrayOf<Any>(revokedAtEpochMillis, stagingTenantId)
            )
        }
        passed.add("device_binding_policy")

        return DomainResult.Success(
            StagingValidationOutcome(
                tenantId = TenantId(stagingTenantId),
                schemaVersion = finalSchemaVersion,
                deviceFingerprintMatched = matched,
                requiresDeviceReauthorization = requiresReauth,
                checksPassed = passed
            )
        )
    }

    private fun verifyTenantScoping(db: SupportSQLiteDatabase, tenantId: String): String? {
        val tables = listOf(
            "store_profile", "app_user", "device_binding", "license_state",
            "product_catalog", "inventory_item", "inventory_batch", "inventory_ledger",
            "stock_batch_allocation", "sale_transaction", "sale_line", "payment",
            "cash_session", "cash_movement", "refund", "refund_payment",
            "customer_profile", "promotion_rule", "promotion_application",
            "loyalty_config", "loyalty_point_ledger", "loyalty_visit",
            "loyalty_reward_ledger", "audit_log"
        )
        for (table in tables) {
            val mismatchCount = db.query(
                "SELECT COUNT(*) FROM `$table` WHERE `tenant_id` != ?",
                arrayOf(tenantId)
            ).use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else 0L
            }
            if (mismatchCount > 0L) {
                return "Ditemukan data lintas tenant yang tidak konsisten pada tabel $table."
            }
        }
        return null
    }

    private fun verifyInventoryAndFifoConsistency(db: SupportSQLiteDatabase, tenantId: String): String? {
        // Check inventory_batch bounds
        val badBatchCount = db.query(
            """
            SELECT COUNT(*) FROM `inventory_batch`
            WHERE `tenant_id` = ?
              AND (
                `initial_quantity` <= 0
                OR `remaining_quantity` < 0
                OR `remaining_quantity` > `initial_quantity`
                OR `acquisition_cost_total` < 0
                OR `remaining_acquisition_cost_total` < 0
                OR (`remaining_quantity` = 0 AND `remaining_acquisition_cost_total` != 0)
              )
            """.trimIndent(),
            arrayOf(tenantId)
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        }
        if (badBatchCount > 0L) {
            return "Integritas kuantitas atau biaya batch inventori pada backup tidak valid."
        }

        // Check negative allocation
        val badAllocCount = db.query(
            "SELECT COUNT(*) FROM `stock_batch_allocation` WHERE `tenant_id` = ? AND (`quantity` <= 0 OR `allocated_cost_total` < 0)",
            arrayOf(tenantId)
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        }
        if (badAllocCount > 0L) {
            return "Alokasi FIFO stock_batch_allocation pada backup tidak valid."
        }

        // Check FIFO batch allocation quantity never exceeds consumed quantity + documented REFUND_RETURN restocks
        val overAllocatedBatch = db.query(
            """
            SELECT COUNT(*) FROM `inventory_batch` b
            LEFT JOIN (
                SELECT `batch_id`, SUM(`quantity`) AS total_alloc
                FROM `stock_batch_allocation`
                WHERE `tenant_id` = ?
                GROUP BY `batch_id`
            ) a ON a.`batch_id` = b.`id`
            LEFT JOIN (
                SELECT `batch_id`, SUM(`quantity_delta`) AS total_restock
                FROM `inventory_ledger`
                WHERE `tenant_id` = ?
                  AND `movement_type` = 'REFUND_RETURN'
                  AND `quantity_delta` > 0
                  AND `batch_id` IS NOT NULL
                GROUP BY `batch_id`
            ) rr ON rr.`batch_id` = b.`id`
            WHERE b.`tenant_id` = ?
              AND COALESCE(a.total_alloc, 0) > (b.`initial_quantity` - b.`remaining_quantity`) + COALESCE(rr.total_restock, 0)
            """.trimIndent(),
            arrayOf(tenantId, tenantId, tenantId)
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        }
        if (overAllocatedBatch > 0L) {
            return "Total alokasi FIFO melebihi kapasitas batch pada backup."
        }

        // Check ledger balance per inventory item is never negative
        val negativeLedgerItem = db.query(
            """
            SELECT COUNT(*) FROM (
                SELECT `inventory_item_id`, SUM(`quantity_delta`) AS bal
                FROM `inventory_ledger`
                WHERE `tenant_id` = ?
                GROUP BY `inventory_item_id`
                HAVING bal < 0
            )
            """.trimIndent(),
            arrayOf(tenantId)
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        }
        if (negativeLedgerItem > 0L) {
            return "Saldo inventory_ledger bernilai negatif pada backup."
        }

        // Verify ledger net balance agrees with total batch remaining_quantity per item
        val ledgerBatchMismatch = db.query(
            """
            SELECT COUNT(*) FROM `inventory_item` i
            LEFT JOIN (
                SELECT `inventory_item_id`, COALESCE(SUM(`quantity_delta`), 0) AS ledger_bal
                FROM `inventory_ledger`
                WHERE `tenant_id` = ?
                GROUP BY `inventory_item_id`
            ) l ON l.`inventory_item_id` = i.`id`
            LEFT JOIN (
                SELECT `inventory_item_id`, COALESCE(SUM(`remaining_quantity`), 0) AS batch_bal
                FROM `inventory_batch`
                WHERE `tenant_id` = ?
                GROUP BY `inventory_item_id`
            ) b ON b.`inventory_item_id` = i.`id`
            WHERE i.`tenant_id` = ?
              AND COALESCE(l.ledger_bal, 0) != COALESCE(b.batch_bal, 0)
            """.trimIndent(),
            arrayOf(tenantId, tenantId, tenantId)
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        }
        if (ledgerBatchMismatch > 0L) {
            return "Rekonsiliasi saldo inventory_ledger dan sisa inventory_batch tidak cocok pada backup."
        }

        return null
    }

    private fun verifyTransactionsPaymentsRefunds(db: SupportSQLiteDatabase, tenantId: String): String? {
        // Sale transaction totals check
        val badTotals = db.query(
            """
            SELECT COUNT(*) FROM `sale_transaction`
            WHERE `tenant_id` = ?
              AND (
                `gross_total` < 0 OR `discount_total` < 0 OR `grand_total` < 0
                OR (`gross_total` - `discount_total`) != `grand_total`
              )
            """.trimIndent(),
            arrayOf(tenantId)
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        }
        if (badTotals > 0L) {
            return "Total transaksi penjualan pada backup tidak konsisten."
        }

        // Settled/refunded transactions must have sum(payment.amount) == grand_total
        val paymentMismatch = db.query(
            """
            SELECT COUNT(*) FROM `sale_transaction` t
            LEFT JOIN (
                SELECT `transaction_id`, COALESCE(SUM(`amount`), 0) AS pay_sum
                FROM `payment`
                WHERE `tenant_id` = ?
                GROUP BY `transaction_id`
            ) p ON p.`transaction_id` = t.`id`
            WHERE t.`tenant_id` = ?
              AND t.`status` IN ('SETTLED', 'PARTIALLY_REFUNDED', 'REFUNDED')
              AND COALESCE(p.pay_sum, 0) != t.`grand_total`
            """.trimIndent(),
            arrayOf(tenantId, tenantId)
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        }
        if (paymentMismatch > 0L) {
            return "Total pembayaran tidak cocok dengan grand total transaksi pada backup."
        }

        // Every refund must have sum(refund_payment.amount) == total_amount
        val refundPaymentMismatch = db.query(
            """
            SELECT COUNT(*) FROM `refund` r
            LEFT JOIN (
                SELECT `refund_id`, COALESCE(SUM(`amount`), 0) AS rp_sum
                FROM `refund_payment`
                WHERE `tenant_id` = ?
                GROUP BY `refund_id`
            ) rp ON rp.`refund_id` = r.`id`
            WHERE r.`tenant_id` = ?
              AND COALESCE(rp.rp_sum, 0) != r.`total_amount`
            """.trimIndent(),
            arrayOf(tenantId, tenantId)
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        }
        if (refundPaymentMismatch > 0L) {
            return "Total refund_payment tidak cocok dengan nominal refund pada backup."
        }

        // Cumulative refunds per transaction must not exceed grand_total
        val overRefund = db.query(
            """
            SELECT COUNT(*) FROM `sale_transaction` t
            INNER JOIN (
                SELECT `transaction_id`, COALESCE(SUM(`total_amount`), 0) AS refund_sum
                FROM `refund`
                WHERE `tenant_id` = ?
                GROUP BY `transaction_id`
            ) r ON r.`transaction_id` = t.`id`
            WHERE t.`tenant_id` = ?
              AND r.refund_sum > t.`grand_total`
            """.trimIndent(),
            arrayOf(tenantId, tenantId)
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        }
        if (overRefund > 0L) {
            return "Nilai refund kumulatif melebihi total pembayaran transaksi asal pada backup."
        }

        return null
    }

    private fun verifyAuditHashChain(db: SupportSQLiteDatabase, tenantId: String): String? {
        var expectedPrevious = AuditHashChain.GENESIS_HASH
        db.query(
            """
            SELECT `id`, `tenant_id`, `actor_user_id`, `action`, `object_type`,
                   `object_id`, `reason`, `change_summary`, `occurred_at`,
                   `previous_hash`, `entry_hash`
            FROM `audit_log`
            WHERE `tenant_id` = ?
            ORDER BY `occurred_at` ASC, `rowid` ASC
            """.trimIndent(),
            arrayOf(tenantId)
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getString(0)
                val rowTenantId = cursor.getString(1)
                val actorUserId = if (cursor.isNull(2)) null else cursor.getString(2)
                val action = cursor.getString(3)
                val objectType = cursor.getString(4)
                val objectId = cursor.getString(5)
                val reason = if (cursor.isNull(6)) null else cursor.getString(6)
                val changeSummary = if (cursor.isNull(7)) null else cursor.getString(7)
                val occurredAt = cursor.getLong(8)
                val previousHash = cursor.getString(9)
                val storedEntryHash = cursor.getString(10)

                if (previousHash != expectedPrevious) {
                    return "Rantai hash audit_log terputus pada berkas backup."
                }
                val computed = AuditHashChain.computeEntryHash(
                    id = id,
                    tenantId = rowTenantId,
                    actorUserId = actorUserId,
                    action = action,
                    objectType = objectType,
                    objectId = objectId,
                    reason = reason,
                    changeSummary = changeSummary,
                    occurredAt = occurredAt,
                    previousHash = previousHash
                )
                if (computed != storedEntryHash) {
                    return "Integritas hash audit_log tidak valid atau telah dimodifikasi pada backup."
                }
                expectedPrevious = storedEntryHash
            }
        }
        return null
    }

    private fun fail(safeMessage: String): DomainResult.Failure = DomainResult.Failure(
        code = ErrorCode.RESTORE_VALIDATION_FAILED,
        safeMessage = safeMessage,
        retryable = false
    )
}
