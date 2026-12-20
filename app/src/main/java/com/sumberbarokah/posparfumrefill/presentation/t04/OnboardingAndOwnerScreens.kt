package com.sumberbarokah.posparfumrefill.presentation.t04

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.R

@Composable
internal fun OnboardingScreen(
    state: T04UiState,
    onStoreNameChange: (String) -> Unit,
    onOwnerNameChange: (String) -> Unit,
    onWhatsappChange: (String) -> Unit,
    onStoreAddressChange: (String) -> Unit,
    onStorePhoneChange: (String) -> Unit,
    onStoreWhatsappChange: (String) -> Unit,
    onReceiptStoreNameChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val form = state.onboardingForm
    T04AdaptiveContainer(
        modifier = modifier.testTag("onboarding_screen"),
        supportingPane = {
            T04BrandHeader(
                title = stringResource(R.string.t04_onboarding_title),
                subtitle = stringResource(R.string.t04_onboarding_subtitle)
            )
            T04StepIndicator(currentStep = 1)
            T04SectionCard(title = "Identitas Tenant") {
                Text(
                    text = "Tenant ID dibuat otomatis oleh sistem menggunakan UUID acak permanen setelah toko didaftarkan dan tidak dapat diubah.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                T04InfoRow(
                    label = "ID Perangkat Instalasi",
                    value = state.currentDeviceId?.value ?: "Menyiapkan..."
                )
            }
        }
    ) {
        if (state.banner != null) {
            T04FeedbackBannerView(banner = state.banner, onDismiss = onDismissBanner)
        }

        T04SectionCard(title = "Data Wajib Toko") {
            OutlinedTextField(
                value = form.storeName,
                onValueChange = onStoreNameChange,
                label = { Text("Nama Toko *") },
                placeholder = { Text("Contoh: Aroma Mandiri Parfum") },
                singleLine = true,
                isError = form.fieldErrors.containsKey("store_name"),
                supportingText = form.fieldErrors["store_name"]?.let { msg -> { Text(msg) } },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_store_name_input")
            )

            OutlinedTextField(
                value = form.ownerName,
                onValueChange = onOwnerNameChange,
                label = { Text("Nama Pemilik *") },
                placeholder = { Text("Nama lengkap pemilik toko") },
                singleLine = true,
                isError = form.fieldErrors.containsKey("owner_name"),
                supportingText = form.fieldErrors["owner_name"]?.let { msg -> { Text(msg) } },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_owner_name_input")
            )

            OutlinedTextField(
                value = form.whatsapp,
                onValueChange = onWhatsappChange,
                label = { Text("Nomor WhatsApp Pemilik *") },
                placeholder = { Text("+6281234567890") },
                singleLine = true,
                isError = form.fieldErrors.containsKey("whatsapp"),
                supportingText = {
                    Text(form.fieldErrors["whatsapp"] ?: "8–16 digit angka, boleh diawali +.")
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_whatsapp_input")
            )
        }

        T04SectionCard(title = "Profil Struk Toko (Opsional)") {
            OutlinedTextField(
                value = form.storeAddress,
                onValueChange = onStoreAddressChange,
                label = { Text("Alamat Toko") },
                placeholder = { Text("Alamat yang tampil pada struk") },
                minLines = 2,
                maxLines = 3,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_address_input")
            )

            OutlinedTextField(
                value = form.receiptStoreName,
                onValueChange = onReceiptStoreNameChange,
                label = { Text("Nama Tampilan pada Struk") },
                placeholder = { Text("Kosongkan jika sama dengan nama toko") },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_receipt_name_input")
            )

            OutlinedTextField(
                value = form.storePhone,
                onValueChange = onStorePhoneChange,
                label = { Text("Telepon Toko") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_store_phone_input")
            )

            OutlinedTextField(
                value = form.storeWhatsapp,
                onValueChange = onStoreWhatsappChange,
                label = { Text("WhatsApp Toko pada Struk") },
                placeholder = { Text("Kosongkan jika sama dengan WhatsApp pemilik") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_store_whatsapp_input")
            )
        }

        T04PrimaryButton(
            text = stringResource(R.string.t04_onboarding_submit),
            onClick = onSubmit,
            isLoading = state.isSubmitting,
            icon = Icons.Rounded.CheckCircle,
            testTag = "onboarding_submit_button"
        )

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
internal fun OwnerSetupScreen(
    state: T04UiState,
    onDisplayNameChange: (String) -> Unit,
    onPinChange: (String) -> Unit,
    onConfirmPinChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val form = state.ownerSetupForm
    val tenant = state.tenant

    T04AdaptiveContainer(
        modifier = modifier.testTag("owner_setup_screen"),
        supportingPane = {
            T04BrandHeader(
                title = stringResource(R.string.t04_owner_setup_title),
                subtitle = stringResource(R.string.t04_owner_setup_subtitle)
            )
            T04StepIndicator(currentStep = 2)
            if (tenant != null) {
                T04SectionCard(title = "Identitas Toko (Read-Only)") {
                    T04InfoRow(label = "Nama Toko", value = tenant.storeName)
                    T04InfoRow(label = "Kode Toko", value = tenant.tenantCode)
                    T04InfoRow(label = "Tenant ID (Permanen)", value = tenant.id.value)
                    T04StatusChip(
                        text = "Perangkat belum diaktifkan",
                        severity = MessageSeverity.WARNING
                    )
                }
            }
        }
    ) {
        if (state.banner != null) {
            T04FeedbackBannerView(banner = state.banner, onDismiss = onDismissBanner)
        }

        T04SectionCard(title = "Akun & PIN Pemilik (OWNER)") {
            Text(
                text = "Buat PIN pribadi minimal 6 digit angka. PIN disimpan sebagai hash PBKDF2-HMAC-SHA256 dengan salt acak dan tidak pernah disimpan dalam teks biasa.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = form.displayName,
                    onValueChange = onDisplayNameChange,
                    label = { Text("Nama Tampilan Pemilik *") },
                    singleLine = true,
                    isError = form.fieldErrors.containsKey("owner_display_name"),
                    supportingText = form.fieldErrors["owner_display_name"]?.let { msg -> { Text(msg) } },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("owner_name_input")
                )

                OutlinedTextField(
                    value = form.pin,
                    onValueChange = onPinChange,
                    label = { Text("PIN Pemilik (min. 6 digit) *") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    isError = form.fieldErrors.containsKey("pin"),
                    supportingText = form.fieldErrors["pin"]?.let { msg -> { Text(msg) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("owner_pin_input")
                )

                OutlinedTextField(
                    value = form.confirmPin,
                    onValueChange = onConfirmPinChange,
                    label = { Text("Ulangi PIN Pemilik *") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    isError = form.fieldErrors.containsKey("confirm_pin"),
                    supportingText = form.fieldErrors["confirm_pin"]?.let { msg -> { Text(msg) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("owner_confirm_pin_input")
                )
            }
        }

        T04PrimaryButton(
            text = stringResource(R.string.t04_owner_setup_submit),
            onClick = onSubmit,
            isLoading = state.isSubmitting,
            icon = Icons.Rounded.Lock,
            testTag = "owner_setup_submit_button"
        )

        Spacer(modifier = Modifier.height(12.dp))
    }
}
