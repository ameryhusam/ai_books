package com.example.ui

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.LayoutDirection
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AiGenerationService
import com.example.data.local.ConceptEntity
import com.example.data.local.EduMiniDatabase
import com.example.data.local.QuestionConceptEntity
import com.example.data.local.QuestionEntity
import com.example.data.packageimport.InteractivePackageImporter
import com.example.data.repository.EduMiniRepository
import com.example.data.security.ProviderStorage
import com.example.data.workspace.PdfBookSplitter
import com.example.data.workspace.WorkspaceImporter
import com.example.model.AssessmentKind
import com.example.model.AssessmentRecord
import com.example.model.BookRef
import com.example.model.ImportedWorkspace
import com.example.model.LessonRef
import com.example.model.QuestionDifficulty
import com.example.model.QuestionItem
import com.example.model.QuestionSourceType
import com.example.model.QuestionType
import com.example.ui.screens.QuestionBankScreen
import com.example.ui.theme.EduMiniTheme
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class QuestionBankPassQuizUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: EduMiniDatabase
    private lateinit var repository: EduMiniRepository

    private val lesson = LessonRef(
        grade = "G07",
        rootPath = "/tmp/ws",
        bookKey = "SCI",
        bookTitle = "العلوم",
        subjectKey = "SCI",
        unitKey = "unit_1",
        unitTitle = "الوحدة الأولى",
        lessonKey = "lesson_1",
        title = "الحركة"
    )

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = EduMiniRepository(
            dao = db.eduMiniDao(),
            providerStorage = ProviderStorage(context),
            workspaceImporter = WorkspaceImporter(context),
            aiGenerationService = AiGenerationService(),
            pdfBookSplitter = PdfBookSplitter(context),
            interactivePackageImporter = InteractivePackageImporter(context),
            appContext = context,
            roomDatabase = db
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun openingQuestionBankShowsEmptyPassQuizStateWithoutAutoEnablingAnyQuestion() {
        val toggleCalls = mutableListOf<Pair<String, Boolean>>()
        val qMcq = sampleQuestion("q_mcq", QuestionType.MCQ, reviewed = true)
        val qTf = sampleQuestion(
            "q_tf",
            QuestionType.TRUE_FALSE,
            options = listOf("صحيح", "خطأ"),
            correctAnswer = "صحيح",
            reviewed = true
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    QuestionBankScreen(
                        questions = listOf(qMcq, qTf),
                        selectedLesson = lesson,
                        hasWorkspace = true,
                        onAddManualQuestion = { _, _, _, _, _, _, _ -> },
                        onToggleReviewed = { _, _ -> },
                        onSetLessonPassQuizMembership = { id, included -> toggleCalls += id to included },
                        onDeleteQuestion = {},
                        onQuizCompleted = { _, _, _, _ -> },
                        onOpenStudio = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        assertTrue(toggleCalls.isEmpty())
        scrollListToTag("lesson_pass_quiz_summary_card")
        composeRule.onNodeWithTag("lesson_pass_quiz_summary_card").assertIsDisplayed()
        composeRule.onNodeWithTag("lesson_pass_quiz_selected_count").assertTextContains("0", substring = true)
        composeRule.onNodeWithTag("lesson_pass_quiz_empty_state").assertIsDisplayed()
        composeRule.onAllNodesWithTag("pass_quiz_badge_q_mcq").assertCountEquals(0)
        composeRule.onAllNodesWithTag("pass_quiz_badge_q_tf").assertCountEquals(0)
    }

    @Test
    fun togglingEligibleQuestionPersistsMembershipInRoomAndUpdatesUiCountAndBadge() {
        runBlocking {
            val dao = db.eduMiniDao()
            val qMcq = sampleQuestion("q_mcq", QuestionType.MCQ, reviewed = true)
            val qShort = sampleQuestion(
                "q_short",
                QuestionType.SHORT_ANSWER,
                options = emptyList(),
                correctAnswer = "إجابة نموذجية",
                reviewed = true
            )
            val qUnreviewed = sampleQuestion("q_unrev", QuestionType.MCQ, reviewed = false)
            dao.insertQuestions(listOf(qMcq.toTestEntity(), qShort.toTestEntity(), qUnreviewed.toTestEntity()))

            composeRule.setContent {
                val scope = rememberCoroutineScope()
                val questions by repository.observeQuestionsForWorkspace("ws-ui").collectAsState(initial = emptyList())

                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    EduMiniTheme {
                        QuestionBankScreen(
                            questions = questions,
                            selectedLesson = lesson,
                            hasWorkspace = true,
                            onAddManualQuestion = { _, _, _, _, _, _, _ -> },
                            onToggleReviewed = { _, _ -> },
                            onSetLessonPassQuizMembership = { id, included ->
                                scope.launch {
                                    repository.setQuestionIncludedInLessonPassQuiz(id, included, lesson)
                                }
                            },
                            onDeleteQuestion = {},
                            onQuizCompleted = { _, _, _, _ -> },
                            onOpenStudio = {}
                        )
                    }
                }
            }

            composeRule.waitForIdle()
            scrollListToTag("lesson_pass_quiz_summary_card")
            composeRule.onNodeWithTag("lesson_pass_quiz_selected_count")
                .assertTextContains("0", substring = true)

            // Ineligible questions must be disabled and explain why
            scrollListToTag("toggle_pass_quiz_q_short")
            composeRule.onNodeWithTag("toggle_pass_quiz_q_short")
                .assertIsNotEnabled()
            composeRule.onNodeWithTag("pass_quiz_ineligible_reason_q_short").assertIsDisplayed()

            scrollListToTag("toggle_pass_quiz_q_unrev")
            composeRule.onNodeWithTag("toggle_pass_quiz_q_unrev")
                .assertIsNotEnabled()
            composeRule.onNodeWithTag("pass_quiz_ineligible_reason_q_unrev").assertIsDisplayed()

            // Eligible MCQ can be toggled ON and persists in Room
            scrollListToTag("toggle_pass_quiz_q_mcq")
            composeRule.onNodeWithTag("toggle_pass_quiz_q_mcq")
                .assertIsEnabled()
                .performClick()

            composeRule.waitUntil(timeoutMillis = 3_000) {
                composeRule.onAllNodesWithTag("pass_quiz_badge_q_mcq").fetchSemanticsNodes().isNotEmpty()
            }

            assertTrue(dao.getQuestionById("q_mcq")!!.includedInLessonPassQuiz)
            assertFalse(dao.getQuestionById("q_short")!!.includedInLessonPassQuiz)
            assertFalse(dao.getQuestionById("q_unrev")!!.includedInLessonPassQuiz)

            scrollListToTag("pass_quiz_badge_q_mcq")
            composeRule.onNodeWithTag("pass_quiz_badge_q_mcq").assertIsDisplayed()
            scrollListToTag("lesson_pass_quiz_summary_card")
            composeRule.onNodeWithTag("lesson_pass_quiz_selected_count")
                .assertTextContains("1", substring = true)
            composeRule.onAllNodesWithTag("lesson_pass_quiz_empty_state").assertCountEquals(0)

            // Toggling OFF persists removal
            scrollListToTag("toggle_pass_quiz_q_mcq")
            composeRule.onNodeWithTag("toggle_pass_quiz_q_mcq")
                .performClick()
            composeRule.waitUntil(timeoutMillis = 3_000) {
                composeRule.onAllNodesWithTag("pass_quiz_badge_q_mcq").fetchSemanticsNodes().isEmpty()
            }

            assertFalse(dao.getQuestionById("q_mcq")!!.includedInLessonPassQuiz)
            composeRule.onAllNodesWithTag("pass_quiz_badge_q_mcq").assertCountEquals(0)
            scrollListToTag("lesson_pass_quiz_summary_card")
            composeRule.onNodeWithTag("lesson_pass_quiz_selected_count")
                .assertTextContains("0", substring = true)
        }
    }

    @Test
    fun curriculumHierarchyFiltersQuestionsFromSubjectToBookUnitAndLesson() {
        val scienceQuestion = sampleQuestion("q_science", QuestionType.MCQ)
        val mathQuestion = sampleQuestion("q_math", QuestionType.MCQ).copy(
            bookKey = "MATH",
            unitKey = "math_unit",
            lessonKey = "math_lesson",
            lessonTitle = "الجمع"
        )
        val scienceLesson = lesson
        val mathLesson = lesson.copy(
            bookKey = "MATH",
            bookTitle = "الرياضيات",
            subjectKey = "MATH",
            unitKey = "math_unit",
            unitTitle = "الأعداد",
            lessonKey = "math_lesson",
            title = "الجمع"
        )
        val workspace = ImportedWorkspace(
            workspaceId = "ws-ui",
            gradeKey = "G07",
            rootPath = "/tmp/ws",
            title = "مساحة الاختبار",
            books = listOf(
                BookRef("SCI", "العلوم", "SCI", relativePath = "science", lessonsCount = 1, subjectName = "العلوم"),
                BookRef("MATH", "الرياضيات", "MATH", relativePath = "math", lessonsCount = 1, subjectName = "الرياضيات")
            ),
            lessons = listOf(scienceLesson, mathLesson),
            filesCount = 2,
            warnings = emptyList()
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    QuestionBankScreen(
                        questions = listOf(scienceQuestion, mathQuestion),
                        selectedLesson = null,
                        hasWorkspace = true,
                        onAddManualQuestion = { _, _, _, _, _, _, _ -> },
                        onToggleReviewed = { _, _ -> },
                        onDeleteQuestion = {},
                        onQuizCompleted = { _, _, _, _ -> },
                        onOpenStudio = {},
                        workspace = workspace
                    )
                }
            }
        }

        composeRule.waitForIdle()
        scrollListToTag("qb_hierarchy_grade")
        composeRule.onNodeWithTag("qb_hierarchy_grade").assertTextContains("المسار الأكاديمي")
        composeRule.onNodeWithTag("qb_hierarchy_subject_dropdown").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("qb_hierarchy_subject_SCI").performClick()
        composeRule.waitForIdle()
        scrollListToTag("question_card_q_science")
        composeRule.onNodeWithTag("question_card_q_science").assertIsDisplayed()
        composeRule.onAllNodesWithTag("question_card_q_math").assertCountEquals(0)

        scrollListToTag("qb_hierarchy_book_dropdown")
        composeRule.onNodeWithTag("qb_hierarchy_book_dropdown").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("qb_hierarchy_book_SCI").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("qb_hierarchy_unit_dropdown").assertIsDisplayed()
        composeRule.onNodeWithTag("qb_hierarchy_unit_dropdown").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("qb_hierarchy_unit_unit_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("qb_hierarchy_lesson_dropdown").assertIsDisplayed()
        composeRule.onNodeWithTag("qb_hierarchy_lesson_dropdown").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("qb_hierarchy_lesson_lesson_1").performClick()
        composeRule.waitForIdle()
        scrollListToTag("question_card_q_science")
        composeRule.onNodeWithTag("question_card_q_science").assertIsDisplayed()
        composeRule.onAllNodesWithTag("question_card_q_math").assertCountEquals(0)
    }

    @Test
    fun globalSubjectScopeUpdatesAllTabsAndIncludesEmptySubjects() {
        val sciQ = sampleQuestion("q_sci", QuestionType.MCQ)
        val mathQ = sampleQuestion("q_math", QuestionType.MCQ).copy(
            bookKey = "MATH",
            unitKey = "u_math",
            lessonKey = "l_math",
            lessonTitle = "الكسور"
        )
        val sciAssessment = AssessmentRecord(
            id = "asm_sci",
            workspaceId = "ws-ui",
            title = "اختبار العلوم",
            kind = AssessmentKind.QUIZ,
            questionIds = listOf("q_sci"),
            timeLimitMinutes = 10,
            passScorePercent = 70,
            createdAt = "2026-12-04T00:00:00Z"
        )
        val mathAssessment = sciAssessment.copy(id = "asm_math", title = "اختبار الرياضيات", questionIds = listOf("q_math"))
        val sciConcept = ConceptEntity(
            id = "c_sci", workspaceId = "ws-ui", conceptKey = "motion", title = "الحركة",
            description = "", sourceEvidence = "ص1", reviewStatus = "APPROVED", createdAt = "2026-12-04"
        )
        val mathConcept = ConceptEntity(
            id = "c_math", workspaceId = "ws-ui", conceptKey = "fractions", title = "الكسور",
            description = "", sourceEvidence = "ص2", reviewStatus = "APPROVED", createdAt = "2026-12-04"
        )
        val workspace = ImportedWorkspace(
            workspaceId = "ws-ui",
            gradeKey = "G07",
            rootPath = "/tmp/ws",
            title = "مساحة الاختبار",
            books = listOf(
                BookRef("SCI", "العلوم", "SCI", relativePath = "sci", lessonsCount = 1, subjectName = "العلوم", partKey = "P01"),
                BookRef("MATH", "الرياضيات", "MATH", relativePath = "math", lessonsCount = 1, subjectName = "الرياضيات", partKey = "P02"),
                BookRef("ARAB", "اللغة العربية", "ARAB", relativePath = "arab", lessonsCount = 0, subjectName = "اللغة العربية")
            ),
            lessons = listOf(lesson),
            filesCount = 3,
            warnings = emptyList()
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    QuestionBankScreen(
                        questions = listOf(sciQ, mathQ),
                        assessments = listOf(sciAssessment, mathAssessment),
                        concepts = listOf(sciConcept, mathConcept),
                        questionConceptMappings = listOf(
                            QuestionConceptEntity("ws-ui", "q_sci", "c_sci", "2026-12-04", "teacher"),
                            QuestionConceptEntity("ws-ui", "q_math", "c_math", "2026-12-04", "teacher")
                        ),
                        canManageConcepts = true,
                        selectedLesson = null,
                        hasWorkspace = true,
                        onAddManualQuestion = { _, _, _, _, _, _, _ -> },
                        onToggleReviewed = { _, _ -> },
                        onDeleteQuestion = {},
                        onQuizCompleted = { _, _, _, _ -> },
                        onOpenStudio = {},
                        workspace = workspace
                    )
                }
            }
        }

        composeRule.waitForIdle()
        scrollListToTag("qb_hierarchy_subject_dropdown")
        composeRule.onNodeWithTag("qb_hierarchy_subject_dropdown").performClick()
        composeRule.waitForIdle()
        // Empty subject (0 questions) must remain selectable
        composeRule.onNodeWithTag("qb_hierarchy_subject_ARAB").assertExists()
        composeRule.onNodeWithTag("qb_hierarchy_subject_SCI").performClick()
        composeRule.waitForIdle()

        // Assessments tab reflects scoped science assessment only
        scrollListToTag("qb_tab_assessments")
        composeRule.onNodeWithTag("qb_tab_assessments").assertTextContains("1", substring = true).performClick()
        composeRule.waitForIdle()
        scrollListToTag("start_assessment_asm_sci")
        composeRule.onNodeWithTag("start_assessment_asm_sci").assertIsDisplayed()
        composeRule.onAllNodesWithTag("start_assessment_asm_math").assertCountEquals(0)

        // Concepts tab reflects scoped science concept only
        scrollListToTag("qb_tab_concepts")
        composeRule.onNodeWithTag("qb_tab_concepts").assertTextContains("1", substring = true).performClick()
        composeRule.waitForIdle()
        scrollListToTag("concept_card_c_sci")
        composeRule.onNodeWithTag("concept_card_c_sci").assertIsDisplayed()
        composeRule.onAllNodesWithTag("concept_card_c_math").assertCountEquals(0)
    }

    @Test
    fun filterBottomSheetAppliesShowsActiveChipAndClearsAndHidesEmptyPreviewStrip() {
        val easyQ = sampleQuestion("q_easy", QuestionType.MCQ, reviewed = false).copy(difficulty = QuestionDifficulty.EASY)
        val hardQ = sampleQuestion("q_hard", QuestionType.MCQ, reviewed = false).copy(difficulty = QuestionDifficulty.HARD)

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    QuestionBankScreen(
                        questions = listOf(easyQ, hardQ),
                        selectedLesson = null,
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

        composeRule.waitForIdle()
        // No reviewed playable questions -> preview strip stays hidden instead of showing misleading disabled buttons
        composeRule.onAllNodesWithTag("qb_student_preview_strip").assertCountEquals(0)

        scrollListToTag("qb_open_filters_button")
        composeRule.onNodeWithTag("qb_open_filters_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("qb_filters_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("qb_diff_hard").performScrollTo()
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("qb_filters_sheet_apply_button").assertTextContains("1", substring = true)
        composeRule.onNodeWithTag("qb_filters_sheet_apply_button").performClick()
        composeRule.waitForIdle()

        scrollListToTag("qb_active_chip_diff")
        composeRule.onNodeWithTag("qb_active_chip_diff").assertIsDisplayed()
        scrollListToTag("question_card_q_hard")
        composeRule.onNodeWithTag("question_card_q_hard").assertIsDisplayed()
        composeRule.onAllNodesWithTag("question_card_q_easy").assertCountEquals(0)

        scrollListToTag("qb_clear_filters_button")
        composeRule.onNodeWithTag("qb_clear_filters_button").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("qb_active_filters_row").assertCountEquals(0)
        scrollListToTag("question_card_q_easy")
        composeRule.onNodeWithTag("question_card_q_easy").assertIsDisplayed()
    }

    private fun scrollListToTag(tag: String) {
        composeRule.onNodeWithTag("question_bank_list")
            .performScrollToNode(hasTestTag(tag))
        composeRule.waitForIdle()
    }

    private fun sampleQuestion(
        id: String,
        type: QuestionType,
        options: List<String> = listOf("أ", "ب"),
        correctAnswer: String = "أ",
        reviewed: Boolean = true
    ) = QuestionItem(
        id = id,
        workspaceId = "ws-ui",
        gradeKey = "G07",
        bookKey = lesson.bookKey,
        unitKey = lesson.unitKey,
        lessonKey = lesson.lessonKey,
        lessonTitle = lesson.title,
        type = type,
        prompt = "سؤال $id",
        options = options,
        correctAnswer = correctAnswer,
        rationale = "تفسير",
        difficulty = QuestionDifficulty.MEDIUM,
        sourcePages = "4",
        fingerprint = "fp-$id",
        reviewed = reviewed,
        createdAt = "2026-12-04T00:00:00Z",
        conceptTag = "الحركة",
        sourceType = QuestionSourceType.BOOK_EXTRACTED,
        includedInLessonPassQuiz = false
    )

    private fun QuestionItem.toTestEntity() = QuestionEntity(
        id = id,
        workspaceId = workspaceId,
        gradeKey = gradeKey,
        bookKey = bookKey,
        unitKey = unitKey,
        lessonKey = lessonKey,
        lessonTitle = lessonTitle,
        type = type.id,
        prompt = prompt,
        optionsJson = Json.encodeToString(options),
        correctAnswer = correctAnswer,
        rationale = rationale,
        difficulty = difficulty.id,
        sourcePages = sourcePages,
        fingerprint = fingerprint,
        reviewed = reviewed,
        createdAt = createdAt,
        conceptTag = conceptTag,
        draftId = draftId,
        templateId = templateId,
        promptUsed = promptUsed,
        responseSchemaJson = responseSchemaJson,
        sourceIndexSha256 = sourceIndexSha256,
        sourceType = sourceType.id,
        includedInLessonPassQuiz = includedInLessonPassQuiz
    )
}
