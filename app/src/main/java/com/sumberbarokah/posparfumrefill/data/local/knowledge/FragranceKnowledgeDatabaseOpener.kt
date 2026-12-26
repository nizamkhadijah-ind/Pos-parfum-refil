package com.sumberbarokah.posparfumrefill.data.local.knowledge

import android.content.Context
import androidx.room.Room
import com.sumberbarokah.posparfumrefill.domain.knowledge.FragranceKnowledgeConstants
import com.sumberbarokah.posparfumrefill.domain.knowledge.KnowledgeAvailabilityStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

data class FragranceKnowledgeAssetMeta(
    val schemaVersion: Int,
    val datasetVersion: String,
    val dbSha256: String,
    val publisher: String,
    val edition: String,
    val itemCount: Int,
    val sourceCount: Int
)

interface KnowledgeAssetSource {
    fun isAvailable(): Boolean
    fun readMetadata(): FragranceKnowledgeAssetMeta?
    fun openDatabaseStream(): InputStream?
}

class AndroidKnowledgeAssetSource(
    private val context: Context,
    private val metaAssetPath: String = FragranceKnowledgeDatabase.ASSET_META_PATH,
    private val dbAssetPath: String = FragranceKnowledgeDatabase.ASSET_DB_PATH
) : KnowledgeAssetSource {

    override fun isAvailable(): Boolean {
        val dir = FragranceKnowledgeDatabase.ASSET_DIRECTORY
        val files = runCatching { context.assets.list(dir)?.toSet() ?: emptySet() }
            .getOrDefault(emptySet())
        return files.contains("fragrance_knowledge.db") &&
            files.contains("fragrance_knowledge_meta.json")
    }

    override fun readMetadata(): FragranceKnowledgeAssetMeta? {
        if (!isAvailable()) return null
        val text = context.assets.open(metaAssetPath).bufferedReader(Charsets.UTF_8).use { it.readText() }
        return parseKnowledgeAssetMetaJson(text)
    }

    override fun openDatabaseStream(): InputStream? {
        if (!isAvailable()) return null
        return context.assets.open(dbAssetPath)
    }
}

fun parseKnowledgeAssetMetaJson(rawJson: String): FragranceKnowledgeAssetMeta {
    val obj = JSONObject(rawJson)
    return FragranceKnowledgeAssetMeta(
        schemaVersion = obj.getInt("schema_version"),
        datasetVersion = obj.getString("dataset_version").trim(),
        dbSha256 = obj.getString("db_sha256").trim().lowercase(),
        publisher = obj.optString("publisher", FragranceKnowledgeConstants.APPROVED_PUBLISHER).trim(),
        edition = obj.optString("edition", FragranceKnowledgeConstants.APPROVED_EDITION_TOKEN).trim(),
        itemCount = obj.optInt("item_count", 0),
        sourceCount = obj.optInt("source_count", 0)
    )
}

sealed interface KnowledgeOpenOutcome {
    data class Ready(
        val database: FragranceKnowledgeDatabase,
        val datasetVersion: String,
        val dbFileSizeBytes: Long
    ) : KnowledgeOpenOutcome

    data class Unavailable(
        val availability: KnowledgeAvailabilityStatus,
        val message: String,
        val datasetVersion: String? = null
    ) : KnowledgeOpenOutcome
}

/**
 * Pembuka lazy & read-only untuk `fragrance_knowledge.db`.
 * - Tidak dipanggil saat startup POS.
 * - Staging dilakukan ke direktori database terpisah hanya ketika asset legal tersedia atau versinya berubah.
 * - Memeriksa SHA-256 asset dan mencocokkan `dataset_version` terhadap isi tabel sumber.
 */
