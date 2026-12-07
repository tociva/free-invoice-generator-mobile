package com.example.freeinvoicegeneratorbydaybookcloud.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.freeinvoicegeneratorbydaybookcloud.data.template.BundledInvoiceTemplate
import com.example.freeinvoicegeneratorbydaybookcloud.platform.LocalPlatformActions
import com.example.freeinvoicegeneratorbydaybookcloud.platform.PdfDocumentView
import com.example.freeinvoicegeneratorbydaybookcloud.ui.components.DaybookTopBar
import com.example.freeinvoicegeneratorbydaybookcloud.ui.viewmodel.CreateInvoiceViewModel
import com.example.freeinvoicegeneratorbydaybookcloud.ui.viewmodel.InvoiceUiModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun InvoicePreviewScreen(
    invoiceId: Long,
    viewModel: CreateInvoiceViewModel,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val preferredTemplateId by viewModel.selectedTemplateId.collectAsStateWithLifecycle()
    var useOfflineTemplate by remember(invoiceId, preferredTemplateId) { mutableStateOf(false) }
    val templateId = if (useOfflineTemplate) BundledInvoiceTemplate.ID else preferredTemplateId
    var invoice by remember(invoiceId) { mutableStateOf<InvoiceUiModel?>(null) }
    var invoiceLoaded by remember(invoiceId) { mutableStateOf(false) }
    LaunchedEffect(viewModel, invoiceId) {
        viewModel.observePreviewInvoice(invoiceId).collect {
            invoice = it
            invoiceLoaded = true
        }
    }
    val currentInvoice = invoice
    val platform = LocalPlatformActions.current
    val snackbar = remember { SnackbarHostState() }
    var showDeleteConfirmation by remember { mutableStateOf(false) }

    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = { Text("Delete invoice?") },
            text = { Text("This permanently deletes the invoice and its items.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirmation = false
                    onDelete()
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) { Text("Cancel") }
            }
        )
    }

    // A changed invoice or template must never leave the previous PDF available for export.
    key(currentInvoice, templateId) {
        var attempt by remember { mutableIntStateOf(0) }
        val scope = rememberCoroutineScope()
        key(attempt) {
            var pdfPath by remember { mutableStateOf<String?>(null) }
            var error by remember { mutableStateOf<String?>(null) }
            var ready by remember { mutableStateOf(false) }
            var saving by remember { mutableStateOf(false) }

            LaunchedEffect(Unit) {
                if (currentInvoice == null) return@LaunchedEffect
                try {
                    pdfPath = viewModel.prepareInvoicePdf(currentInvoice, templateId)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    error = if (templateId == BundledInvoiceTemplate.ID) {
                        "Couldn't prepare the PDF. Try again."
                    } else {
                        "Couldn't prepare this PDF. Try again or use the offline template."
                    }
                }
            }

            val file = pdfPath
            val canExport = file != null && ready && error == null && !saving
            Scaffold(
                topBar = {
                    DaybookTopBar(
                        title = "PDF preview",
                        onNavigationClick = onBack,
                        actions = {
                            IconButton(onClick = onEdit, enabled = invoice != null && !saving) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit invoice")
                            }
                            IconButton(
                                onClick = { showDeleteConfirmation = true },
                                enabled = invoice != null && !saving
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete invoice")
                            }
                        }
                    )
                },
                snackbarHost = { SnackbarHost(snackbar) },
                bottomBar = {
                    Surface(shadowElevation = 4.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    if (file != null && !saving) {
                                        saving = true
                                        scope.launch {
                                            try {
                                                platform.savePreviewedPdf(file)?.let {
                                                    platform.onDownloadSuccess(it)
                                                }
                                            } catch (cancelled: CancellationException) {
                                                throw cancelled
                                            } catch (_: Exception) {
                                                snackbar.showSnackbar("Couldn't save the PDF. Try again.")
                                            } finally {
                                                saving = false
                                            }
                                        }
                                    }
                                },
                                enabled = canExport,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(if (saving) "Saving…" else "Save PDF")
                            }
                            Button(
                                onClick = {
                                    if (file != null) {
                                        try {
                                            platform.sharePdfFile(file)
                                        } catch (_: Exception) {
                                            scope.launch {
                                                snackbar.showSnackbar("Couldn't share the PDF. Try again.")
                                            }
                                        }
                                    }
                                },
                                enabled = canExport,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Share PDF")
                            }
                        }
                    }
                }
            ) { padding ->
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    val message = error
                    when {
                        invoiceLoaded && currentInvoice == null -> Text("Invoice not found")
                        message != null -> Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(message)
                            Button(onClick = { attempt++ }) { Text("Retry") }
                            if (templateId != BundledInvoiceTemplate.ID) {
                                TextButton(onClick = { useOfflineTemplate = true }) { Text("Use Modern Teal offline") }
                            }
                        }
                        file != null -> PdfDocumentView(
                            filePath = file,
                            modifier = Modifier.fillMaxSize(),
                            onReady = { ready = true },
                            onError = { error = "Couldn't open the generated PDF. Try again." }
                        )
                        else -> Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator()
                            Text("Preparing PDF…")
                        }
                    }
                }
            }
        }
    }
}
