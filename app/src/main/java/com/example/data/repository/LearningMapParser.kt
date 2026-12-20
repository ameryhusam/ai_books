package com.example.data.repository

import com.example.data.local.LearningObjectiveEntity
import com.example.model.BloomLevel

import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

@Serializable
data class LearningObjectivesPayload(
    val objectives: List<LearningObjectivePayload>
)

@Serializable
data class LearningObjectivePayload(
    val key: String,
    val title: String,
    val description: String = "",
    val performanceIndicator: String,
    val cognitiveLevel: String,
    val sourceEvidence: String,
    val priority: String = "CORE"
)

@Serializable
data class LearningConceptsPayload(
    val concepts: List<LearningConceptPayload>
)

@Serializable
data class LearningConceptPayload(
    val key: String,
    val title: String,
    val description: String,
    val sourceEvidence: String,
    val objectiveKeys: List<String>
)

object LearningMapParser {
    private val strictJson = Json {
        ignoreUnknownKeys = false
        isLenient = false
        coerceInputValues = false
    }

    fun parseObjectives(raw: String): List<LearningObjectivePayload> {
        val payload = strictJson.decodeFromString<LearningObjectivesPayload>(raw)
        require(payload.objectives.isNotEmpty()) { "لم يتضمن الناتج أي أهداف تعليمية." }
        val keys = payload.objectives.map { normalizeKey(it.key) }
        require(keys.distinct().size == keys.size) { "توجد مفاتيح أهداف مكررة في الناتج." }
        return payload.objectives.map { objective ->
            require(normalizeKey(objective.key).isNotBlank()) { "يوجد هدف دون مفتاح ثابت." }
            require(objective.title.isNotBlank()) { "يوجد هدف دون عنوان." }
            require(objective.performanceIndicator.isNotBlank()) { "يجب تحديد مؤشر أداء قابل للملاحظة لكل هدف." }
            val normalizedLevel = BloomLevel.normalize(objective.cognitiveLevel)
            require(normalizedLevel.isNotBlank()) {
                "مستوى الأداء المعرفي غير صالح: '${objective.cognitiveLevel}'. يجب استخدام أحد مستويات تصنيف بلوم المعدّل (remember, understand, apply, analyze, evaluate, create)."
            }
            require(objective.sourceEvidence.isNotBlank()) { "يجب إرفاق دليل من محتوى الدرس لكل هدف." }
            val normalizedPriority = objective.priority.trim().uppercase()
            require(normalizedPriority in setOf("CORE", "ENRICHMENT")) {
                "أولوية الهدف يجب أن تكون CORE أو ENRICHMENT."
            }
            objective.copy(
                cognitiveLevel = normalizedLevel,
                priority = normalizedPriority
            )
        }
    }

    fun parseConcepts(raw: String): List<LearningConceptPayload> {
        val payload = strictJson.decodeFromString<LearningConceptsPayload>(raw)
        require(payload.concepts.isNotEmpty()) { "لم يتضمن الناتج أي مفاهيم تعليمية." }
        val keys = payload.concepts.map { normalizeKey(it.key) }
        require(keys.distinct().size == keys.size) { "توجد مفاتيح مفاهيم مكررة في الناتج." }
        payload.concepts.forEach { concept ->
            require(normalizeKey(concept.key).isNotBlank()) { "يوجد مفهوم دون مفتاح ثابت." }
            require(concept.title.isNotBlank()) { "يوجد مفهوم دون اسم." }
            require(concept.description.isNotBlank()) { "يوجد مفهوم دون تعريف." }
            require(concept.sourceEvidence.isNotBlank()) { "يجب إرفاق دليل مصدر لكل مفهوم." }
            require(concept.objectiveKeys.isNotEmpty()) { "يجب ربط كل مفهوم بهدف تعليمي واحد على الأقل." }
            require(concept.objectiveKeys.map(::normalizeKey).distinct().size == concept.objectiveKeys.size) {
                "يحتوي المفهوم على ربط مكرر بالهدف نفسه."
            }
        }
        return payload.concepts
    }

    fun normalizeKey(value: String): String =
        value.trim().lowercase().replace(Regex("[^\\p{L}\\p{N}_-]+"), "-").trim('-')
}


/**
 * Resolves an extracted objective against an existing lesson objective without
 * silently leaving a matching DRAFT row unapproved or overwriting an approved row.
 */
internal object LearningObjectiveApprovalPolicy {
    fun resolve(
        existing: LearningObjectiveEntity?,
        candidate: LearningObjectiveEntity,
        approvedAt: String,
        approvedBy: String
    ): LearningObjectiveEntity {
        if (existing == null) return candidate

        require(
            existing.title == candidate.title &&
                existing.description == candidate.description &&
                existing.performanceIndicator == candidate.performanceIndicator &&
                existing.cognitiveLevel == candidate.cognitiveLevel &&
                existing.sourceEvidence == candidate.sourceEvidence &&
                existing.priority == candidate.priority
        ) {
            "يوجد هدف بالمفتاح نفسه ومحتوى مختلف؛ لا تستبدل الهدف الموجود تلقائياً."
        }

        return when (existing.reviewStatus) {
            "APPROVED" -> existing
            "DRAFT" -> existing.copy(
                reviewStatus = "APPROVED",
                approvedAt = approvedAt,
                approvedBy = approvedBy
            )
            else -> throw IllegalArgumentException(
                "لا يمكن اعتماد هدف بحالة مراجعة " + existing.reviewStatus + " تلقائياً."
            )
        }
    }
}
