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
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Migration6To7Test {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun migration6To7_createsSelectionTablePartialUniqueIndexAndTriggers_preservingRows() {
        val dbName = "migration_v6_to_v7.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        dbFile.delete()

        val v6Db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        createSchemaFrom6Json(v6Db)
        v6Db.execSQL(
            "INSERT INTO tenant VALUES ('t1', 'TK-1', 'Toko V6', 'Owner', '08123', 'ACTIVE', 1000, 1000, 1000)"
        )
        v6Db.execSQL(
            "INSERT INTO product_catalog VALUES ('p1', 't1', 'FRAGRANCE', 'Parfum Lama 1', 'Lokal', 1, 1000, 1000)"
        )
        v6Db.execSQL(
            "INSERT INTO product_catalog VALUES ('p2', 't1', 'FRAGRANCE', 'Parfum Lama 2', 'Lokal', 1, 1000, 1000)"
        )
        v6Db.execSQL(
            "INSERT INTO product_catalog VALUES ('p3', 't1', 'FRAGRANCE', 'Parfum Central', 'Brand', 1, 1000, 1000)"
        )
        // Two NULL central_catalog_item_id rows MUST remain allowed
        v6Db.execSQL(
            "INSERT INTO local_fragrance_profile VALUES ('lp1', 't1', 'p1', NULL, NULL, NULL, NULL, 'unisex', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 1)"
        )
        v6Db.execSQL(
            "INSERT INTO local_fragrance_profile VALUES ('lp2', 't1', 'p2', NULL, NULL, NULL, NULL, 'unisex', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 1)"
        )
        v6Db.execSQL(
            "INSERT INTO local_fragrance_profile VALUES ('lp3', 't1', 'p3', 'uuid-central-1', NULL, NULL, NULL, 'unisex', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 1)"
        )
        v6Db.execSQL("INSERT OR REPLACE INTO app_metadata VALUES ('schema_version', '6', 1000)")
        v6Db.execSQL("INSERT OR REPLACE INTO app_metadata VALUES ('migration_state', 'READY', 1000)")
        v6Db.version = DatabaseMigrations.SCHEMA_VERSION_6
        v6Db.close()

        val migratedDb = Room.databaseBuilder(context, PosParfumDatabase::class.java, dbName)
            .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .build()

        try {
            val writable = migratedDb.openHelper.writableDatabase
            assertEquals(
                DatabaseMigrations.CURRENT_SCHEMA_VERSION.toString(),
                metadataValue(writable, DatabaseMigrations.METADATA_KEY_SCHEMA_VERSION)
            )
            assertEquals("READY", metadataValue(writable, DatabaseMigrations.METADATA_KEY_MIGRATION_STATE))

            // Existing rows preserved
            writable.query("SELECT COUNT(*) FROM local_fragrance_profile").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(3, cursor.getInt(0))
            }

            // Valid selection row succeeds
            writable.execSQL(
                "INSERT INTO tenant_central_catalog_selection VALUES ('t1', 'uuid-central-1', 1, 2000, 2000)"
            )

            // CHECK trigger blocks invalid is_selected
            try {
                writable.execSQL(
                    "INSERT INTO tenant_central_catalog_selection VALUES ('t1', 'uuid-central-2', 2, 2000, 2000)"
                )
                fail("Expected CHECK trigger to reject is_selected = 2")
            } catch (_: SQLiteConstraintException) {
                // expected
            }

            // CHECK trigger blocks empty UUID
            try {
                writable.execSQL(
                    "INSERT INTO tenant_central_catalog_selection VALUES ('t1', '   ', 1, 2000, 2000)"
                )
                fail("Expected CHECK trigger to reject blank UUID")
            } catch (_: SQLiteConstraintException) {
                // expected
            }

            // Partial UNIQUE index rejects duplicate non-null (tenant_id, central_catalog_item_id)
            writable.execSQL(
                "INSERT INTO product_catalog VALUES ('p4', 't1', 'FRAGRANCE', 'Dup Central', 'Brand', 1, 1000, 1000)"
            )
            try {
                writable.execSQL(
                    "INSERT INTO local_fragrance_profile VALUES ('lp4', 't1', 'p4', 'uuid-central-1', NULL, NULL, NULL, 'unisex', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 1)"
                )
                fail("Expected partial unique index to reject duplicate non-null central_catalog_item_id")
            } catch (_: SQLiteConstraintException) {
                // expected
            }
        } finally {
            migratedDb.close()
            dbFile.delete()
        }
    }

    private fun createSchemaFrom6Json(db: SQLiteDatabase) {
        val candidates = listOf(
            File("schemas/com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase/6.json"),
            File("app/schemas/com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase/6.json")
        )
        val schemaFile = candidates.firstOrNull { it.isFile }
            ?: error("6.json schema file not found")
        val json = JSONObject(schemaFile.readText(Charsets.UTF_8))
        val entities = json.getJSONObject("database").getJSONArray("entities")
        for (i in 0 until entities.length()) {
            val entity = entities.getJSONObject(i)
            val tableName = entity.getString("tableName")
            val createSql = entity.getString("createSql").replace("\${TABLE_NAME}", tableName)
            db.execSQL(createSql)
            if (entity.has("indices")) {
                val indices = entity.getJSONArray("indices")
                for (j in 0 until indices.length()) {
                    val idxSql = indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", tableName)
                    db.execSQL(idxSql)
                }
            }
        }
    }

    private fun metadataValue(db: androidx.sqlite.db.SupportSQLiteDatabase, key: String): String? =
        db.query("SELECT `value` FROM app_metadata WHERE `key` = ?", arrayOf(key)).use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
}
