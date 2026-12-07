package com.example.freeinvoicegeneratorbydaybookcloud.pdf

import com.example.freeinvoicegeneratorbydaybookcloud.data.template.BundledInvoiceTemplate
import com.example.freeinvoicegeneratorbydaybookcloud.domain.model.Customer
import com.example.freeinvoicegeneratorbydaybookcloud.domain.model.Invoice
import com.example.freeinvoicegeneratorbydaybookcloud.domain.model.InvoiceItem
import com.example.freeinvoicegeneratorbydaybookcloud.domain.model.Organization
import com.example.freeinvoicegeneratorbydaybookcloud.ui.screens.invoiceTemplateCatalog
import com.example.freeinvoicegeneratorbydaybookcloud.ui.viewmodel.toUiModel
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class BundledInvoiceTemplateTest {
    @Test
    fun modernTealIsSelectableAndRendersWithoutLoadingRemoteTemplates() {
        val template = invoiceTemplateCatalog(emptyList()).single()
        assertEquals(BundledInvoiceTemplate.ID, template.id)
        assertEquals("about:blank", InvoiceHtmlRenderer.baseUrl(template.id))
        val invoice = Invoice(
            invoiceNumber = "INV-001",
            organizationId = 0L,
            customerId = 0L,
            invoiceDate = 1_797_000_000_000L,
            dueDate = 1_798_000_000_000L,
            subtotalMinor = 12500,
            taxAmountMinor = 0,
            totalMinor = 12500,
            organization = Organization(name = "North & Pine", address = "12 Market Street\nSample City"),
            customer = Customer(name = "Sample Client"),
            additionalNotes = "Thank you for your business.",
            items = listOf(
                InvoiceItem(
                    name = "Design & consulting",
                    quantity = 2.0,
                    unitPriceMinor = 6250,
                    lineSubtotalMinor = 12500,
                    taxAmountMinor = 0,
                    totalMinor = 12500
                )
            )
        )
        val html = InvoiceHtmlRenderer.render(invoice.toUiModel(), template.id, logoSrc = "")
        assertContains(html, "North &amp; Pine")
        assertContains(html, "Design &amp; consulting")
        assertContains(html, "$125.00")
        assertContains(html, "Thank you for your business.")
        assertFalse(html.contains("[["))
        assertFalse(Regex("""https?://|@import|<script""").containsMatchIn(html))
    }
}
