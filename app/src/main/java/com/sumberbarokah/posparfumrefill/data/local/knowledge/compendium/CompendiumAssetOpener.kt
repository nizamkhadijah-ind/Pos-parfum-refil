package com.sumberbarokah.posparfumrefill.data.local.knowledge.compendium

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.CompendiumConstants
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.CompendiumErrorCode
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.CompendiumReleaseStatus
import com.sumberbarokah.posparfumrefill.domain.knowledge.compendium.KbDatasetMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

data class CompendiumAssetMeta(
    val datasetId: String,
    val datasetVersion: String,
    val schemaVersion: Int,
    val createdAt: String,
    val contentHash: String,
    val dbSha256: String,
    val releaseStatus: String,
    val materialCount: Int,
    val claimCount: Int,
    val sourceCount: Int
)

interface CompendiumAssetSource {
    fun isAvailable(): Boolean
    fun readMetadata(): CompendiumAssetMeta?
    fun openDatabaseStream(): InputStream?
}

class AndroidCompendiumAssetSource(
    private val context: Context,
    private val assetDirectory: String = CompendiumConstants.ASSET_DIRECTORY,
    private val metaAssetPath: String = CompendiumConstants.ASSET_META_PATH,
    private val dbAssetPath: String = CompendiumConstants.ASSET_DB_PATH
) : CompendiumAssetSource {

    override fun isAvailable(): Boolean {
        val files = runCatching { context.assets.list(assetDirectory)?.toSet() ?: emptySet() }
            .getOrDefault(emptySet())
        return files.contains(CompendiumConstants.ASSET_DB_FILE) &&
            files.contains(CompendiumConstants.ASSET_META_FILE)
    }

    override fun readMetadata(): CompendiumAssetMeta? {
        if (!isAvailable()) return null
        val text = context.assets.open(metaAssetPath).bufferedReader(Charsets.UTF_8).use { it.readText() }
        return parseCompendiumAssetMetaJson(text)
    }

    override fun openDatabaseStream(): InputStream? {
        if (!isAvailable()) return null
        return context.assets.open(dbAssetPath)
    }
}

fun parseCompendiumAssetMetaJson(rawJson: String): CompendiumAssetMeta {
    val obj = JSONObject(rawJson)
    return CompendiumAssetMeta(
        datasetId = obj.getString("dataset_id").trim(),
        datasetVersion = obj.getString("dataset_version").trim(),
        schemaVersion = obj.getInt("schema_version"),
        createdAt = obj.getString("created_at").trim(),
        contentHash = obj.getString("content_hash").trim().lowercase(),
        dbSha256 = obj.getString("db_sha256").trim().lowercase(),
        releaseStatus = obj.getString("release_status").trim().uppercase(),
        materialCount = obj.optInt("material_count", 0),
        claimCount = obj.optInt("claim_count", 0),
        sourceCount = obj.optInt("source_count", 0)
    )
}

sealed interface CompendiumOpenOutcome {
    data class Ready(
        val database: SQLiteDatabase,
        val metadata: KbDatasetMetadata,
        val dbFileSizeBytes: Long
    ) : CompendiumOpenOutcome

    data class Unavailable(
        val errorCode: CompendiumErrorCode,
        val message: String
    ) : CompendiumOpenOutcome
}

/**
 * Pembuka lazy & read-only untuk asset SQLite Compendium fragrance orisinal proyek.
 * - Tidak dipanggil pada startup POS, login, maupun transaksi.
 * - Staging memakai buffer streaming 16 KB (tidak pernah memuat seluruh file DB ke RAM).
 * - Memverifikasi `db_sha256`, `schema_version`, integritas SQLite (`PRAGMA integrity_check(1)`),
 *   keberadaan 6 tabel wajib, serta kecocokan penuh dengan `kb_dataset_metadata`.
 * - Membuka SQLite dengan `OPEN_READONLY` + `PRAGMA query_only = ON` + `PRAGMA foreign_keys = ON`.
 */
