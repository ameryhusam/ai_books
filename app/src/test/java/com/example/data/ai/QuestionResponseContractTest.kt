package com.example.data.ai

import com.example.model.QuestionContentPayload
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuestionResponseContractTest {
    @Test
    fun providerSchemaMatchesAiWritableProjectionAndExcludesRoomOwnedMetadata() {
        val schema = kotlinx.serialization.json.Json.parseToJsonElement(
            QuestionResponseContract.schemaFor(
                selectedTypeIds = listOf("mcq"),
                difficultyId = "medium"
            )
        ).jsonObject
        val questionProperties = schema["properties"]!!.jsonObject["questions"]!!
            .jsonObject["items"]!!.jsonObject["properties"]!!.jsonObject
        val payloadFields = QuestionContentPayload.serializer().descriptor
            .let { descriptor -> (0 until descriptor.elementsCount).map { descriptor.getElementName(it) }.toSet() }

        assertEquals(payloadFields, questionProperties.keys)
        assertTrue("conceptKeys is an AI suggestion projection mapped to normalized Room relations on approval",
            "conceptKeys" in questionProperties)
        listOf(
            "id", "workspaceId", "gradeKey", "bookKey", "unitKey", "lessonKey",
            "fingerprint", "createdAt", "reviewed", "draftId", "templateId",
            "sourceIndexSha256", "includedInLessonPassQuiz"
        ).forEach { field -> assertFalse("Room-owned field leaked into provider schema: $field", field in questionProperties) }
        assertEquals(
            listOf("mcq"),
            questionProperties["type"]!!.jsonObject["enum"]!!.jsonArray.map { it.jsonPrimitive.content }
        )
        assertEquals(
            listOf("medium"),
            questionProperties["difficulty"]!!.jsonObject["enum"]!!.jsonArray.map { it.jsonPrimitive.content }
        )
    }
}
