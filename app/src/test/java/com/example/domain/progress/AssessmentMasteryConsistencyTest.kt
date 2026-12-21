package com.example.domain.progress

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.example.data.local.ConceptEntity
import com.example.data.local.QuestionConceptEntity
import com.example.data.repository.CanonicalConceptMasteryEvidence
import com.example.data.repository.ConceptMasteryEngine
import com.example.model.BookProgressSummary
import com.example.model.BookRef
import com.example.model.ConceptMasterySummary
import com.example.model.DashboardSummary
import com.example.model.ImportedWorkspace
import com.example.model.LearnerProfile
import com.example.model.LearningProgressReport
import com.example.model.MasteryStatus
import com.example.model.QuestionAttemptRecord
import com.example.model.QuestionDifficulty
import com.example.model.QuestionItem
import com.example.model.QuestionSourceType
import com.example.model.QuestionType
import com.example.model.StudentAssessmentsTab
import com.example.ui.screens.LearnerMasteryScreen
import com.example.ui.theme.EduMiniTheme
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
class AssessmentMasteryConsistencyTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun masteryRecoversAfterSustainedCorrectAnswersWhileKeepingSingleErrorRule() {
        val q = sampleQuestion("q-1", "MATH", "الكسور")

        // 1 wrong + 1 right (50%) must stay NEEDS_REINFORCEMENT
        val mixedAttempts = listOf(
            attempt("a1", "q-1", "الكسور", false, "2026-01-01T10:00:00Z"),
            attempt("a2", "q-1", "الكسور", true, "2026-01-02T10:00:00Z")
        )
        val mixedSummary = ConceptMasteryEngine.computeConceptSummaries(listOf(q), mixedAttempts).single()
        assertEquals(MasteryStatus.NEEDS_REINFORCEMENT, mixedSummary.status)

        // 1 wrong followed by 4 correct (80%, trailing streak 4) recovers to MASTERED
        val recoveredAttempts = mixedAttempts + listOf(
            attempt("a3", "q-1", "الكسور", true, "2026-01-03T10:00:00Z"),
            attempt("a4", "q-1", "الكسور", true, "2026-01-04T10:00:00Z"),
            attempt("a5", "q-1", "الكسور", true, "2026-01-05T10:00:00Z")
        )
        val recoveredSummary = ConceptMasteryEngine.computeConceptSummaries(listOf(q), recoveredAttempts).single()
        assertEquals(80, recoveredSummary.accuracyPercent)
        assertEquals(MasteryStatus.MASTERED, recoveredSummary.status)

