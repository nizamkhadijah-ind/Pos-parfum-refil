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
class Migration13To14Test {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun migration13To14_matches14JsonPreservesT01ToT21DataAndEnforcesTriggers() {
        val dbName = "migration_v13_to_v14.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        dbFile.delete()

        val v13Db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            createSchemaFromJson(v13Db, "13.json")
            v13Db.execSQL("INSERT INTO tenant VALUES ('t1', 'TK-1', 'Toko V13', 'Owner', '08123', 'ACTIVE', 1000, 1000, 1000)")
            v13Db.execSQL("INSERT INTO tenant VALUES ('t2', 'TK-2', 'Toko V13 B', 'Owner B', '08124', 'ACTIVE', 1000, 1000, 1000)")
            v13Db.execSQL("INSERT INTO app_user VALUES ('u1', 't1', 'Owner 1', 'OWNER', 1, 1000, 1000)")
            v13Db.execSQL("INSERT INTO app_user VALUES ('u2', 't2', 'Owner 2', 'OWNER', 1, 1000, 1000)")
            v13Db.execSQL("INSERT INTO product_catalog VALUES ('p1', 't1', 'FRAGRANCE', 'Bergamot', 'Lokal', 1, 1000, 1000)")
            v13Db.execSQL("INSERT INTO customer_profile VALUES ('c1', 't1', 'CST000001', 'Rina', '6281234567890', 'Jl. Mawar', 0, 1, NULL, 1000, 1000)")
            v13Db.execSQL("INSERT INTO refill_recipe VALUES ('r1', 't1', 'Standar 50%', 1, 1, 'u1', 1000)")
            v13Db.execSQL("INSERT INTO perfume_blend_formula VALUES ('bf1', 't1', 'c1', 'Blend T21', 'ACTIVE', 1, 'u1', 'u1', 1000, 1000)")
            v13Db.execSQL("INSERT INTO perfume_blend_formula_version VALUES ('bfv1', 't1', 'bf1', 1, 'Blend T21', 30, 'Uji T21', 'Disclaimer', 't21-k1', 'u1', 1000)")
            v13Db.execSQL("INSERT OR REPLACE INTO app_metadata VALUES ('schema_version', '13', 1000)")
            v13Db.execSQL("INSERT OR REPLACE INTO app_metadata VALUES ('migration_state', 'READY', 1000)")
            v13Db.version = DatabaseMigrations.SCHEMA_VERSION_13
        } finally {
            v13Db.close()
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

            // Verify T01-T21 data preserved
            readable.query("SELECT formula_name FROM perfume_blend_formula WHERE id = 'bf1'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Blend T21", c.getString(0))
            }
            readable.query("SELECT recipe_name FROM refill_recipe WHERE id = 'r1'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Standar 50%", c.getString(0))
            }

            val t22Tables = setOf(
                "essential_oil_ingredient",
                "essential_oil_safety_reference",
                "essential_oil_formula",
                "essential_oil_formula_version",
                "essential_oil_formula_component"
            )
            assertMatchesSchemaJson(readable, schemaFileName = "14.json", tables = t22Tables)

            readable.query("PRAGMA foreign_key_check").use { c ->
                assertTrue("Expected no FK violations after v13->v14 migration", !c.moveToFirst())
            }

            val writable = migratedDb.openHelper.writableDatabase
            // Seed valid ingredients across tenants
            writable.execSQL(
                "INSERT INTO essential_oil_ingredient VALUES ('i1', 't1', 'Lavender', 'Lavandula angustifolia', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'ACTIVE', 'u1', 'u1', 2000, 2000)"
            )
            writable.execSQL(
                "INSERT INTO essential_oil_ingredient VALUES ('i2', 't1', 'Orange', 'Citrus sinensis', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'ACTIVE', 'u1', 'u1', 2000, 2000)"
            )
            writable.execSQL(
                "INSERT INTO essential_oil_ingredient VALUES ('i-t2', 't2', 'Cedar', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'ACTIVE', 'u2', 'u2', 2000, 2000)"
            )

            // IFF safety publisher blocked at DB trigger level
            assertThrowsConstraint {
                writable.execSQL(
                    "INSERT INTO essential_oil_safety_reference VALUES ('sr-iff', 't1', 'i1', 'OFFICIAL_STANDARD', 'IFF', 'Compendium', NULL, NULL, NULL, NULL, NULL, 'UNREVIEWED', NULL, 'u1', 2000, 2000)"
                )
            }
            assertThrowsConstraint {
                writable.execSQL(
                    "INSERT INTO essential_oil_safety_reference VALUES ('sr-iff2', 't1', 'i1', 'OFFICIAL_STANDARD', 'International Flavors & Fragrances Inc', 'Compendium', NULL, NULL, NULL, NULL, NULL, 'UNREVIEWED', NULL, 'u1', 2000, 2000)"
                )
            }

            // Valid non-IFF reference succeeds, DELETE blocked
            writable.execSQL(
                "INSERT INTO essential_oil_safety_reference VALUES ('sr1', 't1', 'i1', 'SUPPLIER_SDS', 'PT Aroma', 'SDS Lavender', 'v1', NULL, NULL, 'Sec 2', NULL, 'UNREVIEWED', NULL, 'u1', 2000, 2000)"
            )
            assertThrowsConstraint {
                writable.execSQL("DELETE FROM essential_oil_safety_reference WHERE id = 'sr1'")
            }

            // BLENDING valid inserts
            writable.execSQL(
                "INSERT INTO essential_oil_formula VALUES ('f1', 't1', 'Blend 1', 'BLENDING', 'Diffuser', 'DIFFUSION', 'ACTIVE', 1, 'u1', 'u1', 2000, 2000)"
            )
            writable.execSQL(
                "INSERT INTO essential_oil_formula_version VALUES ('fv1', 't1', 'f1', 1, 'Blend 1', 'BLENDING', 'Diffuser', 'DIFFUSION', 10, NULL, NULL, 'BELUM DITINJAU', 'k1', 'u1', 2000)"
            )
            writable.execSQL(
                "INSERT INTO essential_oil_formula_component VALUES ('fc1', 't1', 'fv1', 'i1', 1, 'Lavender', 'Lavandula angustifolia', NULL, NULL, NULL, NULL, NULL, 60, 6, 'UNREVIEWED', NULL, 2000)"
            )
            // Cross-tenant ingredient FK rejected
            assertThrowsConstraint {
                writable.execSQL(
                    "INSERT INTO essential_oil_formula_component VALUES ('fc-xt', 't1', 'fv1', 'i-t2', 2, 'Cedar', NULL, NULL, NULL, NULL, NULL, NULL, 40, 4, 'NO_REFERENCE', NULL, 2000)"
                )
            }
            // Immutability triggers on version & component
            assertThrowsConstraint {
                writable.execSQL("UPDATE essential_oil_formula_version SET formula_notes = 'Hack' WHERE id = 'fv1'")
            }
            assertThrowsConstraint {
                writable.execSQL("DELETE FROM essential_oil_formula_version WHERE id = 'fv1'")
            }
            assertThrowsConstraint {
                writable.execSQL("UPDATE essential_oil_formula_component SET percentage = 80 WHERE id = 'fc1'")
            }
            assertThrowsConstraint {
                writable.execSQL("DELETE FROM essential_oil_formula_component WHERE id = 'fc1'")
            }
            assertThrowsConstraint {
                writable.execSQL("UPDATE essential_oil_formula SET latest_version_number = 0 WHERE id = 'f1'")
            }
            assertThrowsConstraint {
                writable.execSQL("DELETE FROM essential_oil_formula WHERE id = 'f1'")
            }

            // LAYERING rejects non-null target_total_ml, percentage, or calculated_volume_ml
            writable.execSQL(
                "INSERT INTO essential_oil_formula VALUES ('f-lay', 't1', 'Layer 1', 'LAYERING', NULL, 'INHALATION', 'ACTIVE', 1, 'u1', 'u1', 2000, 2000)"
            )
            assertThrowsConstraint {
                writable.execSQL(
                    "INSERT INTO essential_oil_formula_version VALUES ('fv-lay-bad', 't1', 'f-lay', 1, 'Layer 1', 'LAYERING', NULL, 'INHALATION', 10, NULL, NULL, 'BELUM DITINJAU', 'k-lay-bad', 'u1', 2000)"
                )
            }
            writable.execSQL(
                "INSERT INTO essential_oil_formula_version VALUES ('fv-lay', 't1', 'f-lay', 1, 'Layer 1', 'LAYERING', NULL, 'INHALATION', NULL, NULL, NULL, 'BELUM DITINJAU', 'k-lay', 'u1', 2000)"
            )
            assertThrowsConstraint {
                writable.execSQL(
                    "INSERT INTO essential_oil_formula_component VALUES ('fc-lay-bad', 't1', 'fv-lay', 'i1', 1, 'Lavender', NULL, NULL, NULL, NULL, NULL, NULL, 100, NULL, 'UNREVIEWED', NULL, 2000)"
                )
            }
            writable.execSQL(
                "INSERT INTO essential_oil_formula_component VALUES ('fc-lay', 't1', 'fv-lay', 'i1', 1, 'Lavender', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'UNREVIEWED', NULL, 2000)"
            )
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
