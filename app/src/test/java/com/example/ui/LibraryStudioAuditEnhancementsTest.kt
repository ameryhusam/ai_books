package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AiGenerationService
import com.example.data.firebase.FirestoreSyncRepository
import com.example.data.local.BookEntity
import com.example.data.local.CurriculumCatalogSeedCallback
import com.example.data.local.DraftEntity
import com.example.data.local.EduMiniDatabase
import com.example.data.local.LessonEntity
import com.example.data.local.WorkspaceEntity
import com.example.data.local.WorkspaceUnitEntity
import com.example.data.packageimport.InteractivePackageImporter
import com.example.data.repository.EduMiniRepository
import com.example.data.security.ProviderStorage
import com.example.data.workspace.LessonSourcePageRangeResolver
import com.example.data.workspace.PdfBookSplitter
import com.example.data.workspace.WorkspaceImporter
import com.example.model.BookContentProgressSummary
import com.example.model.BookContentReadinessStatus
import com.example.model.BookRef
import com.example.model.DraftRecord
import com.example.model.DraftStatus
import com.example.model.ImportedWorkspace
import com.example.model.LessonContentReadiness
import com.example.model.LessonRef
import com.example.model.ProviderConfig
import com.example.model.ProviderType
import com.example.model.QuestionDifficulty
import com.example.model.QuestionType
import com.example.model.SyncUiState
import com.example.model.TaskType
import com.example.model.UserRole
import com.example.model.WorkspaceSummary
import com.example.ui.components.SubjectComponentsManagementCard
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.EduMiniTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LibraryStudioAuditEnhancementsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun createTempWorkspaceEnv(
        context: Context,
        dbName: String
    ): Pair<EduMiniDatabase, EduMiniRepository> {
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
    fun repositorySupportsComponentRenameAndEnableDisableLifecycle() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "comp-crud-test-${System.nanoTime()}.db"
        val (db, repo) = createTempWorkspaceEnv(context, dbName)
        try {
            repo.registerCurriculumComponent(
                subjectKey = "SCI",
                componentKey = "LAB_MANUAL",
                displayName = "دليل المختبر"
            )
            val initialAll = repo.loadAllCurriculumComponentsBySubject(setOf("SCI"))
            val added = initialAll["SCI"]?.firstOrNull { it.key == "LAB_MANUAL" }
            assertNotNull(added)
            assertEquals("دليل المختبر", added?.displayName)
            assertTrue(added?.isEnabled == true)

            repo.renameCurriculumComponent("LAB_MANUAL", "كراس التجارب العلمية")
            val renamed = repo.loadAllCurriculumComponentsBySubject(setOf("SCI"))["SCI"]
                ?.firstOrNull { it.key == "LAB_MANUAL" }
            assertEquals("كراس التجارب العلمية", renamed?.displayName)

            repo.setCurriculumComponentEnabled("LAB_MANUAL", false)
            val afterDisableAll = repo.loadAllCurriculumComponentsBySubject(setOf("SCI"))["SCI"]
                ?.firstOrNull { it.key == "LAB_MANUAL" }
            assertFalse(afterDisableAll?.isEnabled ?: true)
            val enabledOnlyAfterDisable = repo.loadCurriculumComponentsBySubject(setOf("SCI"))
            assertFalse(enabledOnlyAfterDisable["SCI"]?.containsKey("LAB_MANUAL") == true)

            repo.setCurriculumComponentEnabled("LAB_MANUAL", true)
            val enabledAfterRestore = repo.loadCurriculumComponentsBySubject(setOf("SCI"))
            assertEquals("كراس التجارب العلمية", enabledAfterRestore["SCI"]?.get("LAB_MANUAL"))
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun subjectComponentsManagementCardSupportsRenameAndToggleActions() {
        var renamed: Pair<String, String>? = null
        var toggled: Pair<String, Boolean>? = null

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    SubjectComponentsManagementCard(
                        grades = mapOf("G07" to "الصف السابع"),
                        subjects = mapOf("SCI" to "العلوم"),
                        componentsBySubject = mapOf("SCI" to mapOf("LAB_BOOK" to "كتاب المختبر")),
                        allComponentsBySubject = mapOf(
                            "SCI" to listOf(
                                CurriculumComponentOption(
                                    key = "LAB_BOOK",
                                    displayName = "كتاب المختبر",
                                    isEnabled = true,
                                    isBuiltIn = false
                                )
                            )
                        ),
                        onRegisterComponent = { _, _, _ -> },
                        onRenameComponent = { key, name -> renamed = key to name },
                        onToggleComponentEnabled = { key, enabled -> toggled = key to enabled }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("catalog_subject_dropdown").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("catalog_subject_SCI").performClick()
        composeRule.waitForIdle()

        composeRule.onAllNodesWithText("• كتاب المختبر (LAB_BOOK)").assertCountEquals(1)
        composeRule.onNodeWithTag("component_edit_LAB_BOOK").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rename_component_input").performTextClearance()
        composeRule.onNodeWithTag("rename_component_input").performTextInput("دليل التجارب")
        composeRule.onNodeWithTag("confirm_rename_component_button").performClick()
        composeRule.waitForIdle()
        assertEquals("LAB_BOOK" to "دليل التجارب", renamed)

        composeRule.onNodeWithTag("component_toggle_LAB_BOOK").performClick()
        composeRule.waitForIdle()
        assertEquals("LAB_BOOK" to false, toggled)
    }

    @Test
    fun libraryScreenLocalizesHierarchyDeduplicatesSubjectAliasesAndOpensBookIndexEditor() {
        var editedBookKey: String? = null
        val sciBook = BookRef(
            bookKey = "G07|2026|SCI|STUDENT_BOOK|P01",
            title = "العلوم",
            subjectKey = "SCI",
            subjectName = "العلوم والحياة",
            componentKey = "STUDENT_BOOK",
            editionKey = "2026",
            partKey = "P01",
            relativePath = "G07/2026/SCI/STUDENT_BOOK/P01",
            sourceSha256 = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
            totalPdfPages = 10,
            lessonsCount = 1,
            approvalStatus = "APPROVED",
            requiresReview = false
        )
        val sciVariantBook = BookRef(
            bookKey = "G07|2026|SCI|STUDENT_BOOK|P02",
            title = "العلوم الجزء الثاني",
            subjectKey = " sci ",
            subjectName = "العلوم والحياة",
            componentKey = "STUDENT_BOOK",
            editionKey = "2026",
            partKey = "P02",
            relativePath = "G07/2026/SCI/STUDENT_BOOK/P02",
            lessonsCount = 1,
            approvalStatus = "APPROVED",
            requiresReview = false
        )
        val lessons = listOf(
            LessonRef(
                grade = "G07",
                rootPath = "/tmp/ws",
                bookKey = sciBook.bookKey,
                bookTitle = sciBook.title,
                subjectKey = "SCI",
                unitKey = "U01",
                unitTitle = "الوحدة الأولى",
                lessonKey = "L01",
                title = "المادة",
                pdfPageStart = 1,
                pdfPageEnd = 2
            ),
            LessonRef(
                grade = "G07",
                rootPath = "/tmp/ws",
                bookKey = sciVariantBook.bookKey,
                bookTitle = sciVariantBook.title,
                subjectKey = " sci ",
                unitKey = "U01",
                unitTitle = "الوحدة الثانية",
                lessonKey = "L02",
                title = "الطاقة",
                pdfPageStart = 1,
                pdfPageEnd = 2
            )
        )
        val workspace = ImportedWorkspace(
            workspaceId = "ws-g07",
            gradeKey = "G07",
            rootPath = "/tmp/ws",
            title = "الصف السابع",
            books = listOf(sciBook, sciVariantBook),
            lessons = lessons,
            filesCount = 2,
            warnings = emptyList()
        )
        val progress = listOf(sciBook, sciVariantBook).map { b ->
            BookContentProgressSummary(
                book = b,
                totalLessons = 1,
                lessonsWithTextCount = 1,
                lessonsWithApprovedExplanationCount = 0,
                lessonsWithInteractiveLessonCount = 0,
                lessonsWithBookQuestionsCount = 0,
                lessonsWithAiQuestionsCount = 0,
                lessonsWithPublishedActivitiesCount = 0,
                totalDraftsCount = 0,
                approvedDraftsCount = 0,
                bookQuestionsCount = 0,
                reviewedBookQuestionsCount = 0,
                aiQuestionsCount = 0,
                reviewedAiQuestionsCount = 0,
                publishedPackagesCount = 0,
                readinessPercent = 20,
                status = BookContentReadinessStatus.IN_PROGRESS
            )
        }

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    LibraryScreen(
                        workspace = workspace,
                        workspaces = listOf(
                            WorkspaceSummary("ws-g07", "G07", "الصف السابع", 2, 1L)
                        ),
                        selectedBookKey = sciBook.bookKey,
                        selectedLesson = lessons.first(),
                        activeProvidersCount = 1,
                        hasActiveAiProvider = true,
                        isBusy = false,
                        diskUsageBytes = 1024L,
                        bookContentProgress = progress,
                        lessonContentReadiness = emptyMap<Triple<String, String, String>, LessonContentReadiness>(),
                        cloudDraftsState = SyncUiState.Success(emptyList()),
                        cloudProgressState = SyncUiState.Success(emptyList()),
                        onSyncWorkspaceToCloud = {},
                        onBindDirectFolder = {},
                        onRefreshIndex = {},
                        onPickZip = {},
                        onPickImagesFolder = {},
                        onPickStandalonePdf = {},
                        onSelectWorkspace = {},
                        onDeleteWorkspace = { _, _ -> },
                        onSelectBook = {},
                        onPreviewBookCover = {},
                        onSaveTocPageRange = { _, _, _ -> },
                        onDiscoverBookIndex = {},
                        onOpenLesson = {},
                        onOpenBookInStudio = { _, _ -> },
                        onDeleteBook = {},
                        onOpenStudentStudy = {},
                        onPreviewPdf = { _, _, _ -> },
                        onOpenGlobalSearch = {},
                        onExportWorkspace = {},
                        onExportBackupJson = {},
                        onRestoreBackupJson = {},
                        isAdmin = true,
                        curriculumGrades = mapOf("G07" to "الصف السابع"),
                        curriculumSubjects = mapOf("SCI" to "العلوم والحياة"),
                        curriculumComponentsBySubject = mapOf("SCI" to mapOf("STUDENT_BOOK" to "كتاب الطالب")),
                        onEditBookIndex = { editedBookKey = it.bookKey }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // Both SCI and SCIENCE merge under one localized subject+grade header ("العلوم والحياة • الصف السابع", count 1) with "2 كتاب"
        composeRule.onNodeWithTag("library_screen_scroll")
            .performScrollToNode(hasText("العلوم والحياة • الصف السابع"))
        composeRule.onAllNodesWithText("العلوم والحياة • الصف السابع").assertCountEquals(1)
        composeRule.onNodeWithText("2 كتاب").assertIsDisplayed()

        // Localized part & component labels appear without raw codes in book metadata badges
        composeRule.onNodeWithTag("library_screen_scroll")
            .performScrollToNode(hasTestTag("book_edit_index_${sciBook.bookKey}"))
        composeRule.onAllNodesWithText("كتاب الطالب").assertCountEquals(2)
        composeRule.onNodeWithText("الجزء الأول").assertIsDisplayed()

        // Edit index button opens index editor
        composeRule.onNodeWithTag("book_edit_index_${sciBook.bookKey}").performScrollTo().performClick()
        assertEquals(sciBook.bookKey, editedBookKey)
    }

    @Test
    fun studioScreenEnforcesContentReviewReadOnlyShowsLiveProgressDismissesSummaryAndExpands15Stages() {
        var cancelled = false
        var summaryCleared = false
        var mode by mutableStateOf(StudioGenerationMode.SINGLE_LESSON)
        var task by mutableStateOf(TaskType.CONTENT_REVIEW)

        val lesson = LessonRef(
            grade = "G07",
            rootPath = "/tmp/ws",
            bookKey = "G07|2026|SCI|BASE|P01",
            bookTitle = "العلوم",
            subjectKey = "SCI",
            unitKey = "U01",
            unitTitle = "الوحدة الأولى",
            lessonKey = "L01",
            title = "المادة",
            printedPageStart = 1,
            printedPageEnd = 2
        )
        val book = BookRef(
            bookKey = lesson.bookKey,
            title = lesson.bookTitle,
            subjectKey = "SCI",
            subjectName = "العلوم والحياة",
            editionKey = "2026",
            partKey = "P01",
            relativePath = "G07/2026/SCI/P01",
            schemaVersion = "edu.book_index.v3",
            lessonsCount = 1
        )
        val reviewDraft = DraftRecord(
            id = "review-1",
            workspaceId = "ws",
            grade = "G07",
            bookKey = book.bookKey,
            unitKey = lesson.unitKey,
            lessonKey = lesson.lessonKey,
            task = TaskType.CONTENT_REVIEW,
            title = "تقرير المراجعة",
            provider = "GEMINI",
            model = "gemini-2.5-flash",
            content = "تقرير المراجعة جاهز",
            status = DraftStatus.DRAFT.id,
            version = 1,
            createdAt = "2026-12-09T00:00:00Z"
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    StudioScreen(
                        selectedLesson = lesson,
                        workspaceBooks = listOf(book),
                        selectedBookKey = book.bookKey,
                        studioGenerationMode = mode,
                        onStudioGenerationModeChange = { mode = it },
                        workspaceLessons = listOf(lesson),
                        task = task,
                        questionCount = 5,
                        selectedQuestionTypeIds = QuestionType.DEFAULT_GENERATION_IDS,
                        questionLanguage = "العربية",
                        questionStyle = "متنوعة",
                        questionDifficulty = QuestionDifficulty.MEDIUM,
                        attachPdfPages = false,
                        sourceText = "",
                        extraInstructions = "",
                        generatedResult = reviewDraft.content,
                        packageSourcePages = "",
                        lessonDrafts = listOf(reviewDraft),
                        lessonPackages = emptyList(),
                        isBusy = true,
                        generationStage = "جارٍ توليد الشرح (2/4)",
                        generationProgressPercent = 50,
                        bulkGenerationSummary = "اكتمل توليد 3 مراحل بنجاح.",
                        onClearBulkGenerationSummary = { summaryCleared = true },
                        curriculumGrades = mapOf("G07" to "الصف السابع"),
                        curriculumSubjects = mapOf("SCI" to "العلوم والحياة"),
                        onBackToLibrary = {},
                        onSelectTask = { task = it },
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
                        onCancelGeneration = { cancelled = true },
                        onSaveEditedDraft = {},
                        onSaveToQuestionBank = {},
                        onApproveDraft = {},
                        onLoadDraft = {},
                        onDeleteDraft = {},
                        onPickInteractivePackage = {},
                        onPreviewPackage = { _, _ -> },
                        onPublishPackage = {},
                        onDeletePackage = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // Live generation progress banner & dismissible summary banner
        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_live_generation_banner"))
        composeRule.onNodeWithTag("studio_live_generation_banner").assertIsDisplayed()
        composeRule.onNodeWithText("50%").assertIsDisplayed()
        composeRule.onNodeWithTag("studio_inline_cancel_button").performScrollTo().performClick()
        assertTrue(cancelled)

        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_bulk_summary_banner"))
        composeRule.onNodeWithTag("studio_bulk_summary_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("dismiss_bulk_summary_button").performScrollTo().performClick()
        assertTrue(summaryCleared)

        // Expand readiness strip to all 15 stages and switch back from FULL_CONTENT on click
        mode = StudioGenerationMode.SINGLE_LESSON_FULL_CONTENT
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("toggle_extra_readiness_stages_button"))
        composeRule.onNodeWithTag("toggle_extra_readiness_stages_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_readiness_chip_remediation"))
        composeRule.onNodeWithTag("studio_readiness_chip_remediation").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(StudioGenerationMode.SINGLE_LESSON, mode)
        assertEquals(TaskType.REMEDIATION, task)

        // CONTENT_REVIEW enforces read-only mode on Output tab (no "تحرير المحتوى" pill)
        task = TaskType.CONTENT_REVIEW
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_tab_output"))
        composeRule.onNodeWithTag("studio_tab_output").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("تحرير المحتوى").assertCountEquals(0)
        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("content_review_readonly_notice"))
        composeRule.onNodeWithTag("content_review_readonly_notice").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun mainViewModelHydratesBookIndexEditorSurfacesApproveErrorsAndResolvesV3Pages() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempRoot = File(context.cacheDir, "vm-audit-${System.nanoTime()}").apply { mkdirs() }
        val dbName = "vm-audit-${System.nanoTime()}.db"
        val (db, repo) = createTempWorkspaceEnv(context, dbName)
        try {
            val dao = db.eduMiniDao()
            val bookDir = File(tempRoot, "G07/2026/SCI/P01").apply { mkdirs() }
            listOf(1, 2).forEach { page ->
                val bmp = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
                FileOutputStream(File(bookDir, "$page.png")).use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                bmp.recycle()
            }

            val bookKey = "G07|2026|SCI|BASE|P01"
            dao.insertWorkspace(
                WorkspaceEntity(
                    workspaceId = "ws-vm",
                    gradeKey = "G07",
                    rootPath = tempRoot.absolutePath,
                    title = "الصف السابع",
                    filesCount = 2,
                    warningsJson = "[]",
                    importedAt = 100L
                )
            )
            dao.insertBooks(
                listOf(
                    BookEntity(
                        workspaceId = "ws-vm",
                        bookKey = bookKey,
                        editionKey = "2026",
                        title = "العلوم",
                        subjectKey = "SCI",
                        componentKey = null,
                        subjectName = "العلوم والحياة",
                        partKey = "P01",
                        relativePath = "G07/2026/SCI/P01",
                        schemaVersion = "edu.book_index.v3",
                        sourceFileName = "science.pdf",
                        sourceSha256 = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
                        sourceLayout = "SINGLE_PART_FILE",
                        totalPdfPages = 2,
                        lessonsCount = 1,
                        approvalStatus = "APPROVED",
                        requiresReview = false
                    )
                )
            )
            dao.insertWorkspaceUnits(
                listOf(
                    WorkspaceUnitEntity(
                        workspaceId = "ws-vm",
                        bookKey = bookKey,
                        unitKey = "U01",
                        title = "الوحدة الأولى",
                        partKey = "P01",
                        sortOrder = 1,
                        sourceIndexPath = ""
                    )
                )
            )
            dao.insertLessons(
                listOf(
                    LessonEntity(
                        workspaceId = "ws-vm",
                        grade = "G07",
                        rootPath = tempRoot.absolutePath,
                        bookKey = bookKey,
                        bookTitle = "العلوم",
                        subjectKey = "SCI",
                        componentKey = null,
                        unitKey = "U01",
                        unitTitle = "الوحدة الأولى",
                        lessonKey = "L01",
                        title = "حالات المادة",
                        partKey = "P01",
                        pageRange = null,
                        printedPageStart = 1,
                        printedPageEnd = 2,
                        pdfPageStart = null,
                        pdfPageEnd = null,
                        sortOrder = 1
                    )
                )
            )
            dao.insertDraft(
                DraftEntity(
                    id = "concepts-without-objectives",
                    workspaceId = "ws-vm",
                    gradeKey = "G07",
                    bookKey = bookKey,
                    unitKey = "U01",
                    lessonKey = "L01",
                    task = TaskType.CONCEPTS.id,
                    title = "مسودة مفاهيم",
                    provider = "GEMINI",
                    model = "gemini-2.5-flash",
                    createdAt = "2026-12-09T00:00:00Z",
                    content = """{"concepts":[{"concept_key":"c1","title":"المادة"}]}""",
                    status = DraftStatus.DRAFT.id,
                    version = 1
                )
            )

            val vm = MainViewModel(
                repository = repo,
                firestoreSync = FirestoreSyncRepository(null),
                currentUserId = "admin-1",
                isCloudAuthenticated = false
            )
            vm.selectRole(UserRole.ADMIN)
            vm.selectWorkspace("ws-vm")
            var attempts = 0
            while (vm.uiState.value.workspace == null && attempts < 40) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                delay(25)
                attempts++
            }
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            val loadedBook = vm.uiState.value.workspace?.books?.single()!!
            val loadedLesson = vm.uiState.value.workspace?.lessons?.single()!!
            assertEquals(UserRole.ADMIN, vm.uiState.value.userRole)

            // 1. openRegisteredBookIndexEditor hydrates existing units/lessons with v3 directImageNumbering
            vm.openRegisteredBookIndexEditor(loadedBook)
            val reviewState = vm.uiState.value.bookIndexReview
            assertNotNull(reviewState)
            assertTrue(reviewState?.isRegistered == true)
            assertFalse(reviewState?.isRegistrationStage ?: true)
            assertTrue(reviewState?.draft?.directImageNumbering == true)
            assertEquals("حالات المادة", reviewState?.draft?.units?.single()?.lessons?.single()?.title)
            vm.dismissBookIndexReview()

            // 2. approveDraft surfaces prerequisite error in alert instead of failing silently
            vm.approveDraft("concepts-without-objectives")
            attempts = 0
            while (vm.uiState.value.alert == null && attempts < 40) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                delay(25)
                attempts++
            }
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            assertEquals("تعذر اعتماد المسودة", vm.uiState.value.alert?.title)
            val alertMsg = vm.uiState.value.alert?.message.orEmpty()
            assertTrue("Unexpected alert message: $alertMsg", alertMsg.contains("أهداف"))
            vm.dismissAlert()

            // 3. v3 lesson with pdfPageStart == null resolves page range for multi-stage pipeline
            val resolvedV3Range = LessonSourcePageRangeResolver.resolve("edu.book_index.v3", loadedLesson)
            assertEquals(1, resolvedV3Range?.start)
            assertEquals(2, resolvedV3Range?.end)
            assertEquals(2, resolvedV3Range?.pageCount)
        } finally {
            db.close()
            context.deleteDatabase(dbName)
            tempRoot.deleteRecursively()
        }
    }
}
