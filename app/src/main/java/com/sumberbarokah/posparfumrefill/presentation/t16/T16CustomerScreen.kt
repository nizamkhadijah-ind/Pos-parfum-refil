package com.sumberbarokah.posparfumrefill.presentation.t16

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerDetailRecord
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerPhoneNormalizer
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerProfileRecord
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerStatusFilter
import com.sumberbarokah.posparfumrefill.domain.loyalty.CustomerLoyaltySummary
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.presentation.t17.CustomerLoyaltySection
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.t05.formatRupiahId
import com.sumberbarokah.posparfumrefill.presentation.theme.posElevatedSurfaceColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posErrorInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipBorder
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posOutlinedTextFieldColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posPrimaryButtonColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posSuccessInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posWarningInkColor

@Composable
fun T16CustomerScreen(
    state: T16CustomerUiState,
    isWide: Boolean,
    onSearchChange: (String) -> Unit,
    onSelectFilter: (CustomerStatusFilter) -> Unit,
    onRefresh: () -> Unit,
    onOpenCreate: () -> Unit,
    onSelectCustomer: (String) -> Unit,
    onCloseDetail: () -> Unit,
    onOpenEdit: (CustomerProfileRecord) -> Unit,
    onRequestSetActive: (CustomerProfileRecord, Boolean) -> Unit,
    onOpenLinkAnonymous: (CustomerProfileRecord) -> Unit,
    onOpenReceipt: ((String) -> Unit)? = null,
    loyaltySummary: CustomerLoyaltySummary? = null,
    onOpenAdjustPoints: (() -> Unit)? = null,
    onOpenRedeemPoints: (() -> Unit)? = null,
    onOpenRedeemBisi: (() -> Unit)? = null,
    onOpenCrmHub: (() -> Unit)? = null,
    crmDetailContent: (@Composable (CustomerProfileRecord) -> Unit)? = null,
    crmNoticeContent: (@Composable (CustomerProfileRecord) -> Unit)? = null,
    crmActivityContent: (@Composable (CustomerProfileRecord) -> Unit)? = null,
    crmAdvancedActionsContent: (@Composable (CustomerProfileRecord) -> Unit)? = null,
    onOpenBlendAssistant: ((CustomerProfileRecord) -> Unit)? = null,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("t16_customer_screen")
    ) {
        state.banner?.let { banner ->
            val tint = when (banner.severity) {
                MessageSeverity.SUCCESS -> posSuccessInkColor()
                MessageSeverity.ERROR -> posErrorInkColor()
                MessageSeverity.WARNING -> posWarningInkColor()
                MessageSeverity.INFO -> MaterialTheme.colorScheme.primary
            }
            Surface(
                color = tint.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("t16_customer_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = banner.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = tint,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismissBanner,
                        modifier = Modifier.testTag("t16_banner_dismiss_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Tutup pesan",
                            tint = tint,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CustomerListPane(
                    state = state,
                    onSearchChange = onSearchChange,
                    onSelectFilter = onSelectFilter,
                    onRefresh = onRefresh,
                    onOpenCreate = onOpenCreate,
                    onOpenCrmHub = onOpenCrmHub,
                    onSelectCustomer = onSelectCustomer,
                    modifier = Modifier
                        .weight(0.48f)
                        .fillMaxHeight()
                )
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = posElevatedSurfaceColor(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(0.52f)
                        .fillMaxHeight()
                ) {
                    if (state.selectedDetail != null) {
                        CustomerDetailPane(
                            detail = state.selectedDetail,
                            isOwner = state.isOwner,
                            showBackButton = false,
                            onBack = onCloseDetail,
                            onOpenEdit = onOpenEdit,
                            onRequestSetActive = onRequestSetActive,
                            onOpenLinkAnonymous = onOpenLinkAnonymous,
                            onOpenReceipt = onOpenReceipt,
                            loyaltySummary = loyaltySummary,
                            onOpenAdjustPoints = onOpenAdjustPoints,
                            onOpenRedeemPoints = onOpenRedeemPoints,
                            onOpenRedeemBisi = onOpenRedeemBisi,
                            crmDetailContent = crmDetailContent,
                            crmNoticeContent = crmNoticeContent,
                            crmActivityContent = crmActivityContent,
                            crmAdvancedActionsContent = crmAdvancedActionsContent,
                            onOpenBlendAssistant = onOpenBlendAssistant
                        )
                    } else if (state.isLoadingDetail) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    } else {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = "Pilih profil pelanggan untuk melihat detail.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        } else {
            if (state.selectedDetail != null) {
                CustomerDetailPane(
                    detail = state.selectedDetail,
                    isOwner = state.isOwner,
                    showBackButton = true,
                    onBack = onCloseDetail,
                    onOpenEdit = onOpenEdit,
                    onRequestSetActive = onRequestSetActive,
                    onOpenLinkAnonymous = onOpenLinkAnonymous,
                    onOpenReceipt = onOpenReceipt,
                    loyaltySummary = loyaltySummary,
                    onOpenAdjustPoints = onOpenAdjustPoints,
                    onOpenRedeemPoints = onOpenRedeemPoints,
                    onOpenRedeemBisi = onOpenRedeemBisi,
                    crmDetailContent = crmDetailContent,
                    crmNoticeContent = crmNoticeContent,
                    crmActivityContent = crmActivityContent,
                    crmAdvancedActionsContent = crmAdvancedActionsContent,
                    onOpenBlendAssistant = onOpenBlendAssistant,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                CustomerListPane(
                    state = state,
                    onSearchChange = onSearchChange,
                    onSelectFilter = onSelectFilter,
                    onRefresh = onRefresh,
                    onOpenCreate = onOpenCreate,
                    onOpenCrmHub = onOpenCrmHub,
                    onSelectCustomer = onSelectCustomer,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun CustomerListPane(
    state: T16CustomerUiState,
    onSearchChange: (String) -> Unit,
    onSelectFilter: (CustomerStatusFilter) -> Unit,
    onRefresh: () -> Unit,
    onOpenCreate: () -> Unit,
    onOpenCrmHub: (() -> Unit)? = null,
    onSelectCustomer: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Pelanggan & Member",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Format nomor member tetap: CST",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onRefresh,
                modifier = Modifier.testTag("t16_refresh_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Muat ulang daftar pelanggan"
                )
            }
            if (state.isOwner) {
                Button(
                    onClick = onOpenCreate,
                    colors = posPrimaryButtonColors(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("t16_add_customer_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Tambah")
                }
            } else {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.testTag("t16_cashier_readonly_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Kelola: Pemilik",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = onSearchChange,
            label = { Text("Cari nomor CST, nama, atau WhatsApp") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = if (state.searchQuery.isNotEmpty()) {
                {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Kosongkan pencarian")
                    }
                }
            } else {
                null
            },
            singleLine = true,
            colors = posOutlinedTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("t16_search_input")
        )

        if (state.isOwner) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(
                    CustomerStatusFilter.ALL to "Semua",
                    CustomerStatusFilter.ACTIVE_ONLY to "Aktif",
                    CustomerStatusFilter.INACTIVE_ONLY to "Nonaktif"
                ).forEach { (filter, label) ->
                    val selected = state.statusFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectFilter(filter) },
                        colors = posFilterChipColors(),
                        border = posFilterChipBorder(selected = selected, enabled = true),
                        label = { Text(label) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("t16_filter_${filter.name.lowercase()}")
                    )
                }
            }
            if (onOpenCrmHub != null) {
                OutlinedButton(
                    onClick = onOpenCrmHub,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("t19_open_crm_hub_button")
                ) {
                    Text("Kelola Pelanggan")
                }
            }
        }

        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else if (state.customers.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (state.searchQuery.isNotBlank()) {
                        "Tidak ada pelanggan yang cocok dengan \"${state.searchQuery}\"."
                    } else {
                        "Belum ada profil pelanggan terdaftar."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("t16_empty_state")
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("t16_customer_list"),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(state.customers, key = { it.id }) { customer ->
                    val isSelected = state.selectedDetail?.profile?.id == customer.id
                    CustomerListCard(
                        customer = customer,
                        selected = isSelected,
                        onClick = { onSelectCustomer(customer.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomerListCard(
    customer: CustomerProfileRecord,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.30f)
        } else {
            posElevatedSurfaceColor()
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("t16_customer_card_${customer.memberNumber}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = customer.memberNumber,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    CustomerStatusBadge(isActive = customer.isActive)
                }
                Text(
                    text = customer.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = customer.normalizedPhone?.let(CustomerPhoneNormalizer::formatForDisplay)
                        ?: "WhatsApp tidak diisi",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CustomerDetailPane(
    detail: CustomerDetailRecord,
    isOwner: Boolean,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onOpenEdit: (CustomerProfileRecord) -> Unit,
    onRequestSetActive: (CustomerProfileRecord, Boolean) -> Unit,
    onOpenLinkAnonymous: (CustomerProfileRecord) -> Unit,
    onOpenReceipt: ((String) -> Unit)?,
    loyaltySummary: CustomerLoyaltySummary? = null,
    onOpenAdjustPoints: (() -> Unit)? = null,
    onOpenRedeemPoints: (() -> Unit)? = null,
    onOpenRedeemBisi: (() -> Unit)? = null,
    crmDetailContent: (@Composable (CustomerProfileRecord) -> Unit)? = null,
    crmNoticeContent: (@Composable (CustomerProfileRecord) -> Unit)? = null,
    crmActivityContent: (@Composable (CustomerProfileRecord) -> Unit)? = null,
    crmAdvancedActionsContent: (@Composable (CustomerProfileRecord) -> Unit)? = null,
    onOpenBlendAssistant: ((CustomerProfileRecord) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val profile = detail.profile
    var transactionsExpanded by remember(profile.id) { mutableStateOf(false) }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("t16_customer_detail_pane"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header halaman detail
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (showBackButton) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("t16_detail_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                }
            }
            Text(
                text = "Profil Pelanggan",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            CustomerStatusBadge(isActive = profile.isActive)
        }

        // Peringatan profil sudah digabung (jika ada)
        crmNoticeContent?.invoke(profile)

        // A. INFORMASI UTAMA
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = profile.name,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = profile.memberNumber,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DetailInfoRow(
                        "WhatsApp",
                        profile.normalizedPhone?.let(CustomerPhoneNormalizer::formatForDisplay) ?: "Belum diisi"
                    )
                    DetailInfoRow("Alamat", profile.address ?: "Belum diisi")
                    DetailInfoRow(
                        "Persetujuan pemasaran WA",
                        if (profile.whatsappMarketingConsent) "Disetujui" else "Tidak disetujui"
                    )
                    DetailInfoRow("Terdaftar", formatShortDateTime(profile.createdAtEpochMillis))
                }
            }

            if (isOwner) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onOpenEdit(profile) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("t16_edit_customer_button")
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ubah Profil")
                    }
                    OutlinedButton(
                        onClick = { onRequestSetActive(profile, !profile.isActive) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("t16_toggle_active_button")
                    ) {
                        Text(if (profile.isActive) "Nonaktifkan" else "Aktifkan")
                    }
                }
            }
        }

        // B. PROGRAM LOYALITAS
        if (loyaltySummary != null && loyaltySummary.customerId == profile.id) {
            CustomerLoyaltySection(
                summary = loyaltySummary,
                isOwner = isOwner,
                onOpenAdjustPoints = onOpenAdjustPoints,
                onOpenRedeemPoints = onOpenRedeemPoints,
                onOpenRedeemBisi = onOpenRedeemBisi
            )
        }

        // C. AKTIVITAS PELANGGAN (semua bagian dapat dibuka-tutup, default tertutup)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "Aktivitas Pelanggan",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 4.dp)
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Riwayat Transaksi Terkait (dapat dibuka-tutup)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { transactionsExpanded = !transactionsExpanded }
                    .padding(vertical = 8.dp)
                    .testTag("t16_transactions_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Riwayat Transaksi Terkait",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = MaterialTheme.shapes.extraSmall,
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = "${detail.recentTransactions.size}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Icon(
                    imageVector = if (transactionsExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = if (transactionsExpanded) "Tutup Riwayat Transaksi Terkait" else "Buka Riwayat Transaksi Terkait",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = transactionsExpanded) {
                if (detail.recentTransactions.isEmpty()) {
                    Text(
                        text = "Belum ada transaksi yang terhubung dengan profil ini.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 12.dp)
                    ) {
                        detail.recentTransactions.forEach { tx ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = tx.transactionNumber,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        Text(
                                            text = "${formatShortDateTime(tx.settledAtEpochMillis)} • ${formatRupiahId(Rupiah(tx.grandTotal))}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        val memberSnap = tx.customerMemberNumberSnapshot
                                        val nameSnap = tx.customerNameSnapshot
                                        Text(
                                            text = "Info struk: ${memberSnap ?: "Tanpa nomor member"} • ${nameSnap ?: "Pelanggan Umum"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (onOpenReceipt != null) {
                                        TextButton(
                                            onClick = { onOpenReceipt(tx.transactionId) },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("t16_open_receipt_${tx.transactionId}")
                                        ) {
                                            Text("Struk")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Preferensi Aroma & Segmen Pelanggan (slot dari modul lanjutan)
            crmActivityContent?.invoke(profile)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }

        // Backward-compatible fallback jika pemanggil lama masih mengirim crmDetailContent saja
        if (crmActivityContent == null && crmAdvancedActionsContent == null && crmDetailContent != null) {
            crmDetailContent(profile)
        }

        // D. PENGELOLAAN LANJUTAN (tindakan sekunder, OWNER saja)
        val hasLinkAction = isOwner && profile.isActive
        val hasAdvancedSlot = isOwner && crmAdvancedActionsContent != null
        if (hasLinkAction || hasAdvancedSlot) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Pengelolaan Lanjutan",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                crmAdvancedActionsContent?.invoke(profile)
                if (hasLinkAction) {
                    OutlinedButton(
                        onClick = { onOpenLinkAnonymous(profile) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("t16_link_anonymous_tx_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Hubungkan Transaksi Lama")
                    }
                }
            }
        }

        // E. ASISTEN RACIK AROMA PELANGGAN (fitur tambahan terpisah dari informasi utama)
        if (profile.isActive && onOpenBlendAssistant != null) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Fitur Tambahan",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Simpan formula racikan aroma khusus untuk pelanggan ini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = { onOpenBlendAssistant(profile) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("t21_open_from_customer_button")
                ) {
                    Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Asisten Racik Aroma Pelanggan")
                }
            }
        }
    }
}

@Composable
private fun CustomerStatusBadge(isActive: Boolean) {
    val color = if (isActive) posSuccessInkColor() else posWarningInkColor()
    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = color.copy(alpha = 0.14f)
    ) {
        Text(
            text = if (isActive) "Aktif" else "Nonaktif",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun DetailInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
