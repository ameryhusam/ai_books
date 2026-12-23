package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.robolectric.annotation.Config
import androidx.compose.ui.test.assertTextContains


import kotlinx.coroutines.runBlocking

import com.example.data.workspace.WorkspacePathContract

import com.example.data.local.CurriculumCatalogPathResolver

import com.example.data.local.CurriculumCatalogSeedCallback

import com.example.data.local.EduMiniDatabase

import android.content.Context


import androidx.room.Room

import androidx.compose.ui.platform.testTag

import androidx.compose.ui.Modifier

import androidx.compose.foundation.verticalScroll

import androidx.compose.foundation.rememberScrollState

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import android.graphics.Bitmap
import java.io.File
import java.io.FileOutputStream
import com.example.data.workspace.RoomBookIndexProjection
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.unit.LayoutDirection
import com.example.data.workspace.BookIndexIntakeDraft
import com.example.model.BookContentProgressSummary
import com.example.model.BookContentReadinessStatus
import com.example.model.BookRef
import com.example.model.ImportedWorkspace
import com.example.model.DraftRecord
import com.example.model.DraftStatus
import com.example.model.LessonContentReadiness
import com.example.model.LessonRef
import com.example.model.QuestionDifficulty
import com.example.model.QuestionType
import com.example.model.SyncUiState
import com.example.model.TaskType
import com.example.model.WorkspaceSummary
import com.example.ui.components.BookMetadataReviewCard
import com.example.ui.components.SubjectComponentsManagementCard
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.EduMiniTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LibraryStudioIntegrationUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleBooks(): List<BookRef> = listOf(
        BookRef(
            bookKey = "SCI_P01",
            title = "العلوم",
            subjectKey = "SCI",
            relativePath = "books/SCI_P01",
            lessonsCount = 2,
            subjectName = "العلوم",
            approvalStatus = "APPROVED",
            requiresReview = false,
            sourceLayout = "MERGED_PARTS_FILE",
            partKey = "BOTH"
        ),
        BookRef(
            bookKey = "MATH_P01",
            title = "الرياضيات",
            subjectKey = "MATH",
            relativePath = "books/MATH_P01",
            lessonsCount = 1,
            subjectName = "الرياضيات",
            approvalStatus = "DRAFT",
            requiresReview = true,
            sourceLayout = "SINGLE_PART_FILE",
            partKey = "P01"
        )
    )

    private fun sampleLessons(): List<LessonRef> = listOf(
        LessonRef(
            grade = "G07",
            rootPath = "",
            bookKey = "SCI_P01",
            bookTitle = "العلوم",
            subjectKey = "SCI",
            unitKey = "unit_01",
            unitTitle = "الوحدة الأولى",
            lessonKey = "lesson_01",
            title = "الخلايا والكائنات",
            partKey = "P01",
            pageRange = "10-16",
            sortOrder = 1
        ),
        LessonRef(
            grade = "G07",
            rootPath = "",
            bookKey = "SCI_P01",
            bookTitle = "العلوم",
            subjectKey = "SCI",
            unitKey = "unit_02",
            unitTitle = "الوحدة الثانية",
            lessonKey = "lesson_02",
            title = "الطاقة والحركة",
            partKey = "P02",
            pageRange = "17-22",
            sortOrder = 2
        ),
        LessonRef(
            grade = "G07",
            rootPath = "",
            bookKey = "MATH_P01",
            bookTitle = "الرياضيات",
            subjectKey = "MATH",
            unitKey = "unit_01",
            unitTitle = "الأعداد الصحيحة",
            lessonKey = "lesson_01",
            title = "الجمع والطرح",
            partKey = "P01",
            pageRange = "5-9",
            sortOrder = 1
        )
    )

    private fun sampleWorkspace(books: List<BookRef> = sampleBooks()): ImportedWorkspace = ImportedWorkspace(
        workspaceId = "ws-g07",
        gradeKey = "G07",
        rootPath = "",
        title = "الصف السابع",
        filesCount = 12,
        books = books,
        lessons = sampleLessons().filter { lesson -> books.any { it.bookKey == lesson.bookKey } },
        warnings = emptyList(),
        importedAt = 100L
    )

    private fun sampleProgress(books: List<BookRef> = sampleBooks()): List<BookContentProgressSummary> = books.map { b ->
        BookContentProgressSummary(
            book = b,
            totalLessons = b.lessonsCount,
            lessonsWithTextCount = if (b.bookKey == "SCI_P01") 1 else 0,
            lessonsWithApprovedExplanationCount = if (b.bookKey == "SCI_P01") 1 else 0,
            lessonsWithInteractiveLessonCount = 0,
            lessonsWithBookQuestionsCount = 0,
            lessonsWithAiQuestionsCount = 0,
            lessonsWithPublishedActivitiesCount = 0,
            totalDraftsCount = if (b.bookKey == "SCI_P01") 1 else 0,
            approvedDraftsCount = if (b.bookKey == "SCI_P01") 1 else 0,
            bookQuestionsCount = 0,
            reviewedBookQuestionsCount = 0,
            aiQuestionsCount = 0,
            reviewedAiQuestionsCount = 0,
            publishedPackagesCount = 0,
            readinessPercent = if (b.bookKey == "SCI_P01") 35 else 0,
            status = BookContentReadinessStatus.IN_PROGRESS,
            lessonsReadyForStudentsCount = if (b.bookKey == "SCI_P01") 1 else 0
        )
    }

    @Test
    fun registeredBookWithSavedTocRangeExposesAiIndexDiscoveryAction() {
        val root = java.io.File(System.getProperty("java.io.tmpdir"), "registered-book-ai-index-test").absolutePath
        val book = BookRef(
            bookKey = "SCI_BOTH",
            title = "العلوم",
            subjectKey = "SCI",
            relativePath = "G07/2026/SCI/BOTH",
            lessonsCount = 0,
            sourceLayout = "MERGED_PARTS_FILE",
            partKey = "BOTH",
            totalPdfPages = 12,
            sourceFileName = "science.pdf",
            sourceSha256 = "a".repeat(64),
            editionKey = "2026",
            tocPdfPageStart = 2,
            tocPdfPageEnd = 4
        )
        val workspace = sampleWorkspace(listOf(book)).copy(rootPath = root)
        var discovered: BookRef? = null

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    LibraryScreen(
                        workspace = workspace,
                        workspaces = emptyList(),
                        selectedBookKey = book.bookKey,
                        selectedLesson = null,
                        isAdmin = true,
                        onSelectWorkspace = {},
                        onSelectBook = {},
                        onOpenLesson = {},
                        onDiscoverBookIndex = { discovered = it }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("library_screen_scroll")
            .performScrollToNode(hasTestTag("discover_registered_book_index_button"))
        composeRule.onNodeWithTag("discover_registered_book_index_button")
            .assertIsDisplayed()
            .assertIsEnabled()
            .performClick()
        assertEquals(book.bookKey, discovered?.bookKey)
        assertEquals(2, discovered?.tocPdfPageStart)
        assertEquals(4, discovered?.tocPdfPageEnd)
    }

    @Test
    fun libraryScreenShowsBookKpis_avoidsAdminCardDuplication_andPrioritizesReviewOrStudio() {
        val approvedOnlyBooks = listOf(sampleBooks().first())
        val workspace = sampleWorkspace(approvedOnlyBooks)
        val progress = sampleProgress(approvedOnlyBooks)
        var capturedBookKey = ""
        var capturedMode: StudioGenerationMode? = null

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    LibraryScreen(
                        workspace = workspace,
                        workspaces = listOf(WorkspaceSummary("ws-g07", "G07", "الصف السابع", 2, 100L)),
                        selectedBookKey = "SCI_P01",
                        selectedLesson = null,
                        activeProvidersCount = 1,
                        bookContentProgress = progress,
                        cloudDraftsState = SyncUiState.Success(emptyList()),
                        cloudProgressState = SyncUiState.Success(emptyList()),
                        onSelectWorkspace = {},
                        onSelectBook = {},
                        onOpenLesson = {},
                        onOpenBookInStudio = { key, mode ->
                            capturedBookKey = key
                            capturedMode = mode
                        }
                    )
                }
            }
        }

        // Library KPIs replace unrelated "API فعال", and Admin's BookContentProgressCard is not duplicated
        composeRule.onNodeWithTag("library_kpi_books").assertIsDisplayed()
        composeRule.onNodeWithTag("library_kpi_lessons").assertIsDisplayed()
        composeRule.onNodeWithTag("library_kpi_readiness").assertIsDisplayed()
        composeRule.onAllNodesWithTag("admin_book_content_progress_card").assertCountEquals(0)
        composeRule.onAllNodesWithText("API فعال").assertCountEquals(0)

        // Priority card triggers direct Studio handoff in BULK_FULL_CONTENT mode
        composeRule.onNodeWithTag("library_screen_scroll")
            .performScrollToNode(hasTestTag("library_priority_studio_button"))
        composeRule.onNodeWithTag("library_priority_studio_button").assertIsDisplayed().performClick()
        assertEquals("SCI_P01", capturedBookKey)
        assertEquals(StudioGenerationMode.BULK_FULL_CONTENT, capturedMode)

        // Maintenance tools stay collapsed by default until toggled, while Sync remains accessible
        composeRule.onAllNodesWithTag("delete_workspace_button").assertCountEquals(0)
        composeRule.onNodeWithTag("library_screen_scroll")
            .performScrollToNode(hasTestTag("library_sync_cloud_button"))
        composeRule.onNodeWithTag("library_sync_cloud_button").assertExists()
    }

    @Test
    fun libraryBookTreeFiltersNeedsReview_triggersBookToStudio_andConfirmsDelete() {
        val workspace = sampleWorkspace()
        val progress = sampleProgress()
        var openedBookKey = ""
        var openedMode: StudioGenerationMode? = null
        var deletedBook: BookRef? = null

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    LibraryScreen(
                        workspace = workspace,
                        workspaces = listOf(WorkspaceSummary("ws-g07", "G07", "الصف السابع", 3, 100L)),
                        selectedBookKey = "SCI_P01",
                        selectedLesson = null,
                        activeProvidersCount = 1,
                        isAdmin = true,
                        bookContentProgress = progress,
                        lessonContentReadiness = mapOf(
                            Triple("SCI_P01", "unit_01", "lesson_01") to LessonContentReadiness(
                                lesson = sampleLessons().first(),
                                hasLessonText = true,
                                hasApprovedExplanation = true,
                                hasInteractiveLesson = false,
                                bookQuestionsCount = 0,
                                reviewedBookQuestionsCount = 0,
                                aiQuestionsCount = 0,
                                reviewedAiQuestionsCount = 0,
                                publishedActivitiesCount = 0,
                                draftsCount = 1,
                                approvedDraftsCount = 1,
                                readinessPercent = 50
                            )
                        ),
                        cloudDraftsState = SyncUiState.Success(emptyList()),
                        cloudProgressState = SyncUiState.Success(emptyList()),
                        onSelectWorkspace = {},
                        onSelectBook = {},
                        onOpenLesson = {},
                        onOpenBookInStudio = { key, mode ->
                            openedBookKey = key
                            openedMode = mode
                        },
                        onDeleteBook = { deletedBook = it }
                    )
                }
            }
        }

        // Priority banner highlights MATH_P01 since requiresReview = true
        composeRule.onNodeWithTag("library_screen_scroll")
            .performScrollToNode(hasTestTag("library_priority_review_button"))
        composeRule.onNodeWithTag("library_priority_review_button").assertIsDisplayed()

        // Selected book SCI_P01 exposes direct Studio handoff buttons
        composeRule.onNodeWithTag("library_screen_scroll")
            .performScrollToNode(hasTestTag("book_bulk_questions_SCI_P01"))
        composeRule.onNodeWithTag("book_bulk_questions_SCI_P01")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()
            .performClick()
        composeRule.waitForIdle()
        assertEquals("SCI_P01", openedBookKey)
        assertEquals(StudioGenerationMode.BULK_QUESTIONS, openedMode)

        // Filter NEEDS_REVIEW keeps MATH_P01 and hides SCI_P01
        composeRule.onNodeWithTag("library_part_dropdown").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_filter_needs_review").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("tree_book_node_SCI_P01").assertCountEquals(0)
        composeRule.onNodeWithTag("tree_book_node_MATH_P01").assertIsDisplayed()

        // Single-book delete opens confirmation dialog and confirms callback
        composeRule.onNodeWithTag("library_screen_scroll")
            .performScrollToNode(hasTestTag("book_delete_MATH_P01"))
        composeRule.onNodeWithTag("book_delete_MATH_P01").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_delete_book_button").assertIsDisplayed().performClick()
        assertEquals("MATH_P01", deletedBook?.bookKey)
    }

    @Test
    fun libraryArchiveRangeIsDraftUntilExplicitSaveAndUsesSelectedPdfPages() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val root = File(context.cacheDir, "library_archive_ui_${System.nanoTime()}").apply { mkdirs() }
        val bookPath = "books/SCI_P01"
        try {
            (2..3).forEach { pdfPage ->
                val relative = requireNotNull(RoomBookIndexProjection.pageImageRelativePath(bookPath, pdfPage))
                val image = File(root, relative).apply { parentFile?.mkdirs() }
                val bitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
                try {
                    FileOutputStream(image).use { output ->
                        check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
                    }
                } finally {
                    bitmap.recycle()
                }
            }

            val books = sampleBooks().map { book ->
                if (book.bookKey == "SCI_P01") book.copy(totalPdfPages = 3) else book
            }
            val workspace = sampleWorkspace(books).copy(rootPath = root.absolutePath)
            var savedRange: Pair<Int, Int>? = null

            composeRule.setContent {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    EduMiniTheme {
                        LibraryScreen(
                            workspace = workspace,
                            workspaces = listOf(WorkspaceSummary("ws-g07", "G07", "الصف السابع", 2, 100L)),
                            selectedBookKey = "SCI_P01",
                            selectedLesson = null,
                            isAdmin = true,
                            cloudDraftsState = SyncUiState.Success(emptyList()),
                            cloudProgressState = SyncUiState.Success(emptyList()),
                            onSelectWorkspace = {},
                            onSelectBook = {},
                            onOpenLesson = {},
                            onSaveTocPageRange = { _, start, end -> savedRange = start to end }
                        )
                    }
                }
            }

            composeRule.onNodeWithTag("library_screen_scroll")
                .performScrollToNode(hasTestTag("open_registered_book_archive_button"))
            composeRule.onNodeWithTag("open_registered_book_archive_button")
                .assertIsDisplayed()
                .assertIsEnabled()
                .performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithText("استعراض أرشيف العلوم").assertExists()
            composeRule.waitUntil(5_000) {
                composeRule.onAllNodesWithText("صفحة PDF 2 من 3").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("toc_set_start_page")
                .performScrollTo()
                .assertIsDisplayed()
                .assertIsEnabled()
                .performClick()
            composeRule.waitForIdle()
            assertEquals(null, savedRange)

            composeRule.onNodeWithTag("toc_image_next_page")
                .assertIsDisplayed()
                .assertIsEnabled()
                .performScrollTo()
                .performClick()
            composeRule.waitForIdle()
            composeRule.waitUntil(5_000) {
                composeRule.onAllNodesWithText("صفحة PDF 3 من 3").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("toc_set_end_page").performClick()
            assertEquals(null, savedRange)

            composeRule.onNodeWithTag("save_toc_page_range_button").assertIsEnabled().performClick()
            assertEquals(2 to 3, savedRange)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun studioScreenAdaptsTab0BetweenSingleLessonAndBulkModes() {
        val books = sampleBooks()
        val lessons = sampleLessons()
        var mode by mutableStateOf(StudioGenerationMode.SINGLE_LESSON)

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    StudioScreen(
                        selectedLesson = lessons.first(),
                        workspaceBooks = books,
                        selectedBookKey = "SCI_P01",
                        studioGenerationMode = mode,
                        onStudioGenerationModeChange = { mode = it },
                        workspaceLessons = lessons,
                        task = TaskType.EXPLANATION,
                        questionCount = 5,
                        selectedQuestionTypeIds = QuestionType.DEFAULT_GENERATION_IDS,
                        questionLanguage = "العربية",
                        questionStyle = "متنوعة",
                        questionDifficulty = QuestionDifficulty.MEDIUM,
                        attachPdfPages = true,
                        sourceText = "",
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
                        onDeletePackage = {}
                    )
                }
            }
        }

        // Single-lesson mode renders task carousel pills and source input
        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_mode_single_lesson"))
        composeRule.onNodeWithTag("studio_mode_single_lesson").assertIsDisplayed()
        composeRule.onNodeWithTag("task_pill_explanation").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("source_input").assertExists()

        // Switch to BULK_QUESTIONS: hides single-lesson task pills & raw source box, shows bulk questions panel
        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_mode_bulk_questions"))
        composeRule.onNodeWithTag("studio_mode_bulk_questions").performClick()
        composeRule.waitForIdle()
        assertEquals(StudioGenerationMode.BULK_QUESTIONS, mode)
        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_bulk_questions_panel"))
        composeRule.onNodeWithTag("studio_bulk_questions_panel").assertIsDisplayed()
        composeRule.onAllNodesWithTag("task_pill_explanation").assertCountEquals(0)
        composeRule.onAllNodesWithTag("source_input").assertCountEquals(0)
        composeRule.onNodeWithTag("question_count_10").assertExists()

        // Switch to BULK_FULL_CONTENT: shows full curriculum pipeline panel
        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_mode_bulk_full_content"))
        composeRule.onNodeWithTag("studio_mode_bulk_full_content").performClick()
        composeRule.waitForIdle()
        assertEquals(StudioGenerationMode.BULK_FULL_CONTENT, mode)
        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_bulk_full_panel"))
        composeRule.onNodeWithTag("studio_bulk_full_panel").assertIsDisplayed()
        composeRule.onAllNodesWithTag("studio_bulk_questions_panel").assertCountEquals(0)
        assertTrue(true)
    }
    @Test
    fun bookMetadataEditorUsesSelectedSubjectsRoomComponentsAndClearsInvalidSelection() {
        val initialDraft = BookIndexIntakeDraft(
            sourceFileName = "book.pdf",
            sourceSha256 = "a".repeat(64),
            totalPdfPages = 20,
            bookTitle = "كتاب تجريبي",
            gradeKey = "G07",
            subjectKey = "ARAB",
            subjectName = "اللغة العربية",
            componentKey = "GRAMMAR",
            editionKey = "2026"
        )
        var draft by mutableStateOf(initialDraft)
        composeRule.setContent {
            EduMiniTheme {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .testTag("book_metadata_test_scroll")
                ) {
                    BookMetadataReviewCard(
                        draft = draft,
                        onUpdateDraft = { transform -> draft = transform(draft) },
                        availableGrades = mapOf("G07" to "الصف السابع"),
                        availableSubjects = mapOf("ARAB" to "اللغة العربية", "ENG" to "اللغة الإنجليزية"),
                        availableComponentsBySubject = mapOf(
                            "ARAB" to mapOf("GRAMMAR" to "النحو"),
                            "ENG" to mapOf("COURSE" to "كتاب الطالب")
                        )
                    )
                }
            }
        }

        composeRule.onNodeWithTag("book_metadata_test_scroll")
            .performScrollToNode(hasTestTag("review_component_dropdown"))
        composeRule.onNodeWithTag("review_component_dropdown").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("review_component_pill_GRAMMAR").assertIsDisplayed()
        composeRule.onAllNodesWithTag("review_component_pill_COURSE").assertCountEquals(0)
        // Dismiss component menu before opening subject dropdown
        composeRule.onNodeWithTag("review_component_pill_GRAMMAR").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("book_metadata_test_scroll")
            .performScrollToNode(hasTestTag("review_subject_dropdown"))
        composeRule.onNodeWithTag("review_subject_dropdown").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("review_subject_pill_ENG").performClick()
        composeRule.waitForIdle()

        assertEquals("ENG", draft.subjectKey)
        assertEquals(null, draft.componentKey)
        composeRule.onNodeWithTag("book_metadata_test_scroll")
            .performScrollToNode(hasTestTag("review_component_dropdown"))
        composeRule.onNodeWithTag("review_component_dropdown").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("review_component_pill_GRAMMAR").assertCountEquals(0)
        composeRule.onNodeWithTag("review_component_pill_COURSE").assertIsDisplayed()
        composeRule.onNodeWithTag("review_component_pill_none").assertIsDisplayed()
    }

    @Test
    fun subjectComponentManagerPersistsToRoomReloadsAndScopesComponentsToSelectedSubject() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "component-manager-ui-${System.nanoTime()}.db"
        val db = Room.databaseBuilder(context, EduMiniDatabase::class.java, databaseName)
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()
        try {
            val catalogDao = db.curriculumCatalogDao()
            catalogDao.registerCustomComponent("ARAB", "GRAMMAR", "النحو")

            var grades by mutableStateOf(
                catalogDao.getEntries("GRADE").filter { it.isEnabled }.associate { it.catalogKey to it.displayName }
            )
            var subjects by mutableStateOf(
                catalogDao.getEntries("SUBJECT").filter { it.isEnabled }.associate { it.catalogKey to it.displayName }
            )
            var componentsBySubject by mutableStateOf(
                subjects.keys.associateWith { key ->
                    catalogDao.getComponentsForSubject(key).associate { it.catalogKey to it.displayName }
                }
            )
            var bookDraft by mutableStateOf(
                BookIndexIntakeDraft(
                    sourceFileName = "book.pdf",
                    sourceSha256 = "a".repeat(64),
                    totalPdfPages = 20,
                    bookTitle = "كتاب تجريبي",
                    gradeKey = "G07",
                    subjectKey = "ARAB",
                    subjectName = "اللغة العربية",
                    componentKey = "GRAMMAR",
                    editionKey = "2026"
                )
            )

            composeRule.setContent {
                EduMiniTheme {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .testTag("component_manager_test_scroll")
                    ) {
                        SubjectComponentsManagementCard(
                            grades = grades,
                            subjects = subjects,
                            componentsBySubject = componentsBySubject,
                            onRegisterComponent = { subject, key, name ->
                                runBlocking {
                                    catalogDao.registerCustomComponent(subject, key, name)
                                    // Same Room reload sequence used by MainViewModel after registration.
                                    grades = catalogDao.getEntries("GRADE")
                                        .filter { it.isEnabled }
                                        .associate { it.catalogKey to it.displayName }
                                    subjects = catalogDao.getEntries("SUBJECT")
                                        .filter { it.isEnabled }
                                        .associate { it.catalogKey to it.displayName }
                                    componentsBySubject = subjects.keys.associateWith { subjectKey ->
                                        catalogDao.getComponentsForSubject(subjectKey)
                                            .associate { it.catalogKey to it.displayName }
                                    }
                                }
                            }
                        )
                        BookMetadataReviewCard(
                            draft = bookDraft,
                            onUpdateDraft = { transform -> bookDraft = transform(bookDraft) },
                            availableGrades = grades,
                            availableSubjects = subjects,
                            availableComponentsBySubject = componentsBySubject
                        )
                    }
                }
            }

            composeRule.onNodeWithTag("catalog_subject_dropdown").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("catalog_subject_ENG").performClick()
            composeRule.onNodeWithTag("open_add_subject_component_dialog").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("component_grade_dropdown").assertIsDisplayed()
            composeRule.onNodeWithTag("component_subject_dropdown").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("component_subject_ENG").performClick()
            composeRule.onNodeWithTag("catalog_component_key_input").performTextInput("READING")
            composeRule.onNodeWithTag("catalog_component_name_input").performTextInput("قارئ إضافي")
            composeRule.onNodeWithTag("catalog_component_name_input").assertTextContains("قارئ إضافي")
            composeRule.onNodeWithTag("catalog_register_component_button")
                .assertIsEnabled().performClick()
            composeRule.waitForIdle()

            assertEquals("قارئ إضافي", catalogDao.getEntry("COMPONENT", "READING")?.displayName)
            assertEquals(listOf("ENG"), catalogDao.getSubjectsForComponent("READING"))
            assertTrue(catalogDao.getComponentsForSubject("ENG").any { it.catalogKey == "READING" })
            assertTrue(catalogDao.getComponentsForSubject("ARAB").none { it.catalogKey == "READING" })
            assertTrue(
                CurriculumCatalogPathResolver(catalogDao).parse("G07/2026/ENG/READING/P01")
                    is WorkspacePathContract.ParseResult.Resolved
            )
            assertTrue(
                CurriculumCatalogPathResolver(catalogDao).parse("G07/2026/ARAB/READING/P01")
                    is WorkspacePathContract.ParseResult.Invalid
            )

            composeRule.onNodeWithTag("catalog_subject_dropdown").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("catalog_subject_ENG").performClick()
            composeRule.onAllNodesWithText("• قارئ إضافي (READING)").assertCountEquals(1)
            composeRule.onNodeWithTag("catalog_subject_dropdown").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("catalog_subject_ARAB").performClick()
            composeRule.onAllNodesWithText("• النحو (GRAMMAR)").assertCountEquals(1)
            composeRule.onAllNodesWithText("• قارئ إضافي (READING)").assertCountEquals(0)

            // The same Room-reloaded catalog must immediately feed the book-registration UI dropdowns.
            composeRule.onNodeWithTag("component_manager_test_scroll")
                .performScrollToNode(hasTestTag("review_subject_dropdown"))
            composeRule.onNodeWithTag("review_subject_dropdown").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("review_subject_pill_ENG").performScrollTo().performClick()
            composeRule.waitForIdle()
            assertEquals("ENG", bookDraft.subjectKey)
            assertEquals(null, bookDraft.componentKey)
            assertTrue(componentsBySubject["ENG"]?.containsKey("WORKBOOK") == true)

            composeRule.onNodeWithTag("review_component_dropdown").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("review_component_pill_WORKBOOK").assertIsDisplayed()
            composeRule.onAllNodesWithTag("review_component_pill_GRAMMAR").assertCountEquals(0)
            composeRule.onNodeWithTag("review_component_pill_WORKBOOK").performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("component_manager_test_scroll")
                .performScrollToNode(hasTestTag("review_subject_dropdown"))
            composeRule.onNodeWithTag("review_subject_dropdown").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("review_subject_pill_ARAB").performScrollTo().performClick()
            composeRule.waitForIdle()
            assertEquals("ARAB", bookDraft.subjectKey)
            composeRule.onNodeWithTag("review_component_dropdown").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("review_component_pill_GRAMMAR").assertIsDisplayed()
            composeRule.onAllNodesWithTag("review_component_pill_WORKBOOK").assertCountEquals(0)
        } finally {
            db.close()
            context.deleteDatabase(databaseName)
        }
        Unit
    }

    @Test
    fun studioScreenResolvesV3ImagesFiltersDraftsByTaskAndHidesFullPromptExposures() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempRoot = File(context.cacheDir, "studio-v3-ui-${System.nanoTime()}").apply { mkdirs() }
        try {
            val bookDir = File(tempRoot, "G07/2026/SCI/P01").apply { mkdirs() }
            File(bookDir, "1.png").writeBytes(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47))
            File(bookDir, "2.png").writeBytes(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47))

            val v3Book = BookRef(
                bookKey = "G07|2026|SCI|BASE|P01",
                title = "العلوم",
                subjectKey = "SCI",
                subjectName = "العلوم والحياة",
                editionKey = "2026",
                partKey = "P01",
                relativePath = "G07/2026/SCI/P01",
                schemaVersion = "edu.book_index.v3",
                lessonsCount = 1
            )
            val v3Lesson = LessonRef(
                grade = "G07",
                rootPath = tempRoot.absolutePath,
                bookKey = v3Book.bookKey,
                bookTitle = v3Book.title,
                subjectKey = "SCI",
                unitKey = "U01",
                unitTitle = "الوحدة الأولى",
                lessonKey = "L01",
                title = "المادة",
                printedPageStart = 1,
                printedPageEnd = 2
            )
            val explanationDraft = DraftRecord(
                id = "draft_exp_1",
                workspaceId = "ws_v3",
                grade = "G07",
                bookKey = v3Book.bookKey,
                unitKey = v3Lesson.unitKey,
                lessonKey = v3Lesson.lessonKey,
                task = TaskType.EXPLANATION,
                title = "مسودة الشرح المعتمدة",
                provider = "GEMINI",
                model = "gemini-2.5-flash",
                content = "محتوى شرح الدرس المختار",
                status = DraftStatus.APPROVED.id,
                version = 1,
                createdAt = "2026-12-04T00:00:00Z"
            )
            val questionsDraft = explanationDraft.copy(
                id = "draft_q_1",
                task = TaskType.QUESTIONS,
                title = "مسودة الأسئلة الأخرى",
                content = "محتوى أسئلة أخرى غير مطابقة"
            )

            composeRule.setContent {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    EduMiniTheme {
                        StudioScreen(
                            selectedLesson = v3Lesson,
                            workspaceBooks = listOf(v3Book),
                            selectedBookKey = v3Book.bookKey,
                            studioGenerationMode = StudioGenerationMode.SINGLE_LESSON,
                            workspaceLessons = listOf(v3Lesson),
                            workspaceRootPath = tempRoot.absolutePath,
                            task = TaskType.EXPLANATION,
                            questionCount = 5,
                            selectedQuestionTypeIds = QuestionType.DEFAULT_GENERATION_IDS,
                            questionLanguage = "العربية",
                            questionStyle = "متنوعة",
                            questionDifficulty = QuestionDifficulty.MEDIUM,
                            attachPdfPages = true,
                            sourceText = "",
                            extraInstructions = "",
                            generatedResult = "",
                            packageSourcePages = "",
                            lessonDrafts = listOf(explanationDraft, questionsDraft),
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
                            onDeletePackage = {}
                        )
                    }
                }
            }

            composeRule.waitForIdle()
            // v3 printed page range (1..2) resolves into 2 source page images
            composeRule.onNodeWithTag("studio_screen_scroll")
                .performScrollToNode(hasTestTag("attach_lesson_images_checkbox"))
            composeRule.onNodeWithText("2 صورة صفحة").assertIsDisplayed()

            // No full prompt exposure or legacy prompt copy/sources buttons
            composeRule.onAllNodesWithText("معاينة البرومبت المركّب", substring = true).assertCountEquals(0)
            composeRule.onAllNodesWithText("نسخ البرومبت", substring = true).assertCountEquals(0)
            composeRule.onAllNodesWithText("مصادر البرومبت", substring = true).assertCountEquals(0)

            // Tab badge and drafts list filter strictly by studioTask (EXPLANATION -> 1 draft)
            composeRule.onNodeWithTag("studio_screen_scroll")
                .performScrollToNode(hasTestTag("studio_tab_output"))
            composeRule.onNodeWithTag("studio_tab_output").assertTextContains("الناتج والمسودات (1)")
            composeRule.onNodeWithTag("studio_tab_output").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("studio_screen_scroll")
                .performScrollToNode(hasText("محتوى شرح الدرس المختار", substring = true))
            composeRule.onNodeWithText("محتوى شرح الدرس المختار", substring = true).assertIsDisplayed()
            composeRule.onAllNodesWithText("محتوى أسئلة أخرى غير مطابقة", substring = true).assertCountEquals(0)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun studioScreenSupportsSingleLessonFullContent15StagesAndConceptFirstQuestionUi() {
        val v3Book = BookRef(
            bookKey = "G07|2026|SCI|BASE|P01",
            title = "العلوم",
            subjectKey = "SCI",
            subjectName = "العلوم والحياة",
            editionKey = "2026",
            partKey = "P01",
            relativePath = "G07/2026/SCI/P01",
            schemaVersion = "edu.book_index.v3",
            lessonsCount = 1
        )
        val v3Lesson = LessonRef(
            grade = "G07",
            rootPath = "/tmp/ws",
            bookKey = v3Book.bookKey,
            bookTitle = v3Book.title,
            subjectKey = "SCI",
            unitKey = "U01",
            unitTitle = "الوحدة الأولى",
            lessonKey = "L01",
            title = "المادة",
            printedPageStart = 1,
            printedPageEnd = 2
        )
        val draftConcept = com.example.model.LessonConceptOption(
            id = "",
            conceptKey = "C1",
            title = "حالات المادة",
            reviewStatus = "DRAFT"
        )
        val approvedConcept = com.example.model.LessonConceptOption(
            id = "concept-states",
            conceptKey = "C1",
            title = "حالات المادة",
            reviewStatus = "APPROVED"
        )
        val coverageReport = com.example.model.QuestionConceptCoverageReport(
            totalQuestions = 3,
            linkedQuestionsCount = 2,
            unresolvedLinksCount = 1,
            unspecifiedConceptCount = 0,
            approvedConceptCount = 2,
            coveredApprovedConcepts = listOf(approvedConcept),
            uncoveredApprovedConcepts = listOf(
                com.example.model.LessonConceptOption("concept-density", "C2", "الكثافة", reviewStatus = "APPROVED")
            ),
            heavyConcepts = listOf(approvedConcept to 2),
            diagnostics = listOf(
                com.example.model.QuestionConceptLinkDiagnostic(
                    questionIndex = 1,
                    promptPreview = "سؤال ١",
                    rawConceptId = "concept-states",
                    rawConceptTag = "حالات المادة",
                    resolvedConceptId = "concept-states",
                    resolvedConceptTitle = "حالات المادة",
                    status = com.example.model.QuestionConceptResolutionStatus.LINKED
                )
            )
        )

        var mode by mutableStateOf(StudioGenerationMode.SINGLE_LESSON)
        var currentTask by mutableStateOf(TaskType.QUESTIONS)
        var experimentalDraftsEnabled by mutableStateOf(false)

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    StudioScreen(
                        selectedLesson = v3Lesson,
                        workspaceBooks = listOf(v3Book),
                        selectedBookKey = v3Book.bookKey,
                        studioGenerationMode = mode,
                        onStudioGenerationModeChange = { mode = it },
                        workspaceLessons = listOf(v3Lesson),
                        task = currentTask,
                        questionCount = 5,
                        selectedQuestionTypeIds = QuestionType.DEFAULT_GENERATION_IDS,
                        questionLanguage = "العربية",
                        questionStyle = "متنوعة",
                        questionDifficulty = QuestionDifficulty.MEDIUM,
                        attachPdfPages = false,
                        approvedLessonConcepts = emptyList(),
                        draftLessonConcepts = listOf(draftConcept),
                        allowExperimentalDraftConceptsForQuestions = experimentalDraftsEnabled,
                        onToggleExperimentalDraftConceptsForQuestions = {
                            experimentalDraftsEnabled = !experimentalDraftsEnabled
                        },
                        questionConceptCoverage = coverageReport,
                        sourceText = "",
                        extraInstructions = "",
                        generatedResult = "{\"questions\":[]}",
                        packageSourcePages = "",
                        lessonDrafts = emptyList(),
                        lessonPackages = emptyList(),
                        isBusy = false,
                        onBackToLibrary = {},
                        onSelectTask = { currentTask = it },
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
                        onDeletePackage = {}
                    )
                }
            }
        }

        // Concept-first grounding card appears on QUESTIONS without approved concepts
        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_question_concept_grounding_card"))
        composeRule.onNodeWithTag("studio_question_concept_grounding_card")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("studio_experimental_draft_concepts_toggle")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertTrue(experimentalDraftsEnabled)

        // Switching to Output tab shows coverage diagnostic card
        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_tab_output"))
        composeRule.onNodeWithTag("studio_tab_output").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_question_concept_coverage_card"))
        composeRule.onNodeWithTag("studio_question_concept_coverage_card")
            .performScrollTo()
            .assertIsDisplayed()

        // Navigate back to Compose tab & switch to SINGLE_LESSON_FULL_CONTENT (15 stages)
        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_tab_compose"))
        composeRule.onNodeWithTag("studio_tab_compose").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_mode_single_lesson_full_content"))
        composeRule.onNodeWithTag("studio_mode_single_lesson_full_content")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_single_lesson_full_panel"))
        composeRule.onNodeWithTag("studio_single_lesson_full_panel")
            .performScrollTo()
            .assertIsDisplayed()
        com.example.data.ai.LessonAuthoringOrchestrator.fullLessonPlan().forEach { stage ->
            composeRule.onNodeWithTag("studio_screen_scroll")
                .performScrollToNode(hasTestTag("full_lesson_stage_${stage.id}"))
            composeRule.onNodeWithTag("full_lesson_stage_${stage.id}")
                .performScrollTo()
                .assertIsDisplayed()
        }

        // Clicking CTA goes to CONCEPTS task
        composeRule.onNodeWithTag("full_lesson_stage_concepts")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertEquals(StudioGenerationMode.SINGLE_LESSON, mode)
        assertEquals(TaskType.CONCEPTS, currentTask)
    }

}
