package com.example.freeinvoicegeneratorbydaybookcloud.ui.screens

import com.example.freeinvoicegeneratorbydaybookcloud.ui.viewmodel.parseInputLocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.datetime.LocalDate

class InvoiceFormValidationTest {
    @Test
    fun invalidInputDoesNotBecomeToday() {
        assertNull(parseInputLocalDate(""))
        assertNull(parseInputLocalDate("Feb 30, 2026"))
        assertNull(parseInputLocalDate("Bad 1, 2026"))
        assertEquals(LocalDate(2026, 12, 7), parseInputLocalDate("Dec 7, 2026"))
    }

    @Test
    fun dueDateMustBePresentAndCannotPrecedeInvoiceDate() {
        assertNotNull(dueDateError("Dec 7, 2026", ""))
        assertNotNull(dueDateError("Dec 7, 2026", "Dec 6, 2026"))
        assertNull(dueDateError("Dec 7, 2026", "Dec 7, 2026"))
        assertNull(dueDateError("Dec 31, 2026", "Jan 1, 2027"))
    }
}
