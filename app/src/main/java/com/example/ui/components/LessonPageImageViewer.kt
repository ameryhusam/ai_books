package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.workspace.DirectWorkspaceBinder
import com.example.data.workspace.UriIO
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var pageIndex by remember(workspaceRoot, imageRelativePaths) { mutableIntStateOf(0) }
    var bitmap by remember(workspaceRoot, imageRelativePaths, pageIndex) { mutableStateOf<Bitmap?>(null) }
    var error by remember(workspaceRoot, imageRelativePaths, pageIndex) { mutableStateOf<String?>(null) }

    LaunchedEffect(workspaceRoot, imageRelativePaths, pageIndex) {
        bitmap = null
        error = null
        val relative = imageRelativePaths.getOrNull(pageIndex)
        if (relative == null) {
            error = "لا توجد صور صفحات مرتبطة بهذا الدرس."
            return@LaunchedEffect
        }
        val source = withContext(Dispatchers.IO) {
            runCatching {
                val stream = if (workspaceRoot.startsWith("safroot::")) {
                    val uri = DirectWorkspaceBinder.resolveSafPackageAssetUri(context, workspaceRoot, relative)
                        ?: error("تعذر العثور على صورة الصفحة في مساحة العمل.")
                    context.contentResolver.openInputStream(uri)
                } else {
                    UriIO.openInputStream(context, File(workspaceRoot, relative).absolutePath)
                } ?: error("صورة الصفحة غير موجودة: $relative")
                stream.use { input ->
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    input.mark(64 * 1024)
                    BitmapFactory.decodeStream(input, null, bounds)
                }
            }.getOrNull()
        }
        // Decode from a fresh stream after reading bounds; SAF providers are not required to support reset.
        val decoded = withContext(Dispatchers.IO) {
            runCatching {
                val relativePath = imageRelativePaths[pageIndex]
                val stream = if (workspaceRoot.startsWith("safroot::")) {
                    val uri = DirectWorkspaceBinder.resolveSafPackageAssetUri(context, workspaceRoot, relativePath)
                        ?: error("تعذر العثور على صورة الصفحة.")
                    context.contentResolver.openInputStream(uri)
                } else {
                    UriIO.openInputStream(context, File(workspaceRoot, relativePath).absolutePath)
                } ?: error("تعذر فتح صورة الصفحة.")
                stream.use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
        }
        bitmap = decoded
        if (decoded == null) error = "تعذر تحميل صورة الصفحة. تحقق من وجود الملف وسلامته."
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
                if (imageRelativePaths.isNotEmpty()) {
                    Text("${pageIndex + 1} / ${imageRelativePaths.size}", style = MaterialTheme.typography.labelMedium)
                }
            }
            Surface(
                modifier = Modifier.fillMaxWidth().heightIn(min = 220.dp, max = 620.dp),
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
                    error != null -> Text(
                        error!!,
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
                    modifier = Modifier.testTag("lesson_image_prev_page")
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
                    modifier = Modifier.testTag("lesson_image_next_page")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "الصفحة التالية")
                }
            }
        }
    }
}
