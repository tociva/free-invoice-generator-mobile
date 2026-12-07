package com.example.freeinvoicegeneratorbydaybookcloud.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Business
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.freeinvoicegeneratorbydaybookcloud.data.preferences.majorCurrencies
import com.example.freeinvoicegeneratorbydaybookcloud.domain.model.DateFormatOption
import com.example.freeinvoicegeneratorbydaybookcloud.ui.components.*
import com.example.freeinvoicegeneratorbydaybookcloud.platform.LocalPlatformActions
import com.example.freeinvoicegeneratorbydaybookcloud.platform.rememberImagePicker
import com.example.freeinvoicegeneratorbydaybookcloud.ui.viewmodel.CreateInvoiceViewModel
import com.example.freeinvoicegeneratorbydaybookcloud.ui.viewmodel.formattedInputDate
import com.example.freeinvoicegeneratorbydaybookcloud.ui.viewmodel.parseInputLocalDate
import kotlinx.datetime.Instant
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

@Composable
fun CreateInvoiceDetailsScreen(
    viewModel: CreateInvoiceViewModel,
    onBack: () -> Unit,
    onNext: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val selectedCurrency = majorCurrencies.firstOrNull { it.code == uiState.currencyCode } ?: majorCurrencies.first()
    val validation = rememberInvoiceFormValidation()
    val organizationNameError = required(uiState.organizationName, "Enter your business name.")
    val organizationAddressError = required(uiState.organizationAddress, "Enter your business address.")
    val customerNameError = required(uiState.customerName, "Enter the customer name.")
    val customerAddressError = required(uiState.customerAddress, "Enter the customer address.")
    val invoiceNumberError = required(uiState.invoiceNumber, "Enter an invoice number.")
    val issueDateError = "Choose an invoice date.".takeIf { parseInputLocalDate(uiState.invoiceDate) == null }
    val paymentDateError = dueDateError(uiState.invoiceDate, uiState.dueDate)

    val platform = LocalPlatformActions.current
    val logoPicker = rememberImagePicker { picked ->
        if (picked != null) viewModel.updateDraft { copy(organizationLogoPath = picked) }
    }
    var showInvoiceDatePicker by remember { mutableStateOf(false) }
    var showDueDatePicker by remember { mutableStateOf(false) }

    if (showInvoiceDatePicker) {
        InvoiceDatePickerDialog(
            initialDate = uiState.invoiceDate,
            onDismiss = { showInvoiceDatePicker = false },
            onDateSelected = {
                viewModel.updateDraft { copy(invoiceDate = it) }
                showInvoiceDatePicker = false
            }
        )
    }

    if (showDueDatePicker) {
        InvoiceDatePickerDialog(
            initialDate = uiState.dueDate,
            onDismiss = { showDueDatePicker = false },
            onDateSelected = {
                viewModel.updateDraft { copy(dueDate = it) }
                showDueDatePicker = false
            }
        )
    }

    Scaffold(
        topBar = {
            DaybookTopBar(
                title = "New Invoice",
                onNavigationClick = onBack,
                navigationIcon = Icons.AutoMirrored.Filled.ArrowBack
            )
        },
        bottomBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
                shadowElevation = 4.dp
            ) {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    PrimaryButton(
                        text = "Continue to Items →",
                        onClick = {
                            validation.submit(
                                "businessName" to organizationNameError,
                                "businessAddress" to organizationAddressError,
                                "customerName" to customerNameError,
                                "customerAddress" to customerAddressError,
                                "number" to invoiceNumberError,
                                "issueDate" to issueDateError,
                                "dueDate" to paymentDateError
                            ) {
                                viewModel.setStep(2)
                                onNext()
                            }
                        }
                    )
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
        ) {
            InvoiceStepIndicator(currentStep = 1, steps = listOf("Details", "Items", "Additional", "Review", "Template"))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // ── From (Organization) ───────────────────────────────
                FormCard(title = "FROM — YOUR BUSINESS") {
                    DaybookTextField(
                        value = uiState.organizationName,
                        onValueChange = { viewModel.updateDraft { copy(organizationName = it) } },
                        label = "Business Name",
                        modifier = validation.target("businessName"),
                        required = true,
                        error = validation.error(organizationNameError),
                        placeholder = "Enter business name",
                        singleLine = true
                    )
                    DaybookTextField(
                        value = uiState.organizationAddress,
                        onValueChange = { viewModel.updateDraft { copy(organizationAddress = it) } },
                        label = "Address",
                        modifier = validation.target("businessAddress"),
                        required = true,
                        error = validation.error(organizationAddressError),
                        placeholder = "Enter business address",
                        minLines = 2
                    )
                    OutlinedButton(
                        onClick = logoPicker,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Business, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (uiState.organizationLogoPath == null) "Choose Logo" else "Change Logo")
                    }
                    if (uiState.organizationLogoPath != null) {
                        TextButton(
                            onClick = {
                                viewModel.updateDraft { copy(organizationLogoPath = null) }
                                platform.showToast("Logo removed")
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Remove Logo")
                        }
                    }
                    uiState.organizationLogoPath?.let { LogoPreview(it) }
                }

                // ── Bill To (Customer) ────────────────────────────────
                FormCard(title = "BILL TO") {
                    DaybookTextField(
                        value = uiState.customerName,
                        onValueChange = { viewModel.updateDraft { copy(customerName = it) } },
                        label = "Customer Name",
                        modifier = validation.target("customerName"),
                        required = true,
                        error = validation.error(customerNameError),
                        singleLine = true
                    )
                    DaybookTextField(
                        value = uiState.customerAddress,
                        onValueChange = { viewModel.updateDraft { copy(customerAddress = it) } },
                        label = "Address",
                        modifier = validation.target("customerAddress"),
                        required = true,
                        error = validation.error(customerAddressError),
                        minLines = 2
                    )
                }

                // ── Invoice Details ───────────────────────────────────
                FormCard(title = "INVOICE DETAILS") {
                    DaybookTextField(
                        value = uiState.invoiceNumber,
                        onValueChange = { viewModel.updateDraft { copy(invoiceNumber = it) } },
                        label = "Invoice Number",
                        modifier = validation.target("number"),
                        required = true,
                        error = validation.error(invoiceNumberError),
                        singleLine = true,
                        placeholder = "INV-001"
                    )
                    SimpleChoiceMenu(
                        label = "Currency",
                        value = selectedCurrency.displayName,
                        options = majorCurrencies.map { it.displayName },
                        onSelect = { selected ->
                            val currency = majorCurrencies.first { it.displayName == selected }
                            viewModel.updateDraft { copy(currencyCode = currency.code, currencySymbol = currency.symbol) }
                        }
                    )
                    SimpleChoiceMenu(
                        label = "Date Format",
                        value = uiState.dateFormat.label,
                        options = DateFormatOption.entries.map { it.label },
                        onSelect = { label ->
                            val format = DateFormatOption.entries.first { it.label == label }
                            viewModel.updateDraft { copy(dateFormat = format) }
                        }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DatePickerField(
                            value = uiState.invoiceDate,
                            label = "Invoice Date",
                            modifier = Modifier.weight(1f).then(validation.target("issueDate", focus = false)),
                            error = validation.error(issueDateError),
                            onClick = { showInvoiceDatePicker = true }
                        )
                        DatePickerField(
                            value = uiState.dueDate,
                            label = "Due Date",
                            modifier = Modifier.weight(1f).then(validation.target("dueDate", focus = false)),
                            error = validation.error(paymentDateError),
                            onClick = { showDueDatePicker = true }
                        )
                    }

                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun LogoPreview(uri: String) {
    val platform = LocalPlatformActions.current
    val bitmap = remember(uri) { platform.decodeLogo(uri) }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = "Logo preview",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Reusable form card
// ─────────────────────────────────────────────────────────────────────────────

@Composable
internal fun DatePickerField(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    onClick: () -> Unit
) {
    Box(modifier = modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            label = { Text("$label *") },
            isError = error != null,
            supportingText = error?.let { message -> { Text(message) } },
            trailingIcon = {
                Icon(imageVector = Icons.Default.CalendarMonth, contentDescription = "Choose $label")
            },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary
            )
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable(onClick = onClick)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InvoiceDatePickerDialog(
    initialDate: String,
    onDismiss: () -> Unit,
    onDateSelected: (String) -> Unit
) {
    val initialMillis = parseInputLocalDate(initialDate)?.atStartOfDayIn(TimeZone.UTC)?.toEpochMilliseconds()
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val date = Instant.fromEpochMilliseconds(millis).toLocalDateTime(TimeZone.UTC).date
                        onDateSelected(formattedInputDate(date))
                    }
                },
                enabled = datePickerState.selectedDateMillis != null
            ) {
                Text("OK")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    ) {
        DatePicker(state = datePickerState)
    }
}

@Composable
fun FormCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 0.8.sp,
            modifier = Modifier.padding(start = 2.dp, bottom = 4.dp)
        )
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            border = androidx.compose.foundation.BorderStroke(
                1.dp, MaterialTheme.colorScheme.outlineVariant
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Unified text field
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun DaybookTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = false,
    minLines: Int = 1,
    placeholder: String? = null,
    required: Boolean = false,
    error: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(if (required) "$label *" else label) },
        isError = error != null,
        supportingText = error?.let { message -> { Text(message) } },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        placeholder = if (placeholder != null) {{ Text(placeholder, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)) }} else null,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        singleLine = singleLine,
        minLines = minLines,
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            focusedLabelColor = MaterialTheme.colorScheme.primary,
            unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    )
}
