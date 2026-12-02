package com.example.data.workspace

import android.content.Context
import android.util.Base64
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.OutputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.io.File

/**
 * Optional export adapter: converts selected Workspace page images to a PDF stream.
 * The generated PDF is not written back into Workspace and is never used as the
 * canonical lesson source.
 */
data class WorkspaceLessonPdfPayload(
    val base64: String,
    val sha256: String,
    val byteCount: Int
)

object WorkspaceImagePdfConverter {

    private class BoundedByteArrayOutputStream(
        private val maxBytes: Int
    ) : ByteArrayOutputStream() {
        override fun write(value: Int) {
            require(count < maxBytes) { "تجاوز PDF المؤقت الحد الأقصى للحجم قبل اكتمال إنشائه." }
            super.write(value)
        }

        override fun write(buffer: ByteArray, offset: Int, length: Int) {
            require(length >= 0 && count.toLong() + length <= maxBytes.toLong()) {
                "تجاوز PDF المؤقت الحد الأقصى للحجم قبل اكتمال إنشائه."
            }
            super.write(buffer, offset, length)
        }
    }


    /**
     * Builds one temporary PDF from exactly the supplied Workspace images, in order.
     * The result remains an in-memory request artifact and is never written to Workspace.
     */
    suspend fun createRequestPayload(
        context: Context,
        workspaceRoot: String,
        imageRelativePaths: List<String>,
        maxBytes: Int = 18 * 1024 * 1024
    ): WorkspaceLessonPdfPayload {
        require(maxBytes > 0) { "حد حجم PDF غير صالح." }
        val bytes = BoundedByteArrayOutputStream(maxBytes).use { output ->
            writePdf(context, workspaceRoot, imageRelativePaths, output)
            output.toByteArray()
        }
        require(bytes.isNotEmpty()) { "تعذر إنشاء PDF من صور الدرس المحددة." }
        require(bytes.size <= maxBytes) {
            "حجم PDF الناتج (${bytes.size / (1024 * 1024)} MB) يتجاوز الحد المحلي ${maxBytes / (1024 * 1024)} MB؛ قلّص نطاق الدرس أو استخدم إرفاق الصور."
        }
        val signature = bytes.copyOfRange(0, minOf(bytes.size, 5)).toString(Charsets.US_ASCII)
        require(signature == "%PDF-") { "الملف الناتج ليس PDF صالحاً." }
        val hash = MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }
        return WorkspaceLessonPdfPayload(
            base64 = Base64.encodeToString(bytes, Base64.NO_WRAP),
            sha256 = hash,
            byteCount = bytes.size
        )
    }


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
