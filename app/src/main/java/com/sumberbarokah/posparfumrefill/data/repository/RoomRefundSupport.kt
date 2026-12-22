package com.sumberbarokah.posparfumrefill.data.repository

import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.PaymentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.RefundEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.RefundLineEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.RefundPaymentEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.SaleLineEntity
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentMethod
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentRecord
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentStatus
import com.sumberbarokah.posparfumrefill.domain.refund.CreateRefundInput
import com.sumberbarokah.posparfumrefill.domain.refund.OriginalSaleLineSnapshot
import com.sumberbarokah.posparfumrefill.domain.refund.PriorRefundLineAggregate
import com.sumberbarokah.posparfumrefill.domain.refund.RefundConstants
import com.sumberbarokah.posparfumrefill.domain.refund.RefundLineRecord
import com.sumberbarokah.posparfumrefill.domain.refund.RefundPaymentRecord
import com.sumberbarokah.posparfumrefill.domain.refund.RefundRecord
import com.sumberbarokah.posparfumrefill.domain.refund.RefundStatus
import com.sumberbarokah.posparfumrefill.domain.checkout.SaleTransactionStatus
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

internal object RefundPayloadHasher {
    private val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd")

    fun computeCanonicalHash(tenantId: String, input: CreateRefundInput): String {
        val sortedLines = input.lines
            .sortedBy { it.saleLineId.trim() }
            .joinToString(",") {
                "${it.saleLineId.trim()}:${it.quantity}:${if (it.restockApproved) 1 else 0}:${it.restockQuantity}"
            }
        val sortedPayments = input.payments
            .sortedWith(compareBy({ it.method.name }, { it.amount.amount }, { it.referenceNote?.trim().orEmpty() }))
            .joinToString(",") {
                "${it.method.name}:${it.amount.amount}:${it.referenceNote?.trim().orEmpty()}"
            }
        val canonical = buildString {
            append("tenant=").append(tenantId)
            append("|tx=").append(input.transactionId.trim())
            append("|mode=").append(input.mode.name)
            append("|reason=").append(input.reason.trim())
            append("|cash_session=").append(input.cashSessionId?.trim().orEmpty())
            append("|amount_check=").append(input.amountIdrCheck?.toString().orEmpty())
            append("|lines=[").append(sortedLines).append(']')
            append("|payments=[").append(sortedPayments).append(']')
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(canonical.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun formatRefundPrefix(epochMillis: Long): String {
        val datePart = Instant.ofEpochMilli(epochMillis).atZone(ZoneOffset.UTC).format(DATE_FORMAT)
        return "RFD-$datePart-"
    }

    fun nextRefundNumber(prefix: String, existingNumbers: List<String>): String {
        val maxSeq = existingNumbers.mapNotNull { num ->
            num.removePrefix(prefix).toIntOrNull()
        }.maxOrNull() ?: 0
        return "$prefix${(maxSeq + 1).toString().padStart(4, '0')}"
    }

    fun parseSummaryMap(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return raw.split(';')
            .mapNotNull { part ->
                val idx = part.indexOf('=')
                if (idx <= 0) null else part.substring(0, idx) to part.substring(idx + 1)
            }
            .toMap()
    }
}

internal fun parseRefundSaleItemType(raw: String): SaleItemType =
    SaleItemType.entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
        ?: SaleItemType.ACCESSORY

internal fun parseRefundUnitType(raw: String): UnitType =
    UnitType.entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
        ?: UnitType.UNIT

internal fun SaleLineEntity.toSnapshot(): OriginalSaleLineSnapshot = OriginalSaleLineSnapshot(
    saleLineId = id,
    lineOrder = lineOrder,
    itemType = parseRefundSaleItemType(itemType),
    itemNameSnapshot = itemNameSnapshot,
    quantity = quantity,
    subtotal = subtotal,
    discountAllocated = discountAllocated,
    netTotal = netTotal
)

internal fun PaymentEntity.toRefundDomainRecord(): PaymentRecord = PaymentRecord(
    id = id,
    tenantId = TenantId(tenantId),
    transactionId = transactionId,
    method = PaymentMethod.fromRaw(method) ?: PaymentMethod.CASH,
    amount = Rupiah(amount),
    referenceNote = referenceNote,
    status = PaymentStatus.fromRaw(status) ?: PaymentStatus.RECORDED,
    recordedBy = UserId(recordedBy),
    recordedAtEpochMillis = recordedAt
)

internal fun aggregatePriorRefundLines(
    nonVoidedRefundIds: Set<String>,
    allRefundLines: List<RefundLineEntity>
): Map<String, PriorRefundLineAggregate> {
    if (nonVoidedRefundIds.isEmpty()) return emptyMap()
    val grouped = allRefundLines
        .filter { it.refundId in nonVoidedRefundIds }
        .groupBy { it.saleLineId }
    return grouped.mapValues { (saleLineId, lines) ->
        PriorRefundLineAggregate(
            saleLineId = saleLineId,
            refundedQuantity = lines.sumOf { it.quantity },
            refundedDiscount = lines.sumOf { it.allocatedDiscountRefund },
            refundedAmount = lines.sumOf { it.refundAmount },
            restockedQuantity = lines.sumOf { if (it.restockApproved == 1) it.restockQuantity else 0 }
        )
    }
}

internal fun RefundEntity.toDomainRecord(
    transactionNumber: String,
    updatedTransactionStatus: SaleTransactionStatus,
    lines: List<RefundLineEntity>,
    saleLinesById: Map<String, SaleLineEntity>,
    payments: List<RefundPaymentEntity>,
    usersById: Map<String, AppUserEntity>,
    isIdempotentReplay: Boolean
): RefundRecord = RefundRecord(
    id = id,
    tenantId = TenantId(tenantId),
    transactionId = transactionId,
    transactionNumber = transactionNumber,
    refundNumber = refundNumber,
    totalAmount = Rupiah(totalAmount),
    reason = reason,
    requestedBy = UserId(requestedBy),
    requestedByName = usersById[requestedBy]?.displayName ?: requestedBy,
    approvedBy = UserId(approvedBy),
    approvedByName = usersById[approvedBy]?.displayName ?: approvedBy,
    refundedAtEpochMillis = refundedAt,
    status = RefundStatus.fromRaw(status) ?: RefundStatus.COMPLETED,
    idempotencyKey = idempotencyKey,
    lines = lines.map { line ->
        val orig = saleLinesById[line.saleLineId]
        RefundLineRecord(
            id = line.id,
            refundId = line.refundId,
            saleLineId = line.saleLineId,
            itemNameSnapshot = orig?.itemNameSnapshot ?: line.saleLineId,
            itemType = orig?.let { parseRefundSaleItemType(it.itemType) } ?: SaleItemType.ACCESSORY,
            quantity = line.quantity,
            allocatedDiscountRefund = Rupiah(line.allocatedDiscountRefund),
            refundAmount = Rupiah(line.refundAmount),
            restockQuantity = line.restockQuantity,
            restockApproved = line.restockApproved == 1
        )
    },
    payments = payments.map { pay ->
        RefundPaymentRecord(
            id = pay.id,
            refundId = pay.refundId,
            method = PaymentMethod.fromRaw(pay.method) ?: PaymentMethod.CASH,
            amount = Rupiah(pay.amount),
            referenceNote = pay.referenceNote,
            recordedAtEpochMillis = pay.recordedAt
        )
    },
    updatedTransactionStatus = updatedTransactionStatus,
    isIdempotentReplay = isIdempotentReplay
)

internal fun RefundEntity.isNonVoided(): Boolean =
    status.trim().uppercase() !in RefundConstants.VOIDED_REFUND_STATUSES
