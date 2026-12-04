package com.example.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AiGenerationService
import com.example.data.firebase.FirestoreSyncRepository
import com.example.data.local.BookEntity
import com.example.data.local.ConceptEntity
import com.example.data.local.QuestionConceptEntity
import com.example.data.local.LearningObjectiveEntity
import com.example.data.local.ObjectiveConceptEntity
import com.example.data.local.DraftEntity
import com.example.data.local.EduMiniDatabase
import com.example.data.local.LessonEntity
import com.example.data.local.QuestionEntity
import com.example.data.local.WorkspaceEntity
import com.example.data.local.WorkspaceIndexEntity
import com.example.data.local.WorkspaceUnitEntity
import com.example.data.packageimport.InteractivePackageImporter
import com.example.data.security.ProviderStorage
import com.example.data.workspace.PdfBookSplitter
import com.example.data.workspace.WorkspaceImporter
import com.example.data.workspace.WorkspaceExporter
import com.example.model.AppPage
import com.example.model.BookRef
import com.example.model.ImportedWorkspace
import com.example.model.LessonRef
import com.example.ui.MainViewModel
import com.example.ui.StudioGenerationMode
import com.example.ui.StudioGenerationOperation
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BookLibraryManagementTest {

    private lateinit var context: Context
    private lateinit var db: EduMiniDatabase
    private lateinit var repository: EduMiniRepository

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
    fun deleteBookFromWorkspaceRemovesTargetBookGraphAndManagedDirWithoutTouchingSibling() = runBlocking {
        val tempBase = Files.createTempDirectory("edumini-book-del-test").toFile()
        val workspaceRoot = File(tempBase, "edumini/workspaces/ws-g07").apply { mkdirs() }
        val sciBookDir = File(workspaceRoot, "G07/2026/SCI/P01").apply { mkdirs() }
        File(sciBookDir, "index.json").writeText("{}", Charsets.UTF_8)
        val mathBookDir = File(workspaceRoot, "G07/2026/MATH/P01").apply { mkdirs() }
        File(mathBookDir, "index.json").writeText("{}", Charsets.UTF_8)

        try {
            val dao = db.eduMiniDao()
            dao.insertWorkspace(
                WorkspaceEntity(
                    workspaceId = "ws-g07",
                    gradeKey = "G07",
                    rootPath = workspaceRoot.absolutePath,
                    title = "الصف السابع",
                    filesCount = 2,
                    warningsJson = "[]",
                    importedAt = 100L
                )
            )
            dao.insertBooks(
                listOf(
                    BookEntity(
                        workspaceId = "ws-g07",
                        bookKey = "G07|2026|SCI|BASE|P01",
                        editionKey = "2026",
                        title = "العلوم",
                        subjectKey = "SCI",
                        componentKey = null,
                        relativePath = "G07/2026/SCI/P01",
                        lessonsCount = 1
                    ),
                    BookEntity(
                        workspaceId = "ws-g07",
                        bookKey = "G07|2026|MATH|BASE|P01",
                        editionKey = "2026",
                        title = "الرياضيات",
                        subjectKey = "MATH",
                        componentKey = null,
                        relativePath = "G07/2026/MATH/P01",
                        lessonsCount = 1
                    )
                )
            )
            dao.insertLessons(
                listOf(
                    LessonEntity(
                        workspaceId = "ws-g07",
                        grade = "G07",
                        rootPath = workspaceRoot.absolutePath,
                        bookKey = "G07|2026|SCI|BASE|P01",
                        bookTitle = "العلوم",
                        subjectKey = "SCI",
                        componentKey = null,
                        unitKey = "unit_01",
                        unitTitle = "الوحدة الأولى",
                        lessonKey = "lesson_01",
                        title = "درس العلوم",
                        partKey = "P01",
                        pageRange = "1-5",
                        sortOrder = 1
                    ),
                    LessonEntity(
                        workspaceId = "ws-g07",
                        grade = "G07",
                        rootPath = workspaceRoot.absolutePath,
                        bookKey = "G07|2026|MATH|BASE|P01",
                        bookTitle = "الرياضيات",
                        subjectKey = "MATH",
                        componentKey = null,
                        unitKey = "unit_01",
                        unitTitle = "الوحدة الأولى",
                        lessonKey = "lesson_01",
                        title = "درس الرياضيات",
                        partKey = "P01",
                        pageRange = "1-5",
                        sortOrder = 1
                    )
                )
            )
            dao.insertWorkspaceUnits(
                listOf(
                    WorkspaceUnitEntity(
                        workspaceId = "ws-g07",
                        bookKey = "G07|2026|SCI|BASE|P01",
                        unitKey = "unit_01",
                        title = "الوحدة الأولى",
                        partKey = "P01",
                        sortOrder = 1,
                        sourceIndexPath = "G07/2026/SCI/P01/index.json"
                    ),
                    WorkspaceUnitEntity(
                        workspaceId = "ws-g07",
                        bookKey = "G07|2026|MATH|BASE|P01",
                        unitKey = "unit_01",
                        title = "الوحدة الأولى",
                        partKey = "P01",
                        sortOrder = 1,
                        sourceIndexPath = "G07/2026/MATH/P01/index.json"
                    )
                )
            )
            dao.insertWorkspaceIndexes(
                listOf(
                    WorkspaceIndexEntity("ws-g07", "G07|2026|SCI|BASE|P01", "u1", "G07/2026/SCI/P01/index.json", null, null, "sha1", null, null, "v2", null, 100L),
                    WorkspaceIndexEntity("ws-g07", "G07|2026|MATH|BASE|P01", "u2", "G07/2026/MATH/P01/index.json", null, null, "sha2", null, null, "v2", null, 100L)
                )
            )
            dao.insertDraft(
                DraftEntity(
                    id = "d-sci",
                    workspaceId = "ws-g07",
                    gradeKey = "G07",
                    bookKey = "G07|2026|SCI|BASE|P01",
                    unitKey = "unit_01",
                    lessonKey = "lesson_01",
                    task = "explanation",
                    title = "شرح",
                    content = "نص",
                    provider = "gemini",
                    model = "gemini-2.5-flash",
                    status = "DRAFT",
                    version = 1,
                    createdAt = "2026-01-01"
                )
            )
            dao.insertQuestions(
                listOf(
                    QuestionEntity(
                    id = "q-sci",
                    workspaceId = "ws-g07",
                    gradeKey = "G07",
                    bookKey = "G07|2026|SCI|BASE|P01",
                    unitKey = "unit_01",
                    lessonKey = "lesson_01",
                    lessonTitle = "درس العلوم",
                    type = "mcq",
                    prompt = "سؤال؟",
            optionsJson = """["أ","ب"]""", correctAnswer = "أ", rationale = "دليل",
                    correctAnswer = "أ",
                    rationale = "تعليل",
                    difficulty = "easy",
                    sourcePages = null,
                    fingerprint = "q-sci-fingerprint",
                    reviewed = false,
                    createdAt = "2026-01-01"
                    )
                )
            )

            repository.deleteBookFromWorkspace(
                workspaceId = "ws-g07",
                bookKey = "G07|2026|SCI|BASE|P01",
                bookRelativePath = "G07/2026/SCI/P01",
                rootPath = workspaceRoot.absolutePath
            )

            val remainingBooks = dao.getBooksForWorkspaceSnapshot("ws-g07")
            assertEquals(listOf("G07|2026|MATH|BASE|P01"), remainingBooks.map { it.bookKey })
            assertEquals(listOf("G07|2026|MATH|BASE|P01"), dao.getLessonsForWorkspaceSnapshot("ws-g07").map { it.bookKey })
            assertEquals(listOf("G07|2026|MATH|BASE|P01"), dao.observeWorkspaceIndexes("ws-g07").first().map { it.bookKey })
            assertTrue(dao.observeDraftsForWorkspace("ws-g07", "ws-g07").first().isEmpty())
            assertTrue(dao.observeQuestionsForWorkspace("ws-g07").first().isEmpty())
            assertFalse(sciBookDir.exists())
            assertTrue(mathBookDir.exists())
        } finally {
            tempBase.deleteRecursively()
        }
    }

    @Test
    fun mainViewModelOpenBookInStudioSelectsIncompleteLessonAndResetsModeOnSingleLessonOpen() = runBlocking {
        val dao = db.eduMiniDao()
        val l1 = LessonRef(
            grade = "G07",
            rootPath = "",
            bookKey = "G07|2026|SCI|BASE|P01",
            bookTitle = "العلوم",
            subjectKey = "SCI",
            unitKey = "unit_01",
            unitTitle = "الوحدة 1",
            lessonKey = "lesson_01",
            title = "الدرس المكتمل",
            sortOrder = 1
        )
        val l2 = LessonRef(
            grade = "G07",
            rootPath = "",
            bookKey = "G07|2026|SCI|BASE|P01",
            bookTitle = "العلوم",
            subjectKey = "SCI",
            unitKey = "unit_01",
            unitTitle = "الوحدة 1",
            lessonKey = "lesson_02",
            title = "الدرس الناقص",
            sortOrder = 2
        )
        val book = BookRef(
            bookKey = "G07|2026|SCI|BASE|P01",
            editionKey = "2026",
            title = "العلوم",
            subjectKey = "SCI",
            relativePath = "G07/2026/SCI/P01",
            lessonsCount = 2
        )
        dao.insertWorkspace(
            WorkspaceEntity("ws-g07", "G07", "", "الصف السابع", 2, "[]", 100L)
        )
        dao.insertBooks(
            listOf(BookEntity(workspaceId = "ws-g07", bookKey = "G07|2026|SCI|BASE|P01", editionKey = "2026", title = "العلوم", subjectKey = "SCI", componentKey = null, relativePath = "G07/2026/SCI/P01", lessonsCount = 2))
        )
        dao.insertLessons(
            listOf(
                LessonEntity(workspaceId = "ws-g07", grade = "G07", rootPath = "", bookKey = "G07|2026|SCI|BASE|P01", bookTitle = "العلوم", subjectKey = "SCI", componentKey = null, unitKey = "unit_01", unitTitle = "الوحدة 1", lessonKey = "lesson_01", title = l1.title, partKey = null, pageRange = null, sortOrder = 1),
                LessonEntity(workspaceId = "ws-g07", grade = "G07", rootPath = "", bookKey = "G07|2026|SCI|BASE|P01", bookTitle = "العلوم", subjectKey = "SCI", componentKey = null, unitKey = "unit_01", unitTitle = "الوحدة 1", lessonKey = "lesson_02", title = l2.title, partKey = null, pageRange = null, sortOrder = 2)
            )
        )

        val vm = MainViewModel(
            repository = repository,
            firestoreSync = FirestoreSyncRepository(db = null, auth = null),
            currentUserId = "test-admin",
            isCloudAuthenticated = false
        )

        // Populate workspace into uiState directly via selectWorkspace or reflection-free helper
        vm.selectWorkspace("ws-g07")
        // Robolectric's main looper must be drained while viewModelScope observes Room.
        var attempts = 0
        while (vm.uiState.value.workspace == null && attempts < 20) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            kotlinx.coroutines.delay(25)
            attempts++
        }
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals("ws-g07", vm.uiState.value.workspace?.workspaceId)

        vm.openBookInStudio(
            bookKey = "G07|2026|SCI|BASE|P01",
            mode = StudioGenerationMode.BULK_QUESTIONS,
            operation = StudioGenerationOperation.GENERATE
        )
        val afterBulk = vm.uiState.value
        assertEquals(AppPage.STUDIO, afterBulk.page)
        assertEquals("G07|2026|SCI|BASE|P01", afterBulk.selectedBookKey)
        assertEquals(StudioGenerationMode.BULK_QUESTIONS, afterBulk.studioGenerationMode)
        assertEquals("lesson_01", afterBulk.selectedLesson?.lessonKey)

        // Clicking a specific lesson from the library tree resets mode to SINGLE_LESSON
        vm.selectLessonAndOpenStudio(l2)
        val afterSingle = vm.uiState.value
        assertEquals(AppPage.STUDIO, afterSingle.page)
        assertEquals(StudioGenerationMode.SINGLE_LESSON, afterSingle.studioGenerationMode)
        assertEquals("lesson_02", afterSingle.selectedLesson?.lessonKey)
    }
    @Test
    fun fullBackupRestoresRoomCatalogGraphWithDeviceLocalPaths() = runBlocking {
        val workspace = WorkspaceEntity(
            workspaceId = "source-workspace",
            gradeKey = "G07",
            rootPath = "/source/device/workspace",
            title = "الصف السابع",
            filesCount = 4,
            warningsJson = "[]",
            importedAt = 500L
        )
        val bookKey = "G07|2026|SCI|BASE|BOTH"
        val book = BookEntity(
            workspaceId = workspace.workspaceId,
            bookKey = bookKey,
            editionKey = "2026",
            title = "العلوم",
            subjectKey = "SCI",
            componentKey = null,
            relativePath = "G07/2026/SCI/BOTH",
            lessonsCount = 1,
            sourcePdfPath = "/source/device/book.pdf",
            partKey = "BOTH",
            totalPdfPages = 12
        )
        val unit = WorkspaceUnitEntity(
            workspaceId = workspace.workspaceId,
            bookKey = bookKey,
            unitKey = "unit_01",
            title = "الوحدة الأولى",
            partKey = "P01",
            sortOrder = 0,
            sourceIndexPath = "/source/device/index.json",
            assignmentStatus = "assigned",
            assignmentSource = "REVIEWER",
            assignmentEvidence = "تمت المراجعة"
        )
        val lesson = LessonEntity(
            workspaceId = workspace.workspaceId,
            grade = "G07",
            rootPath = workspace.rootPath,
            bookKey = bookKey,
            bookTitle = book.title,
            subjectKey = "SCI",
            componentKey = null,
            unitKey = unit.unitKey,
            unitTitle = unit.title,
            lessonKey = "lesson_01",
            title = "الدرس الأول",
            partKey = "P01",
            pageRange = "2–4",
            printedPageStart = 10,
            printedPageEnd = 12,
            pdfPageStart = 2,
            pdfPageEnd = 4
        )
        val question = QuestionEntity(
            id = "source-question", workspaceId = workspace.workspaceId, gradeKey = "G07",
            bookKey = bookKey, unitKey = unit.unitKey, lessonKey = lesson.lessonKey,
            lessonTitle = lesson.title, type = "mcq", prompt = "ما المفهوم؟",
            optionsJson = "[\\"أ\\",\\"ب\\"]", correctAnswer = "أ", rationale = "دليل",
            difficulty = "easy", sourcePages = "2", fingerprint = "source-question-fingerprint",
            reviewed = true, createdAt = "2026-01-01"
        )
        val concept = ConceptEntity(
            id = "source-concept", workspaceId = workspace.workspaceId, conceptKey = "concept_01",
            title = "مفهوم", description = "وصف", sourceEvidence = "صفحة 2",
            reviewStatus = "APPROVED", createdAt = "2026-01-01", approvedAt = "2026-01-02", approvedBy = "teacher"
        )
        val objective = LearningObjectiveEntity(
            id = "source-objective", workspaceId = workspace.workspaceId, bookKey = bookKey,
            unitKey = unit.unitKey, lessonKey = lesson.lessonKey, objectiveKey = "objective_01",
            title = "هدف", description = "وصف الهدف", performanceIndicator = "يحدد المفهوم",
            cognitiveLevel = "UNDERSTAND", sourceEvidence = "صفحة 2", priority = "CORE",
            reviewStatus = "APPROVED", createdAt = "2026-01-01", approvedAt = "2026-01-02", approvedBy = "teacher"
        )
        val questionConcept = QuestionConceptEntity(
            workspaceId = workspace.workspaceId, questionId = question.id, conceptId = concept.id,
            approvedAt = "2026-01-02", approvedBy = "teacher"
        )
        val objectiveConcept = ObjectiveConceptEntity(
            workspaceId = workspace.workspaceId, objectiveId = objective.id, conceptId = concept.id,
            approvedAt = "2026-01-02", approvedBy = "teacher"
        )
        val backup = WorkspaceExporter.serializeFullBackup(
            workspaceId = workspace.workspaceId,
            drafts = emptyList(),
            questions = listOf(question),
            assessments = emptyList(),
            attempts = emptyList(),
            progress = emptyList(),
            notes = emptyList(),
            studyDays = emptyList(),
            templates = emptyList(),
            workspace = workspace,
            books = listOf(book),
            units = listOf(unit),
            lessons = listOf(lesson),
            concepts = listOf(concept),
            questionConcepts = listOf(questionConcept),
            learningObjectives = listOf(objective),
            objectiveConcepts = listOf(objectiveConcept)
        )

        repository.importFullBackupJson(backup, "restored-workspace")

        val dao = db.eduMiniDao()
        val restoredWorkspace = dao.getWorkspaceByIdSnapshot("restored-workspace")
        val restoredBook = dao.getBookSnapshot("restored-workspace", bookKey)
        val restoredUnits = dao.getWorkspaceUnitsForBookSnapshot("restored-workspace", bookKey)
        val restoredLessons = dao.getLessonsForBookSnapshot("restored-workspace", bookKey)

        assertNotNull(restoredWorkspace)
        assertTrue(restoredWorkspace!!.rootPath.startsWith(context.filesDir.absolutePath))
        assertEquals(bookKey, restoredBook?.bookKey)
        assertNull(restoredBook?.sourcePdfPath)
        assertEquals("P01", restoredUnits.single().partKey)
        assertEquals("", restoredUnits.single().sourceIndexPath)
        assertEquals(2, restoredLessons.single().pdfPageStart)
        assertEquals(4, restoredLessons.single().pdfPageEnd)
        assertTrue(restoredLessons.single().rootPath.startsWith(context.filesDir.absolutePath))

        val restoredQuestion = dao.observeQuestionsForWorkspace("restored-workspace").first().single()
        val restoredConcept = dao.getConcept(
            "concept-import-" + java.util.UUID.nameUUIDFromBytes(
                "restored-workspace|concept|source-concept".toByteArray(Charsets.UTF_8)
            ).toString()
        )
        val restoredObjective = dao.getLearningObjectiveByKey(
            "restored-workspace", bookKey, unit.unitKey, lesson.lessonKey, "objective_01"
        )
        val restoredQuestionConcepts = dao.observeQuestionConceptMappingsForWorkspace("restored-workspace").first()
        val restoredObjectiveConcepts = dao.observeObjectiveConceptMappingsForWorkspace("restored-workspace").first()
        assertNotEquals("source-question", restoredQuestion.id)
        assertEquals("restored-workspace", restoredQuestion.workspaceId)
        assertNotNull(restoredConcept)
        assertNotEquals("source-objective", restoredObjective?.id)
        assertEquals(restoredQuestion.id, restoredQuestionConcepts.single().questionId)
        assertEquals(restoredConcept!!.id, restoredQuestionConcepts.single().conceptId)
        assertEquals(restoredObjective?.id, restoredObjectiveConcepts.single().objectiveId)
        assertEquals(restoredConcept.id, restoredObjectiveConcepts.single().conceptId)
        assertEquals("restored-workspace", restoredQuestionConcepts.single().workspaceId)
        assertEquals("restored-workspace", restoredObjectiveConcepts.single().workspaceId)
    }

}
