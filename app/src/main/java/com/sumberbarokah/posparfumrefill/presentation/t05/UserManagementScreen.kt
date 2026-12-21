package com.sumberbarokah.posparfumrefill.presentation.t05

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.domain.user.CashierPermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.user.ManagedCashierRecord
import com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity
import com.sumberbarokah.posparfumrefill.presentation.theme.PosError
import com.sumberbarokah.posparfumrefill.presentation.theme.posBrandAccentColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posElevatedSurfaceColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posErrorInkColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posInfoBorderColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posInfoSoftContainerColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posOutlinedTextFieldColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posPrimaryButtonColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posSuccessInkColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UserManagementScreen(
    state: UserManagementUiState,
    isWide: Boolean,
    onOpenCreate: () -> Unit,
    onOpenRename: (ManagedCashierRecord) -> Unit,
    onOpenPermissions: (ManagedCashierRecord) -> Unit,
    onOpenResetPin: (ManagedCashierRecord) -> Unit,
    onOpenToggleActive: (ManagedCashierRecord) -> Unit,
    onRefresh: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("user_mgmt_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = if (isWide) 880.dp else 600.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (state.banner != null) {
                T05BannerView(banner = state.banner, onDismiss = onDismissBanner)
            }

            // Summary and primary action card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Akun Kasir Toko",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val activeCount = state.cashiers.count { it.user.isActive }
                            Text(
                                text = "${state.cashiers.size} akun terdaftar • $activeCount aktif",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = onOpenCreate,
                            enabled = !state.isSubmitting,
                            colors = posPrimaryButtonColors(),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("user_mgmt_add_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tambah Kasir")
                        }
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = posInfoSoftContainerColor(),
                        border = BorderStroke(1.dp, posInfoBorderColor())
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = posBrandAccentColor(),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Setiap kasir wajib memiliki PIN individual minimal 6 digit yang disimpan terenkripsi. Akun pemilik (OWNER) dilindungi dan tidak dapat dinonaktifkan di sini.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            when {
                state.isLoading && state.cashiers.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                state.cashiers.isEmpty() -> {
                    T05EmptyStateCard(
                        title = "Belum Ada Akun Kasir",
                        subtitle = "Tambahkan akun kasir individual dengan PIN masing-masing agar setiap aktivitas operasional tercatat atas nama pelaku yang jelas.",
                        testTag = "user_mgmt_empty_state",
                        action = {
                            Button(
                                onClick = onOpenCreate,
                                colors = posPrimaryButtonColors(),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("user_mgmt_empty_add_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Tambah Kasir Pertama")
                            }
                        }
                    )
                }

                else -> {
                    T05SectionGroup(
                        title = "Daftar Akun Kasir",
                        subtitle = "Histori transaksi dan log audit tetap terjaga walau akun dinonaktifkan."
                    ) {
                        state.cashiers.forEach { record ->
                            CashierAccountCard(
                                record = record,
                                isSubmitting = state.isSubmitting,
                                onRename = { onOpenRename(record) },
                                onEditPermissions = { onOpenPermissions(record) },
                                onResetPin = { onOpenResetPin(record) },
                                onToggleActive = { onOpenToggleActive(record) }
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onRefresh,
                    enabled = !state.isLoading,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("user_mgmt_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Muat Ulang")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CashierAccountCard(
    record: ManagedCashierRecord,
    isSubmitting: Boolean,
    onRename: () -> Unit,
    onEditPermissions: () -> Unit,
    onResetPin: () -> Unit,
    onToggleActive: () -> Unit
) {
    val isActive = record.user.isActive
    val isLocked = (record.lockedUntilEpochMillis ?: 0L) > System.currentTimeMillis()
    val errorInk = posErrorInkColor()
    val successInk = posSuccessInkColor()

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("user_mgmt_item_${record.user.id.value}"),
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(
                            if (isActive) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = if (isActive) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = record.user.displayName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "KASIR • ${record.allowedCount}/${record.totalGrantablePermissions} izin aktif",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                T05StatusChip(
                    text = if (isActive) "Aktif" else "Nonaktif",
                    severity = if (isActive) MessageSeverity.SUCCESS else MessageSeverity.ERROR
                )
            }

            if (isLocked) {
                T05StatusChip(
                    text = "Terkunci sementara karena PIN salah",
                    severity = MessageSeverity.WARNING
                )
            }

            T05SubtleDivider()

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onRename,
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("user_mgmt_rename_${record.user.id.value}")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ubah Nama")
                }

                OutlinedButton(
                    onClick = onEditPermissions,
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("user_mgmt_permissions_${record.user.id.value}")
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Hak Akses")
                }

                OutlinedButton(
                    onClick = onResetPin,
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("user_mgmt_reset_pin_${record.user.id.value}")
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reset PIN")
                }

                OutlinedButton(
                    onClick = onToggleActive,
                    enabled = !isSubmitting,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (isActive) errorInk else successInk
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (isActive) PosError.copy(alpha = 0.45f) else successInk.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("user_mgmt_toggle_active_${record.user.id.value}")
                ) {
                    Text(if (isActive) "Nonaktifkan" else "Aktifkan")
                }
            }
        }
    }
}

@Composable
internal fun UserManagementDialogsHost(
    viewModel: UserManagementViewModel,
    state: UserManagementUiState
) {
    if (!state.isOwner) return

    state.createDialog?.let { dialog ->
        AlertDialog(
            onDismissRequest = { if (!state.isSubmitting) viewModel.closeCreateDialog() },
            containerColor = posElevatedSurfaceColor(),
            title = { Text("Tambah Akun Kasir") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .imePadding(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Setiap kasir menggunakan nama dan PIN individual minimal 6 digit angka.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = dialog.displayName,
                        onValueChange = { value ->
                            viewModel.updateCreateDialog {
                                it.copy(displayName = value, fieldErrors = it.fieldErrors - "display_name")
                            }
                        },
                        label = { Text("Nama Tampilan Kasir") },
                        singleLine = true,
                        isError = dialog.fieldErrors.containsKey("display_name"),
                        supportingText = dialog.fieldErrors["display_name"]?.let { { Text(it) } },
                        colors = posOutlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("user_mgmt_create_name_input")
                    )
                    OutlinedTextField(
                        value = dialog.pin,
                        onValueChange = { value ->
                            val digitsOnly = value.filter { it.isDigit() }
                            viewModel.updateCreateDialog {
                                it.copy(pin = digitsOnly, fieldErrors = it.fieldErrors - "pin")
                            }
                        },
                        label = { Text("PIN Kasir (min. 6 digit)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        isError = dialog.fieldErrors.containsKey("pin"),
                        supportingText = dialog.fieldErrors["pin"]?.let { { Text(it) } },
                        colors = posOutlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("user_mgmt_create_pin_input")
                    )
                    OutlinedTextField(
                        value = dialog.confirmPin,
                        onValueChange = { value ->
                            val digitsOnly = value.filter { it.isDigit() }
                            viewModel.updateCreateDialog {
                                it.copy(confirmPin = digitsOnly, fieldErrors = it.fieldErrors - "confirm_pin")
                            }
                        },
                        label = { Text("Ulangi PIN Kasir") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        isError = dialog.fieldErrors.containsKey("confirm_pin"),
                        supportingText = dialog.fieldErrors["confirm_pin"]?.let { { Text(it) } },
                        colors = posOutlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("user_mgmt_create_confirm_pin_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = viewModel::submitCreateCashier,
                    enabled = !state.isSubmitting,
                    colors = posPrimaryButtonColors(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("user_mgmt_create_submit")
                ) {
                    Text(if (state.isSubmitting) "Menyimpan..." else "Buat Akun")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::closeCreateDialog,
                    enabled = !state.isSubmitting,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Batal")
                }
            }
        )
    }

    state.renameDialog?.let { dialog ->
        AlertDialog(
            onDismissRequest = { if (!state.isSubmitting) viewModel.closeRenameDialog() },
            containerColor = posElevatedSurfaceColor(),
            title = { Text("Ubah Nama Kasir") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Perubahan nama tampilan tidak mengubah ID pengguna maupun histori transaksi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = dialog.displayName,
                        onValueChange = viewModel::updateRenameText,
                        label = { Text("Nama Tampilan Baru") },
                        singleLine = true,
                        isError = dialog.fieldError != null,
                        supportingText = dialog.fieldError?.let { { Text(it) } },
                        colors = posOutlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("user_mgmt_rename_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = viewModel::submitRenameCashier,
                    enabled = !state.isSubmitting,
                    colors = posPrimaryButtonColors(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("user_mgmt_rename_submit")
                ) {
                    Text("Simpan Nama")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::closeRenameDialog,
                    enabled = !state.isSubmitting,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Batal")
                }
            }
        )
    }

    state.toggleActiveDialog?.let { dialog ->
        AlertDialog(
            onDismissRequest = { if (!state.isSubmitting) viewModel.closeToggleActiveDialog() },
            containerColor = posElevatedSurfaceColor(),
            title = {
                Text(if (dialog.targetActive) "Aktifkan Akun Kasir?" else "Nonaktifkan Akun Kasir?")
            },
            text = {
                Text(
                    text = if (dialog.targetActive) {
                        "Akun \"${dialog.displayName}\" akan dapat masuk dan menjalankan operasional sesuai hak aksesnya."
                    } else {
                        "Akun \"${dialog.displayName}\" tidak akan bisa masuk atau melakukan operasi baru. Seluruh histori transaksi, sesi kas, dan log audit tetap tersimpan."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = viewModel::confirmToggleCashierActive,
                    enabled = !state.isSubmitting,
                    colors = if (dialog.targetActive) {
                        posPrimaryButtonColors()
                    } else {
                        ButtonDefaults.buttonColors(
                            containerColor = PosError,
                            contentColor = MaterialTheme.colorScheme.onError
                        )
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("user_mgmt_toggle_confirm")
                ) {
                    Text(if (dialog.targetActive) "Aktifkan" else "Nonaktifkan")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::closeToggleActiveDialog,
                    enabled = !state.isSubmitting,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Batal")
                }
            }
        )
    }

    state.resetPinDialog?.let { dialog ->
        AlertDialog(
            onDismissRequest = { if (!state.isSubmitting) viewModel.closeResetPinDialog() },
            containerColor = posElevatedSurfaceColor(),
            title = { Text("Reset PIN Kasir") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .imePadding(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Verifikasi PIN pemilik untuk mereset PIN akun \"${dialog.displayName}\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = dialog.ownerPin,
                        onValueChange = { value ->
                            val digitsOnly = value.filter { it.isDigit() }
                            viewModel.updateResetPinDialog {
                                it.copy(ownerPin = digitsOnly, fieldErrors = it.fieldErrors - "owner_pin")
                            }
                        },
                        label = { Text("PIN Pemilik (Verifikasi)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        isError = dialog.fieldErrors.containsKey("owner_pin"),
                        supportingText = dialog.fieldErrors["owner_pin"]?.let { { Text(it) } },
                        colors = posOutlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("user_mgmt_reset_owner_pin_input")
                    )
                    OutlinedTextField(
                        value = dialog.newPin,
                        onValueChange = { value ->
                            val digitsOnly = value.filter { it.isDigit() }
                            viewModel.updateResetPinDialog {
                                it.copy(newPin = digitsOnly, fieldErrors = it.fieldErrors - "new_pin")
                            }
                        },
                        label = { Text("PIN Baru Kasir (min. 6 digit)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        isError = dialog.fieldErrors.containsKey("new_pin"),
                        supportingText = dialog.fieldErrors["new_pin"]?.let { { Text(it) } },
                        colors = posOutlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("user_mgmt_reset_new_pin_input")
                    )
                    OutlinedTextField(
                        value = dialog.confirmNewPin,
                        onValueChange = { value ->
                            val digitsOnly = value.filter { it.isDigit() }
                            viewModel.updateResetPinDialog {
                                it.copy(confirmNewPin = digitsOnly, fieldErrors = it.fieldErrors - "confirm_new_pin")
                            }
                        },
                        label = { Text("Ulangi PIN Baru Kasir") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        isError = dialog.fieldErrors.containsKey("confirm_new_pin"),
                        supportingText = dialog.fieldErrors["confirm_new_pin"]?.let { { Text(it) } },
                        colors = posOutlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("user_mgmt_reset_confirm_pin_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = viewModel::submitResetCashierPin,
                    enabled = !state.isSubmitting,
                    colors = posPrimaryButtonColors(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("user_mgmt_reset_submit")
                ) {
                    Text(if (state.isSubmitting) "Memproses..." else "Reset PIN")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::closeResetPinDialog,
                    enabled = !state.isSubmitting,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Batal")
                }
            }
        )
    }

    state.permissionsDialog?.let { dialog ->
        AlertDialog(
            onDismissRequest = { if (!state.isSubmitting) viewModel.closePermissionsDialog() },
            containerColor = posElevatedSurfaceColor(),
            title = { Text("Hak Akses • ${dialog.displayName}") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Izin ditolak secara default. Hanya izin operasional kasir yang dapat diatur; hak khusus pemilik (OWNER) tidak dapat diberikan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    CashierPermissionCatalog.OPTIONS.forEachIndexed { idx, option ->
                        val checked = dialog.selectedCodes.contains(option.code)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = option.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = checked,
                                onCheckedChange = { enabled ->
                                    viewModel.togglePermissionCode(option.code, enabled)
                                },
                                modifier = Modifier.testTag("user_mgmt_perm_switch_${option.code.lowercase()}")
                            )
                        }
                        if (idx < CashierPermissionCatalog.OPTIONS.lastIndex) {
                            T05SubtleDivider()
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = viewModel::submitPermissions,
                    enabled = !state.isSubmitting,
                    colors = posPrimaryButtonColors(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("user_mgmt_perm_submit")
                ) {
                    Text(if (state.isSubmitting) "Menyimpan..." else "Simpan Izin")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::closePermissionsDialog,
                    enabled = !state.isSubmitting,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Batal")
                }
            }
        )
    }
}
