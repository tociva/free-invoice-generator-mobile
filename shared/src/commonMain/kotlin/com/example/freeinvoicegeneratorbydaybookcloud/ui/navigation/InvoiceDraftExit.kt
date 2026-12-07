package com.example.freeinvoicegeneratorbydaybookcloud.ui.navigation

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import com.example.freeinvoicegeneratorbydaybookcloud.ui.viewmodel.CreateInvoiceViewModel

@Composable
internal fun invoiceDraftExit(
    viewModel: CreateInvoiceViewModel,
    active: Boolean,
    onExit: () -> Unit
): () -> Unit {
    var confirmDiscard by remember { mutableStateOf(false) }
    val discard = {
        confirmDiscard = false
        onExit()
        viewModel.startNewInvoice()
    }
    val requestExit = {
        if (viewModel.hasDraftChanges()) confirmDiscard = true else discard()
    }
    DraftSystemBackHandler(active && !confirmDiscard, requestExit)
    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("Discard invoice changes?") },
            text = { Text("Your changes from this session will be lost.") },
            confirmButton = {
                TextButton(onClick = discard) {
                    Text("Discard changes", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDiscard = false }) {
                    Text("Keep editing")
                }
            }
        )
    }
    return requestExit
}

@Composable
internal expect fun DraftSystemBackHandler(enabled: Boolean, onBack: () -> Unit)
