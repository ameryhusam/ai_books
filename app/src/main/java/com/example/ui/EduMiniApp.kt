package com.example.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.theme.EduBreakpoints
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.EduMiniApplication
import com.example.R
import com.example.data.ai.AiGenerationService
import com.example.data.firebase.AnalyticsTracker
import com.example.data.firebase.FirestoreSyncRepository
import com.example.data.local.EduMiniDatabase
import com.example.data.packageimport.InteractivePackageImporter
import com.example.data.repository.EduMiniRepository
import com.example.data.security.ProviderStorage
import com.example.data.workspace.DirectWorkspaceBinder
import com.example.data.workspace.PdfBookSplitter
import com.example.data.workspace.WorkspaceImporter
import com.example.domain.curriculum.CurriculumDisplayFormatter
import com.example.domain.quiz.LessonQuizSourcePolicy
import com.example.model.AppPage
import com.example.model.AuthRoleCheckState
import com.example.model.DraftStatus
import com.example.model.MasteryStatus
import com.example.model.QuestionSourceType
import com.example.model.TaskType
import com.example.model.UserRole
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.safeFirebaseAuth
import com.example.ui.auth.signOutFromFirebase
import com.example.ui.components.GenerationModelPickerDialog
import com.example.ui.components.BookCoverPreviewDialog
import com.example.ui.components.GlobalSearchDialog
import com.example.ui.components.InteractiveJsonActivityDialog
import com.example.ui.components.InteractivePackagePreviewDialog
import com.example.ui.components.PdfReaderDialog
import com.example.ui.components.PreImportPreviewDialog
import com.example.ui.components.PromptSourcesAndSchemasDialog
import com.example.ui.components.SingleGradePickerDialog
import com.example.ui.components.StudentStudyDialog
import com.example.ui.components.rememberLocalPdfTextbookPickerLauncher
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.ConceptReinforcementQuizDialog
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LearnerMasteryScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.ParentDashboardScreen
import com.example.ui.screens.QuestionBankScreen
import com.example.ui.screens.RoleEntryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudentContentScreen
import com.example.ui.screens.StudentHomeScreen
import com.example.ui.screens.StudentPathScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.EduBg
import com.example.ui.theme.EduFieldBg
import com.example.ui.theme.EduGreen
import com.example.ui.theme.EduGreenDark
import com.example.ui.theme.EduInk
import com.example.ui.theme.EduLilac
import com.example.ui.theme.EduLine
import com.example.ui.theme.EduMiniTheme
import com.example.ui.theme.EduMint
import com.example.ui.theme.EduMuted
import com.example.ui.theme.EduPurple
import com.example.ui.theme.EduRed
import com.example.ui.theme.EduWhite
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf

