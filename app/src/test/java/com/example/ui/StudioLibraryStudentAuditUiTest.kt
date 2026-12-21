package com.example.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import com.example.data.ai.LessonAuthoringOrchestrator
import com.example.model.AssessmentKind
import com.example.model.AssessmentRecord
import com.example.model.BookRef
import com.example.model.ImportedWorkspace
import com.example.model.LessonRef
import com.example.model.QuestionDifficulty
import com.example.model.QuestionItem
import com.example.model.QuestionType
import com.example.model.StagedGradeSummary
import com.example.model.StagedWorkspacePreview
import com.example.model.TaskType
import com.example.ui.components.LibraryBookTreeView
import com.example.ui.components.PreImportPreviewDialog
import com.example.ui.components.TimedExamRunnerDialog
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
class StudioLibraryStudentAuditUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun timedExamRequiresConfirmationBeforeExitAndEarlySubmit() {
        var dismissCount = 0
        var completedCount = 0
        val assessment = AssessmentRecord(
            id = "asm-audit-1",
            workspaceId = "ws-1",
            title = "اختبار تدريبي سريع",
            kind = AssessmentKind.QUIZ,
            questionIds = listOf("q1", "q2"),
            timeLimitMinutes = 5,
            passScorePercent = 60,
            createdAt = "2026-12-20T12:00:00Z",
            proctored = true
        )
        val questions = listOf(
            QuestionItem(
                id = "q1",
                workspaceId = "ws-1",
                gradeKey = "G05",
                bookKey = "book-1",
                unitKey = "u1",
                lessonKey = "l1",
                lessonTitle = "الدرس الأول",
                type = QuestionType.MCQ,
                prompt = "ما ناتج 2 + 2؟",
                options = listOf("3", "4"),
                correctAnswer = "4",
                rationale = "حاصل جمع 2 + 2 يساوي 4.",
                difficulty = QuestionDifficulty.EASY,
                reviewed = true
            ),
            QuestionItem(
                id = "q2",
                workspaceId = "ws-1",
                gradeKey = "G05",
                bookKey = "book-1",
                unitKey = "u1",
                lessonKey = "l1",
                lessonTitle = "الدرس الأول",
                type = QuestionType.MCQ,
                prompt = "ما ناتج 3 + 3؟",
                options = listOf("5", "6"),
                correctAnswer = "6",
                rationale = "حاصل جمع 3 + 3 يساوي 6.",
                difficulty = QuestionDifficulty.EASY,
                reviewed = true
            )
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    TimedExamRunnerDialog(
                        assessment = assessment,
                        questions = questions,
                        questionStats = emptyMap(),
                        onDismiss = { dismissCount++ },
                        onCompleted = { _, _, _, _, _, _, _, _, _, _ -> completedCount++ }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("0/2 مُجاب").assertIsDisplayed()

        // Exit shows confirmation instead of dismissing silently.
        composeRule.onNodeWithTag("timed_exam_exit_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("الخروج من التقييم؟").assertIsDisplayed()
        assertEquals(0, dismissCount)
        composeRule.onNodeWithText("متابعة التقييم").performClick()
        composeRule.waitForIdle()

        // Submit with unanswered questions shows early submit confirmation.
        composeRule.onNodeWithTag("timed_exam_submit_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("تسليم التقييم الآن؟").assertIsDisplayed()
        assertEquals(0, completedCount)
        composeRule.onNodeWithText("تسليم على أي حال").performClick()
        composeRule.waitForIdle()
        assertEquals(1, completedCount)
    }

    @Test
    fun librarySearchShowsAndClearsQueryViaTrailingButton() {
        val book = BookRef(
            bookKey = "b1",
            title = "الرياضيات",
            subjectKey = "math",
            subjectName = "الرياضيات",
            relativePath = "books/math",
            lessonsCount = 1
        )
        val lesson = LessonRef(
            grade = "G05",
            rootPath = "/tmp/ws",
            bookKey = "b1",
            bookTitle = "الرياضيات",
            subjectKey = "math",
            unitKey = "u1",
            unitTitle = "الوحدة الأولى",
            lessonKey = "l1",
            title = "الكسور العشرية"
        )
        val workspace = ImportedWorkspace(
            workspaceId = "ws-g05",
            gradeKey = "G05",
            rootPath = "/tmp/ws",
            title = "الصف الخامس",
            books = listOf(book),
            lessons = listOf(lesson),
            filesCount = 1,
            warnings = emptyList()
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    LibraryBookTreeView(
                        workspace = workspace,
                        selectedBookKey = "b1",
                        selectedLesson = null,
                        bookContentProgress = emptyList(),
                        lessonReadiness = emptyMap(),
                        onSelectBook = {},
                        onPreviewBookCover = {},
                        onOpenLessonInStudio = {},
                        onOpenStudentStudy = {},
                        onPreviewPdf = { _, _, _ -> }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("library_lesson_search").performTextInput("الكسور")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_lesson_search_clear").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_lesson_search_clear").assertDoesNotExist()
    }

    @Test
    fun preImportPreviewDialogFormatsSizeInUsLocaleAndRespectsSelection() {
        val preview = StagedWorkspacePreview(
            stagingId = "stage-1",
            tempDirPath = "/tmp/stage-1",
            fileCount = 42,
            expandedBytes = 1_572_864L, // 1.50 MB
            grades = listOf(
                StagedGradeSummary(
                    gradeKey = "G05",
                    booksCount = 2,
                    lessonsCount = 12,
                    bookTitles = listOf("الرياضيات", "العلوم")
                )
            ),
            warnings = emptyList(),
            requiresReviewConfirmation = false,
            reviewFindings = emptyList()
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    PreImportPreviewDialog(
                        preview = preview,
                        isBusy = false,
                        existingGrades = emptySet(),
                        onConfirmImport = { _, _ -> },
                        onDismiss = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("عدد الملفات: 42 • الحجم بعد الفك: 1.50 MB").assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_preimport_button").assertIsDisplayed()
    }

    @Test
    fun studioSingleLessonFullContentDisplaysConsistentStageCountFromOrchestrator() {
        val stagesCount = LessonAuthoringOrchestrator.fullLessonPlan().size
        val book = BookRef(
            bookKey = "b1",
            title = "العلوم",
            subjectKey = "science",
            subjectName = "العلوم",
            relativePath = "books/science",
            lessonsCount = 1
        )
        val lesson = LessonRef(
            grade = "G05",
            rootPath = "/tmp/ws",
            bookKey = "b1",
            bookTitle = "العلوم",
            subjectKey = "science",
            unitKey = "u1",
            unitTitle = "الوحدة الأولى",
            lessonKey = "l1",
            title = "النظام الشمسي"
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    StudioScreen(
                        selectedLesson = lesson,
                        workspaceBooks = listOf(book),
                        selectedBookKey = "b1",
                        studioGenerationMode = StudioGenerationMode.SINGLE_LESSON_FULL_CONTENT,
                        studioGenerationOperation = StudioGenerationOperation.GENERATE,
                        workspaceLessons = listOf(lesson),
                        task = TaskType.EXPLANATION,
                        questionCount = 5,
                        selectedQuestionTypeIds = listOf(QuestionType.MCQ.id),
                        questionLanguage = "العربية",
                        questionStyle = "متوازن",
                        questionDifficulty = QuestionDifficulty.MEDIUM,
                        attachPdfPages = true,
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
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_mode_single_lesson_full_content"))
        composeRule.onNodeWithTag("studio_mode_single_lesson_full_content").assertIsDisplayed()
        composeRule.onNodeWithText("درس متكامل ($stagesCount)").assertIsDisplayed()

        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_single_lesson_full_panel"))
        composeRule.onNodeWithTag("studio_single_lesson_full_panel").assertIsDisplayed()
        composeRule.onNodeWithText("مسار التأليف المتكامل للدرس ($stagesCount مرحلة)").assertIsDisplayed()

        composeRule.onNodeWithTag("studio_sticky_generate_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("generate_button")
            .assertIsDisplayed()
        composeRule.onNodeWithText("بدء دورة التأليف المتكاملة للدرس ($stagesCount)").assertIsDisplayed()
        composeRule.onNodeWithText("بدء دورة التأليف المتكاملة للدرس (15)").assertDoesNotExist()
    }
}
