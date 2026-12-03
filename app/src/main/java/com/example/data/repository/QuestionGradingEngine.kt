package com.example.data.repository

import com.example.model.QuestionType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class QuestionGradingOutputException(message: String) : IllegalArgumentException(message)

enum class ResponseGradingStatus(val id: String) {
    PENDING_REVIEW("PENDING_REVIEW"),
    AI_SUGGESTED("AI_SUGGESTED"),
    GRADED_MANUAL("GRADED_MANUAL"),
    GRADED_AI_APPROVED("GRADED_AI_APPROVED"),
    RETURNED_FOR_REVIEW("RETURNED_FOR_REVIEW"),
    GRADED_AUTO("GRADED_AUTO");

    companion object {
        fun fromId(id: String): ResponseGradingStatus =
            entries.firstOrNull { it.id == id } ?: PENDING_REVIEW
    }
}

enum class ResponseGradingMode(val id: String) {
    MANUAL("MANUAL"),
    AI_ASSISTED("AI_ASSISTED"),
    AUTOMATIC("AUTOMATIC")
}

data class RubricCriterionScore(
    val criterionId: String,
    val title: String,
    val awardedPoints: Double,
    val maxPoints: Double,
    val rationale: String
)

data class AiGradeSuggestion(
    val suggestedPoints: Double,
    val maxPoints: Double,
    val rationale: String,
    val feedback: String,
    val confidence: Double,
    val needsManualReview: Boolean,
    val criteria: List<RubricCriterionScore>,
    val provider: String = "",
    val model: String = "",
    val templateVersion: Int = 1
) {
    val shouldAbstain: Boolean
        get() = needsManualReview || confidence < MIN_CONFIDENCE

    companion object {
        const val MIN_CONFIDENCE = 0.75

        fun parse(raw: String, expectedMaxPoints: Double): AiGradeSuggestion {
            require(expectedMaxPoints.isFinite() && expectedMaxPoints > 0.0) {
                "درجة السؤال القصوى غير صالحة."
            }
            val root = Json.parseToJsonElement(raw).jsonObject
            val score = root["suggestedPoints"]?.jsonPrimitive?.doubleOrNull
                ?: error("اقتراح AI لا يحتوي درجة رقمية.")
            val max = root["maxPoints"]?.jsonPrimitive?.doubleOrNull
                ?: error("اقتراح AI لا يحتوي الدرجة القصوى.")
            val confidence = root["confidence"]?.jsonPrimitive?.doubleOrNull
                ?: error("اقتراح AI لا يحتوي مستوى الثقة.")
            val rationale = root["rationale"]?.jsonPrimitive?.content.orEmpty().trim()
            val feedback = root["feedback"]?.jsonPrimitive?.content.orEmpty().trim()
            val needsReview = root["needsManualReview"]?.jsonPrimitive?.content
                ?.toBooleanStrictOrNull() ?: true
            val criteria = root["criteria"]?.jsonArray?.map { item ->
                val obj = item.jsonObject
                RubricCriterionScore(
                    criterionId = obj["id"]?.jsonPrimitive?.content.orEmpty(),
                    title = obj["title"]?.jsonPrimitive?.content.orEmpty(),
                    awardedPoints = obj["awardedPoints"]?.jsonPrimitive?.doubleOrNull
                        ?: error("درجة أحد معايير التقييم غير صالحة."),
                    maxPoints = obj["maxPoints"]?.jsonPrimitive?.doubleOrNull
                        ?: error("الدرجة القصوى لأحد معايير التقييم غير صالحة."),
                    rationale = obj["rationale"]?.jsonPrimitive?.content.orEmpty()
                )
            }.orEmpty()

            require(kotlin.math.abs(max - expectedMaxPoints) < 0.001) {
                "الدرجة القصوى التي أعادها AI لا تطابق إعداد السؤال."
            }
            require(score in 0.0..expectedMaxPoints && score.isFinite()) {
                "درجة AI المقترحة خارج النطاق المسموح."
            }
            require(confidence in 0.0..1.0 && confidence.isFinite()) {
                "مستوى ثقة AI يجب أن يكون بين صفر وواحد."
            }
            require(rationale.isNotBlank() && feedback.isNotBlank()) {
                "اقتراح AI يجب أن يتضمن تعليلاً وملاحظات للطالب."
            }
            require(criteria.isNotEmpty()) { "اقتراح AI لا يحتوي تفصيلاً لمعايير التقييم." }
            require(criteria.all {
                it.criterionId.isNotBlank() && it.title.isNotBlank() &&
                    it.rationale.isNotBlank() && it.maxPoints > 0.0 &&
                    it.awardedPoints in 0.0..it.maxPoints &&
                    it.awardedPoints.isFinite() && it.maxPoints.isFinite()
            }) { "تفاصيل معايير التقييم غير مكتملة أو خارج النطاق." }
            require(kotlin.math.abs(criteria.sumOf { it.maxPoints } - expectedMaxPoints) < 0.001) {
                "مجموع درجات معايير التقييم لا يساوي الدرجة القصوى للسؤال."
            }
            require(kotlin.math.abs(criteria.sumOf { it.awardedPoints } - score) < 0.01) {
                "مجموع درجات المعايير لا يطابق الدرجة الإجمالية المقترحة."
            }
            return AiGradeSuggestion(
                suggestedPoints = score,
                maxPoints = max,
                rationale = rationale,
                feedback = feedback,
                confidence = confidence,
                needsManualReview = needsReview,
                criteria = criteria
            )
        }
    }
}

