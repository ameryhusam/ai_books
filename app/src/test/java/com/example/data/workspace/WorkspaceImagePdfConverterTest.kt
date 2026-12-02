package com.example.data.workspace

import android.content.Context
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import android.util.Base64
import java.io.File
import java.io.FileOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlinx.coroutines.runBlocking

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WorkspaceImagePdfConverterTest {
    @Test
    fun requestPdfContainsExactlySelectedImagesInOrderAndIsNotPersisted() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val root = File(context.cacheDir, "workspace-pdf-converter-${System.nanoTime()}").apply { mkdirs() }
        try {
            val bookPath = "G07/2026/SCI/P01"
            (1..2).forEach { page ->
                val image = File(root, "$bookPath/$page.png").apply { parentFile?.mkdirs() }
                val bitmap = Bitmap.createBitmap(12 + page, 16 + page, Bitmap.Config.ARGB_8888)
                try {
                    FileOutputStream(image).use { output ->
                        check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
                    }
                } finally {
                    bitmap.recycle()
                }
            }

            val payload = WorkspaceImagePdfConverter.createRequestPayload(
                context = context,
                workspaceRoot = root.absolutePath,
                imageRelativePaths = listOf("$bookPath/2.png", "$bookPath/1.png")
            )
            val pdfBytes = Base64.decode(payload.base64, Base64.DEFAULT)
            PDFBoxResourceLoader.init(context)
            val document = PDDocument.load(pdfBytes)
            try {
                assertEquals(2, document.numberOfPages)

                // The caller deliberately supplies page 2 before page 1. Distinct source
                // dimensions let this test verify actual PDF page order, not just page count.
                val firstPage = document.getPage(0).mediaBox
                val secondPage = document.getPage(1).mediaBox
                assertEquals(14f, firstPage.width, 0.1f)
                assertEquals(18f, firstPage.height, 0.1f)
                assertEquals(13f, secondPage.width, 0.1f)
                assertEquals(17f, secondPage.height, 0.1f)
            } finally {
                document.close()
            }
            assertEquals(pdfBytes.size, payload.byteCount)
            assertEquals(64, payload.sha256.length)
            assertTrue(pdfBytes.copyOfRange(0, 5).toString(Charsets.US_ASCII) == "%PDF-")
            assertEquals(setOf("1.png", "2.png"), File(root, bookPath).listFiles()!!.map { it.name }.toSet())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun oversizedRequestPdfIsRejectedWithImageModeGuidance() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val root = File(context.cacheDir, "workspace-pdf-limit-${System.nanoTime()}").apply { mkdirs() }
        try {
            val bookPath = "G07/2026/SCI/P01"
            val image = File(root, "$bookPath/1.png").apply { parentFile?.mkdirs() }
            val bitmap = Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888)
            try {
                FileOutputStream(image).use { output -> check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) }
            } finally {
                bitmap.recycle()
            }
            val failure = runCatching {
                WorkspaceImagePdfConverter.createRequestPayload(
                    context = context,
                    workspaceRoot = root.absolutePath,
                    imageRelativePaths = listOf("$bookPath/1.png"),
                    maxBytes = 1
                )
            }.exceptionOrNull()
            assertTrue(failure is IllegalArgumentException)
            assertTrue(failure?.message.orEmpty().contains("إرفاق الصور"))
        } finally {
            root.deleteRecursively()
        }
    }
}
