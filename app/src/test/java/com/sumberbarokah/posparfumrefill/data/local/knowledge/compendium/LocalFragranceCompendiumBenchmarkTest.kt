package com.sumberbarokah.posparfumrefill.data.local.knowledge.compendium

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.repository.SqliteLocalFragranceCompendiumRepository
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.CompendiumConstants
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.CompendiumResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

/**
 * Pengukuran performa sintetis JVM/Robolectric untuk Compendium 6 tabel (1.000 material bahan uji).
 * Catatan: Bukan benchmark perangkat Android fisik RAM 4 GB; hanya memverifikasi kompleksitas indeks
 * dan ukuran asset lokal tetap kecil pada environment CI/build ini.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocalFragranceCompendiumBenchmarkTest {

    @Test
    fun benchmark1000SyntheticMaterials_reportsSizeAndQueryLatency() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = context.getDatabasePath("compendium_bench_1000.db")
        val stagedName = "staged_compendium_bench_1000.db"
        dbFile.parentFile?.mkdirs()
        dbFile.delete()

        val rowCount = 1_000
        val contentHash = "b".repeat(64)
        val createdAt = "2026-12-27T00:00:00Z"

        val db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            db.execSQL("PRAGMA foreign_keys = ON")
            CompendiumDatabaseContract.CREATE_TABLE_STATEMENTS.forEach { db.execSQL(it) }
            CompendiumDatabaseContract.CREATE_INDEX_STATEMENTS.forEach { db.execSQL(it) }
            db.execSQL(
                "INSERT INTO kb_dataset_metadata VALUES (?, 'bench-1000', ?, ?, ?, 'DRAFT')",
                arrayOf<Any>(CompendiumConstants.DEFAULT_DATASET_ID, CompendiumConstants.SCHEMA_VERSION, createdAt, contentHash)
            )
            db.execSQL("INSERT INTO kb_source VALUES ('src-bench', 'Synthetic Bench', 'Bench Fixture', 'v1', '2026-12-01', 'B-1', NULL, 'CC0-1.0', 'ALLOWED', '2026-12-27')")
            db.beginTransaction()
            try {
                for (i in 1..rowCount) {
                    val matId = "mat-$i"
                    val name = "Synthetic Material $i"
                    val syn = "Alias-$i"
                    db.execSQL("INSERT INTO kb_material VALUES (?, ?, 'AROMA_CHEMICAL', 'VERIFIED', 'ACTIVE')", arrayOf(matId, name))
                    db.execSQL("INSERT INTO kb_material_name VALUES (?, ?, ?, ?, 'en', 'PREFERRED', 'VERIFIED')", arrayOf("np-$i", matId, name, name.lowercase()))
                    db.execSQL("INSERT INTO kb_material_name VALUES (?, ?, ?, ?, 'en', 'SYNONYM', 'VERIFIED')", arrayOf("ns-$i", matId, syn, syn.lowercase()))
                    db.execSQL("INSERT INTO kb_claim VALUES (?, ?, 'CHEMICAL_IDENTITY', ?, 'VERIFIED', '2026-12-27')", arrayOf("clm-$i", matId, "ID-$i"))
                    db.execSQL("INSERT INTO kb_claim_evidence VALUES (?, ?, 'src-bench', ?, NULL, '2026-12-27', 'VERIFIED')", arrayOf("ev-$i", "clm-$i", "row:$i"))
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        } finally {
            db.close()
        }

        val bytes = dbFile.readBytes()
        val sha = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        val meta = CompendiumAssetMeta(
            datasetId = CompendiumConstants.DEFAULT_DATASET_ID,
            datasetVersion = "bench-1000",
            schemaVersion = CompendiumConstants.SCHEMA_VERSION,
            createdAt = createdAt,
            contentHash = contentHash,
            dbSha256 = sha,
            releaseStatus = "DRAFT",
            materialCount = rowCount,
            claimCount = rowCount,
            sourceCount = 1
        )
        val source = object : CompendiumAssetSource {
            override fun isAvailable() = true
            override fun readMetadata() = meta
            override fun openDatabaseStream(): InputStream = ByteArrayInputStream(bytes)
        }
        val repo = SqliteLocalFragranceCompendiumRepository(CompendiumAssetOpener(context, source, stagedName))
        try {
            val openStart = System.nanoTime()
            val metaRes = repo.getKnowledgeDatasetMetadata()
            val openMs = (System.nanoTime() - openStart) / 1_000_000.0
            assertTrue(metaRes is CompendiumResult.Success)

            val searchStart = System.nanoTime()
            val searchRes = repo.searchKnowledgeMaterials(query = "alias-750", pageSize = 20)
            val searchMs = (System.nanoTime() - searchStart) / 1_000_000.0
            assertTrue(searchRes is CompendiumResult.Success)
            assertEquals(1, (searchRes as CompendiumResult.Success).data.items.size)

            val detailStart = System.nanoTime()
            val detailRes = repo.getKnowledgeMaterialDetail("mat-750")
            val detailMs = (System.nanoTime() - detailStart) / 1_000_000.0
            assertTrue(detailRes is CompendiumResult.Success)
            assertEquals(1, (detailRes as CompendiumResult.Success).data?.claims?.size)

            println(
                "[T21/T22-KB COMPENDIUM BENCHMARK] rows=$rowCount | dbBytes=${bytes.size} (${String.format("%.2f", bytes.size / 1024.0)} KB) | " +
                    "coldOpenMs=${String.format("%.2f", openMs)} | searchMs=${String.format("%.2f", searchMs)} | detailMs=${String.format("%.2f", detailMs)}"
            )
        } finally {
            repo.close()
            dbFile.delete()
            File(dbFile.parentFile, stagedName).delete()
            File(dbFile.parentFile, "$stagedName.meta.json").delete()
        }
    }
}
