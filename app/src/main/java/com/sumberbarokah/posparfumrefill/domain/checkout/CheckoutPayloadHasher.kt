package com.sumberbarokah.posparfumrefill.domain.checkout

import com.sumberbarokah.posparfumrefill.data.local.entity.CartLineEntity
import com.sumberbarokah.posparfumrefill.domain.payment.ValidatedPaymentLine
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/**
 * Generator SHA-256 kanonik untuk `checkout_attempt.payload_hash`.
 * Dua permintaan dengan `checkoutAttemptId` sama tetapi payload berbeda (item, diskon,
 * pelanggan, atau metode/nominal pembayaran berbeda) pasti menghasilkan hash berbeda -> IDEMPOTENCY_CONFLICT.
 */
object CheckoutPayloadHasher {

    fun normalizeCustomerName(raw: String?): String =
        raw?.trim()?.takeIf { it.isNotEmpty() } ?: "Pelanggan Umum"

    fun normalizeCustomerContact(raw: String?): String? =
        raw?.trim()?.takeIf { it.isNotEmpty() }

    internal fun computeCanonicalHash(
        tenantId: String,
        actorUserId: String,
        cartId: String,
        orderedCartLines: List<CartLineEntity>,
        selectedDiscountPolicyId: String?,
        customerName: String,
        customerContact: String?,
        payments: List<ValidatedPaymentLine>,
        customerId: String? = null,
        redeemBisiReward: Boolean = false,
        redeemBisiCartLineId: String? = null
    ): String {
        val sb = StringBuilder()
        appendField(sb, "t09-v1")
        appendField(sb, tenantId)
        appendField(sb, actorUserId)
        appendField(sb, cartId)
        appendOptionalField(sb, selectedDiscountPolicyId?.trim()?.takeIf { it.isNotEmpty() })
        appendField(sb, customerName)
        appendOptionalField(sb, customerContact)
        // Preserve backward-compatible t09-v1 hash when no registered customer is selected
        if (!customerId.isNullOrBlank()) {
            appendField(sb, "customer_id")
            appendField(sb, customerId.trim())
        }
        if (redeemBisiReward) {
            appendField(sb, "bisi_redeem")
            appendOptionalField(sb, redeemBisiCartLineId?.trim()?.takeIf { it.isNotEmpty() })
        }

        appendField(sb, orderedCartLines.size.toString())
        for (line in orderedCartLines) {
            appendField(sb, line.id)
            appendField(sb, line.lineOrder.toString())
            appendField(sb, line.itemType)
            appendField(sb, line.productId)
            appendOptionalField(sb, line.inventoryItemId)
            appendField(sb, line.quantity.toString())
            appendField(sb, line.unitType)
            appendField(sb, line.unitPriceSnapshot.toString())
            appendField(sb, line.subtotal.toString())
            appendOptionalField(sb, line.recipeId)
            appendOptionalField(sb, line.containerCapacityMl?.toString())
            appendOptionalField(sb, line.actualFillMl?.toString())
            appendField(sb, line.methanolWashEnabled.toString())
            appendField(sb, line.methanolWashMlPerBottleSnapshot.toString())
            appendField(sb, line.methanolWashBottleCountSnapshot.toString())
            appendField(sb, line.methanolWashTotalMlSnapshot.toString())
        }

        appendField(sb, payments.size.toString())
        for (payment in payments) {
            appendField(sb, payment.method.name)
            appendField(sb, payment.amount.amount.toString())
            appendOptionalField(sb, payment.referenceNote)
        }

        return sha256Hex(sb.toString().toByteArray(StandardCharsets.UTF_8))
    }

    private fun appendField(sb: StringBuilder, value: String) {
        sb.append(value.length).append(':').append(value).append(';')
    }

    private fun appendOptionalField(sb: StringBuilder, value: String?) {
        if (value == null) {
            sb.append("N;")
        } else {
            sb.append('S').append(value.length).append(':').append(value).append(';')
        }
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val hex = CharArray(digest.size * 2)
        val alphabet = "0123456789abcdef"
        for (i in digest.indices) {
            val v = digest[i].toInt() and 0xFF
            hex[i * 2] = alphabet[v ushr 4]
            hex[i * 2 + 1] = alphabet[v and 0x0F]
        }
        return String(hex)
    }
}
