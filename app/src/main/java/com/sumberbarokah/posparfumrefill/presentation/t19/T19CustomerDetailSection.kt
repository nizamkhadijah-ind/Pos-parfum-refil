package com.sumberbarokah.posparfumrefill.presentation.t19

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerProfileRecord
import com.sumberbarokah.posparfumrefill.domain.customer.preference.CustomerFragrancePreferenceRecord
import com.sumberbarokah.posparfumrefill.domain.customer.segment.CustomerSegmentRecord
import com.sumberbarokah.posparfumrefill.presentation.theme.posWarningInkColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun T19CustomerDetailSection(
    profile: CustomerProfileRecord,
    isOwner: Boolean,
    isLoading: Boolean,
    preferences: List<CustomerFragrancePreferenceRecord>,
    assignedSegments: List<CustomerSegmentRecord>,
    mergedIntoInfo: Pair<String, String>?,
    onOpenAddPreference: () -> Unit,
    onDeletePreference: (String) -> Unit,
    onOpenManageSegments: () -> Unit,
    onOpenMergeCustomer: () -> Unit,
    onOpenTargetProfile: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("t19_customer_detail_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (mergedIntoInfo != null) {
            val (targetId, targetMemberNo) = mergedIntoInfo
            val warning = posWarningInkColor()
            Surface(
                shape = MaterialTheme.shapes.small,
                color = warning.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, warning.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("t19_merged_into_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Profil ini sudah digabung ke $targetMemberNo dan dinonaktifkan.",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = warning,
                        modifier = Modifier.weight(1f)
                    )
                    if (onOpenTargetProfile != null) {
                        TextButton(
                            onClick = { onOpenTargetProfile(targetId) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t19_open_merged_target_button")
                        ) {
                            Text("Buka $targetMemberNo")
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Preferensi Aroma
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Preferensi Aroma (${preferences.size})",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            if (isOwner && mergedIntoInfo == null) {
                TextButton(
                    onClick = onOpenAddPreference,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("t19_add_preference_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Tambah")
                }
            }
        }

        if (isLoading) {
            Row(
                modifier = Modifier.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(
                    text = "Memuat preferensi dan segmen...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else if (preferences.isEmpty()) {
            Text(
                text = "Belum ada preferensi aroma yang dicatat.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("t19_preferences_empty")
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                preferences.forEach { pref ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("t19_pref_item_${pref.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Surface(
                                    shape = MaterialTheme.shapes.extraSmall,
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                ) {
                                    Text(
                                        text = pref.preferenceType.label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                pref.productName?.let { pName ->
                                    val brandSuffix = pref.productBrand?.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
                                    Text(
                                        text = "$pName$brandSuffix",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                }
                                if (pref.productName == null || !pref.productName.equals(pref.preferenceValue, ignoreCase = true)) {
                                    Text(
                                        text = pref.preferenceValue,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (isOwner) {
                                IconButton(
                                    onClick = { onDeletePreference(pref.id) },
                                    modifier = Modifier.testTag("t19_delete_pref_${pref.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = "Hapus preferensi aroma",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Segmen Pelanggan
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Segmen Pelanggan (${assignedSegments.size})",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            if (isOwner && mergedIntoInfo == null) {
                TextButton(
                    onClick = onOpenManageSegments,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("t19_manage_segments_button")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Atur Segmen")
                }
            }
        }

        if (assignedSegments.isEmpty()) {
            Text(
                text = "Pelanggan belum dimasukkan ke segmen mana pun.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("t19_segments_empty")
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                assignedSegments.forEach { seg ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = if (seg.isActive) {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                        },
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.testTag("t19_customer_segment_chip_${seg.id}")
                    ) {
                        Text(
                            text = if (seg.isActive) seg.segmentName else "${seg.segmentName} (Nonaktif)",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Gabung Profil (Merge) — OWNER only, active & not already merged
        if (isOwner && profile.isActive && mergedIntoInfo == null) {
            OutlinedButton(
                onClick = onOpenMergeCustomer,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("t19_open_merge_button")
            ) {
                Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Gabung Profil Duplikat ke Sini")
            }
        }
    }
}
