package com.sumberbarokah.posparfumrefill.presentation.t04

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.R
import com.sumberbarokah.posparfumrefill.domain.auth.AuthUserRecord
import com.sumberbarokah.posparfumrefill.domain.license.LicenseEntitlement
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.presentation.theme.PosError
import com.sumberbarokah.posparfumrefill.presentation.theme.PosSuccess
import com.sumberbarokah.posparfumrefill.presentation.theme.PosWarning
import com.sumberbarokah.posparfumrefill.presentation.theme.posActiveMenuColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posBrandAccentColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posErrorInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posInfoBorderColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posInfoSoftContainerColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posOutlinedTextFieldColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posSuccessInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posWarningInkColor

@Composable
internal fun LoginScreen(
    state: T04UiState,
    onSelectUser: (UserId) -> Unit,
    onPinChange: (String) -> Unit,
    onSubmitLogin: () -> Unit,
    onOpenActivation: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tenant = state.tenant
    val form = state.loginForm
    val summary = state.licenseSummary

    T04AdaptiveContainer(
        modifier = modifier.testTag("login_screen"),
        supportingPane = {
            T04BrandHeader(
                title = stringResource(R.string.t04_login_title),
                subtitle = stringResource(R.string.t04_login_subtitle)
            )
            T04StepIndicator(currentStep = 4)
            if (tenant != null) {
                T04SectionCard(title = "Identitas Toko & Lisensi") {
                    T04InfoRow(label = "Nama Toko", value = tenant.storeName)
                    T04InfoRow(label = "Kode Toko", value = tenant.tenantCode)
                    if (summary != null) {
                        val licenseSeverity = licenseStatusSeverity(summary)
                        T04StatusChip(
                            text = subscriptionStatusLabel(summary.status, summary.isNotYetActive),
                            severity = licenseSeverity
                        )
                        if (summary.clockAnomaly) {
                            Text(
                                text = "Anomali waktu perangkat terdeteksi. Transaksi baru dikunci sementara; akses lihat/ekspor/revalidasi tetap tersedia.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = posWarningInkColor()
                            )
                        } else if (summary.status == SubscriptionStatus.DEMO) {
                            Text(
                                text = "Demo tidak otomatis berubah menjadi langganan berbayar setelah masa berlaku berakhir.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    T04StatusChip(
                        text = "Perangkat terverifikasi",
                        severity = MessageSeverity.SUCCESS
                    )
                }
            }
        }
    ) {
        if (state.banner != null) {
            T04FeedbackBannerView(banner = state.banner, onDismiss = onDismissBanner)
        }

        T04SectionCard(title = "Pilih Akun Pengguna") {
            if (state.users.isEmpty()) {
                Text(
                    text = "Belum ada akun pengguna terdaftar untuk toko ini.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.users.forEach { user ->
                        UserSelectionRow(
                            user = user,
                            selected = form.selectedUserId == user.id,
                            onClick = { onSelectUser(user.id) }
                        )
                    }
                }
            }
            form.fieldErrors["user_id"]?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }

        T04SectionCard(title = "Masukkan PIN") {
            OutlinedTextField(
                value = form.pin,
                onValueChange = onPinChange,
                label = { Text("PIN Pengguna") },
                placeholder = { Text("Minimal 6 digit angka") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                isError = form.fieldErrors.containsKey("pin"),
                supportingText = form.fieldErrors["pin"]?.let { msg -> { Text(msg) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                shape = MaterialTheme.shapes.small,
                colors = posOutlinedTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("login_pin_input")
            )

            T04PrimaryButton(
                text = "Masuk",
                onClick = onSubmitLogin,
                isLoading = state.isSubmitting,
                enabled = form.selectedUserId != null && form.pin.isNotEmpty(),
                icon = Icons.Rounded.Lock,
                testTag = "login_submit_button"
            )
        }

        T04SecondaryButton(
            text = "Pengelolaan Lisensi & Perangkat",
            onClick = onOpenActivation,
            icon = Icons.Rounded.Refresh,
            testTag = "login_open_activation_button"
        )

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun UserSelectionRow(
    user: AuthUserRecord,
    selected: Boolean,
    onClick: () -> Unit
) {
    val roleLabel = when (user.role) {
        UserRole.OWNER -> "OWNER"
        UserRole.CASHIER -> "CASHIER"
    }
    val accentColor = posBrandAccentColor()
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .testTag("login_user_${user.role.name.lowercase()}_${user.id.value}"),
        shape = MaterialTheme.shapes.medium,
        color = if (selected) {
            posActiveMenuColor()
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accentColor else MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RadioButton(
                selected = selected,
                onClick = onClick,
                colors = RadioButtonDefaults.colors(
                    selectedColor = accentColor,
                    unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = "Ikon pengguna $roleLabel",
                tint = if (user.isActive) {
                    if (selected) accentColor else MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = user.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = roleLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            T04StatusChip(
                text = if (user.isActive) "Aktif" else "Nonaktif",
                severity = if (user.isActive) MessageSeverity.SUCCESS else MessageSeverity.ERROR
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LicenseStatusScreen(
    state: T04UiState,
    onOpenActivation: () -> Unit,
    onOpenStoreProfile: () -> Unit,
    onRefreshStatus: () -> Unit,
    onLogout: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenOperationalWorkspace: (() -> Unit)? = null,
    onOpenRecoveryExportBackup: (() -> Unit)? = null
) {
    val tenant = state.tenant
    val profile = state.storeProfile
    val summary = state.licenseSummary
    val activeUser = state.activeUser
    val roleLabel = state.activeSession?.role?.name ?: "-"
    var isDeviceDetailsExpanded by rememberSaveable { mutableStateOf(false) }

    T04AdaptiveContainer(
        modifier = modifier.testTag("license_status_screen"),
        supportingPane = {
            T04BrandHeader(
                title = stringResource(R.string.t04_license_status_title),
                subtitle = stringResource(R.string.t04_license_status_subtitle)
            )

            if (tenant != null) {
                T04SectionCard(title = "Sesi & Identitas Toko") {
                    Text(
                        text = "Identitas Toko",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = posBrandAccentColor()
                    )
                    T04InfoRow(
                        label = "Pengguna Aktif",
                        value = "${activeUser?.displayName ?: "-"} ($roleLabel)"
                    )
                    T04InfoRow(label = "Nama Toko", value = tenant.storeName)
                    T04InfoRow(label = "Kode Toko", value = tenant.tenantCode)
                    if (profile != null) {
                        profile.receiptStoreName?.takeIf { it.isNotBlank() }?.let { receiptName ->
                            T04InfoRow(label = "Nama pada Struk", value = receiptName)
                        }
                        profile.storeAddress?.takeIf { it.isNotBlank() }?.let { address ->
                            T04InfoRow(label = "Alamat Toko", value = address)
                        }
                        profile.storeWhatsapp?.takeIf { it.isNotBlank() }?.let { wa ->
                            T04InfoRow(label = "WhatsApp Toko", value = wa)
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { isDeviceDetailsExpanded = !isDeviceDetailsExpanded }
                            .padding(vertical = 4.dp)
                            .testTag("license_status_device_details_toggle"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Lihat Detail Perangkat",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Informasi Perangkat & Identitas Teknis",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = if (isDeviceDetailsExpanded) {
                                Icons.Rounded.KeyboardArrowUp
                            } else {
                                Icons.Rounded.KeyboardArrowDown
                            },
                            contentDescription = if (isDeviceDetailsExpanded) {
                                "Tutup detail perangkat"
                            } else {
                                "Lihat detail perangkat"
                            },
                            tint = posBrandAccentColor()
                        )
                    }

                    AnimatedVisibility(visible = isDeviceDetailsExpanded) {
                        SelectionContainer {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                                    .testTag("license_status_device_details_content"),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                T04InfoRow(
                                    label = "Tenant ID (Permanen)",
                                    value = tenant.id.value
                                )
                                T04InfoRow(
                                    label = "Device ID Terikat",
                                    value = state.currentDeviceId?.value ?: "-"
                                )
                                T04InfoRow(
                                    label = "Status Binding Perangkat",
                                    value = deviceBindingStatusLabel(
                                        activationState = state.deviceActivationState,
                                        hasActiveBinding = state.activeDeviceBinding != null
                                    )
                                )
                                T04InfoRow(
                                    label = "QR Reference",
                                    value = state.activeDeviceBinding?.authorizationReference
                                        ?.takeIf { it.isNotBlank() }
                                        ?: "-"
                                )
                            }
                        }
                    }
                }
            }
        }
    ) {
        if (state.banner != null) {
            T04FeedbackBannerView(banner = state.banner, onDismiss = onDismissBanner)
        }

        if (summary != null) {
            val severity = licenseStatusSeverity(summary)
            T04SectionCard(title = "Status Aktivasi & Lisensi Terverifikasi") {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    T04StatusChip(
                        text = subscriptionStatusLabel(summary.status, summary.isNotYetActive),
                        severity = severity
                    )
                    T04StatusChip(
                        text = "Paket ${summary.planCode.name}",
                        severity = MessageSeverity.INFO
                    )
                }

                if (summary.remainingDays != null) {
                    val heroColors = when {
                        summary.clockAnomaly ||
                            summary.status == SubscriptionStatus.GRACE_PERIOD ||
                            summary.status == SubscriptionStatus.RECOVERY_MODE -> Triple(
                            PosWarning.copy(alpha = 0.12f),
                            PosWarning.copy(alpha = 0.35f),
                            posWarningInkColor()
                        )
                        summary.status == SubscriptionStatus.EXPIRED -> Triple(
                            PosError.copy(alpha = 0.12f),
                            PosError.copy(alpha = 0.35f),
                            posErrorInkColor()
                        )
                        else -> Triple(
                            posInfoSoftContainerColor(),
                            posInfoBorderColor(),
                            posBrandAccentColor()
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("license_status_remaining_days_hero"),
                        shape = MaterialTheme.shapes.medium,
                        color = heroColors.first,
                        border = BorderStroke(1.dp, heroColors.second)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Sisa Masa Berlaku",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${summary.remainingDays} hari",
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = heroColors.third
                            )
                        }
                    }
                }

                val statusNotice = when {
                    summary.clockAnomaly -> "Perubahan waktu perangkat terdeteksi. Transaksi baru diblokir sementara, tetapi akses lihat riwayat, ekspor, dan revalidasi QR tetap tersedia."
                    summary.status == SubscriptionStatus.DEMO -> "Mode Demo gratis 14 hari (fitur Premium). Demo tidak otomatis berubah menjadi langganan berbayar setelah masa berakhir."
                    summary.status == SubscriptionStatus.GRACE_PERIOD -> "Masa tenggang 30 hari aktif. Transaksi baru terkunci; akses lihat riwayat, ekspor laporan/backup, dan perpanjangan lisensi tetap tersedia."
                    summary.status == SubscriptionStatus.RECOVERY_MODE -> "Recovery Mode aktif. Hanya perpanjangan/revalidasi lisensi dan ekspor backup data yang diizinkan."
                    summary.status == SubscriptionStatus.EXPIRED -> "Masa lisensi telah berakhir. Lakukan perpanjangan melalui QR resmi dari Administrator Platform."
                    summary.isNotYetActive -> "Periode lisensi belum aktif menurut waktu tepercaya perangkat."
                    else -> "Lisensi aktif dan telah diverifikasi secara lokal. Aplikasi berjalan dalam mode offline jujur tanpa mengklaim validasi online."
                }
                Text(
                    text = statusNotice,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (summary.clockAnomaly || summary.status == SubscriptionStatus.GRACE_PERIOD || summary.status == SubscriptionStatus.RECOVERY_MODE) {
                        posWarningInkColor()
                    } else if (summary.status == SubscriptionStatus.EXPIRED) {
                        posErrorInkColor()
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                if (summary.demoExpiresAtEpochMillis != null) {
                    T04InfoRow(
                        label = "Batas Demo 14 Hari",
                        value = formatDateTimeId(summary.demoExpiresAtEpochMillis)
                    )
                }
                if (summary.paidPeriodStartedAtEpochMillis != null) {
                    T04InfoRow(
                        label = "Mulai Langganan Berbayar",
                        value = formatDateTimeId(summary.paidPeriodStartedAtEpochMillis)
                    )
                }
                if (summary.paidPeriodExpiresAtEpochMillis != null) {
                    T04InfoRow(
                        label = "Berakhir Langganan Berbayar",
                        value = formatDateTimeId(summary.paidPeriodExpiresAtEpochMillis)
                    )
                }
                if (summary.graceExpiresAtEpochMillis != null) {
                    T04InfoRow(
                        label = "Batas Masa Tenggang 30 Hari",
                        value = formatDateTimeId(summary.graceExpiresAtEpochMillis)
                    )
                }
                T04InfoRow(
                    label = "Verifikasi QR Terakhir",
                    value = "${formatDateTimeId(summary.lastVerifiedAtEpochMillis)} (Sequence #${summary.lastSequence})"
                )
            }

            T04SectionCard(title = "Hak Akses Fitur (Entitlement)") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ENTITLEMENT_CATEGORIES.forEachIndexed { index, group ->
                        if (index > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = group.title,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            group.entitlements.forEach { entitlement ->
                                val allowed = entitlement in summary.entitlements
                                EntitlementStatusRow(
                                    label = entitlementLabel(entitlement),
                                    allowed = allowed
                                )
                            }
                        }
                    }
                }
            }
        }

        val readiness = evaluateAppReadinessUi(
            state = state,
            summary = summary,
            hasOperationalWorkspace = onOpenOperationalWorkspace != null
        )
        T04SectionCard(
            title = "Kesiapan Aplikasi",
            modifier = Modifier.testTag("license_status_app_readiness_card")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                T04StatusChip(
                    text = readiness.badgeText,
                    severity = readiness.severity
                )
            }
            Text(
                text = readiness.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (onOpenOperationalWorkspace != null &&
            state.activeSession?.isAuthenticated == true &&
            summary?.status != SubscriptionStatus.RECOVERY_MODE
        ) {
            T04PrimaryButton(
                text = "Kembali ke Beranda Workspace",
                onClick = onOpenOperationalWorkspace,
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                testTag = "status_open_t05_button"
            )
        }

        if (state.isOwnerSession) {
            OutlinedButton(
                onClick = onOpenActivation,
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = posInfoSoftContainerColor(),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                border = BorderStroke(1.25.dp, posBrandAccentColor()),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("status_open_activation_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = posBrandAccentColor(),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Pengelolaan Lisensi & Perangkat",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
            }

            T04SecondaryButton(
                text = "Edit Profil Toko",
                onClick = onOpenStoreProfile,
                icon = Icons.Rounded.Edit,
                testTag = "status_edit_profile_button"
            )
            if (onOpenRecoveryExportBackup != null && summary?.status == SubscriptionStatus.RECOVERY_MODE) {
                T04SecondaryButton(
                    text = "Ekspor Backup Data",
                    onClick = onOpenRecoveryExportBackup,
                    icon = Icons.Rounded.Lock,
                    testTag = "status_recovery_export_backup_button"
                )
            }
        }

        T04SecondaryButton(
            text = "Muat Ulang Status Lokal",
            onClick = onRefreshStatus,
            icon = Icons.Rounded.Refresh,
            testTag = "status_refresh_button"
        )

        HorizontalDivider(
            modifier = Modifier.padding(top = 4.dp),
            color = MaterialTheme.colorScheme.outline
        )

        val logoutInk = posErrorInkColor()
        OutlinedButton(
            onClick = onLogout,
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = logoutInk
            ),
            border = BorderStroke(1.dp, logoutInk.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("status_logout_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Keluar dari Sesi",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

private data class EntitlementCategoryGroup(
    val title: String,
    val entitlements: List<LicenseEntitlement>
)

private val ENTITLEMENT_CATEGORIES: List<EntitlementCategoryGroup> = listOf(
    EntitlementCategoryGroup(
        title = "A. Fitur Operasional",
        entitlements = listOf(
            LicenseEntitlement.POS_TRANSACTION,
            LicenseEntitlement.SHIFT_CASH_MANAGEMENT,
            LicenseEntitlement.STOCK_MANAGEMENT
        )
    ),
    EntitlementCategoryGroup(
        title = "B. Katalog dan Penjualan",
        entitlements = listOf(
            LicenseEntitlement.LOCAL_CATALOG,
            LicenseEntitlement.VIEW_HISTORY
        )
    ),
    EntitlementCategoryGroup(
        title = "C. Laporan dan Pengelolaan",
        entitlements = listOf(
            LicenseEntitlement.EXPORT_REPORT,
            LicenseEntitlement.EXPORT_BACKUP,
            LicenseEntitlement.RENEW_LICENSE
        )
    ),
    EntitlementCategoryGroup(
        title = "D. Fitur Premium",
        entitlements = listOf(
            LicenseEntitlement.CENTRAL_CATALOG,
            LicenseEntitlement.ADVANCED_REPORTS,
            LicenseEntitlement.MULTI_USER_MANAGEMENT,
            LicenseEntitlement.PROMOTIONS_AND_DISCOUNTS,
            LicenseEntitlement.CUSTOMER_LOYALTY
        )
    )
)

@Composable
private fun EntitlementStatusRow(
    label: String,
    allowed: Boolean
) {
    val activeInk = posSuccessInkColor()
    val inactiveInk = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (allowed) Icons.Rounded.CheckCircle else Icons.Rounded.Lock,
            contentDescription = if (allowed) "Aktif" else "Tidak Aktif",
            tint = if (allowed) activeInk else inactiveInk,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (allowed) {
                MaterialTheme.colorScheme.onSurface
            } else {
                inactiveInk
            },
            modifier = Modifier.weight(1f)
        )
        Surface(
            shape = MaterialTheme.shapes.small,
            color = if (allowed) {
                PosSuccess.copy(alpha = 0.12f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        ) {
            Text(
                text = if (allowed) "Aktif" else "Tidak Aktif",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (allowed) activeInk else inactiveInk,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}

private data class AppReadinessUi(
    val badgeText: String,
    val severity: MessageSeverity,
    val description: String
)

private fun evaluateAppReadinessUi(
    state: T04UiState,
    summary: LicenseSummaryUi?,
    hasOperationalWorkspace: Boolean
): AppReadinessUi {
    return when {
        state.deviceActivationState != DeviceActivationState.ACTIVE_MATCHED -> AppReadinessUi(
            badgeText = "Perlu Verifikasi Perangkat",
            severity = MessageSeverity.WARNING,
            description = "Perangkat ini belum terverifikasi aktif untuk toko ini. Selesaikan aktivasi atau pemindahan perangkat agar fitur toko dapat digunakan."
        )
        summary == null -> AppReadinessUi(
            badgeText = "Menunggu Status Lisensi",
            severity = MessageSeverity.WARNING,
            description = "Status lisensi belum tersedia pada sesi ini. Muat ulang status lokal atau lakukan aktivasi lisensi terlebih dahulu."
        )
        summary.clockAnomaly -> AppReadinessUi(
            badgeText = "Terbatas (Anomali Waktu)",
            severity = MessageSeverity.WARNING,
            description = "Perubahan waktu perangkat terdeteksi. Pembuatan transaksi baru ditahan sementara sampai lisensi diverifikasi ulang melalui QR, sedangkan riwayat dan ekspor data tetap tersedia."
        )
        summary.status == SubscriptionStatus.RECOVERY_MODE -> AppReadinessUi(
            badgeText = "Mode Pemulihan",
            severity = MessageSeverity.WARNING,
            description = "Aplikasi berada dalam mode pemulihan. Perpanjangan lisensi dan ekspor cadangan data tetap tersedia untuk menjaga keamanan data toko."
        )
        summary.status == SubscriptionStatus.GRACE_PERIOD -> AppReadinessUi(
            badgeText = "Masa Tenggang",
            severity = MessageSeverity.WARNING,
            description = "Masa aktif lisensi telah selesai dan berada dalam masa tenggang. Transaksi baru dikunci sementara, sedangkan riwayat, laporan, dan cadangan data tetap dapat diakses."
        )
        summary.status == SubscriptionStatus.EXPIRED || summary.isNotYetActive -> AppReadinessUi(
            badgeText = "Lisensi Tidak Aktif",
            severity = MessageSeverity.ERROR,
            description = "Lisensi belum aktif untuk transaksi baru. Periksa masa berlaku atau lakukan perpanjangan agar fitur kasir kembali siap digunakan."
        )
        else -> AppReadinessUi(
            badgeText = "Siap Digunakan",
            severity = MessageSeverity.SUCCESS,
            description = if (hasOperationalWorkspace) {
                "Data toko, perangkat, dan lisensi berhasil diverifikasi. Fitur yang tersedia pada paket aktif siap digunakan secara offline di perangkat ini."
            } else {
                "Data toko, perangkat, dan lisensi berhasil diverifikasi untuk perangkat ini."
            }
        )
    }
}

private fun deviceBindingStatusLabel(
    activationState: DeviceActivationState,
    hasActiveBinding: Boolean
): String = when (activationState) {
    DeviceActivationState.ACTIVE_MATCHED -> if (hasActiveBinding) "Aktif" else "Terverifikasi"
    DeviceActivationState.UNACTIVATED -> "Belum Diaktifkan"
    DeviceActivationState.DEVICE_MISMATCH -> "Tidak Cocok dengan Perangkat Ini"
    DeviceActivationState.MULTIPLE_ACTIVE_CONFLICT -> "Konflik Perangkat Aktif"
    DeviceActivationState.REVOKED_OR_REPLACED -> "Dicabut atau Diganti"
}

@Composable
internal fun StoreProfileEditScreen(
    state: T04UiState,
    onAddressChange: (String) -> Unit,
    onReceiptNameChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onWhatsappChange: (String) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tenant = state.tenant
    val form = state.storeProfileForm

    T04AdaptiveContainer(
        modifier = modifier.testTag("store_profile_edit_screen"),
        supportingPane = {
            T04BrandHeader(
                title = stringResource(R.string.t04_store_profile_title),
                subtitle = "Perbarui informasi profil struk toko. Identitas Tenant ID bersifat permanen."
            )
            if (tenant != null) {
                T04SectionCard(title = "Identitas Permanen (Read-Only)") {
                    T04InfoRow(label = "Nama Toko", value = tenant.storeName)
                    T04InfoRow(label = "Kode Toko", value = tenant.tenantCode)
                    T04InfoRow(label = "Tenant ID", value = tenant.id.value)
                }
            }
        }
    ) {
        if (state.banner != null) {
            T04FeedbackBannerView(banner = state.banner, onDismiss = onDismissBanner)
        }

        T04SectionCard(title = "Detail Profil Toko") {
            val fieldColors = posOutlinedTextFieldColors()
            OutlinedTextField(
                value = form.storeAddress,
                onValueChange = onAddressChange,
                label = { Text("Alamat Toko") },
                minLines = 2,
                maxLines = 3,
                shape = MaterialTheme.shapes.small,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_address_input")
            )
            OutlinedTextField(
                value = form.receiptStoreName,
                onValueChange = onReceiptNameChange,
                label = { Text("Nama Tampilan pada Struk") },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_receipt_name_input")
            )
            OutlinedTextField(
                value = form.storePhone,
                onValueChange = onPhoneChange,
                label = { Text("Telepon Toko") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = MaterialTheme.shapes.small,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_phone_input")
            )
            OutlinedTextField(
                value = form.storeWhatsapp,
                onValueChange = onWhatsappChange,
                label = { Text("WhatsApp Toko pada Struk") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = MaterialTheme.shapes.small,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_whatsapp_input")
            )
        }

        T04PrimaryButton(
            text = "Simpan Profil Toko",
            onClick = onSave,
            isLoading = state.isSubmitting,
            icon = Icons.Rounded.CheckCircle,
            testTag = "profile_save_button"
        )

        T04SecondaryButton(
            text = "Kembali",
            onClick = onBack,
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            testTag = "profile_back_button"
        )

        Spacer(modifier = Modifier.height(12.dp))
    }
}

private fun licenseStatusSeverity(summary: LicenseSummaryUi): MessageSeverity = when {
    summary.clockAnomaly -> MessageSeverity.WARNING
    summary.isNotYetActive -> MessageSeverity.WARNING
    summary.status == SubscriptionStatus.ACTIVE -> MessageSeverity.SUCCESS
    summary.status == SubscriptionStatus.DEMO -> MessageSeverity.INFO
    summary.status == SubscriptionStatus.GRACE_PERIOD -> MessageSeverity.WARNING
    summary.status == SubscriptionStatus.RECOVERY_MODE -> MessageSeverity.WARNING
    summary.status == SubscriptionStatus.EXPIRED -> MessageSeverity.ERROR
    else -> MessageSeverity.INFO
}
