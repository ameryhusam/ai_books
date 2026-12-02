package com.example.data.repository

import com.example.data.local.ConceptEntity
import com.example.data.local.QuestionConceptEntity
import com.example.data.local.QuestionResponseEntity
import com.example.model.QuestionAttemptRecord
import com.example.model.QuestionDifficulty
import com.example.model.QuestionItem
import com.example.model.QuestionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CanonicalConceptMasteryTest {

    @Test
    fun approvedConceptUsesSnapshotFromTheTimeOfTheAttempt() {
        val question = question("q-1", "حقائق الضرب")
        val concept = concept()
        val response = response(
            id = "r-1",
            questionId = question.id,
            snapshot = """["concept-multiply"]""",
            awarded = 1.0,
            status = "GRADED_MANUAL"
        )
        val evidence = CanonicalConceptMasteryEvidence(
            responses = listOf(response),
            concepts = listOf(concept),
            mappings = emptyList(),
            responseConceptIds = mapOf(response.id to listOf(concept.id))
        )

        val summaries = ConceptMasteryEngine.computeCanonicalConceptSummaries(
            questions = listOf(question),
            attempts = emptyList(),
            evidence = evidence
        )

        assertEquals(1, summaries.size)
        assertEquals("حقائق الضرب", summaries.single().conceptTag)
        assertEquals(1, summaries.single().attemptsCount)
        assertEquals(100, summaries.single().accuracyPercent)
        assertEquals(com.example.model.MasteryStatus.MASTERED, summaries.single().status)
    }

    @Test
    fun partialCreditCountsAsEvidenceButDoesNotMarkConceptMastered() {
        val question = question("q-1", "حقائق الضرب")
        val concept = concept()
        val response = response(
            id = "r-2",
            questionId = question.id,
            snapshot = """["concept-multiply"]""",
            awarded = 0.5,
            status = "GRADED_AI_APPROVED"
        )
        val evidence = CanonicalConceptMasteryEvidence(
            responses = listOf(response),
            concepts = listOf(concept),
            mappings = listOf(QuestionConceptEntity("ws-1", question.id, concept.id, "2026-12-02T00:00:00Z", "teacher-1")),
            responseConceptIds = mapOf(response.id to listOf(concept.id))
        )

        val summary = ConceptMasteryEngine.computeCanonicalConceptSummaries(
            listOf(question), emptyList(), evidence
        ).single()

        assertEquals(50, summary.accuracyPercent)
        assertEquals(0, summary.correctCount)
        assertEquals(1, summary.wrongCount)
        assertEquals(com.example.model.MasteryStatus.NEEDS_REINFORCEMENT, summary.status)
    }

    @Test
    fun historicalLegacyAttemptsRemainIncludedAfterQuestionIsMappedToCanonicalConcept() {
        val question = question("q-legacy", "الضرب")
        val concept = concept()
        val historical = QuestionAttemptRecord(
            id = "legacy-attempt-1",
            workspaceId = "ws-1",
            userId = "student-1",
            questionId = question.id,
            conceptTag = "الضرب",
            selectedAnswer = "56",
            isCorrect = true,
            sourceMode = "lesson_quiz",
            answeredAt = "2026-11-20T10:00:00Z"
        )
        val evidence = CanonicalConceptMasteryEvidence(
            responses = emptyList(),
            concepts = listOf(concept),
            mappings = listOf(QuestionConceptEntity("ws-1", question.id, concept.id, "2026-12-02T00:00:00Z", "teacher-1")),
            responseConceptIds = emptyMap()
        )

        val summary = ConceptMasteryEngine.computeCanonicalConceptSummaries(
            listOf(question), listOf(historical), evidence
        ).single()

        assertEquals(1, summary.attemptsCount)
        assertEquals(1, summary.correctCount)
        assertEquals(100, summary.accuracyPercent)
        assertEquals(com.example.model.MasteryStatus.MASTERED, summary.status)
    }

    @Test
    fun mappingsToUnapprovedConceptsDoNotHideLegacyConceptEvidence() {
        val question = question("q-legacy", "الضرب")
        val unapproved = concept().copy(reviewStatus = "DRAFT", approvedAt = null, approvedBy = null)
        val historical = QuestionAttemptRecord(
            id = "legacy-attempt-2",
            workspaceId = "ws-1",
            userId = "student-1",
            questionId = question.id,
            conceptTag = "الضرب",
            selectedAnswer = "54",
            isCorrect = false,
            sourceMode = "lesson_quiz",
            answeredAt = "2026-11-20T10:00:00Z"
        )
        val evidence = CanonicalConceptMasteryEvidence(
            responses = emptyList(),
            concepts = listOf(unapproved),
            mappings = listOf(QuestionConceptEntity("ws-1", question.id, unapproved.id, "2026-12-02T00:00:00Z", "teacher-1")),
            responseConceptIds = emptyMap()
        )

        val summary = ConceptMasteryEngine.computeCanonicalConceptSummaries(
            listOf(question), listOf(historical), evidence
        ).single()

        assertEquals("الضرب", summary.conceptTag)
        assertEquals(1, summary.attemptsCount)
        assertEquals(1, summary.wrongCount)
        assertEquals(com.example.model.MasteryStatus.NEEDS_REINFORCEMENT, summary.status)
    }

    @Test
    fun pendingResponsesDoNotAffectMasteryUntilTeacherApprovesThem() {
        val question = question("q-1", "حقائق الضرب")
        val concept = concept()
        val response = response(
            id = "r-3",
            questionId = question.id,
            snapshot = """["concept-multiply"]""",
            awarded = null,
            status = "PENDING_REVIEW"
        )
        val evidence = CanonicalConceptMasteryEvidence(
            responses = listOf(response),
            concepts = listOf(concept),
            mappings = emptyList(),
            responseConceptIds = mapOf(response.id to listOf(concept.id))
        )

        val summary = ConceptMasteryEngine.computeCanonicalConceptSummaries(
            listOf(question), emptyList(), evidence
        ).single()

        assertEquals(0, summary.attemptsCount)
        assertEquals(0, summary.accuracyPercent)
        assertEquals(com.example.model.MasteryStatus.UNSEEN, summary.status)
    }

    private fun question(id: String, tag: String) = QuestionItem(
        id = id,
        workspaceId = "ws-1",
        gradeKey = "G04",
        bookKey = "MATH",
        unitKey = "unit-1",
        lessonKey = "lesson-1",
        lessonTitle = "الضرب",
        type = QuestionType.FIND_ERROR,
        prompt = "اكتشف الخطأ",
        options = emptyList(),
        correctAnswer = "التصحيح",
        rationale = "التفسير",
        difficulty = QuestionDifficulty.MEDIUM,
        conceptTag = tag,
        reviewed = true
    )

    private fun concept() = ConceptEntity(
        id = "concept-multiply",
        workspaceId = "ws-1",
        conceptKey = "multiplication-facts",
        title = "حقائق الضرب",
        description = "فهم نواتج الضرب",
        sourceEvidence = "7 × 8 = 56",
        reviewStatus = "APPROVED",
        createdAt = "2026-12-02T00:00:00Z",
        approvedAt = "2026-12-02T00:01:00Z",
        approvedBy = "teacher-1"
    )

    private fun response(
        id: String,
        questionId: String,
        snapshot: String,
        awarded: Double?,
        status: String
    ) = QuestionResponseEntity(
        id = id,
        workspaceId = "ws-1",
        userId = "student-1",
        questionId = questionId,
        attemptGroupId = "group-" + id,
        sourceMode = "timed_assessment",
        responseText = "إجابة",
        conceptIdsSnapshotJson = snapshot,
        conceptTagSnapshot = "حقائق الضرب",
        maxPoints = 1.0,
        gradingStatus = status,
        awardedPoints = awarded,
        submittedAt = "2026-12-02T00:02:00Z",
        updatedAt = "2026-12-02T00:02:00Z"
    )
}
