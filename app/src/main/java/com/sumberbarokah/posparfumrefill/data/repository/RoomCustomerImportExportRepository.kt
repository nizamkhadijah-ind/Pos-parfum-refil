package com.sumberbarokah.posparfumrefill.data.repository

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteFullException
import androidx.room.withTransaction
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppMetadataEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CustomerImportBatchEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CustomerImportRowEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CustomerProfileEntity
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerConstants
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerPhoneNormalizer
import com.sumberbarokah.posparfumrefill.domain.customer.PhoneNormalizationResult
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerCsvCodec
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerExportResult
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerExportRow
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerFileFormat
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerImportColumnMapping
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerImportExecutionResult
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerImportExportConstants
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerImportExportRepository
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerImportJobDetail
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerImportJobStatus
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerImportJobSummary
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerImportPreviewResult
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerImportRowPreview
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerImportRowRecord
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerImportRowState
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerXlsxCodec
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.ParsedCustomerTable
import com.sumberbarokah.posparfumrefill.domain.license.LicenseEntitlement
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

class RoomCustomerImportExportRepository(
    private val database: PosParfumDatabase,
    private val clockProvider: ClockProvider,
    private val monotonicExpectedWallTimeProvider: () -> Long? = { null },
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) : CustomerImportExportRepository {

    private val crmDao get() = database.crmAdvancedDao()
    private val customerDao get() = database.customerDao()
    private val appMetadataDao get() = database.appMetadataDao()
    private val writeMutex = Mutex()

    override suspend fun previewImport(
        session: SessionContext,
        table: ParsedCustomerTable,
        mapping: CustomerImportColumnMapping
    ): DomainResult<CustomerImportPreviewResult> = try {
        val guard = LiveAccessGuard.verify(
            database = database,
            session = session,
            nowEpochMillis = clockProvider.nowEpochMillis(),
            requireOwner = true,
            requiredPermissions = setOf(CustomerConstants.PERMISSION_MANAGE_CUSTOMERS),
            requiredEntitlement = LicenseEntitlement.POS_TRANSACTION,
            expectedMonotonicWallTimeMillis = monotonicExpectedWallTimeProvider()
        )
        if (guard is DomainResult.Failure) return guard

        val tenantId = session.tenantId.value
        val existingBatch = crmDao.getImportBatchByFingerprint(tenantId, table.fingerprintSha256)?.let { batch ->
            batch.toSummary(crmDao.countSkippedRowsForBatch(tenantId, batch.id))
        }
        val seenPhonesInFile = mutableSetOf<String>()
        val previews = ArrayList<CustomerImportRowPreview>(table.rows.size)
        var validCount = 0
        var duplicateCount = 0
        var invalidCount = 0

        table.rows.forEachIndexed { idx, row ->
            val rowNumber = idx + 1
            val rawName = mapping.nameColumnIndex?.let { row.getOrNull(it) }.orEmpty().trim()
            val rawPhone = mapping.phoneColumnIndex?.let { row.getOrNull(it) }.orEmpty().trim()
            val rawAddress = mapping.addressColumnIndex?.let { row.getOrNull(it) }.orEmpty().trim()

            if (rawName.isEmpty()) {
                invalidCount++
                previews.add(
                    CustomerImportRowPreview(
                        rowNumber = rowNumber,
                        rawName = rawName,
                        rawPhone = rawPhone,
                        rawAddress = rawAddress,
                        normalizedPhone = null,
                        statusLabel = "Gagal",
                        issueMessage = "Nama pelanggan wajib diisi.",
                        willImport = false,
                        isDuplicate = false
                    )
                )
                return@forEachIndexed
            }
            if (rawName.length > CustomerConstants.MAX_NAME_LENGTH) {
                invalidCount++
                previews.add(
                    CustomerImportRowPreview(
                        rowNumber = rowNumber,
                        rawName = rawName,
                        rawPhone = rawPhone,
                        rawAddress = rawAddress,
                        normalizedPhone = null,
                        statusLabel = "Gagal",
                        issueMessage = "Nama melebihi ${CustomerConstants.MAX_NAME_LENGTH} karakter.",
                        willImport = false,
                        isDuplicate = false
                    )
                )
                return@forEachIndexed
            }

            val normalizedPhone = when (val p = CustomerPhoneNormalizer.normalize(rawPhone.ifEmpty { null })) {
                PhoneNormalizationResult.Empty -> null
                is PhoneNormalizationResult.Valid -> p.canonicalDigits
                is PhoneNormalizationResult.Invalid -> {
                    invalidCount++
                    previews.add(
                        CustomerImportRowPreview(
                            rowNumber = rowNumber,
                            rawName = rawName,
                            rawPhone = rawPhone,
                            rawAddress = rawAddress,
                            normalizedPhone = null,
                            statusLabel = "Gagal",
                            issueMessage = p.message,
                            willImport = false,
                            isDuplicate = false
                        )
                    )
                    return@forEachIndexed
                }
            }

            if (normalizedPhone != null) {
                val dupInFile = !seenPhonesInFile.add(normalizedPhone)
                if (dupInFile) {
                    duplicateCount++
                    previews.add(
                        CustomerImportRowPreview(
                            rowNumber = rowNumber,
                            rawName = rawName,
                            rawPhone = rawPhone,
                            rawAddress = rawAddress,
                            normalizedPhone = normalizedPhone,
                            statusLabel = "Duplikat di File",
                            issueMessage = "Nomor WhatsApp ganda dalam file ini; baris dilewati.",
                            willImport = false,
                            isDuplicate = true
                        )
                    )
                    return@forEachIndexed
                }
                val dupInDb = customerDao.getByNormalizedPhone(tenantId, normalizedPhone)
                if (dupInDb != null) {
                    duplicateCount++
                    previews.add(
                        CustomerImportRowPreview(
                            rowNumber = rowNumber,
                            rawName = rawName,
                            rawPhone = rawPhone,
                            rawAddress = rawAddress,
                            normalizedPhone = normalizedPhone,
                            statusLabel = "Duplikat di Toko",
                            issueMessage = "WhatsApp sudah terdaftar pada ${dupInDb.memberNumber}; profil lama tidak ditimpa.",
                            willImport = false,
                            isDuplicate = true
                        )
                    )
                    return@forEachIndexed
                }
            }

            validCount++
            previews.add(
                CustomerImportRowPreview(
                    rowNumber = rowNumber,
                    rawName = rawName,
                    rawPhone = rawPhone,
                    rawAddress = rawAddress,
                    normalizedPhone = normalizedPhone,
                    statusLabel = "Siap Diimpor",
                    issueMessage = null,
                    willImport = true,
                    isDuplicate = false
                )
            )
        }

        DomainResult.Success(
            CustomerImportPreviewResult(
                fileName = table.fileName,
                format = table.format,
                fingerprintSha256 = table.fingerprintSha256,
                headers = table.headers,
                mapping = mapping,
                existingJob = existingBatch,
                rows = previews,
                validCount = validCount,
                duplicateCount = duplicateCount,
                invalidCount = invalidCount,
                ignoredMemberNumberColumn = table.detectedMemberNumberColumn,
                ignoredConsentColumn = table.detectedConsentColumn
            )
        )
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: SQLiteException) {
        DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = "Gagal memvalidasi preview impor pelanggan."
        )
    }

    override suspend fun executeImport(
        session: SessionContext,
        table: ParsedCustomerTable,
        mapping: CustomerImportColumnMapping
    ): DomainResult<CustomerImportExecutionResult> = writeMutex.withLock {
        try {
            val now = clockProvider.nowEpochMillis()
            val guard = LiveAccessGuard.verify(
                database = database,
                session = session,
                nowEpochMillis = now,
                requireOwner = true,
                requiredPermissions = setOf(CustomerConstants.PERMISSION_MANAGE_CUSTOMERS),
                requiredEntitlement = LicenseEntitlement.POS_TRANSACTION,
                expectedMonotonicWallTimeMillis = monotonicExpectedWallTimeProvider()
            )
            if (guard is DomainResult.Failure) return@withLock guard

            val tenantId = session.tenantId.value
            val existingBatch = crmDao.getImportBatchByFingerprint(tenantId, table.fingerprintSha256)
            if (existingBatch != null) {
                // File dengan fingerprint sama selalu mengacu ke batch yang sama -> retry aman hanya baris FAILED
                return@withLock retryFailedRowsInternal(session, existingBatch.id, table, mapping)
            }

            val batchId = idGenerator()
            val initialBatch = CustomerImportBatchEntity(
                id = batchId,
                tenantId = tenantId,
                fileFingerprint = table.fingerprintSha256,
                fileNameSnapshot = table.fileName.take(160).ifBlank { "impor_pelanggan" },
                status = CustomerImportJobStatus.PROCESSING.code,
                totalRows = table.rows.size,
                successRows = 0,
                failedRows = 0,
                createdBy = session.userId.value,
                createdAt = now,
                completedAt = null
            )
            crmDao.insertImportBatch(initialBatch)

            val seenPhonesInFile = mutableSetOf<String>()
            val rowResults = mutableListOf<CustomerImportRowEntity>()
            var successRows = 0
            var skippedCount = 0
            var failedRows = 0

            table.rows.forEachIndexed { idx, rawRow ->
                val sourceRowNumber = idx + 1
                val rawName = mapping.nameColumnIndex?.let { rawRow.getOrNull(it) }?.trim()?.take(200)
                val rawPhone = mapping.phoneColumnIndex?.let { rawRow.getOrNull(it) }?.trim()?.take(80)
                val rawAddress = mapping.addressColumnIndex?.let { rawRow.getOrNull(it) }?.trim()?.take(CustomerConstants.MAX_ADDRESS_LENGTH)

                val entity = processSingleNewRow(
                    tenantId = tenantId,
                    batchId = batchId,
                    sourceRowNumber = sourceRowNumber,
                    rawName = rawName,
                    rawPhone = rawPhone,
                    rawAddress = rawAddress,
                    seenPhonesInFile = seenPhonesInFile,
                    now = clockProvider.nowEpochMillis()
                )
                rowResults.add(entity)
                when (entity.status) {
                    CustomerImportRowState.IMPORTED.code -> successRows++
                    CustomerImportRowState.SKIPPED_DUPLICATE.code -> skippedCount++
                    else -> failedRows++
                }
            }

            val finalStatus = computeBatchStatus(failedRows)
            val finishTime = clockProvider.nowEpochMillis()
            val updatedBatch = initialBatch.copy(
                status = finalStatus.code,
                successRows = successRows,
                failedRows = failedRows,
                completedAt = finishTime
            )
            database.withTransaction {
                crmDao.updateImportBatch(updatedBatch)
                AuditHashChain.append(
                    dao = database.onboardingLicenseDao(),
                    tenantId = tenantId,
                    actorUserId = session.userId.value,
                    action = CustomerImportExportConstants.AUDIT_ACTION_IMPORT_EXECUTED,
                    objectType = CustomerImportExportConstants.AUDIT_OBJECT_IMPORT_JOB,
                    objectId = batchId,
                    reason = "Impor pelanggan offline (${table.format.code})",
                    changeSummary = "format=${table.format.code};total=${table.rows.size};success=$successRows;skipped=$skippedCount;failed=$failedRows",
                    occurredAt = finishTime,
                    idGenerator = idGenerator
                )
            }

            DomainResult.Success(
                CustomerImportExecutionResult(
                    job = updatedBatch.toSummary(skippedCount),
                    rows = rowResults.mapNotNull { it.toDomain() },
                    reusedExistingJob = false
                ),
                operationId = batchId
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: SQLiteFullException) {
            DomainResult.Failure(
                code = ErrorCode.STORAGE_FULL,
                safeMessage = "Ruang penyimpanan penuh saat memproses impor pelanggan."
            )
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal menyimpan hasil impor pelanggan ke database lokal."
            )
        }
    }

    override suspend fun retryFailedRows(
        session: SessionContext,
        jobId: String,
        table: ParsedCustomerTable,
        mapping: CustomerImportColumnMapping
    ): DomainResult<CustomerImportExecutionResult> = writeMutex.withLock {
        try {
            val guard = LiveAccessGuard.verify(
                database = database,
                session = session,
                nowEpochMillis = clockProvider.nowEpochMillis(),
                requireOwner = true,
                requiredPermissions = setOf(CustomerConstants.PERMISSION_MANAGE_CUSTOMERS),
                requiredEntitlement = LicenseEntitlement.POS_TRANSACTION,
                expectedMonotonicWallTimeMillis = monotonicExpectedWallTimeProvider()
            )
            if (guard is DomainResult.Failure) return@withLock guard
            retryFailedRowsInternal(session, jobId, table, mapping)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal mengulang baris impor yang gagal."
            )
        }
    }

    private suspend fun retryFailedRowsInternal(
        session: SessionContext,
        batchId: String,
        table: ParsedCustomerTable,
        mapping: CustomerImportColumnMapping
    ): DomainResult<CustomerImportExecutionResult> {
        val tenantId = session.tenantId.value
        val batch = crmDao.getImportBatchById(tenantId, batchId)
            ?: return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Riwayat impor tidak ditemukan pada toko aktif."
            )
        if (table.fingerprintSha256 != batch.fileFingerprint) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "File sumber tidak cocok dengan batch impor yang dipilih."
            )
        }

        val allRows = crmDao.listImportRowsForBatch(tenantId, batch.id)
        val retryableRows = allRows.filter {
            it.status == CustomerImportRowState.FAILED.code ||
                it.status == CustomerImportRowState.PENDING.code
        }
        val existingSkipped = allRows.count { it.status == CustomerImportRowState.SKIPPED_DUPLICATE.code }
        if (retryableRows.isEmpty()) {
            return DomainResult.Success(
                CustomerImportExecutionResult(
                    job = batch.toSummary(existingSkipped),
                    rows = allRows.mapNotNull { it.toDomain() },
                    reusedExistingJob = true
                ),
                operationId = batch.id
            )
        }

        // Hanya baris FAILED/PENDING yang disentuh; IMPORTED dan SKIPPED_DUPLICATE tetap immutable
        var retriedImported = 0
        var retriedSkipped = 0
        var retriedStillFailed = 0
        val updatedRows = allRows.toMutableList()

        for (row in retryableRows) {
            val rawRow = table.rows.getOrNull(row.sourceRowNumber - 1) ?: emptyList()
            val rawName = mapping.nameColumnIndex?.let { rawRow.getOrNull(it) }?.trim()?.take(200)
            val rawPhone = mapping.phoneColumnIndex?.let { rawRow.getOrNull(it) }?.trim()?.take(80)
            val rawAddress = mapping.addressColumnIndex?.let { rawRow.getOrNull(it) }?.trim()?.take(CustomerConstants.MAX_ADDRESS_LENGTH)

            val now = clockProvider.nowEpochMillis()
            val newState = retrySingleFailedRow(
                tenantId = tenantId,
                existingRow = row,
                rawName = rawName,
                rawPhone = rawPhone,
                rawAddress = rawAddress,
                now = now
            )
            val idx = updatedRows.indexOfFirst { it.id == row.id }
            if (idx >= 0) updatedRows[idx] = newState
            when (newState.status) {
                CustomerImportRowState.IMPORTED.code -> retriedImported++
                CustomerImportRowState.SKIPPED_DUPLICATE.code -> retriedSkipped++
                else -> retriedStillFailed++
            }
        }

        val totalSuccess = updatedRows.count { it.status == CustomerImportRowState.IMPORTED.code }
        val totalSkipped = updatedRows.count { it.status == CustomerImportRowState.SKIPPED_DUPLICATE.code }
        val totalFailed = updatedRows.count { it.status == CustomerImportRowState.FAILED.code }
        val finishTime = clockProvider.nowEpochMillis()
        val updatedBatch = batch.copy(
            status = computeBatchStatus(totalFailed).code,
            successRows = totalSuccess,
            failedRows = totalFailed,
            completedAt = finishTime
        )
        database.withTransaction {
            crmDao.updateImportBatch(updatedBatch)
            AuditHashChain.append(
                dao = database.onboardingLicenseDao(),
                tenantId = tenantId,
                actorUserId = session.userId.value,
                action = CustomerImportExportConstants.AUDIT_ACTION_IMPORT_RETRIED,
                objectType = CustomerImportExportConstants.AUDIT_OBJECT_IMPORT_JOB,
                objectId = batch.id,
                reason = "Retry baris FAILED impor pelanggan",
                changeSummary = "retried=${retryableRows.size};newly_imported=$retriedImported;newly_skipped=$retriedSkipped;still_failed=$retriedStillFailed",
                occurredAt = finishTime,
                idGenerator = idGenerator
            )
        }

        return DomainResult.Success(
            CustomerImportExecutionResult(
                job = updatedBatch.toSummary(totalSkipped),
                rows = updatedRows.mapNotNull { it.toDomain() },
                reusedExistingJob = true
            ),
            operationId = batch.id
        )
    }

    private suspend fun processSingleNewRow(
        tenantId: String,
        batchId: String,
        sourceRowNumber: Int,
        rawName: String?,
        rawPhone: String?,
        rawAddress: String?,
        seenPhonesInFile: MutableSet<String>,
        now: Long
    ): CustomerImportRowEntity {
        val rowId = idGenerator()
        val rowFingerprint = CustomerImportExportConstants.computeRowFingerprint(
            sourceRowNumber = sourceRowNumber,
            rawName = rawName,
            rawPhone = rawPhone,
            rawAddress = rawAddress
        )
        val validation = validateRowFields(rawName, rawPhone, rawAddress)
        if (validation is RowValidation.Invalid) {
            val failed = CustomerImportRowEntity(
                id = rowId,
                tenantId = tenantId,
                batchId = batchId,
                sourceRowNumber = sourceRowNumber,
                rowFingerprint = rowFingerprint,
                customerId = null,
                status = CustomerImportRowState.FAILED.code,
                errorCode = CustomerImportExportConstants.ERROR_CODE_ROW_VALIDATION_FAILED,
                errorSummary = validation.reason,
                processedAt = now
            )
            crmDao.insertImportRow(failed)
            return failed
        }

        val valid = validation as RowValidation.Valid
        if (valid.normalizedPhone != null && !seenPhonesInFile.add(valid.normalizedPhone)) {
            val skipped = CustomerImportRowEntity(
                id = rowId,
                tenantId = tenantId,
                batchId = batchId,
                sourceRowNumber = sourceRowNumber,
                rowFingerprint = rowFingerprint,
                customerId = null,
                status = CustomerImportRowState.SKIPPED_DUPLICATE.code,
                errorCode = CustomerImportExportConstants.ERROR_CODE_DUPLICATE_PHONE,
                errorSummary = "Nomor WhatsApp ganda dalam file impor.",
                processedAt = now
            )
            crmDao.insertImportRow(skipped)
            return skipped
        }

        return try {
            var created: CustomerImportRowEntity? = null
            database.withTransaction {
                if (valid.normalizedPhone != null) {
                    val existing = customerDao.getByNormalizedPhone(tenantId, valid.normalizedPhone)
                    if (existing != null) {
                        val skipped = CustomerImportRowEntity(
                            id = rowId,
                            tenantId = tenantId,
                            batchId = batchId,
                            sourceRowNumber = sourceRowNumber,
                            rowFingerprint = rowFingerprint,
                            customerId = null,
                            status = CustomerImportRowState.SKIPPED_DUPLICATE.code,
                            errorCode = CustomerImportExportConstants.ERROR_CODE_DUPLICATE_PHONE,
                            errorSummary = "Nomor WhatsApp sudah terdaftar (${existing.memberNumber}); profil tidak ditimpa.",
                            processedAt = now
                        )
                        crmDao.insertImportRow(skipped)
                        created = skipped
                        return@withTransaction
                    }
                }
                val memberNumber = allocateNextMemberNumberLocked(tenantId, now)
                val customerId = idGenerator()
                customerDao.insertCustomer(
                    CustomerProfileEntity(
                        id = customerId,
                        tenantId = tenantId,
                        memberNumber = memberNumber,
                        name = valid.cleanName,
                        phone = valid.normalizedPhone,
                        address = valid.cleanAddress,
                        // Aturan ketat T19: consent pemasaran tidak pernah aktif otomatis saat impor
                        whatsappMarketingConsent = 0,
                        isActive = 1,
                        mergedIntoCustomerId = null,
                        createdAt = now,
                        updatedAt = now
                    )
                )
                val imported = CustomerImportRowEntity(
                    id = rowId,
                    tenantId = tenantId,
                    batchId = batchId,
                    sourceRowNumber = sourceRowNumber,
                    rowFingerprint = rowFingerprint,
                    customerId = customerId,
                    status = CustomerImportRowState.IMPORTED.code,
                    errorCode = null,
                    errorSummary = null,
                    processedAt = now
                )
                crmDao.insertImportRow(imported)
                created = imported
            }
            created!!
        } catch (sce: SQLiteConstraintException) {
            val isPhoneDup = sce.message.orEmpty().contains("phone", ignoreCase = true)
            val fallback = CustomerImportRowEntity(
                id = rowId,
                tenantId = tenantId,
                batchId = batchId,
                sourceRowNumber = sourceRowNumber,
                rowFingerprint = rowFingerprint,
                customerId = null,
                status = if (isPhoneDup) CustomerImportRowState.SKIPPED_DUPLICATE.code else CustomerImportRowState.FAILED.code,
                errorCode = if (isPhoneDup) {
                    CustomerImportExportConstants.ERROR_CODE_DUPLICATE_PHONE
                } else {
                    CustomerImportExportConstants.ERROR_CODE_CONSTRAINT_FAILED
                },
                errorSummary = if (isPhoneDup) {
                    "Nomor WhatsApp sudah terdaftar; profil tidak ditimpa."
                } else {
                    "Baris melanggar aturan integritas database."
                },
                processedAt = now
            )
            crmDao.insertImportRow(fallback)
            fallback
        }
    }

    private suspend fun retrySingleFailedRow(
        tenantId: String,
        existingRow: CustomerImportRowEntity,
        rawName: String?,
        rawPhone: String?,
        rawAddress: String?,
        now: Long
    ): CustomerImportRowEntity {
        val rowFingerprint = CustomerImportExportConstants.computeRowFingerprint(
            sourceRowNumber = existingRow.sourceRowNumber,
            rawName = rawName,
            rawPhone = rawPhone,
            rawAddress = rawAddress
        )
        val validation = validateRowFields(rawName, rawPhone, rawAddress)
        if (validation is RowValidation.Invalid) {
            val stillFailed = existingRow.copy(
                rowFingerprint = rowFingerprint,
                status = CustomerImportRowState.FAILED.code,
                errorCode = CustomerImportExportConstants.ERROR_CODE_ROW_VALIDATION_FAILED,
                errorSummary = validation.reason,
                processedAt = now
            )
            crmDao.updateImportRow(stillFailed)
            return stillFailed
        }

        val valid = validation as RowValidation.Valid
        return try {
            var result: CustomerImportRowEntity? = null
            database.withTransaction {
                if (valid.normalizedPhone != null) {
                    val existing = customerDao.getByNormalizedPhone(tenantId, valid.normalizedPhone)
                    if (existing != null) {
                        val skipped = existingRow.copy(
                            rowFingerprint = rowFingerprint,
                            customerId = null,
                            status = CustomerImportRowState.SKIPPED_DUPLICATE.code,
                            errorCode = CustomerImportExportConstants.ERROR_CODE_DUPLICATE_PHONE,
                            errorSummary = "Nomor WhatsApp sudah terdaftar (${existing.memberNumber}); profil tidak ditimpa.",
                            processedAt = now
                        )
                        crmDao.updateImportRow(skipped)
                        result = skipped
                        return@withTransaction
                    }
                }
                val memberNumber = allocateNextMemberNumberLocked(tenantId, now)
                val customerId = idGenerator()
                customerDao.insertCustomer(
                    CustomerProfileEntity(
                        id = customerId,
                        tenantId = tenantId,
                        memberNumber = memberNumber,
                        name = valid.cleanName,
                        phone = valid.normalizedPhone,
                        address = valid.cleanAddress,
                        whatsappMarketingConsent = 0,
                        isActive = 1,
                        mergedIntoCustomerId = null,
                        createdAt = now,
                        updatedAt = now
                    )
                )
                val imported = existingRow.copy(
                    rowFingerprint = rowFingerprint,
                    customerId = customerId,
                    status = CustomerImportRowState.IMPORTED.code,
                    errorCode = null,
                    errorSummary = null,
                    processedAt = now
                )
                crmDao.updateImportRow(imported)
                result = imported
            }
            result!!
        } catch (_: SQLiteConstraintException) {
            val stillFailed = existingRow.copy(
                rowFingerprint = rowFingerprint,
                status = CustomerImportRowState.FAILED.code,
                errorCode = CustomerImportExportConstants.ERROR_CODE_CONSTRAINT_FAILED,
                errorSummary = "Gagal menyimpan ulang baris karena konflik data.",
                processedAt = now
            )
            crmDao.updateImportRow(stillFailed)
            stillFailed
        }
    }

    override suspend fun listImportJobs(
        session: SessionContext,
        limit: Int
    ): DomainResult<List<CustomerImportJobSummary>> = try {
        val guard = LiveAccessGuard.verify(
            database = database,
            session = session,
            nowEpochMillis = clockProvider.nowEpochMillis(),
            requireOwner = true,
            requiredPermissions = setOf(CustomerConstants.PERMISSION_MANAGE_CUSTOMERS),
            requiredEntitlement = LicenseEntitlement.VIEW_HISTORY,
            expectedMonotonicWallTimeMillis = monotonicExpectedWallTimeProvider()
        )
        if (guard is DomainResult.Failure) return guard

        val tenantId = session.tenantId.value
        val batches = crmDao.listImportBatches(tenantId, limit.coerceIn(1, 100))
        DomainResult.Success(
            batches.map { batch ->
                batch.toSummary(crmDao.countSkippedRowsForBatch(tenantId, batch.id))
            }
        )
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: SQLiteException) {
        DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = "Gagal memuat riwayat impor pelanggan."
        )
    }

    override suspend fun getImportJobDetail(
        session: SessionContext,
        jobId: String
    ): DomainResult<CustomerImportJobDetail> = try {
        val guard = LiveAccessGuard.verify(
            database = database,
            session = session,
            nowEpochMillis = clockProvider.nowEpochMillis(),
            requireOwner = true,
            requiredPermissions = setOf(CustomerConstants.PERMISSION_MANAGE_CUSTOMERS),
            requiredEntitlement = LicenseEntitlement.VIEW_HISTORY,
            expectedMonotonicWallTimeMillis = monotonicExpectedWallTimeProvider()
        )
        if (guard is DomainResult.Failure) return guard

        val tenantId = session.tenantId.value
        val batch = crmDao.getImportBatchById(tenantId, jobId)
            ?: return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Riwayat impor tidak ditemukan pada toko aktif."
            )
        val rows = crmDao.listImportRowsForBatch(tenantId, batch.id)
        val skippedCount = rows.count { it.status == CustomerImportRowState.SKIPPED_DUPLICATE.code }
        DomainResult.Success(
            CustomerImportJobDetail(
                job = batch.toSummary(skippedCount),
                rows = rows.mapNotNull { it.toDomain() }
            )
        )
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: SQLiteException) {
        DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = "Gagal memuat detail baris impor pelanggan."
        )
    }

    override suspend fun exportCustomers(
        session: SessionContext,
        format: CustomerFileFormat,
        activeOnly: Boolean,
        confirmedByOwner: Boolean
    ): DomainResult<CustomerExportResult> {
        if (!confirmedByOwner) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Konfirmasi pemilik toko diperlukan sebelum ekspor."
            )
        }
        return try {
            val now = clockProvider.nowEpochMillis()
            val guard = LiveAccessGuard.verify(
                database = database,
                session = session,
                nowEpochMillis = now,
                requireOwner = true,
                requiredPermissions = setOf(CustomerImportExportConstants.PERMISSION_EXPORT_CUSTOMERS),
                requiredEntitlement = LicenseEntitlement.VIEW_HISTORY,
                expectedMonotonicWallTimeMillis = monotonicExpectedWallTimeProvider()
            )
            if (guard is DomainResult.Failure) return guard

            val tenantId = session.tenantId.value
            val profiles = crmDao.listCustomersForExport(tenantId, activeOnly = if (activeOnly) 1 else 0)
            val memberById = profiles.associate { it.id to it.memberNumber }
            val exportRows = profiles.map { profile ->
                val targetMember = profile.mergedIntoCustomerId?.let { targetId ->
                    memberById[targetId] ?: customerDao.getById(tenantId, targetId)?.memberNumber
                }.orEmpty()
                val segments = crmDao.listSegmentsForCustomer(tenantId, profile.id)
                    .joinToString(" | ") { it.segmentName }
                val preferences = crmDao.listPreferencesForCustomer(tenantId, profile.id)
                    .joinToString(" | ") { pref ->
                        val label = when {
                            pref.productName != null && !pref.productName.equals(pref.preferenceValue, ignoreCase = true) ->
                                "${pref.productName} - ${pref.preferenceValue}"
                            else -> pref.preferenceValue
                        }
                        "${pref.preferenceType}: $label"
                    }
                CustomerExportRow(
                    memberNumber = profile.memberNumber,
                    name = profile.name,
                    normalizedPhone = profile.phone.orEmpty(),
                    address = profile.address.orEmpty(),
                    whatsappMarketingConsent = profile.whatsappMarketingConsent == 1,
                    isActive = profile.isActive == 1,
                    mergedIntoMemberNumber = targetMember,
                    segments = segments,
                    preferences = preferences,
                    createdAtEpochMillis = profile.createdAt
                )
            }

            val bytes = when (format) {
                CustomerFileFormat.CSV -> CustomerCsvCodec.write(exportRows)
                CustomerFileFormat.XLSX -> CustomerXlsxCodec.write(exportRows)
            }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }.format(Date(now))
            val fileName = "pelanggan_parfummatrix_${stamp}.${format.extension}"

            // Audit log TANPA data pribadi (tanpa nama/telepon/alamat pelanggan)
            database.withTransaction {
                AuditHashChain.append(
                    dao = database.onboardingLicenseDao(),
                    tenantId = tenantId,
                    actorUserId = session.userId.value,
                    action = CustomerImportExportConstants.AUDIT_ACTION_CUSTOMERS_EXPORTED,
                    objectType = CustomerImportExportConstants.AUDIT_OBJECT_EXPORT,
                    objectId = idGenerator(),
                    reason = "Ekspor daftar pelanggan oleh OWNER",
                    changeSummary = "format=${format.code};scope=${if (activeOnly) "ACTIVE_ONLY" else "ALL"};row_count=${exportRows.size}",
                    occurredAt = now,
                    idGenerator = idGenerator
                )
            }

            DomainResult.Success(
                CustomerExportResult(
                    format = format,
                    fileName = fileName,
                    mimeType = format.mimeType,
                    rowCount = exportRows.size,
                    bytes = bytes
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal menyiapkan file ekspor pelanggan."
            )
        }
    }

    private suspend fun allocateNextMemberNumberLocked(
        tenantId: String,
        nowEpochMillis: Long
    ): String {
        val metaKey = CustomerConstants.memberSequenceMetadataKey(tenantId)
        val storedSeq = appMetadataDao.get(metaKey)?.value?.trim()?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        val existingMaxSeq = customerDao.getAllMemberNumbers(tenantId)
            .mapNotNull(CustomerConstants::parseSequenceFromMemberNumber)
            .maxOrNull() ?: 0L
        val nextSeq = maxOf(storedSeq, existingMaxSeq) + 1L
        appMetadataDao.upsert(
            AppMetadataEntity(
                key = metaKey,
                value = nextSeq.toString(),
                updatedAt = nowEpochMillis
            )
        )
        return CustomerConstants.formatMemberNumber(nextSeq)
    }

    private sealed interface RowValidation {
        data class Valid(
            val cleanName: String,
            val normalizedPhone: String?,
            val cleanAddress: String?
        ) : RowValidation

        data class Invalid(val reason: String) : RowValidation
    }

    private fun validateRowFields(
        rawName: String?,
        rawPhone: String?,
        rawAddress: String?
    ): RowValidation {
        val cleanName = rawName?.trim().orEmpty()
        if (cleanName.isEmpty()) {
            return RowValidation.Invalid("Nama pelanggan wajib diisi.")
        }
        if (cleanName.length > CustomerConstants.MAX_NAME_LENGTH) {
            return RowValidation.Invalid("Nama pelanggan melebihi ${CustomerConstants.MAX_NAME_LENGTH} karakter.")
        }
        val normalizedPhone = when (val res = CustomerPhoneNormalizer.normalize(rawPhone?.trim()?.ifEmpty { null })) {
            PhoneNormalizationResult.Empty -> null
            is PhoneNormalizationResult.Valid -> res.canonicalDigits
            is PhoneNormalizationResult.Invalid -> return RowValidation.Invalid(res.message)
        }
        val cleanAddress = rawAddress?.trim()?.take(CustomerConstants.MAX_ADDRESS_LENGTH)?.takeIf { it.isNotEmpty() }
        return RowValidation.Valid(cleanName, normalizedPhone, cleanAddress)
    }

    private fun computeBatchStatus(failedRows: Int): CustomerImportJobStatus =
        if (failedRows == 0) CustomerImportJobStatus.COMPLETED else CustomerImportJobStatus.PARTIAL

    private fun CustomerImportBatchEntity.toSummary(skippedCount: Int): CustomerImportJobSummary =
        CustomerImportJobSummary(
            id = id,
            fileFingerprint = fileFingerprint,
            fileNameSnapshot = fileNameSnapshot,
            status = when (status) {
                "PREVIEWED" -> CustomerImportJobStatus.PREVIEWED
                "PROCESSING" -> CustomerImportJobStatus.PROCESSING
                "COMPLETED" -> CustomerImportJobStatus.COMPLETED
                else -> CustomerImportJobStatus.PARTIAL
            },
            totalRows = totalRows,
            successRows = successRows,
            skippedCount = skippedCount,
            failedRows = failedRows,
            createdBy = createdBy,
            createdAtEpochMillis = createdAt,
            completedAtEpochMillis = completedAt
        )

    private fun CustomerImportRowEntity.toDomain(): CustomerImportRowRecord? {
        val rowStatus = when (status) {
            "PENDING" -> CustomerImportRowState.PENDING
            "IMPORTED" -> CustomerImportRowState.IMPORTED
            "SKIPPED_DUPLICATE" -> CustomerImportRowState.SKIPPED_DUPLICATE
            "FAILED" -> CustomerImportRowState.FAILED
            else -> return null
        }
        return CustomerImportRowRecord(
            id = id,
            batchId = batchId,
            sourceRowNumber = sourceRowNumber,
            rowFingerprint = rowFingerprint,
            customerId = customerId,
            status = rowStatus,
            errorCode = errorCode,
            errorSummary = errorSummary,
            processedAtEpochMillis = processedAt
        )
    }
}
