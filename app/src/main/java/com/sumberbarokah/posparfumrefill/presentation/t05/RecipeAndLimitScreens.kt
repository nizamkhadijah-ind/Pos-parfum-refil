package com.sumberbarokah.posparfumrefill.presentation.t05

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryCategory
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryItemRecord
import com.sumberbarokah.posparfumrefill.domain.checkout.StockUsageApprovalRecord
import com.sumberbarokah.posparfumrefill.domain.inventory.InventoryBalanceSummary
import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.RecipeId
import com.sumberbarokah.posparfumrefill.domain.recipe.RecipeAllowedComponents
import com.sumberbarokah.posparfumrefill.domain.recipe.RefillRecipeRecord
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.t09.T09Banner
import com.sumberbarokah.posparfumrefill.presentation.t09.T09OwnerPendingApprovalsCard
import com.sumberbarokah.posparfumrefill.presentation.theme.posElevatedSurfaceColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posErrorInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posInfoBorderColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posInfoSoftContainerColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posOutlinedTextFieldColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posPrimaryButtonColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posSuccessInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posSurfaceSoftColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posWarningInkColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RecipesScreen(
    state: T05UiState,
    onOpenCreateRecipe: () -> Unit,
    onOpenEditRecipe: (RefillRecipeRecord) -> Unit,
    onToggleRecipeActive: (RecipeId, Boolean) -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (state.banner != null) {
            T05BannerView(banner = state.banner, onDismiss = onDismissBanner)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Resep Racikan Refill",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Total persentase wajib tepat 100%. Edit resep selalu membuat versi baru.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = onOpenCreateRecipe,
                colors = posPrimaryButtonColors(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("t05_create_recipe_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Buat Resep")
            }
        }

        if (state.recipes.isEmpty()) {
            T05EmptyStateCard(
                title = "Belum Ada Resep Racikan",
                subtitle = "Tambahkan resep racikan (mis. 50% Bibit + 40% Alkohol + 10% DPG). Penjualan Bibit Murni tetap dapat berjalan tanpa resep.",
                testTag = "t05_recipes_empty_state",
                action = {
                    Button(
                        onClick = onOpenCreateRecipe,
                        colors = posPrimaryButtonColors(),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Buat Resep Pertama")
                    }
                }
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("t05_recipes_list"),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(state.recipes, key = { it.id.value }) { recipe ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("t05_recipe_card_${recipe.id.value}"),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${recipe.recipeName} • v${recipe.versionNumber}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (recipe.isUsedInTransactions) {
                                        Text(
                                            text = "Sudah digunakan transaksi (histori terkunci)",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                T05StatusChip(
                                    text = if (recipe.isActive) "Aktif" else "Nonaktif",
                                    severity = if (recipe.isActive) MessageSeverity.SUCCESS else MessageSeverity.ERROR
                                )
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                recipe.components.sortedBy { it.componentOrder }.forEach { comp ->
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = "${comp.inventoryItemName}: ${comp.percentage.value}%",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            T05SubtleDivider()

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onOpenEditRecipe(recipe) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("t05_edit_recipe_${recipe.id.value}")
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Buat Versi Baru")
                                }
                                OutlinedButton(
                                    onClick = { onToggleRecipeActive(recipe.id, !recipe.isActive) },
                                    enabled = !state.isSubmitting,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("t05_toggle_recipe_${recipe.id.value}")
                                ) {
                                    Text(if (recipe.isActive) "Nonaktifkan" else "Aktifkan")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun RecipeFormDialog(
    form: RecipeFormState,
    candidates: List<InventoryItemRecord>,
    isSubmitting: Boolean,
    onUpdateName: (String) -> Unit,
    onAddGenericSeed: () -> Unit,
    onAddCandidate: (InventoryItemId) -> Unit,
    onRemoveRow: (InventoryItemId) -> Unit,
    onUpdatePercentage: (InventoryItemId, String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
    balances: List<InventoryBalanceSummary>? = null,
    isLoadingBalances: Boolean = false,
    stockError: String? = null,
    onConvertLegacySeed: ((InventoryItemId) -> Unit)? = null,
    onAddStockForIngredient: ((InventoryItemId) -> Unit)? = null
) {
    val isNewVersion = form.editingRecipeId != null
    val validMaterialCandidates = candidates.filter { cand ->
        cand.isActive &&
            cand.isRecipeComponent &&
            cand.inventoryCategory in RecipeAllowedComponents.MATERIAL_CATEGORIES
    }
    val remainingCandidates = validMaterialCandidates.filter { cand ->
        form.rows.none { it.inventoryItemId == cand.id }
    }
    val hasSeedRow = form.rows.any { it.inventoryCategory == InventoryCategory.SEED }
    val balanceByItemId = balances?.associateBy { it.item.id }.orEmpty()
    val isTotalExact = form.totalPercentage == 100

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
                .testTag("t05_recipe_form_dialog"),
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
                    Text(
                        text = if (isNewVersion) "Buat Versi Resep Baru" else "Buat Resep Racikan Baru",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Text(
                        text = "Resep adalah preset racikan toko (Bibit, Alkohol, DPG, Fixative). Komponen Bibit otomatis mengikuti aroma yang dipilih kasir saat transaksi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = form.recipeName,
                        onValueChange = onUpdateName,
                        label = { Text("Nama Resep *") },
                        singleLine = true,
                        isError = form.fieldErrors.containsKey("recipe_name"),
                        supportingText = form.fieldErrors["recipe_name"]?.let { err -> { Text(err) } },
                        shape = MaterialTheme.shapes.medium,
                        colors = posOutlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("t05_recipe_name_input")
                    )

                    // 1. Komponen Bibit Umum (berlaku untuk semua aroma)
                    Text(
                        text = "1. Komponen Bibit (Umum untuk Semua Aroma)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = posInfoSoftContainerColor(),
                        border = BorderStroke(1.dp, posInfoBorderColor()),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Bibit (Semua Aroma)",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Terhubung otomatis ke stok bibit dari aroma parfum pada transaksi.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = onAddGenericSeed,
                                enabled = !hasSeedRow && !isSubmitting,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("t05_add_recipe_generic_seed")
                            ) {
                                Text(if (hasSeedRow) "Terpasang" else "+ Tambah Bibit")
                            }
                        }
                    }

                    // 2. Komponen Bahan Campuran (Alkohol, DPG, Fixative)
                    Text(
                        text = "2. Tambah Bahan Campuran (Alkohol, DPG, Fixative)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!stockError.isNullOrBlank()) {
                        Text(
                            text = "Saldo stok resmi belum dapat dimuat: $stockError",
                            style = MaterialTheme.typography.bodySmall,
                            color = posWarningInkColor(),
                            modifier = Modifier.testTag("t05_recipe_stock_error_notice")
                        )
                    }
                    if (validMaterialCandidates.isEmpty()) {
                        Text(
                            text = "Belum ada item Alkohol, DPG, atau Fixative aktif bersatuan ml di Katalog.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (remainingCandidates.isEmpty()) {
                        Text(
                            text = "Semua bahan Alkohol, DPG, dan Fixative aktif sudah ditambahkan ke komposisi di bawah.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val orderedCategories = listOf(
                            InventoryCategory.ALCOHOL,
                            InventoryCategory.DPG,
                            InventoryCategory.FIXATIVE
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            orderedCategories.forEach { category ->
                                val categoryCandidates = remainingCandidates.filter { it.inventoryCategory == category }
                                if (categoryCandidates.isNotEmpty()) {
                                    Text(
                                        text = inventoryCategoryLabel(category),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    categoryCandidates.forEach { candidate ->
                                        val balanceSummary = balanceByItemId[candidate.id]
                                        val stockKnown = balanceSummary != null
                                        val remainingQty = balanceSummary?.totalRemainingQuantity
                                        val isOutOfStock = stockKnown && (remainingQty ?: 0) <= 0
                                        Surface(
                                            shape = MaterialTheme.shapes.medium,
                                            color = posSurfaceSoftColor(),
                                            border = BorderStroke(
                                                1.dp,
                                                if (isOutOfStock) posErrorInkColor().copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = candidate.itemName,
                                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                        RecipeIngredientStockText(
                                                            stockKnown = stockKnown,
                                                            remainingQty = remainingQty,
                                                            isLoadingBalances = isLoadingBalances,
                                                            testTag = "t05_recipe_cand_stock_${candidate.id.value}"
                                                        )
                                                    }
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    OutlinedButton(
                                                        onClick = { onAddCandidate(candidate.id) },
                                                        enabled = !isSubmitting,
                                                        modifier = Modifier
                                                            .heightIn(min = 48.dp)
                                                            .testTag("t05_add_recipe_comp_${candidate.id.value}")
                                                    ) {
                                                        Text("+ Tambah")
                                                    }
                                                }
                                                if (isOutOfStock) {
                                                    RecipeOutOfStockWarningRow(
                                                        itemName = candidate.itemName,
                                                        onAddStock = onAddStockForIngredient?.let { callback ->
                                                            { callback(candidate.id) }
                                                        },
                                                        addStockTestTag = "t05_recipe_cand_add_stock_${candidate.id.value}"
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    T05SubtleDivider()

                    Text(
                        text = "Komposisi Resep (Total wajib 100%)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (form.rows.isEmpty()) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = posSurfaceSoftColor(),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("t05_recipe_rows_empty")
                        ) {
                            Text(
                                text = "Belum ada komponen dipilih. Tambahkan Bibit serta Alkohol, DPG, atau Fixative sesuai kebutuhan resep.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    form.rows.forEachIndexed { idx, row ->
                        val isMaterialRow = row.inventoryCategory in RecipeAllowedComponents.MATERIAL_CATEGORIES
                        val balanceSummary = if (isMaterialRow) balanceByItemId[row.inventoryItemId] else null
                        val stockKnown = balanceSummary != null
                        val remainingQty = balanceSummary?.totalRemainingQuantity
                        val isOutOfStock = isMaterialRow && stockKnown && (remainingQty ?: 0) <= 0

                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                when {
                                    row.legacyIssueMessage != null -> posErrorInkColor()
                                    isOutOfStock -> posWarningInkColor()
                                    else -> MaterialTheme.colorScheme.outline
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${idx + 1}. ${row.inventoryItemName}",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = inventoryCategoryLabel(row.inventoryCategory),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (row.inventoryCategory == InventoryCategory.SEED) {
                                            Text(
                                                text = if (row.isLegacySpecificSeed) {
                                                    "Data resep lama terikat aroma spesifik."
                                                } else {
                                                    "Otomatis memakai stok bibit aroma pada transaksi"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        } else if (isMaterialRow) {
                                            RecipeIngredientStockText(
                                                stockKnown = stockKnown,
                                                remainingQty = remainingQty,
                                                isLoadingBalances = isLoadingBalances,
                                                testTag = "t05_recipe_row_stock_${row.inventoryItemId.value}"
                                            )
                                        }
                                    }
                                    OutlinedTextField(
                                        value = row.percentageRaw,
                                        onValueChange = { onUpdatePercentage(row.inventoryItemId, it) },
                                        label = { Text("%") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        shape = MaterialTheme.shapes.medium,
                                        colors = posOutlinedTextFieldColors(),
                                        modifier = Modifier
                                            .width(88.dp)
                                            .testTag("t05_recipe_comp_pct_${row.inventoryItemId.value}")
                                    )
                                    IconButton(
                                        onClick = { onRemoveRow(row.inventoryItemId) },
                                        modifier = Modifier.testTag("t05_remove_recipe_comp_${row.inventoryItemId.value}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = "Hapus komponen ${row.inventoryItemName}",
                                            tint = posErrorInkColor()
                                        )
                                    }
                                }

                                if (row.isLegacySpecificSeed && onConvertLegacySeed != null) {
                                    OutlinedButton(
                                        onClick = { onConvertLegacySeed(row.inventoryItemId) },
                                        enabled = !isSubmitting,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("t05_convert_legacy_seed_${row.inventoryItemId.value}")
                                    ) {
                                        Text("Ubah ke Bibit Umum (Semua Aroma)")
                                    }
                                }

                                row.legacyIssueMessage?.let { issue ->
                                    Text(
                                        text = issue,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = posErrorInkColor(),
                                        modifier = Modifier.testTag("t05_recipe_row_issue_${row.inventoryItemId.value}")
                                    )
                                }

                                if (isOutOfStock) {
                                    RecipeOutOfStockWarningRow(
                                        itemName = row.inventoryItemName,
                                        onAddStock = onAddStockForIngredient?.let { callback ->
                                            { callback(row.inventoryItemId) }
                                        },
                                        addStockTestTag = "t05_recipe_row_add_stock_${row.inventoryItemId.value}"
                                    )
                                }
                            }
                        }
                    }

                    val totalColor = if (isTotalExact) posSuccessInkColor() else posErrorInkColor()
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .background(totalColor.copy(alpha = 0.10f))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "Total Persentase: ${form.totalPercentage}% / 100%",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = totalColor,
                            modifier = Modifier.testTag("t05_recipe_total_text")
                        )
                    }

                    form.fieldErrors["recipe_components"]?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag("t05_recipe_components_error")
                        )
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
                        modifier = Modifier.heightIn(min = 48.dp)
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
                            .testTag("t05_recipe_save_button")
                    ) {
                        Text(if (isNewVersion) "Simpan Versi Baru" else "Simpan Resep")
                    }
                }
            }
        }
    }
}

@Composable
private fun RecipeIngredientStockText(
    stockKnown: Boolean,
    remainingQty: Int?,
    isLoadingBalances: Boolean,
    testTag: String
) {
    val (label, color) = when {
        stockKnown && (remainingQty ?: 0) <= 0 ->
            "Stok habis (0 ml)" to posErrorInkColor()
        stockKnown ->
            "Sisa stok resmi: ${remainingQty ?: 0} ml" to posSuccessInkColor()
        isLoadingBalances ->
            "Memuat saldo stok resmi..." to MaterialTheme.colorScheme.onSurfaceVariant
        else ->
            "Saldo stok resmi belum tersedia" to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
        color = color,
        modifier = Modifier.testTag(testTag)
    )
}

@Composable
private fun RecipeOutOfStockWarningRow(
    itemName: String,
    onAddStock: (() -> Unit)?,
    addStockTestTag: String
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = posErrorInkColor().copy(alpha = 0.08f),
        border = BorderStroke(1.dp, posErrorInkColor().copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Warning,
                    contentDescription = "Peringatan stok habis untuk $itemName",
                    tint = posErrorInkColor(),
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Stok $itemName habis. Tambah stok via pembelian sebelum dipakai transaksi.",
                    style = MaterialTheme.typography.labelSmall,
                    color = posErrorInkColor()
                )
            }
            if (onAddStock != null) {
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = onAddStock,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag(addStockTestTag)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ShoppingCart,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Tambah Stok")
                }
            }
        }
    }
}

@Composable
internal fun UsageLimitsScreen(
    state: T05UiState,
    onOpenEditor: (InventoryItemId, String, InventoryCategory) -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier,
    pendingApprovals: List<StockUsageApprovalRecord> = emptyList(),
    isMutatingApproval: Boolean = false,
    t09Banner: T09Banner? = null,
    onDismissT09Banner: (() -> Unit)? = null,
    onRefreshApprovals: (() -> Unit)? = null,
    onApproveUsage: ((String) -> Unit)? = null,
    onRejectUsage: ((String) -> Unit)? = null
) {
    val limitsByItem = state.usageLimits.associateBy { it.inventoryItemId }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (t09Banner != null && onDismissT09Banner != null) {
            T05BannerView(
                banner = T05Banner(t09Banner.message, t09Banner.severity),
                onDismiss = onDismissT09Banner
            )
        }
        if (state.banner != null) {
            T05BannerView(banner = state.banner, onDismiss = onDismissBanner)
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Batas Pemakaian Bahan Kasir",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Tetapkan batas maksimal ml per baris transaksi untuk kasir dan kelola persetujuan permintaan kasir.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (onRefreshApprovals != null && onApproveUsage != null && onRejectUsage != null) {
            T09OwnerPendingApprovalsCard(
                approvals = pendingApprovals,
                isMutating = isMutatingApproval,
                onRefresh = onRefreshApprovals,
                onApprove = onApproveUsage,
                onReject = onRejectUsage
            )
        }

        if (state.mlInventoryItems.isEmpty()) {
            T05EmptyStateCard(
                title = "Belum Ada Bahan Cair (ML)",
                subtitle = "Tambahkan item bibit atau bahan campuran (Alkohol, DPG, Fixative) di tab Katalog terlebih dahulu.",
                testTag = "t05_limits_empty_state"
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("t05_limits_list"),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(state.mlInventoryItems, key = { it.id.value }) { item ->
                    val limit = limitsByItem[item.id]
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("t05_limit_card_${item.id.value}"),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = item.itemName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = inventoryCategoryLabel(item.inventoryCategory),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val limitLabel = when {
                                    limit == null -> "Belum dibatasi"
                                    limit.isActive -> "Maksimal ${limit.maxMlPerSaleLine.value} ml / baris"
                                    else -> "Nonaktif (terakhir: ${limit.maxMlPerSaleLine.value} ml / baris)"
                                }
                                T05StatusChip(
                                    text = limitLabel,
                                    severity = when {
                                        limit == null -> MessageSeverity.INFO
                                        limit.isActive -> MessageSeverity.SUCCESS
                                        else -> MessageSeverity.WARNING
                                    }
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = { onOpenEditor(item.id, item.itemName, item.inventoryCategory) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("t05_edit_limit_${item.id.value}")
                            ) {
                                Text(if (limit == null) "Atur Batas" else "Ubah")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun UsageLimitEditorDialog(
    editor: UsageLimitEditorState,
    isSubmitting: Boolean,
    onChangeMaxMl: (String) -> Unit,
    onChangeActive: (Boolean) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = posElevatedSurfaceColor(),
        title = { Text("Atur Batas Kasir — ${editor.itemName}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Masukkan volume maksimal (bilangan bulat ml > 0) yang dapat dipakai kasir per baris transaksi.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = editor.maxMlRaw,
                    onValueChange = onChangeMaxMl,
                    label = { Text("Maksimal ml per baris transaksi *") },
                    singleLine = true,
                    isError = editor.fieldError != null,
                    supportingText = editor.fieldError?.let { err -> { Text(err) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = MaterialTheme.shapes.medium,
                    colors = posOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t05_limit_max_ml_input")
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Batas Aktif",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                    )
                    Switch(
                        checked = editor.isActive,
                        onCheckedChange = onChangeActive,
                        modifier = Modifier.testTag("t05_limit_active_switch")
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
                    .testTag("t05_limit_save_button")
            ) {
                Text("Simpan Batas")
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
