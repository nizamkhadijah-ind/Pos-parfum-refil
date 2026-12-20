package com.sumberbarokah.posparfumrefill.platform.security.database

import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.platform.security.LocalKeyProtector
import com.sumberbarokah.posparfumrefill.platform.security.ProtectedKeyMaterial
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class DatabaseKeyManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    /**
     * Implementasi uji AES-256-GCM in-memory untuk memverifikasi perilaku wrapping kunci
     * tanpa Android Keystore hardware di JVM.
     */
    private class FakeAesGcmKeyProtector(
        var failProtect: Boolean = false,
        var failUnprotect: Boolean = false
    ) : LocalKeyProtector {
        private val masterKey: SecretKey = KeyGenerator.getInstance("AES").apply {
            init(256, SecureRandom())
        }.generateKey()

        override fun protect(plaintextSecret: ByteArray): DomainResult<ProtectedKeyMaterial> {
            if (failProtect) {
                return DomainResult.Failure(
                    code = ErrorCode.UNKNOWN_ERROR,
                    safeMessage = "Simulated keystore protect failure",
                    retryable = false
                )
            }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, masterKey)
            return DomainResult.Success(
                ProtectedKeyMaterial(
                    iv = cipher.iv,
                    ciphertext = cipher.doFinal(plaintextSecret)
                )
            )
        }

        override fun unprotect(protectedMaterial: ProtectedKeyMaterial): DomainResult<ByteArray> {
            if (failUnprotect) {
                return DomainResult.Failure(
                    code = ErrorCode.UNKNOWN_ERROR,
                    safeMessage = "Simulated keystore unprotect failure",
                    retryable = false
                )
            }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, masterKey, GCMParameterSpec(128, protectedMaterial.iv))
            return DomainResult.Success(cipher.doFinal(protectedMaterial.ciphertext))
        }
    }

    @Test
    fun resolveDatabaseKey_generatesWrapped32ByteKeyAndReusesSameKey() {
        val keyFile = File(tempFolder.newFolder("security"), "pos_db_key.env")
        val keyStore = NoBackupFileDatabaseKeyStore(keyFile)
        val protector = FakeAesGcmKeyProtector()
        val manager = DatabaseKeyManager(keyProtector = protector, keyStore = keyStore)

        val firstResult = manager.resolveDatabaseKey(databaseExists = false)
        assertTrue(firstResult is DomainResult.Success)
        val firstKey = (firstResult as DomainResult.Success).data
        assertEquals(32, firstKey.size)
        assertTrue(keyFile.exists())

        // Raw key bytes must NEVER appear inside the stored envelope file
        val storedBytes = keyFile.readBytes()
        assertFalse(containsSubArray(storedBytes, firstKey))

        val secondResult = manager.resolveDatabaseKey(databaseExists = true)
        assertTrue(secondResult is DomainResult.Success)
        val secondKey = (secondResult as DomainResult.Success).data
        assertArrayEquals(firstKey, secondKey)
    }

    @Test
    fun resolveDatabaseKey_refusesToGenerateNewKeyWhenDatabaseAlreadyExists() {
        val keyFile = File(tempFolder.newFolder("security"), "pos_db_key.env")
        val keyStore = NoBackupFileDatabaseKeyStore(keyFile)
        val protector = FakeAesGcmKeyProtector()
        val manager = DatabaseKeyManager(keyProtector = protector, keyStore = keyStore)

        val result = manager.resolveDatabaseKey(databaseExists = true)
        assertTrue(result is DomainResult.Failure)
        assertEquals(ErrorCode.UNKNOWN_ERROR, (result as DomainResult.Failure).code)
        assertFalse(keyFile.exists())
    }

    @Test
    fun resolveDatabaseKey_failsSafelyWhenKeystoreUnprotectFailsWithoutReplacingEnvelope() {
        val keyFile = File(tempFolder.newFolder("security"), "pos_db_key.env")
        val keyStore = NoBackupFileDatabaseKeyStore(keyFile)
        val protector = FakeAesGcmKeyProtector()
        val manager = DatabaseKeyManager(keyProtector = protector, keyStore = keyStore)

        assertTrue(manager.resolveDatabaseKey(databaseExists = false) is DomainResult.Success)
        val originalEnvelope = keyFile.readBytes()

        protector.failUnprotect = true
        val failed = manager.resolveDatabaseKey(databaseExists = true)
        assertTrue(failed is DomainResult.Failure)
        assertEquals(ErrorCode.UNKNOWN_ERROR, (failed as DomainResult.Failure).code)
        assertArrayEquals(originalEnvelope, keyFile.readBytes())
    }

    @Test
    fun resolveDatabaseKey_rejectsCorruptedEnvelopeFile() {
        val keyFile = File(tempFolder.newFolder("security"), "pos_db_key.env")
        keyFile.writeBytes(byteArrayOf(9, 0, 0, 0, 12, 1, 2, 3))
        val keyStore = NoBackupFileDatabaseKeyStore(keyFile)
        val manager = DatabaseKeyManager(keyProtector = FakeAesGcmKeyProtector(), keyStore = keyStore)

        val result = manager.resolveDatabaseKey(databaseExists = true)
        assertTrue(result is DomainResult.Failure)
        assertEquals(ErrorCode.UNKNOWN_ERROR, (result as DomainResult.Failure).code)
    }

    @Test
    fun resolveDatabaseKey_doesNotPersistEnvelopeWhenKeystoreProtectFails() {
        val keyFile = File(tempFolder.newFolder("security"), "pos_db_key.env")
        val keyStore = NoBackupFileDatabaseKeyStore(keyFile)
        val protector = FakeAesGcmKeyProtector(failProtect = true)
        val manager = DatabaseKeyManager(keyProtector = protector, keyStore = keyStore)

        val result = manager.resolveDatabaseKey(databaseExists = false)
        assertTrue(result is DomainResult.Failure)
        assertFalse(keyFile.exists())
    }

    private fun containsSubArray(haystack: ByteArray, needle: ByteArray): Boolean {
        if (needle.isEmpty() || needle.size > haystack.size) return false
        for (i in 0..haystack.size - needle.size) {
            var matched = true
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) {
                    matched = false
                    break
                }
            }
            if (matched) return true
        }
        return false
    }
}
