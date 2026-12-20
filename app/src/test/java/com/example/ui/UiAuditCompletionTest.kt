package com.example.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.LayoutDirection
import com.example.data.repository.QuestionResponseReviewRecord
import com.example.data.repository.ResponseGradingStatus
import com.example.model.BookRef
import com.example.model.LearnerProfile
import com.example.model.LearningProgressReport
import com.example.model.LessonRef
import com.example.model.ParentProctoringSummary
import com.example.model.ParentProgressSummary
import com.example.model.ParentSubjectSummary
import com.example.model.QuestionDifficulty
import com.example.model.QuestionType
import com.example.model.TaskCategory
import com.example.model.TaskType
import com.example.ui.components.EduGroupedTaskSelector
import com.example.ui.screens.LearningProgressReportCard
import com.example.ui.screens.ParentDashboardScreen
import com.example.ui.screens.QuestionBankScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.EduMiniTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UiAuditCompletionTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun studioShowsPdfPrivacyNoticeOnlyWhenAttachmentEnabled() {
        var attachPages by mutableStateOf(false)
        val lesson = LessonRef(
            grade = "G06",
            rootPath = "/tmp/ws",
            bookKey = "SCI_P01",
            bookTitle = "العلوم",
            subjectKey = "SCI",
            unitKey = "U01",
            unitTitle = "الوحدة الأولى",
            lessonKey = "L01",
            title = "الطاقة",
            printedPageStart = 1,
            printedPageEnd = 3,
            workspaceId = "ws_1"
        )
        val book = BookRef(
            bookKey = "SCI_P01",
            title = "العلوم",
            subjectKey = "SCI",
            relativePath = "G06/SCI_P01",
            schemaVersion = "edu.book_index.v3",
            lessonsCount = 1
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    StudioScreen(
                        selectedLesson = lesson,
                        workspaceBooks = listOf(book),
                        selectedBookKey = "SCI_P01",
                        workspaceLessons = listOf(lesson),
                        task = TaskType.EXPLANATION,
                        questionCount = 5,
                        selectedQuestionTypeIds = QuestionType.DEFAULT_GENERATION_IDS,
                        questionLanguage = "العربية",
                        questionStyle = "متنوعة",
                        questionDifficulty = QuestionDifficulty.MEDIUM,
                        attachPdfPages = attachPages,
                        sourceText = "",
                        extraInstructions = "",
                        generatedResult = "",
                        packageSourcePages = "",
                        lessonDrafts = emptyList(),
                        lessonPackages = emptyList(),
                        isBusy = false,
                        onBackToLibrary = {},
                        onSelectTask = {},
                        onQuestionCountChange = {},
                        onQuestionTypesChange = {},
                        onQuestionLanguageChange = {},
                        onQuestionStyleChange = {},
                        onQuestionDifficultyChange = {},
                        onToggleAttachPdfPages = { attachPages = !attachPages },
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

        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("studio_pdf_privacy_notice_banner").assertCountEquals(0)

        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("attach_lesson_images_checkbox"))
        composeRule.onNodeWithTag("attach_lesson_images_checkbox").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_pdf_privacy_notice_banner"))
        composeRule.onNodeWithTag("studio_pdf_privacy_notice_banner").assertIsDisplayed()
    }

    @Test
    fun groupedTaskSelectorShowsQuickCoreTasksDraftCountsAndCollapseToggle() {
        var selected by mutableStateOf(TaskType.EXPLANATION)
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        EduGroupedTaskSelector(
                            selectedTask = selected,
                            draftCountsByTask = mapOf(TaskType.EXPLANATION to 2, TaskType.QUESTIONS to 1),
                            onSelectTask = { selected = it }
                        )
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_quick_core_tasks").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_task_pill_questions").performClick()
        composeRule.waitForIdle()
        assertEquals(TaskType.QUESTIONS, selected)

        composeRule.onNodeWithTag("task_pill_explanation").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("task_category_toggle_${TaskCategory.EXPLANATION_LEARNING.id}")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("task_pill_explanation").assertCountEquals(0)
    }

    @Test
    fun questionBankPendingAlertNavigatesDirectlyToGradingTab() {
        val pending = QuestionResponseReviewRecord(
            responseId = "resp_alert_1",
            userId = "learner_1",
            questionId = "q_1",
            questionPrompt = "اذكر سبباً واحداً.",
            questionType = QuestionType.SHORT_ANSWER,
            approvedAnswerKey = "الحرارة",
            approvedRationale = "درس الطاقة",
            learnerResponse = "زيادة الحرارة",
            conceptTag = "الطاقة",
            maxPoints = 1.0,
            gradingStatus = ResponseGradingStatus.PENDING_REVIEW,
            aiSuggestedPoints = null,
            aiRequiresManualReview = true,
            aiSuggestionJson = "",
            awardedPoints = null,
            feedback = "",
            submittedAt = "2026-12-20T10:00:00Z"
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    QuestionBankScreen(
                        questions = emptyList(),
                        selectedLesson = null,
                        hasWorkspace = true,
                        onAddManualQuestion = { _, _, _, _, _, _, _ -> },
                        onToggleReviewed = { _, _ -> },
                        onDeleteQuestion = {},
                        onQuizCompleted = { _, _, _, _ -> },
                        pendingResponses = listOf(pending),
                        canGradeResponses = true,
                        learnerNamesById = mapOf("learner_1" to "أحمد"),
                        onOpenStudio = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("qb_pending_grading_alert").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("teacher_review_card_resp_alert_1").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithTag("qb_pending_grading_alert").assertCountEquals(0)
    }

    @Test
    fun parentDashboardSectionTabsAndAttentionBannerFilterViews() {
        val book = BookRef(
            bookKey = "ARAB_P01",
            title = "اللغة العربية",
            subjectKey = "ARAB",
            relativePath = "G05/ARAB_P01",
            lessonsCount = 10
        )
        val summary = ParentProgressSummary(
            learner = LearnerProfile(userId = "l1", displayName = "سلمى", enrolledGradeKey = "G05"),
            hasWorkspace = true,
            workspaceTitle = "الصف الخامس",
            gradeKey = "G05",
            overallCompletionPercent = 60,
            completedLessons = 6,
            totalLessons = 10,
            quizAccuracyPercent = 78,
            learnerPoints = 180,
            level = 2,
            currentStreakDays = 3,
            longestStreakDays = 5,
            subjectSummaries = listOf(
                ParentSubjectSummary(
                    book = book,
                    completedLessons = 6,
                    totalLessons = 10,
                    completionPercent = 60,
                    quizAccuracyPercent = 78,
                    quizAttemptsCount = 4,
                    masteredConceptsCount = 3,
                    weakConceptsCount = 1,
                    statusLabel = "يحتاج متابعة"
                )
            ),
            proctoringSummary = ParentProctoringSummary(
                totalExamsCount = 2,
                passedExamsCount = 1,
                proctoredExamsCount = 2,
                totalFocusLossCount = 2,
                flaggedExamsCount = 1,
                averageExamScorePercent = 74
            ),
            strengths = listOf("انتظام جيد في الدراسة"),
            supportAreas = listOf("مراجعة علامات الترقيم"),
            recommendations = listOf("تدريب يومي لمدة 15 دقيقة")
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    ParentDashboardScreen(
                        summary = summary,
                        availableLearners = listOf(summary.learner),
                        onSelectLearner = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("parent_attention_banner").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("parent_proctoring_summary_card").assertIsDisplayed()
        composeRule.onAllNodesWithTag("parent_subject_card_ARAB_P01").assertCountEquals(0)

        composeRule.onNodeWithTag("parent_section_tab_subjects").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("parent_subject_card_ARAB_P01").assertIsDisplayed()
    }

    @Test
    fun learningProgressReportCardExposesExportButtonForLearner() {
        var exported = false
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    LearningProgressReportCard(
                        report = LearningProgressReport(latestAccuracyPercent = 88),
                        isLearner = true,
                        onExport = { exported = true }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("learner_export_report_button").assertIsDisplayed().performClick()
        assertTrue(exported)
        composeRule.onNodeWithText("حفظ ملخص تقدّمي").assertIsDisplayed()
    }
}
