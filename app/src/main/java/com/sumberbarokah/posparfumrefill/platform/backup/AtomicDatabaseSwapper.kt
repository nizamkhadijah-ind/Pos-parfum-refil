package com.sumberbarokah.posparfumrefill.platform.backup

import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.migration.DatabaseMigrations
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException

sealed interface RollbackOutcome {
    data object NotRequired : RollbackOutcome

    data class SucceededAndVerified(
        val reopenedOldDb: PosParfumDatabase
    ) : RollbackOutcome

    data class Failed(
        val stage: String,
        val reason: String,
        val preservedBackupFiles: List<File>,
        val storageFull: Boolean = false
    ) : RollbackOutcome
}

sealed interface AtomicSwapResult {
    data class Success(
        val database: PosParfumDatabase
    ) : AtomicSwapResult

    data class Failure(
        val failure: DomainResult.Failure,
        val rollbackOutcome: RollbackOutcome
    ) : AtomicSwapResult
}

internal interface SwapFileOperations {
    fun exists(file: File): Boolean
    fun length(file: File): Long
    fun ensureParentDir(file: File): DomainResult<Unit>
    fun deleteRequired(file: File): DomainResult<Unit>
    fun movePreservingIntegrity(src: File, dst: File): DomainResult<Unit>
    fun copyPreservingSource(src: File, dst: File): DomainResult<Unit>
    fun wipeAndDeleteChecked(file: File): DomainResult<Unit>
}

internal object DefaultSwapFileOperations : SwapFileOperations {
    private const val MAX_WIPE_BYTES = 128L * 1024L * 1024L

    override fun exists(file: File): Boolean = file.exists()

    override fun length(file: File): Long = file.length()

