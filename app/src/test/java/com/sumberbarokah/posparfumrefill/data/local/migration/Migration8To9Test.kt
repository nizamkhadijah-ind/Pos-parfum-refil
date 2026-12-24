package com.sumberbarokah.posparfumrefill.data.local.migration

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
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
class Migration8To9Test {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun migration8To9_createsT17TablesPreservesV8DataAndInstallsAppendOnlyTriggers() {
        val dbName = "migration_v8_to_v9.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        dbFile.delete()

        val v8Db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        createSchemaFrom8Json(v8Db)
        v8Db.execSQL("INSERT INTO tenant VALUES ('t1', 'TK-1', 'Toko V8', 'Owner', '08123', 'ACTIVE', 1000, 1000, 1000)")
        v8Db.execSQL("INSERT INTO tenant VALUES ('t2', 'TK-2', 'Toko V8 B', 'Owner B', '08999', 'ACTIVE', 1000, 1000, 1000)")
        v8Db.execSQL("INSERT INTO app_user VALUES ('u1', 't1', 'Owner 1', 'OWNER', 1, 1000, 1000)")
        v8Db.execSQL("INSERT INTO customer_profile VALUES ('c1', 't1', 'CST000001', 'Ani', '6281234567890', NULL, 0, 1, NULL, 1000, 1000)")
        v8Db.execSQL("INSERT INTO cart VALUES ('cart1', 't1', 'u1', 'COMPLETED', 1000, 1000)")
        v8Db.execSQL("INSERT INTO checkout_attempt VALUES ('ca1', 't1', 'cart1', 'idem-1', 'hash-1', 'SUCCEEDED', 'tx1', NULL, 1000, 1000)")
        v8Db.execSQL(
            """
            INSERT INTO sale_transaction (
                id, tenant_id, transaction_number, cart_id, checkout_attempt_id,
                customer_id, customer_member_number_snapshot, customer_name_snapshot, customer_contact_snapshot,
                cashier_user_id, cashier_name_snapshot, store_name_snapshot, store_address_snapshot, store_phone_snapshot,
                status, gross_total, discount_total, grand_total, settled_at, created_at
            ) VALUES (
                'tx1', 't1', 'TRX-20261224-000001', 'cart1', 'ca1',
                'c1', 'CST000001', 'Ani', '6281234567890',
                'u1', 'Owner 1', 'Toko V8', NULL, NULL,
                'SETTLED', 50000, 0, 50000, 2000, 2000
            )
            """.trimIndent()
        )
        v8Db.execSQL("INSERT OR REPLACE INTO app_metadata VALUES ('schema_version', '8', 1000)")
        v8Db.execSQL("INSERT OR REPLACE INTO app_metadata VALUES ('migration_state', 'READY', 1000)")
        v8Db.version = DatabaseMigrations.SCHEMA_VERSION_8
        v8Db.close()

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

            // Existing v8 customer and transaction rows untouched
            readable.query("SELECT member_number, name FROM customer_profile WHERE id = 'c1'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("CST000001", cursor.getString(0))
                assertEquals("Ani", cursor.getString(1))
            }
            readable.query("SELECT grand_total FROM sale_transaction WHERE id = 'tx1'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(50000L, cursor.getLong(0))
            }

