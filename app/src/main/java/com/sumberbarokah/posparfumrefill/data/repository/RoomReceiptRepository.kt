package com.sumberbarokah.posparfumrefill.data.repository

import android.database.sqlite.SQLiteException
import androidx.room.withTransaction
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.cart.CUSTOMER_LABEL_FREE_METHANOL_WASH
import com.sumberbarokah.posparfumrefill.domain.checkout.SaleTransactionStatus
import com.sumberbarokah.posparfumrefill.domain.history.TransactionHistoryConstants
import com.sumberbarokah.posparfumrefill.domain.license.LicenseEntitlement
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentMethod
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentStatus
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptComponentLine
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptConstants
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptDiscountSummary
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptFreeServiceLine
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptItemLine
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptOutputChannel
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptPaymentLine
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptRefundSummary
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptRepository
import com.sumberbarokah.posparfumrefill.domain.receipt.ReceiptSnapshot
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import java.util.UUID

/**
 * Implementasi Room untuk T12.
 * Membaca HANYA dari tabel snapshot transaksi historis (`sale_transaction`, `sale_line`,
 * `sale_line_component`, `sale_line_service`, `payment`, `discount_application`, `refund`).
 * Tidak pernah membaca ulang nama/harga terbaru dari tabel master, serta tidak pernah
 * menyertakan HPP atau volume metanol internal pada model struk.
 */
