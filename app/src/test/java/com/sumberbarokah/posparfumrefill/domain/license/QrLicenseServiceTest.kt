package com.sumberbarokah.posparfumrefill.domain.license

import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.tenant.DeviceFingerprintProvider
import com.sumberbarokah.posparfumrefill.platform.qr.EcdsaQrSignatureVerifier
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64

class QrLicenseServiceTest {
    private val productId = "pos-parfum-refill"
    private val tenantId = TenantId("tenant-qr-1")
    private val deviceId = DeviceId("dev-0123456789abcdef")
    private val deviceFingerprint = "fp-0123456789abcdef"
    private val baseTime = 1_760_000_000_000L
    private val dayMillis = 24L * 60L * 60L * 1_000L

    private fun generateTestEcKeyPair(): KeyPair {
        val generator = KeyPairGenerator.getInstance("EC")
        generator.initialize(ECGenParameterSpec("secp256r1"))
        return generator.generateKeyPair()
    }

    private fun signForTest(keyPair: KeyPair, response: QrLicenseResponse): QrLicenseResponse {
        val canonical = QrPayloadSerializer.canonicalResponseBytes(response)
        val signer = Signature.getInstance(EcdsaQrSignatureVerifier.SUPPORTED_ALGORITHM)
        signer.initSign(keyPair.private)
        signer.update(canonical)
        return response.copy(signature = signer.sign())
    }

    private fun publicKeyRegistry(keyId: String, keyPair: KeyPair, revoked: Boolean = false) =
        TrustedPublicKeyRegistry(
            listOf(
                TrustedPublicKeyEntry(
                    keyId = keyId,
                    algorithm = EcdsaQrSignatureVerifier.SUPPORTED_ALGORITHM,
                    spkiPublicKeyBytes = keyPair.public.encoded,
                    revoked = revoked
                )
            )
        )

    private class FakeDeviceProvider(
        private val id: DeviceId,
        private val fp: String
    ) : DeviceFingerprintProvider {
        override fun currentDeviceId(): DeviceId = id
        override fun currentDeviceFingerprint(): String = fp
    }

    private class InMemoryLicenseRepo : LicenseRepository {
        var state: LicenseStateRecord? = null
        val usedChallenges = mutableSetOf<Pair<TenantId, String>>()
        val usedSequences = mutableSetOf<Pair<TenantId, Long>>()
        var lastMutation: LicenseDeviceBindingMutation? = null
        var applyCalls = 0

        override suspend fun getLicenseState(tenantId: TenantId): LicenseStateRecord? =
            state?.takeIf { it.tenantId == tenantId }

        override suspend fun isChallengeUsed(tenantId: TenantId, challengeId: String): Boolean =
            usedChallenges.contains(tenantId to challengeId)

        override suspend fun isSequenceUsed(tenantId: TenantId, sequenceNumber: Long): Boolean =
            usedSequences.contains(tenantId to sequenceNumber)

        override suspend fun applyVerifiedQrLicenseAtomic(
            newState: LicenseStateRecord,
            usedChallenge: UsedLicenseChallengeRecord,
            deviceBindingMutation: LicenseDeviceBindingMutation?,
            actorUserId: UserId?,
            auditAction: String,
            auditSummary: String
        ): DomainResult<LicenseStateRecord> {
            applyCalls++
            if (!usedChallenges.add(usedChallenge.tenantId to usedChallenge.challengeId) ||
                !usedSequences.add(usedChallenge.tenantId to usedChallenge.sequenceNumber)
            ) {
                return DomainResult.Failure(
                    code = ErrorCode.QR_REPLAY,
                    safeMessage = "Replay terdeteksi.",
                    retryable = false
                )
            }
            state = newState
            lastMutation = deviceBindingMutation
            return DomainResult.Success(newState)
        }

