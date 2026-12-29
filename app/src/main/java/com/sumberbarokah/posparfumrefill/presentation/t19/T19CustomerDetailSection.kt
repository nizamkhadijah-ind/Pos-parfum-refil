package com.sumberbarokah.posparfumrefill.presentation.t19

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.domain.customer.CustomerProfileRecord
import com.sumberbarokah.posparfumrefill.domain.customer.preference.CustomerFragrancePreferenceRecord
import com.sumberbarokah.posparfumrefill.domain.customer.segment.CustomerSegmentRecord
import com.sumberbarokah.posparfumrefill.presentation.theme.posWarningInkColor

/**
 * Banner peringatan ketika profil pelanggan sudah digabung ke profil lain.
 */
@Composable
fun T19MergedCustomerBanner(
    mergedIntoInfo: Pair<String, String>?,
    onOpenTargetProfile: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (mergedIntoInfo == null) return
    val (targetId, targetMemberNo) = mergedIntoInfo
    val warning = posWarningInkColor()
    Surface(
        shape = MaterialTheme.shapes.small,
        color = warning.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, warning.copy(alpha = 0.4f)),
        modifier = modifier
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

/**
 * Bagian aktivitas tambahan (Preferensi Aroma & Segmen Pelanggan) yang dapat dibuka-tutup
 * dan secara default tertutup ketika profil pelanggan pertama kali dibuka.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun T19PreferencesAndSegmentsContent(
    profile: CustomerProfileRecord,
    isOwner: Boolean,
    isLoading: Boolean,
    preferences: List<CustomerFragrancePreferenceRecord>,
    assignedSegments: List<CustomerSegmentRecord>,
    mergedIntoInfo: Pair<String, String>?,
    onOpenAddPreference: () -> Unit,
    onDeletePreference: (String) -> Unit,
    onOpenManageSegments: () -> Unit,
    modifier: Modifier = Modifier
) {
    var preferencesExpanded by remember(profile.id) { mutableStateOf(false) }
    var segmentsExpanded by remember(profile.id) { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth()
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Preferensi Aroma (dapat dibuka-tutup)
        CollapsibleActivityHeader(
            title = "Preferensi Aroma",
            count = preferences.size,
            expanded = preferencesExpanded,
            onToggle = { preferencesExpanded = !preferencesExpanded },
            testTag = "t19_preferences_toggle"
        )
        AnimatedVisibility(visible = preferencesExpanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isOwner && mergedIntoInfo == null) {
                    TextButton(
                        onClick = onOpenAddPreference,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("t19_add_preference_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Tambah Preferensi")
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
                            text = "Memuat preferensi aroma...",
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
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Segmen Pelanggan (dapat dibuka-tutup)
        CollapsibleActivityHeader(
            title = "Segmen Pelanggan",
            count = assignedSegments.size,
            expanded = segmentsExpanded,
            onToggle = { segmentsExpanded = !segmentsExpanded },
            testTag = "t19_segments_toggle"
        )
        AnimatedVisibility(visible = segmentsExpanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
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

                if (isLoading) {
                    Row(
                        modifier = Modifier.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            text = "Memuat segmen pelanggan...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else if (assignedSegments.isEmpty()) {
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
            }
        }
    }
}

/**
 * Tombol sekunder Pengelolaan Lanjutan untuk menggabungkan profil duplikat (OWNER saja).
 */
@Composable
fun T19MergeCustomerAction(
    profile: CustomerProfileRecord,
    isOwner: Boolean,
    mergedIntoInfo: Pair<String, String>?,
    onOpenMergeCustomer: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (isOwner && profile.isActive && mergedIntoInfo == null) {
        OutlinedButton(
            onClick = onOpenMergeCustomer,
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("t19_open_merge_button")
        ) {
            Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Gabungkan Profil Duplikat")
        }
    }
}

@Composable
private fun CollapsibleActivityHeader(
    title: String,
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onToggle)
            .padding(vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Surface(
                shape = MaterialTheme.shapes.extraSmall,
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        Icon(
            imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
            contentDescription = if (expanded) "Tutup $title" else "Buka $title",
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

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
        T19MergedCustomerBanner(
            mergedIntoInfo = mergedIntoInfo,
            onOpenTargetProfile = onOpenTargetProfile
        )
        T19PreferencesAndSegmentsContent(
            profile = profile,
            isOwner = isOwner,
            isLoading = isLoading,
            preferences = preferences,
            assignedSegments = assignedSegments,
            mergedIntoInfo = mergedIntoInfo,
            onOpenAddPreference = onOpenAddPreference,
            onDeletePreference = onDeletePreference,
            onOpenManageSegments = onOpenManageSegments
        )
        T19MergeCustomerAction(
            profile = profile,
            isOwner = isOwner,
            mergedIntoInfo = mergedIntoInfo,
            onOpenMergeCustomer = onOpenMergeCustomer
        )
    }
}
