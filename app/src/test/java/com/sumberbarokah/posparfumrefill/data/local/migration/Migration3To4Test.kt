package com.sumberbarokah.posparfumrefill.data.local.migration

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.platform.security.LocalKeyProtector
import com.sumberbarokah.posparfumrefill.platform.security.ProtectedKeyMaterial
import com.sumberbarokah.posparfumrefill.platform.security.database.DatabaseKeyManager
import com.sumberbarokah.posparfumrefill.platform.security.database.EncryptedDatabaseOpener
import com.sumberbarokah.posparfumrefill.platform.security.database.NoBackupFileDatabaseKeyStore
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Pengujian migrasi Room 3 -> 4 (T06 Stock Adjustment Core, TC-163)
 * berbasis fixture schema export 3.json asli.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Migration3To4Test {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun migration3To4_preservesPurchaseBatchesAndEnforcesXorAndCostRules() {
        val dbName = "migration_v3_to_v4_clean.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        dbFile.delete()

        val v3Db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        createSchemaFrom3Json(v3Db)
        seedV3DataWithPurchaseCorrectionAndOutAdjustment(v3Db)
        v3Db.version = DatabaseMigrations.SCHEMA_VERSION_3
        v3Db.close()

        val migratedDb = Room.databaseBuilder(context, PosParfumDatabase::class.java, dbName)
            .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .build()
        try {
            val readable = migratedDb.openHelper.readableDatabase

            // Metadata upgraded through migration chain to current READY
            assertEquals(DatabaseMigrations.CURRENT_SCHEMA_VERSION.toString(), metadataValue(readable, DatabaseMigrations.METADATA_KEY_SCHEMA_VERSION))
            assertEquals("READY", metadataValue(readable, DatabaseMigrations.METADATA_KEY_MIGRATION_STATE))

            // Purchase-backed batches preserved non-destructively with source_stock_adjustment_id = NULL
            readable.query(
                """
                SELECT id, purchase_line_id, source_stock_adjustment_id,
                       initial_quantity, remaining_quantity, acquisition_cost_total, remaining_acquisition_cost_total
                FROM inventory_batch
                ORDER BY id ASC
                """.trimIndent()
            ).use { cursor ->
                assertTrue(cursor.moveToNext())
                assertEquals("b-1", cursor.getString(0))
                assertEquals("pl-1", cursor.getString(1))
                assertNull(cursor.getString(2))
                assertEquals(100, cursor.getInt(3))
                assertEquals(80, cursor.getInt(4))
                assertEquals(200_000L, cursor.getLong(5))
                assertEquals(160_000L, cursor.getLong(6))
            }

            // Historical allocation, correction, and existing v3 OUT adjustment preserved
            readable.query("SELECT allocated_cost_total FROM stock_batch_allocation WHERE id = 'alloc-1'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(40_000L, cursor.getLong(0))
            }
            readable.query("SELECT correction_number, status FROM purchase_correction WHERE id = 'pc-1'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("COR-V3-1", cursor.getString(0))
                assertEquals("APPLIED", cursor.getString(1))
            }
            readable.query("SELECT adjustment_direction, acquisition_cost_total FROM stock_adjustment WHERE id = 'sa-v3-out'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("OUT", cursor.getString(0))
                assertEquals(0L, cursor.getLong(1))
            }

            // Verify FK integrity post-migration
            readable.query("PRAGMA foreign_key_check").use { cursor ->
                assertTrue(!cursor.moveToFirst())
            }

            // Verify v4 triggers reject invalid batch sources & invalid stock_adjustment combinations
            val writable = migratedDb.openHelper.writableDatabase
            assertThrowsConstraint {
                // Both purchase_line_id and source_stock_adjustment_id NULL
                writable.execSQL(
                    "INSERT INTO inventory_batch VALUES ('b-null-src', 't1', 'i1', NULL, 2000, NULL, 10, 10, 'ML', 10000, 1000000000, 10000, 2000, NULL)"
                )
            }
            assertThrowsConstraint {
                // Both purchase_line_id and source_stock_adjustment_id populated
                writable.execSQL(
                    "INSERT INTO inventory_batch VALUES ('b-both-src', 't1', 'i1', 'pl-2', 2000, NULL, 10, 10, 'ML', 10000, 1000000000, 10000, 2000, 'sa-v3-out')"
                )
            }
            assertThrowsConstraint {
                // DAMAGED + IN forbidden
                writable.execSQL(
                    "INSERT INTO stock_adjustment VALUES ('sa-bad-cat', 't1', 'i1', NULL, 'IN', 5, 'DAMAGED', 'Tidak valid', 'u1', 'u1', 3000, 'led-1', 5000)"
                )
            }
            assertThrowsConstraint {
                // IN with zero cost forbidden
                writable.execSQL(
                    "INSERT INTO stock_adjustment VALUES ('sa-bad-in-cost', 't1', 'i1', NULL, 'IN', 5, 'RECORDING_ERROR', 'Zero cost', 'u1', 'u1', 3000, 'led-1', 0)"
                )
            }
            assertThrowsConstraint {
                // OUT with non-zero cost forbidden
                writable.execSQL(
                    "INSERT INTO stock_adjustment VALUES ('sa-bad-out-cost', 't1', 'i1', NULL, 'OUT', 5, 'LOST', 'Non-zero cost', 'u1', 'u1', 3000, 'led-1', 1000)"
                )
            }
        } finally {
            migratedDb.close()
            dbFile.delete()
        }
    }

    @Test
    fun migration3To4_withLegacyCostlessInAdjustment_abortsAndLeavesV3Intact() {
        val dbName = "migration_v3_legacy_in_abort.db"
        val dbFile = context.getDatabasePath(dbName)
        val keyFile = File(context.noBackupFilesDir, "security/test_mig34_abort_key.env")
        dbFile.delete()
        keyFile.delete()

        val v3Db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        createSchemaFrom3Json(v3Db)
        seedV3DataWithPurchaseCorrectionAndOutAdjustment(v3Db)
        v3Db.execSQL(
            "INSERT INTO inventory_ledger VALUES ('led-legacy-in', 't1', 'i1', NULL, 'ADJUSTMENT_IN', 15, 'STOCK_ADJUSTMENT', 'sa-v3-in', 'RECORDING_ERROR', 'Stok lama tanpa biaya', 'u1', 1600, 'idem-v3-in')"
        )
        v3Db.execSQL(
            "INSERT INTO stock_adjustment VALUES ('sa-v3-in', 't1', 'i1', NULL, 'IN', 15, 'RECORDING_ERROR', 'Stok lama tanpa biaya', 'u1', 'u1', 1600, 'led-legacy-in')"
        )
        v3Db.version = DatabaseMigrations.SCHEMA_VERSION_3
        v3Db.close()

        val keyManager = DatabaseKeyManager(
            keyProtector = TestAesKeyProtector(),
            keyStore = NoBackupFileDatabaseKeyStore(keyFile)
        )
        assertTrue(keyManager.resolveDatabaseKey(databaseExists = false) is DomainResult.Success)

        val opener = EncryptedDatabaseOpener(
            context = context,
            keyManager = keyManager,
            databaseName = dbName,
            libraryLoader = { DomainResult.Success(Unit) },
            openHelperFactoryProvider = { FrameworkSQLiteOpenHelperFactory() }
        )
        val result = opener.open()
        assertTrue(result is DomainResult.Failure)
        assertEquals(ErrorCode.MIGRATION_FAILED, (result as DomainResult.Failure).code)

        // V3 DB must remain intact without partial DDL
        val intactDb = SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READONLY)
        try {
            assertEquals(DatabaseMigrations.SCHEMA_VERSION_3, intactDb.version)
            val cols = rawTableColumns(intactDb, "stock_adjustment")
            assertTrue(!cols.contains("acquisition_cost_total"))
            val batchCols = rawTableColumns(intactDb, "inventory_batch")
            assertTrue(!batchCols.contains("source_stock_adjustment_id"))
        } finally {
            intactDb.close()
            dbFile.delete()
            keyFile.delete()
        }
    }

    private fun seedV3DataWithPurchaseCorrectionAndOutAdjustment(db: SQLiteDatabase) {
        db.execSQL("PRAGMA foreign_keys = ON")
        db.execSQL("INSERT INTO app_metadata (`key`, `value`, `updated_at`) VALUES ('schema_version', '3', 1000)")
        db.execSQL("INSERT INTO app_metadata (`key`, `value`, `updated_at`) VALUES ('migration_state', 'READY', 1000)")
        db.execSQL("INSERT INTO tenant VALUES ('t1', 'T-34', 'Toko Migrasi', 'Owner', '08123', 'ACTIVE', 1000, 1000, 1000)")
        db.execSQL("INSERT INTO app_user VALUES ('u1', 't1', 'Owner', 'OWNER', 1, 1000, 1000)")
        db.execSQL("INSERT INTO product_catalog VALUES ('p1', 't1', 'SEED', 'Oud Royal', 'Zara', 1, 1000, 1000)")
        db.execSQL("INSERT INTO inventory_item VALUES ('i1', 't1', 'p1', 'Bibit Oud Royal', 'SEED', 'ML', 1, 1, 1000, 1000)")
        db.execSQL("INSERT INTO purchase VALUES ('pur-1', 't1', 'PO-V3-1', NULL, 'Supplier A', 1000, 0, 'Nota v3', 'u1', 1000, 'POSTED')")
        db.execSQL("INSERT INTO purchase_line VALUES ('pl-1', 't1', 'pur-1', 'i1', 100, 'ML', 200000, 0, 200000, 1000)")
        db.execSQL("INSERT INTO purchase_line VALUES ('pl-2', 't1', 'pur-1', 'i1', 50, 'ML', 100000, 0, 100000, 1000)")
        db.execSQL("INSERT INTO inventory_batch VALUES ('b-1', 't1', 'i1', 'pl-1', 1000, NULL, 100, 80, 'ML', 200000, 2000000000, 160000, 1000)")
        db.execSQL("INSERT INTO inventory_ledger VALUES ('led-1', 't1', 'i1', 'b-1', 'PURCHASE_IN', 100, 'PURCHASE', 'pur-1', NULL, 'Terima PO', 'u1', 1000, 'idem-v3-pur')")
        db.execSQL("INSERT INTO inventory_ledger VALUES ('led-2', 't1', 'i1', 'b-1', 'ADJUSTMENT_OUT', -20, 'STOCK_ADJUSTMENT', 'sa-v3-out', 'LOST', 'Tumpah saat pindah wadah', 'u1', 1200, 'idem-v3-out')")
        db.execSQL("INSERT INTO stock_batch_allocation VALUES ('alloc-1', 't1', 'led-2', 'b-1', 20, 40000, 1200)")
        db.execSQL("INSERT INTO stock_adjustment VALUES ('sa-v3-out', 't1', 'i1', 'b-1', 'OUT', 20, 'LOST', 'Tumpah saat pindah wadah', 'u1', 'u1', 1200, 'led-2')")
        db.execSQL("INSERT INTO purchase_correction VALUES ('pc-1', 't1', 'pur-1', 'COR-V3-1', 'Catatan supplier', 'APPLIED', 'Supplier A', 'Supplier B', NULL, NULL, 'u1', 1300, 1300)")
        db.execSQL("INSERT INTO purchase_correction_line VALUES ('pcl-1', 't1', 'pc-1', 'pl-1', 'b-1', 'PURCHASE_PRICE_TOTAL', '200000', '200000', 0, 20, 80, 80, 0, 0, NULL, 1300)")
    }

    private fun createSchemaFrom3Json(target: SQLiteDatabase) {
        val schemaFile = listOf(
            File("schemas/com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase/3.json"),
            File("app/schemas/com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase/3.json")
        ).firstOrNull { it.exists() }
            ?: error("Exported Room schema 3.json not found.")

        val root = JSONObject(schemaFile.readText())
        val entities = root.getJSONObject("database").getJSONArray("entities")
        for (i in 0 until entities.length()) {
            val entity = entities.getJSONObject(i)
            val tableName = entity.getString("tableName")
            val createSql = entity.getString("createSql").replace("\${TABLE_NAME}", tableName)
            target.execSQL(createSql)
            val indices = entity.optJSONArray("indices") ?: continue
            for (j in 0 until indices.length()) {
                val index = indices.getJSONObject(j)
                val indexSql = index.getString("createSql").replace("\${TABLE_NAME}", tableName)
                target.execSQL(indexSql)
            }
        }
        val identityHash = root.getJSONObject("database").getString("identityHash")
        target.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
        target.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '$identityHash')")
    }

    private fun metadataValue(db: androidx.sqlite.db.SupportSQLiteDatabase, key: String): String? =
        db.query("SELECT `value` FROM app_metadata WHERE `key` = ?", arrayOf(key)).use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }

    private fun rawTableColumns(db: SQLiteDatabase, table: String): Set<String> {
        val cols = mutableSetOf<String>()
        db.rawQuery("PRAGMA table_info(`$table`)", null).use { cursor ->
            val idx = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) cols.add(cursor.getString(idx))
        }
        return cols
    }

    private fun assertThrowsConstraint(block: () -> Unit) {
        try {
            block()
            fail("Expected SQLiteConstraintException to be thrown")
        } catch (_: SQLiteConstraintException) {
            // Expected
        }
    }

    private class TestAesKeyProtector : LocalKeyProtector {
        private val secretKey: SecretKey = KeyGenerator.getInstance("AES").apply {
            init(256, SecureRandom())
        }.generateKey()

        override fun protect(plaintextSecret: ByteArray): DomainResult<ProtectedKeyMaterial> {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            return DomainResult.Success(ProtectedKeyMaterial(cipher.iv, cipher.doFinal(plaintextSecret)))
        }

        override fun unprotect(protectedMaterial: ProtectedKeyMaterial): DomainResult<ByteArray> {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, protectedMaterial.iv))
            return DomainResult.Success(cipher.doFinal(protectedMaterial.ciphertext))
        }
    }
}
