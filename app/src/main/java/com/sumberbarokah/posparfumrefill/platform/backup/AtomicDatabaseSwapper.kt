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

data class RescueBackupSnapshot(
    val mainBackup: File,
    val walBackup: File?,
    val shmBackup: File?
)

sealed interface RescueBackupInspectionResult {
    data object NonePresent : RescueBackupInspectionResult

    data class Ambiguous(
        val reason: String,
        val existingFiles: List<File>
    ) : RescueBackupInspectionResult

    data class PresentValidForRecovery(
        val snapshot: RescueBackupSnapshot,
        val existingFiles: List<File>
    ) : RescueBackupInspectionResult
}

sealed interface RescueRecoveryResult {
    data object NoRescueBackupFound : RescueRecoveryResult

    data class Recovered(
        val database: PosParfumDatabase,
        val recoveredFiles: List<File>,
        val cleanedUpAllRescueFiles: Boolean
    ) : RescueRecoveryResult

    data class CriticalFailure(
        val failure: DomainResult.Failure,
        val stage: String,
        val preservedRescueFiles: List<File>
    ) : RescueRecoveryResult
}

internal interface SwapFileOperations {
    fun exists(file: File): Boolean
    fun isDirectory(file: File): Boolean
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

    override fun isDirectory(file: File): Boolean = file.isDirectory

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

        val walFile = walSidecarFile(activeDbFile)
        val shmFile = shmSidecarFile(activeDbFile)
        val backupMain = backupMainFile(activeDbFile)
        val backupWal = backupWalFile(activeDbFile)
        val backupShm = backupShmFile(activeDbFile)

        // NEVER delete or overwrite pre-existing rescue backups from an earlier failed rollback.
        val existingRescueFiles = findExistingRescueFiles(backupMain, backupWal, backupShm)
        if (existingRescueFiles.isNotEmpty()) {
            val names = existingRescueFiles.joinToString(", ") { it.name }
            return AtomicSwapResult.Failure(
                failure = DomainResult.Failure(
                    code = ErrorCode.RESTORE_VALIDATION_FAILED,
                    safeMessage = "Ditemukan berkas penyelamatan dari pemulihan sebelumnya ($names). Restore baru dibatalkan untuk mencegah kehilangan data permanen. Pulihkan atau verifikasi berkas penyelamatan terlebih dahulu.",
                    retryable = false
                ),
                rollbackOutcome = RollbackOutcome.NotRequired
            )
        }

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

