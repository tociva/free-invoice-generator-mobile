package com.example.freeinvoicegeneratorbydaybookcloud.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.freeinvoicegeneratorbydaybookcloud.data.preferences.majorCurrencies
import com.example.freeinvoicegeneratorbydaybookcloud.data.template.BundledInvoiceTemplate
import com.example.freeinvoicegeneratorbydaybookcloud.domain.model.*
import com.example.freeinvoicegeneratorbydaybookcloud.ui.components.*
import com.example.freeinvoicegeneratorbydaybookcloud.platform.LocalPlatformActions
import com.example.freeinvoicegeneratorbydaybookcloud.platform.rememberImagePicker
import com.example.freeinvoicegeneratorbydaybookcloud.ui.viewmodel.CreateInvoiceViewModel
import com.example.freeinvoicegeneratorbydaybookcloud.ui.viewmodel.parseInputLocalDate
import com.example.freeinvoicegeneratorbydaybookcloud.util.toMinor
private val simpleSteps = listOf("Details", "Items", "Additional", "Review", "Template")
private val advancedSteps = listOf("Business", "Customer", "Details", "Items", "Payment", "Review", "Template")

@Composable
fun InvoiceTypeSelectionScreen(
    viewModel: CreateInvoiceViewModel,
    onBack: () -> Unit,
    onSimple: () -> Unit,
    onAdvanced: () -> Unit
) {
    Scaffold(
        topBar = { DaybookTopBar("Create Invoice", onBack, Icons.AutoMirrored.Filled.ArrowBack) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Choose invoice type", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            InvoiceTypeCard(
                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                title = "Simple Invoice",
                description = "Minimal invoice for quick billing.",
                onClick = { viewModel.selectInvoiceType(InvoiceType.SIMPLE); onSimple() }
            )
            InvoiceTypeCard(
                icon = Icons.Default.Description,
                title = "Advanced Invoice",
                description = "GST, taxes, payment details and customization.",
                onClick = { viewModel.selectInvoiceType(InvoiceType.ADVANCED); onAdvanced() }
            )
        }
    }
}

