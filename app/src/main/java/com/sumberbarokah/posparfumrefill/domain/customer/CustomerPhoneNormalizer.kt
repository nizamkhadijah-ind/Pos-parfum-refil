package com.sumberbarokah.posparfumrefill.domain.customer

/**
 * Normalizer nomor WhatsApp Indonesia kanonik untuk penyimpanan & deteksi duplikasi T16.
 *
 * Contoh variasi yang disatukan ke nilai kanonik yang sama:
 * - "0812-3456-7890" -> "6281234567890"
 * - "+62 812 3456 7890" -> "6281234567890"
 * - "(+62) 812.3456.7890" -> "6281234567890"
 * - "62 812-3456-7890" -> "6281234567890"
 * - "006281234567890" -> "6281234567890"
 *
 * Nilai kosong/spasi dikembalikan sebagai [PhoneNormalizationResult.Empty] (tersimpan NULL).
 */
sealed interface PhoneNormalizationResult {
    data object Empty : PhoneNormalizationResult
    data class Valid(val canonicalDigits: String) : PhoneNormalizationResult
    data class Invalid(val message: String) : PhoneNormalizationResult
}

object CustomerPhoneNormalizer {
    private const val MIN_DIGITS = 8
    private const val MAX_DIGITS = 15

    fun normalize(raw: String?): PhoneNormalizationResult {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return PhoneNormalizationResult.Empty

        // Only allow digits, a single + before any digits (supports "+62..." and "(+62)..."), and standard separators
        var seenPlus = false
        var seenDigit = false
        for (ch in trimmed) {
            val allowed = when {
                ch.isDigit() -> {
                    seenDigit = true
                    true
                }
                ch == '+' && !seenPlus && !seenDigit -> {
                    seenPlus = true
                    true
                }
                ch == ' ' || ch == '-' || ch == '.' || ch == '(' || ch == ')' || ch == '\u00A0' -> true
                else -> false
            }
            if (!allowed) {
                return PhoneNormalizationResult.Invalid(
                    "Nomor WhatsApp hanya boleh berisi angka, spasi, tanda hubung, atau awalan +."
                )
            }
        }

        val hadPlus = seenPlus
        var digits = trimmed.filter { it.isDigit() }
        if (digits.isEmpty()) return PhoneNormalizationResult.Empty

        // Handle international dialing prefix "00..."
        if (!hadPlus && digits.startsWith("00") && digits.length > 4) {
            digits = digits.substring(2)
        }

        val canonical = when {
            digits.startsWith("620") && digits.length > 4 -> "62" + digits.substring(3)
            digits.startsWith("62") -> digits
            digits.startsWith("0") -> "62" + digits.substring(1)
            digits.startsWith("8") -> "62$digits"
            else -> digits
        }

        if (canonical.length < MIN_DIGITS || canonical.length > MAX_DIGITS) {
            return PhoneNormalizationResult.Invalid(
                "Panjang nomor WhatsApp tidak valid ($MIN_DIGITS–$MAX_DIGITS digit)."
            )
        }
        if (canonical.startsWith("62") && canonical.length < 10) {
            return PhoneNormalizationResult.Invalid(
                "Nomor WhatsApp Indonesia terlalu pendek."
            )
        }

        return PhoneNormalizationResult.Valid(canonical)
    }

    /**
     * Format ramah baca untuk UI (tanpa mengubah nilai kanonik di DB).
     */
    fun formatForDisplay(canonicalPhone: String?): String {
        val clean = canonicalPhone?.trim()?.takeIf { it.isNotEmpty() } ?: return "-"
        return if (clean.startsWith("62")) "+$clean" else clean
    }

    /**
     * Membentuk string pencarian kanonik opsional bila pengguna mengetik nomor HP.
     */
    fun normalizeForSearch(rawQuery: String): String? {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return null
        val hasDigits = trimmed.any { it.isDigit() }
        val isPhoneLike = hasDigits && trimmed.all {
            it.isDigit() || it == '+' || it == ' ' || it == '-' || it == '.' || it == '(' || it == ')'
        }
        if (!isPhoneLike) return null
        val rawDigits = trimmed.filter { it.isDigit() }
        val digits = if (!trimmed.startsWith('+') && rawDigits.startsWith("00") && rawDigits.length > 4) {
            rawDigits.substring(2)
        } else {
            rawDigits
        }
        return when {
            digits.startsWith("620") && digits.length >= 4 -> "62" + digits.substring(3)
            digits.startsWith("0") && digits.length >= 2 -> "62" + digits.substring(1)
            else -> digits
        }.takeIf { it.isNotEmpty() }
    }
}
