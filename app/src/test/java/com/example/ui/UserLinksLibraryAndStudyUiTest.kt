package com.example.ui

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.LayoutDirection
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AiGenerationService
import com.example.data.local.CurriculumCatalogSeedCallback
import com.example.data.local.EduMiniDatabase
import com.example.data.local.QuestionResponseEntity
import com.example.data.local.WorkspaceEntity
import com.example.data.packageimport.InteractivePackageImporter
import com.example.data.repository.EduMiniRepository
import com.example.data.repository.QuestionResponseReviewRecord
import com.example.data.repository.ResponseGradingStatus
import com.example.data.security.ProviderStorage
import com.example.data.workspace.WorkspaceImporter
import com.example.domain.progress.BookContentProgressCalculator
import com.example.model.BookProgressSummary
import com.example.model.BookRef
import com.example.model.DashboardSummary
import com.example.model.DraftRecord
import com.example.model.DraftStatus
import com.example.model.ImportedWorkspace
import com.example.model.LearnerProfile
import com.example.model.LearningLessonNode
import com.example.model.LearningNodeStatus
import com.example.model.LearningUnitPath
import com.example.model.LessonContentReadiness
import com.example.model.LessonRef
import com.example.model.QuestionDifficulty
import com.example.model.QuestionItem
import com.example.model.QuestionSourceType
import com.example.model.QuestionType
import com.example.model.TaskType
import com.example.model.UnitCompletionStatus
import com.example.model.UserRole
import com.example.ui.components.LibraryBookTreeView
import com.example.ui.components.StudentStudyDialog
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.QuestionBankScreen
import com.example.ui.theme.EduMiniTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-port")
class UserLinksLibraryAndStudyUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun repositoryMigratesLegacyPrefsToRoomUserAccountsAndLinksAndRoundTripsBackup() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "repo-user-links-${System.nanoTime()}.db"
        val db = Room.databaseBuilder(context, EduMiniDatabase::class.java, dbName)
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()

        context.getSharedPreferences("edumini_learner_profiles", Context.MODE_PRIVATE).edit()
            .putString(
                "profiles_json",
                """[{"userId":"learner_ali","displayName":"علي","enrolledGradeKey":"G04"}]"""
            )
            .commit()
        context.getSharedPreferences("edumini_parent_links", Context.MODE_PRIVATE).edit()
            .putString("links_parent_local", """["learner_ali"]""")
            .commit()

        try {
            val repo = EduMiniRepository(
                dao = db.eduMiniDao(),
                providerStorage = ProviderStorage(context),
                workspaceImporter = WorkspaceImporter(context),
                aiGenerationService = AiGenerationService(context),
                interactivePackageImporter = InteractivePackageImporter(context),
                appContext = context,
                curriculumCatalogDao = db.curriculumCatalogDao(),
                roomDatabase = db
            )

            db.eduMiniDao().insertWorkspace(
                WorkspaceEntity(
                    workspaceId = "ws_test_1",
                    gradeKey = "G04",
                    rootPath = "/tmp/ws_test_1",
                    title = "الصف الرابع",
                    filesCount = 0,
                    warningsJson = "[]",
                    importedAt = 1L
                )
            )

            repo.migrateLegacyUsersAndLinksIfNeeded()

            val learners = repo.observeLearners().first()
            assertTrue(learners.any { it.userId == "learner_ali" && it.enrolledGradeKey == "G04" })

            val linkedForDefault = repo.getLinkedStudentIds("parent_local")
            assertEquals(listOf("learner_ali"), linkedForDefault)

            val customParent = repo.createParentAccount("والد أحمد")
            repo.setLinkedStudentIds(customParent.userId, listOf("learner_ali"))
            assertEquals(listOf("learner_ali"), repo.getLinkedStudentIds(customParent.userId))

            val workspace = ImportedWorkspace(
                workspaceId = "ws_test_1",
                gradeKey = "G04",
                rootPath = "/tmp/ws_test_1",
                title = "الصف الرابع",
                books = emptyList(),
                lessons = emptyList(),
                filesCount = 0,
                warnings = emptyList()
            )
            val baos = ByteArrayOutputStream()
            repo.exportFullBackupJson(
                outputStream = baos,
                workspace = workspace,
                learnerProfiles = learners,
                activeLearnerId = "learner_ali"
            )
            val backupJson = baos.toString("UTF-8")
            assertTrue(backupJson.contains("والد أحمد"))
            assertTrue(backupJson.contains("learner_ali"))

            // Wipe Room user tables and restore from JSON backup
            db.eduMiniDao().deleteNonDefaultUserAccount(customParent.userId)
            db.eduMiniDao().deleteNonDefaultUserAccount("learner_ali")
            repo.importFullBackupJson(rawJson = backupJson, targetWorkspaceId = "ws_test_1")

            val restoredParents = repo.observeParents().first()
            val restoredLearners = repo.observeLearners().first()
            assertTrue(restoredParents.any { it.userId == customParent.userId && it.displayName == "والد أحمد" })
            assertTrue(restoredLearners.any { it.userId == "learner_ali" && it.displayName == "علي" })
            assertEquals(listOf("learner_ali"), repo.getLinkedStudentIds(customParent.userId))
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
        Unit
    }

    @Test
    fun studentStudyDialogShowsPageViewerAlongsideInteractiveLessonAndTogglesCleanly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempWorkspace = File(context.cacheDir, "study-dialog-test-${System.nanoTime()}")
        val bookRel = "G04/2026/ARAB/P01"
        val imagesDir = File(tempWorkspace, bookRel).apply { mkdirs() }
        // Create valid placeholder page PNGs (1.png, 2.png)
        File(imagesDir, "1.png").writeBytes(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47))
        File(imagesDir, "2.png").writeBytes(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47))

        try {
            val lesson = LessonRef(
                grade = "G04",
                rootPath = tempWorkspace.absolutePath,
                bookKey = "G04_2026_ARAB_P01",
                bookTitle = "اللغة العربية",
                subjectKey = "ARAB",
                unitKey = "U01",
                unitTitle = "الوحدة الأولى",
                lessonKey = "L01",
                title = "الدرس الأول",
                workspaceId = tempWorkspace.absolutePath,
                pdfPageStart = 2,
                pdfPageEnd = 3,
                pageRange = "1-2"
            )
            val interactiveDraft = DraftRecord(
                id = "draft_interactive_1",
                workspaceId = tempWorkspace.absolutePath,
                grade = "G04",
                bookKey = lesson.bookKey,
                unitKey = lesson.unitKey,
                lessonKey = lesson.lessonKey,
                task = TaskType.INTERACTIVE_LESSON,
                title = "درس تفاعلي",
                provider = "GEMINI",
                model = "gemini-2.5-flash",
                content = """
                    {
                      "schemaVersion": 1,
                      "title": "الدرس الأول",
                      "objective": "فهم الفكرة الرئيسية",
                      "introduction": "مقدمة قصيرة للدرس.",
                      "sections": [
                        {
                          "id": "sec_1",
                          "title": "الفكرة الرئيسية",
                          "conceptTag": "فهم",
                          "explanation": "نص الدرس التفاعلي التعليمي",
                          "visualType": "none",
                          "visualDescription": "عرض الفكرة في فقرة واضحة.",
                          "workedExample": "مثال مبسط.",
                          "checkpoint": {
                            "question": "ما الفكرة الرئيسية؟",
                            "options": ["الفكرة الأولى", "الفكرة الثانية"],
                            "answer": "الفكرة الأولى"
                          }
                        }
                      ],
                      "keyPoints": ["الفكرة الرئيسية"],
                      "summary": "ملخص قصير.",
                      "bookQuestionIds": []
                    }
                """.trimIndent(),
                status = DraftStatus.APPROVED.id,
                version = 1,
                createdAt = "2026-12-02T00:00:00Z"
            )

            composeRule.setContent {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    EduMiniTheme {
                        StudentStudyDialog(
                            lesson = lesson,
                            bookRelativePath = bookRel,
                            showAdminShortcuts = true,
                            drafts = listOf(interactiveDraft),
                            packages = emptyList(),
                            lessonQuestions = emptyList(),
                            isCompleted = false,
                            onSubmitLessonQuiz = { _, _ -> },
                            onDismiss = {}
                        )
                    }
                }
            }

            // Switch to Interactive Lesson tab (index 1)
            composeRule.onNodeWithTag("student_study_tab_1").performClick()
            composeRule.waitForIdle()

            // Side-by-side / pinned book page viewer is displayed alongside interactive content
            composeRule.onNodeWithTag("interactive_side_page_viewer").assertIsDisplayed()
            composeRule.onNodeWithText("✦ الفكرة الرئيسية").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("study_toggle_pdf_button")
                .assertIsDisplayed()
                .assertTextContains("إخفاء صفحات الكتاب")

            // Toggle off and back on
            composeRule.onNodeWithTag("study_toggle_pdf_button").performClick()
            composeRule.waitForIdle()
            composeRule.onAllNodesWithTag("interactive_side_page_viewer").assertCountEquals(0)
            composeRule.onNodeWithTag("study_toggle_pdf_button")
                .assertTextContains("عرض صفحات الكتاب بجانب الدرس")
        } finally {
            tempWorkspace.deleteRecursively()
        }
    }

    @Test
    fun learnerStudyDialogDoesNotExposeOriginalBookPageViewer() {
        val lesson = LessonRef(
            grade = "G04",
            rootPath = "/workspace",
            bookKey = "G04_2026_ARAB_P01",
            bookTitle = "اللغة العربية",
            subjectKey = "ARAB",
            unitKey = "U01",
            unitTitle = "الوحدة الأولى",
            lessonKey = "L01",
            title = "الدرس الأول",
            workspaceId = "ws-learner",
            pdfPageStart = 2,
            pdfPageEnd = 3,
            pageRange = "1-2"
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    StudentStudyDialog(
                        lesson = lesson,
                        bookRelativePath = "G04/2026/ARAB/P01",
                        drafts = emptyList(),
                        packages = emptyList(),
                        lessonQuestions = emptyList(),
                        isCompleted = false,
                        onSubmitLessonQuiz = { _, _ -> },
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.onAllNodesWithTag("student_study_tab_0").assertCountEquals(0)
        composeRule.onAllNodesWithTag("interactive_side_page_viewer").assertCountEquals(0)
    }

    @Test
    fun libraryBookTreeGroupsBySubjectFiltersAndDisplaysProminentCovers() {
        val arabBook = BookRef(
            bookKey = "G07_2026_ARAB_P01",
            title = "اللغة العربية",
            subjectKey = "ARAB",
            subjectName = "اللغة العربية",
            editionKey = "2026",
            partKey = "P01",
            relativePath = "G07/2026/ARAB/P01",
            lessonsCount = 1,
            approvalStatus = "APPROVED",
            requiresReview = false
        )
        val mathBook = BookRef(
            bookKey = "G07_2026_MATH_P01",
            title = "الرياضيات",
            subjectKey = "MATH",
            subjectName = "الرياضيات",
            editionKey = "2026",
            partKey = "P01",
            relativePath = "G07/2026/MATH/P01",
            lessonsCount = 1,
            approvalStatus = "APPROVED",
            requiresReview = false
        )
        val workspace = ImportedWorkspace(
            workspaceId = "ws_g07",
            gradeKey = "G07",
            rootPath = "/tmp/ws_g07",
            title = "الصف السابع",
            books = listOf(arabBook, mathBook),
            lessons = listOf(
                LessonRef(
                    grade = "G07",
                    rootPath = "/tmp/ws_g07",
                    bookKey = arabBook.bookKey,
                    bookTitle = arabBook.title,
                    subjectKey = "ARAB",
                    unitKey = "U01",
                    unitTitle = "الوحدة الأولى",
                    lessonKey = "L01",
                    title = "درس عربي",
                    pdfPageStart = 2,
                    pdfPageEnd = 4
                ),
                LessonRef(
                    grade = "G07",
                    rootPath = "/tmp/ws_g07",
                    bookKey = mathBook.bookKey,
                    bookTitle = mathBook.title,
                    subjectKey = "MATH",
                    unitKey = "U01",
                    unitTitle = "الوحدة الأولى",
                    lessonKey = "L01",
                    title = "درس رياضيات",
                    pdfPageStart = 2,
                    pdfPageEnd = 5
                )
            ),
            filesCount = 2,
            warnings = emptyList()
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                    ) {
                        LibraryBookTreeView(
                            workspace = workspace,
                            selectedBookKey = "",
                            selectedLesson = null,
                            bookContentProgress = emptyList(),
                            lessonReadiness = emptyMap(),
                            onSelectBook = {},
                            onPreviewBookCover = {},
                            onOpenLessonInStudio = {},
                            onOpenStudentStudy = {},
                            onPreviewPdf = { _, _, _ -> }
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("library_subject_filter_strip").performScrollTo().assertIsDisplayed()
        // All-subjects view is active by default and displays both subject groups cleanly.
        composeRule.onNodeWithTag("library_subject_group_ARAB").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("library_subject_group_MATH").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("book_cover_${arabBook.bookKey}").performScrollTo().assertIsDisplayed()
        // First book is auto-expanded; secondary books remain collapsed until expanded by the user.
        composeRule.onNodeWithTag("tree_unit_node_${arabBook.bookKey}_U01").assertIsDisplayed()
        composeRule.onAllNodesWithTag("tree_unit_node_${mathBook.bookKey}_U01").assertCountEquals(0)
        composeRule.onNodeWithTag("tree_book_expand_${mathBook.bookKey}").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tree_unit_node_${mathBook.bookKey}_U01").performScrollTo().assertIsDisplayed()

        // Filter by MATH subject via ordered dropdown
        composeRule.onNodeWithTag("library_subject_dropdown").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_subject_filter_MATH").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_subject_group_MATH").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithTag("library_subject_group_ARAB").assertCountEquals(0)
    }

    @Test
    fun learnerDashboardShowsBookCoversCarouselAndPageTerminology() {
        val book = BookRef(
            bookKey = "G04_2026_ARAB_P01",
            title = "اللغة العربية",
            subjectKey = "ARAB",
            subjectName = "اللغة العربية",
            editionKey = "2026",
            partKey = "P01",
            relativePath = "G04/2026/ARAB/P01",
            lessonsCount = 2
        )
        val lesson = LessonRef(
            grade = "G04",
            rootPath = "/tmp/ws_g04",
            bookKey = book.bookKey,
            bookTitle = book.title,
            subjectKey = "ARAB",
            unitKey = "U01",
            unitTitle = "الوحدة الأولى",
            lessonKey = "L01",
            title = "درس القراءة",
            pdfPageStart = 2,
            pdfPageEnd = 4,
            pageRange = "1-3"
        )
        val secondLesson = lesson.copy(
            lessonKey = "L02",
            title = "الدرس الثاني",
            pdfPageStart = null,
            pdfPageEnd = null,
            pageRange = null
        )
        val summary = DashboardSummary(
            hasWorkspace = true,
            workspaceTitle = "الصف الرابع",
            gradeKey = "G04",
            totalLessons = 2,
            completedLessons = 0,
            bookProgress = listOf(
                BookProgressSummary(
                    book = book,
                    completedLessons = 0,
                    preparedLessons = 1,
                    totalLessons = 2,
                    completionPercent = 0,
                    preparationPercent = 100,
                    earnedPoints = 0
                )
            ),
            unitPaths = listOf(
                LearningUnitPath(
                    unitKey = "U01",
                    unitTitle = "الوحدة الأولى",
                    bookTitle = book.title,
                    completedCount = 0,
                    totalCount = 2,
                    completionPercent = 0,
                    questionsCount = 2,
                    generatedContentCount = 1,
                    nodes = listOf(
                        LearningLessonNode(
                            lesson = lesson,
                            status = LearningNodeStatus.READY,
                            isCompleted = false,
                            draftsCount = 1,
                            approvedDraftsCount = 1,
                            packagesCount = 0,
                            publishedPackagesCount = 0,
                            pointsEarned = 0,
                            maxPossiblePoints = 20,
                            questionsCount = 2
                        ),
                        LearningLessonNode(
                            lesson = secondLesson,
                            status = LearningNodeStatus.READY,
                            isCompleted = false,
                            draftsCount = 1,
                            approvedDraftsCount = 1,
                            packagesCount = 0,
                            publishedPackagesCount = 0,
                            pointsEarned = 0,
                            maxPossiblePoints = 20,
                            questionsCount = 2
                        )
                    ),
                    status = UnitCompletionStatus.NOT_STARTED
                )
            ),
            nextRecommendedLesson = lesson
        )

        val showPathState = androidx.compose.runtime.mutableStateOf(false)
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    if (!showPathState.value) {
                        com.example.ui.screens.StudentContentScreen(
                            summary = summary,
                            activeLearner = LearnerProfile(
                                userId = "learner_1",
                                displayName = "سالم",
                                enrolledGradeKey = "G04"
                            )
                        )
                    } else {
                        com.example.ui.screens.StudentPathScreen(
                            summary = summary,
                            activeLearner = LearnerProfile(
                                userId = "learner_1",
                                displayName = "سالم",
                                enrolledGradeKey = "G04"
                            )
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("student_books_showcase_section").assertIsDisplayed()
        composeRule.onNodeWithTag("student_book_card_${book.bookKey}").assertIsDisplayed()
        composeRule.onAllNodesWithText("عرض PDF").assertCountEquals(0)

        composeRule.runOnIdle { showPathState.value = true }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("dashboard_next_pdf_button").assertCountEquals(0)
        composeRule.onAllNodesWithTag("path_pdf_${lesson.lessonKey}").assertCountEquals(0)
        composeRule.onNodeWithTag("student_path_scroll")
            .performScrollToNode(hasTestTag("path_study_${lesson.lessonKey}"))
        composeRule.onNodeWithTag("path_study_${lesson.lessonKey}").assertIsDisplayed()
        composeRule.onNodeWithTag("student_path_scroll")
            .performScrollToNode(hasTestTag("path_study_${secondLesson.lessonKey}"))
        composeRule.onNodeWithTag("path_study_${secondLesson.lessonKey}").assertIsNotEnabled()
        composeRule.onAllNodesWithText("عرض PDF").assertCountEquals(0)
    }

    @Test
    fun studentStudyDialogExcludesManualReviewQuestionFromLessonPassQuiz() {
        val lesson = LessonRef(
            grade = "G04",
            rootPath = "/tmp/ws",
            bookKey = "G04_2026_ARAB_P01",
            bookTitle = "اللغة العربية",
            subjectKey = "ARAB",
            unitKey = "U01",
            unitTitle = "الوحدة الأولى",
            lessonKey = "L01",
            title = "الدرس الأول",
            workspaceId = "ws_1"
        )
        val shortQ = QuestionItem(
            id = "q_short_1",
            workspaceId = "ws_1",
            gradeKey = "G04",
            bookKey = lesson.bookKey,
            unitKey = lesson.unitKey,
            lessonKey = lesson.lessonKey,
            lessonTitle = lesson.title,
            type = QuestionType.SHORT_ANSWER,
            prompt = "اشرح سبب حدوث التبخر.",
            options = emptyList(),
            correctAnswer = "بسبب ارتفاع درجة الحرارة",
            rationale = "الحرارة تزيد طاقة الجزيئات.",
            difficulty = QuestionDifficulty.MEDIUM,
            sourceType = QuestionSourceType.BOOK_EXTRACTED,
            reviewed = true
        )
        val pendingResponse = QuestionResponseEntity(
            id = "qr-lg1-q_short_1",
            workspaceId = "ws_1",
            userId = "learner_1",
            questionId = shortQ.id,
            attemptGroupId = "lg1",
            sourceMode = "lesson_quiz",
            responseText = "تتحول المادة بالحرارة",
            conceptIdsSnapshotJson = "[]",
            conceptTagSnapshot = "التبخر",
            maxPoints = 1.0,
            gradingStatus = ResponseGradingStatus.PENDING_REVIEW.id,
            gradingMode = "MANUAL",
            submittedAt = "2026-12-03T10:00:00Z",
            updatedAt = "2026-12-03T10:00:00Z"
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    StudentStudyDialog(
                        lesson = lesson,
                        drafts = emptyList(),
                        packages = emptyList(),
                        lessonQuestions = listOf(shortQ),
                        isCompleted = false,
                        userQuestionResponses = listOf(pendingResponse),
                        lessonQuizPassPercent = 90,
                        onSubmitLessonQuiz = { _, _ -> },
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("student_study_tab_3").performClick()
        composeRule.waitForIdle()

        composeRule.onAllNodesWithTag("lesson_quiz_result_panel").assertCountEquals(0)
        composeRule.onNodeWithText("لا توجد أسئلة معتمدة لاختبار اجتياز هذا الدرس بعد.")
            .assertIsDisplayed()
        composeRule.onAllNodesWithTag("retry_lesson_quiz_button").assertCountEquals(0)
    }

    @Test
    fun teacherResponseReviewCardHidesAiButtonForShortAnswerAndShowsLearnerDisplayName() {
        val pendingShort = QuestionResponseReviewRecord(
            responseId = "resp_sa_1",
            userId = "learner_ali",
            questionId = "q_sa_1",
            questionPrompt = "عرّف التبخر باختصار.",
            questionType = QuestionType.SHORT_ANSWER,
            approvedAnswerKey = "تحول السائل إلى غاز",
            approvedRationale = "درس حالات المادة",
            learnerResponse = "تحول الماء لبخار",
            conceptTag = "حالات المادة",
            maxPoints = 1.0,
            gradingStatus = ResponseGradingStatus.PENDING_REVIEW,
            aiSuggestedPoints = null,
            aiRequiresManualReview = true,
            aiSuggestionJson = "",
            awardedPoints = null,
            feedback = "",
            submittedAt = "2026-12-03T10:00:00Z"
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    QuestionBankScreen(
                        questions = emptyList(),
                        selectedLesson = null,
                        hasWorkspace = true,
                        onAddManualQuestion = { _, _, _, _, _, _, _ -> },
                        onToggleReviewed = { _, _ -> },
                        onDeleteQuestion = {},
                        onQuizCompleted = { _, _, _, _ -> },
                        pendingResponses = listOf(pendingShort),
                        canGradeResponses = true,
                        learnerNamesById = mapOf("learner_ali" to "علي خالد"),
                        onOpenStudio = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("qb_tab_grading").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("teacher_review_card_resp_sa_1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("الطالب: علي خالد").assertIsDisplayed()
        composeRule.onAllNodesWithTag("request_ai_grade_button_resp_sa_1").assertCountEquals(0)
        composeRule.onNodeWithTag("finalize_manual_grade_button_resp_sa_1")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsNotEnabled()
    }

    @Test
    fun studentStudyDialogShowsSelectedMixedSourceQuestionsHidesUnselectedAndHandlesHistoryChange() {
        val lesson = LessonRef(
            grade = "G07",
            rootPath = "/tmp/ws",
            bookKey = "G07_2026_SCI_P01",
            bookTitle = "العلوم",
            subjectKey = "SCI",
            unitKey = "U01",
            unitTitle = "الوحدة الأولى",
            lessonKey = "L01",
            title = "الحركة",
            workspaceId = "ws_1"
        )
        val manualSelected = QuestionItem(
            id = "q_manual_sel",
            workspaceId = "ws_1",
            gradeKey = "G07",
            bookKey = lesson.bookKey,
            unitKey = lesson.unitKey,
            lessonKey = lesson.lessonKey,
            lessonTitle = lesson.title,
            type = QuestionType.MCQ,
            prompt = "سؤال يدوي مختار للاجتياز",
            options = listOf("أ", "ب"),
            correctAnswer = "أ",
            rationale = "تفسير",
            difficulty = QuestionDifficulty.EASY,
            sourceType = QuestionSourceType.MANUAL,
            reviewed = true,
            includedInLessonPassQuiz = true
        )
        val aiSelected = manualSelected.copy(
            id = "q_ai_sel",
            prompt = "سؤال ذكاء مختار للاجتياز",
            sourceType = QuestionSourceType.AI_GENERATED,
            includedInLessonPassQuiz = true
        )
        val bookSelected = manualSelected.copy(
            id = "q_book_sel",
            prompt = "سؤال كتاب مختار للاجتياز",
            sourceType = QuestionSourceType.BOOK_EXTRACTED,
            includedInLessonPassQuiz = true
        )
        val bookUnselected = manualSelected.copy(
            id = "q_book_unsel",
            prompt = "سؤال كتاب غير مختار",
            sourceType = QuestionSourceType.BOOK_EXTRACTED,
            includedInLessonPassQuiz = false
        )
        val oldAttemptResponse = QuestionResponseEntity(
            id = "qr-old-1",
            workspaceId = "ws_1",
            userId = "learner_1",
            questionId = "q_old_removed",
            attemptGroupId = "lg-old",
            sourceMode = "lesson_quiz",
            responseText = "أ",
            conceptIdsSnapshotJson = "[]",
            conceptTagSnapshot = "الحركة",
            maxPoints = 1.0,
            awardedPoints = 1.0,
            gradingStatus = ResponseGradingStatus.GRADED_AUTO.id,
            gradingMode = "AUTOMATIC",
            submittedAt = "2026-12-03T10:00:00Z",
            updatedAt = "2026-12-03T10:00:00Z"
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    StudentStudyDialog(
                        lesson = lesson,
                        drafts = emptyList(),
                        packages = emptyList(),
                        lessonQuestions = listOf(manualSelected, aiSelected, bookSelected, bookUnselected),
                        allLessonQuestionIds = setOf("q_old_removed", manualSelected.id, aiSelected.id, bookSelected.id, bookUnselected.id),
                        isCompleted = false,
                        userQuestionResponses = listOf(oldAttemptResponse),
                        lessonQuizPassPercent = 90,
                        onSubmitLessonQuiz = { _, _ -> },
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("student_study_tab_3").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("lesson_quiz_result_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("lesson_quiz_history_updated_notice").assertIsDisplayed()

        // Retry switches cleanly into active interactive attempt without re-latching old history
        composeRule.onNodeWithTag("retry_lesson_quiz_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("lesson_quiz_result_panel").assertCountEquals(0)
        composeRule.onNodeWithText("1. سؤال يدوي مختار للاجتياز").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("2. سؤال ذكاء مختار للاجتياز").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("3. سؤال كتاب مختار للاجتياز").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithText("سؤال كتاب غير مختار", substring = true).assertCountEquals(0)
    }

    @Test
    fun studentStudyDialogShowsCompletedBannerEvenWhenPassQuizQuestionsAreEmpty() {
        val lesson = LessonRef(
            grade = "G07",
            rootPath = "/tmp/ws",
            bookKey = "G07_2026_SCI_P01",
            bookTitle = "العلوم",
            subjectKey = "SCI",
            unitKey = "U01",
            unitTitle = "الوحدة الأولى",
            lessonKey = "L01",
            title = "الحركة",
            workspaceId = "ws_1"
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    StudentStudyDialog(
                        lesson = lesson,
                        drafts = emptyList(),
                        packages = emptyList(),
                        lessonQuestions = emptyList(),
                        isCompleted = true,
                        hasNextLesson = true,
                        onSubmitLessonQuiz = { _, _ -> },
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("student_study_tab_3").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("lesson_quiz_completed_empty_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("lesson_quiz_next_lesson_button").assertIsDisplayed()
        composeRule.onNodeWithTag("lesson_quiz_empty_card").assertIsDisplayed()
    }

    @Test
    fun libraryBookTreeSupportsIndependentBookExpansionV3ImagesFilterAndComponentBadges() {
        val v3Book = BookRef(
            bookKey = "G07_2026_ENG_WORKBOOK_P01",
            title = "كتاب التمارين",
            subjectKey = "ENG",
            subjectName = "اللغة الإنجليزية",
            componentKey = "WORKBOOK",
            editionKey = "2026",
            partKey = "P01",
            relativePath = "G07/2026/ENG/WORKBOOK/P01",
            schemaVersion = "edu.book_index.v3",
            lessonsCount = 1,
            approvalStatus = "APPROVED",
            requiresReview = false
        )
        val noImagesBook = BookRef(
            bookKey = "G07_2026_ARAB_P01",
            title = "اللغة العربية",
            subjectKey = "ARAB",
            subjectName = "اللغة العربية",
            editionKey = "2026",
            partKey = "P01",
            relativePath = "G07/2026/ARAB/P01",
            lessonsCount = 1,
            approvalStatus = "APPROVED",
            requiresReview = false
        )
        val v3Lesson = LessonRef(
            grade = "G07",
            rootPath = "/tmp/ws_g07",
            bookKey = v3Book.bookKey,
            bookTitle = v3Book.title,
            subjectKey = "ENG",
            unitKey = "U01",
            unitTitle = "Unit 1",
            lessonKey = "L01",
            title = "Lesson One",
            printedPageStart = 1,
            printedPageEnd = 2
        )
        val arabLesson = LessonRef(
            grade = "G07",
            rootPath = "/tmp/ws_g07",
            bookKey = noImagesBook.bookKey,
            bookTitle = noImagesBook.title,
            subjectKey = "ARAB",
            unitKey = "U01",
            unitTitle = "الوحدة الأولى",
            lessonKey = "L01",
            title = "درس بلا صور"
        )
        val workspace = ImportedWorkspace(
            workspaceId = "ws_g07_multi",
            gradeKey = "G07",
            rootPath = "/tmp/ws_g07",
            title = "الصف السابع",
            books = listOf(v3Book, noImagesBook),
            lessons = listOf(v3Lesson, arabLesson),
            filesCount = 2,
            warnings = emptyList()
        )
        val readinessMap = mapOf(
            Triple(v3Lesson.bookKey, v3Lesson.unitKey, v3Lesson.lessonKey) to LessonContentReadiness(
                lesson = v3Lesson,
                hasLessonText = false,
                hasApprovedExplanation = false,
                hasInteractiveLesson = false,
                bookQuestionsCount = 0,
                reviewedBookQuestionsCount = 0,
                aiQuestionsCount = 0,
                reviewedAiQuestionsCount = 0,
                publishedActivitiesCount = 0,
                draftsCount = 0,
                approvedDraftsCount = 0,
                readinessPercent = 40,
                lessonPassQuizQuestionsCount = 2
            )
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                    ) {
                        LibraryBookTreeView(
                            workspace = workspace,
                            selectedBookKey = v3Book.bookKey,
                            selectedLesson = null,
                            bookContentProgress = BookContentProgressCalculator.computeBookSummaries(
                                workspace = workspace,
                                drafts = emptyList(),
                                questions = emptyList(),
                                packages = emptyList(),
                                lessonTexts = emptyList()
                            ),
                            lessonReadiness = readinessMap,
                            onSelectBook = {},
                            onPreviewBookCover = {},
                            onOpenLessonInStudio = {},
                            onOpenStudentStudy = {},
                            onPreviewPdf = { _, _, _ -> }
                        )
                    }
                }
            }
        }

        // Initial selected v3 book is expanded and displays its WORKBOOK componentKey badge
        composeRule.onNodeWithTag("tree_unit_node_${v3Book.bookKey}_U01").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("WORKBOOK").assertIsDisplayed()

        // Expanding a unit in book 1 shows the lesson leaf with اجتياز (2) badge
        composeRule.onNodeWithTag("tree_unit_expand_${v3Book.bookKey}_U01").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("اجتياز (2)").performScrollTo().assertIsDisplayed()

        // Expanding book 2 keeps book 1 expanded too (independent expandedBookKeys)
        composeRule.onNodeWithTag("tree_book_expand_${noImagesBook.bookKey}").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tree_unit_node_${noImagesBook.bookKey}_U01").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("tree_unit_node_${v3Book.bookKey}_U01").performScrollTo().assertIsDisplayed()

        // WITH_IMAGES filter retains v3 book (printedPageStart=1..2) and drops image-less book
        composeRule.onNodeWithTag("library_part_dropdown").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_filter_with_images").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tree_book_node_${v3Book.bookKey}").assertIsDisplayed()
        composeRule.onAllNodesWithTag("tree_book_node_${noImagesBook.bookKey}").assertCountEquals(0)
    }
}
