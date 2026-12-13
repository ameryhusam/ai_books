package com.example.data.ai

import com.example.data.local.QuestionResponseEntity
import com.example.data.repository.ResponseGradingStatus
import com.example.model.AssessmentAttemptRecord
import com.example.model.AssessmentRecord
import com.example.model.ConceptMasterySummary
import com.example.model.LearningProgressReport
import com.example.model.LessonRef
import com.example.model.MasteryStatus
import com.example.model.QuestionItem

data class RemediationEvidenceSummary(
    val weakConceptsCount: Int = 0,
    val weakConceptTitles: List<String> = emptyList(),
    val assessmentsAnalyzedCount: Int = 0,
    val failedAssessmentsCount: Int = 0,
    val teacherFeedbackCount: Int = 0,
    val recurringMistakesCount: Int = 0,
    val promptSection: String = "",
    val previewText: String = ""
) {
    val hasEvidence: Boolean
        get() = weakConceptsCount > 0 ||
            assessmentsAnalyzedCount > 0 ||
            teacherFeedbackCount > 0 ||
            recurringMistakesCount > 0
}

/**
 * Builds anonymized, lesson-scoped assessment & diagnostic evidence to guide AI remediation
 * without transmitting learner names, user IDs, or personal identifiers.
 */
object RemediationEvidenceBuilder {

    private val finalizedResponseStatuses = setOf(
        ResponseGradingStatus.GRADED_AUTO.id,
        ResponseGradingStatus.GRADED_MANUAL.id,
        ResponseGradingStatus.GRADED_AI_APPROVED.id,
        "FINALIZED"
    )

