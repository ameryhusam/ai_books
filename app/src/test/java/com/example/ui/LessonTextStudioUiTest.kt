package com.example.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.LayoutDirection
import com.example.model.LessonRef
import com.example.model.LessonTextExtractionStatus
import com.example.model.LessonTextRecord
import com.example.model.LessonTextSyncStatus
import com.example.model.QuestionDifficulty
import com.example.model.TaskType
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.EduMiniTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LessonTextStudioUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun studioDisplaysGenerationSourceBadgeAndPendingSyncRetryButton() {
        var syncClicks = 0
        val lesson = LessonRef(
            grade = "G04",
            rootPath = "",
            bookKey = "ARAB",
            bookTitle = "اللغة العربية",
            subjectKey = "ARAB",
            unitKey = "u1",
            unitTitle = "الوحدة الأولى",
            lessonKey = "l1",
            title = "الدرس الأول",
            workspaceId = "ws-ui-1"
        )
        val storedRecord = LessonTextRecord(
            workspaceId = "ws-ui-1",
            gradeKey = "G04",
            bookKey = "ARAB",
            unitKey = "u1",
            lessonKey = "l1",
            lessonTitle = "الدرس الأول",
            content = "نص الدرس المحفوظ للعمل دون مساحة عمل.",
            extractionMethod = "ai_approved",
            sourcePdfHash = "",
            contentHash = "a".repeat(64),
            templateId = "prompt_lesson_text",
            version = 2,
            updatedAt = "2026-12-21T08:00:00Z",
            extractionStatus = LessonTextExtractionStatus.PARTIAL.id,
            missingPagesJson = """["14","15"]""",
            warningsJson = """["صفحات غير واضحة"]""",
            sourceType = "WORKSPACE_IMAGES",
            chunkCount = 3,
            syncStatus = LessonTextSyncStatus.PENDING_UPLOAD.id
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    StudioScreen(
                        selectedLesson = lesson,
                        task = TaskType.EXPLANATION,
                        questionCount = 5,
                        selectedQuestionTypeIds = listOf("mcq"),
                        questionLanguage = "ar",
                        questionStyle = "standard",
                        questionDifficulty = QuestionDifficulty.MEDIUM,
                        attachPdfPages = false,
                        sourceText = "",
                        extraInstructions = "",
                        generatedResult = "",
                        packageSourcePages = "",
                        lessonDrafts = emptyList(),
                        lessonPackages = emptyList(),
                        currentLessonTextContent = storedRecord.content,
                        currentLessonTextRecord = storedRecord,
                        activeGenerationSourceLabel = "نص الدرس المحفوظ في قاعدة البيانات",
                        pendingSyncCount = 2,
                        onSyncPendingCloud = { syncClicks++ },
                        isBusy = false,
                        onSelectTask = {},
                        onQuestionCountChange = {},
                        onQuestionTypesChange = {},
                        onQuestionLanguageChange = {},
                        onQuestionStyleChange = {},
                        onQuestionDifficultyChange = {},
                        onToggleAttachPdfPages = {},
                        onSourceChange = {},
                        onExtraChange = {},
                        onGeneratedResultChange = {},
                        onPackageSourcePagesChange = {},
                        onGenerate = {},
                        onSaveEditedDraft = {},
                        onSaveToQuestionBank = {},
                        onApproveDraft = {},
                        onLoadDraft = {},
                        onDeleteDraft = {},
                        onPickInteractivePackage = {},
                        onPreviewPackage = { _, _ -> },
                        onPublishPackage = {},
                        onDeletePackage = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("active_generation_source_chip").assertIsDisplayed()
        composeRule.onNodeWithText("المصدر الفعلي: نص الدرس المحفوظ في قاعدة البيانات").assertIsDisplayed()
        composeRule.onNodeWithTag("pending_sync_retry_button").assertIsDisplayed().performClick()
        assertEquals(1, syncClicks)

        // Switch to Source & Packages tab to verify stored lesson text metadata panel
        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_tab_source"))
        composeRule.onNodeWithTag("studio_tab_source").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("stored_lesson_text_status_panel"))
        composeRule.onNodeWithTag("stored_lesson_text_status_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("lesson_text_extraction_status_badge").assertIsDisplayed()
        composeRule.onNodeWithText("استخراج جزئي").assertIsDisplayed()
        composeRule.onNodeWithText("3 مقطع").assertIsDisplayed()
        composeRule.onNodeWithText("بانتظار المزامنة").assertIsDisplayed()
        composeRule.onNodeWithTag("lesson_text_missing_pages_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("reextract_lesson_text_button").assertIsDisplayed()
    }
}