class RoomReceiptRepository(
    private val database: PosParfumDatabase,
    private val clockProvider: ClockProvider,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
    private val monotonicExpectedWallTimeProvider: () -> Long? = { null }
) : ReceiptRepository {

    private val checkoutDao get() = database.checkoutDao()
    private val refundDao get() = database.refundDao()
    private val cashSessionDao get() = database.cashSessionDao()
    private val onboardingDao get() = database.onboardingLicenseDao()

    override suspend fun getReceiptSnapshot(
        session: SessionContext,
        transactionId: String
    ): DomainResult<ReceiptSnapshot> = try {
        val guard = LiveAccessGuard.verify(
            database = database,
            session = session,
            nowEpochMillis = clockProvider.nowEpochMillis(),
            requireOwner = false,
            requiredPermissions = setOf(TransactionHistoryConstants.PERMISSION_VIEW_TRANSACTION_HISTORY),
            requiredEntitlement = LicenseEntitlement.VIEW_HISTORY,
            expectedMonotonicWallTimeMillis = monotonicExpectedWallTimeProvider()
        )
        if (guard is DomainResult.Failure) return guard
        val tenantId = session.tenantId.value

        val tx = checkoutDao.getSaleTransactionById(tenantId, transactionId)
            ?: return DomainResult.Failure(
                code = ErrorCode.TENANT_MISMATCH,
                safeMessage = "Transaksi tidak ditemukan pada toko aktif."
            )

        val saleLines = checkoutDao.getSaleLinesByTransaction(tenantId, tx.id)
        val lineIds = saleLines.map { it.id }

        val componentsByLine = if (lineIds.isNotEmpty()) {
            checkoutDao.getSaleLineComponentsByLines(tenantId, lineIds).groupBy { it.saleLineId }
        } else {
            emptyMap()
        }

        val servicesByLine = if (lineIds.isNotEmpty()) {
            checkoutDao.getSaleLineServicesByLines(tenantId, lineIds).groupBy { it.saleLineId }
        } else {
            emptyMap()
        }

        val payments = checkoutDao.getPaymentsByTransaction(tenantId, tx.id)
        val discountApps = checkoutDao.getDiscountApplicationsByTransaction(tenantId, tx.id)
        val refunds = refundDao.getRefundsForTransaction(tenantId, tx.id)
            .filter { it.isNonVoided() }

        val printCount = cashSessionDao.getAuditLogsForObjectAction(
            tenantId = tenantId,
            objectType = ReceiptConstants.AUDIT_OBJECT_RECEIPT,
            objectId = tx.id,
            action = ReceiptOutputChannel.BLUETOOTH_PRINT.auditAction
        ).size

        val pdfExportCount = cashSessionDao.getAuditLogsForObjectAction(
            tenantId = tenantId,
            objectType = ReceiptConstants.AUDIT_OBJECT_RECEIPT,
            objectId = tx.id,
            action = ReceiptOutputChannel.PDF_EXPORT.auditAction
        ).size

        val itemLines = saleLines.map { line ->
            val comps = componentsByLine[line.id].orEmpty()
                .sortedBy { it.componentOrder }
                .map { c ->
                    // Sengaja TIDAK memetakan unitCostScaledSnapshot / costAmount (HPP)
                    ReceiptComponentLine(
                        componentNameSnapshot = c.componentNameSnapshot,
                        percentageSnapshot = c.percentageSnapshot,
                        quantityMl = c.quantityMl,
                        sellPricePerMlSnapshot = Rupiah(c.sellPricePerMlSnapshot),
                        billedAmount = Rupiah(c.billedAmount),
                        recipeVersion = c.recipeVersion
                    )
                }

            val svcs = servicesByLine[line.id].orEmpty().map { s ->
                // Sengaja TIDAK memetakan mlPerBottle / totalMl / costAmount (internal metanol & HPP)
                val displayLabel = if (s.serviceCode.contains("METHANOL", ignoreCase = true) ||
                    s.serviceNameSnapshot.contains("cuci", ignoreCase = true)
                ) {
                    CUSTOMER_LABEL_FREE_METHANOL_WASH
                } else {
                    s.serviceNameSnapshot
                }
                ReceiptFreeServiceLine(
                    serviceNameSnapshot = s.serviceNameSnapshot,
                    customerDisplayLabel = displayLabel,
                    bottleCount = s.bottleCount
                )
            }

            ReceiptItemLine(
                lineOrder = line.lineOrder,
                itemType = parseSaleItemType(line.itemType),
                itemNameSnapshot = line.itemNameSnapshot,
                quantity = line.quantity,
                unitType = parseUnitType(line.unitType),
                unitPriceSnapshot = Rupiah(line.unitPriceSnapshot),
                subtotal = Rupiah(line.subtotal),
                discountAllocated = Rupiah(line.discountAllocated),
                netTotal = Rupiah(line.netTotal),
                components = comps,
                services = svcs
            )
        }

        val paymentLines = payments.map { p ->
            ReceiptPaymentLine(
                method = PaymentMethod.fromRaw(p.method) ?: PaymentMethod.CASH,
                amount = Rupiah(p.amount),
                referenceNote = p.referenceNote,
                status = PaymentStatus.fromRaw(p.status) ?: PaymentStatus.RECORDED
            )
        }

        val discountSummary = discountApps.firstOrNull()?.let { d ->
            ReceiptDiscountSummary(
                policyNameSnapshot = d.policyNameSnapshot,
                discountAmount = Rupiah(d.actualDiscount)
            )
        }

        val refundSummaries = refunds.map { r ->
            ReceiptRefundSummary(
                refundNumber = r.refundNumber,
                refundedAtEpochMillis = r.refundedAt,
                totalAmount = Rupiah(r.totalAmount),
                reason = r.reason
            )
        }

        DomainResult.Success(
            ReceiptSnapshot(
                transactionId = tx.id,
                transactionNumber = tx.transactionNumber,
                status = SaleTransactionStatus.fromRaw(tx.status) ?: SaleTransactionStatus.SETTLED,
                settledAtEpochMillis = tx.settledAt,
                storeNameSnapshot = tx.storeNameSnapshot,
                storeAddressSnapshot = tx.storeAddressSnapshot,
                storePhoneSnapshot = tx.storePhoneSnapshot,
                cashierNameSnapshot = tx.cashierNameSnapshot,
                customerMemberNumberSnapshot = tx.customerMemberNumberSnapshot,
                customerNameSnapshot = tx.customerNameSnapshot,
                customerContactSnapshot = tx.customerContactSnapshot,
                grossTotal = Rupiah(tx.grossTotal),
                discountTotal = Rupiah(tx.discountTotal),
                grandTotal = Rupiah(tx.grandTotal),
                discount = discountSummary,
                lines = itemLines,
                payments = paymentLines,
                refunds = refundSummaries,
                printCount = printCount,
                pdfExportCount = pdfExportCount
            )
        )
    } catch (_: SQLiteException) {
        DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = "Gagal membaca snapshot struk transaksi."
        )
    }

    override suspend fun recordReceiptOutput(
        session: SessionContext,
        transactionId: String,
        channel: ReceiptOutputChannel,
        isCopy: Boolean,
        detail: String?
    ): DomainResult<Unit> = try {
        val now = clockProvider.nowEpochMillis()
        val requiredPerms = buildSet {
            add(TransactionHistoryConstants.PERMISSION_VIEW_TRANSACTION_HISTORY)
            if (isCopy) add("REPRINT_RECEIPT")
        }
        val guard = LiveAccessGuard.verify(
            database = database,
            session = session,
            nowEpochMillis = now,
            requireOwner = false,
            requiredPermissions = requiredPerms,
            requiredEntitlement = LicenseEntitlement.VIEW_HISTORY,
            expectedMonotonicWallTimeMillis = monotonicExpectedWallTimeProvider()
        )
        if (guard is DomainResult.Failure) return guard
        val tenantId = session.tenantId.value
        val actorUserId = session.userId.value

        database.withTransaction {
            val summary = buildString {
                append("channel=").append(channel.name)
                append(";is_copy=").append(if (isCopy) "1" else "0")
                if (!detail.isNullOrBlank()) {
                    append(";detail=").append(detail.trim().replace(';', '_'))
                }
            }
            AuditHashChain.append(
                dao = onboardingDao,
                tenantId = tenantId,
                actorUserId = actorUserId,
                action = channel.auditAction,
                objectType = ReceiptConstants.AUDIT_OBJECT_RECEIPT,
                objectId = transactionId,
                reason = if (isCopy) "Cetak/ekspor ulang SALINAN" else "Keluaran struk ASLI",
                changeSummary = summary,
                occurredAt = now,
                idGenerator = idGenerator
            )
        }
        DomainResult.Success(Unit)
    } catch (_: SQLiteException) {
        DomainResult.Failure(
            code = ErrorCode.DATABASE_WRITE_FAILED,
            safeMessage = "Log audit keluaran struk gagal disimpan, namun transaksi tetap utuh."
        )
    }

    private fun parseSaleItemType(raw: String): SaleItemType =
        SaleItemType.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
            ?: SaleItemType.ACCESSORY

    private fun parseUnitType(raw: String): UnitType =
        UnitType.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
            ?: UnitType.UNIT
}
