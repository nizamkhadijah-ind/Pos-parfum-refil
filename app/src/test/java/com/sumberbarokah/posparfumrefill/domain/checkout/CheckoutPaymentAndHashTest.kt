package com.sumberbarokah.posparfumrefill.domain.checkout

import com.sumberbarokah.posparfumrefill.data.local.entity.CartLineEntity
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentLineInput
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentMethod
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentStatus
import com.sumberbarokah.posparfumrefill.domain.payment.PaymentValidator
import com.sumberbarokah.posparfumrefill.domain.payment.ValidatedPaymentLine
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CheckoutPaymentAndHashTest {

    @Test
    fun singleCashPaymentExactGrandTotalSucceedsWithConfirmedStatus() {
        val result = PaymentValidator.validatePayments(
            grandTotal = Rupiah(150_000L),
            payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(150_000L)))
        )
        assertTrue(result is DomainResult.Success)
        val lines = (result as DomainResult.Success).data
        assertEquals(1, lines.size)
        assertEquals(PaymentStatus.CONFIRMED, lines.single().status)
        assertEquals(150_000L, lines.single().amount.amount)
    }

    @Test
    fun splitPaymentCashTransferQrisExactGrandTotalSucceedsWithRecordedStatusForNonCash() {
        val result = PaymentValidator.validatePayments(
            grandTotal = Rupiah(150_000L),
            payments = listOf(
                PaymentLineInput(PaymentMethod.CASH, Rupiah(50_000L), null),
                PaymentLineInput(PaymentMethod.TRANSFER, Rupiah(60_000L), "BCA-001"),
                PaymentLineInput(PaymentMethod.QRIS, Rupiah(40_000L), "QR-992")
            )
        )
        assertTrue(result is DomainResult.Success)
        val lines = (result as DomainResult.Success).data
        assertEquals(3, lines.size)
        assertEquals(PaymentStatus.CONFIRMED, lines[0].status)
        assertEquals(PaymentStatus.RECORDED, lines[1].status)
        assertEquals("BCA-001", lines[1].referenceNote)
        assertEquals(PaymentStatus.RECORDED, lines[2].status)
        assertEquals("QR-992", lines[2].referenceNote)
    }

    @Test
    fun mismatchTotalReturnsPaymentTotalMismatch() {
        val underpaid = PaymentValidator.validatePayments(
            grandTotal = Rupiah(100_000L),
            payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(90_000L)))
        )
        assertTrue(underpaid is DomainResult.Failure)
        assertEquals(ErrorCode.PAYMENT_TOTAL_MISMATCH, (underpaid as DomainResult.Failure).code)

        val overpaid = PaymentValidator.validatePayments(
            grandTotal = Rupiah(100_000L),
            payments = listOf(PaymentLineInput(PaymentMethod.QRIS, Rupiah(110_000L)))
        )
        assertTrue(overpaid is DomainResult.Failure)
        assertEquals(ErrorCode.PAYMENT_TOTAL_MISMATCH, (overpaid as DomainResult.Failure).code)
    }

    @Test
    fun zeroGrandTotalAllowsZeroCashPaymentAndRejectsZeroSplitPositiveMismatch() {
        val zeroOk = PaymentValidator.validatePayments(
            grandTotal = Rupiah.ZERO,
            payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah.ZERO))
        )
        assertTrue(zeroOk is DomainResult.Success)

        val zeroWithNonZero = PaymentValidator.validatePayments(
            grandTotal = Rupiah.ZERO,
            payments = listOf(PaymentLineInput(PaymentMethod.CASH, Rupiah(1_000L)))
        )
        assertTrue(zeroWithNonZero is DomainResult.Failure)
        assertEquals(ErrorCode.PAYMENT_TOTAL_MISMATCH, (zeroWithNonZero as DomainResult.Failure).code)
    }

    @Test
    fun zeroPaymentLineOnPositiveGrandTotalIsRejected() {
        val result = PaymentValidator.validatePayments(
            grandTotal = Rupiah(50_000L),
            payments = listOf(
                PaymentLineInput(PaymentMethod.CASH, Rupiah(50_000L)),
                PaymentLineInput(PaymentMethod.TRANSFER, Rupiah.ZERO)
            )
        )
        assertTrue(result is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (result as DomainResult.Failure).code)
    }

    @Test
    fun canonicalPayloadHashIsDeterministicAndDetectsPayloadMutations() {
        val line1 = CartLineEntity(
            id = "cl-1",
            tenantId = "t-1",
            cartId = "cart-1",
            lineOrder = 1,
            itemType = SaleItemType.REFILL.name,
            productId = "prod-1",
            inventoryItemId = "inv-1",
            recipeId = "rec-1",
            quantity = 1,
            unitType = UnitType.ML.name,
            containerCapacityMl = 30,
            actualFillMl = 30,
            unitPriceSnapshot = 3_000L,
            subtotal = 90_000L,
            methanolWashEnabled = 1,
            methanolWashBottleCountSnapshot = 1,
            methanolWashMlPerBottleSnapshot = 5,
            methanolWashTotalMlSnapshot = 5,
            methanolWashServiceCode = "METHANOL_WASH",
            methanolWashServiceNameSnapshot = "Cuci Botol",
            customerLabel = "Cuci botol gratis",
            createdAt = 1_000L
        )
        val pay1 = ValidatedPaymentLine(
            method = PaymentMethod.CASH,
            amount = Rupiah(90_000L),
            referenceNote = null,
            status = PaymentStatus.CONFIRMED
        )

        val hashA = CheckoutPayloadHasher.computeCanonicalHash(
            tenantId = "t-1",
            actorUserId = "u-1",
            cartId = "cart-1",
            orderedCartLines = listOf(line1),
            selectedDiscountPolicyId = null,
            customerName = CheckoutPayloadHasher.normalizeCustomerName("   "),
            customerContact = CheckoutPayloadHasher.normalizeCustomerContact(" "),
            payments = listOf(pay1)
        )
        val hashB = CheckoutPayloadHasher.computeCanonicalHash(
            tenantId = "t-1",
            actorUserId = "u-1",
            cartId = "cart-1",
            orderedCartLines = listOf(line1),
            selectedDiscountPolicyId = null,
            customerName = CheckoutPayloadHasher.normalizeCustomerName(null),
            customerContact = CheckoutPayloadHasher.normalizeCustomerContact(null),
            payments = listOf(pay1)
        )
        assertEquals(hashA, hashB)

        val hashDifferentDiscount = CheckoutPayloadHasher.computeCanonicalHash(
            tenantId = "t-1",
            actorUserId = "u-1",
            cartId = "cart-1",
            orderedCartLines = listOf(line1),
            selectedDiscountPolicyId = "disc-1",
            customerName = CheckoutPayloadHasher.normalizeCustomerName(null),
            customerContact = null,
            payments = listOf(pay1)
        )
        assertNotEquals(hashA, hashDifferentDiscount)

        val hashDifferentPaymentMethod = CheckoutPayloadHasher.computeCanonicalHash(
            tenantId = "t-1",
            actorUserId = "u-1",
            cartId = "cart-1",
            orderedCartLines = listOf(line1),
            selectedDiscountPolicyId = null,
            customerName = CheckoutPayloadHasher.normalizeCustomerName(null),
            customerContact = null,
            payments = listOf(pay1.copy(method = PaymentMethod.QRIS, status = PaymentStatus.RECORDED))
        )
        assertNotEquals(hashA, hashDifferentPaymentMethod)
    }
}
