package com.example.data

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AiGenerationService
import com.example.data.local.DraftEntity
import com.example.data.local.EduMiniDatabase
import com.example.data.local.QuestionEntity
import com.example.data.packageimport.InteractivePackageImporter
import com.example.data.repository.EduMiniRepository
import com.example.data.security.ProviderStorage
import com.example.data.workspace.PdfBookSplitter
import com.example.data.workspace.WorkspaceImporter
import com.example.model.AssessmentKind
import com.example.model.AssessmentRecord
import com.example.model.CloudLessonText
import com.example.model.CloudLessonTextChunk
import com.example.model.LessonRef
import com.example.model.LessonTextExtractionStatus
import com.example.model.LessonTextSyncStatus
import com.example.model.QuestionDifficulty
import com.example.model.QuestionItem
import com.example.model.QuestionSourceType
import com.example.model.QuestionType
import com.example.model.TaskType
import kotlinx.coroutines.runBlocking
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
class LessonTextPersistenceAndPoliciesTest {

    private lateinit var context: Context
    private lateinit var db: EduMiniDatabase
    private lateinit var repository: EduMiniRepository

    private val workspaceId = "ws-policy-test"
    private val lesson = LessonRef(
        grade = "G04",
        rootPath = "",
        bookKey = "MATH",
        bookTitle = "الرياضيات",
        subjectKey = "MATH",
        unitKey = "u1",
        unitTitle = "الوحدة الأولى",
        lessonKey = "l1",
        title = "الكسور المتكافئة",
        workspaceId = workspaceId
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
    fun migration32To33PreservesExistingLessonTextAndCreatesChunksAndOutboxTables() {
        val dbName = "migration-32-33-verify.db"
        context.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(32) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS lesson_texts (
                                workspace_id TEXT NOT NULL,
                                grade_key TEXT NOT NULL,
                                book_key TEXT NOT NULL,
                                unit_key TEXT NOT NULL,
                                lesson_key TEXT NOT NULL,
                                lesson_title TEXT NOT NULL,
                                content TEXT NOT NULL,
                                extraction_method TEXT NOT NULL DEFAULT 'manual',
                                source_pages TEXT,
                                source_pdf_hash TEXT NOT NULL DEFAULT '',
                                source_index_sha256 TEXT NOT NULL DEFAULT '',
                                template_id TEXT NOT NULL DEFAULT '',
                                prompt_used TEXT NOT NULL DEFAULT '',
                                response_schema_json TEXT NOT NULL DEFAULT '',
                                content_hash TEXT NOT NULL DEFAULT '',
                                version INTEGER NOT NULL DEFAULT 1,
                                updated_at TEXT NOT NULL,
                                PRIMARY KEY(workspace_id, book_key, unit_key, lesson_key)
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO lesson_texts (
                                workspace_id, grade_key, book_key, unit_key, lesson_key,
                                lesson_title, content, extraction_method, version, updated_at
                            ) VALUES (
                                'ws-mig', 'G04', 'ARAB', 'u1', 'l1',
                                'درس قديم', 'محتوى قبل الترقية', 'manual', 2, '2026-12-01T10:00:00Z'
                            )
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )

        val sqliteDb = helper.writableDatabase
        EduMiniDatabase.MIGRATION_32_33.migrate(sqliteDb)

        sqliteDb.query("SELECT content, extraction_status, missing_pages_json, sync_status, chunk_count FROM lesson_texts WHERE workspace_id = 'ws-mig'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("محتوى قبل الترقية", c.getString(0))
            assertEquals("COMPLETE", c.getString(1))
            assertEquals("[]", c.getString(2))
            assertEquals("LOCAL_ONLY", c.getString(3))
            assertEquals(0, c.getInt(4))
        }

        sqliteDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name IN ('lesson_text_chunks', 'sync_outbox')").use { c ->
            val tables = mutableSetOf<String>()
            while (c.moveToNext()) tables += c.getString(0)
            assertEquals(setOf("lesson_text_chunks", "sync_outbox"), tables)
        }

        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun saveLongLessonTextStoresOrderedChunksEnqueuesOutboxAndReassembles() = runBlocking {
        val longLesson = (1..24).joinToString("\n\n") { idx ->
            "## فقرة $idx\n" + "شرح مفصل للدرس مع أمثلة وتطبيقات عملية تساعد الطالب على الفهم دون فقدان أي نص. ".repeat(40)
        }
        assertTrue("Long lesson must exceed single 36k chunk", longLesson.length > 40_000)

        val saved = repository.saveLessonText(
            workspaceId = workspaceId,
            lesson = lesson,
            content = longLesson,
            extractionMethod = "ai_approved",
            extractionStatus = LessonTextExtractionStatus.COMPLETE.id,
            sourceType = "WORKSPACE_IMAGES"
        )
        assertTrue("Expected >= 2 chunks, got ${saved.chunkCount}", saved.chunkCount >= 2)
        assertEquals(LessonTextSyncStatus.PENDING_UPLOAD.id, saved.syncStatus)

        val chunks = repository.getLessonTextChunksSnapshot(workspaceId, lesson)
        assertEquals(saved.chunkCount, chunks.size)

        val reassembled = repository.getReassembledLessonTextSnapshot(workspaceId, lesson)
        assertNotNull(reassembled)
        assertEquals(longLesson.trim(), reassembled!!.content)

        val outbox = repository.getPendingSyncOutboxItems()
        assertEquals(1, outbox.size)
        assertEquals("lesson_text", outbox.first().entityType)
        assertEquals("UPSERT", outbox.first().operation)
    }

    @Test
    fun approveLessonTextDraftRejectsMalformedJsonAndSavesValidStructuredJson() = runBlocking {
        val dao = db.eduMiniDao()
        dao.insertDraft(
            DraftEntity(
                id = "draft-bad-lt",
                workspaceId = workspaceId,
                gradeKey = "G04",
                bookKey = lesson.bookKey,
                unitKey = lesson.unitKey,
                lessonKey = lesson.lessonKey,
                task = TaskType.LESSON_TEXT.id,
                title = "نص غير صالح",
                provider = "gemini",
                model = "gemini-2.5-flash",
                createdAt = "2026-12-21T08:00:00Z",
                content = "نص حر وليس JSON مطابق للمخطط",
                status = "DRAFT",
                version = 1
            )
        )

        var threwInvalid = false
        try {
            repository.approveDraft("draft-bad-lt")
        } catch (_: IllegalArgumentException) {
            threwInvalid = true
        }
        assertTrue("Malformed LESSON_TEXT JSON must be blocked from approval", threwInvalid)

        val validJson = """
            {
              "title": "الكسور المتكافئة",
              "sourcePages": "10-12",
              "extractionStatus": "PARTIAL",
              "sections": [
                {"heading": "التعريف", "body": "الكسور المتكافئة تمثل نفس الجزء من الكل."}
              ],
              "missingPages": ["12"],
              "warnings": ["الصفحة 12 ضبابية"]
            }
        """.trimIndent()
        dao.insertDraft(
            DraftEntity(
                id = "draft-good-lt",
                workspaceId = workspaceId,
                gradeKey = "G04",
                bookKey = lesson.bookKey,
                unitKey = lesson.unitKey,
                lessonKey = lesson.lessonKey,
                task = TaskType.LESSON_TEXT.id,
                title = "نص الدرس المهيكل",
                provider = "gemini",
                model = "gemini-2.5-flash",
                createdAt = "2026-12-21T08:05:00Z",
                content = validJson,
                status = "DRAFT",
                version = 2
            )
        )

        repository.approveDraft("draft-good-lt")
        val stored = repository.getReassembledLessonTextSnapshot(workspaceId, lesson)
        assertNotNull(stored)
        assertEquals(LessonTextExtractionStatus.PARTIAL.id, stored!!.extractionStatus)
        assertTrue(stored.content.contains("## التعريف"))
        assertTrue(stored.missingPagesJson.contains("12"))
    }

    @Test
    fun importCloudLessonTextsHandlesNewerVersionIdenticalAndConflict() = runBlocking {
        // Save local v1 then v2 so local is at version 2
        repository.saveLessonText(workspaceId, lesson, "محتوى محلي أول", extractionMethod = "manual")
        val localV2 = repository.saveLessonText(workspaceId, lesson, "محتوى محلي ثانٍ أحدث", extractionMethod = "manual")
        assertEquals(2, localV2.version)

        // Remote v1 with different content -> must mark CONFLICT, keep local content
        val olderRemoteMeta = CloudLessonText(
            id = "doc-1",
            userId = "u-1",
            workspaceId = workspaceId,
            gradeKey = "G04",
            bookKey = lesson.bookKey,
            unitKey = lesson.unitKey,
            lessonKey = lesson.lessonKey,
            lessonTitle = lesson.title,
            extractionMethod = "ai_approved",
            extractionStatus = "COMPLETE",
            sourceType = "WORKSPACE_IMAGES",
            contentHash = "1".repeat(64),
            chunkCount = 1,
            version = 1
        )
        val olderChunks = listOf(CloudLessonTextChunk(id = "0", chunkIndex = 0, content = "محتوى سحابي أقدم"))
        val importedConflict = repository.importCloudLessonTextsIntoRoom(workspaceId, listOf(olderRemoteMeta to olderChunks))
        assertEquals(0, importedConflict)
        val afterConflict = repository.getReassembledLessonTextSnapshot(workspaceId, lesson)!!
        assertEquals(LessonTextSyncStatus.CONFLICT.id, afterConflict.syncStatus)
        assertEquals("محتوى محلي ثانٍ أحدث", afterConflict.content)

        // Remote v3 -> must replace local and mark SYNCED
        val newerRemoteMeta = olderRemoteMeta.copy(
            version = 3,
            contentHash = "",
            chunkCount = 2
        )
        val newerChunks = listOf(
            CloudLessonTextChunk(id = "0", chunkIndex = 0, heading = "مقدمة", content = "الجزء الأول السحابي"),
            CloudLessonTextChunk(id = "1", chunkIndex = 1, heading = "خاتمة", content = "الجزء الثاني السحابي")
        )
        val importedNewer = repository.importCloudLessonTextsIntoRoom(workspaceId, listOf(newerRemoteMeta to newerChunks))
        assertEquals(1, importedNewer)
        val afterImport = repository.getReassembledLessonTextSnapshot(workspaceId, lesson)!!
        assertEquals(3, afterImport.version)
        assertEquals(LessonTextSyncStatus.SYNCED.id, afterImport.syncStatus)
        assertEquals("الجزء الأول السحابي\n\nالجزء الثاني السحابي", afterImport.content)
        assertEquals(2, afterImport.chunkCount)
    }

    @Test
    fun repositoryEnforcesLessonQuizSourcePolicyAcrossAssessmentLifecycle() = runBlocking {
        val dao = db.eduMiniDao()
        val unreviewedAi = QuestionEntity(
            id = "q-ai-unreviewed",
            workspaceId = workspaceId,
            gradeKey = "G04",
            bookKey = lesson.bookKey,
            unitKey = lesson.unitKey,
            lessonKey = lesson.lessonKey,
            lessonTitle = lesson.title,
            type = QuestionType.MCQ.id,
            prompt = "ما نصف الثمانية؟",
            optionsJson = """["2","4","6","8"]""",
            correctAnswer = "4",
            rationale = "8 / 2 = 4",
            difficulty = QuestionDifficulty.EASY.id,
            sourcePages = null,
            fingerprint = "fp-1",
            reviewed = false,
            createdAt = "2026-12-21T08:00:00Z",
            sourceType = QuestionSourceType.AI_GENERATED.id
        )
        val approvedAi = unreviewedAi.copy(
            id = "q-ai-reviewed",
            fingerprint = "fp-2",
            reviewed = true
        )
        val bookExtracted = unreviewedAi.copy(
            id = "q-book-reviewed",
            fingerprint = "fp-3",
            reviewed = true,
            sourceType = QuestionSourceType.BOOK_EXTRACTED.id
        )
        dao.insertQuestions(listOf(unreviewedAi, approvedAi, bookExtracted))

        // Unreviewed question must fail createAssessment
        var createRejected = false
        try {
            repository.createAssessment(
                workspaceId = workspaceId,
                title = "اختبار غير مراجع",
                kind = AssessmentKind.QUIZ,
                questionIds = listOf(unreviewedAi.id),
                timeLimitMinutes = 10,
                passScorePercent = 70,
                aiQuestionsOnly = true
            )
        } catch (_: IllegalArgumentException) {
            createRejected = true
        }
        assertTrue("Unreviewed question must be rejected on createAssessment", createRejected)

        // Reviewed AI question succeeds
        val validAssessment = repository.createAssessment(
            workspaceId = workspaceId,
            title = "اختبار معتمد",
            kind = AssessmentKind.QUIZ,
            questionIds = listOf(approvedAi.id),
            timeLimitMinutes = 10,
            passScorePercent = 70,
            aiQuestionsOnly = true
        )
        assertNotNull(validAssessment)

        // Updating aiQuestionsOnly=true assessment to include BOOK_EXTRACTED must fail
        var updateRejected = false
        try {
            repository.updateAssessment(
                assessmentId = validAssessment.id,
                title = "اختبار معتمد",
                kind = AssessmentKind.QUIZ,
                questionIds = listOf(bookExtracted.id),
                timeLimitMinutes = 10,
                passScorePercent = 70,
                proctored = false,
                aiQuestionsOnly = true
            )
        } catch (_: IllegalArgumentException) {
            updateRejected = true
        }
        assertTrue("Book-extracted question must be rejected when aiQuestionsOnly=true", updateRejected)

        // Recording an attempt with invalid question item must fail
        val badQuestionItem = QuestionItem(
            id = bookExtracted.id,
            workspaceId = workspaceId,
            gradeKey = "G04",
            bookKey = lesson.bookKey,
            unitKey = lesson.unitKey,
            lessonKey = lesson.lessonKey,
            lessonTitle = lesson.title,
            type = QuestionType.MCQ,
            prompt = bookExtracted.prompt,
            options = listOf("2", "4", "6", "8"),
            correctAnswer = "4",
            rationale = "8 / 2 = 4",
            difficulty = QuestionDifficulty.EASY,
            sourcePages = null,
            reviewed = true,
            createdAt = bookExtracted.createdAt,
            sourceType = QuestionSourceType.BOOK_EXTRACTED
        )
        var attemptRejected = false
        try {
            repository.recordAssessmentAttempt(
                assessment = validAssessment,
                correctCount = 1,
                totalQuestions = 1,
                scorePercent = 100,
                durationSeconds = 30,
                earnedXp = 10,
                questions = listOf(badQuestionItem)
            )
        } catch (_: IllegalArgumentException) {
            attemptRejected = true
        }
        assertTrue("Attempt with disqualified question must be rejected", attemptRejected)
    }

    @Test
    fun requireParentCanAccessStudentEnforcesExplicitLink() = runBlocking {
        repository.setLinkedStudentIds("parent-1", listOf("student-a"))

        // Allowed student succeeds without throwing
        repository.requireParentCanAccessStudent("parent-1", "student-a")

        // Unlinked student must throw SecurityException
        try {
            repository.requireParentCanAccessStudent("parent-1", "student-b")
            fail("Expected SecurityException for unlinked student")
        } catch (_: SecurityException) {
            assertFalse(false)
        }
    }
}