            // Defense-in-depth: re-verify after closing DB that no rescue files appeared or exist.
            val rescueAppeared = findExistingRescueFiles(backupMain, backupWal, backupShm)
            if (rescueAppeared.isNotEmpty()) {
                val rb = if (hadActiveDb) {
                    val reopenOld = reopenActiveDb()
                    if (reopenOld is DomainResult.Success && readabilityVerifier(reopenOld.data)) {
                        RollbackOutcome.SucceededAndVerified(reopenOld.data)
                    } else {
                        if (reopenOld is DomainResult.Success) {
                            closeHandleSafely(reopenOld.data)
                        }
                        RollbackOutcome.Failed(
                            stage = "PRE_SWAP_RESCUE_DETECTED",
                            reason = "Berkas penyelamatan terdeteksi sebelum swap; tidak ada berkas yang dihapus.",
                            preservedBackupFiles = rescueAppeared
                        )
                    }
                } else {
                    RollbackOutcome.NotRequired
                }
                return buildFailureResult(
                    primaryCode = ErrorCode.RESTORE_VALIDATION_FAILED,
                    rolledBackMessage = "Ditemukan berkas penyelamatan (${rescueAppeared.joinToString(", ") { it.name }}). Restore dibatalkan tanpa menghapus berkas penyelamatan.",
                    criticalPrefix = "Ditemukan berkas penyelamatan sebelum swap",
                    retryable = false,
                    rollbackOutcome = rb
                )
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

    fun hasRescueBackups(activeDbFile: File): Boolean =
        findExistingRescueFiles(activeDbFile).isNotEmpty()

    fun inspectRescueBackups(activeDbFile: File): RescueBackupInspectionResult {
        val backupMain = backupMainFile(activeDbFile)
        val backupWal = backupWalFile(activeDbFile)
        val backupShm = backupShmFile(activeDbFile)
        val existing = findExistingRescueFiles(backupMain, backupWal, backupShm)
        if (existing.isEmpty()) {
            return RescueBackupInspectionResult.NonePresent
        }

        for (file in existing) {
            if (fileOps.isDirectory(file)) {
                return RescueBackupInspectionResult.Ambiguous(
                    reason = "Path berkas penyelamatan (${file.name}) adalah direktori, bukan berkas database yang valid.",
                    existingFiles = existing
                )
            }
        }

        val mainExists = fileOps.exists(backupMain)
        val walExists = fileOps.exists(backupWal)
        val shmExists = fileOps.exists(backupShm)

        if (!mainExists) {
            return RescueBackupInspectionResult.Ambiguous(
                reason = "Ditemukan sidecar penyelamatan (${existing.joinToString(", ") { it.name }}) tanpa berkas database utama (${backupMain.name}). Kondisi ambigu — penanganan manual diperlukan.",
                existingFiles = existing
            )
        }

        if (fileOps.length(backupMain) <= 0L) {
            return RescueBackupInspectionResult.Ambiguous(
                reason = "Berkas penyelamatan utama (${backupMain.name}) kosong (0 byte) atau rusak.",
                existingFiles = existing
            )
        }

        if (shmExists && !walExists) {
            return RescueBackupInspectionResult.Ambiguous(
                reason = "Ditemukan berkas penyelamatan SHM (${backupShm.name}) tanpa pasangan WAL (${backupWal.name}). Kondisi ambigu — penanganan manual diperlukan.",
                existingFiles = existing
            )
        }

        return RescueBackupInspectionResult.PresentValidForRecovery(
            snapshot = RescueBackupSnapshot(
                mainBackup = backupMain,
                walBackup = if (walExists) backupWal else null,
                shmBackup = if (shmExists) backupShm else null
            ),
            existingFiles = existing
        )
    }

    /**
     * Memulihkan berkas penyelamatan (`.pre_restore_bak`) secara aman dan terverifikasi:
     * 1. Memeriksa ambiguitas/konsistensi main + WAL + SHM sebelum menyentuh DB aktif.
     * 2. Menyalin set rescue ke direktori verifikasi terisolasi dan memverifikasi integritas/keterbacaannya.
     * 3. Menyalin balik main DB dan memperlakukan WAL/SHM secara konsisten dengan mempertahankan berkas rescue.
     * 4. Membuka ulang DB aktif serta memverifikasi keterbacaan/integritasnya SEBELUM menghapus berkas rescue.
     */
    fun recoverFromRescueBackup(
        activeDbFile: File,
        closeActiveDb: () -> Unit,
        reopenActiveDb: () -> DomainResult<PosParfumDatabase>,
        rescueIntegrityAndReadabilityVerifier: (stagedRescueMainFile: File) -> DomainResult<Unit>
    ): RescueRecoveryResult {
        val walFile = walSidecarFile(activeDbFile)
        val shmFile = shmSidecarFile(activeDbFile)
        val backupMain = backupMainFile(activeDbFile)
        val backupWal = backupWalFile(activeDbFile)
        val backupShm = backupShmFile(activeDbFile)

        fun currentRescueFiles(): List<File> =
            findExistingRescueFiles(backupMain, backupWal, backupShm)

        val inspection = inspectRescueBackups(activeDbFile)
        val validSnapshot = when (inspection) {
            is RescueBackupInspectionResult.NonePresent -> return RescueRecoveryResult.NoRescueBackupFound
            is RescueBackupInspectionResult.Ambiguous -> return RescueRecoveryResult.CriticalFailure(
                failure = DomainResult.Failure(
                    code = ErrorCode.RESTORE_VALIDATION_FAILED,
                    safeMessage = "KRITIS: ${inspection.reason} Seluruh berkas penyelamatan dipertahankan untuk penanganan manual.",
                    retryable = false
                ),
                stage = "RESCUE_AMBIGUOUS_STATE",
                preservedRescueFiles = inspection.existingFiles
            )
            is RescueBackupInspectionResult.PresentValidForRecovery -> inspection
        }

        val snapshot = validSnapshot.snapshot
        val verifyDir = File(activeDbFile.parentFile ?: File("."), ".rescue_verify_${System.nanoTime()}")
        val stagedMain = File(verifyDir, activeDbFile.name)
        val stagedWal = File(verifyDir, "${activeDbFile.name}-wal")
        val stagedShm = File(verifyDir, "${activeDbFile.name}-shm")

        // Stage 1: Verify integrity & readability on an isolated copy BEFORE closing/modifying active DB
        val preVerifyFailure: RescueRecoveryResult.CriticalFailure? = try {
            val prepDir = fileOps.ensureParentDir(stagedMain)
            if (prepDir is DomainResult.Failure) {
                RescueRecoveryResult.CriticalFailure(
                    failure = DomainResult.Failure(
                        code = prepDir.code,
                        safeMessage = "KRITIS: Gagal menyiapkan ruang verifikasi rescue (${prepDir.safeMessage}). Berkas penyelamatan dipertahankan.",
                        retryable = false
                    ),
                    stage = "RESCUE_VERIFY_DIR_FAILED",
                    preservedRescueFiles = currentRescueFiles()
                )
            } else {
                val copyVerifyMain = fileOps.copyPreservingSource(snapshot.mainBackup, stagedMain)
                val copyVerifyWal = if (copyVerifyMain is DomainResult.Success && snapshot.walBackup != null) {
                    fileOps.copyPreservingSource(snapshot.walBackup, stagedWal)
                } else {
                    copyVerifyMain
                }
                val copyVerifyShm = if (copyVerifyWal is DomainResult.Success && snapshot.shmBackup != null) {
                    fileOps.copyPreservingSource(snapshot.shmBackup, stagedShm)
                } else {
                    copyVerifyWal
                }

                if (copyVerifyShm is DomainResult.Failure) {
                    RescueRecoveryResult.CriticalFailure(
                        failure = DomainResult.Failure(
                            code = copyVerifyShm.code,
                            safeMessage = "KRITIS: Gagal menyalin berkas rescue untuk verifikasi (${copyVerifyShm.safeMessage}). Berkas penyelamatan dipertahankan.",
                            retryable = copyVerifyShm.retryable
                        ),
                        stage = "RESCUE_STAGE_COPY_FAILED",
                        preservedRescueFiles = currentRescueFiles()
                    )
                } else {
                    val verifyRes = try {
                        rescueIntegrityAndReadabilityVerifier(stagedMain)
                    } catch (ex: Exception) {
                        DomainResult.Failure(
                            code = ErrorCode.RESTORE_VALIDATION_FAILED,
                            safeMessage = ex.message ?: "Verifikasi integritas berkas rescue gagal.",
                            retryable = false
                        )
                    }
                    if (verifyRes is DomainResult.Failure) {
                        RescueRecoveryResult.CriticalFailure(
                            failure = DomainResult.Failure(
                                code = verifyRes.code,
                                safeMessage = "KRITIS: Verifikasi integritas atau keterbacaan rescue backup gagal (${verifyRes.safeMessage}). Seluruh berkas rescue dipertahankan tanpa perubahan.",
                                retryable = false
                            ),
                            stage = "RESCUE_PRE_VERIFY_FAILED",
                            preservedRescueFiles = currentRescueFiles()
                        )
                    } else {
                        null
                    }
                }
            }
        } finally {
            cleanupTempVerifyDir(verifyDir)
        }
        if (preVerifyFailure != null) {
            return preVerifyFailure
        }

        // Stage 2: Close active DB, copy rescue main + matching WAL/SHM, reopen & verify BEFORE deleting rescue files
        var recoveredDbToClose: PosParfumDatabase? = null
        return try {
            closeActiveDb()

            val activeParent = fileOps.ensureParentDir(activeDbFile)
            if (activeParent is DomainResult.Failure) {
                return RescueRecoveryResult.CriticalFailure(
                    failure = DomainResult.Failure(
                        code = activeParent.code,
                        safeMessage = "KRITIS: Direktori database aktif tidak tersedia (${activeParent.safeMessage}). Berkas rescue dipertahankan.",
                        retryable = false
                    ),
                    stage = "RESCUE_ACTIVE_DIR_FAILED",
                    preservedRescueFiles = currentRescueFiles()
                )
            }

            val delActive = fileOps.deleteRequired(activeDbFile)
            if (delActive is DomainResult.Failure) {
                return RescueRecoveryResult.CriticalFailure(
                    failure = DomainResult.Failure(
                        code = delActive.code,
                        safeMessage = "KRITIS: Gagal menghapus database aktif bermasalah sebelum pemulihan rescue (${delActive.safeMessage}). Berkas rescue dipertahankan.",
                        retryable = false
                    ),
                    stage = "RESCUE_DELETE_ACTIVE_MAIN_FAILED",
                    preservedRescueFiles = currentRescueFiles()
                )
            }

            val copyMain = fileOps.copyPreservingSource(snapshot.mainBackup, activeDbFile)
            if (copyMain is DomainResult.Failure) {
                return RescueRecoveryResult.CriticalFailure(
                    failure = DomainResult.Failure(
                        code = copyMain.code,
                        safeMessage = "KRITIS: Gagal menyalin database utama rescue ke lokasi aktif (${copyMain.safeMessage}). Berkas rescue dipertahankan.",
                        retryable = false
                    ),
                    stage = "RESCUE_COPY_MAIN_FAILED",
                    preservedRescueFiles = currentRescueFiles()
                )
            }

            // WAL consistency: restore paired WAL backup, or delete any stale WAL from broken active DB
            val delWal = fileOps.deleteRequired(walFile)
            if (delWal is DomainResult.Failure) {
                return RescueRecoveryResult.CriticalFailure(
                    failure = DomainResult.Failure(
                        code = delWal.code,
                        safeMessage = "KRITIS: Gagal membersihkan sidecar WAL lama sebelum pemulihan rescue (${delWal.safeMessage}). Berkas rescue dipertahankan.",
                        retryable = false
                    ),
                    stage = "RESCUE_DELETE_ACTIVE_WAL_FAILED",
                    preservedRescueFiles = currentRescueFiles()
                )
            }
            if (snapshot.walBackup != null) {
                val copyWal = fileOps.copyPreservingSource(snapshot.walBackup, walFile)
                if (copyWal is DomainResult.Failure) {
                    return RescueRecoveryResult.CriticalFailure(
                        failure = DomainResult.Failure(
                            code = copyWal.code,
                            safeMessage = "KRITIS: Gagal menyalin sidecar WAL rescue ke lokasi aktif (${copyWal.safeMessage}). Berkas rescue dipertahankan.",
                            retryable = false
                        ),
                        stage = "RESCUE_COPY_WAL_FAILED",
                        preservedRescueFiles = currentRescueFiles()
                    )
                }
            }

            // SHM consistency: restore paired SHM backup, or delete any stale SHM from broken active DB
            val delShm = fileOps.deleteRequired(shmFile)
            if (delShm is DomainResult.Failure) {
                return RescueRecoveryResult.CriticalFailure(
                    failure = DomainResult.Failure(
                        code = delShm.code,
                        safeMessage = "KRITIS: Gagal membersihkan sidecar SHM lama sebelum pemulihan rescue (${delShm.safeMessage}). Berkas rescue dipertahankan.",
                        retryable = false
                    ),
                    stage = "RESCUE_DELETE_ACTIVE_SHM_FAILED",
                    preservedRescueFiles = currentRescueFiles()
                )
            }
            if (snapshot.shmBackup != null) {
                val copyShm = fileOps.copyPreservingSource(snapshot.shmBackup, shmFile)
                if (copyShm is DomainResult.Failure) {
                    return RescueRecoveryResult.CriticalFailure(
                        failure = DomainResult.Failure(
                            code = copyShm.code,
                            safeMessage = "KRITIS: Gagal menyalin sidecar SHM rescue ke lokasi aktif (${copyShm.safeMessage}). Berkas rescue dipertahankan.",
                            retryable = false
                        ),
                        stage = "RESCUE_COPY_SHM_FAILED",
                        preservedRescueFiles = currentRescueFiles()
                    )
                }
            }

            // Stage 3: Reopen & verify restored active DB BEFORE deleting any rescue backups
            val reopenRes = reopenActiveDb()
            if (reopenRes is DomainResult.Failure) {
                return RescueRecoveryResult.CriticalFailure(
                    failure = DomainResult.Failure(
                        code = if (reopenRes.code == ErrorCode.STORAGE_FULL) ErrorCode.STORAGE_FULL else ErrorCode.DATABASE_WRITE_FAILED,
                        safeMessage = "KRITIS: Database aktif hasil pemulihan rescue gagal dibuka ulang (${reopenRes.safeMessage}). Berkas rescue dipertahankan.",
                        retryable = false
                    ),
                    stage = "RESCUE_REOPEN_ACTIVE_FAILED",
                    preservedRescueFiles = currentRescueFiles()
                )
            }
            val recoveredDb = (reopenRes as DomainResult.Success).data
            recoveredDbToClose = recoveredDb
            val readable = try {
                readabilityVerifier(recoveredDb)
            } catch (_: Exception) {
                false
            }
            if (!readable) {
                closeHandleSafely(recoveredDb)
                recoveredDbToClose = null
                return RescueRecoveryResult.CriticalFailure(
                    failure = DomainResult.Failure(
                        code = ErrorCode.DATABASE_WRITE_FAILED,
                        safeMessage = "KRITIS: Database aktif hasil pemulihan rescue gagal verifikasi keterbacaan/integritas. Berkas rescue dipertahankan.",
                        retryable = false
                    ),
                    stage = "RESCUE_POST_VERIFY_FAILED",
                    preservedRescueFiles = currentRescueFiles()
                )
            }

            // Stage 4: Only AFTER active DB reopened and verified readable, clean rescue backup files
            recoveredDbToClose = null
            val cleanupFailures = cleanupRescueBackups(backupMain, backupWal, backupShm)
            RescueRecoveryResult.Recovered(
                database = recoveredDb,
                recoveredFiles = validSnapshot.existingFiles,
                cleanedUpAllRescueFiles = cleanupFailures.isEmpty()
            )
        } catch (ex: Exception) {
            closeHandleSafely(recoveredDbToClose)
            recoveredDbToClose = null
            val storageFull = BackupIoErrors.isStorageFull(ex)
            RescueRecoveryResult.CriticalFailure(
                failure = DomainResult.Failure(
                    code = if (storageFull) ErrorCode.STORAGE_FULL else ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "KRITIS: Pemulihan berkas rescue gagal (${ex.message ?: "kesalahan tidak terduga"}). Seluruh berkas rescue dipertahankan.",
                    retryable = false
                ),
                stage = "RESCUE_RECOVERY_EXCEPTION",
                preservedRescueFiles = currentRescueFiles()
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

            // Cleanup rescue backups ONLY after old DB reopened & verified readable, and ONLY if this swap created them
            if (mainMovedToBackup || walMovedToBackup || shmMovedToBackup) {
                cleanupRescueBackups(backupMain, backupWal, backupShm)
            }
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

    private fun cleanupTempVerifyDir(verifyDir: File) {
        if (!verifyDir.exists()) return
        try {
            verifyDir.listFiles()?.forEach { child ->
                if (child.isFile) {
                    fileOps.wipeAndDeleteChecked(child)
                } else {
                    child.deleteRecursively()
                }
            }
            verifyDir.delete()
        } catch (_: Throwable) {
            // Isolated temp dir cleanup best-effort; rescue backups are never inside verifyDir.
        }
    }

    private fun walSidecarFile(activeDbFile: File): File = File("${activeDbFile.path}-wal")

    private fun shmSidecarFile(activeDbFile: File): File = File("${activeDbFile.path}-shm")

    private fun backupMainFile(activeDbFile: File): File = File("${activeDbFile.path}.pre_restore_bak")

    private fun backupWalFile(activeDbFile: File): File = File("${activeDbFile.path}-wal.pre_restore_bak")

    private fun backupShmFile(activeDbFile: File): File = File("${activeDbFile.path}-shm.pre_restore_bak")

    private fun findExistingRescueFiles(activeDbFile: File): List<File> =
        findExistingRescueFiles(
            backupMainFile(activeDbFile),
            backupWalFile(activeDbFile),
            backupShmFile(activeDbFile)
        )

    private fun findExistingRescueFiles(
        backupMain: File,
        backupWal: File,
        backupShm: File
    ): List<File> = listOf(backupMain, backupWal, backupShm).filter { fileOps.exists(it) }

    companion object {
        internal fun defaultVerifyPostRestoreReadability(db: PosParfumDatabase): Boolean {
            return try {
                val readable = db.openHelper.readableDatabase
                val integrityOk = readable.query("PRAGMA integrity_check").use { cursor ->
                    cursor.moveToFirst() && cursor.getString(0).equals("ok", ignoreCase = true)
                }
                val hasSchema = readable.query(
                    "SELECT `value` FROM `app_metadata` WHERE `key` = ? LIMIT 1",
                    arrayOf(DatabaseMigrations.METADATA_KEY_SCHEMA_VERSION)
                ).use { cursor -> cursor.moveToFirst() && !cursor.getString(0).isNullOrBlank() }
                val hasTenant = readable.query("SELECT `id` FROM `tenant` LIMIT 1").use { cursor ->
                    cursor.moveToFirst() && !cursor.getString(0).isNullOrBlank()
                }
                integrityOk && hasSchema && hasTenant
            } catch (_: Exception) {
                false
            }
        }
    }
}
