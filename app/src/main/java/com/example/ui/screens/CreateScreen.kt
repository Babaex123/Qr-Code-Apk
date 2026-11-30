package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ViewWeek
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CodeFormat
import com.example.data.model.QrContentType
import com.example.data.model.WifiSecurity
import com.example.ui.components.QrPreviewCard
import com.example.ui.components.ReadabilityBanner
import com.example.ui.components.contentTypeIcon
import com.example.viewmodel.CreateMode
import com.example.viewmodel.GeneratorFormState

@Composable
fun CreateScreen(
    state: GeneratorFormState,
    onModeChange: (CreateMode) -> Unit,
    onSelectQrType: (QrContentType) -> Unit,
    onSelectBarcodeFormat: (CodeFormat) -> Unit,
    onUpdateForm: ((GeneratorFormState) -> GeneratorFormState) -> Unit,
    onGenerateExplicit: () -> Unit,
    onOpenStudio: () -> Unit,
    onSaveToVault: () -> Unit,
    onExportImage: () -> Unit,
    onShareImage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeFormat = if (state.mode == CreateMode.QR_CODE) {
        CodeFormat.QR_CODE
    } else {
        state.selectedBarcodeFormat
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.create_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Generate QR codes and 1D/2D barcodes completely offline",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // QR Code vs Barcode Segmented Control
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = state.mode == CreateMode.QR_CODE,
                    onClick = { onModeChange(CreateMode.QR_CODE) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = { Icon(Icons.Filled.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("create_mode_qr")
                ) {
                    Text(stringResource(R.string.create_tab_qr))
                }
                SegmentedButton(
                    selected = state.mode == CreateMode.BARCODE,
                    onClick = { onModeChange(CreateMode.BARCODE) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = { Icon(Icons.Filled.ViewWeek, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("create_mode_barcode")
                ) {
                    Text(stringResource(R.string.create_tab_barcode))
                }
            }

            // Type / Format Selector Rail
            if (state.mode == CreateMode.QR_CODE) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(QrContentType.qrGeneratorTypes, key = { it.name }) { type ->
                        FilterChip(
                            selected = state.selectedQrType == type,
                            onClick = { onSelectQrType(type) },
                            label = { Text(type.shortName) },
                            leadingIcon = {
                                Icon(
                                    imageVector = contentTypeIcon(type),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("qr_type_chip_${type.name.lowercase()}")
                        )
                    }
                }
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(CodeFormat.barcodeOnlyFormats, key = { it.name }) { fmt ->
                        FilterChip(
                            selected = state.selectedBarcodeFormat == fmt,
                            onClick = { onSelectBarcodeFormat(fmt) },
                            label = { Text(fmt.shortLabel) },
                            modifier = Modifier.testTag("barcode_format_chip_${fmt.name.lowercase()}")
                        )
                    }
                }
            }

            // Live Preview Card
            QrPreviewCard(
                bitmap = state.previewBitmap,
                isGenerating = state.isGenerating,
                format = activeFormat,
                placeholderText = if (state.mode == CreateMode.QR_CODE) {
                    "Fill in ${state.selectedQrType.displayName} details below"
                } else {
                    "Enter valid ${state.selectedBarcodeFormat.displayName} data below"
                }
            )

            // Studio & Export Quick Action Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.mode == CreateMode.QR_CODE) {
                    FilledTonalButton(
                        onClick = onOpenStudio,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("open_studio_button")
                    ) {
                        Icon(Icons.Filled.Palette, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(stringResource(R.string.create_customize))
                    }
                }

                Button(
                    onClick = onSaveToVault,
                    enabled = state.generatedPayload != null,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("save_generated_button")
                ) {
                    Icon(Icons.Filled.BookmarkAdded, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(stringResource(R.string.create_save))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onExportImage,
                    enabled = state.previewBitmap != null,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("export_generated_button")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(stringResource(R.string.create_export))
                }

                OutlinedButton(
                    onClick = onShareImage,
                    enabled = state.previewBitmap != null,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("share_generated_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(stringResource(R.string.create_share))
                }
            }

            if (state.mode == CreateMode.QR_CODE && state.previewBitmap != null) {
                ReadabilityBanner(assessment = state.readability)
            }

            // Friendly Validation Error Banner
            if (state.validationError != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = state.validationError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            // Dedicated Form Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (state.mode == CreateMode.BARCODE) {
                        BarcodeForm(state = state, onUpdateForm = onUpdateForm)
                    } else {
                        QrContentForm(state = state, onUpdateForm = onUpdateForm)
                    }

                    Button(
                        onClick = onGenerateExplicit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("validate_generate_button")
                    ) {
                        Text(
                            text = if (state.mode == CreateMode.QR_CODE) {
                                "Generate ${state.selectedQrType.shortName} QR"
                            } else {
                                "Generate ${state.selectedBarcodeFormat.shortLabel}"
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun BarcodeForm(
    state: GeneratorFormState,
    onUpdateForm: ((GeneratorFormState) -> GeneratorFormState) -> Unit
) {
    val fmt = state.selectedBarcodeFormat
    Text(
        text = fmt.displayName,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface
    )
    Text(
        text = fmt.formatRule,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    OutlinedTextField(
        value = state.barcodeInput,
        onValueChange = { value -> onUpdateForm { it.copy(barcodeInput = value) } },
        label = { Text("Barcode Value") },
        placeholder = { Text(fmt.inputHint) },
        singleLine = !fmt.isTwoDimensional,
        keyboardOptions = KeyboardOptions(
            keyboardType = when (fmt) {
                CodeFormat.EAN_13, CodeFormat.EAN_8, CodeFormat.UPC_A, CodeFormat.UPC_E, CodeFormat.ITF -> KeyboardType.Number
                else -> KeyboardType.Ascii
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("barcode_input_field")
    )
}

@Composable
private fun QrContentForm(
    state: GeneratorFormState,
    onUpdateForm: ((GeneratorFormState) -> GeneratorFormState) -> Unit
) {
    Text(
        text = state.selectedQrType.displayName,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface
    )

    when (state.selectedQrType) {
        QrContentType.URL -> {
            OutlinedTextField(
                value = state.urlInput,
                onValueChange = { v -> onUpdateForm { it.copy(urlInput = v) } },
                label = { Text("Website URL") },
                placeholder = { Text("https://example.com") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("url_input_field")
            )
        }

        QrContentType.TEXT -> {
            OutlinedTextField(
                value = state.textInput,
                onValueChange = { v -> onUpdateForm { it.copy(textInput = v) } },
                label = { Text("Plain Text") },
                placeholder = { Text("Write notes, serial numbers, or any offline message…") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("text_input_field")
            )
        }

        QrContentType.WIFI -> {
            var showPassword by remember { mutableStateOf(false) }
            OutlinedTextField(
                value = state.wifiSsid,
                onValueChange = { v -> onUpdateForm { it.copy(wifiSsid = v) } },
                label = { Text("Network Name (SSID)") },
                placeholder = { Text("MyHomeWiFi_5G") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wifi_ssid_input")
            )
            Text(
                text = "Security Type",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WifiSecurity.entries.forEach { sec ->
                    FilterChip(
                        selected = state.wifiSecurity == sec,
                        onClick = { onUpdateForm { it.copy(wifiSecurity = sec) } },
                        label = { Text(if (sec == WifiSecurity.NOPASS) "Open" else sec.qrToken) }
                    )
                }
            }
            if (state.wifiSecurity != WifiSecurity.NOPASS) {
                OutlinedTextField(
                    value = state.wifiPassword,
                    onValueChange = { v -> onUpdateForm { it.copy(wifiPassword = v) } },
                    label = { Text("Wi-Fi Password") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = "Toggle password visibility"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wifi_password_input")
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Hidden Network", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Enable if your router does not broadcast SSID",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = state.wifiHidden,
                    onCheckedChange = { hidden -> onUpdateForm { it.copy(wifiHidden = hidden) } }
                )
            }
        }

        QrContentType.CONTACT -> {
            OutlinedTextField(
                value = state.contactName,
                onValueChange = { v -> onUpdateForm { it.copy(contactName = v) } },
                label = { Text("Full Name *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("contact_name_input")
            )
            OutlinedTextField(
                value = state.contactPhone,
                onValueChange = { v -> onUpdateForm { it.copy(contactPhone = v) } },
                label = { Text("Phone Number") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = state.contactEmail,
                onValueChange = { v -> onUpdateForm { it.copy(contactEmail = v) } },
                label = { Text("Email Address") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = state.contactCompany,
                onValueChange = { v -> onUpdateForm { it.copy(contactCompany = v) } },
                label = { Text("Company / Organization") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = state.contactWebsite,
                onValueChange = { v -> onUpdateForm { it.copy(contactWebsite = v) } },
                label = { Text("Website") },
                placeholder = { Text("https://company.com") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth()
            )
        }

        QrContentType.PHONE -> {
            OutlinedTextField(
                value = state.phoneInput,
                onValueChange = { v -> onUpdateForm { it.copy(phoneInput = v) } },
                label = { Text("Phone Number") },
                placeholder = { Text("+1 555 234 5678") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth().testTag("phone_input_field")
            )
        }

        QrContentType.SMS -> {
            OutlinedTextField(
                value = state.phoneInput,
                onValueChange = { v -> onUpdateForm { it.copy(phoneInput = v) } },
                label = { Text("Recipient Phone Number") },
                placeholder = { Text("+1 555 234 5678") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = state.smsMessage,
                onValueChange = { v -> onUpdateForm { it.copy(smsMessage = v) } },
                label = { Text("Message") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
        }

        QrContentType.EMAIL -> {
            OutlinedTextField(
                value = state.emailAddress,
                onValueChange = { v -> onUpdateForm { it.copy(emailAddress = v) } },
                label = { Text("Recipient Email *") },
                placeholder = { Text("hello@domain.com") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth().testTag("email_input_field")
            )
            OutlinedTextField(
                value = state.emailSubject,
                onValueChange = { v -> onUpdateForm { it.copy(emailSubject = v) } },
                label = { Text("Subject") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = state.emailBody,
                onValueChange = { v -> onUpdateForm { it.copy(emailBody = v) } },
                label = { Text("Body") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
        }

        QrContentType.WHATSAPP -> {
            OutlinedTextField(
                value = state.whatsappPhone,
                onValueChange = { v -> onUpdateForm { it.copy(whatsappPhone = v) } },
                label = { Text("WhatsApp Phone (with country code) *") },
                placeholder = { Text("15551234567") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth().testTag("whatsapp_phone_input")
            )
            OutlinedTextField(
                value = state.whatsappMessage,
                onValueChange = { v -> onUpdateForm { it.copy(whatsappMessage = v) } },
                label = { Text("Prefilled Message (Optional)") },
                placeholder = { Text("Hi! I scanned your QRVault card.") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
        }

        QrContentType.LOCATION -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = state.latitude,
                    onValueChange = { v -> onUpdateForm { it.copy(latitude = v) } },
                    label = { Text("Latitude *") },
                    placeholder = { Text("37.4220") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = state.longitude,
                    onValueChange = { v -> onUpdateForm { it.copy(longitude = v) } },
                    label = { Text("Longitude *") },
                    placeholder = { Text("-122.0841") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = state.locationLabel,
                onValueChange = { v -> onUpdateForm { it.copy(locationLabel = v) } },
                label = { Text("Place Label (Optional)") },
                placeholder = { Text("HQ Main Entrance") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        QrContentType.CALENDAR -> {
            OutlinedTextField(
                value = state.eventTitle,
                onValueChange = { v -> onUpdateForm { it.copy(eventTitle = v) } },
                label = { Text("Event Title *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = state.eventStartDate,
                    onValueChange = { v -> onUpdateForm { it.copy(eventStartDate = v) } },
                    label = { Text("Start Date") },
                    placeholder = { Text("2026-12-01") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = state.eventStartTime,
                    onValueChange = { v -> onUpdateForm { it.copy(eventStartTime = v) } },
                    label = { Text("Start Time") },
                    placeholder = { Text("10:00") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = state.eventEndDate,
                    onValueChange = { v -> onUpdateForm { it.copy(eventEndDate = v) } },
                    label = { Text("End Date") },
                    placeholder = { Text("2026-12-01") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = state.eventEndTime,
                    onValueChange = { v -> onUpdateForm { it.copy(eventEndTime = v) } },
                    label = { Text("End Time") },
                    placeholder = { Text("11:00") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = state.eventLocation,
                onValueChange = { v -> onUpdateForm { it.copy(eventLocation = v) } },
                label = { Text("Location") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = state.eventDescription,
                onValueChange = { v -> onUpdateForm { it.copy(eventDescription = v) } },
                label = { Text("Notes") },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
        }

        QrContentType.BARCODE -> Unit
    }
}