@Composable
private fun InvoiceTypeCard(icon: ImageVector, title: String, description: String, onClick: () -> Unit) {
    OutlinedCard(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(8.dp)) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun SimpleAdditionalScreen(viewModel: CreateInvoiceViewModel, onBack: () -> Unit, onNext: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val notes = state.additionalNotes
    val terms = state.termsAndConditions
    WorkflowScaffold("Additional", 3, simpleSteps, onBack, "Review", {
        viewModel.setStep(4); onNext()
    }) {
        FormCard("ADDITIONAL") {
            DaybookTextField(notes, { viewModel.updateDraft { copy(additionalNotes = it) } }, "Notes", minLines = 3)
            DaybookTextField(terms, { viewModel.updateDraft { copy(termsAndConditions = it) } }, "Terms and Conditions", minLines = 3)
        }
    }
}

@Composable
fun AdvancedOrganizationScreen(viewModel: CreateInvoiceViewModel, onBack: () -> Unit, onNext: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val name = state.organizationName
    val address = state.organizationAddress
    val country = state.organizationCountry
    val email = state.organizationEmail
    val mobile = state.organizationMobile
    val gstin = state.organizationGstin
    val authority = state.authorityName
    val designation = state.authorityDesignation
    val logo = state.organizationLogoPath
    var phoneCountryCode by remember { mutableStateOf(countryForValue(state.organizationMobile).dialCode) }
    val platform = LocalPlatformActions.current
    val logoPicker = rememberImagePicker { picked ->
        if (picked != null) {
            viewModel.updateDraft { copy(organizationLogoPath = picked) }
        }
    }
    val validation = rememberInvoiceFormValidation()
    val nameError = required(name, "Enter your business name.")
    val addressError = required(address, "Enter your business address.")
    val emailError = "Enter a valid email address.".takeUnless { isValidEmail(email) }
    val mobileError = "Enter a valid mobile number.".takeUnless { isValidMobile(mobile) }
    WorkflowScaffold("Organization", 1, advancedSteps, onBack, "Customer", {
        validation.submit("name" to nameError, "address" to addressError, "email" to emailError, "mobile" to mobileError) {
            viewModel.setStep(2)
            onNext()
        }
    }) {
        FormCard("YOUR BUSINESS") {
            DaybookTextField(name, { viewModel.updateDraft { copy(organizationName = it) } }, "Business Name", modifier = validation.target("name"), required = true, error = validation.error(nameError), singleLine = true, placeholder = "Enter business name")
            DaybookTextField(address, { viewModel.updateDraft { copy(organizationAddress = it) } }, "Address", modifier = validation.target("address"), required = true, error = validation.error(addressError), minLines = 2, placeholder = "Enter business address")
            SimpleChoiceMenu("Country", country.ifBlank { "Select country" }, invoiceCountries.map { it.name }) { viewModel.updateDraft { copy(organizationCountry = it) } }
            DaybookTextField(email, { viewModel.updateDraft { copy(organizationEmail = it.trim()) } }, "Email (optional)", modifier = validation.target("email"), error = validation.error(emailError), keyboardType = KeyboardType.Email, singleLine = true, placeholder = "name@example.com")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SimpleChoiceMenu(
                    label = "Code",
                    value = phoneCountryCode,
                    options = invoiceCountries.map { it.dialCode }.distinct(),
                    modifier = Modifier.width(112.dp)
                ) { selected ->
                    viewModel.updateDraft { copy(organizationMobile = combineMobile(selected, mobileNumberPart(mobile, phoneCountryCode))) }
                    phoneCountryCode = selected
                }
                DaybookTextField(
                    value = mobileNumberPart(mobile, phoneCountryCode),
                    onValueChange = { viewModel.updateDraft { copy(organizationMobile = combineMobile(phoneCountryCode, it)) } },
                    label = "Mobile (optional)",
                    error = validation.error(mobileError),
                    keyboardType = KeyboardType.Phone,
                    singleLine = true,
                    placeholder = "9876543210",
                    modifier = Modifier.weight(1f).then(validation.target("mobile"))
                )
            }
            DaybookTextField(gstin, { viewModel.updateDraft { copy(organizationGstin = it.uppercase()) } }, "GSTIN", singleLine = true)
            DaybookTextField(authority, { viewModel.updateDraft { copy(authorityName = it) } }, "Authority Name", singleLine = true)
            DaybookTextField(designation, { viewModel.updateDraft { copy(authorityDesignation = it) } }, "Authority Designation", singleLine = true)
            OutlinedButton(onClick = logoPicker, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Business, null); Spacer(Modifier.width(8.dp))
                Text(if (logo == null) "Choose Logo" else "Change Logo")
            }
            if (logo != null) {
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
            logo?.let { LogoPreviewSmall(it) }
        }
    }
}

