package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.model.AchievementBadge
import com.example.model.AppPage
import com.example.model.AssessmentAttemptRecord
import com.example.model.AssessmentKind
import com.example.model.AssessmentRecord
import com.example.model.BadgeCategory
import com.example.model.BookProgressSummary
import com.example.model.BookRef
import com.example.model.ConceptMasterySummary
import com.example.model.DashboardSummary
import com.example.model.DraftRecord
import com.example.model.DraftStatus
import com.example.model.ImportedWorkspace
import com.example.model.LearnerProfile
import com.example.model.LearningLessonNode
import com.example.model.LearningNodeStatus
import com.example.model.LearningProgressReport
import com.example.model.LearningUnitPath
import com.example.model.LessonRef
import com.example.model.MasteryStatus
import com.example.model.QuestionDifficulty
import com.example.model.QuestionItem
import com.example.model.QuestionSourceType
import com.example.model.QuestionType
import com.example.model.StudentAssessmentsTab
import com.example.model.TaskType
import com.example.model.UnitCompletionStatus
import com.example.model.UserRole
import com.example.ui.components.StudentStudyDialog
import com.example.ui.screens.LearnerMasteryScreen
import com.example.ui.screens.StudentContentScreen
import com.example.ui.screens.StudentHomeScreen
import com.example.ui.screens.StudentPathScreen
import com.example.ui.theme.EduMiniTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w900dp-h1280dp-land")
class StudentUiSeparationAndNavigationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleBook(
        key: String = "G07_2026_MATH_COURSE_P01",
        title: String = "الرياضيات - الجزء الأول",
        subjectKey: String = "MATH"
    ) = BookRef(
        bookKey = key,
        title = title,
        subjectKey = subjectKey,
        componentKey = "COURSE",
        relativePath = "books/$key",
        lessonsCount = 2,
        subjectName = if (subjectKey == "MATH") "الرياضيات" else "العلوم",
        partKey = "P01"
    )

    private fun sampleLesson(
        book: BookRef = sampleBook(),
        unitKey: String = "U01",
        unitTitle: String = "الأعداد النسبية",
        lessonKey: String = "L01",
        title: String = "مقارنة الأعداد النسبية"
    ) = LessonRef(
        grade = "G07",
        rootPath = "/tmp/ws",
        bookKey = book.bookKey,
        bookTitle = book.title,
        subjectKey = book.subjectKey,
        unitKey = unitKey,
        unitTitle = unitTitle,
        lessonKey = lessonKey,
        title = title,
        workspaceId = "ws_1"
    )

    @Test
    fun learnerBottomBarAndRailRenderFourSeparatedDestinations() {
        val bottomClicks = mutableListOf<AppPage>()
        val railClicks = mutableListOf<AppPage>()

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    Column(modifier = Modifier.width(840.dp).height(900.dp)) {
                        Box(modifier = Modifier.fillMaxWidth().height(90.dp)) {
                            EduBottomNavigationBar(
                                userRole = UserRole.LEARNER,
                                currentPage = AppPage.DASHBOARD,
                                onSelectPage = { bottomClicks += it }
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth().height(600.dp)) {
                            EduNavigationRail(
                                userRole = UserRole.LEARNER,
                                currentPage = AppPage.STUDENT_CONTENT,
                                onSelectPage = { railClicks += it }
                            )
                        }
                    }
                }
            }
        }

        listOf(
            "nav_dashboard" to AppPage.DASHBOARD,
            "nav_student_content" to AppPage.STUDENT_CONTENT,
            "nav_student_path" to AppPage.STUDENT_PATH,
            "nav_mastery" to AppPage.LEARNER_MASTERY
        ).forEach { (tag, page) ->
            composeRule.onNodeWithTag(tag).assertIsDisplayed().performClick()
            assertEquals(page, bottomClicks.last())
        }

        listOf(
            "rail_dashboard" to AppPage.DASHBOARD,
            "rail_student_content" to AppPage.STUDENT_CONTENT,
            "rail_student_path" to AppPage.STUDENT_PATH,
            "rail_mastery" to AppPage.LEARNER_MASTERY
        ).forEach { (tag, page) ->
            composeRule.onNodeWithTag(tag).assertIsDisplayed().performClick()
            assertEquals(page, railClicks.last())
        }
    }

    @Test
    fun studentHomeScreenFocusesOnOverviewAndCrossLinksWithoutDuplicatingOtherScreens() {
        val book = sampleBook()
        val lesson1 = sampleLesson(book = book, lessonKey = "L01", title = "جمع الكسور")
        val question = QuestionItem(
            id = "q_1",
            workspaceId = "ws_1",
            gradeKey = "G07",
            bookKey = book.bookKey,
            unitKey = lesson1.unitKey,
            lessonKey = lesson1.lessonKey,
            lessonTitle = lesson1.title,
            type = QuestionType.MCQ,
            prompt = "ناتج 1/2 + 1/2؟",
            options = listOf("1", "2"),
            correctAnswer = "1",
            rationale = "المقام موحد",
            difficulty = QuestionDifficulty.EASY,
            sourceType = QuestionSourceType.AI_GENERATED,
            conceptTag = "الكسور",
            reviewed = true
        )
        val assessment = AssessmentRecord(
            id = "asm_1",
            workspaceId = "ws_1",
            title = "اختبار الوحدة",
            kind = AssessmentKind.QUIZ,
            questionIds = listOf(question.id),
            timeLimitMinutes = 10,
            passScorePercent = 70,
            createdAt = "2026-12-01",
            aiQuestionsOnly = true
        )
        val summary = DashboardSummary(
            hasWorkspace = true,
            gradeKey = "G07",
            totalLessons = 2,
            completedLessons = 1,
            totalPoints = 65,
            bookProgress = listOf(BookProgressSummary(book, 1, 2, 2, 50, 100, 30)),
            weakConcepts = listOf(
                ConceptMasterySummary("الكسور", lesson1.lessonKey, lesson1.title, book.title, 1, 1, 0, 1, 0, MasteryStatus.NEEDS_REINFORCEMENT)
            ),
            nextRecommendedLesson = lesson1
        )
        var openedBookKey: String? = "UNSET"
        var openedPath = false
        var openedAssessmentTab: StudentAssessmentsTab? = null

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    Box(modifier = Modifier.width(412.dp).height(1100.dp)) {
                        StudentHomeScreen(
                            summary = summary,
                            activeLearner = LearnerProfile("l1", "ريم", "G07"),
                            gradeNamesByKey = mapOf("G07" to "الصف السابع"),
                            assessments = listOf(assessment),
                            workspaceQuestions = listOf(question),
                            bookmarkedLessons = listOf(lesson1),
                            onOpenContentForBook = { openedBookKey = it },
                            onOpenPath = { openedPath = true },
                            onOpenAssessments = { openedAssessmentTab = it }
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("dashboard_hero_card").assertIsDisplayed()
        composeRule.onNodeWithTag("student_home_scroll")
            .performScrollToNode(hasTestTag("dashboard_next_step_card"))
        composeRule.onNodeWithTag("dashboard_next_step_card").assertIsDisplayed()
        composeRule.onNodeWithTag("student_home_scroll")
            .performScrollToNode(hasTestTag("student_home_assessments_link_card"))
        composeRule.onNodeWithTag("student_home_assessments_link_card").assertIsDisplayed()
        composeRule.onNodeWithTag("student_home_open_reinforcement_button").assertIsDisplayed()

        // Cross-links emit exact navigation intents
        composeRule.onNodeWithTag("student_home_open_assessments_button").performClick()
        assertEquals(StudentAssessmentsTab.ASSESSMENTS, openedAssessmentTab)

        composeRule.onNodeWithTag("student_home_scroll")
            .performScrollToNode(hasTestTag("student_home_open_path_button"))
        composeRule.onNodeWithTag("student_home_open_path_button").performClick()
        assertEquals(true, openedPath)

        composeRule.onNodeWithTag("student_home_scroll")
            .performScrollToNode(hasTestTag("home_quick_book_card_${book.bookKey}"))
        composeRule.onNodeWithTag("home_quick_book_card_${book.bookKey}").performClick()
        assertEquals(book.bookKey, openedBookKey)

        // Ensure monolithic components do NOT duplicate on Home
        composeRule.onAllNodesWithTag("mastery_assessments_card").assertCountEquals(0)
        composeRule.onAllNodesWithTag("learning_progress_report_card").assertCountEquals(0)
        composeRule.onAllNodesWithTag("student_books_showcase_section").assertCountEquals(0)
        composeRule.onAllNodesWithTag("zigzag_stage_node_${lesson1.lessonKey}").assertCountEquals(0)
    }

    @Test
    fun studentContentScreenRendersTwoPaneOnTabletAndFiltersLessonsBySearch() {
        val book = sampleBook()
        val lesson1 = sampleLesson(book = book, lessonKey = "L01", title = "مقارنة الكسور")
        val lesson2 = sampleLesson(book = book, lessonKey = "L02", title = "قسمة الأعداد العشرية")
        val summary = DashboardSummary(
            hasWorkspace = true,
            gradeKey = "G07",
            totalLessons = 2,
            completedLessons = 0,
            bookProgress = listOf(BookProgressSummary(book, 0, 2, 2, 0, 100, 0)),
            unitPaths = listOf(
                LearningUnitPath(
                    unitKey = "U01",
                    unitTitle = "الوحدة الأولى",
                    bookTitle = book.title,
                    completedCount = 0,
                    totalCount = 2,
                    completionPercent = 0,
                    status = UnitCompletionStatus.NOT_STARTED,
                    bookKey = book.bookKey,
                    subjectKey = "MATH",
                    nodes = listOf(
                        LearningLessonNode(lesson1, LearningNodeStatus.READY, false, 1, 1, 0, 0, 0, 20, 1, 1),
                        LearningLessonNode(lesson2, LearningNodeStatus.READY, false, 1, 1, 0, 0, 0, 20, 1, 1)
                    )
                )
            )
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    Box(modifier = Modifier.width(840.dp).height(900.dp)) {
                        StudentContentScreen(
                            summary = summary,
                            activeLearner = LearnerProfile("l1", "ريم", "G07"),
                            workspaceDrafts = listOf(
                                DraftRecord(
                                    id = "d1",
                                    workspaceId = "ws_1",
                                    grade = "G07",
                                    bookKey = book.bookKey,
                                    unitKey = "U01",
                                    lessonKey = lesson1.lessonKey,
                                    task = TaskType.EXPLANATION,
                                    title = lesson1.title,
                                    provider = "gemini",
                                    model = "gemini-2.5-flash",
                                    createdAt = "2026-12-01",
                                    content = "شرح الكسور",
                                    status = DraftStatus.PUBLISHED.id
                                )
                            )
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("student_content_master_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("student_content_detail_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("content_lesson_card_${lesson1.lessonKey}").assertIsDisplayed()
        composeRule.onNodeWithTag("student_content_detail_pane")
            .performScrollToNode(hasTestTag("content_lesson_card_${lesson2.lessonKey}"))
        composeRule.onNodeWithTag("content_lesson_card_${lesson2.lessonKey}").assertIsDisplayed()

        // Search narrows visible lessons cleanly
        composeRule.onNodeWithTag("student_content_search_input").performTextInput("العشرية")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("content_lesson_card_${lesson2.lessonKey}").assertIsDisplayed()
        composeRule.onAllNodesWithTag("content_lesson_card_${lesson1.lessonKey}").assertCountEquals(0)

        // Ensure Path/Assessments clutter does NOT appear in Content screen
        composeRule.onAllNodesWithTag("dashboard_study_streak_card").assertCountEquals(0)
        composeRule.onAllNodesWithTag("dashboard_badges_section").assertCountEquals(0)
        composeRule.onAllNodesWithTag("learning_progress_report_card").assertCountEquals(0)
    }

    @Test
    fun studentPathScreenIsolatesLearningPathStreakAndBadges() {
        val book = sampleBook()
        val lesson1 = sampleLesson(book = book, lessonKey = "L01", title = "الدرس الأول")
        val summary = DashboardSummary(
            hasWorkspace = true,
            gradeKey = "G07",
            totalLessons = 1,
            completedLessons = 1,
            currentStreakDays = 4,
            longestStreakDays = 6,
            badges = listOf(
                AchievementBadge(
                    id = "b1",
                    title = "نجم الاستمرار",
                    subtitle = "4 أيام متواصلة",
                    unlocked = true,
                    pointsBonus = 15,
                    category = BadgeCategory.STREAK,
                    currentProgress = 1,
                    targetProgress = 1
                )
            ),
            unlockedBadgesCount = 1,
            bookProgress = listOf(BookProgressSummary(book, 1, 1, 1, 100, 100, 25)),
            unitPaths = listOf(
                LearningUnitPath(
                    unitKey = "U01",
                    unitTitle = "الوحدة الأولى",
                    bookTitle = book.title,
                    completedCount = 1,
                    totalCount = 1,
                    completionPercent = 100,
                    status = UnitCompletionStatus.COMPLETED,
                    bookKey = book.bookKey,
                    nodes = listOf(
                        LearningLessonNode(lesson1, LearningNodeStatus.COMPLETED, true, 1, 1, 0, 0, 25, 25, 2, 2)
                    )
                )
            )
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    Box(modifier = Modifier.width(412.dp).height(900.dp)) {
                        StudentPathScreen(
                            summary = summary,
                            activeLearner = LearnerProfile("l1", "ريم", "G07")
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("student_path_summary_card").assertIsDisplayed()
        composeRule.onAllNodesWithTag("zigzag_stage_node_${lesson1.lessonKey}").assertCountEquals(0)
        composeRule.onNodeWithTag("student_path_scroll")
            .performScrollToNode(hasTestTag("unit_header_${lesson1.unitKey}"))
        composeRule.onNodeWithTag("unit_header_${lesson1.unitKey}").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("student_path_scroll")
            .performScrollToNode(hasTestTag("zigzag_stage_node_${lesson1.lessonKey}"))
        composeRule.onNodeWithTag("zigzag_stage_node_${lesson1.lessonKey}").assertIsDisplayed()

        composeRule.onNodeWithTag("student_path_badges_chip").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dashboard_study_streak_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_badges_section").performScrollTo().assertIsDisplayed()

        // Ensure Content & Assessment screens stay separate
        composeRule.onAllNodesWithTag("student_books_showcase_section").assertCountEquals(0)
        composeRule.onAllNodesWithTag("mastery_assessments_card").assertCountEquals(0)
    }

    @Test
    fun learnerMasteryScreenSeparatesAssessmentsConceptsAndResultsTabsWithLessonLink() {
        val book = sampleBook()
        val lesson1 = sampleLesson(book = book, lessonKey = "L01", title = "جمع الكسور")
        val question = QuestionItem(
            id = "q_1",
            workspaceId = "ws_1",
            gradeKey = "G07",
            bookKey = book.bookKey,
            unitKey = lesson1.unitKey,
            lessonKey = lesson1.lessonKey,
            lessonTitle = lesson1.title,
            type = QuestionType.MCQ,
            prompt = "ما ناتج 1/4 + 1/4؟",
            options = listOf("1/2", "1/4"),
            correctAnswer = "1/2",
            rationale = "تبسيط 2/4",
            difficulty = QuestionDifficulty.EASY,
            sourceType = QuestionSourceType.AI_GENERATED,
            conceptTag = "الكسور",
            reviewed = true
        )
        val assessment = AssessmentRecord(
            id = "asm_tab_1",
            workspaceId = "ws_1",
            title = "اختبار الفصل",
            kind = AssessmentKind.FORMATIVE,
            questionIds = listOf(question.id),
            timeLimitMinutes = 15,
            passScorePercent = 70,
            createdAt = "2026-12-01",
            aiQuestionsOnly = true
        )
        val attempt = AssessmentAttemptRecord(
            id = "att_1",
            assessmentId = assessment.id,
            assessmentTitle = assessment.title,
            workspaceId = "ws_1",
            correctCount = 1,
            totalQuestions = 1,
            scorePercent = 100,
            passed = true,
            durationSeconds = 95,
            earnedXp = 30,
            completedAt = "2026-12-10T10:00:00Z"
        )
        val weakConcept = ConceptMasterySummary(
            conceptTag = "الكسور",
            lessonKey = lesson1.lessonKey,
            lessonTitle = lesson1.title,
            bookTitle = book.title,
            questionsCount = 1,
            attemptsCount = 2,
            correctCount = 1,
            wrongCount = 1,
            accuracyPercent = 50,
            status = MasteryStatus.NEEDS_REINFORCEMENT,
            bookKey = book.bookKey,
            unitKey = lesson1.unitKey
        )
        val workspace = ImportedWorkspace(
            workspaceId = "ws_1",
            gradeKey = "G07",
            rootPath = "/tmp/ws",
            title = "الصف السابع",
            books = listOf(book),
            lessons = listOf(lesson1),
            filesCount = 1,
            warnings = emptyList()
        )
        var openedLesson: LessonRef? = null

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    Box(modifier = Modifier.width(412.dp).height(900.dp)) {
                        LearnerMasteryScreen(
                            concepts = listOf(weakConcept),
                            questions = listOf(question),
                            questionStats = emptyMap(),
                            totalPoints = 90,
                            onLaunchReinforcement = {},
                            learningProgressReport = LearningProgressReport(
                                questionAttemptsCount = 4,
                                latestAccuracyPercent = 85,
                                stableConceptsCount = 1,
                                eligibleConceptsCount = 1
                            ),
                            workspace = workspace,
                            assessments = listOf(assessment),
                            assessmentAttempts = listOf(attempt),
                            onOpenLessonInContent = { openedLesson = it }
                        )
                    }
                }
            }
        }

        // Tab 1: ASSESSMENTS
        composeRule.onNodeWithTag("mastery_assessments_card").assertIsDisplayed()
        composeRule.onAllNodesWithTag("mastery_attempts_history_card").assertCountEquals(0)
        composeRule.onAllNodesWithTag("mastery_concept_card_الكسور").assertCountEquals(0)

        // Tab 2: CONCEPTS + direct open-lesson link
        composeRule.onNodeWithTag("mastery_tab_concepts").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mastery_next_step_card").assertIsDisplayed()
        composeRule.onNodeWithTag("learner_mastery_scroll")
            .performScrollToNode(hasTestTag("mastery_open_lesson_الكسور"))
        composeRule.onNodeWithTag("mastery_open_lesson_الكسور").performClick()
        assertEquals(lesson1.lessonKey, openedLesson?.lessonKey)
        composeRule.onAllNodesWithTag("mastery_assessments_card").assertCountEquals(0)

        // Tab 3: RESULTS
        composeRule.onNodeWithTag("mastery_tab_results").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("learning_progress_report_card").assertIsDisplayed()
        composeRule.onNodeWithTag("learner_mastery_scroll")
            .performScrollToNode(hasTestTag("mastery_attempts_history_card"))
        composeRule.onNodeWithTag("mastery_attempt_row_${attempt.id}").assertIsDisplayed()
        composeRule.onAllNodesWithTag("mastery_assessments_card").assertCountEquals(0)
    }

    @Test
    fun studentStudyDialogSeparatesContentTabsFromQuizGateWithClearModeBanner() {
        val lesson = sampleLesson()

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    StudentStudyDialog(
                        lesson = lesson,
                        drafts = emptyList(),
                        packages = emptyList(),
                        lessonQuestions = emptyList(),
                        isCompleted = false,
                        showAdminShortcuts = false,
                        lessonQuizPassPercent = 70,
                        onSubmitLessonQuiz = { _, _ -> },
                        onDismiss = {}
                    )
                }
            }
        }

        // Source page tab remains hidden for students
        composeRule.onAllNodesWithTag("student_study_tab_0").assertCountEquals(0)
        // Content mode cue is shown initially
        composeRule.onNodeWithTag("student_study_mode_banner").assertIsDisplayed()
        composeRule.onNodeWithText("وضع المحتوى والشرح التفاعلي", substring = true).assertIsDisplayed()

        // Switching to tab 3 transitions explicitly into the pass-quiz gate mode
        composeRule.onNodeWithTag("student_study_tab_3").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("وضع التقييم وبوابة الاجتياز", substring = true).assertIsDisplayed()
    }
}