        override suspend fun recordClockAnomalyAtomic(
            tenantId: TenantId,
            detectedAtEpochMillis: Long,
            reason: String
        ): DomainResult<LicenseStateRecord> {
            val current = state ?: return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Tidak ada state lisensi.",
                retryable = false
            )
            val updated = current.copy(clockAnomaly = true)
            state = updated
            return DomainResult.Success(updated)
        }
    }

    private fun buildResponse(
        request: QrLicenseRequest,
        keyId: String = "key-2026-01",
        sequence: Long = 1L,
        product: String = productId,
        tenant: TenantId = tenantId,
        device: DeviceId = deviceId,
        status: SubscriptionStatus = SubscriptionStatus.ACTIVE,
        plan: PlanCode = PlanCode.PREMIUM,
        validFrom: Long = baseTime,
        validUntil: Long = baseTime + 30L * dayMillis
    ) = QrLicenseResponse(
        schemaVersion = QrPayloadSerializer.SUPPORTED_SCHEMA_VERSION,
        responseId = "res-$sequence",
        requestId = request.requestId,
        challengeId = request.challengeId,
        productId = product,
        tenantId = tenant,
        deviceId = device,
        licenseId = "lic-001",
        planCode = plan,
        subscriptionStatus = status,
        entitlements = setOf("POS_TRANSACTION"),
        issuedAtEpochMillis = baseTime + 1_000L,
        validFromEpochMillis = validFrom,
        validUntilEpochMillis = validUntil,
        sequenceNumber = sequence,
        keyId = keyId,
        signature = ByteArray(0),
        catalogVersion = "test-catalog-v1",
        catalogAssetSha256 = "a".repeat(64),
        catalogKeyB64 = Base64.getEncoder().encodeToString(ByteArray(32) { 7 })
    )

    @Test
    fun canonicalSerialization_isOrderIndependentForEntitlements() {
        val dummyReq = QrLicenseRequest(
            schemaVersion = "v1",
            requestId = "req-1",
            challengeId = "chal-1",
            issuedAtEpochMillis = baseTime,
            expiresAtEpochMillis = baseTime + 600_000L,
            productId = productId,
            tenantId = tenantId,
            deviceId = deviceId,
            deviceFingerprint = deviceFingerprint,
            requestType = QrRequestType.ACTIVATE_LICENSE,
            currentSequence = 0L
        )
        val r1 = buildResponse(dummyReq).copy(entitlements = linkedSetOf("Z_FEAT", "A_FEAT"))
        val r2 = buildResponse(dummyReq).copy(entitlements = linkedSetOf("A_FEAT", "Z_FEAT"))
        assertArrayEquals(
            QrPayloadSerializer.canonicalResponseBytes(r1),
            QrPayloadSerializer.canonicalResponseBytes(r2)
        )
    }

    @Test
    fun validSignedQrResponse_isVerifiedAppliedAndWireRoundTrips() = runBlocking {
        val kp = generateTestEcKeyPair()
        val repo = InMemoryLicenseRepo()
        var now = baseTime
        val clock = ClockProvider { now }
        val createUseCase = CreateQrLicenseRequestUseCase(
            productId = productId,
            licenseRepository = repo,
            deviceFingerprintProvider = FakeDeviceProvider(deviceId, deviceFingerprint),
            clockProvider = clock
        )
        val req = (createUseCase.execute(tenantId, QrRequestType.ACTIVATE_LICENSE) as DomainResult.Success).data
        assertEquals(baseTime + 600_000L, req.expiresAtEpochMillis)

        val signed = signForTest(kp, buildResponse(req, sequence = 1L))
        val wire = QrPayloadSerializer.encodeResponseToWire(signed)

        val verifyUseCase = VerifyAndApplyQrResponseUseCase(
            expectedProductId = productId,
            publicKeyRegistry = publicKeyRegistry("key-2026-01", kp),
            signatureVerifier = EcdsaQrSignatureVerifier(),
            licenseRepository = repo,
            clockProvider = clock,
            onVerifiedCatalogKeyMaterial = { _, _, _, _, _ -> DomainResult.Success(Unit) },
            allowLegacyPlaintextCatalogKey = true
        )

        now = baseTime + 60_000L
        val result = verifyUseCase.executeWire(wire, PendingQrRequest.fromRequest(req))
        assertTrue(result is DomainResult.Success)
        val applied = (result as DomainResult.Success).data
        assertEquals(SubscriptionStatus.ACTIVE, applied.subscriptionStatus)
        assertEquals(PlanCode.PREMIUM, applied.planCode)
        assertEquals(1L, applied.lastSequence)
        assertFalse(applied.clockAnomaly)
        assertEquals(deviceFingerprint, repo.lastMutation?.newActiveFingerprint)
    }

    @Test
    fun tamperedPayload_unknownKey_andRevokedKey_areRejected() = runBlocking {
        val kp = generateTestEcKeyPair()
        val repo = InMemoryLicenseRepo()
        val clock = ClockProvider { baseTime }
        val createUseCase = CreateQrLicenseRequestUseCase(
            productId = productId,
            licenseRepository = repo,
            deviceFingerprintProvider = FakeDeviceProvider(deviceId, deviceFingerprint),
            clockProvider = clock
        )
        val req = (createUseCase.execute(tenantId, QrRequestType.ACTIVATE_LICENSE) as DomainResult.Success).data
        val signed = signForTest(kp, buildResponse(req, sequence = 1L))

        val verifier = EcdsaQrSignatureVerifier()
        val verifyValidKey = VerifyAndApplyQrResponseUseCase(
            expectedProductId = productId,
            publicKeyRegistry = publicKeyRegistry("key-2026-01", kp),
            signatureVerifier = verifier,
            licenseRepository = repo,
            clockProvider = clock,
            onVerifiedCatalogKeyMaterial = { _, _, _, _, _ -> DomainResult.Success(Unit) },
            allowLegacyPlaintextCatalogKey = true
        )
        val tampered = signed.copy(planCode = PlanCode.BIASA)
        val tamperedResult = verifyValidKey.execute(tampered, PendingQrRequest.fromRequest(req))
        assertEquals(ErrorCode.QR_SIGNATURE_INVALID, (tamperedResult as DomainResult.Failure).code)

        val unknownKeyRes = verifyValidKey.execute(
            signForTest(kp, buildResponse(req, keyId = "unknown-key")),
            PendingQrRequest.fromRequest(req)
        )
        assertEquals(ErrorCode.QR_SIGNATURE_INVALID, (unknownKeyRes as DomainResult.Failure).code)

        val verifyRevokedKey = VerifyAndApplyQrResponseUseCase(
            expectedProductId = productId,
            publicKeyRegistry = publicKeyRegistry("key-2026-01", kp, revoked = true),
            signatureVerifier = verifier,
            licenseRepository = repo,
            clockProvider = clock,
            onVerifiedCatalogKeyMaterial = { _, _, _, _, _ -> DomainResult.Success(Unit) },
            allowLegacyPlaintextCatalogKey = true
        )
        val revokedRes = verifyRevokedKey.execute(signed, PendingQrRequest.fromRequest(req))
        assertEquals(ErrorCode.QR_SIGNATURE_INVALID, (revokedRes as DomainResult.Failure).code)
        assertEquals(0, repo.applyCalls)
    }

    @Test
    fun bindingMismatch_productTenantDevice_andChallenge_areRejected() = runBlocking {
        val kp = generateTestEcKeyPair()
        val repo = InMemoryLicenseRepo()
        val clock = ClockProvider { baseTime }
        val createUseCase = CreateQrLicenseRequestUseCase(
            productId = productId,
            licenseRepository = repo,
            deviceFingerprintProvider = FakeDeviceProvider(deviceId, deviceFingerprint),
            clockProvider = clock
        )
        val req = (createUseCase.execute(tenantId, QrRequestType.ACTIVATE_LICENSE) as DomainResult.Success).data
        val verifyUseCase = VerifyAndApplyQrResponseUseCase(
            expectedProductId = productId,
            publicKeyRegistry = publicKeyRegistry("key-2026-01", kp),
            signatureVerifier = EcdsaQrSignatureVerifier(),
            licenseRepository = repo,
            clockProvider = clock,
            onVerifiedCatalogKeyMaterial = { _, _, _, _, _ -> DomainResult.Success(Unit) },
            allowLegacyPlaintextCatalogKey = true
        )
        val pending = PendingQrRequest.fromRequest(req)

        val wrongProduct = verifyUseCase.execute(signForTest(kp, buildResponse(req, product = "other-app")), pending)
        assertEquals(ErrorCode.QR_BINDING_MISMATCH, (wrongProduct as DomainResult.Failure).code)

        val wrongTenant = verifyUseCase.execute(signForTest(kp, buildResponse(req, tenant = TenantId("other-tenant"))), pending)
        assertEquals(ErrorCode.QR_BINDING_MISMATCH, (wrongTenant as DomainResult.Failure).code)

        val wrongDevice = verifyUseCase.execute(signForTest(kp, buildResponse(req, device = DeviceId("other-dev"))), pending)
        assertEquals(ErrorCode.QR_BINDING_MISMATCH, (wrongDevice as DomainResult.Failure).code)

        val wrongChallenge = verifyUseCase.execute(signForTest(kp, buildResponse(req).copy(challengeId = "other-chal")), pending)
        assertEquals(ErrorCode.QR_BINDING_MISMATCH, (wrongChallenge as DomainResult.Failure).code)
        assertEquals(0, repo.applyCalls)
    }

    @Test
    fun expiredChallenge_replayChallenge_andSequenceRollback_areRejected() = runBlocking {
        val kp = generateTestEcKeyPair()
        val repo = InMemoryLicenseRepo()
        var now = baseTime
        val clock = ClockProvider { now }
        val createUseCase = CreateQrLicenseRequestUseCase(
            productId = productId,
            licenseRepository = repo,
            deviceFingerprintProvider = FakeDeviceProvider(deviceId, deviceFingerprint),
            clockProvider = clock
        )
        val verifyUseCase = VerifyAndApplyQrResponseUseCase(
            expectedProductId = productId,
            publicKeyRegistry = publicKeyRegistry("key-2026-01", kp),
            signatureVerifier = EcdsaQrSignatureVerifier(),
            licenseRepository = repo,
            clockProvider = clock,
            onVerifiedCatalogKeyMaterial = { _, _, _, _, _ -> DomainResult.Success(Unit) },
            allowLegacyPlaintextCatalogKey = true
        )

        // TTL > 10 menit ditolak
        val badTtl = createUseCase.execute(tenantId, QrRequestType.ACTIVATE_LICENSE, ttlMillis = 11L * 60L * 1_000L)
        assertTrue(badTtl is DomainResult.Failure)

        // Challenge expired setelah 10 menit
        val expiredReq = (createUseCase.execute(tenantId, QrRequestType.ACTIVATE_LICENSE) as DomainResult.Success).data
        now = baseTime + 10L * 60L * 1_000L + 1L
        val expiredRes = verifyUseCase.execute(
            signForTest(kp, buildResponse(expiredReq, sequence = 1L)),
            PendingQrRequest.fromRequest(expiredReq)
        )
        assertEquals(ErrorCode.QR_EXPIRED, (expiredRes as DomainResult.Failure).code)

        // Aktivasi valid dengan sequence = 5
        val validReq = (createUseCase.execute(tenantId, QrRequestType.ACTIVATE_LICENSE) as DomainResult.Success).data
        val seq5 = signForTest(kp, buildResponse(validReq, sequence = 5L))
        val okRes = verifyUseCase.execute(seq5, PendingQrRequest.fromRequest(validReq))
        assertTrue(okRes is DomainResult.Success)

        // Replay challenge yang sama ditolak
        val replayRes = verifyUseCase.execute(seq5, PendingQrRequest.fromRequest(validReq))
        assertEquals(ErrorCode.QR_REPLAY, (replayRes as DomainResult.Failure).code)

        // Sequence lebih rendah (rollback) ditolak walau challenge baru
        val req2 = (createUseCase.execute(tenantId, QrRequestType.RENEW_LICENSE) as DomainResult.Success).data
        val rollbackRes = verifyUseCase.execute(
            signForTest(kp, buildResponse(req2, sequence = 4L)),
            PendingQrRequest.fromRequest(req2)
        )
        assertEquals(ErrorCode.QR_REPLAY, (rollbackRes as DomainResult.Failure).code)
    }

    @Test
    fun activateTrialQr_capsDemoDurationTo14DaysAndOversizedWireRejected() = runBlocking {
        val kp = generateTestEcKeyPair()
        val repo = InMemoryLicenseRepo()
        val clock = ClockProvider { baseTime }
        val createUseCase = CreateQrLicenseRequestUseCase(
            productId = productId,
            licenseRepository = repo,
            deviceFingerprintProvider = FakeDeviceProvider(deviceId, deviceFingerprint),
            clockProvider = clock
        )
        val req = (createUseCase.execute(tenantId, QrRequestType.ACTIVATE_TRIAL) as DomainResult.Success).data
        val response = signForTest(
            kp,
            buildResponse(
                request = req,
                sequence = 1L,
                status = SubscriptionStatus.DEMO,
                plan = PlanCode.BIASA,
                validFrom = baseTime,
                validUntil = baseTime + 60L * dayMillis
            )
        )
        val verifyUseCase = VerifyAndApplyQrResponseUseCase(
            expectedProductId = productId,
            publicKeyRegistry = publicKeyRegistry("key-2026-01", kp),
            signatureVerifier = EcdsaQrSignatureVerifier(),
            licenseRepository = repo,
            clockProvider = clock,
            onVerifiedCatalogKeyMaterial = { _, _, _, _, _ -> DomainResult.Success(Unit) },
            allowLegacyPlaintextCatalogKey = true
        )
        val res = verifyUseCase.execute(response, PendingQrRequest.fromRequest(req))
        assertTrue(res is DomainResult.Success)
        val state = (res as DomainResult.Success).data
        assertEquals(PlanCode.PREMIUM, state.planCode)
        assertEquals(baseTime + 14L * dayMillis, state.demoExpiresAtEpochMillis)

        val oversized = "POSQR-RES|v1|" + "A".repeat(QrPayloadSerializer.MAX_QR_PAYLOAD_BYTES + 10) + "|sig"
        val badSize = verifyUseCase.executeWire(oversized, PendingQrRequest.fromRequest(req))
        assertEquals(ErrorCode.VALIDATION_ERROR, (badSize as DomainResult.Failure).code)
    }

    @Test
    fun qrWithFutureValidFrom_activeAndDemo_doNotAllowTransactionsBeforeStart() = runBlocking {
        val kp = generateTestEcKeyPair()
        val repo = InMemoryLicenseRepo()
        val clock = ClockProvider { baseTime }
        val createUseCase = CreateQrLicenseRequestUseCase(
            productId = productId,
            licenseRepository = repo,
            deviceFingerprintProvider = FakeDeviceProvider(deviceId, deviceFingerprint),
            clockProvider = clock
        )
        val verifyUseCase = VerifyAndApplyQrResponseUseCase(
            expectedProductId = productId,
            publicKeyRegistry = publicKeyRegistry("key-2026-01", kp),
            signatureVerifier = EcdsaQrSignatureVerifier(),
            licenseRepository = repo,
            clockProvider = clock,
            onVerifiedCatalogKeyMaterial = { _, _, _, _, _ -> DomainResult.Success(Unit) },
            allowLegacyPlaintextCatalogKey = true
        )

        val futureFrom = baseTime + 2L * dayMillis
        val futureUntil = futureFrom + 30L * dayMillis

        // 1. ACTIVE QR dengan valid_from di masa depan
        val reqActive = (createUseCase.execute(tenantId, QrRequestType.ACTIVATE_LICENSE) as DomainResult.Success).data
        val activeRes = signForTest(
            kp,
            buildResponse(
                request = reqActive,
                sequence = 1L,
                status = SubscriptionStatus.ACTIVE,
                plan = PlanCode.PREMIUM,
                validFrom = futureFrom,
                validUntil = futureUntil
            )
        )
        val appliedActive = (verifyUseCase.execute(activeRes, PendingQrRequest.fromRequest(reqActive)) as DomainResult.Success).data
        assertEquals(futureFrom, appliedActive.paidPeriodStartedAtEpochMillis)
        assertEquals(futureUntil, appliedActive.paidPeriodExpiresAtEpochMillis)
        val evalBefore = LicensePolicyEvaluator.evaluate(appliedActive, baseTime)
        assertTrue(evalBefore.isNotYetActive)
        assertFalse(evalBefore.isTransactionAllowed)
        assertEquals(SubscriptionStatus.EXPIRED, evalBefore.effectiveStatus)

        // 2. DEMO QR dengan valid_from di masa depan
        val reqDemo = (createUseCase.execute(tenantId, QrRequestType.ACTIVATE_TRIAL) as DomainResult.Success).data
        val demoRes = signForTest(
            kp,
            buildResponse(
                request = reqDemo,
                sequence = 2L,
                status = SubscriptionStatus.DEMO,
                plan = PlanCode.PREMIUM,
                validFrom = futureFrom,
                validUntil = futureFrom + 14L * dayMillis
            )
        )
        val appliedDemo = (verifyUseCase.execute(demoRes, PendingQrRequest.fromRequest(reqDemo)) as DomainResult.Success).data
        assertEquals(futureFrom, appliedDemo.demoStartedAtEpochMillis)
        val evalDemoBefore = LicensePolicyEvaluator.evaluate(appliedDemo, baseTime)
        assertTrue(evalDemoBefore.isNotYetActive)
        assertFalse(evalDemoBefore.isDemoActive)
        assertFalse(evalDemoBefore.isTransactionAllowed)
        assertEquals(SubscriptionStatus.EXPIRED, evalDemoBefore.effectiveStatus)

        // 3. Rentang valid_until <= valid_from ditolak
        val reqZero = (createUseCase.execute(tenantId, QrRequestType.RENEW_LICENSE) as DomainResult.Success).data
        val zeroRes = signForTest(
            kp,
            buildResponse(
                request = reqZero,
                sequence = 3L,
                validFrom = baseTime,
                validUntil = baseTime
            )
        )
        val rejected = verifyUseCase.execute(zeroRes, PendingQrRequest.fromRequest(reqZero))
        assertEquals(ErrorCode.VALIDATION_ERROR, (rejected as DomainResult.Failure).code)
    }

    @Test
    fun singleUseDemo_blocksSecondDemoTrialRequestAndResponse() = runBlocking {
        val kp = generateTestEcKeyPair()
        val repo = InMemoryLicenseRepo()
        val clock = ClockProvider { baseTime }
        val createUseCase = CreateQrLicenseRequestUseCase(
            productId = productId,
            licenseRepository = repo,
            deviceFingerprintProvider = FakeDeviceProvider(deviceId, deviceFingerprint),
            clockProvider = clock
        )
        val verifyUseCase = VerifyAndApplyQrResponseUseCase(
            expectedProductId = productId,
            publicKeyRegistry = publicKeyRegistry("key-2026-01", kp),
            signatureVerifier = EcdsaQrSignatureVerifier(),
            licenseRepository = repo,
            clockProvider = clock,
            onVerifiedCatalogKeyMaterial = { _, _, _, _, _ -> DomainResult.Success(Unit) },
            allowLegacyPlaintextCatalogKey = true
        )

        val firstReq = (createUseCase.execute(tenantId, QrRequestType.ACTIVATE_TRIAL) as DomainResult.Success).data
        val firstRes = signForTest(
            kp,
            buildResponse(
                request = firstReq,
                sequence = 1L,
                status = SubscriptionStatus.DEMO,
                plan = PlanCode.PREMIUM,
                validFrom = baseTime,
                validUntil = baseTime + 14L * dayMillis
            )
        )
        assertTrue(verifyUseCase.execute(firstRes, PendingQrRequest.fromRequest(firstReq)) is DomainResult.Success)

        // Percobaan membuat request demo kedua ditolak
        val secondReqAttempt = createUseCase.execute(tenantId, QrRequestType.ACTIVATE_TRIAL)
        assertTrue(secondReqAttempt is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (secondReqAttempt as DomainResult.Failure).code)

        // Walau memakai tipe request berbeda, response berstatus DEMO untuk tenant yang sudah demo tetap ditolak
        val otherReq = (createUseCase.execute(tenantId, QrRequestType.RENEW_LICENSE) as DomainResult.Success).data
        val disguisedDemoRes = signForTest(
            kp,
            buildResponse(
                request = otherReq,
                sequence = 2L,
                status = SubscriptionStatus.DEMO,
                plan = PlanCode.PREMIUM,
                validFrom = baseTime + dayMillis,
                validUntil = baseTime + 15L * dayMillis
            )
        )
        val applySecondDemo = verifyUseCase.execute(disguisedDemoRes, PendingQrRequest.fromRequest(otherReq))
        assertTrue(applySecondDemo is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (applySecondDemo as DomainResult.Failure).code)
    }
}
