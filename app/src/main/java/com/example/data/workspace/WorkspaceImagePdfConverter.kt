package com.example.data.workspace

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.OutputStream
import java.io.File

/**
 * Optional export adapter: converts selected Workspace page images to a PDF stream.
 * The generated PDF is not written back into Workspace and is never used as the
 * canonical lesson source.
 */
object WorkspaceImagePdfConverter {

    suspend fun writePdf(
        context: Context,
        workspaceRoot: String,
        imageRelativePaths: List<String>,
        outputStream: OutputStream,
        maxPageWidthPx: Int = 1600,
        maxPageHeightPx: Int = 2400
    ) = withContext(Dispatchers.IO) {
        require(imageRelativePaths.isNotEmpty()) { "لا توجد صور صفحات لتحويلها إلى PDF." }
        require(maxPageWidthPx >= 320 && maxPageHeightPx >= 420) { "أبعاد صفحة PDF غير مناسبة." }

        val document = PdfDocument()
        try {
                imageRelativePaths.forEachIndexed { index, relativePath ->
                    val input = openWorkspaceImage(context, workspaceRoot, relativePath)
                        ?: throw IllegalStateException("صورة الصفحة غير موجودة: $relativePath")
                    val bytes = input.use { it.readBytes() }
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    require(bounds.outWidth > 0 && bounds.outHeight > 0) {
                        "ملف صورة الصفحة تالف: $relativePath"
                    }
                    val sample = generateSequence(1) { it * 2 }
                        .takeWhile {
                            bounds.outWidth / it > maxPageWidthPx ||
                                bounds.outHeight / it > maxPageHeightPx
                        }
                        .lastOrNull() ?: 1
                    val bitmap = BitmapFactory.decodeByteArray(
                        bytes,
                        0,
                        bytes.size,
                        BitmapFactory.Options().apply {
                            inSampleSize = sample
                            inPreferredConfig = Bitmap.Config.ARGB_8888
                        }
                    ) ?: throw IllegalStateException("تعذر فك ترميز صورة الصفحة: $relativePath")
    
                    try {
                        val pageInfo = PdfDocument.PageInfo.Builder(
                            bitmap.width.coerceAtLeast(1),
                            bitmap.height.coerceAtLeast(1),
                            index + 1
                        ).create()
                        val page = document.startPage(pageInfo)
                        page.canvas.drawColor(Color.WHITE)
                        page.canvas.drawBitmap(
                            bitmap,
                            null,
                            Rect(0, 0, pageInfo.pageWidth, pageInfo.pageHeight),
                            Paint(Paint.FILTER_BITMAP_FLAG)
                        )
                        document.finishPage(page)
                    } finally {
                        bitmap.recycle()
                    }
                }
                document.writeTo(outputStream)
                outputStream.flush()
        } finally {
            document.close()
        }
    }

    private fun openWorkspaceImage(
        context: Context,
        workspaceRoot: String,
        relativePath: String
    ) : java.io.InputStream? {
        return if (workspaceRoot.startsWith("safroot::") || UriIO.isTreeUri(workspaceRoot)) {
            val safRoot = if (workspaceRoot.startsWith("safroot::")) {
                workspaceRoot
            } else {
                "safroot::$workspaceRoot::"
            }
            val uri = DirectWorkspaceBinder.resolveSafPackageAssetUri(context, safRoot, relativePath)
                ?: return null
            context.contentResolver.openInputStream(uri)
        } else {
            UriIO.openInputStream(context, File(workspaceRoot, relativePath).absolutePath)
        }
    }
}
