package com.sumberbarokah.posparfumrefill.presentation.t05

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.domain.catalog.InventoryCategory
import com.sumberbarokah.posparfumrefill.domain.catalog.ProductType
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.pricing.PriceType
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.theme.PosError
import com.sumberbarokah.posparfumrefill.presentation.theme.PosSuccess
import com.sumberbarokah.posparfumrefill.presentation.theme.PosWarning
import java.text.NumberFormat
import java.util.Locale

private val ID_LOCALE: Locale = Locale.Builder().setLanguage("id").setRegion("ID").build()

internal fun formatRupiahId(rupiah: Rupiah): String {
    val formatter = NumberFormat.getIntegerInstance(ID_LOCALE)
    return "Rp ${formatter.format(rupiah.amount)}"
}

internal fun productTypeLabel(type: ProductType): String = when (type) {
    ProductType.FRAGRANCE -> "Parfum / Aroma"
    ProductType.SEED -> "Bibit Parfum"
    ProductType.BOTTLE -> "Botol"
    ProductType.PERFUME_BAG -> "Kantong Parfum"
    ProductType.ACCESSORY -> "Aksesori"
    ProductType.MATERIAL -> "Bahan Campuran"
}

internal fun inventoryCategoryLabel(category: InventoryCategory): String = when (category) {
    InventoryCategory.SEED -> "Bibit (ML)"
    InventoryCategory.ALCOHOL -> "Alkohol (ML)"
    InventoryCategory.DPG -> "DPG (ML)"
    InventoryCategory.FIXATIVE -> "Fixative (ML)"
    InventoryCategory.METANOL -> "Metanol (ML)"
    InventoryCategory.BOTTLE -> "Botol (PCS)"
    InventoryCategory.PERFUME_BAG -> "Kantong (PCS)"
    InventoryCategory.ACCESSORY -> "Aksesori (PCS)"
    InventoryCategory.OTHER -> "Lainnya"
}

internal fun priceTypeUnitSuffix(priceType: PriceType?): String = when (priceType) {
    PriceType.SEED_SELL_PER_ML,
    PriceType.MATERIAL_SELL_PER_ML -> "/ml"
    PriceType.UNIT_SELL -> "/pcs"
    null -> ""
}

@Composable
internal fun T05SectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (title != null) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            content()
        }
    }
}

@Composable
internal fun T05StatusChip(
    text: String,
    severity: MessageSeverity,
    modifier: Modifier = Modifier
) {
    val accent = when (severity) {
        MessageSeverity.INFO -> MaterialTheme.colorScheme.primary
        MessageSeverity.SUCCESS -> PosSuccess
        MessageSeverity.WARNING -> PosWarning
        MessageSeverity.ERROR -> PosError
    }
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = accent,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
internal fun T05BannerView(
    banner: T05Banner,
    onDismiss: () -> Unit
) {
    val accent = when (banner.severity) {
        MessageSeverity.INFO -> MaterialTheme.colorScheme.primary
        MessageSeverity.SUCCESS -> PosSuccess
        MessageSeverity.WARNING -> PosWarning
        MessageSeverity.ERROR -> PosError
    }
    val icon = when (banner.severity) {
        MessageSeverity.INFO -> Icons.Rounded.Info
        MessageSeverity.SUCCESS -> Icons.Rounded.CheckCircle
        MessageSeverity.WARNING -> Icons.Rounded.Warning
        MessageSeverity.ERROR -> Icons.Rounded.Warning
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("t05_banner"),
        shape = MaterialTheme.shapes.medium,
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = "Status informasi",
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = banner.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                banner.errorCode?.let { code ->
                    Text(
                        text = code.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = accent
                    )
                }
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("t05_banner_dismiss_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Tutup pemberitahuan",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
internal fun T05EmptyStateCard(
    title: String,
    subtitle: String,
    action: (@Composable () -> Unit)? = null,
    testTag: String = "t05_empty_state"
) {
    T05SectionCard(modifier = Modifier.testTag(testTag)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = "Informasi kosong",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (action != null) {
                Spacer(modifier = Modifier.height(4.dp))
                action()
            }
        }
    }
}
