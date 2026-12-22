package com.sumberbarokah.posparfumrefill.data.repository

import android.content.Context
import android.database.sqlite.SQLiteDatabase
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
import com.sumberbarokah.posparfumrefill.domain.backup.BackupConstants
import com.sumberbarokah.posparfumrefill.domain.backup.BackupSource
import com.sumberbarokah.posparfumrefill.domain.backup.BackupTrigger
import com.sumberbarokah.posparfumrefill.domain.backup.RecoverPendingRescueBackupUseCase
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
import com.sumberbarokah.posparfumrefill.platform.backup.RescueBackupInspectionResult
import com.sumberbarokah.posparfumrefill.platform.backup.RescueRecoveryResult
import com.sumberbarokah.posparfumrefill.platform.backup.RollbackOutcome
import com.sumberbarokah.posparfumrefill.platform.backup.SqlCipherSnapshotBridge
import com.sumberbarokah.posparfumrefill.platform.backup.SwapFileOperations
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class T13RescueBackupProtectionTest {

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

    private fun createDir(name: String): File {
        val dir = File(context.filesDir, "t13_rescue_${name}_${System.nanoTime()}")
        dir.mkdirs()
        createdFiles += dir
        return dir
    }

    private fun openRealFileDb(dbFile: File): PosParfumDatabase {
        val db = Room.databaseBuilder(context, PosParfumDatabase::class.java, dbFile.canonicalPath)
            .openHelperFactory(FrameworkSQLiteOpenHelperFactory())
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .allowMainThreadQueries()
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .build()
        openedDbs += db
        return db
    }

    private fun buildMemoryVerifiedDb(tenantId: String = "tenant-1", storeName: String = "Toko Rescue"): PosParfumDatabase {
        val db = Room.inMemoryDatabaseBuilder(context, PosParfumDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        openedDbs += db
        runBlocking {
            db.tenantCoreDao().insertTenant(
                TenantEntity(tenantId, "T-RES", storeName, "Owner", "081234", TenantStatus.ACTIVE, 1_000L, 1_000L, 1_000L)
            )
            db.onboardingLicenseDao().upsertMetadata(
                AppMetadataEntity(DatabaseMigrations.METADATA_KEY_SCHEMA_VERSION, DatabaseMigrations.CURRENT_SCHEMA_VERSION.toString(), 1_000L)
            )
        }
        return db
    }

    private class FaultInjectingSwapFileOps(
        private val delegate: SwapFileOperations = DefaultSwapFileOperations,
        private val onDelete: (File) -> DomainResult<Unit>? = { null },
        private val onCopy: (File, File) -> DomainResult<Unit>? = { _, _ -> null }
    ) : SwapFileOperations by delegate {
        override fun deleteRequired(file: File): DomainResult<Unit> =
            onDelete(file) ?: delegate.deleteRequired(file)

        override fun copyPreservingSource(src: File, dst: File): DomainResult<Unit> =
            onCopy(src, dst) ?: delegate.copyPreservingSource(src, dst)
    }

    @Test
    fun testSwapRejectsWhenPreExistingRescueBackupExistsWithoutDeletingOrOverwriting() {
        val dir = createDir("reject_existing")
        val active = File(dir, "active.db").apply { writeText("CURRENT-ACTIVE") }
        val wal = File("${active.path}-wal").apply { writeText("CURRENT-WAL") }
        val shm = File("${active.path}-shm").apply { writeText("CURRENT-SHM") }
        val backupMain = File("${active.path}.pre_restore_bak").apply { writeText("PRECIOUS-OLD-MAIN") }
        val backupWal = File("${active.path}-wal.pre_restore_bak").apply { writeText("PRECIOUS-OLD-WAL") }
        val backupShm = File("${active.path}-shm.pre_restore_bak").apply { writeText("PRECIOUS-OLD-SHM") }
        val staging = File(dir, "staging.db").apply { writeText("NEW-STAGING") }

        var closeCalled = false
        var reopenCalled = false
        val swapper = AtomicDatabaseSwapper()

        val result = swapper.swapAndReopen(
            activeDbFile = active,
            preparedStagingFile = staging,
            closeActiveDb = { closeCalled = true },
            reopenActiveDb = {
                reopenCalled = true
                DomainResult.Success(buildMemoryVerifiedDb())
            }
        )

        assertTrue(result is AtomicSwapResult.Failure)
        val fail = result as AtomicSwapResult.Failure
        assertEquals(ErrorCode.RESTORE_VALIDATION_FAILED, fail.failure.code)
        assertTrue(fail.rollbackOutcome is RollbackOutcome.NotRequired)
        assertFalse("Active DB must not even be closed when rescue backup exists", closeCalled)
        assertFalse(reopenCalled)
        // ALL rescue and active files remain completely untouched!
        assertEquals("PRECIOUS-OLD-MAIN", backupMain.readText())
        assertEquals("PRECIOUS-OLD-WAL", backupWal.readText())
        assertEquals("PRECIOUS-OLD-SHM", backupShm.readText())
        assertEquals("CURRENT-ACTIVE", active.readText())
        assertEquals("CURRENT-WAL", wal.readText())
        assertEquals("CURRENT-SHM", shm.readText())
        assertEquals("NEW-STAGING", staging.readText())
    }

    @Test
    fun testSwapRejectsWhenOrphanedRescueSidecarExistsWithoutDeleting() {
        val dir = createDir("reject_orphaned")
        val active = File(dir, "active.db").apply { writeText("ACTIVE") }
        val backupWal = File("${active.path}-wal.pre_restore_bak").apply { writeText("ORPHAN-WAL") }
        val staging = File(dir, "staging.db").apply { writeText("STAGING") }

        val result = AtomicDatabaseSwapper().swapAndReopen(
            activeDbFile = active,
            preparedStagingFile = staging,
            closeActiveDb = {},
            reopenActiveDb = { DomainResult.Success(buildMemoryVerifiedDb()) }
        )

        assertTrue(result is AtomicSwapResult.Failure)
        val fail = result as AtomicSwapResult.Failure
        assertEquals(ErrorCode.RESTORE_VALIDATION_FAILED, fail.failure.code)
        assertTrue(fail.rollbackOutcome is RollbackOutcome.NotRequired)
        assertTrue(backupWal.exists())
        assertEquals("ORPHAN-WAL", backupWal.readText())
    }

    @Test
    fun testRescueRecoveryRejectsAmbiguousOrCorruptedBackupsAndPreservesAllFiles() {
        // Case A: Orphaned WAL without main
        val dirOrphan = createDir("ambiguous_orphan")
        val activeOrphan = File(dirOrphan, "pos.db").apply { writeText("CURRENT-ACTIVE") }
        val orphanWal = File("${activeOrphan.path}-wal.pre_restore_bak").apply { writeText("ORPHAN-WAL") }
        val orphanRes = AtomicDatabaseSwapper().recoverFromRescueBackup(
            activeDbFile = activeOrphan,
            closeActiveDb = {},
            reopenActiveDb = { DomainResult.Success(buildMemoryVerifiedDb()) },
            rescueIntegrityAndReadabilityVerifier = { DomainResult.Success(Unit) }
        )
        assertTrue(orphanRes is RescueRecoveryResult.CriticalFailure)
        assertEquals("RESCUE_AMBIGUOUS_STATE", (orphanRes as RescueRecoveryResult.CriticalFailure).stage)
        assertTrue(orphanWal.exists())
        assertEquals("ORPHAN-WAL", orphanWal.readText())
        assertEquals("CURRENT-ACTIVE", activeOrphan.readText())

        // Case B: SHM without paired WAL
        val dirShmOnly = createDir("ambiguous_shm")
        val activeShmOnly = File(dirShmOnly, "pos.db").apply { writeText("CURRENT-ACTIVE") }
        val mainShmOnly = File("${activeShmOnly.path}.pre_restore_bak").apply { writeText("MAIN-DATA") }
        val shmOnly = File("${activeShmOnly.path}-shm.pre_restore_bak").apply { writeText("SHM-DATA") }
        val shmRes = AtomicDatabaseSwapper().recoverFromRescueBackup(
            activeDbFile = activeShmOnly,
            closeActiveDb = {},
            reopenActiveDb = { DomainResult.Success(buildMemoryVerifiedDb()) },
            rescueIntegrityAndReadabilityVerifier = { DomainResult.Success(Unit) }
        )
        assertTrue(shmRes is RescueRecoveryResult.CriticalFailure)
        assertEquals("RESCUE_AMBIGUOUS_STATE", (shmRes as RescueRecoveryResult.CriticalFailure).stage)
        assertTrue(mainShmOnly.exists())
        assertTrue(shmOnly.exists())
        assertEquals("CURRENT-ACTIVE", activeShmOnly.readText())

        // Case C: 0-byte empty main
        val dirZero = createDir("ambiguous_zero")
        val activeZero = File(dirZero, "pos.db").apply { writeText("CURRENT-ACTIVE") }
        val zeroMain = File("${activeZero.path}.pre_restore_bak").apply { writeBytes(ByteArray(0)) }
        val zeroRes = AtomicDatabaseSwapper().recoverFromRescueBackup(
            activeDbFile = activeZero,
            closeActiveDb = {},
            reopenActiveDb = { DomainResult.Success(buildMemoryVerifiedDb()) },
            rescueIntegrityAndReadabilityVerifier = { DomainResult.Success(Unit) }
        )
        assertTrue(zeroRes is RescueRecoveryResult.CriticalFailure)
        assertEquals("RESCUE_AMBIGUOUS_STATE", (zeroRes as RescueRecoveryResult.CriticalFailure).stage)
        assertTrue(zeroMain.exists())

        // Case D: Corrupted/unreadable rescue main fails pre-recovery verifier before closing/touching active DB
        val dirCorrupt = createDir("corrupt_main")
        val activeCorrupt = File(dirCorrupt, "pos.db").apply { writeText("CURRENT-ACTIVE") }
        val corruptMain = File("${activeCorrupt.path}.pre_restore_bak").apply { writeText("CORRUPT-BYTES") }
        val corruptWal = File("${activeCorrupt.path}-wal.pre_restore_bak").apply { writeText("CORRUPT-WAL") }
        var closedOnCorrupt = false
        val corruptRes = AtomicDatabaseSwapper().recoverFromRescueBackup(
            activeDbFile = activeCorrupt,
            closeActiveDb = { closedOnCorrupt = true },
            reopenActiveDb = { DomainResult.Success(buildMemoryVerifiedDb()) },
            rescueIntegrityAndReadabilityVerifier = { stagedMain ->
                assertTrue("Verifier must inspect isolated staged copy, not backupMain directly", stagedMain != corruptMain)
                assertTrue(File("${stagedMain.path}-wal").exists())
                DomainResult.Failure(ErrorCode.RESTORE_VALIDATION_FAILED, "File bukan SQLite yang valid")
            }
        )
        assertTrue(corruptRes is RescueRecoveryResult.CriticalFailure)
        assertEquals("RESCUE_PRE_VERIFY_FAILED", (corruptRes as RescueRecoveryResult.CriticalFailure).stage)
        assertFalse("Must NOT close active DB when pre-verification fails", closedOnCorrupt)
        assertTrue(corruptMain.exists())
        assertEquals("CORRUPT-BYTES", corruptMain.readText())
        assertTrue(corruptWal.exists())
        assertEquals("CORRUPT-WAL", corruptWal.readText())
        assertEquals("CURRENT-ACTIVE", activeCorrupt.readText())
    }

    @Test
    fun testRescueRecoveryReopensAndVerifiesBeforeCleaningUpAndReconcilesSidecars() {
        val dir = createDir("recover_success")
        val active = File(dir, "pos.db").apply { writeText("BROKEN-ACTIVE") }
        val wal = File("${active.path}-wal").apply { writeText("STRAY-BROKEN-WAL") }
        val shm = File("${active.path}-shm").apply { writeText("STRAY-BROKEN-SHM") }
        val backupMain = File("${active.path}.pre_restore_bak").apply { writeText("VERIFIED-OLD-MAIN") }
        val backupWal = File("${active.path}-wal.pre_restore_bak").apply { writeText("VERIFIED-OLD-WAL") }
        val backupShm = File("${active.path}-shm.pre_restore_bak").apply { writeText("VERIFIED-OLD-SHM") }

        val recoveredDb = buildMemoryVerifiedDb(storeName = "Toko Pulih")
        var rescuePresentDuringReopen = false
        var rescuePresentDuringReadabilityCheck = false
        val swapper = AtomicDatabaseSwapper(
            fileOps = DefaultSwapFileOperations,
            readabilityVerifier = { db ->
                rescuePresentDuringReadabilityCheck =
                    backupMain.exists() && backupWal.exists() && backupShm.exists()
                AtomicDatabaseSwapper.defaultVerifyPostRestoreReadability(db)
            }
        )

        val result = swapper.recoverFromRescueBackup(
            activeDbFile = active,
            closeActiveDb = {},
            reopenActiveDb = {
                rescuePresentDuringReopen =
                    backupMain.exists() && backupWal.exists() && backupShm.exists()
                DomainResult.Success(recoveredDb)
            },
            rescueIntegrityAndReadabilityVerifier = { stagedMain ->
                assertEquals("VERIFIED-OLD-MAIN", stagedMain.readText())
                assertEquals("VERIFIED-OLD-WAL", File("${stagedMain.path}-wal").readText())
                assertEquals("VERIFIED-OLD-SHM", File("${stagedMain.path}-shm").readText())
                DomainResult.Success(Unit)
            }
        )

        assertTrue(result is RescueRecoveryResult.Recovered)
        assertTrue("Rescue files must still exist when reopening DB", rescuePresentDuringReopen)
        assertTrue("Rescue files must still exist during post-reopen verification", rescuePresentDuringReadabilityCheck)
        assertEquals("VERIFIED-OLD-MAIN", active.readText())
        assertEquals("VERIFIED-OLD-WAL", wal.readText())
        assertEquals("VERIFIED-OLD-SHM", shm.readText())
        // Rescue files are deleted ONLY after reopen + verification passed
        assertFalse(backupMain.exists())
        assertFalse(backupWal.exists())
        assertFalse(backupShm.exists())

        // Also verify stray active WAL/SHM are removed when valid rescue has NO sidecars
        val dirNoSidecar = createDir("recover_no_sidecar")
        val active2 = File(dirNoSidecar, "pos.db").apply { writeText("BROKEN-2") }
        val strayWal2 = File("${active2.path}-wal").apply { writeText("MISMATCHED-WAL") }
        val strayShm2 = File("${active2.path}-shm").apply { writeText("MISMATCHED-SHM") }
        val backupMain2 = File("${active2.path}.pre_restore_bak").apply { writeText("CLEAN-MAIN-ONLY") }
        val recoveredDb2 = buildMemoryVerifiedDb(storeName = "Toko Tanpa Sidecar")

        val res2 = AtomicDatabaseSwapper().recoverFromRescueBackup(
            activeDbFile = active2,
            closeActiveDb = {},
            reopenActiveDb = { DomainResult.Success(recoveredDb2) },
            rescueIntegrityAndReadabilityVerifier = { DomainResult.Success(Unit) }
        )

        assertTrue(res2 is RescueRecoveryResult.Recovered)
        assertEquals("CLEAN-MAIN-ONLY", active2.readText())
        assertFalse("Stray mismatched WAL must be removed", strayWal2.exists())
        assertFalse("Stray mismatched SHM must be removed", strayShm2.exists())
        assertFalse(backupMain2.exists())
    }

    @Test
    fun testRescueRecoveryFailureStatesAlwaysPreserveAllRescueFiles() {
        // Case A: Copy main fails
        val dirCopyFail = createDir("recover_copy_fail")
        val activeA = File(dirCopyFail, "pos.db").apply { writeText("ACTIVE-A") }
        val bakMainA = File("${activeA.path}.pre_restore_bak").apply { writeText("RESCUE-MAIN-A") }
        val bakWalA = File("${activeA.path}-wal.pre_restore_bak").apply { writeText("RESCUE-WAL-A") }
        val bakShmA = File("${activeA.path}-shm.pre_restore_bak").apply { writeText("RESCUE-SHM-A") }
        val copyFailOps = FaultInjectingSwapFileOps(
            onCopy = { src, dst ->
                if (src == bakMainA && dst == activeA) {
                    DomainResult.Failure(ErrorCode.STORAGE_FULL, "Disk penuh")
                } else {
                    null
                }
            }
        )
        val resCopyFail = AtomicDatabaseSwapper(
            copyFailOps,
            AtomicDatabaseSwapper.Companion::defaultVerifyPostRestoreReadability
        ).recoverFromRescueBackup(
            activeDbFile = activeA,
            closeActiveDb = {},
            reopenActiveDb = { DomainResult.Success(buildMemoryVerifiedDb()) },
            rescueIntegrityAndReadabilityVerifier = { DomainResult.Success(Unit) }
        )
        assertTrue(resCopyFail is RescueRecoveryResult.CriticalFailure)
        assertEquals("RESCUE_COPY_MAIN_FAILED", (resCopyFail as RescueRecoveryResult.CriticalFailure).stage)
        assertTrue(bakMainA.exists() && bakWalA.exists() && bakShmA.exists())
        assertEquals("RESCUE-MAIN-A", bakMainA.readText())

        // Case B: Reopen fails
        val dirReopenFail = createDir("recover_reopen_fail")
        val activeB = File(dirReopenFail, "pos.db").apply { writeText("ACTIVE-B") }
        val bakMainB = File("${activeB.path}.pre_restore_bak").apply { writeText("RESCUE-MAIN-B") }
        val bakWalB = File("${activeB.path}-wal.pre_restore_bak").apply { writeText("RESCUE-WAL-B") }
        val resReopenFail = AtomicDatabaseSwapper().recoverFromRescueBackup(
            activeDbFile = activeB,
            closeActiveDb = {},
            reopenActiveDb = { DomainResult.Failure(ErrorCode.DATABASE_WRITE_FAILED, "Open gagal") },
            rescueIntegrityAndReadabilityVerifier = { DomainResult.Success(Unit) }
        )
        assertTrue(resReopenFail is RescueRecoveryResult.CriticalFailure)
        assertEquals("RESCUE_REOPEN_ACTIVE_FAILED", (resReopenFail as RescueRecoveryResult.CriticalFailure).stage)
        assertTrue(bakMainB.exists() && bakWalB.exists())

        // Case C: Post-reopen readability verification fails
        val dirVerifyFail = createDir("recover_post_verify_fail")
        val activeC = File(dirVerifyFail, "pos.db").apply { writeText("ACTIVE-C") }
        val bakMainC = File("${activeC.path}.pre_restore_bak").apply { writeText("RESCUE-MAIN-C") }
        val bakWalC = File("${activeC.path}-wal.pre_restore_bak").apply { writeText("RESCUE-WAL-C") }
        val unreadableDb = Room.inMemoryDatabaseBuilder(context, PosParfumDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        openedDbs += unreadableDb
        val resVerifyFail = AtomicDatabaseSwapper().recoverFromRescueBackup(
            activeDbFile = activeC,
            closeActiveDb = {},
            reopenActiveDb = { DomainResult.Success(unreadableDb) },
            rescueIntegrityAndReadabilityVerifier = { DomainResult.Success(Unit) }
        )
        assertTrue(resVerifyFail is RescueRecoveryResult.CriticalFailure)
        assertEquals("RESCUE_POST_VERIFY_FAILED", (resVerifyFail as RescueRecoveryResult.CriticalFailure).stage)
        assertFalse(unreadableDb.isOpen)
        assertTrue(bakMainC.exists() && bakWalC.exists())
    }

    @Test
    fun testEndToEndCriticalRollbackPreservesRescueBlocksNewRestoreAllowsSafeRecoveryThenCleanRestore() = runBlocking {
        val dbDir = createDir("e2e_rescue")
        val dbFile = File(dbDir, "e2e_rescue.db")
        val walFile = File("${dbFile.path}-wal")
        val backupMain = File("${dbFile.path}.pre_restore_bak")
        val backupWal = File("${dbFile.path}-wal.pre_restore_bak")

        var currentDb = openRealFileDb(dbFile)
        val tenantId = "tenant-rescue"
        val ownerId = "owner-rescue"
        val cashierId = "cashier-rescue"
        val fingerprint = "fp-rescue"
        val now = 1_770_000_000_000L

        currentDb.withTransaction {
            currentDb.tenantCoreDao().insertTenant(
                TenantEntity(tenantId, "KODE-R", "Toko Snapshot Awal", "Owner", "083333", TenantStatus.ACTIVE, now, now, now)
            )
            currentDb.tenantCoreDao().insertUser(
                AppUserEntity(ownerId, tenantId, "Owner", UserRole.OWNER, 1, now, now)
            )
            currentDb.tenantCoreDao().insertUser(
                AppUserEntity(cashierId, tenantId, "Kasir", UserRole.CASHIER, 1, now, now)
            )
            currentDb.onboardingLicenseDao().insertDeviceBinding(
                DeviceBindingEntity("db-r", tenantId, fingerprint, "ACTIVE", now, null, "REF-R", now)
            )
        }

        val crypto = BackupArchiveCrypto()
        val envelopeStore = NoBackupFileRecoveryKeyEnvelopeStore(context)
        val generationStore = LocalBackupGenerationStore(context, crypto)
        val testBridge = PlainSqliteTestBridge(context, activeDbFile = dbFile)

        var injectRollbackWalFail = true
        val fileOps = FaultInjectingSwapFileOps(
            onCopy = { src, dst ->
                if (injectRollbackWalFail && src == backupWal && dst == walFile) {
                    DomainResult.Failure(ErrorCode.DATABASE_WRITE_FAILED, "Injected rollback WAL failure")
                } else {
                    null
                }
            }
        )
        val swapper = AtomicDatabaseSwapper(fileOps, AtomicDatabaseSwapper.Companion::defaultVerifyPostRestoreReadability)

        val ownerSession = SessionContext(
            tenantId = TenantId(tenantId),
            userId = UserId(ownerId),
            role = UserRole.OWNER,
            deviceId = DeviceId("dev-r"),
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
        val cashierSession = ownerSession.copy(
            userId = UserId(cashierId),
            role = UserRole.CASHIER,
            effectivePermissions = emptySet()
        )

        var repoTime = now
        val repo = RoomBackupRepository(
            activeDatabaseProvider = { currentDb },
            activeDbFileProvider = { dbFile },
            closeActiveDatabase = {
                if (currentDb.isOpen) currentDb.close()
                if (!walFile.exists()) walFile.writeText("")
            },
            reopenActiveDatabase = {
                val reopened = openRealFileDb(dbFile)
                currentDb = reopened
                DomainResult.Success(reopened)
            },
            localDeviceKeyResolver = { DomainResult.Success(ByteArray(32) { 0x44 }) },
            onDatabaseSwapped = { newDb -> currentDb = newDb },
            crypto = crypto,
            envelopeStore = envelopeStore,
            generationStore = generationStore,
            snapshotBridge = testBridge,
            swapper = swapper,
            deviceFingerprintProvider = object : DeviceFingerprintProvider {
                override fun currentDeviceId(): DeviceId = DeviceId("dev-r")
                override fun currentDeviceFingerprint(): String = fingerprint
            },
            clockProvider = ClockProvider { repoTime },
            appVersion = "1.0.0"
        )

        val setup = (repo.initializeRecoveryKeyOnce(ownerSession) as DomainResult.Success).data
        val recoveryKey = setup.copyDisplayKey()
        setup.wipe()
        val backupMeta = (repo.createBackup(ownerSession, BackupTrigger.MANUAL) as DomainResult.Success).data
        val archiveBytes = (generationStore.readGenerationBytes(backupMeta.backupId) as DomainResult.Success).data

        // Update live DB to "Toko Terbaru" before failing restore + rollback
        repoTime += 1_000L
        currentDb.openHelper.writableDatabase.execSQL(
            "UPDATE `tenant` SET `store_name` = 'Toko Terbaru' WHERE `id` = ?",
            arrayOf(tenantId)
        )
        testBridge.onPrepareHook = { stagedOut ->
            testBridge.installSqliteTrigger(
                stagedOut,
                """
                CREATE TRIGGER `fail_commit_meta`
                BEFORE INSERT ON `app_metadata`
                WHEN NEW.`key` = '${BackupConstants.META_LAST_RESTORE_STATUS}' AND NEW.`value` = 'SUCCEEDED'
                BEGIN
                    SELECT RAISE(ABORT, 'INJECTED_COMMIT_FAILURE');
                END;
                """.trimIndent()
            )
        }

        // 1. Trigger failed restore + failed rollback -> rescue files preserved!
        val critRes = repo.restoreFromBackup(
            session = ownerSession,
            source = BackupSource.ExternalArchive(archiveBytes, "fail-crit.posbak"),
            recoveryKey = recoveryKey.copyOf()
        )
        assertTrue(critRes is DomainResult.Failure)
        assertTrue((critRes as DomainResult.Failure).safeMessage.contains("KRITIS"))
        assertTrue(backupMain.exists())
        assertTrue(backupWal.exists())
        assertTrue(repo.inspectRescueBackupStatus() is RescueBackupInspectionResult.PresentValidForRecovery)

        // 2. Subsequent restore MUST be rejected & rescue files MUST remain untouched!
        repoTime += 1_000L
        testBridge.onPrepareHook = null
        injectRollbackWalFail = false
        val bakMainBytesBeforeRetry = backupMain.readBytes()
        val bakWalBytesBeforeRetry = backupWal.readBytes()

        val blockedRestoreRes = repo.restoreFromBackup(
            session = ownerSession,
            source = BackupSource.ExternalArchive(archiveBytes, "blocked-second.posbak"),
            recoveryKey = recoveryKey.copyOf()
        )
        assertTrue(blockedRestoreRes is DomainResult.Failure)
        assertEquals(ErrorCode.RESTORE_VALIDATION_FAILED, (blockedRestoreRes as DomainResult.Failure).code)
        assertTrue(backupMain.exists())
        assertTrue(backupWal.exists())
        assertTrue(bakMainBytesBeforeRetry.contentEquals(backupMain.readBytes()))
        assertTrue(bakWalBytesBeforeRetry.contentEquals(backupWal.readBytes()))

        // 3. Domain authorization: CASHIER cannot execute rescue recovery
        val recoverUseCase = RecoverPendingRescueBackupUseCase(repo)
        val cashierDenyRes = recoverUseCase.execute(cashierSession)
        assertTrue(cashierDenyRes is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (cashierDenyRes as DomainResult.Failure).code)
        assertTrue(backupMain.exists())
        assertTrue(backupWal.exists())

        // 4. Safe OWNER rescue recovery verifies rescue DB, restores "Toko Terbaru", reopens & verifies, then cleans rescue files
        repoTime += 1_000L
        val recoverRes = recoverUseCase.execute(ownerSession)
        assertTrue(recoverRes is DomainResult.Success)
        val recoverReport = (recoverRes as DomainResult.Success).data
        assertTrue(recoverReport.cleanedUpRescueFiles)
        assertFalse(backupMain.exists())
        assertFalse(backupWal.exists())
        assertTrue(currentDb.isOpen)
        assertEquals("Toko Terbaru", currentDb.tenantCoreDao().getTenantById(tenantId)?.storeName)
        assertTrue(repo.inspectRescueBackupStatus() is RescueBackupInspectionResult.NonePresent)

        // 5. Clean state without rescue backups: normal restore now succeeds cleanly!
        repoTime += 1_000L
        val cleanRestoreRes = repo.restoreFromBackup(
            session = ownerSession,
            source = BackupSource.ExternalArchive(archiveBytes, "clean-final.posbak"),
            recoveryKey = recoveryKey.copyOf()
        )
        assertTrue(cleanRestoreRes is DomainResult.Success)
        assertTrue(currentDb.isOpen)
        assertEquals("Toko Snapshot Awal", currentDb.tenantCoreDao().getTenantById(tenantId)?.storeName)
        assertFalse(backupMain.exists())
        assertFalse(backupWal.exists())
        recoveryKey.fill('\u0000')
    }

    @Test
    fun testRepositoryRescueRecoveryRejectsCorruptedRescueFileAndPreservesFiles() = runBlocking {
        val dbDir = createDir("e2e_corrupt_rescue")
        val dbFile = File(dbDir, "e2e_corrupt.db")
        val backupMain = File("${dbFile.path}.pre_restore_bak").apply { writeText("NOT-A-VALID-SQLITE-FILE") }
        val backupWal = File("${dbFile.path}-wal.pre_restore_bak").apply { writeText("STALE-WAL-BYTES") }

        val activeDb = openRealFileDb(dbFile)
        val tenantId = "tenant-corrupt"
        val ownerId = "owner-corrupt"
        val now = 1_770_100_000_000L
        activeDb.withTransaction {
            activeDb.tenantCoreDao().insertTenant(
                TenantEntity(tenantId, "KODE-C", "Toko Aktif Utuh", "Owner", "084444", TenantStatus.ACTIVE, now, now, now)
            )
            activeDb.tenantCoreDao().insertUser(
                AppUserEntity(ownerId, tenantId, "Owner", UserRole.OWNER, 1, now, now)
            )
        }

        val crypto = BackupArchiveCrypto()
        val repo = RoomBackupRepository(
            activeDatabaseProvider = { activeDb },
            activeDbFileProvider = { dbFile },
            closeActiveDatabase = {
                if (activeDb.isOpen) activeDb.close()
            },
            reopenActiveDatabase = { DomainResult.Success(activeDb) },
            localDeviceKeyResolver = { DomainResult.Success(ByteArray(32) { 0x66 }) },
            onDatabaseSwapped = {},
            crypto = crypto,
            envelopeStore = NoBackupFileRecoveryKeyEnvelopeStore(context),
            generationStore = LocalBackupGenerationStore(context, crypto),
            snapshotBridge = PlainSqliteTestBridge(context, activeDbFile = dbFile),
            deviceFingerprintProvider = object : DeviceFingerprintProvider {
                override fun currentDeviceId(): DeviceId = DeviceId("dev-c")
                override fun currentDeviceFingerprint(): String = "fp-c"
            },
            clockProvider = ClockProvider { now },
            appVersion = "1.0.0"
        )

        val ownerSession = SessionContext(
            tenantId = TenantId(tenantId),
            userId = UserId(ownerId),
            role = UserRole.OWNER,
            deviceId = DeviceId("dev-c"),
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

        val recoverRes = repo.recoverPendingRescueBackup(ownerSession)
        assertTrue(recoverRes is DomainResult.Failure)
        assertTrue((recoverRes as DomainResult.Failure).safeMessage.contains("KRITIS"))
        assertTrue("Active DB must remain open and untouched", activeDb.isOpen)
        assertEquals("Toko Aktif Utuh", activeDb.tenantCoreDao().getTenantById(tenantId)?.storeName)
        assertTrue(backupMain.exists())
        assertEquals("NOT-A-VALID-SQLITE-FILE", backupMain.readText())
        assertTrue(backupWal.exists())
        assertEquals("STALE-WAL-BYTES", backupWal.readText())
    }

    private class PlainSqliteTestBridge(
        private val context: Context,
        private val activeDbFile: File
    ) : DatabaseSnapshotBridge {
        var onPrepareHook: ((File) -> Unit)? = null

        override fun generateSnapshotKey(): ByteArray = ByteArray(32) { 0x55 }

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
            return try {
                val factory = FrameworkSQLiteOpenHelperFactory()
                val version = SQLiteDatabase.openDatabase(
                    stagingFile.canonicalPath,
                    null,
                    SQLiteDatabase.OPEN_READONLY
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
                DomainResult.Success(helper.writableDatabase)
            } catch (_: Exception) {
                DomainResult.Failure(
                    code = ErrorCode.RESTORE_VALIDATION_FAILED,
                    safeMessage = "Database tidak dapat dibuka.",
                    retryable = false
                )
            }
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
