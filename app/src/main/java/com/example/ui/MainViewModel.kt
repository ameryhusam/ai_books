package com.example.ui

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.AnalyticsTracker
import com.example.data.ai.AiModelDefinition
import com.example.data.ai.BookIndexPromptRegistry
import com.example.data.ai.AiModelCatalogDefaults
import com.example.data.ai.AiExecutionException
import com.example.data.ai.AiExecutionFailureKind
import com.example.data.firebase.FirestoreSyncRepository
import com.example.data.repository.ConceptMasteryEngine
import com.example.data.repository.EduMiniRepository
import com.example.data.repository.InteractiveActivityParser
import com.example.data.repository.InteractiveLessonParser
import com.example.data.repository.LearningProgressAnalytics
import com.example.data.repository.LessonSequenceGate
import com.example.data.repository.QuestionBankEngine
import com.example.data.workspace.BookIndexAiResponseParser
import com.example.data.workspace.BookIndexDiscoveryAuditRecord
import com.example.data.workspace.BookIndexDraftEditor
import com.example.data.workspace.BookIndexIntakeDraft
import com.example.data.workspace.BookIndexLessonDraft
import com.example.data.workspace.BookIndexPromptTemplate
import com.example.data.workspace.BookIndexTemplate
import com.example.data.workspace.BookIndexUnitDraft
import com.example.data.workspace.IndexAssignmentSource
import com.example.data.workspace.IndexAssignmentStatus
import com.example.data.workspace.IndexDiscoveryMethod
import com.example.data.workspace.IndexSourceLayout
import com.example.data.workspace.RoomBookIndexProjection
import com.example.model.AppPage
import com.example.model.AssessmentAttemptRecord
import com.example.model.AssessmentKind
import com.example.model.AssessmentRecord
import com.example.model.AuthRoleCheckState
import com.example.model.AuthRoleDestination
import com.example.model.BookRef
import com.example.model.CloudDraft
import com.example.model.ConceptMasterySummary
import com.example.model.DashboardLessonFilter
import com.example.model.DashboardSummary
import com.example.model.DirectWorkspaceInspection
import com.example.model.DraftRecord
import com.example.model.DraftStatus
import com.example.model.GenerationRunRecord
import com.example.model.GeneratedResult
import com.example.model.ImportedWorkspace
import com.example.model.InteractiveActivityModel
import com.example.model.InteractivePackageRecord
import com.example.model.LearnerProfile
import com.example.model.LearningProgressReport
import com.example.model.LessonProgress
import com.example.model.LessonQuizCompletionResult
import com.example.model.LessonRef
import com.example.model.PdfBookInfo
import com.example.model.PromptBlueprintSpec
import com.example.model.PromptTemplateRecord
import com.example.model.ProviderConfig
import com.example.model.ProviderType
import com.example.model.ProviderApiKeyNames
import com.example.model.QuestionAttemptRecord
import com.example.model.QuestionDifficulty
import com.example.model.QuestionItem
import com.example.model.QuestionMasteryStats
import com.example.model.QuestionType
import com.example.model.QuestionSourceType
import com.example.model.StagedWorkspacePreview
import com.example.model.StudentDashboardState
import com.example.model.SyncUiState
import com.example.model.TaskType
import com.example.model.TeacherNoteRecord
import com.example.model.UnitCompletionStatus
import com.example.model.UserRole
import com.example.model.UserRoleResolution
import com.example.model.WorkspaceSummary
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

private fun MainUiState.clearActiveDraftContext(): MainUiState = copy(
    generatedResult = "",
    generatedDisplayResult = "",
    activeDraftId = "",
    activeDraftProvider = "تحرير يدوي",
    activeDraftModel = "local",
    activeDraftTemplateId = "",
    activeDraftTemplateVersion = 1,
    activeDraftResponseSchemaHash = "",
    activeDraftPromptUsed = "",
    activeDraftResponseSchemaJson = "",
    activeDraftRequestFingerprint = "",
    activeDraftContentHash = "",
    activeDraftSourcePdfHash = "",
    generatedQuestionExpectedCount = null,
    generatedQuestionExpectedTypeIds = emptyList(),
    generatedQuestionExpectedDifficultyId = ""
)

