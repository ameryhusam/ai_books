package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AiGenerationService
import com.example.data.local.BookEntity
import com.example.data.local.EduMiniDatabase
import com.example.data.local.QuestionEntity
import com.example.data.local.WorkspaceEntity
import com.example.data.packageimport.InteractivePackageImporter
import com.example.data.repository.EduMiniRepository
import com.example.data.repository.QuestionBankEngine
import com.example.data.repository.QuestionBankService
import com.example.data.security.ProviderStorage
import com.example.data.workspace.PdfBookSplitter
import com.example.data.workspace.WorkspaceExporter
import com.example.data.workspace.WorkspaceImporter
import com.example.domain.quiz.LessonQuizSourcePolicy
import com.example.model.LessonRef
import com.example.model.QuestionDifficulty
import com.example.model.QuestionItem
import com.example.model.QuestionSourceType
import com.example.model.QuestionType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LessonPassQuizMembershipTest {

    private lateinit var context: Context
    private lateinit var db: EduMiniDatabase
    private lateinit var repository: EduMiniRepository
    private lateinit var questionBankService: QuestionBankService

    private val lessonOne = LessonRef(
        grade = "G07",
        rootPath = "/tmp/ws",
        bookKey = "SCI",
        bookTitle = "العلوم",
        subjectKey = "SCI",
        unitKey = "unit_1",
        unitTitle = "الوحدة الأولى",
        lessonKey = "lesson_1",
        title = "الحركة"
    )
    private val lessonTwo = lessonOne.copy(lessonKey = "lesson_2", title = "السرعة")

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
        questionBankService = QuestionBankService(db.eduMiniDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    // Group A: Entity & Mapping
    @Test
    fun questionItemAndEntityDefaultIncludedInLessonPassQuizToFalse() = runBlocking {
        val model = sampleQuestion(id = "q-default")
        assertFalse(model.includedInLessonPassQuiz)

        val rawEntity = QuestionEntity(
            id = "q-raw",
            workspaceId = "ws-1",
            gradeKey = "G07",
            bookKey = "SCI",
            unitKey = "unit_1",
            lessonKey = "lesson_1",
            lessonTitle = "الحركة",
            type = QuestionType.MCQ.id,
            prompt = "سؤال تجريبي",
            optionsJson = """["أ","ب"]""",
            correctAnswer = "أ",
            rationale = "تفسير",
            difficulty = QuestionDifficulty.MEDIUM.id,
            sourcePages = "1",
            fingerprint = "fp-raw",
            reviewed = true,
            createdAt = "2026-12-04T00:00:00Z"
        )
        assertFalse(rawEntity.includedInLessonPassQuiz)

        db.eduMiniDao().insertQuestions(listOf(rawEntity))
        val mappedModel = questionBankService.observeQuestions("ws-1").first().first { it.id == "q-raw" }
        assertFalse(mappedModel.includedInLessonPassQuiz)
    }

    @Test
    fun questionRoundTripAndUpdatePreserveIncludedInLessonPassQuizFlag() = runBlocking {
        val dao = db.eduMiniDao()
        val inserted = repository.addManualQuestion(
            workspaceId = "ws-1",
            lesson = lessonOne,
            type = QuestionType.MCQ,
            prompt = "ما وحدة قياس المسافة؟",
            options = listOf("المتر", "الثانية", "الكيلوغرام"),
            correctAnswer = "المتر",
            rationale = "الوحدة الأساسية للطول هي المتر.",
            difficulty = QuestionDifficulty.EASY,
            conceptTag = "القياس"
        )
        assertFalse(inserted.includedInLessonPassQuiz)

        repository.setQuestionIncludedInLessonPassQuiz(inserted.id, true, lessonOne)
        val afterEnable = dao.getQuestionById(inserted.id)
        assertNotNull(afterEnable)
        assertTrue(afterEnable!!.includedInLessonPassQuiz)

        val observed = questionBankService.observeQuestions("ws-1").first()
        assertTrue(observed.first { it.id == inserted.id }.includedInLessonPassQuiz)

        // Editing question text must preserve includedInLessonPassQuiz = true
        repository.updateQuestion(
            questionId = inserted.id,
            type = QuestionType.MCQ,
            prompt = "ما الوحدة الدولية لقياس المسافة؟",
            options = listOf("المتر", "الثانية", "الكيلوغرام"),
            correctAnswer = "المتر",
            rationale = "توضيح محدّث",
            difficulty = QuestionDifficulty.MEDIUM,
            conceptTag = "القياس",
            reviewed = true
        )
        val afterEditEntity = dao.getQuestionById(inserted.id)
        assertNotNull(afterEditEntity)
        assertEquals("ما الوحدة الدولية لقياس المسافة؟", afterEditEntity!!.prompt)
        assertTrue(afterEditEntity.includedInLessonPassQuiz)

        val afterEditModel = repository.observeQuestionsForWorkspace("ws-1").first().first { it.id == inserted.id }
        assertEquals("ما الوحدة الدولية لقياس المسافة؟", afterEditModel.prompt)
        assertTrue(afterEditModel.includedInLessonPassQuiz)
    }

    // Group C: Backup & Workspace Export/Import
    @Test
    fun fullBackupRoundTripPreservesIncludedInLessonPassQuizAndLegacyBackupDefaultsToFalse() = runBlocking {
        val dao = db.eduMiniDao()
        dao.insertWorkspace(
            WorkspaceEntity(
                workspaceId = "ws-backup",
                gradeKey = "G07",
                rootPath = "/tmp/ws-backup",
                title = "مساحة السابع",
                filesCount = 1,
                warningsJson = "[]",
                importedAt = 1000L
            )
        )
        dao.insertBooks(
            listOf(
                BookEntity(
                    workspaceId = "ws-backup",
                    bookKey = "SCI",
                    editionKey = "2026",
                    title = "العلوم",
                    subjectKey = "SCI",
                    componentKey = null,
                    relativePath = "G07/2026/SCI/P01",
                    lessonsCount = 1,
                    partKey = "P01"
                )
            )
        )
        val includedQ = sampleQuestion(
            id = "q-pass-true",
            workspaceId = "ws-backup",
            includedInLessonPassQuiz = true
        ).toTestEntity()
        val excludedQ = sampleQuestion(
            id = "q-pass-false",
            workspaceId = "ws-backup",
            includedInLessonPassQuiz = false
        ).toTestEntity()
        dao.insertQuestions(listOf(includedQ, excludedQ))

        val fullJson = WorkspaceExporter.serializeFullBackup(
            workspaceId = "ws-backup",
            drafts = emptyList(),
            questions = dao.observeQuestionsForWorkspace("ws-backup").first(),
            assessments = emptyList(),
            attempts = emptyList(),
            progress = emptyList(),
            notes = emptyList(),
            studyDays = emptyList(),
            templates = emptyList(),
            workspace = dao.getWorkspaceByIdSnapshot("ws-backup"),
            books = dao.getBooksForWorkspaceSnapshot("ws-backup")
        )

        val parsed = WorkspaceExporter.parseFullBackup(fullJson)
        assertTrue(parsed.questions.first { it.id == "q-pass-true" }.includedInLessonPassQuiz)
        assertFalse(parsed.questions.first { it.id == "q-pass-false" }.includedInLessonPassQuiz)

        // Simulate restoring into a clean database / target workspace
        dao.deleteQuestionsByWorkspace("ws-backup")
        repository.importFullBackupJson(fullJson, "ws-backup", restoreDeviceScopedState = false)

        assertTrue(dao.getQuestionById("q-pass-true")!!.includedInLessonPassQuiz)
        assertFalse(dao.getQuestionById("q-pass-false")!!.includedInLessonPassQuiz)

        // Legacy backup without "includedInLessonPassQuiz" key must deserialize as false
        val legacyJson = fullJson.replace(
            Regex(""",\s*"includedInLessonPassQuiz"\s*:\s*(true|false)"""),
            ""
        ).replace(
            Regex(""""includedInLessonPassQuiz"\s*:\s*(true|false)\s*,\s*"""),
            ""
        )
        assertFalse(legacyJson.contains("includedInLessonPassQuiz"))
        dao.deleteQuestionsByWorkspace("ws-backup")
        repository.importFullBackupJson(legacyJson, "ws-backup", restoreDeviceScopedState = false)

        assertFalse(dao.getQuestionById("q-pass-true")!!.includedInLessonPassQuiz)
        assertFalse(dao.getQuestionById("q-pass-false")!!.includedInLessonPassQuiz)
    }

    @Test
    fun questionBankJsonParserReadsOptionalPassQuizFlagAndDefaultsMissingToFalse() {
        val raw = """
            [
              {
                "type": "MCQ",
                "prompt": "سؤال مضمّن",
                "options": ["أ", "ب"],
                "correctAnswer": "أ",
                "rationale": "تفسير",
                "difficulty": "MEDIUM",
                "includedInLessonPassQuiz": true
              },
              {
                "type": "TRUE_FALSE",
                "prompt": "سؤال بدون الحقل",
                "options": ["صحيح", "خطأ"],
                "correctAnswer": "صحيح",
                "rationale": "تفسير",
                "difficulty": "EASY"
              }
            ]
        """.trimIndent()

        val parsed = QuestionBankEngine.parseQuestionsFromText(
            rawText = raw,
            workspaceId = "ws-1",
            lesson = lessonOne
        )
        assertEquals(2, parsed.size)
        assertTrue(parsed[0].includedInLessonPassQuiz)
        assertFalse(parsed[1].includedInLessonPassQuiz)
    }

    // Group D: Eligibility Policy
    @Test
    fun eligibilityPolicyAcceptsOnlyReviewedAutoGradableNonCheckpointQuestionsWithAnswer() {
        val reviewedBookMcq = sampleQuestion(
            id = "q-book-mcq",
            type = QuestionType.MCQ,
            sourceType = QuestionSourceType.BOOK_EXTRACTED,
            reviewed = true
        )
        val reviewedManualTf = sampleQuestion(
            id = "q-manual-tf",
            type = QuestionType.TRUE_FALSE,
            sourceType = QuestionSourceType.MANUAL,
            options = listOf("صحيح", "خطأ"),
            correctAnswer = "صحيح",
            reviewed = true
        )
        val reviewedAiMcq = sampleQuestion(
            id = "q-ai-mcq",
            type = QuestionType.MCQ,
            sourceType = QuestionSourceType.AI_GENERATED,
            reviewed = true
        )
        val unreviewedMcq = reviewedBookMcq.copy(id = "q-unreviewed", reviewed = false)
        val blankAnswerMcq = reviewedBookMcq.copy(id = "q-blank-answer", correctAnswer = "   ")
        val shortAnswer = reviewedBookMcq.copy(id = "q-short", type = QuestionType.SHORT_ANSWER, options = emptyList())
        val fillBlank = reviewedBookMcq.copy(id = "q-fill", type = QuestionType.FILL_BLANK, options = emptyList())
        val findError = reviewedBookMcq.copy(id = "q-find", type = QuestionType.FIND_ERROR, options = emptyList())
        val correctError = reviewedBookMcq.copy(id = "q-correct", type = QuestionType.CORRECT_ERROR, options = emptyList())
        val checkpointBySource = reviewedBookMcq.copy(
            id = "q-cp-src",
            sourceType = QuestionSourceType.INTERACTIVE_CHECKPOINT
        )
        val checkpointById = reviewedBookMcq.copy(id = "q-int-123")
        val otherLesson = reviewedBookMcq.copy(id = "q-other-lesson", lessonKey = lessonTwo.lessonKey)

        assertTrue(LessonQuizSourcePolicy.isEligibleForLessonPassQuiz(reviewedBookMcq, lessonOne))
        assertTrue(LessonQuizSourcePolicy.isEligibleForLessonPassQuiz(reviewedManualTf, lessonOne))
        assertTrue(LessonQuizSourcePolicy.isEligibleForLessonPassQuiz(reviewedAiMcq, lessonOne))

        assertFalse(LessonQuizSourcePolicy.isEligibleForLessonPassQuiz(unreviewedMcq, lessonOne))
        assertFalse(LessonQuizSourcePolicy.isEligibleForLessonPassQuiz(blankAnswerMcq, lessonOne))
        assertFalse(LessonQuizSourcePolicy.isEligibleForLessonPassQuiz(shortAnswer, lessonOne))
        assertFalse(LessonQuizSourcePolicy.isEligibleForLessonPassQuiz(fillBlank, lessonOne))
        assertFalse(LessonQuizSourcePolicy.isEligibleForLessonPassQuiz(findError, lessonOne))
        assertFalse(LessonQuizSourcePolicy.isEligibleForLessonPassQuiz(correctError, lessonOne))
        assertFalse(LessonQuizSourcePolicy.isEligibleForLessonPassQuiz(checkpointBySource, lessonOne))
        assertFalse(LessonQuizSourcePolicy.isEligibleForLessonPassQuiz(checkpointById, lessonOne))
        assertFalse(LessonQuizSourcePolicy.isEligibleForLessonPassQuiz(otherLesson, lessonOne))
        // Without lesson scoping, otherLesson is still eligible for its own lesson
        assertTrue(LessonQuizSourcePolicy.isEligibleForLessonPassQuiz(otherLesson, targetLesson = null))
    }

    @Test
    fun filterSelectedLessonPassQuizQuestionsDoesNotFallbackAndDropsIneligible() {
        val eligibleUnselected = sampleQuestion(id = "q-1", includedInLessonPassQuiz = false)
        val eligibleSelected = sampleQuestion(id = "q-2", includedInLessonPassQuiz = true)
        val ineligibleSelected = sampleQuestion(
            id = "q-3",
            type = QuestionType.SHORT_ANSWER,
            options = emptyList(),
            includedInLessonPassQuiz = true
        )

        // When none are selected, returns empty (no fallback to eligible book questions)
        assertTrue(
            LessonQuizSourcePolicy.filterSelectedLessonPassQuizQuestions(
                listOf(eligibleUnselected, ineligibleSelected),
                lessonOne
            ).isEmpty()
        )

        val selected = LessonQuizSourcePolicy.filterSelectedLessonPassQuizQuestions(
            listOf(eligibleUnselected, eligibleSelected, ineligibleSelected),
            lessonOne
        )
        assertEquals(listOf("q-2"), selected.map { it.id })
    }

    @Test
    fun repositoryRejectsIneligibleQuestionPassQuizEnableWithoutMutatingDb() = runBlocking {
        val dao = db.eduMiniDao()
        val shortQuestion = sampleQuestion(
            id = "q-short-repo",
            type = QuestionType.SHORT_ANSWER,
            options = emptyList(),
            reviewed = true
        ).toTestEntity()
        dao.insertQuestions(listOf(shortQuestion))

        try {
            repository.setQuestionIncludedInLessonPassQuiz("q-short-repo", true, lessonOne)
            fail("Expected IllegalArgumentException for SHORT_ANSWER pass quiz inclusion")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message.orEmpty().isNotBlank())
        }

        assertFalse(dao.getQuestionById("q-short-repo")!!.includedInLessonPassQuiz)
    }

    private fun sampleQuestion(
        id: String,
        workspaceId: String = "ws-1",
        type: QuestionType = QuestionType.MCQ,
        sourceType: QuestionSourceType = QuestionSourceType.BOOK_EXTRACTED,
        options: List<String> = listOf("أ", "ب"),
        correctAnswer: String = "أ",
        reviewed: Boolean = true,
        includedInLessonPassQuiz: Boolean = false
    ) = QuestionItem(
        id = id,
        workspaceId = workspaceId,
        gradeKey = "G07",
        bookKey = lessonOne.bookKey,
        unitKey = lessonOne.unitKey,
        lessonKey = lessonOne.lessonKey,
        lessonTitle = lessonOne.title,
        type = type,
        prompt = "سؤال $id",
        options = options,
        correctAnswer = correctAnswer,
        rationale = "تفسير",
        difficulty = QuestionDifficulty.MEDIUM,
        sourcePages = "12",
        fingerprint = "fp-$id",
        reviewed = reviewed,
        createdAt = "2026-12-04T00:00:00Z",
        conceptTag = "الحركة",
        sourceType = sourceType,
        includedInLessonPassQuiz = includedInLessonPassQuiz
    )

    private fun QuestionItem.toTestEntity() = QuestionEntity(
        id = id,
        workspaceId = workspaceId,
        gradeKey = gradeKey,
        bookKey = bookKey,
        unitKey = unitKey,
        lessonKey = lessonKey,
        lessonTitle = lessonTitle,
        type = type.id,
        prompt = prompt,
        optionsJson = Json.encodeToString(options),
        correctAnswer = correctAnswer,
        rationale = rationale,
        difficulty = difficulty.id,
        sourcePages = sourcePages,
        fingerprint = fingerprint,
        reviewed = reviewed,
        createdAt = createdAt,
        conceptTag = conceptTag,
        draftId = draftId,
        templateId = templateId,
        promptUsed = promptUsed,
        responseSchemaJson = responseSchemaJson,
        sourceIndexSha256 = sourceIndexSha256,
        sourceType = sourceType.id,
        includedInLessonPassQuiz = includedInLessonPassQuiz
    )
}
