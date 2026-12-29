package com.sumberbarokah.posparfumrefill.presentation.t08

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountTargetScope
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountType
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.presentation.theme.posElevatedSurfaceColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posOutlinedTextFieldColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posPrimaryButtonColors

/**
 * Dialog tambah/ubah policy diskon dasar khusus OWNER (T08).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DiscountPolicyFormDialog(
    form: DiscountPolicyFormState,
    targetOptions: List<DiscountTargetProductOption>,
    onUpdateForm: ((DiscountPolicyFormState) -> DiscountPolicyFormState) -> Unit,
    onToggleTargetProduct: (ProductId) -> Unit,
    onSetHasNoEndDate: (Boolean) -> Unit,
    onApplyEndDatePresetDays: (Long?) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = posElevatedSurfaceColor(),
        modifier = Modifier.testTag("t08_policy_form_dialog"),
        title = {
            Text(
                text = if (form.isEditMode) "Ubah Aturan Diskon" else "Buat Aturan Diskon",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = form.name,
                    onValueChange = { raw ->
                        onUpdateForm { it.copy(name = raw, fieldErrors = it.fieldErrors - "name") }
                    },
                    label = { Text("Nama Aturan Diskon") },
                    placeholder = { Text("Contoh: Diskon Akhir Pekan") },
                    isError = form.fieldErrors.containsKey("name"),
                    supportingText = form.fieldErrors["name"]?.let { err -> { Text(err) } },
                    singleLine = true,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t08_form_name_input")
                )

                // Bagian 1: Jenis Diskon
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Jenis Diskon",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = form.discountType == DiscountType.FIXED,
                            onClick = {
                                onUpdateForm {
                                    it.copy(
                                        discountType = DiscountType.FIXED,
                                        fieldErrors = it.fieldErrors - "value"
                                    )
                                }
                            },
                            label = { Text("Nominal Tetap") },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t08_form_type_fixed")
                        )
                        FilterChip(
                            selected = form.discountType == DiscountType.PERCENTAGE,
                            onClick = {
                                onUpdateForm {
                                    it.copy(
                                        discountType = DiscountType.PERCENTAGE,
                                        fieldErrors = it.fieldErrors - "value"
                                    )
                                }
                            },
                            label = { Text("Persentase") },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t08_form_type_percentage")
                        )
                    }
                }

                androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Bagian 2: Besar Potongan
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Besar Potongan",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    OutlinedTextField(
                        value = form.valueRaw,
                        onValueChange = { raw ->
                            val digits = raw.filter(Char::isDigit).take(9)
                            onUpdateForm { it.copy(valueRaw = digits, fieldErrors = it.fieldErrors - "value") }
                        },
                        label = {
                            Text(
                                if (form.discountType == DiscountType.FIXED) {
                                    "Nominal potongan (Rp)"
                                } else {
                                    "Persentase potongan (1–100%)"
                                }
                            )
                        },
                        placeholder = {
                            Text(
                                if (form.discountType == DiscountType.FIXED) {
                                    "Contoh: 5000"
                                } else {
                                    "Contoh: 10"
                                }
                            )
                        },
                        isError = form.fieldErrors.containsKey("value"),
                        supportingText = form.fieldErrors["value"]?.let { err -> { Text(err) } },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = posOutlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("t08_form_value_input")
                    )
                }

                androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Bagian 3: Masa Berlaku
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Masa Berlaku",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    OutlinedTextField(
                        value = form.startDateRaw,
                        onValueChange = { raw ->
                            onUpdateForm {
                                it.copy(startDateRaw = raw.take(10), fieldErrors = it.fieldErrors - "starts_at")
                            }
                        },
                        label = { Text("Tanggal mulai (YYYY-MM-DD)") },
                        isError = form.fieldErrors.containsKey("starts_at"),
                        supportingText = form.fieldErrors["starts_at"]?.let { err -> { Text(err) } },
                        singleLine = true,
                        colors = posOutlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("t08_form_start_date_input")
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = form.hasNoEndDate,
                            onClick = { onSetHasNoEndDate(true) },
                            label = { Text("Tanpa Batas Waktu") },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t08_form_no_end_date_chip")
                        )
                        FilterChip(
                            selected = !form.hasNoEndDate,
                            onClick = { onSetHasNoEndDate(false) },
                            label = { Text("Berakhir Pada") },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t08_form_with_end_date_chip")
                        )
                    }

                    if (form.hasNoEndDate) {
                        Text(
                            text = "Aturan diskon berlaku terus sampai dinonaktifkan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        OutlinedTextField(
                            value = form.endDateRaw,
                            onValueChange = { raw ->
                                onUpdateForm {
                                    it.copy(
                                        endDateRaw = raw.take(10),
                                        hasNoEndDate = false,
                                        fieldErrors = it.fieldErrors - "ends_at"
                                    )
                                }
                            },
                            label = { Text("Berakhir Pada (YYYY-MM-DD)") },
                            isError = form.fieldErrors.containsKey("ends_at"),
                            supportingText = form.fieldErrors["ends_at"]?.let { err -> { Text(err) } },
                            singleLine = true,
                            colors = posOutlinedTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("t08_form_end_date_input")
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = false,
                                onClick = { onApplyEndDatePresetDays(7L) },
                                label = { Text("+7 hari") },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("t08_form_preset_7d")
                            )
                            FilterChip(
                                selected = false,
                                onClick = { onApplyEndDatePresetDays(14L) },
                                label = { Text("+14 hari") },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("t08_form_preset_14d")
                            )
                            FilterChip(
                                selected = false,
                                onClick = { onApplyEndDatePresetDays(30L) },
                                label = { Text("+30 hari") },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("t08_form_preset_30d")
                            )
                        }
                    }
                }

                androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Bagian 4: Produk yang Mendapat Diskon
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Produk yang Mendapat Diskon",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = form.scope == DiscountTargetScope.ALL_SUPPORTED_ITEMS,
                            onClick = {
                                onUpdateForm {
                                    it.copy(
                                        scope = DiscountTargetScope.ALL_SUPPORTED_ITEMS,
                                        fieldErrors = it.fieldErrors - "target_product_ids"
                                    )
                                }
                            },
                            label = { Text("Semua Produk") },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t08_form_scope_all")
                        )
                        FilterChip(
                            selected = form.scope == DiscountTargetScope.SELECTED_PRODUCTS,
                            onClick = {
                                onUpdateForm {
                                    it.copy(
                                        scope = DiscountTargetScope.SELECTED_PRODUCTS,
                                        fieldErrors = it.fieldErrors - "target_product_ids"
                                    )
                                }
                            },
                            label = { Text("Produk Tertentu") },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t08_form_scope_selected")
                        )
                    }

                    if (form.scope == DiscountTargetScope.SELECTED_PRODUCTS) {
                        form.fieldErrors["target_product_ids"]?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        if (targetOptions.isEmpty()) {
                            Text(
                                text = "Belum ada produk katalog aktif yang dapat dipilih.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                targetOptions.forEach { option ->
                                    val checked = option.productId in form.selectedProductIds
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp),
                                        shape = MaterialTheme.shapes.small,
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        onClick = { onToggleTargetProduct(option.productId) }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = checked,
                                                onCheckedChange = { onToggleTargetProduct(option.productId) }
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = option.name,
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = option.categoryLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (form.isEditMode) {
                    androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Status aktif", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = form.isActive,
                            onCheckedChange = { active ->
                                onUpdateForm { it.copy(isActive = active) }
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onSubmit,
                enabled = !form.isSaving,
                colors = posPrimaryButtonColors(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t08_form_save_button")
            ) {
                Text(if (form.isSaving) "Menyimpan..." else "Simpan")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !form.isSaving,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Batal")
            }
        }
    )
}
