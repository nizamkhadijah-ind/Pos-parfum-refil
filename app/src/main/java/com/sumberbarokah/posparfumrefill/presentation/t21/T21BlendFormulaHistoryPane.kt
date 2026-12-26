package com.sumberbarokah.posparfumrefill.presentation.t21

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendFormulaComponentSnapshot
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendFormulaDetail
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendFormulaStatus
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendFormulaSummary
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendFormulaVersionRecord
import com.sumberbarokah.posparfumrefill.domain.blendassistant.BlendSourceType
import com.sumberbarokah.posparfumrefill.presentation.theme.posElevatedSurfaceColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipBorder
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posSuccessInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posWarningInkColor
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val VERSION_DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern(
    "dd MMM yyyy, HH:mm",
    Locale.Builder().setLanguage("id").setRegion("ID").build()
)

@Composable
internal fun T21BlendFormulaHistoryPane(
    state: T21BlendAssistantUiState,
    onToggleIncludeArchived: () -> Unit,
    onRefreshFormulas: () -> Unit,
    onSelectFormula: (String) -> Unit,
    onLoadVersionIntoDraft: (BlendFormulaVersionRecord) -> Unit,
    onSetFormulaStatus: (String, BlendFormulaStatus) -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedCustomer = state.selectedCustomer
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("t21_formulas_pane"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (selectedCustomer == null) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("t21_formulas_no_customer_state")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Riwayat Formula Pelanggan",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Pilih pelanggan aktif terlebih dahulu untuk melihat daftar formula tersimpan dan riwayat versinya.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            return@Column
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Formula ${selectedCustomer.name}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${selectedCustomer.memberNumber} • Append-only versioning",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FilterChip(
                selected = state.includeArchivedFormulas,
                onClick = onToggleIncludeArchived,
                colors = posFilterChipColors(),
                border = posFilterChipBorder(selected = state.includeArchivedFormulas, enabled = true),
                label = { Text("Tampilkan Arsip") },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t21_toggle_archived_chip")
            )
            IconButton(
                onClick = onRefreshFormulas,
                modifier = Modifier.testTag("t21_refresh_formulas_button")
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Muat ulang formula pelanggan")
            }
        }

        if (state.isLoadingFormulas) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(modifier = Modifier.testTag("t21_formulas_loading"))
            }
        } else if (state.customerFormulas.isEmpty()) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("t21_formulas_empty_state")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Belum ada formula tersimpan",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text = "Susun minimal 2 aroma dengan total 100% di panel racik lalu tekan Simpan Formula.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("t21_formula_list"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                state.customerFormulas.forEach { summary ->
                    FormulaSummaryCard(
                        summary = summary,
                        selected = state.selectedFormulaDetail?.summary?.id == summary.id,
                        onClick = { onSelectFormula(summary.id) }
                    )
                }
            }
        }

        if (state.isLoadingDetail) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            state.selectedFormulaDetail?.let { detail ->
                FormulaDetailVersionHistoryCard(
                    detail = detail,
                    isSubmitting = state.isSubmitting,
                    onLoadVersionIntoDraft = onLoadVersionIntoDraft,
                    onSetFormulaStatus = onSetFormulaStatus
                )
            }
        }
    }
}

@Composable
private fun FormulaSummaryCard(
    summary: BlendFormulaSummary,
    selected: Boolean,
    onClick: () -> Unit
) {
    val isArchived = summary.status == BlendFormulaStatus.ARCHIVED
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
        } else {
            posElevatedSurfaceColor()
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("t21_formula_card_${summary.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = summary.formulaName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isArchived) "ARSIP • v${summary.latestVersionNumber}" else "v${summary.latestVersionNumber}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (isArchived) posWarningInkColor() else posSuccessInkColor()
                )
            }
            if (summary.latestAromaPreview.isNotBlank()) {
                Text(
                    text = summary.latestAromaPreview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = buildString {
                    append(summary.latestTargetTotalMl?.let { "Target ${it} ml" } ?: "Rasio % saja")
                    append(" • Diperbarui ")
                    append(formatVersionTimestamp(summary.updatedAtEpochMillis))
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun FormulaDetailVersionHistoryCard(
    detail: BlendFormulaDetail,
    isSubmitting: Boolean,
    onLoadVersionIntoDraft: (BlendFormulaVersionRecord) -> Unit,
    onSetFormulaStatus: (String, BlendFormulaStatus) -> Unit
) {
    val summary = detail.summary
    val isArchived = summary.status == BlendFormulaStatus.ARCHIVED
    Surface(
        shape = MaterialTheme.shapes.large,
        color = posElevatedSurfaceColor(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("t21_formula_detail_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = summary.formulaName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "${summary.customerMemberNumber} — ${summary.customerName} • ${detail.versions.size} versi",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = {
                        val nextStatus = if (isArchived) {
                            BlendFormulaStatus.ACTIVE
                        } else {
                            BlendFormulaStatus.ARCHIVED
                        }
                        onSetFormulaStatus(summary.id, nextStatus)
                    },
                    enabled = !isSubmitting,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (isArchived) posSuccessInkColor() else posWarningInkColor()
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("t21_toggle_formula_status_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isArchived) "Aktifkan" else "Arsipkan")
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text(
                text = "Riwayat Versi (Immutable)",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
            )

            detail.versions.forEach { version ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t21_version_card_${version.versionNumber}")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Versi v${version.versionNumber} • ${version.formulaNameSnapshot}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = version.targetTotalMl?.let { "$it ml" } ?: "Rasio %",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                        Text(
                            text = formatVersionTimestamp(version.createdAtEpochMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        version.components.sortedBy { it.componentOrder }.forEach { comp ->
                            ComponentSnapshotRow(comp)
                        }
                        if (!version.testNotes.isNullOrBlank()) {
                            Text(
                                text = "Catatan uji: ${version.testNotes}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = version.experimentDisclaimerSnapshot,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!isArchived) {
                            OutlinedButton(
                                onClick = { onLoadVersionIntoDraft(version) },
                                enabled = !isSubmitting,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("t21_load_version_button_${version.versionNumber}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Muat ke Draf Versi Baru")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ComponentSnapshotRow(comp: BlendFormulaComponentSnapshot) {
    val sourceBadge = if (comp.sourceType == BlendSourceType.CENTRAL_CATALOG) {
        "Katalog Pusat"
    } else {
        "Katalog Lokal"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${comp.componentOrder}. ${comp.aromaNameSnapshot}" +
                    (comp.brandSnapshot?.let { " ($it)" } ?: ""),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = buildString {
                    append("${comp.percentage}%")
                    comp.calculatedMl?.let { append(" (${it} ml)") }
                },
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
        }
        val notesLine = listOfNotNull(
            sourceBadge,
            comp.fragranceFamilySnapshot,
            comp.topNotesSnapshot?.let { "Top: $it" },
            comp.middleNotesSnapshot?.let { "Mid: $it" },
            comp.baseNotesSnapshot?.let { "Base: $it" },
            comp.overallNotesSnapshot?.let { "Notes: $it" }
        ).joinToString(" • ")
        Text(
            text = notesLine,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun formatVersionTimestamp(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .format(VERSION_DATE_FORMAT)
