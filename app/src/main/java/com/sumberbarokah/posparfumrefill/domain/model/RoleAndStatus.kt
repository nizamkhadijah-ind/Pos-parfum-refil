package com.sumberbarokah.posparfumrefill.domain.model

/**
 * Peran pengguna toko sesuai tabel app_user (OWNER / CASHIER).
 * Administrator platform adalah aplikasi terpisah dan tidak dimodelkan di sini.
 */
enum class UserRole {
    OWNER,
    CASHIER
}

/**
 * Status tenant independen dari status lisensi (docs/03-DATABASE-SCHEMA.md 3.1).
 */
enum class TenantStatus {
    ACTIVE,
    INACTIVE,
    SUSPENDED
}

/**
 * Paket berbayar baseline sesuai PRD Bagian 4.2.
 */
enum class PlanCode {
    BIASA,
    PREMIUM
}

/**
 * Status langganan/lisensi lokal sesuai PRD Bagian 4.3-4.5 dan tabel license_state.
 */
enum class SubscriptionStatus {
    DEMO,
    ACTIVE,
    GRACE_PERIOD,
    RECOVERY_MODE,
    EXPIRED
}
