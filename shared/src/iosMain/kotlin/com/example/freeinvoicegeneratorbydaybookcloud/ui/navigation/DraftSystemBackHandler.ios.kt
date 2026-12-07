package com.example.freeinvoicegeneratorbydaybookcloud.ui.navigation

import androidx.compose.runtime.Composable

@Composable
internal actual fun DraftSystemBackHandler(enabled: Boolean, onBack: () -> Unit) {
    // This Compose host has no system back button. The toolbar uses the same exit guard.
}