            val writable = migratedDb.openHelper.writableDatabase
            // Promotion rule + snapshot
            writable.execSQL(
                """
                INSERT INTO promotion_rule (
                    id, tenant_id, name, promotion_type, conditions_json, benefit_json,
                    priority, stacking_policy, quota, starts_at, ends_at, is_active, created_by, created_at, updated_at
                ) VALUES (
                    'pr1', 't1', 'Promo Test', 'FIXED_DISCOUNT', '{}', '{"fixedAmountRupiah":5000}',
                    1, 'NON_STACKABLE', NULL, 1000, NULL, 1, 'u1', 1000, 1000
                )
                """.trimIndent()
            )
            writable.execSQL(
                """
                INSERT INTO promotion_application (
                    id, tenant_id, transaction_id, promotion_rule_id, promotion_name_snapshot,
                    type_snapshot, conditions_snapshot, benefit_snapshot, actual_discount,
                    reward_reference, customer_id, created_at
                ) VALUES (
                    'pa1', 't1', 'tx1', 'pr1', 'Promo Test',
                    'FIXED_DISCOUNT', '{}', '{}', 5000, NULL, 'c1', 2000
                )
                """.trimIndent()
            )
            // Append-only promotion_application blocks UPDATE & DELETE
            assertThrowsConstraint {
                writable.execSQL("UPDATE promotion_application SET actual_discount = 9999 WHERE id = 'pa1'")
            }
            assertThrowsConstraint {
                writable.execSQL("DELETE FROM promotion_application WHERE id = 'pa1'")
            }
            // Cross-tenant FK rejected
            assertThrowsConstraint {
                writable.execSQL(
                    """
                    INSERT INTO promotion_application (
                        id, tenant_id, transaction_id, promotion_rule_id, promotion_name_snapshot,
                        type_snapshot, conditions_snapshot, benefit_snapshot, actual_discount,
                        reward_reference, customer_id, created_at
                    ) VALUES (
                        'pa2', 't2', 'tx1', 'pr1', 'Cross', 'FIXED_DISCOUNT', '{}', '{}', 1000, NULL, 'c1', 2000
                    )
                    """.trimIndent()
                )
            }

            // Loyalty point ledger append-only
            writable.execSQL(
                """
                INSERT INTO loyalty_point_ledger (
                    id, tenant_id, customer_id, transaction_id, movement_type,
                    points_delta, reason, actor_user_id, occurred_at, expires_at, idempotency_key
                ) VALUES (
                    'lp1', 't1', 'c1', 'tx1', 'EARN', 5, 'Earned', 'u1', 2000, NULL, 'key-lp-1'
                )
                """.trimIndent()
            )
            assertThrowsConstraint {
                writable.execSQL("UPDATE loyalty_point_ledger SET points_delta = 100 WHERE id = 'lp1'")
            }
            assertThrowsConstraint {
                writable.execSQL("DELETE FROM loyalty_point_ledger WHERE id = 'lp1'")
            }

            // Loyalty visit unique per tx & one-way ACTIVE -> REVERSED
            writable.execSQL(
                "INSERT INTO loyalty_visit VALUES ('lv1', 't1', 'c1', 'tx1', 'ACTIVE', 2000, NULL, NULL)"
            )
            assertThrowsConstraint {
                writable.execSQL("INSERT INTO loyalty_visit VALUES ('lv2', 't1', 'c1', 'tx1', 'ACTIVE', 2001, NULL, NULL)")
            }
            writable.execSQL("UPDATE loyalty_visit SET visit_status = 'REVERSED', reversed_at = 3000, reversal_refund_id = 'rf1' WHERE id = 'lv1'")
            assertThrowsConstraint {
                writable.execSQL("UPDATE loyalty_visit SET visit_status = 'ACTIVE' WHERE id = 'lv1'")
            }
            assertThrowsConstraint {
                writable.execSQL("DELETE FROM loyalty_visit WHERE id = 'lv1'")
            }

            // Loyalty reward ledger append-only
            writable.execSQL(
                """
                INSERT INTO loyalty_reward_ledger (
                    id, tenant_id, customer_id, program_code, reward_type, reward_delta,
                    reward_label_snapshot, source_transaction_id, source_refund_id, cycle_number,
                    reason, actor_user_id, occurred_at, idempotency_key
                ) VALUES (
                    'lr1', 't1', 'c1', 'BISI', 'EARN', 1, 'Gratis 1x Refill (BISI)',
                    'tx1', NULL, 1, 'Cycle 1', 'u1', 2000, 'key-lr-1'
                )
                """.trimIndent()
            )
            assertThrowsConstraint {
                writable.execSQL("UPDATE loyalty_reward_ledger SET reward_delta = 5 WHERE id = 'lr1'")
            }
            assertThrowsConstraint {
                writable.execSQL("DELETE FROM loyalty_reward_ledger WHERE id = 'lr1'")
            }
        } finally {
            migratedDb.close()
            dbFile.delete()
        }
    }

    private fun createSchemaFrom8Json(db: SQLiteDatabase) {
        val candidates = listOf(
            File("schemas/com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase/8.json"),
            File("app/schemas/com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase/8.json")
        )
        val schemaFile = candidates.firstOrNull { it.exists() }
            ?: error("Schema file 8.json not found.")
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
