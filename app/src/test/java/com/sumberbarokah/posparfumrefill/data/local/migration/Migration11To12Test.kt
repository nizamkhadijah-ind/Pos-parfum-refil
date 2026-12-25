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
import org.junit.Assert.assertFalse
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
    fun migration11To12_matches12JsonAndDocsContractPreservesV11DataAndEnforcesTriggers() {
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

        // Advance v9 -> v10 -> v11 using real migration implementations.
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

        // No fallbackToDestructiveMigration — Room must validate schema identically against v12 entities.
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

            // Old non-contract table must NOT exist
            assertFalse("customer_import_job must not exist", tableExists(readable, "customer_import_job"))

            // Exact contract columns from docs/03-DATABASE-SCHEMA.md Addendum T19
            val t19Tables = mapOf(
                "customer_fragrance_preference" to listOf(
                    "id", "tenant_id", "customer_id", "product_id",
                    "preference_type", "preference_value", "created_at", "updated_at", "created_by"
                ),
                "customer_segment" to listOf(
                    "id", "tenant_id", "segment_name", "description",
                    "is_active", "created_at", "updated_at", "created_by"
                ),
                "customer_segment_member" to listOf(
                    "id", "tenant_id", "segment_id", "customer_id", "created_at", "created_by"
                ),
                "customer_import_batch" to listOf(
                    "id", "tenant_id", "file_fingerprint", "file_name_snapshot",
                    "status", "total_rows", "success_rows", "failed_rows",
                    "created_by", "created_at", "completed_at"
                ),
                "customer_import_row" to listOf(
                    "id", "tenant_id", "batch_id", "source_row_number", "row_fingerprint",
                    "customer_id", "status", "error_code", "error_summary", "processed_at"
                )
            )
            t19Tables.forEach { (table, expectedCols) ->
                assertEquals("Column mismatch for $table", expectedCols, tableColumns(readable, table))
            }

            // Compare migrated SQLite schema of every T19 table against Room exported 12.json
            assertMatchesSchemaJson(readable, schemaFileName = "12.json", tables = t19Tables.keys)

            // Verify zero FK violations
            readable.query("PRAGMA foreign_key_check").use { c ->
                assertTrue("Expected no FK violations after migration", !c.moveToFirst())
            }

            val writable = migratedDb.openHelper.writableDatabase

            // Preference triggers: invalid type, empty preference_value, cross-tenant product/created_by FK
            assertThrowsConstraint {
                writable.execSQL(
                    "INSERT INTO customer_fragrance_preference VALUES ('pf-bad-t', 't1', 'c1', NULL, 'INVALID', 'Sweet', 3000, 3000, 'u1')"
                )
            }
            assertThrowsConstraint {
                writable.execSQL(
                    "INSERT INTO customer_fragrance_preference VALUES ('pf-empty', 't1', 'c1', NULL, 'LIKES', '   ', 3000, 3000, 'u1')"
                )
            }
            assertThrowsConstraint {
                writable.execSQL(
                    "INSERT INTO customer_fragrance_preference VALUES ('pf-xt-p', 't1', 'c1', 'p2', 'LIKES', 'Cross product', 3000, 3000, 'u1')"
                )
            }
            assertThrowsConstraint {
                writable.execSQL(
                    "INSERT INTO customer_fragrance_preference VALUES ('pf-xt-u', 't1', 'c1', 'p1', 'LIKES', 'Cross user', 3000, 3000, 'u2')"
                )
            }
            writable.execSQL(
                "INSERT INTO customer_fragrance_preference VALUES ('pf-ok', 't1', 'c1', 'p1', 'LIKES', 'Sweet amber', 3000, 3000, 'u1')"
            )
            assertThrowsConstraint {
                writable.execSQL(
                    "UPDATE customer_fragrance_preference SET created_by = 'u2' WHERE id = 'pf-ok'"
                )
            }

            // Segment triggers: case-insensitive unique per tenant, cross-tenant user FK rejected, delete blocked
            assertThrowsConstraint {
                writable.execSQL(
                    "INSERT INTO customer_segment VALUES ('seg-xt-u', 't1', 'Bad Owner', 'x', 1, 3000, 3000, 'u2')"
                )
            }
            writable.execSQL(
                "INSERT INTO customer_segment VALUES ('seg-1', 't1', 'VIP Member', 'Top buyer', 1, 3000, 3000, 'u1')"
            )
            assertThrowsConstraint {
                writable.execSQL(
                    "INSERT INTO customer_segment VALUES ('seg-dup', 't1', '  vip member  ', 'Dup', 1, 3001, 3001, 'u1')"
                )
            }
            writable.execSQL(
                "INSERT INTO customer_segment VALUES ('seg-t2', 't2', 'vip member', 'Tenant 2 OK', 1, 3001, 3001, 'u2')"
            )
            assertThrowsConstraint {
                writable.execSQL("DELETE FROM customer_segment WHERE id = 'seg-1'")
            }

            // Segment member triggers: cross-tenant customer/created_by FK rejected, identity immutable
            assertThrowsConstraint {
                writable.execSQL("INSERT INTO customer_segment_member VALUES ('sm-xt-c', 't1', 'seg-1', 'c2', 3000, 'u1')")
            }
            assertThrowsConstraint {
                writable.execSQL("INSERT INTO customer_segment_member VALUES ('sm-xt-u', 't1', 'seg-1', 'c1', 3000, 'u2')")
            }
            writable.execSQL("INSERT INTO customer_segment_member VALUES ('sm-1', 't1', 'seg-1', 'c1', 3000, 'u1')")
            assertThrowsConstraint {
                writable.execSQL("UPDATE customer_segment_member SET segment_id = 'seg-t2' WHERE id = 'sm-1'")
            }

            // Import batch & row triggers: statuses, fingerprint uniqueness, cross-tenant FK, finalized immutable, delete blocked
            assertThrowsConstraint {
                writable.execSQL(
                    """
                    INSERT INTO customer_import_batch VALUES (
                        'b-bad-st', 't1', 'fp-bad', 'cust.csv', 'FAILED', 1, 0, 1, 'u1', 3000, 3000
                    )
                    """.trimIndent()
                )
            }
            assertThrowsConstraint {
                writable.execSQL(
                    """
                    INSERT INTO customer_import_batch VALUES (
                        'b-xt-u', 't1', 'fp-xt', 'cust.csv', 'PREVIEWED', 1, 0, 0, 'u2', 3000, NULL
                    )
                    """.trimIndent()
                )
            }
            writable.execSQL(
                """
                INSERT INTO customer_import_batch VALUES (
                    'batch-1', 't1', 'fp1', 'cust.csv', 'PARTIAL', 2, 1, 1, 'u1', 3000, 3001
                )
                """.trimIndent()
            )
            assertThrowsConstraint {
                writable.execSQL(
                    """
                    INSERT INTO customer_import_batch VALUES (
                        'batch-dup', 't1', 'fp1', 'cust.csv', 'PREVIEWED', 2, 0, 0, 'u1', 3002, NULL
                    )
                    """.trimIndent()
                )
            }
            assertThrowsConstraint {
                writable.execSQL("DELETE FROM customer_import_batch WHERE id = 'batch-1'")
            }

            writable.execSQL(
                """
                INSERT INTO customer_import_row VALUES (
                    'row-imp', 't1', 'batch-1', 1, 'rfp-1', 'c1', 'IMPORTED', NULL, NULL, 3001
                )
                """.trimIndent()
            )
            writable.execSQL(
                """
                INSERT INTO customer_import_row VALUES (
                    'row-fail', 't1', 'batch-1', 2, 'rfp-2', NULL, 'FAILED', 'IMPORT_ROW_VALIDATION_FAILED', 'Nama kosong', 3001
                )
                """.trimIndent()
            )
            assertThrowsConstraint {
                writable.execSQL(
                    "INSERT INTO customer_import_row VALUES ('row-bad-fp', 't1', 'batch-1', 3, '   ', NULL, 'PENDING', NULL, NULL, NULL)"
                )
            }
            assertThrowsConstraint {
                writable.execSQL("UPDATE customer_import_row SET status = 'FAILED' WHERE id = 'row-imp'")
            }
            assertThrowsConstraint {
                writable.execSQL("DELETE FROM customer_import_row WHERE id = 'row-fail'")
            }
            // Retrying a FAILED row is allowed
            writable.execSQL(
                "UPDATE customer_import_row SET status = 'IMPORTED', error_code = NULL, error_summary = NULL, row_fingerprint = 'rfp-2-fixed', processed_at = 4000 WHERE id = 'row-fail'"
            )
        } finally {
            migratedDb.close()
            dbFile.delete()
        }
    }

    private fun assertMatchesSchemaJson(
        db: SupportSQLiteDatabase,
        schemaFileName: String,
        tables: Set<String>
    ) {
        val candidates = listOf(
            File("schemas/com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase/$schemaFileName"),
            File("app/schemas/com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase/$schemaFileName")
        )
        val schemaFile = candidates.firstOrNull { it.exists() }
            ?: error("Schema file $schemaFileName not found.")
        val entities = JSONObject(schemaFile.readText())
            .getJSONObject("database")
            .getJSONArray("entities")

        val matched = mutableSetOf<String>()
        for (i in 0 until entities.length()) {
            val entity = entities.getJSONObject(i)
            val tableName = entity.getString("tableName")
            if (tableName !in tables) continue
            matched.add(tableName)

            val expectedFields = mutableMapOf<String, ColumnSpec>()
            val fields = entity.getJSONArray("fields")
            for (j in 0 until fields.length()) {
                val f = fields.getJSONObject(j)
                expectedFields[f.getString("columnName")] = ColumnSpec(
                    name = f.getString("columnName"),
                    affinity = f.getString("affinity"),
                    notNull = f.optBoolean("notNull", false),
                    defaultValue = if (f.has("defaultValue") && !f.isNull("defaultValue")) f.getString("defaultValue") else null
                )
            }
            val actualFields = tableColumnSpecs(db, tableName)
            assertEquals("Column specs mismatch vs $schemaFileName for $tableName", expectedFields, actualFields)

            val expectedIndices = mutableSetOf<String>()
            val indices = entity.getJSONArray("indices")
            for (j in 0 until indices.length()) {
                expectedIndices.add(indices.getJSONObject(j).getString("name"))
            }
            val actualIndices = tableIndexes(db, tableName)
            assertTrue(
                "Missing indices vs $schemaFileName for $tableName: expected=$expectedIndices actual=$actualIndices",
                actualIndices.containsAll(expectedIndices)
            )

            val expectedFks = mutableSetOf<String>()
            val fks = entity.optJSONArray("foreignKeys")
            if (fks != null) {
                for (j in 0 until fks.length()) {
                    val fk = fks.getJSONObject(j)
                    val target = fk.getString("table")
                    val onDelete = fk.getString("onDelete")
                    val srcCols = fk.getJSONArray("columns")
                    val refCols = fk.getJSONArray("referencedColumns")
                    for (k in 0 until srcCols.length()) {
                        expectedFks.add("$target:${srcCols.getString(k)}->${refCols.getString(k)}:$onDelete")
                    }
                }
            }
            val actualFks = tableForeignKeys(db, tableName)
            assertEquals("Foreign keys mismatch vs $schemaFileName for $tableName", expectedFks, actualFks)
        }
        assertEquals("All T19 tables must exist in $schemaFileName", tables, matched)
    }

    private fun tableForeignKeys(db: SupportSQLiteDatabase, table: String): Set<String> {
        val result = mutableSetOf<String>()
        db.query("PRAGMA foreign_key_list($table)").use { cursor ->
            val tableIdx = cursor.getColumnIndexOrThrow("table")
            val fromIdx = cursor.getColumnIndexOrThrow("from")
            val toIdx = cursor.getColumnIndexOrThrow("to")
            val onDeleteIdx = cursor.getColumnIndexOrThrow("on_delete")
            while (cursor.moveToNext()) {
                result.add(
                    "${cursor.getString(tableIdx)}:${cursor.getString(fromIdx)}->${cursor.getString(toIdx)}:${cursor.getString(onDeleteIdx)}"
                )
            }
        }
        return result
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

    private data class ColumnSpec(
        val name: String,
        val affinity: String,
        val notNull: Boolean,
        val defaultValue: String?
    )

    private fun tableExists(db: SupportSQLiteDatabase, table: String): Boolean =
        db.query("SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?", arrayOf(table)).use { c ->
            c.moveToFirst()
        }

    private fun tableColumns(db: SupportSQLiteDatabase, table: String): List<String> {
        val result = mutableListOf<String>()
        db.query("PRAGMA table_info($table)").use { cursor ->
            val nameIdx = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) result.add(cursor.getString(nameIdx))
        }
        return result
    }

    private fun tableColumnSpecs(db: SupportSQLiteDatabase, table: String): Map<String, ColumnSpec> {
        val result = mutableMapOf<String, ColumnSpec>()
        db.query("PRAGMA table_info($table)").use { cursor ->
            val nameIdx = cursor.getColumnIndexOrThrow("name")
            val typeIdx = cursor.getColumnIndexOrThrow("type")
            val notNullIdx = cursor.getColumnIndexOrThrow("notnull")
            val dfltIdx = cursor.getColumnIndexOrThrow("dflt_value")
            while (cursor.moveToNext()) {
                val name = cursor.getString(nameIdx)
                result[name] = ColumnSpec(
                    name = name,
                    affinity = cursor.getString(typeIdx),
                    notNull = cursor.getInt(notNullIdx) == 1,
                    defaultValue = if (cursor.isNull(dfltIdx)) null else cursor.getString(dfltIdx)
                )
            }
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