    fun build(
        lesson: LessonRef,
        lessonQuestions: List<QuestionItem>,
        conceptSummaries: List<ConceptMasterySummary>,
        learningReport: LearningProgressReport,
        assessments: List<AssessmentRecord> = emptyList(),
        assessmentAttempts: List<AssessmentAttemptRecord> = emptyList(),
        questionResponses: List<QuestionResponseEntity> = emptyList(),
        knownPersonNames: Collection<String> = emptyList(),
        targetConceptTag: String? = null
    ): RemediationEvidenceSummary {
        val scopedQuestions = lessonQuestions.filter { q ->
            q.bookKey == lesson.bookKey &&
                (q.unitKey.isBlank() || q.unitKey == lesson.unitKey) &&
                q.lessonKey == lesson.lessonKey
        }
        val scopedQuestionIds = scopedQuestions.map { it.id }.toSet()
        val scopedQuestionsById = scopedQuestions.associateBy { it.id }

        val targetNorm = targetConceptTag?.trim().orEmpty().lowercase()
        val weakConcepts = conceptSummaries.filter { c ->
            val matchesLesson = (c.bookKey.isNullOrBlank() || c.bookKey == lesson.bookKey) &&
                (c.unitKey.isNullOrBlank() || c.unitKey == lesson.unitKey) &&
                !c.lessonKey.isNullOrBlank() &&
                c.lessonKey == lesson.lessonKey
            val needsSupport = c.status == MasteryStatus.NEEDS_REINFORCEMENT ||
                (c.attemptsCount > 0 && c.accuracyPercent < 75)
            val matchesTarget = targetNorm.isBlank() || c.conceptTag.trim().equals(targetNorm, ignoreCase = true)
            matchesLesson && needsSupport && matchesTarget
        }.sortedBy { it.accuracyPercent }

        val weakTagSet = weakConcepts.map { it.conceptTag.trim().lowercase() }.toSet()
        val scopedTagSet = (weakTagSet + scopedQuestions.mapNotNull {
            it.conceptTag.trim().lowercase().takeIf(String::isNotBlank)
        }).toSet()

        val assessmentsById = assessments.associateBy { it.id }
        val responseAttemptIdsForLesson = questionResponses
            .filter { it.questionId in scopedQuestionIds && !it.assessmentAttemptId.isNullOrBlank() }
            .mapNotNull { it.assessmentAttemptId }
            .toSet()

        val finalizedLessonAttempts = assessmentAttempts
            .filter { it.gradingStatus == "FINALIZED" }
            .filter { attempt ->
                val linkedAssessment = assessmentsById[attempt.assessmentId]
                val touchesByQuestionList = linkedAssessment?.questionIds?.any { it in scopedQuestionIds } == true
                val touchesByResponses = attempt.id in responseAttemptIdsForLesson
                touchesByQuestionList || touchesByResponses
            }
            .sortedByDescending { it.completedAt }
            .take(5)

        val failedAssessmentsCount = finalizedLessonAttempts.count { attempt ->
            val passThreshold = assessmentsById[attempt.assessmentId]?.passScorePercent ?: 60
            !attempt.passed || attempt.scorePercent < passThreshold
        }

        val lowScoreTeacherResponses = questionResponses
            .filter { resp ->
                resp.questionId in scopedQuestionIds &&
                    resp.gradingStatus in finalizedResponseStatuses &&
                    ((resp.awardedPoints != null && resp.awardedPoints < resp.maxPoints) || resp.feedback.isNotBlank())
            }
            .sortedByDescending { it.updatedAt }
            .take(5)

        val recurringMistakes = learningReport.recurringMistakes.filter { mistake ->
            val tagNorm = mistake.conceptTag.trim().lowercase()
            val matchesTag = if (targetNorm.isNotBlank()) {
                tagNorm == targetNorm
            } else {
                tagNorm in scopedTagSet
            }
            matchesTag || scopedQuestions.any { it.prompt.trim() == mistake.questionPrompt.trim() }
        }.take(4)

        if (
            weakConcepts.isEmpty() &&
            finalizedLessonAttempts.isEmpty() &&
            lowScoreTeacherResponses.isEmpty() &&
            recurringMistakes.isEmpty()
        ) {
            return RemediationEvidenceSummary(
                previewText = "لا توجد مؤشرات تقييم أو أخطاء مسجّلة لهذا الدرس بعد؛ سيتم إعداد تقوية مفاهيمية عامة عند التوليد."
            )
        }

        val promptSection = buildString {
            append("أدلة التقييم المجهّلة الهوية لتوجيه التقوية (دون أي أسماء أو معرفات طلبة):")
            if (weakConcepts.isNotEmpty()) {
                append("\n- مفاهيم تحتاج تعزيزاً:")
                weakConcepts.take(6).forEach { concept ->
                    val safeTitle = PromptPrivacySanitizer.sanitize(concept.conceptTag, knownPersonNames)
                    append("\n  • ").append(safeTitle)
                        .append(" (الدقة: ").append(concept.accuracyPercent).append("%")
                        .append("، أخطاء مسجلة: ").append(concept.wrongCount).append(")")
                }
            }
            if (finalizedLessonAttempts.isNotEmpty()) {
                append("\n- نتائج التقييمات المعتمدة المرتبطة بالدرس:")
                finalizedLessonAttempts.forEach { attempt ->
                    val safeTitle = PromptPrivacySanitizer.sanitize(attempt.assessmentTitle, knownPersonNames)
                    val passThreshold = assessmentsById[attempt.assessmentId]?.passScorePercent ?: 60
                    val statusLabel = if (attempt.passed && attempt.scorePercent >= passThreshold) "مجتاز" else "يحتاج تقوية"
                    append("\n  • ").append(safeTitle)
                        .append(": الدرجة ").append(attempt.scorePercent).append("%")
                        .append(" (حد الاجتياز ").append(passThreshold).append("% — ").append(statusLabel).append(")")
                }
            }
            if (lowScoreTeacherResponses.isNotEmpty()) {
                append("\n- ملاحظات التصحيح وأنماط الإجابات المفتوحة الناقصة:")
                lowScoreTeacherResponses.forEach { resp ->
                    val q = scopedQuestionsById[resp.questionId]
                    val conceptLabel = PromptPrivacySanitizer.sanitize(
                        resp.conceptTagSnapshot.ifBlank { q?.conceptTag.orEmpty() }.ifBlank { lesson.title },
                        knownPersonNames
                    )
                    val safePrompt = PromptPrivacySanitizer.sanitize(q?.prompt.orEmpty(), knownPersonNames).take(90)
                    val safeAnswer = PromptPrivacySanitizer.sanitize(resp.responseText.trim(), knownPersonNames).take(90)
                    val safeFeedback = PromptPrivacySanitizer.sanitize(resp.feedback.trim(), knownPersonNames).take(120)
                    append("\n  • المفهوم: ").append(conceptLabel)
                    if (safePrompt.isNotBlank()) append(" | السؤال: ").append(safePrompt)
                    if (resp.awardedPoints != null) {
                        append(" | الدرجة: ").append(resp.awardedPoints).append("/").append(resp.maxPoints)
                    }
                    if (safeAnswer.isNotBlank()) append(" | إجابة مسجلة: ").append(safeAnswer)
                    if (safeFeedback.isNotBlank()) append(" | ملاحظة المصحح: ").append(safeFeedback)
                }
            }
            if (recurringMistakes.isNotEmpty()) {
                append("\n- أنماط الأخطاء المتكررة:")
                recurringMistakes.forEach { mistake ->
                    val safeTag = PromptPrivacySanitizer.sanitize(mistake.conceptTag, knownPersonNames)
                    val safeSelected = PromptPrivacySanitizer.sanitize(mistake.selectedAnswer, knownPersonNames)
                    val safeExpected = PromptPrivacySanitizer.sanitize(mistake.expectedAnswer, knownPersonNames)
                    append("\n  • في «").append(safeTag).append("» (تكرر ").append(mistake.occurrences).append(" مرات)")
                    if (safeSelected.isNotBlank() && safeExpected.isNotBlank()) {
                        append(": اختير «").append(safeSelected).append("» بدلاً من «").append(safeExpected).append("»")
                    }
                }
            }
            append("\nاستخدم هذه المؤشرات كأدلة تشخيصية مجهولة الهوية لبناء شرح بديل وتدريب متدرج وأسئلة تحقق، دون ذكر أي طالب بعينه ودون تغيير حقائق الكتاب المعتمد.")
        }.trim()

        val preview = promptSection.lineSequence().take(12).joinToString("\n").let {
            if (promptSection.lines().size > 12) "$it\n..." else it
        }

        return RemediationEvidenceSummary(
            weakConceptsCount = weakConcepts.size,
            weakConceptTitles = weakConcepts.map { it.conceptTag }.distinct(),
            assessmentsAnalyzedCount = finalizedLessonAttempts.size,
            failedAssessmentsCount = failedAssessmentsCount,
            teacherFeedbackCount = lowScoreTeacherResponses.size,
            recurringMistakesCount = recurringMistakes.size,
            promptSection = promptSection,
            previewText = preview
        )
    }

