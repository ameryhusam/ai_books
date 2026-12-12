package com.example.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AiGenerationService
import com.example.data.local.ConceptEntity
import com.example.data.local.DraftEntity
import com.example.data.local.EduMiniDatabase
import com.example.data.local.LearningObjectiveEntity
import com.example.data.local.LessonEntity
import com.example.data.local.ObjectiveConceptEntity
import com.example.data.local.QuestionConceptEntity
import com.example.data.local.QuestionEntity
import com.example.data.local.WorkspaceEntity
import com.example.data.packageimport.InteractivePackageImporter
import com.example.data.security.ProviderStorage
import com.example.data.workspace.DirectWorkspaceBinder
import com.example.data.workspace.WorkspaceImporter
import com.example.model.DraftStatus
import com.example.model.LessonConceptOption
import com.example.model.LessonRef
import com.example.model.QuestionConceptResolutionStatus
import com.example.model.QuestionDifficulty
import com.example.model.QuestionItem
import com.example.model.QuestionSourceType
import com.example.model.QuestionType
import com.example.model.TaskType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ConceptFirstQuestionGroundingTest {

    @Test
    fun getConceptsForLessonIsStrictlyScopedByLessonViaObjectives() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.eduMiniDao()
            val now = "2026-12-06T00:00:00Z"
            val objLesson1 = LearningObjectiveEntity(
                id = "obj-l1",
                workspaceId = "ws-1",
                bookKey = "SCI",
                unitKey = "U01",
                lessonKey = "L01",
                objectiveKey = "OBJ1",
                title = "يميز حالات المادة",
                description = "",
                performanceIndicator = "",
                cognitiveLevel = "فهم",
                sourceEvidence = "",
                reviewStatus = "APPROVED",
                createdAt = now,
                approvedAt = now,
                approvedBy = "teacher-1"
            )
            val objLesson2 = objLesson1.copy(
                id = "obj-l2",
                lessonKey = "L02",
                objectiveKey = "OBJ2",
                title = "يشرح المخاليط"
            )
            dao.upsertLearningObjective(objLesson1)
            dao.upsertLearningObjective(objLesson2)

            val c1 = ConceptEntity(
                id = "concept-matter",
                workspaceId = "ws-1",
                conceptKey = "C1",
                title = "حالات المادة",
                description = "الصلبة والسائلة والغازية",
                sourceEvidence = "ص 10",
                reviewStatus = "APPROVED",
                createdAt = now,
                approvedAt = now,
                approvedBy = "teacher-1"
            )
            val c2 = c1.copy(
                id = "concept-mixtures",
                conceptKey = "C2",
                title = "المخاليط المتجانسة",
                description = "خلط مادتين"
            )
            dao.upsertConcept(c1)
            dao.upsertConcept(c2)
            dao.insertObjectiveConceptMappings(
                listOf(
                    ObjectiveConceptEntity("ws-1", objLesson1.id, c1.id, now, "teacher-1"),
                    ObjectiveConceptEntity("ws-1", objLesson2.id, c2.id, now, "teacher-1")
                )
            )

            val lesson1Concepts = dao.getConceptsForLesson("ws-1", "SCI", "U01", "L01")
            val lesson2Concepts = dao.getConceptsForLesson("ws-1", "SCI", "U01", "L02")

            assertEquals(listOf("concept-matter"), lesson1Concepts.map { it.id })
            assertEquals(listOf("concept-mixtures"), lesson2Concepts.map { it.id })
        } finally {
            db.close()
        }
    }

    @Test
    fun buildGroundingContextUsesApprovedByDefaultAndExperimentalDraftsOnlyWhenOptedIn() {
        val approved = listOf(
            LessonConceptOption(
                id = "concept-ws1-c1",
                conceptKey = "C1",
                title = "الكتلة",
                description = "مقدار ما يحتويه الجسم من مادة",
                reviewStatus = "APPROVED"
            )
        )
        val drafts = listOf(
            LessonConceptOption(
                id = "",
                conceptKey = "C_DRAFT",
                title = "الحجم التقديري",
                description = "مفهوم مسودة قبل الاعتماد",
                reviewStatus = "DRAFT"
            )
        )

        val approvedCtx = ConceptQuestionGroundingEngine.buildGroundingContext(
            approvedConcepts = approved,
            draftConcepts = drafts,
            allowExperimentalDrafts = false
        )
        assertTrue(approvedCtx.contains("conceptId=\"concept-ws1-c1\""))
        assertTrue(approvedCtx.contains("الكتلة"))
        assertFalse(approvedCtx.contains("الحجم التقديري"))

        val noApprovedDefaultCtx = ConceptQuestionGroundingEngine.buildGroundingContext(
            approvedConcepts = emptyList(),
            draftConcepts = drafts,
            allowExperimentalDrafts = false
        )
        assertFalse(noApprovedDefaultCtx.contains("الحجم التقديري"))
        assertTrue(noApprovedDefaultCtx.contains("لا توجد مفاهيم معتمدة"))

        val experimentalCtx = ConceptQuestionGroundingEngine.buildGroundingContext(
            approvedConcepts = emptyList(),
            draftConcepts = drafts,
            allowExperimentalDrafts = true
        )
        assertTrue(experimentalCtx.contains("[مسودة غير معتمدة]"))
        assertTrue(experimentalCtx.contains("الحجم التقديري"))
        assertTrue(experimentalCtx.contains("اترك `conceptId` فارغاً"))
    }

    @Test
    fun analyzeQuestionsPreservesAllQuestionsAndSurfacesUncoveredHeavyAndUnresolvedDiagnostics() {
        val approved = listOf(
            LessonConceptOption("c-solid", "C1", "المادة الصلبة"),
            LessonConceptOption("c-liquid", "C2", "المادة السائلة"),
            LessonConceptOption("c-gas", "C3", "المادة الغازية")
        )
        val questions = listOf(
            question("q1", conceptTag = "المادة الصلبة", linkedConceptId = "c-solid"),
            question("q2", conceptTag = "المادة الصلبة", linkedConceptId = "c-solid"),
            question("q3", conceptTag = "مفهوم خارجي", linkedConceptId = "c-other-lesson"),
            question("q4", conceptTag = "تغير الشكل", linkedConceptId = "")
        )

        val report = ConceptQuestionGroundingEngine.analyzeQuestions(
            questions = questions,
            approvedConcepts = approved,
            usedExperimentalDraftConcepts = false
        )

        // All 4 questions must be preserved in diagnostics regardless of missing/unresolved conceptId
        assertEquals(4, report.totalQuestions)
        assertEquals(4, report.diagnostics.size)
        assertEquals(2, report.linkedQuestionsCount)
        assertEquals(1, report.unresolvedLinksCount)
        assertEquals(1, report.unspecifiedConceptCount)
        assertEquals(listOf("c-solid"), report.coveredApprovedConcepts.map { it.id })
        assertEquals(listOf("c-liquid", "c-gas"), report.uncoveredApprovedConcepts.map { it.id })
        assertEquals(listOf("c-solid" to 2), report.heavyConcepts.map { it.first.id to it.second })
        assertEquals(QuestionConceptResolutionStatus.LINKED, report.diagnostics[0].status)
        assertEquals(QuestionConceptResolutionStatus.UNRESOLVED, report.diagnostics[2].status)
        assertEquals(QuestionConceptResolutionStatus.UNSPECIFIED, report.diagnostics[3].status)
    }

    @Test
    fun approveQuestionsDraftPersistsResolvedConceptLinksAndPreservesExistingQuestionsAndManualLinks() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.eduMiniDao()
            val repo = EduMiniRepository(
                dao = dao,
                providerStorage = ProviderStorage(context),
                workspaceImporter = WorkspaceImporter(context),
                aiGenerationService = AiGenerationService(context),
                interactivePackageImporter = InteractivePackageImporter(context),
                directWorkspaceBinder = DirectWorkspaceBinder(context),
                appContext = context,
                roomDatabase = db
            )
            val now = "2026-12-06T00:00:00Z"
            val wsId = "ws-concept-first"
            dao.insertWorkspace(WorkspaceEntity(wsId, "G07", "/tmp/ws", "السابع", 1, "[]", 1000L))
            dao.insertLessons(
                listOf(
                    LessonEntity(
                        workspaceId = wsId,
                        grade = "G07",
                        rootPath = "/tmp/ws",
                        bookKey = "SCI",
                        bookTitle = "العلوم",
                        subjectKey = "SCI",
                        componentKey = null,
                        unitKey = "U01",
                        unitTitle = "الوحدة الأولى",
                        lessonKey = "L01",
                        title = "الكثافة",
                        partKey = "P01",
                        pageRange = "10-12"
                    )
                )
            )
            val obj = LearningObjectiveEntity(
                id = "obj-density",
                workspaceId = wsId,
                bookKey = "SCI",
                unitKey = "U01",
                lessonKey = "L01",
                objectiveKey = "OBJ_DENSITY",
                title = "يحسب الكثافة",
                description = "",
                performanceIndicator = "",
                cognitiveLevel = "تطبيق",
                sourceEvidence = "ص 10",
                reviewStatus = "APPROVED",
                createdAt = now,
                approvedAt = now,
                approvedBy = "teacher-1"
            )
            dao.upsertLearningObjective(obj)

            val densityConcept = ConceptEntity(
                id = "concept-density",
                workspaceId = wsId,
                conceptKey = "C_DENSITY",
                title = "الكثافة",
                description = "الكتلة مقسومة على الحجم",
                sourceEvidence = "ص 10",
                reviewStatus = "APPROVED",
                createdAt = now,
                approvedAt = now,
                approvedBy = "teacher-1"
            )
            val otherLessonConcept = ConceptEntity(
                id = "concept-other",
                workspaceId = wsId,
                conceptKey = "C_OTHER",
                title = "الانصهار",
                description = "تحول صلب إلى سائل",
                sourceEvidence = "ص 30",
                reviewStatus = "APPROVED",
                createdAt = now,
                approvedAt = now,
                approvedBy = "teacher-1"
            )
            dao.upsertConcept(densityConcept)
            dao.upsertConcept(otherLessonConcept)
            // Link ONLY densityConcept to L01! otherLessonConcept belongs to no objective in L01.
            dao.insertObjectiveConceptMappings(
                listOf(ObjectiveConceptEntity(wsId, obj.id, densityConcept.id, now, "teacher-1"))
            )

            // Pre-existing manually authored question + manual mapping that MUST survive draft approval.
            dao.insertQuestions(
                listOf(
                    QuestionEntity(
                        id = "q-manual-existing",
                        workspaceId = wsId,
                        gradeKey = "G07",
                        bookKey = "SCI",
                        unitKey = "U01",
                        lessonKey = "L01",
                        lessonTitle = "الكثافة",
                        type = QuestionType.SHORT_ANSWER.id,
                        prompt = "سؤال معلم سابق",
                        optionsJson = "[]",
                        correctAnswer = "إجابة سابقة",
                        rationale = "مرجع",
                        difficulty = QuestionDifficulty.EASY.id,
                        sourcePages = null,
                        fingerprint = "manual-existing-fp",
                        reviewed = true,
                        createdAt = now,
                        conceptTag = "الكثافة",
                        sourceType = QuestionSourceType.MANUAL.id
                    )
                )
            )
            dao.insertQuestionConceptMappings(
                listOf(QuestionConceptEntity(wsId, "q-manual-existing", densityConcept.id, now, "teacher-manual"))
            )

            val draftJson = """
                {
                  "questions": [
                    {
                      "type": "mcq",
                      "prompt": "ما العلاقة الصحيحة لحساب الكثافة؟",
                      "options": ["الكتلة ÷ الحجم", "الحجم × الكتلة", "الكتلة + الحجم"],
                      "correctAnswer": "الكتلة ÷ الحجم",
                      "rationale": "تعريف الكثافة",
                      "difficulty": "medium",
                      "conceptTag": "الكثافة",
                      "conceptId": "concept-density"
                    },
                    {
                      "type": "true_false",
                      "prompt": "الكثافة خاصية مميزة للمادة النقية.",
                      "options": ["صح", "خطأ"],
                      "correctAnswer": "صح",
                      "rationale": "خاصية فيزيائية ثابتة",
                      "difficulty": "easy",
                      "conceptTag": "الانصهار",
                      "conceptId": "concept-other"
                    }
                  ]
                }
            """.trimIndent()
            val draftId = "draft-q-concept-first"
            dao.insertDraft(
                DraftEntity(
                    id = draftId,
                    workspaceId = wsId,
                    gradeKey = "G07",
                    bookKey = "SCI",
                    unitKey = "U01",
                    lessonKey = "L01",
                    task = TaskType.QUESTIONS.id,
                    title = "أسئلة الكثافة",
                    provider = "GEMINI",
                    model = "gemini-2.5-flash",
                    createdAt = now,
                    content = draftJson,
                    status = DraftStatus.DRAFT.id
                )
            )

            val approvedCount = repo.approveDraft(draftId, approvedBy = "teacher-reviewer")
            assertEquals(2, approvedCount)

            val storedQuestions = dao.getQuestionsForDraft(draftId)
            assertEquals(2, storedQuestions.size)

            val mappings = dao.observeQuestionConceptMappingsForWorkspace(wsId).first()
            val linkedQ = storedQuestions.first { it.prompt.contains("حساب الكثافة") }
            val unresolvedQ = storedQuestions.first { it.prompt.contains("خاصية مميزة") }

            // Valid lesson-scoped conceptId was persisted
            assertTrue(mappings.any { it.questionId == linkedQ.id && it.conceptId == "concept-density" })
            // Concept from outside this lesson must NOT be persisted into question_concepts, yet question itself stays stored
            assertFalse(mappings.any { it.questionId == unresolvedQ.id })
            // Pre-existing manual question & mapping remain untouched
            val allQuestions = dao.observeQuestionsForWorkspace(wsId).first()
            assertNotNull(allQuestions.firstOrNull { it.id == "q-manual-existing" })
            assertTrue(mappings.any { it.questionId == "q-manual-existing" && it.conceptId == "concept-density" })
        } finally {
            db.close()
        }
    }

    private fun question(
        id: String,
        conceptTag: String,
        linkedConceptId: String
    ): QuestionItem = QuestionItem(
        id = id,
        workspaceId = "ws-1",
        gradeKey = "G07",
        bookKey = "SCI",
        unitKey = "U01",
        lessonKey = "L01",
        lessonTitle = "الكثافة",
        type = QuestionType.MCQ,
        prompt = "سؤال تجريبي $id",
        options = listOf("أ", "ب"),
        correctAnswer = "أ",
        rationale = "تعليل",
        difficulty = QuestionDifficulty.MEDIUM,
        conceptTag = conceptTag,
        linkedConceptId = linkedConceptId
    )
}
