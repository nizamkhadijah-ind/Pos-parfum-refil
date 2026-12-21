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
    onApplyEndDatePresetDays: (Long?) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = posElevatedSurfaceColor(),
        modifier = Modifier.testTag("t08_policy_form_dialog"),
        title = {
            Text(if (form.isEditMode) "Ubah Policy Diskon" else "Buat Policy Diskon")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = form.name,
                    onValueChange = { raw ->
                        onUpdateForm { it.copy(name = raw, fieldErrors = it.fieldErrors - "name") }
                    },
                    label = { Text("Nama Policy") },
                    placeholder = { Text("Contoh: Promo Akhir Pekan") },
                    isError = form.fieldErrors.containsKey("name"),
                    supportingText = form.fieldErrors["name"]?.let { err -> { Text(err) } },
                    singleLine = true,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t08_form_name_input")
                )

                Text("Jenis Diskon", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        label = { Text("FIXED (Rp)") },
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
                        label = { Text("PERCENTAGE (%)") },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("t08_form_type_percentage")
                    )
                }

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
                    isError = form.fieldErrors.containsKey("value"),
                    supportingText = form.fieldErrors["value"]?.let { err -> { Text(err) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t08_form_value_input")
                )

                OutlinedTextField(
                    value = form.minEligibleSubtotalRaw,
                    onValueChange = { raw ->
                        val digits = raw.filter(Char::isDigit).take(10)
                        onUpdateForm {
                            it.copy(
                                minEligibleSubtotalRaw = digits,
                                fieldErrors = it.fieldErrors - "min_eligible_subtotal"
                            )
                        }
                    },
                    label = { Text("Min. subtotal item sasaran (opsional)") },
                    placeholder = { Text("Kosongkan jika tanpa minimum") },
                    isError = form.fieldErrors.containsKey("min_eligible_subtotal"),
                    supportingText = form.fieldErrors["min_eligible_subtotal"]?.let { err -> { Text(err) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t08_form_min_subtotal_input")
                )

                Text("Periode Berlaku", style = MaterialTheme.typography.labelLarge)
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
                OutlinedTextField(
                    value = form.endDateRaw,
                    onValueChange = { raw ->
                        onUpdateForm {
                            it.copy(endDateRaw = raw.take(10), fieldErrors = it.fieldErrors - "ends_at")
                        }
                    },
                    label = { Text("Tanggal akhir (opsional, YYYY-MM-DD)") },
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
                        selected = form.endDateRaw.isBlank(),
                        onClick = { onApplyEndDatePresetDays(null) },
                        label = { Text("Tanpa batas") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    FilterChip(
                        selected = false,
                        onClick = { onApplyEndDatePresetDays(7L) },
                        label = { Text("+7 hari") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    FilterChip(
                        selected = false,
                        onClick = { onApplyEndDatePresetDays(30L) },
                        label = { Text("+30 hari") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }

                Text("Item / Parfum Sasaran", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        label = { Text("Semua item") },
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
                        label = { Text("Produk terpilih") },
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
                                    modifier = Modifier.fillMaxWidth(),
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

                if (form.isEditMode) {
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
