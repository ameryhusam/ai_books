package com.example.ui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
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
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CurriculumCatalogSeedCallback
import com.example.data.local.EduMiniDatabase
import com.example.data.workspace.WorkspacePathContract
import com.example.model.BookRef
import com.example.model.ImportedWorkspace
import com.example.model.LearnerProfile
import com.example.model.LessonRef
import com.example.model.ParentProfile
import com.example.model.UserRole
import com.example.model.WorkspaceSummary
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.theme.EduMiniTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CurriculumCatalogAndAdminRedesignTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun catalogSeedsOnceAndDoesNotResurrectDeletedEntries() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "catalog_seed_once_${System.nanoTime()}.db"
        context.deleteDatabase(dbName)

        var db = Room.databaseBuilder(context, EduMiniDatabase::class.java, dbName)
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()
        try {
            val catalog = db.curriculumCatalogDao()
            assertEquals(12, catalog.getEntries("GRADE").size)
            assertEquals(2, catalog.getEntries("TERM").size)
            assertTrue(catalog.getEntries("SUBJECT").size >= 11)
            assertTrue(catalog.getEntries("COMPONENT").size >= 5)
            assertNotNull(catalog.getSeedState("builtin_catalog"))
            assertTrue(catalog.getAllGradeSubjectsSnapshot().isNotEmpty())
            assertTrue(catalog.getAllGradeTermsSnapshot().isNotEmpty())

            // Delete a built-in grade and rename a built-in term
            catalog.deleteEntry("GRADE", "G12")
            catalog.updateDisplayName("TERM", "TERM_1", "الفصل الأول (معدل)")
            assertNull(catalog.getEntry("GRADE", "G12"))
        } finally {
            db.close()
        }

        // Re-open with the same seed callback — deleted G12 must stay deleted & rename preserved
        db = Room.databaseBuilder(context, EduMiniDatabase::class.java, dbName)
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()
        try {
            val catalog = db.curriculumCatalogDao()
            assertNull(catalog.getEntry("GRADE", "G12"))
            assertEquals("الفصل الأول (معدل)", catalog.getEntry("TERM", "TERM_1")?.displayName)
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun workspacePathContractAcceptsCustomSubjectAndTermFromSnapshot() {
        val snapshot = WorkspacePathContract.CatalogSnapshot(
            knownKeysByKind = mapOf(
                "GRADE" to setOf("G04"),
                "SUBJECT" to setOf("CS"),
                "COMPONENT" to setOf("LAB")
            ),
            componentKeysBySubject = mapOf("CS" to setOf("LAB")),
            subjectsByGrade = mapOf("G04" to setOf("CS")),
            knownTermKeys = setOf("TERM_1", "TERM_3")
        )
        val parsed = WorkspacePathContract.parse(
            relativePath = "G04/2026/CS/LAB/TERM_3",
            catalog = snapshot
        )
        assertTrue("Expected custom subject/term/component to resolve, got $parsed", parsed is WorkspacePathContract.ParseResult.Resolved)
        val resolved = (parsed as WorkspacePathContract.ParseResult.Resolved).value
        assertEquals("G04", resolved.gradeKey)
        assertEquals("CS", resolved.subjectKey)
        assertEquals("TERM_3", resolved.partKey)
        assertEquals("LAB", resolved.componentKey)
    }

    @Test
    fun adminDashboardRemovesHeroAndImportWidgetsAndShowsDynamicFabAndCompactBanner() {
        var libraryOpened = false
        val unassigned = LearnerProfile(userId = "u_unassigned", displayName = "سعيد", enrolledGradeKey = null)
        val parent = ParentProfile(userId = "p1", displayName = "أم سعيد")
        val grades = listOf(CurriculumCatalogEntryItem("GRADE", "G04", "الصف الرابع", true, true))
        val subjects = listOf(CurriculumCatalogEntryItem("SUBJECT", "MATH", "الرياضيات", true, true))
        val terms = listOf(CurriculumCatalogEntryItem("TERM", "TERM_1", "الفصل الدراسي الأول", true, true))

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    Box(modifier = Modifier.width(412.dp).height(915.dp)) {
                        AdminDashboardScreen(
                            workspaces = listOf(WorkspaceSummary("ws4", "G04", "الصف الرابع", 2, 1L)),
                            activeWorkspaceId = "ws4",
                            availableLearners = listOf(unassigned),
                            activeLearner = unassigned,
                            availableParents = listOf(parent),
                            parentLinksByParentId = mapOf("p1" to listOf("u_unassigned")),
                            curriculumAllGrades = grades,
                            curriculumAllSubjects = subjects,
                            curriculumAllTerms = terms,
                            curriculumGradeTerms = mapOf("G04" to setOf("TERM_1")),
                            curriculumSubjectGrades = mapOf("MATH" to setOf("G04")),
                            onCreateClassroom = { _, _ -> },
                            onOpenClassInLibrary = {},
                            onDeleteClassroom = {},
                            onAddLearner = { _, _ -> },
                            onUpdateLearnerGrade = { _, _ -> },
                            onDeleteLearner = {},
                            onOpenLibrary = { libraryOpened = true }
                        )
                    }
                }
            }
        }

        // Strict no-duplication checks: no hero card, no local PDF picker, no book content progress card
        composeRule.onAllNodesWithTag("admin_hero_card").assertCountEquals(0)
        composeRule.onAllNodesWithTag("local_pdf_picker_card").assertCountEquals(0)
        composeRule.onAllNodesWithTag("book_content_progress_card").assertCountEquals(0)

        // Compact jump-to-Library banner works
        composeRule.onNodeWithTag("admin_open_library_shortcut").assertIsDisplayed().performClick()
        assertTrue(libraryOpened)

        // 3 equal-height KPI cards
        composeRule.onNodeWithTag("admin_kpi_classes").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_kpi_students").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_kpi_unassigned").assertIsDisplayed()

        // Dynamic FAB updates across all 4 tabs
        composeRule.onNodeWithTag("admin_primary_fab").assertTextContains("إضافة صف")

        composeRule.onNodeWithTag("admin_tab_subjects").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_primary_fab").assertTextContains("إضافة مادة")

        composeRule.onNodeWithTag("admin_tab_students").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_primary_fab").assertTextContains("إضافة مستخدم")

        composeRule.onNodeWithTag("admin_tab_parents").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_primary_fab").assertTextContains("إضافة ولي أمر")

        // Open Parent-Student linking bottom sheet
        composeRule.onNodeWithTag("admin_dashboard_list")
            .performScrollToNode(hasTestTag("admin_parent_card_p1"))
        composeRule.onNodeWithTag("admin_parent_manage_links_p1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_parent_links_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_parent_link_item_u_unassigned").assertIsDisplayed()
    }

    @Test
    fun libraryHidesComponentsManagementAndGatesNonAdminAndShowsSafNoticeForAdmin() {
        val safWorkspace = ImportedWorkspace(
            workspaceId = "ws_saf",
            gradeKey = "G04",
            rootPath = "content://com.android.externalstorage.documents/tree/primary",
            title = "الصف الرابع",
            books = listOf(
                BookRef(
                    bookKey = "G04_MATH",
                    title = "الرياضيات",
                    subjectKey = "MATH",
                    relativePath = "books/math",
                    lessonsCount = 1,
                    termKey = "TERM_1"
                )
            ),
            lessons = listOf(
                LessonRef(
                    grade = "G04",
                    rootPath = "content://com.android.externalstorage.documents/tree/primary",
                    bookKey = "G04_MATH",
                    bookTitle = "الرياضيات",
                    subjectKey = "MATH",
                    unitKey = "U1",
                    unitTitle = "الوحدة الأولى",
                    lessonKey = "L1",
                    title = "الأعداد",
                    sortOrder = 1
                )
            ),
            filesCount = 1,
            warnings = emptyList()
        )

        // Admin on SAF workspace sees notice, NO SubjectComponentsManagementCard
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    Box(modifier = Modifier.width(412.dp).height(915.dp)) {
                        LibraryScreen(
                            workspace = safWorkspace,
                            workspaces = listOf(WorkspaceSummary("ws_saf", "G04", "الصف الرابع", 1, 1L)),
                            selectedBookKey = "G04_MATH",
                            selectedLesson = null,
                            isAdmin = true,
                            userRole = UserRole.ADMIN,
                            curriculumGrades = mapOf("G04" to "الصف الرابع"),
                            curriculumSubjects = mapOf("MATH" to "الرياضيات"),
                            curriculumTerms = mapOf("TERM_1" to "الفصل الدراسي الأول"),
                            onSelectWorkspace = {},
                            onSelectBook = {},
                            onOpenLesson = {}
                        )
                    }
                }
            }
        }

        composeRule.onAllNodesWithTag("subject_components_management_card").assertCountEquals(0)
        composeRule.onNodeWithTag("library_screen_scroll")
            .performScrollToNode(hasTestTag("library_saf_archive_notice"))
        composeRule.onNodeWithTag("library_saf_archive_notice").assertIsDisplayed()
        composeRule.onNodeWithTag("library_screen_scroll")
            .performScrollToNode(hasTestTag("tree_book_node_G04_MATH"))
        composeRule.onAllNodesWithText("الفصل الدراسي الأول").fetchSemanticsNodes().let {
            assertFalse("Expected term label to be visible on book card", it.isEmpty())
        }
    }

    @Test
    fun libraryNonAdminHidesPdfPickerSafNoticeAndDeleteButtons() {
        val safWorkspace = ImportedWorkspace(
            workspaceId = "ws_saf_student",
            gradeKey = "G04",
            rootPath = "content://com.android.externalstorage.documents/tree/primary",
            title = "الصف الرابع",
            books = listOf(
                BookRef(
                    bookKey = "G04_MATH",
                    title = "الرياضيات",
                    subjectKey = "MATH",
                    relativePath = "books/math",
                    lessonsCount = 1,
                    termKey = "TERM_1"
                )
            ),
            lessons = listOf(
                LessonRef(
                    grade = "G04",
                    rootPath = "content://com.android.externalstorage.documents/tree/primary",
                    bookKey = "G04_MATH",
                    bookTitle = "الرياضيات",
                    subjectKey = "MATH",
                    unitKey = "U1",
                    unitTitle = "الوحدة الأولى",
                    lessonKey = "L1",
                    title = "الأعداد",
                    sortOrder = 1
                )
            ),
            filesCount = 1,
            warnings = emptyList()
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    Box(modifier = Modifier.width(412.dp).height(915.dp)) {
                        LibraryScreen(
                            workspace = safWorkspace,
                            workspaces = listOf(WorkspaceSummary("ws_saf_student", "G04", "الصف الرابع", 1, 1L)),
                            selectedBookKey = "G04_MATH",
                            selectedLesson = null,
                            isAdmin = false,
                            userRole = UserRole.LEARNER,
                            curriculumGrades = mapOf("G04" to "الصف الرابع"),
                            curriculumSubjects = mapOf("MATH" to "الرياضيات"),
                            curriculumTerms = mapOf("TERM_1" to "الفصل الدراسي الأول"),
                            onSelectWorkspace = {},
                            onSelectBook = {},
                            onOpenLesson = {}
                        )
                    }
                }
            }
        }

        composeRule.onAllNodesWithTag("subject_components_management_card").assertCountEquals(0)
        composeRule.onAllNodesWithTag("library_local_pdf_picker_card").assertCountEquals(0)
        composeRule.onAllNodesWithTag("library_saf_archive_notice").assertCountEquals(0)
        composeRule.onAllNodesWithTag("book_delete_G04_MATH").assertCountEquals(0)
    }

    @Test
    fun adminDashboardHidesPreSeededCatalogGradesByDefaultAndAddsFromCatalogOrCustom() {
        val preSeededGrades = (1..12).map { num ->
            val key = "G" + num.toString().padStart(2, '0')
            CurriculumCatalogEntryItem("GRADE", key, "الصف $num", isEnabled = true, isBuiltIn = true)
        }
        val terms = listOf(CurriculumCatalogEntryItem("TERM", "TERM_1", "الفصل الأول", isEnabled = true, isBuiltIn = true))
        val learner = LearnerProfile(userId = "u1", displayName = "طالب", enrolledGradeKey = null)
        val capturedAdds = mutableListOf<Triple<String?, String, Boolean>>()

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    Box(modifier = Modifier.width(412.dp).height(915.dp)) {
                        AdminDashboardScreen(
                            workspaces = emptyList(),
                            activeWorkspaceId = null,
                            availableLearners = listOf(learner),
                            activeLearner = learner,
                            curriculumAllGrades = preSeededGrades,
                            curriculumAllTerms = terms,
                            onCreateClassroom = { _, _ -> },
                            onOpenClassInLibrary = {},
                            onDeleteClassroom = {},
                            onAddLearner = { _, _ -> },
                            onUpdateLearnerGrade = { _, _ -> },
                            onDeleteLearner = {},
                            onActivateOrAddGrade = { key, name, _, createWs ->
                                capturedAdds += Triple(key, name, createWs)
                            }
                        )
                    }
                }
            }
        }

        // Pre-seeded 12 grades must NOT appear as active grade cards or inflate KPI count
        composeRule.onNodeWithTag("admin_kpi_classes").assertTextContains("0")
        composeRule.onAllNodesWithTag("admin_grade_card_G01").assertCountEquals(0)
        composeRule.onAllNodesWithTag("admin_grade_card_G04").assertCountEquals(0)
        composeRule.onAllNodesWithTag("admin_grade_card_G12").assertCountEquals(0)

        // Empty state is shown and Reference Catalog drawer starts collapsed
        composeRule.onAllNodesWithText("لا توجد صفوف مضافة في الواجهة بعد").fetchSemanticsNodes().let {
            assertFalse("Expected empty state message", it.isEmpty())
        }
        composeRule.onNodeWithTag("admin_dashboard_list")
            .performScrollToNode(hasTestTag("admin_reference_catalog_card"))
        composeRule.onAllNodesWithTag("admin_reference_grade_row_G04").assertCountEquals(0)
        composeRule.onNodeWithTag("admin_reference_catalog_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_reference_grade_activate_G04")
            .performScrollTo()
            .assertIsDisplayed()

        // Clicking FAB opens AddEditGradeDialog with Catalog mode active (first available G01)
        composeRule.onNodeWithTag("admin_primary_fab").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_dialog_grade_catalog_picker").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_dialog_grade_save").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(Triple("G01", "الصف 1", true)), capturedAdds)

        // Open dialog again, switch to Custom mode, enter Arabic name ONLY (key auto-generated)
        composeRule.onNodeWithTag("admin_primary_fab").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_dialog_grade_mode_custom").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_dialog_grade_name").performClick()
        composeRule.onNodeWithTag("admin_dialog_grade_name").performTextInput("الصف التمهيدي")
        composeRule.onNodeWithTag("admin_dialog_grade_save").performClick()
        composeRule.waitForIdle()
        assertEquals(2, capturedAdds.size)
        assertNull(capturedAdds[1].first)
        assertEquals("الصف التمهيدي", capturedAdds[1].second)
        assertTrue(capturedAdds[1].third)
    }

    @Test
    fun activateOrAddClassroomReusesCatalogGradeAutoGeneratesCustomKeyAndDeletesCleanly() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "admin_classroom_lifecycle_${System.nanoTime()}.db"
        context.deleteDatabase(dbName)
        val db = Room.databaseBuilder(context, EduMiniDatabase::class.java, dbName)
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()
        try {
            val repo = com.example.data.repository.EduMiniRepository(
                dao = db.eduMiniDao(),
                providerStorage = com.example.data.security.ProviderStorage(context),
                workspaceImporter = com.example.data.workspace.WorkspaceImporter(context),
                aiGenerationService = com.example.data.ai.AiGenerationService(),
                pdfBookSplitter = com.example.data.workspace.PdfBookSplitter(context),
                interactivePackageImporter = com.example.data.packageimport.InteractivePackageImporter(context),
                appContext = context,
                curriculumCatalogDao = db.curriculumCatalogDao(),
                roomDatabase = db
            )

            // 1. Activate pre-seeded G04 without duplicate key failure
            val wsBuiltIn = repo.activateOrAddClassroom("G04", "الصف الرابع", setOf("TERM_1"), createWorkspace = true)
            assertNotNull(wsBuiltIn)
            assertEquals("G04", wsBuiltIn?.gradeKey)
            assertEquals(12, db.curriculumCatalogDao().getEntries("GRADE").size)

            // 2. Add custom grade with blank key -> auto-generated valid key
            val wsCustom = repo.activateOrAddClassroom(null, "الصف التمهيدي", setOf("TERM_1"), createWorkspace = true)
            assertNotNull(wsCustom)
            assertTrue(Regex("^[A-Z][A-Z0-9_]{1,31}$").matches(wsCustom!!.gradeKey))
            assertEquals(13, db.curriculumCatalogDao().getEntries("GRADE").size)

            // 3. Delete empty built-in classroom -> removes workspace & keeps built-in catalog intact
            val removedBuiltIn = repo.deleteOrDisableCurriculumGrade("G04")
            assertTrue(removedBuiltIn)
            assertNotNull(db.curriculumCatalogDao().getEntry("GRADE", "G04"))
            assertNull(db.curriculumCatalogDao().getEntry("GRADE", "G04")?.isEnabled?.takeIf { !it })

            // 4. Delete empty custom classroom -> deletes workspace & hard-deletes custom catalog entry
            val removedCustom = repo.deleteOrDisableCurriculumGrade(wsCustom.gradeKey)
            assertTrue(removedCustom)
            assertNull(db.curriculumCatalogDao().getEntry("GRADE", wsCustom.gradeKey))
            assertEquals(12, db.curriculumCatalogDao().getEntries("GRADE").size)
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }
}