@Composable
fun EduMiniApp(
    auth: FirebaseAuth? = null
) {
    val rootContext = LocalContext.current
    val resolvedAuth = remember(auth, rootContext) { auth ?: safeFirebaseAuth(rootContext) }
    val authFlow = remember(resolvedAuth) {
        resolvedAuth?.authStateFlow() ?: flowOf(null)
    }
    val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = resolvedAuth?.currentUser)
    var localDemoBypass by rememberSaveable { mutableStateOf(false) }

    EduMiniTheme {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            val user = currentUser
            LaunchedEffect(user?.uid) {
                if (user != null) {
                    localDemoBypass = false
                }
            }

            if (user == null && !localDemoBypass) {
                AuthScreen(
                    onAuthSuccess = { /* authStateFlow updates currentUser automatically */ },
                    onBypassForDemo = { localDemoBypass = true }
                )
            } else {
                val userId = user?.uid ?: "local_offline_user"
                val userEmail = user?.email
                val userDisplayName = user?.displayName
                val isCloudAuthenticated = user != null

                key(userId) {
                    val context = LocalContext.current
                    val credentialManager = remember(context) { CredentialManager.create(context) }
                    val scope = rememberCoroutineScope()
                    val viewModel: MainViewModel = viewModel(
                        key = userId,
                        factory = viewModelFactory {
                            initializer {
                                val app = checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY])
                                val firebaseReady = EduMiniApplication.ensureFirebaseInitialized(app)
                                val firestoreDb = if (firebaseReady) {
                                    runCatching {
                                        val dbId = app.getString(R.string.firestore_database_id).trim()
                                        if (dbId.isNotBlank()) FirebaseFirestore.getInstance(dbId) else null
                                    }.getOrNull()
                                } else {
                                    null
                                }
                                val firebaseAuthForSync = resolvedAuth ?: safeFirebaseAuth(app)
                                val repository = EduMiniRepository(
                                    dao = EduMiniDatabase.getInstance(app).eduMiniDao(),
                                    curriculumCatalogDao = EduMiniDatabase.getInstance(app).curriculumCatalogDao(),
                                    providerStorage = ProviderStorage(app),
                                    workspaceImporter = WorkspaceImporter(app, EduMiniDatabase.getInstance(app).curriculumCatalogDao()),
                                    aiGenerationService = AiGenerationService(app),
                                    pdfBookSplitter = PdfBookSplitter(app.applicationContext),
                                    interactivePackageImporter = InteractivePackageImporter(app),
                                    directWorkspaceBinder = DirectWorkspaceBinder(app, EduMiniDatabase.getInstance(app).curriculumCatalogDao()),
                                    appContext = app,
                                    roomDatabase = EduMiniDatabase.getInstance(app)
                                )
                                val firestoreSync = FirestoreSyncRepository(firestoreDb, firebaseAuthForSync)
                                val analyticsTracker = AnalyticsTracker(app)
                                MainViewModel(
                                    repository = repository,
                                    firestoreSync = firestoreSync,
                                    currentUserId = userId,
                                    currentUserEmail = userEmail,
                                    currentUserDisplayName = userDisplayName,
                                    isCloudAuthenticated = isCloudAuthenticated,
                                    analyticsTracker = analyticsTracker
                                )
                            }
                        }
                    )

                    val state by viewModel.uiState.collectAsStateWithLifecycle()

                    LaunchedEffect(userId, isCloudAuthenticated) {
                        if (isCloudAuthenticated) {
                            viewModel.resolveSignedInUserRole()
                        }
                    }

                    val folderPickerLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.OpenDocumentTree()
                    ) { uri: Uri? ->
                        if (uri != null) {
                            viewModel.inspectDirectFolderUri(uri)
                        }
                    }

                    val performSignOut: () -> Unit = {
                        localDemoBypass = false
                        if (isCloudAuthenticated) {
                            signOutFromFirebase(credentialManager, scope, context) {
                                viewModel.switchToRoleEntry()
                            }
                        } else {
                            viewModel.switchToRoleEntry()
                        }
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                        when {
                        isCloudAuthenticated && state.userRole == UserRole.ENTRY -> {
                            AuthRoleVerificationScreen(
                                userEmail = userEmail,
                                userDisplayName = userDisplayName,
                                roleCheckState = state.authRoleCheckState,
                                onRetry = { viewModel.resolveSignedInUserRole(force = true) },
                                onContinueLocalMode = {
                                    signOutFromFirebase(credentialManager, scope, context) {
                                        localDemoBypass = true
                                    }
                                },
                                onSignOut = performSignOut
                            )
                        }
                        state.userRole == UserRole.ENTRY -> {
                            RoleEntryScreen(
                                workspace = state.workspace,
                                workspaces = state.workspaces,
                                availableLearners = state.availableLearners,
                                activeLearner = state.activeLearner,
                                availableParents = state.availableParents,
                                activeParent = state.activeParent,
                                parentLinksByParentId = state.parentLinksByParentId,
                                isBusy = state.isBusy,
                                onSelectLearner = viewModel::selectLearnerProfile,
                                onSelectParent = viewModel::selectParentProfile,
                                onSelectRole = viewModel::selectRole,
                                onBindDirectFolder = { folderPickerLauncher.launch(null) },
                                onOpenGoogleAuth = { localDemoBypass = false },
                                gradeNamesByKey = state.curriculumGrades,
                                onAddLearner = viewModel::addLearnerProfile,
                                onAddParent = viewModel::addParentAccount
                            )
                        }
                        else -> {
                            AuthenticatedEduMiniContent(
                                viewModel = viewModel,
                                userEmail = userEmail,
                                userDisplayName = userDisplayName,
                                isCloudAuthenticated = isCloudAuthenticated,
                                onOpenGoogleAuth = { localDemoBypass = false },
                                onSignOut = performSignOut
                            )
                        }
                        }
                        state.workspaceOperation?.let { operation ->
                            AlertDialog(
                                onDismissRequest = {},
                                containerColor = EduWhite,
                                shape = RoundedCornerShape(22.dp),
                                title = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            color = EduGreen,
                                            strokeWidth = 2.5.dp,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = operation.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = EduInk,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                },
                                text = {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = EduFieldBg,
                                        border = BorderStroke(1.dp, EduLine),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                operation.phaseLabel?.takeIf { it.isNotBlank() }?.let { phase ->
                                                    Surface(
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = EduMint,
                                                        border = BorderStroke(1.dp, EduGreen.copy(alpha = 0.4f))
                                                    ) {
                                                        Text(
                                                            text = phase,
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = EduGreenDark,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                        )
                                                    }
                                                }
                                                operation.percent?.let { pct ->
                                                    Surface(
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = EduLilac
                                                    ) {
                                                        Text(
                                                            text = "$pct%",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = EduPurple,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = operation.stage,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = EduInk
                                            )
                                            val percent = operation.percent
                                            if (percent == null) {
                                                LinearProgressIndicator(
                                                    color = EduGreen,
                                                    trackColor = EduLine,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(6.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                )
                                            } else {
                                                LinearProgressIndicator(
                                                    progress = { (percent / 100f).coerceIn(0f, 1f) },
                                                    color = EduGreen,
                                                    trackColor = EduLine,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(6.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                )
                                            }
                                            val completed = operation.completedCount
                                            val total = operation.totalCount
                                            val remaining = operation.remainingCount
                                            if (completed != null && total != null && total > 0) {
                                                Text(
                                                    text = "الصفحات المكتملة: $completed من $total • المتبقي: ${remaining ?: 0}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = EduInk
                                                )
                                            }
                                            operation.verificationStatus?.takeIf { it.isNotBlank() }?.let { verification ->
                                                Text(
                                                    text = verification,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = EduMuted
                                                )
                                            }
                                        }
                                    }
                                },
                                confirmButton = {
                                    if (operation.canCancel) {
                                        TextButton(
                                            onClick = viewModel::cancelBookRegistration,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("workspace_operation_cancel_button")
                                        ) {
                                            Text("إيقاف التحويل", color = EduRed, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            )
                        }

                    }
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedEduMiniContent(
    viewModel: MainViewModel,
    userEmail: String?,
    userDisplayName: String?,
    isCloudAuthenticated: Boolean,
    onOpenGoogleAuth: () -> Unit,
    onSignOut: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val dashboardState by viewModel.studentDashboardState.collectAsStateWithLifecycle()
    val lessonDrafts by viewModel.lessonDrafts.collectAsStateWithLifecycle()
    val lessonPackages by viewModel.lessonPackages.collectAsStateWithLifecycle()
    val dashboardSummary by viewModel.dashboardSummary.collectAsStateWithLifecycle()
    val workspaceQuestions by viewModel.workspaceQuestions.collectAsStateWithLifecycle()
    val workspaceDrafts by viewModel.workspaceDrafts.collectAsStateWithLifecycle()
    val workspaceAssessments by viewModel.workspaceAssessments.collectAsStateWithLifecycle()
    val workspaceAttempts by viewModel.workspaceAttempts.collectAsStateWithLifecycle()
    val workspacePendingQuestionResponses by viewModel.workspacePendingQuestionResponses.collectAsStateWithLifecycle()
    val learnerQuestionFeedback by viewModel.learnerQuestionFeedback.collectAsStateWithLifecycle()
    val learnerQuestionResponses by viewModel.learnerQuestionResponses.collectAsStateWithLifecycle()
    val workspaceConcepts by viewModel.workspaceConcepts.collectAsStateWithLifecycle()
    val workspaceLearningObjectives by viewModel.workspaceLearningObjectives.collectAsStateWithLifecycle()
    val workspaceQuestionConceptMappings by viewModel.workspaceQuestionConceptMappings.collectAsStateWithLifecycle()
    val approvedLessonConcepts by viewModel.selectedLessonApprovedConcepts.collectAsStateWithLifecycle()
    val draftLessonConcepts by viewModel.selectedLessonDraftConcepts.collectAsStateWithLifecycle()
    val workspaceTeacherNotes by viewModel.workspaceTeacherNotes.collectAsStateWithLifecycle()
    val currentTeacherNote by viewModel.currentTeacherNote.collectAsStateWithLifecycle()
    val currentLessonText by viewModel.currentLessonText.collectAsStateWithLifecycle()
    val promptTemplates by viewModel.promptTemplates.collectAsStateWithLifecycle()
    val questionStats by viewModel.questionMasteryStats.collectAsStateWithLifecycle()
    val workspaceQuestionAttempts by viewModel.workspaceQuestionAttempts.collectAsStateWithLifecycle()
    val conceptSummaries by viewModel.conceptMasterySummaries.collectAsStateWithLifecycle()
    val learningProgressReport by viewModel.learningProgressReport.collectAsStateWithLifecycle()
    val bookContentProgress by viewModel.bookContentProgress.collectAsStateWithLifecycle()
    val lessonContentReadiness by viewModel.lessonContentReadiness.collectAsStateWithLifecycle()
    val parentProgressSummary by viewModel.parentProgressSummary.collectAsStateWithLifecycle()
    val cloudDraftsState by viewModel.cloudDraftsState.collectAsStateWithLifecycle()
    val cloudProgressState by viewModel.cloudProgressState.collectAsStateWithLifecycle()
    val remediationEvidenceSummary by viewModel.remediationEvidenceSummary.collectAsStateWithLifecycle()
    val canonicalDashboardSummary = remember(dashboardSummary, conceptSummaries) {
        if (conceptSummaries.isEmpty() && dashboardSummary.weakConcepts.isEmpty() && dashboardSummary.masteredConceptsCount == 0) {
            dashboardSummary
        } else {
            val weak = conceptSummaries.filter { it.status == MasteryStatus.NEEDS_REINFORCEMENT }
            val masteredCount = conceptSummaries.count { it.status == MasteryStatus.MASTERED }
            dashboardSummary.copy(
                weakConcepts = weak,
                weakConceptsCount = weak.size,
                masteredConceptsCount = masteredCount
            )
        }
    }

    val bookmarkedLessons = remember(state.workspace, workspaceTeacherNotes) {
        val lessons = state.workspace?.lessons.orEmpty()
        val bookmarkedKeys = workspaceTeacherNotes
            .filter { it.bookmarked }
            .map { Triple(it.bookKey, it.unitKey, it.lessonKey) }
            .toSet()
        lessons.filter { Triple(it.bookKey, it.unitKey, it.lessonKey) in bookmarkedKeys }
    }

    val bookCoversByKey = remember(state.workspace) {
        state.workspace?.books?.associate { it.bookKey to it.coverPath }.orEmpty()
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.inspectDirectFolderUri(uri)
        }
    }

    val zipPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importWorkspacePageImagesZip(uri)
        }
    }

    val workspacePackageZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.inspectWorkspaceZip(uri)
        }
    }

    val pageImageFolderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importWorkspaceBookImagesFolder(uri)
        }
    }

    val exportZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.exportLegacyWorkspaceZip(uri)
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.exportFullBackupJson(uri)
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.restoreFullBackupJson(uri)
        }
    }

    val exportAssessmentMdLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.exportPendingAssessmentMarkdown(uri)
        }
    }

    val exportLearningReportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.exportLearningProgressReport(uri)
        }
    }

    val standalonePdfPickerLauncher = rememberLocalPdfTextbookPickerLauncher { uri ->
        viewModel.startBookPdfDiscoveryIntake(uri)
    }
    val hasActiveAiProvider = remember(state.providers) {
        state.providers.any { it.enabled && it.apiKey.isNotBlank() }
    }

    val packagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importInteractivePackage(uri)
        }
    }

    LaunchedEffect(state.toastMessage) {
        if (state.toastMessage != null) {
            delay(2600L)
            viewModel.dismissToast()
        }
    }

    val haptic = LocalHapticFeedback.current

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= EduBreakpoints.TabletMinWidth

        if (state.userRole == UserRole.ENTRY) {
            RoleEntryScreen(
                workspace = state.workspace,
                workspaces = state.workspaces,
                availableLearners = state.availableLearners,
                activeLearner = state.activeLearner,
                availableParents = state.availableParents,
                activeParent = state.activeParent,
                parentLinksByParentId = state.parentLinksByParentId,
                isBusy = state.isBusy,
                onSelectLearner = viewModel::selectLearnerProfile,
                onSelectParent = viewModel::selectParentProfile,
                onSelectRole = viewModel::selectRole,
                onBindDirectFolder = { folderPickerLauncher.launch(null) },
                onOpenGoogleAuth = if (!isCloudAuthenticated) onOpenGoogleAuth else null,
                gradeNamesByKey = state.curriculumGrades,
                onAddLearner = viewModel::addLearnerProfile,
                onAddParent = viewModel::addParentAccount,
                modifier = Modifier.navigationBarsPadding()
            )
        } else {
            val isSecondaryTab = when (state.userRole) {
                UserRole.LEARNER -> state.page != AppPage.DASHBOARD
                UserRole.PARENT -> false
                UserRole.ADMIN -> state.page != AppPage.ADMIN_DASHBOARD
                UserRole.ENTRY -> false
            }
            BackHandler(enabled = isSecondaryTab) {
                val fallback = when (state.userRole) {
                    UserRole.LEARNER -> AppPage.DASHBOARD
                    UserRole.PARENT -> AppPage.PARENT_DASHBOARD
                    UserRole.ADMIN, UserRole.ENTRY -> AppPage.ADMIN_DASHBOARD
                }
                viewModel.navigateTo(fallback)
            }

            val showBottomBar = !isWide && state.userRole != UserRole.PARENT
            Scaffold(
                containerColor = EduBg,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    EduTopBar(
                        userRole = state.userRole,
                        learnerLabel = when (state.userRole) {
                            UserRole.LEARNER -> {
                                val gradeTag = state.workspace?.gradeKey
                                    ?: state.activeLearner.enrolledGradeKey
                                if (!gradeTag.isNullOrBlank()) {
                                    val localizedGrade = com.example.domain.curriculum.CurriculumDisplayFormatter.gradeDisplayName(
                                        gradeKey = gradeTag,
                                        gradeNamesByKey = state.curriculumGrades,
                                        fallbackTitle = state.workspace?.title
                                    )
                                    "${state.activeLearner.displayName} • $localizedGrade"
                                } else {
                                    state.activeLearner.displayName
                                }
                            }
                            UserRole.PARENT -> "${state.activeParent.displayName} • ${state.activeLearner.displayName}"
                            UserRole.ADMIN, UserRole.ENTRY -> null
                        },
                        hasWorkspace = state.workspace != null,
                        isCloudAuthenticated = state.isCloudAuthenticated,
                        canSwitchRole = state.authenticatedUserRole !in setOf(UserRole.LEARNER, UserRole.PARENT),
                        onOpenSearch = viewModel::openGlobalSearch,
                        onSwitchRole = viewModel::switchToRoleEntry,
                        onSignOut = onSignOut
                    )
                },
                bottomBar = {
                    if (showBottomBar) {
                        EduBottomNavigationBar(
                            userRole = state.userRole,
                            currentPage = state.page,
                            onSelectPage = { page ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.navigateTo(page)
                            }
                        )
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .let { if (!showBottomBar) it.navigationBarsPadding() else it }
                ) {
                    if (isWide && state.userRole != UserRole.PARENT) {
                        EduNavigationRail(
                            userRole = state.userRole,
                            currentPage = state.page,
                            onSelectPage = viewModel::navigateTo
                        )
                    }

                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        val generationProgressPercent = state.generationProgressPercent
                        AnimatedVisibility(visible = state.isBusy) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = EduWhite,
                                border = BorderStroke(1.dp, EduGreen.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                if (generationProgressPercent != null) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = state.generationStage ?: "جارٍ تجهيز المحتوى",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = EduInk,
                                                fontWeight = FontWeight.Medium,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = EduMint
                                            ) {
                                                Text(
                                                    text = if (state.generationStage?.startsWith("إرسال") == true) "انتظار الاستجابة" else "${generationProgressPercent}%",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = EduGreenDark,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        if (state.generationStage?.startsWith("إرسال") == true) {
                                            LinearProgressIndicator(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(6.dp)
                                                    .clip(RoundedCornerShape(8.dp)),
                                                color = EduGreen,
                                                trackColor = EduBg
                                            )
                                        } else {
                                            LinearProgressIndicator(
                                                progress = { (generationProgressPercent / 100f).coerceIn(0f, 1f) },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(6.dp)
                                                    .clip(RoundedCornerShape(8.dp)),
                                                color = EduGreen,
                                                trackColor = EduBg
                                            )
                                        }
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            color = EduGreen,
                                            strokeWidth = 2.5.dp,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.busy_working),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = EduInk,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            when (state.page) {
                                AppPage.DASHBOARD -> if (state.userRole == UserRole.LEARNER) {
                                    StudentHomeScreen(
                                        summary = canonicalDashboardSummary,
                                        activeLearner = state.activeLearner,
                                        availableGradesCount = state.availableBoundGrades.size,
                                        gradeNamesByKey = state.curriculumGrades,
                                        subjectNamesByKey = state.curriculumSubjects,
                                        componentsBySubject = state.curriculumComponentsBySubject,
                                        assessments = workspaceAssessments,
                                        assessmentAttempts = workspaceAttempts,
                                        workspaceQuestions = workspaceQuestions,
                                        gradedFeedback = learnerQuestionFeedback,
                                        bookmarkedLessons = bookmarkedLessons,
                                        bookCoversByKey = bookCoversByKey,
                                        workspaceRootPath = state.workspace?.rootPath,
                                        isCloudAuthenticated = state.isCloudAuthenticated,
                                        onOpenStudentStudy = viewModel::openStudentStudy,
                                        onOpenContentForBook = viewModel::openStudentContent,
                                        onOpenPath = { viewModel.openStudentPath() },
                                        onOpenAssessments = viewModel::openStudentAssessments,
                                        onOpenGlobalSearch = viewModel::openGlobalSearch,
                                        onSignOut = onSignOut,
                                        onSwitchToRoleEntry = viewModel::switchToRoleEntry
                                    )
                                } else {
                                    DashboardScreen(
                                        summary = canonicalDashboardSummary,
                                        userRole = state.userRole,
                                        dashboardState = dashboardState,
                                        bookContentProgress = bookContentProgress,
                                        conceptMasterySummaries = conceptSummaries,
                                        learningProgressReport = learningProgressReport,
                                        onExportLearningReport = { exportLearningReportLauncher.launch("تقرير_متابعة_التعلم.md") },
                                        activeLearner = state.activeLearner,
                                        availableLearners = state.availableLearners,
                                        availableGrades = state.availableBoundGrades,
                                        gradeNamesByKey = state.curriculumGrades,
                                        subjectNamesByKey = state.curriculumSubjects,
                                        componentsBySubject = state.curriculumComponentsBySubject,
                                        learningObjectives = workspaceLearningObjectives,
                                        assessments = workspaceAssessments,
                                        assessmentAttempts = workspaceAttempts,
                                        workspaceQuestions = workspaceQuestions,
                                        questionStats = questionStats,
                                        onRecordAssessmentAttempt = viewModel::recordAssessmentAttempt,
                                        selectedBookFilterKey = dashboardState.selectedBookKey,
                                        bookmarkedLessons = bookmarkedLessons,
                                        bookCoversByKey = bookCoversByKey,
                                        workspaceRootPath = state.workspace?.rootPath,
                                        onSelectLearner = viewModel::selectLearnerProfile,
                                        onAddLearner = viewModel::addLearnerProfile,
                                        onSelectBookFilter = viewModel::selectDashboardBookFilter,
                                        onSelectLessonFilter = viewModel::selectDashboardLessonFilter,
                                        onToggleUnitExpanded = viewModel::toggleDashboardUnitExpanded,
                                        onToggleAllUnitsExpanded = viewModel::toggleExpandCollapseAllDashboardUnits,
                                        onDismissCompletedUnitBanner = viewModel::dismissCompletedUnitBanner,
                                        onOpenLessonInStudio = viewModel::selectLessonAndOpenStudio,
                                        onOpenStudentStudy = viewModel::openStudentStudy,
                                        onPreviewLessonPages = viewModel::openStudentStudy,
                                        onLaunchConceptReinforcement = viewModel::launchConceptReinforcement,
                                        onGenerateConceptRemediation = viewModel::generateConceptRemediation,
                                        onOpenGlobalSearch = viewModel::openGlobalSearch,
                                        onBindDirectFolder = { folderPickerLauncher.launch(null) },
                                        onPickLocalTextbookPdf = {
                                            standalonePdfPickerLauncher.launch(arrayOf("application/pdf"))
                                        },
                                        hasActiveAiProvider = hasActiveAiProvider,
                                        isBusy = state.isBusy,
                                        onOpenLibrary = { viewModel.navigateTo(AppPage.LIBRARY) },
                                        isCloudAuthenticated = state.isCloudAuthenticated,
                                        onSignOut = onSignOut,
                                        onSwitchToRoleEntry = viewModel::switchToRoleEntry,
                                        lessonQuizPassPercent = state.lessonQuizPassPercent
                                    )
                                }

                                AppPage.STUDENT_CONTENT -> StudentContentScreen(
                                    summary = dashboardSummary,
                                    activeLearner = state.activeLearner,
                                    availableGradesCount = state.availableBoundGrades.size,
                                    gradeNamesByKey = state.curriculumGrades,
                                    subjectNamesByKey = state.curriculumSubjects,
                                    componentsBySubject = state.curriculumComponentsBySubject,
                                    learningObjectives = workspaceLearningObjectives,
                                    workspaceDrafts = workspaceDrafts,
                                    selectedBookKey = dashboardState.selectedBookKey,
                                    bookCoversByKey = bookCoversByKey,
                                    workspaceRootPath = state.workspace?.rootPath,
                                    isCloudAuthenticated = state.isCloudAuthenticated,
                                    lessonQuizPassPercent = state.lessonQuizPassPercent,
                                    onSelectBook = viewModel::selectDashboardBookFilter,
                                    onOpenStudentStudy = viewModel::openStudentStudy,
                                    onOpenGlobalSearch = viewModel::openGlobalSearch,
                                    onSignOut = onSignOut,
                                    onSwitchToRoleEntry = viewModel::switchToRoleEntry
                                )

                                AppPage.STUDENT_PATH -> StudentPathScreen(
                                    summary = dashboardSummary,
                                    dashboardState = dashboardState,
                                    activeLearner = state.activeLearner,
                                    availableGradesCount = state.availableBoundGrades.size,
                                    gradeNamesByKey = state.curriculumGrades,
                                    subjectNamesByKey = state.curriculumSubjects,
                                    componentsBySubject = state.curriculumComponentsBySubject,
                                    learningObjectives = workspaceLearningObjectives,
                                    bookCoversByKey = bookCoversByKey,
                                    workspaceRootPath = state.workspace?.rootPath,
                                    isCloudAuthenticated = state.isCloudAuthenticated,
                                    lessonQuizPassPercent = state.lessonQuizPassPercent,
                                    onSelectBookFilter = viewModel::selectDashboardBookFilter,
                                    onSelectLessonFilter = viewModel::selectDashboardLessonFilter,
                                    onToggleUnitExpanded = viewModel::toggleDashboardUnitExpanded,
                                    onToggleAllUnitsExpanded = viewModel::toggleExpandCollapseAllDashboardUnits,
                                    onDismissCompletedUnitBanner = viewModel::dismissCompletedUnitBanner,
                                    onOpenStudentStudy = viewModel::openStudentStudy,
                                    onSignOut = onSignOut,
                                    onSwitchToRoleEntry = viewModel::switchToRoleEntry
                                )

                                AppPage.LEARNER_MASTERY -> LearnerMasteryScreen(
                                    concepts = conceptSummaries,
                                    questions = workspaceQuestions,
                                    questionStats = questionStats,
                                    totalPoints = dashboardSummary.learnerPoints,
                                    onLaunchReinforcement = viewModel::launchConceptReinforcement,
                                    activeLearner = state.activeLearner,
                                    learningProgressReport = learningProgressReport,
                                    workspace = state.workspace,
                                    subjectNamesByKey = state.curriculumSubjects,
                                    componentsBySubject = state.curriculumComponentsBySubject,
                                    curriculumConcepts = workspaceConcepts,
                                    questionConceptMappings = workspaceQuestionConceptMappings,
                                    assessments = workspaceAssessments,
                                    assessmentAttempts = workspaceAttempts,
                                    gradedFeedback = learnerQuestionFeedback,
                                    bookProgress = canonicalDashboardSummary.bookProgress,
                                    questionAttempts = workspaceQuestionAttempts,
                                    onRecordAssessmentAttempt = viewModel::recordAssessmentAttempt,
                                    selectedTab = state.learnerAssessmentsTab,
                                    onSelectTab = viewModel::selectLearnerAssessmentsTab,
                                    onOpenLessonInContent = { lesson ->
                                        viewModel.openStudentContent(lesson.bookKey)
                                        viewModel.openStudentStudy(lesson)
                                    },
                                    onExportLearningReport = { exportLearningReportLauncher.launch("تقرير_متابعة_التعلم.md") }
                                )

                                AppPage.PARENT_DASHBOARD -> ParentDashboardScreen(
                                    summary = parentProgressSummary,
                                    availableLearners = state.authorizedLearnersForActiveParent,
                                    onSelectLearner = viewModel::selectLearnerProfile,
                                    activeParentName = state.activeParent.displayName,
                                    isExplicitlyLinked = state.isActiveParentExplicitlyLinked,
                                    gradeNamesByKey = state.curriculumGrades,
                                    onExportLearningReport = {
                                        exportLearningReportLauncher.launch("تقرير_متابعة_التعلم.md")
                                    }
                                )

                                AppPage.ADMIN_DASHBOARD -> AdminDashboardScreen(
                                    workspaces = state.workspaces,
                                    activeWorkspaceId = state.workspace?.workspaceId ?: state.selectedWorkspaceId,
                                    availableLearners = state.availableLearners,
                                    activeLearner = state.activeLearner,
                                    onCreateClassroom = viewModel::createManualClassroom,
                                    onBindDirectFolder = { folderPickerLauncher.launch(null) },
                                    onPickLocalTextbookPdf = {
                                        standalonePdfPickerLauncher.launch(arrayOf("application/pdf"))
                                    },
                                    hasActiveAiProvider = hasActiveAiProvider,
                                    isBusy = state.isBusy,
                                    bookContentProgress = bookContentProgress,
                                    onOpenBookInLibrary = { bookKey ->
                                        viewModel.selectBook(bookKey)
                                        viewModel.navigateTo(AppPage.LIBRARY)
                                    },
                                    onOpenClassInLibrary = { workspaceId ->
                                        viewModel.selectWorkspace(workspaceId)
                                        viewModel.navigateTo(AppPage.LIBRARY)
                                    },
                                    onDeleteClassroom = { workspaceId ->
                                        viewModel.deleteWorkspace(workspaceId, "")
                                    },
                                    onAddLearner = viewModel::addLearnerProfile,
                                    onUpdateLearnerGrade = viewModel::updateLearnerGrade,
                                    onDeleteLearner = viewModel::deleteLearnerProfile,
                                    availableParents = state.availableParents,
                                    parentLinksByParentId = state.parentLinksByParentId,
                                    onAddParent = viewModel::addParentAccount,
                                    onDeleteParent = viewModel::deleteParentAccount,
                                    onToggleParentStudentLink = viewModel::toggleParentStudentLink,
                                    gradeNamesByKey = state.curriculumGrades,
                                    onOpenGlobalSearch = viewModel::openGlobalSearch,
                                    onExportLearningReport = {
                                        exportLearningReportLauncher.launch("تقرير_متابعة_التعلم.md")
                                    },
                                    onOpenLibrary = { viewModel.navigateTo(AppPage.LIBRARY) }
                                )

                                AppPage.LIBRARY -> LibraryScreen(
                                    workspace = state.workspace,
                                    workspaces = state.workspaces,
                                    selectedBookKey = state.selectedBookKey,
                                    selectedLesson = state.selectedLesson,
                                    activeProvidersCount = state.providers.count { it.enabled },
                                    hasActiveAiProvider = hasActiveAiProvider,
                                    isBusy = state.isBusy,
                                    diskUsageBytes = state.activeWorkspaceDiskBytes,
                                    bookContentProgress = bookContentProgress,
                                    lessonContentReadiness = lessonContentReadiness,
                                    cloudDraftsState = cloudDraftsState,
                                    cloudProgressState = cloudProgressState,
                                    onSyncWorkspaceToCloud = viewModel::syncWorkspaceToCloud,
                                    onPullWorkspaceFromCloud = if (isCloudAuthenticated) viewModel::pullWorkspaceFromCloud else null,
                                    onBindDirectFolder = { folderPickerLauncher.launch(null) },
                                    onRefreshIndex = viewModel::refreshDirectWorkspaceCatalog,
                                    onPickZip = {
                                        zipPickerLauncher.launch(
                                            arrayOf(
                                                "application/zip",
                                                "application/x-zip-compressed",
                                                "application/octet-stream"
                                            )
                                        )
                                    },
                                    onPickWorkspacePackageZip = {
                                        workspacePackageZipLauncher.launch(
                                            arrayOf(
                                                "application/zip",
                                                "application/x-zip-compressed",
                                                "application/octet-stream"
                                            )
                                        )
                                    },
                                    onPickImagesFolder = {
                                        pageImageFolderPickerLauncher.launch(null)
                                    },
                                    onPickStandalonePdf = {
                                        standalonePdfPickerLauncher.launch(arrayOf("application/pdf"))
                                    },
                                    onSelectWorkspace = viewModel::selectWorkspace,
                                    onDeleteWorkspace = viewModel::deleteWorkspace,
                                    onSelectBook = viewModel::selectBook,
                                    onPreviewBookCover = viewModel::openBookCoverPreview,
                                    onSaveTocPageRange = viewModel::saveBookTocPageRange,
                                    onDiscoverBookIndex = viewModel::startRegisteredBookIndexDiscovery,
                                    onOpenLesson = viewModel::selectLessonAndOpenStudio,
                                    onOpenBookInStudio = viewModel::openBookInStudio,
                                    onDeleteBook = viewModel::deleteBookFromWorkspace,
                                    onOpenStudentStudy = viewModel::openStudentStudy,
                                    onPreviewPdf = viewModel::openPdfPreview,
                                    onOpenGlobalSearch = viewModel::openGlobalSearch,
                                    onExportWorkspace = {
                                        val grade = state.workspace?.gradeKey ?: "workspace"
                                        exportZipLauncher.launch("edu-mini-$grade-workspace.zip")
                                    },
                                    onExportBackupJson = {
                                        val grade = state.workspace?.gradeKey ?: "workspace"
                                        exportBackupLauncher.launch("edu-mini-$grade-backup.json")
                                    },
                                    onRestoreBackupJson = {
                                        restoreBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                    },
                                    isAdmin = state.userRole == UserRole.ADMIN,
                                    curriculumGrades = state.curriculumGrades,
                                    curriculumSubjects = state.curriculumSubjects,
                                    curriculumComponentsBySubject = state.curriculumComponentsBySubject,
                                    curriculumAllComponentsBySubject = state.curriculumAllComponentsBySubject,
                                    onRegisterCurriculumComponent = viewModel::registerCurriculumComponent,
                                    onRenameCurriculumComponent = viewModel::renameCurriculumComponent,
                                    onToggleCurriculumComponentEnabled = viewModel::setCurriculumComponentEnabled,
                                    onEditBookIndex = viewModel::openRegisteredBookIndexEditor
                                )

                                AppPage.STUDIO -> {
                                    val studioLessonQuestions = remember(workspaceQuestions, state.selectedLesson) {
                                        val lesson = state.selectedLesson ?: return@remember emptyList()
                                        workspaceQuestions.filter { question ->
                                            question.bookKey == lesson.bookKey &&
                                                question.unitKey == lesson.unitKey &&
                                                question.lessonKey == lesson.lessonKey &&
                                                !question.id.startsWith("q-int-")
                                        }
                                    }
                                    val reviewedQuestionsCountForLesson = remember(studioLessonQuestions) {
                                        studioLessonQuestions.count { it.reviewed }
                                    }
                                    val passQuizQuestionsCount = remember(studioLessonQuestions, state.selectedLesson) {
                                        LessonQuizSourcePolicy.filterSelectedLessonPassQuizQuestions(
                                            lessonQuestions = studioLessonQuestions,
                                            targetLesson = state.selectedLesson
                                        ).size
                                    }
                                    val eligibleUnlinkedPassQuizCount = remember(studioLessonQuestions, state.selectedLesson) {
                                        studioLessonQuestions.count { question ->
                                            !question.includedInLessonPassQuiz &&
                                                LessonQuizSourcePolicy.isEligibleForLessonPassQuiz(question, state.selectedLesson)
                                        }
                                    }
                                    val weakLessonConcepts = remember(conceptSummaries, state.selectedLesson) {
                                        val lesson = state.selectedLesson ?: return@remember emptyList()
                                        conceptSummaries.filter { concept ->
                                            concept.lessonKey == lesson.lessonKey &&
                                                (concept.bookKey.isNullOrBlank() || concept.bookKey == lesson.bookKey) &&
                                                (concept.unitKey.isNullOrBlank() || concept.unitKey == lesson.unitKey) &&
                                            (concept.status == MasteryStatus.NEEDS_REINFORCEMENT ||
                                                (concept.attemptsCount > 0 && concept.accuracyPercent < 75))
                                        }.sortedBy { it.accuracyPercent }
                                    }
                                    val studioApprovedObjectives = remember(workspaceLearningObjectives, state.selectedLesson) {
                                        val lesson = state.selectedLesson ?: return@remember emptyList()
                                        workspaceLearningObjectives.filter { obj ->
                                            obj.bookKey == lesson.bookKey &&
                                                obj.unitKey == lesson.unitKey &&
                                                obj.lessonKey == lesson.lessonKey &&
                                                obj.reviewStatus == "APPROVED"
                                        }
                                    }
                                    StudioScreen(
                                    selectedLesson = state.selectedLesson,
                                    allowedBookQuestionIds = workspaceQuestions.asSequence()
                                        .filter { question ->
                                            state.selectedLesson?.let { lesson ->
                                                question.bookKey == lesson.bookKey &&
                                                    question.unitKey == lesson.unitKey &&
                                                    question.lessonKey == lesson.lessonKey
                                            } == true && question.reviewed &&
                                                question.sourceType == QuestionSourceType.BOOK_EXTRACTED
                                        }
                                        .map { it.id }
                                        .toSet(),
                                    workspaceBooks = state.workspace?.books.orEmpty(),
                                    workspaceLessons = state.workspace?.lessons.orEmpty(),
                                    workspaceRootPath = state.workspace?.rootPath,
                                    selectedBookKey = state.selectedBookKey,
                                    studioGenerationMode = state.studioGenerationMode,
                                    studioGenerationOperation = state.studioGenerationOperation,
                                    onStudioGenerationModeChange = viewModel::setStudioGenerationMode,
                                    onStudioGenerationOperationChange = viewModel::setStudioGenerationOperation,
                                    onSelectBulkBook = viewModel::selectBook,
                                    task = state.task,
                                    questionCount = state.questionCount,
                                    selectedQuestionTypeIds = state.selectedQuestionTypeIds,
                                    questionLanguage = state.questionLanguage,
                                    questionStyle = state.questionStyle,
                                    questionDifficulty = state.questionDifficulty,
                                    attachPdfPages = state.attachPdfPages,
                                    sourceAttachmentMode = state.lessonSourceAttachmentMode,
                                    approvedLessonConcepts = approvedLessonConcepts,
                                    approvedLessonObjectives = studioApprovedObjectives,
                                    draftLessonConcepts = draftLessonConcepts,
                                    allowExperimentalDraftConceptsForQuestions = state.allowExperimentalDraftConceptsForQuestions,
                                    onToggleExperimentalDraftConceptsForQuestions = viewModel::toggleExperimentalDraftConceptsForQuestions,
                                    questionConceptCoverage = state.questionConceptCoverage,
                                    sourceText = state.sourceText,
                                    extraInstructions = state.extraInstructions,
                                    generatedResult = state.generatedResult,
                                    displayGeneratedResult = state.generatedDisplayResult,
                                    packageSourcePages = state.packageSourcePages,
                                    lessonDrafts = lessonDrafts,
                                    cloudDraftsState = cloudDraftsState,
                                    lessonPackages = lessonPackages,
                                    currentLessonTextContent = currentLessonText?.content,
                                    onSaveCurrentAsLessonText = viewModel::saveCurrentContentAsLessonText,
                                    onUseStoredLessonTextAsSource = viewModel::useStoredLessonTextAsSource,
                                    onDeleteStoredLessonText = viewModel::deleteStoredLessonText,
                                    teacherNote = currentTeacherNote,
                                    onDeleteTeacherNote = viewModel::deleteTeacherNote,
                                    onOpenQuestionBankAssessments = { viewModel.navigateTo(AppPage.QUIZ_BANK) },
                                    promptTemplates = promptTemplates,
                                    activePromptTemplateId = state.activePromptTemplateId,
                                    isBusy = state.isBusy,
                                    generationStage = state.generationStage,
                                    generationProgressPercent = state.generationProgressPercent,
                                    bulkGenerationSummary = state.bulkGenerationSummary,
                                    onClearBulkGenerationSummary = viewModel::clearBulkGenerationSummary,
                                    curriculumGrades = state.curriculumGrades,
                                    curriculumSubjects = state.curriculumSubjects,
                                    curriculumComponentsBySubject = state.curriculumComponentsBySubject,
                                    onBackToLibrary = { viewModel.navigateTo(AppPage.LIBRARY) },
                                    onSelectLesson = viewModel::selectLessonInStudio,
                                    onOpenPromptSourcesDialog = viewModel::openPromptSourcesDialog,
                                    onPreviewPdf = viewModel::openPdfPreview,
                                    onShowFeedback = viewModel::showToast,
                                    onSelectTask = viewModel::selectTask,
                                    onQuestionCountChange = viewModel::updateQuestionCount,
                                    onQuestionTypesChange = viewModel::updateQuestionTypes,
                                    onQuestionLanguageChange = viewModel::updateQuestionLanguage,
                                    onQuestionStyleChange = viewModel::updateQuestionStyle,
                                    onQuestionDifficultyChange = viewModel::updateQuestionDifficulty,
                                    onToggleAttachPdfPages = viewModel::toggleAttachPdfPages,
                                    onSourceAttachmentModeChange = viewModel::updateLessonSourceAttachmentMode,
                                    onSourceChange = viewModel::updateSourceText,
                                    onExtraChange = viewModel::updateExtraInstructions,
                                    onGeneratedResultChange = viewModel::updateGeneratedResult,
                                    onPackageSourcePagesChange = viewModel::updatePackageSourcePages,
                                    onGenerate = viewModel::generateContent,
                                    onCancelGeneration = viewModel::cancelActiveGeneration,
                                    onSaveEditedDraft = viewModel::saveEditedDraftVersion,
                                    onSaveToQuestionBank = viewModel::saveGeneratedDraftToQuestionBank,
                                    onLaunchInteractiveActivity = viewModel::launchInteractiveActivity,
                                    onPublishInteractiveBundle = viewModel::buildAndPublishInteractiveBundle,
                                    onOpenStudentStudy = {
                                        state.selectedLesson?.let(viewModel::openStudentStudy)
                                    },
                                    onSaveTeacherNote = viewModel::saveTeacherNote,
                                    onApplyPromptTemplate = { tpl ->
                                        viewModel.applyPromptTemplate(tpl, openStudio = false)
                                    },
                                    onApproveDraft = viewModel::approveDraft,
                                    onPublishDraft = viewModel::publishDraft,
                                    onLoadDraft = viewModel::loadDraftIntoEditor,
                                    onDeleteDraft = viewModel::deleteDraft,
                                    onLoadCloudDraft = viewModel::loadCloudDraftIntoEditor,
                                    onApproveCloudDraft = viewModel::approveCloudDraft,
                                    onDeleteCloudDraft = viewModel::deleteCloudDraft,
                                    activeDraftId = state.activeDraftId,
                                    activeDraftStatus = lessonDrafts.firstOrNull { it.id == state.activeDraftId }?.status?.let(DraftStatus::fromId),
                                    remediationEvidenceSummary = remediationEvidenceSummary,
                                    includeAssessmentEvidenceForRemediation = state.includeAssessmentEvidenceForRemediation,
                                    onToggleIncludeAssessmentEvidenceForRemediation = viewModel::toggleIncludeAssessmentEvidenceForRemediation,
                                    availableLearners = state.availableLearners,
                                    activeLearner = state.activeLearner,
                                    onSelectLearner = viewModel::selectLearnerProfile,
                                    onPickInteractivePackage = {
                                        packagePickerLauncher.launch(
                                            arrayOf(
                                                "text/html",
                                                "application/xhtml+xml",
                                                "application/zip",
                                                "application/x-zip-compressed",
                                                "application/octet-stream"
                                            )
                                        )
                                    },
                                    onPreviewPackage = viewModel::openPackagePreview,
                                    onPublishPackage = viewModel::approveAndPublishPackage,
                                    onDeletePackage = viewModel::deletePackage,
                                    passQuizQuestionsCount = passQuizQuestionsCount,
                                    eligibleUnlinkedPassQuizCount = eligibleUnlinkedPassQuizCount,
                                    reviewedQuestionsCountForLesson = reviewedQuestionsCountForLesson,
                                    weakLessonConcepts = weakLessonConcepts,
                                    lessonQuizPassPercent = state.lessonQuizPassPercent,
                                    onGenerateConceptRemediation = viewModel::generateConceptRemediation,
                                    onLinkPassQuizQuestions = {
                                        state.selectedLesson?.let(viewModel::includeAllEligiblePassQuestionsForLesson)
                                    },
                                    onOpenPassQuizBank = {
                                        state.selectedLesson?.let(viewModel::openLessonPassQuizInBank)
                                            ?: viewModel.navigateTo(AppPage.QUIZ_BANK)
                                    }
                                )
                                }

                                AppPage.QUIZ_BANK -> QuestionBankScreen(
                                    questions = workspaceQuestions,
                                    workspace = state.workspace,
                                    workspaces = state.workspaces,
                                    onSelectWorkspace = viewModel::selectWorkspace,
                                    gradeNamesByKey = state.curriculumGrades,
                                    subjectNamesByKey = state.curriculumSubjects,
                                    assessments = workspaceAssessments,
                                    attempts = workspaceAttempts,
                                    questionStats = questionStats,
                                    selectedLesson = state.selectedLesson,
                                    hasWorkspace = state.workspace != null,
                                    onAddManualQuestion = { type, prompt, options, answer, rationale, diff, concept ->
                                        viewModel.addManualQuestion(type, prompt, options, answer, rationale, diff, concept)
                                    },
                                    onUpdateQuestion = { id, type, prompt, options, answer, rationale, diff, concept, reviewed ->
                                        viewModel.updateQuestion(id, type, prompt, options, answer, rationale, diff, concept, reviewed)
                                    },
                                    onAddManualQuestionWithBloom = viewModel::addManualQuestion,
                                    onUpdateQuestionWithBloom = viewModel::updateQuestion,
                                    onToggleReviewed = viewModel::toggleQuestionReviewed,
                                    onSetLessonPassQuizMembership = viewModel::setQuestionIncludedInLessonPassQuiz,
                                    onIncludeAllEligiblePassQuiz = viewModel::includeAllEligiblePassQuestionsForLesson,
                                    onDeleteQuestion = viewModel::deleteQuestion,
                                    onQuizCompleted = viewModel::recordQuizCompleted,
                                    onRecordQuestionAttempts = viewModel::recordStandaloneQuestionAttempts,
                                    onCreateAssessment = viewModel::createAssessment,
                                    onUpdateAssessment = viewModel::updateAssessment,
                                    onDeleteAssessment = viewModel::deleteAssessment,
                                    onRecordAssessmentAttempt = viewModel::recordAssessmentAttempt,
                                    pendingResponses = workspacePendingQuestionResponses,
                                    canGradeResponses = if (state.isCloudAuthenticated) {
                                        state.authenticatedUserRole == UserRole.ADMIN
                                    } else state.userRole == UserRole.ADMIN,
                                    concepts = workspaceConcepts,
                                    learningObjectives = workspaceLearningObjectives,
                                    questionConceptMappings = workspaceQuestionConceptMappings,
                                    canManageConcepts = if (state.isCloudAuthenticated) {
                                        state.authenticatedUserRole == UserRole.ADMIN
                                    } else state.userRole == UserRole.ADMIN,
                                    onCreateConceptDraft = viewModel::createConceptDraft,
                                    onUpdateConcept = viewModel::updateConcept,
                                    onApproveConcept = viewModel::approveConcept,
                                    onDeleteConcept = viewModel::deleteConcept,
                                    onCreateLearningObjective = viewModel::createLearningObjective,
                                    onUpdateLearningObjective = viewModel::updateLearningObjective,
                                    onDeleteLearningObjective = viewModel::deleteLearningObjective,
                                    onMapQuestionToConcept = viewModel::mapQuestionToConcept,
                                    onSyncConceptQuestions = viewModel::syncConceptQuestionMappings,
                                    onFinalizeResponseGrade = viewModel::finalizeQuestionResponseGrade,
                                    onRequestAiResponseGrade = viewModel::requestAiQuestionGrade,
                                    onRejectAiResponseGrade = viewModel::rejectAiQuestionGrade,
                                    onExportAssessmentMarkdown = { assessment ->
                                        viewModel.prepareExportAssessmentMarkdown(assessment)
                                        val safeName = assessment.title
                                            .replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_")
                                            .take(36)
                                            .ifBlank { "assessment" }
                                        exportAssessmentMdLauncher.launch("$safeName.md")
                                    },
                                    lessonQuizPassPercent = state.lessonQuizPassPercent,
                                    learnerNamesById = state.availableLearners.associate { it.userId to it.displayName },
                                    onOpenStudio = { viewModel.navigateTo(AppPage.STUDIO) }
                                )

                                AppPage.SETTINGS -> SettingsScreen(
                                    form = state.providerForm,
                                    providers = state.providers,
                                    selectedProvider = state.selectedProvider,
                                    isTestingProvider = state.isTestingProvider,
                                    modelCatalog = state.aiModelCatalog,
                                    canManageAiModels = if (state.isCloudAuthenticated) {
                                        state.authenticatedUserRole == UserRole.ADMIN && state.isSystemAdmin
                                    } else {
                                        state.userRole == UserRole.ADMIN
                                    },
                                    lessonQuizPassPercent = state.lessonQuizPassPercent,
                                    canManageLearningSettings = if (state.isCloudAuthenticated) {
                                        state.authenticatedUserRole == UserRole.ADMIN
                                    } else {
                                        state.userRole == UserRole.ADMIN
                                    },
                                    onUpdateLessonQuizPassPercent = viewModel::updateLessonQuizPassPercent,
                                    onAddAiModel = viewModel::addAiModel,
                                    onUpdateAiModel = viewModel::updateAiModel,
                                    onDeleteAiModel = viewModel::deleteAiModel,
                                    onSetDefaultAiModel = viewModel::setDefaultAiModel,
                                    onSelectDefaultProvider = viewModel::selectDefaultAiProvider,
                                    recentRuns = state.recentRuns,
                                    promptTemplates = promptTemplates,
                                    userEmail = userEmail,
                                    userDisplayName = userDisplayName,
                                    isCloudAuthenticated = isCloudAuthenticated,
                                    cloudDraftsState = cloudDraftsState,
                                    cloudProgressState = cloudProgressState,
                                    onSyncWorkspaceToCloud = viewModel::syncWorkspaceToCloud,
                                    onPullWorkspaceFromCloud = if (isCloudAuthenticated) viewModel::pullWorkspaceFromCloud else null,
                                    onOpenGoogleAuth = if (!isCloudAuthenticated) onOpenGoogleAuth else null,
                                    onSignOut = onSignOut,
                                    onBackToLibrary = { viewModel.navigateTo(AppPage.LIBRARY) },
                                    onOpenAdminUsers = { viewModel.navigateTo(AppPage.ADMIN_DASHBOARD) },
                                    onSelectProviderType = viewModel::updateProviderType,
                                    onBaseUrlChange = viewModel::updateFormBaseUrl,
                                    onApiKeyChange = viewModel::updateFormApiKey,
                                    onAddOrUpdateProvider = viewModel::addOrUpdateProvider,
                                    onCancelEditProvider = viewModel::cancelEditProvider,
                                    onEditProvider = viewModel::startEditProvider,
                                    onTestFormProvider = viewModel::testFormProvider,
                                    onTestSavedProvider = viewModel::testSavedProvider,
                                    onToggleProvider = viewModel::toggleProvider,
                                    onReactivateProvider = viewModel::reactivateProvider,
                                    onMoveProvider = viewModel::moveProviderPriority,
                                    onDeleteProvider = viewModel::deleteProvider,
                                    onClearRecentRuns = viewModel::clearRecentRuns,
                                    onSavePromptTemplate = viewModel::savePromptTemplate,
                                    onDeletePromptTemplate = viewModel::deletePromptTemplate,
                                    onUseTemplateInStudio = { tpl ->
                                        viewModel.applyPromptTemplate(tpl, openStudio = true)
                                    },
                                    availableLearners = state.availableLearners,
                                    activeLearner = state.activeLearner,
                                    availableParents = state.availableParents,
                                    activeParent = state.activeParent,
                                    parentLinksByParentId = state.parentLinksByParentId,
                                    gradeNamesByKey = state.curriculumGrades,
                                    onAddLearner = viewModel::addLearnerProfile,
                                    onSelectLearner = viewModel::selectLearnerProfile,
                                    onUpdateLearnerGrade = viewModel::updateLearnerGrade,
                                    onDeleteLearner = viewModel::deleteLearnerProfile,
                                    onAddParent = viewModel::addParentAccount,
                                    onSelectParent = viewModel::selectParentProfile,
                                    onDeleteParent = viewModel::deleteParentAccount,
                                    onToggleParentStudentLink = viewModel::toggleParentStudentLink,
                                    hasWorkspace = state.workspace != null,
                                    workspaceLabel = state.workspace?.let { ws ->
                                        com.example.domain.curriculum.CurriculumDisplayFormatter.gradeDisplayName(
                                            gradeKey = ws.gradeKey,
                                            gradeNamesByKey = state.curriculumGrades,
                                            fallbackTitle = ws.title
                                        )
                                    },
                                    onExportBackupJson = {
                                        val grade = state.workspace?.gradeKey ?: "workspace"
                                        exportBackupLauncher.launch("edu-mini-$grade-backup.json")
                                    },
                                    onRestoreBackupJson = {
                                        restoreBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                    },
                                    onExportWorkspaceZip = {
                                        val grade = state.workspace?.gradeKey ?: "workspace"
                                        exportZipLauncher.launch("edu-mini-$grade-workspace.zip")
                                    },
                                    onImportWorkspacePackageZip = {
                                        workspacePackageZipLauncher.launch(
                                            arrayOf(
                                                "application/zip",
                                                "application/x-zip-compressed",
                                                "application/octet-stream"
                                            )
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        state.directInspection?.let { inspection ->
            SingleGradePickerDialog(
                inspection = inspection,
                isBusy = state.isBusy,
                alreadyBoundGrades = state.availableBoundGrades.toSet(),
                onConfirmGrades = viewModel::confirmDirectGradesBinding,
                onDismiss = viewModel::dismissDirectInspection
            )
        }

        state.stagedPreview?.let { preview ->
            PreImportPreviewDialog(
                preview = preview,
                isBusy = state.isBusy,
                existingGrades = state.workspaces.map { it.gradeKey.uppercase() }.toSet(),
                onConfirmImport = viewModel::confirmStagedImport,
                onDismiss = viewModel::dismissStagedPreview
            )
        }

        if (state.isGenerationModelPickerOpen) {
            GenerationModelPickerDialog(
                provider = state.selectedProvider,
                models = state.aiModelCatalog,
                apiKeys = state.providers,
                defaultModelId = state.aiModelCatalog.firstOrNull {
                    it.provider == state.selectedProvider && it.isDefault
                }?.modelId.orEmpty(),
                selectedModelId = state.selectedGenerationModelId,
                onSelectModel = viewModel::selectGenerationModel,
                onConfirm = viewModel::confirmGenerationSelection,
                onDismiss = viewModel::dismissGenerationModelPicker,
                canManageDefault = if (state.isCloudAuthenticated) {
                    state.authenticatedUserRole == UserRole.ADMIN && state.isSystemAdmin
                } else {
                    state.userRole == UserRole.ADMIN
                },
                onSetDefaultModel = viewModel::setDefaultAiModel
            )
        }

        state.previewingPackage?.let { pkg ->
            InteractivePackagePreviewDialog(
                pkg = pkg,
                studentMode = state.studentPreviewMode,
                onToggleStudentMode = viewModel::toggleStudentPreviewMode,
                onApproveAndPublish = { viewModel.approveAndPublishPackage(pkg) },
                onDismiss = viewModel::closePackagePreview
            )
        }

        state.activeInteractiveActivity?.let { activity ->
            InteractiveJsonActivityDialog(
                activity = activity,
                onCompleted = viewModel::recordInteractiveActivityCompleted,
                onDismiss = viewModel::dismissInteractiveActivity,
                onCheckpointAnswered = { step, selectedOption, isCorrect ->
                    state.activeInteractiveLesson?.let { lesson ->
                        viewModel.recordInteractiveQuestionAttempt(
                            lesson = lesson,
                            prompt = step.checkpointQuestion.ifBlank { step.title },
                            conceptTag = step.conceptTag.ifBlank { lesson.title },
                            selectedAnswer = selectedOption,
                            correctAnswer = step.checkpointAnswer,
                            isCorrect = isCorrect,
                            options = step.checkpointOptions,
                            sourceMode = "studio_preview"
                        )
                    }
                }
            )
        }

        state.studentStudyLesson?.let { studyLesson ->
            val studyBook = remember(state.workspace?.books, studyLesson.bookKey) {
                state.workspace?.books?.firstOrNull { it.bookKey == studyLesson.bookKey }
            }
            val lessonQuestions = remember(workspaceQuestions, studyLesson) {
                workspaceQuestions.filter {
                    it.bookKey == studyLesson.bookKey &&
                        it.unitKey == studyLesson.unitKey &&
                        it.lessonKey == studyLesson.lessonKey &&
                        !it.id.startsWith("q-int-")
                }
            }
            val allLessonQuestionIds = remember(lessonQuestions) {
                lessonQuestions.map { it.id }.toSet()
            }
            val isCompleted = remember(dashboardSummary, studyLesson) {
                dashboardSummary.unitPaths
                    .flatMap { it.nodes }
                    .firstOrNull {
                        it.lesson.bookKey == studyLesson.bookKey &&
                            it.lesson.unitKey == studyLesson.unitKey &&
                            it.lesson.lessonKey == studyLesson.lessonKey
                    }
                    ?.isCompleted == true
            }
            val bookLessons = remember(state.workspace?.lessons, studyLesson.bookKey) {
                state.workspace?.lessons.orEmpty().filter { it.bookKey == studyLesson.bookKey }
            }
            val currentIdx = remember(bookLessons, studyLesson) {
                bookLessons.indexOfFirst {
                    it.unitKey == studyLesson.unitKey &&
                        it.lessonKey == studyLesson.lessonKey
                }
            }
            val hasNextLesson = currentIdx >= 0 && currentIdx + 1 < bookLessons.size
            val studyBookHierarchy = remember(studyBook, state.curriculumSubjects, state.curriculumComponentsBySubject) {
                studyBook?.let {
                    com.example.domain.curriculum.CurriculumDisplayFormatter.bookHierarchySubtitle(
                        book = it,
                        subjectNamesByKey = state.curriculumSubjects,
                        componentsBySubject = state.curriculumComponentsBySubject
                    )
                }
            }
            val studyObjectives = remember(workspaceLearningObjectives, studyLesson) {
                workspaceLearningObjectives.filter {
                    it.bookKey == studyLesson.bookKey &&
                        it.unitKey == studyLesson.unitKey &&
                        it.lessonKey == studyLesson.lessonKey
                }
            }
            StudentStudyDialog(
                lesson = studyLesson,
                bookRelativePath = studyBook?.relativePath,
                bookSchemaVersion = studyBook?.schemaVersion,
                bookHierarchyLabel = studyBookHierarchy,
                drafts = lessonDrafts,
                packages = lessonPackages,
                lessonQuestions = lessonQuestions,
                allLessonQuestionIds = allLessonQuestionIds,
                learningObjectives = studyObjectives,
                lessonConcepts = approvedLessonConcepts,
                questionStats = questionStats,
                isCompleted = isCompleted,
                hasNextLesson = hasNextLesson,
                lastQuizResult = state.lastLessonQuizResult,
                gradedFeedback = learnerQuestionFeedback,
                userQuestionResponses = learnerQuestionResponses,
                lessonQuizPassPercent = state.lessonQuizPassPercent,
                activeLearnerId = state.activeLearner.userId,
                showAdminShortcuts = if (state.isCloudAuthenticated) {
                    state.authenticatedUserRole == UserRole.ADMIN
                } else {
                    state.userRole == UserRole.ADMIN
                },
                onOpenGenerateQuestions = { viewModel.openLessonPassQuizInBank(studyLesson) },
                onSubmitLessonQuiz = { questions, answers ->
                    viewModel.submitLessonQuiz(studyLesson, questions, answers)
                },
                onOpenNextLesson = { viewModel.openNextLessonInStudy(studyLesson) },
                onInteractiveXpEarned = viewModel::recordStudentInteractiveCompletion,
                onInteractiveQuestionAnswered = { prompt, conceptTag, selectedAnswer, correctAnswer, isCorrect, options, sourceMode ->
                    viewModel.recordInteractiveQuestionAttempt(
                        lesson = studyLesson,
                        prompt = prompt,
                        conceptTag = conceptTag,
                        selectedAnswer = selectedAnswer,
                        correctAnswer = correctAnswer,
                        isCorrect = isCorrect,
                        options = options,
                        sourceMode = sourceMode
                    )
                },
                onDismiss = viewModel::closeStudentStudy
            )
        }

        if (state.reinforcementQuestions.isNotEmpty()) {
            ConceptReinforcementQuizDialog(
                title = state.reinforcementConceptTitle ?: "جلسة تقوية",
                questions = state.reinforcementQuestions,
                questionStats = questionStats,
                onRecordAttempts = { qs, ans ->
                    viewModel.recordStandaloneQuestionAttempts(qs, ans, "reinforcement")
                },
                onDismiss = viewModel::dismissReinforcementQuiz
            )
        }

        state.bookIndexReview?.let { reviewState ->
            com.example.ui.components.BookIndexReviewDialog(
                state = reviewState,
                isBusy = state.isBusy,
                progressStage = state.workspaceOperation?.stage ?: state.generationStage,
                progressPercent = state.workspaceOperation?.percent ?: state.generationProgressPercent,
                operationProgress = state.workspaceOperation,
                onUpdateDraft = viewModel::updateBookIndexDraft,
                onSelectTemplate = viewModel::selectBookIndexTemplate,
                onUpdateDiscoveryHints = viewModel::updateBookIndexDiscoveryHints,
                onUpdateTocPageRange = viewModel::updateBookIndexTocPageRange,
                onTogglePreserveConfirmed = viewModel::setPreserveConfirmedOnRegenerate,
                onRunSelectedTemplate = viewModel::runSelectedBookIndexTemplateDiscovery,
                onRetryAiDiscovery = { viewModel.retryBookIndexAiDiscovery() },
                onPreviewPdf = {
                    viewModel.openPdfPreview(
                        path = reviewState.pdfInfo.storedPdfPath,
                        title = reviewState.pdfInfo.fileName,
                        subtitle = "${reviewState.pdfInfo.totalPages} صفحة • تحقق من الفهرس وOffset"
                    )
                },
                onApproveAndSplit = viewModel::approveAndSplitBookIndex,
                onRegisterBookOnly = viewModel::registerBookImagesOnly,
                onCancelRegistration = viewModel::cancelBookRegistration,
                onClearConversionOutcome = viewModel::clearBookConversionOutcome,
                onSelectRenderProfile = viewModel::selectBookPdfRenderProfile,
                availableGrades = state.curriculumGrades,
                availableSubjects = state.curriculumSubjects,
                availableComponentsBySubject = state.curriculumComponentsBySubject,
                workspaceRoot = state.workspace?.rootPath,
                onDismiss = viewModel::dismissBookIndexReview
            )
        }

        state.previewingPdf?.let { pdf ->
            PdfReaderDialog(
                pdfPath = pdf.path,
                title = pdf.title,
                subtitle = pdf.subtitle,
                onDismiss = viewModel::dismissPdfPreview
            )
        }

        state.previewingBookCover?.let { book ->
            val bookProg = remember(dashboardSummary, book) {
                dashboardSummary.bookProgress.firstOrNull { it.book.bookKey == book.bookKey }
            }
            BookCoverPreviewDialog(
                book = book,
                progress = bookProg,
                workspaceRootPath = state.workspace?.rootPath,
                onOpenBookPdf = book.sourcePdfPath?.let { pdf ->
                    {
                        val subjectLabel = CurriculumDisplayFormatter.subjectDisplayName(
                            subjectKey = book.subjectKey,
                            declaredName = book.subjectName,
                            subjectNamesByKey = state.curriculumSubjects
                        )
                        viewModel.openPdfPreview(pdf, book.title, "$subjectLabel • الكتاب الكامل")
                    }
                },
                onSelectBook = { viewModel.selectBook(book.bookKey) },
                onDismiss = viewModel::dismissBookCoverPreview
            )
        }

        if (state.promptSourcesOpen) {
            PromptSourcesAndSchemasDialog(
                selectedLesson = state.selectedLesson,
                activeTask = state.task,
                questionCount = state.questionCount,
                sourceText = state.sourceText,
                extraInstructions = state.extraInstructions,
                onApplyBlueprint = viewModel::applyBookIndexBlueprint,
                onLoadSampleIntoEditor = viewModel::loadSchemaSampleIntoEditor,
                onShowFeedback = viewModel::showToast,
                onDismiss = viewModel::dismissPromptSourcesDialog
            )
        }

        if (state.globalSearchOpen) {
            val isLearnerSearch = if (state.isCloudAuthenticated) {
                state.authenticatedUserRole == UserRole.LEARNER
            } else {
                state.userRole == UserRole.LEARNER
            }
            val searchableDrafts = remember(workspaceDrafts, isLearnerSearch) {
                if (!isLearnerSearch) {
                    workspaceDrafts
                } else {
                    workspaceDrafts.filter {
                        it.status == DraftStatus.PUBLISHED.id &&
                            it.task != TaskType.CONTENT_REVIEW &&
                            it.task != TaskType.LESSON_TEXT
                    }
                }
            }
            val searchableQuestions = remember(workspaceQuestions, isLearnerSearch) {
                if (!isLearnerSearch) {
                    workspaceQuestions
                } else {
                    workspaceQuestions.filter { it.reviewed && !it.id.startsWith("q-int-") }
                }
            }
            GlobalSearchDialog(
                lessons = state.workspace?.lessons.orEmpty(),
                drafts = searchableDrafts,
                questions = searchableQuestions,
                isLearner = isLearnerSearch,
                onSelectLesson = viewModel::handleSearchSelectLesson,
                onSelectDraft = viewModel::handleSearchSelectDraft,
                onSelectQuestion = viewModel::handleSearchSelectQuestion,
                onDismiss = viewModel::closeGlobalSearch
            )
        }

        AnimatedVisibility(
            visible = state.toastMessage != null,
            enter = fadeIn() + slideInVertically(initialOffsetY = { it }),
            exit = fadeOut() + slideOutVertically(targetOffsetY = { it }),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 84.dp)
        ) {
            state.toastMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = EduGreenDark,
                    shadowElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = EduMint,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelLarge,
                            color = EduWhite
                        )
                    }
                }
            }
        }

        state.alert?.let { alert ->
            AlertDialog(
                onDismissRequest = viewModel::dismissAlert,
                title = {
                    Text(
                        text = alert.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = EduInk
                    )
                },
                text = {
                    Text(
                        text = alert.message,
                        modifier = Modifier
                            .heightIn(max = 440.dp)
                            .verticalScroll(rememberScrollState()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = EduInk
                    )
                },
                confirmButton = {
                    TextButton(onClick = viewModel::dismissAlert) {
                        Text(
                            text = stringResource(R.string.alert_ok),
                            color = EduGreenDark,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                containerColor = EduWhite
            )
        }
    }
}

@Composable
private fun AuthRoleVerificationScreen(
    userEmail: String?,
    userDisplayName: String?,
    roleCheckState: AuthRoleCheckState,
    onRetry: () -> Unit,
    onContinueLocalMode: () -> Unit,
    onSignOut: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EduBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            shape = RoundedCornerShape(24.dp),
            color = EduWhite,
            border = BorderStroke(1.dp, EduLine),
            shadowElevation = 4.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (roleCheckState is AuthRoleCheckState.Error) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = EduRed,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = "تعذر التحقق من دور الحساب",
                        style = MaterialTheme.typography.titleLarge,
                        color = EduInk,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = roleCheckState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = EduMuted
                    )
                    Button(
                        onClick = onRetry,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EduGreen,
                            contentColor = EduWhite
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("auth_role_retry_button")
                    ) {
                        Text("إعادة المحاولة", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onContinueLocalMode,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, EduGreen),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("auth_role_local_fallback_button")
                    ) {
                        Text(
                            text = "المتابعة بالوضع المحلي (بدون سحابة)",
                            color = EduGreenDark,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    TextButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("auth_role_sign_out_button")
                    ) {
                        Text("تسجيل الخروج", color = EduRed)
                    }
                } else {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = EduGreen,
                        modifier = Modifier.size(42.dp)
                    )
                    CircularProgressIndicator(
                        color = EduGreen,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = "جارٍ التحقق من صلاحية الحساب...",
                        style = MaterialTheme.typography.titleMedium,
                        color = EduInk,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = listOfNotNull(
                            userDisplayName?.takeIf { it.isNotBlank() },
                            userEmail?.takeIf { it.isNotBlank() }
                        ).joinToString(" • ").ifBlank { "التحقق من صلاحية الحساب السحابي" },
                        style = MaterialTheme.typography.bodySmall,
                        color = EduMuted
                    )
                    TextButton(
                        onClick = onSignOut,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("إلغاء وتسجيل الخروج", color = EduMuted)
                    }
                }
            }
        }
    }
}

