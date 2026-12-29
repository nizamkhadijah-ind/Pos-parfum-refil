package com.sumberbarokah.posparfumrefill.presentation.t04

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sumberbarokah.posparfumrefill.R
import com.sumberbarokah.posparfumrefill.presentation.theme.posBrandAccentColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posBrandIdentityColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posElevatedSurfaceColor
import com.sumberbarokah.posparfumrefill.presentation.theme.posOutlinedTextFieldColors
import com.sumberbarokah.posparfumrefill.presentation.theme.posSuccessInkColor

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
    val fieldColors = onboardingTextFieldColors()
    val focusManager = LocalFocusManager.current
    val nextAction = remember(focusManager) {
        KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) })
    }
    val doneAction = remember(focusManager) {
        KeyboardActions(onDone = { focusManager.clearFocus() })
    }

    OnboardingFocusedScaffold(
        modifier = modifier.testTag("onboarding_screen"),
        bottomAction = {
            T04PrimaryButton(
                text = "Lanjutkan",
                onClick = onSubmit,
                isLoading = state.isSubmitting,
                icon = Icons.AutoMirrored.Rounded.ArrowForward,
                testTag = "onboarding_submit_button"
            )
        }
    ) { imeBottomPx ->
        OnboardingCompactHeader(
            currentStep = 1,
            totalSteps = 2,
            stepTopic = "Data Toko",
            title = "Buat Toko",
            subtitle = "Lengkapi informasi dasar toko Anda untuk mulai menggunakan kasir parfum refill."
        )

        if (state.banner != null) {
            T04FeedbackBannerView(banner = state.banner, onDismiss = onDismissBanner)
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Informasi Toko",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )

            OutlinedTextField(
                value = form.storeName,
                onValueChange = onStoreNameChange,
                label = { Text("Nama Toko *") },
                placeholder = { Text("Contoh: Aroma Mandiri Parfum") },
                singleLine = true,
                isError = form.fieldErrors.containsKey("store_name"),
                supportingText = form.fieldErrors["store_name"]?.let { msg -> { Text(msg) } },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = nextAction,
                shape = MaterialTheme.shapes.small,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .bringFieldIntoViewOnFocus(imeBottomPx)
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
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = nextAction,
                shape = MaterialTheme.shapes.small,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .bringFieldIntoViewOnFocus(imeBottomPx)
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
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Phone,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = nextAction,
                shape = MaterialTheme.shapes.small,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .bringFieldIntoViewOnFocus(imeBottomPx)
                    .testTag("onboarding_whatsapp_input")
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Informasi Struk (Opsional)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Alamat, nama pada struk, nomor telepon, dan WhatsApp toko",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedTextField(
                value = form.storeAddress,
                onValueChange = onStoreAddressChange,
                label = { Text("Alamat Toko") },
                placeholder = { Text("Alamat yang tampil pada struk") },
                minLines = 2,
                maxLines = 3,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences
                ),
                shape = MaterialTheme.shapes.small,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .bringFieldIntoViewOnFocus(imeBottomPx)
                    .testTag("onboarding_address_input")
            )

            OutlinedTextField(
                value = form.receiptStoreName,
                onValueChange = onReceiptStoreNameChange,
                label = { Text("Nama pada Struk") },
                placeholder = { Text("Kosongkan jika sama dengan nama toko") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = nextAction,
                shape = MaterialTheme.shapes.small,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .bringFieldIntoViewOnFocus(imeBottomPx)
                    .testTag("onboarding_receipt_name_input")
            )

            OutlinedTextField(
                value = form.storePhone,
                onValueChange = onStorePhoneChange,
                label = { Text("Nomor Telepon Toko") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Phone,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = nextAction,
                shape = MaterialTheme.shapes.small,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .bringFieldIntoViewOnFocus(imeBottomPx)
                    .testTag("onboarding_store_phone_input")
            )

            OutlinedTextField(
                value = form.storeWhatsapp,
                onValueChange = onStoreWhatsappChange,
                label = { Text("WhatsApp Toko") },
                placeholder = { Text("Kosongkan jika sama dengan WhatsApp pemilik") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Phone,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = doneAction,
                shape = MaterialTheme.shapes.small,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .bringFieldIntoViewOnFocus(imeBottomPx)
                    .testTag("onboarding_store_whatsapp_input")
            )
        }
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
    val fieldColors = onboardingTextFieldColors()
    val focusManager = LocalFocusManager.current
    val nextAction = remember(focusManager) {
        KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) })
    }
    val doneAction = remember(focusManager) {
        KeyboardActions(onDone = { focusManager.clearFocus() })
    }
    var showPin by rememberSaveable { mutableStateOf(false) }
    var showConfirmPin by rememberSaveable { mutableStateOf(false) }

    OnboardingFocusedScaffold(
        modifier = modifier.testTag("owner_setup_screen"),
        bottomAction = {
            T04PrimaryButton(
                text = "Simpan Akun Pemilik",
                onClick = onSubmit,
                isLoading = state.isSubmitting,
                icon = Icons.Rounded.Lock,
                testTag = "owner_setup_submit_button"
            )
        }
    ) { imeBottomPx ->
        OnboardingCompactHeader(
            currentStep = 2,
            totalSteps = 2,
            stepTopic = "Akun Pemilik",
            title = stringResource(R.string.t04_owner_setup_title),
            subtitle = "Buat nama tampilan dan PIN pribadi untuk mengamankan akses pemilik toko."
        )

        if (tenant != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("owner_setup_registered_store_badge"),
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Toko terdaftar",
                        tint = posSuccessInkColor(),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Toko terdaftar: ${tenant.storeName}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (state.banner != null && !(tenant != null && state.banner.severity == MessageSeverity.SUCCESS)) {
            T04FeedbackBannerView(banner = state.banner, onDismiss = onDismissBanner)
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Akun & PIN Pemilik",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )

            OutlinedTextField(
                value = form.displayName,
                onValueChange = onDisplayNameChange,
                label = { Text("Nama Tampilan Pemilik *") },
                placeholder = { Text("Nama yang tampil saat masuk") },
                singleLine = true,
                isError = form.fieldErrors.containsKey("owner_display_name"),
                supportingText = form.fieldErrors["owner_display_name"]?.let { msg -> { Text(msg) } },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = nextAction,
                shape = MaterialTheme.shapes.small,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .bringFieldIntoViewOnFocus(imeBottomPx)
                    .testTag("owner_name_input")
            )

            OutlinedTextField(
                value = form.pin,
                onValueChange = onPinChange,
                label = { Text("PIN Pemilik (min. 6 digit) *") },
                placeholder = { Text("Minimal 6 digit angka") },
                singleLine = true,
                visualTransformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(
                        onClick = { showPin = !showPin },
                        modifier = Modifier.testTag("owner_pin_visibility_toggle")
                    ) {
                        Icon(
                            painter = painterResource(
                                id = if (showPin) R.drawable.ic_visibility_off else R.drawable.ic_visibility
                            ),
                            contentDescription = if (showPin) "Sembunyikan PIN" else "Tampilkan PIN",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                },
                isError = form.fieldErrors.containsKey("pin"),
                supportingText = {
                    Text(
                        form.fieldErrors["pin"]
                            ?: "Gunakan minimal 6 digit angka. PIN dijaga aman untuk akses pemilik."
                    )
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.NumberPassword,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = nextAction,
                shape = MaterialTheme.shapes.small,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .bringFieldIntoViewOnFocus(imeBottomPx)
                    .testTag("owner_pin_input")
            )

            OutlinedTextField(
                value = form.confirmPin,
                onValueChange = onConfirmPinChange,
                label = { Text("Ulangi PIN Pemilik *") },
                placeholder = { Text("Masukkan ulang PIN yang sama") },
                singleLine = true,
                visualTransformation = if (showConfirmPin) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(
                        onClick = { showConfirmPin = !showConfirmPin },
                        modifier = Modifier.testTag("owner_confirm_pin_visibility_toggle")
                    ) {
                        Icon(
                            painter = painterResource(
                                id = if (showConfirmPin) R.drawable.ic_visibility_off else R.drawable.ic_visibility
                            ),
                            contentDescription = if (showConfirmPin) {
                                "Sembunyikan konfirmasi PIN"
                            } else {
                                "Tampilkan konfirmasi PIN"
                            },
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                },
                isError = form.fieldErrors.containsKey("confirm_pin"),
                supportingText = form.fieldErrors["confirm_pin"]?.let { msg -> { Text(msg) } },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.NumberPassword,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = doneAction,
                shape = MaterialTheme.shapes.small,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .bringFieldIntoViewOnFocus(imeBottomPx)
                    .testTag("owner_confirm_pin_input")
            )
        }
    }
}

@Composable
private fun OnboardingFocusedScaffold(
    bottomAction: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.(imeBottomPx: Int) -> Unit
) {
    val imeBottomPx = WindowInsets.ime.getBottom(LocalDensity.current)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
    ) {
        val useStickyBottomBar = maxHeight >= 460.dp

        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    content(imeBottomPx)
                    if (!useStickyBottomBar) {
                        Spacer(modifier = Modifier.height(4.dp))
                        bottomAction()
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            if (useStickyBottomBar) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = posElevatedSurfaceColor()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 560.dp)
                            ) {
                                bottomAction()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingCompactHeader(
    currentStep: Int,
    totalSteps: Int,
    stepTopic: String,
    title: String,
    subtitle: String
) {
    val progress = (currentStep.toFloat() / totalSteps.coerceAtLeast(1)).coerceIn(0f, 1f)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, posBrandIdentityColor()),
                color = posBrandIdentityColor()
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_emerald_1797781090080),
                    contentDescription = stringResource(R.string.bootstrap_icon_description),
                    modifier = Modifier
                        .size(34.dp)
                        .clip(MaterialTheme.shapes.small)
                )
            }
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Langkah $currentStep dari $totalSteps",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stepTopic,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape),
                color = posBrandAccentColor(),
                trackColor = MaterialTheme.colorScheme.outline
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun onboardingTextFieldColors(): TextFieldColors = posOutlinedTextFieldColors()

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.bringFieldIntoViewOnFocus(imeBottomPx: Int): Modifier {
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    var isFocused by remember { mutableStateOf(false) }

    LaunchedEffect(isFocused, imeBottomPx) {
        if (isFocused) {
            withFrameNanos { }
            bringIntoViewRequester.bringIntoView()
        }
    }

    return this
        .bringIntoViewRequester(bringIntoViewRequester)
        .onFocusChanged { focusState ->
            isFocused = focusState.isFocused
        }
}
