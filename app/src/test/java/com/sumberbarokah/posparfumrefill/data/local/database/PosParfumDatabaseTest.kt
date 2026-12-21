package com.sumberbarokah.posparfumrefill.data.local.database

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.AuditLogEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CartEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CartLineEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CheckoutAttemptEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryBatchEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryItemEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.InventoryLedgerEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LicenseStateEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PaymentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ProductAliasEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ProductCatalogEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PurchaseEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PurchaseLineEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.RecipeComponentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.RefillRecipeEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.SaleLineEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.SaleTransactionEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.StoreProfileEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.UsedLicenseChallengeEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.UserCredentialEntity
import com.sumberbarokah.posparfumrefill.data.local.migration.DatabaseMigrations
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.platform.security.LocalKeyProtector
import com.sumberbarokah.posparfumrefill.platform.security.ProtectedKeyMaterial
import com.sumberbarokah.posparfumrefill.platform.security.database.DatabaseKeyManager
import com.sumberbarokah.posparfumrefill.platform.security.database.EncryptedDatabaseOpener
import com.sumberbarokah.posparfumrefill.platform.security.database.NoBackupFileDatabaseKeyStore
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
 * Pengujian Room T03 pada JVM menggunakan Robolectric (SDK 36).
 * Catatan: SQLCipher native .so tidak tersedia untuk arsitektur desktop Linux host JVM;
 * pengujian ini menggunakan FrameworkSQLiteOpenHelperFactory untuk memverifikasi schema,
 * composite FK lintas tenant, CHECK/append-only trigger, migrasi 1->2, dan perilaku fail-safe
 * EncryptedDatabaseOpener. Enkripsi biner SQLCipher penuh wajib diverifikasi pada perangkat Android.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PosParfumDatabaseTest {

    private lateinit var context: Context
    private lateinit var db: PosParfumDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, PosParfumDatabase::class.java)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .build()
    }

    @After
    fun tearDown() {
        if (::db.isInitialized) {
            db.close()
        }
    }

    @Test
    fun appMetadata_seedsSchemaVersionAndMigrationStateAndTenantHasNoSchemaVersion() = runBlocking {
        // Trigger DB creation by reading metadata
        val schemaVersion = db.appMetadataDao().get(DatabaseMigrations.METADATA_KEY_SCHEMA_VERSION)
        val migrationState = db.appMetadataDao().get(DatabaseMigrations.METADATA_KEY_MIGRATION_STATE)

        assertNotNull(schemaVersion)
        assertEquals(DatabaseMigrations.CURRENT_SCHEMA_VERSION.toString(), schemaVersion!!.value)
        assertNotNull(migrationState)
        assertEquals(DatabaseMigrations.MIGRATION_STATE_READY, migrationState!!.value)

        // Confirm tenant table does NOT contain schema_version column
        val tenantColumns = mutableListOf<String>()
        db.openHelper.readableDatabase.query("PRAGMA table_info(tenant)").use { cursor ->
            val nameIdx = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) {
                tenantColumns.add(cursor.getString(nameIdx))
            }
        }
        assertFalse(tenantColumns.contains("schema_version"))
    }

    @Test
    fun insertReadUpdate_persistsCoreRecordsAndRedactsSensitiveToString() = runBlocking {
        val now = 1_766_000_000_000L
        val tenant = TenantEntity("t1", "CODE-1", "Zara Parfum", "Pemilik", "08123456789", TenantStatus.ACTIVE, now, now, now)
        db.tenantCoreDao().insertTenant(tenant)
        assertEquals("Zara Parfum", db.tenantCoreDao().getTenantById("t1")?.storeName)

        db.tenantCoreDao().updateTenant(tenant.copy(storeName = "Zara Parfum BWI", updatedAt = now + 1000))
        assertEquals("Zara Parfum BWI", db.tenantCoreDao().getTenantById("t1")?.storeName)

        val profile = StoreProfileEntity("sp1", "t1", "Jl. Merdeka 1", "0333-123", "08123", "Zara BWI", now, now)
        db.tenantCoreDao().insertStoreProfile(profile)
        assertEquals("Zara BWI", db.tenantCoreDao().getStoreProfileByTenant("t1")?.receiptStoreName)

        val owner = AppUserEntity("u1", "t1", "Owner", UserRole.OWNER, 1, now, now)
        db.tenantCoreDao().insertUser(owner)
        val credential = UserCredentialEntity(
            id = "c1",
            tenantId = "t1",
            userId = "u1",
            pinHash = ByteArray(32) { 1 },
            salt = ByteArray(32) { 2 },
            kdfName = "PBKDF2WithHmacSHA256",
            kdfParameters = "iterations=120000;saltBytes=32;hashBits=256",
            failedAttempts = 0,
            lockedUntil = null,
            updatedAt = now
        )
        db.tenantCoreDao().insertCredential(credential)
        val loadedCred = db.tenantCoreDao().getCredential("t1", "u1")!!
        assertArrayEquals(credential.pinHash, loadedCred.pinHash)
        assertTrue(loadedCred.toString().contains("pinHash=[REDACTED]"))
        assertTrue(loadedCred.toString().contains("salt=[REDACTED]"))

        val license = LicenseStateEntity(
            id = "lic1",
            tenantId = "t1",
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            demoStartedAt = null,
            demoExpiresAt = null,
            paidPeriodStartedAt = now,
            paidPeriodExpiresAt = now + 86_400_000L,
            graceExpiresAt = null,
            recoveryMode = 0,
            lastVerifiedAt = now,
            lastTrustedTime = now,
            lastSequence = 1L,
            lastPayload = byteArrayOf(1, 2, 3),
            lastSignature = byteArrayOf(4, 5, 6),
            clockAnomaly = 0,
            updatedAt = now
        )
        db.tenantCoreDao().insertLicenseState(license)
        assertTrue(license.toString().contains("lastPayload=[REDACTED]"))
        assertTrue(license.toString().contains("lastSignature=[REDACTED]"))
    }

    @Test
    fun compositeForeignKeys_rejectCrossTenantRelations() = runBlocking {
        seedTwoTenantsWithProductsAndUsers()

        // user_credential linking tenant A to user B must fail
        assertThrowsConstraint {
            db.tenantCoreDao().insertCredential(
                UserCredentialEntity(
                    id = "c-bad",
                    tenantId = "tA",
                    userId = "uB",
                    pinHash = ByteArray(32) { 1 },
                    salt = ByteArray(32) { 2 },
                    kdfName = "PBKDF2WithHmacSHA256",
                    kdfParameters = "iterations=120000;saltBytes=32;hashBits=256",
                    failedAttempts = 0,
                    lockedUntil = null,
                    updatedAt = 100L
                )
            )
        }

        // product_alias linking tenant A to product B must fail
        assertThrowsConstraint {
            db.catalogStockCoreDao().insertProductAlias(
                ProductAliasEntity("pa-bad", "tA", "pB", "Bacarat", "bacarat", 100L)
            )
        }

        // sale_line linking tenant A to transaction B must fail
        seedMinimalSale("tB", "uB", "pB", "cartB", "clB", "caB", "txB")
        seedMinimalSale("tA", "uA", "pA", "cartA", "clA", "caA", "txA")
        assertThrowsConstraint {
            db.salesCoreDao().insertSaleLine(
                SaleLineEntity(
                    id = "sl-bad",
                    tenantId = "tA",
                    transactionId = "txB",
                    sourceCartLineId = "clA",
                    lineOrder = 1,
                    itemType = "REFILL",
                    productId = "pA",
                    itemNameSnapshot = "Aroma A",
                    quantity = 1,
                    unitType = "ML",
                    unitPriceSnapshot = 2000L,
                    subtotal = 60000L,
                    discountAllocated = 0L,
                    netTotal = 60000L,
                    createdAt = 100L
                )
            )
        }

        // payment linking tenant A to transaction B must fail
        assertThrowsConstraint {
            db.salesCoreDao().insertPayment(
                PaymentEntity("pay-bad", "tA", "txB", "CASH", 60000L, null, "CONFIRMED", "uA", 100L)
            )
        }

        // RESTRICT prevents deleting tenant with child rows
        assertThrowsConstraint {
            db.openHelper.writableDatabase.execSQL("DELETE FROM tenant WHERE id = 'tA'")
        }
    }

    @Test
    fun constraintsAndTriggers_enforceUniqueCheckAndAppendOnlyRules() = runBlocking {
        seedTwoTenantsWithProductsAndUsers()

        // Unique tenant_code
        assertThrowsConstraint {
            db.tenantCoreDao().insertTenant(
                TenantEntity("tA2", "CODE-A", "Dup", "Owner", "08111", TenantStatus.ACTIVE, 1L, 1L, 1L)
            )
        }

        // 1:1 store_profile per tenant
        db.tenantCoreDao().insertStoreProfile(StoreProfileEntity("sp1", "tA", null, null, null, null, 1L, 1L))
        assertThrowsConstraint {
            db.tenantCoreDao().insertStoreProfile(StoreProfileEntity("sp2", "tA", null, null, null, null, 1L, 1L))
        }

        // Unique QR challenge & sequence per tenant
        db.tenantCoreDao().insertUsedLicenseChallenge(UsedLicenseChallengeEntity("ch1", "tA", "CH-01", 10L, 1L, "h1"))
        assertThrowsConstraint {
            db.tenantCoreDao().insertUsedLicenseChallenge(UsedLicenseChallengeEntity("ch2", "tA", "CH-01", 11L, 1L, "h2"))
        }
        assertThrowsConstraint {
            db.tenantCoreDao().insertUsedLicenseChallenge(UsedLicenseChallengeEntity("ch3", "tA", "CH-02", 10L, 1L, "h3"))
        }

        // recipe_component percentage 0..100 CHECK trigger
        val itemA = InventoryItemEntity("itemA", "tA", "pA", "Bibit A", "SEED", "ML", 1, 1, 1L, 1L)
        db.catalogStockCoreDao().insertInventoryItem(itemA)
        db.catalogStockCoreDao().insertRecipe(RefillRecipeEntity("rec1", "tA", "Standar", 1, 1, "uA", 1L))
        assertThrowsConstraint {
            db.catalogStockCoreDao().insertRecipeComponent(RecipeComponentEntity("rc-bad", "tA", "rec1", "itemA", 101, 1))
        }

        // purchase_line quantity > 0 CHECK trigger
        db.catalogStockCoreDao().insertPurchase(PurchaseEntity("pur1", "tA", "PO-1", null, null, 1L, 0L, null, "uA", 1L, "POSTED"))
        assertThrowsConstraint {
            db.catalogStockCoreDao().insertPurchaseLine(PurchaseLineEntity("pl-bad", "tA", "pur1", "itemA", 0, "ML", 1000L, 0L, 1000L, 1L))
        }

        // inventory_batch remaining_quantity >= 0 CHECK trigger
        db.catalogStockCoreDao().insertPurchaseLine(PurchaseLineEntity("pl1", "tA", "pur1", "itemA", 100, "ML", 100000L, 0L, 100000L, 1L))
        db.catalogStockCoreDao().insertInventoryBatch(InventoryBatchEntity("b1", "tA", "itemA", "pl1", 1L, null, 100, 100, "ML", 100000L, 1000L, 100000L, 1L))
        assertThrowsConstraint {
            db.openHelper.writableDatabase.execSQL("UPDATE inventory_batch SET remaining_quantity = -1 WHERE id = 'b1'")
        }

        // Append-only triggers on inventory_ledger and audit_log
        db.catalogStockCoreDao().insertInventoryLedger(
            InventoryLedgerEntity("led1", "tA", "itemA", "b1", "PURCHASE_IN", 100, "PURCHASE", "pur1", null, null, "uA", 1L, "idem-led-1")
        )
        assertThrowsConstraint {
            db.openHelper.writableDatabase.execSQL("UPDATE inventory_ledger SET quantity_delta = 50 WHERE id = 'led1'")
        }
        assertThrowsConstraint {
            db.openHelper.writableDatabase.execSQL("DELETE FROM inventory_ledger WHERE id = 'led1'")
        }

        db.catalogStockCoreDao().insertAuditLog(
            AuditLogEntity("aud1", "tA", "uA", "LOGIN", "APP_USER", "uA", null, null, 1L, "GENESIS", "hash1")
        )
        assertThrowsConstraint {
            db.openHelper.writableDatabase.execSQL("UPDATE audit_log SET action = 'TAMPERED' WHERE id = 'aud1'")
        }
        assertThrowsConstraint {
            db.openHelper.writableDatabase.execSQL("DELETE FROM audit_log WHERE id = 'aud1'")
        }
    }

    @Test
    fun migration1To2_preservesExistingFixtureDataAndActivatesIndicesAndTriggers() = runBlocking {
        val dbFile = context.getDatabasePath("migration_fixture_v1.db")
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        // Step 1: Create real v1 fixture DB using exact table DDL (without the 11 query indices and triggers)
        val v1Db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        createV1FixtureFromCurrentSchema(v1Db)
        v1Db.execSQL("PRAGMA foreign_keys = ON")
        v1Db.execSQL("INSERT INTO app_metadata (`key`, `value`, `updated_at`) VALUES ('schema_version', '1', 1000)")
        v1Db.execSQL("INSERT INTO app_metadata (`key`, `value`, `updated_at`) VALUES ('migration_state', 'READY', 1000)")
        v1Db.execSQL("INSERT INTO tenant VALUES ('t1', 'MIG-01', 'Toko Lama', 'Owner Lama', '08123', 'ACTIVE', 1000, 1000, 1000)")
        v1Db.execSQL("INSERT INTO app_user VALUES ('u1', 't1', 'Kasir Lama', 'CASHIER', 1, 1000, 1000)")
        v1Db.execSQL("INSERT INTO product_catalog VALUES ('p1', 't1', 'SEED', 'Oud Royal', 'Zara', 1, 1000, 1000)")
        v1Db.execSQL("INSERT INTO inventory_item VALUES ('i1', 't1', 'p1', 'Bibit Oud Royal', 'SEED', 'ML', 1, 1, 1000, 1000)")
        v1Db.execSQL("INSERT INTO cart VALUES ('cart1', 't1', 'u1', 'COMPLETED', 1000, 1000)")
        v1Db.execSQL("INSERT INTO checkout_attempt VALUES ('ca1', 't1', 'cart1', 'idem-mig-1', 'hash-1', 'SUCCEEDED', 'tx1', NULL, 1000, 1000)")
        v1Db.execSQL("INSERT INTO sale_transaction VALUES ('tx1', 't1', 'TRX-0001', 'cart1', 'ca1', NULL, NULL, NULL, NULL, 'u1', 'Kasir Lama', 'Toko Lama', NULL, NULL, 'SETTLED', 75000, 5000, 70000, 2000, 2000)")
        v1Db.execSQL("INSERT INTO inventory_ledger VALUES ('led1', 't1', 'i1', NULL, 'SALE_OUT', -30, 'SALE', 'tx1', NULL, NULL, 'u1', 2000, 'idem-led-mig-1')")
        v1Db.execSQL("INSERT INTO audit_log VALUES ('aud1', 't1', 'u1', 'SALE_COMMITTED', 'SALE', 'tx1', NULL, NULL, 2000, 'GENESIS', 'hash-aud-1')")
        v1Db.version = DatabaseMigrations.INITIAL_SCHEMA_VERSION
        v1Db.close()

        // Step 2: Open through Room with explicit MIGRATION_1_2 (no destructive fallback!)
        val migratedDb = Room.databaseBuilder(context, PosParfumDatabase::class.java, dbFile.name)
            .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .build()
        try {
            assertEquals("Toko Lama", migratedDb.tenantCoreDao().getTenantById("t1")?.storeName)
            assertEquals(70000L, migratedDb.salesCoreDao().getSaleTransaction("t1", "tx1")?.grandTotal)
            assertEquals(-30, migratedDb.catalogStockCoreDao().getLedger("t1", "led1")?.quantityDelta)
            assertEquals("SALE_COMMITTED", migratedDb.catalogStockCoreDao().getAuditLogs("t1").single().action)
            assertEquals(DatabaseMigrations.CURRENT_SCHEMA_VERSION.toString(), migratedDb.appMetadataDao().get(DatabaseMigrations.METADATA_KEY_SCHEMA_VERSION)?.value)
            assertEquals(DatabaseMigrations.MIGRATION_STATE_READY, migratedDb.appMetadataDao().get(DatabaseMigrations.METADATA_KEY_MIGRATION_STATE)?.value)

            // Confirm newly added trigger blocks tampering on migrated ledger
            assertThrowsConstraint {
                migratedDb.openHelper.writableDatabase.execSQL("DELETE FROM inventory_ledger WHERE id = 'led1'")
            }

            // Confirm newly added query index exists
            val indices = mutableSetOf<String>()
            migratedDb.openHelper.readableDatabase.query("SELECT name FROM sqlite_master WHERE type='index'").use { cursor ->
                while (cursor.moveToNext()) indices.add(cursor.getString(0))
            }
            assertTrue(indices.contains("index_sale_transaction_tenant_id_settled_at"))
            assertTrue(indices.contains("index_inventory_ledger_tenant_id_inventory_item_id_occurred_at"))
            assertTrue(indices.contains("index_audit_log_tenant_id_occurred_at"))
        } finally {
            migratedDb.close()
            dbFile.delete()
        }
    }

    @Test
    fun encryptedDatabaseOpener_preservesExistingDatabaseWhenKeystoreOrMigrationFails() = runBlocking {
        val dbName = "opener_failsafe_test.db"
        val dbFile = context.getDatabasePath(dbName)
        val keyFile = File(context.noBackupFilesDir, "security/test_opener_key.env")
        dbFile.delete()
        keyFile.delete()

        val protector = TestAesKeyProtector()
        val keyManager = DatabaseKeyManager(
            keyProtector = protector,
            keyStore = NoBackupFileDatabaseKeyStore(keyFile)
        )
        val opener = EncryptedDatabaseOpener(
            context = context,
            keyManager = keyManager,
            databaseName = dbName,
            libraryLoader = { DomainResult.Success(Unit) },
            openHelperFactoryProvider = { FrameworkSQLiteOpenHelperFactory() }
        )

        // Initial open succeeds and writes data
        val firstOpen = opener.open()
        assertTrue(firstOpen is DomainResult.Success)
        val firstDb = (firstOpen as DomainResult.Success).data
        firstDb.tenantCoreDao().insertTenant(
            TenantEntity("t-safe", "SAFE-1", "Toko Aman", "Owner", "0812", TenantStatus.ACTIVE, 1L, 1L, 1L)
        )
        firstDb.close()
        val bytesBeforeFailure = dbFile.readBytes()

        // Descriptor reports cipher & Keystore metadata without secrets
        val descriptor = opener.descriptor()
        assertEquals(DatabaseMigrations.CURRENT_SCHEMA_VERSION, descriptor.schemaVersion)
        assertEquals(DatabaseKeyManager.KEY_ALIAS, descriptor.keystoreAlias)
        assertTrue(descriptor.cipherDescription.contains("SQLCipher"))

        // Keystore failure MUST return controlled failure and leave DB file intact
        protector.failUnprotect = true
        val failedKeyOpen = opener.open()
        assertTrue(failedKeyOpen is DomainResult.Failure)
        assertEquals(ErrorCode.UNKNOWN_ERROR, (failedKeyOpen as DomainResult.Failure).code)
        assertTrue(dbFile.exists())
        assertArrayEquals(bytesBeforeFailure, dbFile.readBytes())

        // Restoring Keystore reopens exact same data
        protector.failUnprotect = false
        val recovered = (opener.open() as DomainResult.Success).data
        assertEquals("Toko Aman", recovered.tenantCoreDao().getTenantById("t-safe")?.storeName)
        recovered.close()

        // Failing migration on a v1 DB MUST return MIGRATION_FAILED and preserve original v1 row
        val failMigDbName = "opener_mig_fail.db"
        val failMigFile = context.getDatabasePath(failMigDbName)
        failMigFile.delete()
        val v1Db = SQLiteDatabase.openOrCreateDatabase(failMigFile, null)
        createV1FixtureFromCurrentSchema(v1Db)
        v1Db.execSQL("INSERT INTO app_metadata (`key`, `value`, `updated_at`) VALUES ('schema_version', '1', 1000)")
        v1Db.execSQL("INSERT INTO tenant VALUES ('t-old', 'OLD-1', 'Data Lama', 'Owner', '0899', 'ACTIVE', 1000, 1000, 1000)")
        v1Db.version = 1
        v1Db.close()

        val failingMigration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                throw IllegalStateException("simulated migration failure")
            }
        }
        val failingMigKeyFile = File(context.noBackupFilesDir, "security/test_mig_fail_key.env")
        failingMigKeyFile.delete()
        val failingMigKeyManager = DatabaseKeyManager(
            keyProtector = TestAesKeyProtector(),
            keyStore = NoBackupFileDatabaseKeyStore(failingMigKeyFile)
        )
        // Simulate real existing installation: wrapped key already exists before upgrade
        assertTrue(failingMigKeyManager.resolveDatabaseKey(databaseExists = false) is DomainResult.Success)

        val failingMigOpener = EncryptedDatabaseOpener(
            context = context,
            keyManager = failingMigKeyManager,
            databaseName = failMigDbName,
            libraryLoader = { DomainResult.Success(Unit) },
            migrations = arrayOf(failingMigration),
            openHelperFactoryProvider = { FrameworkSQLiteOpenHelperFactory() }
        )
        val migFailResult = failingMigOpener.open()
        assertTrue(migFailResult is DomainResult.Failure)
        assertEquals(ErrorCode.MIGRATION_FAILED, (migFailResult as DomainResult.Failure).code)

        // Original v1 DB MUST remain intact with its original row (NOT replaced by empty DB!)
        val intactDb = SQLiteDatabase.openDatabase(failMigFile.path, null, SQLiteDatabase.OPEN_READONLY)
        try {
            intactDb.rawQuery("SELECT store_name FROM tenant WHERE id = 't-old'", null).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Data Lama", cursor.getString(0))
            }
            assertEquals(1, intactDb.version)
        } finally {
            intactDb.close()
            failMigFile.delete()
            dbFile.delete()
            keyFile.delete()
            failingMigKeyFile.delete()
        }
    }

    private fun createV1FixtureFromCurrentSchema(target: SQLiteDatabase) {
        val excludedIndices = setOf(
            "index_product_alias_tenant_id_normalized_alias",
            "index_inventory_item_tenant_id_inventory_category",
            "index_inventory_batch_tenant_id_inventory_item_id_received_at",
            "index_inventory_ledger_tenant_id_inventory_item_id_occurred_at",
            "index_sale_transaction_tenant_id_settled_at",
            "index_discount_application_tenant_id_transaction_id",
            "index_sale_line_tenant_id_transaction_id",
            "index_payment_tenant_id_transaction_id",
            "index_refund_tenant_id_transaction_id",
            "index_cash_session_tenant_id_cashier_user_id_status",
            "index_audit_log_tenant_id_occurred_at"
        )
        val schemaFile = listOf(
            File("schemas/com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase/2.json"),
            File("app/schemas/com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase/2.json")
        ).firstOrNull { it.exists() }
            ?: error("Exported Room schema 2.json not found for v1 fixture.")

        val root = org.json.JSONObject(schemaFile.readText())
        val entities = root.getJSONObject("database").getJSONArray("entities")
        for (i in 0 until entities.length()) {
            val entity = entities.getJSONObject(i)
            val tableName = entity.getString("tableName")
            val createSql = entity.getString("createSql").replace("\${TABLE_NAME}", tableName)
            target.execSQL(createSql)
            val indices = entity.optJSONArray("indices") ?: continue
            for (j in 0 until indices.length()) {
                val index = indices.getJSONObject(j)
                val indexName = index.getString("name")
                if (indexName in excludedIndices) continue
                val indexSql = index.getString("createSql").replace("\${TABLE_NAME}", tableName)
                target.execSQL(indexSql)
            }
        }
        val identityHash = root.getJSONObject("database").getString("identityHash")
        target.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
        target.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '$identityHash')")
    }

    private suspend fun seedTwoTenantsWithProductsAndUsers() {
        db.tenantCoreDao().insertTenant(TenantEntity("tA", "CODE-A", "Store A", "Owner A", "081", TenantStatus.ACTIVE, 1L, 1L, 1L))
        db.tenantCoreDao().insertTenant(TenantEntity("tB", "CODE-B", "Store B", "Owner B", "082", TenantStatus.ACTIVE, 1L, 1L, 1L))
        db.tenantCoreDao().insertUser(AppUserEntity("uA", "tA", "Owner A", UserRole.OWNER, 1, 1L, 1L))
        db.tenantCoreDao().insertUser(AppUserEntity("uB", "tB", "Owner B", UserRole.OWNER, 1, 1L, 1L))
        db.catalogStockCoreDao().insertProduct(ProductCatalogEntity("pA", "tA", "SEED", "Parfum A", null, 1, 1L, 1L))
        db.catalogStockCoreDao().insertProduct(ProductCatalogEntity("pB", "tB", "SEED", "Parfum B", null, 1, 1L, 1L))
    }

    private suspend fun seedMinimalSale(
        tenantId: String,
        userId: String,
        productId: String,
        cartId: String,
        cartLineId: String,
        attemptId: String,
        txId: String
    ) {
        db.salesCoreDao().insertCart(CartEntity(cartId, tenantId, userId, "COMPLETED", 1L, 1L))
        db.salesCoreDao().insertCartLine(
            CartLineEntity(cartLineId, tenantId, cartId, 1, "REFILL", productId, null, 1, "ML", 2000L, 60000L, null, 30, 30, 0, null, 1L)
        )
        db.salesCoreDao().insertCheckoutAttempt(
            CheckoutAttemptEntity(attemptId, tenantId, cartId, "idem-$attemptId", "hash-$attemptId", "SUCCEEDED", txId, null, 1L, 1L)
        )
        db.salesCoreDao().insertSaleTransaction(
            SaleTransactionEntity(txId, tenantId, "TRX-$txId", cartId, attemptId, null, null, null, null, userId, "Kasir", "Toko", null, null, "SETTLED", 60000L, 0L, 60000L, 1L, 1L)
        )
    }

    private suspend fun assertThrowsConstraint(block: suspend () -> Unit) {
        try {
            block()
            fail("Expected SQLiteConstraintException to be thrown")
        } catch (_: SQLiteConstraintException) {
            // Expected
        }
    }

    private class TestAesKeyProtector(var failUnprotect: Boolean = false) : LocalKeyProtector {
        private val secretKey: SecretKey = KeyGenerator.getInstance("AES").apply {
            init(256, SecureRandom())
        }.generateKey()

        override fun protect(plaintextSecret: ByteArray): DomainResult<ProtectedKeyMaterial> {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            return DomainResult.Success(ProtectedKeyMaterial(cipher.iv, cipher.doFinal(plaintextSecret)))
        }

        override fun unprotect(protectedMaterial: ProtectedKeyMaterial): DomainResult<ByteArray> {
            if (failUnprotect) {
                return DomainResult.Failure(ErrorCode.UNKNOWN_ERROR, "Keystore unavailable", retryable = false)
            }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, protectedMaterial.iv))
            return DomainResult.Success(cipher.doFinal(protectedMaterial.ciphertext))
        }
    }
}
