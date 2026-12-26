package com.sumberbarokah.posparfumrefill.data.local.knowledge

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ProductCatalogEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantEntity
import com.sumberbarokah.posparfumrefill.data.repository.RoomFragranceKnowledgeRepository
import com.sumberbarokah.posparfumrefill.domain.knowledge.KnowledgeAvailabilityStatus
import com.sumberbarokah.posparfumrefill.domain.knowledge.KnowledgeRightsStatus
import com.sumberbarokah.posparfumrefill.domain.knowledge.KnowledgeVerificationStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FragranceKnowledgeDatabaseAndRepositoryTest {

    private lateinit var context: Context
    private val tempFiles = mutableListOf<File>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        cleanupDbFiles("test_knowledge_repo.db")
        cleanupDbFiles("test_knowledge_mismatch.db")
        cleanupDbFiles("test_knowledge_upgrade.db")
    }

    @After
    fun tearDown() {
        tempFiles.forEach { it.delete() }
        cleanupDbFiles("test_knowledge_repo.db")
        cleanupDbFiles("test_knowledge_mismatch.db")
        cleanupDbFiles("test_knowledge_upgrade.db")
    }

    private fun cleanupDbFiles(dbName: String) {
        val db = context.getDatabasePath(dbName)
        db.delete()
        File(db.parentFile, "$dbName-wal").delete()
        File(db.parentFile, "$dbName-shm").delete()
        File(db.parentFile, "$dbName-journal").delete()
        File(db.parentFile, "$dbName.meta.json").delete()
    }

    @Test
    fun androidAssetDefault_whenNoLegalDatasetBundled_reportsAssetNotBundledWithoutCrash() = runBlocking {
        val opener = FragranceKnowledgeDatabaseOpener(
            context = context,
            assetSource = AndroidKnowledgeAssetSource(context)
        )
        val repo = RoomFragranceKnowledgeRepository(opener)
        val status = repo.getAvailabilityStatus()
        assertEquals(KnowledgeAvailabilityStatus.ASSET_NOT_BUNDLED, status.availability)
        assertEquals(0, status.distributableItemCount)

        val search = repo.searchIngredients(query = "Linalool") as DomainResult.Success
        assertEquals(KnowledgeAvailabilityStatus.ASSET_NOT_BUNDLED, search.data.availability)
        assertTrue(search.data.items.isEmpty())
        repo.close()
    }

    @Test
    fun repositorySupportsIndexedLookupProvenanceRightsFilteringConflictAndReadOnlyRuntime() = runBlocking {
        val sourceFile = buildSampleKnowledgeDb(
            fileName = "sample_iff_kb.db",
            datasetVersion = "iff-14th-2026.12",
            includeForbiddenAndSecondSource = true
        )
        val meta = createAssetMeta(sourceFile, datasetVersion = "iff-14th-2026.12", itemCount = 5)
        val opener = FragranceKnowledgeDatabaseOpener(
            context = context,
            assetSource = FileKnowledgeAssetSource(sourceFile, meta),
            targetDbName = "test_knowledge_repo.db"
        )
        val repo = RoomFragranceKnowledgeRepository(opener)

        val status = repo.getAvailabilityStatus()
        assertEquals(KnowledgeAvailabilityStatus.READY, status.availability)
        assertEquals("iff-14th-2026.12", status.datasetVersion)
        // Excludes NOT_ALLOWED, PENDING_REVIEW, second-publisher, and UNREVIEWED => 5 queryable items
        assertEquals(5, status.distributableItemCount)

        // 1. Lookup by exact name (PUBLIC_FACTS_ONLY must strip all descriptive fields like METADATA_ONLY)
        val byName = repo.searchIngredients(query = "linalool") as DomainResult.Success
        assertEquals(1, byName.data.items.size)
        val linalool = byName.data.items.single()
        assertEquals("Linalool", linalool.ingredientName)
        assertEquals("IFF", linalool.provenance.publisher)
        assertEquals("14th Edition", linalool.provenance.edition)
        assertEquals("p. 101", linalool.provenance.effectiveLocator)
        assertEquals(KnowledgeVerificationStatus.VERIFIED, linalool.provenance.verificationStatus)
        assertEquals(KnowledgeRightsStatus.PUBLIC_FACTS_ONLY, linalool.provenance.rightsStatus)
        assertEquals(listOf("3,7-dimethylocta-1,6-dien-3-ol", "Licareol"), linalool.synonyms)
        assertEquals("Floral", linalool.odorFamily)
        assertEquals("CAS 78-70-6", linalool.chemicalIdentity)
        assertNull(linalool.olfactiveDescription)
        assertNull(linalool.perfumeryUsage)
        assertNull(linalool.noteImpact)

        // 1b. LICENSED_FOR_DISTRIBUTION preserves descriptive fields
        val licensedSearch = repo.searchIngredients(query = "Licensed Bergamot") as DomainResult.Success
        val licensedItem = licensedSearch.data.items.single()
        assertEquals(KnowledgeRightsStatus.LICENSED_FOR_DISTRIBUTION, licensedItem.provenance.rightsStatus)
        assertEquals("Bright citrus-floral top", licensedItem.olfactiveDescription)
        assertEquals("Up to 2% in fine fragrance", licensedItem.perfumeryUsage)
        assertEquals("Top", licensedItem.noteImpact)

        val licensedDetail = repo.getIngredientDetail("id-licensed") as DomainResult.Success
        assertEquals("Bright citrus-floral top", licensedDetail.data?.olfactiveDescription)

        val publicDetail = repo.getIngredientDetail("id-linalool") as DomainResult.Success
        assertNull(publicDetail.data?.olfactiveDescription)
        assertNull(publicDetail.data?.perfumeryUsage)
        assertNull(publicDetail.data?.noteImpact)

        // 2. Lookup by recorded synonym
        val bySynonym = repo.searchIngredients(query = "Licareol") as DomainResult.Success
        assertEquals(listOf("Linalool"), bySynonym.data.items.map { it.ingredientName })

        // 3. Retrieval by odor family + METADATA_ONLY prose masking
        val woody = repo.getByOdorFamily(odorFamily = "Woody") as DomainResult.Success
        val ambroxMetadataOnly = woody.data.items.first { it.ingredientName == "Cedarwood Isolate" }
        assertEquals(KnowledgeRightsStatus.METADATA_ONLY, ambroxMetadataOnly.provenance.rightsStatus)
        assertNull(ambroxMetadataOnly.olfactiveDescription) // masked for METADATA_ONLY
        assertNull(ambroxMetadataOnly.perfumeryUsage)
        assertNull(ambroxMetadataOnly.noteImpact)

        // 4. CONFLICT & INCOMPLETE preserved transparently (with PUBLIC_FACTS_ONLY descriptive fields still masked)
        val conflictSearch = repo.searchIngredients(query = "Beta Ionone") as DomainResult.Success
        val conflictItem = conflictSearch.data.items.single()
        assertTrue(conflictItem.hasConflict)
        assertEquals(KnowledgeVerificationStatus.CONFLICT, conflictItem.provenance.verificationStatus)
        assertNull(conflictItem.olfactiveDescription)
        assertNull(conflictItem.noteImpact)

        val incompleteSearch = repo.searchIngredients(query = "Hedione") as DomainResult.Success
        val incompleteItem = incompleteSearch.data.items.single()
        assertTrue(incompleteItem.isIncomplete)
        assertNull(incompleteItem.chemicalIdentity)

        // 5. Pagination limit & lazy offset
        val page1 = repo.searchIngredients(query = "", limit = 2, offset = 0) as DomainResult.Success
        assertEquals(2, page1.data.items.size)
        assertTrue(page1.data.hasMore)
        val page2 = repo.searchIngredients(query = "", limit = 3, offset = 2) as DomainResult.Success
        assertEquals(3, page2.data.items.size)
        assertFalse(page2.data.hasMore)

        // 6. Retrieve context excludes NOT_ALLOWED, PENDING_REVIEW, second publisher, UNREVIEWED, and masks PUBLIC_FACTS_ONLY prose
        val ctxRes = repo.retrieveContextForTerms(
            listOf("Linalool", "Licensed Bergamot", "Forbidden", "Pending Item", "OtherPub", "DraftOnly")
        ) as DomainResult.Success
        assertEquals(listOf("Linalool", "Licensed Bergamot"), ctxRes.data.contexts.map { it.ingredientName })
        val linaloolCtx = ctxRes.data.contexts.first { it.ingredientName == "Linalool" }
        assertNull(linaloolCtx.olfactiveDescription)
        assertNull(linaloolCtx.perfumeryUsage)
        assertNull(linaloolCtx.noteImpact)
        val licensedCtx = ctxRes.data.contexts.first { it.ingredientName == "Licensed Bergamot" }
        assertEquals("Bright citrus-floral top", licensedCtx.olfactiveDescription)
        assertEquals("Up to 2% in fine fragrance", licensedCtx.perfumeryUsage)
        assertEquals("Top", licensedCtx.noteImpact)

        // Direct detail lookup for NOT_ALLOWED & PENDING_REVIEW returns null
        assertNull((repo.getIngredientDetail("id-forbidden") as DomainResult.Success).data)
        assertNull((repo.getIngredientDetail("id-pending") as DomainResult.Success).data)

        // 7. Runtime DB enforces read-only (PRAGMA query_only = ON)
        val readyOutcome = opener.openIfAvailable() as KnowledgeOpenOutcome.Ready
        val writable = readyOutcome.database.openHelper.writableDatabase
        var writeFailed = false
        try {
            writable.execSQL("DELETE FROM fragrance_knowledge_item")
        } catch (_: SQLiteException) {
            writeFailed = true
        }
        assertTrue("Runtime write to knowledge DB must fail", writeFailed)

        repo.close()
    }

    @Test
    fun versionMismatchAndUpgradeDoNotAlterOperationalPosDatabase() = runBlocking {
        // Seed operational POS database
        val posDb = Room.inMemoryDatabaseBuilder(context, PosParfumDatabase::class.java)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .allowMainThreadQueries()
            .build()
        try {
            posDb.tenantCoreDao().insertTenant(
                TenantEntity("t1", "TK-1", "Toko Uji", "Owner", "08111", TenantStatus.ACTIVE, 1000L, 1000L, 1000L)
            )
            posDb.tenantCoreDao().insertUser(
                AppUserEntity("u1", "t1", "Owner", UserRole.OWNER, 1, 1000L, 1000L)
            )
            posDb.t05CatalogRecipeDao().insertProduct(
                ProductCatalogEntity("prod-1", "t1", "FRAGRANCE", "Parfum Mawar", "Lokal", 1, 1000L, 1000L)
            )

            // Mismatch scenario: asset meta says v99, internal DB rows say v1
            val dbV1 = buildSampleKnowledgeDb("mismatch_src.db", datasetVersion = "iff-14th-v1")
            val mismatchMeta = createAssetMeta(dbV1, datasetVersion = "iff-14th-v99-expected", itemCount = 4)
            val mismatchOpener = FragranceKnowledgeDatabaseOpener(
                context = context,
                assetSource = FileKnowledgeAssetSource(dbV1, mismatchMeta),
                targetDbName = "test_knowledge_mismatch.db"
            )
            val mismatchRepo = RoomFragranceKnowledgeRepository(mismatchOpener)
            val mismatchResult = mismatchRepo.searchIngredients("Linalool")
            assertTrue(mismatchResult is DomainResult.Failure)
            assertEquals(ErrorCode.CATALOG_ASSET_CORRUPT, (mismatchResult as DomainResult.Failure).code)
            assertEquals(KnowledgeAvailabilityStatus.DATASET_VERSION_MISMATCH, mismatchRepo.getAvailabilityStatus().availability)
            mismatchRepo.close()

            // Upgrade scenario: v1 -> v2 clean swap without touching operational POS catalog
            val dbV2 = buildSampleKnowledgeDb("upgrade_v2_src.db", datasetVersion = "iff-14th-v2")
            val assetSource = MutableKnowledgeAssetSource(
                dbV1,
                createAssetMeta(dbV1, datasetVersion = "iff-14th-v1", itemCount = 4)
            )
            val upgradeOpener = FragranceKnowledgeDatabaseOpener(
                context = context,
                assetSource = assetSource,
                targetDbName = "test_knowledge_upgrade.db"
            )
            val upgradeRepo = RoomFragranceKnowledgeRepository(upgradeOpener)
            assertEquals("iff-14th-v1", upgradeRepo.getAvailabilityStatus().datasetVersion)
            upgradeRepo.close()

            assetSource.currentFile = dbV2
            assetSource.currentMeta = createAssetMeta(dbV2, datasetVersion = "iff-14th-v2", itemCount = 4)
            val upgradedStatus = upgradeRepo.getAvailabilityStatus()
            assertEquals(KnowledgeAvailabilityStatus.READY, upgradedStatus.availability)
            assertEquals("iff-14th-v2", upgradedStatus.datasetVersion)
            upgradeRepo.close()

            // Operational catalog row intact and untouched
            val product = posDb.t05CatalogRecipeDao().getProductById("t1", "prod-1")
            assertNotNull(product)
            assertEquals("Parfum Mawar", product?.productName)
        } finally {
            posDb.close()
        }
    }

    private fun buildSampleKnowledgeDb(
        fileName: String,
        datasetVersion: String,
        includeForbiddenAndSecondSource: Boolean = false
    ): File {
        val file = File(context.cacheDir, fileName).also {
            it.parentFile?.mkdirs()
            it.delete()
            tempFiles.add(it)
        }
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
            db.execSQL("PRAGMA foreign_keys = ON;")
            db.execSQL(
                """
                CREATE TABLE `fragrance_knowledge_source` (
                    `id` TEXT NOT NULL,
                    `publisher` TEXT NOT NULL,
                    `document_title` TEXT NOT NULL,
                    `edition` TEXT NOT NULL,
                    `source_version` TEXT,
                    `rights_status` TEXT NOT NULL,
                    `source_locator` TEXT,
                    `reviewed_at` INTEGER,
                    `dataset_version` TEXT NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX `index_fragrance_knowledge_source_publisher_edition` ON `fragrance_knowledge_source` (`publisher`, `edition`)")
            db.execSQL("CREATE INDEX `index_fragrance_knowledge_source_rights_status` ON `fragrance_knowledge_source` (`rights_status`)")
            db.execSQL("CREATE INDEX `index_fragrance_knowledge_source_dataset_version` ON `fragrance_knowledge_source` (`dataset_version`)")

            db.execSQL(
                """
                CREATE TABLE `fragrance_knowledge_item` (
                    `id` TEXT NOT NULL,
                    `source_id` TEXT NOT NULL,
                    `ingredient_name` TEXT NOT NULL COLLATE NOCASE,
                    `synonyms` TEXT COLLATE NOCASE,
                    `olfactive_description` TEXT,
                    `odor_family` TEXT COLLATE NOCASE,
                    `perfumery_usage` TEXT,
                    `note_impact` TEXT,
                    `chemical_identity` TEXT,
                    `source_locator` TEXT,
                    `verification_status` TEXT NOT NULL,
                    `record_version` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`source_id`) REFERENCES `fragrance_knowledge_source`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX `index_fragrance_knowledge_item_source_id` ON `fragrance_knowledge_item` (`source_id`)")
            db.execSQL("CREATE INDEX `index_fragrance_knowledge_item_ingredient_name` ON `fragrance_knowledge_item` (`ingredient_name`)")
            db.execSQL("CREATE INDEX `index_fragrance_knowledge_item_odor_family` ON `fragrance_knowledge_item` (`odor_family`)")
            db.execSQL("CREATE INDEX `index_fragrance_knowledge_item_verification_status` ON `fragrance_knowledge_item` (`verification_status`)")

            db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '4dab50625b5fa7d9af44d1c3df93fdfc')")

            db.execSQL(
                "INSERT INTO fragrance_knowledge_source VALUES ('src-pub', 'IFF', 'Fragrance Ingredients Perfumer’s Compendium', '14th Edition', '14', 'PUBLIC_FACTS_ONLY', 'Section I', 1800000000000, '$datasetVersion')"
            )
            db.execSQL(
                "INSERT INTO fragrance_knowledge_source VALUES ('src-meta', 'IFF', 'Fragrance Ingredients Perfumer’s Compendium', '14th Edition', '14', 'METADATA_ONLY', 'Section II', 1800000000000, '$datasetVersion')"
            )
            db.execSQL(
                "INSERT INTO fragrance_knowledge_source VALUES ('src-licensed', 'IFF', 'Fragrance Ingredients Perfumer’s Compendium', '14th Edition', '14', 'LICENSED_FOR_DISTRIBUTION', 'Section III', 1800000000000, '$datasetVersion')"
            )
            db.execSQL(
                "INSERT INTO fragrance_knowledge_item VALUES ('id-linalool', 'src-pub', 'Linalool', '3,7-dimethylocta-1,6-dien-3-ol; Licareol', 'SHOULD_BE_MASKED_PUBLIC', 'Floral', 'SHOULD_BE_MASKED_PUBLIC', 'Top', 'CAS 78-70-6', 'p. 101', 'VERIFIED', 1)"
            )
            db.execSQL(
                "INSERT INTO fragrance_knowledge_item VALUES ('id-cedar', 'src-meta', 'Cedarwood Isolate', NULL, 'SHOULD_BE_MASKED', 'Woody', 'SHOULD_BE_MASKED', 'Base', NULL, 'p. 55', 'VERIFIED', 1)"
            )
            db.execSQL(
                "INSERT INTO fragrance_knowledge_item VALUES ('id-licensed', 'src-licensed', 'Licensed Bergamot', NULL, 'Bright citrus-floral top', 'Citrus', 'Up to 2% in fine fragrance', 'Top', 'CAS 8007-75-8', 'p. 22', 'VERIFIED', 1)"
            )
            db.execSQL(
                "INSERT INTO fragrance_knowledge_item VALUES ('id-ionone', 'src-pub', 'Beta Ionone', NULL, 'Violet woody', 'Floral', NULL, 'Heart', 'CAS 14901-07-6', 'p. 72', 'CONFLICT', 1)"
            )
            db.execSQL(
                "INSERT INTO fragrance_knowledge_item VALUES ('id-hedione', 'src-pub', 'Hedione', NULL, 'Radiant jasmine', 'Floral', NULL, NULL, NULL, 'p. 80', 'INCOMPLETE', 1)"
            )

            if (includeForbiddenAndSecondSource) {
                db.execSQL(
                    "INSERT INTO fragrance_knowledge_source VALUES ('src-denied', 'IFF', 'Fragrance Ingredients Perfumer’s Compendium', '14th Edition', '14', 'NOT_ALLOWED', 'Sec X', NULL, '$datasetVersion')"
                )
                db.execSQL(
                    "INSERT INTO fragrance_knowledge_source VALUES ('src-pending', 'IFF', 'Fragrance Ingredients Perfumer’s Compendium', '14th Edition', '14', 'PENDING_REVIEW', 'Sec P', NULL, '$datasetVersion')"
                )
                db.execSQL(
                    "INSERT INTO fragrance_knowledge_source VALUES ('src-other', 'OtherPublisher', 'Other Book', '2nd Edition', '2', 'PUBLIC_FACTS_ONLY', 'Sec Y', NULL, '$datasetVersion')"
                )
                db.execSQL(
                    "INSERT INTO fragrance_knowledge_item VALUES ('id-forbidden', 'src-denied', 'Forbidden Item', NULL, NULL, 'Woody', NULL, NULL, NULL, 'p. 1', 'VERIFIED', 1)"
                )
                db.execSQL(
                    "INSERT INTO fragrance_knowledge_item VALUES ('id-pending', 'src-pending', 'Pending Item', NULL, NULL, 'Woody', NULL, NULL, NULL, 'p. 3', 'VERIFIED', 1)"
                )
                db.execSQL(
                    "INSERT INTO fragrance_knowledge_item VALUES ('id-other-pub', 'src-other', 'OtherPub Item', NULL, NULL, 'Woody', NULL, NULL, NULL, 'p. 1', 'VERIFIED', 1)"
                )
                db.execSQL(
                    "INSERT INTO fragrance_knowledge_item VALUES ('id-unrev', 'src-pub', 'DraftOnly Item', NULL, NULL, 'Amber', NULL, NULL, NULL, 'p. 2', 'UNREVIEWED', 1)"
                )
            }
        } finally {
            db.close()
        }
        return file
    }

    private fun createAssetMeta(dbFile: File, datasetVersion: String, itemCount: Int): FragranceKnowledgeAssetMeta {
        val sha = MessageDigest.getInstance("SHA-256")
            .digest(dbFile.readBytes())
            .joinToString("") { "%02x".format(it) }
        return FragranceKnowledgeAssetMeta(
            schemaVersion = 1,
            datasetVersion = datasetVersion,
            dbSha256 = sha,
            publisher = "IFF",
            edition = "14th Edition",
            itemCount = itemCount,
            sourceCount = 2
        )
    }

    private class FileKnowledgeAssetSource(
        private val dbFile: File,
        private val meta: FragranceKnowledgeAssetMeta
    ) : KnowledgeAssetSource {
        override fun isAvailable(): Boolean = dbFile.isFile
        override fun readMetadata(): FragranceKnowledgeAssetMeta = meta
        override fun openDatabaseStream(): InputStream = ByteArrayInputStream(dbFile.readBytes())
    }

    private class MutableKnowledgeAssetSource(
        var currentFile: File,
        var currentMeta: FragranceKnowledgeAssetMeta
    ) : KnowledgeAssetSource {
        override fun isAvailable(): Boolean = currentFile.isFile
        override fun readMetadata(): FragranceKnowledgeAssetMeta = currentMeta
        override fun openDatabaseStream(): InputStream = ByteArrayInputStream(currentFile.readBytes())
    }
}
