package com.example.ui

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
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.local.ConceptEntity
import com.example.data.local.LearningObjectiveEntity
import com.example.data.local.QuestionConceptEntity
import com.example.model.AssessmentKind
import com.example.model.AssessmentRecord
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
import com.example.model.LearningUnitPath
import com.example.model.LessonConceptOption
import com.example.model.LessonRef
import com.example.model.MasteryStatus
import com.example.model.QuestionDifficulty
import com.example.model.QuestionItem
import com.example.model.QuestionSourceType
import com.example.model.QuestionType
import com.example.model.TaskType
import com.example.model.UnitCompletionStatus
import com.example.model.UserRole
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.ui.components.GlobalSearchDialog
import com.example.ui.components.StudentStudyDialog
import com.example.ui.screens.LearnerMasteryScreen
import com.example.ui.screens.StudentContentScreen
import com.example.ui.screens.StudentHomeScreen
import com.example.ui.theme.EduMiniTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StudentEducationalStructureUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleLesson(
        bookKey: String = "G07_2026_MATH_COURSE_P01",
        bookTitle: String = "الرياضيات - الجزء الأول",
        subjectKey: String = "MATH",
        unitKey: String = "U01",
        unitTitle: String = "الأعداد الصحيحة",
        lessonKey: String = "L01",
        title: String = "جمع الأعداد الصحيحة"
    ) = LessonRef(
        grade = "G07",
        rootPath = "/tmp/ws",
        bookKey = bookKey,
        bookTitle = bookTitle,
        subjectKey = subjectKey,
        unitKey = unitKey,
        unitTitle = unitTitle,
        lessonKey = lessonKey,
        title = title,
        workspaceId = "ws_1"
    )

    @Test
    fun studentStudyDialogShowsOnlyPublishedDraftsAndApprovedObjectivesConcepts() {
        val lesson = sampleLesson()
        val publishedDraft = DraftRecord(
            id = "d_pub",
            workspaceId = "ws_1",
            grade = "G07",
            bookKey = lesson.bookKey,
            unitKey = lesson.unitKey,
            lessonKey = lesson.lessonKey,
            task = TaskType.EXPLANATION,
            title = lesson.title,
            provider = "gemini",
            model = "gemini-2.5-flash",
            createdAt = "2026-12-01",
            content = "شرح منشور للمتعلم لجمع الأعداد الصحيحة",
            status = DraftStatus.PUBLISHED.id,
            version = 2
        )
        val approvedOnlyDraft = DraftRecord(
            id = "d_app",
            workspaceId = "ws_1",
            grade = "G07",
            bookKey = lesson.bookKey,
            unitKey = lesson.unitKey,
            lessonKey = lesson.lessonKey,
            task = TaskType.SUMMARY,
            title = lesson.title,
            provider = "gemini",
            model = "gemini-2.5-flash",
            createdAt = "2026-12-01",
            content = "ملخص معتمد غير منشور لا يظهر للطالب",
            status = DraftStatus.APPROVED.id,
            version = 1
        )
        val approvedObjective = LearningObjectiveEntity(
            id = "obj_1",
            workspaceId = "ws_1",
            bookKey = lesson.bookKey,
            unitKey = lesson.unitKey,
            lessonKey = lesson.lessonKey,
            objectiveKey = "OBJ1",
            title = "يجمع الطالب عددين صحيحين مختلفَي الإشارة",
            description = "",
            performanceIndicator = "يحل 3 مسائل بدقة",
            cognitiveLevel = "تطبيق",
            sourceEvidence = "ص 12",
            reviewStatus = "APPROVED",
            createdAt = "2026-12-01"
        )
        val draftObjective = approvedObjective.copy(
            id = "obj_draft",
            objectiveKey = "OBJ2",
            title = "هدف مسودة يجب ألا يظهر للطالب",
            reviewStatus = "DRAFT"
        )
        val approvedConcept = LessonConceptOption(
            id = "c_1",
            conceptKey = "INT_ADD",
            title = "جمع الأعداد الصحيحة",
            description = "قاعدة الإشارات عند الجمع",
            reviewStatus = "APPROVED"
        )
        val draftConcept = LessonConceptOption(
            id = "c_2",
            conceptKey = "DRAFT_CONCEPT",
            title = "مفهوم مسودة مخفي",
            description = "لا يظهر",
            reviewStatus = "DRAFT"
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    StudentStudyDialog(
                        lesson = lesson,
                        bookHierarchyLabel = "الرياضيات • كتاب الطالب • الجزء الأول",
                        drafts = listOf(publishedDraft, approvedOnlyDraft),
                        packages = emptyList(),
                        lessonQuestions = emptyList(),
                        learningObjectives = listOf(approvedObjective, draftObjective),
                        lessonConcepts = listOf(approvedConcept, draftConcept),
                        isCompleted = false,
                        showAdminShortcuts = false,
                        onSubmitLessonQuiz = { _, _ -> },
                        onDismiss = {}
                    )
                }
            }
        }

        // Subtitle displays hierarchy prefix
        composeRule.onNodeWithText("الرياضيات • كتاب الطالب • الجزء الأول • الأعداد الصحيحة")
            .assertIsDisplayed()

        // Approved objective & concept render; draft ones stay hidden
        composeRule.onNodeWithTag("student_lesson_objectives_concepts_card").assertIsDisplayed()
        composeRule.onNodeWithText("يجمع الطالب عددين صحيحين مختلفَي الإشارة", substring = true)
            .assertIsDisplayed()
        composeRule.onAllNodesWithText("هدف مسودة يجب ألا يظهر للطالب", substring = true)
            .assertCountEquals(0)
        composeRule.onAllNodesWithText("مفهوم مسودة مخفي", substring = true)
            .assertCountEquals(0)

        // Open Explanation & Summary tab (tab 2)
        composeRule.onNodeWithTag("student_study_tab_2").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("شرح منشور للمتعلم لجمع الأعداد الصحيحة", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onAllNodesWithText("ملخص معتمد غير منشور لا يظهر للطالب", substring = true)
            .assertCountEquals(0)
    }

    @Test
    fun globalSearchForLearnerExcludesCorrectAnswerMatchingAndUsesLearnerLabels() {
        val question = QuestionItem(
            id = "q_secret_1",
            workspaceId = "ws_1",
            gradeKey = "G07",
            bookKey = "G07_2026_SCI_COURSE_P01",
            unitKey = "U01",
            lessonKey = "L01",
            lessonTitle = "تركيب الخلية",
            type = QuestionType.MCQ,
            prompt = "ما العضية المسؤولة عن إنتاج الطاقة في الخلية؟",
            options = listOf("الميتوكوندريا", "الريبوسوم"),
            correctAnswer = "كلمة_سرية_للإجابة_لا_تظهر",
            rationale = "",
            difficulty = QuestionDifficulty.EASY,
            sourceType = QuestionSourceType.BOOK_EXTRACTED,
            reviewed = true
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    GlobalSearchDialog(
                        lessons = listOf(
                            sampleLesson(
                                bookKey = "G07_2026_SCI_COURSE_P01",
                                bookTitle = "العلوم",
                                subjectKey = "SCI",
                                lessonKey = "L01",
                                title = "تركيب الخلية"
                            )
                        ),
                        drafts = emptyList(),
                        questions = listOf(question),
                        isLearner = true,
                        onSelectLesson = {},
                        onSelectDraft = { _, _ -> },
                        onSelectQuestion = {},
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.onNodeWithText("البحث في دروسك وموادك").assertIsDisplayed()
        composeRule.onNodeWithText("المواد المنشورة").assertIsDisplayed()

        composeRule.onNodeWithTag("global_search_input")
            .performTextInput("كلمة_سرية_للإجابة_لا_تظهر")
        composeRule.waitForIdle()

        composeRule.onAllNodesWithTag("search_result_question_${question.id}").assertCountEquals(0)
    }

    @Test
    fun learnerDashboardFiltersBySubjectGroupsBooksAndHidesAdminAiButtons() {
        val mathBook = BookRef(
            bookKey = "G07_2026_MATH_COURSE_P01",
            title = "الرياضيات ج1",
            subjectKey = "MATH",
            componentKey = "COURSE",
            relativePath = "books/math_p01",
            lessonsCount = 1,
            subjectName = "الرياضيات",
            partKey = "P01"
        )
        val scienceBook = BookRef(
            bookKey = "G07_2026_SCI_COURSE_P02",
            title = "العلوم ج2",
            subjectKey = "SCI",
            componentKey = "COURSE",
            relativePath = "books/sci_p02",
            lessonsCount = 1,
            subjectName = "العلوم",
            partKey = "P02"
        )
        val mathLesson = sampleLesson(
            bookKey = mathBook.bookKey,
            bookTitle = mathBook.title,
            subjectKey = "MATH",
            unitKey = "U01_M",
            unitTitle = "وحدة الأعداد",
            lessonKey = "L01_M",
            title = "الأعداد النسبية"
        )
        val sciLesson = sampleLesson(
            bookKey = scienceBook.bookKey,
            bookTitle = scienceBook.title,
            subjectKey = "SCI",
            unitKey = "U01_S",
            unitTitle = "وحدة الخلية",
            lessonKey = "L01_S",
            title = "الخلية النباتية"
        )

        val summary = DashboardSummary(
            hasWorkspace = true,
            gradeKey = "G07",
            workspaceTitle = "الصف السابع",
            totalLessons = 2,
            preparedLessons = 2,
            completedLessons = 0,
            overallCompletionPercent = 0,
            preparationPercent = 100,
            totalPoints = 30,
            bookProgress = listOf(
                BookProgressSummary(mathBook, 0, 1, 1, 0, 100, 10),
                BookProgressSummary(scienceBook, 0, 1, 1, 0, 100, 10)
            ),
            unitPaths = listOf(
                LearningUnitPath(
                    unitKey = "U01_M",
                    unitTitle = "وحدة الأعداد",
                    bookTitle = mathBook.title,
                    completedCount = 0,
                    totalCount = 1,
                    completionPercent = 0,
                    status = UnitCompletionStatus.NOT_STARTED,
                    nodes = listOf(
                        LearningLessonNode(
                            lesson = mathLesson,
                            status = LearningNodeStatus.READY,
                            isCompleted = false,
                            draftsCount = 1,
                            approvedDraftsCount = 1,
                            packagesCount = 0,
                            publishedPackagesCount = 0,
                            pointsEarned = 0,
                            maxPossiblePoints = 25,
                            questionsCount = 2
                        )
                    ),
                    bookKey = mathBook.bookKey,
                    subjectKey = "MATH",
                    partKey = "P01",
                    sortOrder = 1
                ),
                LearningUnitPath(
                    unitKey = "U01_S",
                    unitTitle = "وحدة الخلية",
                    bookTitle = scienceBook.title,
                    completedCount = 0,
                    totalCount = 1,
                    completionPercent = 0,
                    status = UnitCompletionStatus.NOT_STARTED,
                    nodes = listOf(
                        LearningLessonNode(
                            lesson = sciLesson,
                            status = LearningNodeStatus.READY,
                            isCompleted = false,
                            draftsCount = 1,
                            approvedDraftsCount = 1,
                            packagesCount = 0,
                            publishedPackagesCount = 0,
                            pointsEarned = 0,
                            maxPossiblePoints = 25,
                            questionsCount = 2
                        )
                    ),
                    bookKey = scienceBook.bookKey,
                    subjectKey = "SCI",
                    partKey = "P02",
                    sortOrder = 1
                )
            ),
            weakConcepts = listOf(
                ConceptMasterySummary(
                    conceptTag = "الكسور",
                    lessonKey = mathLesson.lessonKey,
                    lessonTitle = mathLesson.title,
                    bookTitle = mathBook.title,
                    questionsCount = 2,
                    attemptsCount = 2,
                    correctCount = 0,
                    wrongCount = 2,
                    accuracyPercent = 0,
                    status = MasteryStatus.NEEDS_REINFORCEMENT
                )
            ),
            nextRecommendedLesson = mathLesson
        )

        var showContentScreen by mutableStateOf(false)
        var requestedTab: com.example.model.StudentAssessmentsTab? = null

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    Box(modifier = Modifier.width(412.dp).height(900.dp)) {
                        if (!showContentScreen) {
                            StudentHomeScreen(
                                summary = summary,
                                activeLearner = LearnerProfile("l1", "ريم", "G07"),
                                gradeNamesByKey = mapOf("G07" to "الصف السابع"),
                                subjectNamesByKey = mapOf("MATH" to "الرياضيات", "SCI" to "العلوم"),
                                onOpenContentForBook = { showContentScreen = true },
                                onOpenAssessments = { tab -> requestedTab = tab }
                            )
                        } else {
                            StudentContentScreen(
                                summary = summary,
                                activeLearner = LearnerProfile("l1", "ريم", "G07"),
                                gradeNamesByKey = mapOf("G07" to "الصف السابع"),
                                subjectNamesByKey = mapOf("MATH" to "الرياضيات", "SCI" to "العلوم")
                            )
                        }
                    }
                }
            }
        }

        // Home screen shows localized grade badge, consolidated alert cross-link, and hides admin AI buttons & monolithic sections
        composeRule.onNodeWithText("مسار الطالب • الصف السابع").assertIsDisplayed()
        composeRule.onNodeWithTag("student_home_scroll")
            .performScrollToNode(hasTestTag("student_home_assessments_link_card"))
        composeRule.onNodeWithTag("student_home_assessments_link_card").assertIsDisplayed()
        composeRule.onNodeWithTag("student_home_open_reinforcement_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        org.junit.Assert.assertEquals(com.example.model.StudentAssessmentsTab.CONCEPTS, requestedTab)
        composeRule.onAllNodesWithTag("generate_explanation_الكسور").assertCountEquals(0)
        composeRule.onAllNodesWithTag("generate_adaptive_questions_الكسور").assertCountEquals(0)
        composeRule.onAllNodesWithTag("student_books_showcase_section").assertCountEquals(0)

        // Navigate to Content screen -> subject filter strip & books showcase render cleanly without progress KPI/report clutter
        composeRule.runOnIdle { showContentScreen = true }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("student_subject_filter_strip").assertIsDisplayed()
        composeRule.onNodeWithTag("student_subject_filter_MATH").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("student_book_card_${mathBook.bookKey}").assertIsDisplayed()
        composeRule.onAllNodesWithTag("student_book_card_${scienceBook.bookKey}").assertCountEquals(0)
        composeRule.onAllNodesWithTag("learning_progress_component").assertCountEquals(0)
    }

    @Test
    fun learnerMasteryScreenShowsUnassessedConceptsSubjectFilterAndLaunchesAssessment() {
        val mathBook = BookRef(
            bookKey = "G07_2026_MATH_COURSE_P01",
            title = "الرياضيات ج1",
            subjectKey = "MATH",
            componentKey = "COURSE",
            relativePath = "books/math_p01",
            lessonsCount = 1,
            subjectName = "الرياضيات",
            partKey = "P01"
        )
        val sciBook = BookRef(
            bookKey = "G07_2026_SCI_COURSE_P01",
            title = "العلوم ج1",
            subjectKey = "SCI",
            componentKey = "COURSE",
            relativePath = "books/sci_p01",
            lessonsCount = 1,
            subjectName = "العلوم",
            partKey = "P01"
        )
        val mathQ = QuestionItem(
            id = "q_math_1",
            workspaceId = "ws_1",
            gradeKey = "G07",
            bookKey = mathBook.bookKey,
            unitKey = "U01",
            lessonKey = "L01",
            lessonTitle = "المعادلات",
            type = QuestionType.MCQ,
            prompt = "ما حل س + 2 = 5؟",
            options = listOf("3", "7"),
            correctAnswer = "3",
            rationale = "5 - 2 = 3",
            difficulty = QuestionDifficulty.EASY,
            sourceType = QuestionSourceType.AI_GENERATED,
            conceptTag = "حل المعادلات",
            reviewed = true
        )
        val unassessedConcept = ConceptEntity(
            id = "c_unseen",
            workspaceId = "ws_1",
            conceptKey = "EQ_LINEAR",
            title = "حل المعادلات",
            description = "حل معادلة من الدرجة الأولى",
            sourceEvidence = "ص 15",
            reviewStatus = "APPROVED",
            createdAt = "2026-12-01"
        )
        val assessment = AssessmentRecord(
            id = "asm_unit_1",
            workspaceId = "ws_1",
            title = "تقييم الوحدة الأولى",
            kind = AssessmentKind.FORMATIVE,
            questionIds = listOf(mathQ.id),
            timeLimitMinutes = 15,
            passScorePercent = 70,
            createdAt = "2026-12-01",
            proctored = false,
            aiQuestionsOnly = true
        )
        val workspace = ImportedWorkspace(
            workspaceId = "ws_1",
            gradeKey = "G07",
            rootPath = "/tmp/ws",
            title = "الصف السابع",
            books = listOf(mathBook, sciBook),
            lessons = emptyList(),
            filesCount = 0,
            warnings = emptyList()
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    Box(modifier = Modifier.width(412.dp).height(900.dp)) {
                        LearnerMasteryScreen(
                            concepts = emptyList(),
                            questions = listOf(mathQ),
                            questionStats = emptyMap(),
                            totalPoints = 40,
                            onLaunchReinforcement = {},
                            activeLearner = LearnerProfile("l1", "ريم", "G07"),
                            workspace = workspace,
                            subjectNamesByKey = mapOf("MATH" to "الرياضيات", "SCI" to "العلوم"),
                            curriculumConcepts = listOf(unassessedConcept),
                            questionConceptMappings = listOf(
                                QuestionConceptEntity(
                                    workspaceId = "ws_1",
                                    questionId = mathQ.id,
                                    conceptId = unassessedConcept.id,
                                    approvedAt = "2026-12-01",
                                    approvedBy = "admin"
                                )
                            ),
                            assessments = listOf(assessment)
                        )
                    }
                }
            }
        }

        // Default ASSESSMENTS tab renders launchable assessment
        composeRule.onNodeWithTag("learner_mastery_scroll")
            .performScrollToNode(hasTestTag("mastery_assessments_card"))
        composeRule.onNodeWithTag("mastery_assessments_card").assertIsDisplayed()
        composeRule.onNodeWithTag("mastery_start_assessment_${assessment.id}").assertIsDisplayed()

        // Switch to CONCEPTS tab and confirm unassessed approved concept renders cleanly
        composeRule.onNodeWithTag("mastery_tab_concepts").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("learner_mastery_scroll")
            .performScrollToNode(hasTestTag("mastery_concept_card_حل المعادلات"))
        composeRule.onNodeWithTag("mastery_concept_card_حل المعادلات").assertIsDisplayed()
        composeRule.onNodeWithText("لم يُختبَر").assertIsDisplayed()

        // Switch back to ASSESSMENTS tab and launch the timed exam dialog
        composeRule.onNodeWithTag("mastery_tab_assessments").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("learner_mastery_scroll")
            .performScrollToNode(hasTestTag("mastery_start_assessment_${assessment.id}"))
        composeRule.onNodeWithTag("mastery_start_assessment_${assessment.id}").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ما حل س + 2 = 5؟", substring = true).assertIsDisplayed()
    }
}