@Composable
fun AdvancedCustomerScreen(viewModel: CreateInvoiceViewModel, onBack: () -> Unit, onNext: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val name = state.customerName
    val address = state.customerAddress
    val country = state.customerCountry
    val mobile = state.customerMobile
    val email = state.customerEmail
    val gstin = state.customerGstin
    var phoneCountryCode by remember { mutableStateOf(countryForValue(state.customerMobile).dialCode) }
    val validation = rememberInvoiceFormValidation()
    val nameError = required(name, "Enter the customer name.")
    val addressError = required(address, "Enter the customer address.")
    val emailError = "Enter a valid email address.".takeUnless { isValidEmail(email) }
    val mobileError = "Enter a valid mobile number.".takeUnless { isValidMobile(mobile) }
    WorkflowScaffold("Customer", 2, advancedSteps, onBack, "Invoice Details", {
        validation.submit("name" to nameError, "address" to addressError, "mobile" to mobileError, "email" to emailError) {
            viewModel.setStep(3)
            onNext()
        }
    }) {
        FormCard("BILL TO") {
            DaybookTextField(name, { viewModel.updateDraft { copy(customerName = it) } }, "Customer Name", modifier = validation.target("name"), required = true, error = validation.error(nameError), singleLine = true)
            DaybookTextField(address, { viewModel.updateDraft { copy(customerAddress = it) } }, "Address", modifier = validation.target("address"), required = true, error = validation.error(addressError), minLines = 2)
            SimpleChoiceMenu("Country", country.ifBlank { "Select country" }, invoiceCountries.map { it.name }) { viewModel.updateDraft { copy(customerCountry = it) } }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SimpleChoiceMenu(
                    label = "Code",
                    value = phoneCountryCode,
                    options = invoiceCountries.map { it.dialCode }.distinct(),
                    modifier = Modifier.width(112.dp)
                ) { selected ->
                    viewModel.updateDraft { copy(customerMobile = combineMobile(selected, mobileNumberPart(mobile, phoneCountryCode))) }
                    phoneCountryCode = selected
                }
                DaybookTextField(
                    value = mobileNumberPart(mobile, phoneCountryCode),
                    onValueChange = { viewModel.updateDraft { copy(customerMobile = combineMobile(phoneCountryCode, it)) } },
                    label = "Mobile (optional)",
                    error = validation.error(mobileError),
                    keyboardType = KeyboardType.Phone,
                    singleLine = true,
                    placeholder = "9876543210",
                    modifier = Modifier.weight(1f).then(validation.target("mobile"))
                )
            }
            DaybookTextField(email, { viewModel.updateDraft { copy(customerEmail = it.trim()) } }, "Email (optional)", modifier = validation.target("email"), error = validation.error(emailError), keyboardType = KeyboardType.Email, singleLine = true, placeholder = "name@example.com")
            DaybookTextField(gstin, { viewModel.updateDraft { copy(customerGstin = it.uppercase()) } }, "GSTIN", singleLine = true)
        }
    }
}

@Composable
fun AdvancedDetailsScreen(viewModel: CreateInvoiceViewModel, onBack: () -> Unit, onNext: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val number = state.invoiceNumber
    val invoiceDate = state.invoiceDate
    val dueDate = state.dueDate
    val currencyCode = state.currencyCode
    val decimals = state.decimalPlaces
    val deliveryState = state.deliveryState
    val taxOption = state.taxOption
    val dateFormat = state.dateFormat
    val showDescription = state.showItemDescription
    val showDiscount = state.showItemDiscount
    var showInvoicePicker by remember { mutableStateOf(false) }
    var showDuePicker by remember { mutableStateOf(false) }
    val currency = majorCurrencies.firstOrNull { it.code == currencyCode } ?: majorCurrencies.first()
    if (showInvoicePicker) InvoiceDatePickerDialog(invoiceDate, { showInvoicePicker = false }) {
        viewModel.updateDraft { copy(invoiceDate = it) }
        showInvoicePicker = false
    }
    if (showDuePicker) InvoiceDatePickerDialog(dueDate, { showDuePicker = false }) {
        viewModel.updateDraft { copy(dueDate = it) }
        showDuePicker = false
    }
    val validation = rememberInvoiceFormValidation()
    val numberError = required(number, "Enter an invoice number.")
    val invoiceDateError = "Choose an invoice date.".takeIf { parseInputLocalDate(invoiceDate) == null }
    val paymentDateError = dueDateError(invoiceDate, dueDate)
    WorkflowScaffold("Invoice Details", 3, advancedSteps, onBack, "Items", {
        validation.submit("number" to numberError, "issueDate" to invoiceDateError, "dueDate" to paymentDateError) {
            viewModel.setStep(4)
            onNext()
        }
    }) {
        FormCard("INVOICE") {
            DaybookTextField(number, { viewModel.updateDraft { copy(invoiceNumber = it) } }, "Invoice Number", modifier = validation.target("number"), required = true, error = validation.error(numberError), singleLine = true)
            DatePickerField(invoiceDate, "Invoice Date", validation.target("issueDate", focus = false), validation.error(invoiceDateError)) { showInvoicePicker = true }
            DatePickerField(dueDate, "Due Date", validation.target("dueDate", focus = false), validation.error(paymentDateError)) { showDuePicker = true }
            ChoiceMenu("Currency", currency.displayName, majorCurrencies.map { it.displayName }) { selected ->
                val selectedCurrency = majorCurrencies.first { it.displayName == selected }
                viewModel.updateDraft { copy(currencyCode = selectedCurrency.code, currencySymbol = selectedCurrency.symbol) }
            }
            ChoiceMenu("Decimal Places", decimals.toString(), (0..3).map(Int::toString)) { viewModel.updateDraft { copy(decimalPlaces = it.toInt()) } }
            DaybookTextField(deliveryState, { viewModel.updateDraft { copy(deliveryState = it) } }, "Delivery State", singleLine = true)
            ChoiceMenu("Tax Option", taxOption.label(), TaxOption.entries.map { it.label() }) { label ->
                viewModel.updateDraft { copy(taxOption = TaxOption.entries.first { it.label() == label }) }
            }
            ChoiceMenu("Date Format", dateFormat.label, DateFormatOption.entries.map { it.label }) { label ->
                viewModel.updateDraft { copy(dateFormat = DateFormatOption.entries.first { it.label == label }) }
            }
            BooleanSettingRow("Show item descriptions", showDescription) { viewModel.updateDraft { copy(showItemDescription = it) } }
            BooleanSettingRow("Show item discounts", showDiscount) { viewModel.updateDraft { copy(showItemDiscount = it) } }
        }
    }
}

