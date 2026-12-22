package com.sumberbarokah.posparfumrefill.data.repository

import androidx.room.withTransaction
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppMetadataEntity
import com.sumberbarokah.posparfumrefill.data.local.migration.DatabaseMigrations
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.backup.AutoBackupOutcome
import com.sumberbarokah.posparfumrefill.domain.backup.BackupAuditAction
import com.sumberbarokah.posparfumrefill.domain.backup.BackupConstants
import com.sumberbarokah.posparfumrefill.domain.backup.BackupExportResult
import com.sumberbarokah.posparfumrefill.domain.backup.BackupMetadata
import com.sumberbarokah.posparfumrefill.domain.backup.BackupRepository
import com.sumberbarokah.posparfumrefill.domain.backup.BackupSource
import com.sumberbarokah.posparfumrefill.domain.backup.BackupStatusSummary
import com.sumberbarokah.posparfumrefill.domain.backup.BackupTrigger
import com.sumberbarokah.posparfumrefill.domain.backup.RecoveryKeySetupResult
import com.sumberbarokah.posparfumrefill.domain.backup.RecoveryKeyStatus
import com.sumberbarokah.posparfumrefill.domain.backup.RescueBackupRecoveryReport
import com.sumberbarokah.posparfumrefill.domain.backup.RestoreValidationReport
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.domain.tenant.DeviceFingerprintProvider
import com.sumberbarokah.posparfumrefill.platform.backup.AtomicDatabaseSwapper
import com.sumberbarokah.posparfumrefill.platform.backup.AtomicSwapResult
import com.sumberbarokah.posparfumrefill.platform.backup.BackupArchiveCrypto
import com.sumberbarokah.posparfumrefill.platform.backup.BackupIoErrors
import com.sumberbarokah.posparfumrefill.platform.backup.DatabaseSnapshotBridge
import com.sumberbarokah.posparfumrefill.platform.backup.LocalBackupGenerationStore
import com.sumberbarokah.posparfumrefill.platform.backup.RecoveryKeyEnvelopeStore
import com.sumberbarokah.posparfumrefill.platform.backup.RescueBackupInspectionResult
import com.sumberbarokah.posparfumrefill.platform.backup.RescueRecoveryResult
import com.sumberbarokah.posparfumrefill.platform.backup.RollbackOutcome
import com.sumberbarokah.posparfumrefill.platform.backup.RoomStagingDatabaseValidator
import com.sumberbarokah.posparfumrefill.platform.backup.SecureFileWiper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.UUID

/**
 * Implementasi Backup, Export SAF, dan Staging Restore T13.
 *
 * Aturan keamanan keras:
 * - Tidak pernah menyimpan Recovery Key OWNER di database, app_metadata, audit_log, log, atau backup.
 * - Tidak pernah mengekspor Android Keystore key atau kunci database operasional.
 * - Tidak pernah meninggalkan salinan database plaintext di disk (temp & staging selalu di-wipe).
 * - Tidak pernah diam-diam membuat ulang Recovery Key bila sudah diinisialisasi.
 * - Restore selalu melalui staging DB + validasi lengkap sebelum swap atomik.
 * - Restore ke perangkat berbeda TIDAK mengaktifkan perangkat baru.
 */
