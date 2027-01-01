package com.sumberbarokah.posparfumrefill.platform.qr

import com.sumberbarokah.posparfumrefill.domain.backup.BackupTrigger
import com.sumberbarokah.posparfumrefill.domain.license.TrustedPublicKeyEntry
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.platform.backup.BackupArchiveCrypto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.security.SecureRandom

/**
 * Memverifikasi batas isolasi keamanan antara:
 * 1. Simulator QR Lisensi KHUSUS DEBUG (src/debug) dan source set RELEASE fail-closed (src/release).
 * 2. Kriptografi backup dan QR device hanya berada pada batas Android Keystore yang diaudit;
 *    private key perangkat tidak pernah diekspor dari Android Keystore.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseIsolationBoundaryTest {

    private fun resolveAppDir(): File {
        val candidates = listOf(
            File("."),
            File("app")
        )
        return candidates.firstOrNull { File(it, "src/main").isDirectory && File(it, "src/release").isDirectory }
            ?: error("Direktori module app/src tidak ditemukan dari working directory: ${File(".").absolutePath}")
    }

    @Test
    fun sourceSets_isolateQrSimulatorAndSigning_whileScopingKeygenStrictlyToApprovedCrypto() {
        val appDir = resolveAppDir()
        val mainDir = File(appDir, "src/main")
        val releaseDir = File(appDir, "src/release")
        val allowedBackupCrypto = File(
            appDir,
            "src/main/java/com/sumberbarokah/posparfumrefill/platform/backup/BackupArchiveCrypto.kt"
        ).canonicalFile
        val allowedDeviceQrCrypto = File(
            appDir,
            "src/main/java/com/sumberbarokah/posparfumrefill/platform/device/PosQrDeviceKeyStore.kt"
        ).canonicalFile
        val allowedEnvelopeCrypto = File(
            appDir,
            "src/main/java/com/sumberbarokah/posparfumrefill/platform/centralcatalog/PosCatalogKeyEnvelopeUnwrapper.kt"
        ).canonicalFile

        val globallyForbidden = listOf(
            "ECPrivateKey",
            "runtimeDebugKeyPair",
            "SIMULASI DEBUG",
            "BUKAN LISENSI PRODUKSI",
            "Simulasikan & Verifikasi",
            "debug_qr_simulator_card",
            "debug_simulate_qr_button",
            "debug_simulator_warning_label",
            "debug-sim-p256-runtime",
            "dbg-res-",
            "dbg-lic-",
            "Demo 14 Hari (Premium)",
            "Aktif Biasa 30 Hari",
            "Aktif Premium 30 Hari"
        )
        val scopedKeygenTokens = listOf("KeyPairGenerator", "ECGenParameterSpec", "PKCS8EncodedKeySpec")

        listOf(mainDir, releaseDir).forEach { root ->
            root.walkTopDown().filter { it.isFile }.forEach { file ->
                val content = file.readText()
                for (token in globallyForbidden) {
                    assertFalse("Token terlarang '$token' ditemukan pada ${file.path}", content.contains(token))
                }
                if (file.canonicalFile != allowedBackupCrypto &&
                    file.canonicalFile != allowedDeviceQrCrypto &&
                    file.canonicalFile != allowedEnvelopeCrypto
                ) {
                    for (token in scopedKeygenTokens) {
                        assertFalse(
                            "Token keygen/PKCS8 '$token' bocor di luar batas kripto yang diizinkan pada ${file.path}",
                            content.contains(token)
                        )
                    }
                }
            }
        }

        val deviceQrCrypto = allowedDeviceQrCrypto.readText()
        assertTrue(deviceQrCrypto.contains("AndroidKeyStore"))
        assertTrue(deviceQrCrypto.contains("SHA256withECDSA"))
        assertTrue(deviceQrCrypto.contains("KeyAgreement"))
        assertFalse(deviceQrCrypto.contains("PKCS8EncodedKeySpec"))
        assertFalse(deviceQrCrypto.contains("privateKey.encoded"))

        val envelopeCrypto = allowedEnvelopeCrypto.readText()
        assertTrue(envelopeCrypto.contains("HmacSHA256"))
        assertTrue(envelopeCrypto.contains("AES/GCM/NoPadding"))
        assertTrue(envelopeCrypto.contains("agreeWithAdminEphemeralPublicKeyForRequest"))
        assertFalse(envelopeCrypto.contains("PKCS8EncodedKeySpec"))
        assertFalse(envelopeCrypto.contains("privateKey.encoded"))
    }

    @Test
    fun releaseCentralCatalogEnvironment_loadsProductionAssetsWithoutEmbeddingContentKey() {
        val appDir = resolveAppDir()
        val releaseCatalogEnv = File(
            appDir,
            "src/release/java/com/sumberbarokah/posparfumrefill/platform/centralcatalog/PlatformCentralCatalogEnvironment.kt"
        ).readText()

        assertTrue(releaseCatalogEnv.contains("central_catalog/central_catalog_production.enc"))
        assertTrue(releaseCatalogEnv.contains("central_catalog/central_catalog_production_meta.json"))
        assertTrue(releaseCatalogEnv.contains("isAssetAvailableForBuild: Boolean = true"))
        assertTrue(releaseCatalogEnv.contains("isDebugCatalogSimulation: Boolean = false"))
        assertFalse(releaseCatalogEnv.contains("DEBUG_ONLY_CONTENT_KEY_B64"))
        assertFalse(releaseCatalogEnv.contains("DebugCentralCatalogKeyMaterial"))
    }

    @Test
    fun backupArchiveCrypto_onlyImplementsEcdhBackupEncryption_neverQrLicenseSigning() {
        val appDir = resolveAppDir()
        val backupCryptoFile = File(
            appDir,
            "src/main/java/com/sumberbarokah/posparfumrefill/platform/backup/BackupArchiveCrypto.kt"
        )
        val source = backupCryptoFile.readText()

        assertTrue(source.contains("KeyPairGenerator"))
        assertTrue(source.contains("ECGenParameterSpec"))
        assertTrue(source.contains("PKCS8EncodedKeySpec"))
        assertTrue(source.contains("KeyAgreement"))
        assertTrue(source.contains("AES/GCM/NoPadding"))

        val forbiddenQrOrSigningTokens = listOf(
            "Signature",
            "initSign",
            "initVerify",
            "QrLicense",
            "EcdsaQrSignatureVerifier",
            "PlatformQrLicenseEnvironment",
            "DebugQrSimulator"
        )
        for (token in forbiddenQrOrSigningTokens) {
            assertFalse(
                "BackupArchiveCrypto tidak boleh memuat primitif penandatanganan/QR '$token'",
                source.contains(token)
            )
        }

        // Runtime verification: backup ECDH keypair tetap berfungsi penuh untuk enkripsi/dekripsi arsip,
        // dan material public key / ciphertext arsip backup bukan signature QR yang diterima verifier.
        val crypto = BackupArchiveCrypto()
        val setup = (crypto.generateRecoveryKeySetup("rk-isolation") as DomainResult.Success).data
        val recoveryKey = setup.oneTimeDisplayKey.copyOf()
        val dek = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val payload = "SQLITE-BACKUP-PAYLOAD".toByteArray()

        val encrypted = crypto.encryptArchive(
            envelope = setup.envelope,
            backupId = "b-iso-1",
            tenantId = "tenant-1",
            deviceFingerprintHash = "fp-1",
            appVersion = "0.1.0",
            schemaVersion = 6,
            createdAtEpochMillis = 1_769_000_000_000L,
            trigger = BackupTrigger.MANUAL,
            changeWatermark = "wm-1",
            fileName = "b-iso-1.posbak",
            ephemeralDbKey = dek,
            databaseBytes = payload
        )
        assertTrue(encrypted is DomainResult.Success)
        val (_, archiveBytes) = (encrypted as DomainResult.Success).data

        val decrypted = crypto.decryptAndVerifyArchive(archiveBytes, recoveryKey)
        assertTrue(decrypted is DomainResult.Success)
        val unwrapped = (decrypted as DomainResult.Success).data
        assertTrue(payload.contentEquals(unwrapped.databaseBytes))
        unwrapped.wipe()

        val qrVerifier = EcdsaQrSignatureVerifier()
        val entryFromBackupPublicKey = TrustedPublicKeyEntry(
            keyId = setup.envelope.keyId,
            algorithm = EcdsaQrSignatureVerifier.SUPPORTED_ALGORITHM,
            spkiPublicKeyBytes = setup.envelope.publicKeySpki,
            revoked = false
        )
        assertFalse(
            qrVerifier.verify(
                payloadBytes = "POSQR-RES|v1|payload".toByteArray(),
                signatureBytes = setup.envelope.wrappedPrivateKeyCiphertext,
                keyEntry = entryFromBackupPublicKey
            )
        )
    }

    @Test
    fun releaseQrEnvironmentAndSlot_andPublicVerifier_enforceFailClosedSeparation() {
        val appDir = resolveAppDir()
        val releaseEnv = File(
            appDir,
            "src/release/java/com/sumberbarokah/posparfumrefill/platform/qr/PlatformQrLicenseEnvironment.kt"
        ).readText()
        val releaseSlot = File(
            appDir,
            "src/release/java/com/sumberbarokah/posparfumrefill/presentation/t04/DebugQrSimulatorSlot.kt"
        ).readText()
        val verifierSrc = File(
            appDir,
            "src/main/java/com/sumberbarokah/posparfumrefill/platform/qr/EcdsaQrSignatureVerifier.kt"
        ).readText()

        assertTrue(releaseEnv.contains("isDebugSimulationAvailable: Boolean = false"))
        assertTrue(releaseEnv.contains("trustedPublicKeysForBuild(): List<TrustedPublicKeyEntry>"))
        assertTrue(releaseEnv.contains("adm-5633038704d0"))
        assertFalse(releaseEnv.contains("adm-a88d1f1c78ca"))
        assertTrue(releaseEnv.contains("SHA256withECDSA"))
        assertTrue(releaseEnv.contains("Base64.getDecoder().decode(ADMIN_PUBLIC_KEY_SPKI_BASE64)"))
        assertTrue(releaseEnv.contains("): String? = null"))
        assertFalse(releaseEnv.contains("java.security."))

        assertFalse(releaseSlot.contains("FilterChip"))
        assertFalse(releaseSlot.contains("T04PrimaryButton"))
        assertFalse(releaseSlot.contains("SIMULASI"))
        assertFalse(releaseSlot.contains("onSimulateAndVerify()"))

        assertTrue(verifierSrc.contains("initVerify"))
        assertEquals(false, verifierSrc.contains("initSign"))
        assertFalse(verifierSrc.contains("KeyPairGenerator"))
        assertFalse(verifierSrc.contains("ECPrivateKey"))
    }
    @Test
    fun releaseTrustedAdministratorKey_sourceMatchesPublishedFingerprint_andRejectsInvalidSignature() {
        // Unit tests execute the DEBUG source set. Read the RELEASE source directly so this
        // assertion verifies the actual production registry rather than the debug simulator.
        val appDir = resolveAppDir()
        val releaseEnv = File(
            appDir,
            "src/release/java/com/sumberbarokah/posparfumrefill/platform/qr/PlatformQrLicenseEnvironment.kt"
        ).readText()
        val keyId = Regex("""ADMIN_KEY_ID = "([^"]+)"""")
            .find(releaseEnv)?.groupValues?.get(1)
        val algorithm = Regex("""ADMIN_SIGNATURE_ALGORITHM = "([^"]+)"""")
            .find(releaseEnv)?.groupValues?.get(1)
        val keyB64 = Regex("""ADMIN_PUBLIC_KEY_SPKI_BASE64 =\s*((?:"[^"]*"\s*\+?\s*)+)""")
            .find(releaseEnv)?.groupValues?.get(1)
            ?.let { Regex(""""([^"]+)"""").findAll(it).joinToString("") { match -> match.groupValues[1] } }
            ?: error("Release trusted public key Base64 tidak ditemukan.")

        assertEquals("adm-5633038704d0", keyId)
        assertEquals(EcdsaQrSignatureVerifier.SUPPORTED_ALGORITHM, algorithm)
        assertTrue(releaseEnv.contains("listOf(trustedAdministratorKey)"))
        assertFalse(releaseEnv.contains("emptyList()"))

        val spkiBytes = java.util.Base64.getDecoder().decode(keyB64)
        val parsedPublicKey = java.security.KeyFactory
            .getInstance(EcdsaQrSignatureVerifier.KEY_ALGORITHM_EC)
            .generatePublic(java.security.spec.X509EncodedKeySpec(spkiBytes))
        val ecPublicKey = parsedPublicKey as java.security.interfaces.ECPublicKey
        assertEquals(256, ecPublicKey.params.order.bitLength())

        val fingerprint = java.security.MessageDigest.getInstance("SHA-256")
            .digest(spkiBytes)
            .joinToString("") { "%02x".format(it) }
        assertEquals(
            "5633038704d00fccc7b2bc2e10789152ce24723caf484f6da92b1eeb4306b145",
            fingerprint
        )

        val entry = TrustedPublicKeyEntry(
            keyId = requireNotNull(keyId),
            algorithm = requireNotNull(algorithm),
            spkiPublicKeyBytes = spkiBytes,
            revoked = false
        )
        val verifier = EcdsaQrSignatureVerifier()
        assertFalse(
            verifier.verify(
                payloadBytes = "POSQR-RES|v1|test".toByteArray(),
                signatureBytes = byteArrayOf(1, 2, 3),
                keyEntry = entry
            )
        )

        // Simulasi verifikasi ECDSA P-256 dengan pasangan kunci uji: signature valid diterima untuk public key-nya,
        // dan signature dari kunci lain ditolak oleh public key RELEASE yang baru maupun ditolak key registry lama.
        val keyPairGenerator = java.security.KeyPairGenerator.getInstance(EcdsaQrSignatureVerifier.KEY_ALGORITHM_EC)
        keyPairGenerator.initialize(java.security.spec.ECGenParameterSpec("secp256r1"))
        val otherKeyPair = keyPairGenerator.generateKeyPair()
        val samplePayload = "POSQR-RES|v2|test-payload".toByteArray()
        val signer = java.security.Signature.getInstance(EcdsaQrSignatureVerifier.SUPPORTED_ALGORITHM)
        signer.initSign(otherKeyPair.private)
        signer.update(samplePayload)
        val otherKeySignature = signer.sign()

        val otherEntry = TrustedPublicKeyEntry(
            keyId = "adm-other-test",
            algorithm = EcdsaQrSignatureVerifier.SUPPORTED_ALGORITHM,
            spkiPublicKeyBytes = otherKeyPair.public.encoded,
            revoked = false
        )
        assertTrue(verifier.verify(samplePayload, otherKeySignature, otherEntry))
        assertFalse(verifier.verify(samplePayload, otherKeySignature, entry))

        val oldAdminSpkiBytes = java.util.Base64.getDecoder().decode(
            "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEXf2fLc/5ITm8UKHbyo3Bqst8whI6" +
                "cwzv/OaWmRIOj2A4A4JWmoMAdNSvwtsVdFN1WrHaYANz/rioK5kM7TenaQ=="
        )
        assertFalse(spkiBytes.contentEquals(oldAdminSpkiBytes))

        val registry = com.sumberbarokah.posparfumrefill.domain.license.TrustedPublicKeyRegistry(listOf(entry))
        assertEquals(null, registry.findActive("unknown-admin-key"))
        assertEquals(null, registry.findActive("adm-a88d1f1c78ca"))
        assertEquals(entry, registry.findActive(entry.keyId))
    }

}
