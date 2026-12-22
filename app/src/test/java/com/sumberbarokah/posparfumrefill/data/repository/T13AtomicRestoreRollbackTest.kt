package com.sumberbarokah.posparfumrefill.data.repository

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppMetadataEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.DeviceBindingEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantEntity
import com.sumberbarokah.posparfumrefill.data.local.migration.DatabaseMigrations
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.backup.BackupAuditAction
import com.sumberbarokah.posparfumrefill.domain.backup.BackupConstants
import com.sumberbarokah.posparfumrefill.domain.backup.BackupSource
import com.sumberbarokah.posparfumrefill.domain.backup.BackupTrigger
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.TenantStatus
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.domain.tenant.DeviceFingerprintProvider
import com.sumberbarokah.posparfumrefill.platform.backup.AtomicDatabaseSwapper
import com.sumberbarokah.posparfumrefill.platform.backup.AtomicSwapResult
import com.sumberbarokah.posparfumrefill.platform.backup.BackupArchiveCrypto
import com.sumberbarokah.posparfumrefill.platform.backup.DatabaseSnapshotBridge
import com.sumberbarokah.posparfumrefill.platform.backup.DefaultSwapFileOperations
import com.sumberbarokah.posparfumrefill.platform.backup.LocalBackupGenerationStore
import com.sumberbarokah.posparfumrefill.platform.backup.NoBackupFileRecoveryKeyEnvelopeStore
import com.sumberbarokah.posparfumrefill.platform.backup.RollbackOutcome
import com.sumberbarokah.posparfumrefill.platform.backup.SqlCipherSnapshotBridge
import com.sumberbarokah.posparfumrefill.platform.backup.SwapFileOperations
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class T13AtomicRestoreRollbackTest {

    private lateinit var context: Context
    private val openedDbs = mutableListOf<PosParfumDatabase>()
    private val createdFiles = mutableListOf<File>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        cleanupDirectories()
    }

    @After
    fun tearDown() {
        openedDbs.forEach { db ->
            try {
                if (db.isOpen) db.close()
            } catch (_: Throwable) {
            }
        }
        openedDbs.clear()
        createdFiles.forEach { it.deleteRecursively() }
        createdFiles.clear()
        cleanupDirectories()
    }

    private fun cleanupDirectories() {
        File(context.noBackupFilesDir, "backups").deleteRecursively()
        File(context.noBackupFilesDir, "backup_staging").deleteRecursively()
        File(context.noBackupFilesDir, "backup_security").deleteRecursively()
    }

    private fun buildMemoryVerifiedDb(tenantId: String = "tenant-1", storeName: String = "Toko Lama"): PosParfumDatabase {
        val db = Room.inMemoryDatabaseBuilder(context, PosParfumDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        openedDbs += db
        runBlocking {
            db.tenantCoreDao().insertTenant(
                TenantEntity(tenantId, "T-CODE", storeName, "Owner", "081234", TenantStatus.ACTIVE, 1_000L, 1_000L, 1_000L)
            )
            db.onboardingLicenseDao().upsertMetadata(
                AppMetadataEntity(DatabaseMigrations.METADATA_KEY_SCHEMA_VERSION, DatabaseMigrations.CURRENT_SCHEMA_VERSION.toString(), 1_000L)
            )
        }
        return db
    }

    private fun openRealFileDb(dbName: String): PosParfumDatabase {
        val db = Room.databaseBuilder(context, PosParfumDatabase::class.java, dbName)
            .openHelperFactory(FrameworkSQLiteOpenHelperFactory())
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .allowMainThreadQueries()
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .build()
        openedDbs += db
        return db
    }

    private fun createSwapFixtureDir(name: String): File {
        val dir = File(context.filesDir, "t13_swap_${name}_${System.nanoTime()}")
        dir.mkdirs()
        createdFiles += dir
        return dir
    }

    private fun writeOldDbAndSidecars(
        dir: File,
        mainContent: String = "OLD-MAIN",
        walContent: String? = "OLD-WAL",
        shmContent: String? = "OLD-SHM"
    ): SwapFiles {
        val active = File(dir, "active.db").apply { writeText(mainContent) }
        val wal = File("${active.path}-wal").apply {
            if (walContent != null) writeText(walContent) else delete()
        }
        val shm = File("${active.path}-shm").apply {
            if (shmContent != null) writeText(shmContent) else delete()
        }
        val staging = File(dir, "staging.db").apply { writeText("NEW-MAIN") }
        return SwapFiles(
            active = active,
            wal = wal,
            shm = shm,
            backupMain = File("${active.path}.pre_restore_bak"),
            backupWal = File("${active.path}-wal.pre_restore_bak"),
            backupShm = File("${active.path}-shm.pre_restore_bak"),
            staging = staging
        )
    }

    private data class SwapFiles(
        val active: File,
        val wal: File,
        val shm: File,
        val backupMain: File,
        val backupWal: File,
        val backupShm: File,
        val staging: File
    )

    private class FaultInjectingSwapFileOps(
        private val delegate: SwapFileOperations = DefaultSwapFileOperations,
        private val onDelete: ((File) -> DomainResult<Unit>?) = { null },
        private val onMove: ((File, File) -> DomainResult<Unit>?) = { _, _ -> null },
        private val onCopy: ((File, File) -> DomainResult<Unit>?) = { _, _ -> null }
    ) : SwapFileOperations by delegate {
        override fun deleteRequired(file: File): DomainResult<Unit> =
            onDelete(file) ?: delegate.deleteRequired(file)

        override fun movePreservingIntegrity(src: File, dst: File): DomainResult<Unit> =
            onMove(src, dst) ?: delegate.movePreservingIntegrity(src, dst)

        override fun copyPreservingSource(src: File, dst: File): DomainResult<Unit> =
            onCopy(src, dst) ?: delegate.copyPreservingSource(src, dst)
    }

    @Test
    fun testSwapSuccessKeepsBackupsDuringCommitAndDeletesOnlyAfterCommit() {
        val dir = createSwapFixtureDir("success_predelete")
        val f = writeOldDbAndSidecars(dir)
        val newDb = buildMemoryVerifiedDb(storeName = "Toko Baru")
        var backupsPresentDuringCommit = false

        val swapper = AtomicDatabaseSwapper()
        val result = swapper.swapAndReopen(
            activeDbFile = f.active,
            preparedStagingFile = f.staging,
            closeActiveDb = {},
            reopenActiveDb = { DomainResult.Success(newDb) },
            commitAction = {
                backupsPresentDuringCommit = f.backupMain.exists() && f.backupWal.exists() && f.backupShm.exists()
                DomainResult.Success(Unit)
            }
        )

        assertTrue(result is AtomicSwapResult.Success)
        assertTrue("Rescue backups must exist while commitAction runs", backupsPresentDuringCommit)
        assertEquals("NEW-MAIN", f.active.readText())
        assertFalse(f.backupMain.exists())
        assertFalse(f.backupWal.exists())
        assertFalse(f.backupShm.exists())
    }

    @Test
    fun testPreSwapMainMoveFailureReopensAndVerifiesOldDb() {
        val dir = createSwapFixtureDir("pre_swap_main_fail")
        val f = writeOldDbAndSidecars(dir)
        val oldDb = buildMemoryVerifiedDb(storeName = "Toko Lama")
        val fileOps = FaultInjectingSwapFileOps(
            onMove = { src, dst ->
                if (src == f.active && dst == f.backupMain) {
                    DomainResult.Failure(ErrorCode.DATABASE_WRITE_FAILED, "Injected main backup move failure")
                } else {
                    null
                }
            }
        )
        val swapper = AtomicDatabaseSwapper(fileOps, AtomicDatabaseSwapper.Companion::defaultVerifyPostRestoreReadability)

        val result = swapper.swapAndReopen(
            activeDbFile = f.active,
            preparedStagingFile = f.staging,
            closeActiveDb = {},
            reopenActiveDb = { DomainResult.Success(oldDb) }
        )

        assertTrue(result is AtomicSwapResult.Failure)
        val fail = result as AtomicSwapResult.Failure
        assertEquals(ErrorCode.DATABASE_WRITE_FAILED, fail.failure.code)
        assertTrue(fail.rollbackOutcome is RollbackOutcome.SucceededAndVerified)
        assertEquals("OLD-MAIN", f.active.readText())
        assertEquals("OLD-WAL", f.wal.readText())
        assertEquals("OLD-SHM", f.shm.readText())
        assertTrue(f.staging.exists())
    }

    @Test
    fun testPreSwapWalMoveFailurePreservesOldMainAndOriginalWal() {
        val dir = createSwapFixtureDir("pre_swap_wal_fail")
        val f = writeOldDbAndSidecars(dir)
        val oldDb = buildMemoryVerifiedDb(storeName = "Toko Lama")
        val fileOps = FaultInjectingSwapFileOps(
            onMove = { src, dst ->
                if (src == f.wal && dst == f.backupWal) {
                    DomainResult.Failure(ErrorCode.DATABASE_WRITE_FAILED, "Injected WAL move failure")
                } else {
                    null
                }
            }
        )
        val swapper = AtomicDatabaseSwapper(fileOps, AtomicDatabaseSwapper.Companion::defaultVerifyPostRestoreReadability)

        val result = swapper.swapAndReopen(
            activeDbFile = f.active,
            preparedStagingFile = f.staging,
            closeActiveDb = {},
            reopenActiveDb = { DomainResult.Success(oldDb) }
        )

        assertTrue(result is AtomicSwapResult.Failure)
        val fail = result as AtomicSwapResult.Failure
        assertTrue(fail.rollbackOutcome is RollbackOutcome.SucceededAndVerified)
        assertEquals("OLD-MAIN", f.active.readText())
        assertEquals("OLD-WAL", f.wal.readText())
        assertEquals("OLD-SHM", f.shm.readText())
        assertFalse(f.backupMain.exists())
    }

    @Test
    fun testPreSwapShmMoveFailureRestoresMainAndWalAndPreservesShm() {
        val dir = createSwapFixtureDir("pre_swap_shm_fail")
        val f = writeOldDbAndSidecars(dir)
        val oldDb = buildMemoryVerifiedDb(storeName = "Toko Lama")
        val fileOps = FaultInjectingSwapFileOps(
            onMove = { src, dst ->
                if (src == f.shm && dst == f.backupShm) {
                    DomainResult.Failure(ErrorCode.DATABASE_WRITE_FAILED, "Injected SHM move failure")
                } else {
                    null
                }
            }
        )
        val swapper = AtomicDatabaseSwapper(fileOps, AtomicDatabaseSwapper.Companion::defaultVerifyPostRestoreReadability)

        val result = swapper.swapAndReopen(
            activeDbFile = f.active,
            preparedStagingFile = f.staging,
            closeActiveDb = {},
            reopenActiveDb = { DomainResult.Success(oldDb) }
        )

        assertTrue(result is AtomicSwapResult.Failure)
        val fail = result as AtomicSwapResult.Failure
        assertTrue(fail.rollbackOutcome is RollbackOutcome.SucceededAndVerified)
        assertEquals("OLD-MAIN", f.active.readText())
        assertEquals("OLD-WAL", f.wal.readText())
        assertEquals("OLD-SHM", f.shm.readText())
        assertFalse(f.backupMain.exists())
        assertFalse(f.backupWal.exists())
    }

    @Test
    fun testStagingPromoteFailureRollsBackAllFilesAndVerifiesOldDb() {
        val dir = createSwapFixtureDir("promote_fail")
        val f = writeOldDbAndSidecars(dir)
        val oldDb = buildMemoryVerifiedDb(storeName = "Toko Lama")
        val fileOps = FaultInjectingSwapFileOps(
            onMove = { src, dst ->
                if (src == f.staging && dst == f.active) {
                    DomainResult.Failure(ErrorCode.DATABASE_WRITE_FAILED, "Injected staging promote failure")
                } else {
                    null
                }
            }
        )
        val swapper = AtomicDatabaseSwapper(fileOps, AtomicDatabaseSwapper.Companion::defaultVerifyPostRestoreReadability)

        val result = swapper.swapAndReopen(
            activeDbFile = f.active,
            preparedStagingFile = f.staging,
            closeActiveDb = {},
            reopenActiveDb = { DomainResult.Success(oldDb) }
        )

        assertTrue(result is AtomicSwapResult.Failure)
        val fail = result as AtomicSwapResult.Failure
        assertEquals(ErrorCode.RESTORE_VALIDATION_FAILED, fail.failure.code)
        assertTrue(fail.rollbackOutcome is RollbackOutcome.SucceededAndVerified)
        assertEquals("OLD-MAIN", f.active.readText())
        assertEquals("OLD-WAL", f.wal.readText())
        assertEquals("OLD-SHM", f.shm.readText())
        assertFalse(f.backupMain.exists())
        assertFalse(f.backupWal.exists())
        assertFalse(f.backupShm.exists())
    }

    @Test
    fun testNewDbReopenFailureRollsBackMainAndSidecarsAndVerifiesOldDb() {
        val dir = createSwapFixtureDir("new_reopen_fail")
        val f = writeOldDbAndSidecars(dir)
        val oldDb = buildMemoryVerifiedDb(storeName = "Toko Lama")
        var calls = 0
        val swapper = AtomicDatabaseSwapper()

        val result = swapper.swapAndReopen(
            activeDbFile = f.active,
            preparedStagingFile = f.staging,
            closeActiveDb = {},
            reopenActiveDb = {
                calls++
                if (calls == 1) {
                    DomainResult.Failure(ErrorCode.RESTORE_VALIDATION_FAILED, "New DB failed to open")
                } else {
                    DomainResult.Success(oldDb)
                }
            }
        )

        assertTrue(result is AtomicSwapResult.Failure)
        val fail = result as AtomicSwapResult.Failure
        assertEquals(2, calls)
        assertTrue(fail.rollbackOutcome is RollbackOutcome.SucceededAndVerified)
        assertEquals("OLD-MAIN", f.active.readText())
        assertEquals("OLD-WAL", f.wal.readText())
        assertEquals("OLD-SHM", f.shm.readText())
        assertFalse(f.backupMain.exists())
    }

    @Test
    fun testNewDbSmokeCheckFailureRollsBackAndVerifiesOldDb() {
        val dir = createSwapFixtureDir("smoke_check_fail")
        val f = writeOldDbAndSidecars(dir)
        // New DB lacks tenant & metadata so readability smoke check fails
        val brokenNewDb = Room.inMemoryDatabaseBuilder(context, PosParfumDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        openedDbs += brokenNewDb
        val oldDb = buildMemoryVerifiedDb(storeName = "Toko Lama")
        var calls = 0

        val result = AtomicDatabaseSwapper().swapAndReopen(
            activeDbFile = f.active,
            preparedStagingFile = f.staging,
            closeActiveDb = {},
            reopenActiveDb = {
                calls++
                if (calls == 1) DomainResult.Success(brokenNewDb) else DomainResult.Success(oldDb)
            }
        )

        assertTrue(result is AtomicSwapResult.Failure)
        val fail = result as AtomicSwapResult.Failure
        assertEquals(2, calls)
        assertFalse(brokenNewDb.isOpen)
        assertTrue(fail.rollbackOutcome is RollbackOutcome.SucceededAndVerified)
        assertEquals("OLD-MAIN", f.active.readText())
        assertEquals("OLD-WAL", f.wal.readText())
        assertEquals("OLD-SHM", f.shm.readText())
        assertFalse(f.backupMain.exists())
    }

    @Test
    fun testRollbackWalRestoreFailureReturnsCriticalFailureAndPreservesAllRescueBackups() {
        val dir = createSwapFixtureDir("rollback_wal_fail")
        val f = writeOldDbAndSidecars(dir)
        val newDb = buildMemoryVerifiedDb(storeName = "Toko Baru")
        var reopenCalls = 0
        val fileOps = FaultInjectingSwapFileOps(
            onCopy = { src, dst ->
                if (src == f.backupWal && dst == f.wal) {
                    DomainResult.Failure(ErrorCode.DATABASE_WRITE_FAILED, "WAL copy back failed")
                } else {
                    null
                }
            }
        )
        val swapper = AtomicDatabaseSwapper(fileOps, AtomicDatabaseSwapper.Companion::defaultVerifyPostRestoreReadability)

        val result = swapper.swapAndReopen(
            activeDbFile = f.active,
            preparedStagingFile = f.staging,
            closeActiveDb = {},
            reopenActiveDb = {
                reopenCalls++
                DomainResult.Success(newDb)
            },
            commitAction = {
                DomainResult.Failure(ErrorCode.DATABASE_WRITE_FAILED, "Metadata write failed")
            }
        )

        assertTrue(result is AtomicSwapResult.Failure)
        val fail = result as AtomicSwapResult.Failure
        assertEquals("Should NOT reopen old DB after WAL restore failure", 1, reopenCalls)
        assertTrue(fail.rollbackOutcome is RollbackOutcome.Failed)
        val rbFail = fail.rollbackOutcome as RollbackOutcome.Failed
        assertEquals("ROLLBACK_RESTORE_WAL", rbFail.stage)
        assertTrue(fail.failure.safeMessage.contains("KRITIS"))
        assertFalse(fail.failure.safeMessage.contains("dikembalikan utuh"))
        // All rescue backup files MUST remain preserved on disk!
        assertTrue(f.backupMain.exists())
        assertEquals("OLD-MAIN", f.backupMain.readText())
        assertTrue(f.backupWal.exists())
        assertEquals("OLD-WAL", f.backupWal.readText())
        assertTrue(f.backupShm.exists())
        assertEquals("OLD-SHM", f.backupShm.readText())
    }

    @Test
    fun testRollbackShmRestoreFailureReturnsCriticalFailureAndPreservesAllRescueBackups() {
        val dir = createSwapFixtureDir("rollback_shm_fail")
        val f = writeOldDbAndSidecars(dir)
        val newDb = buildMemoryVerifiedDb(storeName = "Toko Baru")
        val fileOps = FaultInjectingSwapFileOps(
            onCopy = { src, dst ->
                if (src == f.backupShm && dst == f.shm) {
                    DomainResult.Failure(ErrorCode.DATABASE_WRITE_FAILED, "SHM copy back failed")
                } else {
                    null
                }
            }
        )
        val swapper = AtomicDatabaseSwapper(fileOps, AtomicDatabaseSwapper.Companion::defaultVerifyPostRestoreReadability)

        val result = swapper.swapAndReopen(
            activeDbFile = f.active,
            preparedStagingFile = f.staging,
            closeActiveDb = {},
            reopenActiveDb = { DomainResult.Success(newDb) },
            commitAction = {
                DomainResult.Failure(ErrorCode.DATABASE_WRITE_FAILED, "Audit append failed")
            }
        )

        assertTrue(result is AtomicSwapResult.Failure)
        val fail = result as AtomicSwapResult.Failure
        assertTrue(fail.rollbackOutcome is RollbackOutcome.Failed)
        assertEquals("ROLLBACK_RESTORE_SHM", (fail.rollbackOutcome as RollbackOutcome.Failed).stage)
        assertTrue(f.backupMain.exists())
        assertTrue(f.backupWal.exists())
        assertTrue(f.backupShm.exists())
    }

    @Test
    fun testRollbackStrayWalDeleteFailureReturnsCriticalFailureAndPreservesRescueBackup() {
        val dir = createSwapFixtureDir("rollback_stray_wal_del_fail")
        // Before swap: no WAL/SHM existed
        val f = writeOldDbAndSidecars(dir, walContent = null, shmContent = null)
        val newDb = buildMemoryVerifiedDb(storeName = "Toko Baru")
        val fileOps = FaultInjectingSwapFileOps(
            onDelete = { file ->
                if (file == f.wal) {
                    DomainResult.Failure(ErrorCode.DATABASE_WRITE_FAILED, "Cannot delete stray WAL")
                } else {
                    null
                }
            }
        )
        val swapper = AtomicDatabaseSwapper(fileOps, AtomicDatabaseSwapper.Companion::defaultVerifyPostRestoreReadability)

        val result = swapper.swapAndReopen(
            activeDbFile = f.active,
            preparedStagingFile = f.staging,
            closeActiveDb = {},
            reopenActiveDb = {
                // Simulate new DB opening and creating a new WAL file
                f.wal.writeText("STRAY-NEW-WAL")
                DomainResult.Success(newDb)
            },
            commitAction = {
                DomainResult.Failure(ErrorCode.DATABASE_WRITE_FAILED, "Commit failed")
            }
        )

        assertTrue(result is AtomicSwapResult.Failure)
        val fail = result as AtomicSwapResult.Failure
        assertTrue(fail.rollbackOutcome is RollbackOutcome.Failed)
        assertEquals("ROLLBACK_DELETE_STRAY_WAL", (fail.rollbackOutcome as RollbackOutcome.Failed).stage)
        assertTrue(f.backupMain.exists())
    }

    @Test
    fun testRollbackOldDbReopenFailurePreservesAllRescueBackups() {
        val dir = createSwapFixtureDir("rollback_reopen_old_fail")
        val f = writeOldDbAndSidecars(dir)
        val newDb = buildMemoryVerifiedDb(storeName = "Toko Baru")
        var calls = 0

        val result = AtomicDatabaseSwapper().swapAndReopen(
            activeDbFile = f.active,
            preparedStagingFile = f.staging,
            closeActiveDb = {},
            reopenActiveDb = {
                calls++
                if (calls == 1) {
                    DomainResult.Success(newDb)
                } else {
                    DomainResult.Failure(ErrorCode.DATABASE_WRITE_FAILED, "Old DB corrupted on reopen")
                }
            },
            commitAction = {
                DomainResult.Failure(ErrorCode.DATABASE_WRITE_FAILED, "Commit failed")
            }
        )

        assertTrue(result is AtomicSwapResult.Failure)
        val fail = result as AtomicSwapResult.Failure
        assertTrue(fail.rollbackOutcome is RollbackOutcome.Failed)
        val rbFail = fail.rollbackOutcome as RollbackOutcome.Failed
        assertEquals("ROLLBACK_REOPEN_OLD_DB", rbFail.stage)
        assertTrue(fail.failure.safeMessage.contains("KRITIS"))
        assertTrue(f.backupMain.exists())
        assertTrue(f.backupWal.exists())
        assertTrue(f.backupShm.exists())
    }

    @Test
    fun testRollbackOldDbReadabilityFailurePreservesAllRescueBackups() {
        val dir = createSwapFixtureDir("rollback_verify_old_fail")
        val f = writeOldDbAndSidecars(dir)
        val newDb = buildMemoryVerifiedDb(storeName = "Toko Baru")
        // Old DB opens but fails readability check (missing tenant/metadata)
        val unreadableOldDb = Room.inMemoryDatabaseBuilder(context, PosParfumDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        openedDbs += unreadableOldDb
        var calls = 0

        val result = AtomicDatabaseSwapper().swapAndReopen(
            activeDbFile = f.active,
            preparedStagingFile = f.staging,
            closeActiveDb = {},
            reopenActiveDb = {
                calls++
                if (calls == 1) DomainResult.Success(newDb) else DomainResult.Success(unreadableOldDb)
            },
            commitAction = {
                DomainResult.Failure(ErrorCode.DATABASE_WRITE_FAILED, "Commit failed")
            }
        )

        assertTrue(result is AtomicSwapResult.Failure)
        val fail = result as AtomicSwapResult.Failure
        assertFalse(unreadableOldDb.isOpen)
        assertTrue(fail.rollbackOutcome is RollbackOutcome.Failed)
        assertEquals("ROLLBACK_VERIFY_OLD_DB", (fail.rollbackOutcome as RollbackOutcome.Failed).stage)
        assertTrue(f.backupMain.exists())
        assertTrue(f.backupWal.exists())
        assertTrue(f.backupShm.exists())
    }

    @Test
    fun testEndToEndRoomBackupRepositoryRollbackOnMetadataAndAuditFailures() = runBlocking {
        val dbName = "e2e_restore_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        createdFiles += dbFile
        createdFiles += File("${dbFile.path}-wal")
        createdFiles += File("${dbFile.path}-shm")
        createdFiles += File("${dbFile.path}.pre_restore_bak")
        createdFiles += File("${dbFile.path}-wal.pre_restore_bak")
        createdFiles += File("${dbFile.path}-shm.pre_restore_bak")

        var currentDb = openRealFileDb(dbName)
        val tenantId = "tenant-e2e"
        val ownerId = "owner-1"
        val fingerprint = "fp-device-e2e"
        val now = 1_769_000_000_000L

        // 1. Seed initial state & create a valid backup with storeName = "Toko Snapshot"
        currentDb.withTransaction {
            val tDao = currentDb.tenantCoreDao()
            val oDao = currentDb.onboardingLicenseDao()
            tDao.insertTenant(
                TenantEntity(tenantId, "KODE1", "Toko Snapshot", "Owner", "081111", TenantStatus.ACTIVE, now, now, now)
            )
            tDao.insertUser(
                AppUserEntity(ownerId, tenantId, "Owner", UserRole.OWNER, 1, now, now)
            )
            oDao.insertDeviceBinding(
                DeviceBindingEntity("db-1", tenantId, fingerprint, "ACTIVE", now, null, "REF-1", now)
            )
        }

        val crypto = BackupArchiveCrypto()
        val envelopeStore = NoBackupFileRecoveryKeyEnvelopeStore(context)
        val generationStore = LocalBackupGenerationStore(context, crypto)
        val testBridge = TestPlainFileSnapshotBridge(context, activeDbFile = dbFile)
        val session = SessionContext(
            tenantId = TenantId(tenantId),
            userId = UserId(ownerId),
            role = UserRole.OWNER,
            deviceId = DeviceId("dev-1"),
            licenseState = LicenseEntitlementSnapshot(
                planCode = PlanCode.PREMIUM,
                subscriptionStatus = SubscriptionStatus.ACTIVE,
                activeEntitlements = setOf("BACKUP_RESTORE"),
                clockAnomaly = false,
                verifiedAtEpochMillis = now
            ),
            effectivePermissions = setOf(BackupConstants.PERMISSION_MANAGE_BACKUP_RESTORE),
            isAuthenticated = true
        )

        var repoTime = now
        val repo = RoomBackupRepository(
            activeDatabaseProvider = { currentDb },
            activeDbFileProvider = { dbFile },
            closeActiveDatabase = {
                if (currentDb.isOpen) currentDb.close()
            },
            reopenActiveDatabase = {
                val reopened = openRealFileDb(dbName)
                currentDb = reopened
                DomainResult.Success(reopened)
            },
            localDeviceKeyResolver = { DomainResult.Success(ByteArray(32) { 0x11 }) },
            onDatabaseSwapped = { newDb -> currentDb = newDb },
            crypto = crypto,
            envelopeStore = envelopeStore,
            generationStore = generationStore,
            snapshotBridge = testBridge,
            deviceFingerprintProvider = object : DeviceFingerprintProvider {
                override fun currentDeviceId(): DeviceId = DeviceId("dev-1")
                override fun currentDeviceFingerprint(): String = fingerprint
            },
            clockProvider = ClockProvider { repoTime },
            appVersion = "1.0.0"
        )

        val setup = (repo.initializeRecoveryKeyOnce(session) as DomainResult.Success).data
        val recoveryKey = setup.copyDisplayKey()
        val backupMeta = (repo.createBackup(session, BackupTrigger.MANUAL) as DomainResult.Success).data
        val cleanArchiveBytes = (generationStore.readGenerationBytes(backupMeta.backupId) as DomainResult.Success).data

        // 2. Mutate live DB to "Toko Terbaru" (this is OLD DB relative to incoming restore)
        currentDb.openHelper.writableDatabase.execSQL(
            "UPDATE `tenant` SET `store_name` = 'Toko Terbaru' WHERE `id` = ?",
            arrayOf(tenantId)
        )
        assertEquals("Toko Terbaru", currentDb.tenantCoreDao().getTenantById(tenantId)?.storeName)

        // 3. Case A: Post-swap metadata write failure -> rolls back to "Toko Terbaru", writes RESTORE_FAILED audit, cleans rescue backups
        repoTime += 10_000L
        testBridge.onPrepareHook = { stagedOutFile ->
            testBridge.installSqliteTrigger(
                stagedOutFile,
                """
                CREATE TRIGGER `fail_restore_meta`
                BEFORE INSERT ON `app_metadata`
                WHEN NEW.`key` = '${BackupConstants.META_LAST_RESTORE_STATUS}' AND NEW.`value` = 'SUCCEEDED'
                BEGIN
                    SELECT RAISE(ABORT, 'INJECTED_METADATA_FAILURE');
                END;
                """.trimIndent()
            )
        }
        val metaFailRes = repo.restoreFromBackup(
            session = session,
            source = BackupSource.ExternalArchive(cleanArchiveBytes, "fail-meta.posbak"),
            recoveryKey = recoveryKey.copyOf()
        )
        assertTrue(metaFailRes is DomainResult.Failure)
        assertEquals(ErrorCode.DATABASE_WRITE_FAILED, (metaFailRes as DomainResult.Failure).code)
        assertTrue(currentDb.isOpen)
        assertEquals("Toko Terbaru", currentDb.tenantCoreDao().getTenantById(tenantId)?.storeName)
        assertTrue(
            currentDb.onboardingLicenseDao().getAuditLogs(tenantId)
                .any { it.action == BackupAuditAction.RESTORE_FAILED.code }
        )
        assertFalse(File("${dbFile.path}.pre_restore_bak").exists())

        // 4. Case B: Post-swap audit log append failure -> rolls back to "Toko Terbaru" intact
        repoTime += 10_000L
        testBridge.onPrepareHook = { stagedOutFile ->
            testBridge.installSqliteTrigger(
                stagedOutFile,
                """
                CREATE TRIGGER `fail_restore_audit`
                BEFORE INSERT ON `audit_log`
                WHEN NEW.`action` = '${BackupAuditAction.RESTORE_SUCCEEDED.code}'
                BEGIN
                    SELECT RAISE(ABORT, 'INJECTED_AUDIT_FAILURE');
                END;
                """.trimIndent()
            )
        }
        val auditFailRes = repo.restoreFromBackup(
            session = session,
            source = BackupSource.ExternalArchive(cleanArchiveBytes, "fail-audit.posbak"),
            recoveryKey = recoveryKey.copyOf()
        )
        assertTrue(auditFailRes is DomainResult.Failure)
        assertEquals(ErrorCode.DATABASE_WRITE_FAILED, (auditFailRes as DomainResult.Failure).code)
        assertTrue(currentDb.isOpen)
        assertEquals("Toko Terbaru", currentDb.tenantCoreDao().getTenantById(tenantId)?.storeName)
        assertFalse(File("${dbFile.path}.pre_restore_bak").exists())

        // 5. Case C: Happy path after clearing trigger -> restores "Toko Snapshot", commits metadata + RESTORE_SUCCEEDED, deletes rescue backups
        repoTime += 10_000L
        testBridge.onPrepareHook = null
        val successRes = repo.restoreFromBackup(
            session = session,
            source = BackupSource.ExternalArchive(cleanArchiveBytes, "clean.posbak"),
            recoveryKey = recoveryKey.copyOf()
        )
        assertTrue(successRes is DomainResult.Success)
        assertTrue(currentDb.isOpen)
        assertEquals("Toko Snapshot", currentDb.tenantCoreDao().getTenantById(tenantId)?.storeName)
        assertEquals(
            "SUCCEEDED",
            currentDb.onboardingLicenseDao().getMetadata(BackupConstants.META_LAST_RESTORE_STATUS)?.value
        )
        assertTrue(
            currentDb.onboardingLicenseDao().getAuditLogs(tenantId)
                .any { it.action == BackupAuditAction.RESTORE_SUCCEEDED.code }
        )
        assertFalse(File("${dbFile.path}.pre_restore_bak").exists())
        recoveryKey.fill('\u0000')
    }

    @Test
    fun testRoomBackupRepositorySkipsAuditAndPreservesRescueFilesOnCriticalRollbackFailure() = runBlocking {
        val dbName = "e2e_critical_rb_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        createdFiles += dbFile
        val walFile = File("${dbFile.path}-wal").also { createdFiles += it }
        createdFiles += File("${dbFile.path}-shm")
        val backupMain = File("${dbFile.path}.pre_restore_bak").also { createdFiles += it }
        val backupWal = File("${dbFile.path}-wal.pre_restore_bak").also { createdFiles += it }
        createdFiles += File("${dbFile.path}-shm.pre_restore_bak")

        var currentDb = openRealFileDb(dbName)
        val tenantId = "tenant-crit"
        val ownerId = "owner-crit"
        val fingerprint = "fp-crit"
        val now = 1_769_100_000_000L
        currentDb.withTransaction {
            currentDb.tenantCoreDao().insertTenant(
                TenantEntity(tenantId, "KODE2", "Toko Kritis", "Owner", "082222", TenantStatus.ACTIVE, now, now, now)
            )
            currentDb.tenantCoreDao().insertUser(
                AppUserEntity(ownerId, tenantId, "Owner", UserRole.OWNER, 1, now, now)
            )
            currentDb.onboardingLicenseDao().insertDeviceBinding(
                DeviceBindingEntity("db-2", tenantId, fingerprint, "ACTIVE", now, null, "REF-2", now)
            )
        }

        val crypto = BackupArchiveCrypto()
        val envelopeStore = NoBackupFileRecoveryKeyEnvelopeStore(context)
        val generationStore = LocalBackupGenerationStore(context, crypto)
        val testBridge = TestPlainFileSnapshotBridge(context, activeDbFile = dbFile)
        val criticalFileOps = FaultInjectingSwapFileOps(
            onCopy = { src, dst ->
                if (src == backupWal && dst == walFile) {
                    DomainResult.Failure(ErrorCode.DATABASE_WRITE_FAILED, "Critical WAL copy back error")
                } else {
                    null
                }
            }
        )
        val swapper = AtomicDatabaseSwapper(criticalFileOps, AtomicDatabaseSwapper.Companion::defaultVerifyPostRestoreReadability)
        val session = SessionContext(
            tenantId = TenantId(tenantId),
            userId = UserId(ownerId),
            role = UserRole.OWNER,
            deviceId = DeviceId("dev-crit"),
            licenseState = LicenseEntitlementSnapshot(
                planCode = PlanCode.PREMIUM,
                subscriptionStatus = SubscriptionStatus.ACTIVE,
                activeEntitlements = setOf("BACKUP_RESTORE"),
                clockAnomaly = false,
                verifiedAtEpochMillis = now
            ),
            effectivePermissions = setOf(BackupConstants.PERMISSION_MANAGE_BACKUP_RESTORE),
            isAuthenticated = true
        )

        var reopenCountAfterSwap = 0
        val repo = RoomBackupRepository(
            activeDatabaseProvider = { currentDb },
            activeDbFileProvider = { dbFile },
            closeActiveDatabase = {
                if (currentDb.isOpen) currentDb.close()
                // Simulate persistent WAL sidecar remaining after DB close
                if (!walFile.exists()) walFile.writeText("RESIDUAL-WAL")
            },
            reopenActiveDatabase = {
                reopenCountAfterSwap++
                val reopened = openRealFileDb(dbName)
                currentDb = reopened
                DomainResult.Success(reopened)
            },
            localDeviceKeyResolver = { DomainResult.Success(ByteArray(32) { 0x22 }) },
            onDatabaseSwapped = { newDb -> currentDb = newDb },
            crypto = crypto,
            envelopeStore = envelopeStore,
            generationStore = generationStore,
            snapshotBridge = testBridge,
            swapper = swapper,
            deviceFingerprintProvider = object : DeviceFingerprintProvider {
                override fun currentDeviceId(): DeviceId = DeviceId("dev-crit")
                override fun currentDeviceFingerprint(): String = fingerprint
            },
            clockProvider = ClockProvider { now },
            appVersion = "1.0.0"
        )

        val setup = (repo.initializeRecoveryKeyOnce(session) as DomainResult.Success).data
        val recoveryKey = setup.copyDisplayKey()
        setup.wipe()
        val backupMeta = (repo.createBackup(session, BackupTrigger.MANUAL) as DomainResult.Success).data
        val archiveBytes = (generationStore.readGenerationBytes(backupMeta.backupId) as DomainResult.Success).data

        testBridge.onPrepareHook = { stagedOutFile ->
            testBridge.installSqliteTrigger(
                stagedOutFile,
                """
                CREATE TRIGGER `fail_meta_crit`
                BEFORE INSERT ON `app_metadata`
                WHEN NEW.`key` = '${BackupConstants.META_LAST_RESTORE_STATUS}' AND NEW.`value` = 'SUCCEEDED'
                BEGIN
                    SELECT RAISE(ABORT, 'INJECTED_METADATA_FAILURE');
                END;
                """.trimIndent()
            )
        }

        val res = repo.restoreFromBackup(
            session = session,
            source = BackupSource.ExternalArchive(archiveBytes, "critical.posbak"),
            recoveryKey = recoveryKey.copyOf()
        )

        assertTrue(res is DomainResult.Failure)
        val failure = res as DomainResult.Failure
        assertEquals(ErrorCode.DATABASE_WRITE_FAILED, failure.code)
        assertTrue(failure.safeMessage.contains("KRITIS"))
        // Must only have reopened once (for the new DB before commit failed), NOT reopened old DB or audited on failed rollback!
        assertEquals(1, reopenCountAfterSwap)
        assertFalse(currentDb.isOpen)
        assertTrue(backupMain.exists())
        assertTrue(backupWal.exists())
        recoveryKey.fill('\u0000')
    }

    private class TestPlainFileSnapshotBridge(
        private val context: Context,
        private val activeDbFile: File
    ) : DatabaseSnapshotBridge {
        var onPrepareHook: ((File) -> Unit)? = null

        override fun generateSnapshotKey(): ByteArray = ByteArray(32) { 0x33 }

        override fun exportConsistentSnapshot(
            activeDatabase: PosParfumDatabase,
            targetFile: File,
            ephemeralKeyBytes: ByteArray
        ): DomainResult<Unit> {
            val db = activeDatabase.openHelper.writableDatabase
            db.query("PRAGMA wal_checkpoint(TRUNCATE)").use { cursor ->
                if (cursor.moveToFirst()) Unit
            }
            targetFile.parentFile?.mkdirs()
            activeDbFile.copyTo(targetFile, overwrite = true)
            return DomainResult.Success(Unit)
        }

        override fun openStagingDatabase(
            stagingFile: File,
            stagingKeyBytes: ByteArray
        ): DomainResult<SupportSQLiteDatabase> {
            val factory = FrameworkSQLiteOpenHelperFactory()
            val version = android.database.sqlite.SQLiteDatabase.openDatabase(
                stagingFile.canonicalPath,
                null,
                android.database.sqlite.SQLiteDatabase.OPEN_READONLY
            ).use { rawDb ->
                maxOf(1, rawDb.version)
            }
            val helper = factory.create(
                SupportSQLiteOpenHelper.Configuration.builder(context.applicationContext)
                    .name(stagingFile.canonicalPath)
                    .callback(object : SupportSQLiteOpenHelper.Callback(version) {
                        override fun onCreate(db: SupportSQLiteDatabase) = throw IllegalStateException("MISSING")
                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                        override fun onDowngrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                        override fun onOpen(db: SupportSQLiteDatabase) {
                            db.execSQL("PRAGMA foreign_keys = ON")
                        }
                    })
                    .build()
            )
            return DomainResult.Success(helper.writableDatabase)
        }

        override fun migrateStagingIfNeeded(
            stagingDb: SupportSQLiteDatabase,
            targetVersion: Int
        ): DomainResult<Int> = SqlCipherSnapshotBridge.runExplicitStagingMigrations(stagingDb, targetVersion)

        override fun prepareForActiveSwap(
            stagingFile: File,
            stagingKeyBytes: ByteArray,
            outputFile: File,
            localDeviceKeyBytes: ByteArray
        ): DomainResult<Unit> {
            outputFile.parentFile?.mkdirs()
            stagingFile.copyTo(outputFile, overwrite = true)
            onPrepareHook?.invoke(outputFile)
            return DomainResult.Success(Unit)
        }

        fun installSqliteTrigger(dbFile: File, triggerSql: String) {
            val open = (openStagingDatabase(dbFile, ByteArray(32)) as DomainResult.Success).data
            open.use { it.execSQL(triggerSql) }
        }
    }
}