@Composable
fun AdvancedPaymentScreen(viewModel: CreateInvoiceViewModel, onBack: () -> Unit, onNext: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val method = state.paymentMethod
    val account = state.accountNumber
    val owner = state.accountOwnerName
    val bank = state.bankName
    val upi = state.upiId
    val notes = state.additionalNotes
    val terms = state.termsAndConditions
    val validation = rememberInvoiceFormValidation()
    val accountError = if (method == PaymentMethod.BANK) required(account, "Enter the account number.") else null
    val ownerError = if (method == PaymentMethod.BANK) required(owner, "Enter the account holder’s name.") else null
    val bankError = if (method == PaymentMethod.BANK) required(bank, "Enter the bank name.") else null
    val upiError = if (method == PaymentMethod.UPI) required(upi, "Enter the UPI ID.") else null
    WorkflowScaffold("Payment & Additional", 5, advancedSteps, onBack, "Review", {
        validation.submit("account" to accountError, "owner" to ownerError, "bank" to bankError, "upi" to upiError) {
            viewModel.setStep(6)
            onNext()
        }
    }) {
        FormCard("PAYMENT") {
            ChoiceMenu("Payment Method", method.name, PaymentMethod.entries.map { it.name }) { viewModel.updateDraft { copy(paymentMethod = PaymentMethod.valueOf(it)) } }
            if (method == PaymentMethod.BANK) {
                DaybookTextField(account, { viewModel.updateDraft { copy(accountNumber = it) } }, "Account Number", modifier = validation.target("account"), required = true, error = validation.error(accountError), singleLine = true)
                DaybookTextField(owner, { viewModel.updateDraft { copy(accountOwnerName = it) } }, "Account Owner Name", modifier = validation.target("owner"), required = true, error = validation.error(ownerError), singleLine = true)
                DaybookTextField(bank, { viewModel.updateDraft { copy(bankName = it) } }, "Bank Name", modifier = validation.target("bank"), required = true, error = validation.error(bankError), singleLine = true)
            }
            if (method == PaymentMethod.UPI) DaybookTextField(upi, { viewModel.updateDraft { copy(upiId = it) } }, "UPI ID", modifier = validation.target("upi"), required = true, error = validation.error(upiError), singleLine = true)
        }
        FormCard("ADDITIONAL") {
            DaybookTextField(notes, { viewModel.updateDraft { copy(additionalNotes = it) } }, "Notes", minLines = 3)
            DaybookTextField(terms, { viewModel.updateDraft { copy(termsAndConditions = it) } }, "Terms and Conditions", minLines = 3)
        }
    }
}

