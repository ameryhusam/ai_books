package com.example.data.repository

import com.example.data.local.ConceptEntity
import com.example.model.LessonConceptOption
import com.example.model.LessonRef
import com.example.model.QuestionConceptCoverageReport
import com.example.model.QuestionConceptLinkDiagnostic
import com.example.model.QuestionConceptResolutionStatus
import com.example.model.QuestionItem

/**
 * Pure domain helpers for concept-first question authoring:
 * - Builds strict lesson-scoped concept lists for question generation prompts.
 * - Resolves returned `conceptId` / exact approved titles ONLY against the active lesson's approved concepts.
 * - Computes coverage and heavy-concentration diagnostics without discarding any generated question.
 */
object ConceptQuestionGroundingEngine {

    fun ConceptEntity.toOption(): LessonConceptOption = LessonConceptOption(
        id = id,
        conceptKey = conceptKey,
        title = title,
        description = description,
        reviewStatus = reviewStatus
    )

    fun extractDraftConceptOptions(
        rawConceptJson: String
    ): List<LessonConceptOption> {
        if (rawConceptJson.isBlank()) return emptyList()
        val parsed = runCatching { LearningMapParser.parseConcepts(rawConceptJson) }.getOrDefault(emptyList())
        return parsed.map { item ->
            val key = LearningMapParser.normalizeKey(item.key)
            LessonConceptOption(
                id = "",
                conceptKey = key,
                title = item.title.trim(),
                description = item.description.trim(),
                reviewStatus = "DRAFT"
            )
        }
    }

    fun buildGroundingContext(
        approvedConcepts: List<LessonConceptOption>,
        draftConcepts: List<LessonConceptOption> = emptyList(),
        allowExperimentalDrafts: Boolean = false
    ): String = buildString {
        if (approvedConcepts.isNotEmpty()) {
            append("المفاهيم المعتمدة الخاصة بهذا الدرس (استخدم الحقل `conceptId` من القائمة أدناه حرفياً، وضع عنوان المفهوم في `conceptTag`، ووزّع الأسئلة لتغطية المفاهيم المعتمدة بدون تكرار مفرط):\n")
            approvedConcepts.forEach { concept ->
                append("- conceptId=\"").append(concept.id).append("\"")
                append(" | conceptKey=\"").append(concept.conceptKey).append("\"")
                append(" | conceptTag=\"").append(concept.title).append("\"")
                if (concept.description.isNotBlank()) {
                    append(" | description=\"").append(concept.description.take(140)).append("\"")
                }
                append('\n')
            }
            append("تنبيه مهم: لا تخترع `conceptId` من خارج القائمة أعلاه.\n")
        } else if (allowExperimentalDrafts && draftConcepts.isNotEmpty()) {
            append("تنبيه: لا توجد مفاهيم معتمدة لهذا الدرس بعد. فعّل المعلم خيار الاسترشاد التجريبي بمسودات المفاهيم التالية للدرس فقط (ليست معتمدة نهائياً؛ اترك `conceptId` فارغاً \"\" واستخدم الاسم في `conceptTag`):\n")
            draftConcepts.forEach { concept ->
                append("- [مسودة غير معتمدة] conceptKey=\"").append(concept.conceptKey).append("\"")
                append(" | conceptTag=\"").append(concept.title).append("\"")
                if (concept.description.isNotBlank()) {
                    append(" | description=\"").append(concept.description.take(140)).append("\"")
                }
                append('\n')
            }
        } else {
            append("ملاحظة: لا توجد مفاهيم معتمدة لهذا الدرس بعد. اترك `conceptId` فارغاً \"\"، واكتب اسماً علمياً موجزاً للمفهوم المستند إلى الدرس داخل `conceptTag`.\n")
        }
    }.trim()

    fun resolveApprovedConcept(
        rawConceptId: String,
        rawConceptTag: String,
        approvedConcepts: List<LessonConceptOption>
    ): LessonConceptOption? {
        if (approvedConcepts.isEmpty()) return null
        val trimmedId = rawConceptId.trim()
        if (trimmedId.isNotBlank()) {
            return approvedConcepts.firstOrNull {
                it.id == trimmedId || it.conceptKey.equals(trimmedId, ignoreCase = true)
            }
        }
        val normalizedTag = normalizeText(rawConceptTag)
        if (normalizedTag.isBlank()) return null
        val titleMatches = approvedConcepts.filter {
            normalizeText(it.title) == normalizedTag || normalizeText(it.conceptKey) == normalizedTag
        }
        return titleMatches.singleOrNull()
    }

