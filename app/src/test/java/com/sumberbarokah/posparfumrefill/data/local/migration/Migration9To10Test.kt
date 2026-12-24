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
class Migration9To10Test {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun migration9To10_addsBisiVolumeColumnsPreservesNullDefaultAndEnforcesPositiveConstraint() {
        val dbName = "migration_v9_to_v10.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        dbFile.delete()

        val v9Db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        createSchemaFrom9Json(v9Db)
        v9Db.execSQL("INSERT INTO tenant VALUES ('t1', 'TK-1', 'Toko V9', 'Owner', '08123', 'ACTIVE', 1000, 1000, 1000)")
        v9Db.execSQL("INSERT INTO app_user VALUES ('u1', 't1', 'Owner 1', 'OWNER', 1, 1000, 1000)")
        v9Db.execSQL("INSERT INTO customer_profile VALUES ('c1', 't1', 'CST000001', 'Ani', '6281234567890', NULL, 0, 1, NULL, 1000, 1000)")
        v9Db.execSQL("INSERT INTO cart VALUES ('cart1', 't1', 'u1', 'COMPLETED', 1000, 1000)")
        v9Db.execSQL("INSERT INTO checkout_attempt VALUES ('ca1', 't1', 'cart1', 'idem-1', 'hash-1', 'SUCCEEDED', 'tx1', NULL, 1000, 1000)")
        v9Db.execSQL(
            """
            INSERT INTO sale_transaction (
                id, tenant_id, transaction_number, cart_id, checkout_attempt_id,
                customer_id, customer_member_number_snapshot, customer_name_snapshot, customer_contact_snapshot,
                cashier_user_id, cashier_name_snapshot, store_name_snapshot, store_address_snapshot, store_phone_snapshot,
                status, gross_total, discount_total, grand_total, settled_at, created_at
            ) VALUES (
                'tx1', 't1', 'TRX-20261224-000001', 'cart1', 'ca1',
                'c1', 'CST000001', 'Ani', '6281234567890',
                'u1', 'Owner 1', 'Toko V9', NULL, NULL,
                'SETTLED', 50000, 0, 50000, 2000, 2000
            )
            """.trimIndent()
        )
        // v9 loyalty_config without bisi_max_free_refill_ml
        v9Db.execSQL(
            """
            INSERT INTO loyalty_config (
                tenant_id, points_enabled, earn_spend_unit_rupiah, points_per_spend_unit,
                redeem_point_value_rupiah, reward_catalog_label, reward_points_cost,
                point_expiry_days, bisi_enabled, bisi_required_visits, bisi_reward_label,
                updated_by, updated_at
            ) VALUES (
                't1', 0, 10000, 1, 0, NULL, 0, NULL, 1, 10, 'Gratis 1x Refill (BISI)', 'u1', 1500
            )
            """.trimIndent()
        )
        // v9 loyalty_reward_ledger without snapshot columns
        v9Db.execSQL(
            """
            INSERT INTO loyalty_reward_ledger (
                id, tenant_id, customer_id, program_code, reward_type, reward_delta,
                reward_label_snapshot, source_transaction_id, source_refund_id, cycle_number,
                reason, actor_user_id, occurred_at, idempotency_key
            ) VALUES (
                'lr-v9', 't1', 'c1', 'BISI', 'EARN', 1,
                'Gratis 1x Refill (BISI)', 'tx1', NULL, 1,
                'Siklus 1', 'u1', 2000, 'key-v9-1'
            )
            """.trimIndent()
        )
        v9Db.execSQL("INSERT OR REPLACE INTO app_metadata VALUES ('schema_version', '9', 1000)")
        v9Db.execSQL("INSERT OR REPLACE INTO app_metadata VALUES ('migration_state', 'READY', 1000)")
        v9Db.version = DatabaseMigrations.SCHEMA_VERSION_9
        v9Db.close()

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

            // Existing v9 loyalty_config row preserved with NULL bisi_max_free_refill_ml (no system default)
            readable.query(
                "SELECT bisi_required_visits, bisi_max_free_refill_ml FROM loyalty_config WHERE tenant_id = 't1'"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(10, cursor.getInt(0))
                assertTrue(cursor.isNull(1))
            }

            // Existing v9 loyalty_reward_ledger row preserved with NULL snapshot columns
            readable.query(
                """
                SELECT reward_delta, bisi_max_free_refill_ml_snapshot, free_refill_ml_snapshot,
                       total_refill_ml_snapshot, paid_excess_ml_snapshot
                FROM loyalty_reward_ledger WHERE id = 'lr-v9'
                """.trimIndent()
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1L, cursor.getLong(0))
                assertTrue(cursor.isNull(1))
                assertTrue(cursor.isNull(2))
                assertTrue(cursor.isNull(3))
                assertTrue(cursor.isNull(4))
            }

            val writable = migratedDb.openHelper.writableDatabase
            // Non-positive bisi_max_free_refill_ml MUST fail trigger check
            assertThrowsConstraint {
                writable.execSQL("UPDATE loyalty_config SET bisi_max_free_refill_ml = 0 WHERE tenant_id = 't1'")
            }
            assertThrowsConstraint {
                writable.execSQL("UPDATE loyalty_config SET bisi_max_free_refill_ml = -15 WHERE tenant_id = 't1'")
            }

            // Positive bisi_max_free_refill_ml succeeds, and resetting to NULL is allowed
            writable.execSQL("UPDATE loyalty_config SET bisi_max_free_refill_ml = 30 WHERE tenant_id = 't1'")
            readable.query("SELECT bisi_max_free_refill_ml FROM loyalty_config WHERE tenant_id = 't1'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(30, cursor.getInt(0))
            }
            writable.execSQL("UPDATE loyalty_config SET bisi_max_free_refill_ml = NULL WHERE tenant_id = 't1'")
            assertNull(
                readable.query("SELECT bisi_max_free_refill_ml FROM loyalty_config WHERE tenant_id = 't1'").use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    if (cursor.isNull(0)) null else cursor.getInt(0)
                }
            )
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
