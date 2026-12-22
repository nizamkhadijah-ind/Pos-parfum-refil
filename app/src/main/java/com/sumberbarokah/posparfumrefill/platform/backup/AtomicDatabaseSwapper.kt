package com.sumberbarokah.posparfumrefill.platform.backup

import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.migration.DatabaseMigrations
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException

/**
 * Pengganti berkas database aktif secara aman (close -> cadangkan `.pre_restore_bak` + sidecars ->
 * pindahkan berkas staging -> reopen -> smoke check -> commitAction pasca-swap -> hapus backup lama).
 * Jika langkah mana pun (termasuk penulisan metadata/audit pasca-swap) gagal, database aktif sebelumnya
 * dikembalikan utuh (rollback) tanpa menghapus backup lama.
 */
class AtomicDatabaseSwapper {
    fun swapAndReopen(
        activeDbFile: File,
        preparedStagingFile: File,
        closeActiveDb: () -> Unit,
        reopenActiveDb: () -> DomainResult<PosParfumDatabase>,
        commitAction: (PosParfumDatabase) -> DomainResult<Unit> = { DomainResult.Success(Unit) }
    ): DomainResult<PosParfumDatabase> {
        if (!preparedStagingFile.exists() || preparedStagingFile.length() <= 0L) {
            return DomainResult.Failure(
                code = ErrorCode.RESTORE_VALIDATION_FAILED,
                safeMessage = "Berkas database staging hasil validasi tidak tersedia.",
                retryable = false
            )
        }

        val walFile = File("${activeDbFile.path}-wal")
        val shmFile = File("${activeDbFile.path}-shm")
        val backupMain = File("${activeDbFile.path}.pre_restore_bak")
        val backupWal = File("${activeDbFile.path}-wal.pre_restore_bak")
        val backupShm = File("${activeDbFile.path}-shm.pre_restore_bak")

        var activeClosed = false
        var swappedIn = false
        return try {
            closeActiveDb()
            activeClosed = true

            // Preserve previous active DB and WAL/SHM sidecars before swap
            cleanIfExists(backupMain)
            cleanIfExists(backupWal)
            cleanIfExists(backupShm)

            if (activeDbFile.exists() && !moveFile(activeDbFile, backupMain)) {
                val restored = tryReopenSilently(reopenActiveDb)
                return DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Gagal mengamankan database aktif sebelum swap. Database lama tetap aktif.",
                    retryable = false
                )
            }
            if (walFile.exists()) {
                if (!moveFile(walFile, backupWal)) {
                    rollbackFiles(activeDbFile, walFile, shmFile, backupMain, backupWal, backupShm)
                    tryReopenSilently(reopenActiveDb)
                    return DomainResult.Failure(
                        code = ErrorCode.DATABASE_WRITE_FAILED,
                        safeMessage = "Gagal mengamankan sidecar WAL sebelum swap. Database lama dikembalikan utuh.",
                        retryable = false
                    )
                }
            }
            if (shmFile.exists()) {
                if (!moveFile(shmFile, backupShm)) {
                    rollbackFiles(activeDbFile, walFile, shmFile, backupMain, backupWal, backupShm)
                    tryReopenSilently(reopenActiveDb)
                    return DomainResult.Failure(
                        code = ErrorCode.DATABASE_WRITE_FAILED,
                        safeMessage = "Gagal mengamankan sidecar SHM sebelum swap. Database lama dikembalikan utuh.",
                        retryable = false
                    )
                }
            }

            // Promote prepared staging DB into active path
            activeDbFile.parentFile?.mkdirs()
            if (!moveFile(preparedStagingFile, activeDbFile)) {
                rollbackFiles(activeDbFile, walFile, shmFile, backupMain, backupWal, backupShm)
                tryReopenSilently(reopenActiveDb)
                return DomainResult.Failure(
                    code = ErrorCode.RESTORE_VALIDATION_FAILED,
                    safeMessage = "Gagal memindahkan database staging ke lokasi aktif. Database lama dikembalikan utuh.",
                    retryable = false
                )
            }
            swappedIn = true

            // Reopen & verify readability smoke check
            val reopenResult = reopenActiveDb()
            if (reopenResult is DomainResult.Failure) {
                rollbackFiles(activeDbFile, walFile, shmFile, backupMain, backupWal, backupShm)
                tryReopenSilently(reopenActiveDb)
                return DomainResult.Failure(
                    code = ErrorCode.RESTORE_VALIDATION_FAILED,
                    safeMessage = "Database hasil pemulihan gagal dibuka ulang. Database lama dikembalikan utuh.",
                    retryable = false
                )
            }
            val newDb = (reopenResult as DomainResult.Success).data
            val readable = verifyPostRestoreReadability(newDb)
            if (!readable) {
                try {
                    newDb.close()
                } catch (_: Throwable) {
                }
                rollbackFiles(activeDbFile, walFile, shmFile, backupMain, backupWal, backupShm)
                tryReopenSilently(reopenActiveDb)
                return DomainResult.Failure(
                    code = ErrorCode.RESTORE_VALIDATION_FAILED,
                    safeMessage = "Pemeriksaan baca pasca-pemulihan gagal. Database lama dikembalikan utuh.",
                    retryable = false
                )
            }

            // Execute mandatory post-swap actions (metadata & audit log insertion) BEFORE committing (deleting backup)
            val commitRes = commitAction(newDb)
            if (commitRes is DomainResult.Failure) {
                try {
                    newDb.close()
                } catch (_: Throwable) {
                }
                rollbackFiles(activeDbFile, walFile, shmFile, backupMain, backupWal, backupShm)
                tryReopenSilently(reopenActiveDb)
                return commitRes
            }

            // Success — clean up temporary rollback copies only after fully committed
            SecureFileWiper.wipeAndDelete(backupMain)
            SecureFileWiper.wipeAndDelete(backupWal)
            SecureFileWiper.wipeAndDelete(backupShm)
            DomainResult.Success(newDb)
        } catch (ex: Exception) {
            if (swappedIn || activeClosed) {
                rollbackFiles(activeDbFile, walFile, shmFile, backupMain, backupWal, backupShm)
                tryReopenSilently(reopenActiveDb)
            }
            if (BackupIoErrors.isStorageFull(ex)) {
                DomainResult.Failure(
                    code = ErrorCode.STORAGE_FULL,
                    safeMessage = "Ruang penyimpanan penuh saat memulihkan database. Database lama dikembalikan utuh.",
                    retryable = true
                )
            } else {
                DomainResult.Failure(
                    code = ErrorCode.RESTORE_VALIDATION_FAILED,
                    safeMessage = "Terjadi kegagalan saat mengganti database aktif. Database lama dikembalikan utuh.",
                    retryable = false
                )
            }
        }
    }

    private fun verifyPostRestoreReadability(db: PosParfumDatabase): Boolean {
        return try {
            val readable = db.openHelper.readableDatabase
            val hasSchema = readable.query(
                "SELECT `value` FROM `app_metadata` WHERE `key` = ? LIMIT 1",
                arrayOf(DatabaseMigrations.METADATA_KEY_SCHEMA_VERSION)
            ).use { cursor -> cursor.moveToFirst() && !cursor.getString(0).isNullOrBlank() }
            val hasTenant = readable.query("SELECT `id` FROM `tenant` LIMIT 1").use { cursor ->
                cursor.moveToFirst() && !cursor.getString(0).isNullOrBlank()
            }
            hasSchema && hasTenant
        } catch (_: Exception) {
            false
        }
    }

    private fun rollbackFiles(
        activeDbFile: File,
        walFile: File,
        shmFile: File,
        backupMain: File,
        backupWal: File,
        backupShm: File
    ) {
        try {
            if (backupMain.exists()) {
                cleanIfExists(activeDbFile)
                cleanIfExists(walFile)
                cleanIfExists(shmFile)
                if (moveFile(backupMain, activeDbFile)) {
                    if (backupWal.exists()) moveFile(backupWal, walFile)
                    if (backupShm.exists()) moveFile(backupShm, shmFile)
                }
            }
        } catch (_: Throwable) {
            // Best-effort rollback; preserve backup files if rename fails.
        }
    }

    private fun moveFile(src: File, dst: File): Boolean {
        if (src.renameTo(dst)) return true
        return try {
            FileInputStream(src).use { input ->
                FileOutputStream(dst).use { output ->
                    input.copyTo(output)
                    output.flush()
                    output.fd.sync()
                }
            }
            SecureFileWiper.wipeAndDelete(src)
            true
        } catch (_: IOException) {
            dst.delete()
            false
        }
    }

    private fun cleanIfExists(file: File) {
        if (file.exists()) {
            file.delete()
        }
    }

    private fun tryReopenSilently(reopenActiveDb: () -> DomainResult<PosParfumDatabase>): PosParfumDatabase? {
        return try {
            (reopenActiveDb() as? DomainResult.Success)?.data
        } catch (_: Throwable) {
            null
        }
    }
}
