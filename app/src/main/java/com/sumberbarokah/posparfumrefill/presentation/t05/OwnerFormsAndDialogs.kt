package com.sumberbarokah.posparfumrefill.presentation.t05

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryCategory
import com.sumberbarokah.posparfumrefill.domain.catalog.ProductType
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryBalanceSummary
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.pricing.PriceType
import com.sumberbarokah.posparfumrefill.presentation.theme.posBrandAccentColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posDropdownItemColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posDropdownMenuBorder
import com.sumberbarokah.posparfumrefill.presentation.theme.posDropdownMenuContainerColor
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

private fun materialCategoryDropdownLabel(category: InventoryCategory): String = when (category) {
    InventoryCategory.ALCOHOL -> "Alkohol (ML)"
    InventoryCategory.DPG -> "DPG (ML)"
    InventoryCategory.FIXATIVE -> "Fixative (ML)"
    InventoryCategory.METANOL -> "Metanol (ML)"
    InventoryCategory.OTHER -> "Lainnya (PCS)"
    else -> inventoryCategoryLabel(category)
}

private val COMMON_GENDERS = listOf("Pria", "Wanita", "Unisex")

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun CatalogItemFormDialog(
    form: CatalogItemFormState,
    isSubmitting: Boolean,
    inventoryBalance: InventoryBalanceSummary? = null,
    onUpdateForm: ((CatalogItemFormState) -> CatalogItemFormState) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
    hasExistingDpg: Boolean = false,
    hasExistingFixative: Boolean = false
) {
    val isEdit = form.editingProductId != null
    val chipColors = posFilterChipColors()
    var typeDropdownExpanded by remember { mutableStateOf(false) }
    var materialCategoryDropdownExpanded by remember { mutableStateOf(false) }
    val selectedMaterialCategory = if (form.productType == ProductType.MATERIAL) {
        form.inventoryCategory.takeIf { it in MATERIAL_CATEGORIES }
    } else {
        form.inventoryCategory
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
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (isEdit) "Edit Katalog Parfum / Item" else "Tambah Produk ke Katalog",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isEdit) {
                                "Identitas internal & transaksi historis tetap terjaga saat data diubah."
                            } else {
                                "Kolom bertanda (*) wajib diisi."
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Bagian 1: Identitas Produk (Standar 11 Kolom — ID Parfum/PMTX & UUID internal disembunyikan)
                    T05SubtleDivider()
                    Text(
                        text = "Identitas Produk",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )

                    if (!isEdit) {
                        ExposedDropdownMenuBox(
                            expanded = typeDropdownExpanded,
                            onExpandedChange = {
                                if (!isSubmitting) typeDropdownExpanded = !typeDropdownExpanded
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = productTypeLabel(form.productType),
                                onValueChange = {},
                                readOnly = true,
                                singleLine = true,
                                label = { Text("Jenis Produk *") },
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeDropdownExpanded)
                                },
                                shape = MaterialTheme.shapes.medium,
                                colors = posOutlinedTextFieldColors(),
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                                    .testTag("t05_form_type_dropdown")
                            )
                            ExposedDropdownMenu(
                                expanded = typeDropdownExpanded,
                                onDismissRequest = { typeDropdownExpanded = false },
                                containerColor = posDropdownMenuContainerColor(),
                                border = posDropdownMenuBorder()
                            ) {
                                ProductType.entries.forEach { type ->
                                    val selected = form.productType == type
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = productTypeLabel(type),
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                            )
                                        },
                                        colors = posDropdownItemColors(selected = selected),
                                        onClick = {
                                            typeDropdownExpanded = false
                                            materialCategoryDropdownExpanded = false
                                            onUpdateForm {
                                                it.copy(
                                                    productType = type,
                                                    inventoryCategory = if (type == ProductType.MATERIAL) {
                                                        InventoryCategory.SEED
                                                    } else {
                                                        type.defaultInventoryCategory
                                                    },
                                                    fieldErrors = emptyMap()
                                                )
                                            }
                                        },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("t05_form_type_${type.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        val autoUnitLabel = when (selectedMaterialCategory?.defaultUnitType) {
                            UnitType.ML -> "ml"
                            UnitType.UNIT -> "pcs"
                            null -> null
                        }
                        Text(
                            text = if (autoUnitLabel != null) {
                                "Satuan: $autoUnitLabel"
                            } else {
                                "Satuan: mengikuti jenis bahan"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("t05_form_auto_unit_label")
                        )

                        if (form.productType == ProductType.MATERIAL) {
                            ExposedDropdownMenuBox(
                                expanded = materialCategoryDropdownExpanded,
                                onExpandedChange = {
                                    if (!isSubmitting) {
                                        materialCategoryDropdownExpanded = !materialCategoryDropdownExpanded
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = selectedMaterialCategory
                                        ?.let(::materialCategoryDropdownLabel)
                                        ?: "Pilih jenis bahan",
                                    onValueChange = {},
                                    readOnly = true,
                                    singleLine = true,
                                    label = { Text("Jenis Bahan *") },
                                    textStyle = LocalTextStyle.current.copy(
                                        color = if (selectedMaterialCategory == null) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else {
                                            Color.Unspecified
                                        }
                                    ),
                                    trailingIcon = {
                                        ExposedDropdownMenuDefaults.TrailingIcon(
                                            expanded = materialCategoryDropdownExpanded
                                        )
                                    },
                                    isError = form.fieldErrors.containsKey("inventory_category"),
                                    supportingText = {
                                        Text(
                                            form.fieldErrors["inventory_category"]
                                                ?: "Satuan mengikuti jenis bahan. Nama bahan yang sama dalam kategori yang sama tidak dapat ditambahkan dua kali."
                                        )
                                    },
                                    shape = MaterialTheme.shapes.medium,
                                    colors = posOutlinedTextFieldColors(),
                                    modifier = Modifier
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                        .fillMaxWidth()
                                        .testTag("t05_form_material_cat_dropdown")
                                )
                                ExposedDropdownMenu(
                                    expanded = materialCategoryDropdownExpanded,
                                    onDismissRequest = { materialCategoryDropdownExpanded = false },
                                    containerColor = posDropdownMenuContainerColor(),
                                    border = posDropdownMenuBorder()
                                ) {
                                    MATERIAL_CATEGORIES.forEach { cat ->
                                        val selected = selectedMaterialCategory == cat
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = materialCategoryDropdownLabel(cat),
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                                )
                                            },
                                            colors = posDropdownItemColors(selected = selected),
                                            onClick = {
                                                materialCategoryDropdownExpanded = false
                                                onUpdateForm {
                                                    it.copy(
                                                        inventoryCategory = cat,
                                                        fieldErrors = it.fieldErrors - "inventory_category"
                                                    )
                                                }
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("t05_form_material_cat_${cat.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = form.brand,
                        onValueChange = { value -> onUpdateForm { it.copy(brand = value) } },
                        label = { Text("Merek (opsional)") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        colors = posOutlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("t05_form_brand_input")
                    )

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

                    if (form.productType.supportsFragranceProfile) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Gender (opsional)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                COMMON_GENDERS.forEach { preset ->
                                    val selected = form.gender.trim().equals(preset, ignoreCase = true)
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            onUpdateForm { it.copy(gender = if (selected) "" else preset) }
                                        },
                                        label = { Text(preset) },
                                        colors = chipColors,
                                        border = posFilterChipBorder(selected = selected),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("t05_form_gender_chip_${preset.lowercase()}")
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = form.gender,
                                onValueChange = { v -> onUpdateForm { it.copy(gender = v) } },
                                label = { Text("Gender kustom / teks bebas (opsional)") },
                                singleLine = true,
                                shape = MaterialTheme.shapes.medium,
                                colors = posOutlinedTextFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("t05_form_gender_input")
                            )
                        }

                        OutlinedTextField(
                            value = form.fragranceFamily,
                            onValueChange = { v -> onUpdateForm { it.copy(fragranceFamily = v) } },
                            label = { Text("Karakter / Keluarga Aroma (opsional)") },
                            placeholder = { Text("Contoh: Woody, Floral, Citrus, Fresh") },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            colors = posOutlinedTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("t05_form_family_input")
                        )
                        OutlinedTextField(
                            value = form.topNotes,
                            onValueChange = { v -> onUpdateForm { it.copy(topNotes = v) } },
                            label = { Text("Top Notes (opsional)") },
                            shape = MaterialTheme.shapes.medium,
                            colors = posOutlinedTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("t05_form_top_notes_input")
                        )
                        OutlinedTextField(
                            value = form.middleNotes,
                            onValueChange = { v -> onUpdateForm { it.copy(middleNotes = v) } },
                            label = { Text("Middle Notes (opsional)") },
                            shape = MaterialTheme.shapes.medium,
                            colors = posOutlinedTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("t05_form_middle_notes_input")
                        )
                        OutlinedTextField(
                            value = form.baseNotes,
                            onValueChange = { v -> onUpdateForm { it.copy(baseNotes = v) } },
                            label = { Text("Base Notes (opsional)") },
                            shape = MaterialTheme.shapes.medium,
                            colors = posOutlinedTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("t05_form_base_notes_input")
                        )
                        OutlinedTextField(
                            value = form.overallNotes,
                            onValueChange = { v -> onUpdateForm { it.copy(overallNotes = v) } },
                            label = { Text("Keseluruhan Notes (opsional)") },
                            supportingText = {
                                Text("Jika dikosongkan, dibentuk otomatis dari Top, Middle, dan Base Notes.")
                            },
                            shape = MaterialTheme.shapes.medium,
                            colors = posOutlinedTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("t05_form_overall_notes_input")
                        )
                        OutlinedTextField(
                            value = form.seasonRecommendation,
                            onValueChange = { v -> onUpdateForm { it.copy(seasonRecommendation = v) } },
                            label = { Text("Rekomendasi Musim (opsional)") },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            colors = posOutlinedTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("t05_form_season_input")
                        )
                        OutlinedTextField(
                            value = form.timeOfDayRecommendation,
                            onValueChange = { v -> onUpdateForm { it.copy(timeOfDayRecommendation = v) } },
                            label = { Text("Waktu Pemakaian (opsional)") },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            colors = posOutlinedTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("t05_form_time_input")
                        )
                    }

                    // Bagian 2: Pengaturan Harga (terpisah dari identitas katalog pusat)
                    T05SubtleDivider()
                    Text(
                        text = "Pengaturan Harga",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )

                    if (!isEdit) {
                        val priceLabel = when (selectedMaterialCategory?.defaultUnitType) {
                            UnitType.ML -> "Harga Jual per ml (Rp)"
                            UnitType.UNIT -> "Harga Jual per pcs (Rp)"
                            null -> "Harga Jual (Rp)"
                        }
                        OutlinedTextField(
                            value = form.initialSellPriceRaw,
                            onValueChange = { v ->
                                onUpdateForm { it.copy(initialSellPriceRaw = v, fieldErrors = it.fieldErrors - "sell_price") }
                            },
                            label = { Text(priceLabel) },
                            placeholder = { Text("Kosongkan jika belum ditentukan") },
                            singleLine = true,
                            isError = form.fieldErrors.containsKey("sell_price"),
                            supportingText = {
                                Text(
                                    form.fieldErrors["sell_price"]
                                        ?: "Masukkan nominal Rupiah tanpa titik atau koma. Kosongkan jika harga belum ditentukan. Masukkan 0 jika bahan diberikan gratis. Produk tanpa harga belum dapat digunakan dalam transaksi."
                                )
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = MaterialTheme.shapes.medium,
                            colors = posOutlinedTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("t05_form_initial_price_input")
                        )
                    } else {
                        val currentPriceText = form.initialSellPriceRaw.toLongOrNull()
                            ?.let { "${formatRupiahId(Rupiah(it))}${priceTypeUnitSuffix(form.inventoryCategory.expectedPriceType)}" }
                            ?: "Belum diatur"
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Harga Jual Saat Ini",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = currentPriceText,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Gunakan tombol Atur Harga Jual pada halaman detail agar riwayat harga & transaksi historis tetap terjaga.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Stok & Pemasok dikelola terpisah pada modul Pembelian / Batch FIFO sesuai docs/
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("t05_form_stock_supplier_notice"),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = "Informasi stok dan pemasok",
                                    tint = posBrandAccentColor(),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Stok dan Pemasok Dikelola Terpisah",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            if (isEdit && inventoryBalance != null) {
                                val unitLabel = inventoryBalance.item.unitType.name.lowercase()
                                Text(
                                    text = "Stok tersisa: ${inventoryBalance.totalRemainingQuantity} $unitLabel • Pemasok terakhir: ${inventoryBalance.latestSupplierName ?: "Belum tercatat"}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Text(
                                text = "Pengelolaan stok, pembelian, dan pemasok dilakukan melalui menu Manajemen Stok, bukan dari halaman Katalog.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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

