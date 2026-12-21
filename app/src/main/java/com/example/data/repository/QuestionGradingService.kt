package com.example.data.repository

import com.example.data.ai.AiExecutionRequest
import com.example.data.ai.PromptPrivacySanitizer
import com.example.data.local.ConceptEntity
import com.example.data.local.EduMiniDao
import com.example.data.local.QuestionAttemptEntity
import com.example.data.local.QuestionConceptEntity
import com.example.data.local.QuestionResponseEntity
import com.example.data.local.LessonProgressEntity
import com.example.model.ProviderConfig
import com.example.model.ProviderType
import com.example.model.QuestionItem
import com.example.model.QuestionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import java.time.Instant
import java.util.UUID

data class ResponseRecordingSummary(
    val pendingReviewCount: Int,
    val awardedPoints: Double,
    val maxPoints: Double,
    val fullyCorrectCount: Int
)

class QuestionGradingService(
    private val dao: EduMiniDao,
    private val json: Json = Json { ignoreUnknownKeys = true },
    private val lessonPassPercentProvider: () -> Int = { EduMiniRepository.LESSON_QUIZ_PASS_PERCENT },
    private val executeAiTask: suspend (workspaceId: String, lessonKey: String, request: AiExecutionRequest) -> com.example.model.GeneratedResult
) {
    fun observeConceptEvidence(workspaceId: String, userId: String): Flow<CanonicalConceptMasteryEvidence> {
        if (workspaceId.isBlank() || userId.isBlank()) return flowOf(
            CanonicalConceptMasteryEvidence(emptyList(), emptyList(), emptyList(), emptyMap())
        )
        return combine(
            dao.observeQuestionResponsesForUser(workspaceId, userId),
            dao.observeConcepts(workspaceId),
            dao.observeQuestionConceptMappingsForWorkspace(workspaceId)
        ) { responses, concepts, mappings ->
            val snapshots = responses.associate { response ->
                response.id to runCatching {
                    json.decodeFromString<List<String>>(response.conceptIdsSnapshotJson)
                }.getOrDefault(emptyList())
            }
            CanonicalConceptMasteryEvidence(responses, concepts, mappings, snapshots)
        }
    }

    fun observeUserResponses(workspaceId: String, userId: String): Flow<List<QuestionResponseEntity>> {
        if (workspaceId.isBlank() || userId.isBlank()) return flowOf(emptyList())
        return dao.observeQuestionResponsesForUser(workspaceId, userId)
    }

    fun observePublishedFeedback(workspaceId: String, userId: String): Flow<List<StudentQuestionFeedbackRecord>> {
        if (workspaceId.isBlank() || userId.isBlank()) return flowOf(emptyList())
        return combine(
            dao.observeFinalQuestionResponsesForUser(workspaceId, userId),
            dao.observeQuestionsForWorkspace(workspaceId)
        ) { responses, questions ->
            val byId = questions.associateBy { it.id }
            responses.mapNotNull { response ->
                val question = byId[response.questionId] ?: return@mapNotNull null
                val points = response.awardedPoints ?: return@mapNotNull null
                StudentQuestionFeedbackRecord(
                    attemptGroupId = response.attemptGroupId,
                    questionId = response.questionId,
                    questionPrompt = question.prompt,
                    learnerResponse = response.responseText,
                    awardedPoints = points,
                    maxPoints = response.maxPoints,
                    feedback = response.feedback,
                    gradingMode = ResponseGradingMode.entries.firstOrNull { it.id == response.gradingMode }
                        ?: ResponseGradingMode.MANUAL,
                    gradedAt = response.gradedAt,
                    submittedAt = response.submittedAt,
                    sourceMode = response.sourceMode
                )
            }
        }
    }

    fun observePendingResponses(workspaceId: String): Flow<List<QuestionResponseReviewRecord>> {
        if (workspaceId.isBlank()) return flowOf(emptyList())
        return combine(dao.observePendingQuestionResponses(workspaceId), dao.observeQuestionsForWorkspace(workspaceId)) { responses, questions ->
            val byId = questions.associateBy { it.id }
            responses.mapNotNull { response ->
                val question = byId[response.questionId] ?: return@mapNotNull null
                val qType = QuestionType.fromId(question.type)
                val hasCustomRubric = QuestionGradingEngine.parseCustomRubric(
                    rubricJson = question.rubricJson,
                    maxPoints = response.maxPoints,
                    json = json
                ).isNotEmpty()
                QuestionResponseReviewRecord(
                    responseId = response.id, userId = response.userId, questionId = response.questionId,
                    questionPrompt = question.prompt, questionType = qType,
                    approvedAnswerKey = question.correctAnswer, approvedRationale = question.rationale,
                    learnerResponse = response.responseText, conceptTag = response.conceptTagSnapshot,
                    maxPoints = response.maxPoints, gradingStatus = ResponseGradingStatus.fromId(response.gradingStatus),
                    aiSuggestedPoints = response.aiSuggestedPoints, aiRequiresManualReview = response.aiRequiresManualReview,
                    aiSuggestionJson = response.aiSuggestionJson,
                    aiSuggestedRationale = runCatching { json.parseToJsonElement(response.aiSuggestionJson).jsonObject["rationale"]?.jsonPrimitive?.content.orEmpty() }.getOrDefault(""),
                    aiSuggestedFeedback = runCatching { json.parseToJsonElement(response.aiSuggestionJson).jsonObject["feedback"]?.jsonPrimitive?.content.orEmpty() }.getOrDefault(""),
                    aiSuggestionConfidence = runCatching { json.parseToJsonElement(response.aiSuggestionJson).jsonObject["confidence"]?.jsonPrimitive?.doubleOrNull }.getOrNull(),
                    aiCriteria = runCatching { AiGradeSuggestion.parse(response.aiSuggestionJson, response.maxPoints).criteria }.getOrDefault(emptyList()),
                    awardedPoints = response.awardedPoints, feedback = response.feedback, submittedAt = response.submittedAt,
                    rubricCriteria = QuestionGradingEngine.resolveRubric(
                        rubricJson = question.rubricJson,
                        type = qType,
                        maxPoints = response.maxPoints,
                        json = json
                    ),
                    hasCustomRubric = hasCustomRubric
                )
            }
        }
    }

    suspend fun createConceptDraft(
        workspaceId: String, conceptKey: String, title: String, description: String,
        sourceEvidence: String, createdBy: String
    ): String {
        require(workspaceId.isNotBlank() && conceptKey.isNotBlank() && title.isNotBlank())
        require(sourceEvidence.isNotBlank()) { "يجب إرفاق دليل من نص الدرس قبل إنشاء المفهوم." }
        require(createdBy.isNotBlank())
        val key = conceptKey.trim().lowercase()
        val id = "concept-" + workspaceId + "-" + key
        require(dao.getConcept(id) == null) { "يوجد مفهوم بهذا المفتاح بالفعل؛ استخدم المفهوم الموجود بدلاً من استبداله." }
        dao.upsertConcept(ConceptEntity(
            id = id, workspaceId = workspaceId, conceptKey = key, title = title.trim(),
            description = description.trim(), sourceEvidence = sourceEvidence.trim(),
            reviewStatus = "DRAFT", createdAt = Instant.now().toString()
        ))
        return id
    }

    suspend fun approveConcept(conceptId: String, teacherId: String) {
        require(teacherId.isNotBlank())
        val concept = dao.getConcept(conceptId) ?: error("المفهوم غير موجود.")
        require(concept.sourceEvidence.isNotBlank()) { "لا يمكن اعتماد مفهوم دون دليل مصدر." }
        check(dao.approveConcept(conceptId, Instant.now().toString(), teacherId) == 1) {
            "المفهوم معتمد مسبقاً أو تعذر تحديثه."
        }
    }

    suspend fun updateConcept(
        conceptId: String,
        title: String,
        description: String,
        sourceEvidence: String
    ) {
        require(conceptId.isNotBlank() && title.isNotBlank()) { "يجب إدخال عنوان المفهوم." }
        require(sourceEvidence.isNotBlank()) { "يجب إرفاق دليل من نص الدرس للمفهوم." }
        dao.getConcept(conceptId) ?: error("المفهوم غير موجود.")
        check(
            dao.updateConceptDetails(
                conceptId = conceptId,
                title = title.trim(),
                description = description.trim(),
                sourceEvidence = sourceEvidence.trim()
            ) == 1
        ) {
            "تعذر تحديث بيانات المفهوم."
        }
    }

    suspend fun deleteConcept(conceptId: String) {
        if (conceptId.isBlank()) return
        dao.deleteConceptGraph(conceptId)
    }

    suspend fun mapQuestionToApprovedConcepts(workspaceId: String, questionId: String, conceptIds: List<String>, teacherId: String) {
        require(workspaceId.isNotBlank() && questionId.isNotBlank() && teacherId.isNotBlank() && conceptIds.isNotEmpty())
        val question = dao.getQuestionById(questionId) ?: error("السؤال غير موجود.")
        require(question.workspaceId == workspaceId && question.reviewed) {
            "لا يمكن ربط مفهوم إلا بسؤال معتمد من مساحة العمل الحالية."
        }
        val ids = conceptIds.distinct()
        val concepts = ids.map { dao.getConcept(it) ?: error("أحد المفاهيم المحددة غير موجود.") }
        require(concepts.all { it.workspaceId == workspaceId && it.reviewStatus == "APPROVED" }) {
            "لا يمكن ربط السؤال إلا بمفاهيم معتمدة من مساحة العمل نفسها."
        }
        val now = Instant.now().toString()
        dao.insertQuestionConceptMappings(ids.map { id -> QuestionConceptEntity(workspaceId, questionId, id, now, teacherId) })
    }

    suspend fun syncApprovedConceptQuestionMappings(
        workspaceId: String,
        conceptId: String,
        questionIds: List<String>,
        teacherId: String
    ) {
        require(workspaceId.isNotBlank() && conceptId.isNotBlank() && teacherId.isNotBlank())
        val concept = dao.getConcept(conceptId) ?: error("المفهوم غير موجود.")
        require(concept.workspaceId == workspaceId && concept.reviewStatus == "APPROVED") {
            "لا يمكن ربط الأسئلة إلا بمفهوم معتمد من مساحة العمل نفسها."
        }
        val uniqueQuestionIds = questionIds.distinct()
        uniqueQuestionIds.forEach { qId ->
            val question = dao.getQuestionById(qId) ?: error("أحد الأسئلة المحددة غير موجود.")
            require(question.workspaceId == workspaceId && question.reviewed) {
                "لا يمكن ربط المفهوم إلا بأسئلة معتمدة من مساحة العمل الحالية."
            }
        }
        val now = Instant.now().toString()
        dao.replaceMappingsForConcept(
            conceptId = conceptId,
            mappings = uniqueQuestionIds.map { qId ->
                QuestionConceptEntity(
                    workspaceId = workspaceId,
                    questionId = qId,
                    conceptId = conceptId,
                    approvedAt = now,
                    approvedBy = teacherId
                )
            }
        )
    }

    suspend fun recordResponses(
        workspaceId: String, userId: String, questions: List<QuestionItem>, answers: Map<String, String>,
        sourceMode: String, attemptGroupId: String = "qrg-" + UUID.randomUUID().toString(),
        assessmentAttemptId: String? = null
    ): ResponseRecordingSummary {
        require(workspaceId.isNotBlank() && userId.isNotBlank() && attemptGroupId.isNotBlank())
        require(questions.map { it.id }.distinct().size == questions.size) { "تحتوي المحاولة على سؤال مكرر." }
        require(questions.all { it.workspaceId == workspaceId && it.reviewed }) {
            "تحتوي المحاولة على سؤال غير معتمد أو من مساحة عمل أخرى."
        }
        val now = Instant.now().toString()
        val responses = questions.map { question ->
            val answer = answers[question.id].orEmpty().trim()
            val manual = QuestionGradingEngine.requiresTeacherReview(question.type)
            val correct = !manual && QuestionBankEngine.isAnswerCorrect(question, answer)
            val conceptIds = dao.getApprovedConceptIdsForQuestion(question.id)
            QuestionResponseEntity(
                id = "qr-" + attemptGroupId + "-" + question.id,
                workspaceId = workspaceId, userId = userId, questionId = question.id,
                attemptGroupId = attemptGroupId, assessmentAttemptId = assessmentAttemptId,
                sourceMode = sourceMode, responseText = answer,
                conceptIdsSnapshotJson = json.encodeToString(conceptIds),
                conceptTagSnapshot = question.conceptTag.ifBlank { question.lessonTitle },
                maxPoints = 1.0,
                gradingStatus = if (manual) ResponseGradingStatus.PENDING_REVIEW.id else ResponseGradingStatus.GRADED_AUTO.id,
                gradingMode = if (manual) ResponseGradingMode.MANUAL.id else ResponseGradingMode.AUTOMATIC.id,
                awardedPoints = if (manual) null else if (correct) 1.0 else 0.0,
                submittedAt = now, updatedAt = now
            )
        }
        val autoAttempts = responses.filter { it.gradingStatus == ResponseGradingStatus.GRADED_AUTO.id }.map { response ->
            QuestionAttemptEntity(
                id = "qa-" + response.id, workspaceId = response.workspaceId, userId = response.userId,
                questionId = response.questionId, conceptTag = response.conceptTagSnapshot,
                selectedAnswer = response.responseText,
                isCorrect = (response.awardedPoints ?: 0.0) >= response.maxPoints,
                sourceMode = response.sourceMode, answeredAt = now
            )
        }
        dao.insertQuestionResponsesAndAttempts(responses, autoAttempts)
        return ResponseRecordingSummary(
            pendingReviewCount = responses.count { it.gradingStatus == ResponseGradingStatus.PENDING_REVIEW.id },
            awardedPoints = responses.sumOf { it.awardedPoints ?: 0.0 },
            maxPoints = responses.sumOf { it.maxPoints },
            fullyCorrectCount = responses.count { (it.awardedPoints ?: 0.0) >= it.maxPoints }
        )
    }

    suspend fun requestAiSuggestion(
        responseId: String, providers: List<ProviderConfig>, selectedProvider: ProviderType,
        modelId: String, profileId: String, knownPersonNames: Collection<String> = emptyList()
    ): AiGradeSuggestion {
        val response = dao.getQuestionResponse(responseId) ?: error("الإجابة المطلوب تصحيحها غير موجودة.")
        require(response.gradingStatus == ResponseGradingStatus.PENDING_REVIEW.id) { "هذه الإجابة لا تحتاج إلى اقتراح تصحيح جديد." }
        val profile = providers.firstOrNull { it.id == profileId && it.provider == selectedProvider && it.enabled }
            ?: error("مفتاح AI المحدد غير متاح أو غير مفعّل.")
        require(modelId.isNotBlank())
        val question = dao.getQuestionById(response.questionId) ?: error("السؤال الأصلي غير موجود.")
        require(question.reviewed) { "لا يمكن طلب تصحيح AI لسؤال لم يعتمد المعلم إجابته النموذجية." }
        val qType = QuestionType.fromId(question.type)
        val hasCustomRubric = QuestionGradingEngine.parseCustomRubric(
            rubricJson = question.rubricJson,
            maxPoints = response.maxPoints,
            json = json
        ).isNotEmpty()
        require(QuestionGradingEngine.supportsAiGradingSuggestion(qType, hasCustomRubric)) {
            if (qType == QuestionType.SHORT_ANSWER) {
                "لتفعيل التصحيح بمساعدة AI لسؤال الإجابة القصيرة، أضف سلم تقدير (Rubric) معتمداً أولاً من بنك الأسئلة."
            } else {
                "التصحيح بمساعدة AI متاح حالياً لأسئلة التحليل النصي أو أسئلة الإجابة القصيرة المزوّدة بسلم تقدير معتمد."
            }
        }
        val conceptEvidence = runCatching {
            json.decodeFromString<List<String>>(response.conceptIdsSnapshotJson).mapNotNull { dao.getConcept(it) }
                .filter { it.reviewStatus == "APPROVED" }
                .joinToString("\n") { "- " + it.title + ": " + it.description + ". الدليل: " + it.sourceEvidence }
        }.getOrDefault("")
        val activeRubric = QuestionGradingEngine.resolveRubric(
            rubricJson = question.rubricJson,
            type = qType,
            maxPoints = response.maxPoints,
            json = json
        )
        val rubric = QuestionGradingEngine.formatRubricForPrompt(activeRubric)
        val sanitizedQuestion = PromptPrivacySanitizer.sanitize(question.prompt, knownPersonNames)
        val sanitizedLearnerResponse = PromptPrivacySanitizer.sanitize(response.responseText, knownPersonNames)
        val sanitizedAnswerKey = PromptPrivacySanitizer.sanitize(question.correctAnswer, knownPersonNames)
        val sanitizedRationale = PromptPrivacySanitizer.sanitize(question.rationale, knownPersonNames)
        val sanitizedConceptEvidence = PromptPrivacySanitizer.sanitize(conceptEvidence, knownPersonNames)
        val sanitizedRubric = PromptPrivacySanitizer.sanitize(rubric, knownPersonNames)
        val input = mapOf(
            "question" to sanitizedQuestion, "questionType" to question.type,
            "learnerResponse" to sanitizedLearnerResponse, "approvedAnswerKey" to sanitizedAnswerKey,
            "approvedRationale" to sanitizedRationale, "approvedConceptEvidence" to sanitizedConceptEvidence,
            "rubric" to sanitizedRubric, "maxPoints" to response.maxPoints.toString()
        )
        val prompt = listOf(
            "أنت مساعد تصحيح تربوي للمعلم. قيّم الإجابة وفق السؤال ومفتاح الإجابة والتعليل ودليل المفهوم ومعايير التصحيح المرفقة فقط.",
            "لا تفترض معلومات غير موجودة. امنح درجات جزئية عند وجود فهم صحيح جزئياً ولا تعاقب اختلاف الصياغة إذا كان المعنى صحيحاً.",
            "إذا كانت الإجابة ملتبسة أو غير مدعومة بالمصدر أو لا تستطيع تحديد الدرجة بثقة، اجعل needsManualReview=true واختر ثقة منخفضة.",
            "لا تعتمد الدرجة النهائية؛ هذا اقتراح للمعلم فقط.",
            "أعد JSON فقط بالحقول: suggestedPoints, maxPoints, confidence (0..1), needsManualReview, rationale, feedback, criteria[{id,title,awardedPoints,maxPoints,rationale}].",
            "يجب أن يساوي مجموع درجات المعايير " + response.maxPoints + " وأن يساوي مجموع awardedPoints الدرجة المقترحة.",
            "بيانات المهمة:", json.encodeToString(input)
        ).joinToString("\n")
        val schema = """{"type":"OBJECT","properties":{"suggestedPoints":{"type":"NUMBER"},"maxPoints":{"type":"NUMBER"},"confidence":{"type":"NUMBER"},"needsManualReview":{"type":"BOOLEAN"},"rationale":{"type":"STRING"},"feedback":{"type":"STRING"},"criteria":{"type":"ARRAY","items":{"type":"OBJECT","properties":{"id":{"type":"STRING"},"title":{"type":"STRING"},"awardedPoints":{"type":"NUMBER"},"maxPoints":{"type":"NUMBER"},"rationale":{"type":"STRING"}},"required":["id","title","awardedPoints","maxPoints","rationale"]}}},"required":["suggestedPoints","maxPoints","confidence","needsManualReview","rationale","feedback","criteria"]}"""
        val result = executeAiTask(
            response.workspaceId, question.lessonKey,
            AiExecutionRequest(
                prompt = prompt, providers = providers, selectedProvider = selectedProvider,
                requestedModelId = modelId, requestedProfileId = profile.id,
                responseSchemaJson = schema, responseFormat = "json",
                templateId = "teacher_question_grading", templateVersion = 1,
                requestFingerprint = "grade|" + response.id + "|" + response.updatedAt,
                knownPersonNames = knownPersonNames
            )
        )
        val parsed = try {
            AiGradeSuggestion.parse(result.text, response.maxPoints)
        } catch (error: Exception) {
            throw QuestionGradingOutputException(error.message ?: "صيغة استجابة التصحيح غير صالحة.")
        }
        val expectedRubric = activeRubric.associate { it.id to it.maxPoints }
        val actualRubric = parsed.criteria.associate { it.criterionId to it.maxPoints }
        if (actualRubric.keys != expectedRubric.keys || expectedRubric.any { (id, points) ->
                kotlin.math.abs((actualRubric[id] ?: -1.0) - points) > 0.005
            }
        ) {
            throw QuestionGradingOutputException("معايير التقييم التي أعادها AI لا تطابق سلم التصحيح المعتمد.")
        }
        check(dao.saveAiGradeSuggestion(
            responseId = response.id, suggestionJson = result.text,
            suggestedPoints = parsed.suggestedPoints, requiresManualReview = parsed.shouldAbstain,
            provider = result.providerLabel,
            model = result.model, templateVersion = 1, updatedAt = Instant.now().toString()
        ) == 1) { "تغيرت حالة الإجابة أثناء طلب اقتراح AI؛ أعد تحميلها." }
        return parsed.copy(provider = result.providerLabel, model = result.model)
    }

    suspend fun rejectAiSuggestion(responseId: String) {
        val response = dao.getQuestionResponse(responseId) ?: error("الإجابة غير موجودة.")
        check(response.gradingStatus == ResponseGradingStatus.AI_SUGGESTED.id) {
            "لا يوجد اقتراح AI قابل للرفض لهذه الإجابة."
        }
        check(dao.rejectAiGradeSuggestion(responseId, Instant.now().toString()) == 1) {
            "تغيرت حالة الإجابة؛ أعد تحميل قائمة المراجعة."
        }
    }

    suspend fun finalizeGrade(
        responseId: String, awardedPoints: Double, feedback: String, teacherId: String,
        overrideReason: String = "", acceptAiSuggestion: Boolean = false
    ) {
        val response = dao.getQuestionResponse(responseId) ?: error("الإجابة غير موجودة.")
        val mode = if (acceptAiSuggestion) ResponseGradingMode.AI_ASSISTED else ResponseGradingMode.MANUAL
        val decision = FinalGradeDecision(
            awardedPoints, response.maxPoints, feedback, mode, teacherId, overrideReason,
            response.aiSuggestedPoints
        )
        QuestionGradingEngine.validateFinalGrade(decision)
        if (acceptAiSuggestion) {
            require(response.aiSuggestedPoints != null && !response.aiRequiresManualReview) {
                "اقتراح AI يحتاج مراجعة بشرية ولا يمكن اعتماده مباشرة."
            }
        }
        val status = if (acceptAiSuggestion) ResponseGradingStatus.GRADED_AI_APPROVED else ResponseGradingStatus.GRADED_MANUAL
        val now = Instant.now().toString()
        check(dao.finalizeQuestionResponseAndAttempt(
            responseId = response.id, status = status.id, gradingMode = mode.id,
            awardedPoints = awardedPoints, feedback = feedback.trim(), gradedBy = teacherId,
            gradedAt = now, overrideReason = overrideReason.trim(),
            attempt = QuestionAttemptEntity(
                id = "qa-" + response.id, workspaceId = response.workspaceId, userId = response.userId,
                questionId = response.questionId, conceptTag = response.conceptTagSnapshot,
                selectedAnswer = response.responseText, isCorrect = awardedPoints >= response.maxPoints,
                sourceMode = response.sourceMode, answeredAt = now
            )
        ) == 1) { "تم اعتماد الإجابة مسبقاً أو تغيرت حالتها." }
        response.assessmentAttemptId?.let { recalculateAssessmentAttempt(it) }
        recalculateLessonQuizGroup(response.attemptGroupId)
    }

    private suspend fun recalculateLessonQuizGroup(attemptGroupId: String) {
        val responses = dao.getQuestionResponsesForAttempt(attemptGroupId)
        if (responses.isEmpty() || responses.any { it.sourceMode != "lesson_quiz" }) return
        val pending = responses.count { it.gradingStatus in setOf(
            ResponseGradingStatus.PENDING_REVIEW.id, ResponseGradingStatus.AI_SUGGESTED.id,
            ResponseGradingStatus.RETURNED_FOR_REVIEW.id
        ) }
        if (pending > 0) return
        val maximum = responses.sumOf { it.maxPoints }
        if (maximum <= 0.0) return
        val score = QuestionGradingEngine.scorePercent(responses.sumOf { it.awardedPoints ?: 0.0 }, maximum)
        val passPercent = lessonPassPercentProvider().coerceIn(
            EduMiniRepository.MIN_LESSON_QUIZ_PASS_PERCENT,
            EduMiniRepository.MAX_LESSON_QUIZ_PASS_PERCENT
        )
        if (score < passPercent) return
        val question = dao.getQuestionById(responses.first().questionId) ?: return
        val existing = dao.observeProgressForWorkspace(responses.first().workspaceId, responses.first().userId)
            .first()
            .firstOrNull {
                it.bookKey == question.bookKey && it.unitKey == question.unitKey && it.lessonKey == question.lessonKey
            }
        if (existing?.completed == true) return
        val bonusPoints = responses.count { (it.awardedPoints ?: 0.0) >= it.maxPoints } * 5
        val existingPoints = existing?.pointsEarned?.coerceAtLeast(0) ?: 0
        dao.upsertLessonProgress(
            LessonProgressEntity(
                workspaceId = responses.first().workspaceId,
                bookKey = question.bookKey,
                unitKey = question.unitKey,
                lessonKey = question.lessonKey,
                completed = true,
                pointsEarned = existingPoints + EduMiniRepository.POINTS_LESSON_COMPLETED + bonusPoints,
                completedAt = Instant.now().toString(),
                userId = responses.first().userId
            )
        )
    }

    private suspend fun recalculateAssessmentAttempt(attemptId: String) {
        val attempt = dao.getAssessmentAttempt(attemptId) ?: return
        val responses = dao.getResponsesForAssessmentAttempt(attemptId)
        val pending = responses.count { it.gradingStatus in setOf(
            ResponseGradingStatus.PENDING_REVIEW.id, ResponseGradingStatus.AI_SUGGESTED.id,
            ResponseGradingStatus.RETURNED_FOR_REVIEW.id
        ) }
        val awarded = responses.sumOf { it.awardedPoints ?: 0.0 }
        val maximum = responses.sumOf { it.maxPoints }
        val percent = if (maximum <= 0.0) 0 else QuestionGradingEngine.scorePercent(awarded, maximum)
        val fullyCorrect = responses.count { (it.awardedPoints ?: 0.0) >= it.maxPoints }
        val finalized = pending == 0 && responses.size == attempt.totalQuestions
        val passed = finalized && percent >= attempt.passScorePercent
        val teacherGradedCorrect = responses.count {
            it.gradingStatus in setOf(
                ResponseGradingStatus.GRADED_MANUAL.id,
                ResponseGradingStatus.GRADED_AI_APPROVED.id
            ) && (it.awardedPoints ?: 0.0) >= it.maxPoints
        }
        // pendingEarnedXp contains objective-question XP only; add analytical XP and the final outcome bonus once.
        val finalXp = if (finalized) {
            attempt.pendingEarnedXp + teacherGradedCorrect * 10 + if (passed) 15 else 5
        } else 0
        dao.updateAssessmentAttemptGrading(
            attemptId = attemptId, correctCount = fullyCorrect, scorePercent = percent,
            passed = passed, finalEarnedXp = finalXp,
            gradingStatus = if (finalized) "FINALIZED" else "PENDING_REVIEW",
            pendingReviewCount = pending
        )
    }
}
