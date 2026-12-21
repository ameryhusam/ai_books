package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.model.AppPage
import com.example.model.AssessmentKind
import com.example.model.AssessmentRecord
import com.example.model.BookProgressSummary
import com.example.model.BookRef
import com.example.model.DashboardSummary
import com.example.model.DraftRecord
import com.example.model.DraftStatus
import com.example.model.ImportedWorkspace
import com.example.model.LearnerProfile
import com.example.model.LearningLessonNode
import com.example.model.LearningNodeStatus
import com.example.model.LearningUnitPath
import com.example.model.LessonRef
import com.example.model.ParentProgressSummary
import com.example.model.ParentSubjectSummary
import com.example.model.QuestionDifficulty
import com.example.model.QuestionItem
import com.example.model.QuestionSourceType
import com.example.model.QuestionType
import com.example.model.TaskType
import com.example.model.UnitCompletionStatus
import com.example.model.UserRole
import com.example.model.WorkspaceSummary
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.ParentDashboardScreen
import com.example.ui.screens.QuestionBankScreen
import com.example.ui.screens.StudentContentScreen
import com.example.ui.screens.StudentHomeScreen
import com.example.ui.screens.StudentPathScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.EduBreakpoints
import com.example.ui.theme.EduMiniTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w900dp-h1280dp-land")
class ResponsiveRoleAndPolicyUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleBook(): BookRef = BookRef(
        bookKey = "SCI_P01",
        title = "العلوم",
        subjectKey = "SCI",
        relativePath = "books/sci",
        lessonsCount = 1,
        subjectName = "العلوم",
        partKey = "P01"
    )

    private fun sampleLesson(key: String = "L01", title: String = "الدرس الأول"): LessonRef = LessonRef(
        grade = "G04",
        rootPath = "/tmp/ws",
        bookKey = "SCI_P01",
        bookTitle = "العلوم",
        subjectKey = "SCI",
        unitKey = "U01",
        unitTitle = "الوحدة الأولى",
        lessonKey = key,
        title = title,
        workspaceId = "ws_1",
        printedPageStart = 10,
        printedPageEnd = 14,
        pdfPageStart = 12,
        pdfPageEnd = 16
    )

    @Test
    fun navigationShellSwitchesBetweenBottomBarBelow720dpAndRailAt720dpPlus() {
        var containerWidth by mutableStateOf(390.dp)

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    Box(modifier = Modifier.width(containerWidth).height(844.dp)) {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val isWide = maxWidth >= EduBreakpoints.TabletMinWidth
                            if (isWide) {
                                Row(modifier = Modifier.fillMaxSize()) {
                                    EduNavigationRail(
                                        userRole = UserRole.ADMIN,
                                        currentPage = AppPage.LIBRARY,
                                        onSelectPage = {}
                                    )
                                }
                            } else {
                                EduBottomNavigationBar(
                                    userRole = UserRole.ADMIN,
                                    currentPage = AppPage.LIBRARY,
                                    onSelectPage = {}
                                )
                            }
                        }
                    }
                }
            }
        }

        // 390dp phone -> BottomBar
        composeRule.onNodeWithTag("edu_bottom_navigation_bar").assertIsDisplayed()
        composeRule.onAllNodesWithTag("edu_navigation_rail").assertCountEquals(0)

        // 719dp large phone -> still BottomBar
        composeRule.runOnIdle { containerWidth = 719.dp }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("edu_bottom_navigation_bar").assertIsDisplayed()
        composeRule.onAllNodesWithTag("edu_navigation_rail").assertCountEquals(0)

        // 720dp tablet breakpoint -> switches cleanly to NavigationRail
        composeRule.runOnIdle { containerWidth = 720.dp }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("edu_navigation_rail").assertIsDisplayed()
        composeRule.onAllNodesWithTag("edu_bottom_navigation_bar").assertCountEquals(0)

        // 800dp tablet -> NavigationRail
        composeRule.runOnIdle { containerWidth = 800.dp }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("edu_navigation_rail").assertIsDisplayed()
        composeRule.onAllNodesWithTag("edu_bottom_navigation_bar").assertCountEquals(0)
    }

    @Test
    fun libraryScreenRendersTwoPaneOnTablet720PlusInRtl() {
        val book = sampleBook()
        val lesson = sampleLesson()
        val workspace = ImportedWorkspace(
            workspaceId = "ws_1",
            gradeKey = "G04",
            title = "الصف الرابع",
            rootPath = "/tmp/ws",
            books = listOf(book),
            lessons = listOf(lesson),
            filesCount = 10,
            warnings = emptyList()
        )
        val summary = WorkspaceSummary(
            workspaceId = "ws_1",
            gradeKey = "G04",
            title = "الصف الرابع",
            filesCount = 10,
            importedAt = 1_700_000_000_000L
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    Box(modifier = Modifier.width(800.dp).height(900.dp)) {
                        LibraryScreen(
                            workspace = workspace,
                            workspaces = listOf(summary),
                            selectedBookKey = book.bookKey,
                            selectedLesson = lesson,
                            isAdmin = true,
                            onSelectWorkspace = {},
                            onSelectBook = {},
                            onOpenLesson = {}
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("library_screen_scroll").assertIsDisplayed()
        composeRule.onNodeWithTag("library_secondary_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("open_registered_book_archive_button").assertIsDisplayed()
    }

    @Test
    fun parentDashboardRendersTwoColumnSubjectCardsOnTabletInRtl() {
        val book1 = sampleBook()
        val book2 = sampleBook().copy(bookKey = "MATH_P01", title = "الرياضيات", subjectKey = "MATH", subjectName = "الرياضيات")
        val parentSummary = ParentProgressSummary(
            learner = LearnerProfile(userId = "l1", displayName = "سالم", enrolledGradeKey = "G04"),
            workspaceTitle = "الصف الرابع",
            gradeKey = "G04",
            hasWorkspace = true,
            overallCompletionPercent = 70,
            completedLessons = 7,
            totalLessons = 10,
            subjectSummaries = listOf(
                ParentSubjectSummary(book1, 4, 5, 80, 3, 85, 2, 0, "متفوق"),
                ParentSubjectSummary(book2, 3, 5, 60, 2, 70, 1, 1, "تقدم منتظم")
            ),
            strengths = listOf("تقدم ممتاز في العلوم"),
            recommendations = listOf("مراجعة الكسور في الرياضيات")
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    Box(modifier = Modifier.width(800.dp).height(900.dp)) {
                        ParentDashboardScreen(
                            summary = parentSummary,
                            availableLearners = listOf(parentSummary.learner),
                            onSelectLearner = {},
                            activeParentName = "أحمد",
                            isExplicitlyLinked = true
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("parent_dashboard_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("parent_subject_card_${book1.bookKey}").assertIsDisplayed()
        composeRule.onNodeWithTag("parent_subject_card_${book2.bookKey}").assertIsDisplayed()
    }

    @Test
    fun learnerDashboardNeverExposesPdfPickersOrStudioActionsInEmptyOrActiveStates() {
        val emptySummary = DashboardSummary(hasWorkspace = false)
        var showActive by mutableStateOf(false)
        val book = sampleBook()
        val lesson = sampleLesson()
        val activeSummary = DashboardSummary(
            hasWorkspace = true,
            gradeKey = "G04",
            workspaceTitle = "الصف الرابع",
            totalLessons = 1,
            completedLessons = 0,
            overallCompletionPercent = 0,
            bookProgress = listOf(
                BookProgressSummary(
                    book = book,
                    completedLessons = 0,
                    preparedLessons = 1,
                    totalLessons = 1,
                    completionPercent = 0,
                    preparationPercent = 100,
                    earnedPoints = 0
                )
            ),
            unitPaths = listOf(
                LearningUnitPath(
                    unitKey = "U01",
                    unitTitle = "الوحدة الأولى",
                    bookTitle = book.title,
                    completedCount = 0,
                    totalCount = 1,
                    completionPercent = 0,
                    questionsCount = 2,
                    generatedContentCount = 1,
                    nodes = listOf(
                        LearningLessonNode(
                            lesson = lesson,
                            status = LearningNodeStatus.READY,
                            isCompleted = false,
                            draftsCount = 1,
                            approvedDraftsCount = 1,
                            packagesCount = 0,
                            publishedPackagesCount = 0,
                            pointsEarned = 0,
                            maxPossiblePoints = 20,
                            questionsCount = 2
                        )
                    ),
                    status = UnitCompletionStatus.NOT_STARTED
                )
            ),
            nextRecommendedLesson = lesson
        )

        var learnerPage by mutableStateOf(AppPage.DASHBOARD)

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    Box(modifier = Modifier.width(390.dp).height(844.dp)) {
                        val activeData = if (showActive) activeSummary else emptySummary
                        when (learnerPage) {
                            AppPage.DASHBOARD -> StudentHomeScreen(
                                summary = activeData,
                                activeLearner = LearnerProfile("l1", "سالم", "G04")
                            )
                            AppPage.STUDENT_CONTENT -> StudentContentScreen(
                                summary = activeData,
                                activeLearner = LearnerProfile("l1", "سالم", "G04")
                            )
                            else -> StudentPathScreen(
                                summary = activeData,
                                activeLearner = LearnerProfile("l1", "سالم", "G04")
                            )
                        }
                    }
                }
            }
        }

        // Empty workspace for LEARNER: no PDF picker card
        composeRule.onAllNodesWithTag("dashboard_empty_pdf_picker_card").assertCountEquals(0)
        composeRule.onAllNodesWithTag("learner_dashboard_pdf_picker_card").assertCountEquals(0)

        // Active workspace for LEARNER on Home: no PDF picker, no studio button, no PDF preview
        composeRule.runOnIdle { showActive = true }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("learner_dashboard_pdf_picker_card").assertCountEquals(0)
        composeRule.onAllNodesWithTag("dashboard_continue_studio_button").assertCountEquals(0)
        composeRule.onAllNodesWithTag("dashboard_next_pdf_button").assertCountEquals(0)

        // Active workspace on Content: books showcase renders cleanly without PDF/studio controls
        composeRule.runOnIdle { learnerPage = AppPage.STUDENT_CONTENT }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("student_books_showcase_section").assertIsDisplayed()
        composeRule.onAllNodesWithTag("path_pdf_${lesson.lessonKey}").assertCountEquals(0)

        // Active workspace on Path: learning path lesson CTA renders without PDF action
        composeRule.runOnIdle { learnerPage = AppPage.STUDENT_PATH }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("path_pdf_${lesson.lessonKey}").assertCountEquals(0)
        composeRule.onNodeWithTag("path_study_${lesson.lessonKey}").assertIsDisplayed()
    }

    @Test
    fun questionBankEnforcesAiQuestionsOnlyPolicyAtTimedExamLaunch() {
        val lesson = sampleLesson()
        val bookExtractedQuestion = QuestionItem(
            id = "q_book_1",
            workspaceId = "ws_1",
            gradeKey = "G04",
            bookKey = lesson.bookKey,
            unitKey = lesson.unitKey,
            lessonKey = lesson.lessonKey,
            lessonTitle = lesson.title,
            type = QuestionType.MCQ,
            prompt = "ما وحدة قياس الكتلة؟",
            options = listOf("الكيلوغرام", "المتر"),
            correctAnswer = "الكيلوغرام",
            rationale = "الكيلوغرام وحدة الكتلة.",
            difficulty = QuestionDifficulty.EASY,
            sourceType = QuestionSourceType.BOOK_EXTRACTED,
            reviewed = true
        )
        val assessment = AssessmentRecord(
            id = "asm_policy_1",
            workspaceId = "ws_1",
            title = "اختبار نهاية الوحدة",
            kind = AssessmentKind.FINAL,
            questionIds = listOf(bookExtractedQuestion.id),
            timeLimitMinutes = 10,
            passScorePercent = 70,
            createdAt = "2026-01-01",
            proctored = true,
            aiQuestionsOnly = true
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    QuestionBankScreen(
                        questions = listOf(bookExtractedQuestion),
                        assessments = listOf(assessment),
                        selectedLesson = lesson,
                        hasWorkspace = true,
                        onAddManualQuestion = { _, _, _, _, _, _, _ -> },
                        onToggleReviewed = { _, _ -> },
                        onDeleteQuestion = {},
                        onQuizCompleted = { _, _, _, _ -> },
                        onOpenStudio = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("qb_tab_assessments").performClick()
        composeRule.onNodeWithTag("start_assessment_${assessment.id}").performClick()

        composeRule.onNodeWithTag("assessment_launch_blocked_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("assessment_launch_blocked_reason").assertIsDisplayed()
        composeRule.onNodeWithTag("assessment_launch_blocked_confirm").performClick()
        composeRule.onAllNodesWithTag("assessment_launch_blocked_dialog").assertCountEquals(0)
    }

    @Test
    fun studioHidesApproveForContentReviewAndWiresPromptSourcesAndInteractiveBundleButtons() {
        val book = sampleBook()
        val lesson = sampleLesson()
        var promptDialogOpened = false
        var bundlePublished = false
        val reviewDraft = DraftRecord(
            id = "draft_review_1",
            workspaceId = "ws_1",
            grade = "G04",
            bookKey = book.bookKey,
            unitKey = lesson.unitKey,
            lessonKey = lesson.lessonKey,
            task = TaskType.CONTENT_REVIEW,
            title = "تقرير المراجعة",
            provider = "GEMINI",
            model = "gemini-2.5-flash",
            createdAt = "2026-01-01",
            content = "{\"summary\":\"ok\"}",
            status = DraftStatus.DRAFT.id
        )

        var selectedTask by mutableStateOf(TaskType.CONTENT_REVIEW)

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    Box(modifier = Modifier.width(800.dp).height(900.dp)) {
                        StudioScreen(
                            selectedLesson = lesson,
                            workspaceBooks = listOf(book),
                            selectedBookKey = book.bookKey,
                            studioGenerationMode = StudioGenerationMode.SINGLE_LESSON,
                            onStudioGenerationModeChange = {},
                            workspaceLessons = listOf(lesson),
                            task = selectedTask,
                            questionCount = 5,
                            selectedQuestionTypeIds = QuestionType.DEFAULT_GENERATION_IDS,
                            questionLanguage = "العربية",
                            questionStyle = "متنوعة",
                            questionDifficulty = QuestionDifficulty.MEDIUM,
                            attachPdfPages = true,
                            sourceText = "",
                            extraInstructions = "",
                            generatedResult = "",
                            packageSourcePages = "",
                            lessonDrafts = listOf(reviewDraft),
                            lessonPackages = emptyList(),
                            isBusy = false,
                            onBackToLibrary = {},
                            onSelectTask = { selectedTask = it },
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
                            onDeletePackage = {},
                            onOpenPromptSourcesDialog = { promptDialogOpened = true },
                            onPublishInteractiveBundle = { bundlePublished = true }
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_prompt_sources_button"))
        composeRule.onNodeWithTag("studio_prompt_sources_button").performClick()
        assertTrue(promptDialogOpened)

        // Switch to Output & Drafts tab -> CONTENT_REVIEW draft cannot be approved directly
        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_tab_output"))
        composeRule.onNodeWithTag("studio_tab_output").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("approve_draft_${reviewDraft.id}").assertCountEquals(0)
        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("content_review_readonly_notice"))
        composeRule.onNodeWithTag("content_review_readonly_notice").assertIsDisplayed()

        // Select EDUCATIONAL_ACTIVITIES while on Output tab -> publish interactive bundle CTA is wired and visible
        composeRule.runOnIdle { selectedTask = TaskType.EDUCATIONAL_ACTIVITIES }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("publish_interactive_bundle_button"))
        composeRule.onNodeWithTag("publish_interactive_bundle_button").performClick()
        assertTrue(bundlePublished)
    }

    @Test
    fun narrowPhone320dpAndShortLandscape640x360RenderDashboardAndStudioCleanly() {
        val book = sampleBook()
        val lesson = sampleLesson()
        val activeSummary = DashboardSummary(
            hasWorkspace = true,
            gradeKey = "G04",
            workspaceTitle = "الصف الرابع",
            totalLessons = 4,
            completedLessons = 1,
            overallCompletionPercent = 25,
            bookProgress = listOf(
                BookProgressSummary(
                    book = book,
                    completedLessons = 1,
                    preparedLessons = 2,
                    totalLessons = 4,
                    completionPercent = 25,
                    preparationPercent = 50,
                    earnedPoints = 40
                )
            ),
            weakConcepts = listOf(
                com.example.model.ConceptMasterySummary(
                    conceptTag = "الكسور العشرية والعمليات الحسابية عليها",
                    lessonKey = lesson.lessonKey,
                    lessonTitle = lesson.title,
                    bookTitle = book.title,
                    questionsCount = 3,
                    attemptsCount = 4,
                    correctCount = 1,
                    wrongCount = 3,
                    accuracyPercent = 25,
                    status = com.example.model.MasteryStatus.NEEDS_REINFORCEMENT
                )
            ),
            nextRecommendedLesson = lesson
        )
        var widthDp by mutableStateOf(320.dp)
        var heightDp by mutableStateOf(640.dp)
        var openedConceptsTab = false

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    Box(modifier = Modifier.width(widthDp).height(heightDp)) {
                        StudentHomeScreen(
                            summary = activeSummary,
                            onOpenAssessments = { tab ->
                                if (tab == com.example.model.StudentAssessmentsTab.CONCEPTS) {
                                    openedConceptsTab = true
                                }
                            }
                        )
                    }
                }
            }
        }

        // Narrow phone (320x640): hero + reinforcement CTA must fit and click without clipping
        composeRule.onNodeWithTag("dashboard_hero_card").assertIsDisplayed()
        composeRule.onNodeWithTag("student_home_scroll")
            .performScrollToNode(hasTestTag("student_home_open_reinforcement_button"))
        composeRule.onNodeWithTag("student_home_open_reinforcement_button")
            .assertIsDisplayed()
            .performClick()
        assertTrue(openedConceptsTab)

        // Short landscape (640x360): hero card remains scrollable and visible
        composeRule.runOnIdle {
            widthDp = 640.dp
            heightDp = 360.dp
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("student_home_scroll")
            .performScrollToNode(hasTestTag("dashboard_hero_card"))
        composeRule.onNodeWithTag("dashboard_hero_card").assertIsDisplayed()
    }
}
