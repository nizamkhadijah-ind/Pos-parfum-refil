package com.sumberbarokah.posparfumrefill.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.DeviceBindingEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LicenseStateEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LoyaltyPointLedgerEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LoyaltyRewardLedgerEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.LoyaltyVisitEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.ProductCatalogEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.StoreProfileEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantEntity
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.customer.CreateCustomerInput
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerCsvCodec
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerFileFormat
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerImportColumnMapping
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerImportExportConstants
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerImportJobStatus
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerImportRowState
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.CustomerXlsxCodec
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.ExportCustomersUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.importexport.ParseCustomerImportFileUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.merge.MergeCustomersInput
import com.sumberbarokah.posparfumrefill.domain.customer.merge.MergeCustomersUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.preference.AddCustomerPreferenceInput
import com.sumberbarokah.posparfumrefill.domain.customer.preference.AddCustomerPreferenceUseCase
import com.sumberbarokah.posparfumrefill.domain.customer.preference.DeleteCustomerPreferenceInput
import com.sumberbarokah.posparfumrefill.domain.customer.preference.FragrancePreferenceType
import com.sumberbarokah.posparfumrefill.domain.customer.segment.CreateCustomerSegmentInput
import com.sumberbarokah.posparfumrefill.domain.customer.segment.SegmentMembershipInput
import com.sumberbarokah.posparfumrefill.domain.customer.segment.SetCustomerSegmentActiveInput
import com.sumberbarokah.posparfumrefill.domain.customer.segment.UpdateCustomerSegmentInput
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
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoomCrmAdvancedRepositoryTest {

    private lateinit var context: Context
    private lateinit var dbFile: File
    private lateinit var database: PosParfumDatabase
    private var now = 1_767_500_000_000L
    private var seq = 0
    private val clock = ClockProvider { ++now }

    private val tenantA = TenantId("tenant-t19-a")
    private val tenantB = TenantId("tenant-t19-b")
    private val ownerA = UserId("owner-t19-a")
    private val cashierA = UserId("cashier-t19-a")
    private val ownerB = UserId("owner-t19-b")
    private val deviceA = DeviceId("device-t19-a")
    private val deviceB = DeviceId("device-t19-b")

    private lateinit var customerRepo: RoomCustomerRepository
    private lateinit var prefRepo: RoomCustomerPreferenceRepository
    private lateinit var segRepo: RoomCustomerSegmentRepository
    private lateinit var importExportRepo: RoomCustomerImportExportRepository
    private lateinit var mergeRepo: RoomCustomerMergeRepository

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        dbFile = context.getDatabasePath("t19_crm_advanced_test.db")
        dbFile.parentFile?.mkdirs()
        dbFile.delete()

        database = Room.databaseBuilder(context, PosParfumDatabase::class.java, dbFile.name)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .build()

        customerRepo = RoomCustomerRepository(database, clock, idGenerator = { "cust-${++seq}" })
        prefRepo = RoomCustomerPreferenceRepository(database, clock, idGenerator = { "pref-${++seq}" })
        segRepo = RoomCustomerSegmentRepository(database, clock, idGenerator = { "seg-${++seq}" })
        importExportRepo = RoomCustomerImportExportRepository(database, clock, idGenerator = { "imp-${++seq}" })
        mergeRepo = RoomCustomerMergeRepository(database, clock, idGenerator = { "mrg-${++seq}" })

        seedBaseData()
    }

    @After
    fun tearDown() {
        database.close()
        dbFile.delete()
    }

    // TC-132..TC-133: Preferensi aroma (6 tipe, preference_value NOT NULL, updated_at, created_by, produk opsional, RBAC & tenant)
    @Test
    fun preferences_supportAllTypesOptionalProductRbacAndTenantIsolation() = runBlocking {
        val owner = ownerSession(tenantA, ownerA, deviceA)
        val cashier = cashierSession(tenantA, cashierA, deviceA)
        val otherOwner = ownerSession(tenantB, ownerB, deviceB)

        val cA = (customerRepo.createCustomer(owner, CreateCustomerInput("Sari", "081211110001")) as DomainResult.Success).data
        val addUseCase = AddCustomerPreferenceUseCase(prefRepo)

        // All 6 preference types accepted
        FragrancePreferenceType.entries.forEach { type ->
            val res = addUseCase.execute(
                owner,
                AddCustomerPreferenceInput(
                    customerId = cA.id,
                    preferenceType = type,
                    productId = if (type == FragrancePreferenceType.LIKES) "prod-a1" else null,
                    preferenceText = if (type == FragrancePreferenceType.LIKES) null else "Catatan ${type.code}"
                )
            )
            assertTrue("Expected success for $type but got $res", res is DomainResult.Success)
            val saved = (res as DomainResult.Success).data
            assertEquals(ownerA.value, saved.createdBy)
            assertTrue(saved.updatedAtEpochMillis >= saved.createdAtEpochMillis)
            if (type == FragrancePreferenceType.LIKES) {
                assertEquals("Baccarat", saved.preferenceValue)
            } else {
                assertEquals("Catatan ${type.code}", saved.preferenceValue)
            }
        }

        // Empty product and empty text rejected
        val emptyRes = addUseCase.execute(
            owner,
            AddCustomerPreferenceInput(cA.id, FragrancePreferenceType.CHARACTER, null, "   ")
        )
        assertTrue(emptyRes is DomainResult.Failure)

        // Cross-tenant product rejected
        val crossProductRes = prefRepo.addPreference(
            owner,
            AddCustomerPreferenceInput(cA.id, FragrancePreferenceType.LIKES, "prod-b1", "Cross")
        )
        assertTrue(crossProductRes is DomainResult.Failure)

        // CASHIER can read but cannot mutate
        val cashierList = prefRepo.listPreferences(cashier, cA.id) as DomainResult.Success
        assertEquals(6, cashierList.data.size)
        val cashierAdd = addUseCase.execute(
            cashier,
            AddCustomerPreferenceInput(cA.id, FragrancePreferenceType.AVOIDS, null, "Dilarang kasir")
        )
        assertTrue(cashierAdd is DomainResult.Failure && cashierAdd.code == ErrorCode.PERMISSION_DENIED)

        // Tenant B cannot see or delete Tenant A preferences
        val bList = prefRepo.listPreferences(otherOwner, cA.id)
        assertTrue(bList is DomainResult.Failure)

        val firstPref = cashierList.data.first()
        val delRes = prefRepo.deletePreference(owner, DeleteCustomerPreferenceInput(firstPref.id))
        assertTrue(delRes is DomainResult.Success)
        assertEquals(5, (prefRepo.listPreferences(owner, cA.id) as DomainResult.Success).data.size)
    }

    // TC-134..TC-136: Segmentasi pelanggan (updated_at, created_by, unik case-insensitive, multi-segmen, idempoten, nonaktif)
    @Test
    fun segments_crudUniqueMultiMembershipIdempotentAndDeactivate() = runBlocking {
        val owner = ownerSession(tenantA, ownerA, deviceA)
        val cashier = cashierSession(tenantA, cashierA, deviceA)
        val otherOwner = ownerSession(tenantB, ownerB, deviceB)

        val cA = (customerRepo.createCustomer(owner, CreateCustomerInput("Dina", "081211110002")) as DomainResult.Success).data
        val s1 = (segRepo.createSegment(owner, CreateCustomerSegmentInput("VIP", "Belanja rutin")) as DomainResult.Success).data
        val s2 = (segRepo.createSegment(owner, CreateCustomerSegmentInput("Kantor", "Aroma lembut")) as DomainResult.Success).data
        assertEquals(ownerA.value, s1.createdBy)
        assertTrue(s1.updatedAtEpochMillis >= s1.createdAtEpochMillis)

        // Case-insensitive duplicate in same tenant rejected
        val dupRes = segRepo.createSegment(owner, CreateCustomerSegmentInput("  vip  ", "Duplikat"))
        assertTrue(dupRes is DomainResult.Failure)

        // Same name in different tenant allowed
        val bSeg = segRepo.createSegment(otherOwner, CreateCustomerSegmentInput("VIP", "Tenant B"))
        assertTrue(bSeg is DomainResult.Success)

        // Update name updates updated_at
        val updated = (segRepo.updateSegment(owner, UpdateCustomerSegmentInput(s1.id, "VIP Utama", "Prioritas")) as DomainResult.Success).data
        assertEquals("VIP Utama", updated.segmentName)
        assertTrue(updated.updatedAtEpochMillis > s1.updatedAtEpochMillis)
        assertEquals(ownerA.value, updated.createdBy)

        // Multiple segments per customer & idempotent add/remove; created_by stored
        assertTrue(segRepo.addCustomerToSegment(owner, SegmentMembershipInput(s1.id, cA.id)) is DomainResult.Success)
        assertTrue(segRepo.addCustomerToSegment(owner, SegmentMembershipInput(s1.id, cA.id)) is DomainResult.Success)
        assertTrue(segRepo.addCustomerToSegment(owner, SegmentMembershipInput(s2.id, cA.id)) is DomainResult.Success)
        val memberRow = database.crmAdvancedDao().getSegmentMember(tenantA.value, s1.id, cA.id)
        assertNotNull(memberRow)
        assertEquals(ownerA.value, memberRow!!.createdBy)
        val assigned = (segRepo.listSegmentsForCustomer(cashier, cA.id) as DomainResult.Success).data
        assertEquals(2, assigned.size)

        // Deactivate segment blocks new additions, keeps history
        val cA2 = (customerRepo.createCustomer(owner, CreateCustomerInput("Rani", "081211110003")) as DomainResult.Success).data
        assertTrue(segRepo.setSegmentActive(owner, SetCustomerSegmentActiveInput(s2.id, isActive = false)) is DomainResult.Success)
        val addToInactive = segRepo.addCustomerToSegment(owner, SegmentMembershipInput(s2.id, cA2.id))
        assertTrue(addToInactive is DomainResult.Failure)

        // Idempotent remove
        assertTrue(segRepo.removeCustomerFromSegment(owner, SegmentMembershipInput(s2.id, cA.id)) is DomainResult.Success)
        assertTrue(segRepo.removeCustomerFromSegment(owner, SegmentMembershipInput(s2.id, cA.id)) is DomainResult.Success)
        assertEquals(1, (segRepo.listSegmentsForCustomer(owner, cA.id) as DomainResult.Success).data.size)

        // CASHIER cannot mutate segments
        val cashierCreate = segRepo.createSegment(cashier, CreateCustomerSegmentInput("Dilarang"))
        assertTrue(cashierCreate is DomainResult.Failure && cashierCreate.code == ErrorCode.PERMISSION_DENIED)
    }

    // TC-137..TC-141: Impor CSV/XLSX offline, batch/row schema contract, zero raw PII, partial failure, idempotent retry FAILED-only
    @Test
    fun import_csvAndXlsxOfflinePartialRetryIdempotencyAndSecurity() = runBlocking {
        val owner = ownerSession(tenantA, ownerA, deviceA)
        val existing = (customerRepo.createCustomer(owner, CreateCustomerInput("Lama", "081299990001")) as DomainResult.Success).data

        val csvContent = "\uFEFFmember_number;Nama;No WA;Alamat;whatsapp_marketing_consent\n" +
            "CST999999;Budi;0812-3333-4444;Jl. Kenanga;true\n" +
            "CST888888;Duplikat Lama;+62 812 9999 0001;Jl. Baru;1\n" +
            "CST777777;Telepon Buruk;123;Jl. Salah;yes\n" +
            "CST666666;;081255556666;Tanpa Nama;true\n"
        val csvBytes = csvContent.toByteArray(StandardCharsets.UTF_8)

        val parseUseCase = ParseCustomerImportFileUseCase()
        val parsed = (parseUseCase.execute(owner, "pelanggan.csv", csvBytes) as DomainResult.Success).data
        assertTrue(parsed.detectedMemberNumberColumn)
        assertTrue(parsed.detectedConsentColumn)

        val mapping = CustomerImportColumnMapping(nameColumnIndex = 1, phoneColumnIndex = 2, addressColumnIndex = 3)
        val preview = (importExportRepo.previewImport(owner, parsed, mapping) as DomainResult.Success).data
        assertEquals(1, preview.validCount)
        assertEquals(1, preview.duplicateCount)
        assertEquals(2, preview.invalidCount)

        val exec = (importExportRepo.executeImport(owner, parsed, mapping) as DomainResult.Success).data
        assertFalse(exec.reusedExistingJob)
        assertEquals(CustomerImportJobStatus.PARTIAL, exec.job.status)
        assertEquals("pelanggan.csv", exec.job.fileNameSnapshot)
        assertEquals(1, exec.job.successRows)
        assertEquals(1, exec.job.skippedCount)
        assertEquals(2, exec.job.failedRows)
        assertEquals(ownerA.value, exec.job.createdBy)
        assertNotNull(exec.job.completedAtEpochMillis)

        // Verify error_code & row_fingerprint contracts
        val importedRow = exec.rows.first { it.sourceRowNumber == 1 }
        val dupRow = exec.rows.first { it.sourceRowNumber == 2 }
        val badPhoneRow = exec.rows.first { it.sourceRowNumber == 3 }
        val emptyNameRow = exec.rows.first { it.sourceRowNumber == 4 }
        assertEquals(CustomerImportRowState.IMPORTED, importedRow.status)
        assertNotNull(importedRow.customerId)
        assertEquals(CustomerImportRowState.SKIPPED_DUPLICATE, dupRow.status)
        assertEquals(CustomerImportExportConstants.ERROR_CODE_DUPLICATE_PHONE, dupRow.errorCode)
        assertEquals(CustomerImportRowState.FAILED, badPhoneRow.status)
        assertEquals(CustomerImportExportConstants.ERROR_CODE_ROW_VALIDATION_FAILED, badPhoneRow.errorCode)
        assertEquals(CustomerImportRowState.FAILED, emptyNameRow.status)
        assertEquals(CustomerImportExportConstants.ERROR_CODE_ROW_VALIDATION_FAILED, emptyNameRow.errorCode)
        assertTrue(exec.rows.all { it.rowFingerprint.length == 64 && it.processedAtEpochMillis != null })

        // Verify NO raw PII columns exist in customer_import_row
        val rowColumns = mutableSetOf<String>()
        database.openHelper.readableDatabase.query("PRAGMA table_info(customer_import_row)").use { c ->
            while (c.moveToNext()) rowColumns.add(c.getString(c.getColumnIndexOrThrow("name")))
        }
        assertFalse(rowColumns.contains("raw_name"))
        assertFalse(rowColumns.contains("raw_phone"))
        assertFalse(rowColumns.contains("raw_address"))

        // Imported customer got auto-generated CST000002 (NOT CST999999) and consent=false
        val budi = database.customerDao().getByNormalizedPhone(tenantA.value, "6281233334444")
        assertNotNull(budi)
        assertEquals("CST000002", budi!!.memberNumber)
        assertEquals(0, budi.whatsappMarketingConsent)

        // Existing customer was NOT overwritten by duplicate row
        val existingAfter = database.customerDao().getById(tenantA.value, existing.id)!!
        assertEquals("Lama", existingAfter.name)

        // Re-importing exact same file fingerprint reuses batch without creating duplicate customers
        val replay = (importExportRepo.executeImport(owner, parsed, mapping) as DomainResult.Success).data
        assertTrue(replay.reusedExistingJob)
        assertEquals(exec.job.id, replay.job.id)
        assertEquals(1, replay.job.successRows)
        val replayImportedRow = replay.rows.first { it.sourceRowNumber == 1 }
        assertEquals(importedRow.customerId, replayImportedRow.customerId)
        assertEquals(importedRow.processedAtEpochMillis, replayImportedRow.processedAtEpochMillis)

        // Retry with mismatched file fingerprint must be rejected
        val otherParsed = (parseUseCase.execute(
            owner,
            "lain.csv",
            "Nama;No WA\nOrang Lain;081200009999\n".toByteArray(StandardCharsets.UTF_8)
        ) as DomainResult.Success).data
        val mismatchRes = importExportRepo.retryFailedRows(
            owner,
            exec.job.id,
            otherParsed,
            CustomerImportColumnMapping(0, 1, null)
        )
        assertTrue(mismatchRes is DomainResult.Failure)

        // Retry FAILED-only using matching batch fingerprint and corrected row #3 payload in memory
        val correctedRows = parsed.rows.toMutableList().apply {
            val row3 = this[2].toMutableList()
            row3[2] = "081277778888"
            this[2] = row3
        }
        val correctedTable = parsed.copy(rows = correctedRows)
        val retried = (importExportRepo.retryFailedRows(owner, exec.job.id, correctedTable, mapping) as DomainResult.Success).data
        assertEquals(2, retried.job.successRows)
        assertEquals(1, retried.job.skippedCount)
        assertEquals(1, retried.job.failedRows)
        assertEquals(CustomerImportJobStatus.PARTIAL, retried.job.status)

        val fixedRow = retried.rows.first { it.sourceRowNumber == 3 }
        assertEquals(CustomerImportRowState.IMPORTED, fixedRow.status)
        assertNull(fixedRow.errorCode)
        assertNotNull(fixedRow.customerId)

        // Previously IMPORTED and SKIPPED_DUPLICATE rows were untouched
        val untouchedImported = retried.rows.first { it.sourceRowNumber == 1 }
        val untouchedSkipped = retried.rows.first { it.sourceRowNumber == 2 }
        assertEquals(importedRow.customerId, untouchedImported.customerId)
        assertEquals(importedRow.processedAtEpochMillis, untouchedImported.processedAtEpochMillis)
        assertEquals(dupRow.processedAtEpochMillis, untouchedSkipped.processedAtEpochMillis)

        // Formula injection neutralization
        assertEquals("'=SUM(A1:A2)", CustomerImportExportConstants.sanitizeSpreadsheetCell("=SUM(A1:A2)"))
        assertEquals("'+cmd", CustomerImportExportConstants.sanitizeSpreadsheetCell("+cmd"))

        // Corrupted files, unsupported extension, and XXE XLSX never crash
        assertTrue(parseUseCase.execute(owner, "data.pdf", "hello".toByteArray()) is DomainResult.Failure)
        assertTrue(parseUseCase.execute(owner, "bad.csv", byteArrayOf(0, 1, 2, 3)) is DomainResult.Failure)
        assertTrue(parseUseCase.execute(owner, "bad.xlsx", "not a zip".toByteArray()) is DomainResult.Failure)
        assertTrue(parseUseCase.execute(owner, "xxe.xlsx", buildXxeZipBytes()) is DomainResult.Failure)
        assertTrue(CustomerCsvCodec.parse("empty.csv", ByteArray(0)) is DomainResult.Failure)
    }

    // TC-142: Ekspor OWNER-only, konfirmasi wajib, round-trip CSV & XLSX, audit log tanpa PII berlebih
    @Test
    fun export_requiresOwnerConfirmationRoundTripsXlsxAndAuditsWithoutPii() = runBlocking {
        val owner = ownerSession(tenantA, ownerA, deviceA)
        val cashier = cashierSession(tenantA, cashierA, deviceA)
        customerRepo.createCustomer(owner, CreateCustomerInput("Ani", "081200001234", "Jl. Sudirman 10"))

        val exportUseCase = ExportCustomersUseCase(importExportRepo)

        // Without confirmation rejected
        val unconfirmed = exportUseCase.execute(owner, CustomerFileFormat.CSV, activeOnly = false, confirmedByOwner = false)
        assertTrue(unconfirmed is DomainResult.Failure)

        // CASHIER rejected
        val cashierRes = exportUseCase.execute(cashier, CustomerFileFormat.CSV, activeOnly = false, confirmedByOwner = true)
        assertTrue(cashierRes is DomainResult.Failure && cashierRes.code == ErrorCode.PERMISSION_DENIED)

        // XLSX export & parse round-trip offline
        val xlsxRes = (exportUseCase.execute(owner, CustomerFileFormat.XLSX, activeOnly = true, confirmedByOwner = true) as DomainResult.Success).data
        assertEquals(1, xlsxRes.rowCount)
        val parsedXlsx = (CustomerXlsxCodec.parse(xlsxRes.fileName, xlsxRes.bytes) as DomainResult.Success).data
        assertEquals(1, parsedXlsx.rows.size)
        assertTrue(parsedXlsx.rows.first().contains("Ani"))
        assertTrue(parsedXlsx.rows.first().contains("6281200001234"))

        // Audit log recorded WITHOUT raw phone/address/name PII
        database.openHelper.readableDatabase.query(
            "SELECT action, change_summary FROM audit_log WHERE tenant_id = ? AND action = ?",
            arrayOf(tenantA.value, CustomerImportExportConstants.AUDIT_ACTION_CUSTOMERS_EXPORTED)
        ).use { c ->
            assertTrue(c.moveToFirst())
            val summary = c.getString(1)
            assertFalse("Audit summary must not leak phone", summary.contains("6281200001234"))
            assertFalse("Audit summary must not leak address", summary.contains("Sudirman"))
            assertFalse("Audit summary must not leak name", summary.contains("Ani"))
        }
    }

    // TC-143..TC-146: Merge profil atomik (OWNER-only, alasan wajib, snapshot utuh, preferensi/segmen/poin/BISI pindah, visit immutable, CST tidak dipakai ulang, rollback)
    @Test
    fun merge_reassignsRelationsPreservesSnapshotsAndRollsBackOnFailure() = runBlocking {
        val owner = ownerSession(tenantA, ownerA, deviceA)
        val cashier = cashierSession(tenantA, cashierA, deviceA)

        val target = (customerRepo.createCustomer(owner, CreateCustomerInput("Sari Utama", null, "Jl. Utama")) as DomainResult.Success).data
        val source = (customerRepo.createCustomer(
            owner,
            CreateCustomerInput("Sari Duplikat", "081288889999", "Jl. Lama", whatsappMarketingConsent = true)
        ) as DomainResult.Success).data

        prefRepo.addPreference(owner, AddCustomerPreferenceInput(target.id, FragrancePreferenceType.LIKES, "prod-a1", "Manis"))
        prefRepo.addPreference(owner, AddCustomerPreferenceInput(source.id, FragrancePreferenceType.LIKES, "prod-a1", "Manis"))
        prefRepo.addPreference(owner, AddCustomerPreferenceInput(source.id, FragrancePreferenceType.AVOIDS, null, "Terlalu menyengat"))

        val segShared = (segRepo.createSegment(owner, CreateCustomerSegmentInput("Loyal")) as DomainResult.Success).data
        val segSourceOnly = (segRepo.createSegment(owner, CreateCustomerSegmentInput("Promo")) as DomainResult.Success).data
        segRepo.addCustomerToSegment(owner, SegmentMembershipInput(segShared.id, target.id))
        segRepo.addCustomerToSegment(owner, SegmentMembershipInput(segShared.id, source.id))
        segRepo.addCustomerToSegment(owner, SegmentMembershipInput(segSourceOnly.id, source.id))

        insertSaleTransaction("tx-src-1", tenantA.value, source.id, source.memberNumber, source.name)

        database.promotionLoyaltyDao().insertPointLedgerIgnore(
            LoyaltyPointLedgerEntity(
                id = "pt-src-1",
                tenantId = tenantA.value,
                customerId = source.id,
                transactionId = "tx-src-1",
                movementType = "EARN",
                pointsDelta = 50,
                reason = "Earn",
                actorUserId = ownerA.value,
                occurredAt = now,
                expiresAt = null,
                idempotencyKey = "idem-pt-s1"
            )
        )
        database.promotionLoyaltyDao().insertRewardLedgerIgnore(
            LoyaltyRewardLedgerEntity(
                id = "rw-src-1",
                tenantId = tenantA.value,
                customerId = source.id,
                programCode = "BISI",
                rewardType = "EARN",
                rewardDelta = 1,
                rewardLabelSnapshot = "Gratis 1x Refill (BISI)",
                sourceTransactionId = "tx-src-1",
                reason = "Grant",
                actorUserId = ownerA.value,
                occurredAt = now,
                idempotencyKey = "idem-rw-s1"
            )
        )
        database.promotionLoyaltyDao().insertVisitIgnore(
            LoyaltyVisitEntity(
                id = "vis-src-1",
                tenantId = tenantA.value,
                customerId = source.id,
                transactionId = "tx-src-1",
                visitStatus = "ACTIVE",
                createdAt = now
            )
        )

        val mergeUseCase = MergeCustomersUseCase(mergeRepo)

        // CASHIER & empty reason rejected
        assertTrue(
            mergeUseCase.execute(cashier, MergeCustomersInput(target.id, source.id, "Duplikat")) is DomainResult.Failure
        )
        assertTrue(
            mergeUseCase.execute(owner, MergeCustomersInput(target.id, source.id, "   ")) is DomainResult.Failure
        )

        // Mid-transaction failure rolls back EVERYTHING atomically
        val failingMergeRepo = RoomCustomerMergeRepository(
            database = database,
            clockProvider = clock,
            idGenerator = { "failmrg-${++seq}" },
            onBeforeCommitForTest = { _, _ -> throw IllegalStateException("Simulated crash") }
        )
        var crashed = false
        try {
            failingMergeRepo.mergeCustomers(
                owner,
                MergeCustomersInput(target.id, source.id, "Test rollback", adoptSourcePhoneIfTargetEmpty = true)
            )
        } catch (_: IllegalStateException) {
            crashed = true
        }
        assertTrue("Expected simulated crash to propagate after rollback", crashed)
        assertEquals(1, database.customerDao().getById(tenantA.value, source.id)!!.isActive)
        assertNull(database.customerDao().getById(tenantA.value, target.id)!!.phone)
        assertEquals(50L, database.promotionLoyaltyDao().getPointBalance(tenantA.value, source.id))
        database.openHelper.readableDatabase.query(
            "SELECT customer_id FROM sale_transaction WHERE id = 'tx-src-1'"
        ).use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(source.id, c.getString(0))
        }

        // Real merge succeeds atomically
        val preview = (mergeRepo.previewMerge(owner, target.id, source.id) as DomainResult.Success).data
        assertEquals(1, preview.transactionsToReassign)
        assertEquals(1, preview.preferencesToMove)
        assertEquals(1, preview.segmentsToMove)
        assertEquals(50L, preview.sourcePointsBalance)
        assertEquals(1L, preview.sourceBisiRewardBalance)
        assertEquals(1, preview.sourceHistoricalVisitsCount)
        assertTrue(preview.canAdoptSourcePhone)

        val merged = (mergeUseCase.execute(
            owner,
            MergeCustomersInput(target.id, source.id, "Profil ganda Sari", adoptSourcePhoneIfTargetEmpty = true)
        ) as DomainResult.Success).data
        assertEquals(1, merged.transactionsReassigned)
        assertEquals(1, merged.preferencesMoved)
        assertEquals(1, merged.segmentsMoved)
        assertEquals(1, merged.segmentsSkippedDuplicate)
        assertEquals(50L, merged.pointsTransferred)
        assertEquals(1L, merged.bisiRewardsTransferred)
        assertEquals(1, merged.historicalVisitsRetainedOnSource)
        assertTrue(merged.adoptedSourcePhone)

        // Source deactivated, merged_into points to target, CST immutable
        val sourceAfter = database.customerDao().getById(tenantA.value, source.id)!!
        assertEquals(0, sourceAfter.isActive)
        assertEquals(target.id, sourceAfter.mergedIntoCustomerId)
        assertEquals(source.memberNumber, sourceAfter.memberNumber)

        // Target adopted phone, consent was NOT auto-enabled
        val targetAfter = database.customerDao().getById(tenantA.value, target.id)!!
        assertEquals("6281288889999", targetAfter.phone)
        assertEquals(0, targetAfter.whatsappMarketingConsent)

        // Source CST number is NEVER reused
        val nextCust = (customerRepo.createCustomer(owner, CreateCustomerInput("Pelanggan Baru")) as DomainResult.Success).data
        assertEquals("CST000003", nextCust.memberNumber)

        // Transaction reassigned, receipt snapshot preserved verbatim
        database.openHelper.readableDatabase.query(
            "SELECT customer_id, customer_member_number_snapshot, customer_name_snapshot FROM sale_transaction WHERE id = 'tx-src-1'"
        ).use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(target.id, c.getString(0))
            assertEquals(source.memberNumber, c.getString(1))
            assertEquals(source.name, c.getString(2))
        }

        // Preferences & segments consolidated cleanly
        assertEquals(2, (prefRepo.listPreferences(owner, target.id) as DomainResult.Success).data.size)
        assertEquals(2, (segRepo.listSegmentsForCustomer(owner, target.id) as DomainResult.Success).data.size)

        // Loyalty points & BISI rewards transferred via append-only debit/credit entries
        assertEquals(0L, database.promotionLoyaltyDao().getPointBalance(tenantA.value, source.id))
        assertEquals(50L, database.promotionLoyaltyDao().getPointBalance(tenantA.value, target.id))
        assertEquals(0L, database.promotionLoyaltyDao().getRewardBalance(tenantA.value, source.id))
        assertEquals(1L, database.promotionLoyaltyDao().getRewardBalance(tenantA.value, target.id))
    }

    private fun insertSaleTransaction(
        txId: String,
        tenantId: String,
        customerId: String,
        memberSnap: String,
        nameSnap: String
    ) {
        val db = database.openHelper.writableDatabase
        val cartId = "cart-$txId"
        val attId = "att-$txId"
        db.execSQL(
            "INSERT INTO cart (id, tenant_id, cashier_user_id, status, created_at, updated_at) VALUES (?, ?, ?, 'COMPLETED', ?, ?)",
            arrayOf<Any?>(cartId, tenantId, ownerA.value, now, now)
        )
        db.execSQL(
            "INSERT INTO checkout_attempt (id, tenant_id, cart_id, idempotency_key, payload_hash, status, result_transaction_id, error_code, created_at, updated_at) VALUES (?, ?, ?, ?, 'hash', 'SUCCEEDED', ?, NULL, ?, ?)",
            arrayOf<Any?>(attId, tenantId, cartId, "idem-$txId", txId, now, now)
        )
        db.execSQL(
            """
            INSERT INTO sale_transaction (
                id, tenant_id, transaction_number, cart_id, checkout_attempt_id,
                customer_id, customer_member_number_snapshot, customer_name_snapshot, customer_contact_snapshot,
                cashier_user_id, cashier_name_snapshot, store_name_snapshot, store_address_snapshot, store_phone_snapshot,
                status, gross_total, discount_total, grand_total, settled_at, created_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, NULL, ?, 'Owner A', 'Parfum A', NULL, NULL, 'SETTLED', 50000, 0, 50000, ?, ?)
            """.trimIndent(),
            arrayOf<Any?>(txId, tenantId, "TRX-$txId", cartId, attId, customerId, memberSnap, nameSnap, ownerA.value, now, now)
        )
    }

    private fun buildXxeZipBytes(): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
            val xxe = """<?xml version="1.0"?><!DOCTYPE foo [<!ENTITY xxe SYSTEM "file:///etc/passwd">]><worksheet><sheetData><row r="1"><c r="A1" t="inlineStr"><is><t>&xxe;</t></is></c></row></sheetData></worksheet>"""
            zip.write(xxe.toByteArray(StandardCharsets.UTF_8))
            zip.closeEntry()
        }
        return out.toByteArray()
    }

    private suspend fun seedBaseData() {
        database.tenantCoreDao().insertTenant(
            TenantEntity(tenantA.value, "TA", "Parfum A", "Owner A", "0812000", TenantStatus.ACTIVE, now, now, now)
        )
        database.tenantCoreDao().insertTenant(
            TenantEntity(tenantB.value, "TB", "Parfum B", "Owner B", "0812001", TenantStatus.ACTIVE, now, now, now)
        )
        database.onboardingLicenseDao().insertStoreProfile(
            StoreProfileEntity("sp-a", tenantA.value, "Jl. A", "021", "0812000", "Parfum A", now, now)
        )
        database.tenantCoreDao().insertUser(AppUserEntity(ownerA.value, tenantA.value, "Owner A", UserRole.OWNER, 1, now, now))
        database.tenantCoreDao().insertUser(AppUserEntity(cashierA.value, tenantA.value, "Kasir A", UserRole.CASHIER, 1, now, now))
        database.tenantCoreDao().insertUser(AppUserEntity(ownerB.value, tenantB.value, "Owner B", UserRole.OWNER, 1, now, now))
        database.onboardingLicenseDao().insertDeviceBinding(DeviceBindingEntity("db-a", tenantA.value, deviceA.value, "ACTIVE", now, null, "AUTH-A", now))
        database.onboardingLicenseDao().insertDeviceBinding(DeviceBindingEntity("db-b", tenantB.value, deviceB.value, "ACTIVE", now, null, "AUTH-B", now))
        database.onboardingLicenseDao().insertLicenseState(
            LicenseStateEntity("ls-a", tenantA.value, PlanCode.BIASA, SubscriptionStatus.ACTIVE, null, null, now - 10_000L, now + 86_400_000L * 30, now + 86_400_000L * 37, 0, now, now, 1L, null, null, 0, now)
        )
        database.onboardingLicenseDao().insertLicenseState(
            LicenseStateEntity("ls-b", tenantB.value, PlanCode.BIASA, SubscriptionStatus.ACTIVE, null, null, now - 10_000L, now + 86_400_000L * 30, now + 86_400_000L * 37, 0, now, now, 1L, null, null, 0, now)
        )
        database.catalogStockCoreDao().insertProduct(
            ProductCatalogEntity("prod-a1", tenantA.value, "REFILL", "Baccarat", "MFK", 1, now, now)
        )
        database.catalogStockCoreDao().insertProduct(
            ProductCatalogEntity("prod-b1", tenantB.value, "REFILL", "Oud", "Creed", 1, now, now)
        )
    }

    private fun ownerSession(tenantId: TenantId, userId: UserId, deviceId: DeviceId) = SessionContext(
        tenantId = tenantId,
        userId = userId,
        role = UserRole.OWNER,
        deviceId = deviceId,
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.OWNER),
        isAuthenticated = true,
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.BIASA,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION", "VIEW_HISTORY", "VIEW_REPORTS"),
            clockAnomaly = false,
            verifiedAtEpochMillis = now
        )
    )

    private fun cashierSession(tenantId: TenantId, userId: UserId, deviceId: DeviceId) = SessionContext(
        tenantId = tenantId,
        userId = userId,
        role = UserRole.CASHIER,
        deviceId = deviceId,
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.CASHIER),
        isAuthenticated = true,
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.BIASA,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION", "VIEW_HISTORY"),
            clockAnomaly = false,
            verifiedAtEpochMillis = now
        )
    )
}
