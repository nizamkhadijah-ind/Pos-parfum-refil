package com.sumberbarokah.posparfumrefill.data.local.migration

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class Migration12To13Test {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun migration12HistoricalTo14_preservesAllT19DataVerifiesSchemaAndIsolation() {
        val dbName = "migration_v12_historical_to_v14.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        dbFile.delete()

        val schema12 = loadSchemaJson("12.json")
        assertEquals(
            "12.json must match exact historical v12 identityHash from GitHub e94d42f^",
            HISTORICAL_V12_IDENTITY_HASH,
            schema12.getJSONObject("database").getString("identityHash")
        )

        val v12Db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            v12Db.execSQL("PRAGMA foreign_keys = ON")
            createSchemaFromJson(v12Db, schema12)
            DatabaseIntegritySql.V12_LEGACY_CRM_TRIGGERS.forEach { sql -> v12Db.execSQL(sql) }

            // Tenant, users (active OWNER + CASHIER per tenant to prove actor selection is tenant-scoped)
            v12Db.execSQL("INSERT INTO tenant VALUES ('t1', 'TK-1', 'Toko V12 A', 'Owner A', '08123', 'ACTIVE', 1000, 1000, 1000)")
            v12Db.execSQL("INSERT INTO tenant VALUES ('t2', 'TK-2', 'Toko V12 B', 'Owner B', '08124', 'ACTIVE', 1000, 1000, 1000)")
            v12Db.execSQL("INSERT INTO app_user VALUES ('u1-cashier', 't1', 'Kasir 1', 'CASHIER', 1, 900, 900)")
            v12Db.execSQL("INSERT INTO app_user VALUES ('u1-owner', 't1', 'Owner 1', 'OWNER', 1, 1000, 1000)")
            v12Db.execSQL("INSERT INTO app_user VALUES ('u2-owner', 't2', 'Owner 2', 'OWNER', 1, 1000, 1000)")

            // Products & customers
            v12Db.execSQL("INSERT INTO product_catalog VALUES ('p1', 't1', 'FRAGRANCE', 'Bergamot', 'Lokal', 1, 1000, 1000)")
            v12Db.execSQL("INSERT INTO product_catalog VALUES ('p2', 't1', 'SEED', 'Vanilla Madagaskar', 'Lokal', 1, 1000, 1000)")
            v12Db.execSQL("INSERT INTO product_catalog VALUES ('p-t2', 't2', 'FRAGRANCE', 'Cross Oud', 'Creed', 1, 1000, 1000)")
            v12Db.execSQL(
                "INSERT INTO customer_profile VALUES ('c1', 't1', 'CST000001', 'Rina', '6281234567890', 'Jl. Mawar', 0, 1, NULL, 1000, 1000)"
            )
            v12Db.execSQL(
                "INSERT INTO customer_profile VALUES ('c2', 't2', 'CST000001', 'Sari T2', '6281999999999', NULL, 0, 1, NULL, 1000, 1000)"
            )
            v12Db.execSQL("INSERT INTO refill_recipe VALUES ('r1', 't1', 'Standar 50%', 1, 1, 'u1-owner', 1000)")
            v12Db.execSQL(
                "INSERT INTO loyalty_config VALUES ('t1', 1, 10000, 1, 500, 'Potongan', 10, 90, 1, 5, 'Gratis 15ml', 15, 'u1-owner', 1000)"
            )

            // Historical v12 fragrance preferences (explicit text, product-only with NULL text, tenant 2)
            v12Db.execSQL(
                "INSERT INTO customer_fragrance_preference VALUES ('pref1', 't1', 'c1', 'p1', 'Bergamot Segar', 'LIKES', 1100)"
            )
            v12Db.execSQL(
                "INSERT INTO customer_fragrance_preference VALUES ('pref2', 't1', 'c1', 'p2', NULL, 'FAMILY', 1200)"
            )
            v12Db.execSQL(
                "INSERT INTO customer_fragrance_preference VALUES ('pref-t2', 't2', 'c2', 'p-t2', 'Oud Hangat', 'CHARACTER', 1300)"
            )

            // Historical v12 segments & multi-segment membership across tenants (case-insensitive name isolated per tenant)
            v12Db.execSQL("INSERT INTO customer_segment VALUES ('seg1', 't1', 'VIP Fresh', 'Pelanggan aroma segar', 1, 1400)")
            v12Db.execSQL("INSERT INTO customer_segment VALUES ('seg2', 't1', 'Loyal Woody', 'Pelanggan woody', 0, 1500)")
            v12Db.execSQL("INSERT INTO customer_segment VALUES ('seg-t2', 't2', 'vip fresh', 'Tenant 2 VIP', 1, 1600)")
            v12Db.execSQL("INSERT INTO customer_segment_member VALUES ('sm1', 't1', 'seg1', 'c1', 1450)")
            v12Db.execSQL("INSERT INTO customer_segment_member VALUES ('sm2', 't1', 'seg2', 'c1', 1550)")
            v12Db.execSQL("INSERT INTO customer_segment_member VALUES ('sm-t2', 't2', 'seg-t2', 'c2', 1650)")

            // Historical v12 import jobs & rows (including COMPLETED, PARTIAL, FAILED, and duplicate fingerprint in tenant 2)
            v12Db.execSQL(
                """
                INSERT INTO customer_import_job VALUES (
                    'job1', 't1', 'fp-shared', 'pelanggan_ok.csv', 'CSV', '{"name":0}',
                    'COMPLETED', 1, 1, 0, 0, 'u1-owner', 1700, 1710
                )
                """.trimIndent()
            )
            v12Db.execSQL(
                """
                INSERT INTO customer_import_job VALUES (
                    'job2', 't1', 'fp-partial', 'pelanggan_mixed.xlsx', 'XLSX', '{"name":0,"phone":1}',
                    'PARTIAL', 3, 1, 1, 1, 'u1-owner', 1800, 1850
                )
                """.trimIndent()
            )
            v12Db.execSQL(
                """
                INSERT INTO customer_import_job VALUES (
                    'job3', 't1', 'fp-failed', 'pelanggan_rusak.csv', 'CSV', '{}',
                    'FAILED', 1, 0, 0, 1, 'u1-owner', 1900, 1950
                )
                """.trimIndent()
            )
            v12Db.execSQL(
                """
                INSERT INTO customer_import_job VALUES (
                    'job-t2', 't2', 'fp-shared', 'tenant2.csv', 'CSV', '{}',
                    'COMPLETED', 1, 1, 0, 0, 'u2-owner', 2000, 2010
                )
                """.trimIndent()
            )

            v12Db.execSQL(
                "INSERT INTO customer_import_row VALUES ('row-ok', 't1', 'job2', 1, 'IMPORTED', 'Rina PII', '08123456', 'Jl. Rahasia', NULL, 'c1', 1, 1850)"
            )
            v12Db.execSQL(
                "INSERT INTO customer_import_row VALUES ('row-dup', 't1', 'job2', 2, 'SKIPPED_DUPLICATE', 'Dup PII', '08123456', NULL, 'WA sudah terdaftar', NULL, 1, 1850)"
            )
            v12Db.execSQL(
                "INSERT INTO customer_import_row VALUES ('row-fail', 't1', 'job2', 3, 'FAILED', 'Kosong PII', NULL, NULL, 'Nama kosong', NULL, 2, 1850)"
            )
            v12Db.execSQL(
                "INSERT INTO customer_import_row VALUES ('row-t2', 't2', 'job-t2', 1, 'IMPORTED', 'Sari T2', '081999', NULL, NULL, 'c2', 1, 2010)"
            )

            v12Db.execSQL("INSERT OR REPLACE INTO app_metadata VALUES ('schema_version', '12', 1000)")
            v12Db.execSQL("INSERT OR REPLACE INTO app_metadata VALUES ('migration_state', 'READY', 1000)")
            v12Db.version = DatabaseMigrations.SCHEMA_VERSION_12
        } finally {
            v12Db.close()
        }

        // Upgrade via Room ALL_MIGRATIONS (no destructive migration allowed!)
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

            // Pre-existing non-T19 data preserved
            readable.query("SELECT name FROM customer_profile WHERE id = 'c1'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Rina", c.getString(0))
            }
            readable.query("SELECT recipe_name FROM refill_recipe WHERE id = 'r1'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Standar 50%", c.getString(0))
            }
            readable.query("SELECT bisi_max_free_refill_ml FROM loyalty_config WHERE tenant_id = 't1'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(15, c.getInt(0))
            }

            // Legacy table removed, legacy triggers removed
            assertFalse("customer_import_job must be migrated to customer_import_batch", tableExists(readable, "customer_import_job"))
            assertFalse(triggerExists(readable, "trg_customer_import_job_check_insert"))
            assertFalse(triggerExists(readable, "trg_customer_import_job_check_update"))
            assertFalse(triggerExists(readable, "trg_customer_import_job_no_delete"))

            // Preferences preserved and tenant-scoped created_by resolved to active OWNER
            readable.query("SELECT preference_value, created_by, updated_at FROM customer_fragrance_preference WHERE id = 'pref1'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Bergamot Segar", c.getString(0))
                assertEquals("u1-owner", c.getString(1))
                assertEquals(1100L, c.getLong(2))
            }
            readable.query("SELECT preference_value, created_by FROM customer_fragrance_preference WHERE id = 'pref2'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Vanilla Madagaskar", c.getString(0))
                assertEquals("u1-owner", c.getString(1))
            }
            readable.query("SELECT preference_value, created_by FROM customer_fragrance_preference WHERE id = 'pref-t2'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Oud Hangat", c.getString(0))
                assertEquals("u2-owner", c.getString(1))
            }

            // Segments & multi-segment membership preserved with tenant-scoped created_by
            readable.query("SELECT segment_name, is_active, updated_at, created_by FROM customer_segment WHERE id = 'seg2'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Loyal Woody", c.getString(0))
                assertEquals(0, c.getInt(1))
                assertEquals(1500L, c.getLong(2))
                assertEquals("u1-owner", c.getString(3))
            }
            readable.query("SELECT created_by FROM customer_segment WHERE id = 'seg-t2'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("u2-owner", c.getString(0))
            }
            assertEquals(2L, queryLong(readable, "SELECT COUNT(*) FROM customer_segment_member WHERE tenant_id = 't1' AND customer_id = 'c1'"))
            readable.query("SELECT created_by FROM customer_segment_member WHERE id = 'sm-t2'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("u2-owner", c.getString(0))
            }

            // Import jobs migrated to import batches with row counts & statuses preserved (FAILED -> PARTIAL)
            assertEquals(4L, queryLong(readable, "SELECT COUNT(*) FROM customer_import_batch"))
            readable.query("SELECT file_name_snapshot, status, total_rows, success_rows, failed_rows, created_by, completed_at FROM customer_import_batch WHERE id = 'job2'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("pelanggan_mixed.xlsx", c.getString(0))
                assertEquals("PARTIAL", c.getString(1))
                assertEquals(3, c.getInt(2))
                assertEquals(1, c.getInt(3))
                assertEquals(1, c.getInt(4))
                assertEquals("u1-owner", c.getString(5))
                assertEquals(1850L, c.getLong(6))
            }
            readable.query("SELECT status, failed_rows FROM customer_import_batch WHERE id = 'job3'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("PARTIAL", c.getString(0))
                assertEquals(1, c.getInt(1))
            }

            // Import rows migrated with metadata only (NO raw PII columns)
            assertEquals(4L, queryLong(readable, "SELECT COUNT(*) FROM customer_import_row"))
            val importRowCols = tableColumns(readable, "customer_import_row")
            assertFalse(importRowCols.contains("raw_name"))
            assertFalse(importRowCols.contains("raw_phone"))
            assertFalse(importRowCols.contains("raw_address"))

            readable.query("SELECT batch_id, source_row_number, row_fingerprint, customer_id, status, error_code, error_summary, processed_at FROM customer_import_row WHERE id = 'row-ok'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("job2", c.getString(0))
                assertEquals(1, c.getInt(1))
                assertEquals("legacy:row-ok:1", c.getString(2))
                assertEquals("c1", c.getString(3))
                assertEquals("IMPORTED", c.getString(4))
                assertTrue(c.isNull(5))
                assertTrue(c.isNull(6))
                assertEquals(1850L, c.getLong(7))
            }
            readable.query("SELECT status, error_code, error_summary FROM customer_import_row WHERE id = 'row-dup'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("SKIPPED_DUPLICATE", c.getString(0))
                assertEquals("IMPORT_DUPLICATE_SKIPPED", c.getString(1))
                assertEquals("WA sudah terdaftar", c.getString(2))
            }
            readable.query("SELECT status, error_code, error_summary FROM customer_import_row WHERE id = 'row-fail'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("FAILED", c.getString(0))
                assertEquals("LEGACY_IMPORT_FAILED", c.getString(1))
                assertEquals("Nama kosong", c.getString(2))
            }

            // Verify exact schema specs (affinity, NOT NULL, default, indices, unique, FKs) vs 13.json and 14.json
            val t19Tables = setOf(
                "customer_fragrance_preference",
                "customer_segment",
                "customer_segment_member",
                "customer_import_batch",
                "customer_import_row"
            )
            val t21Tables = setOf(
                "perfume_blend_formula",
                "perfume_blend_formula_version",
                "perfume_blend_formula_component"
            )
            assertMatchesSchemaJson(readable, "13.json", t19Tables + t21Tables)
            assertMatchesSchemaJson(readable, "14.json", t19Tables)

            // Zero FK violations
            readable.query("PRAGMA foreign_key_check").use { c ->
                assertTrue("Expected no FK violations after v12->v13->v14 migration", !c.moveToFirst())
            }

            // Verify revised T19 + T21 triggers & cross-tenant isolation
            val writable = migratedDb.openHelper.writableDatabase
            assertThrowsConstraint {
                writable.execSQL(
                    "INSERT INTO customer_fragrance_preference VALUES ('pf-xt-u', 't1', 'c1', 'p1', 'LIKES', 'Cross user', 2000, 2000, 'u2-owner')"
                )
            }
            assertThrowsConstraint {
                writable.execSQL(
                    "INSERT INTO customer_segment VALUES ('seg-dup', 't1', '  vip fresh  ', 'Dup', 1, 2000, 2000, 'u1-owner')"
                )
            }
            assertThrowsConstraint {
                writable.execSQL("INSERT INTO customer_segment_member VALUES ('sm-xt', 't1', 'seg-t2', 'c1', 2000, 'u1-owner')")
            }
            assertThrowsConstraint {
                writable.execSQL("UPDATE customer_import_row SET status = 'FAILED' WHERE id = 'row-ok'")
            }
            writable.execSQL(
                "UPDATE customer_import_row SET status = 'IMPORTED', error_code = NULL, error_summary = NULL, row_fingerprint = 'retried-3', processed_at = 3000 WHERE id = 'row-fail'"
            )

            // T21 blend assistant cross-tenant check & immutability
            assertThrowsConstraint {
                writable.execSQL(
                    "INSERT INTO perfume_blend_formula VALUES ('f-xt', 't1', 'c2', 'Bad Cross', 'ACTIVE', 1, 'u1-owner', 'u1-owner', 2000, 2000)"
                )
            }
            writable.execSQL(
                "INSERT INTO perfume_blend_formula VALUES ('f1', 't1', 'c1', 'Fresh Blend', 'ACTIVE', 1, 'u1-owner', 'u1-owner', 2000, 2000)"
            )
            writable.execSQL(
                "INSERT INTO perfume_blend_formula_version VALUES ('fv1', 't1', 'f1', 1, 'Fresh Blend', 30, 'Uji 1', 'Disclaimer', 'k1', 'u1-owner', 2000)"
            )
            writable.execSQL(
                "INSERT INTO perfume_blend_formula_component VALUES ('fc1', 't1', 'fv1', 1, 'LOCAL_PRODUCT', 'p1', NULL, 'Bergamot', 'Lokal', NULL, NULL, NULL, NULL, NULL, 60, 18, 2000)"
            )
            assertThrowsConstraint {
                writable.execSQL(
                    "INSERT INTO perfume_blend_formula_component VALUES ('fc-xt', 't1', 'fv1', 2, 'LOCAL_PRODUCT', 'p-t2', NULL, 'Cross', NULL, NULL, NULL, NULL, NULL, NULL, 40, 12, 2000)"
                )
            }
            assertThrowsConstraint {
                writable.execSQL("UPDATE perfume_blend_formula_version SET test_notes = 'Edited' WHERE id = 'fv1'")
            }
        } finally {
            migratedDb.close()
            dbFile.delete()
        }
    }

    @Test
    fun migration12Historical_missingTenantActor_abortsAndRollsBackAtomically() {
        val dbName = "migration_v12_missing_actor.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        dbFile.delete()

        val v12Db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            createSchemaFromJson(v12Db, loadSchemaJson("12.json"))
            v12Db.execSQL("INSERT INTO tenant VALUES ('t-orphan', 'TK-ORPH', 'Toko Tanpa User', 'Owner', '08129', 'ACTIVE', 1000, 1000, 1000)")
            v12Db.execSQL("INSERT INTO customer_segment VALUES ('seg-orphan', 't-orphan', 'Orphan Segment', NULL, 1, 1000)")
            v12Db.execSQL("INSERT OR REPLACE INTO app_metadata VALUES ('schema_version', '12', 1000)")
            v12Db.execSQL("INSERT OR REPLACE INTO app_metadata VALUES ('migration_state', 'READY', 1000)")
            v12Db.version = DatabaseMigrations.SCHEMA_VERSION_12
        } finally {
            v12Db.close()
        }

        val migratedDb = Room.databaseBuilder(context, PosParfumDatabase::class.java, dbName)
            .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .build()

        var thrown: Throwable? = null
        try {
            migratedDb.openHelper.writableDatabase
        } catch (t: Throwable) {
            thrown = t
        } finally {
            migratedDb.close()
        }

        assertTrue("Expected MIGRATION_12_13_ABORTED, got $thrown", thrown?.message?.contains("MIGRATION_12_13_ABORTED") == true)

        // Confirm rollback left original historical v12 database completely intact
        val checkDb = SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READONLY)
        try {
            assertEquals(DatabaseMigrations.SCHEMA_VERSION_12, checkDb.version)
            checkDb.rawQuery("SELECT segment_name FROM customer_segment WHERE id = 'seg-orphan'", null).use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Orphan Segment", c.getString(0))
            }
            checkDb.rawQuery("SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = 'customer_import_job'", null).use { c ->
                assertTrue("Rollback must keep customer_import_job", c.moveToFirst())
            }
        } finally {
            checkDb.close()
            dbFile.delete()
        }
    }

    @Test
    fun migration12RewrittenDevSchema_upgradesSafelyToV14WithoutDataLoss() {
        val dbName = "migration_v12_rewritten_dev_to_v14.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        dbFile.delete()

        val v12Db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            // Start from 13.json without T21 tables to emulate a dev DB created on commit e94d42f9.
            val schema13 = loadSchemaJson("13.json")
            val entities = schema13.getJSONObject("database").getJSONArray("entities")
            val t21 = setOf("perfume_blend_formula", "perfume_blend_formula_version", "perfume_blend_formula_component")
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val tableName = entity.getString("tableName")
                if (tableName in t21) continue
                v12Db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", tableName))
                val indices = entity.optJSONArray("indices") ?: continue
                for (j in 0 until indices.length()) {
                    v12Db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", tableName))
                }
            }
            v12Db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            v12Db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '01b56dbc16d9ff48ea2bf90f952f88ab')")
            v12Db.execSQL("INSERT INTO tenant VALUES ('t1', 'TK-1', 'Toko Dev', 'Owner', '08123', 'ACTIVE', 1000, 1000, 1000)")
            v12Db.execSQL("INSERT INTO app_user VALUES ('u1', 't1', 'Owner', 'OWNER', 1, 1000, 1000)")
            v12Db.execSQL("INSERT INTO customer_profile VALUES ('c1', 't1', 'CST000001', 'Rina', '6281234', NULL, 0, 1, NULL, 1000, 1000)")
            v12Db.execSQL("INSERT INTO customer_fragrance_preference VALUES ('pref-dev', 't1', 'c1', NULL, 'LIKES', 'Vanilla', 1000, 1000, 'u1')")
            v12Db.execSQL("INSERT OR REPLACE INTO app_metadata VALUES ('schema_version', '12', 1000)")
            v12Db.execSQL("INSERT OR REPLACE INTO app_metadata VALUES ('migration_state', 'READY', 1000)")
            v12Db.version = DatabaseMigrations.SCHEMA_VERSION_12
        } finally {
            v12Db.close()
        }

        val migratedDb = Room.databaseBuilder(context, PosParfumDatabase::class.java, dbName)
            .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .build()

        try {
            val readable = migratedDb.openHelper.readableDatabase
            assertEquals(DatabaseMigrations.CURRENT_SCHEMA_VERSION.toString(), metadataValue(readable, DatabaseMigrations.METADATA_KEY_SCHEMA_VERSION))
            readable.query("SELECT preference_value FROM customer_fragrance_preference WHERE id = 'pref-dev'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Vanilla", c.getString(0))
            }
            readable.query("PRAGMA foreign_key_check").use { c ->
                assertTrue(!c.moveToFirst())
            }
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

    private fun createSchemaFromJson(db: SQLiteDatabase, schemaRoot: JSONObject) {
        val database = schemaRoot.getJSONObject("database")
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

            val expectedIndices = mutableMapOf<String, IndexSpec>()
            val indices = entity.getJSONArray("indices")
            for (j in 0 until indices.length()) {
                val idx = indices.getJSONObject(j)
                val cols = mutableListOf<String>()
                val colArr = idx.getJSONArray("columnNames")
                for (k in 0 until colArr.length()) cols.add(colArr.getString(k))
                expectedIndices[idx.getString("name")] = IndexSpec(
                    unique = idx.optBoolean("unique", false),
                    columns = cols
                )
            }
            val actualIndices = tableIndexSpecs(db, tableName)
            expectedIndices.forEach { (name, spec) ->
                assertEquals("Index mismatch vs $schemaFileName for $tableName.$name", spec, actualIndices[name])
            }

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
        assertEquals(tables, matched)
    }

    private data class ColumnSpec(
        val name: String,
        val affinity: String,
        val notNull: Boolean,
        val defaultValue: String?
    )

    private data class IndexSpec(
        val unique: Boolean,
        val columns: List<String>
    )

    private fun tableExists(db: SupportSQLiteDatabase, table: String): Boolean =
        db.query("SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?", arrayOf(table)).use { c ->
            c.moveToFirst()
        }

    private fun triggerExists(db: SupportSQLiteDatabase, trigger: String): Boolean =
        db.query("SELECT 1 FROM sqlite_master WHERE type = 'trigger' AND name = ?", arrayOf(trigger)).use { c ->
            c.moveToFirst()
        }

    private fun tableColumns(db: SupportSQLiteDatabase, table: String): List<String> {
        val result = mutableListOf<String>()
        db.query("PRAGMA table_info($table)").use { cursor ->
            val idx = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) result.add(cursor.getString(idx))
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

    private fun tableIndexSpecs(db: SupportSQLiteDatabase, table: String): Map<String, IndexSpec> {
        val result = mutableMapOf<String, IndexSpec>()
        db.query("PRAGMA index_list($table)").use { cursor ->
            val nameIdx = cursor.getColumnIndexOrThrow("name")
            val uniqueIdx = cursor.getColumnIndexOrThrow("unique")
            while (cursor.moveToNext()) {
                val name = cursor.getString(nameIdx)
                val unique = cursor.getInt(uniqueIdx) == 1
                val cols = mutableListOf<String>()
                db.query("PRAGMA index_info(`$name`)").use { infoCursor ->
                    val colIdx = infoCursor.getColumnIndexOrThrow("name")
                    while (infoCursor.moveToNext()) cols.add(infoCursor.getString(colIdx))
                }
                result[name] = IndexSpec(unique = unique, columns = cols)
            }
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

    private fun queryLong(db: SupportSQLiteDatabase, sql: String): Long =
        db.query(sql).use { c -> if (c.moveToFirst()) c.getLong(0) else 0L }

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

    companion object {
        private const val HISTORICAL_V12_IDENTITY_HASH = "9b215d51b9c2f058738bd7cc7a1fa7e3"
    }
}