    fun buildLearnerReportEvidence(
        learningReport: LearningProgressReport,
        assessments: List<AssessmentRecord> = emptyList(),
        assessmentAttempts: List<AssessmentAttemptRecord> = emptyList(),
        questionResponses: List<QuestionResponseEntity> = emptyList(),
        knownPersonNames: Collection<String> = emptyList()
    ): String = buildString {
        append("\n\nبيانات أداء المتعلم المسجلة (منقية من الأسماء والمعرفات):")
        append("\nعدد محاولات الأسئلة: ").append(learningReport.questionAttemptsCount)
        append("\nعدد المفاهيم المرصودة: ").append(learningReport.conceptsObserved)
        learningReport.firstTryAccuracyPercent?.let { append("\nدقة المحاولة الأولى: ").append(it).append("%") }
        learningReport.latestAccuracyPercent?.let { append("\nالدقة الأحدث: ").append(it).append("%") }
        learningReport.stableConceptsPercent?.let { append("\nنسبة المفاهيم المستقرة: ").append(it).append("%") }
        val assessmentsById = assessments.associateBy { it.id }
        val finalizedAttempts = assessmentAttempts.filter { it.gradingStatus == "FINALIZED" }
        val pendingAttempts = assessmentAttempts.filter { it.gradingStatus == "PENDING_REVIEW" }
        append("\nعدد محاولات التقييم المعتمدة: ").append(finalizedAttempts.size)
        if (pendingAttempts.isNotEmpty()) {
            append("\nمحاولات بانتظار تصحيح المعلم: ").append(pendingAttempts.size)
        }
        finalizedAttempts.forEach { attempt ->
            val safeTitle = PromptPrivacySanitizer.sanitize(attempt.assessmentTitle, knownPersonNames)
            val passThreshold = assessmentsById[attempt.assessmentId]?.passScorePercent ?: 60
            val passed = attempt.passed && attempt.scorePercent >= passThreshold
            append("\n- ").append(safeTitle)
                .append(": ").append(attempt.scorePercent).append("%")
                .append(if (passed) " (اجتاز)" else " (لم يجتز)")
                .append(" • ").append(attempt.completedAt)
        }
        val pendingResponsesCount = questionResponses.count { it.gradingStatus !in finalizedResponseStatuses }
        if (pendingResponsesCount > 0) {
            append("\nإجابات مفتوحة بانتظار تصحيح المعلم: ").append(pendingResponsesCount)
        }
        val feedbackNotes = questionResponses
            .filter { it.gradingStatus in finalizedResponseStatuses && it.feedback.isNotBlank() }
            .sortedByDescending { it.updatedAt }
            .take(5)
        if (feedbackNotes.isNotEmpty()) {
            append("\nملاحظات التصحيح المعتمدة:")
            feedbackNotes.forEach { resp ->
                val concept = PromptPrivacySanitizer.sanitize(
                    resp.conceptTagSnapshot.ifBlank { "مفهوم" },
                    knownPersonNames
                )
                val safeFeedback = PromptPrivacySanitizer.sanitize(resp.feedback.trim(), knownPersonNames).take(140)
                append("\n- ").append(concept).append(": ").append(safeFeedback)
            }
        }
        learningReport.recurringMistakes.forEach { mistake ->
            val safeTag = PromptPrivacySanitizer.sanitize(mistake.conceptTag, knownPersonNames)
            val safeSelected = PromptPrivacySanitizer.sanitize(mistake.selectedAnswer, knownPersonNames)
            val safeExpected = PromptPrivacySanitizer.sanitize(mistake.expectedAnswer, knownPersonNames)
            append("\nخطأ متكرر في ").append(safeTag)
                .append(": ").append(mistake.occurrences).append(" مرات")
                .append("؛ الإجابة المختارة: ").append(safeSelected)
                .append("؛ المتوقعة: ").append(safeExpected)
        }
        append("\n\nلا تستنتج نتائج تتجاوز هذه السجلات، واذكر نقص العينة عند الحاجة.")
    }
}
