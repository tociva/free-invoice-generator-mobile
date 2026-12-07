package com.example.freeinvoicegeneratorbydaybookcloud.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.freeinvoicegeneratorbydaybookcloud.domain.calculation.InvoiceCalculationEngine
import com.example.freeinvoicegeneratorbydaybookcloud.domain.model.InvoiceType
import com.example.freeinvoicegeneratorbydaybookcloud.domain.model.TaxOption
import com.example.freeinvoicegeneratorbydaybookcloud.ui.components.DaybookTopBar
import com.example.freeinvoicegeneratorbydaybookcloud.ui.components.InvoiceItemCard
import com.example.freeinvoicegeneratorbydaybookcloud.ui.components.InvoiceStepIndicator
import com.example.freeinvoicegeneratorbydaybookcloud.ui.components.PrimaryButton
import com.example.freeinvoicegeneratorbydaybookcloud.ui.components.SecondaryButton
import com.example.freeinvoicegeneratorbydaybookcloud.ui.viewmodel.CreateInvoiceUiState
import com.example.freeinvoicegeneratorbydaybookcloud.ui.viewmodel.CreateInvoiceViewModel
import com.example.freeinvoicegeneratorbydaybookcloud.ui.viewmodel.InvoiceItemUiModel
import com.example.freeinvoicegeneratorbydaybookcloud.ui.viewmodel.toDomainInput
import com.example.freeinvoicegeneratorbydaybookcloud.util.formatMoney
import com.example.freeinvoicegeneratorbydaybookcloud.util.minorToInputString

