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
class Migration11To12Test {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun migration11To12_createsT19TablesPreservesV11DataAndEnforcesTriggers() {
        val dbName = "migration_v11_to_v12.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        dbFile.delete()

        val v9Db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            createSchemaFrom9Json(v9Db)
            v9Db.execSQL("INSERT INTO tenant VALUES ('t1', 'TK-1', 'Toko V11', 'Owner', '08123', 'ACTIVE', 1000, 1000, 1000)")
            v9Db.execSQL("INSERT INTO tenant VALUES ('t2', 'TK-2', 'Toko V11 B', 'Owner B', '08124', 'ACTIVE', 1000, 1000, 1000)")
            v9Db.execSQL("INSERT INTO app_user VALUES ('u1', 't1', 'Owner 1', 'OWNER', 1, 1000, 1000)")
            v9Db.execSQL("INSERT INTO app_user VALUES ('u2', 't2', 'Owner 2', 'OWNER', 1, 1000, 1000)")
            v9Db.execSQL("INSERT INTO product_catalog VALUES ('p1', 't1', 'REFILL', 'Baccarat', 'MFK', 1, 1000, 1000)")
            v9Db.execSQL("INSERT INTO product_catalog VALUES ('p2', 't2', 'REFILL', 'Oud', 'Creed', 1, 1000, 1000)")
            v9Db.execSQL(
                """
                INSERT INTO customer_profile (
                    id, tenant_id, member_number, name, phone, address,
                    whatsapp_marketing_consent, is_active, merged_into_customer_id, created_at, updated_at
                ) VALUES ('c1', 't1', 'CST000001', 'Sari', '6281234567890', 'Jl. Melati', 0, 1, NULL, 1000, 1000)
                """.trimIndent()
            )
            v9Db.execSQL(
                """
                INSERT INTO customer_profile (
                    id, tenant_id, member_number, name, phone, address,
                    whatsapp_marketing_consent, is_active, merged_into_customer_id, created_at, updated_at
                ) VALUES ('c2', 't2', 'CST000001', 'Dewi', '6281999999999', NULL, 0, 1, NULL, 1000, 1000)
                """.trimIndent()
            )
            v9Db.execSQL("INSERT OR REPLACE INTO app_metadata VALUES ('schema_version', '9', 1000)")
            v9Db.execSQL("INSERT OR REPLACE INTO app_metadata VALUES ('migration_state', 'READY', 1000)")
            v9Db.version = DatabaseMigrations.SCHEMA_VERSION_9
        } finally {
            v9Db.close()
        }

