package com.example.freeinvoicegeneratorbydaybookcloud.platform

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
actual fun PdfDocumentView(
    filePath: String,
    modifier: Modifier,
    onReady: () -> Unit,
    onError: () -> Unit
) {
    val currentOnReady by rememberUpdatedState(onReady)
    val currentOnError by rememberUpdatedState(onError)
    var pageCount by remember(filePath) { mutableIntStateOf(0) }
    LaunchedEffect(filePath) {
        try {
            pageCount = withContext(Dispatchers.IO) {
                readPdf(filePath) { it.pageCount }.also { check(it > 0) }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            currentOnError()
        }
    }

    if (pageCount == 0) {
        Box(modifier, contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(pageCount) { index ->
            val page by produceState<Bitmap?>(null, filePath, index) {
                try {
                    value = withContext(Dispatchers.IO) {
                        readPdf(filePath) { renderer ->
                            renderer.openPage(index).use { pdfPage ->
                                val scale = minOf(1600f / pdfPage.width, 2200f / pdfPage.height, 3f)
                                Bitmap.createBitmap(
                                    (pdfPage.width * scale).roundToInt().coerceAtLeast(1),
                                    (pdfPage.height * scale).roundToInt().coerceAtLeast(1),
                                    Bitmap.Config.ARGB_8888
                                ).apply {
                                    eraseColor(Color.WHITE)
                                    pdfPage.render(this, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                }
                            }
                        }
                    }
                    if (index == 0) currentOnReady()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    currentOnError()
                }
            }
            val bitmap = page
            if (bitmap == null) {
                Box(
                    Modifier.fillMaxWidth().aspectRatio(0.707f),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }
            } else {
                PdfPageImage(bitmap, "PDF page ${index + 1} of $pageCount")
            }
        }
    }
}

@Composable
private fun PdfPageImage(bitmap: Bitmap, description: String) {
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    var zoomed by remember { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val pageWidth = if (zoomed) maxWidth * 2 else maxWidth
        Box(Modifier.horizontalScroll(rememberScrollState(), enabled = zoomed)) {
            Image(
                bitmap = image,
                contentDescription = description,
                modifier = Modifier.width(pageWidth)
                    .aspectRatio(bitmap.width.toFloat() / bitmap.height)
                    .clickable(onClickLabel = if (zoomed) "Fit page" else "Zoom in") {
                        zoomed = !zoomed
                    }
            )
        }
    }
}

private inline fun <T> readPdf(filePath: String, block: (PdfRenderer) -> T): T {
    val descriptor = ParcelFileDescriptor.open(File(filePath), ParcelFileDescriptor.MODE_READ_ONLY)
    val renderer = try {
        PdfRenderer(descriptor)
    } catch (error: Exception) {
        descriptor.close()
        throw error
    }
    return renderer.use(block)
}