data class FinalGradeDecision(
    val awardedPoints: Double,
    val maxPoints: Double,
    val feedback: String,
    val mode: ResponseGradingMode,
    val gradedBy: String,
    val overrideReason: String = "",
    val suggestedPoints: Double? = null
)

object QuestionGradingEngine {
    fun requiresTeacherReview(type: QuestionType): Boolean =
        type == QuestionType.FIND_ERROR ||
            type == QuestionType.CORRECT_ERROR ||
            type == QuestionType.SHORT_ANSWER ||
            type == QuestionType.FILL_BLANK

    fun validateFinalGrade(decision: FinalGradeDecision) {
        require(decision.gradedBy.isNotBlank()) { "يجب تحديد هوية المعلم الذي اعتمد التصحيح." }
        require(decision.maxPoints > 0.0 && decision.maxPoints.isFinite()) {
            "الدرجة القصوى يجب أن تكون أكبر من صفر."
        }
        require(decision.awardedPoints.isFinite() && decision.awardedPoints in 0.0..decision.maxPoints) {
            "الدرجة المعتمدة يجب أن تكون بين صفر والدرجة القصوى."
        }
        require(decision.feedback.isNotBlank()) { "أضف ملاحظة توضيحية قبل اعتماد التصحيح." }
        if (decision.mode == ResponseGradingMode.AI_ASSISTED &&
            decision.suggestedPoints != null &&
            kotlin.math.abs(decision.awardedPoints - decision.suggestedPoints) > 0.001
        ) {
            require(decision.overrideReason.isNotBlank()) {
                "يجب توضيح سبب تعديل درجة AI قبل اعتمادها."
            }
        }
    }

    fun scorePercent(awarded: Double, maximum: Double): Int {
        require(maximum > 0.0 && maximum.isFinite())
        require(awarded.isFinite() && awarded in 0.0..maximum)
        return ((awarded / maximum) * 100.0).toInt().coerceIn(0, 100)
    }

    fun isPassed(scorePercent: Int, passPercent: Int, pendingResponses: Int): Boolean =
        pendingResponses == 0 && scorePercent >= passPercent
}

data class QuestionResponseReviewRecord(
    val responseId: String,
    val userId: String,
    val questionId: String,
    val questionPrompt: String,
    val questionType: QuestionType,
    val approvedAnswerKey: String,
    val approvedRationale: String,
    val learnerResponse: String,
    val conceptTag: String,
    val maxPoints: Double,
    val gradingStatus: ResponseGradingStatus,
    val aiSuggestedPoints: Double?,
    val aiRequiresManualReview: Boolean,
    val aiSuggestionJson: String,
    val aiSuggestedRationale: String = "",
    val aiSuggestedFeedback: String = "",
    val aiSuggestionConfidence: Double? = null,
    val aiCriteria: List<RubricCriterionScore> = emptyList(),
    val awardedPoints: Double?,
    val feedback: String,
    val submittedAt: String
)

data class StudentQuestionFeedbackRecord(
    val attemptGroupId: String,
    val questionId: String,
    val questionPrompt: String,
    val learnerResponse: String,
    val awardedPoints: Double,
    val maxPoints: Double,
    val feedback: String,
    val gradingMode: ResponseGradingMode,
    val gradedAt: String?,
    val submittedAt: String,
    val sourceMode: String
)

data class CanonicalConceptMasteryEvidence(
    val responses: List<com.example.data.local.QuestionResponseEntity>,
    val concepts: List<com.example.data.local.ConceptEntity>,
    val mappings: List<com.example.data.local.QuestionConceptEntity>,
    val responseConceptIds: Map<String, List<String>>
)