class RoomBackupRepository(
    private val activeDatabaseProvider: () -> PosParfumDatabase,
    private val activeDbFileProvider: () -> File,
    private val closeActiveDatabase: () -> Unit,
    private val reopenActiveDatabase: () -> DomainResult<PosParfumDatabase>,
    private val localDeviceKeyResolver: (databaseExists: Boolean) -> DomainResult<ByteArray>,
    private val onDatabaseSwapped: (PosParfumDatabase) -> Unit,
    private val crypto: BackupArchiveCrypto,
    private val envelopeStore: RecoveryKeyEnvelopeStore,
    private val generationStore: LocalBackupGenerationStore,
    private val snapshotBridge: DatabaseSnapshotBridge,
    private val validator: RoomStagingDatabaseValidator = RoomStagingDatabaseValidator(snapshotBridge),
    private val swapper: AtomicDatabaseSwapper = AtomicDatabaseSwapper(),
    private val deviceFingerprintProvider: DeviceFingerprintProvider,
    private val clockProvider: ClockProvider,
    private val appVersion: String,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) : BackupRepository {

    private val mutex = Mutex()

    init {
        generationStore.cleanupStaleTempFiles()
    }

    override suspend fun getStatus(session: SessionContext): DomainResult<BackupStatusSummary> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                try {
                    val db = activeDatabaseProvider()
                    val dao = db.onboardingLicenseDao()
                    val now = clockProvider.nowEpochMillis()
                    val todayKey = utcDayKey(now)

                    val recoveryInitialized = dao.getMetadata(BackupConstants.META_RECOVERY_KEY_INITIALIZED)?.value == "true" &&
                        envelopeStore.exists()
                    val recoveryKeyId = dao.getMetadata(BackupConstants.META_RECOVERY_KEY_ID)?.value
                    val recoveryInitAt = dao.getMetadata(BackupConstants.META_RECOVERY_KEY_INITIALIZED_AT)?.value?.toLongOrNull()
                    val lastDayKey = dao.getMetadata(BackupConstants.META_LAST_BACKUP_DAY_KEY)?.value
                    val lastWatermark = dao.getMetadata(BackupConstants.META_LAST_BACKUP_WATERMARK)?.value
                    val lastStatus = dao.getMetadata(BackupConstants.META_LAST_BACKUP_STATUS)?.value
                    val lastRestoreAt = dao.getMetadata(BackupConstants.META_LAST_RESTORE_AT)?.value?.toLongOrNull()
                    val lastRestoreStatus = dao.getMetadata(BackupConstants.META_LAST_RESTORE_STATUS)?.value
                    val lastRestoreReauth = dao.getMetadata(BackupConstants.META_LAST_RESTORE_REQUIRES_REAUTH)?.value == "true"

                    val currentWatermark = computeDatabaseChangeWatermark(db, session.tenantId.value)
                    val backups = generationStore.listValidGenerations()
                        .filter { it.tenantId == session.tenantId.value }

                    val hasPendingChanges = lastWatermark == null || currentWatermark != lastWatermark
                    val autoDueToday = recoveryInitialized && hasPendingChanges && lastDayKey != todayKey

                    DomainResult.Success(
                        BackupStatusSummary(
                            recoveryKeyStatus = RecoveryKeyStatus(
                                initialized = recoveryInitialized,
                                keyId = recoveryKeyId,
                                initializedAtEpochMillis = recoveryInitAt
                            ),
                            backups = backups,
                            hasPendingChanges = hasPendingChanges,
                            autoBackupDueToday = autoDueToday,
                            lastBackupStatus = lastStatus,
                            lastRestoreAtEpochMillis = lastRestoreAt,
                            lastRestoreStatus = lastRestoreStatus,
                            lastRestoreRequiresDeviceReauth = lastRestoreReauth,
                            maxGenerations = BackupConstants.MAX_LOCAL_GENERATIONS
                        )
                    )
                } catch (_: Exception) {
                    DomainResult.Failure(
                        code = ErrorCode.DATABASE_WRITE_FAILED,
                        safeMessage = "Gagal membaca status backup lokal.",
                        retryable = true
                    )
                }
            }
        }

    override suspend fun initializeRecoveryKeyOnce(
        session: SessionContext
    ): DomainResult<RecoveryKeySetupResult> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val db = activeDatabaseProvider()
            val dao = db.onboardingLicenseDao()
            val alreadyInitialized =
                dao.getMetadata(BackupConstants.META_RECOVERY_KEY_INITIALIZED)?.value == "true" ||
                    envelopeStore.exists()
            if (alreadyInitialized) {
                return@withLock DomainResult.Failure(
                    code = ErrorCode.IDEMPOTENCY_CONFLICT,
                    safeMessage = "Recovery key OWNER sudah pernah dibuat dan tidak dapat dibuat ulang secara diam-diam.",
                    retryable = false
                )
            }

            val generatedRes = crypto.generateRecoveryKeySetup()
            if (generatedRes is DomainResult.Failure) return@withLock generatedRes
            val generated = (generatedRes as DomainResult.Success).data

            val writeRes = envelopeStore.writeAtomically(generated.envelope)
            if (writeRes is DomainResult.Failure) {
                generated.oneTimeDisplayKey.fill('\u0000')
                return@withLock writeRes
            }

            val now = clockProvider.nowEpochMillis()
            return@withLock try {
                db.withTransaction {
                    dao.upsertMetadata(
                        AppMetadataEntity(
                            key = BackupConstants.META_RECOVERY_KEY_INITIALIZED,
                            value = "true",
                            updatedAt = now
                        )
                    )
                    dao.upsertMetadata(
                        AppMetadataEntity(
                            key = BackupConstants.META_RECOVERY_KEY_ID,
                            value = generated.envelope.keyId,
                            updatedAt = now
                        )
                    )
                    dao.upsertMetadata(
                        AppMetadataEntity(
                            key = BackupConstants.META_RECOVERY_KEY_INITIALIZED_AT,
                            value = now.toString(),
                            updatedAt = now
                        )
                    )
                    AuditHashChain.append(
                        dao = dao,
                        tenantId = session.tenantId.value,
                        actorUserId = session.userId.value,
                        action = BackupAuditAction.RECOVERY_KEY_INITIALIZED.code,
                        objectType = "BACKUP_SECURITY",
                        objectId = generated.envelope.keyId,
                        reason = "INITIAL_ONE_TIME_SETUP",
                        changeSummary = "recovery_key_initialized=true;key_id=${generated.envelope.keyId}",
                        occurredAt = now,
                        idGenerator = idGenerator
                    )
                }
                DomainResult.Success(
                    RecoveryKeySetupResult(
                        keyId = generated.envelope.keyId,
                        initializedAtEpochMillis = now,
                        oneTimeDisplayKey = generated.oneTimeDisplayKey
                    )
                )
            } catch (_: Exception) {
                generated.oneTimeDisplayKey.fill('\u0000')
                DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Gagal menyimpan status inisialisasi recovery key ke database.",
                    retryable = false
                )
            }
        }
    }

    override suspend fun runAutoBackupIfDue(
        session: SessionContext
    ): DomainResult<AutoBackupOutcome> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val db = activeDatabaseProvider()
            val dao = db.onboardingLicenseDao()
            val now = clockProvider.nowEpochMillis()
            val todayKey = utcDayKey(now)

            val recoveryInitialized =
                dao.getMetadata(BackupConstants.META_RECOVERY_KEY_INITIALIZED)?.value == "true" &&
                    envelopeStore.exists()
            if (!recoveryInitialized) {
                return@withLock DomainResult.Success(
                    AutoBackupOutcome(
                        executed = false,
                        skippedReason = "RECOVERY_KEY_NOT_INITIALIZED"
                    )
                )
            }

            val lastDayKey = dao.getMetadata(BackupConstants.META_LAST_BACKUP_DAY_KEY)?.value
            if (lastDayKey == todayKey) {
                return@withLock DomainResult.Success(
                    AutoBackupOutcome(
                        executed = false,
                        skippedReason = "ALREADY_BACKED_UP_TODAY"
                    )
                )
            }

            val lastWatermark = dao.getMetadata(BackupConstants.META_LAST_BACKUP_WATERMARK)?.value
            val currentWatermark = computeDatabaseChangeWatermark(db, session.tenantId.value)
            if (lastWatermark != null && currentWatermark == lastWatermark) {
                return@withLock DomainResult.Success(
                    AutoBackupOutcome(
                        executed = false,
                        skippedReason = "NO_CHANGES_SINCE_LAST_BACKUP"
                    )
                )
            }

            return@withLock when (val res = performBackupLocked(session, BackupTrigger.AUTO_DAILY)) {
                is DomainResult.Success -> DomainResult.Success(
                    AutoBackupOutcome(executed = true, backup = res.data)
                )
                is DomainResult.Failure -> res
            }
        }
    }

    override suspend fun createBackup(
        session: SessionContext,
        trigger: BackupTrigger
    ): DomainResult<BackupMetadata> = withContext(Dispatchers.IO) {
        mutex.withLock {
            performBackupLocked(session, trigger)
        }
    }

    private suspend fun performBackupLocked(
        session: SessionContext,
        trigger: BackupTrigger
    ): DomainResult<BackupMetadata> {
        val db = activeDatabaseProvider()
        val dao = db.onboardingLicenseDao()
        val now = clockProvider.nowEpochMillis()
        val backupId = "bk-${now}-${idGenerator().take(8)}"

        val envelopeRes = envelopeStore.read()
        if (envelopeRes is DomainResult.Failure) {
            recordBackupFailureAudit(
                db = db,
                session = session,
                backupId = backupId,
                trigger = trigger,
                errorCode = envelopeRes.code,
                now = now
            )
            return envelopeRes
        }
        val envelope = (envelopeRes as DomainResult.Success).data

        val tempSnapshot = generationStore.newStagingFile(prefix = "snap_$backupId", suffix = ".db")
        val ephemeralKey = snapshotBridge.generateSnapshotKey()
        var snapshotBytes: ByteArray? = null
        return try {
            val watermark = computeDatabaseChangeWatermark(db, session.tenantId.value)
            val snapRes = snapshotBridge.exportConsistentSnapshot(
                activeDatabase = db,
                targetFile = tempSnapshot,
                ephemeralKeyBytes = ephemeralKey
            )
            if (snapRes is DomainResult.Failure) {
                recordBackupFailureAudit(db, session, backupId, trigger, snapRes.code, now)
                return snapRes
            }

            snapshotBytes = tempSnapshot.readBytes()
            val fileName = "${backupId}.${BackupConstants.ARCHIVE_EXTENSION}"
            val currentFingerprint = deviceFingerprintProvider.currentDeviceFingerprint()
            val deviceFpHash = BackupArchiveCrypto.sha256Hex(currentFingerprint.toByteArray(StandardCharsets.UTF_8))

            val encryptedRes = crypto.encryptArchive(
                envelope = envelope,
                backupId = backupId,
                tenantId = session.tenantId.value,
                deviceFingerprintHash = deviceFpHash,
                appVersion = appVersion,
                schemaVersion = DatabaseMigrations.CURRENT_SCHEMA_VERSION,
                createdAtEpochMillis = now,
                trigger = trigger,
                changeWatermark = watermark,
                fileName = fileName,
                ephemeralDbKey = ephemeralKey,
                databaseBytes = snapshotBytes
            )
            if (encryptedRes is DomainResult.Failure) {
                recordBackupFailureAudit(db, session, backupId, trigger, encryptedRes.code, now)
                return encryptedRes
            }
            val (metadata, archiveBytes) = (encryptedRes as DomainResult.Success).data

            val writeRes = generationStore.writeVerifiedGeneration(metadata, archiveBytes)
            if (writeRes is DomainResult.Failure) {
                recordBackupFailureAudit(db, session, backupId, trigger, writeRes.code, now)
                return writeRes
            }

            val dayKey = utcDayKey(now)
            val auditAction = if (trigger == BackupTrigger.AUTO_DAILY) {
                BackupAuditAction.BACKUP_AUTO_CREATED.code
            } else {
                BackupAuditAction.BACKUP_MANUAL_CREATED.code
            }
            db.withTransaction {
                dao.upsertMetadata(AppMetadataEntity(BackupConstants.META_LAST_BACKUP_ID, backupId, now))
                dao.upsertMetadata(AppMetadataEntity(BackupConstants.META_LAST_BACKUP_AT, now.toString(), now))
                dao.upsertMetadata(AppMetadataEntity(BackupConstants.META_LAST_BACKUP_DAY_KEY, dayKey, now))
                dao.upsertMetadata(AppMetadataEntity(BackupConstants.META_LAST_BACKUP_WATERMARK, watermark, now))
                dao.upsertMetadata(AppMetadataEntity(BackupConstants.META_LAST_BACKUP_STATUS, "SUCCEEDED", now))
                AuditHashChain.append(
                    dao = dao,
                    tenantId = session.tenantId.value,
                    actorUserId = session.userId.value,
                    action = auditAction,
                    objectType = "BACKUP",
                    objectId = backupId,
                    reason = trigger.name,
                    changeSummary = "schema_v=${metadata.schemaVersion};size=${archiveBytes.size};trigger=${trigger.name}",
                    occurredAt = now,
                    idGenerator = idGenerator
                )
            }
            DomainResult.Success(metadata)
        } catch (ex: Exception) {
            val code = if (BackupIoErrors.isStorageFull(ex)) ErrorCode.STORAGE_FULL else ErrorCode.BACKUP_INVALID
            recordBackupFailureAudit(db, session, backupId, trigger, code, now)
            DomainResult.Failure(
                code = code,
                safeMessage = if (code == ErrorCode.STORAGE_FULL) {
                    "Ruang penyimpanan penuh. Backup sebelumnya tetap aman."
                } else {
                    "Gagal menyelesaikan proses backup terenkripsi. Database aktif tetap aman."
                },
                retryable = code == ErrorCode.STORAGE_FULL
            )
        } finally {
            ephemeralKey.fill(0)
            snapshotBytes?.fill(0)
            SecureFileWiper.wipeAndDelete(tempSnapshot)
        }
    }

    override suspend fun exportBackup(
        session: SessionContext,
        backupId: String?,
        writer: (ByteArray) -> DomainResult<Long>
    ): DomainResult<BackupExportResult> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val db = activeDatabaseProvider()
            val dao = db.onboardingLicenseDao()
            val now = clockProvider.nowEpochMillis()

            val targetMeta: BackupMetadata = if (backupId != null) {
                generationStore.listValidGenerations()
                    .firstOrNull { it.backupId == backupId && it.tenantId == session.tenantId.value }
                    ?: return@withLock DomainResult.Failure(
                        code = ErrorCode.BACKUP_INVALID,
                        safeMessage = "Generasi backup yang dipilih tidak ditemukan untuk toko aktif.",
                        retryable = false
                    )
            } else {
                generationStore.listValidGenerations()
                    .firstOrNull { it.tenantId == session.tenantId.value }
                    ?: run {
                        // In Recovery Mode / fresh export, create a verified local backup first if recovery key exists
                        val createRes = performBackupLocked(session, BackupTrigger.MANUAL)
                        if (createRes is DomainResult.Failure) return@withLock createRes
                        (createRes as DomainResult.Success).data
                    }
            }

            val bytesRes = generationStore.readGenerationBytes(targetMeta.backupId)
            if (bytesRes is DomainResult.Failure) return@withLock bytesRes
            val archiveBytes = (bytesRes as DomainResult.Success).data

            val writeRes = writer(archiveBytes)
            if (writeRes is DomainResult.Failure) return@withLock writeRes
            val bytesWritten = (writeRes as DomainResult.Success).data

            try {
                db.withTransaction {
                    AuditHashChain.append(
                        dao = dao,
                        tenantId = session.tenantId.value,
                        actorUserId = session.userId.value,
                        action = BackupAuditAction.BACKUP_EXPORTED.code,
                        objectType = "BACKUP",
                        objectId = targetMeta.backupId,
                        reason = "SAF_EXPORT",
                        changeSummary = "bytes=$bytesWritten;schema_v=${targetMeta.schemaVersion}",
                        occurredAt = now,
                        idGenerator = idGenerator
                    )
                }
            } catch (_: Exception) {
                // Export already succeeded; do not invalidate exported archive.
            }

            DomainResult.Success(
                BackupExportResult(
                    backupId = targetMeta.backupId,
                    fileName = targetMeta.fileName,
                    bytesWritten = bytesWritten,
                    exportedAtEpochMillis = now
                )
            )
        }
    }

    override suspend fun restoreFromBackup(
        session: SessionContext,
        source: BackupSource,
        recoveryKey: CharArray
    ): DomainResult<RestoreValidationReport> = withContext(Dispatchers.IO) {
        val keyCopy = recoveryKey.copyOf()
        mutex.withLock {
            val now = clockProvider.nowEpochMillis()
            val archiveIdForAudit = when (source) {
                is BackupSource.LocalGeneration -> source.backupId
                is BackupSource.ExternalArchive -> source.displayName.take(64)
            }
            val activeDbFile = activeDbFileProvider()

            // Refuse new restore immediately if rescue backups from an earlier failure exist on disk.
            if (swapper.hasRescueBackups(activeDbFile)) {
                keyCopy.fill('\u0000')
                val rescueNames = when (val inspection = swapper.inspectRescueBackups(activeDbFile)) {
                    is RescueBackupInspectionResult.PresentValidForRecovery ->
                        inspection.existingFiles.joinToString(", ") { it.name }
                    is RescueBackupInspectionResult.Ambiguous ->
                        inspection.existingFiles.joinToString(", ") { it.name }
                    is RescueBackupInspectionResult.NonePresent -> ""
                }
                val failure = DomainResult.Failure(
                    code = ErrorCode.RESTORE_VALIDATION_FAILED,
                    safeMessage = "Ditemukan berkas penyelamatan dari pemulihan sebelumnya ($rescueNames). Restore baru ditolak untuk mencegah kehilangan data permanen. Pulihkan berkas penyelamatan terlebih dahulu.",
                    retryable = false
                )
                val openDb = try {
                    activeDatabaseProvider().takeIf { it.isOpen }
                } catch (_: Throwable) {
                    null
                }
                if (openDb != null) {
                    recordRestoreFailureAudit(openDb, session, archiveIdForAudit, failure.code, now)
                }
                return@withLock failure
            }

            val activeDb = activeDatabaseProvider()
            var decryptedPayload = null as com.sumberbarokah.posparfumrefill.platform.backup.DecryptedBackupPayload?
            var stagingFile: File? = null
            var preparedFile: File? = null
            var localKeyBytes: ByteArray? = null
            var swapAttempted = false
            var swapCommitted = false
            try {
                val archiveBytes = when (source) {
                    is BackupSource.LocalGeneration -> {
                        val res = generationStore.readGenerationBytes(source.backupId)
                        if (res is DomainResult.Failure) {
                            recordRestoreFailureAudit(activeDb, session, archiveIdForAudit, res.code, now)
                            return@withLock res
                        }
                        (res as DomainResult.Success).data
                    }
                    is BackupSource.ExternalArchive -> source.bytes
                }

                // 1. Decrypt & verify archive integrity with OWNER recovery key
                val decryptRes = crypto.decryptAndVerifyArchive(archiveBytes, keyCopy)
                if (decryptRes is DomainResult.Failure) {
                    recordRestoreFailureAudit(activeDb, session, archiveIdForAudit, decryptRes.code, now)
                    return@withLock decryptRes
                }
                decryptedPayload = (decryptRes as DomainResult.Success).data
                val metadata = decryptedPayload.metadata

                // 2. Write decrypted DB bytes strictly to isolated staging dir
                stagingFile = generationStore.newStagingFile(prefix = "restore_stage_${metadata.backupId}", suffix = ".db")
                stagingFile.writeBytes(decryptedPayload.databaseBytes)

                // 3. Open staging DB & run full pre-swap validation suite
                val openRes = snapshotBridge.openStagingDatabase(stagingFile, decryptedPayload.ephemeralDbKey)
                if (openRes is DomainResult.Failure) {
                    recordRestoreFailureAudit(activeDb, session, metadata.backupId, openRes.code, now)
                    return@withLock openRes
                }
                val stagingDb = (openRes as DomainResult.Success).data
                val currentFingerprint = deviceFingerprintProvider.currentDeviceFingerprint()
                val validationRes = try {
                    validator.validateAndPrepareStaging(
                        stagingDb = stagingDb,
                        metadata = metadata,
                        activeTenantId = session.tenantId,
                        currentDeviceFingerprint = currentFingerprint,
                        revokedAtEpochMillis = now
                    )
                } finally {
                    try {
                        stagingDb.close()
                    } catch (_: Throwable) {
                    }
                }
                if (validationRes is DomainResult.Failure) {
                    recordRestoreFailureAudit(activeDb, session, metadata.backupId, validationRes.code, now)
                    return@withLock validationRes
                }
                val outcome = (validationRes as DomainResult.Success).data

                // 4. Re-encrypt staging DB using this device's Android Keystore-wrapped SQLCipher key
                val keyRes = localDeviceKeyResolver(activeDbFile.exists() && activeDbFile.length() > 0L)
                if (keyRes is DomainResult.Failure) {
                    recordRestoreFailureAudit(activeDb, session, metadata.backupId, keyRes.code, now)
                    return@withLock keyRes
                }
                localKeyBytes = (keyRes as DomainResult.Success).data
                preparedFile = generationStore.newStagingFile(prefix = "restore_ready_${metadata.backupId}", suffix = ".db")
                val prepRes = snapshotBridge.prepareForActiveSwap(
                    stagingFile = stagingFile,
                    stagingKeyBytes = decryptedPayload.ephemeralDbKey,
                    outputFile = preparedFile,
                    localDeviceKeyBytes = localKeyBytes
                )
                if (prepRes is DomainResult.Failure) {
                    recordRestoreFailureAudit(activeDb, session, metadata.backupId, prepRes.code, now)
                    return@withLock prepRes
                }

                // 5. Atomic swap + reopen + commitAction (metadata & audit write) + cleanup rollback only after commit
                val commitAction: (PosParfumDatabase) -> DomainResult<Unit> = { newActiveDb ->
                    try {
                        val newDao = newActiveDb.onboardingLicenseDao()
                        runBlocking {
                            newActiveDb.withTransaction {
                                newDao.upsertMetadata(
                                    AppMetadataEntity(BackupConstants.META_LAST_RESTORE_AT, now.toString(), now)
                                )
                                newDao.upsertMetadata(
                                    AppMetadataEntity(BackupConstants.META_LAST_RESTORE_STATUS, "SUCCEEDED", now)
                                )
                                newDao.upsertMetadata(
                                    AppMetadataEntity(
                                        BackupConstants.META_LAST_RESTORE_REQUIRES_REAUTH,
                                        outcome.requiresDeviceReauthorization.toString(),
                                        now
                                    )
                                )
                                AuditHashChain.append(
                                    dao = newDao,
                                    tenantId = outcome.tenantId.value,
                                    actorUserId = session.userId.value,
                                    action = BackupAuditAction.RESTORE_SUCCEEDED.code,
                                    objectType = "BACKUP",
                                    objectId = metadata.backupId,
                                    reason = if (outcome.requiresDeviceReauthorization) "RESTORE_REAUTH_REQUIRED" else "RESTORE_VERIFIED",
                                    changeSummary = "schema_v=${outcome.schemaVersion};checks=${outcome.checksPassed.size};reauth=${outcome.requiresDeviceReauthorization}",
                                    occurredAt = now,
                                    idGenerator = idGenerator
                                )
                            }
                        }
                        DomainResult.Success(Unit)
                    } catch (ex: Exception) {
                        val storageFull = BackupIoErrors.isStorageFull(ex)
                        DomainResult.Failure(
                            code = if (storageFull) ErrorCode.STORAGE_FULL else ErrorCode.DATABASE_WRITE_FAILED,
                            safeMessage = if (storageFull) {
                                "Ruang penyimpanan penuh saat menulis metadata atau audit log pasca-pemulihan. Database lama dikembalikan utuh."
                            } else {
                                "Gagal menulis metadata atau audit log pasca-pemulihan. Database lama dikembalikan utuh."
                            },
                            retryable = storageFull
                        )
                    }
                }

                swapAttempted = true
                val swapRes = swapper.swapAndReopen(
                    activeDbFile = activeDbFile,
                    preparedStagingFile = preparedFile,
                    closeActiveDb = closeActiveDatabase,
                    reopenActiveDb = reopenActiveDatabase,
                    commitAction = commitAction
                )
                val newActiveDb = when (swapRes) {
                    is AtomicSwapResult.Failure -> {
                        when (val rb = swapRes.rollbackOutcome) {
                            is RollbackOutcome.SucceededAndVerified -> {
                                onDatabaseSwapped(rb.reopenedOldDb)
                                recordRestoreFailureAudit(
                                    rb.reopenedOldDb,
                                    session,
                                    metadata.backupId,
                                    swapRes.failure.code,
                                    now
                                )
                            }
                            is RollbackOutcome.NotRequired -> {
                                recordRestoreFailureAudit(
                                    activeDb,
                                    session,
                                    metadata.backupId,
                                    swapRes.failure.code,
                                    now
                                )
                            }
                            is RollbackOutcome.Failed -> {
                                // Critical rollback failure: old DB is NOT verified/open; preserve rescue backups
                                // and do NOT open or mutate an unverified database with failure audit.
                            }
                        }
                        return@withLock swapRes.failure
                    }
                    is AtomicSwapResult.Success -> swapRes.database
                }
                swapCommitted = true
                onDatabaseSwapped(newActiveDb)

                DomainResult.Success(
                    RestoreValidationReport(
                        backupId = metadata.backupId,
                        tenantId = outcome.tenantId,
                        schemaVersion = outcome.schemaVersion,
                        appVersion = metadata.appVersion,
                        deviceFingerprintMatched = outcome.deviceFingerprintMatched,
                        requiresDeviceReauthorization = outcome.requiresDeviceReauthorization,
                        checksPassed = outcome.checksPassed,
                        restoredAtEpochMillis = now
                    )
                )
            } catch (ex: Exception) {
                val code = if (BackupIoErrors.isStorageFull(ex)) ErrorCode.STORAGE_FULL else ErrorCode.RESTORE_VALIDATION_FAILED
                if (!swapAttempted) {
                    val safeDb = try { activeDatabaseProvider() } catch (_: Throwable) { null }
                    if (safeDb != null) {
                        recordRestoreFailureAudit(safeDb, session, archiveIdForAudit, code, now)
                    }
                }
                DomainResult.Failure(
                    code = code,
                    safeMessage = if (swapCommitted) {
                        "Pemulihan selesai tetapi terjadi kesalahan lanjutan saat finalisasi sesi."
                    } else if (code == ErrorCode.STORAGE_FULL) {
                        "Ruang penyimpanan penuh saat memulihkan database."
                    } else {
                        "Pemulihan gagal diproses."
                    },
                    retryable = code == ErrorCode.STORAGE_FULL && !swapAttempted
                )
            } finally {
                keyCopy.fill('\u0000')
                localKeyBytes?.fill(0)
                decryptedPayload?.wipe()
                SecureFileWiper.wipeAndDelete(stagingFile)
                SecureFileWiper.wipeAndDelete(preparedFile)
                generationStore.cleanupStaleTempFiles()
            }
        }
    }

    suspend fun inspectRescueBackupStatus(): RescueBackupInspectionResult = withContext(Dispatchers.IO) {
        mutex.withLock {
            swapper.inspectRescueBackups(activeDbFileProvider())
        }
    }

    override suspend fun recoverPendingRescueBackup(
        session: SessionContext
    ): DomainResult<RescueBackupRecoveryReport> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val now = clockProvider.nowEpochMillis()
            val activeDbFile = activeDbFileProvider()
            when (
                val recovery = swapper.recoverFromRescueBackup(
                    activeDbFile = activeDbFile,
                    closeActiveDb = closeActiveDatabase,
                    reopenActiveDb = reopenActiveDatabase,
                    rescueIntegrityAndReadabilityVerifier = { stagedRescueMainFile ->
                        verifyStagedRescueDatabase(
                            stagedRescueMainFile = stagedRescueMainFile,
                            expectedTenantId = session.tenantId.value
                        )
                    }
                )
            ) {
                is RescueRecoveryResult.NoRescueBackupFound -> DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Tidak ada berkas penyelamatan (rescue backup) yang perlu dipulihkan.",
                    retryable = false
                )
                is RescueRecoveryResult.CriticalFailure -> recovery.failure
                is RescueRecoveryResult.Recovered -> {
                    onDatabaseSwapped(recovery.database)
                    try {
                        val dao = recovery.database.onboardingLicenseDao()
                        recovery.database.withTransaction {
                            dao.upsertMetadata(
                                AppMetadataEntity(BackupConstants.META_LAST_RESTORE_STATUS, "RESCUE_RECOVERED", now)
                            )
                            AuditHashChain.append(
                                dao = dao,
                                tenantId = session.tenantId.value,
                                actorUserId = session.userId.value,
                                action = "BACKUP_RESCUE_RECOVERED",
                                objectType = "BACKUP",
                                objectId = activeDbFile.name,
                                reason = "RESCUE_BACKUP_RECOVERY",
                                changeSummary = "recovered_files=${recovery.recoveredFiles.joinToString(",") { it.name }};cleaned=${recovery.cleanedUpAllRescueFiles}",
                                occurredAt = now,
                                idGenerator = idGenerator
                            )
                        }
                    } catch (_: Throwable) {
                        // Recovered DB is already open and verified; post-recovery audit failure must not mask success.
                    }
                    DomainResult.Success(
                        RescueBackupRecoveryReport(
                            recoveredFiles = recovery.recoveredFiles.map { it.name },
                            cleanedUpRescueFiles = recovery.cleanedUpAllRescueFiles,
                            recoveredAtEpochMillis = now
                        )
                    )
                }
            }
        }
    }

    private fun verifyStagedRescueDatabase(
        stagedRescueMainFile: File,
        expectedTenantId: String
    ): DomainResult<Unit> {
        var localKeyBytes: ByteArray? = null
        var stagedDb: androidx.sqlite.db.SupportSQLiteDatabase? = null
        return try {
            val keyRes = localDeviceKeyResolver(true)
            if (keyRes is DomainResult.Failure) {
                return keyRes
            }
            localKeyBytes = (keyRes as DomainResult.Success).data
            val openRes = snapshotBridge.openStagingDatabase(stagedRescueMainFile, localKeyBytes)
            if (openRes is DomainResult.Failure) {
                return openRes
            }
            stagedDb = (openRes as DomainResult.Success).data

            val integrityOk = stagedDb.query("PRAGMA integrity_check").use { cursor ->
                cursor.moveToFirst() && cursor.getString(0).equals("ok", ignoreCase = true)
            }
            if (!integrityOk) {
                return DomainResult.Failure(
                    code = ErrorCode.RESTORE_VALIDATION_FAILED,
                    safeMessage = "Pemeriksaan integritas SQLite pada berkas penyelamatan gagal.",
                    retryable = false
                )
            }

            val schemaVersion = stagedDb.query(
                "SELECT `value` FROM `app_metadata` WHERE `key` = ? LIMIT 1",
                arrayOf(DatabaseMigrations.METADATA_KEY_SCHEMA_VERSION)
            ).use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0)?.toIntOrNull() else null
            }
            if (schemaVersion == null || schemaVersion <= 0 || schemaVersion > DatabaseMigrations.CURRENT_SCHEMA_VERSION) {
                return DomainResult.Failure(
                    code = ErrorCode.RESTORE_VALIDATION_FAILED,
                    safeMessage = "Metadata versi skema pada berkas penyelamatan tidak valid.",
                    retryable = false
                )
            }

            val tenants = mutableListOf<String>()
            stagedDb.query("SELECT `id` FROM `tenant`").use { cursor ->
                while (cursor.moveToNext()) {
                    tenants += cursor.getString(0)
                }
            }
            if (tenants.size != 1 || tenants.single() != expectedTenantId) {
                return DomainResult.Failure(
                    code = ErrorCode.TENANT_MISMATCH,
                    safeMessage = "Identitas toko pada berkas penyelamatan tidak cocok atau tidak valid.",
                    retryable = false
                )
            }

            val fkViolation = stagedDb.query("PRAGMA foreign_key_check").use { cursor ->
                cursor.moveToFirst()
            }
            if (fkViolation) {
                return DomainResult.Failure(
                    code = ErrorCode.RESTORE_VALIDATION_FAILED,
                    safeMessage = "Relasi foreign key pada berkas penyelamatan tidak konsisten.",
                    retryable = false
                )
            }

            DomainResult.Success(Unit)
        } catch (_: Exception) {
            DomainResult.Failure(
                code = ErrorCode.RESTORE_VALIDATION_FAILED,
                safeMessage = "Berkas penyelamatan rusak atau tidak dapat dibaca.",
                retryable = false
            )
        } finally {
            try {
                stagedDb?.close()
            } catch (_: Throwable) {
            }
            localKeyBytes?.fill(0)
        }
    }

    private suspend fun recordBackupFailureAudit(
        db: PosParfumDatabase,
        session: SessionContext,
        backupId: String,
        trigger: BackupTrigger,
        errorCode: ErrorCode,
        now: Long
    ) {
        try {
            val dao = db.onboardingLicenseDao()
            db.withTransaction {
                dao.upsertMetadata(
                    AppMetadataEntity(BackupConstants.META_LAST_BACKUP_STATUS, "FAILED:${errorCode.name}", now)
                )
                AuditHashChain.append(
                    dao = dao,
                    tenantId = session.tenantId.value,
                    actorUserId = session.userId.value,
                    action = BackupAuditAction.BACKUP_FAILED.code,
                    objectType = "BACKUP",
                    objectId = backupId,
                    reason = trigger.name,
                    changeSummary = "error_code=${errorCode.name}",
                    occurredAt = now,
                    idGenerator = idGenerator
                )
            }
        } catch (_: Throwable) {
            // Do not mask primary backup failure.
        }
    }

    private suspend fun recordRestoreFailureAudit(
        db: PosParfumDatabase,
        session: SessionContext,
        backupRef: String,
        errorCode: ErrorCode,
        now: Long
    ) {
        try {
            val dao = db.onboardingLicenseDao()
            db.withTransaction {
                dao.upsertMetadata(
                    AppMetadataEntity(BackupConstants.META_LAST_RESTORE_STATUS, "FAILED:${errorCode.name}", now)
                )
                AuditHashChain.append(
                    dao = dao,
                    tenantId = session.tenantId.value,
                    actorUserId = session.userId.value,
                    action = BackupAuditAction.RESTORE_FAILED.code,
                    objectType = "BACKUP",
                    objectId = backupRef,
                    reason = "RESTORE_REJECTED",
                    changeSummary = "error_code=${errorCode.name}",
                    occurredAt = now,
                    idGenerator = idGenerator
                )
            }
        } catch (_: Throwable) {
            // Do not mask primary restore failure.
        }
    }

    /**
     * Menghitung watermark perubahan database non-rahasia untuk menentukan apakah ada
     * perubahan sejak backup otomatis/manual terakhir.
     */
    internal suspend fun computeDatabaseChangeWatermark(
        db: PosParfumDatabase,
        tenantId: String
    ): String {
        val readable = db.openHelper.readableDatabase
        val latestBusinessAuditHash = readable.query(
            """
            SELECT `entry_hash` FROM `audit_log`
            WHERE `tenant_id` = ? AND `object_type` NOT IN ('BACKUP', 'BACKUP_SECURITY')
            ORDER BY `occurred_at` DESC, `rowid` DESC
            LIMIT 1
            """.trimIndent(),
            arrayOf(tenantId)
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0).orEmpty() else ""
        }
        val tablesToCount = listOf(
            "sale_transaction",
            "payment",
            "refund",
            "purchase",
            "inventory_ledger",
            "cash_session",
            "cash_movement",
            "product_catalog",
            "item_pricing",
            "refill_recipe",
            "store_profile",
            "app_user",
            "discount_policy"
        )
        val raw = buildString {
            append("audit=").append(latestBusinessAuditHash)
            for (table in tablesToCount) {
                val count = readable.query(
                    "SELECT COUNT(*) FROM `$table` WHERE `tenant_id` = ?",
                    arrayOf(tenantId)
                ).use { cursor ->
                    if (cursor.moveToFirst()) cursor.getLong(0) else 0L
                }
                append(';').append(table).append('=').append(count)
            }
        }
        return BackupArchiveCrypto.sha256Hex(raw.toByteArray(StandardCharsets.UTF_8))
    }

    private fun utcDayKey(epochMillis: Long): String =
        Instant.ofEpochMilli(epochMillis)
            .atZone(ZoneOffset.UTC)
            .toLocalDate()
            .format(DateTimeFormatter.ISO_LOCAL_DATE)
}