        // Advance v9 -> v10 -> v11 using the real migration implementations (no unversioned 10.json/11.json).
        val v11Helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(DatabaseMigrations.SCHEMA_VERSION_11) {
                        override fun onConfigure(db: SupportSQLiteDatabase) {
                            db.setForeignKeyConstraintsEnabled(true)
                        }

                        override fun onCreate(db: SupportSQLiteDatabase) {
                            error("Expected existing v9 database fixture for Migration11To12Test.")
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                            if (oldVersion == DatabaseMigrations.SCHEMA_VERSION_9 && newVersion >= DatabaseMigrations.SCHEMA_VERSION_10) {
                                DatabaseMigrations.MIGRATION_9_10.migrate(db)
                            }
                            if (oldVersion <= DatabaseMigrations.SCHEMA_VERSION_10 && newVersion >= DatabaseMigrations.SCHEMA_VERSION_11) {
                                DatabaseMigrations.MIGRATION_10_11.migrate(db)
                            }
                        }
                    }
                )
                .build()
        )
        try {
            val v11Db = v11Helper.writableDatabase
            assertEquals(DatabaseMigrations.SCHEMA_VERSION_11, v11Db.version)
            // Seed a T18 row on v11 to confirm v11 -> v12 preserves it untouched
            v11Db.execSQL(
                """
                INSERT INTO stock_opname (id, tenant_id, started_at, completed_at, status, created_by, approved_by, approved_at, reason)
                VALUES ('so-v11', 't1', 2000, NULL, 'IN_PROGRESS', 'u1', NULL, NULL, 'Opname sebelum T19')
                """.trimIndent()
            )
            assertEquals(
                DatabaseMigrations.SCHEMA_VERSION_11.toString(),
                metadataValue(v11Db, DatabaseMigrations.METADATA_KEY_SCHEMA_VERSION)
            )
        } finally {
            v11Helper.close()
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

            // Pre-existing v11 rows preserved
            readable.query("SELECT name FROM customer_profile WHERE id = 'c1'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Sari", c.getString(0))
            }
            readable.query("SELECT reason FROM stock_opname WHERE id = 'so-v11'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Opname sebelum T19", c.getString(0))
            }

            // Exact columns of all 5 T19 tables
            assertEquals(
                listOf("id", "tenant_id", "customer_id", "product_id", "preference_text", "preference_type", "created_at"),
                tableColumns(readable, "customer_fragrance_preference")
            )
            assertEquals(
                listOf("id", "tenant_id", "segment_name", "description", "is_active", "created_at"),
                tableColumns(readable, "customer_segment")
            )
            assertEquals(
                listOf("id", "tenant_id", "segment_id", "customer_id", "created_at"),
                tableColumns(readable, "customer_segment_member")
            )
            assertEquals(
                listOf(
                    "id", "tenant_id", "file_fingerprint", "file_name", "file_format", "column_mapping_json",
                    "status", "total_rows", "imported_count", "skipped_count", "failed_count",
                    "created_by", "created_at", "updated_at"
                ),
                tableColumns(readable, "customer_import_job")
            )
            assertEquals(
                listOf(
                    "id", "tenant_id", "job_id", "row_number", "row_state",
                    "raw_name", "raw_phone", "raw_address", "failure_reason",
                    "created_customer_id", "attempt_count", "updated_at"
                ),
                tableColumns(readable, "customer_import_row")
            )

            assertTrue(
                tableIndexes(readable, "customer_fragrance_preference").containsAll(
                    listOf(
                        "index_customer_fragrance_preference_tenant_id_id",
                        "index_customer_fragrance_preference_tenant_id_customer_id_created_at",
                        "index_customer_fragrance_preference_tenant_id_product_id"
                    )
                )
            )
            assertTrue(
                tableIndexes(readable, "customer_segment").containsAll(
                    listOf(
                        "index_customer_segment_tenant_id_id",
                        "index_customer_segment_tenant_id_segment_name"
                    )
                )
            )
            assertTrue(
                tableIndexes(readable, "customer_segment_member").containsAll(
                    listOf(
                        "index_customer_segment_member_tenant_id_id",
                        "index_customer_segment_member_tenant_id_segment_id_customer_id",
                        "index_customer_segment_member_tenant_id_customer_id"
                    )
                )
            )
            assertTrue(
                tableIndexes(readable, "customer_import_job").containsAll(
                    listOf(
                        "index_customer_import_job_tenant_id_id",
                        "index_customer_import_job_tenant_id_file_fingerprint",
                        "index_customer_import_job_tenant_id_created_by",
                        "index_customer_import_job_tenant_id_created_at"
                    )
                )
            )
            assertTrue(
                tableIndexes(readable, "customer_import_row").containsAll(
                    listOf(
                        "index_customer_import_row_tenant_id_id",
                        "index_customer_import_row_tenant_id_job_id_row_number",
                        "index_customer_import_row_tenant_id_job_id_row_state",
                        "index_customer_import_row_tenant_id_created_customer_id"
                    )
                )
            )
            readable.query("PRAGMA foreign_key_check").use { c ->
                assertTrue("Expected no FK violations after migration", !c.moveToFirst())
            }

            val writable = migratedDb.openHelper.writableDatabase

            // Preference triggers: invalid type, empty content, cross-tenant product FK
            assertThrowsConstraint {
                writable.execSQL(
                    "INSERT INTO customer_fragrance_preference VALUES ('pf-bad-t', 't1', 'c1', NULL, 'Sweet', 'INVALID', 3000)"
                )
            }
            assertThrowsConstraint {
                writable.execSQL(
                    "INSERT INTO customer_fragrance_preference VALUES ('pf-empty', 't1', 'c1', NULL, '   ', 'LIKES', 3000)"
                )
            }
            assertThrowsConstraint {
                writable.execSQL(
                    "INSERT INTO customer_fragrance_preference VALUES ('pf-xt', 't1', 'c1', 'p2', 'Cross tenant', 'LIKES', 3000)"
                )
            }
            writable.execSQL(
                "INSERT INTO customer_fragrance_preference VALUES ('pf-ok', 't1', 'c1', 'p1', 'Sweet amber', 'LIKES', 3000)"
            )

            // Segment triggers: case-insensitive unique per tenant, cross-tenant allowed, delete blocked
            writable.execSQL(
                "INSERT INTO customer_segment VALUES ('seg-1', 't1', 'VIP Member', 'Top buyer', 1, 3000)"
            )
            assertThrowsConstraint {
                writable.execSQL(
                    "INSERT INTO customer_segment VALUES ('seg-dup', 't1', 'vip member', 'Dup', 1, 3001)"
                )
            }
            writable.execSQL(
                "INSERT INTO customer_segment VALUES ('seg-t2', 't2', 'vip member', 'Tenant 2 OK', 1, 3001)"
            )
            assertThrowsConstraint {
                writable.execSQL("DELETE FROM customer_segment WHERE id = 'seg-1'")
            }

            // Segment member triggers: cross-tenant FK rejected, identity columns immutable
            assertThrowsConstraint {
                writable.execSQL("INSERT INTO customer_segment_member VALUES ('sm-xt', 't1', 'seg-1', 'c2', 3000)")
            }
            writable.execSQL("INSERT INTO customer_segment_member VALUES ('sm-1', 't1', 'seg-1', 'c1', 3000)")
            assertThrowsConstraint {
                writable.execSQL("UPDATE customer_segment_member SET segment_id = 'seg-t2' WHERE id = 'sm-1'")
            }

            // Import job & row triggers: invalid format/state, finalized row immutable, delete blocked
            assertThrowsConstraint {
                writable.execSQL(
                    """
                    INSERT INTO customer_import_job VALUES (
                        'job-bad', 't1', 'fp1', 'x.pdf', 'PDF', '{}', 'COMPLETED', 1, 1, 0, 0, 'u1', 3000, 3000
                    )
                    """.trimIndent()
                )
            }
            writable.execSQL(
                """
                INSERT INTO customer_import_job VALUES (
                    'job-1', 't1', 'fp1', 'cust.csv', 'CSV', '{}', 'PARTIAL', 2, 1, 0, 1, 'u1', 3000, 3000
                )
                """.trimIndent()
            )
            assertThrowsConstraint {
                writable.execSQL("DELETE FROM customer_import_job WHERE id = 'job-1'")
            }
            writable.execSQL(
                """
                INSERT INTO customer_import_row VALUES (
                    'row-imp', 't1', 'job-1', 1, 'IMPORTED', 'A', '0812', NULL, NULL, 'c1', 1, 3000
                )
                """.trimIndent()
            )
            writable.execSQL(
                """
                INSERT INTO customer_import_row VALUES (
                    'row-fail', 't1', 'job-1', 2, 'FAILED', '', '0813', NULL, 'Nama kosong', NULL, 1, 3000
                )
                """.trimIndent()
            )
            assertThrowsConstraint {
                writable.execSQL("UPDATE customer_import_row SET row_state = 'FAILED' WHERE id = 'row-imp'")
            }
            assertThrowsConstraint {
                writable.execSQL("DELETE FROM customer_import_row WHERE id = 'row-fail'")
            }
            // Retrying a FAILED row is allowed
            writable.execSQL(
                "UPDATE customer_import_row SET row_state = 'IMPORTED', failure_reason = NULL, attempt_count = 2 WHERE id = 'row-fail'"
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

    private fun tableColumns(db: SupportSQLiteDatabase, table: String): List<String> {
        val result = mutableListOf<String>()
        db.query("PRAGMA table_info($table)").use { cursor ->
            val nameIdx = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) result.add(cursor.getString(nameIdx))
        }
        return result
    }

    private fun tableIndexes(db: SupportSQLiteDatabase, table: String): Set<String> {
        val result = mutableSetOf<String>()
        db.query("PRAGMA index_list($table)").use { cursor ->
            val nameIdx = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) result.add(cursor.getString(nameIdx))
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
