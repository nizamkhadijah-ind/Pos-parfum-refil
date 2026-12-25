package com.sumberbarokah.posparfumrefill.data.local.migration

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Migration10To11Test {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun migration10To11_createsExactT18TablesPreservesV10DataAndEnforcesTriggers() {
        val dbName = "migration_v10_to_v11.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        dbFile.delete()

        val v9Db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            createSchemaFrom9Json(v9Db)
            v9Db.execSQL("INSERT INTO tenant VALUES ('t1', 'TK-1', 'Toko V10', 'Owner', '08123', 'ACTIVE', 1000, 1000, 1000)")
            v9Db.execSQL("INSERT INTO tenant VALUES ('t2', 'TK-2', 'Toko V10 B', 'Owner B', '08124', 'ACTIVE', 1000, 1000, 1000)")
            v9Db.execSQL("INSERT INTO app_user VALUES ('u1', 't1', 'Owner 1', 'OWNER', 1, 1000, 1000)")
            v9Db.execSQL("INSERT INTO app_user VALUES ('u2', 't2', 'Owner 2', 'OWNER', 1, 1000, 1000)")
            v9Db.execSQL("INSERT INTO inventory_item VALUES ('inv1', 't1', NULL, 'Bibit Baccarat', 'SEED', 'ML', 1, 1, 1000, 1000)")
            v9Db.execSQL("INSERT INTO inventory_item VALUES ('inv2', 't2', NULL, 'Bibit Oud', 'SEED', 'ML', 1, 1, 1000, 1000)")
            v9Db.execSQL(
                """
                INSERT INTO inventory_ledger (
                    id, tenant_id, inventory_item_id, batch_id, movement_type, quantity_delta,
                    reference_type, reference_id, reason_category, reason, actor_user_id, occurred_at, idempotency_key
                ) VALUES (
                    'led1', 't1', 'inv1', NULL, 'PURCHASE_IN', 100,
                    'PURCHASE', 'pur1', NULL, 'Stok awal', 'u1', 1500, 'idem-v10-led1'
                )
                """.trimIndent()
            )
            v9Db.execSQL("INSERT OR REPLACE INTO app_metadata VALUES ('schema_version', '9', 1000)")
            v9Db.execSQL("INSERT OR REPLACE INTO app_metadata VALUES ('migration_state', 'READY', 1000)")
            v9Db.version = DatabaseMigrations.SCHEMA_VERSION_9
        } finally {
            v9Db.close()
        }

        // Advance the legitimate v9 baseline to v10 using the real MIGRATION_9_10 implementation
        // (avoids depending on an unversioned 10.json schema artifact).
        val v10Helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(DatabaseMigrations.SCHEMA_VERSION_10) {
                        override fun onConfigure(db: SupportSQLiteDatabase) {
                            db.setForeignKeyConstraintsEnabled(true)
                        }

                        override fun onCreate(db: SupportSQLiteDatabase) {
                            error("Expected existing v9 database fixture for Migration10To11Test.")
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                            check(
                                oldVersion == DatabaseMigrations.SCHEMA_VERSION_9 &&
                                    newVersion == DatabaseMigrations.SCHEMA_VERSION_10
                            ) {
                                "Unexpected migration range in v10 fixture setup: $oldVersion -> $newVersion"
                            }
                            DatabaseMigrations.MIGRATION_9_10.migrate(db)
                        }
                    }
                )
                .build()
        )
        try {
            val v10Db = v10Helper.writableDatabase
            assertEquals(DatabaseMigrations.SCHEMA_VERSION_10, v10Db.version)
            assertEquals(
                DatabaseMigrations.SCHEMA_VERSION_10.toString(),
                metadataValue(v10Db, DatabaseMigrations.METADATA_KEY_SCHEMA_VERSION)
            )
            assertEquals(
                DatabaseMigrations.MIGRATION_STATE_READY,
                metadataValue(v10Db, DatabaseMigrations.METADATA_KEY_MIGRATION_STATE)
            )
        } finally {
            v10Helper.close()
        }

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
            assertEquals(
                DatabaseMigrations.MIGRATION_STATE_READY,
                metadataValue(readable, DatabaseMigrations.METADATA_KEY_MIGRATION_STATE)
            )

            // Pre-existing v10 rows preserved
            readable.query("SELECT item_name FROM inventory_item WHERE id = 'inv1'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Bibit Baccarat", cursor.getString(0))
            }
            readable.query("SELECT quantity_delta FROM inventory_ledger WHERE id = 'led1'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(100, cursor.getInt(0))
            }

            // Exact columns per docs/03-DATABASE-SCHEMA.md §6.8 & §6.9
            assertEquals(
                listOf("id", "tenant_id", "started_at", "completed_at", "status", "created_by", "approved_by", "approved_at", "reason"),
                tableColumns(readable, "stock_opname")
            )
            assertEquals(
                listOf(
                    "id",
                    "tenant_id",
                    "stock_opname_id",
                    "inventory_item_id",
                    "system_quantity_snapshot",
                    "physical_quantity",
                    "variance",
                    "reconciled_quantity"
                ),
                tableColumns(readable, "stock_opname_line")
            )
            assertEquals(
                listOf(
                    "id",
                    "tenant_id",
                    "inventory_item_id",
                    "quantity",
                    "reason_category",
                    "reason_detail",
                    "requested_by",
                    "approved_by",
                    "approved_at",
                    "ledger_id"
                ),
                tableColumns(readable, "non_sale_stock_out")
            )

            // Verify T18 indexes and foreign key integrity after 9 -> 10 -> 11
            assertTrue(
                tableIndexes(readable, "stock_opname").containsAll(
                    listOf(
                        "index_stock_opname_tenant_id_id",
                        "index_stock_opname_tenant_id_status_started_at",
                        "index_stock_opname_tenant_id_created_by",
                        "index_stock_opname_tenant_id_approved_by"
                    )
                )
            )
            assertTrue(
                tableIndexes(readable, "stock_opname_line").containsAll(
                    listOf(
                        "index_stock_opname_line_tenant_id_id",
                        "index_stock_opname_line_tenant_id_stock_opname_id_inventory_item_id",
                        "index_stock_opname_line_tenant_id_inventory_item_id"
                    )
                )
            )
            assertTrue(
                tableIndexes(readable, "non_sale_stock_out").containsAll(
                    listOf(
                        "index_non_sale_stock_out_tenant_id_id",
                        "index_non_sale_stock_out_tenant_id_inventory_item_id",
                        "index_non_sale_stock_out_tenant_id_requested_by",
                        "index_non_sale_stock_out_tenant_id_approved_by",
                        "index_non_sale_stock_out_tenant_id_ledger_id"
                    )
                )
            )
            readable.query("PRAGMA foreign_key_check").use { cursor ->
                assertTrue("Expected no foreign key violations after migration", !cursor.moveToFirst())
            }

            val writable = migratedDb.openHelper.writableDatabase

            // Invalid status rejected by CHECK trigger
            assertThrowsConstraint {
                writable.execSQL(
                    """
                    INSERT INTO stock_opname (id, tenant_id, started_at, completed_at, status, created_by, approved_by, approved_at, reason)
                    VALUES ('so-bad', 't1', 2000, NULL, 'UNKNOWN_STATUS', 'u1', NULL, NULL, 'Bad')
                    """.trimIndent()
                )
            }

            // Cross-tenant FK rejected
            writable.execSQL(
                """
                INSERT INTO stock_opname (id, tenant_id, started_at, completed_at, status, created_by, approved_by, approved_at, reason)
                VALUES ('so1', 't1', 2000, NULL, 'IN_PROGRESS', 'u1', NULL, NULL, 'Opname bulanan')
                """.trimIndent()
            )
            assertThrowsConstraint {
                writable.execSQL(
                    """
                    INSERT INTO stock_opname_line (id, tenant_id, stock_opname_id, inventory_item_id, system_quantity_snapshot, physical_quantity, variance, reconciled_quantity)
                    VALUES ('sol-bad', 't1', 'so1', 'inv2', 10, NULL, NULL, NULL)
                    """.trimIndent()
                )
            }

            // Valid line inserted, then negative physical count rejected
            assertThrowsConstraint {
                writable.execSQL(
                    """
                    INSERT INTO stock_opname_line (id, tenant_id, stock_opname_id, inventory_item_id, system_quantity_snapshot, physical_quantity, variance, reconciled_quantity)
                    VALUES ('sol-neg', 't1', 'so1', 'inv1', 100, -1, NULL, NULL)
                    """.trimIndent()
                )
            }

            writable.execSQL(
                """
                INSERT INTO stock_opname_line (id, tenant_id, stock_opname_id, inventory_item_id, system_quantity_snapshot, physical_quantity, variance, reconciled_quantity)
                VALUES ('sol1', 't1', 'so1', 'inv1', 100, 98, -2, 98)
                """.trimIndent()
            )

            // No-delete append-only triggers
            assertThrowsConstraint {
                writable.execSQL("DELETE FROM stock_opname_line WHERE id = 'sol1'")
            }
            assertThrowsConstraint {
                writable.execSQL("DELETE FROM stock_opname WHERE id = 'so1'")
            }

            // Finalize opname -> subsequent updates blocked
            writable.execSQL(
                """
                UPDATE stock_opname
                SET status = 'APPROVED', completed_at = 2500, approved_by = 'u1', approved_at = 3000
                WHERE id = 'so1'
                """.trimIndent()
            )
            assertThrowsConstraint {
                writable.execSQL("UPDATE stock_opname SET reason = 'Changed' WHERE id = 'so1'")
            }
            assertThrowsConstraint {
                writable.execSQL("UPDATE stock_opname_line SET physical_quantity = 90 WHERE id = 'sol1'")
            }

            // Non-sale stock out checks: qty <= 0, invalid category, delete blocked, approved immutability
            assertThrowsConstraint {
                writable.execSQL(
                    """
                    INSERT INTO non_sale_stock_out (id, tenant_id, inventory_item_id, quantity, reason_category, reason_detail, requested_by, approved_by, approved_at, ledger_id)
                    VALUES ('ns-bad-q', 't1', 'inv1', 0, 'DAMAGED_SPILL', 'Zero', 'u1', NULL, NULL, NULL)
                    """.trimIndent()
                )
            }
            assertThrowsConstraint {
                writable.execSQL(
                    """
                    INSERT INTO non_sale_stock_out (id, tenant_id, inventory_item_id, quantity, reason_category, reason_detail, requested_by, approved_by, approved_at, ledger_id)
                    VALUES ('ns-bad-cat', 't1', 'inv1', 5, 'INVALID_CAT', 'Bad', 'u1', NULL, NULL, NULL)
                    """.trimIndent()
                )
            }
            writable.execSQL(
                """
                INSERT INTO non_sale_stock_out (id, tenant_id, inventory_item_id, quantity, reason_category, reason_detail, requested_by, approved_by, approved_at, ledger_id)
                VALUES ('ns1', 't1', 'inv1', 5, 'DAMAGED_SPILL', 'Botol pecah', 'u1', NULL, NULL, NULL)
                """.trimIndent()
            )
            assertThrowsConstraint {
                writable.execSQL("DELETE FROM non_sale_stock_out WHERE id = 'ns1'")
            }
            writable.execSQL(
                """
                UPDATE non_sale_stock_out
                SET approved_by = 'u1', approved_at = 3500, ledger_id = 'led1'
                WHERE id = 'ns1'
                """.trimIndent()
            )
            assertThrowsConstraint {
                writable.execSQL("UPDATE non_sale_stock_out SET reason_detail = 'Tampered' WHERE id = 'ns1'")
            }
        } finally {
            migratedDb.close()
            dbFile.delete()
        }
    }

    private fun createSchemaFrom9Json(db: SQLiteDatabase) {
        val candidates = listOf(
            File("schemas/com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase/9.json"),
            File("app/schemas/com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase/9.json")
        )
        val schemaFile = candidates.firstOrNull { it.exists() }
            ?: error("Schema file 9.json not found.")
        val root = JSONObject(schemaFile.readText())
        val database = root.getJSONObject("database")
        val entities = database.getJSONArray("entities")
        for (i in 0 until entities.length()) {
            val entity = entities.getJSONObject(i)
            val tableName = entity.getString("tableName")
            val createSql = entity.getString("createSql").replace("\${TABLE_NAME}", tableName)
            db.execSQL(createSql)
            val indices = entity.optJSONArray("indices") ?: continue
            for (j in 0 until indices.length()) {
                val indexSql = indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", tableName)
                db.execSQL(indexSql)
            }
        }
        val setupQueries = database.optJSONArray("setupQueries") ?: return
        for (i in 0 until setupQueries.length()) {
            db.execSQL(setupQueries.getString(i))
        }
    }

    private fun tableColumns(db: SupportSQLiteDatabase, table: String): List<String> {
        val result = mutableListOf<String>()
        db.query("PRAGMA table_info($table)").use { cursor ->
            val nameIdx = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) {
                result.add(cursor.getString(nameIdx))
            }
        }
        return result
    }

    private fun tableIndexes(db: SupportSQLiteDatabase, table: String): Set<String> {
        val result = mutableSetOf<String>()
        db.query("PRAGMA index_list($table)").use { cursor ->
            val nameIdx = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) {
                result.add(cursor.getString(nameIdx))
            }
        }
        return result
    }

    private fun metadataValue(db: SupportSQLiteDatabase, key: String): String? =
        db.query("SELECT value FROM app_metadata WHERE `key` = ?", arrayOf(key)).use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }

    private fun assertThrowsConstraint(block: () -> Unit) {
        var threw = false
        try {
            block()
        } catch (_: SQLiteConstraintException) {
            threw = true
        }
        assertTrue("Expected SQLiteConstraintException", threw)
    }
}
