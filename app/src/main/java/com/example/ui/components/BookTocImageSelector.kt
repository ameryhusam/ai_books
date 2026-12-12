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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.workspace.RoomBookIndexProjection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Browses the already-registered page-image archive and lets the reviewer mark
 * the inclusive TOC PDF-page range. It stores only the two range values; page
 * images remain ordinary Workspace files and no per-page Room rows are created.
 */
@Composable
fun BookTocImageSelector(
    workspaceRoot: String,
    bookRelativePath: String,
    totalPdfPages: Int,
    startPage: String,
    endPage: String,
    onRangeChanged: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    // PDF page 1 is the cover; keep a safe sentinel page when the PDF has no content pages.
    val lastContentPage = totalPdfPages.coerceAtLeast(2)
    // Keep browsing position independent from draft range edits. Updating startPage after
    // tapping "set start" must not recreate this state and reset the preview to page 2.
    var currentPage by remember(workspaceRoot, bookRelativePath, totalPdfPages) {
        mutableIntStateOf(startPage.toIntOrNull()?.coerceIn(2, lastContentPage) ?: 2)
    }
    var jumpPageInput by remember(workspaceRoot, bookRelativePath, totalPdfPages, currentPage) {
        mutableStateOf(currentPage.toString())
    }
    var bitmap by remember(workspaceRoot, bookRelativePath, currentPage) {
        mutableStateOf<Bitmap?>(null)
    }
    var loadError by remember(workspaceRoot, bookRelativePath, currentPage) {
        mutableStateOf<String?>(null)
    }

    LaunchedEffect(workspaceRoot, bookRelativePath, currentPage, totalPdfPages) {
        bitmap = null
        loadError = null
        if (totalPdfPages < 2 || currentPage !in 2..totalPdfPages) {
            loadError = "لا توجد صفحات محتوى قابلة للعرض بعد الغلاف."
            return@LaunchedEffect
        }
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val relativePath = RoomBookIndexProjection.pageImageRelativePath(
                    bookRelativePath,
                    currentPage
                ) ?: error("لا توجد صورة مقابلة لصفحة PDF $currentPage.")
                val file = File(workspaceRoot, relativePath)
                require(file.isFile && file.length() > 0L) {
                    "صورة صفحة PDF $currentPage غير موجودة في مساحة العمل."
                }
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                require(bounds.outWidth > 0 && bounds.outHeight > 0) {
                    "تعذر قراءة أبعاد صورة صفحة PDF $currentPage."
                }
                // Pick the first power-of-two sample that keeps both dimensions within the UI budget.
                val sample = generateSequence(1) { it * 2 }.firstOrNull {
                    bounds.outWidth / it <= 1800 && bounds.outHeight / it <= 2600
                } ?: 1
                BitmapFactory.decodeFile(
                    file.absolutePath,
                    BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.RGB_565
                    }
                ) ?: error("تعذر فك ترميز صورة الصفحة.")
            }
        }
        bitmap = result.getOrNull()
        loadError = result.exceptionOrNull()?.message
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                "استعراض صور الكتاب وتحديد صفحات الفهرس",
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                if (totalPdfPages >= 2) "صفحة PDF $currentPage من $totalPdfPages"
                else "لا توجد صفحات محتوى بعد صفحة الغلاف",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp, max = 360.dp),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                when {
                    bitmap != null -> Image(
                        bitmap = bitmap!!.asImageBitmap(),
                        contentDescription = "صورة صفحة PDF $currentPage",
                        modifier = Modifier.fillMaxWidth(),
                        contentScale = ContentScale.Fit
                    )
                    loadError != null -> Text(
                        loadError.orEmpty(),
                        modifier = Modifier.padding(18.dp),
                        color = MaterialTheme.colorScheme.error
                    )
                    else -> Text("جارٍ تحميل صورة الصفحة…", modifier = Modifier.padding(18.dp))
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { currentPage = (currentPage - 1).coerceAtLeast(2) },
                    enabled = currentPage > 2,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("toc_image_previous_page")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "الصفحة السابقة")
                }
                Text(
                    "النطاق المحدد: ${startPage.ifBlank { "—" }} – ${endPage.ifBlank { "—" }}",
                    style = MaterialTheme.typography.labelMedium
                )
                IconButton(
                    onClick = { currentPage = (currentPage + 1).coerceAtMost(totalPdfPages) },
                    enabled = currentPage < totalPdfPages,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("toc_image_next_page")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "الصفحة التالية")
                }
            }
            if (totalPdfPages >= 2) {
                val parsedJump = jumpPageInput.toIntOrNull()
                val jumpValid = parsedJump != null && parsedJump in 2..totalPdfPages
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = jumpPageInput,
                        onValueChange = { jumpPageInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("انتقال إلى صفحة (2–$totalPdfPages)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = jumpPageInput.isNotEmpty() && !jumpValid,
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("toc_jump_page_input")
                    )
                    OutlinedButton(
                        onClick = {
                            if (parsedJump != null) {
                                currentPage = parsedJump.coerceIn(2, totalPdfPages)
                            }
                        },
                        enabled = jumpValid,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("toc_jump_page_button")
                    ) {
                        Text("انتقال")
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val start = currentPage
                        val end = endPage.toIntOrNull()?.coerceIn(start, totalPdfPages) ?: start
                        onRangeChanged(start.toString(), end.toString())
                    },
                    enabled = bitmap != null && totalPdfPages >= 2,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("toc_set_start_page")
                ) {
                    Text("تعيين بداية الفهرس")
                }
                OutlinedButton(
                    onClick = {
                        val end = currentPage
                        val start = startPage.toIntOrNull()?.coerceIn(2, end) ?: end
                        onRangeChanged(start.toString(), end.toString())
                    },
                    enabled = bitmap != null && totalPdfPages >= 2,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("toc_set_end_page")
                ) {
                    Text("تعيين نهاية الفهرس")
                }
            }
        }
    }
}