        // 4 correct followed by 1 wrong (80%, last attempt wrong) stays NEEDS_REINFORCEMENT
        val regressedAttempts = listOf(
            attempt("r1", "q-1", "الكسور", true, "2026-01-01T10:00:00Z"),
            attempt("r2", "q-1", "الكسور", true, "2026-01-02T10:00:00Z"),
            attempt("r3", "q-1", "الكسور", true, "2026-01-03T10:00:00Z"),
            attempt("r4", "q-1", "الكسور", true, "2026-01-04T10:00:00Z"),
            attempt("r5", "q-1", "الكسور", false, "2026-01-05T10:00:00Z")
        )
        val regressedSummary = ConceptMasteryEngine.computeConceptSummaries(listOf(q), regressedAttempts).single()
        assertEquals(80, regressedSummary.accuracyPercent)
        assertEquals(MasteryStatus.NEEDS_REINFORCEMENT, regressedSummary.status)
    }

    @Test
    fun reinforcementSelectionResolvesApprovedCanonicalConceptMappings() {
        val mappedQuestion = sampleQuestion("q-mapped", "MATH", "مراجعة عامة")
        val draftMappedQuestion = sampleQuestion("q-draft", "MATH", "مراجعة عامة 2")
        val approvedConcept = ConceptEntity(
            id = "c-approved",
            workspaceId = "ws-1",
            conceptKey = "multiplication-facts",
            title = "حقائق الضرب",
            description = "ضرب الأعداد",
            sourceEvidence = "7×8=56",
            reviewStatus = "APPROVED",
            createdAt = "2026-01-01T00:00:00Z",
            approvedAt = "2026-01-01T01:00:00Z",
            approvedBy = "teacher-1"
        )
        val draftConcept = approvedConcept.copy(
            id = "c-draft",
            conceptKey = "draft-concept",
            title = "مفهوم مسودة",
            reviewStatus = "DRAFT"
        )
        val mappings = listOf(
            QuestionConceptEntity("ws-1", mappedQuestion.id, approvedConcept.id, "2026-01-01T01:00:00Z", "teacher-1"),
            QuestionConceptEntity("ws-1", draftMappedQuestion.id, draftConcept.id, "2026-01-01T01:00:00Z", "teacher-1")
        )

        val selectedApproved = ConceptMasteryEngine.selectReinforcementQuestions(
            questions = listOf(mappedQuestion, draftMappedQuestion),
            attempts = emptyList(),
            targetConceptTag = "حقائق الضرب",
            approvedConcepts = listOf(approvedConcept, draftConcept),
            questionConceptMappings = mappings
        )
        assertEquals(listOf("q-mapped"), selectedApproved.map { it.id })

        val selectedDraft = ConceptMasteryEngine.selectReinforcementQuestions(
            questions = listOf(mappedQuestion, draftMappedQuestion),
            attempts = emptyList(),
            targetConceptTag = "مفهوم مسودة",
            approvedConcepts = listOf(approvedConcept, draftConcept),
            questionConceptMappings = mappings
        )
        assertTrue(selectedDraft.isEmpty())

        // Also verify canonical summary ignores studio_preview
        val previewAttempt = attempt("prev", mappedQuestion.id, "حقائق الضرب", false, "2026-01-02T00:00:00Z", "studio_preview")
        val canonical = ConceptMasteryEngine.computeCanonicalConceptSummaries(
            questions = listOf(mappedQuestion),
            attempts = listOf(previewAttempt),
            evidence = CanonicalConceptMasteryEvidence(emptyList(), listOf(approvedConcept), listOf(mappings.first()), emptyMap())
        ).single()
        assertEquals(0, canonical.attemptsCount)
        assertEquals(MasteryStatus.UNSEEN, canonical.status)
    }

    @Test
    fun parentProgressAnalyzerGroupsByBookKeyExcludesStudioPreviewAndUsesUnifiedThreshold() {
        val bookA = BookRef(bookKey = "B1", title = "كتاب الفصل", subjectKey = "MATH", relativePath = "books/B1", lessonsCount = 5)
        val bookB = BookRef(bookKey = "B2", title = "كتاب الفصل", subjectKey = "SCI", relativePath = "books/B2", lessonsCount = 5)
        val dashboardSummary = DashboardSummary(
            hasWorkspace = true,
            workspaceTitle = "الصف السادس",
            gradeKey = "G06",
            totalLessons = 10,
            completedLessons = 6,
            overallCompletionPercent = 60,
            bookProgress = listOf(
                BookProgressSummary(bookA, completedLessons = 3, preparedLessons = 5, totalLessons = 5, completionPercent = 60, preparationPercent = 100, earnedPoints = 150),
                BookProgressSummary(bookB, completedLessons = 3, preparedLessons = 5, totalLessons = 5, completionPercent = 60, preparationPercent = 100, earnedPoints = 150)
            )
        )
        val concepts = listOf(
            ConceptMasterySummary("الكسور", bookTitle = "كتاب الفصل", bookKey = "B1", questionsCount = 2, attemptsCount = 4, correctCount = 4, wrongCount = 0, accuracyPercent = 100, status = MasteryStatus.MASTERED),
            ConceptMasterySummary("الخلية", bookTitle = "كتاب الفصل", bookKey = "B2", questionsCount = 2, attemptsCount = 4, correctCount = 1, wrongCount = 3, accuracyPercent = 25, status = MasteryStatus.NEEDS_REINFORCEMENT)
        )
        val qB1 = sampleQuestion("q-b1", "B1", "الكسور")
        val attempts = listOf(
            // 5/8 = 62.5% -> rounds to 63% (< 65% unified threshold)
            attempt("t1", "q-b1", "الكسور", true, "2026-01-01T10:00:00Z"),
            attempt("t2", "q-b1", "الكسور", true, "2026-01-01T10:01:00Z"),
            attempt("t3", "q-b1", "الكسور", true, "2026-01-01T10:02:00Z"),
            attempt("t4", "q-b1", "الكسور", true, "2026-01-01T10:03:00Z"),
            attempt("t5", "q-b1", "الكسور", true, "2026-01-01T10:04:00Z"),
            attempt("t6", "q-b1", "الكسور", false, "2026-01-01T10:05:00Z"),
            attempt("t7", "q-b1", "الكسور", false, "2026-01-01T10:06:00Z"),
            attempt("t8", "q-b1", "الكسور", false, "2026-01-01T10:07:00Z"),
            // studio_preview must be excluded
            attempt("prev", "q-b1", "الكسور", false, "2026-01-01T10:08:00Z", "studio_preview")
        )

        val result = ParentProgressAnalyzer.analyze(
            learner = LearnerProfile(userId = "stu-1", displayName = "عمر"),
            dashboardSummary = dashboardSummary,
            learningReport = LearningProgressReport(latestAccuracyPercent = 63),
            conceptSummaries = concepts,
            questions = listOf(qB1),
            questionAttempts = attempts,
            assessmentAttempts = emptyList()
        )
        val b1 = result.subjectSummaries.first { it.book.bookKey == "B1" }
        val b2 = result.subjectSummaries.first { it.book.bookKey == "B2" }

        assertEquals(1, b1.masteredConceptsCount)
        assertEquals(0, b1.weakConceptsCount)
        assertEquals(0, b2.masteredConceptsCount)
        assertEquals(1, b2.weakConceptsCount)
        assertEquals(8, b1.quizAttemptsCount)
        assertEquals(63, b1.quizAccuracyPercent)
        // Both statusLabel and supportAreas now share the 65% threshold
        assertEquals("يحتاج متابعة", b1.statusLabel)
        assertTrue(result.supportAreas.any { it.contains("63%") })
        assertFalse(result.subjectSummaries.any { it.quizAttemptsCount == 9 })
    }

    @Test
    fun learnerMasteryScreenShowsPerSubjectSummaryAndCleanFilterCounts() {
        val mathBook = BookRef(bookKey = "MATH", title = "الرياضيات", subjectKey = "MATH", relativePath = "books/MATH", lessonsCount = 4)
        val sciBook = BookRef(bookKey = "SCI", title = "العلوم", subjectKey = "SCI", relativePath = "books/SCI", lessonsCount = 4)
        val qMath = sampleQuestion("qm", "MATH", "الكسور")
        val qSci = sampleQuestion("qs", "SCI", "التنفس")
        val concepts = listOf(
            ConceptMasterySummary("الكسور", bookTitle = "الرياضيات", bookKey = "MATH", questionsCount = 1, attemptsCount = 2, correctCount = 2, wrongCount = 0, accuracyPercent = 100, status = MasteryStatus.MASTERED),
            ConceptMasterySummary("التنفس", bookTitle = "العلوم", bookKey = "SCI", questionsCount = 1, attemptsCount = 2, correctCount = 1, wrongCount = 1, accuracyPercent = 75, status = MasteryStatus.NEEDS_REINFORCEMENT)
        )
        val attempts = listOf(
            attempt("am1", "qm", "الكسور", true, "2026-01-01T10:00:00Z"),
            attempt("as1", "qs", "التنفس", true, "2026-01-01T10:05:00Z"),
            attempt("as2", "qs", "التنفس", false, "2026-01-01T10:06:00Z")
        )

        val workspace = ImportedWorkspace(
            workspaceId = "ws-1",
            rootPath = "test/ws",
            title = "الصف السادس",
            gradeKey = "G06",
            books = listOf(mathBook, sciBook),
            lessons = emptyList(),
            filesCount = 0,
            warnings = emptyList()
        )
        composeRule.setContent {
            EduMiniTheme {
                LearnerMasteryScreen(
                    concepts = concepts,
                    questions = listOf(qMath, qSci),
                    questionStats = emptyMap(),
                    totalPoints = 100,
                    onLaunchReinforcement = {},
                    selectedTab = StudentAssessmentsTab.CONCEPTS,
                    workspace = workspace,
                    bookProgress = listOf(
                        BookProgressSummary(mathBook, 4, 4, 4, 100, 100, 200),
                        BookProgressSummary(sciBook, 1, 2, 4, 25, 50, 50)
                    ),
                    questionAttempts = attempts
                )
            }
        }
        composeRule.waitForIdle()

        // Filter counts are strictly partitioned: total=2, weak=1, mastered=1 (no double-counting at 75%!)
        composeRule.onNodeWithTag("learner_mastery_scroll")
            .performScrollToNode(hasTestTag("learner_subject_summary_strip"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("learner_subject_summary_strip").assertIsDisplayed()
        composeRule.onNodeWithTag("learner_subject_summary_card_MATH").assertIsDisplayed()
        composeRule.onNodeWithTag("learner_subject_summary_card_SCI").assertIsDisplayed()

        composeRule.onNodeWithTag("learner_mastery_scroll")
            .performScrollToNode(hasTestTag("mastery_filter_weak"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mastery_filter_weak").assertIsDisplayed()
        composeRule.onNodeWithText("يحتاج تقوية (1)").assertIsDisplayed()
        composeRule.onNodeWithText("متقن (1)").assertIsDisplayed()

        // Tap MATH card to filter concepts to MATH only
        composeRule.onNodeWithTag("learner_subject_summary_card_MATH").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("يحتاج تقوية (0)").assertIsDisplayed()
        composeRule.onNodeWithText("متقن (1)").assertIsDisplayed()
        composeRule.onNodeWithTag("learner_mastery_scroll")
            .performScrollToNode(hasTestTag("mastery_concept_card_الكسور"))
        composeRule.onNodeWithTag("mastery_concept_card_الكسور").assertIsDisplayed()
    }

    private fun sampleQuestion(id: String, bookKey: String, conceptTag: String) = QuestionItem(
        id = id,
        workspaceId = "ws-1",
        gradeKey = "G06",
        bookKey = bookKey,
        unitKey = "u1",
        lessonKey = "l1",
        lessonTitle = "درس $id",
        type = QuestionType.MCQ,
        prompt = "سؤال $id",
        options = listOf("أ", "ب"),
        correctAnswer = "أ",
        rationale = "",
        difficulty = QuestionDifficulty.MEDIUM,
        reviewed = true,
        conceptTag = conceptTag,
        sourceType = QuestionSourceType.BOOK_EXTRACTED
    )

    private fun attempt(
        id: String,
        questionId: String,
        conceptTag: String,
        correct: Boolean,
        answeredAt: String,
        sourceMode: String = "lesson_quiz"
    ) = QuestionAttemptRecord(
        id = id,
        workspaceId = "ws-1",
        userId = "stu-1",
        questionId = questionId,
        conceptTag = conceptTag,
        selectedAnswer = if (correct) "أ" else "ب",
        isCorrect = correct,
        sourceMode = sourceMode,
        answeredAt = answeredAt
    )
}
