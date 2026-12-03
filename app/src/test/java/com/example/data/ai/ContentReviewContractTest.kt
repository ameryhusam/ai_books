package com.example.data.ai

import com.example.model.TaskType
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

class ContentReviewContractTest {
    private val schema = BookIndexPromptRegistry.blueprintFor(TaskType.CONTENT_REVIEW).schemaSnippet

    @Test
    fun contentReviewBlueprintProvidesValidStrictSchema() {
        assertTrue(TemplateOutputValidator.validateSchema(schema).toString(),
            TemplateOutputValidator.validateSchema(schema).isEmpty())
    }

    @Test
    fun acceptsStructuredEvidenceBasedReviewReport() {
        val report = """
            {
              "artifactType": "EDUMIN_CONTENT_REVIEW",
              "schemaVersion": "1",
              "reviewedTask": "explanation",
              "reviewedArtifact": {
                "taskId": "explanation",
                "draftId": "draft-123",
                "draftVersion": 4,
                "contentSha256": "0123456789abcdef"
              },
              "verdict": "NEEDS_TEACHER_REVIEW",
              "findings": [{
                "id": "finding-1",
                "category": "UNSUPPORTED_CLAIM",
                "location": "section-0001",
                "evidence": "لا يوجد دليل مصدر متاح لهذه العبارة.",
                "severity": "MAJOR",
                "rationale": "لا يمكن التحقق من الادعاء ضمن المواد المرفقة.",
                "recommendation": "اطلب مصدراً أو راجع العبارة مع المعلم."
              }],
              "strengths": ["الشرح مقسم إلى خطوات واضحة."],
              "questionAlignment": [],
              "duplicateCandidates": [],
              "coverage": [{
                "objectiveKey": "objective-1",
                "conceptKey": "concept-1",
                "status": "PARTIAL",
                "evidence": "يشرح التعريف ولا يتضمن مثال تطبيق."
              }],
              "unresolvedQuestions": [],
              "limitations": ["لم يتوفر نص المصدر الكامل."]
            }
        """.trimIndent()

        assertTrue(
            TemplateOutputValidator.validateOutput(report, schema).toString(),
            TemplateOutputValidator.validateOutput(report, schema).isEmpty()
        )
    }

    @Test
    fun rejectsReviewReportThatCouldBeMisreadAsTeacherApproval() {
        val report = """
            {
              "artifactType": "EDUMIN_CONTENT_REVIEW",
              "schemaVersion": "1",
              "reviewedTask": "EXPLANATION",
              "verdict": "APPROVED_FOR_PUBLICATION",
              "findings": [],
              "strengths": [],
              "questionAlignment": [],
              "duplicateCandidates": [],
              "coverage": [],
              "unresolvedQuestions": [],
              "limitations": []
            }
        """.trimIndent()

        assertFalse(TemplateOutputValidator.validateOutput(report, schema).isEmpty())
    }

    @Test
    fun rejectsUnstructuredMarkdownAndUnknownFields() {
        assertFalse(TemplateOutputValidator.validateOutput("# Good lesson", schema).isEmpty())
        val withUnknownField = """
            {
              "artifactType": "EDUMIN_CONTENT_REVIEW",
              "schemaVersion": "1",
              "reviewedTask": "EXPLANATION",
              "verdict": "NO_BLOCKERS_FOUND",
              "findings": [],
              "strengths": [],
              "coverage": [],
              "unresolvedQuestions": [],
              "limitations": [],
              "publish": true
            }
        """.trimIndent()
        assertFalse(TemplateOutputValidator.validateOutput(withUnknownField, schema).isEmpty())
    }
}
