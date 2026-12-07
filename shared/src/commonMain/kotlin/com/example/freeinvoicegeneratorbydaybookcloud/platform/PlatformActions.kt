package com.example.freeinvoicegeneratorbydaybookcloud.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap

interface PlatformActions {
    fun showToast(message: String)
    fun exitApplication()
    fun decodeLogo(path: String?): ImageBitmap?
    fun logoToBase64DataUri(path: String?): String
    suspend fun createSharePdf(html: String, baseUrl: String, fileName: String): Result<String>
    suspend fun savePreviewedPdf(filePath: String): String?
    fun sharePdfFile(filePath: String)
    fun onDownloadSuccess(filePathOrUri: String)
    fun onDownloadError()
    fun canShowDownloadNotification(): Boolean
    fun requestDownloadNotificationPermission(onResult: (Boolean) -> Unit)
}

val LocalPlatformActions = staticCompositionLocalOf<PlatformActions> {
    error("PlatformActions not provided")
}

@Composable
expect fun PdfDocumentView(
    filePath: String,
    modifier: Modifier,
    onReady: () -> Unit,
    onError: () -> Unit
)

@Composable
expect fun rememberImagePicker(onPicked: (String?) -> Unit): () -> Unit

expect fun configurePlatformActions(): PlatformActions

@Composable
expect fun ApplyPlatformAppearance(dark: Boolean, followSystem: Boolean)