@Composable
fun CreateInvoiceItemsScreen(viewModel: CreateInvoiceViewModel, onBack: () -> Unit, onNext: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val advanced = state.invoiceType == InvoiceType.ADVANCED
    val calculation = remember(state) { state.calculation }
    var showEditor by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    val international = state.internationalNumbering

    fun goBack() {
        viewModel.setStep(if (advanced) 3 else 1)
        onBack()
    }

    Scaffold(
        topBar = { DaybookTopBar("Invoice Items", ::goBack) },
        bottomBar = {
            Surface(shadowElevation = 4.dp) {
                Column(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AmountSummary(
                        "Invoice total",
                        formatMoney(calculation.totalMinor, state.currencySymbol, state.decimalPlaces, international)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SecondaryButton("Back", ::goBack, Modifier.weight(1f))
                        PrimaryButton(
                            text = if (advanced) "Payment" else "Additional",
                            onClick = {
                                if (state.items.isEmpty()) {
                                    editingId = null
                                    showEditor = true
                                } else {
                                    viewModel.setStep(if (advanced) 5 else 3)
                                    onNext()
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            InvoiceStepIndicator(
                if (advanced) 4 else 2,
                if (advanced) listOf("Business", "Customer", "Details", "Items", "Payment", "Review", "Template")
                else listOf("Details", "Items", "Additional", "Review", "Template")
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.items.isEmpty()) {
                    item { Text("Add at least one item to continue.") }
                }
                itemsIndexed(state.items, key = { _, item -> item.id }) { index, item ->
                    InvoiceItemCard(
                        name = item.name,
                        quantity = item.quantity,
                        unitPrice = formatMoney(item.unitPriceMinor, state.currencySymbol, state.decimalPlaces, international),
                        total = formatMoney(calculation.items[index].totalMinor, state.currencySymbol, state.decimalPlaces, international),
                        onEdit = {
                            editingId = item.id
                            showEditor = true
                        },
                        onDelete = { viewModel.removeItem(item.id) }
                    )
                }
                item {
                    OutlinedButton(
                        onClick = {
                            editingId = null
                            showEditor = true
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Add item")
                    }
                }
                item {
                    FormCard("ITEM OPTIONS") {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("International numbering", Modifier.weight(1f))
                            Switch(international, { viewModel.updateDraft { copy(internationalNumbering = it) } })
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        ItemEditorSheet(
            state = state,
            international = international,
            editing = state.items.firstOrNull { it.id == editingId },
            onDismiss = { showEditor = false },
            onSave = viewModel::saveItem
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ItemEditorSheet(
    state: CreateInvoiceUiState,
    international: Boolean,
    editing: InvoiceItemUiModel?,
    onDismiss: () -> Unit,
    onSave: (InvoiceItemUiModel) -> Unit
) {
    val advanced = state.invoiceType == InvoiceType.ADVANCED
    val showDescription = advanced && state.showItemDescription
    val showDiscount = advanced && state.showItemDiscount
    val showTax = advanced && state.taxOption != TaxOption.NON_TAXABLE
    val defaultTax = state.taxRatePercent.toString()
    val initialQuantity = editing?.quantity?.toString() ?: "1"
    val initialPrice = editing?.let { minorToInputString(it.unitPriceMinor, state.decimalPlaces) }.orEmpty()
    val initialDiscount = editing?.discountPercent?.toString().orEmpty()
    val initialTax = editing?.let {
        when (state.taxOption) {
            TaxOption.CGST_SGST -> (it.cgstPercent + it.sgstPercent).toString()
            TaxOption.IGST -> it.igstPercent.toString()
            TaxOption.NON_TAXABLE -> ""
        }
    } ?: defaultTax
    var base by remember(editing?.id) {
        mutableStateOf(editing ?: InvoiceItemUiModel(name = "", quantity = 1, unitPriceMinor = 0))
    }
    var name by rememberSaveable(editing?.id) { mutableStateOf(editing?.name.orEmpty()) }
    var description by rememberSaveable(editing?.id) { mutableStateOf(editing?.description.orEmpty()) }
    var quantity by rememberSaveable(editing?.id) { mutableStateOf(initialQuantity) }
    var price by rememberSaveable(editing?.id) { mutableStateOf(initialPrice) }
    var discount by rememberSaveable(editing?.id) { mutableStateOf(initialDiscount) }
    var tax by rememberSaveable(editing?.id) { mutableStateOf(initialTax) }
    var attemptedSave by rememberSaveable { mutableStateOf(false) }

    val count = quantity.toIntOrNull()?.takeIf { it > 0 }
    val unitPrice = parseUnitPrice(price, state.decimalPlaces)
    val discountRate = if (showDiscount) optionalRate(discount, max = 100.0) else 0.0
    val taxRate = if (showTax) optionalRate(tax) else 0.0

    val draft = if (count != null && unitPrice != null && discountRate != null && taxRate != null &&
        unitPrice <= Long.MAX_VALUE / count
    ) {
        base.copy(
            name = name.trim(),
            description = description.trim(),
            quantity = count,
            unitPriceMinor = unitPrice,
            discountPercent = discountRate,
            cgstPercent = if (state.taxOption == TaxOption.CGST_SGST) taxRate / 2 else 0.0,
            sgstPercent = if (state.taxOption == TaxOption.CGST_SGST) taxRate / 2 else 0.0,
            igstPercent = if (state.taxOption == TaxOption.IGST) taxRate else 0.0
        )
    } else null
    val line = draft?.let {
        InvoiceCalculationEngine.calculateItem(state.invoiceType, state.taxOption, it.toDomainInput())
    }
    val lineFits = line != null && line.taxAmountMinor >= 0 &&
        line.taxAmountMinor <= Long.MAX_VALUE - line.taxableAmountMinor
    val nameFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val scrollState = rememberScrollState()
    var confirmDiscard by remember { mutableStateOf(false) }
    val itemChanged by rememberUpdatedState(
        name != editing?.name.orEmpty() || description != editing?.description.orEmpty() ||
            quantity != initialQuantity || price != initialPrice || discount != initialDiscount || tax != initialTax
    )
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { target ->
            if (target == SheetValue.Hidden && itemChanged) {
                confirmDiscard = true
                false
            } else true
        }
    )
    LaunchedEffect(sheetState.currentValue, base.id) {
        if (sheetState.currentValue == SheetValue.Expanded && editing == null) {
            scrollState.scrollTo(0)
            nameFocus.requestFocus()
            keyboard?.show()
        }
    }

    fun submit(addAnother: Boolean) {
        attemptedSave = true
        if (draft == null || draft.name.isBlank() || !lineFits) return
        onSave(draft)
        if (addAnother) {
            base = InvoiceItemUiModel(name = "", quantity = 1, unitPriceMinor = 0)
            name = ""
            description = ""
            quantity = "1"
            price = ""
            discount = ""
            tax = defaultTax
            attemptedSave = false
        } else {
            keyboard?.hide()
            onDismiss()
        }
    }

    val requestDismiss = { if (itemChanged) confirmDiscard = true else onDismiss() }
    ModalBottomSheet(onDismissRequest = requestDismiss, sheetState = sheetState) {
        if (confirmDiscard) {
            AlertDialog(
                onDismissRequest = { confirmDiscard = false },
                title = { Text("Discard item changes?") },
                confirmButton = {
                    TextButton(onClick = onDismiss) {
                        Text("Discard changes", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { confirmDiscard = false }) { Text("Keep editing") }
                }
            )
        }
        Column(
            Modifier.fillMaxWidth().imePadding().verticalScroll(scrollState).padding(
                start = 20.dp, end = 20.dp, bottom = 20.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (editing == null) "Add item" else "Edit item",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge
                )
                IconButton(onClick = requestDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close item editor")
                }
            }
            val nameError = attemptedSave && name.isBlank()
            OutlinedTextField(
                name, { name = it },
                modifier = Modifier.fillMaxWidth().focusRequester(nameFocus),
                label = { Text("Item name") },
                singleLine = true,
                isError = nameError,
                supportingText = if (nameError) { { Text("Enter an item name.") } } else null,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
            )
            val quantityError = (attemptedSave || quantity.isNotBlank()) && count == null
            val priceError = (attemptedSave || price.isNotBlank()) && unitPrice == null
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    quantity, { quantity = wholeNumberInput(it) },
                    modifier = Modifier.weight(1f),
                    label = { Text("Quantity") },
                    singleLine = true,
                    isError = quantityError,
                    supportingText = if (quantityError) { { Text("Enter at least 1.") } } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next)
                )
                OutlinedTextField(
                    price, { price = it },
                    modifier = Modifier.weight(1.4f),
                    label = { Text("Unit price") },
                    prefix = { Text(state.currencySymbol) },
                    singleLine = true,
                    isError = priceError,
                    supportingText = if (priceError) { { Text("Enter a valid price.") } } else null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (state.decimalPlaces == 0) KeyboardType.Number else KeyboardType.Decimal,
                        imeAction = if (showDescription || showDiscount || showTax) ImeAction.Next else ImeAction.Done
                    )
                )
            }
            if (showDescription) {
                OutlinedTextField(
                    description, { description = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Description (optional)") }
                )
            }
            if (showDiscount || showTax) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (showDiscount) {
                        ItemRateField("Discount", discount, { discount = it }, discountRate == null,
                            "Enter 0 to 100.", Modifier.weight(1f))
                    }
                    if (showTax) {
                        ItemRateField("Tax", tax, { tax = it }, taxRate == null,
                            "Enter a valid rate.", Modifier.weight(1f))
                    }
                }
            }
            if (count != null && unitPrice != null && discountRate != null && taxRate != null && !lineFits) {
                Text("This line amount is too large.", color = MaterialTheme.colorScheme.error)
            }
            AmountSummary(
                "Line total",
                if (lineFits) {
                    formatMoney(line.totalMinor, state.currencySymbol, state.decimalPlaces, international)
                } else "—"
            )
            PrimaryButton(if (editing == null) "Add item" else "Save changes", { submit(false) })
            if (editing == null) {
                OutlinedButton(onClick = { submit(true) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text("Add another")
                }
            }
        }
    }
}

@Composable
private fun ItemRateField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    hasError: Boolean,
    errorMessage: String,
    modifier: Modifier
) {
    OutlinedTextField(
        value, onChange,
        modifier = modifier,
        label = { Text(label) },
        suffix = { Text("%") },
        singleLine = true,
        isError = hasError,
        supportingText = if (hasError) { { Text(errorMessage) } } else null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    )
}

@Composable
private fun AmountSummary(label: String, amount: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        Text(amount, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    }
}

private fun parseUnitPrice(value: String, decimalPlaces: Int): Long? {
    val parts = value.trim().replace(',', '.').split('.')
    if (parts.size > 2 || parts.none { it.isNotEmpty() }) return null
    val whole = parts.first()
    val fraction = parts.getOrElse(1) { "" }
    if (fraction.length > decimalPlaces || parts.any { part -> part.any { it !in '0'..'9' } }) return null
    return (whole + fraction.padEnd(decimalPlaces, '0')).trimStart('0').ifEmpty { "0" }.toLongOrNull()
}

private fun optionalRate(value: String, max: Double = Double.MAX_VALUE): Double? =
    if (value.isBlank()) 0.0 else value.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.0..max }
