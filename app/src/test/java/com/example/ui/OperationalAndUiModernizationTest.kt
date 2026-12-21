package com.example.ui

import android.content.Context
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AiExecutionRequest
import com.example.data.ai.AiGenerationService
import com.example.data.local.EduMiniDatabase
import com.example.data.local.LessonProgressEntity
import com.example.data.packageimport.InteractivePackageImporter
import com.example.data.repository.EduMiniRepository
import com.example.data.security.ProviderStorage
import com.example.data.workspace.PdfBookSplitter
import com.example.data.workspace.WorkspaceImporter
import com.example.model.BookRef
import com.example.model.ImportedWorkspace
import com.example.model.LearnerProfile
import com.example.model.LessonRef
import com.example.model.ParentProgressSummary
import com.example.model.ParentSubjectSummary
import com.example.model.ProviderConfig
import com.example.model.ProviderType
import com.example.model.QuestionAttemptRecord
import com.example.model.QuestionDifficulty
import com.example.model.QuestionItem
import com.example.model.QuestionSourceType
import com.example.model.QuestionType
import com.example.model.WorkspaceSummary
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.ConceptReinforcementQuizDialog
import com.example.ui.screens.ParentDashboardScreen
import com.example.ui.screens.QuestionBankScreen
import com.example.ui.theme.EduMiniTheme
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OperationalAndUiModernizationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun executeRedactsPiiWhenCallerSkipsBuildPrompt() = runBlocking {
        val server = MockWebServer()
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"choices":[{"message":{"content":"{\"ok\":true}"}}],"usage":{"total_tokens":12}}"""
            )
        )
        server.start()
        try {
            val service = AiGenerationService(
                context = null,
                client = OkHttpClient()
            )
            val profile = ProviderConfig(
                id = "openai-pii-test",
                provider = ProviderType.OPENAI_COMPATIBLE,
                label = "OpenAI Mock",
                model = "gpt-test",
                baseUrl = server.url("/v1").toString(),
                apiKey = "secret-openai-key",
                enabled = true,
                createdAt = 1L
            )
            val rawPrompt = "إجابة الطالب: راسلني على student.name@school.edu أو +966501234567"

            service.execute(
                AiExecutionRequest(
                    prompt = rawPrompt,
                    providers = listOf(profile),
                    selectedProvider = ProviderType.OPENAI_COMPATIBLE,
                    requestedModelId = "gpt-test",
                    requestedProfileId = profile.id
                )
            )

            val recordedBody = server.takeRequest().body.readUtf8()
            assertFalse(recordedBody.contains("student.name@school.edu"))
            assertFalse(recordedBody.contains("+966501234567"))
            assertTrue(recordedBody.contains("[REDACTED_EMAIL]"))
            assertTrue(recordedBody.contains("[REDACTED_PHONE]"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun computeDashboardSummaryPrioritizesUnlockedRemediationLessonAndRespectsSequenceGate() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = EduMiniDatabase.getInstance(context)
        val repo = EduMiniRepository(
            dao = db.eduMiniDao(),
            providerStorage = ProviderStorage(context),
            workspaceImporter = WorkspaceImporter(context),
            aiGenerationService = AiGenerationService(),
            pdfBookSplitter = PdfBookSplitter(context),
            interactivePackageImporter = InteractivePackageImporter(context)
        )
        val wsId = "ws_adaptive"
        val bookKey = "G07|2026|SCI|COURSE|P01"
        val book = BookRef(
            bookKey = bookKey,
            editionKey = "2026",
            title = "العلوم",
            subjectKey = "SCI",
            relativePath = "G07/2026/SCI/COURSE/P01",
            lessonsCount = 3
        )
        val lesson1 = LessonRef(
            grade = "G07",
            rootPath = "/tmp/ws",
            bookKey = bookKey,
            bookTitle = "العلوم",
            subjectKey = "SCI",
            unitKey = "U01",
            unitTitle = "الوحدة الأولى",
            lessonKey = "L01",
            title = "الدرس الأول",
            workspaceId = wsId,
            sortOrder = 0
        )
        val lesson2 = lesson1.copy(lessonKey = "L02", title = "الدرس الثاني", sortOrder = 1)
        val lesson3 = lesson1.copy(lessonKey = "L03", title = "الدرس الثالث", sortOrder = 2)
        val workspace = ImportedWorkspace(
            workspaceId = wsId,
            gradeKey = "G07",
            title = "الصف السابع",
            rootPath = "/tmp/ws",
            books = listOf(book),
            lessons = listOf(lesson1, lesson2, lesson3),
            filesCount = 3,
            warnings = emptyList()
        )
        val qL3 = QuestionItem(
            id = "q_l3",
            workspaceId = wsId,
            gradeKey = "G07",
            bookKey = bookKey,
            unitKey = "U01",
            lessonKey = "L03",
            lessonTitle = "الدرس الثالث",
            type = QuestionType.MCQ,
            prompt = "سؤال الدرس الثالث",
            options = listOf("أ", "ب"),
            correctAnswer = "أ",
            rationale = "",
            difficulty = QuestionDifficulty.EASY,
            sourceType = QuestionSourceType.AI_GENERATED,
            conceptTag = "مفهوم الثالث",
            reviewed = true
        )
        val qL2 = qL3.copy(
            id = "q_l2",
            lessonKey = "L02",
            lessonTitle = "الدرس الثاني",
            prompt = "سؤال الدرس الثاني",
            conceptTag = "مفهوم الثاني"
        )
        val attL3Wrong = QuestionAttemptRecord(
            id = "att_l3_wrong",
            workspaceId = wsId,
            userId = "learner_1",
            questionId = "q_l3",
            conceptTag = "مفهوم الثالث",
            selectedAnswer = "ب",
            isCorrect = false,
            sourceMode = "lesson_quiz",
            answeredAt = "2026-12-01"
        )
        val attL2Wrong = QuestionAttemptRecord(
            id = "att_l2_wrong",
            workspaceId = wsId,
            userId = "learner_1",
            questionId = "q_l2",
            conceptTag = "مفهوم الثاني",
            selectedAnswer = "ب",
            isCorrect = false,
            sourceMode = "lesson_quiz",
            answeredAt = "2026-12-02"
        )

        // Even with weak concept on L03, nextRecommendedLesson must NOT jump past locked gate: L01 comes first
        val beforeL1 = repo.computeDashboardSummary(
            workspace = workspace,
            drafts = emptyList(),
            packages = emptyList(),
            progressRows = emptyList(),
            questions = listOf(qL3),
            questionAttempts = listOf(attL3Wrong)
        )
        assertEquals("L01", beforeL1.nextRecommendedLesson?.lessonKey)

        // Once L01 is completed and L02 has a weak-concept attempt, L02 is unlocked & prioritized
        val l1Done = listOf(
            LessonProgressEntity(
                workspaceId = wsId,
                bookKey = bookKey,
                unitKey = "U01",
                lessonKey = "L01",
                completed = true,
                pointsEarned = 20,
                userId = "learner_1"
            )
        )
        val afterL1 = repo.computeDashboardSummary(
            workspace = workspace,
            drafts = emptyList(),
            packages = emptyList(),
            progressRows = l1Done,
            questions = listOf(qL2, qL3),
            questionAttempts = listOf(attL2Wrong, attL3Wrong)
        )
        assertEquals("L02", afterL1.nextRecommendedLesson?.lessonKey)
    }

    @Test
    fun questionBankScreenDeduplicatesAndFiltersSubjectsUsingCatalogNames() {
        val sciBook = BookRef(
            bookKey = "G04_SCI_LOWER",
            title = "العلوم",
            subjectKey = "sci ",
            subjectName = null,
            relativePath = "books/sci",
            lessonsCount = 1
        )
        val mathBook = BookRef(
            bookKey = "G04_MATH",
            title = "الرياضيات",
            subjectKey = "MATH",
            subjectName = null,
            relativePath = "books/math",
            lessonsCount = 1
        )
        val sciLesson = LessonRef(
            grade = "G04",
            rootPath = "/tmp/ws",
            bookKey = sciBook.bookKey,
            bookTitle = sciBook.title,
            subjectKey = "sci ",
            unitKey = "U01",
            unitTitle = "الوحدة 1",
            lessonKey = "L_SCI",
            title = "الطاقة",
            workspaceId = "ws_qb"
        )
        val mathLesson = LessonRef(
            grade = "G04",
            rootPath = "/tmp/ws",
            bookKey = mathBook.bookKey,
            bookTitle = mathBook.title,
            subjectKey = "MATH",
            unitKey = "U01",
            unitTitle = "الوحدة 1",
            lessonKey = "L_MATH",
            title = "الأعداد",
            workspaceId = "ws_qb"
        )
        val sciQuestion = QuestionItem(
            id = "q_sci_1",
            workspaceId = "ws_qb",
            gradeKey = "G04",
            bookKey = sciBook.bookKey,
            unitKey = "U01",
            lessonKey = "L_SCI",
            lessonTitle = "الطاقة",
            type = QuestionType.MCQ,
            prompt = "ما مصدر الطاقة؟",
            options = listOf("الشمس", "القمر"),
            correctAnswer = "الشمس",
            rationale = "",
            difficulty = QuestionDifficulty.EASY,
            sourceType = QuestionSourceType.AI_GENERATED,
            reviewed = true
        )
        val mathQuestion = QuestionItem(
            id = "q_math_1",
            workspaceId = "ws_qb",
            gradeKey = "G04",
            bookKey = mathBook.bookKey,
            unitKey = "U01",
            lessonKey = "L_MATH",
            lessonTitle = "الأعداد",
            type = QuestionType.MCQ,
            prompt = "كم ناتج 2+3؟",
            options = listOf("5", "6"),
            correctAnswer = "5",
            rationale = "",
            difficulty = QuestionDifficulty.EASY,
            sourceType = QuestionSourceType.AI_GENERATED,
            reviewed = true
        )
        val workspace = ImportedWorkspace(
            workspaceId = "ws_qb",
            gradeKey = "G04",
            title = "الصف الرابع",
            rootPath = "/tmp/ws",
            books = listOf(sciBook, mathBook),
            lessons = listOf(sciLesson, mathLesson),
            filesCount = 2,
            warnings = emptyList()
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    Box(modifier = Modifier.width(412.dp).height(900.dp)) {
                        QuestionBankScreen(
                            questions = listOf(sciQuestion, mathQuestion),
                            workspace = workspace,
                            subjectNamesByKey = mapOf("SCI" to "العلوم", "MATH" to "الرياضيات"),
                            selectedLesson = sciLesson,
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
        }

        // Scroll to hierarchy filters, open subject dropdown, verify resolved Arabic catalog name "العلوم", and filter canonical "SCI"
        composeRule.onNodeWithTag("question_bank_list")
            .performScrollToNode(hasTestTag("qb_hierarchy_subject_dropdown"))
        composeRule.onNodeWithTag("qb_hierarchy_subject_dropdown").performClick()
        composeRule.onNodeWithText("العلوم", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("qb_hierarchy_subject_SCI").performClick()

        composeRule.onNodeWithTag("question_bank_list")
            .performScrollToNode(hasTestTag("question_card_q_sci_1"))
        composeRule.onNodeWithTag("question_card_q_sci_1").assertIsDisplayed()
        composeRule.onAllNodesWithTag("question_card_q_math_1").assertCountEquals(0)
    }

    @Test
    fun conceptReinforcementQuizDialogDisplaysAccessiblePendingReviewBanner() {
        val analyticQuestion = QuestionItem(
            id = "q_analytic_1",
            workspaceId = "ws_1",
            gradeKey = "G04",
            bookKey = "B1",
            unitKey = "U01",
            lessonKey = "L01",
            lessonTitle = "الدرس",
            type = QuestionType.FIND_ERROR,
            prompt = "اكتشف الخطأ في الجملة التالية.",
            options = emptyList(),
            correctAnswer = "الصواب هو كذا",
            rationale = "",
            difficulty = QuestionDifficulty.MEDIUM,
            sourceType = QuestionSourceType.AI_GENERATED,
            reviewed = true
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    ConceptReinforcementQuizDialog(
                        title = "تقوية: الفهم",
                        questions = listOf(analyticQuestion),
                        questionStats = emptyMap(),
                        onRecordAttempts = { _, _ -> },
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.onNodeWithText("موضع الخطأ وسبب اكتشافه").performTextInput("إجابة الطالب التحليلية")
        composeRule.onNodeWithText("تسجيل الإجابة").performClick()
        composeRule.onNodeWithText("إنهاء جلسة التقوية").performClick()

        composeRule.onNodeWithText("هناك 1 إجابة تحليلية بانتظار مراجعة المعلم. النتيجة الحالية مبدئية.")
            .assertIsDisplayed()
    }

    @Test
    fun adminDashboardDisplaysLocalizedGradeNames() {
        val learner = LearnerProfile(userId = "l_4", displayName = "سالم", enrolledGradeKey = "G04")
        var searchOpened = false
        var reportExported = false
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    Box(modifier = Modifier.width(800.dp).height(900.dp)) {
                        AdminDashboardScreen(
                            workspaces = listOf(WorkspaceSummary("ws4", "G04", "الصف الرابع الأساسي", 2, 1L)),
                            activeWorkspaceId = "ws4",
                            availableLearners = listOf(learner),
                            activeLearner = learner,
                            onCreateClassroom = { _, _ -> },
                            onBindDirectFolder = {},
                            onOpenClassInLibrary = {},
                            onDeleteClassroom = {},
                            onAddLearner = { _, _ -> },
                            onUpdateLearnerGrade = { _, _ -> },
                            onDeleteLearner = {},
                            gradeNamesByKey = mapOf("G04" to "الصف الرابع الأساسي"),
                            onOpenGlobalSearch = { searchOpened = true },
                            onExportLearningReport = { reportExported = true }
                        )
                    }
                }
            }
        }
        composeRule.onNodeWithTag("admin_global_search_button").performClick()
        composeRule.onNodeWithTag("admin_export_report_button").performClick()
        assertTrue(searchOpened)
        assertTrue(reportExported)
        composeRule.onNodeWithTag("admin_dashboard_list")
            .performScrollToNode(hasTestTag("admin_tabs_bar"))
        composeRule.onNodeWithTag("admin_tab_students").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_dashboard_list")
            .performScrollToNode(hasTestTag("admin_dashboard_student_card_l_4"))
        composeRule.onNodeWithText("الصف المسجّل: الصف الرابع الأساسي").assertIsDisplayed()
    }

    @Test
    fun parentDashboardDisplaysLocalizedGradeNames() {
        val learner = LearnerProfile(userId = "l_4", displayName = "سالم", enrolledGradeKey = "G04")
        val book = BookRef(
            bookKey = "G04_SCI",
            title = "العلوم",
            subjectKey = "SCI",
            relativePath = "books/sci",
            lessonsCount = 2
        )
        val parentSummary = ParentProgressSummary(
            learner = learner,
            workspaceTitle = "الصف الرابع الأساسي",
            gradeKey = "G04",
            hasWorkspace = true,
            overallCompletionPercent = 50,
            completedLessons = 1,
            totalLessons = 2,
            subjectSummaries = listOf(
                ParentSubjectSummary(book, 1, 2, 50, 1, 80, 1, 0, "تقدم منتظم")
            )
        )
        var reportExported = false
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    Box(modifier = Modifier.width(800.dp).height(900.dp)) {
                        ParentDashboardScreen(
                            summary = parentSummary,
                            availableLearners = listOf(learner),
                            onSelectLearner = {},
                            activeParentName = "أحمد",
                            isExplicitlyLinked = true,
                            gradeNamesByKey = mapOf("G04" to "الصف الرابع الأساسي"),
                            onExportLearningReport = { reportExported = true }
                        )
                    }
                }
            }
        }
        composeRule.onNodeWithText("مرتبط رسمياً • الصف الرابع الأساسي • 1/2 درس").assertIsDisplayed()
        composeRule.onNodeWithTag("parent_export_report_button").performClick()
        assertTrue(reportExported)
    }
}
