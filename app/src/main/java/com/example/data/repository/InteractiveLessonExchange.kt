package com.example.data.repository

import com.example.model.InteractiveLessonModel
import com.example.model.InteractiveLessonSection
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Portable, versioned interchange contract for one explanatory interactive lesson.
 *
 * This is intentionally separate from the full workspace backup and from executable
 * HTML/ZIP packages. It carries lesson content and curriculum identity only; it never
 * carries learner attempts, credentials, local file paths, or executable scripts.
 */
@Serializable
data class InteractiveLessonExportV1(
    val artifactType: String,
    val schemaVersion: Int,
    val lesson: InteractiveLessonIdentity,
    val content: InteractiveLessonContentV1
) {
    companion object {
        const val ARTIFACT_TYPE = "EDUMIN_INTERACTIVE_LESSON"
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

@Serializable
data class InteractiveLessonIdentity(
    val gradeKey: String,
    val bookKey: String,
    val unitKey: String,
    val lessonKey: String,
    val title: String
)

@Serializable
data class InteractiveLessonContentV1(
    val title: String,
    val objective: String,
    val introduction: String,
    val sections: List<InteractiveLessonSectionV1>,
    val keyPoints: List<String>,
    val summary: String,
    val bookQuestionIds: List<String>
)

@Serializable
data class InteractiveLessonSectionV1(
    val id: String,
    val title: String,
    val conceptTag: String,
    val explanation: String,
    val visualType: String,
    val visualDescription: String,
    val workedExample: String,
    val checkpointQuestion: String,
    val checkpointOptions: List<String>,
    val checkpointAnswer: String
)

data class ImportedInteractiveLesson(
    val identity: InteractiveLessonIdentity,
    val content: InteractiveLessonModel
)

object InteractiveLessonExchange {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = false
        explicitNulls = false
    }

    fun exportJson(
        gradeKey: String,
        bookKey: String,
        unitKey: String,
        lessonKey: String,
        lessonTitle: String,
        content: InteractiveLessonModel
    ): String {
        require(gradeKey.isNotBlank() && bookKey.isNotBlank() &&
            unitKey.isNotBlank() && lessonKey.isNotBlank()
        ) { "يجب تحديد الصف والكتاب والوحدة والدرس قبل التصدير." }
        validateContent(content)
        val artifact = InteractiveLessonExportV1(
            artifactType = InteractiveLessonExportV1.ARTIFACT_TYPE,
            schemaVersion = InteractiveLessonExportV1.CURRENT_SCHEMA_VERSION,
            lesson = InteractiveLessonIdentity(
                gradeKey = gradeKey.trim(),
                bookKey = bookKey.trim(),
                unitKey = unitKey.trim(),
                lessonKey = lessonKey.trim(),
                title = lessonTitle.trim().ifBlank { content.title }
            ),
            content = content.toExchangeContent()
        )
        return json.encodeToString(artifact)
    }

    /**
     * Parses into a staging value only. The caller must resolve/remap the lesson
     * identity and obtain teacher approval before persisting or publishing it.
     */
    fun importJson(rawJson: String): ImportedInteractiveLesson {
        require(rawJson.isNotBlank()) { "ملف الدرس التفاعلي فارغ." }
        val artifact = try {
            json.decodeFromString<InteractiveLessonExportV1>(rawJson)
        } catch (error: SerializationException) {
            throw IllegalArgumentException("صيغة JSON للدرس التفاعلي غير صالحة: ${error.message}", error)
        }
        require(artifact.artifactType == InteractiveLessonExportV1.ARTIFACT_TYPE) {
            "نوع الملف لا يمثل درساً تفاعلياً من EduMini."
        }
        require(artifact.schemaVersion == InteractiveLessonExportV1.CURRENT_SCHEMA_VERSION) {
            "إصدار مخطط الدرس غير مدعوم: ${artifact.schemaVersion}."
        }
        val identity = artifact.lesson
        require(identity.gradeKey.isNotBlank() && identity.bookKey.isNotBlank() &&
            identity.unitKey.isNotBlank() && identity.lessonKey.isNotBlank()
        ) { "هوية الدرس في ملف الاستيراد غير مكتملة." }
        val content = artifact.content.toModel()
        validateContent(content)
        return ImportedInteractiveLesson(identity, content)
    }

    /**
     * Validates portable question references against the approved questions available
     * in the target lesson. The exchange contract itself has no destination database.
     */
    fun validateQuestionReferences(
        imported: ImportedInteractiveLesson,
        allowedBookQuestionIds: Set<String>
    ): ImportedInteractiveLesson {
        val unresolved = imported.content.bookQuestionIds.filterNot { it in allowedBookQuestionIds }
        require(unresolved.isEmpty()) {
            "يتضمن الدرس معرفات أسئلة غير معتمدة أو غير موجودة في الدرس الهدف: ${unresolved.joinToString()}"
        }
        return imported
    }

    /**
     * Converts a validated staging import into the native draft JSON consumed by
     * InteractiveLessonParser. This does not persist or approve the draft.
     */
    fun toDraftJson(imported: ImportedInteractiveLesson): String {
        validateContent(imported.content)
        val content = imported.content
        val draft = kotlinx.serialization.json.buildJsonObject {
            put("schemaVersion", kotlinx.serialization.json.JsonPrimitive(1))
            put("title", kotlinx.serialization.json.JsonPrimitive(content.title))
            put("objective", kotlinx.serialization.json.JsonPrimitive(content.objective))
            put("introduction", kotlinx.serialization.json.JsonPrimitive(content.introduction))
            put("sections", kotlinx.serialization.json.buildJsonArray {
                content.sections.forEach { section ->
                    add(kotlinx.serialization.json.buildJsonObject {
                        put("id", kotlinx.serialization.json.JsonPrimitive(section.id))
                        put("title", kotlinx.serialization.json.JsonPrimitive(section.title))
                        put("conceptTag", kotlinx.serialization.json.JsonPrimitive(section.conceptTag))
                        put("explanation", kotlinx.serialization.json.JsonPrimitive(section.explanation))
                        put("visualType", kotlinx.serialization.json.JsonPrimitive(section.visualType))
                        put("visualDescription", kotlinx.serialization.json.JsonPrimitive(section.visualDescription))
                        put("workedExample", kotlinx.serialization.json.JsonPrimitive(section.workedExample))
                        if (section.checkpointQuestion.isNotBlank()) {
                            put("checkpoint", kotlinx.serialization.json.buildJsonObject {
                                put("question", kotlinx.serialization.json.JsonPrimitive(section.checkpointQuestion))
                                put("options", kotlinx.serialization.json.buildJsonArray {
                                    section.checkpointOptions.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) }
                                })
                                put("answer", kotlinx.serialization.json.JsonPrimitive(section.checkpointAnswer))
                            })
                        }
                    })
                }
            })
            put("keyPoints", kotlinx.serialization.json.buildJsonArray {
                content.keyPoints.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) }
            })
            put("summary", kotlinx.serialization.json.JsonPrimitive(content.summary))
            put("bookQuestionIds", kotlinx.serialization.json.buildJsonArray {
                content.bookQuestionIds.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) }
            })
        }
        return draft.toString()
    }

    private fun validateContent(content: InteractiveLessonModel) {
        require(content.title.isNotBlank() && content.objective.isNotBlank() &&
            content.introduction.isNotBlank() && content.summary.isNotBlank()
        ) { "عنوان الدرس وهدفه ومقدمته وملخصه حقول مطلوبة." }
        require(content.sections.isNotEmpty()) { "يجب أن يحتوي الدرس على قسم تعليمي واحد على الأقل." }
        val explicitSectionIds = content.sections.map { it.id }.filter { it.isNotBlank() }
        require(explicitSectionIds.distinct().size == explicitSectionIds.size) {
            "معرفات الأقسام التعليمية مكررة."
        }
        require(content.keyPoints.isNotEmpty() && content.keyPoints.none { it.isBlank() }) {
            "يجب توفير نقاط مذاكرة صالحة."
        }
        require(content.sections.all { section ->
            section.title.isNotBlank() && section.explanation.isNotBlank() &&
                (section.checkpointQuestion.isBlank() ||
                    (section.checkpointOptions.size >= 2 &&
                        section.checkpointAnswer in section.checkpointOptions))
        }) { "يوجد قسم ناقص أو نقطة تحقق بإجابة غير موجودة ضمن الخيارات." }
        require(content.bookQuestionIds.none { it.isBlank() } &&
            content.bookQuestionIds.distinct().size == content.bookQuestionIds.size
        ) { "معرفات أسئلة الكتاب فارغة أو مكررة." }
        require(content.sections.any { it.checkpointQuestion.isNotBlank() } || content.bookQuestionIds.isNotEmpty()) {
            "يجب أن يتضمن الدرس نقطة تحقق واحدة على الأقل أو يرتبط بسؤال كتاب معتمد."
        }
    }

    private fun InteractiveLessonModel.toExchangeContent(): InteractiveLessonContentV1 {
        val exchangeSections = sections.mapIndexed { index, section ->
            InteractiveLessonSectionV1(
                id = section.id.ifBlank { "section-${(index + 1).toString().padStart(4, '0')}" },
                title = section.title,
                conceptTag = section.conceptTag,
                explanation = section.explanation,
                visualType = section.visualType,
                visualDescription = section.visualDescription,
                workedExample = section.workedExample,
                checkpointQuestion = section.checkpointQuestion,
                checkpointOptions = section.checkpointOptions,
                checkpointAnswer = section.checkpointAnswer
            )
        }
        require(exchangeSections.map { it.id }.distinct().size == exchangeSections.size) {
            "تعذر إنشاء معرفات فريدة لأقسام الدرس."
        }
        return InteractiveLessonContentV1(
            title, objective, introduction, exchangeSections, keyPoints, summary, bookQuestionIds
        )
    }

    private fun InteractiveLessonContentV1.toModel() = InteractiveLessonModel(
        title = title,
        objective = objective,
        introduction = introduction,
        sections = sections.map {
            InteractiveLessonSection(
                title = it.title,
                conceptTag = it.conceptTag,
                explanation = it.explanation,
                visualType = it.visualType,
                visualDescription = it.visualDescription,
                workedExample = it.workedExample,
                checkpointQuestion = it.checkpointQuestion,
                checkpointOptions = it.checkpointOptions,
                checkpointAnswer = it.checkpointAnswer,
                id = it.id
            )
        },
        keyPoints = keyPoints,
        summary = summary,
        bookQuestionIds = bookQuestionIds
    )
}