@Composable
fun CreateInvoiceTemplateStepScreen(
    viewModel: CreateInvoiceViewModel,
    onBack: () -> Unit,
    onFinish: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val selected by viewModel.draftTemplateId.collectAsStateWithLifecycle()
    val remoteTemplates by viewModel.remoteTemplates.collectAsStateWithLifecycle()
    val advanced = state.invoiceType == InvoiceType.ADVANCED
    var templateSearchQuery by remember { mutableStateOf("") }
    val templates = invoiceTemplateCatalog(remoteTemplates)
    val filteredTemplates = remember(templateSearchQuery, templates) {
        templates.filter { it.matchesSearch(templateSearchQuery) }
    }
    val pageSize = 10
    var loadedTemplateCount by remember { mutableIntStateOf(pageSize) }
    val visibleTemplates = filteredTemplates.take(loadedTemplateCount)
    val pageLoading by viewModel.templatePageLoading.collectAsStateWithLifecycle()
    val pageError by viewModel.templatePageError.collectAsStateWithLifecycle()
    val catalogLoaded by viewModel.templateCatalogLoaded.collectAsStateWithLifecycle()
    val catalogUnavailable by viewModel.templateCatalogUnavailable.collectAsStateWithLifecycle()
    val selectedAvailable = templates.any { it.id == selected }
    var displayMode by rememberSaveable { mutableStateOf(TemplateDisplayMode.LIST) }
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    val coroutineScope = rememberCoroutineScope()
    val showScrollToTop by remember {
        derivedStateOf {
            if (displayMode == TemplateDisplayMode.GRID) {
                gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0
            } else {
                listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0
            }
        }
    }

    LaunchedEffect(templateSearchQuery, remoteTemplates) {
        loadedTemplateCount = pageSize
        listState.scrollToItem(0)
        gridState.scrollToItem(0)
    }
    LaunchedEffect(displayMode, catalogLoaded, filteredTemplates.size) {
        snapshotFlow {
            val lastVisibleIndex = if (displayMode == TemplateDisplayMode.GRID) {
                gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            } else {
                listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            }
            Triple(lastVisibleIndex, pageLoading, loadedTemplateCount)
        }.distinctUntilChanged().collect { (lastVisibleIndex, loading, loadedCount) ->
            if (catalogLoaded && !loading && loadedCount < filteredTemplates.size &&
                lastVisibleIndex >= loadedCount - 3
            ) {
                loadedTemplateCount = (loadedCount + pageSize).coerceAtMost(filteredTemplates.size)
            }
        }
    }
    LaunchedEffect(visibleTemplates, catalogLoaded) {
        if (catalogLoaded) viewModel.loadTemplatePage(visibleTemplates.map { it.id })
    }

    WorkflowScaffold(
        title = "Select Template",
        step = if (advanced) 7 else 5,
        steps = if (advanced) advancedSteps else simpleSteps,
        onBack = onBack,
        nextLabel = "Create Invoice",
        nextEnabled = selectedAvailable,
        scrollable = false,
        onNext = {
            onFinish()
        }
    ) {
        FormCard("TEMPLATE") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = templateSearchQuery,
                    onValueChange = { templateSearchQuery = it },
                    modifier = Modifier.weight(1f).height(56.dp),
                    singleLine = true,
                    placeholder = { Text("Search templates") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (templateSearchQuery.isNotBlank()) {
                            IconButton(onClick = { templateSearchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear template search")
                            }
                        }
                    }
                )
                TemplateDisplayToggle(displayMode) { displayMode = it }
            }
            if (!catalogLoaded) {
                TemplateCatalogStatus(catalogUnavailable, viewModel::retryTemplateCatalog)
            }
            if (!selectedAvailable) {
                TextButton(onClick = {
                    viewModel.selectDraftTemplate(BundledInvoiceTemplate.ID)
                    templateSearchQuery = ""
                }) { Text("Use Modern Teal offline") }
            }
            if (filteredTemplates.isEmpty()) {
                Text(
                    text = "No templates found.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 14.sp
                )
            } else {
                pageError?.let { error ->
                    Text(error, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                    TextButton(onClick = { viewModel.retryTemplatePage(visibleTemplates.map { it.id }) }) { Text("Retry") }
                }
                Box(modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp, max = 420.dp)) {
                    if (displayMode == TemplateDisplayMode.GRID) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier.fillMaxSize(),
                            state = gridState,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(visibleTemplates, key = { it.id }) { template ->
                                TemplateGridCard(
                                    template = template,
                                    selected = selected == template.id,
                                    enabled = !pageLoading || template.id == BundledInvoiceTemplate.ID,
                                    onClick = { viewModel.selectDraftTemplate(template.id) }
                                )
                            }
                            if (pageLoading && visibleTemplates.size < filteredTemplates.size) {
                                item(span = { GridItemSpan(maxLineSpan) }) {
                                    Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                                    }
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            state = listState,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(visibleTemplates, key = { it.id }) { template ->
                                WorkflowTemplateCard(template, selected, pageLoading && template.id != BundledInvoiceTemplate.ID) {
                                    viewModel.selectDraftTemplate(template.id)
                                }
                            }
                            if (pageLoading && visibleTemplates.size < filteredTemplates.size) {
                                item {
                                    Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                                    }
                                }
                            }
                        }
                    }
                    TemplateScrollToTopButton(
                        visible = showScrollToTop,
                        onClick = {
                            coroutineScope.launch {
                                if (displayMode == TemplateDisplayMode.GRID) gridState.animateScrollToItem(0)
                                else listState.animateScrollToItem(0)
                            }
                        },
                        modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkflowScaffold(
    title: String, step: Int, steps: List<String>, onBack: () -> Unit, nextLabel: String,
    onNext: () -> Unit, scrollable: Boolean = true, nextEnabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    Scaffold(
        topBar = { DaybookTopBar(title, onBack, Icons.AutoMirrored.Filled.ArrowBack) },
        bottomBar = { Surface(shadowElevation = 4.dp) {
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SecondaryButton("Back", onBack, Modifier.weight(1f))
                PrimaryButton(nextLabel, onNext, Modifier.weight(1f), enabled = nextEnabled)
            }
        } }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).then(if (scrollable) Modifier.imePadding() else Modifier)) {
            InvoiceStepIndicator(step, steps)
            Column(Modifier.fillMaxWidth().weight(1f)
                .then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
        }
    }
}

