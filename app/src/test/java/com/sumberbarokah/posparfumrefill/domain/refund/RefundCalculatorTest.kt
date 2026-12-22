package com.sumberbarokah.posparfumrefill.domain.refund

import com.sumberbarokah.posparfumrefill.domain.checkout.SaleTransactionStatus
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentMethod
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RefundCalculatorTest {

    private fun bottleLine(
        id: String = "line-bottle",
        order: Int = 0,
        qty: Int = 3,
        subtotal: Long = 30_000L,
        discountAllocated: Long = 100L,
        netTotal: Long = 29_900L
    ) = OriginalSaleLineSnapshot(
        saleLineId = id,
        lineOrder = order,
        itemType = SaleItemType.BOTTLE,
        itemNameSnapshot = "Botol Kaca 30ml",
        quantity = qty,
        subtotal = subtotal,
        discountAllocated = discountAllocated,
        netTotal = netTotal
    )

    private fun refillLine(
        id: String = "line-refill",
        order: Int = 1,
        qty: Int = 1,
        subtotal: Long = 90_000L,
        discountAllocated: Long = 9_000L,
        netTotal: Long = 81_000L
    ) = OriginalSaleLineSnapshot(
        saleLineId = id,
        lineOrder = order,
        itemType = SaleItemType.REFILL,
        itemNameSnapshot = "Oud Royal 30ml",
        quantity = qty,
        subtotal = subtotal,
        discountAllocated = discountAllocated,
        netTotal = netTotal
    )

    @Test
    fun roundHalfUpDiv_handlesHalfBoundariesExactly() {
        assertEquals(33L, RefundCalculator.roundHalfUpDiv(100L, 3))
        assertEquals(34L, RefundCalculator.roundHalfUpDiv(101L, 3))
        assertEquals(5L, RefundCalculator.roundHalfUpDiv(9L, 2))
        assertEquals(4L, RefundCalculator.roundHalfUpDiv(8L, 2))
        assertEquals(1L, RefundCalculator.roundHalfUpDiv(1L, 2))
        assertEquals(0L, RefundCalculator.roundHalfUpDiv(0L, 5))
    }

    @Test
    fun partialRefundThreeSteps_absorbsRemainderOnFinalUnitExactly() {
        val line = bottleLine(qty = 3, subtotal = 10_000L, discountAllocated = 100L, netTotal = 9_900L)

        // Step 1: 1/3 of 100 = 33 disc, 1/3 of 9900 = 3300 net
        val r1 = RefundCalculator.computeLineRefund(line, null, 1) as DomainResult.Success
        assertEquals(33L to 3_300L, r1.data)

        // Step 2: 1/2 of remaining (67 disc, 6600 net) -> 34 disc (half-up from 33.5), 3300 net
        val prior1 = PriorRefundLineAggregate(line.saleLineId, 1, 33L, 3_300L, 0)
        val r2 = RefundCalculator.computeLineRefund(line, prior1, 1) as DomainResult.Success
        assertEquals(34L to 3_300L, r2.data)

        // Step 3: final unit absorbs remaining exact (33 disc, 3300 net)
        val prior2 = PriorRefundLineAggregate(line.saleLineId, 2, 67L, 6_600L, 0)
        val r3 = RefundCalculator.computeLineRefund(line, prior2, 1) as DomainResult.Success
        assertEquals(33L to 3_300L, r3.data)

        // Exact conservation check
        assertEquals(100L, r1.data.first + r2.data.first + r3.data.first)
        assertEquals(9_900L, r1.data.second + r2.data.second + r3.data.second)
    }

    @Test
    fun planRefund_fullMode_returnsRemainingSnapshotAndMarksRefunded() {
        val b = bottleLine(qty = 2, subtotal = 20_000L, discountAllocated = 2_000L, netTotal = 18_000L)
        val r = refillLine(qty = 1, subtotal = 50_000L, discountAllocated = 5_000L, netTotal = 45_000L)

        val planRes = RefundCalculator.planRefund(
            input = CreateRefundInput(
                transactionId = "tx-1",
                mode = RefundMode.FULL,
                lines = emptyList(),
                payments = listOf(RefundPaymentInput(PaymentMethod.TRANSFER, Rupiah(63_000L))),
                reason = "Salah transaksi",
                idempotencyKey = "idem-full-1"
            ),
            originalLines = listOf(b, r),
            priorByLineId = emptyMap(),
            totalOriginalPaid = 63_000L,
            totalAlreadyRefunded = 0L
        )
        assertTrue(planRes is DomainResult.Success)
        val plan = (planRes as DomainResult.Success).data
        assertEquals(63_000L, plan.totalAmount)
        assertFalse(plan.hasCashRefund)
        assertEquals(SaleTransactionStatus.REFUNDED, plan.updatedTransactionStatus)
        assertEquals(2, plan.lines.size)
        assertTrue(plan.lines.none { it.restockApproved })
    }

    @Test
    fun planRefund_rejectsBlankReasonAndTamperedAmountIdrCheck() {
        val b = bottleLine(qty = 1, subtotal = 10_000L, discountAllocated = 0L, netTotal = 10_000L)

        val blankReason = RefundCalculator.planRefund(
            input = CreateRefundInput(
                transactionId = "tx-1",
                mode = RefundMode.PARTIAL,
                lines = listOf(RefundLineInput(b.saleLineId, 1)),
                payments = listOf(RefundPaymentInput(PaymentMethod.QRIS, Rupiah(10_000L))),
                reason = "   ",
                idempotencyKey = "idem-1"
            ),
            originalLines = listOf(b),
            priorByLineId = emptyMap(),
            totalOriginalPaid = 10_000L,
            totalAlreadyRefunded = 0L
        )
        assertTrue(blankReason is DomainResult.Failure)
        assertEquals(ErrorCode.FIELD_REQUIRED, (blankReason as DomainResult.Failure).code)

        val tamperedAmount = RefundCalculator.planRefund(
            input = CreateRefundInput(
                transactionId = "tx-1",
                mode = RefundMode.PARTIAL,
                lines = listOf(RefundLineInput(b.saleLineId, 1)),
                payments = listOf(RefundPaymentInput(PaymentMethod.QRIS, Rupiah(10_000L))),
                reason = "Cek nominal bebas",
                idempotencyKey = "idem-2",
                amountIdrCheck = 15_000L
            ),
            originalLines = listOf(b),
            priorByLineId = emptyMap(),
            totalOriginalPaid = 10_000L,
            totalAlreadyRefunded = 0L
        )
        assertTrue(tamperedAmount is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (tamperedAmount as DomainResult.Failure).code)
    }

    @Test
    fun planRefund_rejectsPaymentSumMismatchAndMissingCashSession() {
        val b = bottleLine(qty = 1, subtotal = 10_000L, discountAllocated = 0L, netTotal = 10_000L)

        val mismatch = RefundCalculator.planRefund(
            input = CreateRefundInput(
                transactionId = "tx-1",
                mode = RefundMode.PARTIAL,
                lines = listOf(RefundLineInput(b.saleLineId, 1)),
                payments = listOf(RefundPaymentInput(PaymentMethod.TRANSFER, Rupiah(9_500L))),
                reason = "Salah nominal payment",
                idempotencyKey = "idem-3"
            ),
            originalLines = listOf(b),
            priorByLineId = emptyMap(),
            totalOriginalPaid = 10_000L,
            totalAlreadyRefunded = 0L
        )
        assertTrue(mismatch is DomainResult.Failure)
        assertEquals(ErrorCode.PAYMENT_TOTAL_MISMATCH, (mismatch as DomainResult.Failure).code)

        val missingSession = RefundCalculator.planRefund(
            input = CreateRefundInput(
                transactionId = "tx-1",
                mode = RefundMode.PARTIAL,
                lines = listOf(RefundLineInput(b.saleLineId, 1)),
                payments = listOf(RefundPaymentInput(PaymentMethod.CASH, Rupiah(10_000L))),
                reason = "Refund tunai tanpa sesi",
                idempotencyKey = "idem-4",
                cashSessionId = null
            ),
            originalLines = listOf(b),
            priorByLineId = emptyMap(),
            totalOriginalPaid = 10_000L,
            totalAlreadyRefunded = 0L
        )
        assertTrue(missingSession is DomainResult.Failure)
        assertEquals(ErrorCode.FIELD_REQUIRED, (missingSession as DomainResult.Failure).code)
    }

    @Test
    fun planRefund_enforcesPhysicalRestockRulesAndBlocksRefillAutoRestock() {
        val refill = refillLine()
        val bottle = bottleLine(qty = 2, subtotal = 20_000L, discountAllocated = 0L, netTotal = 20_000L)

        val refillRestock = RefundCalculator.planRefund(
            input = CreateRefundInput(
                transactionId = "tx-1",
                mode = RefundMode.PARTIAL,
                lines = listOf(RefundLineInput(refill.saleLineId, 1, restockApproved = true, restockQuantity = 1)),
                payments = listOf(RefundPaymentInput(PaymentMethod.QRIS, Rupiah(81_000L))),
                reason = "Coba restock refill",
                idempotencyKey = "idem-refill-restock"
            ),
            originalLines = listOf(bottle, refill),
            priorByLineId = emptyMap(),
            totalOriginalPaid = 101_000L,
            totalAlreadyRefunded = 0L
        )
        assertTrue(refillRestock is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (refillRestock as DomainResult.Failure).code)

        val doubleRestock = RefundCalculator.planRefund(
            input = CreateRefundInput(
                transactionId = "tx-1",
                mode = RefundMode.PARTIAL,
                lines = listOf(RefundLineInput(bottle.saleLineId, 1, restockApproved = true, restockQuantity = 1)),
                payments = listOf(RefundPaymentInput(PaymentMethod.QRIS, Rupiah(10_000L))),
                reason = "Restock ganda",
                idempotencyKey = "idem-double-restock"
            ),
            originalLines = listOf(bottle, refill),
            priorByLineId = mapOf(
                bottle.saleLineId to PriorRefundLineAggregate(bottle.saleLineId, 1, 0L, 10_000L, restockedQuantity = 2)
            ),
            totalOriginalPaid = 101_000L,
            totalAlreadyRefunded = 10_000L
        )
        assertTrue(doubleRestock is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (doubleRestock as DomainResult.Failure).code)

        val excessQty = RefundCalculator.planRefund(
            input = CreateRefundInput(
                transactionId = "tx-1",
                mode = RefundMode.PARTIAL,
                lines = listOf(RefundLineInput(bottle.saleLineId, 2)),
                payments = listOf(RefundPaymentInput(PaymentMethod.QRIS, Rupiah(20_000L))),
                reason = "Melebihi sisa qty",
                idempotencyKey = "idem-excess-qty"
            ),
            originalLines = listOf(bottle, refill),
            priorByLineId = mapOf(
                bottle.saleLineId to PriorRefundLineAggregate(bottle.saleLineId, 1, 0L, 10_000L, restockedQuantity = 0)
            ),
            totalOriginalPaid = 101_000L,
            totalAlreadyRefunded = 10_000L
        )
        assertTrue(excessQty is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (excessQty as DomainResult.Failure).code)
    }

    @Test
    fun planRefund_enforcesRemainingPaymentCapAndSetsPartialStatus() {
        val b = bottleLine(qty = 2, subtotal = 20_000L, discountAllocated = 0L, netTotal = 20_000L)
        val overCap = RefundCalculator.planRefund(
            input = CreateRefundInput(
                transactionId = "tx-1",
                mode = RefundMode.PARTIAL,
                lines = listOf(RefundLineInput(b.saleLineId, 1)),
                payments = listOf(RefundPaymentInput(PaymentMethod.TRANSFER, Rupiah(10_000L))),
                reason = "Melebihi sisa pembayaran",
                idempotencyKey = "idem-over-cap"
            ),
            originalLines = listOf(b),
            priorByLineId = emptyMap(),
            totalOriginalPaid = 20_000L,
            totalAlreadyRefunded = 15_000L
        )
        assertTrue(overCap is DomainResult.Failure)
        assertEquals(ErrorCode.PAYMENT_TOTAL_MISMATCH, (overCap as DomainResult.Failure).code)

        val partialOk = RefundCalculator.planRefund(
            input = CreateRefundInput(
                transactionId = "tx-1",
                mode = RefundMode.PARTIAL,
                lines = listOf(RefundLineInput(b.saleLineId, 1, restockApproved = true, restockQuantity = 1)),
                payments = listOf(
                    RefundPaymentInput(PaymentMethod.CASH, Rupiah(4_000L)),
                    RefundPaymentInput(PaymentMethod.QRIS, Rupiah(6_000L))
                ),
                reason = "Retur 1 botol",
                idempotencyKey = "idem-partial-ok",
                cashSessionId = "cs-open-1"
            ),
            originalLines = listOf(b),
            priorByLineId = emptyMap(),
            totalOriginalPaid = 20_000L,
            totalAlreadyRefunded = 0L
        )
        assertTrue(partialOk is DomainResult.Success)
        val plan = (partialOk as DomainResult.Success).data
        assertEquals(10_000L, plan.totalAmount)
        assertTrue(plan.hasCashRefund)
        assertEquals(SaleTransactionStatus.PARTIALLY_REFUNDED, plan.updatedTransactionStatus)
    }

    @Test
    fun computeRestockCostAllocation_preservesTotalCostAcrossPartialRestocks() {
        val c1 = RefundCalculator.computeRestockCostAllocation(10_000L, 3, 1)
        val c2 = RefundCalculator.computeRestockCostAllocation(10_000L - c1, 2, 1)
        val c3 = RefundCalculator.computeRestockCostAllocation(10_000L - c1 - c2, 1, 1)
        assertEquals(3_333L, c1)
        assertEquals(3_333L, c2)
        assertEquals(3_334L, c3)
        assertEquals(10_000L, c1 + c2 + c3)
    }
}
