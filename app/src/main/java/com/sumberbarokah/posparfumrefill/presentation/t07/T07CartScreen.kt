package com.sumberbarokah.posparfumrefill.presentation.t07

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sumberbarokah.posparfumrefill.domain.cart.CUSTOMER_LABEL_FREE_METHANOL_WASH
import com.sumberbarokah.posparfumrefill.domain.cart.CartCatalogOption
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogSortOption
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryCategory
import com.sumberbarokah.posparfumrefill.domain.catalog.ProductType
import com.sumberbarokah.posparfumrefill.domain.checkout.CheckoutAttemptSummary
import com.sumberbarokah.posparfumrefill.domain.discount.DiscountType
import com.sumberbarokah.posparfumrefill.domain.discount.EligibleDiscountOptionUi
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.RecipeId
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.recipe.RecipeVolumeAllocator
import com.sumberbarokah.posparfumrefill.domain.recipe.RefillRecipeRecord
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.t05.OrderCatalogFilterBottomSheet
import com.sumberbarokah.posparfumrefill.presentation.t05.T05EmptyStateCard
import com.sumberbarokah.posparfumrefill.presentation.t05.UnifiedSearchFilterRow
import com.sumberbarokah.posparfumrefill.presentation.t05.filterAndSortCartOptions
import com.sumberbarokah.posparfumrefill.presentation.t05.formatRupiahId
import com.sumberbarokah.posparfumrefill.presentation.t05.productTypeLabel
import com.sumberbarokah.posparfumrefill.presentation.t09.T09Banner
import com.sumberbarokah.posparfumrefill.presentation.t09.T09OpenAttemptReconcileBanner
import com.sumberbarokah.posparfumrefill.presentation.theme.PosSuccess
import com.sumberbarokah.posparfumrefill.presentation.theme.posElevatedSurfaceColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posOutlinedTextFieldColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posPrimaryButtonColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posSuccessInkColor

/**
 * Layar keranjang/transaksi T07 dengan pemicu checkout atomik T09.
 *
 * Keamanan tampilan:
 * - Tidak pernah menampilkan volume metanol (ml), harga modal, ataupun HPP kepada kasir/pelanggan.
 * - Layanan cuci botol hanya tampil sebagai "Cuci botol gratis" tanpa menambah grand total.
 */