class MainViewModel(
    private val repository: EduMiniRepository,
    private val firestoreSync: FirestoreSyncRepository,
    val currentUserId: String,
    val currentUserEmail: String? = null,
    val currentUserDisplayName: String? = null,
    private val isCloudAuthenticated: Boolean = false,
    private val analyticsTracker: AnalyticsTracker? = null
) : ViewModel() {

    private var generationJob: Job? = null

    private val _uiState = MutableStateFlow(MainUiState(isCloudAuthenticated = isCloudAuthenticated))
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _studentDashboardState = MutableStateFlow(StudentDashboardState())
    val studentDashboardState: StateFlow<StudentDashboardState> = _studentDashboardState.asStateFlow()

    val cloudDraftsState: StateFlow<SyncUiState<List<CloudDraft>>> = if (!isCloudAuthenticated) {
        flowOf<SyncUiState<List<CloudDraft>>>(SyncUiState.Success(emptyList()))
    } else {
        firestoreSync
            .observeDrafts(currentUserId)
            .map<List<CloudDraft>, SyncUiState<List<CloudDraft>>> { SyncUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing cloud drafts", rootError)
                emit(SyncUiState.Error(rootError.message ?: "تعذر مزامنة المسودات السحابية"))
            }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = if (isCloudAuthenticated) SyncUiState.Loading else SyncUiState.Success(emptyList())
    )

    val cloudProgressState: StateFlow<SyncUiState<List<LessonProgress>>> = if (!isCloudAuthenticated) {
        flowOf<SyncUiState<List<LessonProgress>>>(SyncUiState.Success(emptyList()))
    } else {
        firestoreSync
            .observeProgress(currentUserId)
            .map<List<LessonProgress>, SyncUiState<List<LessonProgress>>> { SyncUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing cloud progress", rootError)
                emit(SyncUiState.Error(rootError.message ?: "تعذر مزامنة تقدم الدروس السحابي"))
            }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = if (isCloudAuthenticated) SyncUiState.Loading else SyncUiState.Success(emptyList())
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val lessonDrafts: StateFlow<List<DraftRecord>> = _uiState
        .map { (it.workspace?.workspaceId.orEmpty()) to it.selectedLesson }
        .distinctUntilChanged()
        .flatMapLatest { (wsId, lesson) ->
            if (lesson == null) flowOf(emptyList()) else repository.observeDraftsForLesson(wsId, lesson)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val lessonPackages: StateFlow<List<InteractivePackageRecord>> = _uiState
        .map { (it.workspace?.workspaceId.orEmpty()) to it.selectedLesson }
        .distinctUntilChanged()
        .flatMapLatest { (wsId, lesson) ->
            if (lesson == null) flowOf(emptyList()) else repository.observePackagesForLesson(wsId, lesson)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val dashboardSummary: StateFlow<DashboardSummary> = _uiState
        .map { it.workspace to it.activeLearner.userId }
        .distinctUntilChanged()
        .flatMapLatest { (ws, userId) -> repository.observeDashboardSummary(ws, userId) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = DashboardSummary()
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val workspaceQuestions: StateFlow<List<QuestionItem>> = _uiState
        .map { it.workspace?.workspaceId.orEmpty() }
        .distinctUntilChanged()
        .flatMapLatest { wsId -> repository.observeQuestionsForWorkspace(wsId) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val workspaceDrafts: StateFlow<List<DraftRecord>> = _uiState
        .map { (it.workspace?.workspaceId.orEmpty()) to (it.workspace?.rootPath.orEmpty()) }
        .distinctUntilChanged()
        .flatMapLatest { (wsId, rootPath) ->
            repository.observeDraftsForWorkspace(wsId, rootPath)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val workspacePackages: StateFlow<List<InteractivePackageRecord>> = _uiState
        .map { it.workspace?.workspaceId.orEmpty() }
        .distinctUntilChanged()
        .flatMapLatest { wsId -> repository.observePackagesForWorkspace(wsId) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val workspaceLessonTexts: StateFlow<List<com.example.model.LessonTextRecord>> = _uiState
        .map { (it.workspace?.workspaceId.orEmpty()) to (it.workspace?.rootPath.orEmpty()) }
        .distinctUntilChanged()
        .flatMapLatest { (wsId, rootPath) ->
            repository.observeLessonTextsForWorkspace(wsId, rootPath)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val lessonContentReadiness: StateFlow<Map<Triple<String, String, String>, com.example.model.LessonContentReadiness>> =
        combine(
            _uiState.map { it.workspace }.distinctUntilChanged(),
            workspaceDrafts,
            workspaceQuestions,
            workspacePackages,
            workspaceLessonTexts
        ) { ws, drafts, questions, packages, lessonTexts ->
            if (ws == null) emptyMap()
            else com.example.domain.progress.BookContentProgressCalculator.computeLessonReadinessMap(
                workspace = ws,
                drafts = drafts,
                questions = questions,
                packages = packages,
                lessonTexts = lessonTexts
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyMap()
        )

    val bookContentProgress: StateFlow<List<com.example.model.BookContentProgressSummary>> =
        combine(
            _uiState.map { it.workspace }.distinctUntilChanged(),
            workspaceDrafts,
            workspaceQuestions,
            workspacePackages,
            workspaceLessonTexts
        ) { ws, drafts, questions, packages, lessonTexts ->
            if (ws == null) emptyList()
            else com.example.domain.progress.BookContentProgressCalculator.computeBookSummaries(
                workspace = ws,
                drafts = drafts,
                questions = questions,
                packages = packages,
                lessonTexts = lessonTexts
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val workspaceAssessments: StateFlow<List<AssessmentRecord>> = _uiState
        .map { it.workspace?.workspaceId.orEmpty() }
        .distinctUntilChanged()
        .flatMapLatest { wsId -> repository.observeAssessmentsForWorkspace(wsId) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val workspaceAttempts: StateFlow<List<AssessmentAttemptRecord>> = _uiState
        .map { it.workspace?.workspaceId.orEmpty() to it.activeLearner.userId }
        .distinctUntilChanged()
        .flatMapLatest { (wsId, userId) -> repository.observeAssessmentAttempts(wsId, userId) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val workspaceQuestionAttempts: StateFlow<List<QuestionAttemptRecord>> = _uiState
        .map { it.workspace?.workspaceId.orEmpty() to it.activeLearner.userId }
        .distinctUntilChanged()
        .flatMapLatest { (wsId, userId) -> repository.observeQuestionAttempts(wsId, userId) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val learningProgressReport: StateFlow<LearningProgressReport> =
        combine(workspaceQuestions, workspaceQuestionAttempts, workspaceAttempts) { questions, questionAttempts, assessmentAttempts ->
            LearningProgressAnalytics.calculate(
                questions = questions,
                attempts = questionAttempts,
                assessments = assessmentAttempts
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = LearningProgressReport()
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val workspaceTeacherNotes: StateFlow<List<TeacherNoteRecord>> = _uiState
        .map { it.workspace?.workspaceId.orEmpty() }
        .distinctUntilChanged()
        .flatMapLatest { wsId -> repository.observeTeacherNotesForWorkspace(wsId) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val currentTeacherNote: StateFlow<TeacherNoteRecord?> = _uiState
        .map { (it.workspace?.workspaceId.orEmpty()) to it.selectedLesson }
        .distinctUntilChanged()
        .flatMapLatest { (wsId, lesson) ->
            if (lesson == null) flowOf(null) else repository.observeTeacherNote(wsId, lesson)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val currentLessonText: StateFlow<com.example.model.LessonTextRecord?> = _uiState
        .map { (it.workspace?.workspaceId.orEmpty()) to it.selectedLesson }
        .distinctUntilChanged()
        .flatMapLatest { (wsId, lesson) ->
            if (lesson == null) flowOf(null) else repository.observeLessonText(wsId, lesson)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )


    suspend fun readLessonSourceText(lesson: LessonRef): String? =
        repository.readLessonSourceText(lesson)

    val promptTemplates: StateFlow<List<PromptTemplateRecord>> = repository
        .observePromptTemplates()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = EduMiniRepository.DEFAULT_PROMPT_TEMPLATES
        )

    val questionMasteryStats: StateFlow<Map<String, QuestionMasteryStats>> =
        combine(workspaceQuestions, workspaceQuestionAttempts) { questions, attempts ->
            ConceptMasteryEngine.computeQuestionStats(questions, attempts)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyMap()
        )

    val conceptMasterySummaries: StateFlow<List<ConceptMasterySummary>> =
        combine(workspaceQuestions, workspaceQuestionAttempts, _uiState.map { it.workspace }) { questions, attempts, ws ->
            val bookTitles = ws?.books?.associate { it.bookKey to it.title }.orEmpty()
            ConceptMasteryEngine.computeConceptSummaries(questions, attempts, bookTitles)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val parentProgressSummary: StateFlow<com.example.model.ParentProgressSummary> =
        combine(
            _uiState.map { it.activeLearner }.distinctUntilChanged(),
            dashboardSummary,
            learningProgressReport,
            conceptMasterySummaries,
            combine(workspaceQuestions, workspaceQuestionAttempts, workspaceAttempts) { qs, qAtts, aAtts ->
                Triple(qs, qAtts, aAtts)
            }
        ) { learner, dashSummary, report, concepts, triples ->
            val (qs, qAtts, aAtts) = triples
            com.example.domain.progress.ParentProgressAnalyzer.analyze(
                learner = learner,
                dashboardSummary = dashSummary,
                learningReport = report,
                conceptSummaries = concepts,
                questions = qs,
                questionAttempts = qAtts,
                assessmentAttempts = aAtts
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = com.example.model.ParentProgressSummary()
        )

    private val profileJson = Json { ignoreUnknownKeys = true }

    init {
        loadLearnerProfiles()
        viewModelScope.launch {
            if (isCloudAuthenticated) {
                _uiState.update { it.copy(aiModelCatalog = emptyList()) }
                val canManageCentralModels = runCatching { firestoreSync.isSystemAdmin() }
                    .getOrDefault(false)
                _uiState.update { it.copy(isSystemAdmin = canManageCentralModels) }
                runCatching {
                    var catalog = firestoreSync.fetchAiModelCatalog()
                    // Seed missing built-in entries for an explicitly authorized
                    // system administrator. Merge by provider + exact model ID so
                    // existing central settings and custom entries are never overwritten.
                    if (canManageCentralModels) {
                        val missingSeeds = AiModelCatalogDefaults.entries.filter { seed ->
                            catalog.none { it.provider == seed.provider && it.modelId == seed.modelId }
                        }
                        missingSeeds.forEach { seed ->
                            firestoreSync.upsertAiModelDefinition(seed)
                        }
                        if (missingSeeds.isNotEmpty()) {
                            catalog = firestoreSync.fetchAiModelCatalog()
                        }
                    }
                    catalog
                }
                    .onSuccess { catalog -> _uiState.update { it.copy(aiModelCatalog = catalog) } }
                    .onFailure { error ->
                        _uiState.update {
                            it.copy(
                                aiModelCatalog = emptyList(),
                                alert = AlertMessage(
                                    "تعذر تحميل قائمة النماذج المركزية",
                                    error.message ?: "تحقق من الاتصال أو صلاحية قراءة الكتالوج."
                                )
                            )
                        }
                    }
                runCatching {
                    firestoreSync.observeAiModelCatalog().collect { catalog ->
                        _uiState.update { it.copy(aiModelCatalog = catalog) }
                    }
                }.onFailure { error ->
                    _uiState.update {
                        it.copy(
                            aiModelCatalog = emptyList(),
                            alert = AlertMessage(
                                "توقف تحديث قائمة النماذج",
                                error.message ?: "تعذر متابعة مزامنة النماذج المركزية."
                            )
                        )
                    }
                }
            } else {
                // Demo / local mode: load the locally persisted catalog (with built-in Gemini default seeds)
                // so default models, custom additions, model testing, and generation work offline.
                runCatching { repository.loadAiModelCatalog() }
                    .onSuccess { localCatalog ->
                        _uiState.update { it.copy(aiModelCatalog = localCatalog) }
                    }
                    .onFailure { error ->
                        _uiState.update {
                            it.copy(
                                aiModelCatalog = emptyList(),
                                alert = AlertMessage(
                                    "تعذر تحميل كتالوج النماذج المحلي",
                                    error.message ?: "تعذر قراءة قائمة النماذج المحفوظة."
                                )
                            )
                        }
                    }
            }
        }
        viewModelScope.launch {
            runCatching { repository.ensureDefaultPromptTemplates() }
            runCatching { repository.loadProviders() }
                .onSuccess { loaded ->
                    _uiState.update { it.copy(providers = loaded) }
                }
            runCatching { repository.loadSelectedProviderType() }
                .onSuccess { selected ->
                    _uiState.update { it.copy(selectedProvider = selected) }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            alert = AlertMessage(
                                title = "تعذر تحميل إعدادات مزودي AI",
                                message = error.message ?: "تعذر فك تشفير الإعدادات المحفوظة. لم يتم حذفها."
                            )
                        )
                    }
                }
        }
        viewModelScope.launch {
            repository.allWorkspaces.collect { list ->
                _uiState.update { it.copy(workspaces = list) }
            }
        }
        viewModelScope.launch {
            repository.recentRuns.collect { runs ->
                _uiState.update { it.copy(recentRuns = runs) }
            }
        }
        @OptIn(ExperimentalCoroutinesApi::class)
        viewModelScope.launch {
            _uiState
                .map { state ->
                    resolveEffectiveWorkspaceId(
                        userRole = state.userRole,
                        activeLearner = state.activeLearner,
                        workspaces = state.workspaces,
                        adminSelectedWorkspaceId = state.selectedWorkspaceId
                    )
                }
                .distinctUntilChanged()
                .flatMapLatest { wsId ->
                    if (wsId == BLOCKED_UNASSIGNED_WORKSPACE_ID) {
                        flowOf(null)
                    } else {
                        repository.observeWorkspace(wsId)
                    }
                }
                .collect { ws ->
                    val diskBytes = repository.computeWorkspaceDiskBytes(ws?.rootPath.orEmpty())
                    _uiState.update { state ->
                        val currentSelectedBook = state.selectedBookKey
                        val validSelectedBook = when {
                            ws == null -> ""
                            ws.books.any { it.bookKey == currentSelectedBook } -> currentSelectedBook
                            else -> ws.books.firstOrNull()?.bookKey.orEmpty()
                        }
                        val validSelectedLesson = state.selectedLesson?.takeIf { sel ->
                            ws != null && ws.lessons.any {
                                it.bookKey == sel.bookKey &&
                                    it.unitKey == sel.unitKey &&
                                    it.lessonKey == sel.lessonKey
                            }
                        }
                        state.copy(
                            workspace = ws,
                            activeWorkspaceDiskBytes = diskBytes,
                            selectedBookKey = validSelectedBook,
                            selectedLesson = validSelectedLesson
                        )
                    }
                }
        }
    }

    fun resolveSignedInUserRole(force: Boolean = false) {
        if (!isCloudAuthenticated) return
        val currentCheck = _uiState.value.authRoleCheckState
        if (!force && (currentCheck is AuthRoleCheckState.Checking || currentCheck is AuthRoleCheckState.Resolved)) {
            return
        }
        _uiState.update { it.copy(authRoleCheckState = AuthRoleCheckState.Checking) }
        viewModelScope.launch {
            firestoreSync.resolveUserRole(currentUserId, currentUserDisplayName)
                .onSuccess { resolution ->
                    applyResolvedUserRole(resolution)
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            authRoleCheckState = AuthRoleCheckState.Error(
                                error.localizedMessage ?: "تعذر التحقق من صلاحية الحساب في Firestore"
                            )
                        )
                    }
                }
        }
    }

    internal fun applyResolvedUserRole(resolution: UserRoleResolution) {
        val nextRole = when (resolution.destination) {
            AuthRoleDestination.ADMIN_DASHBOARD -> UserRole.ADMIN
            AuthRoleDestination.PARENT_DASHBOARD -> UserRole.PARENT
            AuthRoleDestination.STUDENT_VIEW -> UserRole.LEARNER
        }
        val targetPage = when (resolution.destination) {
            AuthRoleDestination.ADMIN_DASHBOARD -> AppPage.ADMIN_DASHBOARD
            AuthRoleDestination.PARENT_DASHBOARD -> AppPage.PARENT_DASHBOARD
            AuthRoleDestination.STUDENT_VIEW -> AppPage.DASHBOARD
        }
        if (nextRole == UserRole.LEARNER) {
            syncAuthenticatedLearnerProfile(
                displayName = resolution.displayName ?: currentUserDisplayName ?: "الطالب",
                enrolledGradeKey = resolution.enrolledGradeKey
            )
        }
        _studentDashboardState.value = StudentDashboardState()
        _uiState.update { state ->
            state.copy(
                userRole = nextRole,
                authenticatedUserRole = nextRole,
                authRoleCheckState = AuthRoleCheckState.Resolved(resolution),
                page = targetPage,
                studentStudyLesson = null,
                lastLessonQuizResult = null,
                globalSearchOpen = false,
                promptSourcesOpen = false,
                toastMessage = when (nextRole) {
                    UserRole.ADMIN -> "تم التحقق من الحساب: لوحة المدير"
                    UserRole.PARENT -> "تم التحقق من الحساب: لوحة ولي الأمر"
                    else -> "تم التحقق من الحساب: واجهة الطالب"
                }
            )
        }
    }

    private fun syncAuthenticatedLearnerProfile(
        displayName: String,
        enrolledGradeKey: String?
    ) {
        val cleanName = displayName.trim().ifBlank { "الطالب" }
        val cleanGrade = enrolledGradeKey?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
        val existing = _uiState.value.availableLearners
        val existingMatch = existing.firstOrNull { it.userId == currentUserId }
        val targetProfile = if (existingMatch != null) {
            existingMatch.copy(
                displayName = cleanName,
                enrolledGradeKey = cleanGrade ?: existingMatch.enrolledGradeKey
            )
        } else {
            LearnerProfile(
                userId = currentUserId,
                displayName = cleanName,
                enrolledGradeKey = cleanGrade
            )
        }
        val updatedList = if (existingMatch != null) {
            existing.map { if (it.userId == currentUserId) targetProfile else it }
        } else {
            existing + targetProfile
        }
        saveLearnerProfiles(updatedList, targetProfile.userId)
        _uiState.update {
            it.copy(
                availableLearners = updatedList,
                activeLearner = targetProfile
            )
        }
    }

    fun selectRole(role: UserRole) {
        val authRole = _uiState.value.authenticatedUserRole
        if (authRole == UserRole.LEARNER && role != UserRole.LEARNER) {
            _uiState.update {
                it.copy(toastMessage = "حسابك مسجّل كطالب ولا يملك صلاحية الدخول بهذا الدور.")
            }
            return
        }
        if (authRole == UserRole.PARENT && role == UserRole.ADMIN) {
            _uiState.update {
                it.copy(toastMessage = "حساب ولي الأمر لا يملك صلاحية الدخول كمدير.")
            }
            return
        }
        _studentDashboardState.value = StudentDashboardState()
        _uiState.update { state ->
            val targetPage = when (role) {
                UserRole.LEARNER -> AppPage.DASHBOARD
                UserRole.PARENT -> AppPage.PARENT_DASHBOARD
                UserRole.ADMIN -> AppPage.ADMIN_DASHBOARD
                UserRole.ENTRY -> state.page
            }
            state.copy(
                userRole = role,
                page = targetPage,
                studentStudyLesson = null,
                lastLessonQuizResult = null,
                globalSearchOpen = false,
                promptSourcesOpen = false
            )
        }
    }

    fun switchToRoleEntry() {
        val authRole = _uiState.value.authenticatedUserRole
        if (authRole == UserRole.LEARNER || authRole == UserRole.PARENT) {
            _uiState.update {
                it.copy(toastMessage = "استخدم تسجيل الخروج للتبديل إلى حساب آخر.")
            }
            return
        }
        _uiState.update {
            it.copy(
                userRole = UserRole.ENTRY,
                studentStudyLesson = null,
                globalSearchOpen = false,
                promptSourcesOpen = false,
                reinforcementQuestions = emptyList(),
                reinforcementConceptTitle = null
            )
        }
    }

    fun selectLearnerProfile(userId: String) {
        val current = _uiState.value.availableLearners
        val match = current.firstOrNull { it.userId == userId } ?: return
        repository.writeLearnerPrefs(LEARNER_PREFS_NAME, mapOf(KEY_ACTIVE_LEARNER_ID to match.userId))
        _studentDashboardState.value = StudentDashboardState()
        _uiState.update {
            it.copy(
                activeLearner = match,
                toastMessage = "تم التبديل إلى ملف المتعلّم: ${match.displayName}"
            )
        }
    }

    fun addLearnerProfile(displayName: String, enrolledGradeKey: String? = null) {
        val cleanName = displayName.trim()
        if (cleanName.isBlank()) return
        val cleanGrade = enrolledGradeKey?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
        val existing = _uiState.value.availableLearners
        val duplicate = existing.firstOrNull { it.displayName.equals(cleanName, ignoreCase = true) }
        if (duplicate != null) {
            if (cleanGrade != null && !duplicate.enrolledGradeKey.equals(cleanGrade, ignoreCase = true)) {
                updateLearnerGrade(duplicate.userId, cleanGrade)
            }
            selectLearnerProfile(duplicate.userId)
            return
        }
        val newProfile = LearnerProfile(
            userId = "learner_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}",
            displayName = cleanName,
            enrolledGradeKey = cleanGrade
        )
        val updatedList = existing + newProfile
        saveLearnerProfiles(updatedList, newProfile.userId)
        _studentDashboardState.value = StudentDashboardState()
        _uiState.update {
            it.copy(
                availableLearners = updatedList,
                activeLearner = newProfile,
                toastMessage = if (cleanGrade != null) {
                    "تم إنشاء ملف المتعلّم «${newProfile.displayName}» وتعيينه للصف $cleanGrade"
                } else {
                    "تم إنشاء وتفعيل ملف المتعلّم «${newProfile.displayName}»"
                }
            )
        }
    }

    fun updateLearnerGrade(userId: String, enrolledGradeKey: String?) {
        val cleanGrade = enrolledGradeKey?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
        val existing = _uiState.value.availableLearners
        var updatedProfile: LearnerProfile? = null
        val updatedList = existing.map { profile ->
            if (profile.userId == userId) {
                profile.copy(enrolledGradeKey = cleanGrade).also { updatedProfile = it }
            } else {
                profile
            }
        }
        val target = updatedProfile ?: return
        val currentActive = _uiState.value.activeLearner
        val nextActive = if (currentActive.userId == userId) target else currentActive
        saveLearnerProfiles(updatedList, nextActive.userId)
        _studentDashboardState.value = StudentDashboardState()
        _uiState.update {
            it.copy(
                availableLearners = updatedList,
                activeLearner = nextActive,
                toastMessage = if (cleanGrade != null) {
                    "تم تسجيل الطالب «${target.displayName}» في الصف $cleanGrade"
                } else {
                    "تم إلغاء تحديد الصف للطالب «${target.displayName}»"
                }
            )
        }
    }

    fun deleteLearnerProfile(userId: String) {
        if (userId == LearnerProfile.DEFAULT_USER_ID) return
        val existing = _uiState.value.availableLearners
        val updatedList = existing.filterNot { it.userId == userId }
        if (updatedList.size == existing.size) return
        val nextActive = if (_uiState.value.activeLearner.userId == userId) {
            updatedList.firstOrNull() ?: LearnerProfile.DEFAULT
        } else {
            _uiState.value.activeLearner
        }
        saveLearnerProfiles(updatedList, nextActive.userId)
        _studentDashboardState.value = StudentDashboardState()
        _uiState.update {
            it.copy(
                availableLearners = updatedList,
                activeLearner = nextActive,
                toastMessage = "تم حذف ملف المتعلّم"
            )
        }
    }

    private fun loadLearnerProfiles() {
        val raw = repository.readLearnerPref(LEARNER_PREFS_NAME, KEY_LEARNER_PROFILES_JSON)
        val parsed = if (!raw.isNullOrBlank()) {
            runCatching { profileJson.decodeFromString<List<LearnerProfile>>(raw) }
                .getOrDefault(emptyList())
        } else emptyList()
        val list = parsed
            .distinctBy { it.userId }
            .ifEmpty { listOf(LearnerProfile.DEFAULT) }
            .let { items ->
                if (items.any { it.userId == LearnerProfile.DEFAULT_USER_ID }) items
                else listOf(LearnerProfile.DEFAULT) + items
            }
        val savedActiveId = repository.readLearnerPref(LEARNER_PREFS_NAME, KEY_ACTIVE_LEARNER_ID)
            ?: LearnerProfile.DEFAULT_USER_ID
        val active = list.firstOrNull { it.userId == savedActiveId } ?: list.first()
        _uiState.update {
            it.copy(availableLearners = list, activeLearner = active)
        }
    }

    private fun saveLearnerProfiles(profiles: List<LearnerProfile>, activeId: String) {
        runCatching {
            repository.writeLearnerPrefs(
                LEARNER_PREFS_NAME,
                mapOf(
                    KEY_LEARNER_PROFILES_JSON to profileJson.encodeToString(profiles),
                    KEY_ACTIVE_LEARNER_ID to activeId
                )
            )
        }
    }

    fun navigateTo(page: AppPage) {
        _uiState.update { state ->
            val allowed = when (state.userRole) {
                UserRole.LEARNER -> if (page == AppPage.DASHBOARD || page == AppPage.LEARNER_MASTERY) page else AppPage.DASHBOARD
                UserRole.PARENT -> AppPage.PARENT_DASHBOARD
                UserRole.ADMIN -> if (
                    page == AppPage.ADMIN_DASHBOARD ||
                    page == AppPage.LIBRARY ||
                    page == AppPage.STUDIO ||
                    page == AppPage.QUIZ_BANK ||
                    page == AppPage.SETTINGS
                ) page else AppPage.ADMIN_DASHBOARD
                UserRole.ENTRY -> page
            }
            state.copy(page = allowed)
        }
    }

    fun createManualClassroom(gradeKey: String, title: String) {
        val cleanGrade = gradeKey.trim().uppercase()
        if (cleanGrade.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                val created = repository.createClassroom(cleanGrade, title)
                _uiState.update { state ->
                    state.copy(
                        selectedWorkspaceId = created.workspaceId,
                        selectedBookKey = "",
                        selectedLesson = null,
                        toastMessage = "تمت إضافة الصف «${created.title}» (${created.gradeKey})"
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        alert = AlertMessage(
                            "تعذر إضافة الصف",
                            e.message ?: "حدث خطأ أثناء إنشاء الصف الدراسي"
                        )
                    )
                }
            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    fun inspectDirectFolderUri(treeUri: Uri) {
        val workspaceId = _uiState.value.workspace?.workspaceId
            ?: _uiState.value.selectedWorkspaceId
        if (workspaceId.isNullOrBlank()) {
            _uiState.update {
                it.copy(alert = AlertMessage(
                    "استعادة بيانات المنهج أولاً",
                    "اربط مجلد الصور بعد استعادة نسخة قاعدة Room التي تحتوي الكتب والوحدات والدروس."
                ))
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    workspaceOperation = WorkspaceOperationProgress("ربط صور مساحة العمل", "مطابقة صور الصفحات مع Room", 5)
                )
            }
            try {
                val bound = repository.bindWorkspacePageImageFolder(treeUri, workspaceId)
                _studentDashboardState.value = StudentDashboardState()
                _uiState.update { state ->
                    state.copy(
                        workspace = bound,
                        selectedWorkspaceId = bound.workspaceId,
                        selectedBookKey = state.selectedBookKey.takeIf { key -> bound.books.any { it.bookKey == key } }
                            ?: bound.books.firstOrNull()?.bookKey.orEmpty(),
                        selectedLesson = null,
                        directInspection = null,
                        alert = AlertMessage(
                            "تم ربط مجلد صور الصفحات",
                            "تم التحقق من صور الدروس وربطها بـ${bound.books.size} كتاباً و${bound.lessons.size} درساً وفق بيانات Room."
                        )
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(alert = AlertMessage("تعذر ربط مجلد الصور", e.message ?: "تعذر التحقق من صور صفحات الكتب."))
                }
            } finally {
                _uiState.update { it.copy(isBusy = false, workspaceOperation = null) }
            }
        }
    }

    fun confirmDirectGradeBinding(gradeKey: String) {
        confirmDirectGradesBinding(listOf(gradeKey))
    }

    fun confirmDirectGradesBinding(gradeKeys: List<String>) {
        val inspection = _uiState.value.directInspection ?: return
        val targets = gradeKeys.map { it.trim().uppercase() }.filter { it.isNotBlank() }.distinct()
        if (targets.isEmpty()) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    workspaceOperation = WorkspaceOperationProgress("ربط الصفوف والمواد", "بدء ربط الصفوف المحددة", 3)
                )
            }
            try {
                val boundList = repository.bindDirectWorkspaces(
                    rootUriOrPath = inspection.rootUriOrPath,
                    gradeKeys = targets,
                    onProgress = { stage, percent ->
                        _uiState.update {
                            it.copy(workspaceOperation = WorkspaceOperationProgress("ربط الصفوف والمواد", stage, percent))
                        }
                    },
                    // The user has just reviewed the inspection dialog and explicitly confirmed binding.
                    allowReviewImport = true
                )
                val primary = boundList.first()
                _studentDashboardState.value = StudentDashboardState()
                _uiState.update { state ->
                    val nextPage = when (state.userRole) {
                        UserRole.LEARNER -> AppPage.DASHBOARD
                        UserRole.PARENT -> AppPage.PARENT_DASHBOARD
                        UserRole.ADMIN -> if (state.page == AppPage.ADMIN_DASHBOARD) AppPage.ADMIN_DASHBOARD else AppPage.LIBRARY
                        UserRole.ENTRY -> state.page
                    }
                    val totalBooks = boundList.sumOf { it.books.size }
                    val totalLessons = boundList.sumOf { it.lessons.size }
                    val gradesSummary = boundList.joinToString("، ") { "${it.gradeKey} (${it.books.size} كتاب)" }
                    val warningPreview = boundList.flatMap { it.warnings }.distinct().take(3)
                    val summaryMessage = buildString {
                        append("تم ربط ${boundList.size} صف دراسي بنجاح ($gradesSummary) • $totalBooks كتاب • $totalLessons درس. ملفات PDF بقيت في موقعها الأصلي بدون نسخ.")
                        if (warningPreview.isNotEmpty()) {
                            append("\n\nتنبيهات:\n")
                            append(warningPreview.joinToString("\n"))
                        }
                    }
                    state.copy(
                        directInspection = null,
                        selectedWorkspaceId = primary.workspaceId,
                        selectedBookKey = primary.books.firstOrNull()?.bookKey.orEmpty(),
                        selectedLesson = null,
                        page = nextPage,
                        alert = AlertMessage(
                            title = if (boundList.size == 1) "تمت مزامنة الصف ${primary.gradeKey}" else "تمت مزامنة ${boundList.size} صفوف دراسية",
                            message = summaryMessage
                        )
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        directInspection = null,
                        alert = AlertMessage("تعذر ربط الصف", e.message ?: "حدث خطأ غير متوقع")
                    )
                }
            } finally {
                _uiState.update { it.copy(isBusy = false, workspaceOperation = null) }
            }
        }
    }

    fun refreshDirectWorkspaceCatalog() {
        val workspaceId = _uiState.value.workspace?.workspaceId ?: return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    workspaceOperation = WorkspaceOperationProgress("التحقق من صور الصفحات", "مطابقة نطاقات الدروس مع الصور", 5)
                )
            }
            try {
                val count = repository.validateWorkspacePageImages(workspaceId)
                val refreshed = repository.getWorkspaceSnapshot(workspaceId)
                _uiState.update { state ->
                    state.copy(
                        workspace = refreshed,
                        selectedWorkspaceId = refreshed?.workspaceId ?: workspaceId,
                        alert = AlertMessage(
                            "اكتمل فحص صور الصفحات",
                            "تم التحقق من $count صورة مطلوبة وفق نطاقات الصفحات المسجلة في Room."
                        )
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(alert = AlertMessage("فشل فحص صور الصفحات", e.message ?: "تعذر مطابقة صور الصفحات مع Room."))
                }
            } finally {
                _uiState.update { it.copy(isBusy = false, workspaceOperation = null) }
            }
        }
    }

    fun importWorkspacePageImagesZip(uri: Uri) {
        val workspaceId = _uiState.value.workspace?.workspaceId
            ?: _uiState.value.selectedWorkspaceId
        if (workspaceId.isNullOrBlank()) {
            _uiState.update {
                it.copy(alert = AlertMessage(
                    "استعادة صور الصفحات",
                    "استعد ملف النسخة الاحتياطية لقاعدة Room أولاً، ثم استورد أرشيف صور الصفحات."
                ))
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                val importedCount = repository.importWorkspacePageImagesZip(uri, workspaceId)
                val refreshed = repository.getWorkspaceSnapshot(workspaceId)
                val diskBytes = refreshed?.let { repository.computeWorkspaceDiskBytes(it.rootPath) } ?: 0L
                _uiState.update {
                    it.copy(
                        workspace = refreshed,
                        selectedWorkspaceId = refreshed?.workspaceId ?: workspaceId,
                        activeWorkspaceDiskBytes = diskBytes,
                        alert = AlertMessage(
                            "تم استيراد صور الصفحات",
                            "تم استيراد $importedCount صورة وربطها ببيانات الكتب والدروس المحفوظة في Room."
                        )
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(alert = AlertMessage("تعذر استيراد صور الصفحات", e.message ?: "أرشيف الصور غير صالح"))
                }
            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    fun inspectWorkspaceZip(uri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    workspaceOperation = WorkspaceOperationProgress("فحص حزمة المحتوى", "فتح ملف ZIP وتجهيز الفحص", 3)
                )
            }
            try {
                val staged = repository.inspectWorkspaceZip(uri) { stage, percent ->
                    _uiState.update {
                        it.copy(workspaceOperation = WorkspaceOperationProgress("فحص حزمة المحتوى", stage, percent))
                    }
                }
                if (staged.grades.isEmpty()) {
                    repository.discardStagedPreview(staged)
                    _uiState.update {
                        it.copy(
                            alert = AlertMessage(
                                "حزمة غير مكتملة",
                                "لم يتم العثور على فهارس صفوف وكتب (index.json) صالحة داخل ملف ZIP."
                            )
                        )
                    }
                } else {
                    _uiState.update { it.copy(stagedPreview = staged) }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(alert = AlertMessage("خطأ في ZIP", e.message ?: "تعذر فحص ملف ZIP"))
                }
            } finally {
                _uiState.update { it.copy(isBusy = false, workspaceOperation = null) }
            }
        }
    }

    fun confirmStagedImport(selectedGrades: List<String>, allowReviewImport: Boolean = false) {
        val preview = _uiState.value.stagedPreview ?: return
        if (selectedGrades.isEmpty()) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    workspaceOperation = WorkspaceOperationProgress("استيراد الصفوف والمواد", "بدء تجهيز الصفوف المحددة", 2)
                )
            }
            try {
                val committed = repository.commitStagedWorkspaces(
                    preview = preview,
                    selectedGrades = selectedGrades,
                    allowReviewImport = allowReviewImport
                ) { stage, percent ->
                    _uiState.update {
                        it.copy(workspaceOperation = WorkspaceOperationProgress("استيراد الصفوف والمواد", stage, percent))
                    }
                }
                val primary = committed.lastOrNull()
                if (primary != null) {
                    val diskBytes = repository.computeWorkspaceDiskBytes(primary.rootPath)
                    val warningsCount = committed.sumOf { it.warnings.size }
                    val warningNote = if (warningsCount > 0) " (مع $warningsCount تنبيه)" else ""
                    _uiState.update {
                        it.copy(
                            stagedPreview = null,
                            selectedWorkspaceId = primary.workspaceId,
                            workspace = primary,
                            activeWorkspaceDiskBytes = diskBytes,
                            selectedBookKey = primary.books.firstOrNull()?.bookKey.orEmpty(),
                            selectedLesson = null,
                            alert = AlertMessage(
                                "تم استيراد ${committed.size} صف",
                                "نشط الآن: ${primary.gradeKey} • ${primary.books.size} كتاب • ${primary.lessons.size} درس$warningNote"
                            )
                        )
                    }
                } else {
                    _uiState.update { it.copy(stagedPreview = null) }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        stagedPreview = null,
                        alert = AlertMessage("خطأ في الاستيراد", e.message ?: "تعذر اعتماد الحزمة")
                    )
                }
            } finally {
                _uiState.update { it.copy(isBusy = false, workspaceOperation = null) }
            }
        }
    }

    fun dismissStagedPreview() {
        val preview = _uiState.value.stagedPreview
        _uiState.update { it.copy(stagedPreview = null) }
        if (preview != null) {
            repository.discardStagedPreview(preview)
        }
    }

    fun deleteWorkspace(workspaceId: String, rootPath: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                repository.deleteWorkspace(workspaceId, rootPath)
                _uiState.update { state ->
                    val deletingActive = state.workspace?.workspaceId == workspaceId || state.selectedWorkspaceId == workspaceId
                    state.copy(
                        selectedWorkspaceId = if (deletingActive) null else state.selectedWorkspaceId,
                        workspace = if (deletingActive) null else state.workspace,
                        activeWorkspaceDiskBytes = if (deletingActive) 0L else state.activeWorkspaceDiskBytes,
                        selectedBookKey = if (deletingActive) "" else state.selectedBookKey,
                        selectedLesson = if (deletingActive) null else state.selectedLesson,
                        alert = AlertMessage("تم الحذف", "تم حذف مساحة العمل وملفاتها المحلية من الجهاز.")
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(alert = AlertMessage("تعذر الحذف", e.message ?: "حدث خطأ أثناء حذف مساحة العمل"))
                }
            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    fun deleteBookFromWorkspace(book: BookRef) {
        val workspace = _uiState.value.workspace ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                repository.deleteBookFromWorkspace(
                    workspaceId = workspace.workspaceId,
                    bookKey = book.bookKey,
                    bookRelativePath = book.relativePath,
                    rootPath = workspace.rootPath
                )
                val updatedDiskBytes = repository.computeWorkspaceDiskBytes(workspace.rootPath)
                _uiState.update { state ->
                    val deletingSelectedBook = state.selectedBookKey == book.bookKey
                    val deletingSelectedLesson = state.selectedLesson?.bookKey == book.bookKey
                    state.copy(
                        activeWorkspaceDiskBytes = updatedDiskBytes,
                        selectedBookKey = if (deletingSelectedBook) "" else state.selectedBookKey,
                        selectedLesson = if (deletingSelectedLesson) null else state.selectedLesson,
                        toastMessage = "تمت إزالة كتاب «${book.title}» من المكتبة."
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(alert = AlertMessage("تعذر حذف الكتاب", e.message ?: "حدث خطأ أثناء حذف الكتاب"))
                }
            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    fun importWorkspaceZip(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                val imported = repository.importWorkspaceZip(uri)
                loadLearnerProfiles()
                val diskBytes = repository.computeWorkspaceDiskBytes(imported.rootPath)
                val warningSuffix = if (imported.warnings.isNotEmpty()) {
                    "\n\nتنبيهات:\n• ${imported.warnings.joinToString("\n• ")}"
                } else ""
                _uiState.update {
                    it.copy(
                        selectedWorkspaceId = imported.workspaceId,
                        workspace = imported,
                        activeWorkspaceDiskBytes = diskBytes,
                        selectedBookKey = imported.books.firstOrNull()?.bookKey.orEmpty(),
                        selectedLesson = null,
                        alert = AlertMessage(
                            title = "تم الاستيراد",
                            message = "${imported.gradeKey} • ${imported.books.size} كتاب • ${imported.lessons.size} درس$warningSuffix"
                        )
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        alert = AlertMessage(
                            title = "خطأ في ZIP",
                            message = e.message ?: "تعذر قراءة ملف ZIP"
                        )
                    )
                }
            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    fun setStudioGenerationMode(mode: StudioGenerationMode) {
        _uiState.update { it.copy(studioGenerationMode = mode, bulkGenerationSummary = "") }
    }

    fun setStudioGenerationOperation(operation: StudioGenerationOperation) {
        _uiState.update { it.copy(studioGenerationOperation = operation) }
    }

    fun generateContent() {
        val snapshot = _uiState.value
        if (snapshot.studioGenerationMode == StudioGenerationMode.SINGLE_LESSON) {
            val lesson = snapshot.selectedLesson
            if (lesson == null) {
                _uiState.update { it.copy(alert = AlertMessage("حدد الدرس", "اختر درساً من المكتبة أولاً.")) }
                return
            }
            val hasImageSource = snapshot.attachPdfPages && lesson.pdfPageStart != null && lesson.pdfPageEnd != null && lesson.pdfPageEnd >= lesson.pdfPageStart
            if (snapshot.studioGenerationOperation != StudioGenerationOperation.GENERATE && snapshot.generatedResult.isBlank()) {
                _uiState.update {
                    it.copy(alert = AlertMessage("لا يوجد محتوى سابق", "حمّل مسودة أو ولّد محتوى أولاً قبل التحديث أو المراجعة."))
                }
                return
            }
            if (snapshot.sourceText.trim().isEmpty() && !hasImageSource) {
                _uiState.update {
                    it.copy(alert = AlertMessage("أدخل نص المصدر", "اكتب نص الدرس أو فعّل إرفاق صور صفحات الكتاب."))
                }
                return
            }
        } else {
            val workspace = snapshot.workspace
            if (workspace == null) {
                _uiState.update { it.copy(alert = AlertMessage("لا توجد مساحة عمل", "اربط الكتاب أو المادة أولاً.")) }
                return
            }
            val targetBookKey = snapshot.selectedBookKey.ifBlank { snapshot.selectedLesson?.bookKey.orEmpty() }
            val targetBook = workspace.books.firstOrNull { it.bookKey == targetBookKey }
            val targetLessons = workspace.lessons.filter { lesson ->
                if (targetBook == null) lesson.bookKey == targetBookKey
                else lesson.subjectKey == targetBook.subjectKey && lesson.componentKey == targetBook.componentKey
            }
            if (targetBookKey.isBlank() || targetLessons.isEmpty()) {
                _uiState.update { it.copy(alert = AlertMessage("حدد المادة", "اختر كتاب المادة من المكتبة قبل بدء التوليد الجماعي.")) }
                return
            }
        }
        if (snapshot.studioGenerationMode == StudioGenerationMode.SINGLE_LESSON &&
            snapshot.task == TaskType.LEARNER_REPORT &&
            workspaceQuestionAttempts.value.isEmpty() && workspaceAttempts.value.isEmpty()
        ) {
            _uiState.update {
                it.copy(alert = AlertMessage(
                    "لا توجد بيانات أداء كافية",
                    "تقرير المتعلم يتطلب محاولات تقييم فعلية للمتعلم المحدد. لا يمكن توليد تقرير شخصي من نص الكتاب وحده."
                ))
            }
            return
        }
        val availableModels = snapshot.aiModelCatalog.filter {
            it.provider == snapshot.selectedProvider && it.isEnabled &&
                it.supportsGenerateContent && it.lifecycleStatus != AiModelDefinition.STATUS_DEPRECATED
        }
        if (availableModels.isEmpty()) {
            _uiState.update {
                it.copy(alert = AlertMessage(
                    "لا توجد نماذج متاحة",
                    "لم يضف مدير النظام نموذجاً مفعّلاً لمزود ${snapshot.selectedProvider.displayName}."
                ))
            }
            return
        }
        val availableApiKeys = snapshot.providers.filter {
            it.provider == snapshot.selectedProvider && it.enabled && it.apiKey.isNotBlank()
        }
        if (availableApiKeys.isEmpty()) {
            _uiState.update {
                it.copy(alert = AlertMessage("لا يوجد مفتاح API", "أضف أو فعّل مفتاح API لهذا المزود في الإعدادات."))
            }
            return
        }
        val defaultModel = availableModels.firstOrNull { it.isDefault } ?: availableModels.first()
        _uiState.update {
            it.copy(
                isGenerationModelPickerOpen = true,
                selectedGenerationModelId = availableModels.firstOrNull {
                    it.modelId == snapshot.selectedGenerationModelId
                }?.modelId ?: defaultModel.modelId
            )
        }
    }

    fun selectGenerationModel(modelId: String) {
        _uiState.update { it.copy(selectedGenerationModelId = modelId) }
    }

    fun dismissGenerationModelPicker() {
        _uiState.update { it.copy(isGenerationModelPickerOpen = false) }
    }

    fun confirmGenerationSelection(modelId: String) {
        val snapshot = _uiState.value
        val model = snapshot.aiModelCatalog.firstOrNull {
            it.modelId == modelId && it.provider == snapshot.selectedProvider &&
                it.isEnabled && it.supportsGenerateContent &&
                it.lifecycleStatus != AiModelDefinition.STATUS_DEPRECATED
        }
        val availableApiKey = snapshot.providers
            .filter { it.provider == snapshot.selectedProvider && it.enabled && it.apiKey.isNotBlank() }
            .minWithOrNull(compareBy<ProviderConfig> { it.priority }.thenBy { it.createdAt })
        if (model == null || availableApiKey == null) {
            _uiState.update {
                it.copy(alert = AlertMessage(
                    "اختيار غير صالح",
                    "النموذج أو مفاتيح API المفعّلة لم تعد متاحة. حدّث القائمة ثم أعد المحاولة."
                ))
            }
            return
        }
        _uiState.update {
            it.copy(
                isGenerationModelPickerOpen = false,
                selectedGenerationModelId = modelId
            )
        }
        startGeneration(snapshot, modelId)
    }

    private fun startGeneration(
        snapshot: MainUiState,
        selectedModelId: String
    ) {
        if (snapshot.studioGenerationMode != StudioGenerationMode.SINGLE_LESSON) {
            startBulkGeneration(snapshot, selectedModelId)
            return
        }
        val selectedApiKey = snapshot.providers
            .filter { it.provider == snapshot.selectedProvider && it.enabled && it.apiKey.isNotBlank() }
            .minWithOrNull(compareBy<ProviderConfig> { it.priority }.thenBy { it.createdAt })
        if (selectedApiKey == null) {
            _uiState.update { it.copy(alert = AlertMessage("لا يوجد مفتاح API", "أضف أو فعّل مفتاح API لهذا المزود في الإعدادات.")) }
            return
        }
        val lesson = snapshot.selectedLesson ?: run {
            _uiState.update { it.copy(alert = AlertMessage("حدد الدرس", "اختر درساً من المكتبة أولاً.")) }
            return
        }
        val operation = snapshot.studioGenerationOperation
        val effectiveTask = if (operation == StudioGenerationOperation.REVIEW) TaskType.CONTENT_REVIEW else snapshot.task
        val effectiveExtra = when (operation) {
            StudioGenerationOperation.GENERATE -> snapshot.extraInstructions
            StudioGenerationOperation.UPDATE -> snapshot.extraInstructions + "\n\nالمحتوى السابق المطلوب تحديثه مع الحفاظ على الحقائق الصحيحة:\n" + snapshot.generatedResult
            StudioGenerationOperation.REVIEW -> snapshot.extraInstructions + "\n\nنوع المحتوى قيد المراجعة: " + snapshot.task.labelAr +
                "\n\nالمحتوى الحالي المطلوب تدقيقه دون تعديله:\n" + snapshot.generatedResult
        }
        val learnerEvidence = if (effectiveTask == TaskType.LEARNER_REPORT) buildString {
            val progress = learningProgressReport.value
            append("\n\nبيانات أداء المتعلم المسجلة:")
            append("\nعدد محاولات الأسئلة: ").append(progress.questionAttemptsCount)
            append("\nعدد المفاهيم المرصودة: ").append(progress.conceptsObserved)
            progress.firstTryAccuracyPercent?.let { append("\nدقة المحاولة الأولى: ").append(it).append("%") }
            progress.latestAccuracyPercent?.let { append("\nالدقة الأحدث: ").append(it).append("%") }
            progress.stableConceptsPercent?.let { append("\nنسبة المفاهيم المستقرة: ").append(it).append("%") }
            append("\nعدد محاولات التقييم: ").append(workspaceAttempts.value.size)
            workspaceAttempts.value.forEach { attempt ->
                append("\n- ").append(attempt.assessmentTitle)
                    .append(": ").append(attempt.scorePercent).append("%")
                    .append(if (attempt.passed) " (اجتاز)" else " (لم يجتز)")
                    .append(" • ").append(attempt.completedAt)
            }
            progress.recurringMistakes.forEach { mistake ->
                append("\nخطأ متكرر في ").append(mistake.conceptTag)
                    .append(": ").append(mistake.occurrences).append(" مرات")
                    .append("؛ الإجابة المختارة: ").append(mistake.selectedAnswer)
                    .append("؛ المتوقعة: ").append(mistake.expectedAnswer)
            }
            append("\n\nلا تستنتج نتائج تتجاوز هذه السجلات، واذكر نقص العينة عند الحاجة.")
        } else ""
        val approvedBookQuestions = if (effectiveTask == TaskType.INTERACTIVE_LESSON) {
            workspaceQuestions.value.filter {
                it.bookKey == lesson.bookKey && it.unitKey == lesson.unitKey && it.lessonKey == lesson.lessonKey &&
                    it.reviewed && it.sourceType == QuestionSourceType.BOOK_EXTRACTED
            }
        } else emptyList()
        val allowedBookQuestionIds = approvedBookQuestions.map { it.id }.toSet()
        val interactiveLessonQuestionContext = if (effectiveTask == TaskType.INTERACTIVE_LESSON) buildString {
            append("\n\nأسئلة الكتاب المعتمدة المتاحة للربط المباشر (استخدم المعرفات فقط ولا تنسخ نصوص الأسئلة):")
            if (approvedBookQuestions.isEmpty()) {
                append("\nلا توجد أسئلة كتاب معتمدة لهذا الدرس؛ يجب أن تكون bookQuestionIds مصفوفة فارغة.")
            } else {
                approvedBookQuestions.forEach { question ->
                    append("\n- id=").append(question.id)
                        .append(" | prompt=").append(question.prompt)
                        .append(" | page=").append(question.sourcePages.orEmpty())
                }
                append("\nأعد في bookQuestionIds المعرفات التي تخدم الدرس فقط، دون إنشاء معرفات جديدة.")
            }
        } else ""
        val requestExtra = listOf(effectiveExtra, learnerEvidence, interactiveLessonQuestionContext)
            .filter { it.isNotBlank() }.joinToString("\n\n")
        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, activeDraftId = "", generatedResult = "", generatedDisplayResult = "", generationProgressPercent = 2, generationStage = "بدء تجهيز الطلب") }
            try {
                val out = repository.generateContent(
                    workspaceId = snapshot.workspace?.workspaceId.orEmpty(),
                    lesson = lesson,
                    task = effectiveTask,
                    source = snapshot.sourceText,
                    extra = requestExtra,
                    providers = snapshot.providers,
                    selectedProvider = snapshot.selectedProvider,
                    selectedModelId = selectedModelId,
                    selectedProfileId = selectedApiKey.id,
                    questionCount = snapshot.questionCount,
                    questionTypeIds = snapshot.selectedQuestionTypeIds,
                    questionLanguage = snapshot.questionLanguage,
                    attachPdfPages = snapshot.attachPdfPages,
                    questionStyleHint = snapshot.questionStyle.takeIf { effectiveTask == TaskType.QUESTIONS && it != "متنوعة" }.orEmpty(),
                    difficultyHint = if (effectiveTask == TaskType.QUESTIONS) snapshot.questionDifficulty.id else "",
                    template = promptTemplates.value.firstOrNull { it.id == snapshot.activePromptTemplateId && it.task == effectiveTask }
                        ?: promptTemplates.value.firstOrNull { it.task == effectiveTask },
                    catalogModels = snapshot.aiModelCatalog,
                    onProgress = { percent, stage ->
                        _uiState.update { it.copy(generationProgressPercent = percent, generationStage = stage) }
                    }
                )
                val wsId = snapshot.workspace?.workspaceId.orEmpty()
                val sourceQuestionsParsed = if (effectiveTask == TaskType.SOURCE_QUESTIONS) {
                    runCatching { QuestionBankEngine.parseSourceQuestions(out.text, wsId, lesson) }.getOrNull()
                } else null
                val interactiveLessonParsed = if (effectiveTask == TaskType.INTERACTIVE_LESSON) {
                    InteractiveLessonParser.parseStrictJson(out.text, allowedBookQuestionIds)
                } else null
                // Surface the provider response immediately. Draft persistence and later
                // task/database validation must not hide content that the provider returned.
                _uiState.update {
                    it.copy(
                        task = effectiveTask,
                        generatedResult = out.text,
                        generatedDisplayResult = when (effectiveTask) {
                            TaskType.LESSON_TEXT -> repository.extractLessonTextFromOutput(out.text)
                            TaskType.QUESTIONS -> QuestionBankEngine.formatGeneratedQuestionsForPreview(out.text)
                            TaskType.SOURCE_QUESTIONS -> runCatching { QuestionBankEngine.formatSourceQuestionsForPreview(out.text, wsId, lesson) }.getOrDefault(out.text)
                            TaskType.INTERACTIVE_LESSON -> InteractiveLessonParser.formatForPreview(out.text)
                            else -> out.text
                        },
                        generatedQuestionExpectedCount = if (effectiveTask == TaskType.QUESTIONS) snapshot.questionCount else null,
                        generatedQuestionExpectedTypeIds = if (effectiveTask == TaskType.QUESTIONS) snapshot.selectedQuestionTypeIds else emptyList(),
                        generatedQuestionExpectedDifficultyId = if (effectiveTask == TaskType.QUESTIONS) snapshot.questionDifficulty.id else "",
                        activeDraftProvider = out.providerLabel,
                        activeDraftModel = out.model,
                        activeDraftTemplateId = out.templateId,
                        activeDraftTemplateVersion = out.templateVersion,
                        activeDraftResponseSchemaHash = out.responseSchemaHash,
                        activeDraftPromptUsed = out.promptUsed,
                        activeDraftResponseSchemaJson = out.responseSchemaJson,
                        activeDraftRequestFingerprint = out.requestFingerprint,
                        activeDraftContentHash = out.contentHash,
                        activeDraftSourcePdfHash = out.sourcePdfHash,
                        generationProgressPercent = 94,
                        generationStage = "تم استلام المحتوى؛ جارٍ حفظ المسودة والتحقق"
                    )
                }
                val draftSaveResult = runCatching {
                    repository.persistDraft(
                        workspaceId = wsId,
                        lesson = lesson,
                        task = effectiveTask,
                        providerLabel = out.providerLabel,
                        model = out.model,
                        text = out.text,
                        title = if (operation == StudioGenerationOperation.REVIEW) "مراجعة " + snapshot.task.labelAr else lesson.title,
                        sourceText = snapshot.sourceText,
                        status = DraftStatus.DRAFT,
                        generation = out
                    )
                }.onFailure { if (it is CancellationException) throw it }
                val persistedDraft = draftSaveResult.getOrNull()
                if (persistedDraft == null) {
                    val saveError = draftSaveResult.exceptionOrNull()?.message ?: "خطأ غير محدد أثناء حفظ المسودة"
                    val diagnostics = (out.validationIssues + saveError).distinct()
                    _uiState.update {
                        it.copy(
                            alert = AlertMessage(
                                title = "تم استلام المحتوى لكن تعذر حفظ المسودة",
                                message = "الاستجابة الخام ما زالت معروضة ويمكن نسخها أو مراجعتها. لم يتم إدراجها في قاعدة البيانات.\n\n" +
                                    diagnostics.joinToString("\n") { "• $it" }
                            )
                        )
                    }
                    return@launch
                }
                _uiState.update { it.copy(activeDraftId = persistedDraft.id, generationProgressPercent = 98, generationStage = "حفظ المسودة وبصمة المحتوى") }
                val cloudSyncError = if (isCloudAuthenticated) {
                    runCatching { firestoreSync.upsertDraft(currentUserId, persistedDraft) }
                        .onFailure { if (it is CancellationException) throw it }
                        .exceptionOrNull()?.message
                } else null
                analyticsTracker?.trackAiExplanationGenerated(
                    providerId = out.providerLabel,
                    taskType = effectiveTask.id,
                    success = true
                )
                analyticsTracker?.trackLessonCreateCompleted(
                    bookKey = lesson.bookKey,
                    unitKey = lesson.unitKey,
                    lessonKey = lesson.lessonKey,
                    success = true
                )
                _uiState.update { it.copy(providers = repository.loadProviders(), generationProgressPercent = 100, generationStage = "اكتمل التوليد والحفظ") }
                val interactiveParsed = if (effectiveTask == TaskType.EDUCATIONAL_ACTIVITIES) {
                    InteractiveActivityParser.parseStrictJson(out.text, lesson.title)
                } else {
                    null
                }
                val resultSummary = when {
                    effectiveTask == TaskType.INTERACTIVE_LESSON && interactiveLessonParsed != null ->
                        "تم إنشاء درس تفاعلي من ${interactiveLessonParsed.sections.size} أقسام، وربط ${interactiveLessonParsed.bookQuestionIds.size} سؤالاً معتمداً من بنك أسئلة الكتاب. المسودة تنتظر مراجعة المعلم."
                    effectiveTask == TaskType.INTERACTIVE_LESSON ->
                        "تم حفظ الاستجابة كمسودة، لكن بنية الدرس أو مراجع الأسئلة تحتاج إلى تصحيح قبل الاعتماد."
                    effectiveTask == TaskType.SOURCE_QUESTIONS && sourceQuestionsParsed != null && sourceQuestionsParsed.isNotEmpty() ->
                        "تم استخراج ${sourceQuestionsParsed.size} سؤالاً من الكتاب كمسودة. عند اعتمادها ستضاف إلى بنك الأسئلة بالمصدر BOOK_EXTRACTED، وستبقى غير مراجعة حتى يتحقق المعلم من الإجابة النموذجية."
                    effectiveTask == TaskType.SOURCE_QUESTIONS ->
                        "استجابة استخراج أسئلة الكتاب غير صالحة أو لا تحتوي أسئلة؛ لن يتم استيرادها إلى البنك."
                    effectiveTask == TaskType.QUESTIONS ->
                        "تم حفظ مسودة الأسئلة فقط. لن تُدرج في بنك الأسئلة أو اختبار الطالب قبل اعتمادها صراحةً."
                    effectiveTask == TaskType.LESSON_TEXT ->
                        "تم حفظ نص الدرس كمسودة. راجع النص واعتمده لحفظه في مصدر الدرس."
                    effectiveTask == TaskType.EDUCATIONAL_ACTIVITIES && interactiveParsed != null ->
                        "تم حفظ ${interactiveParsed.steps.size} عناصر تعليمية كمسودة قابلة للمعاينة؛ لن تُنشر للطالب قبل الاعتماد."
                    effectiveTask == TaskType.EDUCATIONAL_ACTIVITIES ->
                        "تم حفظ الأنشطة كمسودة، لكن بنيتها لا تجتاز التحقق الصارم بعد."
                    else ->
                        "تم استلام الاستجابة عبر ${out.providerLabel} (${out.model}) وحفظها كمسودة."
                }
                val sourceQuestionValidationIssue = if (effectiveTask == TaskType.SOURCE_QUESTIONS && (sourceQuestionsParsed == null || sourceQuestionsParsed.isEmpty()))
                    "استخراج أسئلة الكتاب لا يطابق المخطط الحرفي أو لا يحتوي أسئلة قابلة للاستيراد." else null
                val activityValidationIssue = if (effectiveTask == TaskType.EDUCATIONAL_ACTIVITIES && interactiveParsed == null)
                    "بنية الأنشطة التعليمية لا تطابق مخطط الحزمة؛ لن يمكن نشرها." else null
                val interactiveLessonValidationIssue = if (
                    effectiveTask == TaskType.INTERACTIVE_LESSON && interactiveLessonParsed == null
                ) "بنية الدرس التفاعلي أو مراجع أسئلة الكتاب غير صالحة؛ لن يمكن اعتماد هذه المسودة." else null
                val reviewIssues = (out.validationIssues + listOfNotNull(cloudSyncError, sourceQuestionValidationIssue, activityValidationIssue, interactiveLessonValidationIssue))
                    .filter { it.isNotBlank() }
                    .distinct()
                val resultMessage = if (reviewIssues.isEmpty()) {
                    resultSummary
                } else {
                    resultSummary + "\n\nالمحتوى المستلم محفوظ ويمكن مراجعته، لكن توجد مشكلات تمنع اعتماده أو إدراجه في قاعدة البيانات:\n" +
                        reviewIssues.joinToString("\n") { "• $it" }
                }
                _uiState.update {
                    it.copy(
                        generatedResult = out.text,
                        generatedQuestionExpectedCount = if (effectiveTask == TaskType.QUESTIONS) snapshot.questionCount else null,
                        generatedQuestionExpectedTypeIds = if (effectiveTask == TaskType.QUESTIONS) snapshot.selectedQuestionTypeIds else emptyList(),
                        generatedQuestionExpectedDifficultyId = if (effectiveTask == TaskType.QUESTIONS) snapshot.questionDifficulty.id else "",
                        sourceText = it.sourceText,
                        activeDraftProvider = out.providerLabel,
                        activeDraftModel = out.model,
                        activeDraftTemplateId = out.templateId,
                        activeDraftTemplateVersion = out.templateVersion,
                        activeDraftResponseSchemaHash = out.responseSchemaHash,
                        activeDraftRequestFingerprint = out.requestFingerprint,
                        activeDraftContentHash = out.contentHash,
                        activeDraftSourcePdfHash = out.sourcePdfHash,
                        alert = AlertMessage(
                            title = if (reviewIssues.isEmpty()) "تم الحفظ والربط" else "تم استلام المحتوى - يحتاج مراجعة",
                            message = resultMessage
                        )
                    )
                }
            } catch (_: CancellationException) {
                _uiState.update {
                    it.copy(toastMessage = "تم إلغاء عملية التوليد")
                }
            } catch (e: Exception) {
                analyticsTracker?.trackAiExplanationGenerated(
                    providerId = snapshot.selectedProvider.id,
                    taskType = effectiveTask.id,
                    success = false
                )
                analyticsTracker?.trackLessonCreateCompleted(
                    bookKey = lesson.bookKey,
                    unitKey = lesson.unitKey,
                    lessonKey = lesson.lessonKey,
                    success = false
                )
                val failureTitle = when ((e as? AiExecutionException)?.kind) {
                    AiExecutionFailureKind.QUOTA_EXHAUSTED -> "حصة API اليومية مستنفدة"
                    AiExecutionFailureKind.RATE_LIMITED -> "النموذج مزدحم أو تجاوز حد المعدل"
                    AiExecutionFailureKind.INVALID_CREDENTIALS -> "مفتاح API غير صالح"
                    AiExecutionFailureKind.INVALID_REQUEST -> "رفض مزود AI الطلب"
                    AiExecutionFailureKind.EMPTY_RESPONSE -> "لم يُرجع النموذج محتوى"
                    AiExecutionFailureKind.NETWORK_ERROR -> "تعذر الاتصال بمزود AI"
                    AiExecutionFailureKind.MODEL_UNAVAILABLE -> "النموذج غير متاح"
                    AiExecutionFailureKind.PROVIDER_UNAVAILABLE -> "تعذر التوليد عبر مزود AI"
                    null -> "تعذر التوليد"
                }
                _uiState.update {
                    it.copy(
                        alert = AlertMessage(
                            title = failureTitle,
                            message = e.message ?: "حدث خطأ غير متوقع أثناء التوليد"
                        )
                    )
                }
            } finally {
                generationJob = null
                val latestProviders = runCatching { repository.loadProviders() }.getOrDefault(_uiState.value.providers)
                _uiState.update { it.copy(providers = latestProviders, isBusy = false, generationProgressPercent = null, generationStage = null) }
            }
        }
    }

    private fun startBulkGeneration(snapshot: MainUiState, selectedModelId: String) {
        val workspace = snapshot.workspace ?: return
        val bookKey = snapshot.selectedBookKey.ifBlank { snapshot.selectedLesson?.bookKey.orEmpty() }
        val targetBook = workspace.books.firstOrNull { it.bookKey == bookKey }
        val lessons = workspace.lessons
            .filter { lesson ->
                if (targetBook == null) lesson.bookKey == bookKey
                else lesson.subjectKey == targetBook.subjectKey && lesson.componentKey == targetBook.componentKey
            }
            .sortedWith(compareBy<LessonRef> { it.sortOrder }.thenBy { it.bookKey }.thenBy { it.unitKey }.thenBy { it.lessonKey })
        val apiKey = snapshot.providers
            .filter { it.provider == snapshot.selectedProvider && it.enabled && it.apiKey.isNotBlank() }
            .minWithOrNull(compareBy<ProviderConfig> { it.priority }.thenBy { it.createdAt })
        if (lessons.isEmpty() || apiKey == null) {
            _uiState.update { it.copy(alert = AlertMessage("تعذر بدء الدفعة", "تحقق من اختيار المادة ومفتاح API المفعّل.")) }
            return
        }

        val plannedTasks = when (snapshot.studioGenerationMode) {
            StudioGenerationMode.BULK_QUESTIONS -> listOf(TaskType.QUESTIONS)
            StudioGenerationMode.BULK_FULL_CONTENT -> listOf(
                TaskType.LESSON_TEXT, TaskType.CONCEPTS, TaskType.OBJECTIVES, TaskType.SOURCE_QUESTIONS,
                TaskType.EXPLANATION, TaskType.SUMMARY, TaskType.VOCABULARY, TaskType.WORKED_EXAMPLES,
                TaskType.LESSON_REVIEW, TaskType.DIFFICULTY_ADAPTER, TaskType.QUESTIONS, TaskType.INTERACTIVE_LESSON,
                TaskType.EDUCATIONAL_ACTIVITIES, TaskType.ASSESSMENT, TaskType.REMEDIATION
            )
            StudioGenerationMode.SINGLE_LESSON -> emptyList()
        }
        val operation = snapshot.studioGenerationOperation
        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            _uiState.update {
                it.copy(isBusy = true, bulkGenerationSummary = "", generationProgressPercent = 0,
                    generationStage = "تهيئة دفعة " + lessons.size + " درساً")
            }
            var savedCount = 0
            var skippedCount = 0
            val failures = mutableListOf<String>()
            var lastVisibleResult = ""
            var lastVisibleTask: TaskType? = null
            try {
                val workspaceDrafts = repository.getWorkspaceDraftsSnapshot(workspace.workspaceId, workspace.rootPath)
                lessons.forEachIndexed { lessonIndex, lesson ->
                    kotlinx.coroutines.currentCoroutineContext().ensureActive()
                    val lessonDrafts = workspaceDrafts.filter {
                        it.bookKey == lesson.bookKey && it.unitKey == lesson.unitKey && it.lessonKey == lesson.lessonKey
                    }
                    val latestByTask = lessonDrafts.groupBy { it.task }.mapValues { (_, values) ->
                        values.maxByOrNull { it.version }
                    }
                    var source = repository.getLessonTextSnapshot(workspace.workspaceId, lesson)?.content.orEmpty()
                    if (source.isBlank()) {
                        source = latestByTask[TaskType.LESSON_TEXT]?.content
                            ?.let(repository::extractLessonTextFromOutput).orEmpty()
                    }
                    val sourceWasStored = source.isNotBlank()
                    var conceptContext = latestByTask[TaskType.CONCEPTS]?.content.orEmpty()
                    val lessonTaskPlan = if (snapshot.studioGenerationMode == StudioGenerationMode.BULK_QUESTIONS) {
                        buildList {
                            if (source.isBlank()) add(TaskType.LESSON_TEXT)
                            if (latestByTask[TaskType.CONCEPTS] == null) add(TaskType.CONCEPTS)
                            add(TaskType.QUESTIONS)
                        }
                    } else plannedTasks

                    val hasImageSource = lesson.pdfPageStart != null && lesson.pdfPageEnd != null && lesson.pdfPageEnd >= lesson.pdfPageStart
                    if (source.isBlank() && !hasImageSource) {
                        failures += lesson.title + ": لا يوجد نص محفوظ أو نطاق صور صفحات صالح لهذا الدرس."
                        return@forEachIndexed
                    }

                    for ((taskIndex, originalTask) in lessonTaskPlan.withIndex()) {
                        kotlinx.coroutines.currentCoroutineContext().ensureActive()
                        val existing = latestByTask[originalTask]
                        if (originalTask == TaskType.LESSON_TEXT && sourceWasStored && operation == StudioGenerationOperation.GENERATE) {
                            skippedCount++
                            continue
                        }
                        if (operation == StudioGenerationOperation.GENERATE && existing != null) {
                            skippedCount++
                            continue
                        }
                        // UPDATE must never silently degrade into a fresh generation.
                        // A missing source artifact is skipped; the teacher can generate it
                        // explicitly first, then update the resulting version.
                        if (operation == StudioGenerationOperation.UPDATE && existing == null) {
                            skippedCount++
                            failures += lesson.title + " • " + originalTask.labelAr +
                                ": لا توجد مسودة سابقة لتحديثها؛ تم تجاوز المهمة دون إنشاء محتوى جديد."
                            continue
                        }
                        if (operation == StudioGenerationOperation.REVIEW && existing == null) {
                            skippedCount++
                            continue
                        }

                        val effectiveTask = if (operation == StudioGenerationOperation.REVIEW) TaskType.CONTENT_REVIEW else originalTask
                        val sourceForRequest = if (originalTask == TaskType.LESSON_TEXT && operation != StudioGenerationOperation.REVIEW && source.isBlank()) "" else source
                        val extra = buildString {
                            append(BookIndexPromptRegistry.blueprintFor(effectiveTask).quickInstructions)
                            when (operation) {
                                StudioGenerationOperation.GENERATE -> Unit
                                StudioGenerationOperation.UPDATE -> if (existing != null) {
                                    append("\n\nالمحتوى السابق المطلوب تطويره مع الحفاظ على الحقائق الصحيحة:\n")
                                    append(existing.content)
                                }
                                StudioGenerationOperation.REVIEW -> {
                                    append("\n\nنوع المحتوى قيد المراجعة: ").append(originalTask.labelAr)
                                    append("\n\nالمحتوى الحالي المطلوب تدقيقه دون تعديله:\n")
                                    append(existing?.content.orEmpty())
                                }
                            }
                            if (originalTask == TaskType.QUESTIONS) {
                                if (conceptContext.isNotBlank()) {
                                    append("\nالمفاهيم المرشحة من الدرس:\n").append(conceptContext)
                                }
                            }
                        }
                        val requestAttachImages = sourceForRequest.isBlank() && lesson.pdfPageStart != null && lesson.pdfPageEnd != null && lesson.pdfPageEnd >= lesson.pdfPageStart
                        try {
                            val output = repository.generateContent(
                                workspaceId = workspace.workspaceId,
                                lesson = lesson,
                                task = effectiveTask,
                                source = sourceForRequest,
                                extra = extra,
                                providers = snapshot.providers,
                                selectedProvider = snapshot.selectedProvider,
                                selectedModelId = selectedModelId,
                                selectedProfileId = apiKey.id,
                                questionCount = snapshot.questionCount,
                                attachPdfPages = requestAttachImages,
                                questionTypeIds = snapshot.selectedQuestionTypeIds,
                                questionLanguage = snapshot.questionLanguage,
                                questionStyleHint = snapshot.questionStyle,
                                difficultyHint = snapshot.questionDifficulty.id,
                                template = promptTemplates.value.firstOrNull { it.task == effectiveTask },
                                catalogModels = snapshot.aiModelCatalog,
                                onProgress = { percent, stage ->
                                    val totalSteps = (lessons.size * lessonTaskPlan.size).coerceAtLeast(1)
                                    val completedSteps = lessonIndex * lessonTaskPlan.size + taskIndex
                                    val overall = ((completedSteps * 100) / totalSteps) + (percent / totalSteps)
                                    _uiState.update {
                                        it.copy(generationProgressPercent = overall.coerceIn(0, 99),
                                            generationStage = lesson.title + ": " + stage)
                                    }
                                }
                            )
                            val isQuestionOnlyPrerequisite =
                                snapshot.studioGenerationMode == StudioGenerationMode.BULK_QUESTIONS &&
                                    originalTask != TaskType.QUESTIONS
                            if (!isQuestionOnlyPrerequisite) {
                                val persisted = repository.persistDraft(
                                    workspaceId = workspace.workspaceId,
                                    lesson = lesson,
                                    task = effectiveTask,
                                    providerLabel = output.providerLabel,
                                    model = output.model,
                                    text = output.text,
                                    title = if (operation == StudioGenerationOperation.REVIEW) "مراجعة " + originalTask.labelAr else lesson.title,
                                    sourceText = source.ifBlank { sourceForRequest },
                                    status = DraftStatus.DRAFT,
                                    generation = output
                                )
                                savedCount++
                                lastVisibleResult = output.text
                                lastVisibleTask = effectiveTask
                                if (isCloudAuthenticated) {
                                    runCatching { firestoreSync.upsertDraft(currentUserId, persisted) }
                                        .onFailure { if (it is CancellationException) throw it }
                                }
                            }
                            if (originalTask == TaskType.LESSON_TEXT && operation != StudioGenerationOperation.REVIEW) {
                                source = repository.extractLessonTextFromOutput(output.text)
                            }
                            if (originalTask == TaskType.CONCEPTS && operation != StudioGenerationOperation.REVIEW) {
                                conceptContext = output.text
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            failures += lesson.title + " • " + effectiveTask.labelAr + ": " + (error.message ?: "فشل غير محدد")
                            if (originalTask == TaskType.LESSON_TEXT) break
                        }
                    }
                }
                val summary = "اكتملت الدفعة: " + savedCount + " مسودة محفوظة، " + skippedCount +
                    " مهمة متجاوزة، " + failures.size + " إخفاق."
                _uiState.update {
                    it.copy(
                        task = lastVisibleTask ?: it.task,
                        generatedResult = lastVisibleResult.ifBlank { it.generatedResult },
                        generatedDisplayResult = if (lastVisibleResult.isBlank()) it.generatedDisplayResult else when (lastVisibleTask) {
                            TaskType.LESSON_TEXT -> repository.extractLessonTextFromOutput(lastVisibleResult)
                            TaskType.QUESTIONS -> QuestionBankEngine.formatGeneratedQuestionsForPreview(lastVisibleResult)
                            else -> lastVisibleResult
                        },
                        bulkGenerationSummary = summary,
                        generationProgressPercent = 100,
                        generationStage = "انتهت معالجة الدفعة",
                        alert = AlertMessage(
                            if (failures.isEmpty()) "اكتمل التوليد الجماعي" else "اكتمل جزئياً",
                            summary + if (failures.isEmpty()) "" else "\n\nتفاصيل الإخفاقات:\n" +
                                failures.take(20).joinToString("\n") { "• " + it }
                        ),
                        toastMessage = "تم حفظ مخرجات الدفعة كمسودات؛ لم يتم اعتماد أي محتوى تلقائياً."
                    )
                }
            } catch (cancelled: CancellationException) {
                _uiState.update {
                    it.copy(
                        bulkGenerationSummary = "أُوقفت الدفعة بعد حفظ " + savedCount +
                            " مسودة. يمكن تشغيلها مجدداً؛ ستُتجاوز العناصر الموجودة عند اختيار «إنشاء».",
                        toastMessage = "تم إيقاف الدفعة مع الاحتفاظ بالمسودات المحفوظة."
                    )
                }
            } finally {
                generationJob = null
                val latestProviders = runCatching { repository.loadProviders() }.getOrDefault(_uiState.value.providers)
                _uiState.update { it.copy(providers = latestProviders, isBusy = false, generationProgressPercent = null, generationStage = null) }
            }
        }
    }

    fun cancelActiveGeneration() {
        generationJob?.cancel()
        generationJob = null
        _uiState.update { it.copy(isBusy = false, generationProgressPercent = null, generationStage = null, toastMessage = "تم إيقاف التوليد") }
    }

    fun importInteractivePackage(uri: Uri) {
        val snapshot = _uiState.value
        val lesson = snapshot.selectedLesson
        if (lesson == null) {
            _uiState.update {
                it.copy(alert = AlertMessage("حدد الدرس", "اختر درساً أولاً قبل رفع حزمة HTML/ZIP."))
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                val record = repository.importInteractivePackage(
                    uri = uri,
                    workspaceId = snapshot.workspace?.workspaceId.orEmpty(),
                    lesson = lesson,
                    sourcePages = snapshot.packageSourcePages
                )
                _uiState.update {
                    it.copy(
                        previewingPackage = record,
                        studentPreviewMode = false
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        alert = AlertMessage(
                            title = "فشل فحص الحزمة",
                            message = e.message ?: "تعذر استيراد ملف HTML/ZIP"
                        )
                    )
                }
            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    fun openPackagePreview(pkg: InteractivePackageRecord, studentMode: Boolean = false) {
        _uiState.update {
            it.copy(
                previewingPackage = pkg,
                studentPreviewMode = studentMode
            )
        }
    }

    fun closePackagePreview() {
        _uiState.update {
            it.copy(
                previewingPackage = null,
                studentPreviewMode = false
            )
        }
    }

    fun toggleStudentPreviewMode() {
        _uiState.update { it.copy(studentPreviewMode = !it.studentPreviewMode) }
    }

    fun approveAndPublishPackage(pkg: InteractivePackageRecord) {
        if (pkg.report.hasBlockers) {
            _uiState.update {
                it.copy(
                    alert = AlertMessage(
                        "مرفوض أمنياً",
                        "لا يمكن اعتماد أو نشر الحزمة لوجود مخالفات أمنية حرجة في التقرير."
                    )
                )
            }
            return
        }
        viewModelScope.launch {
            repository.publishInteractivePackage(pkg)
            _uiState.update { state ->
                val updatedPreview = if (state.previewingPackage?.id == pkg.id) {
                    pkg.copy(status = "APPROVED", publishedForStudents = true)
                } else state.previewingPackage
                state.copy(
                    previewingPackage = updatedPreview,
                    alert = AlertMessage(
                        "تم الاعتماد والنشر",
                        "الإصدار v${pkg.version} معتمد ومنشور للطلاب، مع الاحتفاظ بجميع الإصدارات السابقة."
                    )
                )
            }
        }
    }

    fun deletePackage(pkg: InteractivePackageRecord) {
        viewModelScope.launch {
            repository.deleteInteractivePackage(pkg)
            _uiState.update { state ->
                if (state.previewingPackage?.id == pkg.id) {
                    state.copy(previewingPackage = null)
                } else state
            }
        }
    }

    fun addOrUpdateProvider() {
        val state = _uiState.value
        val form = state.providerForm
        if (form.apiKey.trim().isEmpty()) {
            _uiState.update {
                it.copy(alert = AlertMessage("بيانات ناقصة", "أدخل مفتاح API أولاً."))
            }
            return
        }
        viewModelScope.launch {
            val currentList = _uiState.value.providers
            val existingId = form.editingProviderId
            val existing = currentList.firstOrNull { it.id == existingId }
            if (existing != null && existing.provider != form.provider) {
                _uiState.update {
                    it.copy(alert = AlertMessage(
                        "لا يمكن تغيير المزوّد",
                        "مفتاح API تابع للمزوّد الذي أُنشئ له. أضف مفتاحاً جديداً للمزوّد الآخر."
                    ))
                }
                return@launch
            }
            val now = System.currentTimeMillis()
            val next = if (existing != null) {
                currentList.map { p ->
                    if (p.id == existing.id) {
                        val keyChanged = form.apiKey.trim() != p.apiKey
                        p.copy(
                            label = p.label,
                            model = "",
                            fallbackModels = emptyList(),
                            strictModel = false,
                            baseUrl = form.baseUrl.trim(),
                            apiKey = form.apiKey.trim(),
                            dailyRequestLimit = form.dailyRequestLimit.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                            quotaTimeZone = form.quotaTimeZone.ifBlank { "Asia/Aden" },
                            runtimeStatus = if (keyChanged) "ACTIVE" else p.runtimeStatus,
                            dailyRequestsUsed = if (keyChanged) 0 else p.dailyRequestsUsed,
                            quotaDate = if (keyChanged) "" else p.quotaDate,
                            retryAfterEpochMs = if (keyChanged) 0L else p.retryAfterEpochMs,
                            lastUsedAtEpochMs = if (keyChanged) 0L else p.lastUsedAtEpochMs
                        )
                    } else p
                }
            } else {
                val keyName = ProviderApiKeyNames.nextName(form.provider, currentList)
                val providerPriority = currentList
                    .filter { it.provider == form.provider }
                    .maxOfOrNull { it.priority + 1 } ?: 0
                currentList + ProviderConfig(
                    id = "api-key-${java.util.UUID.randomUUID()}",
                    provider = form.provider,
                    label = keyName,
                    model = "",
                    fallbackModels = emptyList(),
                    strictModel = false,
                    baseUrl = form.baseUrl.trim(),
                    apiKey = form.apiKey.trim(),
                    enabled = true,
                    createdAt = now,
                    priority = providerPriority,
                    dailyRequestLimit = form.dailyRequestLimit.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                    quotaTimeZone = form.quotaTimeZone.ifBlank { "Asia/Aden" }
                )
            }
            repository.saveProviders(next)
            val savedKeyName = next.firstOrNull { it.id == (existing?.id ?: next.last().id) }?.label.orEmpty()
            _uiState.update {
                it.copy(
                    providers = next,
                    providerForm = ProviderFormState(),
                    alert = AlertMessage(
                        if (existing != null) "تم التحديث" else "تمت إضافة المفتاح",
                        if (existing != null) "تم حفظ تعديلات مفتاح API." else "تم حفظ $savedKeyName."
                    )
                )
            }
        }
    }

    fun toggleProvider(id: String) {
        viewModelScope.launch {
            val current = _uiState.value.providers.firstOrNull { it.id == id } ?: return@launch
            val updated = repository.setProviderEnabled(id, !current.enabled)
            _uiState.update { it.copy(providers = updated) }
        }
    }

    fun reactivateProvider(id: String) {
        viewModelScope.launch {
            val updated = repository.reactivateProvider(id)
            _uiState.update { it.copy(providers = updated, toastMessage = "تمت إعادة تنشيط المفتاح يدوياً") }
        }
    }

    fun moveProviderPriority(id: String, delta: Int) {
        val all = _uiState.value.providers
        val target = all.firstOrNull { it.id == id } ?: return
        val scoped = all.filter { it.provider == target.provider }.sortedBy { it.priority }.toMutableList()
        val idx = scoped.indexOfFirst { it.id == id }
        if (idx < 0) return
        val targetIdx = (idx + delta).coerceIn(0, scoped.lastIndex)
        if (idx == targetIdx) return
        val item = scoped.removeAt(idx)
        scoped.add(targetIdx, item)
        val priorities = scoped.mapIndexed { index, profile -> profile.id to index }.toMap()
        val reindexed = all.map { profile ->
            priorities[profile.id]?.let { profile.copy(priority = it) } ?: profile
        }
        viewModelScope.launch {
            repository.saveProviders(reindexed)
            _uiState.update { it.copy(providers = reindexed) }
        }
    }

    fun deleteProvider(id: String) {
        viewModelScope.launch {
            val next = _uiState.value.providers
                .filterNot { it.id == id }
                .sortedBy { it.priority }
                .mapIndexed { i, p -> p.copy(priority = i) }
            repository.saveProviders(next)
            _uiState.update { it.copy(providers = next) }
        }
    }

    fun dismissAlert() {
        _uiState.update { it.copy(alert = null) }
    }

    companion object {
        private const val TAG = "MainViewModel"
        private const val STOP_TIMEOUT_MILLIS = 5000L
        private const val LEARNER_PREFS_NAME = "edumini_learner_profiles"
        private const val KEY_LEARNER_PROFILES_JSON = "profiles_json"
        private const val KEY_ACTIVE_LEARNER_ID = "active_learner_id"
        internal const val BLOCKED_UNASSIGNED_WORKSPACE_ID = "__blocked_unassigned_grade__"

        internal fun resolveEffectiveWorkspaceId(
            userRole: UserRole,
            activeLearner: LearnerProfile,
            workspaces: List<WorkspaceSummary>,
            adminSelectedWorkspaceId: String?
        ): String? {
            if (workspaces.isEmpty()) return null
            if (userRole == UserRole.LEARNER || userRole == UserRole.PARENT) {
                val enrolled = activeLearner.enrolledGradeKey?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
                if (enrolled != null) {
                    return workspaces.firstOrNull { it.gradeKey.equals(enrolled, ignoreCase = true) }?.workspaceId
                        ?: BLOCKED_UNASSIGNED_WORKSPACE_ID
                }
                return if (workspaces.size == 1) {
                    workspaces.first().workspaceId
                } else {
                    BLOCKED_UNASSIGNED_WORKSPACE_ID
                }
            }
            return adminSelectedWorkspaceId?.takeIf { selected ->
                workspaces.any { it.workspaceId == selected }
            } ?: workspaces.firstOrNull()?.workspaceId
        }
    }
}
