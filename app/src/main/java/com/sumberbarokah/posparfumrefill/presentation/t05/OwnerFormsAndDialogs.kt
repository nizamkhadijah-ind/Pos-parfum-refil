package com.sumberbarokah.posparfumrefill.presentation.t05

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryCategory
import com.sumberbarokah.posparfumrefill.domain.catalog.ProductType
import com.sumberbarokah.posparfumrefill.domain.pricing.PriceType
import com.sumberbarokah.posparfumrefill.presentation.theme.posElevatedSurfaceColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipBorder
import com.sumberbarokah.posparfumrefill.presentation.theme.posFilterChipColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posOutlinedTextFieldColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posPrimaryButtonColors

private val MATERIAL_CATEGORIES = listOf(
    InventoryCategory.ALCOHOL,
    InventoryCategory.DPG,
    InventoryCategory.FIXATIVE,
    InventoryCategory.METANOL,
    InventoryCategory.OTHER
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CatalogItemFormDialog(
    form: CatalogItemFormState,
    isSubmitting: Boolean,
    onUpdateForm: ((CatalogItemFormState) -> CatalogItemFormState) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    val isEdit = form.editingProductId != null
    val hasInitialProfileData = isEdit ||
        form.localDisplayName.isNotBlank() ||
        form.localAlias.isNotBlank() ||
        form.fragranceFamily.isNotBlank() ||
        form.topNotes.isNotBlank() ||
        form.middleNotes.isNotBlank() ||
        form.baseNotes.isNotBlank() ||
        form.overallNotes.isNotBlank()
    var showFragranceDetails by rememberSaveable(form.editingProductId?.value) {
        mutableStateOf(hasInitialProfileData)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 560.dp)
                .imePadding()
                .navigationBarsPadding()
                .testTag("t05_catalog_form_dialog"),
            shape = MaterialTheme.shapes.large,
            color = posElevatedSurfaceColor()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (isEdit) "Edit Item Katalog Lokal" else "Tambah Item Katalog Lokal",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (!isEdit) {
                        val chipColors = posFilterChipColors()
                        Text(
                            text = "Jenis Produk",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ProductType.entries.forEach { type ->
                                val selected = form.productType == type
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        onUpdateForm {
                                            it.copy(
                                                productType = type,
                                                inventoryCategory = type.defaultInventoryCategory,
                                                fieldErrors = emptyMap()
                                            )
                                        }
                                    },
                                    label = { Text(productTypeLabel(type)) },
                                    colors = chipColors,
                                    border = posFilterChipBorder(selected = selected),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("t05_form_type_${type.name.lowercase()}")
                                )
                            }
                        }

                        if (form.productType == ProductType.MATERIAL) {
                            Text(
                                text = "Kategori Bahan Campuran",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                MATERIAL_CATEGORIES.forEach { cat ->
                                    val selected = form.inventoryCategory == cat
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onUpdateForm { it.copy(inventoryCategory = cat) } },
                                        label = { Text(inventoryCategoryLabel(cat)) },
                                        colors = chipColors,
                                        border = posFilterChipBorder(selected = selected),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("t05_form_material_cat_${cat.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }

                    T05SubtleDivider()

                    OutlinedTextField(
                        value = form.productName,
                        onValueChange = { value ->
                            onUpdateForm { it.copy(productName = value, fieldErrors = it.fieldErrors - "product_name") }
                        },
                        label = { Text("Nama Produk *") },
                        singleLine = true,
                        isError = form.fieldErrors.containsKey("product_name"),
                        supportingText = form.fieldErrors["product_name"]?.let { err -> { Text(err) } },
                        shape = MaterialTheme.shapes.medium,
                        colors = posOutlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("t05_form_product_name_input")
                    )

                    OutlinedTextField(
                        value = form.brand,
                        onValueChange = { value -> onUpdateForm { it.copy(brand = value) } },
                        label = { Text("Merk / Brand (opsional)") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        colors = posOutlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("t05_form_brand_input")
                    )

                    if (!isEdit) {
                        OutlinedTextField(
                            value = form.aliasesText,
                            onValueChange = { v -> onUpdateForm { it.copy(aliasesText = v) } },
                            label = { Text("Alias Pencarian (pisahkan koma)") },
                            placeholder = { Text("Contoh: BR540, Bacarat Merah") },
                            shape = MaterialTheme.shapes.medium,
                            colors = posOutlinedTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("t05_form_aliases_input")
                        )

                        val priceHint = when (form.inventoryCategory.expectedPriceType) {
                            PriceType.SEED_SELL_PER_ML -> "Harga Jual Bibit per ml (Rp, bulat)"
                            PriceType.MATERIAL_SELL_PER_ML -> "Harga Jual Bahan per ml (Rp, 0 = Gratis)"
                            PriceType.UNIT_SELL -> "Harga Jual Satuan per pcs (Rp, bulat)"
                        }
                        OutlinedTextField(
                            value = form.initialSellPriceRaw,
                            onValueChange = { v ->
                                onUpdateForm { it.copy(initialSellPriceRaw = v, fieldErrors = it.fieldErrors - "sell_price") }
                            },
                            label = { Text("$priceHint (opsional)") },
                            singleLine = true,
                            isError = form.fieldErrors.containsKey("sell_price"),
                            supportingText = form.fieldErrors["sell_price"]?.let { err -> { Text(err) } },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = MaterialTheme.shapes.medium,
                            colors = posOutlinedTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("t05_form_initial_price_input")
                        )
                    }

                    if (form.productType.supportsFragranceProfile) {
                        T05SubtleDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(MaterialTheme.shapes.medium)
                                .clickable { showFragranceDetails = !showFragranceDetails }
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Detail Profil & Notes Aroma (Opsional)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Keluarga aroma, top/middle/base notes, dan rekomendasi",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = if (showFragranceDetails) {
                                    Icons.Rounded.KeyboardArrowUp
                                } else {
                                    Icons.Rounded.KeyboardArrowDown
                                },
                                contentDescription = if (showFragranceDetails) "Tutup detail aroma" else "Buka detail aroma",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        AnimatedVisibility(visible = showFragranceDetails) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = form.localDisplayName,
                                    onValueChange = { v -> onUpdateForm { it.copy(localDisplayName = v) } },
                                    label = { Text("Nama Tampilan Lokal (opsional)") },
                                    singleLine = true,
                                    shape = MaterialTheme.shapes.medium,
                                    colors = posOutlinedTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = form.localAlias,
                                    onValueChange = { v -> onUpdateForm { it.copy(localAlias = v) } },
                                    label = { Text("Alias Singkat Profil (opsional)") },
                                    singleLine = true,
                                    shape = MaterialTheme.shapes.medium,
                                    colors = posOutlinedTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = form.fragranceFamily,
                                    onValueChange = { v -> onUpdateForm { it.copy(fragranceFamily = v) } },
                                    label = { Text("Keluarga Aroma (mis. Woody, Floral)") },
                                    singleLine = true,
                                    shape = MaterialTheme.shapes.medium,
                                    colors = posOutlinedTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = form.topNotes,
                                    onValueChange = { v -> onUpdateForm { it.copy(topNotes = v) } },
                                    label = { Text("Top Notes") },
                                    singleLine = true,
                                    shape = MaterialTheme.shapes.medium,
                                    colors = posOutlinedTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = form.middleNotes,
                                    onValueChange = { v -> onUpdateForm { it.copy(middleNotes = v) } },
                                    label = { Text("Middle Notes") },
                                    singleLine = true,
                                    shape = MaterialTheme.shapes.medium,
                                    colors = posOutlinedTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = form.baseNotes,
                                    onValueChange = { v -> onUpdateForm { it.copy(baseNotes = v) } },
                                    label = { Text("Base Notes") },
                                    singleLine = true,
                                    shape = MaterialTheme.shapes.medium,
                                    colors = posOutlinedTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = form.overallNotes,
                                    onValueChange = { v -> onUpdateForm { it.copy(overallNotes = v) } },
                                    label = { Text("Overall Notes (otomatis jika kosong)") },
                                    singleLine = true,
                                    shape = MaterialTheme.shapes.medium,
                                    colors = posOutlinedTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = form.seasonRecommendation,
                                    onValueChange = { v -> onUpdateForm { it.copy(seasonRecommendation = v) } },
                                    label = { Text("Rekomendasi Musim (opsional)") },
                                    singleLine = true,
                                    shape = MaterialTheme.shapes.medium,
                                    colors = posOutlinedTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = form.timeOfDayRecommendation,
                                    onValueChange = { v -> onUpdateForm { it.copy(timeOfDayRecommendation = v) } },
                                    label = { Text("Rekomendasi Waktu Pakai (opsional)") },
                                    singleLine = true,
                                    shape = MaterialTheme.shapes.medium,
                                    colors = posOutlinedTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                T05SubtleDivider()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("t05_form_cancel_button")
                    ) {
                        Text("Batal")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onSubmit,
                        enabled = !isSubmitting,
                        colors = posPrimaryButtonColors(),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("t05_form_save_button")
                    ) {
                        Text(if (isEdit) "Simpan Perubahan" else "Simpan Katalog")
                    }
                }
            }
        }
    }
}

