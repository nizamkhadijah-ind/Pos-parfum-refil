package com.sumberbarokah.posparfumrefill.data.local.knowledge

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.repository.RoomFragranceKnowledgeRepository
import com.sumberbarokah.posparfumrefill.domain.knowledge.KnowledgeAvailabilityStatus
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FragranceKnowledgeBenchmarkTest {

    private lateinit var context: Context
    private lateinit var sourceDbFile: File
    private val targetDbName = "bench_fragrance_knowledge.db"

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        cleanupTarget()
        sourceDbFile = File(context.cacheDir, "bench_source_2500.db").also {
            it.parentFile?.mkdirs()
            it.delete()
        }
        buildSyntheticBenchmarkDb(sourceDbFile, rowCount = 2500)
    }

    @After
    fun tearDown() {
        sourceDbFile.delete()
        cleanupTarget()
    }

    private fun cleanupTarget() {
        val db = context.getDatabasePath(targetDbName)
        db.delete()
        File(db.parentFile, "$targetDbName-wal").delete()
        File(db.parentFile, "$targetDbName-shm").delete()
        File(db.parentFile, "$targetDbName-journal").delete()
        File(db.parentFile, "$targetDbName.meta.json").delete()
    }

    @Test
    fun measureAssetSizeColdStartLatencyAndPeakMemoryOn2500Rows() = runBlocking {
        val assetBytes = sourceDbFile.length()
        val sha256 = MessageDigest.getInstance("SHA-256")
            .digest(sourceDbFile.readBytes())
            .joinToString("") { "%02x".format(it) }
        val meta = FragranceKnowledgeAssetMeta(
            schemaVersion = 1,
            datasetVersion = "bench-synth-2500",
            dbSha256 = sha256,
            publisher = "IFF",
            edition = "14th Edition",
            itemCount = 2500,
            sourceCount = 1
        )
        val opener = FragranceKnowledgeDatabaseOpener(
            context = context,
            assetSource = object : KnowledgeAssetSource {
                override fun isAvailable(): Boolean = true
                override fun readMetadata(): FragranceKnowledgeAssetMeta = meta
                override fun openDatabaseStream(): InputStream = ByteArrayInputStream(sourceDbFile.readBytes())
            },
            targetDbName = targetDbName
        )
        val repo = RoomFragranceKnowledgeRepository(opener)

        val runtime = Runtime.getRuntime()
        System.gc()
        val baselineUsedBytes = runtime.totalMemory() - runtime.freeMemory()

        // Measure Cold Start: staging + Room open + initial bounded query
        val coldStartNanos = System.nanoTime()
        val status = repo.getAvailabilityStatus()
        val firstQuery = repo.searchIngredients(query = "SyntheticAroma_1250", limit = 20, offset = 0) as DomainResult.Success
        val coldElapsedMs = (System.nanoTime() - coldStartNanos) / 1_000_000.0

        assertEquals(KnowledgeAvailabilityStatus.READY, status.availability)
        assertEquals(2500, status.distributableItemCount)
        assertEquals(1, firstQuery.data.items.size)

        // Warm query benchmarks (30 iterations each)
        val nameLatenciesMs = mutableListOf<Double>()
        val familyLatenciesMs = mutableListOf<Double>()
        val synonymLatenciesMs = mutableListOf<Double>()
        var peakUsedBytes = runtime.totalMemory() - runtime.freeMemory()

        for (i in 0 until 30) {
            val idx = (i * 83) % 2500

            val t0 = System.nanoTime()
            val byName = repo.searchIngredients(query = "SyntheticAroma_$idx", limit = 20, offset = 0) as DomainResult.Success
            nameLatenciesMs.add((System.nanoTime() - t0) / 1_000_000.0)
            assertTrue(byName.data.items.size <= 20)

            val t1 = System.nanoTime()
            val byFam = repo.getByOdorFamily(odorFamily = "Family_${idx % 12}", limit = 20, offset = 0) as DomainResult.Success
            familyLatenciesMs.add((System.nanoTime() - t1) / 1_000_000.0)
            assertTrue(byFam.data.items.size <= 20)

            val t2 = System.nanoTime()
            val bySyn = repo.searchIngredients(query = "SynCode_$idx", limit = 20, offset = 0) as DomainResult.Success
            synonymLatenciesMs.add((System.nanoTime() - t2) / 1_000_000.0)
            assertTrue(bySyn.data.items.size <= 20)

            val usedNow = runtime.totalMemory() - runtime.freeMemory()
            if (usedNow > peakUsedBytes) peakUsedBytes = usedNow
        }

        val heapDeltaBytes = (peakUsedBytes - baselineUsedBytes).coerceAtLeast(0L)
        nameLatenciesMs.sort()
        familyLatenciesMs.sort()
        synonymLatenciesMs.sort()

        println(
            "[T21/T22-KB BENCHMARK] rows=2500 | dbBytes=$assetBytes (${String.format("%.2f", assetBytes / 1024.0)} KB) | " +
                "coldStartMs=${String.format("%.2f", coldElapsedMs)} | " +
                "nameP50Ms=${String.format("%.2f", nameLatenciesMs[15])} nameMaxMs=${String.format("%.2f", nameLatenciesMs.last())} | " +
                "familyP50Ms=${String.format("%.2f", familyLatenciesMs[15])} familyMaxMs=${String.format("%.2f", familyLatenciesMs.last())} | " +
                "synonymP50Ms=${String.format("%.2f", synonymLatenciesMs[15])} synonymMaxMs=${String.format("%.2f", synonymLatenciesMs.last())} | " +
                "peakHeapDeltaKB=${String.format("%.2f", heapDeltaBytes / 1024.0)}"
        )

        assertTrue(assetBytes > 0)
        assertTrue(coldElapsedMs >= 0.0)
        repo.close()
    }

    private fun buildSyntheticBenchmarkDb(file: File, rowCount: Int) {
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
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

            db.beginTransaction()
            try {
                db.execSQL(
                    "INSERT INTO fragrance_knowledge_source VALUES ('src-bench', 'IFF', 'Fragrance Ingredients Perfumer’s Compendium', '14th Edition', '14', 'PUBLIC_FACTS_ONLY', 'Bench', 1800000000000, 'bench-synth-2500')"
                )
                val stmt = db.compileStatement(
                    "INSERT INTO fragrance_knowledge_item VALUES (?, 'src-bench', ?, ?, ?, ?, NULL, ?, ?, ?, 'VERIFIED', 1)"
                )
                for (i in 0 until rowCount) {
                    stmt.clearBindings()
                    stmt.bindString(1, UUID.nameUUIDFromBytes("bench-$i".toByteArray()).toString())
                    stmt.bindString(2, "SyntheticAroma_$i")
                    stmt.bindString(3, "SynCode_$i; Alias_${i % 200}")
                    stmt.bindString(4, "Benchmark odor profile descriptor #$i")
                    stmt.bindString(5, "Family_${i % 12}")
                    stmt.bindString(6, if (i % 3 == 0) "Top" else if (i % 3 == 1) "Heart" else "Base")
                    stmt.bindString(7, "CAS-SYNTH-$i")
                    stmt.bindString(8, "bench p.$i")
                    stmt.executeInsert()
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
            db.execSQL("ANALYZE;")
        } finally {
            db.close()
        }
        val vac = SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READWRITE)
        try {
            vac.execSQL("VACUUM;")
        } finally {
            vac.close()
        }
    }
}