    override fun ensureParentDir(file: File): DomainResult<Unit> {
        val parent = file.parentFile ?: return DomainResult.Success(Unit)
        if (parent.exists()) {
            return if (parent.isDirectory) {
                DomainResult.Success(Unit)
            } else {
                DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Path induk bukan direktori: ${parent.name}",
                    retryable = false
                )
            }
        }
        return if (parent.mkdirs() || parent.isDirectory) {
            DomainResult.Success(Unit)
        } else {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal menyiapkan direktori tujuan: ${parent.name}",
                retryable = false
            )
        }
    }

    override fun deleteRequired(file: File): DomainResult<Unit> {
        if (!file.exists()) return DomainResult.Success(Unit)
        if (file.isDirectory) {
            return DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Target penghapusan adalah direktori: ${file.name}",
                retryable = false
            )
        }
        val deleted = file.delete()
        return if (deleted || !file.exists()) {
            DomainResult.Success(Unit)
        } else {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal menghapus berkas ${file.name}.",
                retryable = false
            )
        }
    }

    override fun movePreservingIntegrity(src: File, dst: File): DomainResult<Unit> {
        if (!src.exists()) {
            return DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Berkas sumber tidak ditemukan: ${src.name}",
                retryable = false
            )
        }
        val parentRes = ensureParentDir(dst)
        if (parentRes is DomainResult.Failure) return parentRes
        val cleanDst = deleteRequired(dst)
        if (cleanDst is DomainResult.Failure) return cleanDst

        if (src.renameTo(dst)) {
            return DomainResult.Success(Unit)
        }

        val copyRes = copyPreservingSource(src, dst)
        if (copyRes is DomainResult.Failure) return copyRes

        val removeSrc = wipeAndDeleteChecked(src)
        if (removeSrc is DomainResult.Failure) {
            dst.delete()
            return removeSrc
        }
        return DomainResult.Success(Unit)
    }

    override fun copyPreservingSource(src: File, dst: File): DomainResult<Unit> {
        if (!src.exists() || !src.isFile) {
            return DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Berkas sumber cadangan tidak tersedia: ${src.name}",
                retryable = false
            )
        }
        val parentRes = ensureParentDir(dst)
        if (parentRes is DomainResult.Failure) return parentRes
        val cleanDst = deleteRequired(dst)
        if (cleanDst is DomainResult.Failure) return cleanDst

        val expectedLen = src.length()
        return try {
            FileInputStream(src).use { input ->
                FileOutputStream(dst).use { output ->
                    input.copyTo(output)
                    output.flush()
                    output.fd.sync()
                }
            }
            if (!dst.exists() || dst.length() != expectedLen) {
                dst.delete()
                return DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Salinan berkas ${dst.name} tidak lengkap.",
                    retryable = false
                )
            }
            DomainResult.Success(Unit)
        } catch (ex: IOException) {
            dst.delete()
            val isFull = BackupIoErrors.isStorageFull(ex)
            DomainResult.Failure(
                code = if (isFull) ErrorCode.STORAGE_FULL else ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = if (isFull) {
                    "Ruang penyimpanan penuh saat menyalin ${src.name}."
                } else {
                    "Gagal menyalin berkas ${src.name} ke ${dst.name}."
                },
                retryable = isFull
            )
        }
    }

    override fun wipeAndDeleteChecked(file: File): DomainResult<Unit> {
        if (!file.exists()) return DomainResult.Success(Unit)
        if (file.isDirectory) {
            return DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Target wipe adalah direktori: ${file.name}",
                retryable = false
            )
        }
        var wipeEx: IOException? = null
        try {
            val len = file.length()
            if (len in 1L..MAX_WIPE_BYTES) {
                val zeros = ByteArray(minOf(len, 64 * 1024L).toInt())
                FileOutputStream(file).use { fos ->
                    var remaining = len
                    while (remaining > 0L) {
                        val chunk = minOf(remaining, zeros.size.toLong()).toInt()
                        fos.write(zeros, 0, chunk)
                        remaining -= chunk
                    }
                    fos.flush()
                }
            }
        } catch (ex: IOException) {
            wipeEx = ex
        }
        val deleted = file.delete()
        return if (deleted || !file.exists()) {
            DomainResult.Success(Unit)
        } else {
            val isFull = wipeEx?.let { BackupIoErrors.isStorageFull(it) } == true
            DomainResult.Failure(
                code = if (isFull) ErrorCode.STORAGE_FULL else ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal menghapus berkas ${file.name}.",
                retryable = isFull
            )
        }
    }
}

/**
 * Pengganti berkas database aktif secara aman:
 * close -> cadangkan `.pre_restore_bak` + sidecars -> pindahkan berkas staging ->
 * reopen -> smoke check -> commitAction pasca-swap -> hapus backup lama.
 *
 * Jaminan keamanan rollback:
 * - Setiap operasi berkas diperiksa hasilnya; tidak ada hasil/pengecualian keselamatan yang diabaikan.
 * - Rollback menyalin balik main DB dan WAL/SHM dengan tetap mempertahankan `.pre_restore_bak`,
 *   membuka ulang DB lama, lalu memverifikasi keterbacaan DB lama sebelum membersihkan `.pre_restore_bak`.
 * - Jika rollback atau verifikasi DB lama gagal, `.pre_restore_bak` tetap dipertahankan dan status
 *   kegagalan kritis eksplisit dikembalikan.
 */
