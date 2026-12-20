package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AiGenerationService
import com.example.data.local.EduMiniDatabase
import com.example.data.local.QuestionEntity
import com.example.data.packageimport.InteractivePackageImporter
import com.example.data.repository.EduMiniRepository
import com.example.data.security.ProviderStorage
import com.example.data.workspace.PdfBookSplitter
import com.example.data.workspace.WorkspaceImporter
import com.example.domain.curriculum.SubjectCatalogNormalizer
import com.example.model.AssessmentKind
import com.example.model.BookRef
import com.example.model.LessonRef
import com.example.model.QuestionDifficulty
import com.example.model.QuestionSourceType
import com.example.model.QuestionType
import com.example.model.TaskCategory
import com.example.model.TaskType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SubjectCatalogNormalizerAndCrudTest {

    private lateinit var context: Context
    private lateinit var db: EduMiniDatabase
    private lateinit var repository: EduMiniRepository

    private val workspaceId = "ws_crud_test"
    private val lesson = LessonRef(
        grade = "G07",
        rootPath = "/tmp/ws_crud",
        bookKey = "SCI_P01",
        bookTitle = "العلوم",
        subjectKey = "SCI",
        unitKey = "U01",
        unitTitle = "الوحدة الأولى",
        lessonKey = "L01",
        title = "الحركة"
    )

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = EduMiniRepository(
            dao = db.eduMiniDao(),
            providerStorage = ProviderStorage(context),
            workspaceImporter = WorkspaceImporter(context),
            aiGenerationService = AiGenerationService(),
            pdfBookSplitter = PdfBookSplitter(context),
            interactivePackageImporter = InteractivePackageImporter(context),
            appContext = context,
            roomDatabase = db
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun subjectCatalogNormalizerDeduplicatesCaseWhitespaceAndMultiPartSubjects() {
        val books = listOf(
            BookRef("MATH_P01", "الرياضيات ج1", " math ", relativePath = "books/math_p01", lessonsCount = 4, subjectName = "الرياضيات", partKey = "P01"),
            BookRef("MATH_P02", "الرياضيات ج2", "MATH", relativePath = "books/math_p02", lessonsCount = 5, subjectName = "الرياضيات", partKey = "P02"),
            BookRef("BLANK_ARAB_1", "العربية 1", "", relativePath = "books/arab_p01", lessonsCount = 3, subjectName = "اللغة العربية"),
            BookRef("BLANK_ARAB_2", "العربية 2", "  ", relativePath = "books/arab_p02", lessonsCount = 3, subjectName = "  اللغة   العربية  ")
        )

        val deduped = SubjectCatalogNormalizer.deduplicateSubjects(books)

        assertEquals(2, deduped.size)
        val mathGroup = deduped.first { it.canonicalKey == "MATH" }
        assertEquals(2, mathGroup.bookCount)
        assertTrue(SubjectCatalogNormalizer.matchesSubject(books[0], "MATH"))
        assertTrue(SubjectCatalogNormalizer.matchesSubject(books[1], "math"))

        val arabGroup = deduped.first { it.canonicalKey.startsWith("NAME::") }
        assertEquals(2, arabGroup.bookCount)
        assertTrue(SubjectCatalogNormalizer.matchesSubject(books[2], arabGroup.canonicalKey))
        assertTrue(SubjectCatalogNormalizer.matchesSubject(books[3], arabGroup.canonicalKey))
    }

    @Test
    fun taskTypeGroupedByCategoryCoversAllTasksInWorkflowOrder() {
        val grouped = TaskType.groupedByCategory()
        assertEquals(TaskCategory.entries.sortedBy { it.sortOrder }, grouped.keys.toList())
        val allGroupedTasks = grouped.values.flatten()
        assertEquals(TaskType.entries.size, allGroupedTasks.size)
        assertEquals(TaskType.entries.toSet(), allGroupedTasks.toSet())
    }

    @Test
    fun conceptObjectiveAssessmentAndTeacherNoteCrudRoundTripsPersistAndCascade() = runBlocking {
        // Concept CRUD + mapping cleanup
        val conceptId = repository.createConceptDraft(
            workspaceId = workspaceId,
            conceptKey = "motion_speed",
            title = "السرعة المتوسطة",
            description = "تعريف أولي",
            sourceEvidence = "ص 12",
            createdBy = "teacher_1"
        )
        repository.approveConcept(conceptId, "teacher_1")
        repository.updateConcept(conceptId, "السرعة اللحظية", "تعريف محدث", "ص 14")

        val updatedConcept = db.eduMiniDao().getConcept(conceptId)
        assertNotNull(updatedConcept)
        assertEquals("السرعة اللحظية", updatedConcept?.title)
        assertEquals("تعريف محدث", updatedConcept?.description)
        assertEquals("ص 14", updatedConcept?.sourceEvidence)

        // Learning Objective CRUD
        val objId = repository.createLearningObjective(
            workspaceId = workspaceId,
            lesson = lesson,
            objectiveKey = "obj_speed",
            title = "يحسب السرعة",
            description = "يطبق القانون",
            performanceIndicator = "يحل 3 مسائل",
            cognitiveLevel = "تطبيق",
            sourceEvidence = "ص 13",
            priority = "HIGH",
            createdBy = "teacher_1"
        )
        repository.updateLearningObjective(
            objectiveId = objId,
            title = "يحسب السرعة المتوسطة",
            description = "يطبق القانون بدقة",
            performanceIndicator = "يحل 4 مسائل",
            cognitiveLevel = "تحليل",
            sourceEvidence = "ص 15",
            priority = "MEDIUM"
        )
        val objList = repository.observeLearningObjectivesForWorkspace(workspaceId).first()
        assertEquals(1, objList.size)
        assertEquals("يحسب السرعة المتوسطة", objList.first().title)
        assertEquals("CORE", objList.first().priority)
        assertEquals("analyze", objList.first().cognitiveLevel)

        // Map question to concept then delete concept -> cleans mappings cleanly
        db.eduMiniDao().insertQuestions(
            listOf(
                QuestionEntity(
                    id = "q_crud_1",
                    workspaceId = workspaceId,
                    gradeKey = "G07",
                    bookKey = lesson.bookKey,
                    unitKey = lesson.unitKey,
                    lessonKey = lesson.lessonKey,
                    lessonTitle = lesson.title,
                    type = QuestionType.MCQ.id,
                    prompt = "ما وحدة السرعة؟",
                    optionsJson = "[\"م/ث\",\"كغم\"]",
                    correctAnswer = "م/ث",
                    rationale = "المسافة على الزمن",
                    difficulty = QuestionDifficulty.EASY.id,
                    sourcePages = "12",
                    fingerprint = "fp-crud-1",
                    reviewed = true,
                    createdAt = "2026-12-07T00:00:00Z",
                    conceptTag = "motion_speed",
                    sourceType = QuestionSourceType.AI_GENERATED.id
                )
            )
        )
        repository.mapQuestionToApprovedConcepts(workspaceId, "q_crud_1", listOf(conceptId), "teacher_1")
        assertTrue(db.eduMiniDao().observeQuestionConceptMappingsForWorkspace(workspaceId).first().isNotEmpty())

        repository.deleteConcept(conceptId)
        assertNull(db.eduMiniDao().getConcept(conceptId))
        assertTrue(db.eduMiniDao().observeQuestionConceptMappingsForWorkspace(workspaceId).first().isEmpty())

        repository.deleteLearningObjective(objId)
        assertTrue(repository.observeLearningObjectivesForWorkspace(workspaceId).first().isEmpty())

        // Assessment update CRUD
        val assessment = repository.createAssessment(
            workspaceId = workspaceId,
            title = "اختبار أولي",
            kind = AssessmentKind.QUIZ,
            questionIds = listOf("q_crud_1"),
            timeLimitMinutes = 15,
            passScorePercent = 60,
            proctored = false,
            aiQuestionsOnly = true
        )
        repository.updateAssessment(
            assessmentId = assessment.id,
            title = "اختبار الوحدة المعدل",
            kind = AssessmentKind.COMPREHENSIVE,
            questionIds = listOf("q_crud_1"),
            timeLimitMinutes = 30,
            passScorePercent = 80,
            proctored = true,
            aiQuestionsOnly = false
        )
        val assessments = repository.observeAssessmentsForWorkspace(workspaceId).first()
        assertEquals(1, assessments.size)
        assertEquals("اختبار الوحدة المعدل", assessments.first().title)
        assertEquals(AssessmentKind.COMPREHENSIVE, assessments.first().kind)
        assertEquals(30, assessments.first().timeLimitMinutes)
        assertTrue(assessments.first().proctored)

        // TeacherNote delete CRUD
        repository.saveTeacherNote(workspaceId, lesson, "ملاحظة تجريبية", bookmarked = true)
        assertNotNull(repository.observeTeacherNotesForWorkspace(workspaceId).first().firstOrNull())
        repository.deleteTeacherNote(workspaceId, lesson)
        assertTrue(repository.observeTeacherNotesForWorkspace(workspaceId).first().isEmpty())
    }
}
