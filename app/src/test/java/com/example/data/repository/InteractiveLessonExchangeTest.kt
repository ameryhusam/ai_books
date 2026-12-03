package com.example.data.repository

import com.example.model.InteractiveLessonModel
import com.example.model.InteractiveLessonSection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class InteractiveLessonExchangeTest {
    private val lesson = InteractiveLessonModel(
        title = "الكسور",
        objective = "أن يميز المتعلم الكسر ويمثله",
        introduction = "الكسر جزء من كل مقسم إلى أجزاء متساوية.",
        sections = listOf(
            InteractiveLessonSection(
                title = "بسط ومقام",
                conceptTag = "مكونات الكسر",
                explanation = "البسط يحدد الأجزاء المأخوذة والمقام يحدد الأجزاء الكلية المتساوية.",
                visualType = "diagram",
                visualDescription = "شكل مقسم إلى أربعة أجزاء متساوية.",
                workedExample = "جزء واحد من أربعة يكتب ١/٤.",
                checkpointQuestion = "ما المقام في ١/٤؟",
                checkpointOptions = listOf("١", "٤"),
                checkpointAnswer = "٤"
            )
        ),
        keyPoints = listOf("المقام لا يساوي عدد الأجزاء المأخوذة."),
        summary = "الكسر يمثل جزءاً من كل.",
        bookQuestionIds = listOf("q-1", "q-2")
    )

    @Test
    fun exportThenImportPreservesLessonAndCurriculumIdentity() {
        val json = InteractiveLessonExchange.exportJson(
            gradeKey = "G04",
            bookKey = "math-g04",
            unitKey = "u-2",
            lessonKey = "l-3",
            lessonTitle = "الكسور الاعتيادية",
            content = lesson
        )

        val imported = InteractiveLessonExchange.importJson(json)

        assertEquals("G04", imported.identity.gradeKey)
        assertEquals("math-g04", imported.identity.bookKey)
        assertEquals("u-2", imported.identity.unitKey)
        assertEquals("l-3", imported.identity.lessonKey)
        assertEquals("الكسور الاعتيادية", imported.identity.title)
        assertEquals(lesson.copy(sections = lesson.sections.mapIndexed { index, section ->
            section.copy(id = "section-${(index + 1).toString().padStart(4, '0')}")
        }), imported.content)
        assertEquals("section-0001", imported.content.sections.single().id)
        val reviewableDraft = InteractiveLessonExchange.toDraftJson(imported)
        assertEquals(
            imported.content,
            InteractiveLessonParser.parseStrictJson(reviewableDraft, setOf("q-1", "q-2"))
        )
        assertTrue(json.contains("\"schemaVersion\": 1"))
        assertTrue(json.contains("\"artifactType\": \"EDUMIN_INTERACTIVE_LESSON\""))
    }

    @Test
    fun rejectsUnsupportedSchemaVersion() {
        val json = validExport().replace("\"schemaVersion\": 1", "\"schemaVersion\": 99")
        assertThrows(IllegalArgumentException::class.java) {
            InteractiveLessonExchange.importJson(json)
        }
    }

    @Test
    fun rejectsMissingSchemaMetadataAndUnknownFields() {
        val missingVersion = validExport().replace("\"schemaVersion\": 1,\n", "")
        assertThrows(IllegalArgumentException::class.java) {
            InteractiveLessonExchange.importJson(missingVersion)
        }
        val unknown = validExport().replace("\"artifactType\":", "\"unexpected\": true,\n  \"artifactType\":")
        assertThrows(IllegalArgumentException::class.java) {
            InteractiveLessonExchange.importJson(unknown)
        }
    }

    @Test
    fun rejectsQuestionReferencesNotApprovedForTargetLesson() {
        val imported = InteractiveLessonExchange.importJson(validExport())

        assertThrows(IllegalArgumentException::class.java) {
            InteractiveLessonExchange.validateQuestionReferences(imported, setOf("q-1"))
        }
        assertEquals(
            imported,
            InteractiveLessonExchange.validateQuestionReferences(imported, setOf("q-1", "q-2"))
        )
    }

    @Test
    fun rejectsDuplicateStableSectionIds() {
        val duplicateIds = lesson.copy(sections = listOf(
            lesson.sections.single().copy(id = "same"),
            lesson.sections.single().copy(id = "same", title = "مثال آخر")
        ))
        assertThrows(IllegalArgumentException::class.java) {
            InteractiveLessonExchange.exportJson("G04", "b", "u", "l", "درس", duplicateIds)
        }
    }

    @Test
    fun rejectsLessonWithoutCheckpointOrLinkedBookQuestions() {
        val invalid = lesson.copy(
            sections = listOf(lesson.sections.single().copy(
                checkpointQuestion = "",
                checkpointOptions = emptyList(),
                checkpointAnswer = ""
            )),
            bookQuestionIds = emptyList()
        )
        assertThrows(IllegalArgumentException::class.java) {
            InteractiveLessonExchange.exportJson("G04", "b", "u", "l", "درس", invalid)
        }
    }

    @Test
    fun rejectsInvalidCheckpointBeforeExport() {
        val invalid = lesson.copy(
            sections = listOf(lesson.sections.single().copy(checkpointAnswer = "غير موجود"))
        )
        assertThrows(IllegalArgumentException::class.java) {
            InteractiveLessonExchange.exportJson("G04", "b", "u", "l", "درس", invalid)
        }
    }

    private fun validExport() = InteractiveLessonExchange.exportJson(
        gradeKey = "G04",
        bookKey = "math-g04",
        unitKey = "u-2",
        lessonKey = "l-3",
        lessonTitle = "الكسور الاعتيادية",
        content = lesson
    )
}
