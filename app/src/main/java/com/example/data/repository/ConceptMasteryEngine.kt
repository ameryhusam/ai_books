package com.example.data.repository

import com.example.data.local.ConceptEntity
import com.example.data.local.QuestionConceptEntity
import com.example.data.local.QuestionResponseEntity
import com.example.model.ConceptMasterySummary
import com.example.model.MasteryStatus
import com.example.model.QuestionAttemptRecord
import com.example.model.QuestionItem
import com.example.model.QuestionMasteryStats
import com.example.domain.progress.LearningProgressCalculator

/**
 * Computes per-question answer history and concept-level mastery diagnostics.
 *
 * Rules requested by the educator/learner specification:
 * - Never attempted -> UNSEEN
 * - Attempted at least once and NEVER answered wrongly (100% correct) -> MASTERED ("مُتقَن")
 * - Mixed right/wrong OR any wrong attempt on that question/concept -> NEEDS_REINFORCEMENT ("يحتاج تقوية")
 */
object ConceptMasteryEngine {

    const val MASTERY_RECOVERY_MIN_ACCURACY_PERCENT = 80
    const val MASTERY_RECOVERY_MIN_RECENT_CORRECT = 2

    fun isStudioPreview(sourceMode: String): Boolean =
        sourceMode.equals("studio_preview", ignoreCase = true)

    fun isPracticeOnly(sourceMode: String): Boolean =
        isStudioPreview(sourceMode) ||
            sourceMode.equals("reinforcement", ignoreCase = true) ||
            sourceMode.equals("bank_quiz", ignoreCase = true)

    private fun trailingCorrectStreak(outcomes: List<Pair<String, Boolean>>): Int {
        var streak = 0
        for ((_, isCorrect) in outcomes.sortedBy { it.first }.asReversed()) {
            if (isCorrect) streak++ else break
        }
        return streak
    }

    private fun resolveConceptStatus(
        total: Int,
        correct: Int,
        wrong: Int,
        accuracyPercent: Int,
        orderedOutcomes: List<Pair<String, Boolean>>
    ): MasteryStatus = when {
        total == 0 -> MasteryStatus.UNSEEN
        wrong == 0 && correct >= 1 -> MasteryStatus.MASTERED
        accuracyPercent >= MASTERY_RECOVERY_MIN_ACCURACY_PERCENT &&
            trailingCorrectStreak(orderedOutcomes) >= MASTERY_RECOVERY_MIN_RECENT_CORRECT -> MasteryStatus.MASTERED
        else -> MasteryStatus.NEEDS_REINFORCEMENT
    }

    fun effectiveConceptTag(question: QuestionItem): String {
        return question.conceptTag.trim().ifBlank {
            question.lessonTitle.trim().ifBlank { question.lessonKey }
        }
    }

    fun computeQuestionStats(
        questions: List<QuestionItem>,
        attempts: List<QuestionAttemptRecord>
    ): Map<String, QuestionMasteryStats> {
        val grouped = attempts
            .filterNot { isStudioPreview(it.sourceMode) }
            .sortedBy { it.answeredAt }
            .groupBy { it.questionId }

        return questions.associate { q ->
            val history = grouped[q.id].orEmpty()
            val correctCount = history.count { it.isCorrect }
            val wrongCount = history.count { !it.isCorrect }
            val last = history.lastOrNull()
            val status = when {
                history.isEmpty() -> MasteryStatus.UNSEEN
                wrongCount == 0 && correctCount >= 1 -> MasteryStatus.MASTERED
                else -> MasteryStatus.NEEDS_REINFORCEMENT
            }
            q.id to QuestionMasteryStats(
                questionId = q.id,
                conceptTag = effectiveConceptTag(q),
                attemptsCount = history.size,
                correctCount = correctCount,
                wrongCount = wrongCount,
                lastSelectedAnswer = last?.selectedAnswer,
                lastIsCorrect = last?.isCorrect,
                status = status
            )
        }
    }