@Composable
private fun EduTopBar(
    userRole: UserRole,
    learnerLabel: String? = null,
    hasWorkspace: Boolean,
    isCloudAuthenticated: Boolean = false,
    canSwitchRole: Boolean = true,
    onOpenSearch: () -> Unit,
    onSwitchRole: () -> Unit,
    onSignOut: () -> Unit = {}
) {
    val isAdmin = userRole == UserRole.ADMIN
    val isParent = userRole == UserRole.PARENT
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(EduBg)
            .statusBarsPadding()
    ) {
        // M3 Top App Bar: 64.dp height and 16.dp horizontal padding for balanced hierarchy
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = RoundedCornerShape(12.dp),
                color = EduWhite,
                border = BorderStroke(1.dp, EduLine)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_edu_mini_logo),
                    contentDescription = stringResource(R.string.cd_app_logo),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleMedium,
                    color = EduInk,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        isAdmin -> stringResource(R.string.brand_subtitle)
                        isParent -> "متابعة تقدم الطالب ونتائجه"
                        else -> "مسار المتعلّم الذكي"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = EduMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isAdmin || isParent) EduLilac else EduMint,
                border = BorderStroke(1.dp, if (isAdmin || isParent) EduPurple.copy(alpha = 0.4f) else EduGreen.copy(alpha = 0.4f)),
                modifier = Modifier
                    .widthIn(max = 170.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .minimumInteractiveComponentSize()
                    .then(
                        if (canSwitchRole) Modifier.clickable(onClick = onSwitchRole) else Modifier
                    )
                    .testTag("top_role_switch_chip")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = when {
                            isAdmin -> Icons.Rounded.AdminPanelSettings
                            isParent -> Icons.Rounded.FamilyRestroom
                            else -> Icons.Rounded.School
                        },
                        contentDescription = if (canSwitchRole) "تبديل المسار" else userRole.labelAr,
                        tint = if (isAdmin || isParent) EduPurple else EduGreenDark,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = learnerLabel ?: userRole.labelAr,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isAdmin || isParent) EduPurple else EduGreenDark,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (hasWorkspace && !isParent) {
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EduWhite,
                    border = BorderStroke(1.dp, EduLine)
                ) {
                    IconButton(
                        onClick = onOpenSearch,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("top_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "البحث الشامل",
                            tint = EduGreenDark
                        )
                    }
                }
            }
            if (isCloudAuthenticated) {
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EduWhite,
                    border = BorderStroke(1.dp, EduLine)
                ) {
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("top_sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = stringResource(R.string.auth_sign_out_cta),
                            tint = EduRed
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(
                    androidx.compose.ui.graphics.Brush.horizontalGradient(
                        colors = listOf(
                            EduGreen.copy(alpha = 0.55f),
                            EduPurple.copy(alpha = 0.35f),
                            EduLine
                        )
                    )
                )
        )
    }
}