@Composable
private fun WorkflowTemplateCard(
    template: InvoiceTemplateCatalogItem,
    selected: String,
    loading: Boolean,
    onSelected: () -> Unit
) {
    OutlinedCard(
        onClick = onSelected,
        enabled = !loading,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            RadioButton(
                selected = selected == template.id,
                onClick = onSelected,
                enabled = !loading
            )
            Column(Modifier.weight(1f)) {
                Text(template.title, fontWeight = FontWeight.SemiBold)
                Text(template.description, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun BooleanSettingRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f)); Switch(checked, onCheckedChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChoiceMenu(label: String, value: String, options: List<String>, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded, { expanded = it }) {
        OutlinedTextField(value, {}, readOnly = true, label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable, true))
        ExposedDropdownMenu(expanded, { expanded = false }) {
            options.forEach { DropdownMenuItem({ Text(it) }, { onSelect(it); expanded = false }) }
        }
    }
}

private fun TaxOption.label() = when (this) {
    TaxOption.CGST_SGST -> "CGST & SGST"
    TaxOption.IGST -> "IGST"
    TaxOption.NON_TAXABLE -> "Non Taxable"
}

@Composable
private fun LogoPreviewSmall(uri: String) {
    val platform = LocalPlatformActions.current
    val bitmap = remember(uri) { platform.decodeLogo(uri) }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = "Logo preview",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxWidth().height(72.dp)
        )
    }
}

