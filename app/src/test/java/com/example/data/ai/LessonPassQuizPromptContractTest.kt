package com.example.data.ai

import com.example.model.TaskType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LessonPassQuizPromptContractTest {
    @Test
    fun interactiveLessonSchemaRequiresTheCurationProposalInTheSameResponse() {
        val schemaText = BookIndexPromptRegistry.blueprintFor(TaskType.INTERACTIVE_LESSON).schemaSnippet
        assertTrue(TemplateOutputValidator.validateSchema(schemaText).isEmpty())

        val schema = Json.parseToJsonElement(schemaText).jsonObject
        val required = schema["required"]!!.jsonArray.map { it.jsonPrimitive.content }.toSet()
        val proposalSchema = schema["properties"]!!.jsonObject["lessonPassQuizProposal"]!!.jsonObject
        val proposalRequired = proposalSchema["required"]!!.jsonArray.map { it.jsonPrimitive.content }.toSet()

        assertTrue("lessonPassQuizProposal" in required)
        assertEquals(
            setOf("recommendedQuestionRefs", "pendingReviewRefs", "selectionRationale", "coverageNotes"),
            proposalRequired
        )
        assertTrue(proposalSchema["additionalProperties"] == kotlinx.serialization.json.JsonPrimitive(false))
    }

    @Test
    fun sourceQuestionSchemaRequiresExplicitConservativeSourceCategory() {
        val schemaText = BookIndexPromptRegistry.blueprintFor(TaskType.SOURCE_QUESTIONS).schemaSnippet
        assertTrue(TemplateOutputValidator.validateSchema(schemaText).isEmpty())

        val schema = Json.parseToJsonElement(schemaText).jsonObject
        val questionItem = schema["properties"]!!.jsonObject["questions"]!!
            .jsonObject["items"]!!.jsonObject
        val properties = questionItem["properties"]!!.jsonObject
        val sourceCategory = properties["sourceCategory"]!!.jsonObject
        val allowed = sourceCategory["enum"]!!.jsonArray.map { it.jsonPrimitive.content }.toSet()
        val required = questionItem["required"]!!.jsonArray.map { it.jsonPrimitive.content }.toSet()

        assertTrue("sourceCategory" in required)
        assertEquals(
            setOf("book_question", "self_test", "exercise", "lesson_question", "general", "unknown"),
            allowed
        )
    }
}
