package com.example.data.local

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import kotlinx.coroutines.flow.first
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EduMiniDatabaseFreshSchemaTest {

    @Test
    fun freshDatabaseCreatesCurrentRoomSchemaAndSeedsCurriculumCatalog() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(
            context,
            EduMiniDatabase::class.java
        )
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()

        try {
            val sqlite = database.openHelper.writableDatabase
            assertEquals(34, sqlite.version)
            val draftColumns = buildSet {
                sqlite.query("PRAGMA table_info(generation_drafts)").use { cursor ->
                    while (cursor.moveToNext()) add(cursor.getString(1))
                }
            }
            assertTrue(draftColumns.contains("target_learner_id"))
            val bloomQuestionColumns = buildSet {
                sqlite.query("PRAGMA table_info(questions)").use { cursor ->
                    while (cursor.moveToNext()) add(cursor.getString(1))
                }
            }
            assertTrue(bloomQuestionColumns.contains("cognitive_level"))
            assertTrue(bloomQuestionColumns.contains("rubric_json"))

            val tables = buildSet {
                sqlite.query(
                    "SELECT name FROM sqlite_master WHERE type = 'table'"
                ).use { cursor ->
                    while (cursor.moveToNext()) add(cursor.getString(0))
                }
            }

            assertTrue(tables.contains("workspaces"))
            assertTrue(tables.contains("books"))
            assertTrue(tables.contains("user_accounts"))
            assertTrue(tables.contains("parent_student_links"))
            assertTrue(tables.contains("lesson_text_chunks"))
            assertTrue(tables.contains("sync_outbox"))
            val bookColumns = buildSet {
                sqlite.query("PRAGMA table_info(books)").use { cursor ->
                    while (cursor.moveToNext()) add(cursor.getString(1))
                }
            }
            assertTrue(bookColumns.contains("editionKey"))
            assertTrue(bookColumns.contains("tocPdfPageStart"))
            assertTrue(bookColumns.contains("tocPdfPageEnd"))
            assertTrue(bookColumns.contains("term_key"))
            assertTrue(tables.contains("lessons"))
            assertTrue(tables.contains("curriculum_catalog_entries"))
            assertTrue(tables.contains("curriculum_catalog_aliases"))
            assertTrue(tables.contains("curriculum_subject_components"))
            assertTrue(tables.contains("curriculum_grade_subjects"))
            assertTrue(tables.contains("curriculum_grade_terms"))
            assertTrue(tables.contains("catalog_seed_state"))
            assertTrue(tables.contains("concepts"))
            assertTrue(tables.contains("question_concepts"))
            assertTrue(tables.contains("learning_objectives"))
            assertTrue(tables.contains("objective_concepts"))
            assertTrue(tables.contains("question_responses"))
            val attemptColumns = buildSet {
                sqlite.query("PRAGMA table_info(assessment_attempts)").use { cursor ->
                    while (cursor.moveToNext()) add(cursor.getString(1))
                }
            }
            assertTrue(attemptColumns.contains("grading_status"))
            assertTrue(attemptColumns.contains("pending_review_count"))
            assertTrue(attemptColumns.contains("pending_earned_xp"))
            assertTrue(attemptColumns.contains("pass_score_percent"))
            val responseColumns = buildSet {
                sqlite.query("PRAGMA table_info(question_responses)").use { cursor ->
                    while (cursor.moveToNext()) add(cursor.getString(1))
                }
            }
            assertTrue(responseColumns.contains("ai_suggestion_json"))
            assertTrue(responseColumns.contains("ai_requires_manual_review"))
            assertTrue(responseColumns.contains("concept_ids_snapshot_json"))
            val userAccountColumns = buildSet {
                sqlite.query("PRAGMA table_info(user_accounts)").use { cursor ->
                    while (cursor.moveToNext()) add(cursor.getString(1))
                }
            }
            assertTrue(userAccountColumns.containsAll(setOf(
                "user_id", "role", "display_name", "enrolled_grade_key", "cloud_uid",
                "is_default", "is_active", "created_at", "updated_at"
            )))
            val parentLinkColumns = buildSet {
                sqlite.query("PRAGMA table_info(parent_student_links)").use { cursor ->
                    while (cursor.moveToNext()) add(cursor.getString(1))
                }
            }
            assertTrue(parentLinkColumns.containsAll(setOf(
                "parent_user_id", "student_user_id", "created_at", "created_by"
            )))
            val questionColumns = buildSet {
                sqlite.query("PRAGMA table_info(questions)").use { cursor ->
                    while (cursor.moveToNext()) add(cursor.getString(1))
                }
            }
            assertTrue(questionColumns.contains("included_in_lesson_pass_quiz"))

            val dao = database.eduMiniDao()
            dao.upsertConcept(
                ConceptEntity(
                    id = "concept-math-multiply",
                    workspaceId = "ws-1",
                    conceptKey = "multiplication-facts",
                    title = "حقائق الضرب",
                    description = "فهم نواتج الضرب",
                    sourceEvidence = "7 × 8 = 56",
                    createdAt = "2026-12-02T00:00:00Z"
                )
            )
            assertEquals(1, dao.approveConcept("concept-math-multiply", "2026-12-02T00:01:00Z", "teacher-1"))
            dao.insertQuestionConceptMappings(
                listOf(QuestionConceptEntity("ws-1", "q-1", "concept-math-multiply", "2026-12-02T00:01:00Z", "teacher-1"))
            )
            assertEquals(listOf("concept-math-multiply"), dao.getApprovedConceptIdsForQuestion("q-1"))
            dao.insertQuestionResponses(
                listOf(
                    QuestionResponseEntity(
                        id = "qr-1",
                        workspaceId = "ws-1",
                        userId = "student-1",
                        questionId = "q-1",
                        attemptGroupId = "attempt-1",
                        sourceMode = "timed_assessment",
                        responseText = "54",
                        conceptIdsSnapshotJson = """["concept-math-multiply"]""",
                        conceptTagSnapshot = "حقائق الضرب",
                        maxPoints = 1.0,
                        gradingStatus = "PENDING_REVIEW",
                        submittedAt = "2026-12-02T00:02:00Z",
                        updatedAt = "2026-12-02T00:02:00Z"
                    )
                )
            )
            assertNotNull(dao.getQuestionResponse("qr-1"))

            val math = database.curriculumCatalogDao().getEntry("SUBJECT", "MATH")
            assertNotNull(math)
            assertEquals("الرياضيات", math?.canonicalName)
            assertTrue(database.curriculumCatalogDao().getComponentsForSubject("ENG").map { it.catalogKey }.toSet().containsAll(setOf("COURSE", "WORKBOOK")))
            assertTrue(database.curriculumCatalogDao().getComponentsForSubject("SCI").isEmpty())
            database.curriculumCatalogDao().registerCustomComponent("ENG", "READING", "قارئ إضافي")
            assertTrue(
                database.curriculumCatalogDao().getComponentsForSubject("ENG").map { it.catalogKey }.toSet()
                    .containsAll(setOf("COURSE", "WORKBOOK", "READING"))
            )
            assertTrue(database.curriculumCatalogDao().getComponentsForSubject("SCI").isEmpty())

            dao.deleteQuestionGraph("q-1")
            assertNull(dao.getQuestionResponse("qr-1"))
            assertTrue(dao.observeQuestionConceptMappingsForWorkspace("ws-1").first().isEmpty())
            assertNotNull(dao.getConcept("concept-math-multiply"))
            dao.deleteWorkspaceGraph("ws-1")
            assertTrue(dao.observeConcepts("ws-1").first().isEmpty())

            // Verify user_accounts + parent_student_links CRUD and FK cascade delete
            dao.upsertUserAccounts(
                listOf(
                    UserAccountEntity(
                        userId = "parent_1",
                        role = UserAccountEntity.ROLE_PARENT,
                        displayName = "ولي أمر 1",
                        isDefault = false,
                        createdAt = "2026-12-02T00:00:00Z",
                        updatedAt = "2026-12-02T00:00:00Z"
                    ),
                    UserAccountEntity(
                        userId = "student_1",
                        role = UserAccountEntity.ROLE_LEARNER,
                        displayName = "طالب 1",
                        enrolledGradeKey = "G07",
                        isDefault = false,
                        createdAt = "2026-12-02T00:00:00Z",
                        updatedAt = "2026-12-02T00:00:00Z"
                    )
                )
            )
            dao.insertParentStudentLinks(
                listOf(
                    ParentStudentLinkEntity(
                        parentUserId = "parent_1",
                        studentUserId = "student_1",
                        createdAt = "2026-12-02T00:00:00Z",
                        createdBy = "admin"
                    )
                )
            )
            assertEquals(listOf("student_1"), dao.getLinkedStudentIdsSnapshot("parent_1"))
            dao.deleteNonDefaultUserAccount("parent_1")
            assertTrue(dao.getLinkedStudentIdsSnapshot("parent_1").isEmpty())
            assertTrue(dao.observeAllParentStudentLinks().first().isEmpty())
        } finally {
            database.close()
        }
    }
    @Test
    fun migration2627PreservesExistingAssessmentAttemptAndAddsReviewDefaults() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase("migration-26-27-test.db")
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name("migration-26-27-test.db")
                .callback(object : SupportSQLiteOpenHelper.Callback(26) {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE assessment_attempts (id TEXT NOT NULL PRIMARY KEY, score_percent INTEGER NOT NULL)")
                        db.execSQL("INSERT INTO assessment_attempts (id, score_percent) VALUES ('legacy-attempt', 82)")
                    }
                    override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        try {
            val db = helper.writableDatabase
            EduMiniDatabase.MIGRATION_26_27.migrate(db)
            db.query("SELECT score_percent, grading_status, pending_review_count, pending_earned_xp, pass_score_percent FROM assessment_attempts WHERE id = 'legacy-attempt'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(82, cursor.getInt(0))
                assertEquals("FINALIZED", cursor.getString(1))
                assertEquals(0, cursor.getInt(2))
                assertEquals(0, cursor.getInt(3))
                assertEquals(60, cursor.getInt(4))
            }
            db.query("SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'question_responses'").use { cursor ->
                assertTrue(cursor.moveToFirst())
            }
        } finally {
            helper.close()
            context.deleteDatabase("migration-26-27-test.db")
        }
    }


    @Test
    fun migration2627CreatesTablesAndIndexesMatchingFreshRoomSchema() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-26-27-full-test.db"
        context.deleteDatabase(name)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(26) {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        db.execSQL("""
                            CREATE TABLE assessment_attempts (
                                id TEXT NOT NULL PRIMARY KEY,
                                score_percent INTEGER NOT NULL
                            )
                        """.trimIndent())
                        db.execSQL("INSERT INTO assessment_attempts (id, score_percent) VALUES ('legacy-attempt', 82)")
                    }
                    override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        try {
            val db = helper.writableDatabase
            EduMiniDatabase.MIGRATION_26_27.migrate(db)
            val tables = buildSet {
                db.query("SELECT name FROM sqlite_master WHERE type='table'").use { cursor ->
                    while (cursor.moveToNext()) add(cursor.getString(0))
                }
            }
            assertTrue(tables.containsAll(setOf("concepts", "question_concepts", "question_responses")))
            val indexes = buildSet {
                db.query("SELECT name FROM sqlite_master WHERE type='index'").use { cursor ->
                    while (cursor.moveToNext()) add(cursor.getString(0))
                }
            }
            assertTrue(indexes.containsAll(setOf(
                "idx_concepts_workspace", "idx_concepts_workspace_key",
                "idx_question_concepts_workspace", "idx_question_concepts_concept",
                "idx_question_responses_workspace_status", "idx_question_responses_user",
                "idx_question_responses_assessment", "idx_question_responses_attempt_question"
            )))
            val assessmentColumns = buildSet {
                db.query("PRAGMA table_info(assessment_attempts)").use { cursor ->
                    while (cursor.moveToNext()) add(cursor.getString(1))
                }
            }
            assertTrue(assessmentColumns.containsAll(setOf(
                "grading_status", "pending_review_count", "pending_earned_xp", "pass_score_percent"
            )))
        } finally {
            helper.close()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun learningObjectivesAndConceptLinksAreStoredWithoutDuplicates() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = database.eduMiniDao()
            dao.upsertConcept(
                ConceptEntity(
                    id = "concept-multiply",
                    workspaceId = "ws-1",
                    conceptKey = "multiply",
                    title = "الضرب",
                    description = "جمع متكرر",
                    sourceEvidence = "7 × 8",
                    reviewStatus = "APPROVED",
                    createdAt = "2026-12-03T00:00:00Z",
                    approvedAt = "2026-12-03T00:01:00Z",
                    approvedBy = "teacher-1"
                )
            )
            val objective = LearningObjectiveEntity(
                id = "objective-multiply",
                workspaceId = "ws-1",
                bookKey = "MATH",
                unitKey = "unit-1",
                lessonKey = "lesson-1",
                objectiveKey = "represent_multiplication",
                title = "يمثل الضرب",
                description = "تمثيل الضرب بجمع متكرر",
                performanceIndicator = "يكتب مجموعاً متكرراً مكافئاً",
                cognitiveLevel = "تطبيق",
                sourceEvidence = "مثال 7 × 8",
                reviewStatus = "APPROVED",
                createdAt = "2026-12-03T00:00:00Z",
                approvedAt = "2026-12-03T00:01:00Z",
                approvedBy = "teacher-1"
            )
            dao.upsertLearningObjective(objective)
            val mapping = ObjectiveConceptEntity(
                workspaceId = "ws-1",
                objectiveId = objective.id,
                conceptId = "concept-multiply",
                approvedAt = "2026-12-03T00:01:00Z",
                approvedBy = "teacher-1"
            )
            dao.insertObjectiveConceptMappings(listOf(mapping, mapping))

            assertEquals(listOf(objective), dao.getLearningObjectivesForLesson("ws-1", "MATH", "unit-1", "lesson-1"))
            assertEquals(1, dao.observeObjectiveConceptMappingsForLesson("ws-1", "MATH", "unit-1", "lesson-1").first().size)
        } finally {
            database.close()
        }
    }

    @Test
    fun migration2829CreatesLearningMapTablesAndIndexes() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-28-29-test.db"
        context.deleteDatabase(name)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(28) {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE workspaces (workspaceId TEXT NOT NULL PRIMARY KEY)")
                    }
                    override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        try {
            val db = helper.writableDatabase
            EduMiniDatabase.MIGRATION_28_29.migrate(db)
            val tables = buildSet {
                db.query("SELECT name FROM sqlite_master WHERE type='table'").use { cursor ->
                    while (cursor.moveToNext()) add(cursor.getString(0))
                }
            }
            assertTrue(tables.containsAll(setOf("learning_objectives", "objective_concepts")))
            val indexes = buildSet {
                db.query("SELECT name FROM sqlite_master WHERE type='index'").use { cursor ->
                    while (cursor.moveToNext()) add(cursor.getString(0))
                }
            }
            assertTrue(indexes.containsAll(setOf(
                "idx_learning_objectives_lesson",
                "idx_learning_objectives_lesson_key",
                "idx_objective_concepts_workspace",
                "idx_objective_concepts_concept"
            )))
        } finally {
            helper.close()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun migration2728CreatesUserAccountsAndParentLinksTablesMatchingSchema() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-27-28-test.db"
        context.deleteDatabase(name)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(27) {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE workspaces (workspaceId TEXT NOT NULL PRIMARY KEY)")
                    }
                    override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        try {
            val db = helper.writableDatabase
            EduMiniDatabase.MIGRATION_27_28.migrate(db)
            val tables = buildSet {
                db.query("SELECT name FROM sqlite_master WHERE type='table'").use { cursor ->
                    while (cursor.moveToNext()) add(cursor.getString(0))
                }
            }
            assertTrue(tables.containsAll(setOf("user_accounts", "parent_student_links")))
            val indexes = buildSet {
                db.query("SELECT name FROM sqlite_master WHERE type='index'").use { cursor ->
                    while (cursor.moveToNext()) add(cursor.getString(0))
                }
            }
            assertTrue(indexes.containsAll(setOf(
                "idx_user_accounts_role",
                "idx_user_accounts_grade",
                "idx_parent_links_parent",
                "idx_parent_links_student"
            )))
        } finally {
            helper.close()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun persistApprovedObjectivesRollsBackObjectiveInsertAndDraftStatusOnFailure() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = database.eduMiniDao()
            dao.insertDraft(
                DraftEntity(
                    id = "draft-objectives",
                    workspaceId = "ws-atomic",
                    gradeKey = "G07",
                    bookKey = "MATH",
                    unitKey = "unit-1",
                    lessonKey = "lesson-1",
                    task = "LEARNING_OBJECTIVES",
                    title = "أهداف الدرس",
                    provider = "test",
                    model = "test",
                    createdAt = "2026-12-04T00:00:00Z",
                    content = "{}",
                    status = "DRAFT"
                )
            )
            database.openHelper.writableDatabase.execSQL(
                """
                CREATE TRIGGER abort_learning_objective_insert
                BEFORE INSERT ON learning_objectives
                BEGIN
                    SELECT RAISE(ABORT, 'forced objective insert failure');
                END
                """.trimIndent()
            )
            val objective = LearningObjectiveEntity(
                id = "objective-atomic",
                workspaceId = "ws-atomic",
                bookKey = "MATH",
                unitKey = "unit-1",
                lessonKey = "lesson-1",
                objectiveKey = "objective-1",
                title = "يحدد الفكرة",
                description = "تحديد الفكرة الرئيسة",
                performanceIndicator = "يحدد الفكرة بدقة",
                cognitiveLevel = "فهم",
                sourceEvidence = "نص الدرس",
                createdAt = "2026-12-04T00:00:00Z"
            )

            try {
                dao.persistApprovedObjectives("draft-objectives", listOf(objective))
                fail("Expected objective insert trigger to abort the transaction")
            } catch (expected: Exception) {
                // SQLite trigger failure must roll back both the objective and draft status.
            }

            assertEquals("DRAFT", dao.getDraftById("draft-objectives")?.status)
            assertTrue(
                dao.getLearningObjectivesForLesson("ws-atomic", "MATH", "unit-1", "lesson-1").isEmpty()
            )
        } finally {
            database.close()
        }
    }

    @Test
    fun persistApprovedConceptMapRollsBackConceptAndDraftStatusWhenMappingInsertFails() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = database.eduMiniDao()
            dao.insertDraft(
                DraftEntity(
                    id = "draft-concepts",
                    workspaceId = "ws-atomic",
                    gradeKey = "G07",
                    bookKey = "MATH",
                    unitKey = "unit-1",
                    lessonKey = "lesson-1",
                    task = "CONCEPT_MAP",
                    title = "خريطة المفاهيم",
                    provider = "test",
                    model = "test",
                    createdAt = "2026-12-04T00:00:00Z",
                    content = "{}",
                    status = "DRAFT"
                )
            )
            val objective = LearningObjectiveEntity(
                id = "objective-existing",
                workspaceId = "ws-atomic",
                bookKey = "MATH",
                unitKey = "unit-1",
                lessonKey = "lesson-1",
                objectiveKey = "objective-existing",
                title = "يشرح المفهوم",
                description = "شرح المفهوم",
                performanceIndicator = "يشرح بدقة",
                cognitiveLevel = "فهم",
                sourceEvidence = "نص الدرس",
                reviewStatus = "APPROVED",
                createdAt = "2026-12-03T00:00:00Z",
                approvedAt = "2026-12-03T00:01:00Z",
                approvedBy = "teacher-1"
            )
            dao.upsertLearningObjective(objective)
            database.openHelper.writableDatabase.execSQL(
                """
                CREATE TRIGGER abort_objective_concept_insert
                BEFORE INSERT ON objective_concepts
                BEGIN
                    SELECT RAISE(ABORT, 'forced objective concept insert failure');
                END
                """.trimIndent()
            )
            val concept = ConceptEntity(
                id = "concept-atomic",
                workspaceId = "ws-atomic",
                conceptKey = "concept-atomic",
                title = "المفهوم",
                description = "وصف المفهوم",
                sourceEvidence = "دليل من الدرس",
                createdAt = "2026-12-04T00:00:00Z"
            )
            val mapping = ObjectiveConceptEntity(
                workspaceId = "ws-atomic",
                objectiveId = objective.id,
                conceptId = concept.id,
                approvedAt = "2026-12-04T00:01:00Z",
                approvedBy = "teacher-1"
            )

            try {
                dao.persistApprovedConceptMap("draft-concepts", listOf(concept), listOf(mapping))
                fail("Expected objective-concept mapping trigger to abort the transaction")
            } catch (expected: Exception) {
                // The preceding concept upsert and draft status update must be rolled back too.
            }

            assertEquals("DRAFT", dao.getDraftById("draft-concepts")?.status)
            assertNull(dao.getConcept(concept.id))
            assertTrue(dao.observeObjectiveConceptMappingsForWorkspace("ws-atomic").first().isEmpty())
            assertEquals(objective, dao.getLearningObjectiveByKey(
                "ws-atomic", "MATH", "unit-1", "lesson-1", "objective-existing"
            ))
        } finally {
            database.close()
        }
    }

    @Test
    fun migration2930PreservesExistingQuestionsAndRelatedTablesWithDefaultPassQuizFalse() {
        val dbName = "migration-29-30-test.db"
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(dbName)
        val schemaDir = listOf(
            java.io.File("schemas/com.example.data.local.EduMiniDatabase"),
            java.io.File("app/schemas/com.example.data.local.EduMiniDatabase")
        ).first { it.isDirectory }
        val schema29Raw = java.io.File(schemaDir, "29.json").readText(Charsets.UTF_8)
        val schema30Raw = java.io.File(schemaDir, "30.json").readText(Charsets.UTF_8)
        val schema29Db = Json.parseToJsonElement(schema29Raw).jsonObject["database"]!!.jsonObject
        val schema30Db = Json.parseToJsonElement(schema30Raw).jsonObject["database"]!!.jsonObject
        assertEquals(29, schema29Db["version"]!!.jsonPrimitive.content.toInt())
        assertEquals(30, schema30Db["version"]!!.jsonPrimitive.content.toInt())

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(29) {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        schema29Db["entities"]!!.jsonArray.forEach { entityEl ->
                            val entityObj = entityEl.jsonObject
                            val tableName = entityObj["tableName"]!!.jsonPrimitive.content
                            val createSql = entityObj["createSql"]!!.jsonPrimitive.content
                                .replace("\${TABLE_NAME}", tableName)
                            db.execSQL(createSql)
                            entityObj["indices"]?.jsonArray?.forEach { idxEl ->
                                val idxSql = idxEl.jsonObject["createSql"]!!.jsonPrimitive.content
                                    .replace("\${TABLE_NAME}", tableName)
                                db.execSQL(idxSql)
                            }
                        }
                        db.execSQL(
                            """
                            INSERT INTO workspaces (workspaceId, gradeKey, rootPath, title, filesCount, warningsJson, importedAt)
                            VALUES ('ws-29', 'G07', '/tmp/ws', 'مساحة سابع', 1, '[]', 1000)
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO books (workspaceId, bookKey, editionKey, title, subjectKey, componentKey, relativePath, lessonsCount, coverPath, sourcePdfPath, partKey, offset, approvalStatus, requiresReview, totalPdfPages, sourceFileName, sourceSha256, sourceReviewStatus)
                            VALUES ('ws-29', 'SCI', '2026', 'العلوم', 'SCI', NULL, 'G07/2026/SCI/P01', 1, NULL, NULL, 'P01', 0, 'APPROVED', 0, 10, NULL, NULL, 'VERIFIED')
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO questions (id, workspace_id, grade_key, book_key, unit_key, lesson_key, lesson_title, type, prompt, options_json, correct_answer, rationale, difficulty, source_pages, fingerprint, reviewed, created_at, concept_tag, draft_id, template_id, prompt_used, response_schema_json, source_index_sha256, source_type)
                            VALUES ('q-legacy-29', 'ws-29', 'G07', 'SCI', 'u1', 'l1', 'الدرس الأول', 'MCQ', 'ما وحدة الكتلة؟', '["كغم","متر"]', 'كغم', 'وحدة دولية', 'MEDIUM', '10', 'fp-29', 1, '2026-12-01T00:00:00Z', 'الكتلة', '', '', '', '', '', 'BOOK_EXTRACTED')
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        try {
            val db = helper.writableDatabase
            EduMiniDatabase.MIGRATION_29_30.migrate(db)

            db.query("SELECT id, prompt, reviewed, source_type, included_in_lesson_pass_quiz FROM questions WHERE id = 'q-legacy-29'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("q-legacy-29", cursor.getString(0))
                assertEquals("ما وحدة الكتلة؟", cursor.getString(1))
                assertEquals(1, cursor.getInt(2))
                assertEquals("BOOK_EXTRACTED", cursor.getString(3))
                assertEquals(0, cursor.getInt(4))
            }
            db.query("SELECT title FROM books WHERE workspaceId = 'ws-29' AND bookKey = 'SCI'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("العلوم", cursor.getString(0))
            }
            db.query("SELECT title FROM workspaces WHERE workspaceId = 'ws-29'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("مساحة سابع", cursor.getString(0))
            }

            // Verify migrated questions columns match exported 30.json schema
            val actualQuestionColumns = buildSet {
                db.query("PRAGMA table_info(questions)").use { cursor ->
                    while (cursor.moveToNext()) add(cursor.getString(1))
                }
            }
            val expectedQuestionColumns = schema30Db["entities"]!!.jsonArray
                .first { it.jsonObject["tableName"]!!.jsonPrimitive.content == "questions" }
                .jsonObject["fields"]!!.jsonArray
                .map { it.jsonObject["columnName"]!!.jsonPrimitive.content }
                .toSet()
            assertEquals(expectedQuestionColumns, actualQuestionColumns)
        } finally {
            helper.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun migration22To30PreservesLegacyDataAndMatchesSchema30() {
        val dbName = "migration-22-30-chained-test.db"
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(dbName)
        val schemaDir = listOf(
            java.io.File("schemas/com.example.data.local.EduMiniDatabase"),
            java.io.File("app/schemas/com.example.data.local.EduMiniDatabase")
        ).first { it.isDirectory }
        val schema22Db = Json.parseToJsonElement(
            java.io.File(schemaDir, "22.json").readText(Charsets.UTF_8)
        ).jsonObject["database"]!!.jsonObject
        val schema30Db = Json.parseToJsonElement(
            java.io.File(schemaDir, "30.json").readText(Charsets.UTF_8)
        ).jsonObject["database"]!!.jsonObject
        assertEquals(22, schema22Db["version"]!!.jsonPrimitive.content.toInt())
        assertEquals(30, schema30Db["version"]!!.jsonPrimitive.content.toInt())

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(22) {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        schema22Db["entities"]!!.jsonArray.forEach { entityEl ->
                            val entityObj = entityEl.jsonObject
                            val tableName = entityObj["tableName"]!!.jsonPrimitive.content
                            val createSql = entityObj["createSql"]!!.jsonPrimitive.content
                                .replace("\${TABLE_NAME}", tableName)
                            db.execSQL(createSql)
                            entityObj["indices"]?.jsonArray?.forEach { idxEl ->
                                val idxSql = idxEl.jsonObject["createSql"]!!.jsonPrimitive.content
                                    .replace("\${TABLE_NAME}", tableName)
                                db.execSQL(idxSql)
                            }
                        }
                        db.execSQL(
                            """
                            INSERT INTO workspaces (workspaceId, gradeKey, rootPath, title, filesCount, warningsJson, importedAt)
                            VALUES ('ws-22', 'G06', '/tmp/ws22', 'مساحة سادس', 2, '[]', 2000)
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO books (workspaceId, bookKey, editionKey, title, subjectKey, componentKey, relativePath, lessonsCount, coverPath, sourcePdfPath, partKey, offset, approvalStatus, requiresReview, totalPdfPages, sourceFileName, sourceSha256, sourceReviewStatus)
                            VALUES ('ws-22', 'MATH', '2026', 'الرياضيات', 'MATH', NULL, 'G06/2026/MATH/P01', 1, NULL, NULL, 'P01', 1, 'APPROVED', 0, 20, NULL, NULL, 'VERIFIED')
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO questions (id, workspace_id, grade_key, book_key, unit_key, lesson_key, lesson_title, type, prompt, options_json, correct_answer, rationale, difficulty, source_pages, fingerprint, reviewed, created_at, concept_tag, draft_id, template_id, prompt_used, response_schema_json, source_index_sha256)
                            VALUES ('q-22', 'ws-22', 'G06', 'MATH', 'u1', 'l1', 'الدرس الأول', 'MCQ', 'ناتج ٣×٤؟', '["12","7"]', '12', 'ضرب أساسي', 'EASY', '5', 'fp-22', 1, '2026-10-01T00:00:00Z', 'الضرب', '', '', '', '', '')
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        try {
            val db = helper.writableDatabase
            listOf(
                EduMiniDatabase.MIGRATION_22_23,
                EduMiniDatabase.MIGRATION_23_24,
                EduMiniDatabase.MIGRATION_24_25,
                EduMiniDatabase.MIGRATION_25_26,
                EduMiniDatabase.MIGRATION_26_27,
                EduMiniDatabase.MIGRATION_27_28,
                EduMiniDatabase.MIGRATION_28_29,
                EduMiniDatabase.MIGRATION_29_30
            ).forEach { migration ->
                migration.migrate(db)
            }

            db.query("SELECT id, prompt, source_type, included_in_lesson_pass_quiz FROM questions WHERE id = 'q-22'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("q-22", cursor.getString(0))
                assertEquals("ناتج ٣×٤؟", cursor.getString(1))
                assertEquals("LEGACY_UNKNOWN", cursor.getString(2))
                assertEquals(0, cursor.getInt(3))
            }

            schema30Db["entities"]!!.jsonArray.forEach { entityEl ->
                val entityObj = entityEl.jsonObject
                val tableName = entityObj["tableName"]!!.jsonPrimitive.content
                val expectedColumns = entityObj["fields"]!!.jsonArray
                    .map { it.jsonObject["columnName"]!!.jsonPrimitive.content }
                    .toSet()
                val actualColumns = buildSet {
                    db.query("PRAGMA table_info($tableName)").use { cursor ->
                        while (cursor.moveToNext()) add(cursor.getString(1))
                    }
                }
                assertEquals("Column mismatch on table $tableName after 22->30 chained migration", expectedColumns, actualColumns)
            }
        } finally {
            helper.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun migration30To31PreservesExistingDraftsWithDefaultEmptyTargetLearnerId() {
        val dbName = "migration-30-31-test.db"
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(dbName)
        val schemaDir = listOf(
            java.io.File("schemas/com.example.data.local.EduMiniDatabase"),
            java.io.File("app/schemas/com.example.data.local.EduMiniDatabase")
        ).first { it.isDirectory }
        val schema30Db = Json.parseToJsonElement(
            java.io.File(schemaDir, "30.json").readText(Charsets.UTF_8)
        ).jsonObject["database"]!!.jsonObject

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(30) {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        schema30Db["entities"]!!.jsonArray.forEach { entityEl ->
                            val entityObj = entityEl.jsonObject
                            val tableName = entityObj["tableName"]!!.jsonPrimitive.content
                            val createSql = entityObj["createSql"]!!.jsonPrimitive.content
                                .replace("\${TABLE_NAME}", tableName)
                            db.execSQL(createSql)
                            entityObj["indices"]?.jsonArray?.forEach { idxEl ->
                                val idxSql = idxEl.jsonObject["createSql"]!!.jsonPrimitive.content
                                    .replace("\${TABLE_NAME}", tableName)
                                db.execSQL(idxSql)
                            }
                        }
                        db.execSQL(
                            """
                            INSERT INTO generation_drafts (id, workspace_id, grade_key, book_key, unit_key, lesson_key, task, title, provider, model, created_at, content, status, version)
                            VALUES ('draft-30', 'ws-30', 'G07', 'SCI', 'u1', 'l1', 'explanation', 'شرح', 'GEMINI', 'gemini-2.5-flash', '2026-12-01T00:00:00Z', 'نص شرح قديم', 'PUBLISHED', 1)
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        try {
            val db = helper.writableDatabase
            EduMiniDatabase.MIGRATION_30_31.migrate(db)

            db.query("SELECT id, content, status, target_learner_id FROM generation_drafts WHERE id = 'draft-30'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("draft-30", cursor.getString(0))
                assertEquals("نص شرح قديم", cursor.getString(1))
                assertEquals("PUBLISHED", cursor.getString(2))
                assertEquals("", cursor.getString(3))
            }
        } finally {
            helper.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun migration31To32PreservesExistingQuestionsWithDefaultEmptyBloomAndRubric() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_31_32_test_${System.nanoTime()}.db"
        val schemaJson = java.io.File("schemas/com.example.data.local.EduMiniDatabase/31.json").let { f ->
            if (f.exists()) f.readText()
            else java.io.File("app/schemas/com.example.data.local.EduMiniDatabase/31.json").readText()
        }
        val root = kotlinx.serialization.json.Json.parseToJsonElement(schemaJson).jsonObject
        val entities = root["database"]!!.jsonObject["entities"]!!.jsonArray
        val helper = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory().create(
            androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(31) {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        entities.forEach { el ->
                            val entityObj = el.jsonObject
                            val tableName = entityObj["tableName"]!!.jsonPrimitive.content
                            val createSql = entityObj["createSql"]!!.jsonPrimitive.content
                                .replace("\${TABLE_NAME}", tableName)
                            db.execSQL(createSql)
                            entityObj["indices"]?.jsonArray?.forEach { idxEl ->
                                val idxSql = idxEl.jsonObject["createSql"]!!.jsonPrimitive.content
                                    .replace("\${TABLE_NAME}", tableName)
                                db.execSQL(idxSql)
                            }
                        }
                        db.execSQL(
                            """
                            INSERT INTO questions (id, workspace_id, grade_key, book_key, unit_key, lesson_key, lesson_title, type, prompt, options_json, correct_answer, rationale, difficulty, fingerprint, reviewed, created_at, concept_tag)
                            VALUES ('q-31', 'ws-31', 'G07', 'SCI', 'u1', 'l1', 'الخلية', 'mcq', 'ما وحدة البناء؟', '["الخلية","الذرة"]', 'الخلية', 'تعريف', 'easy', 'fp-31', 1, '2026-12-01T00:00:00Z', 'الخلية')
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        try {
            val db = helper.writableDatabase
            EduMiniDatabase.MIGRATION_31_32.migrate(db)

            db.query("SELECT id, prompt, cognitive_level, rubric_json FROM questions WHERE id = 'q-31'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("q-31", cursor.getString(0))
                assertEquals("ما وحدة البناء؟", cursor.getString(1))
                assertEquals("", cursor.getString(2))
                assertEquals("", cursor.getString(3))
            }
        } finally {
            helper.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun migration33To34BackfillsBookTermsAddsCatalogTablesAndSeedsOnce() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_33_34_test_${System.nanoTime()}.db"
        context.deleteDatabase(dbName)
        val schemaDir = listOf(
            java.io.File("schemas/com.example.data.local.EduMiniDatabase"),
            java.io.File("app/schemas/com.example.data.local.EduMiniDatabase")
        ).first { it.isDirectory }
        val schema31Db = Json.parseToJsonElement(
            java.io.File(schemaDir, "31.json").readText(Charsets.UTF_8)
        ).jsonObject["database"]!!.jsonObject
        val schema34Db = Json.parseToJsonElement(
            java.io.File(schemaDir, "34.json").readText(Charsets.UTF_8)
        ).jsonObject["database"]!!.jsonObject

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(31) {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        schema31Db["entities"]!!.jsonArray.forEach { el ->
                            val entityObj = el.jsonObject
                            val tableName = entityObj["tableName"]!!.jsonPrimitive.content
                            val createSql = entityObj["createSql"]!!.jsonPrimitive.content
                                .replace("\${TABLE_NAME}", tableName)
                            db.execSQL(createSql)
                            entityObj["indices"]?.jsonArray?.forEach { idxEl ->
                                val idxSql = idxEl.jsonObject["createSql"]!!.jsonPrimitive.content
                                    .replace("\${TABLE_NAME}", tableName)
                                db.execSQL(idxSql)
                            }
                        }
                        db.execSQL(
                            """
                            INSERT INTO books (workspaceId, bookKey, editionKey, title, subjectKey, relativePath, lessonsCount, partKey)
                            VALUES
                                ('ws-33', 'MATH_P01', '2026', 'الرياضيات ج1', 'MATH', 'G07/2026/MATH/P01', 1, 'P01'),
                                ('ws-33', 'MATH_P02', '2026', 'الرياضيات ج2', 'MATH', 'G07/2026/MATH/P02', 1, 'P02'),
                                ('ws-33', 'SCI_BOTH', '2026', 'العلوم', 'SCI', 'G07/2026/SCI/BOTH', 2, 'BOTH')
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        try {
            val db = helper.writableDatabase
            EduMiniDatabase.MIGRATION_31_32.migrate(db)
            EduMiniDatabase.MIGRATION_32_33.migrate(db)
            EduMiniDatabase.MIGRATION_33_34.migrate(db)

            val termsByBook = buildMap {
                db.query("SELECT bookKey, term_key FROM books WHERE workspaceId = 'ws-33'").use { cursor ->
                    while (cursor.moveToNext()) {
                        put(cursor.getString(0), if (cursor.isNull(1)) null else cursor.getString(1))
                    }
                }
            }
            assertEquals("TERM_1", termsByBook["MATH_P01"])
            assertEquals("TERM_2", termsByBook["MATH_P02"])
            assertNull(termsByBook["SCI_BOTH"])

            schema34Db["entities"]!!.jsonArray.forEach { entityEl ->
                val entityObj = entityEl.jsonObject
                val tableName = entityObj["tableName"]!!.jsonPrimitive.content
                val expectedColumns = entityObj["fields"]!!.jsonArray
                    .map { it.jsonObject["columnName"]!!.jsonPrimitive.content }
                    .toSet()
                val actualColumns = buildSet {
                    db.query("PRAGMA table_info($tableName)").use { cursor ->
                        while (cursor.moveToNext()) add(cursor.getString(1))
                    }
                }
                assertEquals("Column mismatch on table $tableName after 33->34 migration", expectedColumns, actualColumns)
            }

            db.query("SELECT COUNT(*) FROM curriculum_catalog_entries WHERE kind = 'TERM'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(2, cursor.getInt(0))
            }
            db.query("SELECT applied_version FROM catalog_seed_state WHERE seed_key = 'builtin_catalog'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1, cursor.getInt(0))
            }
        } finally {
            helper.close()
            context.deleteDatabase(dbName)
        }
    }

}