class FragranceKnowledgeDatabaseOpener(
    private val context: Context,
    private val assetSource: KnowledgeAssetSource = AndroidKnowledgeAssetSource(context),
    private val targetDbName: String = FragranceKnowledgeDatabase.DATABASE_NAME
) {
    private val appContext = context.applicationContext
    private val openMutex = Mutex()

    @Volatile
    private var openDatabase: FragranceKnowledgeDatabase? = null

    @Volatile
    private var openedDatasetVersion: String? = null

    @Volatile
    private var openedFileSizeBytes: Long = 0L

    suspend fun openIfAvailable(): KnowledgeOpenOutcome {
        val existingDb = openDatabase
        val existingVersion = openedDatasetVersion
        if (existingDb != null && existingVersion != null && existingDb.isOpen) {
            return KnowledgeOpenOutcome.Ready(
                database = existingDb,
                datasetVersion = existingVersion,
                dbFileSizeBytes = openedFileSizeBytes
            )
        }

        return openMutex.withLock {
            val rechecked = openDatabase
            val recheckedVersion = openedDatasetVersion
            if (rechecked != null && recheckedVersion != null && rechecked.isOpen) {
                return@withLock KnowledgeOpenOutcome.Ready(
                    database = rechecked,
                    datasetVersion = recheckedVersion,
                    dbFileSizeBytes = openedFileSizeBytes
                )
            }

            withContext(Dispatchers.IO) {
                if (!assetSource.isAvailable()) {
                    return@withContext KnowledgeOpenOutcome.Unavailable(
                        availability = KnowledgeAvailabilityStatus.ASSET_NOT_BUNDLED,
                        message = "Dataset IFF 14th Edition belum dibundel pada asset rilis (menunggu dataset terkurasi dan bukti hak distribusi)."
                    )
                }

                val meta = try {
                    assetSource.readMetadata()
                } catch (_: Exception) {
                    return@withContext KnowledgeOpenOutcome.Unavailable(
                        availability = KnowledgeAvailabilityStatus.ASSET_CORRUPT,
                        message = "Metadata asset knowledge fragrance tidak valid atau rusak."
                    )
                } ?: return@withContext KnowledgeOpenOutcome.Unavailable(
                    availability = KnowledgeAvailabilityStatus.ASSET_NOT_BUNDLED,
                    message = "Metadata asset knowledge fragrance tidak ditemukan."
                )

                if (meta.schemaVersion != 1 || meta.datasetVersion.isBlank() || meta.dbSha256.length != 64) {
                    return@withContext KnowledgeOpenOutcome.Unavailable(
                        availability = KnowledgeAvailabilityStatus.DATASET_VERSION_MISMATCH,
                        message = "Metadata versi asset knowledge tidak kompatibel dengan skema aplikasi.",
                        datasetVersion = meta.datasetVersion.ifBlank { null }
                    )
                }

                if (!meta.publisher.equals(FragranceKnowledgeConstants.APPROVED_PUBLISHER, ignoreCase = true) ||
                    !meta.edition.contains(FragranceKnowledgeConstants.APPROVED_EDITION_TOKEN, ignoreCase = true)
                ) {
                    return@withContext KnowledgeOpenOutcome.Unavailable(
                        availability = KnowledgeAvailabilityStatus.ASSET_CORRUPT,
                        message = "Sumber knowledge tidak sesuai ketentuan sumber utama IFF 14th Edition.",
                        datasetVersion = meta.datasetVersion
                    )
                }

                val targetDbFile = appContext.getDatabasePath(targetDbName)
                targetDbFile.parentFile?.mkdirs()
                val markerFile = File(targetDbFile.parentFile, "$targetDbName.meta.json")

                val needsStage = needsRestage(targetDbFile, markerFile, meta)
                if (needsStage) {
                    val tempFile = File(targetDbFile.parentFile, "$targetDbName.staging.tmp")
                    val digest = MessageDigest.getInstance("SHA-256")
                    val copiedOk = try {
                        val stream = assetSource.openDatabaseStream() ?: return@withContext KnowledgeOpenOutcome.Unavailable(
                            availability = KnowledgeAvailabilityStatus.ASSET_NOT_BUNDLED,
                            message = "File asset database knowledge tidak ditemukan."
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
                            return@withContext KnowledgeOpenOutcome.Unavailable(
                                availability = KnowledgeAvailabilityStatus.ASSET_CORRUPT,
                                message = "Checksum SHA-256 database knowledge tidak cocok.",
                                datasetVersion = meta.datasetVersion
                            )
                        }
                        File(targetDbFile.parentFile, "$targetDbName-wal").delete()
                        File(targetDbFile.parentFile, "$targetDbName-shm").delete()
                        File(targetDbFile.parentFile, "$targetDbName-journal").delete()
                        if (targetDbFile.exists() && !targetDbFile.delete()) {
                            tempFile.delete()
                            return@withContext KnowledgeOpenOutcome.Unavailable(
                                availability = KnowledgeAvailabilityStatus.ASSET_CORRUPT,
                                message = "Gagal mengganti file staging database knowledge versi sebelumnya.",
                                datasetVersion = meta.datasetVersion
                            )
                        }
                        if (!tempFile.renameTo(targetDbFile)) {
                            tempFile.delete()
                            return@withContext KnowledgeOpenOutcome.Unavailable(
                                availability = KnowledgeAvailabilityStatus.ASSET_CORRUPT,
                                message = "Gagal memindahkan file staging database knowledge.",
                                datasetVersion = meta.datasetVersion
                            )
                        }
                        markerFile.writeText(
                            JSONObject()
                                .put("schema_version", meta.schemaVersion)
                                .put("dataset_version", meta.datasetVersion)
                                .put("db_sha256", meta.dbSha256)
                                .toString(),
                            Charsets.UTF_8
                        )
                        true
                    } catch (_: Exception) {
                        tempFile.delete()
                        false
                    }
                    if (!copiedOk) {
                        return@withContext KnowledgeOpenOutcome.Unavailable(
                            availability = KnowledgeAvailabilityStatus.ASSET_CORRUPT,
                            message = "Gagal menyiapkan database knowledge lokal dari asset.",
                            datasetVersion = meta.datasetVersion
                        )
                    }
                }

                val db = try {
                    Room.databaseBuilder(
                        appContext,
                        FragranceKnowledgeDatabase::class.java,
                        targetDbName
                    )
                        .addCallback(FragranceKnowledgeDatabase.createReadOnlyCallback())
                        .build()
                } catch (_: Exception) {
                    return@withContext KnowledgeOpenOutcome.Unavailable(
                        availability = KnowledgeAvailabilityStatus.ASSET_CORRUPT,
                        message = "Gagal membuka database knowledge read-only.",
                        datasetVersion = meta.datasetVersion
                    )
                }

                val versionsInDb = try {
                    db.fragranceKnowledgeDao().listDatasetVersions()
                } catch (_: Exception) {
                    db.close()
                    return@withContext KnowledgeOpenOutcome.Unavailable(
                        availability = KnowledgeAvailabilityStatus.ASSET_CORRUPT,
                        message = "Skema atau isi database knowledge rusak.",
                        datasetVersion = meta.datasetVersion
                    )
                }

                val versionMatches = versionsInDb.isNotEmpty() &&
                    versionsInDb.all { it.trim() == meta.datasetVersion }
                if (!versionMatches) {
                    db.close()
                    return@withContext KnowledgeOpenOutcome.Unavailable(
                        availability = KnowledgeAvailabilityStatus.DATASET_VERSION_MISMATCH,
                        message = "Versi dataset di database (${versionsInDb.joinToString()}) tidak sesuai metadata (${meta.datasetVersion}).",
                        datasetVersion = meta.datasetVersion
                    )
                }

                openDatabase = db
                openedDatasetVersion = meta.datasetVersion
                openedFileSizeBytes = targetDbFile.length()
                KnowledgeOpenOutcome.Ready(
                    database = db,
                    datasetVersion = meta.datasetVersion,
                    dbFileSizeBytes = targetDbFile.length()
                )
            }
        }
    }

    private fun needsRestage(
        targetDbFile: File,
        markerFile: File,
        expected: FragranceKnowledgeAssetMeta
    ): Boolean {
        if (!targetDbFile.isFile || targetDbFile.length() == 0L || !markerFile.isFile) {
            return true
        }
        val marker = runCatching { JSONObject(markerFile.readText(Charsets.UTF_8)) }.getOrNull()
            ?: return true
        val installedSchema = marker.optInt("schema_version", -1)
        val installedDataset = marker.optString("dataset_version", "")
        val installedSha = marker.optString("db_sha256", "")
        return installedSchema != expected.schemaVersion ||
            installedDataset != expected.datasetVersion ||
            !installedSha.equals(expected.dbSha256, ignoreCase = true)
    }

    fun close() {
        openDatabase?.close()
        openDatabase = null
        openedDatasetVersion = null
        openedFileSizeBytes = 0L
    }
}
