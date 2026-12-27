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
    fun migration11To12_matchesHistorical12JsonThenUpgradesCleanlyThroughV14() {
        val dbName = "migration_v11_to_v12.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        dbFile.delete()

        val v9Db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            createSchemaFromJson(v9Db, "9.json")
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

        // Advance v9 -> v10 -> v11 -> v12 using real migrations to verify historical v12 matches 12.json (9b215d51...).
        val v12Helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(DatabaseMigrations.SCHEMA_VERSION_12) {
                        override fun onConfigure(db: SupportSQLiteDatabase) {
                            db.setForeignKeyConstraintsEnabled(true)
                        }

                        override fun onCreate(db: SupportSQLiteDatabase) {
                            error("Expected existing v9 database fixture for Migration11To12Test.")
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                            if (oldVersion <= DatabaseMigrations.SCHEMA_VERSION_9 && newVersion >= DatabaseMigrations.SCHEMA_VERSION_10) {
                                DatabaseMigrations.MIGRATION_9_10.migrate(db)
                            }
                            if (oldVersion <= DatabaseMigrations.SCHEMA_VERSION_10 && newVersion >= DatabaseMigrations.SCHEMA_VERSION_11) {
                                DatabaseMigrations.MIGRATION_10_11.migrate(db)
                            }
                            if (oldVersion <= DatabaseMigrations.SCHEMA_VERSION_11 && newVersion >= DatabaseMigrations.SCHEMA_VERSION_12) {
                                db.execSQL(
                                    """
                                    INSERT INTO stock_opname (id, tenant_id, started_at, completed_at, status, created_by, approved_by, approved_at, reason)
                                    VALUES ('so-v11', 't1', 2000, NULL, 'IN_PROGRESS', 'u1', NULL, NULL, 'Opname sebelum T19')
                                    """.trimIndent()
                                )
                                DatabaseMigrations.MIGRATION_11_12.migrate(db)
                            }
                        }
                    }
                )
                .build()
        )
        try {
            val v12Db = v12Helper.writableDatabase
            assertEquals(DatabaseMigrations.SCHEMA_VERSION_12, v12Db.version)
            assertEquals(
                DatabaseMigrations.SCHEMA_VERSION_12.toString(),
                metadataValue(v12Db, DatabaseMigrations.METADATA_KEY_SCHEMA_VERSION)
            )
            assertEquals(
                "9b215d51b9c2f058738bd7cc7a1fa7e3",
                loadSchemaJson("12.json").getJSONObject("database").getString("identityHash")
            )

            // Verify exact historical v12 tables match restored 12.json
            val historicalT19Tables = setOf(
                "customer_fragrance_preference",
                "customer_segment",
                "customer_segment_member",
                "customer_import_job",
                "customer_import_row"
            )
            assertTrue("Historical v12 must contain customer_import_job", tableExists(v12Db, "customer_import_job"))
            assertFalse("Historical v12 must not contain customer_import_batch", tableExists(v12Db, "customer_import_batch"))
            assertMatchesSchemaJson(v12Db, schemaFileName = "12.json", tables = historicalT19Tables)

            // Legacy triggers work on historical v12
            assertThrowsConstraint {
                v12Db.execSQL(
                    "INSERT INTO customer_fragrance_preference VALUES ('pf-empty', 't1', 'c1', NULL, '   ', 'LIKES', 2500)"
                )
            }
            v12Db.execSQL(
                "INSERT INTO customer_fragrance_preference VALUES ('pf-hist', 't1', 'c1', 'p1', 'Manis elegan', 'LIKES', 2500)"
            )
            v12Db.execSQL(
                "INSERT INTO customer_segment VALUES ('seg-hist', 't1', 'VIP Historis', 'Dari v12', 1, 2500)"
            )
            v12Db.execSQL(
                "INSERT INTO customer_segment_member VALUES ('sm-hist', 't1', 'seg-hist', 'c1', 2500)"
            )
            v12Db.execSQL(
                """
                INSERT INTO customer_import_job VALUES (
                    'job-hist', 't1', 'fp-hist', 'pelanggan.csv', 'CSV', '{}',
                    'PARTIAL', 2, 1, 0, 1, 'u1', 2500, 2600
                )
                """.trimIndent()
            )
            v12Db.execSQL(
                """
                INSERT INTO customer_import_row VALUES (
                    'row-hist-1', 't1', 'job-hist', 1, 'IMPORTED', 'Sari', '08123', 'Jl. Mawar', NULL, 'c1', 1, 2600
                )
                """.trimIndent()
            )
            v12Db.execSQL(
                """
                INSERT INTO customer_import_row VALUES (
                    'row-hist-2', 't1', 'job-hist', 2, 'FAILED', 'Budi', NULL, NULL, 'Nomor tidak valid', NULL, 1, 2600
                )
                """.trimIndent()
            )
            v12Db.query("PRAGMA foreign_key_check").use { c ->
                assertTrue("Expected no FK violations on historical v12", !c.moveToFirst())
            }
        } finally {
            v12Helper.close()
        }

        // Now upgrade historical v12 -> v13 (revised T19 + T21) -> v14 (T22) via Room ALL_MIGRATIONS.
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

            // Pre-existing v11 and historical v12 rows preserved
            readable.query("SELECT name FROM customer_profile WHERE id = 'c1'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Sari", c.getString(0))
            }
            readable.query("SELECT reason FROM stock_opname WHERE id = 'so-v11'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Opname sebelum T19", c.getString(0))
            }
            readable.query("SELECT preference_value, created_by FROM customer_fragrance_preference WHERE id = 'pf-hist'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Manis elegan", c.getString(0))
                assertEquals("u1", c.getString(1))
            }
            readable.query("SELECT segment_name, created_by FROM customer_segment WHERE id = 'seg-hist'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("VIP Historis", c.getString(0))
                assertEquals("u1", c.getString(1))
            }
            readable.query("SELECT customer_id, created_by FROM customer_segment_member WHERE id = 'sm-hist'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("c1", c.getString(0))
                assertEquals("u1", c.getString(1))
            }
            readable.query("SELECT file_name_snapshot, status, success_rows, failed_rows FROM customer_import_batch WHERE id = 'job-hist'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("pelanggan.csv", c.getString(0))
                assertEquals("PARTIAL", c.getString(1))
                assertEquals(1, c.getInt(2))
                assertEquals(1, c.getInt(3))
            }

            assertFalse("customer_import_job must be migrated out after v12->v13", tableExists(readable, "customer_import_job"))

            val revisedT19Tables = setOf(
                "customer_fragrance_preference",
                "customer_segment",
                "customer_segment_member",
                "customer_import_batch",
                "customer_import_row"
            )
            assertMatchesSchemaJson(readable, schemaFileName = "13.json", tables = revisedT19Tables)
            assertMatchesSchemaJson(readable, schemaFileName = "14.json", tables = revisedT19Tables)

            readable.query("PRAGMA foreign_key_check").use { c ->
                assertTrue("Expected no FK violations after full migration", !c.moveToFirst())
            }

            // Verify revised triggers enforce cross-tenant isolation and checks
            val writable = migratedDb.openHelper.writableDatabase
            assertThrowsConstraint {
                writable.execSQL(
                    "INSERT INTO customer_fragrance_preference VALUES ('pf-xt-u', 't1', 'c1', 'p1', 'LIKES', 'Cross user', 3000, 3000, 'u2')"
                )
            }
            assertThrowsConstraint {
                writable.execSQL(
                    "INSERT INTO customer_segment VALUES ('seg-dup', 't1', '  vip historis  ', 'Dup', 1, 3001, 3001, 'u1')"
                )
            }
            assertThrowsConstraint {
                writable.execSQL("DELETE FROM customer_segment WHERE id = 'seg-hist'")
            }
            assertThrowsConstraint {
                writable.execSQL("UPDATE customer_import_row SET status = 'FAILED' WHERE id = 'row-hist-1'")
            }
            assertThrowsConstraint {
                writable.execSQL("DELETE FROM customer_import_row WHERE id = 'row-hist-2'")
            }
            // Retrying FAILED row is allowed
            writable.execSQL(
                "UPDATE customer_import_row SET status = 'IMPORTED', error_code = NULL, error_summary = NULL, row_fingerprint = 'fixed', processed_at = 4000 WHERE id = 'row-hist-2'"
            )
        } finally {
            migratedDb.close()
            dbFile.delete()
        }
    }

    private fun loadSchemaJson(schemaFileName: String): JSONObject {
        val candidates = listOf(
            File("schemas/com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase/$schemaFileName"),
            File("app/schemas/com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase/$schemaFileName")
        )
        val schemaFile = candidates.firstOrNull { it.exists() }
            ?: error("Schema file $schemaFileName not found.")
        return JSONObject(schemaFile.readText())
    }

    private fun assertMatchesSchemaJson(
        db: SupportSQLiteDatabase,
        schemaFileName: String,
        tables: Set<String>
    ) {
        val entities = loadSchemaJson(schemaFileName)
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
            assertEquals("Column specs mismatch vs $schemaFileName for $tableName", expectedFields, tableColumnSpecs(db, tableName))

            val expectedIndices = mutableSetOf<String>()
            val indices = entity.getJSONArray("indices")
            for (j in 0 until indices.length()) {
                expectedIndices.add(indices.getJSONObject(j).getString("name"))
            }
            assertTrue(
                "Missing indices vs $schemaFileName for $tableName",
                tableIndexes(db, tableName).containsAll(expectedIndices)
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
            assertEquals("Foreign keys mismatch vs $schemaFileName for $tableName", expectedFks, tableForeignKeys(db, tableName))
        }
        assertEquals("All expected tables must exist in $schemaFileName", tables, matched)
    }

    private fun createSchemaFromJson(db: SQLiteDatabase, schemaFileName: String) {
        val database = loadSchemaJson(schemaFileName).getJSONObject("database")
        val entities = database.getJSONArray("entities")
        for (i in 0 until entities.length()) {
            val entity = entities.getJSONObject(i)
            val tableName = entity.getString("tableName")
            db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", tableName))
            val indices = entity.optJSONArray("indices") ?: continue
            for (j in 0 until indices.length()) {
                db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", tableName))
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
