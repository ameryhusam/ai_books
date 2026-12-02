package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.data.workspace.RoomBookIndexProjection
import com.example.ui.theme.EduMiniTheme
import java.io.File
import java.io.FileOutputStream
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BookTocImageSelectorTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var workspaceRoot: File? = null

    @After
    fun cleanUp() {
        workspaceRoot?.deleteRecursively()
    }

    @Test
    fun onePagePdfShowsNoContentPageStateWithoutCrashing() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        workspaceRoot = File(context.cacheDir, "toc_selector_single_${System.nanoTime()}")
            .apply { mkdirs() }

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    BookTocImageSelector(
                        workspaceRoot = workspaceRoot!!.absolutePath,
                        bookRelativePath = "G07/2026/SCI",
                        totalPdfPages = 1,
                        startPage = "",
                        endPage = "",
                        onRangeChanged = { _, _ -> }
                    )
                }
            }
        }

        composeRule.onNodeWithText("لا توجد صفحات محتوى بعد صفحة الغلاف").assertIsDisplayed()
        composeRule.onNodeWithText("لا توجد صفحات محتوى قابلة للعرض بعد الغلاف.").assertIsDisplayed()
        composeRule.onNodeWithTag("toc_image_previous_page").assertIsNotEnabled()
        composeRule.onNodeWithTag("toc_image_next_page").assertIsNotEnabled()
        composeRule.onNodeWithTag("toc_set_start_page").assertIsNotEnabled()
        composeRule.onNodeWithTag("toc_set_end_page").assertIsNotEnabled()
    }

    @Test
    fun navigationAndRangeSelectionUsePdfPageNumbersAndSkipCoverImage() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val root = File(context.cacheDir, "toc_selector_pages_${System.nanoTime()}")
            .apply { mkdirs() }
        workspaceRoot = root
        val bookRelativePath = "G07/2026/SCI"
        (2..3).forEach { pdfPage ->
            val relativePath = requireNotNull(
                RoomBookIndexProjection.pageImageRelativePath(bookRelativePath, pdfPage)
            )
            val image = File(root, relativePath).apply { parentFile?.mkdirs() }
            val bitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
            try {
                FileOutputStream(image).use { output ->
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
                }
            } finally {
                bitmap.recycle()
            }
        }

        var selectedRange: Pair<String, String>? = null
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    BookTocImageSelector(
                        workspaceRoot = root.absolutePath,
                        bookRelativePath = bookRelativePath,
                        totalPdfPages = 3,
                        startPage = "",
                        endPage = "",
                        onRangeChanged = { start, end -> selectedRange = start to end }
                    )
                }
            }
        }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithContentDescription("صورة صفحة PDF 2")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("صفحة PDF 2 من 3").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("صورة صفحة PDF 2").assertIsDisplayed()

        composeRule.onNodeWithTag("toc_image_next_page").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithContentDescription("صورة صفحة PDF 3")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("صفحة PDF 3 من 3").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("صورة صفحة PDF 3").assertIsDisplayed()

        composeRule.onNodeWithTag("toc_set_start_page").performClick()
        assertEquals("3" to "3", selectedRange)
        composeRule.onNodeWithTag("toc_set_end_page").performClick()
        assertEquals("3" to "3", selectedRange)
    }
}
