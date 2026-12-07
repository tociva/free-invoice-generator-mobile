package com.example.freeinvoicegeneratorbydaybookcloud.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.freeinvoicegeneratorbydaybookcloud.data.preferences.BusinessSettingsRepository
import com.example.freeinvoicegeneratorbydaybookcloud.data.preferences.InvoiceSettingsRepository
import com.example.freeinvoicegeneratorbydaybookcloud.data.template.RemoteInvoiceTemplateStore
import com.example.freeinvoicegeneratorbydaybookcloud.domain.calculation.InvoiceCalculationEngine
import com.example.freeinvoicegeneratorbydaybookcloud.domain.model.Customer
import com.example.freeinvoicegeneratorbydaybookcloud.domain.model.Invoice
import com.example.freeinvoicegeneratorbydaybookcloud.domain.model.InvoiceStatus
import com.example.freeinvoicegeneratorbydaybookcloud.domain.model.InvoiceType
import com.example.freeinvoicegeneratorbydaybookcloud.domain.model.Organization
import com.example.freeinvoicegeneratorbydaybookcloud.domain.model.PaymentDetails
import com.example.freeinvoicegeneratorbydaybookcloud.domain.model.PaymentMethod
import com.example.freeinvoicegeneratorbydaybookcloud.domain.model.TaxOption
import com.example.freeinvoicegeneratorbydaybookcloud.domain.repository.CustomerRepository
import com.example.freeinvoicegeneratorbydaybookcloud.domain.repository.InvoiceRepository
import com.example.freeinvoicegeneratorbydaybookcloud.domain.repository.OrganizationRepository
import com.example.freeinvoicegeneratorbydaybookcloud.pdf.InvoiceHtmlRenderer
import com.example.freeinvoicegeneratorbydaybookcloud.platform.PlatformActions
import com.example.freeinvoicegeneratorbydaybookcloud.shared.currentTimeMillis
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class CreateInvoiceViewModel(
    private val invoiceRepository: InvoiceRepository,
    private val customerRepository: CustomerRepository,
    private val organizationRepository: OrganizationRepository,
    private val invoiceSettingsRepository: InvoiceSettingsRepository,
    private val businessSettingsRepository: BusinessSettingsRepository,
    private val platformActions: PlatformActions
) : ViewModel() {
    private var currentInvoiceSettings = invoiceSettingsRepository.settings.value
    private var editingInvoice: Invoice? = null

    private val _uiState = MutableStateFlow(newState(InvoiceType.SIMPLE))
    val uiState: StateFlow<CreateInvoiceUiState> = _uiState.asStateFlow()

    private var draftChanged = false
    private var invoiceNumberEdited = false
    private val _draftTemplateId = MutableStateFlow(currentInvoiceSettings.templateId)
    internal val draftTemplateId = _draftTemplateId.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _saveError = MutableStateFlow<String?>(null)
    val saveError: StateFlow<String?> = _saveError.asStateFlow()

    private val _editingInvoiceId = MutableStateFlow<Long?>(null)
    val editingInvoiceId: StateFlow<Long?> = _editingInvoiceId.asStateFlow()

    val invoices: StateFlow<List<InvoiceUiModel>> = invoiceRepository.observeInvoices()
        .map { invoices -> invoices.map { it.toUiModel() } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun observePreviewInvoice(invoiceId: Long) =
        invoiceRepository.observeInvoiceById(invoiceId).map { it?.toUiModel() }

    val selectedTemplateId: StateFlow<String> = invoiceSettingsRepository.settings
        .map { it.templateId }
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            invoiceSettingsRepository.settings.value.templateId
        )

    internal val remoteTemplates = RemoteInvoiceTemplateStore.templates
    internal val templateCatalogLoaded = RemoteInvoiceTemplateStore.catalogLoaded
    internal val templateCatalogUnavailable = RemoteInvoiceTemplateStore.catalogUnavailable
    private val _templatePageLoading = MutableStateFlow(false)
    internal val templatePageLoading = _templatePageLoading.asStateFlow()
    private val _templatePageError = MutableStateFlow<String?>(null)
    internal val templatePageError = _templatePageError.asStateFlow()
    private var loadedTemplatePageKey: String? = null
    private var failedTemplatePageKey: String? = null

    private var lastSuggestedInvoiceNumber = "${currentInvoiceSettings.prefix}001"

    init {
        viewModelScope.launch {
            invoices.collect { saved ->
                val next = nextInvoiceNumber(saved)
                _uiState.update { state ->
                    if (editingInvoice == null && !invoiceNumberEdited && state.invoiceNumber == lastSuggestedInvoiceNumber) {
                        state.copy(invoiceNumber = next)
                    } else {
                        state
                    }
                }
                lastSuggestedInvoiceNumber = next
            }
        }
        viewModelScope.launch {
            invoiceSettingsRepository.settings.collect { settings ->
                val previous = currentInvoiceSettings
                currentInvoiceSettings = settings
                if (_editingInvoiceId.value == null && settings != previous && !draftChanged) {
                    _uiState.update { state ->
                        state.copy(
                            invoiceNumber = settings.prefix + state.invoiceNumber.removePrefix(previous.prefix),
                            currencyCode = settings.currencyCode,
                            currencySymbol = settings.currency.symbol,
                            taxRatePercent = settings.taxRatePercent
                        )
                    }
                }
                lastSuggestedInvoiceNumber = nextInvoiceNumber(invoices.value)
            }
        }
    }

    fun selectInvoiceType(type: InvoiceType) {
        draftChanged = false
        invoiceNumberEdited = false
        _draftTemplateId.value = currentInvoiceSettings.templateId
        editingInvoice = null
        _editingInvoiceId.value = null
        lastSuggestedInvoiceNumber = nextInvoiceNumber(invoices.value)
        _uiState.value = newState(type).copy(invoiceNumber = lastSuggestedInvoiceNumber)
    }

    internal fun loadTemplatePage(templateIds: List<String>) {
        if (templateIds.isEmpty() || _templatePageLoading.value) return
        val pageKey = templateIds.joinToString("|")
        if (pageKey == loadedTemplatePageKey || pageKey == failedTemplatePageKey) return
        viewModelScope.launch {
            _templatePageLoading.value = true
            _templatePageError.value = null
            RemoteInvoiceTemplateStore.loadHtml(templateIds)
                .onSuccess { loadedTemplatePageKey = pageKey; failedTemplatePageKey = null }
                .onFailure {
                    failedTemplatePageKey = pageKey
                    _templatePageError.value = "Could not load these templates. Check your connection and retry."
                }
            _templatePageLoading.value = false
        }
    }

    internal fun retryTemplatePage(templateIds: List<String>) {
        failedTemplatePageKey = null
        _templatePageError.value = null
        loadTemplatePage(templateIds)
    }

    internal fun retryTemplateCatalog() {
        viewModelScope.launch { runCatching { RemoteInvoiceTemplateStore.load() } }
    }

    fun setStep(step: Int) {
        _uiState.update { it.copy(currentStep = step) }
    }

    internal fun hasDraftChanges(): Boolean = draftChanged

    internal fun updateDraft(transform: CreateInvoiceUiState.() -> CreateInvoiceUiState) {
        val previous = _uiState.value
        val next = previous.transform()
        if (next != previous) {
            draftChanged = true
            if (next.invoiceNumber != previous.invoiceNumber) invoiceNumberEdited = true
            _uiState.value = next
        }
    }

    internal fun selectDraftTemplate(templateId: String) {
        if (_draftTemplateId.value == templateId) return
        draftChanged = true
        _draftTemplateId.value = templateId
    }

    fun updateItemOptions(internationalNumbering: Boolean, roundOffMinor: Long) {
        updateDraft { copy(internationalNumbering = internationalNumbering, roundOffMinor = roundOffMinor) }
    }

    internal fun saveItem(item: InvoiceItemUiModel) {
        updateDraft {
            val calculated = InvoiceCalculationEngine.calculateItem(
                invoiceType,
                taxOption,
                item.toDomainInput()
            ).toUiItem().copy(id = item.id)
            val updatedItems = if (items.any { it.id == item.id }) {
                items.map { if (it.id == item.id) calculated else it }
            } else {
                items + calculated
            }
            copy(items = updatedItems)
        }
    }

    fun removeItem(itemId: String) {
        updateDraft { copy(items = items.filterNot { item -> item.id == itemId }) }
    }

    fun startNewInvoice() {
        draftChanged = false
        invoiceNumberEdited = false
        _draftTemplateId.value = currentInvoiceSettings.templateId
        editingInvoice = null
        _editingInvoiceId.value = null
        _saveError.value = null
        lastSuggestedInvoiceNumber = nextInvoiceNumber(invoices.value)
        _uiState.value = newState(InvoiceType.SIMPLE).copy(invoiceNumber = lastSuggestedInvoiceNumber)
    }

    fun beginEditing(invoiceId: Long, onReady: () -> Unit) {
        viewModelScope.launch {
            val invoice = invoiceRepository.getInvoiceById(invoiceId) ?: run {
                _saveError.value = "Invoice not found."
                return@launch
            }
            draftChanged = false
            invoiceNumberEdited = false
            _draftTemplateId.value = currentInvoiceSettings.templateId
            editingInvoice = invoice
            _editingInvoiceId.value = invoice.id
            _saveError.value = null
            _uiState.value = CreateInvoiceUiState(
                invoiceType = invoice.invoiceType,
                organizationName = invoice.organization?.name.orEmpty(),
                organizationAddress = invoice.organization?.address.orEmpty(),
                organizationCountry = invoice.organization?.country.orEmpty(),
                organizationEmail = invoice.organization?.email.orEmpty(),
                organizationMobile = invoice.organization?.mobile ?: invoice.organization?.phone.orEmpty(),
                organizationGstin = invoice.organization?.gstin ?: invoice.organization?.taxNumber.orEmpty(),
                authorityName = invoice.organization?.authorityName.orEmpty(),
                authorityDesignation = invoice.organization?.authorityDesignation.orEmpty(),
                organizationLogoPath = invoice.organization?.logoPath,
                customerName = invoice.customer?.name.orEmpty(),
                customerAddress = invoice.customer?.address.orEmpty(),
                customerCountry = invoice.customer?.country.orEmpty(),
                customerMobile = invoice.customer?.mobile ?: invoice.customer?.phone.orEmpty(),
                customerEmail = invoice.customer?.email.orEmpty(),
                customerGstin = invoice.customer?.gstin ?: invoice.customer?.taxNumber.orEmpty(),
                invoiceNumber = invoice.invoiceNumber,
                invoiceDate = formatInputDate(invoice.invoiceDate),
                dueDate = formatInputDate(invoice.dueDate),
                currencyCode = invoice.currencyCode,
                currencySymbol = invoice.currencySymbol,
                decimalPlaces = invoice.decimalPlaces,
                deliveryState = invoice.deliveryState.orEmpty(),
                taxOption = invoice.taxOption,
                dateFormat = invoice.dateFormat,
                showItemDescription = invoice.showItemDescription,
                showItemDiscount = invoice.showItemDiscount,
                internationalNumbering = invoice.internationalNumbering,
                roundOffMinor = invoice.roundOffMinor,
                paymentMethod = invoice.paymentDetails?.paymentMethod ?: PaymentMethod.NONE,
                accountNumber = invoice.paymentDetails?.accountNumber.orEmpty(),
                accountOwnerName = invoice.paymentDetails?.accountOwnerName.orEmpty(),
                bankName = invoice.paymentDetails?.bankName.orEmpty(),
                upiId = invoice.paymentDetails?.upiId.orEmpty(),
                additionalNotes = invoice.additionalNotes ?: invoice.notes.orEmpty(),
                termsAndConditions = invoice.termsAndConditions.orEmpty(),
                items = invoice.items.map { it.toUiItem() },
                taxRatePercent = invoice.items.firstOrNull()?.taxPercent?.roundToInt()
                    ?: currentInvoiceSettings.taxRatePercent
            )
            onReady()
        }
    }

    fun deleteInvoice(invoiceId: Long, onSuccess: () -> Unit) {
        viewModelScope.launch {
            try {
                val invoice = invoiceRepository.getInvoiceById(invoiceId) ?: return@launch
                invoiceRepository.deleteInvoice(invoice)
                if (_editingInvoiceId.value == invoiceId) startNewInvoice()
                onSuccess()
            } catch (error: Exception) {
                _saveError.value = error.message ?: "Could not delete the invoice."
            }
        }
    }

    suspend fun prepareInvoicePdf(invoice: InvoiceUiModel, templateId: String): String =
        withTimeoutOrNull(45_000L) {
            if (RemoteInvoiceTemplateStore.htmlFor(templateId) == null) {
                RemoteInvoiceTemplateStore.load()
                RemoteInvoiceTemplateStore.loadHtml(listOf(templateId)).getOrThrow()
            }
            val html = withContext(Dispatchers.Default) {
                val logo = platformActions.logoToBase64DataUri(invoice.organizationLogoPath)
                InvoiceHtmlRenderer.render(invoice, templateId, logo)
            }
            platformActions.createSharePdf(
                html,
                InvoiceHtmlRenderer.baseUrl(templateId),
                safePdfFileName(invoice.invoiceNumber)
            ).getOrThrow()
        } ?: error("PDF preparation timed out")

    private fun safePdfFileName(invoiceNumber: String): String {
        val safeNumber = invoiceNumber.replace(Regex("[^A-Za-z0-9._-]+"), "_")
            .trim('_', '.', '-').ifBlank { "invoice" }
        return "invoice_$safeNumber.pdf"
    }

    fun createInvoice(onSuccess: (Long) -> Unit) {
        if (_isSaving.value) return
        val state = _uiState.value
        val templateId = _draftTemplateId.value
        _isSaving.value = true
        _saveError.value = null
        viewModelScope.launch {
            try {
                val existing = editingInvoice
                val organization = Organization(
                    id = existing?.organizationId ?: 0L,
                    name = state.organizationName.trim(),
                    address = state.organizationAddress.trim(),
                    country = state.organizationCountry.trim().ifBlank { null },
                    email = state.organizationEmail.trim().ifBlank { null },
                    phone = state.organizationMobile.trim().ifBlank { null },
                    mobile = state.organizationMobile.trim().ifBlank { null },
                    taxNumber = state.organizationGstin.trim().uppercase().ifBlank { null },
                    gstin = state.organizationGstin.trim().uppercase().ifBlank { null },
                    authorityName = state.authorityName.trim().ifBlank { null },
                    authorityDesignation = state.authorityDesignation.trim().ifBlank { null },
                    logoPath = state.organizationLogoPath,
                    createdAt = existing?.organization?.createdAt ?: currentTimeMillis()
                )
                val organizationId = if (existing == null) {
                    organizationRepository.saveOrganization(organization)
                } else {
                    organizationRepository.updateOrganization(organization)
                    organization.id
                }

                val customer = Customer(
                    id = existing?.customerId ?: 0L,
                    name = state.customerName.trim(),
                    address = state.customerAddress.trim(),
                    country = state.customerCountry.trim().ifBlank { null },
                    email = state.customerEmail.trim().ifBlank { null },
                    phone = state.customerMobile.trim().ifBlank { null },
                    mobile = state.customerMobile.trim().ifBlank { null },
                    taxNumber = state.customerGstin.trim().uppercase().ifBlank { null },
                    gstin = state.customerGstin.trim().uppercase().ifBlank { null },
                    createdAt = existing?.customer?.createdAt ?: currentTimeMillis()
                )
                val customerId = if (existing == null) {
                    customerRepository.saveCustomer(customer)
                } else {
                    customerRepository.updateCustomer(customer)
                    customer.id
                }

                val calculation = state.calculation
                val invoice = (existing ?: Invoice(
                    invoiceNumber = state.invoiceNumber,
                    organizationId = organizationId,
                    customerId = customerId,
                    invoiceDate = parseDate(state.invoiceDate),
                    dueDate = parseDate(state.dueDate),
                    subtotalMinor = calculation.subtotalMinor,
                    taxAmountMinor = calculation.taxAmountMinor,
                    totalMinor = calculation.totalMinor
                )).copy(
                    invoiceNumber = state.invoiceNumber.trim(),
                    organizationId = organizationId,
                    customerId = customerId,
                    invoiceDate = parseDate(state.invoiceDate),
                    dueDate = parseDate(state.dueDate),
                    subtotalMinor = calculation.subtotalMinor,
                    discountMinor = calculation.discountMinor,
                    taxAmountMinor = calculation.taxAmountMinor,
                    totalMinor = calculation.totalMinor,
                    status = existing?.status ?: InvoiceStatus.DRAFT,
                    notes = state.additionalNotes.ifBlank { null },
                    invoiceType = state.invoiceType,
                    currencyCode = state.currencyCode,
                    currencySymbol = state.currencySymbol,
                    decimalPlaces = state.decimalPlaces,
                    deliveryState = state.deliveryState.ifBlank { null },
                    taxOption = if (state.invoiceType == InvoiceType.SIMPLE) TaxOption.NON_TAXABLE else state.taxOption,
                    dateFormat = state.dateFormat,
                    showItemDescription = state.invoiceType == InvoiceType.ADVANCED && state.showItemDescription,
                    showItemDiscount = state.invoiceType == InvoiceType.ADVANCED && state.showItemDiscount,
                    internationalNumbering = state.internationalNumbering,
                    roundOffMinor = calculation.roundOffMinor,
                    additionalNotes = state.additionalNotes.ifBlank { null },
                    termsAndConditions = state.termsAndConditions.ifBlank { null },
                    updatedAt = currentTimeMillis()
                )
                val payment = if (state.invoiceType == InvoiceType.ADVANCED) {
                    PaymentDetails(
                        invoiceId = existing?.id ?: 0L,
                        paymentMethod = state.paymentMethod,
                        accountNumber = state.accountNumber.ifBlank { null },
                        accountOwnerName = state.accountOwnerName.ifBlank { null },
                        bankName = state.bankName.ifBlank { null },
                        upiId = state.upiId.ifBlank { null }
                    )
                } else {
                    null
                }
                val invoiceId = if (existing == null) {
                    invoiceRepository.saveInvoice(invoice, calculation.items, payment)
                } else {
                    invoiceRepository.updateInvoice(invoice, calculation.items, payment)
                    existing.id
                }
                invoiceSettingsRepository.updateTemplate(templateId)
                draftChanged = false
                invoiceNumberEdited = false
                editingInvoice = null
                _editingInvoiceId.value = null
                _uiState.value = newState(InvoiceType.SIMPLE).copy(
                    invoiceNumber = nextInvoiceNumber(invoices.value, invoiceId)
                )
                onSuccess(invoiceId)
            } catch (error: Exception) {
                _saveError.value = error.message ?: "Could not save the invoice. Please try again."
            } finally {
                _isSaving.value = false
            }
        }
    }

    private fun newState(type: InvoiceType): CreateInvoiceUiState = CreateInvoiceUiState(
        invoiceType = type,
        organizationName = businessSettingsRepository.settings.value.name,
        organizationAddress = businessSettingsRepository.settings.value.address,
        organizationEmail = businessSettingsRepository.settings.value.email,
        organizationMobile = businessSettingsRepository.settings.value.phone,
        organizationLogoPath = businessSettingsRepository.settings.value.logoPath,
        invoiceNumber = "${currentInvoiceSettings.prefix}001",
        currencyCode = currentInvoiceSettings.currencyCode,
        currencySymbol = currentInvoiceSettings.currency.symbol,
        taxRatePercent = currentInvoiceSettings.taxRatePercent,
        taxOption = if (type == InvoiceType.ADVANCED) TaxOption.CGST_SGST else TaxOption.NON_TAXABLE
    )

    private fun nextInvoiceNumber(invoices: List<InvoiceUiModel>, savedId: Long = 0L): String {
        val nextId = maxOf(invoices.maxOfOrNull { it.id } ?: 0L, savedId) + 1L
        return "${currentInvoiceSettings.prefix}${nextId.toString().padStart(3, '0')}"
    }

}
