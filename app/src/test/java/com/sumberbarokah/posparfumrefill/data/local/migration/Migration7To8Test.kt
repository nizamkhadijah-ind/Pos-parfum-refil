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
class Migration7To8Test {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun migration7To8_createsCustomerProfilePreservesRowsAndInstallsConstraints() {
        val dbName = "migration_v7_to_v8.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        dbFile.delete()

        val v7Db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        createSchemaFrom7Json(v7Db)
        v7Db.execSQL(
            "INSERT INTO tenant VALUES ('t1', 'TK-1', 'Toko V7', 'Owner', '08123', 'ACTIVE', 1000, 1000, 1000)"
        )
        v7Db.execSQL(
            "INSERT INTO tenant VALUES ('t2', 'TK-2', 'Toko V7 B', 'Owner B', '08999', 'ACTIVE', 1000, 1000, 1000)"
        )
        v7Db.execSQL(
            "INSERT INTO app_user VALUES ('u1', 't1', 'Owner 1', 'OWNER', 1, 1000, 1000)"
        )
        v7Db.execSQL(
            "INSERT INTO cart VALUES ('c1', 't1', 'u1', 'COMPLETED', 1000, 1000)"
        )
        v7Db.execSQL(
            "INSERT INTO checkout_attempt VALUES ('ca1', 't1', 'c1', 'idem-1', 'hash-1', 'SUCCEEDED', 'tx1', NULL, 1000, 1000)"
        )
        v7Db.execSQL(
            """
            INSERT INTO sale_transaction (
                id, tenant_id, transaction_number, cart_id, checkout_attempt_id,
                customer_id, customer_member_number_snapshot, customer_name_snapshot, customer_contact_snapshot,
                cashier_user_id, cashier_name_snapshot, store_name_snapshot, store_address_snapshot, store_phone_snapshot,
                status, gross_total, discount_total, grand_total, settled_at, created_at
            ) VALUES (
                'tx1', 't1', 'TRX-20261224-000001', 'c1', 'ca1',
                NULL, NULL, 'Pelanggan Umum', NULL,
                'u1', 'Owner 1', 'Toko V7', NULL, NULL,
                'SETTLED', 50000, 0, 50000, 2000, 2000
            )
            """.trimIndent()
        )
        v7Db.execSQL("INSERT OR REPLACE INTO app_metadata VALUES ('schema_version', '7', 1000)")
        v7Db.execSQL("INSERT OR REPLACE INTO app_metadata VALUES ('migration_state', 'READY', 1000)")
        v7Db.version = DatabaseMigrations.SCHEMA_VERSION_7
        v7Db.close()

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

            // Existing v7 transaction untouched
            readable.query(
                "SELECT customer_id, customer_member_number_snapshot, customer_name_snapshot, grand_total FROM sale_transaction WHERE id = 'tx1'"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertNull(cursor.getString(0))
                assertNull(cursor.getString(1))
                assertEquals("Pelanggan Umum", cursor.getString(2))
                assertEquals(50000L, cursor.getLong(3))
            }

            val writable = migratedDb.openHelper.writableDatabase
            // Valid profiles including two NULL phones in same tenant & same phone in other tenant
            writable.execSQL(
                "INSERT INTO customer_profile VALUES ('cust1', 't1', 'CST000001', 'Ani', '6281234567890', 'Jl. A', 0, 1, NULL, 1000, 1000)"
            )
            writable.execSQL(
                "INSERT INTO customer_profile VALUES ('cust2', 't1', 'CST000002', 'Budi', NULL, NULL, 0, 1, NULL, 1000, 1000)"
            )
            writable.execSQL(
                "INSERT INTO customer_profile VALUES ('cust3', 't1', 'CST000003', 'Cici', NULL, NULL, 0, 1, NULL, 1000, 1000)"
            )
            writable.execSQL(
                "INSERT INTO customer_profile VALUES ('custB1', 't2', 'CST000001', 'Ani Toko B', '6281234567890', NULL, 0, 1, NULL, 1000, 1000)"
            )

            // Duplicate non-null phone in same tenant MUST fail
            assertThrowsConstraint {
                writable.execSQL(
                    "INSERT INTO customer_profile VALUES ('cust-dup-wa', 't1', 'CST000004', 'Dup WA', '6281234567890', NULL, 0, 1, NULL, 1000, 1000)"
                )
            }
            // Duplicate member_number in same tenant MUST fail
            assertThrowsConstraint {
                writable.execSQL(
                    "INSERT INTO customer_profile VALUES ('cust-dup-no', 't1', 'CST000001', 'Dup No', '6281111111111', NULL, 0, 1, NULL, 1000, 1000)"
                )
            }
            // Invalid member prefix MUST fail
            assertThrowsConstraint {
                writable.execSQL(
                    "INSERT INTO customer_profile VALUES ('cust-bad-prefix', 't1', 'MBR000001', 'Bad Prefix', NULL, NULL, 0, 1, NULL, 1000, 1000)"
                )
            }
            // Blank name MUST fail
            assertThrowsConstraint {
                writable.execSQL(
                    "INSERT INTO customer_profile VALUES ('cust-empty-name', 't1', 'CST000005', '   ', NULL, NULL, 0, 1, NULL, 1000, 1000)"
                )
            }
            // Immutable member_number MUST fail on UPDATE
            assertThrowsConstraint {
                writable.execSQL("UPDATE customer_profile SET member_number = 'CST999999' WHERE id = 'cust1'")
            }
            // Immutable tenant_id MUST fail on UPDATE
            assertThrowsConstraint {
                writable.execSQL("UPDATE customer_profile SET tenant_id = 't2' WHERE id = 'cust1'")
            }
            // Hard DELETE MUST fail
            assertThrowsConstraint {
                writable.execSQL("DELETE FROM customer_profile WHERE id = 'cust1'")
            }
        } finally {
            migratedDb.close()
            dbFile.delete()
        }
    }

    private fun createSchemaFrom7Json(db: SQLiteDatabase) {
        val candidates = listOf(
            File("schemas/com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase/7.json"),
            File("app/schemas/com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase/7.json")
        )
        val schemaFile = candidates.firstOrNull { it.exists() }
            ?: error("Schema file 7.json not found.")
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
