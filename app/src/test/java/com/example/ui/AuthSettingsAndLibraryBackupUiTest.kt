package com.example.ui

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.model.BookRef
import com.example.model.ImportedWorkspace
import com.example.model.LearnerProfile
import com.example.model.ParentProfile
import com.example.model.ProviderType
import com.example.model.SyncUiState
import com.example.model.WorkspaceSummary
import com.example.ui.auth.AuthScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.RoleEntryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.EduMiniTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AuthSettingsAndLibraryBackupUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun authScreenTwoTabsSwitchAndCreateLocalLearnerAndParent() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("edumini_learner_profiles", Context.MODE_PRIVATE)
            .edit().clear().commit()

        var demoBypassed = false
        composeRule.setContent {
            EduMiniTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    AuthScreen(
                        onAuthSuccess = {},
                        onBypassForDemo = { demoBypassed = true }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("auth_tab_google").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_tab_local").assertIsDisplayed().performClick()

        composeRule.onNodeWithTag("auth_add_learner_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auth_new_learner_name_input").performTextInput("عمر")
        composeRule.onNodeWithTag("auth_learner_grade_dropdown").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auth_new_learner_grade_G04").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auth_confirm_add_learner_button").performClick()

        val savedProfiles = context.getSharedPreferences("edumini_learner_profiles", Context.MODE_PRIVATE)
            .getString("profiles_json", "")
            .orEmpty()
        assertTrue("Expected عمر in $savedProfiles", savedProfiles.contains("عمر"))
        assertTrue("Expected G04 in $savedProfiles", savedProfiles.contains("G04"))

        composeRule.onNodeWithTag("auth_add_parent_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("auth_new_parent_name_input").performTextInput("والد عمر")
        composeRule.onNodeWithTag("auth_confirm_add_parent_button").performClick()

        composeRule.onNodeWithTag("demo_mode_button").performScrollTo().performClick()
        assertTrue(demoBypassed)
    }

    @Test
    fun roleEntryScreenAllowsAddingLearnerAndParentDirectly() {
        var addedLearner: Pair<String, String?>? = null
        var addedParent: String? = null

        composeRule.setContent {
            EduMiniTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    RoleEntryScreen(
                        workspace = null,
                        workspaces = listOf(
                            WorkspaceSummary("ws-g05", "G05", "الصف الخامس", 2, 1L)
                        ),
                        availableLearners = listOf(LearnerProfile.DEFAULT),
                        activeLearner = LearnerProfile.DEFAULT,
                        availableParents = listOf(ParentProfile.DEFAULT),
                        activeParent = ParentProfile.DEFAULT,
                        isBusy = false,
                        onSelectRole = {},
                        onBindDirectFolder = {},
                        gradeNamesByKey = mapOf("G05" to "الصف الخامس"),
                        onAddLearner = { name, grade -> addedLearner = name to grade },
                        onAddParent = { name -> addedParent = name }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("role_entry_lazy_list")
            .performScrollToNode(hasTestTag("entry_quick_setup_button"))
        composeRule.onNodeWithTag("entry_quick_setup_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("entry_quick_setup_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("entry_add_learner_button").performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("entry_new_learner_name_input").performTextInput("سارة")
        composeRule.onNodeWithTag("entry_learner_grade_dropdown").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("entry_new_learner_grade_G05").performScrollTo().performClick()
        composeRule.onNodeWithTag("entry_confirm_add_learner_button").performClick()
        assertEquals("سارة" to "G05", addedLearner)

        composeRule.onNodeWithTag("entry_quick_setup_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("entry_add_parent_button").performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("entry_new_parent_name_input").performTextInput("أم سارة")
        composeRule.onNodeWithTag("entry_confirm_add_parent_button").performClick()
        assertEquals("أم سارة", addedParent)
    }

    @Test
    fun settingsScreenSignedOutShowsGoogleCtaUsersAndBackupCards() {
        var googleAuthOpened = false
        var backupExported = false
        var workspaceZipImported = false
        var learnerAdded: Pair<String, String?>? = null

        composeRule.setContent {
            EduMiniTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    SettingsScreen(
                        form = ProviderFormState(provider = ProviderType.GEMINI),
                        providers = emptyList(),
                        selectedProvider = ProviderType.GEMINI,
                        canManageLearningSettings = true,
                        onSelectDefaultProvider = {},
                        recentRuns = emptyList(),
                        userEmail = null,
                        userDisplayName = null,
                        isCloudAuthenticated = false,
                        cloudDraftsState = SyncUiState.Error("الوضع المحلي نشط (بدون تسجيل دخول سحابي)"),
                        cloudProgressState = SyncUiState.Error("الوضع المحلي نشط (بدون تسجيل دخول سحابي)"),
                        onOpenGoogleAuth = { googleAuthOpened = true },
                        onBackToLibrary = {},
                        onSelectProviderType = {},
                        onBaseUrlChange = {},
                        onApiKeyChange = {},
                        onAddOrUpdateProvider = {},
                        onToggleProvider = {},
                        onMoveProvider = { _, _ -> },
                        onDeleteProvider = {},
                        availableLearners = listOf(LearnerProfile.DEFAULT),
                        activeLearner = LearnerProfile.DEFAULT,
                        availableParents = listOf(ParentProfile.DEFAULT),
                        activeParent = ParentProfile.DEFAULT,
                        gradeNamesByKey = mapOf("G04" to "الصف الرابع"),
                        onAddLearner = { name, grade -> learnerAdded = name to grade },
                        onSelectLearner = {},
                        onUpdateLearnerGrade = { _, _ -> },
                        onDeleteLearner = {},
                        onAddParent = {},
                        onSelectParent = {},
                        onDeleteParent = {},
                        onToggleParentStudentLink = { _, _ -> },
                        hasWorkspace = true,
                        workspaceLabel = "الصف الرابع",
                        onExportBackupJson = { backupExported = true },
                        onRestoreBackupJson = {},
                        onExportWorkspaceZip = {},
                        onImportWorkspacePackageZip = { workspaceZipImported = true }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("settings_lazy_list")
            .performScrollToNode(hasTestTag("settings_group_cloud_sync"))
        composeRule.onNodeWithTag("settings_group_cloud_sync").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_lazy_list")
            .performScrollToNode(hasTestTag("cloud_sync_account"))
        composeRule.onNodeWithTag("settings_google_sign_in_button").performScrollTo().performClick()
        assertTrue(googleAuthOpened)

        composeRule.onNodeWithTag("settings_subscreen_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_lazy_list")
            .performScrollToNode(hasTestTag("settings_group_users"))
        composeRule.onNodeWithTag("settings_group_users").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_lazy_list")
            .performScrollToNode(hasTestTag("settings_users_management_card"))
        composeRule.onNodeWithTag("settings_add_learner_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_new_learner_name_input").performTextInput("ليلى")
        composeRule.onNodeWithTag("settings_confirm_add_learner_button").performClick()
        assertEquals("ليلى", learnerAdded?.first)

        composeRule.onNodeWithTag("settings_subscreen_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_lazy_list")
            .performScrollToNode(hasTestTag("settings_group_backup"))
        composeRule.onNodeWithTag("settings_group_backup").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_lazy_list")
            .performScrollToNode(hasTestTag("settings_backup_management_card"))
        composeRule.onNodeWithTag("settings_export_backup_json_button").performScrollTo().performClick()
        assertTrue(backupExported)
        composeRule.onNodeWithTag("settings_import_workspace_package_zip_button").performScrollTo().performClick()
        assertTrue(workspaceZipImported)
    }

    @Test
    fun settingsScreenSignedInShowsCloudPullButton() {
        var cloudPulled = false

        composeRule.setContent {
            EduMiniTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    SettingsScreen(
                        form = ProviderFormState(provider = ProviderType.GEMINI),
                        providers = emptyList(),
                        selectedProvider = ProviderType.GEMINI,
                        onSelectDefaultProvider = {},
                        recentRuns = emptyList(),
                        userEmail = "teacher@example.com",
                        userDisplayName = "أ. مريم",
                        isCloudAuthenticated = true,
                        cloudDraftsState = SyncUiState.Success(emptyList()),
                        cloudProgressState = SyncUiState.Success(emptyList()),
                        onPullWorkspaceFromCloud = { cloudPulled = true },
                        onBackToLibrary = {},
                        onSelectProviderType = {},
                        onBaseUrlChange = {},
                        onApiKeyChange = {},
                        onAddOrUpdateProvider = {},
                        onToggleProvider = {},
                        onMoveProvider = { _, _ -> },
                        onDeleteProvider = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("settings_lazy_list")
            .performScrollToNode(hasTestTag("settings_group_cloud_sync"))
        composeRule.onNodeWithTag("settings_group_cloud_sync").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_lazy_list")
            .performScrollToNode(hasTestTag("cloud_sync_account"))
        composeRule.onNodeWithTag("settings_pull_cloud_button").performScrollTo().performClick()
        assertTrue(cloudPulled)
    }

    @Test
    fun libraryScreenDisplaysLocalizedGradesAndThreeTrackBackupDrawer() {
        var zipPackagePicked = false
        var workspaceExported = false
        var backupExported = false
        var backupRestored = false
        var imageZipPicked = false
        var cloudPulled = false

        val workspace = ImportedWorkspace(
            workspaceId = "ws-g04",
            gradeKey = "G04",
            rootPath = "/tmp/ws-g04",
            title = "G04 • العلوم",
            books = listOf(
                BookRef(
                    bookKey = "G04|2026|SCI|BASE|P01",
                    title = "العلوم",
                    subjectKey = "SCI",
                    relativePath = "G04/2026/SCI/P01",
                    lessonsCount = 1,
                    partKey = "P01",
                    editionKey = "2026"
                )
            ),
            lessons = emptyList(),
            filesCount = 3,
            warnings = emptyList()
        )

        composeRule.setContent {
            EduMiniTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    LibraryScreen(
                        workspace = workspace,
                        workspaces = listOf(
                            WorkspaceSummary("ws-g04", "G04", "G04 • العلوم", 3, 1L)
                        ),
                        selectedBookKey = workspace.books.first().bookKey,
                        selectedLesson = null,
                        curriculumGrades = mapOf("G04" to "الصف الرابع"),
                        curriculumSubjects = mapOf("SCI" to "العلوم"),
                        onSelectWorkspace = {},
                        onSelectBook = {},
                        onOpenLesson = {},
                        onPickZip = { imageZipPicked = true },
                        onPickWorkspacePackageZip = { zipPackagePicked = true },
                        onExportWorkspace = { workspaceExported = true },
                        onExportBackupJson = { backupExported = true },
                        onRestoreBackupJson = { backupRestored = true },
                        onPullWorkspaceFromCloud = { cloudPulled = true }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("ws_pill_ws-g04").assertIsDisplayed().assertTextEquals("الصف الرابع")
        composeRule.onNodeWithText("الصف المعروض: الصف الرابع • العلوم • 1 كتاب", substring = false).assertIsDisplayed()

        composeRule.onNodeWithTag("library_screen_scroll")
            .performScrollToNode(hasTestTag("workspace_tools_drawer"))
        composeRule.onNodeWithTag("library_tools_toggle_button").performScrollTo().performClick()

        composeRule.onNodeWithTag("import_workspace_package_zip_button").performScrollTo().performClick()
        assertTrue(zipPackagePicked)
        composeRule.onNodeWithTag("export_workspace_zip_button").performScrollTo().performClick()
        assertTrue(workspaceExported)
        composeRule.onNodeWithTag("export_backup_json_button").performScrollTo().performClick()
        assertTrue(backupExported)
        composeRule.onNodeWithTag("restore_backup_json_button").performScrollTo().performClick()
        assertTrue(backupRestored)
        composeRule.onNodeWithTag("library_pull_cloud_button").performScrollTo().performClick()
        assertTrue(cloudPulled)
        composeRule.onNodeWithTag("import_workspace_images_zip_button").performScrollTo().performClick()
        assertTrue(imageZipPicked)
    }
}
