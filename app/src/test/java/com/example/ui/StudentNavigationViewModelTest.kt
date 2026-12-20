package com.example.ui

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AiGenerationService
import com.example.data.firebase.FirestoreSyncRepository
import com.example.data.local.EduMiniDatabase
import com.example.data.packageimport.InteractivePackageImporter
import com.example.data.repository.EduMiniRepository
import com.example.data.security.ProviderStorage
import com.example.data.workspace.DirectWorkspaceBinder
import com.example.data.workspace.WorkspaceImporter
import com.example.model.AppPage
import com.example.model.StudentAssessmentsTab
import com.example.model.UserRole
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StudentNavigationViewModelTest {

    @Test
    fun mainViewModelLearnerNavigationAllowsFourStudentPagesAndBlocksAdminPages() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repository = EduMiniRepository(
                dao = database.eduMiniDao(),
                providerStorage = ProviderStorage(context),
                workspaceImporter = WorkspaceImporter(context),
                aiGenerationService = AiGenerationService(context),
                interactivePackageImporter = InteractivePackageImporter(context),
                directWorkspaceBinder = DirectWorkspaceBinder(context),
                appContext = context
            )
            val vm = MainViewModel(
                repository = repository,
                firestoreSync = FirestoreSyncRepository(db = null, auth = null),
                currentUserId = "student_nav_1",
                currentUserEmail = "student@edu.test",
                currentUserDisplayName = "عمر",
                isCloudAuthenticated = false
            )

            vm.selectRole(UserRole.LEARNER)
            assertEquals(UserRole.LEARNER, vm.uiState.value.userRole)
            assertEquals(AppPage.DASHBOARD, vm.uiState.value.page)

            vm.navigateTo(AppPage.STUDENT_CONTENT)
            assertEquals(AppPage.STUDENT_CONTENT, vm.uiState.value.page)

            vm.navigateTo(AppPage.STUDENT_PATH)
            assertEquals(AppPage.STUDENT_PATH, vm.uiState.value.page)

            vm.navigateTo(AppPage.LEARNER_MASTERY)
            assertEquals(AppPage.LEARNER_MASTERY, vm.uiState.value.page)

            vm.navigateTo(AppPage.ADMIN_DASHBOARD)
            assertEquals(AppPage.DASHBOARD, vm.uiState.value.page)

            vm.navigateTo(AppPage.STUDIO)
            assertEquals(AppPage.DASHBOARD, vm.uiState.value.page)

            vm.openStudentContent("BOOK_MATH_1")
            assertEquals(AppPage.STUDENT_CONTENT, vm.uiState.value.page)
            assertEquals("BOOK_MATH_1", vm.studentDashboardState.value.selectedBookKey)

            vm.openStudentPath("BOOK_SCI_2")
            assertEquals(AppPage.STUDENT_PATH, vm.uiState.value.page)
            assertEquals("BOOK_SCI_2", vm.studentDashboardState.value.selectedBookKey)

            vm.openStudentAssessments(StudentAssessmentsTab.RESULTS)
            assertEquals(AppPage.LEARNER_MASTERY, vm.uiState.value.page)
            assertEquals(StudentAssessmentsTab.RESULTS, vm.uiState.value.learnerAssessmentsTab)
        } finally {
            database.close()
        }
    }
}