class AtomicDatabaseSwapper internal constructor(
    private val fileOps: SwapFileOperations,
    private val readabilityVerifier: (PosParfumDatabase) -> Boolean
) {
    constructor() : this(
        fileOps = DefaultSwapFileOperations,
        readabilityVerifier = ::defaultVerifyPostRestoreReadability
    )

    fun swapAndReopen(
        activeDbFile: File,
        preparedStagingFile: File,
        closeActiveDb: () -> Unit,
        reopenActiveDb: () -> DomainResult<PosParfumDatabase>,
        commitAction: (PosParfumDatabase) -> DomainResult<Unit> = { DomainResult.Success(Unit) }
    ): AtomicSwapResult {
        if (!fileOps.exists(preparedStagingFile) || fileOps.length(preparedStagingFile) <= 0L) {
            return AtomicSwapResult.Failure(
                failure = DomainResult.Failure(
                    code = ErrorCode.RESTORE_VALIDATION_FAILED,
                    safeMessage = "Berkas database staging hasil validasi tidak tersedia.",
                    retryable = false
                ),
                rollbackOutcome = RollbackOutcome.NotRequired
            )
        }

        val walFile = File("${activeDbFile.path}-wal")
        val shmFile = File("${activeDbFile.path}-shm")
        val backupMain = File("${activeDbFile.path}.pre_restore_bak")
        val backupWal = File("${activeDbFile.path}-wal.pre_restore_bak")
        val backupShm = File("${activeDbFile.path}-shm.pre_restore_bak")

        var activeClosed = false
        var hadActiveDb = false
        var mainMovedToBackup = false
        var walExistedBeforeSwap = false
        var walMovedToBackup = false
        var shmExistedBeforeSwap = false
        var shmMovedToBackup = false
        var swappedIn = false
        var newDbToClose: PosParfumDatabase? = null

        fun rollbackNow(): RollbackOutcome = performRollbackAndVerify(
            activeDbFile = activeDbFile,
            walFile = walFile,
            shmFile = shmFile,
            backupMain = backupMain,
            backupWal = backupWal,
            backupShm = backupShm,
            hadActiveDb = hadActiveDb,
            mainMovedToBackup = mainMovedToBackup,
            walExistedBeforeSwap = walExistedBeforeSwap,
            walMovedToBackup = walMovedToBackup,
            shmExistedBeforeSwap = shmExistedBeforeSwap,
            shmMovedToBackup = shmMovedToBackup,
            swappedIn = swappedIn,
            reopenActiveDb = reopenActiveDb
        )

        return try {
            closeActiveDb()
            activeClosed = true

            hadActiveDb = fileOps.exists(activeDbFile)
            walExistedBeforeSwap = fileOps.exists(walFile)
            shmExistedBeforeSwap = fileOps.exists(shmFile)

            // Clean stale rescue backup files before taking fresh pre-swap snapshot
            for (staleBackup in listOf(backupMain, backupWal, backupShm)) {
                val delStale = fileOps.deleteRequired(staleBackup)
                if (delStale is DomainResult.Failure) {
                    val rb = rollbackNow()
                    return buildFailureResult(
                        primaryCode = delStale.code,
                        rolledBackMessage = "Gagal membersihkan sisa cadangan pra-restore (${staleBackup.name}). Database lama tetap aktif.",
                        criticalPrefix = "Gagal membersihkan sisa cadangan pra-restore (${staleBackup.name})",
                        retryable = delStale.retryable,
                        rollbackOutcome = rb
                    )
                }
            }

            if (hadActiveDb) {
                val moveMain = fileOps.movePreservingIntegrity(activeDbFile, backupMain)
                if (moveMain is DomainResult.Failure) {
                    val rb = rollbackNow()
                    return buildFailureResult(
                        primaryCode = moveMain.code,
                        rolledBackMessage = "Gagal mengamankan database aktif sebelum swap. Database lama tetap aktif dan terverifikasi.",
                        criticalPrefix = "Gagal mengamankan database aktif sebelum swap",
                        retryable = moveMain.retryable,
                        rollbackOutcome = rb
                    )
                }
                mainMovedToBackup = true
            }

            if (walExistedBeforeSwap) {
                val moveWal = fileOps.movePreservingIntegrity(walFile, backupWal)
                if (moveWal is DomainResult.Failure) {
                    val rb = rollbackNow()
                    return buildFailureResult(
                        primaryCode = moveWal.code,
                        rolledBackMessage = "Gagal mengamankan sidecar WAL sebelum swap. Database lama dikembalikan utuh dan terverifikasi.",
                        criticalPrefix = "Gagal mengamankan sidecar WAL sebelum swap",
                        retryable = moveWal.retryable,
                        rollbackOutcome = rb
                    )
                }
                walMovedToBackup = true
            }

            if (shmExistedBeforeSwap) {
                val moveShm = fileOps.movePreservingIntegrity(shmFile, backupShm)
                if (moveShm is DomainResult.Failure) {
                    val rb = rollbackNow()
                    return buildFailureResult(
                        primaryCode = moveShm.code,
                        rolledBackMessage = "Gagal mengamankan sidecar SHM sebelum swap. Database lama dikembalikan utuh dan terverifikasi.",
                        criticalPrefix = "Gagal mengamankan sidecar SHM sebelum swap",
                        retryable = moveShm.retryable,
                        rollbackOutcome = rb
                    )
                }
                shmMovedToBackup = true
            }

            // Promote prepared staging DB into active path
            val parentRes = fileOps.ensureParentDir(activeDbFile)
            if (parentRes is DomainResult.Failure) {
                val rb = rollbackNow()
                return buildFailureResult(
                    primaryCode = parentRes.code,
                    rolledBackMessage = "Gagal menyiapkan direktori database aktif. Database lama dikembalikan utuh dan terverifikasi.",
                    criticalPrefix = "Gagal menyiapkan direktori database aktif",
                    retryable = parentRes.retryable,
                    rollbackOutcome = rb
                )
            }

            val promoteRes = fileOps.movePreservingIntegrity(preparedStagingFile, activeDbFile)
            if (promoteRes is DomainResult.Failure) {
                val rb = rollbackNow()
                return buildFailureResult(
                    primaryCode = if (promoteRes.code == ErrorCode.STORAGE_FULL) {
                        ErrorCode.STORAGE_FULL
                    } else {
                        ErrorCode.RESTORE_VALIDATION_FAILED
                    },
                    rolledBackMessage = "Gagal memindahkan database staging ke lokasi aktif. Database lama dikembalikan utuh dan terverifikasi.",
                    criticalPrefix = "Gagal memindahkan database staging ke lokasi aktif",
                    retryable = promoteRes.retryable,
                    rollbackOutcome = rb
                )
            }
            swappedIn = true

            // Reopen & verify readability smoke check
            val reopenResult = reopenActiveDb()
            if (reopenResult is DomainResult.Failure) {
                val rb = rollbackNow()
                return buildFailureResult(
                    primaryCode = ErrorCode.RESTORE_VALIDATION_FAILED,
                    rolledBackMessage = "Database hasil pemulihan gagal dibuka ulang. Database lama dikembalikan utuh dan terverifikasi.",
                    criticalPrefix = "Database hasil pemulihan gagal dibuka ulang",
                    retryable = false,
                    rollbackOutcome = rb
                )
            }

            val newDb = (reopenResult as DomainResult.Success).data
            newDbToClose = newDb
            val readable = readabilityVerifier(newDb)
            if (!readable) {
                closeHandleSafely(newDb)
                newDbToClose = null
                val rb = rollbackNow()
                return buildFailureResult(
                    primaryCode = ErrorCode.RESTORE_VALIDATION_FAILED,
                    rolledBackMessage = "Pemeriksaan baca pasca-pemulihan gagal. Database lama dikembalikan utuh dan terverifikasi.",
                    criticalPrefix = "Pemeriksaan baca pasca-pemulihan gagal",
                    retryable = false,
                    rollbackOutcome = rb
                )
            }

            // Execute mandatory post-swap actions (metadata & audit log) BEFORE deleting rescue backup files
            val commitRes = commitAction(newDb)
            if (commitRes is DomainResult.Failure) {
                closeHandleSafely(newDb)
                newDbToClose = null
                val rb = rollbackNow()
                return when (rb) {
                    is RollbackOutcome.SucceededAndVerified -> AtomicSwapResult.Failure(
                        failure = commitRes,
                        rollbackOutcome = rb
                    )
                    is RollbackOutcome.Failed,
                    is RollbackOutcome.NotRequired -> buildFailureResult(
                        primaryCode = commitRes.code,
                        rolledBackMessage = commitRes.safeMessage,
                        criticalPrefix = "Gagal menulis metadata/audit pasca-pemulihan",
                        retryable = false,
                        rollbackOutcome = rb
                    )
                }
            }

            // Only AFTER new DB opened, smoke check passed, and metadata + audit committed: clean up old DB backups
            newDbToClose = null
            cleanupRescueBackups(backupMain, backupWal, backupShm)
            AtomicSwapResult.Success(newDb)
        } catch (ex: Exception) {
            closeHandleSafely(newDbToClose)
            newDbToClose = null
            val rb = if (swappedIn || activeClosed) {
                rollbackNow()
            } else {
                RollbackOutcome.NotRequired
            }
            val storageFull = BackupIoErrors.isStorageFull(ex) ||
                (rb is RollbackOutcome.Failed && rb.storageFull)
            buildFailureResult(
                primaryCode = if (storageFull) ErrorCode.STORAGE_FULL else ErrorCode.RESTORE_VALIDATION_FAILED,
                rolledBackMessage = if (storageFull) {
                    "Ruang penyimpanan penuh saat memulihkan database. Database lama dikembalikan utuh dan terverifikasi."
                } else {
                    "Terjadi kegagalan saat mengganti database aktif. Database lama dikembalikan utuh dan terverifikasi."
                },
                criticalPrefix = if (storageFull) {
                    "Ruang penyimpanan penuh saat memulihkan database"
                } else {
                    "Terjadi kegagalan saat mengganti database aktif"
                },
                retryable = storageFull,
                rollbackOutcome = rb
            )
        }
    }

    private fun performRollbackAndVerify(
        activeDbFile: File,
        walFile: File,
        shmFile: File,
        backupMain: File,
        backupWal: File,
        backupShm: File,
        hadActiveDb: Boolean,
        mainMovedToBackup: Boolean,
        walExistedBeforeSwap: Boolean,
        walMovedToBackup: Boolean,
        shmExistedBeforeSwap: Boolean,
        shmMovedToBackup: Boolean,
        swappedIn: Boolean,
        reopenActiveDb: () -> DomainResult<PosParfumDatabase>
    ): RollbackOutcome {
        fun existingRescueBackups(): List<File> =
            listOf(backupMain, backupWal, backupShm).filter { fileOps.exists(it) }

        return try {
            if (hadActiveDb) {
                if (mainMovedToBackup) {
                    if (!fileOps.exists(backupMain)) {
                        return RollbackOutcome.Failed(
                            stage = "ROLLBACK_MISSING_BACKUP_MAIN",
                            reason = "Berkas cadangan database lama tidak ditemukan saat rollback.",
                            preservedBackupFiles = existingRescueBackups()
                        )
                    }
                    val delActive = fileOps.deleteRequired(activeDbFile)
                    if (delActive is DomainResult.Failure) {
                        return RollbackOutcome.Failed(
                            stage = "ROLLBACK_DELETE_FAILED_ACTIVE_MAIN",
                            reason = delActive.safeMessage,
                            preservedBackupFiles = existingRescueBackups(),
                            storageFull = delActive.code == ErrorCode.STORAGE_FULL
                        )
                    }
                    val restoreMain = fileOps.copyPreservingSource(backupMain, activeDbFile)
                    if (restoreMain is DomainResult.Failure) {
                        return RollbackOutcome.Failed(
                            stage = "ROLLBACK_RESTORE_MAIN",
                            reason = restoreMain.safeMessage,
                            preservedBackupFiles = existingRescueBackups(),
                            storageFull = restoreMain.code == ErrorCode.STORAGE_FULL
                        )
                    }
                }
            } else if (swappedIn) {
                val delActive = fileOps.deleteRequired(activeDbFile)
                if (delActive is DomainResult.Failure) {
                    return RollbackOutcome.Failed(
                        stage = "ROLLBACK_DELETE_NEW_MAIN",
                        reason = delActive.safeMessage,
                        preservedBackupFiles = existingRescueBackups(),
                        storageFull = delActive.code == ErrorCode.STORAGE_FULL
                    )
                }
            }

            if (walMovedToBackup) {
                if (!fileOps.exists(backupWal)) {
                    return RollbackOutcome.Failed(
                        stage = "ROLLBACK_MISSING_BACKUP_WAL",
                        reason = "Berkas cadangan WAL tidak ditemukan saat rollback.",
                        preservedBackupFiles = existingRescueBackups()
                    )
                }
                val delWal = fileOps.deleteRequired(walFile)
                if (delWal is DomainResult.Failure) {
                    return RollbackOutcome.Failed(
                        stage = "ROLLBACK_DELETE_FAILED_WAL",
                        reason = delWal.safeMessage,
                        preservedBackupFiles = existingRescueBackups(),
                        storageFull = delWal.code == ErrorCode.STORAGE_FULL
                    )
                }
                val restoreWal = fileOps.copyPreservingSource(backupWal, walFile)
                if (restoreWal is DomainResult.Failure) {
                    return RollbackOutcome.Failed(
                        stage = "ROLLBACK_RESTORE_WAL",
                        reason = restoreWal.safeMessage,
                        preservedBackupFiles = existingRescueBackups(),
                        storageFull = restoreWal.code == ErrorCode.STORAGE_FULL
                    )
                }
            } else if (!walExistedBeforeSwap) {
                val delStrayWal = fileOps.deleteRequired(walFile)
                if (delStrayWal is DomainResult.Failure) {
                    return RollbackOutcome.Failed(
                        stage = "ROLLBACK_DELETE_STRAY_WAL",
                        reason = delStrayWal.safeMessage,
                        preservedBackupFiles = existingRescueBackups(),
                        storageFull = delStrayWal.code == ErrorCode.STORAGE_FULL
                    )
                }
            }

            if (shmMovedToBackup) {
                if (!fileOps.exists(backupShm)) {
                    return RollbackOutcome.Failed(
                        stage = "ROLLBACK_MISSING_BACKUP_SHM",
                        reason = "Berkas cadangan SHM tidak ditemukan saat rollback.",
                        preservedBackupFiles = existingRescueBackups()
                    )
                }
                val delShm = fileOps.deleteRequired(shmFile)
                if (delShm is DomainResult.Failure) {
                    return RollbackOutcome.Failed(
                        stage = "ROLLBACK_DELETE_FAILED_SHM",
                        reason = delShm.safeMessage,
                        preservedBackupFiles = existingRescueBackups(),
                        storageFull = delShm.code == ErrorCode.STORAGE_FULL
                    )
                }
                val restoreShm = fileOps.copyPreservingSource(backupShm, shmFile)
                if (restoreShm is DomainResult.Failure) {
                    return RollbackOutcome.Failed(
                        stage = "ROLLBACK_RESTORE_SHM",
                        reason = restoreShm.safeMessage,
                        preservedBackupFiles = existingRescueBackups(),
                        storageFull = restoreShm.code == ErrorCode.STORAGE_FULL
                    )
                }
            } else if (!shmExistedBeforeSwap) {
                val delStrayShm = fileOps.deleteRequired(shmFile)
                if (delStrayShm is DomainResult.Failure) {
                    return RollbackOutcome.Failed(
                        stage = "ROLLBACK_DELETE_STRAY_SHM",
                        reason = delStrayShm.safeMessage,
                        preservedBackupFiles = existingRescueBackups(),
                        storageFull = delStrayShm.code == ErrorCode.STORAGE_FULL
                    )
                }
            }

            // Reopen and verify old database BEFORE removing rescue backups
            val reopenOld = reopenActiveDb()
            if (reopenOld is DomainResult.Failure) {
                return RollbackOutcome.Failed(
                    stage = "ROLLBACK_REOPEN_OLD_DB",
                    reason = reopenOld.safeMessage,
                    preservedBackupFiles = existingRescueBackups(),
                    storageFull = reopenOld.code == ErrorCode.STORAGE_FULL
                )
            }
            val oldDb = (reopenOld as DomainResult.Success).data
            if (!readabilityVerifier(oldDb)) {
                closeHandleSafely(oldDb)
                return RollbackOutcome.Failed(
                    stage = "ROLLBACK_VERIFY_OLD_DB",
                    reason = "Database lama gagal melewati verifikasi keterbacaan pasca-rollback.",
                    preservedBackupFiles = existingRescueBackups()
                )
            }

            // Cleanup rescue backups ONLY after old DB reopened & verified readable
            cleanupRescueBackups(backupMain, backupWal, backupShm)
            RollbackOutcome.SucceededAndVerified(oldDb)
        } catch (ex: Exception) {
            RollbackOutcome.Failed(
                stage = "ROLLBACK_EXCEPTION",
                reason = ex.message ?: "Kesalahan tidak terduga saat rollback database lama.",
                preservedBackupFiles = existingRescueBackups(),
                storageFull = BackupIoErrors.isStorageFull(ex)
            )
        }
    }

    private fun buildFailureResult(
        primaryCode: ErrorCode,
        rolledBackMessage: String,
        criticalPrefix: String,
        retryable: Boolean,
        rollbackOutcome: RollbackOutcome
    ): AtomicSwapResult.Failure {
        return when (rollbackOutcome) {
            is RollbackOutcome.SucceededAndVerified,
            is RollbackOutcome.NotRequired -> AtomicSwapResult.Failure(
                failure = DomainResult.Failure(
                    code = primaryCode,
                    safeMessage = rolledBackMessage,
                    retryable = retryable
                ),
                rollbackOutcome = rollbackOutcome
            )
            is RollbackOutcome.Failed -> {
                val effectiveCode = if (rollbackOutcome.storageFull || primaryCode == ErrorCode.STORAGE_FULL) {
                    ErrorCode.STORAGE_FULL
                } else {
                    ErrorCode.DATABASE_WRITE_FAILED
                }
                val preservedNames = rollbackOutcome.preservedBackupFiles.joinToString(", ") { it.name }
                val rescueNote = if (preservedNames.isNotBlank()) {
                    " Berkas penyelamatan dipertahankan: $preservedNames."
                } else {
                    ""
                }
                AtomicSwapResult.Failure(
                    failure = DomainResult.Failure(
                        code = effectiveCode,
                        safeMessage = "KRITIS: $criticalPrefix dan rollback database lama gagal (${rollbackOutcome.stage}: ${rollbackOutcome.reason}).$rescueNote",
                        retryable = false
                    ),
                    rollbackOutcome = rollbackOutcome
                )
            }
        }
    }

    private fun cleanupRescueBackups(
        backupMain: File,
        backupWal: File,
        backupShm: File
    ): List<DomainResult.Failure> {
        val failures = mutableListOf<DomainResult.Failure>()
        for (file in listOf(backupMain, backupWal, backupShm)) {
            val res = fileOps.wipeAndDeleteChecked(file)
            if (res is DomainResult.Failure) {
                failures += res
            }
        }
        return failures
    }

    private fun closeHandleSafely(db: PosParfumDatabase?) {
        if (db == null) return
        try {
            db.close()
        } catch (_: Throwable) {
            // Closing an already-failing DB handle must never mask the primary failure or skip rollback.
        }
    }

    companion object {
        internal fun defaultVerifyPostRestoreReadability(db: PosParfumDatabase): Boolean {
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
    }
}
