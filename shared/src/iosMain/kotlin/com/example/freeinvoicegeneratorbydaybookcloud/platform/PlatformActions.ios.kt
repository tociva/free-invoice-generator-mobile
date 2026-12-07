@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.example.freeinvoicegeneratorbydaybookcloud.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.interop.UIKitView
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUUID
import platform.Foundation.dataWithContentsOfFile
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIUserInterfaceStyleDark
import platform.UIKit.UIUserInterfaceStyleLight
import platform.UIKit.UIUserInterfaceStyleUnspecified
import platform.UIKit.UIImage
import platform.UIKit.UIImagePNGRepresentation
import platform.UIKit.UIImagePickerController
import platform.UIKit.UIImagePickerControllerDelegateProtocol
import platform.UIKit.UIImagePickerControllerOriginalImage
import platform.UIKit.UIImagePickerControllerSourceType
import platform.UIKit.UINavigationControllerDelegateProtocol
import platform.UIKit.UIViewController
import platform.PDFKit.PDFDocument
import platform.PDFKit.PDFView
import platform.darwin.NSObject
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

actual fun configurePlatformActions(): PlatformActions = IosPlatformActions()

@Composable
actual fun ApplyPlatformAppearance(dark: Boolean, followSystem: Boolean) {
    SideEffect {
        // The window trait also controls native pickers and the host status bar.
        UIApplication.sharedApplication.windows.forEach { window ->
            window.overrideUserInterfaceStyle = when {
                followSystem -> UIUserInterfaceStyleUnspecified
                dark -> UIUserInterfaceStyleDark
                else -> UIUserInterfaceStyleLight
            }
            window.rootViewController?.setNeedsStatusBarAppearanceUpdate()
        }
    }
}

private class IosPlatformActions : PlatformActions {
    override fun showToast(message: String) {
        println("Daybook: $message")
    }

    override fun exitApplication() {
        // iOS apps generally should not force-quit themselves.
    }

    override fun decodeLogo(path: String?): ImageBitmap? {
        if (path.isNullOrBlank()) return null
        val filePath = path.removePrefix("file://")
        val data = NSData.dataWithContentsOfFile(filePath) ?: return null
        return runCatching {
            Image.makeFromEncoded(nsDataToByteArray(data)).toComposeImageBitmap()
        }.getOrNull()
    }

    @OptIn(ExperimentalEncodingApi::class)
    override fun logoToBase64DataUri(path: String?): String {
        if (path.isNullOrBlank()) return ""
        val filePath = path.removePrefix("file://")
        val data = NSData.dataWithContentsOfFile(filePath) ?: return ""
        val encoded = Base64.encode(nsDataToByteArray(data))
        return "data:image/png;base64,$encoded"
    }

    override suspend fun createSharePdf(html: String, baseUrl: String, fileName: String): Result<String> =
        writePdfFile(html, baseUrl, fileName)

    override suspend fun savePreviewedPdf(filePath: String): String? =
        withContext(Dispatchers.Main) {
            val presenter = checkNotNull(topViewController()) { "Save to Files is unavailable" }
            val picker = UIDocumentPickerViewController(
                forExportingURLs = listOf(NSURL.fileURLWithPath(filePath)),
                asCopy = true
            )
            presenter.presentViewController(picker, true, null)
            null
        }

    override fun sharePdfFile(filePath: String) {
        val url = NSURL.fileURLWithPath(filePath)
        val controller = UIActivityViewController(listOf(url), null)
        val presenter = checkNotNull(topViewController()) { "Share sheet is unavailable" }
        controller.popoverPresentationController?.apply {
            sourceView = presenter.view
            sourceRect = presenter.view.bounds
        }
        presenter.presentViewController(controller, true, null)
    }

    override fun onDownloadSuccess(filePathOrUri: String) {
        showToast("Invoice saved successfully")
    }

    override fun onDownloadError() {
        showToast("Unable to save invoice")
    }

    override fun canShowDownloadNotification(): Boolean = false

    override fun requestDownloadNotificationPermission(onResult: (Boolean) -> Unit) {
        onResult(false)
    }

    private suspend fun writePdfFile(html: String, baseUrl: String, fileName: String): Result<String> =
        withContext(Dispatchers.Default) {
            runCatching {
                val directory = NSTemporaryDirectory() + "invoices/" + NSUUID().UUIDString + "/"
                check(NSFileManager.defaultManager.createDirectoryAtPath(directory, true, null, null))
                val filePath = directory + fileName
                try {
                    renderHtmlToPdfFile(html, baseUrl, filePath)
                } catch (error: Exception) {
                    NSFileManager.defaultManager.removeItemAtPath(directory, null)
                    throw error
                }
                filePath
            }
        }
}

private fun topViewController(): UIViewController? {
    var controller = UIApplication.sharedApplication.keyWindow?.rootViewController
    while (controller?.presentedViewController != null) {
        controller = controller.presentedViewController
    }
    return controller
}

@Composable
actual fun PdfDocumentView(
    filePath: String,
    modifier: Modifier,
    onReady: () -> Unit,
    onError: () -> Unit
) {
    val document = remember(filePath) { PDFDocument(NSURL.fileURLWithPath(filePath)) }
    LaunchedEffect(document) {
        if (document != null && document.pageCount > 0uL) onReady() else onError()
    }
    UIKitView(
        modifier = modifier,
        factory = {
            PDFView().apply {
                this.document = document
                autoScales = true
            }
        }
    )
}

@Composable
actual fun rememberImagePicker(onPicked: (String?) -> Unit): () -> Unit {
    val pickerHost = remember { IosImagePickerHost(onPicked) }
    return remember(pickerHost) { { pickerHost.launch() } }
}

private class IosImagePickerHost(
    private val onPicked: (String?) -> Unit
) {
    private var delegate: NSObject? = null

    fun launch() {
        val presenter = topViewController() ?: run {
            onPicked(null)
            return
        }
        val picker = UIImagePickerController().apply {
            sourceType = UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypePhotoLibrary
            allowsEditing = false
        }
        val pickerDelegate = object : NSObject(), UIImagePickerControllerDelegateProtocol,
            UINavigationControllerDelegateProtocol {
            override fun imagePickerController(
                picker: UIImagePickerController,
                didFinishPickingMediaWithInfo: Map<Any?, *>
            ) {
                val image = didFinishPickingMediaWithInfo[UIImagePickerControllerOriginalImage] as? UIImage
                val savedPath = image?.let { savePickedImage(it) }
                picker.dismissViewControllerAnimated(true, null)
                delegate = null
                onPicked(savedPath)
            }

            override fun imagePickerControllerDidCancel(picker: UIImagePickerController) {
                picker.dismissViewControllerAnimated(true, null)
                delegate = null
                onPicked(null)
            }
        }
        delegate = pickerDelegate
        picker.delegate = pickerDelegate
        presenter.presentViewController(picker, true, null)
    }

    private fun savePickedImage(image: UIImage): String? {
        val pngData = UIImagePNGRepresentation(image) ?: return null
        val directory = NSTemporaryDirectory() + "logos/"
        NSFileManager.defaultManager.createDirectoryAtPath(directory, true, null, null)
        val filePath = directory + "logo-${kotlin.random.Random.nextInt()}.png"
        return runCatching {
            writeBytesToFile(nsDataToByteArray(pngData), filePath)
            filePath
        }.getOrNull()
    }
}
