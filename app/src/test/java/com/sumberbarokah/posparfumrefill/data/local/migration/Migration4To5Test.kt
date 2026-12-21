package com.sumberbarokah.posparfumrefill.data.local.migration

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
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
class Migration4To5Test {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun migration4To5_createsMethanolWashConfigWithoutPriceColumnsAndInstallsTriggers() {
        val dbName = "migration_v4_to_v5.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        dbFile.delete()

        val v4Db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        createSchemaFrom4Json(v4Db)
        v4Db.execSQL(
            "INSERT INTO tenant VALUES ('t1', 'TK-1', 'Toko V4', 'Owner', '08123', 'ACTIVE', 1000, 1000, 1000)"
        )
        v4Db.execSQL(
            "INSERT OR REPLACE INTO app_metadata VALUES ('schema_version', '4', 1000)"
        )
        v4Db.execSQL(
            "INSERT OR REPLACE INTO app_metadata VALUES ('migration_state', 'READY', 1000)"
        )
        v4Db.version = DatabaseMigrations.SCHEMA_VERSION_4
        v4Db.close()

        val migratedDb = Room.databaseBuilder(context, PosParfumDatabase::class.java, dbName)
            .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .build()

        try {
            val readable = migratedDb.openHelper.readableDatabase
            val cols = tableColumns(readable, "methanol_wash_config")
            assertTrue(
                cols.containsAll(
                    listOf("id", "tenant_id", "enabled", "ml_per_bottle", "updated_by", "created_at", "updated_at")
                )
            )
            assertFalse(cols.contains("sell_price_per_unit"))
            assertFalse(cols.contains("price"))

            assertEquals(
                DatabaseMigrations.CURRENT_SCHEMA_VERSION.toString(),
                metadataValue(readable, DatabaseMigrations.METADATA_KEY_SCHEMA_VERSION)
            )
            assertEquals("READY", metadataValue(readable, DatabaseMigrations.METADATA_KEY_MIGRATION_STATE))

            // Existing v4 tenant preserved
            readable.query("SELECT store_name FROM tenant WHERE id = 't1'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Toko V4", cursor.getString(0))
            }

            // Triggers & UNIQUE(tenant_id) active
            val writable = migratedDb.openHelper.writableDatabase
            writable.execSQL(
                "INSERT INTO methanol_wash_config VALUES ('cfg-1', 't1', 1, 5, NULL, 2000, 2000)"
            )
            assertThrowsConstraint {
                writable.execSQL("INSERT INTO methanol_wash_config VALUES ('cfg-dup', 't1', 0, 0, NULL, 2000, 2000)")
            }
            assertThrowsConstraint {
                writable.execSQL("UPDATE methanol_wash_config SET enabled = 1, ml_per_bottle = 0 WHERE id = 'cfg-1'")
            }
            assertThrowsConstraint {
                writable.execSQL("UPDATE methanol_wash_config SET ml_per_bottle = -2 WHERE id = 'cfg-1'")
            }
            assertThrowsConstraint {
                writable.execSQL("UPDATE methanol_wash_config SET enabled = 9 WHERE id = 'cfg-1'")
            }
        } finally {
            migratedDb.close()
            dbFile.delete()
        }
    }

    private fun createSchemaFrom4Json(db: SQLiteDatabase) {
        val candidates = listOf(
            File("schemas/com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase/4.json"),
            File("app/schemas/com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase/4.json")
        )
        val schemaFile = candidates.firstOrNull { it.exists() }
            ?: error("Schema file 4.json not found.")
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

    private fun tableColumns(db: androidx.sqlite.db.SupportSQLiteDatabase, table: String): Set<String> {
        val cols = mutableSetOf<String>()
        db.query("PRAGMA table_info(`$table`)").use { cursor ->
            val idx = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) cols.add(cursor.getString(idx))
        }
        return cols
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
