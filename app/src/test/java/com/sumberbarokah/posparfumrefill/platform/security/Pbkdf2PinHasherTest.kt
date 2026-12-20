package com.sumberbarokah.posparfumrefill.platform.security

import com.sumberbarokah.posparfumrefill.domain.auth.KdfParameters
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.KeyStoreException

class Pbkdf2PinHasherTest {

    private val hasher = Pbkdf2PinHasher()

    @Test
    fun pinFormat_rejectsLessThanSixDigitsAndNonDigits() {
        for (invalid in listOf("", "1", "12345", "12a456", "123 45", "-123456")) {
            val result = hasher.validatePinFormat(invalid.toCharArray())
            assertTrue("Expected failure for PIN length=${invalid.length}", result is DomainResult.Failure)
            val failure = result as DomainResult.Failure
            assertEquals(ErrorCode.VALIDATION_ERROR, failure.code)
        }

        val tooShort = hasher.validatePinFormat("12345".toCharArray()) as DomainResult.Failure
        assertEquals(FieldValidationCode.OUT_OF_RANGE, tooShort.fieldErrors["pin"])

        val nonDigit = hasher.validatePinFormat("12a456".toCharArray()) as DomainResult.Failure
        assertEquals(FieldValidationCode.MUST_BE_INTEGER, nonDigit.fieldErrors["pin"])
    }

    @Test
    fun hashAndVerifyPin_validPinPassesAndWrongPinFailsAndMetadataIsExplicit() = runBlocking {
        val validPin = "482913".toCharArray()
        val wrongPin = "482914".toCharArray()

        val startNanos = System.nanoTime()
        val hashResult = hasher.hashPin(validPin)
        val elapsedMillis = (System.nanoTime() - startNanos) / 1_000_000L

        assertTrue(hashResult is DomainResult.Success)
        val output = (hashResult as DomainResult.Success).data
        assertEquals(Pbkdf2PinHasher.KDF_NAME, output.kdfName)
        assertEquals(Pbkdf2PinHasher.DEFAULT_PARAMETERS.toMetadataString(), output.kdfParameters)
        assertEquals(Pbkdf2PinHasher.DEFAULT_SALT_LENGTH_BYTES, output.salt.size)
        assertEquals(Pbkdf2PinHasher.DEFAULT_HASH_LENGTH_BITS / 8, output.pinHash.size)

        // Verify metadata can be parsed back deterministically
        val parsed = KdfParameters.parse(output.kdfParameters)
        assertEquals(Pbkdf2PinHasher.DEFAULT_PARAMETERS, parsed)

        // Verify redacted toString never leaks raw bytes
        assertTrue(output.toString().contains("[REDACTED]"))

        val verifyOk = hasher.verifyPin(
            pin = validPin,
            expectedHash = output.pinHash,
            salt = output.salt,
            kdfName = output.kdfName,
            kdfParameters = output.kdfParameters
        ) as DomainResult.Success
        assertTrue(verifyOk.data)

        val verifyWrong = hasher.verifyPin(
            pin = wrongPin,
            expectedHash = output.pinHash,
            salt = output.salt,
            kdfName = output.kdfName,
            kdfParameters = output.kdfParameters
        ) as DomainResult.Success
        assertFalse(verifyWrong.data)

        // Sanity bound showing KDF finishes in practical interactive time on background thread
        assertTrue("Expected PBKDF2 to complete under 5000ms, took ${elapsedMillis}ms", elapsedMillis < 5000L)
        println("PBKDF2-HMAC-SHA256 (${Pbkdf2PinHasher.DEFAULT_ITERATIONS} iter) elapsed: ${elapsedMillis}ms")
    }

    @Test
    fun hashPin_differentSaltsProduceDifferentHashesForSamePin() = runBlocking {
        val pin = "739204".toCharArray()
        val first = (hasher.hashPin(pin) as DomainResult.Success).data
        val second = (hasher.hashPin(pin) as DomainResult.Success).data

        assertFalse(first.salt.contentEquals(second.salt))
        assertFalse(first.pinHash.contentEquals(second.pinHash))
        assertNotEquals(first, second)
    }

    @Test
    fun verifyPin_rejectsUnsupportedKdfOrCorruptedMetadata() = runBlocking {
        val sample = (hasher.hashPin("654321".toCharArray()) as DomainResult.Success).data

        val badKdf = hasher.verifyPin(
            pin = "654321".toCharArray(),
            expectedHash = sample.pinHash,
            salt = sample.salt,
            kdfName = "MD5",
            kdfParameters = sample.kdfParameters
        )
        assertTrue(badKdf is DomainResult.Failure)

        val badParams = hasher.verifyPin(
            pin = "654321".toCharArray(),
            expectedHash = sample.pinHash,
            salt = sample.salt,
            kdfName = sample.kdfName,
            kdfParameters = "iterations=10;saltBytes=8;hashBits=128"
        )
        assertTrue(badParams is DomainResult.Failure)
    }

    @Test
    fun androidKeystoreKeyProtector_handlesKeystoreFailureWithoutLeakingSecret() {
        val secretBytes = "SUPER_SECRET_MATERIAL_998877".encodeToByteArray()
        val failingProtector = AndroidKeystoreKeyProtector(
            keyStoreProvider = { throw KeyStoreException("Simulated KeyStore failure with secret=LEAK_CHECK") }
        )

        val protectResult = failingProtector.protect(secretBytes)
        assertTrue(protectResult is DomainResult.Failure)
        val failure = protectResult as DomainResult.Failure
        assertEquals(ErrorCode.UNKNOWN_ERROR, failure.code)
        assertFalse(failure.safeMessage.contains("LEAK_CHECK"))
        assertFalse(failure.safeMessage.contains("SUPER_SECRET"))
        assertFalse(failure.safeMessage.contains("KeyStoreException"))

        val unprotectResult = failingProtector.unprotect(
            ProtectedKeyMaterial(iv = ByteArray(12) { 1 }, ciphertext = ByteArray(32) { 2 })
        )
        assertTrue(unprotectResult is DomainResult.Failure)
        assertFalse((unprotectResult as DomainResult.Failure).safeMessage.contains("LEAK_CHECK"))
    }
}
