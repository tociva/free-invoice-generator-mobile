package com.example.freeinvoicegeneratorbydaybookcloud.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.example.freeinvoicegeneratorbydaybookcloud.ui.viewmodel.parseInputLocalDate

@Composable
internal fun rememberInvoiceFormValidation(): InvoiceFormValidation {
    val validation = remember { InvoiceFormValidation() }
    LaunchedEffect(validation.revealRequest) {
        val field = validation.revealRequest?.first ?: return@LaunchedEffect
        withFrameNanos { }
        validation.reveal(field)
    }
    return validation
}

@OptIn(ExperimentalFoundationApi::class)
internal class InvoiceFormValidation {
    private val scrollTargets = mutableMapOf<String, BringIntoViewRequester>()
    private val focusTargets = mutableMapOf<String, FocusRequester>()
    private var submitted by mutableStateOf(false)
    var revealRequest by mutableStateOf<Pair<String, Int>?>(null)
        private set

    fun error(message: String?): String? = message.takeIf { submitted }

    fun target(field: String, focus: Boolean = true): Modifier {
        val anchor = Modifier.bringIntoViewRequester(scrollTargets.getOrPut(field) { BringIntoViewRequester() })
        return if (focus) anchor.focusRequester(focusTargets.getOrPut(field) { FocusRequester() }) else anchor
    }

    fun submit(vararg errors: Pair<String, String?>, onValid: () -> Unit) {
        submitted = true
        val first = errors.firstOrNull { it.second != null }
        if (first == null) {
            onValid()
        } else {
            revealRequest = first.first to ((revealRequest?.second ?: 0) + 1)
        }
    }

    suspend fun reveal(field: String) {
        focusTargets[field]?.requestFocus()
        scrollTargets[field]?.bringIntoView()
    }
}

internal fun required(value: String, message: String): String? = message.takeIf { value.isBlank() }

internal fun dueDateError(issueDate: String, dueDate: String): String? {
    val due = parseInputLocalDate(dueDate) ?: return "Choose a due date."
    val issue = parseInputLocalDate(issueDate) ?: return null
    return "Choose a date on or after the invoice date.".takeIf { due < issue }
}
