package com.example.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.LayoutDirection
import com.example.data.workspace.BookIndexIntakeDraft
import com.example.data.workspace.BookMetadataMapper
import com.example.data.workspace.IndexDiscoveryMethod
import com.example.data.workspace.IndexSourceLayout
import com.example.data.workspace.PdfConversionFailureKind
import com.example.data.workspace.PdfImageRenderProfile
import com.example.model.PdfBookInfo
import com.example.ui.components.BookIndexReviewScreen
import com.example.ui.theme.EduMiniTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-port")
class BookRegistrationScreenUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun compactPhoneLayoutShowsRegistrationSummaryAll4QualityOptionsGroupedMetadataAndConflictFix() {
        val pdfInfo = PdfBookInfo(
            fileName = "arabic_part2_4th.pdf",
            storedPdfPath = "/tmp/arabic_part2_4th.pdf",
            totalPages = 122,
            sha256 = "a".repeat(64),
            fileSizeBytes = 14_500_000L,
            pageWidthPoints = 595f,
            pageHeightPoints = 842f,
            maxPageWidthPoints = 595f,
            maxPageHeightPoints = 842f,
            hasMixedPageSizes = false
        )
        var reviewState by mutableStateOf(
            BookIndexReviewUiState(
                pdfInfo = pdfInfo,
                draft = BookIndexIntakeDraft(
                    sourceFileName = pdfInfo.fileName,
                    sourceSha256 = pdfInfo.sha256,
                    totalPdfPages = pdfInfo.totalPages,
                    bookTitle = "arabic_part2_4th",
                    gradeKey = "",
                    gradeName = "",
                    subjectKey = "",
                    subjectName = "",
                    editionKey = "2026",
                    sourceLayout = IndexSourceLayout.SINGLE_PART_FILE,
                    partKey = "P02",
                    sourceLayoutEvidence = "الجزء الأول",
                    discoveryMethod = IndexDiscoveryMethod.BUILT_IN_TEMPLATE
                ),
                coverPreviewPath = "/tmp/cover.png",
                isRegistrationStage = true,
                isRegistered = false,
                renderProfile = PdfImageRenderProfile.STANDARD,
                resumableSummary = ResumableConversionUiSummary(
                    validImagesCount = 18,
                    totalPages = 122,
                    lastFailedPdfPage = 19,
                    profile = PdfImageRenderProfile.STANDARD
                ),
                conversionOutcome = BookConversionOutcomeUiState(
                    failureKind = PdfConversionFailureKind.PARTIAL_CONVERSION,
                    title = "اكتمل التحويل جزئياً (18 من 122)",
                    summary = "توقف التحويل عند صفحة PDF رقم 19. تم حفظ والتحقق من 18 صورة وبقيت 104 صفحة.",
                    nextActionHint = "تم حفظ 18 صورة صالحة مؤقتاً. يمكنك استكمال الصفحات المتبقية.",
                    completedPages = 18,
                    totalPages = 122,
                    remainingPages = 104,
                    failedPdfPage = 19,
                    technicalDetails = "page=19/122, cause=IndexOutOfBoundsException"
                )
            )
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    BookIndexReviewScreen(
                        state = reviewState,
                        isBusy = false,
                        onUpdateDraft = { transform ->
                            reviewState = reviewState.copy(draft = transform(reviewState.draft))
                        },
                        onRetryAiDiscovery = {},
                        onPreviewPdf = {},
                        onApproveAndSplit = {},
                        onRegisterBookOnly = {},
                        onClearConversionOutcome = {
                            reviewState = reviewState.copy(conversionOutcome = null)
                        },
                        onSelectRenderProfile = { profile ->
                            reviewState = reviewState.copy(renderProfile = profile)
                        },
                        availableGrades = BookMetadataMapper.allGrades(),
                        availableSubjects = BookMetadataMapper.allSubjects(),
                        availableComponentsBySubject = mapOf("ARAB" to mapOf("GRAMMAR" to "النحو")),
                        onClose = {}
                    )
                }
            }
        }

        // Registration title replaces index review title and hides raw internal identifiers
        composeRule.onNodeWithText("تسجيل الكتاب وإعداد الصفحات").assertIsDisplayed()
        composeRule.onAllNodesWithText("مراجعة وتعديل فهرس الكتاب").assertCountEquals(0)
        composeRule.onAllNodesWithText("BUILT_IN_TEMPLATE", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("sourceLayoutEvidence", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("cover.png", substring = true).assertCountEquals(0)

        // Outcome card & partial resume CTA visible on phone width
        composeRule.onNodeWithTag("book_conversion_outcome_card").assertIsDisplayed()
        composeRule.onNodeWithTag("book_conversion_retry_button")
            .assertIsDisplayed()
            .assertTextContains("استكمال التحويل (18/122)")
        composeRule.onNodeWithTag("book_register_images_only_button")
            .assertTextContains("استكمال التحويل (18/122)")

        // PDF Source summary + filename smart suggestion
        composeRule.onNodeWithTag("pdf_source_summary_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("book_cover_large_preview").assertIsDisplayed()
        composeRule.onNodeWithTag("book_cover_metadata_summary").assertIsDisplayed()
        composeRule.onNodeWithTag("apply_filename_suggestion_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("G04", reviewState.draft.gradeKey)
        assertEquals("ARAB", reviewState.draft.subjectKey)
        assertEquals("P02", reviewState.draft.partKey)

        // Render quality dropdown opens all 4 profiles and updates selected profile + compact summary
        composeRule.onNodeWithTag("pdf_render_settings_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("pdf_render_selected_summary").assertIsDisplayed()
        composeRule.onNodeWithTag("pdf_render_profile_dropdown").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pdf_render_profile_economy").assertIsDisplayed()
        composeRule.onNodeWithTag("pdf_render_profile_standard").assertIsDisplayed()
        composeRule.onNodeWithTag("pdf_render_profile_high").assertIsDisplayed()
        composeRule.onNodeWithTag("pdf_render_profile_maximum").performClick()
        composeRule.waitForIdle()
        assertEquals(PdfImageRenderProfile.MAXIMUM, reviewState.renderProfile)

        // Compact metadata card uses dropdowns; grouped grades subheadings appear inside grade dropdown
        composeRule.onNodeWithTag("book_index_review_lazy_list")
            .performScrollToNode(hasTestTag("review_book_metadata_card"))
        composeRule.onNodeWithTag("review_grade_dropdown").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("المرحلة الأساسية (1–9)").assertIsDisplayed()
        composeRule.onNodeWithText("المرحلة الثانوية (10–12)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("review_grade_pill_G07").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("G07", reviewState.draft.gradeKey)
        composeRule.onNodeWithTag("review_subject_dropdown").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("review_component_dropdown").performScrollTo().assertIsDisplayed()

        // Conflict warning appears if evidence says الجزء الأول while P02 is selected
        reviewState = reviewState.copy(
            draft = reviewState.draft.copy(sourceLayout = IndexSourceLayout.SINGLE_PART_FILE, partKey = "P02", sourceLayoutEvidence = "الجزء الأول")
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("book_index_review_lazy_list")
            .performScrollToNode(hasTestTag("review_layout_parts_card"))
        composeRule.onNodeWithTag("review_layout_dropdown").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("registration_conflict_warning_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("apply_conflict_evidence_fix_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(reviewState.draft.sourceLayoutEvidence.contains("الجزء الثاني"))
    }
}