@Composable
fun T07CartScreen(
    state: T07UiState,
    isWide: Boolean,
    onOpenAddItem: () -> Unit,
    onCloseAddItem: () -> Unit,
    onAddCatalogItem: (CartCatalogOption, SaleItemType, Int, Int?, Boolean) -> Unit,
    onUpdateQuantity: (String, Int) -> Unit,
    onToggleWash: (String, Boolean) -> Unit,
    onRemoveLine: (String) -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier,
    eligibleDiscounts: List<EligibleDiscountOptionUi> = emptyList(),
    selectedDiscountPolicyId: String? = null,
    appliedDiscountAmount: Rupiah = Rupiah.ZERO,
    appliedDiscountName: String? = null,
    discountErrorMessage: String? = null,
    onSelectDiscountPolicy: ((String?) -> Unit)? = null,
    openCheckoutAttempt: CheckoutAttemptSummary? = null,
    isReconcilingCheckout: Boolean = false,
    t09Banner: T09Banner? = null,
    onDismissT09Banner: (() -> Unit)? = null,
    onReconcileCheckout: (() -> Unit)? = null,
    onOpenCheckout: (() -> Unit)? = null,
    onAddRefillWithRecipe: ((CartCatalogOption, Int, Int, RecipeId?, Boolean) -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("t07_cart_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = if (isWide) 820.dp else 600.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (t09Banner != null && onDismissT09Banner != null) {
                T07BannerCard(
                    banner = T07Banner(t09Banner.message, t09Banner.severity),
                    onDismiss = onDismissT09Banner
                )
            }
            if (state.banner != null) {
                T07BannerCard(banner = state.banner, onDismiss = onDismissBanner)
            }
            if (openCheckoutAttempt != null && onReconcileCheckout != null) {
                T09OpenAttemptReconcileBanner(
                    attempt = openCheckoutAttempt,
                    isReconciling = isReconcilingCheckout,
                    onReconcile = onReconcileCheckout
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Keranjang Transaksi",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = if (state.isMethanolWashAvailable) {
                        "Layanan cuci botol gratis tersedia untuk item REFILL dan BOTOL."
                    } else {
                        "Layanan cuci botol gratis saat ini sedang dinonaktifkan."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Button(
                onClick = onOpenAddItem,
                enabled = !state.isLoading && !state.isMutatingCart && openCheckoutAttempt == null,
                colors = posPrimaryButtonColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("t07_cart_add_item_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Tambah Item ke Keranjang")
            }

            when {
                state.isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
                state.cartLines.isEmpty() -> {
                    T05EmptyStateCard(
                        title = "Keranjang Masih Kosong",
                        subtitle = "Tambahkan item parfum refill, bibit murni, botol, tas parfum, atau aksesori dari katalog aktif.",
                        testTag = "t07_cart_empty_state"
                    )
                }
                else -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        state.cartLines.forEach { line ->
                            val recipeName = line.recipeId?.let { id ->
                                state.activeRecipes.firstOrNull { it.id == id }?.recipeName
                            }
                            CartLineCard(
                                line = line,
                                recipeName = recipeName,
                                isWashConfigActive = state.isMethanolWashAvailable,
                                isMutating = state.isMutatingCart,
                                onUpdateQuantity = onUpdateQuantity,
                                onToggleWash = onToggleWash,
                                onRemoveLine = onRemoveLine
                            )
                        }
                    }

                    if (onSelectDiscountPolicy != null) {
                        CartDiscountSelectionCard(
                            eligibleDiscounts = eligibleDiscounts,
                            selectedPolicyId = selectedDiscountPolicyId,
                            errorMessage = discountErrorMessage,
                            isMutating = state.isMutatingCart,
                            onSelectPolicy = onSelectDiscountPolicy
                        )
                    }

                    // Ringkasan pembayaran pelanggan (tanpa volume metanol/HPP/biaya cuci)
                    val safeAppliedDiscount = appliedDiscountAmount.amount
                        .coerceAtLeast(0L)
                        .coerceAtMost(state.grandTotal.amount)
                    val finalPayable = Rupiah((state.grandTotal.amount - safeAppliedDiscount).coerceAtLeast(0L))

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("t07_cart_summary_card"),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Ringkasan Pelanggan",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Subtotal (${state.cartLines.size} baris)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = formatRupiahId(state.subtotal),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            if (safeAppliedDiscount > 0L && !appliedDiscountName.isNullOrBlank()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("t08_cart_summary_discount_row"),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Diskon ($appliedDiscountName)",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = posSuccessInkColor(),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "-${formatRupiahId(Rupiah(safeAppliedDiscount))}",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = posSuccessInkColor()
                                    )
                                }
                            }

                            if (state.hasAnyWashSelected) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("t07_cart_summary_wash_row"),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = CUSTOMER_LABEL_FREE_METHANOL_WASH,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = posSuccessInkColor()
                                    )
                                    Text(
                                        text = "Gratis",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = posSuccessInkColor()
                                    )
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Total Bayar",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = formatRupiahId(finalPayable),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.testTag("t07_cart_grand_total")
                                )
                            }

                            Spacer(modifier = Modifier.height(4.dp))
                            if (onOpenCheckout != null) {
                                Button(
                                    onClick = onOpenCheckout,
                                    enabled = !state.isLoading &&
                                        !state.isMutatingCart &&
                                        state.cartId != null &&
                                        openCheckoutAttempt == null,
                                    colors = posPrimaryButtonColors(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("t09_open_checkout_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ShoppingCart,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Lanjut ke Pembayaran")
                                }
                            } else {
                                OutlinedButton(
                                    onClick = {},
                                    enabled = false,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("t07_cart_checkout_disabled_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ShoppingCart,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Checkout")
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (state.showAddItemDialog) {
        AddCartItemDialog(
            options = state.catalogOptions,
            activeRecipes = state.activeRecipes,
            cartLines = state.cartLines,
            banner = state.banner,
            isWashAvailable = state.isMethanolWashAvailable,
            isSubmitting = state.isMutatingCart,
            addItemSuccessCount = state.addItemSuccessCount,
            onDismissBanner = onDismissBanner,
            onDismiss = onCloseAddItem,
            onConfirm = onAddCatalogItem,
            onConfirmRefillWithRecipe = onAddRefillWithRecipe
        )
    }
}

@Composable
private fun CartLineCard(
    line: CartLineDisplayUi,
    recipeName: String?,
    isWashConfigActive: Boolean,
    isMutating: Boolean,
    onUpdateQuantity: (String, Int) -> Unit,
    onToggleWash: (String, Boolean) -> Unit,
    onRemoveLine: (String) -> Unit
) {
    val canEnableWash = line.supportsMethanolWash && (isWashConfigActive || line.isWashSelected)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("t07_cart_line_${line.id}"),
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
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = line.productName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val metaLabel = buildString {
                        append(saleItemTypeLabel(line.itemType))
                        if (line.itemType == SaleItemType.REFILL) {
                            append(" • 1 botol")
                            val cap = line.containerCapacityMl
                            val fill = line.actualFillMl
                            if (cap != null && cap > 0 && fill != null && fill > 0) {
                                append(" (Botol $cap ml • Isi $fill ml)")
                            } else if (fill != null && fill > 0) {
                                append(" ($fill ml)")
                            }
                            if (line.recipeId != null) {
                                append(" • ${recipeName ?: "Resep"}")
                            } else {
                                append(" • Bibit Murni 100%")
                            }
                        } else {
                            append(" • ${formatRupiahId(line.unitPrice)}/${line.unitType.name.lowercase()}")
                        }
                    }
                    Text(
                        text = metaLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { onRemoveLine(line.id) },
                    enabled = !isMutating,
                    modifier = Modifier.testTag("t07_cart_remove_${line.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Hapus item dari keranjang",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (line.itemType == SaleItemType.REFILL) {
                    Text(
                        text = "Qty: 1 botol (tetap)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        OutlinedButton(
                            onClick = { if (line.quantity > 1) onUpdateQuantity(line.id, line.quantity - 1) },
                            enabled = !isMutating && line.quantity > 1,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t07_cart_qty_minus_${line.id}")
                        ) {
                            Text("−")
                        }
                        Text(
                            text = "${line.quantity}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier
                                .padding(horizontal = 8.dp)
                                .testTag("t07_cart_qty_value_${line.id}")
                        )
                        OutlinedButton(
                            onClick = { onUpdateQuantity(line.id, line.quantity + 1) },
                            enabled = !isMutating,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("t07_cart_qty_plus_${line.id}")
                        ) {
                            Text("+")
                        }
                    }
                }

                Text(
                    text = formatRupiahId(line.subtotal),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (line.supportsMethanolWash) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (line.isWashSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = CUSTOMER_LABEL_FREE_METHANOL_WASH,
                                    tint = posSuccessInkColor(),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = CUSTOMER_LABEL_FREE_METHANOL_WASH,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = if (line.isWashSelected) posSuccessInkColor() else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        val hintText = when {
                            line.isWashSelected && line.itemType == SaleItemType.BOTTLE ->
                                "Berlaku untuk ${line.quantity} botol pada baris ini."
                            line.isWashSelected ->
                                "Dipilih untuk 1 botol refill pada baris ini."
                            !isWashConfigActive ->
                                "Layanan sedang nonaktif."
                            else ->
                                "Opsional • tanpa tambahan biaya."
                        }
                        Text(
                            text = hintText,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = line.isWashSelected,
                        onCheckedChange = { checked -> onToggleWash(line.id, checked) },
                        enabled = !isMutating && canEnableWash,
                        modifier = Modifier.testTag("t07_cart_wash_toggle_${line.id}")
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddCartItemDialog(
    options: List<CartCatalogOption>,
    activeRecipes: List<RefillRecipeRecord>,
    cartLines: List<CartLineDisplayUi>,
    banner: T07Banner?,
    isWashAvailable: Boolean,
    isSubmitting: Boolean,
    addItemSuccessCount: Int,
    onDismissBanner: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (CartCatalogOption, SaleItemType, Int, Int?, Boolean) -> Unit,
    onConfirmRefillWithRecipe: ((CartCatalogOption, Int, Int, RecipeId?, Boolean) -> Unit)? = null
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedTypeFilter by remember { mutableStateOf<ProductType?>(null) }
    var selectedGenderFilter by remember { mutableStateOf<String?>(null) }
    var selectedFamilyFilter by remember { mutableStateOf<String?>(null) }
    var sortOption by remember { mutableStateOf(CatalogSortOption.DEFAULT) }
    var showFilterSheet by remember { mutableStateOf(false) }

    var selectedProductId by remember { mutableStateOf<ProductId?>(null) }
    val selectedOption = remember(options, selectedProductId) {
        selectedProductId?.let { id -> options.firstOrNull { it.productId == id } }
    }
    var selectedType by remember(selectedProductId) {
        mutableStateOf(selectedOption?.allowedSaleItemTypes?.firstOrNull())
    }
    if (selectedOption != null && (selectedType == null || selectedType !in selectedOption.allowedSaleItemTypes)) {
        selectedType = selectedOption.allowedSaleItemTypes.firstOrNull()
    }
    var qtyRaw by remember { mutableStateOf("1") }
    var capacityMlRaw by remember { mutableStateOf("30") }
    var fillMlRaw by remember { mutableStateOf("30") }
    var selectedRecipeId by remember { mutableStateOf<RecipeId?>(null) }
    var washSelected by remember { mutableStateOf(false) }
    var lastHandledSuccessCount by remember { mutableStateOf(addItemSuccessCount) }

    LaunchedEffect(addItemSuccessCount) {
        if (addItemSuccessCount > lastHandledSuccessCount) {
            lastHandledSuccessCount = addItemSuccessCount
            selectedProductId = null
            selectedType = null
            qtyRaw = "1"
            capacityMlRaw = "30"
            fillMlRaw = "30"
            selectedRecipeId = null
            washSelected = false
            searchQuery = ""
        }
    }

    val cartQtyByProductId = remember(cartLines) {
        cartLines.groupBy { it.productId }.mapValues { (_, lines) ->
            lines.sumOf { line -> if (line.itemType == SaleItemType.REFILL) 1 else line.quantity }
        }
    }

    val activeFilterCount = listOfNotNull(
        selectedTypeFilter,
        selectedGenderFilter,
        selectedFamilyFilter,
        sortOption.takeIf { it != CatalogSortOption.DEFAULT }
    ).size

    val matchedOptions = remember(
        options,
        searchQuery,
        selectedTypeFilter,
        selectedGenderFilter,
        selectedFamilyFilter,
        sortOption
    ) {
        if (searchQuery.isBlank()) {
            emptyList()
        } else {
            filterAndSortCartOptions(
                options = options,
                searchQuery = searchQuery,
                selectedType = selectedTypeFilter,
                selectedGender = selectedGenderFilter,
                selectedFamily = selectedFamilyFilter,
                sortOption = sortOption
            )
        }
    }

    val supportsWash = selectedType == SaleItemType.REFILL || selectedType == SaleItemType.BOTTLE
    if (!supportsWash && washSelected) {
        washSelected = false
    }

    val opt = selectedOption
    val type = selectedType
    val qty = qtyRaw.toIntOrNull() ?: 0
    val capacityMl = capacityMlRaw.toIntOrNull() ?: 0
    val fillMl = fillMlRaw.toIntOrNull() ?: 0
    val selectedRecipe = remember(activeRecipes, selectedRecipeId) {
        selectedRecipeId?.let { rid -> activeRecipes.firstOrNull { it.id == rid } }
    }
    if (selectedRecipeId != null && selectedRecipe == null) {
        selectedRecipeId = null
    }
    val volumeErrorMessage = if (type == SaleItemType.REFILL) {
        when {
            capacityMl <= 0 -> "Kapasitas botol wajib lebih dari 0 ml."
            fillMl <= 0 -> "Isi aktual wajib lebih dari 0 ml."
            fillMl > capacityMl -> "Isi aktual ($fillMl ml) tidak boleh melebihi kapasitas botol ($capacityMl ml)."
            else -> null
        }
    } else {
        null
    }
    val isFormValid = opt != null && type != null && if (type == SaleItemType.REFILL) {
        capacityMl > 0 && fillMl > 0 && fillMl <= capacityMl
    } else {
        qty > 0
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 580.dp)
                .imePadding()
                .navigationBarsPadding()
                .testTag("t07_add_item_dialog"),
            shape = MaterialTheme.shapes.large,
            color = posElevatedSurfaceColor()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tambah Item ke Keranjang",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (cartLines.isNotEmpty()) {
                                Text(
                                    text = "${cartLines.size} baris item sudah berada di keranjang",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = posSuccessInkColor(),
                                    modifier = Modifier.testTag("t07_add_dialog_cart_count")
                                )
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Tutup dialog tambah item"
                            )
                        }
                    }

                    if (banner != null) {
                        val accent = when (banner.severity) {
                            MessageSeverity.SUCCESS -> PosSuccess
                            MessageSeverity.ERROR -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.primary
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("t07_add_dialog_banner"),
                            shape = MaterialTheme.shapes.medium,
                            color = accent.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = banner.message,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = onDismissBanner) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Tutup notifikasi dialog"
                                    )
                                }
                            }
                        }
                    }

                    if (options.isEmpty()) {
                        Text(
                            text = "Belum ada produk katalog aktif yang memiliki harga jual. Atur harga jual terlebih dahulu di menu Katalog.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        UnifiedSearchFilterRow(
                            searchQuery = searchQuery,
                            onSearchQueryChange = { searchQuery = it },
                            activeFilterCount = activeFilterCount,
                            onOpenFilterSheet = { showFilterSheet = true },
                            searchInputTag = "t07_add_search_input",
                            searchClearTag = "t07_add_search_clear",
                            filterButtonTag = "t07_add_filter_button",
                            placeholder = "Cari parfum, brand, aroma…"
                        )

                        if (searchQuery.isBlank() && selectedOption == null) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("t07_add_search_prompt"),
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = "Cari Parfum Terlebih Dahulu",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Ketik nama parfum, brand, nama lokal, atau aroma untuk menampilkan pilihan dari katalog toko (termasuk parfum lokal).",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (activeFilterCount > 0) {
                                            Text(
                                                text = "$activeFilterCount filter aktif siap menyaring hasil pencarian.",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        } else if (matchedOptions.isEmpty()) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("t07_add_search_empty"),
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Parfum Tidak Ditemukan",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (activeFilterCount > 0) {
                                            "Tidak ada item katalog toko yang cocok dengan \"${searchQuery.trim()}\" dan filter aktif."
                                        } else {
                                            "Tidak ada item katalog toko yang cocok dengan \"${searchQuery.trim()}\"."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (activeFilterCount > 0) {
                                        TextButton(
                                            onClick = {
                                                selectedTypeFilter = null
                                                selectedGenderFilter = null
                                                selectedFamilyFilter = null
                                                sortOption = CatalogSortOption.DEFAULT
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("t07_add_inline_reset_filter")
                                        ) {
                                            Text("Reset Filter")
                                        }
                                    }
                                }
                            }
                        } else {
                            val visibleOptions = matchedOptions.take(30)
                            Text(
                                text = if (matchedOptions.size > visibleOptions.size) {
                                    "Hasil Pencarian (${visibleOptions.size} teratas dari ${matchedOptions.size})"
                                } else {
                                    "Hasil Pencarian (${matchedOptions.size})"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.testTag("t07_add_results_count")
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 220.dp)
                                    .verticalScroll(rememberScrollState())
                                    .testTag("t07_add_results_list"),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                visibleOptions.forEach { itemOption ->
                                    val isSelected = selectedProductId == itemOption.productId
                                    val inCartCount = cartQtyByProductId[itemOption.productId] ?: 0
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("t07_add_option_${itemOption.productId.value}"),
                                        shape = MaterialTheme.shapes.medium,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        },
                                        border = BorderStroke(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                        ),
                                        onClick = {
                                            selectedProductId = itemOption.productId
                                            selectedType = itemOption.allowedSaleItemTypes.firstOrNull()
                                            capacityMlRaw = "30"
                                            fillMlRaw = "30"
                                            selectedRecipeId = null
                                            washSelected = false
                                            searchQuery = ""
                                        }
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
                                                    text = itemOption.productName,
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (!itemOption.localDisplayName.isNullOrBlank() &&
                                                    !itemOption.localDisplayName.equals(itemOption.productName, ignoreCase = true)
                                                ) {
                                                    Text(
                                                        text = "Nama lokal: ${itemOption.localDisplayName}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Text(
                                                    text = listOfNotNull(
                                                        productTypeLabel(itemOption.productType),
                                                        itemOption.brand?.takeIf { it.isNotBlank() },
                                                        itemOption.gender?.takeIf { it.isNotBlank() }
                                                    ).joinToString(" • "),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (inCartCount > 0) {
                                                    Text(
                                                        text = "Di keranjang: $inCartCount",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                        color = posSuccessInkColor(),
                                                        modifier = Modifier.testTag("t07_add_option_cart_badge_${itemOption.productId.value}")
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = formatRupiahId(itemOption.sellPrice),
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        selectedOption?.let { activeOption ->
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("t07_add_selected_summary"),
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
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
                                            text = "Dipilih: ${activeOption.productName}",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val selectedMeta = listOfNotNull(
                                            productTypeLabel(activeOption.productType),
                                            activeOption.brand?.takeIf { it.isNotBlank() },
                                            activeOption.gender?.takeIf { it.isNotBlank() }
                                        ).joinToString(" • ")
                                        if (selectedMeta.isNotBlank()) {
                                            Text(
                                                text = selectedMeta,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        val activeInCart = cartQtyByProductId[activeOption.productId] ?: 0
                                        if (activeInCart > 0) {
                                            Text(
                                                text = "Di keranjang: $activeInCart",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = posSuccessInkColor()
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = formatRupiahId(activeOption.sellPrice),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            val allowedTypes = activeOption.allowedSaleItemTypes
                            if (allowedTypes.size > 1) {
                                Text(
                                    text = "Jenis Penjualan",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    allowedTypes.forEach { itemType ->
                                        FilterChip(
                                            selected = selectedType == itemType,
                                            onClick = {
                                                selectedType = itemType
                                                washSelected = false
                                            },
                                            label = { Text(saleItemTypeLabel(itemType)) }
                                        )
                                    }
                                }
                            }

                            if (selectedType == SaleItemType.REFILL) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedTextField(
                                        value = capacityMlRaw,
                                        onValueChange = { capacityMlRaw = it.filter(Char::isDigit).take(4) },
                                        label = { Text("Kapasitas botol (ml)") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        colors = posOutlinedTextFieldColors(),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("t07_add_capacity_ml_input")
                                    )
                                    OutlinedTextField(
                                        value = fillMlRaw,
                                        onValueChange = { fillMlRaw = it.filter(Char::isDigit).take(4) },
                                        label = { Text("Isi aktual (ml)") },
                                        singleLine = true,
                                        isError = fillMl > capacityMl && capacityMl > 0,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        colors = posOutlinedTextFieldColors(),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("t07_add_actual_fill_ml_input")
                                    )
                                }

                                if (volumeErrorMessage != null) {
                                    Text(
                                        text = volumeErrorMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.testTag("t07_add_volume_error")
                                    )
                                } else {
                                    Text(
                                        text = "1 baris REFILL mewakili 1 botol • batas bahan dihitung otomatis dari isi aktual.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Text(
                                    text = "Pilih Resep Racikan",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FilterChip(
                                        selected = selectedRecipeId == null,
                                        onClick = { selectedRecipeId = null },
                                        label = { Text("Bibit Murni (100%)") },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("t07_add_recipe_pure")
                                    )
                                    activeRecipes.forEach { recipe ->
                                        FilterChip(
                                            selected = selectedRecipeId == recipe.id,
                                            onClick = { selectedRecipeId = recipe.id },
                                            label = { Text("${recipe.recipeName} (v${recipe.versionNumber})") },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("t07_add_recipe_${recipe.id.value}")
                                        )
                                    }
                                }

                                if (volumeErrorMessage == null && fillMl > 0 && opt != null) {
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("t07_add_auto_breakdown_card"),
                                        shape = MaterialTheme.shapes.medium,
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "Kebutuhan Bahan Otomatis",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            if (selectedRecipe == null) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = "Bibit (${opt.productName}) • 100%",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    Text(
                                                        text = "$fillMl ml",
                                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            } else {
                                                when (val allocResult = RecipeVolumeAllocator.allocate(
                                                    containerCapacityMl = capacityMl,
                                                    actualFillMl = fillMl,
                                                    components = selectedRecipe.components
                                                )) {
                                                    is DomainResult.Success -> {
                                                        allocResult.data.forEach { comp ->
                                                            val displayName = if (comp.inventoryCategory == InventoryCategory.SEED) {
                                                                "Bibit (${opt.productName})"
                                                            } else {
                                                                comp.componentName
                                                            }
                                                            Row(
                                                                modifier = Modifier.fillMaxWidth(),
                                                                horizontalArrangement = Arrangement.SpaceBetween
                                                            ) {
                                                                Text(
                                                                    text = "$displayName • ${comp.percentage.value}%",
                                                                    style = MaterialTheme.typography.bodySmall,
                                                                    color = MaterialTheme.colorScheme.onSurface
                                                                )
                                                                Text(
                                                                    text = "${comp.quantityMl.value} ml",
                                                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                                                    color = MaterialTheme.colorScheme.primary
                                                                )
                                                            }
                                                        }
                                                    }
                                                    is DomainResult.Failure -> {
                                                        Text(
                                                            text = allocResult.safeMessage,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.error
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = "Dihitung otomatis dari isi aktual ($fillMl ml) dengan pembulatan presisi.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            } else if (selectedType != null) {
                                OutlinedTextField(
                                    value = qtyRaw,
                                    onValueChange = { qtyRaw = it.filter(Char::isDigit).take(4) },
                                    label = { Text("Jumlah (${selectedType?.name?.lowercase()})") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    colors = posOutlinedTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            if (supportsWash) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = CUSTOMER_LABEL_FREE_METHANOL_WASH,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                                        )
                                        Text(
                                            text = if (isWashAvailable) "Default nonaktif • gratis" else "Sedang dinonaktifkan pemilik toko",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Checkbox(
                                        checked = washSelected,
                                        onCheckedChange = { washSelected = it },
                                        enabled = isWashAvailable,
                                        modifier = Modifier.testTag("t07_add_dialog_wash_checkbox")
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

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
                            .testTag("t07_add_dialog_close")
                    ) {
                        Text(if (cartLines.isNotEmpty()) "Selesai" else "Tutup")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (!isSubmitting && opt != null && type != null) {
                                val washFlag = supportsWash && isWashAvailable && washSelected
                                if (type == SaleItemType.REFILL && onConfirmRefillWithRecipe != null) {
                                    onConfirmRefillWithRecipe(
                                        opt,
                                        capacityMl,
                                        fillMl,
                                        selectedRecipeId,
                                        washFlag
                                    )
                                } else {
                                    onConfirm(
                                        opt,
                                        type,
                                        if (type == SaleItemType.REFILL) 1 else qty,
                                        if (type == SaleItemType.REFILL) fillMl else null,
                                        washFlag
                                    )
                                }
                            }
                        },
                        enabled = isFormValid && !isSubmitting,
                        colors = posPrimaryButtonColors(),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("t07_add_dialog_confirm")
                    ) {
                        Text(if (isSubmitting) "Menambahkan..." else "Tambah")
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        OrderCatalogFilterBottomSheet(
            options = options,
            searchQuery = searchQuery,
            selectedType = selectedTypeFilter,
            selectedGender = selectedGenderFilter,
            selectedFamily = selectedFamilyFilter,
            sortOption = sortOption,
            onApplyFilters = { typeFilter, gender, family, sort ->
                selectedTypeFilter = typeFilter
                selectedGenderFilter = gender
                selectedFamilyFilter = family
                sortOption = sort
            },
            onResetAllFilters = {
                selectedTypeFilter = null
                selectedGenderFilter = null
                selectedFamilyFilter = null
                sortOption = CatalogSortOption.DEFAULT
            },
            onDismiss = { showFilterSheet = false }
        )
    }
}

@Composable
internal fun T07BannerCard(
    banner: T07Banner,
    onDismiss: () -> Unit
) {
    val accent = when (banner.severity) {
        MessageSeverity.SUCCESS -> PosSuccess
        MessageSeverity.ERROR -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("t07_banner"),
        shape = MaterialTheme.shapes.medium,
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = banner.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Tutup pesan"
                )
            }
        }
    }
}

private fun saleItemTypeLabel(type: SaleItemType): String = when (type) {
    SaleItemType.REFILL -> "Refill"
    SaleItemType.PURE_SEED -> "Bibit Murni"
    SaleItemType.BOTTLE -> "Botol"
    SaleItemType.PERFUME_BAG -> "Tas Parfum"
    SaleItemType.ACCESSORY -> "Aksesori"
}

@Composable
private fun CartDiscountSelectionCard(
    eligibleDiscounts: List<EligibleDiscountOptionUi>,
    selectedPolicyId: String?,
    errorMessage: String?,
    isMutating: Boolean,
    onSelectPolicy: (String?) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("t08_cart_discount_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Diskon Dasar",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Pilih maksimal satu aturan diskon yang memenuhi syarat keranjang saat ini.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("t08_cart_discount_error")
                )
            }

            if (eligibleDiscounts.isEmpty()) {
                Text(
                    text = "Belum ada aturan diskon aktif yang memenuhi syarat keranjang ini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("t08_cart_discount_empty")
                )
            } else {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = if (selectedPolicyId == null) 1.5.dp else 1.dp,
                        color = if (selectedPolicyId == null) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    ),
                    onClick = { if (!isMutating) onSelectPolicy(null) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("t08_cart_discount_none")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedPolicyId == null,
                            onClick = { if (!isMutating) onSelectPolicy(null) },
                            enabled = !isMutating
                        )
                        Text(
                            text = "Tanpa diskon",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                eligibleDiscounts.forEach { option ->
                    val isSelected = selectedPolicyId == option.policyId
                    val rateLabel = when (option.discountType) {
                        DiscountType.FIXED -> formatRupiahId(Rupiah(option.value))
                        DiscountType.PERCENTAGE -> "${option.value}%"
                    }
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                        onClick = { if (!isMutating) onSelectPolicy(option.policyId) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("t08_cart_discount_option_${option.policyId}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { if (!isMutating) onSelectPolicy(option.policyId) },
                                    enabled = !isMutating
                                )
                                Column {
                                    Text(
                                        text = option.policyName,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Potongan $rateLabel pada item sasaran",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "-${formatRupiahId(option.calculatedDiscount)}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = posSuccessInkColor()
                            )
                        }
                    }
                }
            }
        }
    }
}