    fun computeConceptSummaries(
        questions: List<QuestionItem>,
        attempts: List<QuestionAttemptRecord>,
        bookTitleByKey: Map<String, String> = emptyMap()
    ): List<ConceptMasterySummary> {
        if (questions.isEmpty()) return emptyList()
        val questionById = questions.associateBy { it.id }
        val learnerAttempts = attempts.filterNot { isStudioPreview(it.sourceMode) }
        val attemptsByConcept = learnerAttempts.groupBy { att ->
            att.conceptTag.trim().ifBlank {
                questionById[att.questionId]?.let { effectiveConceptTag(it) } ?: att.questionId
            }
        }
        val questionsByConcept = questions.groupBy { effectiveConceptTag(it) }

        return questionsByConcept.map { (concept, qList) ->
            val qIds = qList.map { it.id }.toSet()
            val relevantAttempts = (attemptsByConcept[concept].orEmpty() +
                learnerAttempts.filter { it.questionId in qIds })
                .distinctBy { it.id }

            val correct = relevantAttempts.count { it.isCorrect }
            val wrong = relevantAttempts.count { !it.isCorrect }
            val total = relevantAttempts.size
            val accuracy = if (total == 0) 0 else LearningProgressCalculator.calculateCompletionPercent(correct, total)

            val status = resolveConceptStatus(
                total = total,
                correct = correct,
                wrong = wrong,
                accuracyPercent = accuracy,
                orderedOutcomes = relevantAttempts.map { it.answeredAt to it.isCorrect }
            )

            val rep = qList.first()
            ConceptMasterySummary(
                conceptTag = concept,
                lessonKey = rep.lessonKey,
                lessonTitle = rep.lessonTitle,
                bookTitle = bookTitleByKey[rep.bookKey] ?: rep.bookKey,
                questionsCount = qList.size,
                attemptsCount = total,
                correctCount = correct,
                wrongCount = wrong,
                accuracyPercent = accuracy,
                status = status,
                bookKey = rep.bookKey,
                unitKey = rep.unitKey
            )
        }.sortedWith(
            compareBy<ConceptMasterySummary> {
                when (it.status) {
                    MasteryStatus.NEEDS_REINFORCEMENT -> 0
                    MasteryStatus.UNSEEN -> 1
                    MasteryStatus.MASTERED -> 2
                }
            }
                .thenByDescending { it.wrongCount }
                .thenBy { it.accuracyPercent }
        )
    }

    fun computeCanonicalConceptSummaries(
        questions: List<QuestionItem>,
        attempts: List<QuestionAttemptRecord>,
        evidence: CanonicalConceptMasteryEvidence,
        bookTitleByKey: Map<String, String> = emptyMap()
    ): List<ConceptMasterySummary> {
        val questionById = questions.associateBy { it.id }
        val approvedConceptIds = evidence.concepts.filter { it.reviewStatus == "APPROVED" }.map { it.id }.toSet()
        val approvedMappings = evidence.mappings.filter { it.conceptId in approvedConceptIds }
        val approvedResponseConceptIds = evidence.responseConceptIds.mapValues { (_, ids) ->
            ids.filter { it in approvedConceptIds }
        }
        val mappedQuestionIds = approvedMappings.map { it.questionId }.toSet()
        val responseQuestionIds = evidence.responses.filter { approvedResponseConceptIds[it.id].orEmpty().isNotEmpty() }
            .map { it.questionId }.toSet()
        val canonicalQuestionIds = mappedQuestionIds + responseQuestionIds
        val responseAttemptIds = evidence.responses.map { "qa-" + it.id }.toSet()
        val unmappedResponseAttempts = evidence.responses.filter { response ->
            evidence.responseConceptIds[response.id].orEmpty().isEmpty() &&
                response.gradingStatus in setOf(
                    ResponseGradingStatus.GRADED_AUTO.id,
                    ResponseGradingStatus.GRADED_MANUAL.id,
                    ResponseGradingStatus.GRADED_AI_APPROVED.id
                )
        }.map { response ->
            QuestionAttemptRecord(
                id = "qa-" + response.id,
                workspaceId = response.workspaceId,
                userId = response.userId,
                questionId = response.questionId,
                conceptTag = response.conceptTagSnapshot,
                selectedAnswer = response.responseText,
                isCorrect = (response.awardedPoints ?: 0.0) >= response.maxPoints,
                sourceMode = response.sourceMode,
                answeredAt = response.submittedAt
            )
        }
        val legacyQuestions = questions.filter { it.id !in canonicalQuestionIds }
        val legacyAttempts = attempts.filter { it.id !in responseAttemptIds } + unmappedResponseAttempts
        val legacySummaries = computeConceptSummaries(
            legacyQuestions,
            legacyAttempts.filter { it.questionId in legacyQuestions.map(QuestionItem::id).toSet() },
            bookTitleByKey
        )

        val approvedConcepts = evidence.concepts.filter { it.reviewStatus == "APPROVED" }
        val canonicalSummaries = approvedConcepts.mapNotNull { concept ->
            val mappedIds = approvedMappings.filter { it.conceptId == concept.id }.map { it.questionId }
            val attemptedIds = evidence.responses.filter {
                concept.id in approvedResponseConceptIds[it.id].orEmpty()
            }.map { it.questionId }
            val questionIds = (mappedIds + attemptedIds).toSet()
            if (questionIds.isEmpty()) return@mapNotNull null
            val relevantResponses = evidence.responses.filter { response ->
                !isStudioPreview(response.sourceMode) &&
                    concept.id in approvedResponseConceptIds[response.id].orEmpty() &&
                    response.gradingStatus in setOf(
                        ResponseGradingStatus.GRADED_AUTO.id,
                        ResponseGradingStatus.GRADED_MANUAL.id,
                        ResponseGradingStatus.GRADED_AI_APPROVED.id
                    )
            }
            // Preserve pre-normalization history for questions newly linked to a canonical concept.
            val legacyMappedAttempts = attempts.filter {
                !isStudioPreview(it.sourceMode) &&
                    it.questionId in mappedIds &&
                    it.id !in responseAttemptIds
            }
            val correct = relevantResponses.count { (it.awardedPoints ?: 0.0) >= it.maxPoints } +
                legacyMappedAttempts.count { it.isCorrect }
            val wrong = relevantResponses.count { (it.awardedPoints ?: 0.0) < it.maxPoints } +
                legacyMappedAttempts.count { !it.isCorrect }
            val total = relevantResponses.size + legacyMappedAttempts.size
            val awarded = relevantResponses.sumOf { it.awardedPoints ?: 0.0 } +
                legacyMappedAttempts.count { it.isCorrect }.toDouble()
            val maximum = relevantResponses.sumOf { it.maxPoints } + legacyMappedAttempts.size.toDouble()
            val accuracy = if (total == 0 || maximum <= 0.0) 0 else
                kotlin.math.round((awarded / maximum) * 100.0).toInt().coerceIn(0, 100)
            val outcomes = relevantResponses.map {
                it.submittedAt to ((it.awardedPoints ?: 0.0) >= it.maxPoints)
            } + legacyMappedAttempts.map { it.answeredAt to it.isCorrect }
            val status = resolveConceptStatus(
                total = total,
                correct = correct,
                wrong = wrong,
                accuracyPercent = accuracy,
                orderedOutcomes = outcomes
            )
            val representative = questionIds.firstNotNullOfOrNull { questionById[it] }
            ConceptMasterySummary(
                conceptTag = concept.title,
                lessonKey = representative?.lessonKey,
                lessonTitle = representative?.lessonTitle,
                bookTitle = representative?.let { bookTitleByKey[it.bookKey] ?: it.bookKey },
                questionsCount = questionIds.size,
                attemptsCount = total,
                correctCount = correct,
                wrongCount = wrong,
                accuracyPercent = accuracy,
                status = status,
                bookKey = representative?.bookKey,
                unitKey = representative?.unitKey
            )
        }
        return (legacySummaries + canonicalSummaries).sortedWith(
            compareBy<ConceptMasterySummary> {
                when (it.status) {
                    MasteryStatus.NEEDS_REINFORCEMENT -> 0
                    MasteryStatus.UNSEEN -> 1
                    MasteryStatus.MASTERED -> 2
                }
            }.thenByDescending { it.wrongCount }.thenBy { it.accuracyPercent }
        )
    }

