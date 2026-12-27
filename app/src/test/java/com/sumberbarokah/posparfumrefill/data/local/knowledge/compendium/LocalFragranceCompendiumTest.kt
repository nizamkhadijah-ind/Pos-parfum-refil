package com.sumberbarokah.posparfumrefill.data.local.knowledge.compendium

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CustomerProfileEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.EssentialOilFormulaEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PerfumeBlendFormulaEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ProductCatalogEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantEntity
import com.sumberbarokah.posparfumrefill.data.repository.SqliteLocalFragranceCompendiumRepository
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.CompendiumClaimStatus
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.CompendiumClaimType
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.CompendiumConstants
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.CompendiumDomainBoundary
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.CompendiumErrorCode
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.CompendiumMaterialType
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.CompendiumReleaseStatus
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.CompendiumResult
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.GetKnowledgeDatasetMetadataUseCase
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.GetKnowledgeMaterialDetailUseCase
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.KnowledgeSearchFilters
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.SearchKnowledgeMaterialsUseCase
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import kotlinx.coroutines.runBlocking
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
class LocalFragranceCompendiumTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun bundledEmptyAsset_opensReadOnlyWithoutCrashAndReturnsEmptyResults() = runBlocking {
        val assetSource = AndroidCompendiumAssetSource(context)
        val opener = CompendiumAssetOpener(
            context = context,
            assetSource = assetSource,
            targetDbName = "test_bundled_empty_compendium.db"
        )
        val repo = SqliteLocalFragranceCompendiumRepository(opener)
        try {
            val metaRes = GetKnowledgeDatasetMetadataUseCase(repo)()
            assertTrue("Expected Success opening bundled empty asset: $metaRes", metaRes is CompendiumResult.Success)
            val meta = (metaRes as CompendiumResult.Success).data
            assertEquals(CompendiumConstants.DEFAULT_DATASET_ID, meta.datasetId)
            assertEquals(CompendiumConstants.SCHEMA_VERSION, meta.schemaVersion)
            assertEquals(CompendiumReleaseStatus.EMPTY_DRAFT, meta.releaseStatus)
            assertEquals(64, meta.contentHash.length)

            val searchRes = SearchKnowledgeMaterialsUseCase(repo)(query = "lavender")
            assertTrue(searchRes is CompendiumResult.Success)
            val page = (searchRes as CompendiumResult.Success).data
            assertTrue(page.items.isEmpty())
            assertFalse(page.hasMore)
            assertNull(page.continuationKey)

            val detailRes = GetKnowledgeMaterialDetailUseCase(repo)("mat-none")
            assertTrue(detailRes is CompendiumResult.Success)
            assertNull((detailRes as CompendiumResult.Success).data)
        } finally {
            repo.close()
            context.getDatabasePath("test_bundled_empty_compendium.db").delete()
            File(context.getDatabasePath("test_bundled_empty_compendium.db").parentFile, "test_bundled_empty_compendium.db.meta.json").delete()
        }
    }

    @Test
    fun searchByVerifiedNameAndSynonym_ignoresUnverifiedNamesAndEmptyQueries() = runBlocking {
        val built = buildFixtureDb("test_search_verified.db", seedRichFixture = true)
        val repo = SqliteLocalFragranceCompendiumRepository(
            CompendiumAssetOpener(context, built.source, "staged_search_verified.db")
        )
        try {
            val searchUc = SearchKnowledgeMaterialsUseCase(repo)

            // Empty query returns empty list, NEVER dumps dataset
            val emptyRes = searchUc("   ") as CompendiumResult.Success
            assertTrue(emptyRes.data.items.isEmpty())
            assertFalse(emptyRes.data.hasMore)

            // Exact verified preferred name
            val byName = searchUc("Fixture Material Alpha") as CompendiumResult.Success
            assertEquals(1, byName.data.items.size)
            assertEquals("mat-1", byName.data.items.first().materialId)

            // Verified synonym with mixed case + whitespace + accents
            val bySyn = searchUc("  àlphä   syn  ") as CompendiumResult.Success
            assertEquals(1, bySyn.data.items.size)
            assertEquals("mat-1", bySyn.data.items.first().materialId)

            // Unverified synonym MUST NOT match
            val byUnverified = searchUc("secretunverifiedname") as CompendiumResult.Success
            assertTrue(byUnverified.data.items.isEmpty())

            // No-match search
            val noMatch = searchUc("zzzz-nonexistent") as CompendiumResult.Success
            assertTrue(noMatch.data.items.isEmpty())

            // Odor family filter excludes PubChem-backed olfactory claims
            val byFamily = searchUc(
                query = "alpha",
                filters = KnowledgeSearchFilters(odorFamily = "citrus")
            ) as CompendiumResult.Success
            assertEquals(1, byFamily.data.items.size)

            // Invalid continuationKey returns VALIDATION_ERROR
            val badCursor = searchUc(query = "alpha", continuationKey = "not-valid-base64!")
            assertTrue(badCursor is CompendiumResult.Failure)
            assertEquals(CompendiumErrorCode.VALIDATION_ERROR, (badCursor as CompendiumResult.Failure).code)
        } finally {
            repo.close()
            built.cleanup("staged_search_verified.db")
        }
    }

    @Test
    fun detail_returnsMultipleClaimsAndEvidencePreservesConflictAndIncompleteAndBlocksDisallowedSources() = runBlocking {
        val built = buildFixtureDb("test_detail_rich.db", seedRichFixture = true)
        val repo = SqliteLocalFragranceCompendiumRepository(
            CompendiumAssetOpener(context, built.source, "staged_detail_rich.db")
        )
        try {
            val detailUc = GetKnowledgeMaterialDetailUseCase(repo)
            val detailRes = detailUc("mat-1") as CompendiumResult.Success
            val detail = detailRes.data!!

            // Unverified name excluded
            assertTrue(detail.verifiedNames.none { it.name == "SecretUnverifiedName" })
            assertEquals(2, detail.verifiedNames.size)

            val byId = detail.claims.associateBy { it.claimId }
            // Claim with 2 ALLOWED evidence rows
            assertEquals(2, byId["clm-chem"]?.evidence?.size)
            assertEquals(CompendiumClaimStatus.VERIFIED, byId["clm-chem"]?.claimStatus)

            // CONFLICT claim is preserved explicitly (never masked as VERIFIED)
            assertTrue(detail.hasConflict)
            assertEquals(CompendiumClaimStatus.CONFLICT, byId["clm-conflict"]?.claimStatus)

            // INCOMPLETE claim with NULL value is preserved explicitly
            assertTrue(detail.hasIncompleteData)
            assertEquals(CompendiumClaimStatus.INCOMPLETE, byId["clm-incomplete"]?.claimStatus)
            assertNull(byId["clm-incomplete"]?.claimValue)

            // Claims backed only by PENDING_REVIEW, METADATA_ONLY, NOT_ALLOWED, IFF, or PubChem-for-olfactory are EXCLUDED
            assertNull(byId["clm-pending"])
            assertNull(byId["clm-metadata-only"])
            assertNull(byId["clm-not-allowed"])
            assertNull(byId["clm-iff"])
            assertNull(byId["clm-pubchem-olf"])

            // Domain guards enforce boundaries
            val safetyGuard = CompendiumDomainBoundary.validateNotUsedAsEssentialOilSafetyReference()
            assertTrue(safetyGuard is CompendiumResult.Failure)
            val notesGuard = CompendiumDomainBoundary.validateNotUsedToFillFinishedPerfumeNotes()
            assertTrue(notesGuard is CompendiumResult.Failure)

            // Blank ID rejected
            val blankRes = detailUc("   ")
            assertTrue(blankRes is CompendiumResult.Failure)
            assertEquals(CompendiumErrorCode.VALIDATION_ERROR, (blankRes as CompendiumResult.Failure).code)
        } finally {
            repo.close()
            built.cleanup("staged_detail_rich.db")
        }
    }

    @Test
    fun pagination_boundsPageSizeAndPaginatesLazilyWithKeysetCursor() = runBlocking {
        val built = buildFixtureDb("test_pagination.db", seedPaginationCount = 65)
        val repo = SqliteLocalFragranceCompendiumRepository(
            CompendiumAssetOpener(context, built.source, "staged_pagination.db")
        )
        try {
            val searchUc = SearchKnowledgeMaterialsUseCase(repo)
            val seenIds = mutableSetOf<String>()

            // Requesting 500 is clamped to MAX_PAGE_SIZE (50)
            val page1 = (searchUc(query = "item", pageSize = 500) as CompendiumResult.Success).data
            assertEquals(CompendiumConstants.MAX_PAGE_SIZE, page1.pageSize)
            assertEquals(50, page1.items.size)
            assertTrue(page1.hasMore)
            assertNotNull(page1.continuationKey)
            seenIds.addAll(page1.items.map { it.materialId })

            val page2 = (searchUc(
                query = "item",
                pageSize = 50,
                continuationKey = page1.continuationKey
            ) as CompendiumResult.Success).data
            assertEquals(15, page2.items.size)
            assertFalse(page2.hasMore)
            assertNull(page2.continuationKey)
            // Zero overlap between pages
            assertTrue(page2.items.none { it.materialId in seenIds })
            seenIds.addAll(page2.items.map { it.materialId })
            assertEquals(65, seenIds.size)
        } finally {
            repo.close()
            built.cleanup("staged_pagination.db")
        }
    }

    @Test
    fun opener_reportsUnavailableCorruptHashAndVersionMismatchAndStaysLazyAndReadOnly() = runBlocking {
        // 1. Unavailable asset -> KNOWLEDGE_DATA_UNAVAILABLE
        val missingSource = object : CompendiumAssetSource {
            override fun isAvailable() = false
            override fun readMetadata(): CompendiumAssetMeta? = null
            override fun openDatabaseStream(): InputStream? = null
        }
        val missingRepo = SqliteLocalFragranceCompendiumRepository(
            CompendiumAssetOpener(context, missingSource, "staged_missing.db")
        )
        val missingRes = missingRepo.getKnowledgeDatasetMetadata()
        assertTrue(missingRes is CompendiumResult.Failure)
        assertEquals(CompendiumErrorCode.KNOWLEDGE_DATA_UNAVAILABLE, (missingRes as CompendiumResult.Failure).code)

        // 2. Corrupt DB SHA-256 -> KNOWLEDGE_DATA_INTEGRITY_FAILED
        val built = buildFixtureDb("test_corrupt.db", seedRichFixture = true)
        val corruptSource = object : CompendiumAssetSource {
            override fun isAvailable() = true
            override fun readMetadata() = built.meta.copy(dbSha256 = "0".repeat(64))
            override fun openDatabaseStream() = ByteArrayInputStream(built.dbBytes)
        }
        val corruptRepo = SqliteLocalFragranceCompendiumRepository(
            CompendiumAssetOpener(context, corruptSource, "staged_corrupt.db")
        )
        val corruptRes = corruptRepo.getKnowledgeDatasetMetadata()
        assertTrue(corruptRes is CompendiumResult.Failure)
        assertEquals(CompendiumErrorCode.KNOWLEDGE_DATA_INTEGRITY_FAILED, (corruptRes as CompendiumResult.Failure).code)

        // 3. Schema version mismatch -> KNOWLEDGE_DATA_INTEGRITY_FAILED
        val mismatchSource = object : CompendiumAssetSource {
            override fun isAvailable() = true
            override fun readMetadata() = built.meta.copy(schemaVersion = 99)
            override fun openDatabaseStream() = ByteArrayInputStream(built.dbBytes)
        }
        val mismatchRepo = SqliteLocalFragranceCompendiumRepository(
            CompendiumAssetOpener(context, mismatchSource, "staged_mismatch.db")
        )
        val mismatchRes = mismatchRepo.getKnowledgeDatasetMetadata()
        assertTrue(mismatchRes is CompendiumResult.Failure)
        assertEquals(CompendiumErrorCode.KNOWLEDGE_DATA_INTEGRITY_FAILED, (mismatchRes as CompendiumResult.Failure).code)

        // 4. Content hash mismatch inside kb_dataset_metadata -> KNOWLEDGE_DATA_INTEGRITY_FAILED
        val badContentSource = object : CompendiumAssetSource {
            override fun isAvailable() = true
            override fun readMetadata() = built.meta.copy(contentHash = "f".repeat(64))
            override fun openDatabaseStream() = ByteArrayInputStream(built.dbBytes)
        }
        val badContentRepo = SqliteLocalFragranceCompendiumRepository(
            CompendiumAssetOpener(context, badContentSource, "staged_bad_content.db")
        )
        val badContentRes = badContentRepo.getKnowledgeDatasetMetadata()
        assertTrue(badContentRes is CompendiumResult.Failure)
        assertEquals(CompendiumErrorCode.KNOWLEDGE_DATA_INTEGRITY_FAILED, (badContentRes as CompendiumResult.Failure).code)

        // 5. Lazy opening: constructing opener does NOT touch stream until first call
        var streamOpened = false
        val lazySource = object : CompendiumAssetSource {
            override fun isAvailable() = true
            override fun readMetadata() = built.meta
            override fun openDatabaseStream(): InputStream {
                streamOpened = true
                return ByteArrayInputStream(built.dbBytes)
            }
        }
        val lazyOpener = CompendiumAssetOpener(context, lazySource, "staged_lazy.db")
        assertFalse(streamOpened)
        val ready = lazyOpener.openIfAvailable()
        assertTrue(streamOpened)
        assertTrue(ready is CompendiumOpenOutcome.Ready)

        // 6. Read-only enforcement: write attempt fails on opened SQLiteDatabase handle
        val db = (ready as CompendiumOpenOutcome.Ready).database
        var writeBlocked = false
        try {
            db.execSQL("INSERT INTO kb_material VALUES ('hack', 'Hack', 'OTHER', 'UNKNOWN', 'DRAFT')")
        } catch (_: Exception) {
            writeBlocked = true
        }
        assertTrue("Expected write to be blocked on read-only compendium DB", writeBlocked)

        lazyOpener.close()
        built.cleanup("staged_corrupt.db", "staged_mismatch.db", "staged_bad_content.db", "staged_lazy.db")
    }

    @Test
    fun compendiumOperations_doNotMutateCatalogT21T22FormulasOrTransactions() = runBlocking {
        val posDb = Room.inMemoryDatabaseBuilder(context, PosParfumDatabase::class.java)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .allowMainThreadQueries()
            .build()
        val built = buildFixtureDb("test_isolation.db", seedRichFixture = true)
        val repo = SqliteLocalFragranceCompendiumRepository(
            CompendiumAssetOpener(context, built.source, "staged_isolation.db")
        )
        try {
            val now = 1_800_000_000_000L
            val core = posDb.tenantCoreDao()
            core.insertTenant(TenantEntity("t1", "TK-1", "Toko", "Owner", "0811", TenantStatus.ACTIVE, now, now, now))
            core.insertUser(AppUserEntity("u1", "t1", "Owner", UserRole.OWNER, 1, now, now))
            posDb.catalogStockCoreDao().insertProduct(
                ProductCatalogEntity("p1", "t1", "FRAGRANCE", "Parfum Test", "Brand A", 1, now, now)
            )
            posDb.customerDao().insertCustomer(
                CustomerProfileEntity("c1", "t1", "CST000001", "Ani", "6281234567890", null, 0, 1, null, now, now)
            )
            posDb.blendAssistantDao().insertFormula(
                PerfumeBlendFormulaEntity("bf1", "t1", "c1", "Blend 1", "ACTIVE", 1, "u1", "u1", now, now)
            )
            posDb.essentialOilDao().insertFormula(
                EssentialOilFormulaEntity("ef1", "t1", "EO 1", "BLENDING", null, "DIFFUSION", "ACTIVE", 1, "u1", "u1", now, now)
            )

            // Execute all 3 compendium operations
            GetKnowledgeDatasetMetadataUseCase(repo)()
            SearchKnowledgeMaterialsUseCase(repo)("alpha")
            GetKnowledgeMaterialDetailUseCase(repo)("mat-1")

            fun count(table: String): Int =
                posDb.openHelper.readableDatabase.query("SELECT COUNT(*) FROM $table").use {
                    if (it.moveToFirst()) it.getInt(0) else -1
                }

            assertEquals(1, count("product_catalog"))
            assertEquals(1, count("perfume_blend_formula"))
            assertEquals(1, count("essential_oil_formula"))
            assertEquals(0, count("sale_transaction"))
        } finally {
            repo.close()
            built.cleanup("staged_isolation.db")
            posDb.close()
        }
    }

    private data class FixtureBundle(
        val dbFile: File,
        val dbBytes: ByteArray,
        val meta: CompendiumAssetMeta,
        val source: CompendiumAssetSource
    ) {
        fun cleanup(vararg stagedNames: String) {
            val dir = dbFile.parentFile
            dbFile.delete()
            for (name in stagedNames) {
                File(dir, name).delete()
                File(dir, "$name.meta.json").delete()
            }
        }
    }

    private fun buildFixtureDb(
        fileName: String,
        seedRichFixture: Boolean = false,
        seedPaginationCount: Int = 0
    ): FixtureBundle {
        val dbFile = context.getDatabasePath(fileName)
        dbFile.parentFile?.mkdirs()
        dbFile.delete()
        val contentHash = "a".repeat(64)
        val createdAt = "2026-12-27T00:00:00Z"
        val datasetId = CompendiumConstants.DEFAULT_DATASET_ID
        val datasetVersion = "0.0.1-test-fixture"
        val releaseStatus = "DRAFT"

        val db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            db.execSQL("PRAGMA foreign_keys = ON")
            CompendiumDatabaseContract.CREATE_TABLE_STATEMENTS.forEach { db.execSQL(it) }
            CompendiumDatabaseContract.CREATE_INDEX_STATEMENTS.forEach { db.execSQL(it) }
            db.execSQL(
                "INSERT INTO kb_dataset_metadata VALUES (?, ?, ?, ?, ?, ?)",
                arrayOf<Any>(datasetId, datasetVersion, CompendiumConstants.SCHEMA_VERSION, createdAt, contentHash, releaseStatus)
            )
            if (seedRichFixture) {
                // Sources (ALLOWED + disallowed to test runtime defense-in-depth)
                db.execSQL("INSERT INTO kb_source VALUES ('s-chem-1', 'Project Chemistry Lab', 'Test Chem Doc 1', 'v1', '2026-12-01', 'CHEM-1', NULL, 'CC0-1.0', 'ALLOWED', '2026-12-27')")
                db.execSQL("INSERT INTO kb_source VALUES ('s-chem-2', 'Project Chemistry Lab B', 'Test Chem Doc 2', 'v2', '2026-12-02', NULL, 'https://example.org/chem2', 'CC-BY-4.0', 'ALLOWED', '2026-12-27')")
                db.execSQL("INSERT INTO kb_source VALUES ('s-olf-1', 'Internal Panel', 'Olfactory Notes', 'Run 1', '2026-12-10', 'LAB-1', NULL, 'Project Original', 'ALLOWED', '2026-12-27')")
                db.execSQL("INSERT INTO kb_source VALUES ('s-pending', 'Unchecked Org', 'Pending Doc', 'v1', '2026-12-01', 'P-1', NULL, 'Unknown', 'PENDING_REVIEW', '2026-12-27')")
                db.execSQL("INSERT INTO kb_source VALUES ('s-meta', 'Meta Org', 'Meta Doc', 'v1', '2026-12-01', 'M-1', NULL, 'Meta Only', 'METADATA_ONLY', '2026-12-27')")
                db.execSQL("INSERT INTO kb_source VALUES ('s-blocked', 'Blocked Org', 'Blocked Doc', 'v1', '2026-12-01', 'B-1', NULL, 'Proprietary', 'NOT_ALLOWED', '2026-12-27')")
                db.execSQL("INSERT INTO kb_source VALUES ('s-iff', 'IFF', 'Forbidden Source', '14th', '2026-12-01', 'IFF-1', NULL, 'Claimed', 'ALLOWED', '2026-12-27')")
                db.execSQL("INSERT INTO kb_source VALUES ('s-pubchem', 'NCBI PubChem', 'Compound Entry', 'v1', '2026-12-01', 'CID-123', 'https://pubchem.ncbi.nlm.nih.gov/compound/123', 'Public Domain', 'ALLOWED', '2026-12-27')")

                db.execSQL("INSERT INTO kb_material VALUES ('mat-1', 'Fixture Material Alpha', 'AROMA_CHEMICAL', 'VERIFIED', 'ACTIVE')")
                db.execSQL("INSERT INTO kb_material_name VALUES ('n-1', 'mat-1', 'Fixture Material Alpha', 'fixture material alpha', 'en', 'PREFERRED', 'VERIFIED')")
                db.execSQL("INSERT INTO kb_material_name VALUES ('n-2', 'mat-1', 'Alpha Syn', 'alpha syn', 'en', 'SYNONYM', 'VERIFIED')")
                db.execSQL("INSERT INTO kb_material_name VALUES ('n-3', 'mat-1', 'SecretUnverifiedName', 'secretunverifiedname', 'en', 'SYNONYM', 'UNREVIEWED')")

                // Claims: multi-evidence verified, odor family, conflict, incomplete (NULL), plus disallowed sources
                db.execSQL("INSERT INTO kb_claim VALUES ('clm-chem', 'mat-1', 'CHEMICAL_IDENTITY', 'Fixture formula (test)', 'VERIFIED', '2026-12-27')")
                db.execSQL("INSERT INTO kb_claim_evidence VALUES ('e-1', 'clm-chem', 's-chem-1', 'Row 1', 'First source', '2026-12-27', 'VERIFIED')")
                db.execSQL("INSERT INTO kb_claim_evidence VALUES ('e-2', 'clm-chem', 's-chem-2', 'Sec 2', 'Second source', '2026-12-27', 'VERIFIED')")

                db.execSQL("INSERT INTO kb_claim VALUES ('clm-fam', 'mat-1', 'ODOR_FAMILY', 'Citrus (fixture)', 'VERIFIED', '2026-12-27')")
                db.execSQL("INSERT INTO kb_claim_evidence VALUES ('e-fam', 'clm-fam', 's-olf-1', 'Trial 1', NULL, '2026-12-27', 'VERIFIED')")

                db.execSQL("INSERT INTO kb_claim VALUES ('clm-conflict', 'mat-1', 'OLFACTORY_CHARACTER', 'Source A vs B differ (fixture)', 'CONFLICT', '2026-12-27')")
                db.execSQL("INSERT INTO kb_claim_evidence VALUES ('e-conf', 'clm-conflict', 's-olf-1', 'Trial 2', 'Disagreement noted', '2026-12-27', 'CONFLICT')")

                db.execSQL("INSERT INTO kb_claim VALUES ('clm-incomplete', 'mat-1', 'PERFUMERY_FUNCTION', NULL, 'INCOMPLETE', NULL)")
                db.execSQL("INSERT INTO kb_claim_evidence VALUES ('e-inc', 'clm-incomplete', 's-olf-1', 'Trial 3', 'Needs more data', '2026-12-27', 'INCOMPLETE')")

                // Disallowed claims (must be filtered out at runtime)
                db.execSQL("INSERT INTO kb_claim VALUES ('clm-pending', 'mat-1', 'OTHER', 'Pending text', 'VERIFIED', '2026-12-27')")
                db.execSQL("INSERT INTO kb_claim_evidence VALUES ('e-pend', 'clm-pending', 's-pending', 'p.1', NULL, '2026-12-27', 'VERIFIED')")
                db.execSQL("INSERT INTO kb_claim VALUES ('clm-metadata-only', 'mat-1', 'OTHER', 'Meta text', 'VERIFIED', '2026-12-27')")
                db.execSQL("INSERT INTO kb_claim_evidence VALUES ('e-meta', 'clm-metadata-only', 's-meta', 'p.1', NULL, '2026-12-27', 'VERIFIED')")
                db.execSQL("INSERT INTO kb_claim VALUES ('clm-not-allowed', 'mat-1', 'OTHER', 'Blocked text', 'VERIFIED', '2026-12-27')")
                db.execSQL("INSERT INTO kb_claim_evidence VALUES ('e-blk', 'clm-not-allowed', 's-blocked', 'p.1', NULL, '2026-12-27', 'VERIFIED')")
                db.execSQL("INSERT INTO kb_claim VALUES ('clm-iff', 'mat-1', 'OTHER', 'IFF text', 'VERIFIED', '2026-12-27')")
                db.execSQL("INSERT INTO kb_claim_evidence VALUES ('e-iff', 'clm-iff', 's-iff', 'p.1', NULL, '2026-12-27', 'VERIFIED')")
                db.execSQL("INSERT INTO kb_claim VALUES ('clm-pubchem-olf', 'mat-1', 'OLFACTORY_CHARACTER', 'Should be blocked', 'VERIFIED', '2026-12-27')")
                db.execSQL("INSERT INTO kb_claim_evidence VALUES ('e-pc', 'clm-pubchem-olf', 's-pubchem', 'Sec 1', NULL, '2026-12-27', 'VERIFIED')")
            }
            if (seedPaginationCount > 0) {
                db.execSQL("INSERT INTO kb_source VALUES ('s-pg', 'Project Test', 'Pagination Fixture', 'v1', '2026-12-01', 'PG-1', NULL, 'CC0-1.0', 'ALLOWED', '2026-12-27')")
                db.beginTransaction()
                try {
                    for (i in 1..seedPaginationCount) {
                        val id = "mat-%03d".format(i)
                        val name = "Item %03d".format(i)
                        db.execSQL("INSERT INTO kb_material VALUES (?, ?, 'OTHER', 'UNKNOWN', 'ACTIVE')", arrayOf(id, name))
                        db.execSQL("INSERT INTO kb_material_name VALUES (?, ?, ?, ?, 'en', 'PREFERRED', 'VERIFIED')", arrayOf("nm-$i", id, name, name.lowercase()))
                    }
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
            }
        } finally {
            db.close()
        }

        val bytes = dbFile.readBytes()
        val sha = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        val meta = CompendiumAssetMeta(
            datasetId = datasetId,
            datasetVersion = datasetVersion,
            schemaVersion = CompendiumConstants.SCHEMA_VERSION,
            createdAt = createdAt,
            contentHash = contentHash,
            dbSha256 = sha,
            releaseStatus = releaseStatus,
            materialCount = if (seedRichFixture) 1 else seedPaginationCount,
            claimCount = if (seedRichFixture) 9 else 0,
            sourceCount = if (seedRichFixture) 8 else if (seedPaginationCount > 0) 1 else 0
        )
        val source = object : CompendiumAssetSource {
            override fun isAvailable() = true
            override fun readMetadata() = meta
            override fun openDatabaseStream(): InputStream = ByteArrayInputStream(bytes)
        }
        return FixtureBundle(dbFile, bytes, meta, source)
    }
}
