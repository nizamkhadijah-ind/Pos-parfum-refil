package com.sumberbarokah.posparfumrefill.domain.cash

import com.sumberbarokah.posparfumrefill.domain.payment.PaymentMethod
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CashSessionCalculatorTest {

    @Test
    fun computeExpectedCashFollowsExactIntegerFormulaAndExcludesNonCash() {
        val result = CashSessionCalculator.computeExpectedCash(
            openingCash = 200_000L,
            movements = listOf(
                CashMovementSnapshot(
                    id = "mv-1",
                    direction = CashMovementDirection.IN,
                    category = CashMovementCategory.ADDITIONAL_CAPITAL,
                    amount = 50_000L,
                    referenceType = null,
                    referenceId = null
                ),
                CashMovementSnapshot(
                    id = "mv-2",
                    direction = CashMovementDirection.OUT,
                    category = CashMovementCategory.OPERATIONAL_EXPENSE,
                    amount = 15_000L,
                    referenceType = null,
                    referenceId = null
                )
            ),
            settledPaymentsInWindow = listOf(
                SettledPaymentSnapshot("pay-cash-1", PaymentMethod.CASH, 120_000L),
                SettledPaymentSnapshot("pay-trf-1", PaymentMethod.TRANSFER, 300_000L),
                SettledPaymentSnapshot("pay-qris-1", PaymentMethod.QRIS, 80_000L)
            ),
            refundPaymentsInWindow = listOf(
                CashRefundSnapshot("rp-cash-1", PaymentMethod.CASH, 25_000L),
                CashRefundSnapshot("rp-trf-1", PaymentMethod.TRANSFER, 60_000L)
            )
        )

        assertTrue(result is DomainResult.Success)
        val data = (result as DomainResult.Success).data
        assertEquals(120_000L, data.cashSalesTotal)
        assertEquals(300_000L, data.transferSalesTotal)
        assertEquals(80_000L, data.qrisSalesTotal)
        assertEquals(50_000L, data.nonSaleCashInTotal)
        assertEquals(15_000L, data.nonSaleCashOutTotal)
        assertEquals(25_000L, data.cashRefundsTotal)
        assertEquals(60_000L, data.nonCashRefundsTotal)
        // 200_000 + 120_000 + 50_000 - 15_000 - 25_000 = 330_000
        assertEquals(330_000L, data.expectedCash)
    }

    @Test
    fun computeExpectedCashDeduplicatesLinkedPaymentsAndRefundsAcrossTables() {
        val result = CashSessionCalculator.computeExpectedCash(
            openingCash = 100_000L,
            movements = listOf(
                CashMovementSnapshot(
                    id = "mv-sale",
                    direction = CashMovementDirection.IN,
                    category = CashMovementCategory.SALE_CASH,
                    amount = 90_000L,
                    referenceType = CashSessionConstants.REF_TYPE_PAYMENT,
                    referenceId = "pay-1"
                ),
                CashMovementSnapshot(
                    id = "mv-ref",
                    direction = CashMovementDirection.OUT,
                    category = CashMovementCategory.REFUND_CASH,
                    amount = 10_000L,
                    referenceType = CashSessionConstants.REF_TYPE_REFUND_PAYMENT,
                    referenceId = "rp-1"
                )
            ),
            settledPaymentsInWindow = listOf(
                SettledPaymentSnapshot("pay-1", PaymentMethod.CASH, 90_000L),
                SettledPaymentSnapshot("pay-other", PaymentMethod.CASH, 40_000L)
            ),
            refundPaymentsInWindow = listOf(
                CashRefundSnapshot("rp-1", PaymentMethod.CASH, 10_000L),
                CashRefundSnapshot("rp-other", PaymentMethod.CASH, 20_000L)
            ),
            paymentIdsClaimedByOtherSessions = setOf("pay-other"),
            refundPaymentIdsClaimedByOtherSessions = setOf("rp-other")
        )

        assertTrue(result is DomainResult.Success)
        val data = (result as DomainResult.Success).data
        assertEquals(90_000L, data.cashSalesTotal)
        assertEquals(10_000L, data.cashRefundsTotal)
        // 100_000 + 90_000 - 10_000 = 180_000 (not 270_000, not including claimed other session)
        assertEquals(180_000L, data.expectedCash)
    }

    @Test
    fun varianceAndReasonValidationEnforcesMandatoryReasonWhenNonZero() {
        val zeroVar = CashSessionCalculator.computeVariance(250_000L, 250_000L) as DomainResult.Success
        assertEquals(0L, zeroVar.data)
        val zeroReason = CashSessionCalculator.validateVarianceReason(zeroVar.data, "   ") as DomainResult.Success
        assertNull(zeroReason.data)

        val shortVar = CashSessionCalculator.computeVariance(245_000L, 250_000L) as DomainResult.Success
        assertEquals(-5_000L, shortVar.data)
        val missingReason = CashSessionCalculator.validateVarianceReason(shortVar.data, "  ")
        assertTrue(missingReason is DomainResult.Failure)
        assertEquals(ErrorCode.FIELD_REQUIRED, (missingReason as DomainResult.Failure).code)

        val validShortReason = CashSessionCalculator.validateVarianceReason(shortVar.data, " Kembalian kurang Rp 5.000 ")
        assertTrue(validShortReason is DomainResult.Success)
        assertEquals("Kembalian kurang Rp 5.000", (validShortReason as DomainResult.Success).data)
    }

    @Test
    fun negativeCashAndLongOverflowAreRejected() {
        val negOpen = CashSessionCalculator.computeExpectedCash(
            openingCash = -1L,
            movements = emptyList(),
            settledPaymentsInWindow = emptyList(),
            refundPaymentsInWindow = emptyList()
        )
        assertTrue(negOpen is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (negOpen as DomainResult.Failure).code)

        val negPhysical = CashSessionCalculator.computeVariance(-100L, 50_000L)
        assertTrue(negPhysical is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (negPhysical as DomainResult.Failure).code)

        val overflow = CashSessionCalculator.computeExpectedCash(
            openingCash = Long.MAX_VALUE,
            movements = emptyList(),
            settledPaymentsInWindow = listOf(SettledPaymentSnapshot("p-max", PaymentMethod.CASH, 1L)),
            refundPaymentsInWindow = emptyList()
        )
        assertTrue(overflow is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (overflow as DomainResult.Failure).code)
    }
}