    fun selectReinforcementQuestions(
        questions: List<QuestionItem>,
        attempts: List<QuestionAttemptRecord>,
        targetConceptTag: String? = null,
        approvedConcepts: List<ConceptEntity> = emptyList(),
        questionConceptMappings: List<QuestionConceptEntity> = emptyList()
    ): List<QuestionItem> {
        // Unreviewed AI-generated questions must not enter learner practice automatically.
        val approvedQuestions = questions.filter { it.reviewed }
        val statsByQ = computeQuestionStats(approvedQuestions, attempts)
        val filtered = if (!targetConceptTag.isNullOrBlank()) {
            val needle = targetConceptTag.trim()
            val matchingConceptIds = approvedConcepts
                .filter {
                    it.reviewStatus == "APPROVED" && (
                        it.title.trim().equals(needle, ignoreCase = true) ||
                            it.conceptKey.trim().equals(needle, ignoreCase = true) ||
                            it.id.equals(needle, ignoreCase = true)
                        )
                }
                .map { it.id }
                .toSet()
            val mappedQuestionIds = if (matchingConceptIds.isNotEmpty()) {
                questionConceptMappings
                    .filter { it.conceptId in matchingConceptIds }
                    .map { it.questionId }
                    .toSet()
            } else emptySet()
            val canonicalMatches = if (mappedQuestionIds.isNotEmpty()) {
                approvedQuestions.filter { it.id in mappedQuestionIds }
            } else emptyList()
            if (canonicalMatches.isNotEmpty()) {
                canonicalMatches
            } else {
                approvedQuestions.filter { effectiveConceptTag(it).equals(needle, ignoreCase = true) }
            }
        } else {
            approvedQuestions
        }
        return filtered.sortedWith(
            compareBy<QuestionItem> { q ->
                when (statsByQ[q.id]?.status) {
                    MasteryStatus.NEEDS_REINFORCEMENT -> 0
                    MasteryStatus.UNSEEN -> 1
                    MasteryStatus.MASTERED -> 2
                    null -> 1
                }
            }.thenByDescending { q -> statsByQ[q.id]?.wrongCount ?: 0 }
        )
    }
}