class CompendiumAssetOpener(
    private val context: Context,
    private val assetSource: CompendiumAssetSource = AndroidCompendiumAssetSource(context),
    private val targetDbName: String = CompendiumConstants.DATABASE_NAME,
    private val expectedSchemaVersion: Int = CompendiumConstants.SCHEMA_VERSION
) {
    private val appContext = context.applicationContext
    private val openMutex = Mutex()

    @Volatile
    private var openDatabase: SQLiteDatabase? = null

    @Volatile
    private var openedMetadata: KbDatasetMetadata? = null

    @Volatile
    private var openedFileSizeBytes: Long = 0L

    suspend fun openIfAvailable(): CompendiumOpenOutcome {
        val existingDb = openDatabase
        val existingMeta = openedMetadata
        if (existingDb != null && existingMeta != null && existingDb.isOpen) {
            return CompendiumOpenOutcome.Ready(existingDb, existingMeta, openedFileSizeBytes)
        }

        return openMutex.withLock {
            val recheckedDb = openDatabase
            val recheckedMeta = openedMetadata
            if (recheckedDb != null && recheckedMeta != null && recheckedDb.isOpen) {
                return@withLock CompendiumOpenOutcome.Ready(recheckedDb, recheckedMeta, openedFileSizeBytes)
            }

            withContext(Dispatchers.IO) {
                if (!assetSource.isAvailable()) {
                    return@withContext CompendiumOpenOutcome.Unavailable(
                        errorCode = CompendiumErrorCode.KNOWLEDGE_DATA_UNAVAILABLE,
                        message = "Asset Compendium fragrance belum tersedia."
                    )
                }

                val meta = try {
                    assetSource.readMetadata()
                } catch (_: Exception) {
                    return@withContext CompendiumOpenOutcome.Unavailable(
                        errorCode = CompendiumErrorCode.KNOWLEDGE_DATA_INTEGRITY_FAILED,
                        message = "Metadata asset Compendium rusak atau tidak dapat dibaca."
                    )
                } ?: return@withContext CompendiumOpenOutcome.Unavailable(
                    errorCode = CompendiumErrorCode.KNOWLEDGE_DATA_UNAVAILABLE,
                    message = "Metadata asset Compendium tidak ditemukan."
                )

                if (meta.schemaVersion != expectedSchemaVersion ||
                    meta.datasetId.isBlank() ||
                    meta.datasetVersion.isBlank() ||
                    meta.createdAt.isBlank() ||
                    meta.contentHash.length != 64 ||
                    meta.dbSha256.length != 64 ||
                    CompendiumReleaseStatus.fromDb(meta.releaseStatus) == null
                ) {
                    return@withContext CompendiumOpenOutcome.Unavailable(
                        errorCode = CompendiumErrorCode.KNOWLEDGE_DATA_INTEGRITY_FAILED,
                        message = "Versi skema atau metadata asset Compendium tidak kompatibel (schema_version=${meta.schemaVersion}, expected=$expectedSchemaVersion)."
                    )
                }

                val targetDbFile = appContext.getDatabasePath(targetDbName)
                targetDbFile.parentFile?.mkdirs()
                val markerFile = File(targetDbFile.parentFile, "$targetDbName.meta.json")

                val needsStage = needsRestage(targetDbFile, markerFile, meta)
                if (needsStage) {
                    val stagedOutcome = stageAndVerifyAsset(targetDbFile, markerFile, meta)
                    if (stagedOutcome != null) return@withContext stagedOutcome
                } else {
                    val existingShaOk = runCatching { computeFileSha256(targetDbFile).equals(meta.dbSha256, ignoreCase = true) }
                        .getOrDefault(false)
                    if (!existingShaOk) {
                        val restagedOutcome = stageAndVerifyAsset(targetDbFile, markerFile, meta)
                        if (restagedOutcome != null) return@withContext restagedOutcome
                    }
                }

                val db = try {
                    SQLiteDatabase.openDatabase(
                        targetDbFile.absolutePath,
                        null,
                        SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS
                    )
                } catch (_: Exception) {
                    return@withContext CompendiumOpenOutcome.Unavailable(
                        errorCode = CompendiumErrorCode.KNOWLEDGE_DATA_INTEGRITY_FAILED,
                        message = "Gagal membuka database Compendium dalam mode read-only."
                    )
                }

                val verificationError = verifyOpenedDatabase(db, meta)
                if (verificationError != null) {
                    runCatching { db.close() }
                    return@withContext verificationError
                }

                val dbMetadata = readDatasetMetadataRow(db)
                    ?: run {
                        runCatching { db.close() }
                        return@withContext CompendiumOpenOutcome.Unavailable(
                            errorCode = CompendiumErrorCode.KNOWLEDGE_DATA_INTEGRITY_FAILED,
                            message = "Tabel kb_dataset_metadata kosong atau rusak."
                        )
                    }

                openDatabase = db
                openedMetadata = dbMetadata
                openedFileSizeBytes = targetDbFile.length()
                CompendiumOpenOutcome.Ready(db, dbMetadata, openedFileSizeBytes)
            }
        }
    }

    private fun stageAndVerifyAsset(
        targetDbFile: File,
        markerFile: File,
        meta: CompendiumAssetMeta
    ): CompendiumOpenOutcome.Unavailable? {
        val tempFile = File(targetDbFile.parentFile, "$targetDbName.staging.tmp")
        val digest = MessageDigest.getInstance("SHA-256")
        return try {
            val stream = assetSource.openDatabaseStream()
                ?: return CompendiumOpenOutcome.Unavailable(
                    errorCode = CompendiumErrorCode.KNOWLEDGE_DATA_UNAVAILABLE,
                    message = "File database asset Compendium tidak ditemukan."
                )
            stream.use { input ->
                tempFile.outputStream().use { out ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        digest.update(buffer, 0, read)
                        out.write(buffer, 0, read)
                    }
                    out.flush()
                }
            }
            val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
            if (!actualSha.equals(meta.dbSha256, ignoreCase = true)) {
                tempFile.delete()
                return CompendiumOpenOutcome.Unavailable(
                    errorCode = CompendiumErrorCode.KNOWLEDGE_DATA_INTEGRITY_FAILED,
                    message = "Checksum SHA-256 file database Compendium tidak cocok."
                )
            }
            File(targetDbFile.parentFile, "$targetDbName-wal").delete()
            File(targetDbFile.parentFile, "$targetDbName-shm").delete()
            File(targetDbFile.parentFile, "$targetDbName-journal").delete()
            if (targetDbFile.exists() && !targetDbFile.delete()) {
                tempFile.delete()
                return CompendiumOpenOutcome.Unavailable(
                    errorCode = CompendiumErrorCode.KNOWLEDGE_DATA_INTEGRITY_FAILED,
                    message = "Gagal memperbarui file staging database Compendium."
                )
            }
            if (!tempFile.renameTo(targetDbFile)) {
                tempFile.delete()
                return CompendiumOpenOutcome.Unavailable(
                    errorCode = CompendiumErrorCode.KNOWLEDGE_DATA_INTEGRITY_FAILED,
                    message = "Gagal memindahkan file staging database Compendium."
                )
            }
            markerFile.writeText(
                JSONObject()
                    .put("dataset_id", meta.datasetId)
                    .put("schema_version", meta.schemaVersion)
                    .put("dataset_version", meta.datasetVersion)
                    .put("content_hash", meta.contentHash)
                    .put("db_sha256", meta.dbSha256)
                    .toString(),
                Charsets.UTF_8
            )
            null
        } catch (_: Exception) {
            tempFile.delete()
            CompendiumOpenOutcome.Unavailable(
                errorCode = CompendiumErrorCode.KNOWLEDGE_DATA_INTEGRITY_FAILED,
                message = "Gagal menyiapkan database Compendium dari asset."
            )
        }
    }

    private fun verifyOpenedDatabase(
        db: SQLiteDatabase,
        meta: CompendiumAssetMeta
    ): CompendiumOpenOutcome.Unavailable? {
        return try {
            db.rawQuery("PRAGMA query_only = ON", null).use { }
            db.rawQuery("PRAGMA foreign_keys = ON", null).use { }

            val integrityOk = db.rawQuery("PRAGMA integrity_check(1)", null).use { c ->
                c.moveToFirst() && c.getString(0).equals("ok", ignoreCase = true)
            }
            if (!integrityOk) {
                return CompendiumOpenOutcome.Unavailable(
                    errorCode = CompendiumErrorCode.KNOWLEDGE_DATA_INTEGRITY_FAILED,
                    message = "Pemeriksaan integritas SQLite Compendium gagal."
                )
            }

            val existingTables = mutableSetOf<String>()
            db.rawQuery(
                "SELECT name FROM sqlite_master WHERE type = 'table'",
                null
            ).use { c ->
                while (c.moveToNext()) {
                    existingTables.add(c.getString(0))
                }
            }
            if (!existingTables.containsAll(CompendiumDatabaseContract.REQUIRED_TABLES)) {
                return CompendiumOpenOutcome.Unavailable(
                    errorCode = CompendiumErrorCode.KNOWLEDGE_DATA_INTEGRITY_FAILED,
                    message = "Struktur 6 tabel wajib Compendium tidak lengkap."
                )
            }

            val rowCount = db.rawQuery(
                "SELECT COUNT(*) FROM ${CompendiumDatabaseContract.TABLE_DATASET_METADATA}",
                null
            ).use { c ->
                if (c.moveToFirst()) c.getInt(0) else 0
            }
            if (rowCount != 1) {
                return CompendiumOpenOutcome.Unavailable(
                    errorCode = CompendiumErrorCode.KNOWLEDGE_DATA_INTEGRITY_FAILED,
                    message = "Tabel kb_dataset_metadata harus berisi tepat 1 baris metadata dataset."
                )
            }

            val dbMeta = readDatasetMetadataRow(db)
                ?: return CompendiumOpenOutcome.Unavailable(
                    errorCode = CompendiumErrorCode.KNOWLEDGE_DATA_INTEGRITY_FAILED,
                    message = "Metadata di dalam database Compendium tidak valid."
                )

            val matches = dbMeta.datasetId == meta.datasetId &&
                dbMeta.datasetVersion == meta.datasetVersion &&
                dbMeta.schemaVersion == meta.schemaVersion &&
                dbMeta.contentHash.equals(meta.contentHash, ignoreCase = true) &&
                dbMeta.releaseStatus.name.equals(meta.releaseStatus, ignoreCase = true)
            if (!matches) {
                return CompendiumOpenOutcome.Unavailable(
                    errorCode = CompendiumErrorCode.KNOWLEDGE_DATA_INTEGRITY_FAILED,
                    message = "Metadata database Compendium tidak cocok dengan manifest asset."
                )
            }
            null
        } catch (_: Exception) {
            CompendiumOpenOutcome.Unavailable(
                errorCode = CompendiumErrorCode.KNOWLEDGE_DATA_INTEGRITY_FAILED,
                message = "Gagal memverifikasi database Compendium lokal."
            )
        }
    }

    private fun readDatasetMetadataRow(db: SQLiteDatabase): KbDatasetMetadata? {
        return db.rawQuery(
            """
            SELECT dataset_id, dataset_version, schema_version, created_at, content_hash, release_status
            FROM ${CompendiumDatabaseContract.TABLE_DATASET_METADATA}
            LIMIT 1
            """.trimIndent(),
            null
        ).use { c ->
            if (!c.moveToFirst()) return null
            val releaseStatus = CompendiumReleaseStatus.fromDb(c.getString(5)) ?: return null
            KbDatasetMetadata(
                datasetId = c.getString(0),
                datasetVersion = c.getString(1),
                schemaVersion = c.getInt(2),
                createdAt = c.getString(3),
                contentHash = c.getString(4).lowercase(),
                releaseStatus = releaseStatus
            )
        }
    }

    private fun needsRestage(
        targetDbFile: File,
        markerFile: File,
        expected: CompendiumAssetMeta
    ): Boolean {
        if (!targetDbFile.isFile || targetDbFile.length() == 0L || !markerFile.isFile) return true
        val marker = runCatching { JSONObject(markerFile.readText(Charsets.UTF_8)) }.getOrNull()
            ?: return true
        return marker.optString("dataset_id", "") != expected.datasetId ||
            marker.optInt("schema_version", -1) != expected.schemaVersion ||
            marker.optString("dataset_version", "") != expected.datasetVersion ||
            !marker.optString("content_hash", "").equals(expected.contentHash, ignoreCase = true) ||
            !marker.optString("db_sha256", "").equals(expected.dbSha256, ignoreCase = true)
    }

    private fun computeFileSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun close() {
        runCatching { openDatabase?.close() }
        openDatabase = null
        openedMetadata = null
        openedFileSizeBytes = 0L
    }
}
