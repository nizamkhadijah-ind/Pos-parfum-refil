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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryCategory
import com.sumberbarokah.posparfumrefill.domain.catalog.ProductType
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryBalanceSummary
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.pricing.PriceType
import com.sumberbarokah.posparfumrefill.presentation.theme.posBrandAccentColor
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

private val COMMON_GENDERS = listOf("Pria", "Wanita", "Unisex")

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CatalogItemFormDialog(
    form: CatalogItemFormState,
    isSubmitting: Boolean,
    inventoryBalance: InventoryBalanceSummary? = null,
    onUpdateForm: ((CatalogItemFormState) -> CatalogItemFormState) -> Unit,
    onOpenPurchases: (() -> Unit)? = null,
    onOpenStockInventory: (() -> Unit)? = null,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    val isEdit = form.editingProductId != null
    val chipColors = posFilterChipColors()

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
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (isEdit) "Edit Katalog Parfum / Item" else "Tambah Katalog Manual",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isEdit) {
                                "Identitas internal & transaksi historis tetap terjaga saat data diubah."
                            } else {
                                "Tanda (*) wajib diisi. Kolom tanpa tanda bersifat opsional."
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Bagian 1: Identitas Parfum (Standar 11 Kolom — ID Parfum/PMTX & UUID internal disembunyikan)
                    T05SubtleDivider()
                    Text(
                        text = "Identitas Parfum / Produk",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )

                    if (!isEdit) {
                        Text(
                            text = "Jenis Produk *",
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
                                text = "Kategori Bahan Campuran *",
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

                    OutlinedTextField(
                        value = form.brand,
                        onValueChange = { value -> onUpdateForm { it.copy(brand = value) } },
                        label = { Text("Brand (opsional)") },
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
                        label = { Text("Nama Parfum / Produk *") },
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

                    // Bagian 2: Data Operasional Toko (terpisah dari identitas katalog pusat)
                    T05SubtleDivider()
                    Text(
                        text = "Data Operasional Toko",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )

                    if (!isEdit) {
                        val priceLabel = when (form.inventoryCategory.expectedPriceType) {
                            PriceType.SEED_SELL_PER_ML -> "Harga Jual per ml bibit/refill (Rp, opsional)"
                            PriceType.MATERIAL_SELL_PER_ML -> "Harga Jual Bahan per ml (Rp, 0 = Gratis, opsional)"
                            PriceType.UNIT_SELL -> "Harga Jual Satuan per pcs (Rp, opsional)"
                        }
                        OutlinedTextField(
                            value = form.initialSellPriceRaw,
                            onValueChange = { v ->
                                onUpdateForm { it.copy(initialSellPriceRaw = v, fieldErrors = it.fieldErrors - "sell_price") }
                            },
                            label = { Text(priceLabel) },
                            placeholder = { Text("Kosongkan jika belum ditetapkan") },
                            singleLine = true,
                            isError = form.fieldErrors.containsKey("sell_price"),
                            supportingText = {
                                Text(
                                    form.fieldErrors["sell_price"]
                                        ?: "Masukkan angka Rupiah bulat tanpa titik/koma. Jika kosong, item masuk daftar Harga Belum Diatur (bukan Rp 0)."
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
                                    text = "Stok & Pemasok (Inventori Terpisah)",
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
                                text = "Sesuai aturan pencatatan toko, stok dan pemasok tidak disimpan sebagai kolom katalog dan tidak diberi nilai default. Pencatatan stok & pemasok dilakukan melalui Nota Pembelian (FIFO & harga modal batch) atau Penyesuaian Stok.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (onOpenPurchases != null || onOpenStockInventory != null) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (onOpenPurchases != null) {
                                        OutlinedButton(
                                            onClick = onOpenPurchases,
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("t05_form_open_purchases_button")
                                        ) {
                                            Text("Pembelian & Pemasok")
                                        }
                                    }
                                    if (onOpenStockInventory != null) {
                                        OutlinedButton(
                                            onClick = onOpenStockInventory,
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("t05_form_open_stock_button")
                                        ) {
                                            Text("Stok & Batch")
                                        }
                                    }
                                }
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
