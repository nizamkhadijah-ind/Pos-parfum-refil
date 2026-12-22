package com.sumberbarokah.posparfumrefill.data.local.migration

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Migration5To6Test {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun migration5To6_addsCartLineWashSnapshotColumnsPreservesRowsAndInstallsTriggers() {
        val dbName = "migration_v5_to_v6.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        dbFile.delete()

        val v5Db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        createSchemaFrom5Json(v5Db)
        v5Db.execSQL(
            "INSERT INTO tenant VALUES ('t1', 'TK-1', 'Toko V5', 'Owner', '08123', 'ACTIVE', 1000, 1000, 1000)"
        )
        v5Db.execSQL(
            "INSERT INTO app_user VALUES ('u1', 't1', 'Kasir 1', 'CASHIER', 1, 1000, 1000)"
        )
        v5Db.execSQL(
            "INSERT INTO product_catalog VALUES ('p1', 't1', 'BOTTLE', 'Botol Kaca 30ml', 'Lokal', 1, 1000, 1000)"
        )
        v5Db.execSQL(
            "INSERT INTO cart VALUES ('c1', 't1', 'u1', 'ACTIVE', 1000, 1000)"
        )
        v5Db.execSQL(
            "INSERT INTO cart_line VALUES ('cl1', 't1', 'c1', 1, 'BOTTLE', 'p1', NULL, 2, 'UNIT', 5000, 10000, NULL, NULL, NULL, 0, NULL, 1000)"
        )
        v5Db.execSQL(
            "INSERT OR REPLACE INTO app_metadata VALUES ('schema_version', '5', 1000)"
        )
        v5Db.execSQL(
            "INSERT OR REPLACE INTO app_metadata VALUES ('migration_state', 'READY', 1000)"
        )
        v5Db.version = DatabaseMigrations.SCHEMA_VERSION_5
        v5Db.close()

        val migratedDb = Room.databaseBuilder(context, PosParfumDatabase::class.java, dbName)
            .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .build()

        try {
            val readable = migratedDb.openHelper.readableDatabase
            val cols = tableColumns(readable, "cart_line")
            assertTrue(
                cols.containsAll(
                    listOf(
                        "methanol_wash_service_code",
                        "methanol_wash_service_name_snapshot",
                        "methanol_wash_ml_per_bottle_snapshot",
                        "methanol_wash_bottle_count_snapshot",
                        "methanol_wash_total_ml_snapshot"
                    )
                )
            )
            assertEquals(
                DatabaseMigrations.CURRENT_SCHEMA_VERSION.toString(),
                metadataValue(readable, DatabaseMigrations.METADATA_KEY_SCHEMA_VERSION)
            )
            assertEquals("READY", metadataValue(readable, DatabaseMigrations.METADATA_KEY_MIGRATION_STATE))

            // Existing v5 cart_line row preserved with safe defaults
            readable.query(
                """
                SELECT quantity, subtotal, methanol_wash_enabled,
                       methanol_wash_service_code, methanol_wash_service_name_snapshot,
                       methanol_wash_ml_per_bottle_snapshot, methanol_wash_bottle_count_snapshot,
                       methanol_wash_total_ml_snapshot
                FROM cart_line WHERE id = 'cl1'
                """.trimIndent()
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(2, cursor.getInt(0))
                assertEquals(10000L, cursor.getLong(1))
                assertEquals(0, cursor.getInt(2))
                assertNull(cursor.getString(3))
                assertNull(cursor.getString(4))
                assertEquals(0, cursor.getInt(5))
                assertEquals(0, cursor.getInt(6))
                assertEquals(0, cursor.getInt(7))
            }

            // V6 triggers enforce snapshot integrity
            val writable = migratedDb.openHelper.writableDatabase
            // Valid wash snapshot for BOTTLE qty=2, 5 ml/bottle => 10 ml
            writable.execSQL(
                """
                UPDATE cart_line
                SET methanol_wash_enabled = 1,
                    methanol_wash_service_code = 'METHANOL_WASH',
                    methanol_wash_service_name_snapshot = 'Cuci Botol dengan Metanol',
                    methanol_wash_ml_per_bottle_snapshot = 5,
                    methanol_wash_bottle_count_snapshot = 2,
                    methanol_wash_total_ml_snapshot = 10,
                    customer_label = 'Cuci botol gratis'
                WHERE id = 'cl1'
                """.trimIndent()
            )
            // Invalid: total != ml * bottle_count
            assertThrowsConstraint {
                writable.execSQL(
                    "UPDATE cart_line SET methanol_wash_total_ml_snapshot = 99 WHERE id = 'cl1'"
                )
            }
            // Invalid: BOTTLE bottle_count != quantity
            assertThrowsConstraint {
                writable.execSQL(
                    "UPDATE cart_line SET methanol_wash_bottle_count_snapshot = 1, methanol_wash_total_ml_snapshot = 5 WHERE id = 'cl1'"
                )
            }
            // Invalid: disabled row with nonzero snapshot
            assertThrowsConstraint {
                writable.execSQL(
                    "UPDATE cart_line SET methanol_wash_enabled = 0, methanol_wash_total_ml_snapshot = 10 WHERE id = 'cl1'"
                )
            }
            // Invalid: non-wash item type PURE_SEED with wash enabled
            assertThrowsConstraint {
                writable.execSQL(
                    """
                    INSERT INTO cart_line (
                        id, tenant_id, cart_id, line_order, item_type, product_id, inventory_item_id,
                        quantity, unit_type, unit_price_snapshot, subtotal, recipe_id,
                        container_capacity_ml, actual_fill_ml, methanol_wash_enabled,
                        customer_label, created_at,
                        methanol_wash_service_code, methanol_wash_service_name_snapshot,
                        methanol_wash_ml_per_bottle_snapshot, methanol_wash_bottle_count_snapshot,
                        methanol_wash_total_ml_snapshot
                    ) VALUES (
                        'cl-bad', 't1', 'c1', 2, 'PURE_SEED', 'p1', NULL, 5, 'ML',
                        2000, 10000, NULL, NULL, NULL, 1,
                        'Cuci botol gratis', 1000,
                        'METHANOL_WASH', 'Cuci Botol dengan Metanol', 5, 5, 25
                    )
                    """.trimIndent()
                )
            }
            // Invalid: REFILL with bottle_count != 1
            assertThrowsConstraint {
                writable.execSQL(
                    """
                    INSERT INTO cart_line (
                        id, tenant_id, cart_id, line_order, item_type, product_id, inventory_item_id,
                        quantity, unit_type, unit_price_snapshot, subtotal, recipe_id,
                        container_capacity_ml, actual_fill_ml, methanol_wash_enabled,
                        customer_label, created_at,
                        methanol_wash_service_code, methanol_wash_service_name_snapshot,
                        methanol_wash_ml_per_bottle_snapshot, methanol_wash_bottle_count_snapshot,
                        methanol_wash_total_ml_snapshot
                    ) VALUES (
                        'cl-bad-refill', 't1', 'c1', 3, 'REFILL', 'p1', NULL, 1, 'ML',
                        2000, 60000, NULL, 30, 30, 1,
                        'Cuci botol gratis', 1000,
                        'METHANOL_WASH', 'Cuci Botol dengan Metanol', 5, 2, 10
                    )
                    """.trimIndent()
                )
            }
        } finally {
            migratedDb.close()
            dbFile.delete()
        }
    }

    private fun createSchemaFrom5Json(db: SQLiteDatabase) {
        val candidates = listOf(
            File("schemas/com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase/5.json"),
            File("app/schemas/com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase/5.json")
        )
        val schemaFile = candidates.firstOrNull { it.exists() }
            ?: error("Schema file 5.json not found.")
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

    private fun tableColumns(db: androidx.sqlite.db.SupportSQLiteDatabase, table: String): Set<String> {
        val cols = mutableSetOf<String>()
        db.query("PRAGMA table_info(`$table`)").use { cursor ->
            val idx = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) cols.add(cursor.getString(idx))
        }
        return cols
    }

    private fun metadataValue(db: androidx.sqlite.db.SupportSQLiteDatabase, key: String): String? =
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
