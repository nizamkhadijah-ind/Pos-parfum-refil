package com.sumberbarokah.posparfumrefill.platform.backup

import android.content.Context
import com.sumberbarokah.posparfumrefill.domain.backup.BackupConstants
import com.sumberbarokah.posparfumrefill.domain.backup.BackupMetadata
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * Penyimpanan lokal maksimal 3 generasi backup terenkripsi di `noBackupFilesDir/backups/`.
 * Aturan keras:
 * - Tulis selalu ke berkas `.tmp` lebih dulu.
 * - Verifikasi integritas berkas `.tmp` sebelum dipromosikan menjadi `.posbak`.
 * - Hapus generasi paling lama hanya SETELAH generasi baru sukses terverifikasi.
 * - Bila penulisan/ruang disk gagal, seluruh generasi valid sebelumnya tetap utuh.
 */
class LocalBackupGenerationStore(
    val backupDir: File,
    val stagingDir: File,
    private val crypto: BackupArchiveCrypto,
    private val maxGenerations: Int = BackupConstants.MAX_LOCAL_GENERATIONS
) {
    constructor(
        context: Context,
        crypto: BackupArchiveCrypto = BackupArchiveCrypto(),
        maxGenerations: Int = BackupConstants.MAX_LOCAL_GENERATIONS
    ) : this(
        backupDir = File(context.noBackupFilesDir, BACKUPS_DIR_NAME),
        stagingDir = File(context.noBackupFilesDir, STAGING_DIR_NAME),
        crypto = crypto,
        maxGenerations = maxGenerations
    )

    private val lock = Any()

    fun listValidGenerations(): List<BackupMetadata> = synchronized(lock) {
        ensureDirs()
        val files = backupDir.listFiles { f ->
            f.isFile && f.name.endsWith(".${BackupConstants.ARCHIVE_EXTENSION}")
        }.orEmpty()
        files.mapNotNull { file ->
            try {
                val res = crypto.readMetadataOnly(file.readBytes())
                (res as? DomainResult.Success)?.data
            } catch (_: IOException) {
                null
            }
        }.sortedWith(compareByDescending<BackupMetadata> { it.createdAtEpochMillis }.thenByDescending { it.backupId })
    }

    fun readGenerationBytes(backupId: String): DomainResult<ByteArray> = synchronized(lock) {
        if (!SAFE_BACKUP_ID_REGEX.matches(backupId)) {
            return@synchronized DomainResult.Failure(
                code = ErrorCode.BACKUP_INVALID,
                safeMessage = "Identitas backup tidak valid.",
                retryable = false
            )
        }
        val target = resolveSafeFile(backupDir, "$backupId.${BackupConstants.ARCHIVE_EXTENSION}")
            ?: return@synchronized DomainResult.Failure(
                code = ErrorCode.BACKUP_INVALID,
                safeMessage = "Lokasi berkas backup tidak valid.",
                retryable = false
            )
        if (!target.exists() || !target.isFile) {
            return@synchronized DomainResult.Failure(
                code = ErrorCode.BACKUP_INVALID,
                safeMessage = "Berkas backup yang dipilih tidak ditemukan.",
                retryable = false
            )
        }
        return@synchronized try {
            DomainResult.Success(target.readBytes())
        } catch (_: IOException) {
            DomainResult.Failure(
                code = ErrorCode.BACKUP_INVALID,
                safeMessage = "Gagal membaca berkas backup lokal.",
                retryable = false
            )
        }
    }

    fun writeVerifiedGeneration(
        metadata: BackupMetadata,
        archiveBytes: ByteArray,
        minFreeSpaceBytes: Long = DEFAULT_MIN_FREE_SPACE_BUFFER
    ): DomainResult<BackupMetadata> = synchronized(lock) {
        if (!SAFE_BACKUP_ID_REGEX.matches(metadata.backupId)) {
            return@synchronized DomainResult.Failure(
                code = ErrorCode.BACKUP_INVALID,
                safeMessage = "Identitas backup tidak valid.",
                retryable = false
            )
        }
        if (!ensureDirs()) {
            return@synchronized DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal menyiapkan direktori backup internal.",
                retryable = false
            )
        }

        val requiredSpace = archiveBytes.size.toLong() + minFreeSpaceBytes
        if (backupDir.usableSpace in 1L until requiredSpace) {
            return@synchronized DomainResult.Failure(
                code = ErrorCode.STORAGE_FULL,
                safeMessage = "Ruang penyimpanan tidak mencukupi untuk membuat backup baru. Backup lama tetap aman.",
                retryable = true
            )
        }

        val tempFile = resolveSafeFile(backupDir, "${metadata.backupId}.tmp")
            ?: return@synchronized DomainResult.Failure(
                code = ErrorCode.BACKUP_INVALID,
                safeMessage = "Lokasi berkas sementara backup tidak valid.",
                retryable = false
            )
        val finalFile = resolveSafeFile(backupDir, "${metadata.backupId}.${BackupConstants.ARCHIVE_EXTENSION}")
            ?: return@synchronized DomainResult.Failure(
                code = ErrorCode.BACKUP_INVALID,
                safeMessage = "Lokasi berkas backup tidak valid.",
                retryable = false
            )

        return@synchronized try {
            // 1. Write to temp file and fsync
            FileOutputStream(tempFile).use { fos ->
                fos.write(archiveBytes)
                fos.flush()
                fos.fd.sync()
            }

            // 2. Re-read and verify structure + metadata + payload digest before promotion
            val writtenBytes = tempFile.readBytes()
            val verified = crypto.verifyArchiveStructureAndDigest(
                archiveBytes = writtenBytes,
                expectedBackupId = metadata.backupId,
                expectedPayloadSha256 = metadata.payloadSha256
            )
            if (!verified) {
                SecureFileWiper.wipeAndDelete(tempFile)
                return@synchronized DomainResult.Failure(
                    code = ErrorCode.BACKUP_INVALID,
                    safeMessage = "Verifikasi arsip backup baru gagal. Backup sebelumnya dipertahankan.",
                    retryable = false
                )
            }

            // 3. Atomic promote temp -> final generation file
            if (finalFile.exists() && !finalFile.delete()) {
                SecureFileWiper.wipeAndDelete(tempFile)
                return@synchronized DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Gagal mempromosikan berkas backup baru. Backup sebelumnya dipertahankan.",
                    retryable = false
                )
            }
            if (!tempFile.renameTo(finalFile)) {
                SecureFileWiper.wipeAndDelete(tempFile)
                return@synchronized DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Gagal menyelesaikan penyimpanan generasi backup baru.",
                    retryable = false
                )
            }

            // 4. Only NOW prune oldest generations beyond MAX_LOCAL_GENERATIONS
            pruneOldGenerationsLocked()
            DomainResult.Success(metadata)
        } catch (ex: IOException) {
            SecureFileWiper.wipeAndDelete(tempFile)
            if (BackupIoErrors.isStorageFull(ex)) {
                DomainResult.Failure(
                    code = ErrorCode.STORAGE_FULL,
                    safeMessage = "Ruang penyimpanan penuh saat menulis backup. Backup sebelumnya tetap aman.",
                    retryable = true
                )
            } else {
                DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Gagal menyimpan berkas backup lokal. Backup sebelumnya tetap aman.",
                    retryable = false
                )
            }
        }
    }

    fun newStagingFile(prefix: String, suffix: String = ".db"): File {
        ensureDirs()
        val safePrefix = prefix.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val safeSuffix = if (suffix.startsWith(".")) suffix else ".$suffix"
        return File(stagingDir, "${safePrefix}_${System.nanoTime()}$safeSuffix")
    }

    fun cleanupStaleTempFiles() = synchronized(lock) {
        if (backupDir.exists()) {
            backupDir.listFiles { f -> f.isFile && f.name.endsWith(".tmp") }
                ?.forEach { SecureFileWiper.wipeAndDelete(it) }
        }
        if (stagingDir.exists()) {
            stagingDir.listFiles { f -> f.isFile }
                ?.forEach { SecureFileWiper.wipeAndDelete(it) }
        }
    }

    private fun pruneOldGenerationsLocked() {
        val entries = backupDir.listFiles { f ->
            f.isFile && f.name.endsWith(".${BackupConstants.ARCHIVE_EXTENSION}")
        }.orEmpty()
        if (entries.size <= maxGenerations) return

        val ordered = entries.map { file ->
            val createdAt = try {
                val res = crypto.readMetadataOnly(file.readBytes())
                (res as? DomainResult.Success)?.data?.createdAtEpochMillis ?: file.lastModified()
            } catch (_: IOException) {
                file.lastModified()
            }
            file to createdAt
        }.sortedWith(compareByDescending<Pair<File, Long>> { it.second }.thenByDescending { it.first.name })

        ordered.drop(maxGenerations).forEach { (oldFile, _) ->
            SecureFileWiper.wipeAndDelete(oldFile)
        }
    }

    private fun ensureDirs(): Boolean {
        val backupsOk = backupDir.exists() || backupDir.mkdirs()
        val stagingOk = stagingDir.exists() || stagingDir.mkdirs()
        return backupsOk && stagingOk
    }

    private fun resolveSafeFile(dir: File, childName: String): File? {
        return try {
            val dirCanonical = dir.canonicalFile
            val candidate = File(dirCanonical, childName).canonicalFile
            if (candidate.parentFile == dirCanonical) candidate else null
        } catch (_: IOException) {
            null
        }
    }

    companion object {
        const val BACKUPS_DIR_NAME = "backups"
        const val STAGING_DIR_NAME = "backup_staging"
        private const val DEFAULT_MIN_FREE_SPACE_BUFFER = 512L * 1024L // 512 KB headroom
        private val SAFE_BACKUP_ID_REGEX = Regex("^[a-zA-Z0-9][a-zA-Z0-9_-]{2,80}$")
    }
}