@Composable
internal fun EduBottomNavigationBar(
    userRole: UserRole,
    currentPage: AppPage,
    onSelectPage: (AppPage) -> Unit
) {
    val navColors = NavigationBarItemDefaults.colors(
        selectedIconColor = EduGreenDark,
        selectedTextColor = EduGreenDark,
        indicatorColor = EduMint,
        unselectedIconColor = EduMuted,
        unselectedTextColor = EduMuted
    )

    Column(modifier = Modifier.testTag("edu_bottom_navigation_bar")) {
        HorizontalDivider(color = EduLine, thickness = 1.dp)
        NavigationBar(
            containerColor = EduWhite,
            windowInsets = WindowInsets.navigationBars,
            tonalElevation = 0.dp
        ) {
            if (userRole == UserRole.LEARNER) {
                NavigationBarItem(
                    selected = currentPage == AppPage.DASHBOARD,
                    onClick = { onSelectPage(AppPage.DASHBOARD) },
                    icon = {
                        Icon(
                            imageVector = if (currentPage == AppPage.DASHBOARD) {
                                Icons.Rounded.Home
                            } else {
                                Icons.Outlined.Home
                            },
                            contentDescription = stringResource(R.string.nav_dashboard)
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(R.string.nav_dashboard),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = navColors,
                    modifier = Modifier.testTag("nav_dashboard")
                )
                NavigationBarItem(
                    selected = currentPage == AppPage.STUDENT_CONTENT,
                    onClick = { onSelectPage(AppPage.STUDENT_CONTENT) },
                    icon = {
                        Icon(
                            imageVector = if (currentPage == AppPage.STUDENT_CONTENT) {
                                Icons.AutoMirrored.Rounded.MenuBook
                            } else {
                                Icons.AutoMirrored.Outlined.MenuBook
                            },
                            contentDescription = stringResource(R.string.nav_student_content)
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(R.string.nav_student_content),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = navColors,
                    modifier = Modifier.testTag("nav_student_content")
                )
                NavigationBarItem(
                    selected = currentPage == AppPage.STUDENT_PATH,
                    onClick = { onSelectPage(AppPage.STUDENT_PATH) },
                    icon = {
                        Icon(
                            imageVector = if (currentPage == AppPage.STUDENT_PATH) {
                                Icons.Rounded.Route
                            } else {
                                Icons.Outlined.Route
                            },
                            contentDescription = stringResource(R.string.nav_student_path)
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(R.string.nav_student_path),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = navColors,
                    modifier = Modifier.testTag("nav_student_path")
                )
                NavigationBarItem(
                    selected = currentPage == AppPage.LEARNER_MASTERY,
                    onClick = { onSelectPage(AppPage.LEARNER_MASTERY) },
                    icon = {
                        Icon(
                            imageVector = if (currentPage == AppPage.LEARNER_MASTERY) {
                                Icons.Rounded.Quiz
                            } else {
                                Icons.Outlined.Quiz
                            },
                            contentDescription = stringResource(R.string.nav_mastery)
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(R.string.nav_mastery),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = navColors,
                    modifier = Modifier.testTag("nav_mastery")
                )
            } else {
                NavigationBarItem(
                    selected = currentPage == AppPage.ADMIN_DASHBOARD,
                    onClick = { onSelectPage(AppPage.ADMIN_DASHBOARD) },
                    icon = {
                        Icon(
                            imageVector = if (currentPage == AppPage.ADMIN_DASHBOARD) {
                                Icons.Rounded.AdminPanelSettings
                            } else {
                                Icons.Outlined.AdminPanelSettings
                            },
                            contentDescription = stringResource(R.string.nav_admin_dashboard)
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(R.string.nav_admin_dashboard),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = navColors,
                    modifier = Modifier.testTag("nav_admin_dashboard")
                )
                NavigationBarItem(
                    selected = currentPage == AppPage.LIBRARY,
                    onClick = { onSelectPage(AppPage.LIBRARY) },
                    icon = {
                        Icon(
                            imageVector = if (currentPage == AppPage.LIBRARY) {
                                Icons.AutoMirrored.Rounded.LibraryBooks
                            } else {
                                Icons.AutoMirrored.Outlined.LibraryBooks
                            },
                            contentDescription = stringResource(R.string.nav_library)
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(R.string.nav_library),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = navColors,
                    modifier = Modifier.testTag("nav_library")
                )
                NavigationBarItem(
                    selected = currentPage == AppPage.STUDIO,
                    onClick = { onSelectPage(AppPage.STUDIO) },
                    icon = {
                        Icon(
                            imageVector = if (currentPage == AppPage.STUDIO) {
                                Icons.Rounded.AutoAwesome
                            } else {
                                Icons.Outlined.AutoAwesome
                            },
                            contentDescription = stringResource(R.string.nav_studio)
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(R.string.nav_studio),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = navColors,
                    modifier = Modifier.testTag("nav_studio")
                )
                NavigationBarItem(
                    selected = currentPage == AppPage.QUIZ_BANK,
                    onClick = { onSelectPage(AppPage.QUIZ_BANK) },
                    icon = {
                        Icon(
                            imageVector = if (currentPage == AppPage.QUIZ_BANK) {
                                Icons.Rounded.Quiz
                            } else {
                                Icons.Outlined.Quiz
                            },
                            contentDescription = stringResource(R.string.nav_quiz_bank)
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(R.string.nav_quiz_bank),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = navColors,
                    modifier = Modifier.testTag("nav_quiz_bank")
                )
                NavigationBarItem(
                    selected = currentPage == AppPage.SETTINGS,
                    onClick = { onSelectPage(AppPage.SETTINGS) },
                    icon = {
                        Icon(
                            imageVector = if (currentPage == AppPage.SETTINGS) {
                                Icons.Rounded.Settings
                            } else {
                                Icons.Outlined.Settings
                            },
                            contentDescription = stringResource(R.string.nav_settings)
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(R.string.nav_settings),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = navColors,
                    modifier = Modifier.testTag("nav_settings")
                )
            }
        }
    }
}

@Composable
internal fun EduNavigationRail(
    userRole: UserRole,
    currentPage: AppPage,
    onSelectPage: (AppPage) -> Unit
) {
    val railColors = NavigationRailItemDefaults.colors(
        selectedIconColor = EduGreenDark,
        selectedTextColor = EduGreenDark,
        indicatorColor = EduMint,
        unselectedIconColor = EduMuted,
        unselectedTextColor = EduMuted
    )

    NavigationRail(
        containerColor = EduWhite,
        modifier = Modifier
            .fillMaxHeight()
            .testTag("edu_navigation_rail")
    ) {
        Spacer(modifier = Modifier.size(12.dp))
        if (userRole == UserRole.LEARNER) {
            NavigationRailItem(
                selected = currentPage == AppPage.DASHBOARD,
                onClick = { onSelectPage(AppPage.DASHBOARD) },
                icon = {
                    Icon(
                        imageVector = if (currentPage == AppPage.DASHBOARD) {
                            Icons.Rounded.Home
                        } else {
                            Icons.Outlined.Home
                        },
                        contentDescription = stringResource(R.string.nav_dashboard)
                    )
                },
                label = {
                    Text(
                        text = stringResource(R.string.nav_dashboard),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = railColors,
                modifier = Modifier.testTag("rail_dashboard")
            )
            NavigationRailItem(
                selected = currentPage == AppPage.STUDENT_CONTENT,
                onClick = { onSelectPage(AppPage.STUDENT_CONTENT) },
                icon = {
                    Icon(
                        imageVector = if (currentPage == AppPage.STUDENT_CONTENT) {
                            Icons.AutoMirrored.Rounded.MenuBook
                        } else {
                            Icons.AutoMirrored.Outlined.MenuBook
                        },
                        contentDescription = stringResource(R.string.nav_student_content)
                    )
                },
                label = {
                    Text(
                        text = stringResource(R.string.nav_student_content),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = railColors,
                modifier = Modifier.testTag("rail_student_content")
            )
            NavigationRailItem(
                selected = currentPage == AppPage.STUDENT_PATH,
                onClick = { onSelectPage(AppPage.STUDENT_PATH) },
                icon = {
                    Icon(
                        imageVector = if (currentPage == AppPage.STUDENT_PATH) {
                            Icons.Rounded.Route
                        } else {
                            Icons.Outlined.Route
                        },
                        contentDescription = stringResource(R.string.nav_student_path)
                    )
                },
                label = {
                    Text(
                        text = stringResource(R.string.nav_student_path),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = railColors,
                modifier = Modifier.testTag("rail_student_path")
            )
            NavigationRailItem(
                selected = currentPage == AppPage.LEARNER_MASTERY,
                onClick = { onSelectPage(AppPage.LEARNER_MASTERY) },
                icon = {
                    Icon(
                        imageVector = if (currentPage == AppPage.LEARNER_MASTERY) {
                            Icons.Rounded.Quiz
                        } else {
                            Icons.Outlined.Quiz
                        },
                        contentDescription = stringResource(R.string.nav_mastery)
                    )
                },
                label = {
                    Text(
                        text = stringResource(R.string.nav_mastery),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = railColors,
                modifier = Modifier.testTag("rail_mastery")
            )
        } else {
            NavigationRailItem(
                selected = currentPage == AppPage.ADMIN_DASHBOARD,
                onClick = { onSelectPage(AppPage.ADMIN_DASHBOARD) },
                icon = {
                    Icon(
                        imageVector = if (currentPage == AppPage.ADMIN_DASHBOARD) {
                            Icons.Rounded.AdminPanelSettings
                        } else {
                            Icons.Outlined.AdminPanelSettings
                        },
                        contentDescription = stringResource(R.string.nav_admin_dashboard)
                    )
                },
                label = {
                    Text(
                        text = stringResource(R.string.nav_admin_dashboard),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = railColors,
                modifier = Modifier.testTag("rail_admin_dashboard")
            )
            NavigationRailItem(
                selected = currentPage == AppPage.LIBRARY,
                onClick = { onSelectPage(AppPage.LIBRARY) },
                icon = {
                    Icon(
                        imageVector = if (currentPage == AppPage.LIBRARY) {
                            Icons.AutoMirrored.Rounded.LibraryBooks
                        } else {
                            Icons.AutoMirrored.Outlined.LibraryBooks
                        },
                        contentDescription = stringResource(R.string.nav_library)
                    )
                },
                label = {
                    Text(
                        text = stringResource(R.string.nav_library),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = railColors,
                modifier = Modifier.testTag("rail_library")
            )
            NavigationRailItem(
                selected = currentPage == AppPage.STUDIO,
                onClick = { onSelectPage(AppPage.STUDIO) },
                icon = {
                    Icon(
                        imageVector = if (currentPage == AppPage.STUDIO) {
                            Icons.Rounded.AutoAwesome
                        } else {
                            Icons.Outlined.AutoAwesome
                        },
                        contentDescription = stringResource(R.string.nav_studio)
                    )
                },
                label = {
                    Text(
                        text = stringResource(R.string.nav_studio),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = railColors,
                modifier = Modifier.testTag("rail_studio")
            )
            NavigationRailItem(
                selected = currentPage == AppPage.QUIZ_BANK,
                onClick = { onSelectPage(AppPage.QUIZ_BANK) },
                icon = {
                    Icon(
                        imageVector = if (currentPage == AppPage.QUIZ_BANK) {
                            Icons.Rounded.Quiz
                        } else {
                            Icons.Outlined.Quiz
                        },
                        contentDescription = stringResource(R.string.nav_quiz_bank)
                    )
                },
                label = {
                    Text(
                        text = stringResource(R.string.nav_quiz_bank),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = railColors,
                modifier = Modifier.testTag("rail_quiz_bank")
            )
            NavigationRailItem(
                selected = currentPage == AppPage.SETTINGS,
                onClick = { onSelectPage(AppPage.SETTINGS) },
                icon = {
                    Icon(
                        imageVector = if (currentPage == AppPage.SETTINGS) {
                            Icons.Rounded.Settings
                        } else {
                            Icons.Outlined.Settings
                        },
                        contentDescription = stringResource(R.string.nav_settings)
                    )
                },
                label = {
                    Text(
                        text = stringResource(R.string.nav_settings),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = railColors,
                modifier = Modifier.testTag("rail_settings")
            )
        }
    }
}
