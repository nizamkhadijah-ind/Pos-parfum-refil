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
    fun migration12To13_matches13JsonPreservesV12DataAndEnforcesTriggers() {
        val dbName = "migration_v12_to_v13.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        dbFile.delete()

        val v12Db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            createSchemaFromJson(v12Db, "12.json")
            v12Db.execSQL("INSERT INTO tenant VALUES ('t1', 'TK-1', 'Toko V12', 'Owner', '08123', 'ACTIVE', 1000, 1000, 1000)")
            v12Db.execSQL("INSERT INTO tenant VALUES ('t2', 'TK-2', 'Toko V12 B', 'Owner B', '08124', 'ACTIVE', 1000, 1000, 1000)")
            v12Db.execSQL("INSERT INTO app_user VALUES ('u1', 't1', 'Owner 1', 'OWNER', 1, 1000, 1000)")
            v12Db.execSQL("INSERT INTO app_user VALUES ('u2', 't2', 'Owner 2', 'OWNER', 1, 1000, 1000)")
            v12Db.execSQL("INSERT INTO product_catalog VALUES ('p1', 't1', 'FRAGRANCE', 'Bergamot', 'Lokal', 1, 1000, 1000)")
            v12Db.execSQL("INSERT INTO product_catalog VALUES ('p2', 't1', 'SEED', 'Vanilla', 'Lokal', 1, 1000, 1000)")
            v12Db.execSQL("INSERT INTO product_catalog VALUES ('p-t2', 't2', 'FRAGRANCE', 'Cross Oud', 'Creed', 1, 1000, 1000)")
            v12Db.execSQL(
                "INSERT INTO customer_profile VALUES ('c1', 't1', 'CST000001', 'Rina', '6281234567890', 'Jl. Mawar', 0, 1, NULL, 1000, 1000)"
            )
            v12Db.execSQL(
                "INSERT INTO customer_profile VALUES ('c2', 't2', 'CST000001', 'Sari T2', '6281999999999', NULL, 0, 1, NULL, 1000, 1000)"
            )
            v12Db.execSQL("INSERT INTO refill_recipe VALUES ('r1', 't1', 'Standar 50%', 1, 1, 'u1', 1000)")
            v12Db.execSQL(
                "INSERT INTO loyalty_config VALUES ('t1', 1, 10000, 1, 500, 'Potongan', 10, 90, 1, 5, 'Gratis 15ml', 15, 'u1', 1000)"
            )
            v12Db.execSQL(
                "INSERT INTO customer_fragrance_preference VALUES ('pref1', 't1', 'c1', 'p1', 'LIKES', 'Bergamot Segar', 1000, 1000, 'u1')"
            )
            v12Db.execSQL(
                "INSERT INTO customer_segment VALUES ('seg1', 't1', 'VIP Fresh', 'Pelanggan aroma segar', 1, 1000, 1000, 'u1')"
            )
            v12Db.execSQL(
                "INSERT INTO customer_segment_member VALUES ('sm1', 't1', 'seg1', 'c1', 1000, 'u1')"
            )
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
            assertEquals(
                DatabaseMigrations.CURRENT_SCHEMA_VERSION.toString(),
                metadataValue(readable, DatabaseMigrations.METADATA_KEY_SCHEMA_VERSION)
            )
            assertEquals(
                DatabaseMigrations.MIGRATION_STATE_READY,
                metadataValue(readable, DatabaseMigrations.METADATA_KEY_MIGRATION_STATE)
            )

            // Existing v12 T01-T19 data preserved untouched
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
            readable.query("SELECT preference_value FROM customer_fragrance_preference WHERE id = 'pref1'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Bergamot Segar", c.getString(0))
            }
            readable.query("SELECT segment_name FROM customer_segment WHERE id = 'seg1'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("VIP Fresh", c.getString(0))
            }
            readable.query("SELECT customer_id FROM customer_segment_member WHERE id = 'sm1'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("c1", c.getString(0))
            }

            val t21Tables = mapOf(
                "perfume_blend_formula" to listOf(
                    "id", "tenant_id", "customer_id", "formula_name", "status",
                    "latest_version_number", "created_by", "updated_by", "created_at", "updated_at"
                ),
                "perfume_blend_formula_version" to listOf(
                    "id", "tenant_id", "formula_id", "version_number", "formula_name_snapshot",
                    "target_total_ml", "test_notes", "experiment_disclaimer_snapshot",
                    "idempotency_key", "created_by", "created_at"
                ),
                "perfume_blend_formula_component" to listOf(
                    "id", "tenant_id", "formula_version_id", "component_order", "source_type",
                    "product_id", "central_catalog_item_id", "aroma_name_snapshot", "brand_snapshot",
                    "fragrance_family_snapshot", "top_notes_snapshot", "middle_notes_snapshot",
                    "base_notes_snapshot", "overall_notes_snapshot", "percentage", "calculated_ml", "created_at"
                )
            )
            t21Tables.forEach { (table, expectedCols) ->
                assertEquals("Column mismatch for $table", expectedCols, tableColumns(readable, table))
            }

            assertMatchesSchemaJson(readable, schemaFileName = "13.json", tables = t21Tables.keys)

            readable.query("PRAGMA foreign_key_check").use { c ->
                assertTrue("Expected no FK violations after v12->v13 migration", !c.moveToFirst())
            }

            val writable = migratedDb.openHelper.writableDatabase
            // Cross-tenant customer FK rejected
            assertThrowsConstraint {
                writable.execSQL(
                    "INSERT INTO perfume_blend_formula VALUES ('f-xt', 't1', 'c2', 'Bad Cross', 'ACTIVE', 1, 'u1', 'u1', 2000, 2000)"
                )
            }
            // Valid formula v1 insert
            writable.execSQL(
                "INSERT INTO perfume_blend_formula VALUES ('f1', 't1', 'c1', 'Fresh Blend', 'ACTIVE', 1, 'u1', 'u1', 2000, 2000)"
            )
            writable.execSQL(
                "INSERT INTO perfume_blend_formula_version VALUES ('fv1', 't1', 'f1', 1, 'Fresh Blend', 30, 'Uji 1', 'Disclaimer', 'k1', 'u1', 2000)"
            )
            writable.execSQL(
                "INSERT INTO perfume_blend_formula_component VALUES ('fc1', 't1', 'fv1', 1, 'LOCAL_PRODUCT', 'p1', NULL, 'Bergamot', 'Lokal', NULL, NULL, NULL, NULL, NULL, 60, 18, 2000)"
            )
            writable.execSQL(
                "INSERT INTO perfume_blend_formula_component VALUES ('fc2', 't1', 'fv1', 2, 'LOCAL_PRODUCT', 'p2', NULL, 'Vanilla', 'Lokal', NULL, NULL, NULL, NULL, NULL, 40, 12, 2000)"
            )

            // Cross-tenant product FK rejected
            assertThrowsConstraint {
                writable.execSQL(
                    "INSERT INTO perfume_blend_formula_component VALUES ('fc-xt', 't1', 'fv1', 3, 'LOCAL_PRODUCT', 'p-t2', NULL, 'Cross', NULL, NULL, NULL, NULL, NULL, NULL, 10, 3, 2000)"
                )
            }
            // Decreasing latest_version_number rejected
            assertThrowsConstraint {
                writable.execSQL("UPDATE perfume_blend_formula SET latest_version_number = 0 WHERE id = 'f1'")
            }
            // Update/Delete on immutable tables rejected
            assertThrowsConstraint {
                writable.execSQL("UPDATE perfume_blend_formula_version SET test_notes = 'Edited' WHERE id = 'fv1'")
            }
            assertThrowsConstraint {
                writable.execSQL("DELETE FROM perfume_blend_formula_version WHERE id = 'fv1'")
            }
            assertThrowsConstraint {
                writable.execSQL("UPDATE perfume_blend_formula_component SET percentage = 70 WHERE id = 'fc1'")
            }
            assertThrowsConstraint {
                writable.execSQL("DELETE FROM perfume_blend_formula_component WHERE id = 'fc1'")
            }
            assertThrowsConstraint {
                writable.execSQL("DELETE FROM perfume_blend_formula WHERE id = 'f1'")
            }
        } finally {
            migratedDb.close()
            dbFile.delete()
        }
    }

    private fun createSchemaFromJson(db: SQLiteDatabase, schemaFileName: String) {
        val candidates = listOf(
            File("schemas/com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase/$schemaFileName"),
            File("app/schemas/com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase/$schemaFileName")
        )
        val schemaFile = candidates.firstOrNull { it.exists() }
            ?: error("Schema file $schemaFileName not found.")
        val database = JSONObject(schemaFile.readText()).getJSONObject("database")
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

            val expectedCols = mutableListOf<String>()
            val fields = entity.getJSONArray("fields")
            for (j in 0 until fields.length()) {
                expectedCols.add(fields.getJSONObject(j).getString("columnName"))
            }
            assertEquals("Column list mismatch for $tableName", expectedCols, tableColumns(db, tableName))

            val expectedIndices = mutableSetOf<String>()
            val indices = entity.getJSONArray("indices")
            for (j in 0 until indices.length()) {
                expectedIndices.add(indices.getJSONObject(j).getString("name"))
            }
            assertTrue(tableIndexes(db, tableName).containsAll(expectedIndices))
        }
        assertEquals(tables, matched)
    }

    private fun tableColumns(db: SupportSQLiteDatabase, table: String): List<String> {
        val result = mutableListOf<String>()
        db.query("PRAGMA table_info($table)").use { cursor ->
            val idx = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) result.add(cursor.getString(idx))
        }
        return result
    }

    private fun tableIndexes(db: SupportSQLiteDatabase, table: String): Set<String> {
        val result = mutableSetOf<String>()
        db.query("PRAGMA index_list($table)").use { cursor ->
            val idx = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) result.add(cursor.getString(idx))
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
