package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.workspace.DirectWorkspaceBinder
import com.example.data.workspace.UriIO
import com.example.data.workspace.WorkspaceImagePdfConverter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.io.File

/**
 * Reads the canonical numbered page images directly from Workspace.
 * PDF page ranges are converted to image paths by the Room projection; no
 * lesson PDF or text sidecar is needed by the reading surface.
 */
@Composable
fun LessonPageImageViewer(
    workspaceRoot: String,
    imageRelativePaths: List<String>,
    title: String,
    modifier: Modifier = Modifier,
    viewerMinHeight: Dp = 220.dp,
    viewerMaxHeight: Dp = 620.dp
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var exportMessage by remember(workspaceRoot, imageRelativePaths) { mutableStateOf<String?>(null) }
    val pdfExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { destination ->
        if (destination != null) {
            coroutineScope.launch {
                val result = runCatching {
                    val output = context.contentResolver.openOutputStream(destination)
                        ?: error("تعذر فتح ملف PDF الناتج للكتابة.")
                    output.use {
                        WorkspaceImagePdfConverter.writePdf(
                            context = context,
                            workspaceRoot = workspaceRoot,
                            imageRelativePaths = imageRelativePaths,
                            outputStream = it
                        )
                    }
                }
                exportMessage = result.fold(
                    onSuccess = { "تم تصدير صفحات الدرس إلى PDF." },
                    onFailure = { "تعذر تصدير PDF: ${it.message ?: "خطأ غير معروف"}" }
                )
            }
        }
    }
    var pageIndex by remember(workspaceRoot, imageRelativePaths) { mutableIntStateOf(0) }
    var bitmap by remember(workspaceRoot, imageRelativePaths, pageIndex) { mutableStateOf<Bitmap?>(null) }
    var errorText by remember(workspaceRoot, imageRelativePaths, pageIndex) { mutableStateOf<String?>(null) }

    LaunchedEffect(workspaceRoot, imageRelativePaths, pageIndex) {
        bitmap = null
        errorText = null
        val relative = imageRelativePaths.getOrNull(pageIndex)
        if (relative == null) {
            errorText = "لا توجد صور صفحات مرتبطة بهذا الدرس."
            return@LaunchedEffect
        }
        val decoded = withContext(Dispatchers.IO) {
            runCatching {
                val safRoot = when {
                    workspaceRoot.startsWith("safroot::") -> workspaceRoot
                    UriIO.isTreeUri(workspaceRoot) -> "safroot::$workspaceRoot::"
                    else -> null
                }
                val stream = if (safRoot != null) {
                    val uri = DirectWorkspaceBinder.resolveSafPackageAssetUri(context, safRoot, relative)
                        ?: error("تعذر العثور على صورة الصفحة.")
                    context.contentResolver.openInputStream(uri)
                } else {
                    UriIO.openInputStream(context, File(workspaceRoot, relative).absolutePath)
                } ?: error("تعذر فتح صورة الصفحة.")
                val bytes = stream.use { it.readBytes() }
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                val sample = generateSequence(1) { it * 2 }
                    .takeWhile { bounds.outWidth / it > 1800 || bounds.outHeight / it > 2600 }
                    .lastOrNull() ?: 1
                BitmapFactory.decodeByteArray(
                    bytes,
                    0,
                    bytes.size,
                    BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.RGB_565
                    }
                )
            }.getOrNull()
        }
        bitmap = decoded
        if (decoded == null) errorText = "تعذر تحميل صورة الصفحة. تحقق من وجود الملف وسلامته."
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.Image, contentDescription = null)
                    Text(title, style = MaterialTheme.typography.titleSmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (imageRelativePaths.isNotEmpty()) {
                        Text("${pageIndex + 1} / ${imageRelativePaths.size}", style = MaterialTheme.typography.labelMedium)
                        TextButton(
                            onClick = {
                                val safeName = title.replace(Regex("[\\\\/:*?\"<>|]"), "_")
                                    .take(80).ifBlank { "lesson" } + ".pdf"
                                exportMessage = null
                                pdfExportLauncher.launch(safeName)
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("lesson_images_export_pdf")
                        ) {
                            Text("تصدير PDF")
                        }
                    }
                }
            }
            exportMessage?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            }
            Surface(
                modifier = Modifier.fillMaxWidth().heightIn(min = viewerMinHeight, max = viewerMaxHeight),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                when {
                    bitmap != null -> Image(
                        bitmap = bitmap!!.asImageBitmap(),
                        contentDescription = "صفحة ${pageIndex + 1} من الدرس",
                        modifier = Modifier.fillMaxWidth(),
                        contentScale = ContentScale.Fit
                    )
                    errorText != null -> Text(
                        errorText!!,
                        modifier = Modifier.padding(20.dp),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    else -> Text("جارٍ تحميل الصفحة…", modifier = Modifier.padding(20.dp))
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = { if (pageIndex > 0) pageIndex-- },
                    enabled = pageIndex > 0,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("lesson_image_prev_page")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "الصفحة السابقة")
                }
                Text(
                    text = imageRelativePaths.getOrNull(pageIndex)?.substringAfterLast('/') ?: "لا توجد صفحات",
                    style = MaterialTheme.typography.labelSmall
                )
                IconButton(
                    onClick = { if (pageIndex < imageRelativePaths.lastIndex) pageIndex++ },
                    enabled = pageIndex < imageRelativePaths.lastIndex,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("lesson_image_next_page")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "الصفحة التالية")
                }
            }
        }
    }
}