@Composable
internal fun AliasEditorDialog(
    editor: AliasEditorState,
    isSubmitting: Boolean,
    onChangeText: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = posElevatedSurfaceColor(),
        title = { Text("Kelola Alias — ${editor.productTitle}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Pisahkan beberapa alias dengan koma. Semua alias tetap menunjuk pada 1 produk yang sama.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = editor.aliasesText,
                    onValueChange = onChangeText,
                    label = { Text("Daftar Alias") },
                    isError = editor.fieldError != null,
                    supportingText = editor.fieldError?.let { err -> { Text(err) } },
                    shape = MaterialTheme.shapes.medium,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t05_alias_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onSubmit,
                enabled = !isSubmitting,
                colors = posPrimaryButtonColors(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t05_alias_save_button")
            ) {
                Text("Simpan Alias")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Batal")
            }
        }
    )
}

@Composable
internal fun PriceEditorDialog(
    editor: PriceEditorState,
    isSubmitting: Boolean,
    onChangePrice: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    val label = when (editor.priceType) {
        PriceType.SEED_SELL_PER_ML -> "Harga Jual Bibit per ml (Rp)"
        PriceType.MATERIAL_SELL_PER_ML -> "Harga Jual Bahan per ml (Rp, isi 0 jika gratis)"
        PriceType.UNIT_SELL -> "Harga Jual Satuan per pcs (Rp)"
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = posElevatedSurfaceColor(),
        title = { Text("Atur Harga Jual — ${editor.itemTitle}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Harga modal pembelian tersimpan terpisah. Perubahan harga jual hanya berlaku untuk transaksi berikutnya.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = editor.sellPriceRaw,
                    onValueChange = onChangePrice,
                    label = { Text(label) },
                    singleLine = true,
                    isError = editor.fieldError != null,
                    supportingText = editor.fieldError?.let { err -> { Text(err) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = MaterialTheme.shapes.medium,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t05_price_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onSubmit,
                enabled = !isSubmitting,
                colors = posPrimaryButtonColors(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t05_price_save_button")
            ) {
                Text("Simpan Harga")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Batal")
            }
        }
    )
}

@Composable
internal fun ServicePricingEditorDialog(
    editor: ServicePricingEditorState,
    isSubmitting: Boolean,
    onUpdate: ((ServicePricingEditorState) -> ServicePricingEditorState) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = posElevatedSurfaceColor(),
        title = { Text("Layanan Cuci Botol Metanol") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Atur takaran tetap dan biaya layanan per botol secara terpisah dari harga bahan metanol per ml.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = editor.methanolMlPerBottleRaw,
                    onValueChange = { raw ->
                        onUpdate {
                            it.copy(
                                methanolMlPerBottleRaw = raw,
                                fieldErrors = it.fieldErrors - "methanol_ml_per_bottle"
                            )
                        }
                    },
                    label = { Text("Takaran Metanol per Botol (ml)") },
                    singleLine = true,
                    isError = editor.fieldErrors.containsKey("methanol_ml_per_bottle"),
                    supportingText = editor.fieldErrors["methanol_ml_per_bottle"]?.let { err -> { Text(err) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = MaterialTheme.shapes.medium,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t05_service_ml_input")
                )
                OutlinedTextField(
                    value = editor.sellPricePerBottleRaw,
                    onValueChange = { raw ->
                        onUpdate {
                            it.copy(
                                sellPricePerBottleRaw = raw,
                                fieldErrors = it.fieldErrors - "sell_price_per_unit"
                            )
                        }
                    },
                    label = { Text("Harga Layanan per Botol (Rp)") },
                    singleLine = true,
                    isError = editor.fieldErrors.containsKey("sell_price_per_unit"),
                    supportingText = editor.fieldErrors["sell_price_per_unit"]?.let { err -> { Text(err) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = MaterialTheme.shapes.medium,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t05_service_price_input")
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Layanan Aktif",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                    )
                    Switch(
                        checked = editor.isActive,
                        onCheckedChange = { checked -> onUpdate { it.copy(isActive = checked) } },
                        modifier = Modifier.testTag("t05_service_active_switch")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onSubmit,
                enabled = !isSubmitting,
                colors = posPrimaryButtonColors(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t05_service_save_button")
            ) {
                Text("Simpan Layanan")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Batal")
            }
        }
    )
}
