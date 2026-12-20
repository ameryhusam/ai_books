package com.example.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import com.example.data.local.AssessmentAttemptEntity
import com.example.data.local.ConceptEntity
import com.example.data.local.EduMiniDatabase
import com.example.data.local.QuestionConceptEntity
import com.example.data.local.QuestionEntity
import com.example.model.GeneratedResult
import com.example.model.ProviderConfig
import com.example.model.ProviderType
import com.example.model.QuestionDifficulty
import com.example.model.QuestionItem
import com.example.model.QuestionType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class QuestionGradingServiceTest {

    @Test
    fun analyticalAnswerStaysPendingUntilTeacherGradeThenFinalizesAssessmentAndMasteryEvidence() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = database.eduMiniDao()
            val analytical = question("q-analytical", QuestionType.FIND_ERROR)
            val objective = question("q-objective", QuestionType.MCQ)
            dao.insertQuestions(listOf(analytical.toEntity(), objective.toEntity()))
            dao.insertAssessmentAttempt(
                AssessmentAttemptEntity(
                    id = "assessment-attempt-1",
                    assessmentId = "assessment-1",
                    assessmentTitle = "اختبار المفاهيم",
                    workspaceId = "ws-1",
                    correctCount = 0,
                    totalQuestions = 2,
                    scorePercent = 0,
                    passed = false,
                    durationSeconds = 90,
                    earnedXp = 0,
                    completedAt = "2026-12-02T10:00:00Z",
                    userId = "student-1",
                    gradingStatus = "PENDING_REVIEW",
                    pendingReviewCount = 1,
                    pendingEarnedXp = 10,
                    passScorePercent = 60
                )
            )
            val service = QuestionGradingService(dao) { _, _, _ ->
                error("AI must not be called in this offline manual-grading test")
            }

            val summary = service.recordResponses(
                workspaceId = "ws-1",
                userId = "student-1",
                questions = listOf(analytical, objective),
                answers = mapOf(
                    analytical.id to "الخطأ في الناتج 54 والصحيح 56",
                    objective.id to "5"
                ),
                sourceMode = "timed_assessment",
                attemptGroupId = "assessment-attempt-1",
                assessmentAttemptId = "assessment-attempt-1"
            )

            assertEquals(1, summary.pendingReviewCount)
            assertEquals(1.0, summary.awardedPoints, 0.001)
            assertEquals(2.0, summary.maxPoints, 0.001)
            val beforeGrade = dao.getQuestionResponse("qr-assessment-attempt-1-q-analytical")
            assertEquals("PENDING_REVIEW", beforeGrade?.gradingStatus)
            assertNull(beforeGrade?.awardedPoints)
            assertEquals(
                1,
                dao.observeQuestionAttemptsForWorkspaceAndUser("ws-1", "student-1").first().size
            )
            val pendingAttempt = dao.getAssessmentAttempt("assessment-attempt-1")
            assertEquals("PENDING_REVIEW", pendingAttempt?.gradingStatus)
            assertFalse(pendingAttempt?.passed ?: true)
            assertEquals(0, pendingAttempt?.earnedXp)

            service.finalizeGrade(
                responseId = "qr-assessment-attempt-1-q-analytical",
                awardedPoints = 1.0,
                feedback = "حددت الخطأ وقدمت التصحيح الصحيح.",
                teacherId = "teacher-1"
            )

            val finalResponse = dao.getQuestionResponse("qr-assessment-attempt-1-q-analytical")
            assertEquals("GRADED_MANUAL", finalResponse?.gradingStatus)
            assertEquals("MANUAL", finalResponse?.gradingMode)
            assertEquals("teacher-1", finalResponse?.gradedBy)
            assertEquals(1.0, finalResponse?.awardedPoints ?: 0.0, 0.001)
            assertEquals("حددت الخطأ وقدمت التصحيح الصحيح.", finalResponse?.feedback)

            val finalAttempt = dao.getAssessmentAttempt("assessment-attempt-1")
            assertEquals("FINALIZED", finalAttempt?.gradingStatus)
            assertEquals(0, finalAttempt?.pendingReviewCount)
            assertEquals(100, finalAttempt?.scorePercent)
            assertTrue(finalAttempt?.passed ?: false)
            assertEquals(35, finalAttempt?.earnedXp)

            val attempts = dao.observeQuestionAttemptsForWorkspaceAndUser("ws-1", "student-1").first()
            assertEquals(2, attempts.size)
            assertTrue(attempts.any { it.questionId == analytical.id && it.isCorrect })
        } finally {
            database.close()
        }
    }

    @Test
    fun aiSuggestionIsPersistedAsProposalAndOnlyTeacherApprovalFinalizesIt() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = database.eduMiniDao()
            val analytical = question("q-ai", QuestionType.CORRECT_ERROR)
            dao.insertQuestions(listOf(analytical.toEntity()))
            val provider = ProviderConfig(
                id = "provider-1",
                provider = ProviderType.GEMINI,
                label = "Gemini",
                model = "test-model",
                baseUrl = "",
                apiKey = "test-key",
                enabled = true,
                createdAt = 1L
            )
            val rawSuggestion = """
                {
                  "suggestedPoints":0.8,
                  "maxPoints":1.0,
                  "confidence":0.95,
                  "needsManualReview":false,
                  "rationale":"التصحيح صحيح لكن الشرح مختصر.",
                  "feedback":"أحسنت في التصحيح.",
                  "criteria":[
                    {"id":"provide_correction","title":"التصحيح","awardedPoints":0.7,"maxPoints":0.7,"rationale":"قدم الناتج الصحيح."},
                    {"id":"explain_reason","title":"التفسير","awardedPoints":0.1,"maxPoints":0.3,"rationale":"التفسير جزئي."}
                  ]
                }
            """.trimIndent()
            val service = QuestionGradingService(dao) { _, _, _ ->
                GeneratedResult(
                    text = rawSuggestion,
                    providerLabel = "Gemini",
                    model = "test-model",
                    createdAt = "2026-12-02T10:00:00Z"
                )
            }
            service.recordResponses(
                workspaceId = "ws-1",
                userId = "student-1",
                questions = listOf(analytical),
                answers = mapOf(analytical.id to "الناتج الصحيح 56"),
                sourceMode = "bank_quiz",
                attemptGroupId = "ai-group"
            )

            val proposal = service.requestAiSuggestion(
                responseId = "qr-ai-group-q-ai",
                providers = listOf(provider),
                selectedProvider = ProviderType.GEMINI,
                modelId = "test-model",
                profileId = "provider-1"
            )

            assertEquals(0.8, proposal.suggestedPoints, 0.001)
            assertFalse(proposal.shouldAbstain)
            val beforeTeacher = dao.getQuestionResponse("qr-ai-group-q-ai")
            assertEquals("AI_SUGGESTED", beforeTeacher?.gradingStatus)
            assertEquals(0.8, beforeTeacher?.aiSuggestedPoints ?: 0.0, 0.001)
            val retry = runCatching {
                service.requestAiSuggestion(
                    responseId = "qr-ai-group-q-ai",
                    providers = listOf(provider),
                    selectedProvider = ProviderType.GEMINI,
                    modelId = "test-model",
                    profileId = "provider-1"
                )
            }
            assertTrue(retry.isFailure)
            assertEquals("AI_SUGGESTED", dao.getQuestionResponse("qr-ai-group-q-ai")?.gradingStatus)
            assertEquals(0.8, dao.getQuestionResponse("qr-ai-group-q-ai")?.aiSuggestedPoints ?: 0.0, 0.001)
            assertEquals("Gemini", beforeTeacher?.aiProvider)
            assertEquals("test-model", beforeTeacher?.aiModel)
            assertTrue(dao.observeQuestionAttemptsForWorkspaceAndUser("ws-1", "student-1").first().isEmpty())

            service.finalizeGrade(
                responseId = "qr-ai-group-q-ai",
                awardedPoints = 0.8,
                feedback = "اعتمدت التقييم المقترح بعد مراجعة المعايير.",
                teacherId = "teacher-1",
                acceptAiSuggestion = true
            )

            val finalResponse = dao.getQuestionResponse("qr-ai-group-q-ai")
            assertEquals("GRADED_AI_APPROVED", finalResponse?.gradingStatus)
            assertEquals("AI_ASSISTED", finalResponse?.gradingMode)
            assertEquals("teacher-1", finalResponse?.gradedBy)
            assertTrue(finalResponse?.aiSuggestionJson?.contains("suggestedPoints") == true)
            assertEquals(1, dao.observeQuestionAttemptsForWorkspaceAndUser("ws-1", "student-1").first().size)
        } finally {
            database.close()
        }
    }

    @Test
    fun shortAnswerAndFillBlankStayPendingUntilManualTeacherGradeAndRejectAiSuggestion() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = database.eduMiniDao()
            val shortQ = question("q-short", QuestionType.SHORT_ANSWER)
            val fillQ = question("q-fill", QuestionType.FILL_BLANK)
            dao.insertQuestions(listOf(shortQ.toEntity(), fillQ.toEntity()))
            val provider = ProviderConfig(
                id = "provider-1",
                provider = ProviderType.GEMINI,
                label = "Gemini",
                model = "test-model",
                baseUrl = "",
                apiKey = "test-key",
                enabled = true,
                createdAt = 1L
            )
            val service = QuestionGradingService(
                dao = dao,
                lessonPassPercentProvider = { 90 }
            ) { _, _, _ ->
                error("AI grading suggestion must be blocked for SHORT_ANSWER and FILL_BLANK")
            }

            val summary = service.recordResponses(
                workspaceId = "ws-1",
                userId = "student-1",
                questions = listOf(shortQ, fillQ),
                answers = mapOf(shortQ.id to "5", fillQ.id to "5"),
                sourceMode = "lesson_quiz",
                attemptGroupId = "lg-manual-1"
            )

            assertEquals(2, summary.pendingReviewCount)
            assertEquals(0.0, summary.awardedPoints, 0.001)
            assertEquals(2, service.observePendingResponses("ws-1").first().size)

            val aiShort = runCatching {
                service.requestAiSuggestion("qr-lg-manual-1-q-short", listOf(provider), ProviderType.GEMINI, "test-model", "provider-1")
            }
            assertTrue(aiShort.isFailure)
            val aiFill = runCatching {
                service.requestAiSuggestion("qr-lg-manual-1-q-fill", listOf(provider), ProviderType.GEMINI, "test-model", "provider-1")
            }
            assertTrue(aiFill.isFailure)

            service.finalizeGrade(
                responseId = "qr-lg-manual-1-q-short",
                awardedPoints = 0.5,
                feedback = "إجابة جزئية تحتاج توضيحاً.",
                teacherId = "teacher-1"
            )
            service.finalizeGrade(
                responseId = "qr-lg-manual-1-q-fill",
                awardedPoints = 1.0,
                feedback = "إجابة صحيحة.",
                teacherId = "teacher-1"
            )

            // 1.5 / 2.0 = 75% < 90% default threshold -> lesson stays incomplete
            assertTrue(dao.observePendingQuestionResponses("ws-1").first().isEmpty())
            assertTrue(dao.observeProgressForWorkspace("ws-1", "student-1").first().none { it.completed })
        } finally {
            database.close()
        }
    }

    @Test
    fun recalculateLessonQuizGroupEnforcesConfigurablePassPercent() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = database.eduMiniDao()
            val mcq1 = question("q-m1", QuestionType.MCQ)
            val mcq2 = question("q-m2", QuestionType.MCQ)
            val mcq3 = question("q-m3", QuestionType.MCQ)
            val mcq4 = question("q-m4", QuestionType.MCQ)
            val shortQ = question("q-sa1", QuestionType.SHORT_ANSWER)
            val allQuestions = listOf(mcq1, mcq2, mcq3, mcq4, shortQ)
            dao.insertQuestions(allQuestions.map { it.toEntity() })

            var configuredThreshold = 90
            val service = QuestionGradingService(
                dao = dao,
                lessonPassPercentProvider = { configuredThreshold }
            ) { _, _, _ -> error("No AI call expected") }

            // 4 objective correct (4.0) + 1 manual finalized to 0.0 -> 80%
            service.recordResponses(
                workspaceId = "ws-1",
                userId = "student-1",
                questions = allQuestions,
                answers = mapOf(
                    mcq1.id to "5",
                    mcq2.id to "5",
                    mcq3.id to "5",
                    mcq4.id to "5",
                    shortQ.id to "إجابة ناقصة"
                ),
                sourceMode = "lesson_quiz",
                attemptGroupId = "lg-1"
            )
            service.finalizeGrade("qr-lg-1-q-sa1", 0.0, "غير مكتملة.", "teacher-1")
            assertTrue(dao.observeProgressForWorkspace("ws-1", "student-1").first().none { it.completed })

            // Lower threshold to 75% -> 80% attempt completes the lesson once teacher finalizes
            configuredThreshold = 75
            service.recordResponses(
                workspaceId = "ws-1",
                userId = "student-1",
                questions = allQuestions,
                answers = mapOf(
                    mcq1.id to "5",
                    mcq2.id to "5",
                    mcq3.id to "5",
                    mcq4.id to "5",
                    shortQ.id to "إجابة ناقصة"
                ),
                sourceMode = "lesson_quiz",
                attemptGroupId = "lg-2"
            )
            service.finalizeGrade("qr-lg-2-q-sa1", 0.0, "جيدة إجمالاً.", "teacher-1")
            val completedProgress = dao.observeProgressForWorkspace("ws-1", "student-1").first()
            assertTrue(completedProgress.any { it.lessonKey == "lesson-1" && it.completed })
        } finally {
            database.close()
        }
    }

    @Test
    fun requestAiSuggestionRedactsKnownPersonNamesFromQuestionAndResponse() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = database.eduMiniDao()
            val analytical = question("q-pii", QuestionType.CORRECT_ERROR).copy(
                prompt = "صحّح حل الطالب سارة العمري في مسألة 7 × 8 = 54"
            )
            dao.insertQuestions(listOf(analytical.toEntity()))
            val provider = ProviderConfig(
                id = "provider-1",
                provider = ProviderType.GEMINI,
                label = "Gemini",
                model = "test-model",
                baseUrl = "",
                apiKey = "test-key",
                enabled = true,
                createdAt = 1L
            )
            var capturedPrompt = ""
            val rawSuggestion = """
                {
                  "suggestedPoints":1.0,
                  "maxPoints":1.0,
                  "confidence":0.95,
                  "needsManualReview":false,
                  "rationale":"تصحيح دقيق.",
                  "feedback":"عمل ممتاز.",
                  "criteria":[
                    {"id":"provide_correction","title":"التصحيح","awardedPoints":0.7,"maxPoints":0.7,"rationale":"صحيح"},
                    {"id":"explain_reason","title":"التفسير","awardedPoints":0.3,"maxPoints":0.3,"rationale":"واضح"}
                  ]
                }
            """.trimIndent()
            val service = QuestionGradingService(dao) { _, _, request ->
                capturedPrompt = request.prompt
                GeneratedResult(
                    text = rawSuggestion,
                    providerLabel = "Gemini",
                    model = "test-model",
                    createdAt = "2026-12-13T10:00:00Z"
                )
            }
            service.recordResponses(
                workspaceId = "ws-1",
                userId = "learner-1",
                questions = listOf(analytical),
                answers = mapOf(analytical.id to "أنا سارة العمري أرى أن الصواب 56"),
                sourceMode = "bank_quiz",
                attemptGroupId = "pii-group"
            )

            service.requestAiSuggestion(
                responseId = "qr-pii-group-q-pii",
                providers = listOf(provider),
                selectedProvider = ProviderType.GEMINI,
                modelId = "test-model",
                profileId = "provider-1",
                knownPersonNames = listOf("سارة العمري")
            )

            assertFalse(capturedPrompt.contains("سارة العمري"))
            assertTrue(capturedPrompt.contains("[متعلم]"))
        } finally {
            database.close()
        }
    }

    @Test
    fun shortAnswerWithCustomRubricSupportsAiSuggestion() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = database.eduMiniDao()
            val rubricJson = """[{"id":"accuracy","title":"دقة التعريف","maxPoints":0.6,"description":"يذكر المعنى الأساسي"},{"id":"example","title":"مثال داعم","maxPoints":0.4,"description":"يقدم مثالاً صحيحاً"}]"""
            val shortWithRubric = question("q-short-rubric", QuestionType.SHORT_ANSWER)
            dao.insertQuestions(listOf(shortWithRubric.toEntity(rubricJson = rubricJson)))

            val provider = ProviderConfig(
                id = "provider-1",
                provider = ProviderType.GEMINI,
                label = "Gemini",
                model = "test-model",
                baseUrl = "",
                apiKey = "test-key",
                enabled = true,
                createdAt = 1L
            )
            val service = QuestionGradingService(
                dao = dao,
                lessonPassPercentProvider = { 80 }
            ) { _, _, _ ->
                GeneratedResult(
                    text = """{"suggestedPoints":0.8,"maxPoints":1.0,"confidence":0.9,"needsManualReview":false,"rationale":"تعريف دقيق مع مثال ناقص جزئياً.","feedback":"إجابة جيدة، وضّح المثال أكثر.","criteria":[{"id":"accuracy","title":"دقة التعريف","awardedPoints":0.6,"maxPoints":0.6,"rationale":"صحيح"},{"id":"example","title":"مثال داعم","awardedPoints":0.2,"maxPoints":0.4,"rationale":"جزئي"}]}""",
                    providerLabel = "Gemini",
                    model = "test-model",
                    createdAt = "2026-12-20T12:00:00Z"
                )
            }

            service.recordResponses(
                workspaceId = "ws-1",
                userId = "student-1",
                questions = listOf(shortWithRubric),
                answers = mapOf(shortWithRubric.id to "الطاقة هي القدرة على بذل شغل."),
                sourceMode = "lesson_quiz",
                attemptGroupId = "lg-short-rubric"
            )

            val pending = service.observePendingResponses("ws-1").first()
            assertEquals(1, pending.size)
            assertTrue(pending.first().hasCustomRubric)
            assertEquals(2, pending.first().rubricCriteria.size)

            val proposal = service.requestAiSuggestion(
                responseId = "qr-lg-short-rubric-q-short-rubric",
                providers = listOf(provider),
                selectedProvider = ProviderType.GEMINI,
                modelId = "test-model",
                profileId = "provider-1"
            )
            assertEquals(0.8, proposal.suggestedPoints, 0.001)
            assertEquals(listOf("accuracy", "example"), proposal.criteria.map { it.criterionId })
        } finally {
            database.close()
        }
    }

    @Test
    fun requestAiSuggestionSanitizesAllPromptFieldsAndForwardsKnownNames() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = database.eduMiniDao()
            val rubricJson = """[{"id":"accuracy","title":"دقة إجابة سارة العمري","maxPoints":1.0,"description":"راجع بريد student@example.com"}]"""
            val q = question("q-full-pii", QuestionType.SHORT_ANSWER).copy(
                prompt = "اشرح قاعدة الفاعل",
                correctAnswer = "إجابة نموذجية كتبها سارة العمري",
                rationale = "لأن سارة العمري ذكرت الدليل عبر student@example.com"
            )
            dao.insertQuestions(listOf(q.toEntity(rubricJson = rubricJson)))

            val conceptId = "concept-ws-1-pii"
            dao.upsertConcept(
                ConceptEntity(
                    id = conceptId,
                    workspaceId = "ws-1",
                    conceptKey = "pii_concept",
                    title = "الفاعل",
                    description = "اسم مرفوع مثل خالد المنصور",
                    sourceEvidence = "مثال للطالب خالد المنصور",
                    reviewStatus = "APPROVED",
                    createdAt = "2026-12-20T12:00:00Z",
                    approvedAt = "2026-12-20T12:00:00Z",
                    approvedBy = "teacher-1"
                )
            )
            dao.insertQuestionConceptMappings(
                listOf(
                    QuestionConceptEntity(
                        workspaceId = "ws-1",
                        questionId = q.id,
                        conceptId = conceptId,
                        approvedAt = "2026-12-20T12:00:00Z",
                        approvedBy = "teacher-1"
                    )
                )
            )

            val provider = ProviderConfig(
                id = "provider-1",
                provider = ProviderType.GEMINI,
                label = "Gemini",
                model = "test-model",
                baseUrl = "",
                apiKey = "test-key",
                enabled = true,
                createdAt = 1L
            )
            var capturedPrompt = ""
            var capturedNames: Collection<String> = emptyList()
            val service = QuestionGradingService(
                dao = dao,
                lessonPassPercentProvider = { 80 }
            ) { _, _, request ->
                capturedPrompt = request.prompt
                capturedNames = request.knownPersonNames
                GeneratedResult(
                    text = """{"suggestedPoints":1.0,"maxPoints":1.0,"confidence":0.95,"needsManualReview":false,"rationale":"مطابق للمعيار","feedback":"أحسنت","criteria":[{"id":"accuracy","title":"دقة إجابة [متعلم]","awardedPoints":1.0,"maxPoints":1.0,"rationale":"صحيح"}]}""",
                    providerLabel = "Gemini",
                    model = "test-model",
                    createdAt = "2026-12-20T12:00:00Z"
                )
            }

            service.recordResponses(
                workspaceId = "ws-1",
                userId = "student-1",
                questions = listOf(q),
                answers = mapOf(q.id to "إجابة الطالب خالد المنصور"),
                sourceMode = "lesson_quiz",
                attemptGroupId = "full-pii-group"
            )

            val knownNames = listOf("سارة العمري", "خالد المنصور")
            service.requestAiSuggestion(
                responseId = "qr-full-pii-group-q-full-pii",
                providers = listOf(provider),
                selectedProvider = ProviderType.GEMINI,
                modelId = "test-model",
                profileId = "provider-1",
                knownPersonNames = knownNames
            )

            assertFalse(capturedPrompt.contains("سارة العمري"))
            assertFalse(capturedPrompt.contains("خالد المنصور"))
            assertFalse(capturedPrompt.contains("student@example.com"))
            assertTrue(capturedPrompt.contains("[REDACTED_EMAIL]"))
            assertEquals(knownNames, capturedNames.toList())
        } finally {
            database.close()
        }
    }

    private fun question(id: String, type: QuestionType) = QuestionItem(
        id = id,
        workspaceId = "ws-1",
        gradeKey = "G04",
        bookKey = "MATH",
        unitKey = "unit-1",
        lessonKey = "lesson-1",
        lessonTitle = "الضرب",
        type = type,
        prompt = if (type == QuestionType.FIND_ERROR) "اكتشف الخطأ: 7 × 8 = 54" else "2 + 3 = ؟",
        options = if (type == QuestionType.MCQ) listOf("4", "5", "6") else emptyList(),
        correctAnswer = if (type == QuestionType.FIND_ERROR) "56" else "5",
        rationale = "الإجابة مبنية على قاعدة الدرس.",
        difficulty = QuestionDifficulty.MEDIUM,
        conceptTag = "الضرب",
        reviewed = true
    )

    private fun QuestionItem.toEntity(rubricJson: String = "") = QuestionEntity(
        id = id,
        workspaceId = workspaceId,
        gradeKey = gradeKey,
        bookKey = bookKey,
        unitKey = unitKey,
        lessonKey = lessonKey,
        lessonTitle = lessonTitle,
        type = type.id,
        prompt = prompt,
        optionsJson = if (options.isEmpty()) "[]" else """["4","5","6"]""",
        correctAnswer = correctAnswer,
        rationale = rationale,
        difficulty = difficulty.id,
        sourcePages = null,
        fingerprint = id,
        reviewed = reviewed,
        createdAt = "2026-12-02T10:00:00Z",
        conceptTag = conceptTag,
        rubricJson = rubricJson
    )
}
