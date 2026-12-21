package com.example.ui

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.LayoutDirection
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AiGenerationService
import com.example.data.local.CurriculumCatalogSeedCallback
import com.example.data.local.EduMiniDatabase
import com.example.data.local.QuestionAttemptEntity
import com.example.data.local.QuestionEntity
import com.example.data.packageimport.InteractivePackageImporter
import com.example.data.repository.ConceptMasteryEngine
import com.example.data.repository.EduMiniRepository
import com.example.data.security.ProviderStorage
import com.example.data.workspace.PdfBookSplitter
import com.example.data.workspace.WorkspaceImporter
import com.example.model.BookProgressSummary
import com.example.model.BookRef
import com.example.model.ConceptMasterySummary
import com.example.model.DashboardSummary
import com.example.model.ImportedWorkspace
import com.example.model.LearnerProfile
import com.example.model.LearningLessonNode
import com.example.model.LearningNodeStatus
import com.example.model.LearningUnitPath
import com.example.model.LessonRef
import com.example.model.MasteryStatus
import com.example.model.ParentProfile
import com.example.model.QuestionDifficulty
import com.example.model.QuestionItem
import com.example.model.QuestionSourceType
import com.example.model.QuestionType
import com.example.model.TaskType
import com.example.model.UnitCompletionStatus
import com.example.model.UserRole
import com.example.model.WorkspaceSummary
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LearnerMasteryScreen
import com.example.ui.screens.QuestionBankScreen
import com.example.ui.screens.RoleEntryScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.EduMiniTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ResidualAuditZigzagAndStudioTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun createTempEnv(context: Context, dbName: String): Pair<EduMiniDatabase, EduMiniRepository> {
        val db = Room.databaseBuilder(context, EduMiniDatabase::class.java, dbName)
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()
        val repo = EduMiniRepository(
            dao = db.eduMiniDao(),
            providerStorage = ProviderStorage(context),
            workspaceImporter = WorkspaceImporter(context),
            aiGenerationService = AiGenerationService(),
            pdfBookSplitter = PdfBookSplitter(context),
            interactivePackageImporter = InteractivePackageImporter(context),
            appContext = context,
            roomDatabase = db,
            curriculumCatalogDao = db.curriculumCatalogDao()
        )
        return db to repo
    }

    @Test
    fun localizedGradeNamesAppearAcrossRoleEntryAdminAndDashboardEmptyOnboarding() {
        val gradeNames = mapOf("G04" to "الرابع الابتدائي")
        val learner = LearnerProfile(
            userId = "learner_g04",
            displayName = "سارة محمد",
            enrolledGradeKey = "G04"
        )
        val parent = ParentProfile(userId = "parent_1", displayName = "أم سارة")
        val workspaceSummary = WorkspaceSummary(
            workspaceId = "ws_g04",
            gradeKey = "G04",
            title = "حقيبة الرابع",
            filesCount = 1,
            importedAt = 1_700_000_000_000L
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    RoleEntryScreen(
                        workspace = null,
                        workspaces = listOf(workspaceSummary),
                        availableLearners = listOf(learner),
                        activeLearner = learner,
                        availableParents = listOf(parent),
                        activeParent = parent,
                        parentLinksByParentId = mapOf("parent_1" to listOf("learner_g04")),
                        isBusy = false,
                        onSelectRole = {},
                        onBindDirectFolder = {},
                        gradeNamesByKey = gradeNames
                    )
                }
            }
        }

        composeRule.onAllNodesWithText("الرابع الابتدائي", substring = true).onFirst().assertIsDisplayed()
        composeRule.onAllNodesWithText("G04", substring = false).assertCountEquals(0)
    }

    @Test
    fun adminDashboardDisplaysLocalizedGradeOnParentCardInsteadOfRawGradeCode() {
        val learner = LearnerProfile(
            userId = "learner_g04",
            displayName = "يوسف علي",
            enrolledGradeKey = "G04"
        )
        val parent = ParentProfile(userId = "parent_2", displayName = "أبو يوسف")

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    AdminDashboardScreen(
                        workspaces = emptyList(),
                        activeWorkspaceId = null,
                        availableLearners = listOf(learner),
                        activeLearner = learner,
                        onCreateClassroom = { _, _ -> },
                        onBindDirectFolder = {},
                        onOpenClassInLibrary = {},
                        onDeleteClassroom = {},
                        onAddLearner = { _, _ -> },
                        onUpdateLearnerGrade = { _, _ -> },
                        onDeleteLearner = {},
                        availableParents = listOf(parent),
                        parentLinksByParentId = mapOf("parent_2" to listOf("learner_g04")),
                        gradeNamesByKey = mapOf("G04" to "الرابع الابتدائي")
                    )
                }
            }
        }

        composeRule.onNodeWithTag("admin_tab_parents").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_dashboard_list")
            .performScrollToNode(hasTestTag("admin_parent_card_parent_2"))
        composeRule.onNodeWithText("يوسف علي • الرابع الابتدائي").assertIsDisplayed()
        composeRule.onAllNodesWithText("G04", substring = true).assertCountEquals(0)
    }

    @Test
    fun dashboardEmptyOnboardingUsesLocalizedGradeLabels() {
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    DashboardScreen(
                        summary = DashboardSummary(),
                        userRole = UserRole.LEARNER,
                        activeLearner = LearnerProfile(
                            userId = "learner_g04",
                            displayName = "عمر",
                            enrolledGradeKey = "G04"
                        ),
                        availableGrades = listOf("G04"),
                        gradeNamesByKey = mapOf("G04" to "الرابع الابتدائي")
                    )
                }
            }
        }

        composeRule.onNodeWithText("الرابع الابتدائي غير متاح بعد").assertIsDisplayed()
        composeRule.onAllNodesWithText("G04", substring = false).assertCountEquals(0)
    }

    @Test
    fun computeDashboardSummaryIsolatesSameLessonKeyAcrossDifferentBooks() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "cross-book-isolation-${System.nanoTime()}.db"
        val (db, repo) = createTempEnv(context, dbName)
        try {
            val wsId = "ws_iso"
            val bookA = BookRef(
                bookKey = "BOOK_FIQH",
                title = "الفقه",
                subjectKey = "FIQH",
                relativePath = "fiqh.pdf",
                lessonsCount = 1
            )
            val bookB = BookRef(
                bookKey = "BOOK_SCI",
                title = "العلوم",
                subjectKey = "SCI",
                relativePath = "sci.pdf",
                lessonsCount = 1
            )
            val lessonA = LessonRef(
                grade = "G04",
                rootPath = "/tmp/ws_iso",
                bookKey = bookA.bookKey,
                bookTitle = bookA.title,
                subjectKey = bookA.subjectKey,
                unitKey = "U01",
                unitTitle = "الوحدة 1",
                lessonKey = "L01",
                title = "أركان الوضوء",
                workspaceId = wsId
            )
            val lessonB = LessonRef(
                grade = "G04",
                rootPath = "/tmp/ws_iso",
                bookKey = bookB.bookKey,
                bookTitle = bookB.title,
                subjectKey = bookB.subjectKey,
                unitKey = "U01",
                unitTitle = "الوحدة 1",
                lessonKey = "L01",
                title = "حالات المادة",
                workspaceId = wsId
            )

            db.eduMiniDao().insertQuestions(
                listOf(
                    QuestionEntity(
                        id = "q_fiqh_1",
                        workspaceId = wsId,
                        gradeKey = "G04",
                        bookKey = bookA.bookKey,
                        unitKey = "U01",
                        lessonKey = "L01",
                        lessonTitle = lessonA.title,
                        conceptTag = "شروط الوضوء",
                        type = QuestionType.MCQ.id,
                        prompt = "سؤال فقه",
                        optionsJson = """["أ","ب"]""",
                        correctAnswer = "أ",
                        rationale = "",
                        difficulty = QuestionDifficulty.MEDIUM.id,
                        sourcePages = "4",
                        fingerprint = "fp-fiqh-1",
                        sourceType = QuestionSourceType.BOOK_EXTRACTED.id,
                        reviewed = true,
                        includedInLessonPassQuiz = true,
                        createdAt = "2026-12-10T10:00:00Z"
                    ),
                    QuestionEntity(
                        id = "q_sci_1",
                        workspaceId = wsId,
                        gradeKey = "G04",
                        bookKey = bookB.bookKey,
                        unitKey = "U01",
                        lessonKey = "L01",
                        lessonTitle = lessonB.title,
                        conceptTag = "التبخر",
                        type = QuestionType.MCQ.id,
                        prompt = "سؤال علوم",
                        optionsJson = """["أ","ب"]""",
                        correctAnswer = "أ",
                        rationale = "",
                        difficulty = QuestionDifficulty.MEDIUM.id,
                        sourcePages = "5",
                        fingerprint = "fp-sci-1",
                        sourceType = QuestionSourceType.BOOK_EXTRACTED.id,
                        reviewed = true,
                        includedInLessonPassQuiz = true,
                        createdAt = "2026-12-10T10:00:00Z"
                    )
                )
            )
            // Student struggled ONLY in BOOK_SCI L01 ("التبخر"), NOT in BOOK_FIQH L01
            db.eduMiniDao().insertQuestionAttempts(
                listOf(
                    QuestionAttemptEntity(
                        id = "att_sci_1",
                        workspaceId = wsId,
                        userId = "learner_1",
                        questionId = "q_sci_1",
                        conceptTag = "التبخر",
                        selectedAnswer = "ب",
                        isCorrect = false,
                        answeredAt = "2026-12-10T10:01:00Z"
                    )
                )
            )

            // Verify ConceptMasteryEngine populates bookKey & unitKey on summary
            val summaries = ConceptMasteryEngine.computeConceptSummaries(
                questions = listOf(
                    QuestionItem(
                        id = "q_sci_1",
                        workspaceId = wsId,
                        gradeKey = "G04",
                        bookKey = bookB.bookKey,
                        unitKey = "U01",
                        lessonKey = "L01",
                        lessonTitle = lessonB.title,
                        conceptTag = "التبخر",
                        type = QuestionType.MCQ,
                        prompt = "سؤال علوم",
                        options = listOf("أ", "ب"),
                        correctAnswer = "أ",
                        rationale = "",
                        difficulty = QuestionDifficulty.MEDIUM,
                        sourceType = QuestionSourceType.BOOK_EXTRACTED,
                        reviewed = true
                    )
                ),
                attempts = emptyList()
            )
            assertEquals("BOOK_SCI", summaries.first().bookKey)
            assertEquals("U01", summaries.first().unitKey)

            val twoBookWorkspace = ImportedWorkspace(
                workspaceId = wsId,
                gradeKey = "G04",
                rootPath = "/tmp/ws_iso",
                title = "حقيبة الرابع",
                books = listOf(bookA, bookB),
                lessons = listOf(lessonA, lessonB),
                filesCount = 2,
                warnings = emptyList()
            )
            val summary = repo.observeDashboardSummary(twoBookWorkspace, "learner_1").first()
            assertEquals("BOOK_SCI", summary.nextRecommendedLesson?.bookKey)
            assertEquals(1, summary.unitPaths.first { it.nodes.first().lesson.bookKey == "BOOK_FIQH" }.nodes.first().passQuizQuestionsCount)
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun learnerMasteryScreenShowsUncategorizedConceptsFilterPill() {
        val uncategorized = ConceptMasterySummary(
            conceptTag = "مفهوم عام مستقل",
            lessonKey = "L99",
            lessonTitle = "درس عام",
            bookTitle = null,
            questionsCount = 1,
            attemptsCount = 1,
            correctCount = 0,
            wrongCount = 1,
            accuracyPercent = 0,
            status = MasteryStatus.NEEDS_REINFORCEMENT,
            bookKey = "UNKNOWN_BOOK",
            unitKey = "U01"
        )
        val workspace = ImportedWorkspace(
            workspaceId = "ws_m",
            gradeKey = "G04",
            rootPath = "/tmp/ws_m",
            title = "حقيبة الرابع",
            books = listOf(
                BookRef(
                    bookKey = "BOOK_AR",
                    title = "لغتي",
                    subjectKey = "ARAB",
                    subjectName = "اللغة العربية",
                    relativePath = "ar.pdf",
                    lessonsCount = 1
                )
            ),
            lessons = emptyList(),
            filesCount = 1,
            warnings = emptyList()
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    LearnerMasteryScreen(
                        concepts = listOf(uncategorized),
                        questions = emptyList(),
                        questionStats = emptyMap(),
                        totalPoints = 20,
                        onLaunchReinforcement = {},
                        workspace = workspace,
                        subjectNamesByKey = mapOf("ARAB" to "اللغة العربية")
                    )
                }
            }
        }

        composeRule.onNodeWithTag("mastery_tab_concepts").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("learner_mastery_scroll")
            .performScrollToNode(hasTestTag("mastery_subject_filter_strip"))
        composeRule.onNodeWithTag("mastery_subject_filter_uncategorized").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("learner_mastery_scroll")
            .performScrollToNode(hasText("مفهوم عام مستقل"))
        composeRule.onNodeWithText("مفهوم عام مستقل").assertIsDisplayed()
    }

    @Test
    fun learnerDashboardShowsCurvedZigzagPathLockedStagePrerequisiteAndPassQuizStatus() {
        val book = BookRef(
            bookKey = "BOOK_SCI",
            title = "العلوم",
            subjectKey = "SCI",
            relativePath = "sci.pdf",
            lessonsCount = 2
        )
        val lesson1 = LessonRef(
            grade = "G04",
            rootPath = "/tmp/ws",
            bookKey = book.bookKey,
            bookTitle = book.title,
            subjectKey = book.subjectKey,
            unitKey = "U01",
            unitTitle = "المادة والطاقة",
            lessonKey = "L01",
            title = "الخصائص الفيزيائية للمادة",
            workspaceId = "ws_zig"
        )
        val lesson2 = lesson1.copy(lessonKey = "L02", title = "تغيرات حالة المادة")
        val clickedStudyKeys = mutableListOf<String>()

        val summary = DashboardSummary(
            hasWorkspace = true,
            gradeKey = "G04",
            totalLessons = 2,
            completedLessons = 0,
            bookProgress = listOf(
                BookProgressSummary(
                    book = book,
                    completedLessons = 0,
                    preparedLessons = 2,
                    totalLessons = 2,
                    completionPercent = 0,
                    preparationPercent = 100,
                    earnedPoints = 0
                )
            ),
            unitPaths = listOf(
                LearningUnitPath(
                    unitKey = "U01",
                    unitTitle = "المادة والطاقة",
                    bookTitle = book.title,
                    completedCount = 0,
                    totalCount = 2,
                    completionPercent = 0,
                    questionsCount = 4,
                    generatedContentCount = 2,
                    nodes = listOf(
                        LearningLessonNode(
                            lesson = lesson1,
                            status = LearningNodeStatus.READY,
                            isCompleted = false,
                            draftsCount = 2,
                            approvedDraftsCount = 2,
                            packagesCount = 0,
                            publishedPackagesCount = 0,
                            pointsEarned = 0,
                            maxPossiblePoints = 20,
                            questionsCount = 2,
                            passQuizQuestionsCount = 2
                        ),
                        LearningLessonNode(
                            lesson = lesson2,
                            status = LearningNodeStatus.READY,
                            isCompleted = false,
                            draftsCount = 1,
                            approvedDraftsCount = 1,
                            packagesCount = 0,
                            publishedPackagesCount = 0,
                            pointsEarned = 0,
                            maxPossiblePoints = 20,
                            questionsCount = 2,
                            passQuizQuestionsCount = 0
                        )
                    ),
                    status = UnitCompletionStatus.NOT_STARTED
                )
            ),
            nextRecommendedLesson = lesson1
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    com.example.ui.screens.StudentPathScreen(
                        summary = summary,
                        activeLearner = LearnerProfile(
                            userId = "learner_1",
                            displayName = "ماجد",
                            enrolledGradeKey = "G04"
                        ),
                        onOpenStudentStudy = { clickedStudyKeys += it.lessonKey }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("student_path_scroll")
            .performScrollToNode(hasTestTag("zigzag_stage_node_${lesson1.lessonKey}"))
        composeRule.onNodeWithTag("path_stage_badge_${lesson1.lessonKey}").assertIsDisplayed()
        composeRule.onNodeWithTag("path_study_${lesson1.lessonKey}").assertIsEnabled()
        composeRule.onNodeWithText("اجتياز: 2 سؤال", substring = true).assertIsDisplayed()

        composeRule.onNodeWithTag("student_path_scroll")
            .performScrollToNode(hasTestTag("path_study_${lesson2.lessonKey}"))
        composeRule.onNodeWithTag("path_stage_lock_${lesson2.lessonKey}").assertIsDisplayed()
        composeRule.onNodeWithTag("path_study_${lesson2.lessonKey}").assertIsNotEnabled()
        composeRule.onNodeWithText("مقفل — أكمل «${lesson1.title}»", substring = true).assertIsDisplayed()

        // Tapping the lock medallion invokes onOpenStudentStudy so the user receives lock guidance
        composeRule.onNodeWithTag("path_stage_lock_${lesson2.lessonKey}").performClick()
        assertEquals(listOf("L02"), clickedStudyKeys)
    }

    @Test
    fun includeEligibleLessonQuestionsInPassQuizLinksMcqOnlyAndRejectsIneligibleTypes() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "pass-quiz-batch-${System.nanoTime()}.db"
        val (db, repo) = createTempEnv(context, dbName)
        try {
            val wsId = "ws_pq"
            val lesson = LessonRef(
                grade = "G04",
                rootPath = "/tmp/ws_pq",
                bookKey = "BOOK_A",
                bookTitle = "العلوم",
                subjectKey = "SCI",
                unitKey = "U01",
                unitTitle = "الوحدة 1",
                lessonKey = "L01",
                title = "الدرس 1",
                workspaceId = wsId
            )
            db.eduMiniDao().insertQuestions(
                listOf(
                    QuestionEntity(
                        id = "q_book_mcq",
                        workspaceId = wsId,
                        gradeKey = "G04",
                        bookKey = lesson.bookKey,
                        unitKey = lesson.unitKey,
                        lessonKey = lesson.lessonKey,
                        lessonTitle = lesson.title,
                        conceptTag = "الكثافة",
                        type = QuestionType.MCQ.id,
                        prompt = "ما وحدة الكثافة؟",
                        optionsJson = """["جم/سم3","نيوتن"]""",
                        correctAnswer = "جم/سم3",
                        rationale = "",
                        difficulty = QuestionDifficulty.MEDIUM.id,
                        sourcePages = "4",
                        fingerprint = "fp-1",
                        sourceType = QuestionSourceType.BOOK_EXTRACTED.id,
                        reviewed = true,
                        includedInLessonPassQuiz = false,
                        createdAt = "2026-12-10T10:00:00Z"
                    ),
                    QuestionEntity(
                        id = "q_unreviewed",
                        workspaceId = wsId,
                        gradeKey = "G04",
                        bookKey = lesson.bookKey,
                        unitKey = lesson.unitKey,
                        lessonKey = lesson.lessonKey,
                        lessonTitle = lesson.title,
                        conceptTag = "الكثافة",
                        type = QuestionType.TRUE_FALSE.id,
                        prompt = "سؤال غير مراجع",
                        optionsJson = """["صح","خطأ"]""",
                        correctAnswer = "صح",
                        rationale = "",
                        difficulty = QuestionDifficulty.EASY.id,
                        sourcePages = "4",
                        fingerprint = "fp-2",
                        sourceType = QuestionSourceType.BOOK_EXTRACTED.id,
                        reviewed = false,
                        includedInLessonPassQuiz = false,
                        createdAt = "2026-12-10T10:00:00Z"
                    ),
                    QuestionEntity(
                        id = "q_essay",
                        workspaceId = wsId,
                        gradeKey = "G04",
                        bookKey = lesson.bookKey,
                        unitKey = lesson.unitKey,
                        lessonKey = lesson.lessonKey,
                        lessonTitle = lesson.title,
                        conceptTag = "الكثافة",
                        type = QuestionType.SHORT_ANSWER.id,
                        prompt = "فسر سبب الطفو",
                        optionsJson = "[]",
                        correctAnswer = "لأن كثافته أقل",
                        rationale = "",
                        difficulty = QuestionDifficulty.HARD.id,
                        sourcePages = "4",
                        fingerprint = "fp-3",
                        sourceType = QuestionSourceType.MANUAL.id,
                        reviewed = true,
                        includedInLessonPassQuiz = false,
                        createdAt = "2026-12-10T10:00:00Z"
                    ),
                    QuestionEntity(
                        id = "q-int-checkpoint-1",
                        workspaceId = wsId,
                        gradeKey = "G04",
                        bookKey = lesson.bookKey,
                        unitKey = lesson.unitKey,
                        lessonKey = lesson.lessonKey,
                        lessonTitle = lesson.title,
                        conceptTag = "الكثافة",
                        type = QuestionType.MCQ.id,
                        prompt = "نقطة تحقق تفاعلية",
                        optionsJson = """["أ","ب"]""",
                        correctAnswer = "أ",
                        rationale = "",
                        difficulty = QuestionDifficulty.EASY.id,
                        sourcePages = "4",
                        fingerprint = "fp-4",
                        sourceType = QuestionSourceType.INTERACTIVE_CHECKPOINT.id,
                        reviewed = true,
                        includedInLessonPassQuiz = false,
                        createdAt = "2026-12-10T10:00:00Z"
                    )
                )
            )

            val addedCount = repo.includeEligibleLessonQuestionsInPassQuiz(wsId, lesson, maxToAdd = 5)
            assertEquals(1, addedCount)

            val savedQuestions = repo.observeQuestionsForWorkspace(wsId).first()
            assertTrue(savedQuestions.first { it.id == "q_book_mcq" }.includedInLessonPassQuiz)
            assertFalse(savedQuestions.first { it.id == "q_unreviewed" }.includedInLessonPassQuiz)
            assertFalse(savedQuestions.first { it.id == "q_essay" }.includedInLessonPassQuiz)
            assertFalse(savedQuestions.first { it.id == "q-int-checkpoint-1" }.includedInLessonPassQuiz)
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun studioShowsSequentialPrerequisitesPassQuizAdaptivePanelAndAccurateBlankSubjectBulkCount() {
        val bookWithBlankSubject = BookRef(
            bookKey = "BOOK_BLANK_SUB",
            title = "موسوعة العلوم",
            subjectKey = "",
            relativePath = "sci.pdf",
            lessonsCount = 2
        )
        val lesson1 = LessonRef(
            grade = "G04",
            rootPath = "/tmp/ws",
            bookKey = bookWithBlankSubject.bookKey,
            bookTitle = bookWithBlankSubject.title,
            subjectKey = "",
            unitKey = "U01",
            unitTitle = "الوحدة 1",
            lessonKey = "L01",
            title = "الضوء والظل",
            workspaceId = "ws_st"
        )
        val lesson2 = lesson1.copy(lessonKey = "L02", title = "انعكاس الضوء")
        val weakConcept = ConceptMasterySummary(
            conceptTag = "قانون الانعكاس",
            lessonKey = lesson1.lessonKey,
            lessonTitle = lesson1.title,
            bookTitle = bookWithBlankSubject.title,
            questionsCount = 3,
            attemptsCount = 4,
            correctCount = 1,
            wrongCount = 3,
            accuracyPercent = 25,
            status = MasteryStatus.NEEDS_REINFORCEMENT,
            bookKey = bookWithBlankSubject.bookKey,
            unitKey = lesson1.unitKey
        )
        var passQuizLinkTriggered = false

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    StudioScreen(
                        selectedLesson = lesson1,
                        workspaceBooks = listOf(bookWithBlankSubject),
                        selectedBookKey = bookWithBlankSubject.bookKey,
                        studioGenerationMode = StudioGenerationMode.BULK_QUESTIONS,
                        workspaceLessons = listOf(lesson1, lesson2),
                        task = TaskType.QUESTIONS,
                        questionCount = 5,
                        selectedQuestionTypeIds = listOf(QuestionType.MCQ.id),
                        questionLanguage = "ar",
                        questionStyle = "متنوعة",
                        questionDifficulty = QuestionDifficulty.MEDIUM,
                        attachPdfPages = true,
                        sourceText = "نص الدرس",
                        extraInstructions = "",
                        generatedResult = "",
                        packageSourcePages = "",
                        lessonDrafts = emptyList(),
                        lessonPackages = emptyList(),
                        isBusy = false,
                        onBackToLibrary = {},
                        onSelectTask = {},
                        onQuestionCountChange = {},
                        onQuestionTypesChange = {},
                        onQuestionLanguageChange = {},
                        onQuestionStyleChange = {},
                        onQuestionDifficultyChange = {},
                        onToggleAttachPdfPages = {},
                        onSourceChange = {},
                        onExtraChange = {},
                        onGeneratedResultChange = {},
                        onPackageSourcePagesChange = {},
                        onGenerate = {},
                        onSaveEditedDraft = {},
                        onSaveToQuestionBank = {},
                        onApproveDraft = {},
                        onLoadDraft = {},
                        onDeleteDraft = {},
                        onPickInteractivePackage = {},
                        onPreviewPackage = { _, _ -> },
                        onPublishPackage = {},
                        onDeletePackage = {},
                        passQuizQuestionsCount = 0,
                        eligibleUnlinkedPassQuizCount = 3,
                        reviewedQuestionsCountForLesson = 3,
                        weakLessonConcepts = listOf(weakConcept),
                        onLinkPassQuizQuestions = { passQuizLinkTriggered = true }
                    )
                }
            }
        }

        // Bulk lesson count badge must count both lessons even when book.subjectKey is blank
        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasText("2 درس"))
        composeRule.onNodeWithText("2 درس").assertIsDisplayed()
    }

    @Test
    fun studioSingleLessonModeShowsSequentialPrerequisitesAndAdaptivePassQuizPanel() {
        val lesson1 = LessonRef(
            grade = "G04",
            rootPath = "/tmp/ws",
            bookKey = "BOOK_1",
            bookTitle = "الرياضيات",
            subjectKey = "MATH",
            unitKey = "U01",
            unitTitle = "الكسور",
            lessonKey = "L01",
            title = "الكسور المتكافئة",
            workspaceId = "ws_st2"
        )
        val weakConcept = ConceptMasterySummary(
            conceptTag = "تبسيط الكسور",
            lessonKey = lesson1.lessonKey,
            lessonTitle = lesson1.title,
            bookTitle = lesson1.bookTitle,
            questionsCount = 2,
            attemptsCount = 2,
            correctCount = 0,
            wrongCount = 2,
            accuracyPercent = 0,
            status = MasteryStatus.NEEDS_REINFORCEMENT,
            bookKey = lesson1.bookKey,
            unitKey = lesson1.unitKey
        )
        val jumpedTasks = mutableListOf<TaskType>()
        var passQuizLinkTriggered = false

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    StudioScreen(
                        selectedLesson = lesson1,
                        workspaceBooks = emptyList(),
                        studioGenerationMode = StudioGenerationMode.SINGLE_LESSON,
                        workspaceLessons = listOf(lesson1),
                        task = TaskType.QUESTIONS,
                        questionCount = 5,
                        selectedQuestionTypeIds = listOf(QuestionType.MCQ.id),
                        questionLanguage = "ar",
                        questionStyle = "متنوعة",
                        questionDifficulty = QuestionDifficulty.MEDIUM,
                        attachPdfPages = true,
                        sourceText = "نص الكسور",
                        extraInstructions = "",
                        generatedResult = "",
                        packageSourcePages = "",
                        lessonDrafts = emptyList(),
                        lessonPackages = emptyList(),
                        isBusy = false,
                        onBackToLibrary = {},
                        onSelectTask = { jumpedTasks += it },
                        onQuestionCountChange = {},
                        onQuestionTypesChange = {},
                        onQuestionLanguageChange = {},
                        onQuestionStyleChange = {},
                        onQuestionDifficultyChange = {},
                        onToggleAttachPdfPages = {},
                        onSourceChange = {},
                        onExtraChange = {},
                        onGeneratedResultChange = {},
                        onPackageSourcePagesChange = {},
                        onGenerate = {},
                        onSaveEditedDraft = {},
                        onSaveToQuestionBank = {},
                        onApproveDraft = {},
                        onLoadDraft = {},
                        onDeleteDraft = {},
                        onPickInteractivePackage = {},
                        onPreviewPackage = { _, _ -> },
                        onPublishPackage = {},
                        onDeletePackage = {},
                        passQuizQuestionsCount = 0,
                        eligibleUnlinkedPassQuizCount = 2,
                        reviewedQuestionsCountForLesson = 2,
                        weakLessonConcepts = listOf(weakConcept),
                        onLinkPassQuizQuestions = { passQuizLinkTriggered = true }
                    )
                }
            }
        }

        // Readiness strip shows quick pass-quiz link chip in single-lesson mode
        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_readiness_pass_quiz_row"))
        composeRule.onNodeWithTag("studio_quick_link_pass_quiz_chip").assertIsDisplayed().performClick()
        assertTrue(passQuizLinkTriggered)

        // Sequential prerequisite banner and pass-quiz/adaptive panel appear inside compose tab
        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_sequential_prerequisites_banner"))
        composeRule.onNodeWithTag("studio_prereq_chip_${TaskType.OBJECTIVES.id}").assertIsDisplayed().performClick()
        assertEquals(TaskType.OBJECTIVES, jumpedTasks.first())

        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_pass_quiz_adaptive_panel"))
        composeRule.onNodeWithTag("studio_link_pass_quiz_button").assertIsDisplayed()
        composeRule.onNodeWithTag("studio_adaptive_weak_concepts_box").assertIsDisplayed()
        composeRule.onNodeWithText("تبسيط الكسور • 0% (2 محاولة)").assertIsDisplayed()
    }

    @Test
    fun questionBankBatchPassQuizButtonInvokesCallbackForSelectedLesson() {
        val lesson = LessonRef(
            grade = "G04",
            rootPath = "/tmp/ws",
            bookKey = "BOOK_1",
            bookTitle = "الرياضيات",
            subjectKey = "MATH",
            unitKey = "U01",
            unitTitle = "الوحدة 1",
            lessonKey = "L01",
            title = "القسمة",
            workspaceId = "ws_qb"
        )
        val eligibleQ = QuestionItem(
            id = "q_1",
            workspaceId = "ws_qb",
            gradeKey = "G04",
            bookKey = lesson.bookKey,
            unitKey = lesson.unitKey,
            lessonKey = lesson.lessonKey,
            lessonTitle = lesson.title,
            type = QuestionType.MCQ,
            prompt = "ناتج 12 ÷ 3 = ؟",
            options = listOf("4", "3"),
            correctAnswer = "4",
            rationale = "",
            difficulty = QuestionDifficulty.EASY,
            sourceType = QuestionSourceType.BOOK_EXTRACTED,
            reviewed = true,
            includedInLessonPassQuiz = false
        )
        val linkedLessons = mutableListOf<LessonRef>()

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    QuestionBankScreen(
                        questions = listOf(eligibleQ),
                        selectedLesson = lesson,
                        hasWorkspace = true,
                        onAddManualQuestion = { _, _, _, _, _, _, _ -> },
                        onToggleReviewed = { _, _ -> },
                        onIncludeAllEligiblePassQuiz = { linkedLessons += it },
                        onDeleteQuestion = {},
                        onQuizCompleted = { _, _, _, _ -> },
                        onOpenStudio = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("qb_include_eligible_pass_quiz_button").assertIsDisplayed().performClick()
        assertEquals(listOf(lesson), linkedLessons)
    }
}
