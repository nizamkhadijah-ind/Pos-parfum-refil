package com.sumberbarokah.posparfumrefill.platform.security

import com.sumberbarokah.posparfumrefill.domain.auth.KdfParameters
import com.sumberbarokah.posparfumrefill.domain.auth.PinHashOutput
import com.sumberbarokah.posparfumrefill.domain.auth.PinHasher
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Implementasi PBKDF2-HMAC-SHA256 untuk hashing dan verifikasi PIN.
 * - Minimal 6 digit angka.
 * - Salt acak unik per credential (SecureRandom, default 32 byte).
 * - Constant-time comparison melalui MessageDigest.isEqual.
 * - Berjalan di background dispatcher agar tidak memblokir main thread.
 */
class Pbkdf2PinHasher(
    private val parameters: KdfParameters = DEFAULT_PARAMETERS,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val secureRandom: SecureRandom = SecureRandom()
) : PinHasher {

    override fun validatePinFormat(pin: CharArray): DomainResult<Unit> {
        if (pin.size < MIN_PIN_LENGTH) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "PIN minimal harus terdiri dari $MIN_PIN_LENGTH digit angka.",
                fieldErrors = mapOf("pin" to FieldValidationCode.OUT_OF_RANGE),
                retryable = false
            )
        }
        if (pin.any { !it.isDigit() }) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "PIN hanya boleh berisi angka.",
                fieldErrors = mapOf("pin" to FieldValidationCode.MUST_BE_INTEGER),
                retryable = false
            )
        }
        return DomainResult.Success(Unit)
    }

    override suspend fun hashPin(pin: CharArray): DomainResult<PinHashOutput> {
        val formatResult = validatePinFormat(pin)
        if (formatResult is DomainResult.Failure) return formatResult

        val pinCopy = pin.copyOf()
        return withContext(dispatcher) {
            try {
                val salt = ByteArray(parameters.saltLengthBytes)
                secureRandom.nextBytes(salt)
                val derived = deriveKey(pinCopy, salt, parameters)
                DomainResult.Success(
                    PinHashOutput(
                        pinHash = derived,
                        salt = salt,
                        kdfName = KDF_NAME,
                        kdfParameters = parameters.toMetadataString()
                    )
                )
            } catch (_: GeneralSecurityException) {
                DomainResult.Failure(
                    code = ErrorCode.UNKNOWN_ERROR,
                    safeMessage = "Gagal memproses pengamanan PIN.",
                    retryable = false
                )
            } finally {
                pinCopy.fill('\u0000')
            }
        }
    }

    override suspend fun verifyPin(
        pin: CharArray,
        expectedHash: ByteArray,
        salt: ByteArray,
        kdfName: String,
        kdfParameters: String
    ): DomainResult<Boolean> {
        if (kdfName != KDF_NAME) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Metadata keamanan credential tidak didukung.",
                retryable = false
            )
        }

        val parsedParams = KdfParameters.parse(kdfParameters)
            ?: return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Parameter keamanan credential tidak valid.",
                retryable = false
            )

        if (salt.size < KdfParameters.MIN_SALT_BYTES || expectedHash.size * 8 != parsedParams.hashLengthBits) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Data credential tidak lengkap atau tidak valid.",
                retryable = false
            )
        }

        val pinCopy = pin.copyOf()
        return withContext(dispatcher) {
            var derived: ByteArray? = null
            try {
                derived = deriveKey(pinCopy, salt, parsedParams)
                DomainResult.Success(MessageDigest.isEqual(expectedHash, derived))
            } catch (_: GeneralSecurityException) {
                DomainResult.Failure(
                    code = ErrorCode.UNKNOWN_ERROR,
                    safeMessage = "Gagal memverifikasi credential PIN.",
                    retryable = false
                )
            } finally {
                pinCopy.fill('\u0000')
                derived?.fill(0)
            }
        }
    }

    private fun deriveKey(
        pinChars: CharArray,
        salt: ByteArray,
        params: KdfParameters
    ): ByteArray {
        val spec = PBEKeySpec(pinChars, salt, params.iterations, params.hashLengthBits)
        return try {
            val factory = SecretKeyFactory.getInstance(ALGORITHM)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    companion object {
        const val KDF_NAME = "PBKDF2-HMAC-SHA256"
        const val ALGORITHM = "PBKDF2WithHmacSHA256"
        const val MIN_PIN_LENGTH = 6
        const val DEFAULT_ITERATIONS = 120_000
        const val DEFAULT_SALT_LENGTH_BYTES = 32
        const val DEFAULT_HASH_LENGTH_BITS = 256

        val DEFAULT_PARAMETERS = KdfParameters(
            iterations = DEFAULT_ITERATIONS,
            saltLengthBytes = DEFAULT_SALT_LENGTH_BYTES,
            hashLengthBits = DEFAULT_HASH_LENGTH_BITS
        )
    }
}
