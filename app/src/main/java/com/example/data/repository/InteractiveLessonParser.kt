package com.example.data.repository

import com.example.model.InteractiveLessonModel
import com.example.model.InteractiveLessonSection
import com.example.model.LessonPassQuizProposal
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.contentOrNull

object InteractiveLessonParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun parseStrictJson(
        rawText: String,
        allowedBookQuestionIds: Set<String>? = null,
        allowedPassQuizQuestionRefs: Set<String>? = null,
        allowedPendingPassQuizRefs: Set<String>? = null,
        requirePassQuizProposal: Boolean = false
    ): InteractiveLessonModel? {
        val cleaned = rawText.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        if (cleaned.isBlank()) return null
        val root = runCatching { json.parseToJsonElement(cleaned) as? JsonObject }.getOrNull() ?: return null
        val allowedRoot = setOf(
            "schemaVersion", "title", "objective", "introduction", "sections",
            "keyPoints", "summary", "bookQuestionIds", "lessonPassQuizProposal"
        )
        if (root.keys.any { it !in allowedRoot }) return null
        val schemaVersion = root["schemaVersion"]
        if (schemaVersion != null && (schemaVersion as? JsonPrimitive)?.intOrNull != 1) return null
        val title = string(root, "title")
        val objective = string(root, "objective")
        val introduction = string(root, "introduction")
        val sectionsArray = root["sections"] as? JsonArray ?: return null
        val allowedSection = setOf("id", "title", "conceptTag", "explanation", "visualType", "visualDescription", "workedExample", "checkpoint")
        val allowedCheckpoint = setOf("question", "options", "answer")
        val allowedVisualTypes = setOf("", "none", "diagram", "table", "process", "comparison", "timeline", "formula")
        val sections = sectionsArray.mapIndexed { index, element ->
            val item = element as? JsonObject ?: return null
            if (item.keys.any { it !in allowedSection }) return null
            val sectionTitle = string(item, "title")
            val explanation = string(item, "explanation")
            val visualType = string(item, "visualType")
            if (sectionTitle.isBlank() || explanation.isBlank() || visualType !in allowedVisualTypes) return null
            val checkpointElement = item["checkpoint"]
            val checkpoint = checkpointElement as? JsonObject
            if (checkpointElement != null && checkpoint == null) return null
            if (checkpoint != null && checkpoint.keys.any { it !in allowedCheckpoint }) return null
            val checkpointQuestion = checkpoint?.let { string(it, "question") }.orEmpty()
            val checkpointOptions = checkpoint?.let { stringList(it["options"]) ?: return null }.orEmpty()
            val checkpointAnswer = checkpoint?.let { string(it, "answer") }.orEmpty()
            if (checkpoint != null && (
                    checkpointQuestion.isBlank() ||
                        checkpointOptions.size < 2 ||
                        checkpointOptions.distinct().size != checkpointOptions.size ||
                        checkpointAnswer !in checkpointOptions
                )
            ) return null
            InteractiveLessonSection(
                title = sectionTitle,
                conceptTag = string(item, "conceptTag"),
                explanation = explanation,
                visualType = visualType,
                visualDescription = string(item, "visualDescription"),
                workedExample = string(item, "workedExample"),
                checkpointQuestion = checkpointQuestion,
                checkpointOptions = checkpointOptions,
                checkpointAnswer = checkpointAnswer,
                // Keep an authored ID; provide a deterministic legacy fallback for older AI output.
                id = string(item, "id").ifBlank { "section-${(index + 1).toString().padStart(4, '0')}" }
            )
        }
        if (sections.size != sectionsArray.size) return null
        if (sections.map { it.id }.distinct().size != sections.size) return null
        if (title.isBlank() || objective.isBlank() || introduction.isBlank() || sections.isEmpty()) return null
        val keyPoints = stringList(root["keyPoints"]) ?: return null
        val summary = string(root, "summary")
        val questionIds = stringList(root["bookQuestionIds"]) ?: return null
        if (keyPoints.isEmpty() || keyPoints.any { it.isBlank() } || summary.isBlank()) return null
        if (questionIds.distinct().size != questionIds.size) return null
        if (sections.none { it.checkpointQuestion.isNotBlank() } && questionIds.isEmpty()) return null
        if (allowedBookQuestionIds != null && questionIds.any { it !in allowedBookQuestionIds }) return null

        val proposalElement = root["lessonPassQuizProposal"]
        val proposalObject = proposalElement as? JsonObject
        if (proposalElement != null && proposalObject == null) return null
        if (proposalObject == null && requirePassQuizProposal) return null
        val proposal = proposalObject?.let { item ->
            val allowedProposalFields = setOf(
                "recommendedQuestionRefs", "pendingReviewRefs", "selectionRationale", "coverageNotes"
            )
            if (item.keys.any { it !in allowedProposalFields }) return null
            val recommended = stringList(item["recommendedQuestionRefs"]) ?: return null
            val pending = stringList(item["pendingReviewRefs"]) ?: return null
            val coverage = stringList(item["coverageNotes"]) ?: return null
            val selectionRationale = string(item, "selectionRationale")
            if (recommended.any { it.isBlank() } ||
                pending.any { it.isBlank() } ||
                coverage.any { it.isBlank() } ||
                selectionRationale.isBlank()
            ) return null
            if (recommended.distinct().size != recommended.size || pending.distinct().size != pending.size) return null
            if (recommended.toSet().intersect(pending.toSet()).isNotEmpty()) return null
            if (recommended.size > 60 || pending.size > 60 || coverage.size > 20) return null
            if (recommended.any { !it.startsWith("question:") } ||
                pending.any {
                    !it.startsWith("question:") &&
                        !it.startsWith("source:") &&
                        !it.startsWith("generated:")
                }
            ) return null
            if (allowedPassQuizQuestionRefs != null && recommended.any { it !in allowedPassQuizQuestionRefs }) return null
            if (allowedPendingPassQuizRefs != null && pending.any { it !in allowedPendingPassQuizRefs }) return null
            LessonPassQuizProposal(
                recommendedQuestionRefs = recommended,
                pendingReviewRefs = pending,
                selectionRationale = selectionRationale,
                coverageNotes = coverage
            )
        }

        return InteractiveLessonModel(
            title = title,
            objective = objective,
            introduction = introduction,
            sections = sections,
            keyPoints = keyPoints,
            summary = summary,
            bookQuestionIds = questionIds,
            lessonPassQuizProposal = proposal
        )
    }

    fun formatForPreview(rawText: String): String {
        val model = parseStrictJson(rawText) ?: return rawText
        return buildString {
            append("# ").append(model.title).append("\n\n")
            if (model.objective.isNotBlank()) append("**هدف الدرس:** ").append(model.objective).append("\n\n")
            if (model.introduction.isNotBlank()) append(model.introduction).append("\n\n")
            model.sections.forEachIndexed { index, section ->
                append("## ").append(index + 1).append(". ").append(section.title).append("\n\n")
                if (section.conceptTag.isNotBlank()) append("**المفهوم:** ").append(section.conceptTag).append("\n\n")
                append(section.explanation).append("\n\n")
                if (section.visualDescription.isNotBlank()) append("**وسيلة التوضيح (${section.visualType}):** ").append(section.visualDescription).append("\n\n")
                if (section.workedExample.isNotBlank()) append("**مثال تطبيقي:**\n").append(section.workedExample).append("\n\n")
                if (section.checkpointQuestion.isNotBlank()) append("**نقطة تحقق:** ").append(section.checkpointQuestion).append("\n\n")
            }
            if (model.keyPoints.isNotEmpty()) {
                append("## أهم نقاط المذاكرة\n\n")
                model.keyPoints.forEach { append("- ").append(it).append("\n") }
                append("\n")
            }
            if (model.summary.isNotBlank()) append("## ملخص الدرس\n\n").append(model.summary).append("\n\n")
            if (model.bookQuestionIds.isNotEmpty()) append("**أسئلة الكتاب المرتبطة:** ").append(model.bookQuestionIds.size).append(" سؤالاً من بنك الأسئلة.\n\n")
            model.lessonPassQuizProposal?.let { proposal ->
                append("## اقتراح أسئلة اختبار اجتياز الدرس\n\n")
                append("**أسئلة قائمة مؤهلة حالياً يقترحها الذكاء الاصطناعي:** ")
                    .append(proposal.recommendedQuestionRefs.size).append("\n\n")
                append("**أسئلة تحتاج مراجعة قبل إمكان استخدامها:** ")
                    .append(proposal.pendingReviewRefs.size).append("\n\n")
                if (proposal.selectionRationale.isNotBlank()) {
                    append("**مبررات الترشيح:** ").append(proposal.selectionRationale).append("\n\n")
                }
                if (proposal.coverageNotes.isNotEmpty()) {
                    append("**ملاحظات التغطية:**\n")
                    proposal.coverageNotes.forEach { append("- ").append(it).append("\n") }
                }
                append("\nتنبيه: هذا اقتراح فقط؛ لا يضيف الأسئلة إلى اختبار الاجتياز ولا يعتمدها.")
            }
        }.trim()
    }

    private fun string(obj: JsonObject, key: String): String =
        (obj[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull.orEmpty()

    private fun stringList(element: kotlinx.serialization.json.JsonElement?): List<String>? {
        val array = element as? JsonArray ?: return null
        return array.map { item ->
            val primitive = item as? JsonPrimitive ?: return null
            if (!primitive.isString) return null
            primitive.content
        }
    }
}