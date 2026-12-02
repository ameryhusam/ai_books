package com.example.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class QuestionGradingEngineTest {

    @Test
    fun manualPartialCreditIsValidAndBounded() {
        QuestionGradingEngine.validateFinalGrade(
            FinalGradeDecision(
                awardedPoints = 0.7,
                maxPoints = 1.0,
                feedback = "اكتشفت الخطأ لكن التفسير يحتاج إلى توضيح.",
                mode = ResponseGradingMode.MANUAL,
                gradedBy = "teacher-1"
            )
        )
        assertEquals(70, QuestionGradingEngine.scorePercent(0.7, 1.0))
        assertThrows(IllegalArgumentException::class.java) {
            QuestionGradingEngine.validateFinalGrade(
                FinalGradeDecision(1.1, 1.0, "ملاحظة", ResponseGradingMode.MANUAL, "teacher-1")
            )
        }
    }

    @Test
    fun manualGradeRequiresTeacherIdentityAndFeedback() {
        assertThrows(IllegalArgumentException::class.java) {
            QuestionGradingEngine.validateFinalGrade(
                FinalGradeDecision(0.5, 1.0, "ملاحظة", ResponseGradingMode.MANUAL, "")
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            QuestionGradingEngine.validateFinalGrade(
                FinalGradeDecision(0.5, 1.0, "", ResponseGradingMode.MANUAL, "teacher-1")
            )
        }
    }

    @Test
    fun aiSuggestionMustHaveConsistentRubricAndCanAbstain() {
        val raw = """
            {
              "suggestedPoints": 0.7,
              "maxPoints": 1.0,
              "confidence": 0.62,
              "needsManualReview": false,
              "rationale": "اكتشف موضع الخطأ ولم يشرح السبب بالكامل.",
              "feedback": "أحسنت في تحديد الخطأ، أضف تفسيراً.",
              "criteria": [
                {"id":"identify","title":"تحديد الخطأ","awardedPoints":0.4,"maxPoints":0.4,"rationale":"حدد القيمة الخاطئة."},
                {"id":"explain","title":"التفسير","awardedPoints":0.1,"maxPoints":0.3,"rationale":"التفسير جزئي."},
                {"id":"correct","title":"التصحيح","awardedPoints":0.2,"maxPoints":0.3,"rationale":"قدم تصحيحاً صحيحاً."}
              ]
            }
        """.trimIndent()
        val suggestion = AiGradeSuggestion.parse(raw, 1.0)
        assertEquals(0.7, suggestion.suggestedPoints, 0.001)
        assertTrue(suggestion.shouldAbstain)
        assertEquals(3, suggestion.criteria.size)
    }

    @Test
    fun aiSuggestionRejectsInvalidMaximumAndInconsistentCriteria() {
        val wrongMaximum = validSuggestion().replace("\"maxPoints\": 1.0", "\"maxPoints\": 2.0")
        assertThrows(IllegalArgumentException::class.java) {
            AiGradeSuggestion.parse(wrongMaximum, 1.0)
        }
        val wrongTotal = validSuggestion().replace("\"awardedPoints\":0.4", "\"awardedPoints\":0.1")
        assertThrows(IllegalArgumentException::class.java) {
            AiGradeSuggestion.parse(wrongTotal, 1.0)
        }
    }

    @Test
    fun teacherOverrideOfAiScoreRequiresReason() {
        assertThrows(IllegalArgumentException::class.java) {
            QuestionGradingEngine.validateFinalGrade(
                FinalGradeDecision(
                    awardedPoints = 0.6,
                    maxPoints = 1.0,
                    feedback = "عدلت الدرجة.",
                    mode = ResponseGradingMode.AI_ASSISTED,
                    gradedBy = "teacher-1",
                    suggestedPoints = 0.8
                )
            )
        }
        QuestionGradingEngine.validateFinalGrade(
            FinalGradeDecision(
                awardedPoints = 0.6,
                maxPoints = 1.0,
                feedback = "عدلت الدرجة.",
                mode = ResponseGradingMode.AI_ASSISTED,
                gradedBy = "teacher-1",
                overrideReason = "المعيار الثاني لم يتحقق.",
                suggestedPoints = 0.8
            )
        )
    }

    @Test
    fun pendingResponsesPreventAssessmentPass() {
        assertFalse(QuestionGradingEngine.isPassed(95, 60, 1))
        assertTrue(QuestionGradingEngine.isPassed(80, 60, 0))
        assertFalse(QuestionGradingEngine.isPassed(55, 60, 0))
    }

    private fun validSuggestion() = """
        {
          "suggestedPoints":0.8,"maxPoints":1.0,"confidence":0.9,"needsManualReview":false,
          "rationale":"سبب واضح.","feedback":"إجابة جيدة.",
          "criteria":[
            {"id":"a","title":"أ","awardedPoints":0.4,"maxPoints":0.4,"rationale":"سبب أ."},
            {"id":"b","title":"ب","awardedPoints":0.2,"maxPoints":0.3,"rationale":"سبب ب."},
            {"id":"c","title":"ج","awardedPoints":0.2,"maxPoints":0.3,"rationale":"سبب ج."}
          ]
        }
    """.trimIndent()
}
