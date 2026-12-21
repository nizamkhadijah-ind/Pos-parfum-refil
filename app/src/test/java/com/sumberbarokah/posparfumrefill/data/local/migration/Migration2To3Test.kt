package com.sumberbarokah.posparfumrefill.data.local.migration

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.platform.security.LocalKeyProtector
import com.sumberbarokah.posparfumrefill.platform.security.ProtectedKeyMaterial
import com.sumberbarokah.posparfumrefill.platform.security.database.DatabaseKeyManager
import com.sumberbarokah.posparfumrefill.platform.security.database.EncryptedDatabaseOpener
import com.sumberbarokah.posparfumrefill.platform.security.database.NoBackupFileDatabaseKeyStore
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Pengujian migrasi Room T06-01 (1 -> 2 -> 3 dan 2 -> 3) berbasis fixture schema export 2.json asli.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Migration2To3Test {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun migration2To3_withoutAllocations_backfillsRemainingCostZeroesExhaustedAndMatchesV3Schema() {
        val dbName = "migration_v2_to_v3_clean.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        dbFile.delete()

        val v2Db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        createSchemaFrom2Json(v2Db, excludeV2QueryIndices = false)
        seedV2InventoryBase(v2Db)
        // Unused batch: remaining_quantity == initial_quantity -> remaining_acquisition_cost_total = acquisition_cost_total
        v2Db.execSQL(
            "INSERT INTO inventory_batch VALUES ('b-full', 't1', 'i1', 'pl-1', 1000, NULL, 100, 100, 'ML', 250000, 2500000000, 1000)"
        )
        // Exhausted batch: remaining_quantity == 0 -> remaining_acquisition_cost_total = 0
        v2Db.execSQL(
            "INSERT INTO inventory_batch VALUES ('b-empty', 't1', 'i1', 'pl-2', 900, NULL, 50, 0, 'ML', 125000, 2500000000, 900)"
        )
        v2Db.version = DatabaseMigrations.SCHEMA_VERSION_2
        v2Db.close()

        val migratedDb = Room.databaseBuilder(context, PosParfumDatabase::class.java, dbName)
            .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .build()
        try {
            val readable = migratedDb.openHelper.readableDatabase

            // Verify backfill results
            readable.query("SELECT remaining_acquisition_cost_total, acquisition_cost_total, unit_cost_scaled FROM inventory_batch WHERE id = 'b-full'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(250000L, cursor.getLong(0))
                assertEquals(250000L, cursor.getLong(1))
                assertEquals(2500000000L, cursor.getLong(2))
            }
            readable.query("SELECT remaining_quantity, remaining_acquisition_cost_total, acquisition_cost_total FROM inventory_batch WHERE id = 'b-empty'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(0, cursor.getInt(0))
                assertEquals(0L, cursor.getLong(1))
                assertEquals(125000L, cursor.getLong(2))
            }

            // Verify purchase & purchase_line immutable history intact
            readable.query("SELECT purchase_number FROM purchase WHERE id = 'pur-1'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("PO-001", cursor.getString(0))
            }
            readable.query("SELECT COUNT(*) FROM purchase_line").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(2, cursor.getInt(0))
            }

            // Verify stock_batch_allocation switched to allocated_cost_total (no allocated_cost_scaled)
            val allocationColumns = tableColumns(readable, "stock_batch_allocation")
            assertTrue(allocationColumns.contains("allocated_cost_total"))
            assertFalse(allocationColumns.contains("allocated_cost_scaled"))

            // Verify purchase_correction & purchase_correction_line tables and columns exist
            assertTrue(tableExists(readable, "purchase_correction"))
            assertTrue(tableExists(readable, "purchase_correction_line"))
            val correctionCols = tableColumns(readable, "purchase_correction")
            assertTrue(correctionCols.containsAll(listOf("id", "tenant_id", "purchase_id", "correction_number", "reason", "status", "old_supplier_snapshot", "new_supplier_snapshot", "old_notes", "new_notes", "created_by", "created_at", "applied_at")))
            val correctionLineCols = tableColumns(readable, "purchase_correction_line")
            assertTrue(correctionLineCols.containsAll(listOf("id", "tenant_id", "purchase_correction_id", "purchase_line_id", "inventory_batch_id", "field_code", "old_value", "new_value", "quantity_delta", "consumed_quantity_snapshot", "remaining_quantity_before", "remaining_quantity_after", "remaining_inventory_value_delta", "consumed_cogs_delta", "ledger_id", "created_at")))

            // Verify metadata updated through migration chain to current READY
            assertEquals(
                DatabaseMigrations.CURRENT_SCHEMA_VERSION.toString(),
                metadataValue(readable, DatabaseMigrations.METADATA_KEY_SCHEMA_VERSION)
            )
            assertEquals("READY", metadataValue(readable, DatabaseMigrations.METADATA_KEY_MIGRATION_STATE))

            // Verify v3 triggers enforce non-negative cost & zero when exhausted
            val writable = migratedDb.openHelper.writableDatabase
            assertThrowsConstraint {
                writable.execSQL("UPDATE inventory_batch SET remaining_acquisition_cost_total = -1 WHERE id = 'b-full'")
            }
            assertThrowsConstraint {
                writable.execSQL("UPDATE inventory_batch SET remaining_acquisition_cost_total = 1 WHERE id = 'b-empty'")
            }
            assertThrowsConstraint {
                writable.execSQL("INSERT INTO stock_batch_allocation VALUES ('alloc-bad', 't1', 'led-1', 'b-full', 10, -500, 2000)")
            }
        } finally {
            migratedDb.close()
            dbFile.delete()
        }
    }

    @Test
    fun migration1To2To3_executesFullChainAndPreservesData() {
        val dbName = "migration_v1_to_v2_to_v3.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        dbFile.delete()

        val v1Db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        createSchemaFrom2Json(v1Db, excludeV2QueryIndices = true)
        seedV2InventoryBase(v1Db, schemaVersion = "1")
        v1Db.execSQL(
            "INSERT INTO inventory_batch VALUES ('b-full', 't1', 'i1', 'pl-1', 1000, NULL, 100, 100, 'ML', 200000, 2000000000, 1000)"
        )
        v1Db.version = DatabaseMigrations.INITIAL_SCHEMA_VERSION
        v1Db.close()

        val migratedDb = Room.databaseBuilder(context, PosParfumDatabase::class.java, dbName)
            .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .build()
        try {
            val readable = migratedDb.openHelper.readableDatabase
            assertEquals(
                DatabaseMigrations.CURRENT_SCHEMA_VERSION.toString(),
                metadataValue(readable, DatabaseMigrations.METADATA_KEY_SCHEMA_VERSION)
            )
            assertEquals("READY", metadataValue(readable, DatabaseMigrations.METADATA_KEY_MIGRATION_STATE))
            readable.query("SELECT remaining_acquisition_cost_total FROM inventory_batch WHERE id = 'b-full'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(200000L, cursor.getLong(0))
            }
            assertTrue(tableExists(readable, "purchase_correction"))
            assertTrue(tableExists(readable, "purchase_correction_line"))
            assertTrue(tableColumns(readable, "stock_batch_allocation").contains("allocated_cost_total"))

            // Confirm v2 index and append-only trigger also activated by chain
            val indices = mutableSetOf<String>()
            readable.query("SELECT name FROM sqlite_master WHERE type = 'index'").use { cursor ->
                while (cursor.moveToNext()) indices.add(cursor.getString(0))
            }
            assertTrue(indices.contains("index_inventory_batch_tenant_id_inventory_item_id_received_at"))
            assertThrowsConstraint {
                migratedDb.openHelper.writableDatabase.execSQL("DELETE FROM inventory_ledger WHERE id = 'led-1'")
            }
        } finally {
            migratedDb.close()
            dbFile.delete()
        }
    }

    @Test
    fun migration2To3_withLegacyAllocatedCostScaled_abortsAndLeavesV2Intact() {
        val dbName = "migration_v2_legacy_alloc_abort.db"
        val dbFile = context.getDatabasePath(dbName)
        val keyFile = File(context.noBackupFilesDir, "security/test_mig23_alloc_key.env")
        dbFile.delete()
        keyFile.delete()

        val v2Db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        createSchemaFrom2Json(v2Db, excludeV2QueryIndices = false)
        seedV2InventoryBase(v2Db)
        v2Db.execSQL(
            "INSERT INTO inventory_batch VALUES ('b-used', 't1', 'i1', 'pl-1', 1000, NULL, 100, 70, 'ML', 250000, 2500000000, 1000)"
        )
        v2Db.execSQL(
            "INSERT INTO stock_batch_allocation VALUES ('alloc-legacy', 't1', 'led-1', 'b-used', 30, 75000000000, 1500)"
        )
        v2Db.version = DatabaseMigrations.SCHEMA_VERSION_2
        v2Db.close()

        val keyManager = DatabaseKeyManager(
            keyProtector = TestAesKeyProtector(),
            keyStore = NoBackupFileDatabaseKeyStore(keyFile)
        )
        assertTrue(keyManager.resolveDatabaseKey(databaseExists = false) is DomainResult.Success)

        val opener = EncryptedDatabaseOpener(
            context = context,
            keyManager = keyManager,
            databaseName = dbName,
            libraryLoader = { DomainResult.Success(Unit) },
            openHelperFactoryProvider = { FrameworkSQLiteOpenHelperFactory() }
        )
        val result = opener.open()
        assertTrue(result is DomainResult.Failure)
        assertEquals(ErrorCode.MIGRATION_FAILED, (result as DomainResult.Failure).code)

        // Verify v2 database is completely intact with zero partial DDL/data mutations
        assertV2DatabaseIntact(
            dbFile = dbFile,
            expectedBatchId = "b-used",
            expectedLegacyAllocationId = "alloc-legacy"
        )
        dbFile.delete()
        keyFile.delete()
    }

    @Test
    fun migration2To3_withPartiallyConsumedBatchWithoutAllocations_abortsAndLeavesV2Intact() {
        val dbName = "migration_v2_partial_batch_abort.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.delete()

        val v2Db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        createSchemaFrom2Json(v2Db, excludeV2QueryIndices = false)
        seedV2InventoryBase(v2Db)
        v2Db.execSQL(
            "INSERT INTO inventory_batch VALUES ('b-partial', 't1', 'i1', 'pl-1', 1000, NULL, 100, 60, 'ML', 250000, 2500000000, 1000)"
        )
        v2Db.version = DatabaseMigrations.SCHEMA_VERSION_2
        v2Db.close()

        val migratedDb = Room.databaseBuilder(context, PosParfumDatabase::class.java, dbName)
            .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .build()
        try {
            migratedDb.openHelper.writableDatabase
            fail("Expected IllegalStateException aborting MIGRATION_2_3 for ambiguous partial batch")
        } catch (ex: IllegalStateException) {
            assertTrue(ex.message.orEmpty().contains("MIGRATION_2_3_ABORTED"))
        } finally {
            migratedDb.close()
        }

        assertV2DatabaseIntact(dbFile = dbFile, expectedBatchId = "b-partial", expectedLegacyAllocationId = null)
        dbFile.delete()
    }

    @Test
    fun migration2To3_withNegativeAcquisitionCost_abortsAndLeavesV2Intact() {
        val dbName = "migration_v2_negative_cost_abort.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.delete()

        val v2Db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        createSchemaFrom2Json(v2Db, excludeV2QueryIndices = false)
        seedV2InventoryBase(v2Db)
        v2Db.execSQL(
            "INSERT INTO inventory_batch VALUES ('b-neg', 't1', 'i1', 'pl-1', 1000, NULL, 100, 100, 'ML', -1000, 0, 1000)"
        )
        v2Db.version = DatabaseMigrations.SCHEMA_VERSION_2
        v2Db.close()

        val migratedDb = Room.databaseBuilder(context, PosParfumDatabase::class.java, dbName)
            .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .build()
        try {
            migratedDb.openHelper.writableDatabase
            fail("Expected IllegalStateException aborting MIGRATION_2_3 for negative acquisition cost")
        } catch (ex: IllegalStateException) {
            assertTrue(ex.message.orEmpty().contains("MIGRATION_2_3_ABORTED"))
        } finally {
            migratedDb.close()
        }

        assertV2DatabaseIntact(dbFile = dbFile, expectedBatchId = "b-neg", expectedLegacyAllocationId = null)
        dbFile.delete()
    }

    @Test
    fun v3Schema_enforcesPurchaseCorrectionAndAllocationConstraintsAndTenantIsolation() {
        val db = Room.inMemoryDatabaseBuilder(context, PosParfumDatabase::class.java)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .build()
        try {
            val w = db.openHelper.writableDatabase
            w.execSQL("INSERT INTO tenant VALUES ('t1', 'T-1', 'Store 1', 'Owner 1', '081', 'ACTIVE', 1, 1, 1)")
            w.execSQL("INSERT INTO tenant VALUES ('t2', 'T-2', 'Store 2', 'Owner 2', '082', 'ACTIVE', 1, 1, 1)")
            w.execSQL("INSERT INTO app_user VALUES ('u1', 't1', 'Owner 1', 'OWNER', 1, 1, 1)")
            w.execSQL("INSERT INTO product_catalog VALUES ('p1', 't1', 'SEED', 'Oud', NULL, 1, 1, 1)")
            w.execSQL("INSERT INTO inventory_item VALUES ('i1', 't1', 'p1', 'Bibit Oud', 'SEED', 'ML', 1, 1, 1, 1)")
            w.execSQL("INSERT INTO purchase VALUES ('pur1', 't1', 'PO-1', NULL, NULL, 1, 0, NULL, 'u1', 1, 'POSTED')")
            w.execSQL("INSERT INTO purchase_line VALUES ('pl1', 't1', 'pur1', 'i1', 100, 'ML', 100000, 0, 100000, 1)")
            w.execSQL("INSERT INTO inventory_batch VALUES ('b1', 't1', 'i1', 'pl1', 1, NULL, 100, 100, 'ML', 100000, 1000000000, 100000, 1, NULL)")
            w.execSQL("INSERT INTO inventory_ledger VALUES ('led1', 't1', 'i1', 'b1', 'PURCHASE_IN', 100, 'PURCHASE', 'pur1', NULL, NULL, 'u1', 1, 'idem-1')")

            // Valid purchase_correction + line with signed deltas
            w.execSQL("INSERT INTO purchase_correction VALUES ('pc1', 't1', 'pur1', 'COR-1', 'Koreksi harga nota', 'APPLIED', NULL, NULL, NULL, NULL, 'u1', 2, 2)")
            w.execSQL("INSERT INTO purchase_correction_line VALUES ('pcl1', 't1', 'pc1', 'pl1', 'b1', 'PURCHASE_PRICE_TOTAL', '100000', '95000', 0, 20, 80, 80, -4000, -1000, 'led1', 2)")

            // Invalid status / blank reason rejected
            assertThrowsConstraint {
                w.execSQL("INSERT INTO purchase_correction VALUES ('pc-bad-status', 't1', 'pur1', 'COR-2', 'Alasan', 'PENDING', NULL, NULL, NULL, NULL, 'u1', 3, NULL)")
            }
            assertThrowsConstraint {
                w.execSQL("INSERT INTO purchase_correction VALUES ('pc-bad-reason', 't1', 'pur1', 'COR-3', '   ', 'REJECTED', NULL, NULL, NULL, NULL, 'u1', 3, NULL)")
            }
            // Cross-tenant FK rejected on purchase_correction
            assertThrowsConstraint {
                w.execSQL("INSERT INTO purchase_correction VALUES ('pc-xt', 't2', 'pur1', 'COR-XT', 'Cross tenant', 'REJECTED', NULL, NULL, NULL, NULL, 'u1', 3, NULL)")
            }
            // Invalid field_code & negative consumed_quantity_snapshot rejected
            assertThrowsConstraint {
                w.execSQL("INSERT INTO purchase_correction_line VALUES ('pcl-bad-fc', 't1', 'pc1', 'pl1', 'b1', 'ITEM_ID', 'i1', 'i2', 0, 0, 80, 80, 0, 0, NULL, 3)")
            }
            assertThrowsConstraint {
                w.execSQL("INSERT INTO purchase_correction_line VALUES ('pcl-bad-qty', 't1', 'pc1', 'pl1', 'b1', 'QUANTITY', '100', '90', -10, -1, 80, 70, 0, 0, NULL, 3)")
            }
            // Exhausted batch with non-zero remaining cost rejected on INSERT
            w.execSQL("INSERT INTO purchase_line VALUES ('pl2', 't1', 'pur1', 'i1', 50, 'ML', 50000, 0, 50000, 1)")
            assertThrowsConstraint {
                w.execSQL("INSERT INTO inventory_batch VALUES ('b-bad-zero', 't1', 'i1', 'pl2', 1, NULL, 50, 0, 'ML', 50000, 1000000000, 5000, 1, NULL)")
            }
            // Negative allocation cost & zero quantity rejected
            assertThrowsConstraint {
                w.execSQL("INSERT INTO stock_batch_allocation VALUES ('alloc-neg', 't1', 'led1', 'b1', 10, -1, 3)")
            }
            assertThrowsConstraint {
                w.execSQL("INSERT INTO stock_batch_allocation VALUES ('alloc-zero', 't1', 'led1', 'b1', 0, 100, 3)")
            }
            // Valid allocation succeeds
            w.execSQL("INSERT INTO stock_batch_allocation VALUES ('alloc-ok', 't1', 'led1', 'b1', 10, 10000, 3)")
        } finally {
            db.close()
        }
    }

    private fun assertV2DatabaseIntact(
        dbFile: File,
        expectedBatchId: String,
        expectedLegacyAllocationId: String?
    ) {
        val intactDb = SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READONLY)
        try {
            assertEquals(DatabaseMigrations.SCHEMA_VERSION_2, intactDb.version)
            intactDb.rawQuery("SELECT value FROM app_metadata WHERE `key` = 'schema_version'", null).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("2", cursor.getString(0))
            }
            intactDb.rawQuery("SELECT value FROM app_metadata WHERE `key` = 'migration_state'", null).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("READY", cursor.getString(0))
            }
            intactDb.rawQuery("SELECT id FROM inventory_batch WHERE id = ?", arrayOf(expectedBatchId)).use { cursor ->
                assertTrue(cursor.moveToFirst())
            }
            assertFalse(rawTableColumns(intactDb, "inventory_batch").contains("remaining_acquisition_cost_total"))
            assertTrue(rawTableColumns(intactDb, "stock_batch_allocation").contains("allocated_cost_scaled"))
            assertFalse(rawTableColumns(intactDb, "stock_batch_allocation").contains("allocated_cost_total"))
            assertFalse(rawTableExists(intactDb, "purchase_correction"))
            assertFalse(rawTableExists(intactDb, "purchase_correction_line"))
            if (expectedLegacyAllocationId != null) {
                intactDb.rawQuery(
                    "SELECT allocated_cost_scaled FROM stock_batch_allocation WHERE id = ?",
                    arrayOf(expectedLegacyAllocationId)
                ).use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    assertEquals(75_000_000_000L, cursor.getLong(0))
                }
            }
        } finally {
            intactDb.close()
        }
    }

    private fun seedV2InventoryBase(db: SQLiteDatabase, schemaVersion: String = "2") {
        db.execSQL("PRAGMA foreign_keys = ON")
        db.execSQL("INSERT INTO app_metadata (`key`, `value`, `updated_at`) VALUES ('schema_version', '$schemaVersion', 1000)")
        db.execSQL("INSERT INTO app_metadata (`key`, `value`, `updated_at`) VALUES ('migration_state', 'READY', 1000)")
        db.execSQL("INSERT INTO tenant VALUES ('t1', 'T-MIG', 'Toko Uji', 'Owner', '08123', 'ACTIVE', 1000, 1000, 1000)")
        db.execSQL("INSERT INTO app_user VALUES ('u1', 't1', 'Owner', 'OWNER', 1, 1000, 1000)")
        db.execSQL("INSERT INTO product_catalog VALUES ('p1', 't1', 'SEED', 'Oud Royal', 'Zara', 1, 1000, 1000)")
        db.execSQL("INSERT INTO inventory_item VALUES ('i1', 't1', 'p1', 'Bibit Oud Royal', 'SEED', 'ML', 1, 1, 1000, 1000)")
        db.execSQL("INSERT INTO purchase VALUES ('pur-1', 't1', 'PO-001', NULL, 'Supplier A', 1000, 0, 'Catatan awal', 'u1', 1000, 'POSTED')")
        db.execSQL("INSERT INTO purchase_line VALUES ('pl-1', 't1', 'pur-1', 'i1', 100, 'ML', 250000, 0, 250000, 1000)")
        db.execSQL("INSERT INTO purchase_line VALUES ('pl-2', 't1', 'pur-1', 'i1', 50, 'ML', 125000, 0, 125000, 900)")
        db.execSQL("INSERT INTO inventory_ledger VALUES ('led-1', 't1', 'i1', NULL, 'PURCHASE_IN', 100, 'PURCHASE', 'pur-1', NULL, NULL, 'u1', 1000, 'idem-v2-1')")
    }

    private fun createSchemaFrom2Json(target: SQLiteDatabase, excludeV2QueryIndices: Boolean) {
        val excludedIndices = if (excludeV2QueryIndices) {
            setOf(
                "index_product_alias_tenant_id_normalized_alias",
                "index_inventory_item_tenant_id_inventory_category",
                "index_inventory_batch_tenant_id_inventory_item_id_received_at",
                "index_inventory_ledger_tenant_id_inventory_item_id_occurred_at",
                "index_sale_transaction_tenant_id_settled_at",
                "index_discount_application_tenant_id_transaction_id",
                "index_sale_line_tenant_id_transaction_id",
                "index_payment_tenant_id_transaction_id",
                "index_refund_tenant_id_transaction_id",
                "index_cash_session_tenant_id_cashier_user_id_status",
                "index_audit_log_tenant_id_occurred_at"
            )
        } else {
            emptySet()
        }
        val schemaFile = listOf(
            File("schemas/com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase/2.json"),
            File("app/schemas/com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase/2.json")
        ).firstOrNull { it.exists() }
            ?: error("Exported Room schema 2.json not found.")

        val root = JSONObject(schemaFile.readText())
        val entities = root.getJSONObject("database").getJSONArray("entities")
        for (i in 0 until entities.length()) {
            val entity = entities.getJSONObject(i)
            val tableName = entity.getString("tableName")
            val createSql = entity.getString("createSql").replace("\${TABLE_NAME}", tableName)
            target.execSQL(createSql)
            val indices = entity.optJSONArray("indices") ?: continue
            for (j in 0 until indices.length()) {
                val index = indices.getJSONObject(j)
                if (index.getString("name") in excludedIndices) continue
                val indexSql = index.getString("createSql").replace("\${TABLE_NAME}", tableName)
                target.execSQL(indexSql)
            }
        }
        val identityHash = root.getJSONObject("database").getString("identityHash")
        target.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
        target.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '$identityHash')")
    }

    private fun tableExists(db: androidx.sqlite.db.SupportSQLiteDatabase, table: String): Boolean =
        db.query("SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?", arrayOf(table)).use { it.moveToFirst() }

    private fun rawTableExists(db: SQLiteDatabase, table: String): Boolean =
        db.rawQuery("SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?", arrayOf(table)).use { it.moveToFirst() }

    private fun tableColumns(db: androidx.sqlite.db.SupportSQLiteDatabase, table: String): Set<String> {
        val cols = mutableSetOf<String>()
        db.query("PRAGMA table_info(`$table`)").use { cursor ->
            val idx = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) cols.add(cursor.getString(idx))
        }
        return cols
    }

    private fun rawTableColumns(db: SQLiteDatabase, table: String): Set<String> {
        val cols = mutableSetOf<String>()
        db.rawQuery("PRAGMA table_info(`$table`)", null).use { cursor ->
            val idx = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) cols.add(cursor.getString(idx))
        }
        return cols
    }

    private fun metadataValue(db: androidx.sqlite.db.SupportSQLiteDatabase, key: String): String? =
        db.query("SELECT `value` FROM app_metadata WHERE `key` = ?", arrayOf(key)).use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }

    private fun assertThrowsConstraint(block: () -> Unit) {
        try {
            block()
            fail("Expected SQLiteConstraintException to be thrown")
        } catch (_: SQLiteConstraintException) {
            // Expected
        }
    }

    private class TestAesKeyProtector : LocalKeyProtector {
        private val secretKey: SecretKey = KeyGenerator.getInstance("AES").apply {
            init(256, SecureRandom())
        }.generateKey()

        override fun protect(plaintextSecret: ByteArray): DomainResult<ProtectedKeyMaterial> {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            return DomainResult.Success(ProtectedKeyMaterial(cipher.iv, cipher.doFinal(plaintextSecret)))
        }

        override fun unprotect(protectedMaterial: ProtectedKeyMaterial): DomainResult<ByteArray> {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, protectedMaterial.iv))
            return DomainResult.Success(cipher.doFinal(protectedMaterial.ciphertext))
        }
    }
}