    fun analyzeQuestions(
        questions: List<QuestionItem>,
        approvedConcepts: List<LessonConceptOption>,
        usedExperimentalDraftConcepts: Boolean = false
    ): QuestionConceptCoverageReport {
        if (questions.isEmpty() && approvedConcepts.isEmpty()) {
            return QuestionConceptCoverageReport(usedExperimentalDraftConcepts = usedExperimentalDraftConcepts)
        }
        val countsById = linkedMapOf<String, Int>()
        approvedConcepts.forEach { countsById[it.id] = 0 }

        var linkedCount = 0
        var unresolvedCount = 0
        var unspecifiedCount = 0

        val diagnostics = questions.mapIndexed { index, question ->
            val rawId = question.linkedConceptId.trim()
            val rawTag = question.conceptTag.trim()
            val resolved = resolveApprovedConcept(rawId, rawTag, approvedConcepts)
            val status = when {
                resolved != null -> {
                    linkedCount++
                    countsById[resolved.id] = (countsById[resolved.id] ?: 0) + 1
                    QuestionConceptResolutionStatus.LINKED
                }
                rawId.isNotBlank() -> {
                    unresolvedCount++
                    QuestionConceptResolutionStatus.UNRESOLVED
                }
                else -> {
                    unspecifiedCount++
                    QuestionConceptResolutionStatus.UNSPECIFIED
                }
            }
            val note = when (status) {
                QuestionConceptResolutionStatus.LINKED ->
                    if (rawId.isNotBlank()) "مرتبط بمعرّف المفهوم المعتمد"
                    else "طوبق مع المفهوم المعتمد بالاسم الحرفي"
                QuestionConceptResolutionStatus.UNRESOLVED ->
                    "معرّف المفهوم «$rawId» لا ينتمي إلى مفاهيم هذا الدرس المعتمدة؛ تم الاحتفاظ بالسؤال للمراجعة والربط اليدوي."
                QuestionConceptResolutionStatus.UNSPECIFIED ->
                    if (approvedConcepts.isNotEmpty()) {
                        "السؤال بدون معرّف مفهوم معتمد؛ تم الاحتفاظ بالسؤال ويمكن ربطه من بنك الأسئلة."
                    } else {
                        "لا توجد مفاهيم معتمدة للدرس بعد؛ اعتمد مفاهيم الدرس لترقية الربط الرسمي."
                    }
            }
            QuestionConceptLinkDiagnostic(
                questionIndex = index + 1,
                promptPreview = question.prompt.take(72),
                rawConceptId = rawId,
                rawConceptTag = rawTag,
                resolvedConceptId = resolved?.id,
                resolvedConceptTitle = resolved?.title,
                status = status,
                note = note
            )
        }

        val covered = approvedConcepts.filter { (countsById[it.id] ?: 0) > 0 }
        val uncovered = approvedConcepts.filter { (countsById[it.id] ?: 0) == 0 }
        val heavy = approvedConcepts.mapNotNull { concept ->
            val count = countsById[concept.id] ?: 0
            val isHeavy = count >= 3 || (count >= 2 && uncovered.isNotEmpty())
            if (isHeavy) concept to count else null
        }

        return QuestionConceptCoverageReport(
            totalQuestions = questions.size,
            linkedQuestionsCount = linkedCount,
            unresolvedLinksCount = unresolvedCount,
            unspecifiedConceptCount = unspecifiedCount,
            approvedConceptCount = approvedConcepts.size,
            coveredApprovedConcepts = covered,
            uncoveredApprovedConcepts = uncovered,
            countsByApprovedConceptId = countsById.filterValues { it > 0 },
            heavyConcepts = heavy,
            diagnostics = diagnostics,
            usedExperimentalDraftConcepts = usedExperimentalDraftConcepts
        )
    }

    fun analyzeRawDraft(
        rawDraftText: String,
        workspaceId: String,
        lesson: LessonRef,
        approvedConcepts: List<LessonConceptOption>,
        usedExperimentalDraftConcepts: Boolean = false
    ): QuestionConceptCoverageReport? {
        if (rawDraftText.isBlank()) return null
        val parsed = runCatching {
            QuestionBankEngine.parseQuestionsFromText(
                rawText = rawDraftText,
                workspaceId = workspaceId,
                lesson = lesson
            )
        }.getOrDefault(emptyList())
        if (parsed.isEmpty()) return null
        return analyzeQuestions(
            questions = parsed,
            approvedConcepts = approvedConcepts,
            usedExperimentalDraftConcepts = usedExperimentalDraftConcepts
        )
    }

    private fun normalizeText(value: String): String =
        value.trim().replace(Regex("\\s+"), " ").lowercase()
}
