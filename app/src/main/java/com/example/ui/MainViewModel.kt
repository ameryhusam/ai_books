package com.example.ui

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.AnalyticsTracker
import com.example.data.local.ConceptEntity
import com.example.data.ai.AiModelDefinition
import com.example.data.ai.BookIndexPromptRegistry
import com.example.data.ai.LearningMapContextBuilder
import com.example.data.ai.QuestionReviewContextBuilder
import com.example.data.ai.LessonAuthoringOrchestrator
import com.example.data.ai.PromptPrivacySanitizer
import com.example.data.ai.RemediationEvidenceBuilder
import com.example.data.ai.RemediationEvidenceSummary
import com.example.data.repository.ContentReviewReportLinker
import com.example.data.ai.AiModelCatalogDefaults
import com.example.data.ai.AiExecutionException
import com.example.data.ai.AiExecutionFailureKind
import com.example.data.firebase.FirestoreSyncRepository
import com.example.data.repository.ConceptMasteryEngine
import com.example.data.repository.CanonicalConceptMasteryEvidence
import com.example.data.repository.ConceptQuestionGroundingEngine
import com.example.data.repository.EduMiniRepository
import com.example.data.repository.InteractiveActivityParser
import com.example.data.repository.InteractiveLessonParser
import com.example.data.repository.LearningProgressAnalytics
import com.example.data.repository.LessonSequenceGate
import com.example.data.repository.QuestionBankEngine
import com.example.data.repository.QuestionGradingOutputException
import com.example.data.repository.QuestionResponseReviewRecord
import com.example.data.repository.StudentQuestionFeedbackRecord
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
import com.example.data.workspace.LessonSourcePageRangeResolver
import com.example.model.AppPage
import com.example.model.TeacherProfile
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
import com.example.model.LessonConceptOption
import com.example.model.LessonProgress
import com.example.model.LessonQuizCompletionResult
import com.example.model.LessonRef
import com.example.model.MasteryStatus
import com.example.model.ParentProfile
import com.example.model.PdfBookInfo
import com.example.model.PromptBlueprintSpec
import com.example.model.PromptTemplateRecord
import com.example.model.ProviderConfig
import com.example.model.ProviderType
import com.example.model.ProviderApiKeyNames
import com.example.model.QuestionAttemptRecord
import com.example.model.QuestionConceptCoverageReport
import com.example.model.QuestionDifficulty
import com.example.model.QuestionItem
import com.example.model.QuestionMasteryStats
import com.example.model.QuestionType
import com.example.model.QuestionSourceType
import com.example.model.StagedWorkspacePreview
import com.example.model.StudentAssessmentsTab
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
    generatedQuestionExpectedDifficultyId = "",
    questionConceptCoverage = null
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
    private var pendingForceReextractLessonText: Boolean = false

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
    val workspaceConcepts: StateFlow<List<ConceptEntity>> = _uiState
        .map { it.workspace?.workspaceId.orEmpty() }
        .distinctUntilChanged()
        .flatMapLatest { wsId -> repository.observeConceptsForWorkspace(wsId) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val workspaceLearningObjectives: StateFlow<List<com.example.data.local.LearningObjectiveEntity>> = _uiState
        .map { it.workspace?.workspaceId.orEmpty() }
        .distinctUntilChanged()
        .flatMapLatest { wsId -> repository.observeLearningObjectivesForWorkspace(wsId) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val workspaceQuestionConceptMappings: StateFlow<List<com.example.data.local.QuestionConceptEntity>> = _uiState
        .map { it.workspace?.workspaceId.orEmpty() }
        .distinctUntilChanged()
        .flatMapLatest { wsId -> repository.observeQuestionConceptMappingsForWorkspace(wsId) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedLessonConcepts: StateFlow<List<LessonConceptOption>> = _uiState
        .map { (it.workspace?.workspaceId.orEmpty()) to it.selectedLesson }
        .distinctUntilChanged()
        .flatMapLatest { (wsId, lesson) ->
            if (lesson == null) flowOf(emptyList())
            else repository.observeConceptsForLesson(wsId, lesson)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val selectedLessonApprovedConcepts: StateFlow<List<LessonConceptOption>> = selectedLessonConcepts
        .map { concepts -> concepts.filter { it.reviewStatus == "APPROVED" } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val selectedLessonDraftConcepts: StateFlow<List<LessonConceptOption>> = combine(
        selectedLessonConcepts,
        workspaceDrafts,
        _uiState.map { it.selectedLesson }.distinctUntilChanged()
    ) { lessonConcepts, drafts, lesson ->
        val dbDrafts = lessonConcepts.filter { it.reviewStatus != "APPROVED" }
        val latestConceptDraft = if (lesson == null) null else {
            drafts
                .filter {
                    it.task == TaskType.CONCEPTS &&
                        it.bookKey == lesson.bookKey &&
                        it.unitKey == lesson.unitKey &&
                        it.lessonKey == lesson.lessonKey
                }
                .maxByOrNull { it.version }
        }
        val draftParsed = latestConceptDraft?.content
            ?.let(ConceptQuestionGroundingEngine::extractDraftConceptOptions)
            .orEmpty()
        (dbDrafts + draftParsed).distinctBy { it.conceptKey.ifBlank { it.title } }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val learnerQuestionFeedback: StateFlow<List<StudentQuestionFeedbackRecord>> = combine(
        _uiState.map { it.workspace?.workspaceId.orEmpty() }.distinctUntilChanged(),
        _uiState.map { it.activeLearner.userId }.distinctUntilChanged()
    ) { workspaceId, userId -> workspaceId to userId }
        .flatMapLatest { (workspaceId, userId) ->
            repository.observePublishedQuestionFeedback(workspaceId, userId)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val learnerQuestionResponses: StateFlow<List<com.example.data.local.QuestionResponseEntity>> = combine(
        _uiState.map { it.workspace?.workspaceId.orEmpty() }.distinctUntilChanged(),
        _uiState.map { it.activeLearner.userId }.distinctUntilChanged()
    ) { workspaceId, userId -> workspaceId to userId }
        .flatMapLatest { (workspaceId, userId) ->
            repository.observeUserQuestionResponses(workspaceId, userId)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val workspacePendingQuestionResponses: StateFlow<List<QuestionResponseReviewRecord>> = _uiState
        .map { it.workspace?.workspaceId.orEmpty() }
        .distinctUntilChanged()
        .flatMapLatest { wsId -> repository.observePendingQuestionResponses(wsId) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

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
                assessments = assessmentAttempts.filter { it.gradingStatus == "FINALIZED" }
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

    val pendingSyncCount: StateFlow<Int> = repository
        .observePendingSyncOutboxCount()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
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

    val workspaceConceptEvidence: StateFlow<CanonicalConceptMasteryEvidence> = combine(
        _uiState.map { it.workspace?.workspaceId.orEmpty() }.distinctUntilChanged(),
        _uiState.map { it.activeLearner.userId }.distinctUntilChanged()
    ) { workspaceId, userId -> workspaceId to userId }
        .flatMapLatest { (workspaceId, userId) -> repository.observeConceptEvidence(workspaceId, userId) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = CanonicalConceptMasteryEvidence(emptyList(), emptyList(), emptyList(), emptyMap())
        )

    val conceptMasterySummaries: StateFlow<List<ConceptMasterySummary>> =
        combine(workspaceQuestions, workspaceQuestionAttempts, workspaceConceptEvidence, _uiState.map { it.workspace }) { questions, attempts, evidence, ws ->
            val bookTitles = ws?.books?.associate { it.bookKey to it.title }.orEmpty()
            ConceptMasteryEngine.computeCanonicalConceptSummaries(questions, attempts, evidence, bookTitles)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val parentProgressSummary: StateFlow<com.example.model.ParentProgressSummary> =
        combine(
            _uiState.map { state ->
                val authorized = state.authorizedLearnersForActiveParent
                authorized.firstOrNull { it.userId == state.activeLearner.userId }
                    ?: authorized.firstOrNull()
                    ?: state.activeLearner
            }.distinctUntilChanged(),
            dashboardSummary,
            learningProgressReport,
            conceptMasterySummaries,
            combine(workspaceQuestions, workspaceQuestionAttempts, workspaceAttempts) { qs, qAtts, aAtts ->
                Triple(qs, qAtts, aAtts.filter { it.gradingStatus == "FINALIZED" })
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

    private fun knownPersonNamesForPrivacy(state: MainUiState = _uiState.value): List<String> =
        (state.availableLearners.map { it.displayName } + state.availableParents.map { it.displayName })
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

    val remediationEvidenceSummary: StateFlow<RemediationEvidenceSummary> =
        combine(
            _uiState.map { state ->
                listOf(
                    state.selectedLesson,
                    state.activeLearner.userId,
                    knownPersonNamesForPrivacy(state),
                    state.includeAssessmentEvidenceForRemediation
                )
            }.distinctUntilChanged(),
            workspaceQuestions,
            conceptMasterySummaries,
            learningProgressReport,
            combine(workspaceAssessments, workspaceAttempts, learnerQuestionResponses) { assessments, attempts, responses ->
                Triple(assessments, attempts, responses)
            }
        ) { stateList, questions, concepts, report, evalTriple ->
            val lesson = stateList[0] as LessonRef?
            @Suppress("UNCHECKED_CAST")
            val personNames = stateList[2] as List<String>
            if (lesson == null) {
                RemediationEvidenceSummary()
            } else {
                RemediationEvidenceBuilder.build(
                    lesson = lesson,
                    lessonQuestions = questions,
                    conceptSummaries = concepts,
                    learningReport = report,
                    assessments = evalTriple.first,
                    assessmentAttempts = evalTriple.second,
                    questionResponses = evalTriple.third,
                    knownPersonNames = personNames
                )
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = RemediationEvidenceSummary()
        )

    private val profileJson = Json { ignoreUnknownKeys = true }

    init {
        loadLearnerProfiles()
        refreshCurriculumCatalog()
        viewModelScope.launch {
            runCatching { repository.migrateLegacyUsersAndLinksIfNeeded() }
        }
        viewModelScope.launch {
            repository.observeLearners().collect { roomLearners ->
                if (roomLearners.isNotEmpty()) {
                    val savedActiveId = repository.readLearnerPref(LEARNER_PREFS_NAME, KEY_ACTIVE_LEARNER_ID)
                    _uiState.update { state ->
                        val normalized = if (roomLearners.any { it.userId == LearnerProfile.DEFAULT_USER_ID }) {
                            roomLearners
                        } else {
                            listOf(LearnerProfile.DEFAULT) + roomLearners
                        }
                        val nextActive = normalized.firstOrNull { it.userId == state.activeLearner.userId }
                            ?: savedActiveId?.let { id -> normalized.firstOrNull { it.userId == id } }
                            ?: normalized.first()
                        state.copy(
                            availableLearners = normalized,
                            activeLearner = nextActive
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            repository.observeParents().collect { roomParents ->
                val savedParentId = repository.readLearnerPref(LEARNER_PREFS_NAME, KEY_ACTIVE_PARENT_ID)
                _uiState.update { state ->
                    val normalized = if (roomParents.any { it.userId == ParentProfile.DEFAULT_PARENT_ID }) {
                        roomParents
                    } else {
                        listOf(ParentProfile.DEFAULT) + roomParents
                    }
                    val nextActiveParent = normalized.firstOrNull { it.userId == state.activeParent.userId }
                        ?: savedParentId?.let { id -> normalized.firstOrNull { it.userId == id } }
                        ?: normalized.first()
                    state.copy(
                        availableParents = normalized,
                        activeParent = nextActiveParent
                    )
                }
            }
        }
        viewModelScope.launch {
            repository.observeTeacherProfiles().collect { roomTeachers ->
                _uiState.update { state -> state.copy(availableTeachers = roomTeachers) }
            }
        }
        viewModelScope.launch {
            repository.observeAllParentLinks().collect { linkMap ->
                _uiState.update { state ->
                    val updatedState = state.copy(parentLinksByParentId = linkMap)
                    if (updatedState.userRole == UserRole.PARENT) {
                        val authorized = updatedState.authorizedLearnersForActiveParent
                        val snapped = authorized.firstOrNull { it.userId == updatedState.activeLearner.userId }
                            ?: authorized.firstOrNull()
                        if (snapped != null && snapped.userId != updatedState.activeLearner.userId) {
                            updatedState.copy(activeLearner = snapped)
                        } else {
                            updatedState
                        }
                    } else {
                        updatedState
                    }
                }
            }
        }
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
        viewModelScope.launch {
            repository.lessonQuizPassPercent.collect { passPercent ->
                _uiState.update { it.copy(lessonQuizPassPercent = passPercent) }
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
                                error.localizedMessage ?: "تعذر التحقق من صلاحية الحساب السحابي"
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
        } else if (nextRole == UserRole.PARENT) {
            val parentName = resolution.displayName ?: currentUserDisplayName ?: "ولي الأمر"
            val parentProfile = ParentProfile(
                userId = currentUserId,
                displayName = parentName,
                isDefault = false
            )
            viewModelScope.launch {
                runCatching {
                    repository.ensureParentAccount(
                        userId = currentUserId,
                        displayName = parentName,
                        cloudUid = currentUserId,
                        isDefault = false
                    )
                    if (resolution.linkedStudentIds.isNotEmpty()) {
                        repository.setLinkedStudentIds(currentUserId, resolution.linkedStudentIds)
                    }
                }
            }
            _uiState.update { state ->
                val parents = (state.availableParents + parentProfile).distinctBy { it.userId }
                val nextLinks = if (resolution.linkedStudentIds.isNotEmpty()) {
                    state.parentLinksByParentId + (currentUserId to resolution.linkedStudentIds)
                } else state.parentLinksByParentId
                val updatedWithParent = state.copy(
                    availableParents = parents,
                    activeParent = parentProfile,
                    parentLinksByParentId = nextLinks
                )
                val firstLinked = updatedWithParent.authorizedLearnersForActiveParent.firstOrNull()
                if (firstLinked != null) updatedWithParent.copy(activeLearner = firstLinked) else updatedWithParent
            }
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
            val nextActiveLearner = if (role == UserRole.PARENT) {
                val authorized = state.authorizedLearnersForActiveParent
                authorized.firstOrNull { it.userId == state.activeLearner.userId }
                    ?: authorized.firstOrNull()
                    ?: state.activeLearner
            } else state.activeLearner
            state.copy(
                userRole = role,
                page = targetPage,
                learnerAssessmentsTab = StudentAssessmentsTab.ASSESSMENTS,
                activeLearner = nextActiveLearner,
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
        viewModelScope.launch {
            runCatching { repository.syncLearnerProfilesToRoom(profiles, activeId) }
        }
    }

    fun selectParentProfile(parentUserId: String) {
        val match = _uiState.value.availableParents.firstOrNull { it.userId == parentUserId } ?: return
        repository.writeLearnerPrefs(LEARNER_PREFS_NAME, mapOf(KEY_ACTIVE_PARENT_ID to match.userId))
        _uiState.update { state ->
            val updated = state.copy(activeParent = match)
            val authorized = updated.authorizedLearnersForActiveParent
            val snappedLearner = authorized.firstOrNull { it.userId == updated.activeLearner.userId }
                ?: authorized.firstOrNull()
                ?: updated.activeLearner
            updated.copy(
                activeLearner = snappedLearner,
                toastMessage = "تم تحديد حساب ولي الأمر: ${match.displayName}"
            )
        }
    }

    fun addParentAccount(displayName: String) {
        val cleanName = displayName.trim()
        if (cleanName.isBlank()) return
        viewModelScope.launch {
            runCatching { repository.createParentAccount(cleanName) }
                .onSuccess { created ->
                    repository.writeLearnerPrefs(LEARNER_PREFS_NAME, mapOf(KEY_ACTIVE_PARENT_ID to created.userId))
                    _uiState.update { state ->
                        val updatedParents = (state.availableParents + created).distinctBy { it.userId }
                        state.copy(
                            availableParents = updatedParents,
                            activeParent = created,
                            toastMessage = "تم إنشاء حساب ولي الأمر «${created.displayName}»"
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(toastMessage = error.message ?: "تعذر إنشاء حساب ولي الأمر")
                    }
                }
        }
    }

    fun deleteParentAccount(parentUserId: String) {
        if (parentUserId == ParentProfile.DEFAULT_PARENT_ID) return
        viewModelScope.launch {
            val removed = runCatching { repository.deleteParentAccount(parentUserId) }.getOrDefault(false)
            if (removed) {
                _uiState.update { state ->
                    val remaining = state.availableParents.filterNot { it.userId == parentUserId }
                        .ifEmpty { listOf(ParentProfile.DEFAULT) }
                    val nextActive = if (state.activeParent.userId == parentUserId) {
                        remaining.first()
                    } else state.activeParent
                    state.copy(
                        availableParents = remaining,
                        activeParent = nextActive,
                        parentLinksByParentId = state.parentLinksByParentId - parentUserId,
                        toastMessage = "تم حذف حساب ولي الأمر"
                    )
                }
            }
        }
    }

    fun renameParentAccount(parentUserId: String, newDisplayName: String) {
        val cleanName = newDisplayName.trim()
        if (cleanName.isBlank()) return
        viewModelScope.launch {
            runCatching { repository.renameParentAccount(parentUserId, cleanName) }
                .onSuccess {
                    _uiState.update { state ->
                        val updated = state.availableParents.map {
                            if (it.userId == parentUserId) it.copy(displayName = cleanName) else it
                        }
                        val nextActive = if (state.activeParent.userId == parentUserId) {
                            state.activeParent.copy(displayName = cleanName)
                        } else state.activeParent
                        state.copy(
                            availableParents = updated,
                            activeParent = nextActive,
                            toastMessage = "تم تعديل اسم ولي الأمر إلى «$cleanName»"
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update { it.copy(toastMessage = error.message ?: "تعذر تعديل اسم ولي الأمر") }
                }
        }
    }

    fun addTeacherProfile(displayName: String, assignedGradeKey: String? = null) {
        val cleanName = displayName.trim()
        if (cleanName.isBlank()) return
        viewModelScope.launch {
            runCatching { repository.createTeacherAccount(cleanName, assignedGradeKey) }
                .onSuccess { created ->
                    _uiState.update { state ->
                        state.copy(
                            availableTeachers = (state.availableTeachers + created).distinctBy { it.userId },
                            toastMessage = "تم إنشاء حساب المعلم «${created.displayName}»"
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update { it.copy(toastMessage = error.message ?: "تعذر إنشاء حساب المعلم") }
                }
        }
    }

    fun updateUserProfileDetails(
        userId: String,
        role: String,
        displayName: String,
        gradeKey: String?
    ) {
        val cleanName = displayName.trim()
        if (cleanName.isBlank()) return
        val cleanGrade = gradeKey?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
        viewModelScope.launch {
            runCatching { repository.updateUserProfileDetails(userId, role, cleanName, cleanGrade) }
                .onSuccess {
                    if (role == com.example.data.local.UserAccountEntity.ROLE_LEARNER) {
                        val existingLearners = _uiState.value.availableLearners
                        val updatedLearners = if (existingLearners.any { it.userId == userId }) {
                            existingLearners.map {
                                if (it.userId == userId) it.copy(displayName = cleanName, enrolledGradeKey = cleanGrade) else it
                            }
                        } else {
                            existingLearners + LearnerProfile(userId = userId, displayName = cleanName, enrolledGradeKey = cleanGrade)
                        }
                        val nextActive = updatedLearners.firstOrNull { it.userId == _uiState.value.activeLearner.userId }
                            ?: _uiState.value.activeLearner
                        saveLearnerProfiles(updatedLearners, nextActive.userId)
                        _studentDashboardState.value = StudentDashboardState()
                        _uiState.update { state ->
                            state.copy(
                                availableLearners = updatedLearners,
                                activeLearner = nextActive,
                                availableTeachers = state.availableTeachers.filterNot { it.userId == userId },
                                toastMessage = "تم تحديث بيانات المستخدم «$cleanName»"
                            )
                        }
                    } else {
                        val existingLearners = _uiState.value.availableLearners
                        val remainingLearners = existingLearners.filterNot { it.userId == userId }
                        if (remainingLearners.size != existingLearners.size) {
                            val nextActive = remainingLearners.firstOrNull { it.userId == _uiState.value.activeLearner.userId }
                                ?: remainingLearners.firstOrNull()
                                ?: LearnerProfile.DEFAULT
                            saveLearnerProfiles(remainingLearners, nextActive.userId)
                        }
                        val updatedTeacher = TeacherProfile(userId = userId, displayName = cleanName, assignedGradeKey = cleanGrade)
                        _uiState.update { state ->
                            val nextTeachers = (state.availableTeachers.filterNot { it.userId == userId } + updatedTeacher)
                                .sortedBy { it.displayName }
                            state.copy(
                                availableLearners = remainingLearners.ifEmpty { listOf(LearnerProfile.DEFAULT) },
                                availableTeachers = nextTeachers,
                                toastMessage = "تم تحديث بيانات المعلم «$cleanName»"
                            )
                        }
                    }
                }
                .onFailure { error ->
                    _uiState.update { it.copy(toastMessage = error.message ?: "تعذر تحديث بيانات المستخدم") }
                }
        }
    }

    fun deleteTeacherProfile(teacherUserId: String) {
        viewModelScope.launch {
            runCatching { repository.deleteTeacherAccount(teacherUserId) }
                .onSuccess { removed ->
                    if (removed) {
                        _uiState.update { state ->
                            state.copy(
                                availableTeachers = state.availableTeachers.filterNot { it.userId == teacherUserId },
                                toastMessage = "تم حذف حساب المعلم"
                            )
                        }
                    }
                }
                .onFailure { error ->
                    _uiState.update { it.copy(toastMessage = error.message ?: "تعذر حذف حساب المعلم") }
                }
        }
    }

    fun updateClassroomTitle(workspaceId: String, newTitle: String) {
        val cleanTitle = newTitle.trim()
        if (cleanTitle.isBlank()) return
        viewModelScope.launch {
            runCatching { repository.updateClassroomTitle(workspaceId, cleanTitle) }
                .onSuccess {
                    _uiState.update { state ->
                        val updatedWorkspaces = state.workspaces.map {
                            if (it.workspaceId == workspaceId) it.copy(title = cleanTitle) else it
                        }
                        val updatedActive = if (state.workspace?.workspaceId == workspaceId) {
                            state.workspace.copy(title = cleanTitle)
                        } else state.workspace
                        state.copy(
                            workspaces = updatedWorkspaces,
                            workspace = updatedActive,
                            toastMessage = "تم تحديث اسم الفصل إلى «$cleanTitle»"
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update { it.copy(alert = AlertMessage("تعذر تعديل اسم الفصل", error.message ?: "حدث خطأ غير متوقع.")) }
                }
        }
    }

    fun toggleParentStudentLink(parentUserId: String, studentUserId: String) {
        viewModelScope.launch {
            runCatching {
                repository.syncLearnerProfilesToRoom(_uiState.value.availableLearners, _uiState.value.activeLearner.userId)
                repository.toggleStudentParentLink(parentUserId, studentUserId)
            }.onSuccess { updatedIds ->
                _uiState.update { state ->
                    val updatedMap = state.parentLinksByParentId + (parentUserId to updatedIds)
                    state.copy(
                        parentLinksByParentId = updatedMap,
                        toastMessage = if (studentUserId in updatedIds) {
                            "تم ربط الطالب بحساب ولي الأمر"
                        } else {
                            "تم إلغاء ربط الطالب بحساب ولي الأمر"
                        }
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(toastMessage = error.message ?: "تعذر تحديث ربط ولي الأمر بالطالب")
                }
            }
        }
    }

    fun navigateTo(page: AppPage) {
        _uiState.update { state ->
            val allowed = when (state.userRole) {
                UserRole.LEARNER -> if (
                    page == AppPage.DASHBOARD ||
                    page == AppPage.STUDENT_CONTENT ||
                    page == AppPage.STUDENT_PATH ||
                    page == AppPage.LEARNER_MASTERY
                ) page else AppPage.DASHBOARD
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

    fun selectLearnerAssessmentsTab(tab: StudentAssessmentsTab) {
        _uiState.update { it.copy(learnerAssessmentsTab = tab) }
    }

    fun openStudentContent(bookKey: String? = null) {
        val cleanKey = bookKey?.trim().orEmpty()
        if (cleanKey.isNotBlank()) {
            _studentDashboardState.update { it.copy(selectedBookKey = cleanKey) }
        }
        _uiState.update { state ->
            val targetPage = if (state.userRole == UserRole.LEARNER) AppPage.STUDENT_CONTENT else state.page
            state.copy(
                page = targetPage,
                selectedBookKey = if (cleanKey.isNotBlank()) cleanKey else state.selectedBookKey
            )
        }
    }

    fun openStudentPath(bookKey: String? = null) {
        val cleanKey = bookKey?.trim().orEmpty()
        if (cleanKey.isNotBlank()) {
            _studentDashboardState.update { it.copy(selectedBookKey = cleanKey) }
        }
        _uiState.update { state ->
            val targetPage = if (state.userRole == UserRole.LEARNER) AppPage.STUDENT_PATH else state.page
            state.copy(page = targetPage)
        }
    }

    fun openStudentAssessments(tab: StudentAssessmentsTab = StudentAssessmentsTab.ASSESSMENTS) {
        _uiState.update { state ->
            val targetPage = if (state.userRole == UserRole.LEARNER) AppPage.LEARNER_MASTERY else state.page
            state.copy(
                page = targetPage,
                learnerAssessmentsTab = tab
            )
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
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    directInspection = null,
                    workspaceOperation = WorkspaceOperationProgress("فحص مجلد مساحة العمل", "قراءة محتويات المجلد", 5)
                )
            }
            try {
                val inspection = repository.inspectDirectTreeUri(treeUri) { stage, percent ->
                    _uiState.update {
                        it.copy(workspaceOperation = WorkspaceOperationProgress("فحص مجلد مساحة العمل", stage, percent))
                    }
                }
                _uiState.update { state ->
                    state.copy(
                        directInspection = inspection
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        directInspection = null,
                        alert = AlertMessage("تعذر فحص المجلد", e.message ?: "لم يتم العثور على ملفات منهج صالحة")
                    )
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
        val currentWorkspace = _uiState.value.workspace ?: return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    workspaceOperation = WorkspaceOperationProgress("تحديث مساحة العمل", "قراءة فهارس الصف ومواده", 5)
                )
            }
            try {
                val refreshed = repository.bindDirectWorkspace(
                    rootUriOrPath = currentWorkspace.rootPath,
                    gradeKey = currentWorkspace.gradeKey,
                    onProgress = { stage, percent ->
                        _uiState.update {
                            it.copy(workspaceOperation = WorkspaceOperationProgress("تحديث مساحة العمل", stage, percent))
                        }
                    }
                )
                _studentDashboardState.value = StudentDashboardState()
                _uiState.update { state ->
                    val nextBookKey = refreshed.books
                        .firstOrNull { it.bookKey == state.selectedBookKey }
                        ?.bookKey
                        ?: refreshed.books.firstOrNull()?.bookKey.orEmpty()
                    state.copy(
                        workspace = refreshed,
                        selectedWorkspaceId = refreshed.workspaceId,
                        selectedBookKey = nextBookKey,
                        selectedLesson = null,
                        alert = AlertMessage(
                            "تم تحديث فهرس مساحة العمل",
                            "${refreshed.indexRecords.size} فهرس • ${refreshed.books.size} مادة/كتاب • ${refreshed.units.size} وحدة • ${refreshed.lessons.size} درس. لم يتم نسخ ملفات PDF."
                        )
                    )
                }
            } catch (e: SecurityException) {
                _uiState.update {
                    it.copy(
                        alert = AlertMessage(
                            "انتهت صلاحية الوصول إلى المجلد",
                            "تعذر قراءة مجلد مساحة العمل المحلي (${e.message ?: "SecurityException"}). أعد اختيار المجلد عبر زر «ربط مجلد مساحة العمل» لاستعادة صلاحية القراءة دون فقدان بياناتك."
                        )
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        alert = AlertMessage(
                            "تعذر تحديث الفهرس",
                            e.message ?: "تعذر قراءة مساحة العمل؛ بقيت بيانات الفهرس السابقة دون تغيير."
                        )
                    )
                }
            } finally {
                _uiState.update { it.copy(isBusy = false, workspaceOperation = null) }
            }
        }
    }

    fun dismissDirectInspection() {
        _uiState.update { it.copy(directInspection = null) }
    }

    fun selectWorkspace(workspaceId: String) {
        _studentDashboardState.value = StudentDashboardState()
        _uiState.update {
            it.copy(
                selectedWorkspaceId = workspaceId,
                selectedBookKey = "",
                selectedLesson = null
            )
        }
    }

    fun selectBook(bookKey: String) {
        _uiState.update {
            it.copy(
                selectedBookKey = bookKey,
                selectedLesson = null
            )
        }
    }

    fun saveBookTocPageRange(book: BookRef, startPage: Int, endPage: Int) {
        val snapshot = _uiState.value
        val workspace = snapshot.workspace ?: return
        if (snapshot.userRole != UserRole.ADMIN) {
            _uiState.update { it.copy(alert = AlertMessage("غير مسموح", "تحديد صفحات الفهرس متاح للمسؤول فقط.")) }
            return
        }
        if (book.totalPdfPages < 2 || startPage < 2 || endPage < startPage || endPage > book.totalPdfPages) {
            _uiState.update { it.copy(alert = AlertMessage("نطاق غير صالح", "اختر نطاقاً متتابعاً من صفحات المحتوى بعد الغلاف.")) }
            return
        }
        viewModelScope.launch {
            runCatching {
                repository.updateBookTocPageRange(workspace.workspaceId, book.bookKey, startPage, endPage)
            }.onSuccess {
                _uiState.update { state ->
                    val currentWorkspace = state.workspace ?: return@update state
                    state.copy(workspace = currentWorkspace.copy(
                        books = currentWorkspace.books.map { current ->
                            if (current.bookKey == book.bookKey) current.copy(
                                tocPdfPageStart = startPage,
                                tocPdfPageEnd = endPage
                            ) else current
                        }
                    ), toastMessage = "تم حفظ نطاق الفهرس: $startPage–$endPage")
                }
            }.onFailure { error ->
                _uiState.update { it.copy(alert = AlertMessage("تعذر حفظ نطاق الفهرس", error.message ?: "حدث خطأ أثناء الحفظ.")) }
            }
        }
    }

    fun selectDashboardBookFilter(bookKey: String) {
        _studentDashboardState.update { it.copy(selectedBookKey = bookKey) }
    }

    fun selectDashboardLessonFilter(filter: DashboardLessonFilter) {
        _studentDashboardState.update { it.copy(lessonFilter = filter) }
    }

    fun toggleDashboardUnitExpanded(unitKey: String) {
        _studentDashboardState.update { state ->
            val next = if (unitKey in state.collapsedUnitKeys) {
                state.collapsedUnitKeys - unitKey
            } else {
                state.collapsedUnitKeys + unitKey
            }
            state.copy(collapsedUnitKeys = next)
        }
    }

    fun toggleExpandCollapseAllDashboardUnits(allUnitKeys: List<String>) {
        _studentDashboardState.update { state ->
            val allSet = allUnitKeys.toSet()
            val shouldExpandAll = state.collapsedUnitKeys.size >= (allSet.size + 1) / 2
            state.copy(collapsedUnitKeys = if (shouldExpandAll) emptySet() else allSet)
        }
    }

    fun dismissCompletedUnitBanner() {
        _studentDashboardState.update { it.copy(recentlyCompletedUnitTitle = null) }
    }

    fun openLessonQuestionsInStudio(
        lesson: LessonRef,
        task: TaskType = TaskType.SOURCE_QUESTIONS
    ) {
        _uiState.update {
            it.copy(
                selectedLesson = lesson,
                selectedBookKey = lesson.bookKey,
                packageSourcePages = lesson.pageRange.orEmpty(),
                task = task,
                studentStudyLesson = null,
                lastLessonQuizResult = null,
                page = AppPage.STUDIO
            )
        }
    }

    fun openLessonPassQuizInBank(lesson: LessonRef) {
        _uiState.update {
            it.copy(
                selectedLesson = lesson,
                selectedBookKey = lesson.bookKey,
                packageSourcePages = lesson.pageRange.orEmpty(),
                studentStudyLesson = null,
                lastLessonQuizResult = null,
                page = AppPage.QUIZ_BANK
            )
        }
    }

    fun selectLessonAndOpenStudio(lesson: LessonRef) {
        _uiState.update { current ->
            current.clearActiveDraftContext().copy(
                selectedLesson = lesson,
                selectedBookKey = lesson.bookKey,
                packageSourcePages = lesson.pageRange.orEmpty(),
                studioGenerationMode = StudioGenerationMode.SINGLE_LESSON,
                page = AppPage.STUDIO
            )
        }
    }

    fun openBookInStudio(
        bookKey: String,
        mode: StudioGenerationMode = StudioGenerationMode.SINGLE_LESSON,
        operation: StudioGenerationOperation = StudioGenerationOperation.GENERATE
    ) {
        val state = _uiState.value
        val workspace = state.workspace ?: return
        val targetBook = workspace.books.firstOrNull { it.bookKey == bookKey }
        val bookLessons = workspace.lessons
            .filter {
                if (targetBook != null) {
                    it.bookKey == bookKey ||
                        (it.subjectKey == targetBook.subjectKey && it.componentKey == targetBook.componentKey)
                } else {
                    it.bookKey == bookKey
                }
            }
            .sortedWith(compareBy<LessonRef> { it.sortOrder }.thenBy { it.bookKey }.thenBy { it.unitKey }.thenBy { it.lessonKey })
        val readinessMap = lessonContentReadiness.value
        val bestLesson = bookLessons.firstOrNull { lesson ->
            val readiness = readinessMap[Triple(lesson.bookKey, lesson.unitKey, lesson.lessonKey)]
            readiness == null || readiness.readinessPercent < 100
        } ?: bookLessons.firstOrNull()

        _uiState.update { current ->
            current.clearActiveDraftContext().copy(
                selectedBookKey = bookKey,
                selectedLesson = bestLesson ?: current.selectedLesson,
                packageSourcePages = bestLesson?.pageRange.orEmpty(),
                studioGenerationMode = mode,
                studioGenerationOperation = operation,
                page = AppPage.STUDIO
            )
        }
    }

    fun selectLessonInStudio(lesson: LessonRef) {
        _uiState.update { current ->
            current.clearActiveDraftContext().copy(
                selectedLesson = lesson,
                selectedBookKey = lesson.bookKey,
                packageSourcePages = lesson.pageRange.orEmpty()
            )
        }
    }

    fun openPdfPreview(path: String, title: String, subtitle: String? = null) {
        _uiState.update {
            it.copy(previewingPdf = PdfPreviewPayload(path = path, title = title, subtitle = subtitle))
        }
    }

    fun openLocalPdfUriPreview(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                val info = repository.ingestBookPdf(uri)
                _uiState.update {
                    it.copy(
                        previewingPdf = PdfPreviewPayload(
                            path = info.storedPdfPath,
                            title = info.fileName,
                            subtitle = "${info.totalPages} صفحة • ملف PDF محلي"
                        )
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(alert = AlertMessage("تعذر فتح PDF", e.message ?: "ملف PDF غير صالح"))
                }
            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    /**
     * Starts PDF book registration only: stages the source, creates a cover preview,
     * and opens the editable metadata form. Index discovery is intentionally not run
     * here; it becomes available later from the registered image archive after TOC
     * pages are explicitly selected in the archive viewer.
     */
    fun startBookPdfDiscoveryIntake(uri: Uri) {
        if (_uiState.value.userRole == UserRole.LEARNER || _uiState.value.userRole == UserRole.PARENT) {
            _uiState.update {
                it.copy(alert = AlertMessage(
                    "غير مسموح بتسجيل الكتب",
                    "رفع الكتب وتسجيلها وإدارة الفهرس متاحة لمسؤول المحتوى فقط."
                ))
            }
            return
        }
        viewModelScope.launch {
            var stagedPdf: PdfBookInfo? = null
            var coverPreviewPath: String? = null
            _uiState.update {
                it.copy(
                    isBusy = true,
                    workspaceOperation = WorkspaceOperationProgress(
                        title = "تسجيل كتاب PDF",
                        stage = "نسخ الملف والتحقق من سلامته...",
                        percent = 8
                    )
                )
            }
            try {
                val pdfInfo = repository.ingestBookPdf(uri)
                stagedPdf = pdfInfo
                _uiState.update {
                    it.copy(workspaceOperation = WorkspaceOperationProgress(
                        title = "تسجيل كتاب PDF",
                        stage = "إنشاء معاينة الصفحة الأولى من الكتاب...",
                        percent = 24
                    ))
                }
                coverPreviewPath = repository.renderBookCoverPreview(pdfInfo)
                val snapshot = _uiState.value
                val fallbackGrade = snapshot.workspace?.gradeKey
                    ?: snapshot.activeLearner.enrolledGradeKey.orEmpty()
                val draft = BookIndexIntakeDraft(
                    sourceFileName = pdfInfo.fileName,
                    sourceSha256 = pdfInfo.sha256,
                    totalPdfPages = pdfInfo.totalPages,
                    bookTitle = pdfInfo.fileName.substringBeforeLast('.', pdfInfo.fileName)
                        .ifBlank { "كتاب جديد" },
                    gradeKey = fallbackGrade,
                    gradeName = com.example.data.workspace.BookMetadataMapper
                        .gradeDisplayName(fallbackGrade).orEmpty(),
                    subjectKey = "",
                    subjectName = "",
                    selectedTemplateId = "table_of_contents",
                    discoveryMethod = IndexDiscoveryMethod.BUILT_IN_TEMPLATE,
                    reviewerId = resolveReviewerIdentity()
                )
                _uiState.update {
                    it.copy(
                        bookIndexReview = BookIndexReviewUiState(
                            pdfInfo = pdfInfo,
                            draft = draft,
                            selectedTemplateId = "table_of_contents",
                            coverPreviewPath = coverPreviewPath,
                            isRegistrationStage = true,
                            isRegistered = false
                        ),
                        toastMessage = "تم فتح بيانات الكتاب. أدخل بياناته وسجل الصور أولاً؛ لن يبدأ AI أو OCR تلقائياً."
                    )
                }
            } catch (e: CancellationException) {
                stagedPdf?.let(repository::discardIngestedBookPdf)
                coverPreviewPath?.let { java.io.File(it).delete() }
                throw e
            } catch (e: Exception) {
                stagedPdf?.let(repository::discardIngestedBookPdf)
                coverPreviewPath?.let { java.io.File(it).delete() }
                _uiState.update {
                    it.copy(alert = AlertMessage("تعذر تجهيز تسجيل الكتاب", e.message ?: "ملف PDF غير صالح"))
                }
            } finally {
                _uiState.update { it.copy(isBusy = false, workspaceOperation = null) }
            }
        }
    }

    private var bookRegistrationJob: kotlinx.coroutines.Job? = null

    fun selectBookPdfRenderProfile(profile: com.example.data.workspace.PdfImageRenderProfile) {
        _uiState.update { state ->
            val review = state.bookIndexReview ?: return@update state
            if (!review.isRegistrationStage || state.isBusy) return@update state
            state.copy(
                bookIndexReview = review.copy(
                    renderProfile = profile,
                    conversionOutcome = null
                )
            )
        }
        refreshResumableBookRegistrationSummary()
    }

    fun clearBookConversionOutcome() {
        _uiState.update { state ->
            val review = state.bookIndexReview ?: return@update state
            state.copy(bookIndexReview = review.copy(conversionOutcome = null))
        }
    }

    fun cancelBookRegistration() {
        bookRegistrationJob?.cancel(CancellationException("تم إيقاف عملية التحويل بناءً على طلب المستخدم."))
    }

    private fun refreshResumableBookRegistrationSummary() {
        val review = _uiState.value.bookIndexReview ?: return
        if (!review.isRegistrationStage) return
        val draft = review.draft
        val identity = runCatching {
            RoomBookIndexProjection.canonicalBookIdentity(
                gradeKey = draft.gradeKey,
                editionKey = draft.editionKey,
                subjectKey = draft.subjectKey,
                componentKey = draft.componentKey,
                sourceLayout = draft.sourceLayout,
                partKey = draft.partKey
            )
        }.getOrNull()
        if (identity == null) {
            _uiState.update { state ->
                val latest = state.bookIndexReview ?: return@update state
                if (latest.resumableSummary == null) state
                else state.copy(bookIndexReview = latest.copy(resumableSummary = null))
            }
            return
        }
        viewModelScope.launch {
            val resumable = repository.inspectResumableBookRegistration(
                pdfInfo = review.pdfInfo,
                bookKey = identity.bookKey,
                renderProfile = review.renderProfile
            )
            _uiState.update { state ->
                val latest = state.bookIndexReview ?: return@update state
                if (latest.pdfInfo.sha256 != review.pdfInfo.sha256 ||
                    latest.renderProfile != review.renderProfile
                ) {
                    return@update state
                }
                val uiSummary = resumable?.let {
                    ResumableConversionUiSummary(
                        validImagesCount = it.validImagesCount,
                        totalPages = it.totalPages,
                        lastFailedPdfPage = it.lastFailedPdfPage,
                        profile = it.profile
                    )
                }
                state.copy(bookIndexReview = latest.copy(resumableSummary = uiSummary))
            }
        }
    }

    fun registerBookImagesOnly() {
        if (_uiState.value.userRole == UserRole.LEARNER || _uiState.value.userRole == UserRole.PARENT) {
            _uiState.update {
                it.copy(alert = AlertMessage(
                    "غير مسموح بتسجيل الكتب",
                    "لا يمكن للمتعلم أو ولي الأمر إنشاء سجل كتاب أو تعديل مساحة المحتوى."
                ))
            }
            return
        }
        val review = _uiState.value.bookIndexReview ?: return
        if (!review.isRegistrationStage || _uiState.value.isBusy) return
        val draft = review.draft
        val errors = buildList {
            if (com.example.data.workspace.BookMetadataMapper.normalizeGradeKey(draft.gradeKey) == null) add("حدد الصف الدراسي")
            if (com.example.data.workspace.WorkspacePathContract.normalizeEditionYear(draft.editionKey) == null) add("أدخل سنة طبعة من أربعة أرقام")
            if (com.example.data.workspace.BookMetadataMapper.normalizeSubjectKey(draft.subjectKey) == null || draft.subjectName.isBlank()) add("حدد المادة")
            if (draft.sourceLayout == IndexSourceLayout.UNKNOWN) add("حدد بنية ملف المصدر")
            if (draft.sourceLayoutEvidence.isBlank()) add("أدخل سبب تصنيف بنية الملف")
            if (draft.sourceLayout == IndexSourceLayout.SINGLE_PART_FILE && draft.partKey !in setOf("P01", "P02")) {
                add("حدد الجزء الأول أو الثاني")
            }
            if (draft.sourceLayout == IndexSourceLayout.MERGED_PARTS_FILE && draft.partKey != "BOTH") {
                add("الملف المدمج يتطلب تحديد الكتاب الكامل (الجزأين)")
            }
            if (review.coverPreviewPath.isNullOrBlank() || !java.io.File(review.coverPreviewPath).isFile) {
                add("معاينة الغلاف غير متاحة؛ أعد اختيار ملف PDF")
            }
        }
        if (errors.isNotEmpty()) {
            _uiState.update {
                it.copy(alert = AlertMessage(
                    "بيانات تسجيل الكتاب غير مكتملة",
                    errors.joinToString("\n") { "• $it" }
                ))
            }
            return
        }
        bookRegistrationJob?.cancel()
        bookRegistrationJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    bookIndexReview = review.copy(conversionOutcome = null),
                    workspaceOperation = WorkspaceOperationProgress(
                        title = "تسجيل ${draft.bookTitle}",
                        stage = "التحقق من هوية الكتاب ومصدر PDF...",
                        percent = 5,
                        phaseLabel = "قراءة ملف PDF",
                        completedCount = 0,
                        totalCount = review.pdfInfo.totalPages,
                        remainingCount = review.pdfInfo.totalPages,
                        verificationStatus = "فحص الهوية وسلامة الملف",
                        canCancel = true
                    )
                )
            }
            try {
                val updatedWorkspace = repository.registerBookImagesOnly(
                    draft = draft,
                    pdfInfo = review.pdfInfo,
                    renderProfile = review.renderProfile,
                    onDetailedProgress = { progress ->
                        _uiState.update { state ->
                            state.copy(
                                workspaceOperation = WorkspaceOperationProgress(
                                    title = "تسجيل ${draft.bookTitle}",
                                    stage = progress.stageMessage,
                                    percent = progress.percent,
                                    phaseLabel = progress.phaseLabel,
                                    completedCount = progress.completedPages,
                                    totalCount = progress.totalPages,
                                    remainingCount = (progress.totalPages - progress.completedPages).coerceAtLeast(0),
                                    verificationStatus = progress.verificationStatus,
                                    canCancel = progress.percent < 85
                                )
                            )
                        }
                    }
                )
                val registeredBookKey = RoomBookIndexProjection.canonicalBookIdentity(
                    gradeKey = draft.gradeKey,
                    editionKey = draft.editionKey,
                    subjectKey = draft.subjectKey,
                    componentKey = draft.componentKey,
                    sourceLayout = draft.sourceLayout,
                    partKey = draft.partKey
                ).bookKey
                val updatedDiskBytes = repository.computeWorkspaceDiskBytes(updatedWorkspace.rootPath)
                _uiState.update {
                    val latestReview = it.bookIndexReview ?: review
                    it.copy(
                        workspace = updatedWorkspace,
                        selectedWorkspaceId = updatedWorkspace.workspaceId,
                        selectedBookKey = registeredBookKey,
                        activeWorkspaceDiskBytes = updatedDiskBytes,
                        bookIndexReview = latestReview.copy(
                            isRegistrationStage = false,
                            isRegistered = true,
                            discoveryError = null,
                            conversionOutcome = null,
                            resumableSummary = null
                        ),
                        toastMessage = "تم تسجيل الكتاب وحفظ الغلاف والصور في Room وWorkspace دون إنشاء فهرس أو دروس. يمكنك الآن بدء اكتشاف الفهرس يدوياً."
                    )
                }
            } catch (e: CancellationException) {
                val identity = runCatching {
                    RoomBookIndexProjection.canonicalBookIdentity(
                        gradeKey = draft.gradeKey,
                        editionKey = draft.editionKey,
                        subjectKey = draft.subjectKey,
                        componentKey = draft.componentKey,
                        sourceLayout = draft.sourceLayout,
                        partKey = draft.partKey
                    )
                }.getOrNull()
                val resumable = identity?.let {
                    repository.inspectResumableBookRegistration(review.pdfInfo, it.bookKey, review.renderProfile)
                }
                val completed = resumable?.validImagesCount ?: 0
                val total = review.pdfInfo.totalPages
                val remaining = (total - completed).coerceAtLeast(0)
                _uiState.update { state ->
                    val latest = state.bookIndexReview ?: return@update state
                    state.copy(
                        bookIndexReview = latest.copy(
                            resumableSummary = resumable?.let {
                                ResumableConversionUiSummary(it.validImagesCount, it.totalPages, it.lastFailedPdfPage, it.profile)
                            },
                            conversionOutcome = BookConversionOutcomeUiState(
                                failureKind = if (completed > 0) {
                                    com.example.data.workspace.PdfConversionFailureKind.PARTIAL_CONVERSION
                                } else {
                                    com.example.data.workspace.PdfConversionFailureKind.NONE_CONVERTED
                                },
                                title = "تم إيقاف عملية التحويل",
                                summary = if (completed > 0) {
                                    "تم الاحتفاظ بـ $completed صورة سليمة من أصل $total، وبقيت $remaining صفحة دون تحويل."
                                } else {
                                    "توقف التحويل قبل حفظ أي صفحة؛ لم تُعتمد أي تغييرات."
                                },
                                nextActionHint = if (completed > 0) {
                                    "اضغط «استكمال التحويل» لمتابعة الصفحات المتبقية دون إعادة الصفحات المكتملة."
                                } else {
                                    "يمكنك تعديل الجودة أو إعادة بدء التحويل عند الجاهزية."
                                },
                                completedPages = completed,
                                totalPages = total,
                                remainingPages = remaining,
                                failedPdfPage = null,
                                technicalDetails = e.message ?: "Cancelled by user"
                            )
                        )
                    )
                }
            } catch (e: com.example.data.workspace.PdfPageConversionException) {
                val outcomeTitle = when (e.failureKind) {
                    com.example.data.workspace.PdfConversionFailureKind.NONE_CONVERTED -> "لم يتم تحويل أي صفحة"
                    com.example.data.workspace.PdfConversionFailureKind.PARTIAL_CONVERSION -> "اكتمل التحويل جزئياً (${e.completedPages} من ${e.totalPages})"
                    com.example.data.workspace.PdfConversionFailureKind.VERIFICATION_FAILED -> "اكتمل التحويل لكن فشل التحقق من الصور"
                    com.example.data.workspace.PdfConversionFailureKind.ROOM_SAVE_FAILED -> "تم حفظ الصور وفشل تسجيل الكتاب في Room"
                }
                val nextHint = when (e.failureKind) {
                    com.example.data.workspace.PdfConversionFailureKind.NONE_CONVERTED ->
                        "جرّب اختيار جودة أقل (اقتصادي 120 DPI) أو تحقق من سلامة ملف PDF ثم أعد المحاولة."
                    com.example.data.workspace.PdfConversionFailureKind.PARTIAL_CONVERSION ->
                        "تم حفظ ${e.completedPages} صورة صالحة مؤقتاً. يمكنك استكمال الصفحات المتبقية أو تقليل الدقة."
                    com.example.data.workspace.PdfConversionFailureKind.VERIFICATION_FAILED ->
                        "أعد التحقق من الصور الناقصة أو أعد تحويلها دون فقد الصفحات السليمة."
                    com.example.data.workspace.PdfConversionFailureKind.ROOM_SAVE_FAILED ->
                        "الصور السليمة محفوظة مؤقتاً ولم تُعتمد بيانات ناقصة. اضغط «إعادة المحاولة» لحفظ سجل الكتاب في Room."
                }
                _uiState.update { state ->
                    val latest = state.bookIndexReview ?: return@update state
                    state.copy(
                        bookIndexReview = latest.copy(
                            conversionOutcome = BookConversionOutcomeUiState(
                                failureKind = e.failureKind,
                                title = outcomeTitle,
                                summary = e.userMessage,
                                nextActionHint = nextHint,
                                completedPages = e.completedPages,
                                totalPages = e.totalPages,
                                remainingPages = (e.totalPages - e.completedPages).coerceAtLeast(0),
                                failedPdfPage = e.failedPdfPage,
                                technicalDetails = e.technicalDetails
                            )
                        )
                    )
                }
                refreshResumableBookRegistrationSummary()
            } catch (e: Exception) {
                _uiState.update { state ->
                    val latest = state.bookIndexReview ?: return@update state
                    state.copy(
                        bookIndexReview = latest.copy(
                            conversionOutcome = BookConversionOutcomeUiState(
                                failureKind = com.example.data.workspace.PdfConversionFailureKind.NONE_CONVERTED,
                                title = "تعذر تسجيل الكتاب",
                                summary = e.message ?: "تعذر إتمام عملية تسجيل الكتاب وتحويل صوره.",
                                nextActionHint = "راجع بيانات الكتاب وإعدادات الدقة ثم أعد المحاولة.",
                                completedPages = 0,
                                totalPages = review.pdfInfo.totalPages,
                                remainingPages = review.pdfInfo.totalPages,
                                failedPdfPage = null,
                                technicalDetails = e.stackTraceToString().take(800)
                            )
                        )
                    )
                }
                refreshResumableBookRegistrationSummary()
            } finally {
                _uiState.update { it.copy(isBusy = false, workspaceOperation = null) }
            }
        }
    }

    fun selectBookIndexTemplate(templateId: String) {
        val template = BookIndexTemplate.BUILT_INS.firstOrNull { it.id == templateId } ?: return
        _uiState.update { state ->
            val current = state.bookIndexReview ?: return@update state
            state.copy(
                bookIndexReview = current.copy(
                    selectedTemplateId = template.id,
                    draft = current.draft.copy(selectedTemplateId = template.id)
                )
            )
        }
    }

    fun updateBookIndexDiscoveryHints(hints: String) {
        _uiState.update { state ->
            val current = state.bookIndexReview ?: return@update state
            state.copy(bookIndexReview = current.copy(discoveryHints = hints))
        }
    }

    private fun normalizeBookIndexPageDigits(raw: String): String = buildString {
        raw.forEach { char ->
            val asciiDigit = when (char) {
                in '0'..'9' -> char
                in '\u0660'..'\u0669' -> ('0'.code + char.code - '\u0660'.code).toChar()
                in '\u06F0'..'\u06F9' -> ('0'.code + char.code - '\u06F0'.code).toChar()
                else -> null
            }
            if (asciiDigit != null && length < 4) append(asciiDigit)
        }
    }

    fun updateBookIndexTocPageRange(startRaw: String, endRaw: String) {
        _uiState.update { state ->
            val current = state.bookIndexReview ?: return@update state
            val cleanStart = normalizeBookIndexPageDigits(startRaw)
            val cleanEnd = normalizeBookIndexPageDigits(endRaw)
            state.copy(
                bookIndexReview = current.copy(
                    tocPageStartInput = cleanStart,
                    tocPageEndInput = cleanEnd
                )
            )
        }
    }

    fun setPreserveConfirmedOnRegenerate(preserve: Boolean) {
        _uiState.update { state ->
            val current = state.bookIndexReview ?: return@update state
            state.copy(bookIndexReview = current.copy(preserveConfirmedOnRegenerate = preserve))
        }
    }

    fun runSelectedBookIndexTemplateDiscovery() {
        val current = _uiState.value.bookIndexReview ?: return
        if (current.isRegistrationStage || current.isRegistered) {
            _uiState.update {
                it.copy(bookIndexReview = current.copy(
                    discoveryError = if (current.isRegistrationStage) {
                        "سجل الكتاب واحفظ صوره أولاً. اكتشاف الفهرس خطوة مستقلة."
                    } else {
                        "تم حذف PDF بعد التسجيل. سيبدأ استخراج الفهرس من صور الأرشيف بعد إتاحة عارض الكتاب واختيار صفحات الفهرس."
                    }
                ))
            }
            return
        }
        val template = BookIndexTemplate.BUILT_INS.firstOrNull { it.id == current.selectedTemplateId }
            ?: BookIndexTemplate.BUILT_INS.last()
        val parsedRangeResult = parseTocPageRangeInputs(
            startRaw = current.tocPageStartInput,
            endRaw = current.tocPageEndInput,
            totalPages = current.pdfInfo.totalPages,
            maxPagesForAi = if (template.discoveryMethod == IndexDiscoveryMethod.AI_PROMPT) 20 else null
        )
        if (parsedRangeResult.isFailure) {
            _uiState.update {
                it.copy(
                    bookIndexReview = current.copy(
                        discoveryError = parsedRangeResult.exceptionOrNull()?.message
                    )
                )
            }
            return
        }
        val tocPageRange = parsedRangeResult.getOrNull()

        if (template.discoveryMethod == IndexDiscoveryMethod.AI_PROMPT) {
            retryBookIndexAiDiscovery(
                extraInstructions = current.discoveryHints,
                tocPageRange = tocPageRange,
                preserveConfirmed = current.preserveConfirmedOnRegenerate,
                templateId = template.id
            )
            return
        }

        val reviewerId = current.draft.reviewerId?.takeIf { it.isNotBlank() } ?: resolveReviewerIdentity()
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    bookIndexReview = current.copy(isDiscovering = true, discoveryError = null),
                    workspaceOperation = WorkspaceOperationProgress(
                        title = "تحليل الفهرس بالقالب المحلي",
                        stage = "استخراج وتحليل ${template.title}...",
                        percent = 40
                    )
                )
            }
            try {
                val (tocResult, auditPath) = repository.runDeterministicTocIndexDiscovery(
                    pdfInfo = current.pdfInfo,
                    templateId = template.id,
                    tocPageRange = tocPageRange,
                    reviewerId = reviewerId
                )
                _uiState.update { state ->
                    val latest = state.bookIndexReview ?: return@update state
                    val mergedDraft = BookIndexDraftEditor.mergeDiscoveredProposal(
                        existing = latest.draft,
                        incoming = tocResult.draft,
                        preserveConfirmedEdits = latest.preserveConfirmedOnRegenerate
                    ).copy(
                        selectedTemplateId = template.id,
                        discoveryMethod = IndexDiscoveryMethod.BUILT_IN_TEMPLATE
                    )
                    state.copy(
                        bookIndexReview = latest.copy(
                            draft = mergedDraft,
                            selectedTemplateId = template.id,
                            lastAuditReportPath = auditPath,
                            aiProviderLabel = "محلل القالب المحلي",
                            aiModel = tocResult.extractionMethod,
                            discoveryValidationIssues = emptyList(),
                            discoveryError = tocResult.warning,
                            isDiscovering = false
                        ),
                        toastMessage = if (tocResult.extractedLessonsCount > 0) {
                            "تم استخراج ${tocResult.extractedUnitsCount} وحدة و${tocResult.extractedLessonsCount} درساً للمراجعة"
                        } else {
                            "لم يُعثر على فهرس نصي في النطاق المحدد"
                        }
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { state ->
                    val latest = state.bookIndexReview ?: return@update state
                    state.copy(
                        bookIndexReview = latest.copy(
                            discoveryError = e.message ?: "تعذر تشغيل قالب تحليل الفهرس المحلي.",
                            isDiscovering = false
                        )
                    )
                }
            } finally {
                _uiState.update { state ->
                    state.copy(
                        isBusy = false,
                        workspaceOperation = null,
                        bookIndexReview = state.bookIndexReview?.copy(isDiscovering = false)
                    )
                }
            }
        }
    }

    private fun parseTocPageRangeInputs(
        startRaw: String,
        endRaw: String,
        totalPages: Int,
        maxPagesForAi: Int?
    ): Result<IntRange?> {
        val sTrim = normalizeBookIndexPageDigits(startRaw)
        val eTrim = normalizeBookIndexPageDigits(endRaw)
        if (totalPages < 2) {
            return Result.failure(
                IllegalArgumentException("لا توجد صفحات محتوى قابلة لاستخراج الفهرس؛ صفحة PDF الأولى مخصصة للغلاف.")
            )
        }
        if (sTrim.isEmpty() && eTrim.isEmpty()) return Result.success(null)
        val start = sTrim.toIntOrNull()
            ?: return Result.failure(IllegalArgumentException("أدخل رقم صفحة بداية الفهرس (2..$totalPages)."))
        val end = eTrim.ifEmpty { sTrim }.toIntOrNull()
            ?: return Result.failure(IllegalArgumentException("أدخل رقم صفحة نهاية الفهرس بشكل صحيح."))
        if (start < 2 || end < start || end > totalPages) {
            return Result.failure(
                IllegalArgumentException("نطاق صفحات الفهرس ($start–$end) يجب أن يكون ضمن 2..$totalPages؛ الصفحة 1 مخصصة للغلاف.")
            )
        }
        if (maxPagesForAi != null && (end - start + 1) > maxPagesForAi) {
            return Result.failure(
                IllegalArgumentException("نطاق صفحات الفهرس للذكاء الاصطناعي يجب ألا يتجاوز $maxPagesForAi صفحة في الطلب الواحد.")
            )
        }
        return Result.success(start..end)
    }

    fun retryBookIndexAiDiscovery(
        extraInstructions: String = _uiState.value.bookIndexReview?.discoveryHints.orEmpty(),
        tocPageRange: IntRange? = null,
        preserveConfirmed: Boolean = _uiState.value.bookIndexReview?.preserveConfirmedOnRegenerate ?: true,
        templateId: String = "ai_book_index_discovery"
    ) {
        val current = _uiState.value.bookIndexReview ?: return
        if (current.isRegistrationStage) {
            _uiState.update { it.copy(bookIndexReview = current.copy(discoveryError = "سجل الكتاب واحفظ صوره أولاً قبل طلب اكتشاف الفهرس.")) }
            return
        }
        if (current.isRegistered) {
            val snapshot = _uiState.value
            val registeredBook = snapshot.workspace?.books?.firstOrNull {
                it.sourceSha256.equals(current.draft.sourceSha256, ignoreCase = true) &&
                    it.sourceFileName == current.draft.sourceFileName
            }
            if (registeredBook == null) {
                _uiState.update { it.copy(bookIndexReview = current.copy(discoveryError = "تعذر العثور على سجل الكتاب المطابق في مساحة العمل الحالية.")) }
                return
            }
            val range: IntRange = if (tocPageRange != null) {
                tocPageRange
            } else {
                val parsedRange = parseTocPageRangeInputs(
                    current.tocPageStartInput, current.tocPageEndInput, current.pdfInfo.totalPages, maxPagesForAi = 20
                ).getOrElse { error ->
                    _uiState.update { it.copy(bookIndexReview = current.copy(discoveryError = error.message)) }
                    return
                }
                parsedRange ?: run {
                    _uiState.update { it.copy(bookIndexReview = current.copy(discoveryError = "احفظ نطاق صفحات الفهرس قبل إعادة الاكتشاف.")) }
                    return
                }
            }
            viewModelScope.launch {
                runRegisteredBookIndexAiDiscovery(registeredBook, range, extraInstructions, preserveConfirmed, templateId)
            }
            return
        }
        val snapshot = _uiState.value
        val resolvedRange = tocPageRange ?: parseTocPageRangeInputs(
            startRaw = current.tocPageStartInput,
            endRaw = current.tocPageEndInput,
            totalPages = current.pdfInfo.totalPages,
            maxPagesForAi = 20
        ).getOrElse { err ->
            _uiState.update {
                it.copy(bookIndexReview = current.copy(discoveryError = err.message))
            }
            return
        }
        val resolvedAiTarget = resolveIndexDiscoveryAiTarget(snapshot)
        if (resolvedAiTarget == null) {
            _uiState.update {
                it.copy(
                    bookIndexReview = current.copy(
                        discoveryError = "لا يوجد مزود AI أو مفتاح API مفعّل لإعادة الاكتشاف. أضف مفتاحاً من الإعدادات أولاً أو استخدم قالب الفهرس المحلي."
                    )
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    bookIndexReview = current.copy(isDiscovering = true, discoveryError = null),
                    workspaceOperation = WorkspaceOperationProgress(
                        title = "إعادة اكتشاف الفهرس بالذكاء الاصطناعي",
                        stage = "إرسال صفحات الفهرس إلى ${resolvedAiTarget.second}...",
                        percent = 25
                    )
                )
            }
            try {
                runDiscoveryAndOpenReview(
                    pdfInfo = current.pdfInfo,
                    providerType = resolvedAiTarget.first,
                    modelId = resolvedAiTarget.second,
                    profileId = resolvedAiTarget.third,
                    defaultReviewer = current.draft.reviewerId ?: resolveReviewerIdentity(),
                    extraInstructions = extraInstructions,
                    tocPageRange = resolvedRange,
                    preserveConfirmedEdits = preserveConfirmed,
                    templateId = templateId
                )
            } finally {
                _uiState.update { state ->
                    state.copy(
                        isBusy = false,
                        workspaceOperation = null,
                        bookIndexReview = state.bookIndexReview?.copy(isDiscovering = false)
                    )
                }
            }
        }
    }


    /** Opens an already-registered and indexed book in the index review/edit dialog without PDF splitting. */
    fun openRegisteredBookIndexEditor(book: BookRef) {
        val snapshot = _uiState.value
        if (snapshot.userRole != UserRole.ADMIN) {
            _uiState.update { it.copy(alert = AlertMessage("غير مسموح", "تعديل فهرس الكتب متاح لمسؤول المحتوى فقط.")) }
            return
        }
        val workspace = snapshot.workspace
        if (workspace == null || workspace.books.none { it.bookKey == book.bookKey }) {
            _uiState.update { it.copy(alert = AlertMessage("الكتاب غير متاح", "أعد تحديد مساحة العمل والكتاب قبل فتح محرر الفهرس.")) }
            return
        }
        if (com.example.data.workspace.UriIO.isContentUri(workspace.rootPath) || workspace.rootPath.startsWith("safroot::")) {
            _uiState.update {
                it.copy(
                    alert = AlertMessage(
                        "مساحة العمل غير محلية",
                        "تحرير الفهرس متاح لمساحات العمل المحلية المستوردة داخل التطبيق."
                    )
                )
            }
            return
        }
        val bookLessons = workspace.lessons
            .filter { it.bookKey == book.bookKey }
            .sortedWith(compareBy<LessonRef> { it.sortOrder }.thenBy { it.lessonKey })
        if (bookLessons.isEmpty()) {
            startRegisteredBookIndexDiscovery(book)
            return
        }
        val sourceName = book.sourceFileName?.takeIf { it.isNotBlank() }
        val sourceHash = book.sourceSha256?.takeIf { it.matches(Regex("(?i)^[a-f0-9]{64}$")) }
        val sourceLayout = runCatching { IndexSourceLayout.valueOf(book.sourceLayout) }.getOrNull()
        val subjectName = book.subjectName?.takeIf { it.isNotBlank() }
            ?: snapshot.curriculumSubjects[book.subjectKey.uppercase()].orEmpty()
        if (sourceName == null || sourceHash == null || sourceLayout == null ||
            book.totalPdfPages < 2 || subjectName.isBlank() || book.editionKey.isBlank() || book.partKey.isNullOrBlank()
        ) {
            _uiState.update {
                it.copy(
                    alert = AlertMessage(
                        "بيانات المصدر غير مكتملة",
                        "هذا الكتاب مستورد بنمط مجلد قديم دون بصمة مصدر كاملة، ولا يدعم تحرير الفهرس من الواجهة مباشرة."
                    )
                )
            }
            return
        }
        val defaultStatus = if (book.approvalStatus.equals("APPROVED", ignoreCase = true) && !book.requiresReview) {
            IndexAssignmentStatus.ASSIGNED
        } else {
            IndexAssignmentStatus.NEEDS_REVIEW
        }
        val unitsMeta = workspace.units
            .filter { it.bookKey == book.bookKey }
            .associateBy { it.unitKey }
        val unitDrafts = bookLessons
            .groupBy { it.unitKey }
            .entries
            .sortedWith(compareBy<Map.Entry<String, List<LessonRef>>> { unitsMeta[it.key]?.sortOrder ?: Int.MAX_VALUE }.thenBy { it.key })
            .map { (unitKey, unitLessons) ->
                val unitMeta = unitsMeta[unitKey]
                BookIndexUnitDraft(
                    unitKey = unitKey,
                    title = unitMeta?.title?.takeIf { it.isNotBlank() }
                        ?: unitLessons.firstOrNull()?.unitTitle.orEmpty().ifBlank { unitKey },
                    partKey = unitMeta?.partKey ?: unitLessons.firstOrNull()?.partKey ?: book.partKey,
                    proposedPartKey = unitMeta?.partKey ?: unitLessons.firstOrNull()?.partKey ?: book.partKey,
                    assignmentStatus = defaultStatus,
                    assignmentSource = IndexAssignmentSource.INDEX_EVIDENCE,
                    lessons = unitLessons.map { l ->
                        BookIndexLessonDraft(
                            lessonKey = l.lessonKey,
                            title = l.title,
                            printedPageStart = l.printedPageStart,
                            printedPageEnd = l.printedPageEnd,
                            pdfPageStart = l.pdfPageStart,
                            pdfPageEnd = l.pdfPageEnd,
                            assignmentStatus = defaultStatus,
                            assignmentSource = IndexAssignmentSource.INDEX_EVIDENCE
                        )
                    }
                )
            }
        val coverAbsPath = book.coverPath?.takeIf { it.isNotBlank() }?.let { rel ->
            java.io.File(workspace.rootPath, rel).takeIf { it.isFile }?.absolutePath
        }
        val pdfInfo = PdfBookInfo(sourceName, "", book.totalPdfPages, sourceHash)
        val draft = BookIndexIntakeDraft(
            sourceFileName = sourceName,
            sourceSha256 = sourceHash,
            totalPdfPages = book.totalPdfPages,
            bookTitle = book.title,
            gradeKey = workspace.gradeKey,
            gradeName = book.gradeName.ifBlank {
                snapshot.curriculumGrades[workspace.gradeKey.uppercase()].orEmpty()
                    .ifBlank { com.example.data.workspace.BookMetadataMapper.gradeDisplayName(workspace.gradeKey).orEmpty() }
            },
            subjectKey = book.subjectKey,
            subjectName = subjectName,
            componentKey = book.componentKey,
            sourceLayout = sourceLayout,
            sourceLayoutEvidence = book.sourceLayoutEvidence,
            partKey = book.partKey,
            offset = book.offset,
            selectedTemplateId = "ai_book_index_discovery",
            discoveryMethod = IndexDiscoveryMethod.AI_PROMPT,
            units = unitDrafts,
            reviewerConfirmed = !book.requiresReview && book.approvalStatus.equals("APPROVED", ignoreCase = true),
            reviewerId = resolveReviewerIdentity(),
            directImageNumbering = book.schemaVersion == "edu.book_index.v3",
            editionKey = book.editionKey
        )
        _uiState.update {
            it.copy(
                selectedBookKey = book.bookKey,
                bookIndexReview = BookIndexReviewUiState(
                    pdfInfo = pdfInfo,
                    draft = draft,
                    selectedTemplateId = "ai_book_index_discovery",
                    tocPageStartInput = book.tocPdfPageStart?.toString().orEmpty(),
                    tocPageEndInput = book.tocPdfPageEnd?.toString().orEmpty(),
                    coverPreviewPath = coverAbsPath,
                    isRegistered = true,
                    isRegistrationStage = false
                )
            )
        }
    }

    /** Starts AI index discovery for a registered book using its saved TOC image range. */
    fun startRegisteredBookIndexDiscovery(book: BookRef) {
        val snapshot = _uiState.value
        if (snapshot.userRole != UserRole.ADMIN) {
            _uiState.update { it.copy(alert = AlertMessage("غير مسموح", "اكتشاف فهرس الكتب متاح لمسؤول المحتوى فقط.")) }
            return
        }
        val workspace = snapshot.workspace
        if (workspace == null || workspace.books.none { it.bookKey == book.bookKey }) {
            _uiState.update { it.copy(alert = AlertMessage("الكتاب غير متاح", "أعد تحديد مساحة العمل والكتاب قبل بدء اكتشاف الفهرس.")) }
            return
        }
        val start = book.tocPdfPageStart
        val end = book.tocPdfPageEnd
        if (start == null || end == null || start < 2 || end < start || end > book.totalPdfPages || end - start + 1 > 20) {
            _uiState.update { it.copy(alert = AlertMessage("نطاق الفهرس غير جاهز", "احفظ نطاقاً متتابعاً صالحاً من صفحات الفهرس (بحد أقصى 20 صفحة) أولاً.")) }
            return
        }
        val sourceName = book.sourceFileName?.takeIf { it.isNotBlank() }
        val sourceHash = book.sourceSha256?.takeIf { it.matches(Regex("(?i)^[a-f0-9]{64}$")) }
        val sourceLayout = runCatching { IndexSourceLayout.valueOf(book.sourceLayout) }.getOrNull()
        val subjectName = book.subjectName?.takeIf { it.isNotBlank() }
            ?: snapshot.curriculumSubjects[book.subjectKey.uppercase()].orEmpty()
        if (sourceName == null || sourceHash == null || sourceLayout == null ||
            book.totalPdfPages < 2 || subjectName.isBlank() || book.editionKey.isBlank() || book.partKey.isNullOrBlank()
        ) {
            _uiState.update { it.copy(alert = AlertMessage("بيانات المصدر غير مكتملة", "سجل الكتاب لا يحتوي بيانات الهوية وبصمة المصدر وبنية الأجزاء اللازمة لربط مسودة الفهرس بالكتاب الصحيح.")) }
            return
        }
        val pdfInfo = PdfBookInfo(sourceName, "", book.totalPdfPages, sourceHash)
        val draft = BookIndexIntakeDraft(
            sourceFileName = sourceName,
            sourceSha256 = sourceHash,
            totalPdfPages = book.totalPdfPages,
            bookTitle = book.title,
            gradeKey = workspace.gradeKey,
            gradeName = book.gradeName.ifBlank { com.example.data.workspace.BookMetadataMapper.gradeDisplayName(workspace.gradeKey).orEmpty() },
            subjectKey = book.subjectKey,
            subjectName = subjectName,
            componentKey = book.componentKey,
            sourceLayout = sourceLayout,
            sourceLayoutEvidence = book.sourceLayoutEvidence,
            partKey = book.partKey,
            offset = book.offset,
            selectedTemplateId = "ai_book_index_discovery",
            discoveryMethod = IndexDiscoveryMethod.AI_PROMPT,
            reviewerId = resolveReviewerIdentity(),
            editionKey = book.editionKey
        )
        val review = BookIndexReviewUiState(
            pdfInfo = pdfInfo,
            draft = draft,
            selectedTemplateId = "ai_book_index_discovery",
            tocPageStartInput = start.toString(),
            tocPageEndInput = end.toString(),
            isRegistered = true,
            isRegistrationStage = false
        )
        _uiState.update { it.copy(bookIndexReview = review) }
        viewModelScope.launch {
            runRegisteredBookIndexAiDiscovery(book, start..end, "", true, "ai_book_index_discovery")
        }
    }

    /** This path deliberately has no PDF/OCR fallback: only selected archive images are evidence. */
    private suspend fun runRegisteredBookIndexAiDiscovery(
        book: BookRef,
        tocPageRange: IntRange,
        extraInstructions: String,
        preserveConfirmedEdits: Boolean,
        templateId: String
    ) {
        val initial = _uiState.value
        val existingReview = initial.bookIndexReview ?: return
        val workspace = initial.workspace ?: return
        val target = resolveIndexDiscoveryAiTarget(initial)
        if (target == null) {
            _uiState.update { state -> state.copy(bookIndexReview = state.bookIndexReview?.copy(
                discoveryError = "لا يوجد مزود AI ومفتاح API مفعّل. أضف مفتاحاً صالحاً من الإعدادات ثم أعد المحاولة.",
                isDiscovering = false
            )) }
            return
        }
        val sourceName = book.sourceFileName.orEmpty()
        val sourceHash = book.sourceSha256.orEmpty()
        val pdfInfo = existingReview.pdfInfo
        _uiState.update { state -> state.copy(
            isBusy = true,
            bookIndexReview = state.bookIndexReview?.copy(isDiscovering = true, discoveryError = null),
            workspaceOperation = WorkspaceOperationProgress(
                title = "اكتشاف فهرس " + book.title + " من صور الأرشيف",
                stage = "تجهيز نطاق صفحات الفهرس المحدد...",
                percent = 8
            )
        ) }
        try {
            val generated = repository.discoverBookIndexFromWorkspaceImages(
                workspaceId = workspace.workspaceId,
                sourceFileName = sourceName,
                sourcePdfSha256 = sourceHash,
                totalPdfPages = book.totalPdfPages,
                workspaceRoot = workspace.rootPath,
                bookRelativePath = book.relativePath,
                tocPageRange = tocPageRange,
                providers = initial.providers,
                selectedProvider = target.first,
                selectedModelId = target.second,
                selectedProfileId = target.third,
                catalogModels = initial.aiModelCatalog,
                extraInstructions = extraInstructions,
                templateId = templateId,
                onProgress = { percent, stage ->
                    _uiState.update { state -> state.copy(workspaceOperation = WorkspaceOperationProgress(
                        title = "اكتشاف فهرس " + book.title + " من صور الأرشيف",
                        stage = stage,
                        percent = percent
                    )) }
                }
            )
            val parsed = runCatching { BookIndexAiResponseParser.parse(generated.text, pdfInfo) }
            val audit = BookIndexDiscoveryAuditRecord(
                recordId = "audit-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().take(6),
                createdAt = java.time.Instant.now().toString(),
                templateId = generated.templateId.ifBlank { templateId },
                templateVersion = generated.templateVersion,
                discoveryMethod = IndexDiscoveryMethod.AI_PROMPT.name,
                sourceFileName = sourceName,
                sourceSha256 = sourceHash,
                totalPdfPages = book.totalPdfPages,
                tocPageRange = tocPageRange.first.toString() + "-" + tocPageRange.last,
                providerLabel = generated.providerLabel,
                model = generated.model,
                promptHash = generated.promptUsed.takeIf { it.isNotBlank() }?.let { RoomBookIndexProjection.sha256Hex(it) }.orEmpty(),
                responseSchemaHash = generated.responseSchemaHash.ifBlank { RoomBookIndexProjection.sha256Hex(BookIndexPromptTemplate.responseSchemaJson) },
                requestFingerprint = generated.requestFingerprint,
                rawResponse = generated.text,
                validationIssues = generated.validationIssues,
                parseSuccess = parsed.isSuccess,
                parseError = parsed.exceptionOrNull()?.message
            )
            val auditPath = repository.saveBookIndexDiscoveryAudit(audit)
            if (parsed.isFailure) {
                val parseError = parsed.exceptionOrNull()?.message ?: "استجابة JSON غير صالحة"
                _uiState.update { state -> state.copy(bookIndexReview = state.bookIndexReview?.copy(
                    discoveryError = "تعذر تحويل استجابة AI إلى مسودة فهرس: " + parseError,
                    discoveryValidationIssues = generated.validationIssues,
                    lastAuditReportPath = auditPath,
                    aiProviderLabel = generated.providerLabel,
                    aiModel = generated.model,
                    isDiscovering = false
                )) }
                return
            }
            val sourceLayout = IndexSourceLayout.valueOf(book.sourceLayout)
            val canonicalSubjectName = book.subjectName?.takeIf { it.isNotBlank() }
                ?: initial.curriculumSubjects[book.subjectKey.uppercase()].orEmpty()
            val canonicalDraft = parsed.getOrThrow().copy(
                sourceFileName = sourceName,
                sourceSha256 = sourceHash,
                totalPdfPages = book.totalPdfPages,
                bookTitle = book.title,
                gradeKey = workspace.gradeKey,
                gradeName = book.gradeName.ifBlank { com.example.data.workspace.BookMetadataMapper.gradeDisplayName(workspace.gradeKey).orEmpty() },
                subjectKey = book.subjectKey,
                subjectName = canonicalSubjectName,
                componentKey = book.componentKey,
                sourceLayout = sourceLayout,
                sourceLayoutEvidence = book.sourceLayoutEvidence,
                partKey = book.partKey,
                offset = book.offset,
                editionKey = book.editionKey,
                selectedTemplateId = templateId,
                discoveryMethod = IndexDiscoveryMethod.AI_PROMPT,
                reviewerId = existingReview.draft.reviewerId ?: resolveReviewerIdentity(),
                reviewerConfirmed = false
            )
            val merged = if (existingReview.draft.units.isNotEmpty()) {
                BookIndexDraftEditor.mergeDiscoveredProposal(
                    existing = existingReview.draft,
                    incoming = canonicalDraft,
                    preserveConfirmedEdits = preserveConfirmedEdits
                )
            } else canonicalDraft
            val finalDraft = merged.copy(
                sourceFileName = sourceName,
                sourceSha256 = sourceHash,
                totalPdfPages = book.totalPdfPages,
                bookTitle = book.title,
                gradeKey = workspace.gradeKey,
                gradeName = book.gradeName.ifBlank { com.example.data.workspace.BookMetadataMapper.gradeDisplayName(workspace.gradeKey).orEmpty() },
                subjectKey = book.subjectKey,
                subjectName = canonicalSubjectName,
                componentKey = book.componentKey,
                sourceLayout = sourceLayout,
                sourceLayoutEvidence = book.sourceLayoutEvidence,
                partKey = book.partKey,
                offset = book.offset,
                editionKey = book.editionKey,
                reviewerConfirmed = false
            )
            _uiState.update { state -> state.copy(
                bookIndexReview = state.bookIndexReview?.copy(
                    pdfInfo = pdfInfo,
                    draft = finalDraft,
                    selectedTemplateId = templateId,
                    lastAuditReportPath = auditPath,
                    aiProviderLabel = generated.providerLabel,
                    aiModel = generated.model,
                    discoveryValidationIssues = generated.validationIssues,
                    discoveryError = null,
                    isDiscovering = false
                ),
                toastMessage = "تم استخراج مسودة الفهرس من صور الأرشيف؛ راجعها قبل الاعتماد"
            ) }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            _uiState.update { state -> state.copy(bookIndexReview = state.bookIndexReview?.copy(
                discoveryError = error.message ?: "تعذر اكتشاف الفهرس من صور الأرشيف.",
                isDiscovering = false
            )) }
        } finally {
            _uiState.update { state -> state.copy(
                isBusy = false,
                workspaceOperation = null,
                bookIndexReview = state.bookIndexReview?.copy(isDiscovering = false)
            ) }
        }
    }

    private suspend fun runDiscoveryAndOpenReview(
        pdfInfo: PdfBookInfo,
        providerType: ProviderType,
        modelId: String,
        profileId: String,
        defaultReviewer: String,
        extraInstructions: String = "",
        tocPageRange: IntRange? = null,
        preserveConfirmedEdits: Boolean = true,
        templateId: String = "ai_book_index_discovery"
    ) {
        val snapshot = _uiState.value
        val existingReview = snapshot.bookIndexReview
        val discoveryOutcome = runCatching {
            repository.discoverBookIndexFromPdf(
                pdfInfo = pdfInfo,
                providers = snapshot.providers,
                selectedProvider = providerType,
                selectedModelId = modelId,
                selectedProfileId = profileId,
                catalogModels = snapshot.aiModelCatalog,
                extraInstructions = extraInstructions,
                tocPageRange = tocPageRange,
                templateId = templateId,
                onProgress = { pct, stage ->
                    _uiState.update { state ->
                        state.copy(
                            workspaceOperation = WorkspaceOperationProgress(
                                title = "اكتشاف فهرس الكتاب (${pdfInfo.fileName})",
                                stage = stage,
                                percent = pct
                            )
                        )
                    }
                }
            )
        }
        if (discoveryOutcome.isFailure) {
            val errMsg = discoveryOutcome.exceptionOrNull()?.message ?: "تعذر إتمام الاكتشاف بالذكاء الاصطناعي"
            val offlineFallback = if (existingReview == null) {
                runCatching {
                    repository.runDeterministicTocIndexDiscovery(
                        pdfInfo = pdfInfo,
                        templateId = "table_of_contents",
                        tocPageRange = tocPageRange,
                        reviewerId = defaultReviewer
                    )
                }.getOrNull()
            } else null
            val fallbackDraft = existingReview?.draft
                ?: enrichOfflineDraftWithActiveGrade(
                    offlineFallback?.first?.draft ?: BookIndexIntakeDraft(
                        sourceFileName = pdfInfo.fileName,
                        sourceSha256 = pdfInfo.sha256,
                        totalPdfPages = pdfInfo.totalPages,
                        bookTitle = pdfInfo.fileName.removeSuffix(".pdf").removeSuffix(".PDF"),
                        gradeKey = "",
                        subjectKey = "",
                        subjectName = "",
                        selectedTemplateId = "table_of_contents",
                        discoveryMethod = IndexDiscoveryMethod.BUILT_IN_TEMPLATE,
                        reviewerId = defaultReviewer
                    )
                )
            _uiState.update {
                it.copy(
                    bookIndexReview = (existingReview ?: BookIndexReviewUiState(
                        pdfInfo = pdfInfo,
                        draft = fallbackDraft
                    )).copy(
                        pdfInfo = pdfInfo,
                        draft = fallbackDraft,
                        selectedTemplateId = offlineFallback?.let { "table_of_contents" } ?: templateId,
                        lastAuditReportPath = offlineFallback?.second ?: existingReview?.lastAuditReportPath,
                        aiProviderLabel = offlineFallback?.let { "تحليل PDF/OCR المحلي" } ?: existingReview?.aiProviderLabel,
                        aiModel = offlineFallback?.first?.extractionMethod ?: existingReview?.aiModel,
                        discoveryError = "تعذر الاكتشاف عبر AI: $errMsg — " +
                            if (offlineFallback != null && offlineFallback.first.extractedLessonsCount > 0) {
                                "تم تشغيل التحليل المحلي/OCR تلقائياً واستخراج ${offlineFallback.first.extractedUnitsCount} وحدة و${offlineFallback.first.extractedLessonsCount} درساً."
                            } else {
                                "حدّد نطاق صفحات الفهرس لتشغيل التحليل المحلي/OCR أو راجع بيانات الكتاب قبل الاعتماد."
                            },
                        isDiscovering = false
                    )
                )
            }
            return
        }

        val generated = discoveryOutcome.getOrThrow()
        val parsed = runCatching {
            BookIndexAiResponseParser.parse(generated.text, pdfInfo)
        }.map { draft ->
            draft.copy(
                selectedTemplateId = templateId,
                reviewerId = draft.reviewerId ?: defaultReviewer,
                reviewerConfirmed = false
            )
        }
        val auditRecord = BookIndexDiscoveryAuditRecord(
            recordId = "audit-${System.currentTimeMillis()}-${java.util.UUID.randomUUID().toString().take(6)}",
            createdAt = java.time.Instant.now().toString(),
            templateId = generated.templateId.ifBlank { templateId },
            templateVersion = generated.templateVersion,
            discoveryMethod = IndexDiscoveryMethod.AI_PROMPT.name,
            sourceFileName = pdfInfo.fileName,
            sourceSha256 = pdfInfo.sha256,
            totalPdfPages = pdfInfo.totalPages,
            tocPageRange = tocPageRange?.let { "${it.first}-${it.last}" },
            providerLabel = generated.providerLabel,
            model = generated.model,
            promptHash = generated.promptUsed.takeIf { it.isNotBlank() }?.let {
                com.example.data.workspace.RoomBookIndexProjection.sha256Hex(it)
            }.orEmpty(),
            responseSchemaHash = generated.responseSchemaHash.ifBlank {
                com.example.data.workspace.RoomBookIndexProjection.sha256Hex(BookIndexPromptTemplate.responseSchemaJson)
            },
            requestFingerprint = generated.requestFingerprint,
            rawResponse = generated.text,
            validationIssues = generated.validationIssues,
            parseSuccess = parsed.isSuccess,
            parseError = parsed.exceptionOrNull()?.message
        )
        val auditPath = repository.saveBookIndexDiscoveryAudit(auditRecord)

        if (parsed.isSuccess) {
            val parsedDraft = parsed.getOrThrow()
            val finalDraft = if (existingReview != null) {
                BookIndexDraftEditor.mergeDiscoveredProposal(
                    existing = existingReview.draft,
                    incoming = parsedDraft,
                    preserveConfirmedEdits = preserveConfirmedEdits
                )
            } else {
                parsedDraft
            }
            _uiState.update {
                it.copy(
                    providers = repository.loadProviders(),
                    bookIndexReview = (existingReview ?: BookIndexReviewUiState(
                        pdfInfo = pdfInfo,
                        draft = finalDraft
                    )).copy(
                        pdfInfo = pdfInfo,
                        draft = finalDraft,
                        selectedTemplateId = templateId,
                        lastAuditReportPath = auditPath,
                        aiProviderLabel = generated.providerLabel,
                        aiModel = generated.model,
                        discoveryValidationIssues = generated.validationIssues,
                        discoveryError = null,
                        isDiscovering = false
                    ),
                    toastMessage = "تم استلام مسودة الفهرس للمراجعة"
                )
            }
        } else {
            val parseError = parsed.exceptionOrNull()?.message ?: "استجابة JSON غير مكتملة"
            val offlineFallback = if (existingReview == null) {
                runCatching {
                    repository.runDeterministicTocIndexDiscovery(
                        pdfInfo = pdfInfo,
                        templateId = "table_of_contents",
                        tocPageRange = tocPageRange,
                        reviewerId = defaultReviewer
                    )
                }.getOrNull()
            } else null
            val fallbackDraft = existingReview?.draft
                ?: enrichOfflineDraftWithActiveGrade(
                    offlineFallback?.first?.draft ?: BookIndexIntakeDraft(
                        sourceFileName = pdfInfo.fileName,
                        sourceSha256 = pdfInfo.sha256,
                        totalPdfPages = pdfInfo.totalPages,
                        bookTitle = pdfInfo.fileName.removeSuffix(".pdf").removeSuffix(".PDF"),
                        gradeKey = "",
                        subjectKey = "",
                        subjectName = "",
                        selectedTemplateId = "table_of_contents",
                        discoveryMethod = IndexDiscoveryMethod.BUILT_IN_TEMPLATE,
                        reviewerId = defaultReviewer
                    )
                )
            _uiState.update {
                it.copy(
                    providers = repository.loadProviders(),
                    bookIndexReview = (existingReview ?: BookIndexReviewUiState(
                        pdfInfo = pdfInfo,
                        draft = fallbackDraft
                    )).copy(
                        pdfInfo = pdfInfo,
                        draft = fallbackDraft.copy(
                            reviewNotes = (fallbackDraft.reviewNotes + "\n" + generated.text.take(400)).trim()
                        ),
                        selectedTemplateId = offlineFallback?.let { "table_of_contents" } ?: templateId,
                        lastAuditReportPath = offlineFallback?.second ?: auditPath,
                        aiProviderLabel = generated.providerLabel,
                        aiModel = generated.model,
                        discoveryValidationIssues = generated.validationIssues,
                        discoveryError = "تعذر تحليل مخرجات AI ($parseError)؛ فُعّل مسار تحليل PDF/OCR المحلي للمراجعة.",
                        isDiscovering = false
                    )
                )
            }
        }
    }


    fun refreshCurriculumCatalog() {
        viewModelScope.launch {
            runCatching {
                loadCurriculumCatalogBundle()
            }.onSuccess { bundle ->
                applyCatalogBundle(bundle)
            }.onFailure { error ->
                Log.e(TAG, "Failed to load Room curriculum catalog", error)
                _uiState.update {
                    it.copy(alert = AlertMessage(
                        "تعذر تحميل كتالوج المواد والأقسام",
                        error.message ?: "تعذر قراءة بيانات الكتالوج من Room."
                    ))
                }
            }
        }
    }

    private fun applyCatalogBundle(bundle: CurriculumCatalogBundle, toast: String? = null, alert: AlertMessage? = null) {
        _uiState.update {
            it.copy(
                curriculumGrades = bundle.grades,
                curriculumSubjects = bundle.subjects,
                curriculumTerms = bundle.terms,
                curriculumAllGrades = bundle.allGrades,
                curriculumAllSubjects = bundle.allSubjects,
                curriculumAllTerms = bundle.allTerms,
                curriculumGradeSubjects = bundle.gradeSubjects,
                curriculumSubjectGrades = bundle.subjectGrades,
                curriculumGradeTerms = bundle.gradeTerms,
                curriculumComponentsBySubject = bundle.components,
                curriculumAllComponentsBySubject = bundle.allComponents,
                toastMessage = toast ?: it.toastMessage,
                alert = alert ?: it.alert
            )
        }
    }

    private suspend fun loadCurriculumCatalogBundle(): CurriculumCatalogBundle {
        val grades = repository.loadCurriculumGrades()
        val subjects = repository.loadCurriculumSubjects()
        val terms = repository.loadCurriculumTerms()
        val allGrades = repository.loadAllCurriculumEntries("GRADE").map {
            CurriculumCatalogEntryItem(it.kind, it.catalogKey, it.displayName, it.isEnabled, it.isBuiltIn)
        }
        val allSubjects = repository.loadAllCurriculumEntries("SUBJECT").map {
            CurriculumCatalogEntryItem(it.kind, it.catalogKey, it.displayName, it.isEnabled, it.isBuiltIn)
        }
        val allTerms = repository.loadAllCurriculumEntries("TERM").map {
            CurriculumCatalogEntryItem(it.kind, it.catalogKey, it.displayName, it.isEnabled, it.isBuiltIn)
        }
        val allSubjectKeys = (subjects.keys + allSubjects.map { it.key }).toSet()
        val gradeSubjects = repository.loadCurriculumGradeSubjectsMap()
        val subjectGrades = repository.loadCurriculumSubjectGradesMap()
        val gradeTerms = repository.loadCurriculumGradeTermsMap()
        val components = repository.loadCurriculumComponentsBySubject(allSubjectKeys)
        val allComponents = repository.loadAllCurriculumComponentsBySubject(allSubjectKeys)
        return CurriculumCatalogBundle(
            grades = grades,
            subjects = subjects,
            terms = terms,
            allGrades = allGrades,
            allSubjects = allSubjects,
            allTerms = allTerms,
            gradeSubjects = gradeSubjects,
            subjectGrades = subjectGrades,
            gradeTerms = gradeTerms,
            components = components,
            allComponents = allComponents
        )
    }

    private data class CurriculumCatalogBundle(
        val grades: Map<String, String>,
        val subjects: Map<String, String>,
        val terms: Map<String, String>,
        val allGrades: List<CurriculumCatalogEntryItem>,
        val allSubjects: List<CurriculumCatalogEntryItem>,
        val allTerms: List<CurriculumCatalogEntryItem>,
        val gradeSubjects: Map<String, Set<String>>,
        val subjectGrades: Map<String, Set<String>>,
        val gradeTerms: Map<String, Set<String>>,
        val components: Map<String, Map<String, String>>,
        val allComponents: Map<String, List<CurriculumComponentOption>>
    )

    fun activateOrAddClassroom(
        gradeKey: String?,
        displayName: String,
        termKeys: Set<String> = setOf("TERM_1", "TERM_2"),
        createWorkspace: Boolean = true
    ) {
        viewModelScope.launch {
            runCatching {
                val created = repository.activateOrAddClassroom(gradeKey, displayName, termKeys, createWorkspace)
                created to loadCurriculumCatalogBundle()
            }.onSuccess { (created, bundle) ->
                if (created != null) {
                    _uiState.update { state ->
                        state.copy(
                            selectedWorkspaceId = created.workspaceId,
                            selectedBookKey = "",
                            selectedLesson = null
                        )
                    }
                }
                applyCatalogBundle(bundle, toast = "تمت إضافة الصف «${displayName.trim()}» وحفظه في قاعدة البيانات")
            }.onFailure { error ->
                _uiState.update { it.copy(alert = AlertMessage("تعذر إضافة الصف", error.message ?: "تحقق من بيانات الصف وأعد المحاولة.")) }
            }
        }
    }

    fun addCurriculumGrade(gradeKey: String, displayName: String, termKeys: Set<String> = setOf("TERM_1", "TERM_2")) {
        viewModelScope.launch {
            runCatching {
                repository.addCurriculumGrade(gradeKey, displayName, termKeys)
                loadCurriculumCatalogBundle()
            }.onSuccess { bundle ->
                applyCatalogBundle(bundle, toast = "تمت إضافة الصف «${displayName.trim()}»")
            }.onFailure { error ->
                _uiState.update { it.copy(alert = AlertMessage("تعذر إضافة الصف", error.message ?: "تحقق من رمز الصف واسمه.")) }
            }
        }
    }

    fun updateCurriculumGrade(gradeKey: String, displayName: String, enabled: Boolean, termKeys: Set<String>) {
        viewModelScope.launch {
            runCatching {
                repository.updateCurriculumGrade(gradeKey, displayName, enabled, termKeys)
                loadCurriculumCatalogBundle()
            }.onSuccess { bundle ->
                applyCatalogBundle(bundle, toast = "تم تحديث بيانات الصف «${displayName.trim()}»")
            }.onFailure { error ->
                _uiState.update { it.copy(alert = AlertMessage("تعذر تحديث الصف", error.message ?: "تحقق من البيانات وأعد المحاولة.")) }
            }
        }
    }

    fun deleteOrDisableCurriculumGrade(gradeKey: String) {
        viewModelScope.launch {
            runCatching {
                val hardDeleted = repository.deleteOrDisableCurriculumGrade(gradeKey)
                hardDeleted to loadCurriculumCatalogBundle()
            }.onSuccess { (hardDeleted, bundle) ->
                val message = if (hardDeleted) {
                    "تمت إزالة الصف من الواجهة لعدم وجود كتب أو طلاب مرتبطين به."
                } else {
                    "الصف مرتبط بكتب أو طلاب؛ تم تعطيله بدلاً من الحذف للحفاظ على سلامة البيانات."
                }
                applyCatalogBundle(bundle, toast = message)
            }.onFailure { error ->
                _uiState.update { it.copy(alert = AlertMessage("تعذر حذف أو تعطيل الصف", error.message ?: "حدث خطأ أثناء التحديث.")) }
            }
        }
    }

    fun addCurriculumTerm(termKey: String, displayName: String) {
        viewModelScope.launch {
            runCatching {
                repository.addCurriculumTerm(termKey, displayName)
                loadCurriculumCatalogBundle()
            }.onSuccess { bundle ->
                applyCatalogBundle(bundle, toast = "تمت إضافة الفصل الدراسي «${displayName.trim()}»")
            }.onFailure { error ->
                _uiState.update { it.copy(alert = AlertMessage("تعذر إضافة الفصل الدراسي", error.message ?: "تحقق من الرمز والاسم.")) }
            }
        }
    }

    fun updateCurriculumTerm(termKey: String, displayName: String, enabled: Boolean) {
        viewModelScope.launch {
            runCatching {
                repository.updateCurriculumTerm(termKey, displayName, enabled)
                loadCurriculumCatalogBundle()
            }.onSuccess { bundle ->
                applyCatalogBundle(bundle, toast = "تم تحديث الفصل الدراسي «${displayName.trim()}»")
            }.onFailure { error ->
                _uiState.update { it.copy(alert = AlertMessage("تعذر تحديث الفصل الدراسي", error.message ?: "تحقق من الاسم وأعد المحاولة.")) }
            }
        }
    }

    fun deleteOrDisableCurriculumTerm(termKey: String) {
        viewModelScope.launch {
            runCatching {
                val hardDeleted = repository.deleteOrDisableCurriculumTerm(termKey)
                hardDeleted to loadCurriculumCatalogBundle()
            }.onSuccess { (hardDeleted, bundle) ->
                val message = if (hardDeleted) {
                    "تم حذف الفصل الدراسي نهائياً."
                } else {
                    "الفصل الدراسي مرتبط بكتب؛ تم تعطيله بدلاً من الحذف للحفاظ على سلامة البيانات."
                }
                applyCatalogBundle(bundle, toast = message)
            }.onFailure { error ->
                _uiState.update { it.copy(alert = AlertMessage("تعذر حذف أو تعطيل الفصل الدراسي", error.message ?: "حدث خطأ أثناء التحديث.")) }
            }
        }
    }

    fun addCurriculumSubject(subjectKey: String, displayName: String, gradeKeys: Set<String>) {
        viewModelScope.launch {
            runCatching {
                repository.addCurriculumSubject(subjectKey, displayName, gradeKeys)
                loadCurriculumCatalogBundle()
            }.onSuccess { bundle ->
                applyCatalogBundle(bundle, toast = "تمت إضافة المادة «${displayName.trim()}»")
            }.onFailure { error ->
                _uiState.update { it.copy(alert = AlertMessage("تعذر إضافة المادة", error.message ?: "تحقق من رمز المادة واسمها.")) }
            }
        }
    }

    fun updateCurriculumSubject(subjectKey: String, displayName: String, enabled: Boolean, gradeKeys: Set<String>) {
        viewModelScope.launch {
            runCatching {
                repository.updateCurriculumSubject(subjectKey, displayName, enabled, gradeKeys)
                loadCurriculumCatalogBundle()
            }.onSuccess { bundle ->
                applyCatalogBundle(bundle, toast = "تم تحديث المادة «${displayName.trim()}»")
            }.onFailure { error ->
                _uiState.update { it.copy(alert = AlertMessage("تعذر تحديث المادة", error.message ?: "تحقق من البيانات وأعد المحاولة.")) }
            }
        }
    }

    fun deleteOrDisableCurriculumSubject(subjectKey: String) {
        viewModelScope.launch {
            runCatching {
                val hardDeleted = repository.deleteOrDisableCurriculumSubject(subjectKey)
                hardDeleted to loadCurriculumCatalogBundle()
            }.onSuccess { (hardDeleted, bundle) ->
                val message = if (hardDeleted) {
                    "تم حذف المادة نهائياً لعدم وجود كتب مرتبطة بها."
                } else {
                    "المادة مرتبطة بكتب؛ تم تعطيلها بدلاً من الحذف للحفاظ على سلامة البيانات."
                }
                applyCatalogBundle(bundle, toast = message)
            }.onFailure { error ->
                _uiState.update { it.copy(alert = AlertMessage("تعذر حذف أو تعطيل المادة", error.message ?: "حدث خطأ أثناء التحديث.")) }
            }
        }
    }

    fun registerCurriculumComponent(subjectKey: String, componentKey: String, displayName: String) {
        viewModelScope.launch {
            runCatching {
                repository.registerCurriculumComponent(subjectKey, componentKey, displayName)
                loadCurriculumCatalogBundle()
            }.onSuccess { bundle ->
                applyCatalogBundle(
                    bundle,
                    toast = "تم تسجيل قسم «${displayName.trim()}»"
                )
            }.onFailure { error ->
                _uiState.update {
                    it.copy(alert = AlertMessage(
                        "تعذر تسجيل قسم المادة",
                        error.message ?: "تحقق من رمز القسم واسمه وارتباطه بالمادة."
                    ))
                }
            }
        }
    }

    fun renameCurriculumComponent(componentKey: String, newDisplayName: String) {
        viewModelScope.launch {
            runCatching {
                repository.renameCurriculumComponent(componentKey, newDisplayName)
                loadCurriculumCatalogBundle()
            }.onSuccess { bundle ->
                applyCatalogBundle(bundle, toast = "تم تحديث اسم القسم إلى «${newDisplayName.trim()}» ✓")
            }.onFailure { error ->
                _uiState.update {
                    it.copy(alert = AlertMessage(
                        "تعذر تعديل اسم القسم",
                        error.message ?: "تحقق من الاسم الجديد ثم أعد المحاولة."
                    ))
                }
            }
        }
    }

    fun setCurriculumComponentEnabled(componentKey: String, enabled: Boolean) {
        viewModelScope.launch {
            runCatching {
                repository.setCurriculumComponentEnabled(componentKey, enabled)
                loadCurriculumCatalogBundle()
            }.onSuccess { bundle ->
                applyCatalogBundle(
                    bundle,
                    toast = if (enabled) "تم تفعيل القسم ✓" else "تم تعطيل القسم من الاختيارات الجديدة"
                )
            }.onFailure { error ->
                _uiState.update {
                    it.copy(alert = AlertMessage(
                        "تعذر تحديث حالة القسم",
                        error.message ?: "حدث خطأ أثناء تحديث الكتالوج."
                    ))
                }
            }
        }
    }

    fun unlinkOrDisableSubjectComponent(subjectKey: String, componentKey: String) {
        viewModelScope.launch {
            runCatching {
                val hardRemoved = repository.unlinkOrDisableSubjectComponent(subjectKey, componentKey)
                hardRemoved to loadCurriculumCatalogBundle()
            }.onSuccess { (hardRemoved, bundle) ->
                val message = if (hardRemoved) {
                    "تم فصل القسم وحذفه (إن لم يعد مستخدماً) بنجاح."
                } else {
                    "القسم مرتبط بكتب؛ تم تعطيله بدلاً من الحذف للحفاظ على سلامة البيانات."
                }
                applyCatalogBundle(bundle, toast = message)
            }.onFailure { error ->
                _uiState.update {
                    it.copy(alert = AlertMessage(
                        "تعذر فصل أو تعطيل القسم",
                        error.message ?: "حدث خطأ أثناء تحديث الكتالوج."
                    ))
                }
            }
        }
    }

    fun updateBookIndexDraft(transform: (BookIndexIntakeDraft) -> BookIndexIntakeDraft) {
        _uiState.update { state ->
            val current = state.bookIndexReview ?: return@update state
            state.copy(
                bookIndexReview = current.copy(
                    draft = transform(current.draft),
                    conversionOutcome = null
                )
            )
        }
        refreshResumableBookRegistrationSummary()
    }

    fun dismissBookIndexReview() {
        bookRegistrationJob?.cancel()
        val review = _uiState.value.bookIndexReview
        _uiState.update { it.copy(bookIndexReview = null) }
        if (review != null) {
            if (!review.isRegistered) repository.discardIngestedBookPdf(review.pdfInfo)
            review.coverPreviewPath?.let { java.io.File(it).delete() }
        }
    }

    fun approveAndSplitBookIndex() {
        val review = _uiState.value.bookIndexReview ?: return
        if (review.isRegistered) {
            approveRegisteredBookIndexDraft()
            return
        }
        val reviewerId = review.draft.reviewerId?.takeIf { it.isNotBlank() } ?: resolveReviewerIdentity()
        val draftToApprove = review.draft.copy(reviewerId = reviewerId)
        val errors = draftToApprove.validationErrors()
        if (errors.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    alert = AlertMessage(
                        title = "لا يمكن الاعتماد قبل استكمال المراجعة",
                        message = errors.joinToString("\n") { "• $it" }
                    )
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    workspaceOperation = WorkspaceOperationProgress(
                        title = "اعتماد الفهرس وتقطيع الكتاب",
                        stage = "حفظ الفهرس المعتمد في Room...",
                        percent = 12
                    )
                )
            }
            try {
                val updatedWorkspace = repository.approveBookIndexAndSplitWorkspace(
                    draft = draftToApprove,
                    pdfInfo = review.pdfInfo,
                    onProgress = { stage, pct ->
                        _uiState.update { state ->
                            state.copy(
                                workspaceOperation = WorkspaceOperationProgress(
                                    title = "اعتماد الفهرس وتقطيع ${draftToApprove.bookTitle}",
                                    stage = stage,
                                    percent = pct
                                )
                            )
                        }
                    }
                )
                val approvedBookKey = RoomBookIndexProjection.canonicalBookIdentity(
                    gradeKey = draftToApprove.gradeKey,
                    subjectKey = draftToApprove.subjectKey,
                    editionKey = draftToApprove.editionKey,
                    componentKey = draftToApprove.componentKey,
                    sourceLayout = draftToApprove.sourceLayout,
                    partKey = draftToApprove.partKey
                ).bookKey
                val firstBookLesson = updatedWorkspace.lessons.firstOrNull { it.bookKey == approvedBookKey }
                    ?: updatedWorkspace.lessons.firstOrNull()
                repository.discardIngestedBookPdf(review.pdfInfo)
                review.coverPreviewPath?.let { java.io.File(it).delete() }
                val snapshotBeforeUpdate = _uiState.value
                if (snapshotBeforeUpdate.userRole == UserRole.LEARNER &&
                    snapshotBeforeUpdate.activeLearner.enrolledGradeKey.isNullOrBlank()
                ) {
                    updateLearnerGrade(snapshotBeforeUpdate.activeLearner.userId, updatedWorkspace.gradeKey)
                }
                _uiState.update {
                    it.copy(
                        bookIndexReview = null,
                        selectedWorkspaceId = updatedWorkspace.workspaceId,
                        selectedBookKey = approvedBookKey,
                        selectedLesson = firstBookLesson,
                        packageSourcePages = firstBookLesson?.pageRange.orEmpty(),
                        toastMessage = "تم حفظ الفهرس المعتمد وتقطيع ${updatedWorkspace.lessons.count { l -> l.bookKey == approvedBookKey }} درساً بنجاح"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        alert = AlertMessage(
                            title = "تعذر اعتماد الفهرس وتقطيع الكتاب",
                            message = e.message ?: "حدث خطأ غير متوقع أثناء الحفظ أو التقطيع"
                        )
                    )
                }
            } finally {
                _uiState.update { it.copy(isBusy = false, workspaceOperation = null) }
            }
        }
    }


    /** Persists a reviewed index for an existing image archive without reopening or splitting PDF. */
    private fun approveRegisteredBookIndexDraft() {
        val snapshot = _uiState.value
        val review = snapshot.bookIndexReview ?: return
        val workspace = snapshot.workspace
        if (workspace == null) {
            _uiState.update { it.copy(alert = AlertMessage("مساحة العمل غير متاحة", "أعد فتح مساحة العمل قبل اعتماد الفهرس.")) }
            return
        }
        if (snapshot.userRole != UserRole.ADMIN) {
            _uiState.update { it.copy(alert = AlertMessage("غير مسموح", "اعتماد فهرس الكتاب متاح لمسؤول المحتوى فقط.")) }
            return
        }
        val book = workspace.books.firstOrNull {
            it.sourceSha256.equals(review.draft.sourceSha256, ignoreCase = true) &&
                it.sourceFileName == review.draft.sourceFileName
        }
        if (book == null) {
            _uiState.update { it.copy(alert = AlertMessage("الكتاب غير موجود", "تعذر مطابقة مسودة الفهرس مع سجل الكتاب الحالي في Room.")) }
            return
        }
        val draftToApprove = review.draft.copy(
            reviewerId = review.draft.reviewerId?.takeIf { it.isNotBlank() } ?: resolveReviewerIdentity()
        )
        val errors = draftToApprove.validationErrors()
        if (errors.isNotEmpty()) {
            _uiState.update { it.copy(alert = AlertMessage(
                "لا يمكن اعتماد الفهرس قبل استكمال المراجعة",
                errors.joinToString("\n") { "• " + it }
            )) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(
                isBusy = true,
                workspaceOperation = WorkspaceOperationProgress(
                    title = "اعتماد فهرس " + book.title,
                    stage = "التحقق من صور الدروس وهوية الكتاب...",
                    percent = 10
                )
            ) }
            try {
                val updatedWorkspace = repository.approveRegisteredBookIndexDraft(
                    draft = draftToApprove,
                    workspaceId = workspace.workspaceId,
                    expectedBookRelativePath = book.relativePath,
                    onProgress = { stage, percent ->
                        _uiState.update { state -> state.copy(
                            workspaceOperation = WorkspaceOperationProgress(
                                title = "اعتماد فهرس " + book.title,
                                stage = stage,
                                percent = percent
                            )
                        ) }
                    }
                )
                val firstLesson = updatedWorkspace.lessons.firstOrNull { it.bookKey == book.bookKey }
                _uiState.update { state -> state.copy(
                    workspace = updatedWorkspace,
                    selectedWorkspaceId = updatedWorkspace.workspaceId,
                    selectedBookKey = book.bookKey,
                    selectedLesson = firstLesson ?: state.selectedLesson,
                    packageSourcePages = firstLesson?.pageRange.orEmpty(),
                    bookIndexReview = null,
                    toastMessage = "تم اعتماد الفهرس وحفظ وحداته ودروسه في Room دون إعادة تقطيع PDF"
                ) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update { it.copy(alert = AlertMessage(
                    "تعذر اعتماد فهرس الكتاب المسجل",
                    error.message ?: "حدث خطأ أثناء التحقق من الأرشيف أو حفظ الفهرس في Room."
                )) }
            } finally {
                _uiState.update { it.copy(isBusy = false, workspaceOperation = null) }
            }
        }
    }

    private fun resolveReviewerIdentity(): String =
        currentUserEmail?.takeIf { it.isNotBlank() }
            ?: currentUserDisplayName?.takeIf { it.isNotBlank() }
            ?: currentUserId.takeIf { it.isNotBlank() }
            ?: "admin_reviewer"

    private fun enrichOfflineDraftWithActiveGrade(draft: BookIndexIntakeDraft): BookIndexIntakeDraft {
        if (draft.gradeKey.isNotBlank()) return draft
        val fallbackGrade = _uiState.value.workspace?.gradeKey
            ?: _uiState.value.activeLearner.enrolledGradeKey?.takeIf { it.isNotBlank() }
            ?: return draft
        return draft.copy(
            gradeKey = fallbackGrade,
            gradeName = com.example.data.workspace.BookMetadataMapper.gradeDisplayName(fallbackGrade).orEmpty()
        )
    }

    private fun resolveIndexDiscoveryAiTarget(snapshot: MainUiState): Triple<ProviderType, String, String>? {
        val preferredProvider = snapshot.selectedProvider
        val enabledProfile = snapshot.providers
            .filter { it.provider == preferredProvider && it.enabled && it.apiKey.isNotBlank() }
            .minWithOrNull(compareBy<ProviderConfig> { it.priority }.thenBy { it.createdAt })
            ?: snapshot.providers
                .filter { it.enabled && it.apiKey.isNotBlank() }
                .minWithOrNull(compareBy<ProviderConfig> { it.priority }.thenBy { it.createdAt })
            ?: return null
        val targetProvider = enabledProfile.provider
        val models = snapshot.aiModelCatalog.filter {
            it.provider == targetProvider &&
                it.isEnabled &&
                it.supportsGenerateContent &&
                it.lifecycleStatus != AiModelDefinition.STATUS_DEPRECATED
        }
        val selectedModelId = models.firstOrNull {
            targetProvider == preferredProvider && it.modelId == snapshot.selectedGenerationModelId
        }?.modelId
            ?: models.firstOrNull { it.isDefault }?.modelId
            ?: models.firstOrNull()?.modelId
            ?: enabledProfile.model.takeIf { it.isNotBlank() }
            ?: return null
        return Triple(targetProvider, selectedModelId, enabledProfile.id)
    }

    fun dismissPdfPreview() {
        _uiState.update { it.copy(previewingPdf = null) }
    }

    fun openBookCoverPreview(book: BookRef) {
        _uiState.update { it.copy(previewingBookCover = book) }
    }

    fun dismissBookCoverPreview() {
        _uiState.update { it.copy(previewingBookCover = null) }
    }

    fun openPromptSourcesDialog() {
        _uiState.update { it.copy(promptSourcesOpen = true) }
    }

    fun dismissPromptSourcesDialog() {
        _uiState.update { it.copy(promptSourcesOpen = false) }
    }

    fun applyBookIndexBlueprint(spec: PromptBlueprintSpec) {
        _uiState.update { state ->
            state.copy(
                task = spec.task,
                extraInstructions = spec.quickInstructions,
                promptSourcesOpen = false,
                toastMessage = "تم تطبيق مخطط «${spec.titleAr}»"
            )
        }
    }

    fun loadSchemaSampleIntoEditor(task: TaskType, sample: String) {
        _uiState.update { state ->
            state.copy(
                task = task,
                generatedResult = sample,
                generatedDisplayResult = formatDraftDisplayResult(
                    task = task,
                    rawText = sample,
                    workspaceId = state.workspace?.workspaceId.orEmpty(),
                    lesson = state.selectedLesson
                ),
                generatedQuestionExpectedCount = null,
                generatedQuestionExpectedTypeIds = emptyList(),
                generatedQuestionExpectedDifficultyId = "",
                activeDraftProvider = "Book index schema",
                activeDraftModel = "template",
                promptSourcesOpen = false,
                page = AppPage.STUDIO,
                toastMessage = "تم تحميل نموذج المخطط في الاستوديو"
            )
        }
    }

    fun showToast(message: String) {
        _uiState.update { it.copy(toastMessage = message) }
    }

    fun dismissToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun openStudentStudy(lesson: LessonRef) {
        val snapshot = _uiState.value
        if (snapshot.userRole == UserRole.LEARNER) {
            val orderedBookLessons = snapshot.workspace?.lessons.orEmpty()
                .filter { it.bookKey == lesson.bookKey }
            val completedKeys = dashboardSummary.value.unitPaths
                .flatMap { it.nodes }
                .filter { it.isCompleted }
                .map { LessonSequenceGate.key(it.lesson) }
                .toMutableSet()
            snapshot.lastLessonQuizResult?.takeIf { it.passed }?.let { result ->
                completedKeys += "${result.bookKey}::${result.unitKey}::${result.lessonKey}"
            }
            if (!LessonSequenceGate.isUnlocked(lesson, orderedBookLessons, completedKeys)) {
                _uiState.update {
                    it.copy(toastMessage = "هذا الدرس لم يُفتح بعد. أكمل الدروس السابقة واجتز اختبار كل درس للمتابعة.")
                }
                return
            }
        }
        analyticsTracker?.trackLessonOpened(
            bookKey = lesson.bookKey,
            unitKey = lesson.unitKey,
            lessonKey = lesson.lessonKey,
            lessonTitle = lesson.title
        )
        _uiState.update {
            it.copy(
                selectedLesson = lesson,
                selectedBookKey = lesson.bookKey,
                packageSourcePages = lesson.pageRange.orEmpty(),
                studentStudyLesson = lesson,
                lastLessonQuizResult = null
            )
        }
    }
    fun closeStudentStudy() {
        _uiState.update { it.copy(studentStudyLesson = null, lastLessonQuizResult = null) }
    }

    fun submitLessonQuiz(lesson: LessonRef, questions: List<QuestionItem>, answers: Map<String, String>) {
        val wsId = _uiState.value.workspace?.workspaceId.orEmpty()
        val activeUserId = _uiState.value.activeLearner.userId
        val unitCompoundKey = "${lesson.bookKey}_${lesson.unitKey}"
        val unitBefore = dashboardSummary.value.unitPaths.firstOrNull { it.unitKey == unitCompoundKey }
        val unitAlreadyCompleted = unitBefore?.status == UnitCompletionStatus.COMPLETED
        val otherIncompleteCount = unitBefore?.nodes?.count {
            !it.isCompleted && it.lesson.lessonKey != lesson.lessonKey
        } ?: 1

        viewModelScope.launch {
            val result = repository.recordLessonQuizAttempt(
                workspaceId = wsId,
                lesson = lesson,
                questions = questions,
                selectedAnswers = answers,
                userId = activeUserId
            )
            analyticsTracker?.trackQuizAttemptSubmitted(
                lessonKey = lesson.lessonKey,
                score = result.scorePercent,
                passed = result.passed
            )
            val completedWholeUnitNow = result.passed &&
                !unitAlreadyCompleted &&
                unitBefore != null &&
                unitBefore.totalCount > 0 &&
                otherIncompleteCount == 0

            if (completedWholeUnitNow) {
                _studentDashboardState.update {
                    it.copy(recentlyCompletedUnitTitle = unitBefore.unitTitle)
                }
            }

            if (isCloudAuthenticated) {
                firestoreSync.upsertLessonProgress(
                    userId = currentUserId,
                    workspaceId = wsId,
                    lesson = lesson,
                    completed = result.lessonMarkedCompleted,
                    xpEarned = result.earnedXp,
                    scorePercent = result.scorePercent,
                    localLearnerId = activeUserId
                )
            }

            val configuredPassPercent = _uiState.value.lessonQuizPassPercent
            _uiState.update {
                it.copy(
                    lastLessonQuizResult = result,
                    toastMessage = when {
                        result.pendingReviewCount > 0 ->
                            "تم تسليم إجاباتك؛ ${result.pendingReviewCount} إجابة بانتظار تصحيح المعلم قبل اعتماد النتيجة."
                        completedWholeUnitNow ->
                            "🎉 مبروك! اجتزت الاختبار وأكملت وحدة «${unitBefore.unitTitle}» بالكامل (+${result.earnedXp} XP)"
                        result.passed ->
                            "اجتزت الاختبار واكتمل الدرس (+${result.earnedXp} XP)"
                        else ->
                            "نتيجتك ${result.scorePercent}% — أعد المحاولة (${configuredPassPercent}%+) لإكمال الدرس"
                    }
                )
            }
        }
    }

    fun openNextLessonInStudy(currentLesson: LessonRef) {
        val snapshot = _uiState.value
        val currentNode = dashboardSummary.value.unitPaths
            .flatMap { it.nodes }
            .firstOrNull {
                it.lesson.bookKey == currentLesson.bookKey &&
                    it.lesson.unitKey == currentLesson.unitKey &&
                    it.lesson.lessonKey == currentLesson.lessonKey
            }
        val passedInCurrentSession = snapshot.lastLessonQuizResult?.let {
            it.passed &&
                it.bookKey == currentLesson.bookKey &&
                it.unitKey == currentLesson.unitKey &&
                it.lessonKey == currentLesson.lessonKey
        } == true
        if (snapshot.userRole == UserRole.LEARNER && currentNode?.isCompleted != true && !passedInCurrentSession) {
            _uiState.update { it.copy(toastMessage = "لا يمكن الانتقال إلى الدرس التالي قبل اجتياز اختبار هذا الدرس.") }
            return
        }

        val orderedBookLessons = snapshot.workspace?.lessons.orEmpty()
            .filter { it.bookKey == currentLesson.bookKey }
        val currentIndex = orderedBookLessons.indexOfFirst {
            it.unitKey == currentLesson.unitKey && it.lessonKey == currentLesson.lessonKey
        }
        if (currentIndex < 0) {
            _uiState.update { it.copy(toastMessage = "تعذر تحديد ترتيب هذا الدرس داخل الكتاب.") }
            return
        }
        val nextLesson = orderedBookLessons.getOrNull(currentIndex + 1)
        if (nextLesson != null) {
            openStudentStudy(nextLesson)
        } else {
            closeStudentStudy()
            _uiState.update { it.copy(toastMessage = "أحسنت! أكملت دروس هذا الكتاب المتاحة.") }
        }
    }
    fun launchConceptReinforcement(conceptTag: String?) {
        val activeUserId = _uiState.value.activeLearner.userId
        val questions = workspaceQuestions.value
        val attempts = workspaceQuestionAttempts.value.filter { it.userId == activeUserId }
        val selected = ConceptMasteryEngine.selectReinforcementQuestions(
            questions = questions,
            attempts = attempts,
            targetConceptTag = conceptTag,
            approvedConcepts = workspaceConcepts.value,
            questionConceptMappings = workspaceQuestionConceptMappings.value
        ).take(12)
        if (selected.isEmpty()) {
            _uiState.update {
                it.copy(alert = AlertMessage("لا توجد أسئلة", "لا توجد أسئلة مرتبطة بهذا المفهوم حالياً."))
            }
            return
        }
        val title = if (conceptTag.isNullOrBlank()) "جلسة تقوية شاملة" else "تقوية: $conceptTag"
        _uiState.update {
            it.copy(
                reinforcementConceptTitle = title,
                reinforcementQuestions = selected
            )
        }
    }

    fun generateConceptRemediation(conceptTag: String?, task: TaskType) {
        val snapshot = _uiState.value
        val workspace = snapshot.workspace
        if (workspace == null) {
            _uiState.update { it.copy(alert = AlertMessage("لا توجد مكتبة", "اربط كتاباً أولاً حتى يمكن بناء علاج تعليمي من محتوى الدرس.")) }
            return
        }
        if (task != TaskType.REMEDIATION && task != TaskType.EXPLANATION && task != TaskType.QUESTIONS) {
            _uiState.update { it.copy(alert = AlertMessage("نوع غير مدعوم", "اختر محتوىً علاجياً أو شرح تقوية أو أسئلة تكيفية.")) }
            return
        }

        val questions = workspaceQuestions.value
        val attempts = workspaceQuestionAttempts.value
            .filter { it.userId == snapshot.activeLearner.userId }
        val targetTag = conceptTag?.trim().orEmpty()
        val wrongAttempts = attempts.filterNot { it.isCorrect }
        val wrongCounts = wrongAttempts.groupingBy { it.questionId }.eachCount()
        val matchingConceptSummary = if (targetTag.isNotBlank()) {
            conceptMasterySummaries.value.firstOrNull {
                it.conceptTag.trim().equals(targetTag, ignoreCase = true)
            }
        } else null
        val candidates = questions
            .filter { question ->
                val matchesTarget = targetTag.isBlank() ||
                    ConceptMasteryEngine.effectiveConceptTag(question).equals(targetTag, ignoreCase = true)
                wrongCounts.containsKey(question.id) && matchesTarget
            }
            .sortedByDescending { wrongCounts[it.id] ?: 0 }
            .take(5)

        val fallbackQuestionForConcept = if (candidates.isEmpty() && targetTag.isNotBlank()) {
            questions.firstOrNull { q ->
                ConceptMasteryEngine.effectiveConceptTag(q).equals(targetTag, ignoreCase = true)
            }
        } else null

        val primaryQuestion = candidates.firstOrNull() ?: fallbackQuestionForConcept
        val lesson = if (primaryQuestion != null) {
            workspace.lessons.firstOrNull { candidateLesson ->
                primaryQuestion.bookKey == candidateLesson.bookKey &&
                    primaryQuestion.unitKey == candidateLesson.unitKey &&
                    primaryQuestion.lessonKey == candidateLesson.lessonKey
            }
        } else if (matchingConceptSummary != null && !matchingConceptSummary.lessonKey.isNullOrBlank()) {
            workspace.lessons.firstOrNull { candidateLesson ->
                matchingConceptSummary.lessonKey == candidateLesson.lessonKey &&
                    (matchingConceptSummary.bookKey.isNullOrBlank() || matchingConceptSummary.bookKey == candidateLesson.bookKey)
            }
        } else snapshot.selectedLesson

        if (lesson == null) {
            _uiState.update {
                it.copy(alert = AlertMessage(
                    "لا توجد أدلة كافية",
                    "لم نعثر على إجابات خاطئة أو درس مرتبط بهذا المفهوم. نفّذ تقييماً أو حدد الدرس أولاً."
                ))
            }
            return
        }
        val lessonQuestions = candidates.filter { question ->
            question.bookKey == lesson.bookKey &&
                question.unitKey == lesson.unitKey &&
                question.lessonKey == lesson.lessonKey
        }
        val personNames = knownPersonNamesForPrivacy(snapshot)
        val builtEvidence = RemediationEvidenceBuilder.build(
            lesson = lesson,
            lessonQuestions = questions,
            conceptSummaries = conceptMasterySummaries.value,
            learningReport = learningProgressReport.value,
            assessments = workspaceAssessments.value,
            assessmentAttempts = workspaceAttempts.value,
            questionResponses = learnerQuestionResponses.value,
            knownPersonNames = personNames,
            targetConceptTag = targetTag.takeIf { it.isNotBlank() }
        )

        if (!builtEvidence.hasEvidence && (task == TaskType.REMEDIATION || lessonQuestions.isEmpty())) {
            _uiState.update {
                it.copy(alert = AlertMessage(
                    "لا توجد نتائج تقييم كافية",
                    "درس التقوية يُبنى حصرياً على نتائج تقييم وأخطاء المتعلّم (${snapshot.activeLearner.displayName}) لهذا المفهوم."
                ))
            }
            return
        }

        val diagnosticBlock = buildString {
            val headingConcept = targetTag.ifBlank {
                lessonQuestions.firstOrNull()?.let { ConceptMasteryEngine.effectiveConceptTag(it) }
                    ?: builtEvidence.weakConceptTitles.firstOrNull().orEmpty()
                    .ifBlank { lesson.title }
            }
            appendLine("المفهوم المستهدف: $headingConcept")
            if (builtEvidence.promptSection.isNotBlank()) {
                appendLine(builtEvidence.promptSection)
            }
            if (lessonQuestions.isNotEmpty()) {
                appendLine("\nتفاصيل أسئلة التشخيص (دون أي بيانات شخصية):")
                lessonQuestions.forEachIndexed { index, question ->
                    appendLine("السؤال ${index + 1}: ${PromptPrivacySanitizer.sanitize(question.prompt, personNames)}")
                    if (question.options.isNotEmpty()) {
                        appendLine("الخيارات: ${question.options.joinToString(" | ")}")
                    }
                    appendLine("الإجابة المعتمدة: ${question.correctAnswer}")
                    appendLine("التفسير المعتمد: ${question.rationale}")
                }
            }
        }.trim()

        val conceptTitle = targetTag.ifBlank {
            lessonQuestions.firstOrNull()?.let { ConceptMasteryEngine.effectiveConceptTag(it) }
                ?: builtEvidence.weakConceptTitles.firstOrNull().orEmpty()
                .ifBlank { lesson.title }
        }
        val taskInstructions = when (task) {
            TaskType.REMEDIATION -> """
                أنشئ خطة تقوية ومحتوىً علاجياً باللغة العربية للمفهوم المستهدف بالاعتماد على أدلة التقييم المجهّلة ونص الدرس المعتمد.
                وضّح سبب التعثر المحتمل كفرضية تعليمية دون ذكر أي طالب بعينه، ثم قدّم شرحاً بديلاً مبسّطاً، ومثالاً محلولاً خطوة بخطوة، وتدريباً متدرجاً، وسؤالَي تحقق مع معيار التحسن.
            """.trimIndent()
            TaskType.EXPLANATION -> """
                أنشئ شرح تقوية علاجي باللغة العربية لهذا المفهوم، لا تعِد شرح الدرس كاملاً.
                ابدأ بتحديد التصور الخاطئ المحتمل من مؤشرات التقييم المسجلة مع التصريح بأنه احتمال لا حقيقة مؤكدة.
                اربط التصحيح بالمعرفة السابقة، ثم اشرح الفكرة بخطوات قصيرة ومثال محلول، وقارن بين الإجابة الخاطئة والفهم الصحيح.
                اختم بسؤال تحقق قصير ومهمة نقل إلى موقف جديد. استخدم لغة مناسبة للصف الدراسي، ولا تخترع حقائق خارج المصدر.
            """.trimIndent()
            else -> """
                أنشئ 5 أسئلة تكيفية جديدة باللغة العربية لقياس وتصحيح المفهوم المستهدف.
                ابدأ بسؤال تأسيسي، ثم ارفع الصعوبة تدريجياً، واستخدم مشتتات تمثل الأخطاء الظاهرة في البيانات.
                لا تكرر الأسئلة الأصلية ولا تغيّر الأرقام فقط. أرفق الإجابة الصحيحة وتفسيراً تعليمياً لكل سؤال.
                يجب أن تكون الأسئلة قابلة للإجابة من المصدر، واضحة، ولكل سؤال إجابة واحدة صحيحة ما لم يحدد نوعه خلاف ذلك.
            """.trimIndent()
        }

        val selectedModel = snapshot.aiModelCatalog.firstOrNull {
            it.provider == snapshot.selectedProvider && it.isDefault && it.isEnabled &&
                it.supportsGenerateContent && it.lifecycleStatus != AiModelDefinition.STATUS_DEPRECATED
        } ?: snapshot.aiModelCatalog.firstOrNull {
            it.provider == snapshot.selectedProvider && it.isEnabled &&
                it.supportsGenerateContent && it.lifecycleStatus != AiModelDefinition.STATUS_DEPRECATED
        }
        val selectedApiKey = snapshot.providers
            .filter { it.provider == snapshot.selectedProvider && it.enabled && it.apiKey.isNotBlank() }
            .minWithOrNull(compareBy<ProviderConfig> { it.priority }.thenBy { it.createdAt })
        if (selectedModel == null || selectedApiKey == null) {
            _uiState.update {
                it.copy(alert = AlertMessage(
                    "تعذر بدء التقوية",
                    "تأكد من وجود نموذج مفعّل ومفتاح API مفعّل لهذا المزود."
                ))
            }
            return
        }

        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    activeDraftId = "",
                    generatedResult = "",
                    generatedDisplayResult = "",
                    alert = null
                )
            }
            try {
                val storedLessonText = runCatching { repository.readLessonSourceText(lesson) }.getOrNull().orEmpty().trim()
                val effectiveSource = storedLessonText.ifBlank { diagnosticBlock }
                val effectiveExtra = if (storedLessonText.isNotBlank()) {
                    listOf(taskInstructions, diagnosticBlock).filter { it.isNotBlank() }.joinToString("\n\n")
                } else {
                    taskInstructions
                }
                val output = repository.generateContent(
                    workspaceId = workspace.workspaceId,
                    lesson = lesson,
                    task = task,
                    source = effectiveSource,
                    extra = effectiveExtra,
                    providers = snapshot.providers,
                    selectedProvider = snapshot.selectedProvider,
                    selectedModelId = selectedModel.modelId,
                    selectedProfileId = selectedApiKey.id,
                    questionCount = 5,
                    attachPdfPages = true,
                    questionStyleHint = if (task == TaskType.QUESTIONS) "أسئلة تشخيصية تكيفية ومشتتات قائمة على الخطأ" else "",
                    difficultyHint = if (task == TaskType.QUESTIONS) "متدرجة من التأسيسي إلى التطبيق" else "",
                    template = promptTemplates.value.firstOrNull { it.task == task },
                    knownPersonNames = personNames,
                    onProgress = { percent, stage ->
                        _uiState.update { it.copy(generationProgressPercent = percent, generationStage = stage) }
                    }
                )
                val draft = repository.persistDraft(
                    workspaceId = workspace.workspaceId,
                    lesson = lesson,
                    task = task,
                    providerLabel = output.providerLabel,
                    model = output.model,
                    text = output.text,
                    title = "علاج المفهوم: $conceptTitle",
                    sourceText = effectiveSource,
                    status = DraftStatus.DRAFT,
                    generation = output,
                    targetLearnerId = if (task == TaskType.REMEDIATION) snapshot.activeLearner.userId else ""
                )
                _uiState.update { it.copy(generationProgressPercent = 98, generationStage = "حفظ مهمة التقوية والمسودة") }
                if (isCloudAuthenticated) {
                    firestoreSync.upsertDraft(currentUserId, draft)
                }
                analyticsTracker?.trackAiExplanationGenerated(
                    providerId = output.providerLabel,
                    taskType = task.id,
                    success = true
                )
                val latestProviders = runCatching { repository.loadProviders() }
                    .onFailure { if (it is CancellationException) throw it }
                    .getOrDefault(snapshot.providers)
                _uiState.update { it.copy(providers = latestProviders, generationProgressPercent = 100, generationStage = "اكتمل التوليد والحفظ") }

                val validationWarning = if (output.validationIssues.isNotEmpty()) {
                    AlertMessage(
                        title = "تم استلام المحتوى - يحتاج مراجعة",
                        message = "تم حفظ المسودة، لكن توجد ملاحظات تحقق تحتاج مراجعة قبل الاعتماد:\n" +
                            output.validationIssues.distinct().joinToString("\n") { "• $it" }
                    )
                } else null
                _uiState.update {
                    it.copy(
                        page = AppPage.STUDIO,
                        selectedLesson = lesson,
                        task = task,
                        sourceText = effectiveSource,
                        extraInstructions = effectiveExtra,
                        generatedResult = output.text,
                        generatedDisplayResult = when (task) {
                            TaskType.LESSON_TEXT -> repository.extractLessonTextFromOutput(output.text)
                            TaskType.QUESTIONS -> QuestionBankEngine.formatGeneratedQuestionsForPreview(output.text)
                            else -> output.text
                        },
                        activeDraftId = draft.id,
                        activeDraftProvider = output.providerLabel,
                        activeDraftModel = output.model,
                        activeDraftTemplateId = output.templateId,
                        activeDraftTemplateVersion = output.templateVersion,
                        activeDraftResponseSchemaHash = output.responseSchemaHash,
                        activeDraftPromptUsed = output.promptUsed,
                        activeDraftResponseSchemaJson = output.responseSchemaJson,
                        activeDraftRequestFingerprint = output.requestFingerprint,
                        activeDraftContentHash = output.contentHash,
                        activeDraftSourcePdfHash = output.sourcePdfHash,
                        alert = validationWarning,
                        toastMessage = when (task) {
                            TaskType.QUESTIONS -> "تم إنشاء مسودة أسئلة علاجية للمفهوم «$conceptTitle»؛ ستُضاف إلى البنك بعد الاعتماد."
                            TaskType.REMEDIATION -> "تم إعداد خطة تقوية علاجية للمفهوم «$conceptTitle»؛ يمكنك مراجعتها ونشرها للطالب."
                            else -> "تم إنشاء شرح تقوية للمفهوم وحفظه كمسودة للمراجعة والاعتماد."
                        }
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                analyticsTracker?.trackAiExplanationGenerated(
                    providerId = snapshot.selectedProvider.id,
                    taskType = task.id,
                    success = false
                )
                _uiState.update {
                    it.copy(alert = AlertMessage(
                        "تعذر إنشاء العلاج التعليمي",
                        error.message ?: "تحقق من مصدر الدرس ومزود AI ثم أعد المحاولة."
                    ))
                }
            } finally {
                val latestProviders = runCatching { repository.loadProviders() }.getOrDefault(_uiState.value.providers)
                _uiState.update { it.copy(providers = latestProviders, isBusy = false, generationProgressPercent = null, generationStage = null) }
            }
        }
    }

    fun dismissReinforcementQuiz() {
        _uiState.update {
            it.copy(
                reinforcementConceptTitle = null,
                reinforcementQuestions = emptyList()
            )
        }
    }

    fun recordStandaloneQuestionAttempts(
        questions: List<QuestionItem>,
        answers: Map<String, String>,
        sourceMode: String
    ) {
        val snapshot = _uiState.value
        val wsId = snapshot.workspace?.workspaceId.orEmpty()
        val activeUserId = snapshot.activeLearner.userId
        viewModelScope.launch {
            repository.recordStandaloneQuestionAttempts(
                workspaceId = wsId,
                questions = questions,
                selectedAnswers = answers,
                sourceMode = sourceMode,
                userId = activeUserId
            )
        }
    }

    fun recordInteractiveQuestionAttempt(
        lesson: LessonRef,
        prompt: String,
        conceptTag: String,
        selectedAnswer: String,
        correctAnswer: String,
        isCorrect: Boolean,
        options: List<String> = emptyList(),
        sourceMode: String = "interactive_html"
    ) {
        val snapshot = _uiState.value
        val wsId = snapshot.workspace?.workspaceId.orEmpty().ifBlank { lesson.workspaceId }.ifBlank { lesson.rootPath }
        val activeUserId = snapshot.activeLearner.userId
        viewModelScope.launch {
            repository.recordInteractiveCheckpointAttempt(
                workspaceId = wsId,
                userId = activeUserId,
                lesson = lesson,
                prompt = prompt,
                conceptTag = conceptTag,
                selectedAnswer = selectedAnswer,
                correctAnswer = correctAnswer,
                isCorrect = isCorrect,
                options = options,
                sourceMode = sourceMode
            )
        }
    }

    fun saveTeacherNote(noteText: String, bookmarked: Boolean) {
        val snapshot = _uiState.value
        val lesson = snapshot.selectedLesson ?: return
        val previous = currentTeacherNote.value
        viewModelScope.launch {
            repository.saveTeacherNote(
                workspaceId = snapshot.workspace?.workspaceId.orEmpty(),
                lesson = lesson,
                noteText = noteText,
                bookmarked = bookmarked
            )
            val bookmarkOnlyToggle = previous != null && previous.bookmarked != bookmarked && previous.noteText.trim() == noteText.trim()
            val msg = when {
                bookmarkOnlyToggle && bookmarked -> "تمت إضافة «${lesson.title}» للمفضلة"
                bookmarkOnlyToggle && !bookmarked -> "تمت إزالة الإشارة المرجعية"
                else -> "تم حفظ ملاحظة الدرس بنجاح"
            }
            _uiState.update { it.copy(toastMessage = msg) }
        }
    }

    fun deleteTeacherNote() {
        val snapshot = _uiState.value
        val lesson = snapshot.selectedLesson ?: return
        viewModelScope.launch {
            repository.deleteTeacherNote(
                workspaceId = snapshot.workspace?.workspaceId.orEmpty(),
                lesson = lesson
            )
            _uiState.update { it.copy(toastMessage = "تم حذف ملاحظة الدرس") }
        }
    }

    fun applyPromptTemplate(template: PromptTemplateRecord, openStudio: Boolean = false) {
        _uiState.update { state ->
            state.copy(
                task = template.task,
                activePromptTemplateId = template.id,
                extraInstructions = template.instructions,
                page = if (openStudio) AppPage.STUDIO else state.page,
                toastMessage = "تم تطبيق قالب «${template.title}»"
            )
        }
    }

    fun launchInteractiveActivity(rawText: String, title: String) {
        val parsed = InteractiveActivityParser.parse(rawText, title.ifBlank { "نشاط تفاعلي للدرس" })
        if (parsed == null) {
            _uiState.update {
                it.copy(
                    alert = AlertMessage(
                        "تعذر تشغيل النشاط التفاعلي",
                        "لم يتم العثور على خطوات منظمة أو بنية JSON صالحة للنشاط. ولّد نشاطاً تفاعلياً أو استخدم قسماً مرقّماً."
                    )
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    activeInteractiveActivity = parsed,
                    activeInteractiveLesson = it.selectedLesson
                )
            }
        }
    }

    fun dismissInteractiveActivity() {
        _uiState.update {
            it.copy(activeInteractiveActivity = null, activeInteractiveLesson = null)
        }
    }

    fun recordInteractiveActivityCompleted(earnedXp: Int) {
        val activeUserId = _uiState.value.activeLearner.userId
        viewModelScope.launch {
            repository.recordStudyActivity(userId = activeUserId)
            _uiState.update {
                it.copy(
                    activeInteractiveActivity = null,
                    activeInteractiveLesson = null,
                    alert = AlertMessage(
                        "إنجاز رائع!",
                        "أتممت النشاط التفاعلي وحصلت على +$earnedXp XP."
                    )
                )
            }
        }
    }

    fun recordStudentInteractiveCompletion(earnedXp: Int) {
        val activeUserId = _uiState.value.activeLearner.userId
        viewModelScope.launch {
            repository.recordStudyActivity(userId = activeUserId)
            _uiState.update {
                it.copy(
                    toastMessage = "أحسنت! أتممت النشاط التفاعلي (+$earnedXp XP) — انتقل الآن لاختبار نهاية الدرس"
                )
            }
        }
    }

    fun openGlobalSearch() {
        _uiState.update { it.copy(globalSearchOpen = true) }
    }

    fun closeGlobalSearch() {
        _uiState.update { it.copy(globalSearchOpen = false) }
    }

    fun handleSearchSelectLesson(lesson: LessonRef) {
        if (_uiState.value.userRole == UserRole.LEARNER) {
            _uiState.update { it.copy(globalSearchOpen = false) }
            openStudentStudy(lesson)
            return
        }
        _uiState.update {
            it.copy(
                globalSearchOpen = false,
                selectedLesson = lesson,
                selectedBookKey = lesson.bookKey,
                packageSourcePages = lesson.pageRange.orEmpty(),
                page = AppPage.STUDIO
            )
        }
    }

    fun handleSearchSelectDraft(draft: DraftRecord, lesson: LessonRef?) {
        if (_uiState.value.userRole == UserRole.LEARNER) {
            _uiState.update { it.copy(globalSearchOpen = false) }
            if (lesson != null) openStudentStudy(lesson)
            return
        }
        _uiState.update {
            it.copy(
                globalSearchOpen = false,
                selectedLesson = lesson ?: it.selectedLesson,
                selectedBookKey = lesson?.bookKey ?: it.selectedBookKey,
                task = draft.task,
                activeDraftId = draft.id,
                generatedResult = draft.content,
                generatedDisplayResult = formatDraftDisplayResult(
                    task = draft.task,
                    rawText = draft.content,
                    workspaceId = it.workspace?.workspaceId.orEmpty(),
                    lesson = lesson ?: it.selectedLesson
                ),
                activeDraftProvider = draft.provider,
                activeDraftModel = draft.model,
                activeDraftTemplateId = draft.templateId,
                activeDraftTemplateVersion = draft.templateVersion,
                activeDraftResponseSchemaHash = draft.responseSchemaHash,
                activeDraftPromptUsed = draft.promptUsed,
                activeDraftResponseSchemaJson = draft.responseSchemaJson,
                activeDraftRequestFingerprint = draft.requestFingerprint,
                activeDraftContentHash = draft.contentHash,
                activeDraftSourcePdfHash = draft.sourcePdfHash,
                page = AppPage.STUDIO
            )
        }
    }

    fun handleSearchSelectQuestion(question: QuestionItem) {
        if (_uiState.value.userRole == UserRole.LEARNER) {
            val matchedLesson = _uiState.value.workspace?.lessons?.firstOrNull {
                it.bookKey == question.bookKey &&
                    it.unitKey == question.unitKey &&
                    it.lessonKey == question.lessonKey
            }
            _uiState.update { it.copy(globalSearchOpen = false) }
            if (matchedLesson != null) {
                openStudentStudy(matchedLesson)
            } else {
                launchConceptReinforcement(ConceptMasteryEngine.effectiveConceptTag(question))
            }
            return
        }
        _uiState.update {
            it.copy(
                globalSearchOpen = false,
                page = AppPage.QUIZ_BANK
            )
        }
    }

    fun toggleLessonCompletion(lesson: LessonRef, currentlyCompleted: Boolean) {
        if (!currentlyCompleted) {
            val passThreshold = _uiState.value.lessonQuizPassPercent
            _uiState.update {
                it.copy(
                    toastMessage = "يكتمل الدرس تلقائياً فقط بعد اجتياز اختبار نهاية الدرس (${passThreshold}%+)"
                )
            }
            openStudentStudy(lesson)
            return
        }
        openStudentStudy(lesson)
    }

    fun selectTask(task: TaskType) {
        val defaultTemplate = promptTemplates.value.firstOrNull { it.task == task }
        _uiState.update { current ->
            current.clearActiveDraftContext().copy(
                task = task,
                activePromptTemplateId = defaultTemplate?.id.orEmpty()
            )
        }
    }

    fun updateQuestionCount(count: Int) {
        _uiState.update { it.copy(questionCount = count.coerceIn(1, 30)) }
    }

    fun updateQuestionTypes(typeIds: List<String>) {
        val allowed = com.example.model.QuestionType.entries.map { it.id }.toSet()
        val normalized = typeIds.map { it.trim() }.filter { it in allowed }.distinct()
        if (normalized.isNotEmpty()) {
            _uiState.update { it.copy(selectedQuestionTypeIds = normalized) }
        }
    }

    fun updateQuestionLanguage(language: String) {
        if (language in setOf("ar", "en", "ar_en")) {
            _uiState.update { it.copy(questionLanguage = language) }
        }
    }

    fun updateQuestionStyle(style: String) {
        _uiState.update { it.copy(questionStyle = style) }
    }

    fun updateQuestionDifficulty(difficulty: QuestionDifficulty) {
        _uiState.update { it.copy(questionDifficulty = difficulty) }
    }

    fun toggleAttachPdfPages() {
        _uiState.update { it.copy(attachPdfPages = !it.attachPdfPages) }
    }

    fun updateLessonSourceAttachmentMode(mode: String) {
        if (mode !in setOf("workspace_images", "workspace_pdf")) return
        _uiState.update { it.copy(lessonSourceAttachmentMode = mode) }
    }

    fun toggleExperimentalDraftConceptsForQuestions() {
        _uiState.update {
            it.copy(allowExperimentalDraftConceptsForQuestions = !it.allowExperimentalDraftConceptsForQuestions)
        }
    }

    fun toggleIncludeAssessmentEvidenceForRemediation() {
        _uiState.update {
            it.copy(includeAssessmentEvidenceForRemediation = !it.includeAssessmentEvidenceForRemediation)
        }
    }

    fun updateSourceText(value: String) {
        _uiState.update { it.copy(sourceText = value) }
    }

    fun updateExtraInstructions(value: String) {
        _uiState.update { it.copy(extraInstructions = value) }
    }

    private fun formatDraftDisplayResult(
        task: TaskType,
        rawText: String,
        workspaceId: String,
        lesson: LessonRef?
    ): String = when (task) {
        TaskType.LESSON_TEXT -> repository.extractLessonTextFromOutput(rawText)
        TaskType.QUESTIONS -> QuestionBankEngine.formatGeneratedQuestionsForPreview(rawText)
        TaskType.SOURCE_QUESTIONS -> if (lesson != null) {
            runCatching { QuestionBankEngine.formatSourceQuestionsForPreview(rawText, workspaceId, lesson) }
                .getOrDefault(rawText)
        } else rawText
        TaskType.INTERACTIVE_LESSON -> InteractiveLessonParser.formatForPreview(rawText)
        else -> rawText
    }

    fun updateGeneratedResult(value: String) {
        val snapshot = _uiState.value
        val display = formatDraftDisplayResult(
            task = snapshot.task,
            rawText = value,
            workspaceId = snapshot.workspace?.workspaceId.orEmpty(),
            lesson = snapshot.selectedLesson
        )
        val coverage = computeCoverageReportIfQuestions(
            task = snapshot.task,
            rawText = value,
            lesson = snapshot.selectedLesson,
            workspaceId = snapshot.workspace?.workspaceId.orEmpty(),
            usedExperimentalDrafts = snapshot.allowExperimentalDraftConceptsForQuestions
        )
        _uiState.update {
            it.copy(
                generatedResult = value,
                generatedDisplayResult = display,
                questionConceptCoverage = coverage
            )
        }
    }

    fun updatePackageSourcePages(value: String) {
        _uiState.update { it.copy(packageSourcePages = value) }
    }

    fun loadDraftIntoEditor(draft: DraftRecord) {
        val stateSnapshot = _uiState.value
        val draftLesson = stateSnapshot.workspace?.lessons?.firstOrNull {
            it.bookKey == draft.bookKey && it.unitKey == draft.unitKey && it.lessonKey == draft.lessonKey
        } ?: stateSnapshot.selectedLesson
        val coverage = computeCoverageReportIfQuestions(
            task = draft.task,
            rawText = draft.content,
            lesson = draftLesson,
            workspaceId = stateSnapshot.workspace?.workspaceId.orEmpty(),
            usedExperimentalDrafts = stateSnapshot.allowExperimentalDraftConceptsForQuestions
        )
        _uiState.update {
            it.copy(
                task = draft.task,
                generatedResult = draft.content,
                generatedDisplayResult = formatDraftDisplayResult(
                    task = draft.task,
                    rawText = draft.content,
                    workspaceId = stateSnapshot.workspace?.workspaceId.orEmpty(),
                    lesson = draftLesson
                ),
                activeDraftId = draft.id,
                activeDraftProvider = draft.provider,
                activeDraftModel = draft.model,
                activeDraftTemplateId = draft.templateId,
                activeDraftTemplateVersion = draft.templateVersion,
                activeDraftResponseSchemaHash = draft.responseSchemaHash,
                activeDraftPromptUsed = draft.promptUsed,
                activeDraftResponseSchemaJson = draft.responseSchemaJson,
                activeDraftRequestFingerprint = draft.requestFingerprint,
                activeDraftContentHash = draft.contentHash,
                activeDraftSourcePdfHash = draft.sourcePdfHash,
                generatedQuestionExpectedCount = null,
                generatedQuestionExpectedTypeIds = emptyList(),
                generatedQuestionExpectedDifficultyId = "",
                questionConceptCoverage = coverage
            )
        }
    }

    private fun computeCoverageReportIfQuestions(
        task: TaskType,
        rawText: String,
        lesson: LessonRef?,
        workspaceId: String,
        usedExperimentalDrafts: Boolean
    ): QuestionConceptCoverageReport? {
        if (task != TaskType.QUESTIONS || lesson == null || rawText.isBlank()) return null
        val approvedConcepts = selectedLessonApprovedConcepts.value
        return ConceptQuestionGroundingEngine.analyzeRawDraft(
            rawDraftText = rawText,
            workspaceId = workspaceId.ifBlank { lesson.workspaceId }.ifBlank { lesson.rootPath },
            lesson = lesson,
            approvedConcepts = approvedConcepts,
            usedExperimentalDraftConcepts = usedExperimentalDrafts && approvedConcepts.isEmpty()
        )
    }

    fun saveEditedDraftVersion() {
        val snapshot = _uiState.value
        val lesson = snapshot.selectedLesson ?: return
        val content = snapshot.generatedResult.trim()
        if (content.isEmpty()) {
            _uiState.update {
                it.copy(alert = AlertMessage("المحتوى فارغ", "اكتب أو عدّل المحتوى قبل حفظ نسخة جديدة."))
            }
            return
        }
        viewModelScope.launch {
            val wsId = snapshot.workspace?.workspaceId.orEmpty()
            val remediationLearnerId = if (snapshot.task == TaskType.REMEDIATION) {
                lessonDrafts.value.firstOrNull { it.id == snapshot.activeDraftId }?.targetLearnerId
                    ?.takeIf { it.isNotBlank() }
                    ?: snapshot.activeLearner.userId
            } else ""
            val savedDraft = repository.persistDraft(
                workspaceId = wsId,
                lesson = lesson,
                task = snapshot.task,
                providerLabel = snapshot.activeDraftProvider,
                model = snapshot.activeDraftModel,
                text = content,
                title = lesson.title,
                sourceText = snapshot.sourceText,
                status = DraftStatus.DRAFT,
                generation = GeneratedResult(
                    text = content,
                    providerLabel = snapshot.activeDraftProvider,
                    model = snapshot.activeDraftModel,
                    createdAt = java.time.Instant.now().toString(),
                    templateId = snapshot.activeDraftTemplateId,
                    templateVersion = snapshot.activeDraftTemplateVersion,
                    responseSchemaHash = snapshot.activeDraftResponseSchemaHash,
                    promptUsed = snapshot.activeDraftPromptUsed,
                    responseSchemaJson = snapshot.activeDraftResponseSchemaJson,
                    requestFingerprint = snapshot.activeDraftRequestFingerprint,
                    sourcePdfHash = snapshot.activeDraftSourcePdfHash
                ),
                targetLearnerId = remediationLearnerId
            )
            _uiState.update {
                it.copy(
                    activeDraftId = savedDraft.id,
                    activeDraftContentHash = savedDraft.contentHash,
                    generatedDisplayResult = formatDraftDisplayResult(
                        task = snapshot.task,
                        rawText = content,
                        workspaceId = wsId,
                        lesson = lesson
                    )
                )
            }
            val cloudSyncResult = if (isCloudAuthenticated) {
                firestoreSync.upsertDraft(currentUserId, savedDraft)
            } else {
                Result.failure(IllegalStateException("local mode"))
            }
            val cloudNote = if (cloudSyncResult.isSuccess) " • مزامنة سحابية ✓" else ""
            _uiState.update {
                it.copy(toastMessage = "تم حفظ نسخة جديدة من «${snapshot.task.labelAr}» كمسودة للمراجعة$cloudNote")
            }
        }
    }

    fun buildAndPublishInteractiveBundle(rawTextOverride: String? = null) {
        val snapshot = _uiState.value
        val lesson = snapshot.selectedLesson
        if (lesson == null) {
            _uiState.update {
                it.copy(alert = AlertMessage("حدد الدرس", "اختر درساً من المكتبة أولاً."))
            }
            return
        }
        val raw = (rawTextOverride ?: snapshot.generatedResult).trim()
        val activity = InteractiveActivityParser.parseStrictJson(raw, lesson.title)
        if (activity == null) {
            _uiState.update {
                it.copy(
                    alert = AlertMessage(
                        "تعذر بناء الحزمة التفاعلية",
                        "أدخل محتوى تفاعلياً صالحاً أو محطات مرقمة قبل تجهيز حزمة الأنشطة للطالب."
                    )
                )
            }
            return
        }
        val wsId = snapshot.workspace?.workspaceId.orEmpty().ifBlank { lesson.workspaceId }.ifBlank { lesson.rootPath }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                val pkg = repository.buildAndPublishInteractiveBundle(
                    workspaceId = wsId,
                    lesson = lesson,
                    activity = activity,
                    publishForStudents = true
                )
                if (pkg == null) {
                    _uiState.update {
                        it.copy(alert = AlertMessage("تعذر الحفظ", "تعذر الوصول إلى مجلد الحزم المحلي."))
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            previewingPackage = pkg,
                            studentPreviewMode = false,
                            toastMessage = "تم بناء ونشر حزمة الأنشطة التفاعلية (النسخة ${pkg.version}) للطالب ✓"
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(alert = AlertMessage("تعذر بناء الحزمة", e.message ?: "حدث خطأ غير متوقع"))
                }
            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    fun approveDraft(draftId: String) {
        viewModelScope.launch {
            val targetTask = lessonDrafts.value.firstOrNull { it.id == draftId }?.task
                ?: workspaceDrafts.value.firstOrNull { it.id == draftId }?.task
            runCatching {
                val syncedCount = repository.approveDraft(draftId, approvedBy = currentUserId)
                if (isCloudAuthenticated) {
                    runCatching { firestoreSync.updateDraftStatus(currentUserId, draftId, DraftStatus.APPROVED) }
                    if (targetTask == TaskType.LESSON_TEXT) {
                        syncPendingLessonTextOutbox()
                    }
                }
                syncedCount
            }.onSuccess { syncedCount ->
                val message = when (targetTask) {
                    TaskType.LESSON_TEXT ->
                        "تم اعتماد نص الدرس وحفظه كمرجع أساسي في قاعدة البيانات ✓"
                    TaskType.OBJECTIVES ->
                        "تم اعتماد الأهداف التعليمية للدرس ($syncedCount) ✓ يمكنك الآن توليد أو اعتماد المفاهيم."
                    TaskType.CONCEPTS ->
                        "تم اعتماد خريطة مفاهيم الدرس ($syncedCount) ✓ أصبحت متاحة لربط الأسئلة."
                    TaskType.QUESTIONS, TaskType.SOURCE_QUESTIONS ->
                        if (syncedCount > 0) "تم اعتماد النسخة ومزامنة $syncedCount أسئلة ✓"
                        else "تم اعتماد مسودة الأسئلة ✓"
                    else -> if (syncedCount > 0) {
                        "تم اعتماد النسخة ومزامنة $syncedCount عنصراً ✓"
                    } else {
                        "تم اعتماد النسخة للدرس ومزامنتها ✓"
                    }
                }
                _uiState.update { it.copy(toastMessage = message) }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        alert = AlertMessage(
                            "تعذر اعتماد المسودة",
                            error.message ?: "تحقق من استيفاء متطلبات المهمة وبنية المسودة قبل الاعتماد."
                        )
                    )
                }
            }
        }
    }

    fun publishDraft(draftId: String) {
        viewModelScope.launch {
            runCatching {
                val syncedCount = repository.publishDraft(draftId)
                if (isCloudAuthenticated) {
                    runCatching { firestoreSync.updateDraftStatus(currentUserId, draftId, DraftStatus.PUBLISHED) }
                }
                syncedCount
            }.onSuccess { syncedCount ->
                val message = if (syncedCount > 0) {
                    "تم نشر المحتوى للطالب ومزامنة $syncedCount عنصراً بنجاح ✓"
                } else {
                    "تم نشر المحتوى وإتاحته في مسار الطالب بنجاح ✓"
                }
                _uiState.update { it.copy(toastMessage = message) }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        alert = AlertMessage(
                            "تعذر نشر المحتوى للطالب",
                            error.message ?: "تأكد من جاهزية المسودة ومراجعتها قبل النشر."
                        )
                    )
                }
            }
        }
    }

    fun deleteDraft(draftId: String) {
        viewModelScope.launch {
            runCatching {
                repository.deleteDraft(draftId)
                if (isCloudAuthenticated) {
                    runCatching { firestoreSync.deleteDraft(currentUserId, draftId) }
                }
            }.onSuccess {
                _uiState.update { state ->
                    if (state.activeDraftId == draftId) state.clearActiveDraftContext().copy(toastMessage = "تم حذف المسودة")
                    else state.copy(toastMessage = "تم حذف المسودة")
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(alert = AlertMessage("تعذر حذف المسودة", error.message ?: "حدث خطأ أثناء الحذف."))
                }
            }
        }
    }

    fun syncWorkspaceToCloud() {
        val ws = _uiState.value.workspace
        if (ws == null) {
            _uiState.update {
                it.copy(alert = AlertMessage("لا توجد مساحة عمل", "اربط أو استورد مساحة عمل أولاً لمزامنتها مع السحابة."))
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                val localDrafts = repository.getWorkspaceDraftsSnapshot(ws.workspaceId, ws.rootPath)
                var draftsSynced = 0
                for (draft in localDrafts) {
                    if (firestoreSync.upsertDraft(currentUserId, draft).isSuccess) {
                        draftsSynced++
                    }
                }
                val activeLearner = _uiState.value.activeLearner
                val activeLearnerId = activeLearner.userId
                val localProgress = repository.getWorkspaceProgressSnapshot(ws.workspaceId, activeLearnerId)
                var progressSynced = 0
                val lessonsByKey = ws.lessons.associateBy { "${it.bookKey}|${it.unitKey}|${it.lessonKey}" }
                for (prog in localProgress) {
                    val matchedLesson = lessonsByKey["${prog.bookKey}|${prog.unitKey}|${prog.lessonKey}"]
                        ?: LessonRef(
                            grade = ws.gradeKey,
                            rootPath = ws.rootPath,
                            bookKey = prog.bookKey,
                            bookTitle = prog.bookKey,
                            subjectKey = prog.bookKey,
                            unitKey = prog.unitKey,
                            unitTitle = prog.unitKey,
                            lessonKey = prog.lessonKey,
                            title = prog.lessonKey,
                            workspaceId = ws.workspaceId
                        )
                    val res = firestoreSync.upsertLessonProgress(
                        userId = currentUserId,
                        workspaceId = ws.workspaceId,
                        lesson = matchedLesson,
                        completed = prog.completed,
                        xpEarned = if (prog.completed) EduMiniRepository.POINTS_LESSON_COMPLETED else 0,
                        scorePercent = if (prog.completed) 100 else 0,
                        localLearnerId = activeLearnerId
                    )
                    if (res.isSuccess) progressSynced++
                }
                _uiState.update {
                    it.copy(
                        alert = AlertMessage(
                            "تمت المزامنة السحابية",
                            "تمت مزامنة $draftsSynced مسودة و $progressSynced سجل تقدم للملف «${activeLearner.displayName}» مع السحابة بنجاح."
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(alert = AlertMessage("تعذرت المزامنة", e.message ?: "حدث خطأ أثناء الاتصال بالسحابة"))
                }
            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    fun pullWorkspaceFromCloud() {
        val ws = _uiState.value.workspace
        if (ws == null) {
            _uiState.update {
                it.copy(alert = AlertMessage("لا توجد مساحة عمل", "اربط أو استورد مساحة عمل أولاً لاستيراد البيانات من السحابة."))
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                val draftsResult = firestoreSync.fetchDraftsSnapshot(currentUserId)
                val progressResult = firestoreSync.fetchProgressSnapshot(currentUserId)
                val lessonTextsResult = firestoreSync.fetchLessonTextsWithChunks(currentUserId)
                val firstError = draftsResult.exceptionOrNull() ?: progressResult.exceptionOrNull()
                if (firstError != null) {
                    _uiState.update {
                        it.copy(
                            alert = AlertMessage(
                                "تعذر الاستيراد من السحابة",
                                firstError.message ?: "تأكد من تسجيل الدخول بحساب Google والاتصال بالإنترنت."
                            )
                        )
                    }
                    return@launch
                }
                val drafts = draftsResult.getOrDefault(emptyList())
                val progressList = progressResult.getOrDefault(emptyList())
                val lessonTexts = lessonTextsResult.getOrDefault(emptyList())
                val activeLearner = _uiState.value.activeLearner
                val (draftsImported, progressImported) = repository.importCloudSnapshotIntoRoom(
                    workspaceId = ws.workspaceId,
                    drafts = drafts,
                    progressList = progressList,
                    defaultLearnerId = activeLearner.userId
                )
                val lessonTextsImported = repository.importCloudLessonTextsIntoRoom(
                    workspaceId = ws.workspaceId,
                    cloudItems = lessonTexts
                )
                val syncedOutboxCount = syncPendingLessonTextOutbox()
                _uiState.update {
                    it.copy(
                        alert = AlertMessage(
                            "تم الاستيراد من السحابة",
                            "تم استيراد $draftsImported مسودة و$progressImported سجل تقدم و$lessonTextsImported نص درس إلى مساحة العمل المحلية للملف «${activeLearner.displayName}»" +
                                (if (syncedOutboxCount > 0) "، ورفع $syncedOutboxCount تحديثات معلقة." else ".")
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(alert = AlertMessage("تعذر الاستيراد من السحابة", e.message ?: "حدث خطأ أثناء الاتصال بالسحابة"))
                }
            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    fun loadCloudDraftIntoEditor(cloudDraft: CloudDraft) {
        val cloudTask = cloudDraft.taskTypeOrDefault()
        val matchedLesson = _uiState.value.workspace?.lessons?.firstOrNull {
            it.lessonKey == cloudDraft.lessonKey && it.bookKey == cloudDraft.bookKey
        } ?: _uiState.value.selectedLesson
        _uiState.update {
            it.copy(
                task = cloudTask,
                generatedResult = cloudDraft.content,
                generatedDisplayResult = formatDraftDisplayResult(
                    task = cloudTask,
                    rawText = cloudDraft.content,
                    workspaceId = it.workspace?.workspaceId.orEmpty(),
                    lesson = matchedLesson
                ),
                activeDraftId = "",
                activeDraftProvider = cloudDraft.provider,
                activeDraftModel = cloudDraft.model,
                activeDraftTemplateId = cloudDraft.templateId,
                activeDraftTemplateVersion = cloudDraft.templateVersion.toInt().coerceAtLeast(1),
                activeDraftResponseSchemaHash = cloudDraft.responseSchemaHash,
                activeDraftPromptUsed = cloudDraft.promptUsed,
                activeDraftResponseSchemaJson = cloudDraft.responseSchemaJson,
                activeDraftRequestFingerprint = cloudDraft.requestFingerprint,
                activeDraftContentHash = cloudDraft.contentHash,
                activeDraftSourcePdfHash = cloudDraft.sourcePdfHash,
                page = AppPage.STUDIO,
                toastMessage = "تم تحميل المسودة السحابية «${cloudDraft.title}»"
            )
        }
    }

    fun saveCurrentContentAsLessonText(fromGeneratedOutput: Boolean) {
        val snapshot = _uiState.value
        val lesson = snapshot.selectedLesson ?: return
        val rawContent = if (fromGeneratedOutput) snapshot.generatedResult else snapshot.sourceText
        if (rawContent.isBlank()) {
            _uiState.update { it.copy(alert = AlertMessage("محتوى فارغ", "لا يوجد نص لحفظه كنص للدرس.")) }
            return
        }
        viewModelScope.launch {
            runCatching {
                val parsed = if (fromGeneratedOutput) {
                    com.example.domain.content.LessonTextExtractionParser.parseStructured(rawContent)
                } else null
                val contentToSave = if (parsed != null && parsed.isValidJson && parsed.combinedText.isNotBlank()) {
                    parsed.combinedText
                } else {
                    rawContent.trim()
                }
                val extractionStatus = when {
                    !fromGeneratedOutput -> com.example.model.LessonTextExtractionStatus.MANUAL.id
                    parsed != null && parsed.isValidJson -> parsed.extractionStatus.id
                    else -> com.example.model.LessonTextExtractionStatus.PARTIAL.id
                }
                val missingPages = parsed?.missingPages.orEmpty()
                val warnings = parsed?.warnings.orEmpty()
                val saved = repository.saveLessonText(
                    workspaceId = snapshot.workspace?.workspaceId.orEmpty(),
                    lesson = lesson,
                    content = contentToSave,
                    extractionMethod = if (fromGeneratedOutput) "ai_generated" else "manual",
                    sourcePdfHash = snapshot.activeDraftSourcePdfHash,
                    templateId = snapshot.activeDraftTemplateId,
                    promptUsed = snapshot.activeDraftPromptUsed,
                    responseSchemaJson = snapshot.activeDraftResponseSchemaJson,
                    extractionStatus = extractionStatus,
                    missingPages = missingPages,
                    warnings = warnings,
                    sourceType = if (fromGeneratedOutput) "WORKSPACE_IMAGES" else "MANUAL"
                )
                saved to warnings
            }.onSuccess { (saved, warnings) ->
                if (isCloudAuthenticated) {
                    viewModelScope.launch { syncPendingLessonTextOutbox() }
                }
                val warningNote = if (warnings.isNotEmpty()) " (تحذير: ${warnings.first()})" else ""
                _uiState.update {
                    it.copy(
                        toastMessage = "تم حفظ نص الدرس بنجاح (الإصدار ${saved.version} • ${saved.chunkCount} مقطع)$warningNote ✓"
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(alert = AlertMessage("تعذر الحفظ", err.message ?: "خطأ في حفظ نص الدرس")) }
            }
        }
    }

    suspend fun syncPendingLessonTextOutbox(): Int {
        if (!isCloudAuthenticated) return 0
        val items = repository.getPendingSyncOutboxItems(limit = 50)
            .filter { it.entityType == "lesson_text" }
        var succeeded = 0
        for (item in items) {
            val parts = item.payloadRef.split("|")
            if (parts.size < 3) {
                repository.markOutboxItemFailed(item.id, item.retryCount, "مرجع المزامنة غير صالح")
                continue
            }
            val (bookKey, unitKey, lessonKey) = parts
            val wsId = item.workspaceId
            val stubLesson = LessonRef(
                grade = "",
                rootPath = wsId,
                bookKey = bookKey,
                bookTitle = bookKey,
                subjectKey = bookKey,
                unitKey = unitKey,
                unitTitle = unitKey,
                lessonKey = lessonKey,
                title = lessonKey,
                partKey = null,
                pageRange = null,
                workspaceId = wsId
            )
            if (item.operation == "DELETE") {
                val res = firestoreSync.deleteLessonTextWithChunks(currentUserId, wsId, bookKey, unitKey, lessonKey)
                if (res.isSuccess) {
                    repository.resolveOutboxItemCompleted(item.id)
                    succeeded++
                } else {
                    repository.markOutboxItemFailed(item.id, item.retryCount, res.exceptionOrNull()?.message.orEmpty())
                }
            } else {
                val record = repository.getLessonTextSnapshot(wsId, stubLesson)
                if (record == null) {
                    repository.resolveOutboxItemCompleted(item.id)
                    continue
                }
                val chunks = repository.getLessonTextChunksSnapshot(wsId, stubLesson)
                val res = firestoreSync.upsertLessonTextWithChunks(currentUserId, record, chunks)
                if (res.isSuccess) {
                    repository.markLessonTextSyncState(
                        workspaceId = wsId,
                        bookKey = bookKey,
                        unitKey = unitKey,
                        lessonKey = lessonKey,
                        status = com.example.model.LessonTextSyncStatus.SYNCED
                    )
                    repository.resolveOutboxItemCompleted(item.id)
                    succeeded++
                } else {
                    val err = res.exceptionOrNull()
                    val status = if (err is com.example.data.firebase.FirestoreSyncRepository.LessonTextSyncConflictException) {
                        com.example.model.LessonTextSyncStatus.CONFLICT
                    } else {
                        com.example.model.LessonTextSyncStatus.FAILED
                    }
                    repository.markLessonTextSyncState(
                        workspaceId = wsId,
                        bookKey = bookKey,
                        unitKey = unitKey,
                        lessonKey = lessonKey,
                        status = status,
                        error = err?.message.orEmpty()
                    )
                    repository.markOutboxItemFailed(item.id, item.retryCount, err?.message.orEmpty())
                }
            }
        }
        return succeeded
    }

    fun reextractLessonTextFromImages() {
        val snapshot = _uiState.value
        if (snapshot.selectedLesson == null) {
            _uiState.update { it.copy(alert = AlertMessage("حدد الدرس", "اختر درساً من المكتبة أولاً.")) }
            return
        }
        _uiState.update {
            it.copy(
                task = TaskType.LESSON_TEXT,
                studioGenerationMode = StudioGenerationMode.SINGLE_LESSON,
                studioGenerationOperation = StudioGenerationOperation.GENERATE,
                attachPdfPages = true
            )
        }
        generateContent(forceReextractLessonText = true)
    }

    fun useStoredLessonTextAsSource() {
        val stored = currentLessonText.value?.content ?: return
        if (stored.isBlank()) return
        _uiState.update {
            it.copy(
                sourceText = stored,
                toastMessage = "تم إدراج النص المحفوظ في مصدر الاستوديو ✓"
            )
        }
    }

    fun deleteStoredLessonText() {
        val snapshot = _uiState.value
        val lesson = snapshot.selectedLesson ?: return
        viewModelScope.launch {
            repository.deleteLessonText(
                workspaceId = snapshot.workspace?.workspaceId.orEmpty(),
                lesson = lesson
            )
            _uiState.update { it.copy(toastMessage = "تم حذف نص الدرس المحفوظ") }
        }
    }

    fun approveCloudDraft(cloudDraft: CloudDraft) {
        viewModelScope.launch {
            val res = firestoreSync.updateDraftStatus(currentUserId, cloudDraft.id, DraftStatus.APPROVED)
            _uiState.update {
                it.copy(
                    toastMessage = if (res.isSuccess) {
                        "تم اعتماد المسودة السحابية ✓"
                    } else {
                        "تعذر تحديث حالة المسودة السحابية"
                    }
                )
            }
        }
    }

    fun deleteCloudDraft(cloudDraft: CloudDraft) {
        viewModelScope.launch {
            val res = firestoreSync.deleteDraft(currentUserId, cloudDraft.id)
            _uiState.update {
                it.copy(
                    toastMessage = if (res.isSuccess) {
                        "تم حذف المسودة من السحابة"
                    } else {
                        "تعذر حذف المسودة السحابية"
                    }
                )
            }
        }
    }

    private fun canManageSystemAiModels(): Boolean = if (isCloudAuthenticated) {
        _uiState.value.authenticatedUserRole == UserRole.ADMIN && _uiState.value.isSystemAdmin
    } else {
        _uiState.value.userRole == UserRole.ADMIN
    }

    fun addAiModel(model: AiModelDefinition) {
        if (!canManageSystemAiModels()) {
            _uiState.update { it.copy(alert = AlertMessage("صلاحية غير كافية", "إدارة كتالوج النماذج متاحة لمدير النظام فقط.")) }
            return
        }
        viewModelScope.launch {
            runCatching {
                if (isCloudAuthenticated) {
                    firestoreSync.upsertAiModelDefinition(model)
                    runCatching { firestoreSync.fetchAiModelCatalog() }.getOrDefault(_uiState.value.aiModelCatalog)
                } else {
                    repository.addAiModel(model)
                    repository.loadAiModelCatalog()
                }
            }
                .onSuccess { catalog ->
                    _uiState.update {
                        it.copy(
                            aiModelCatalog = catalog,
                            toastMessage = if (isCloudAuthenticated) {
                                "تمت إضافة النموذج إلى القائمة المركزية."
                            } else {
                                "تمت إضافة النموذج وحفظه محلياً في الوضع التجريبي."
                            }
                        )
                    }
                }
                .onFailure { error -> _uiState.update { it.copy(alert = AlertMessage("تعذر إضافة النموذج", error.message ?: "تحقق من صلاحيات مدير النظام.")) } }
        }
    }

    fun updateAiModel(originalModelId: String, model: AiModelDefinition) {
        if (!canManageSystemAiModels()) {
            _uiState.update { it.copy(alert = AlertMessage("صلاحية غير كافية", "إدارة كتالوج النماذج متاحة لمدير النظام فقط.")) }
            return
        }
        viewModelScope.launch {
            runCatching {
                if (isCloudAuthenticated) {
                    firestoreSync.renameAiModelDefinition(originalModelId, model)
                    runCatching { firestoreSync.fetchAiModelCatalog() }.getOrDefault(_uiState.value.aiModelCatalog)
                } else {
                    repository.updateAiModel(originalModelId, model)
                    repository.loadAiModelCatalog()
                }
            }.onSuccess { catalog ->
                _uiState.update {
                    it.copy(
                        aiModelCatalog = catalog,
                        toastMessage = if (isCloudAuthenticated) {
                            "تم تحديث النموذج المركزي."
                        } else {
                            "تم تحديث النموذج المحلي."
                        }
                    )
                }
            }.onFailure { error ->
                _uiState.update { it.copy(alert = AlertMessage("تعذر تعديل النموذج", error.message ?: "تحقق من بيانات النموذج.")) }
            }
        }
    }

    fun deleteAiModel(modelId: String) {
        if (!canManageSystemAiModels()) {
            _uiState.update { it.copy(alert = AlertMessage("صلاحية غير كافية", "إدارة كتالوج النماذج متاحة لمدير النظام فقط.")) }
            return
        }
        viewModelScope.launch {
            runCatching {
                if (isCloudAuthenticated) {
                    firestoreSync.deleteAiModelDefinition(modelId)
                    runCatching { firestoreSync.fetchAiModelCatalog() }.getOrDefault(_uiState.value.aiModelCatalog)
                } else {
                    repository.deleteAiModel(modelId)
                    repository.loadAiModelCatalog()
                }
            }
                .onSuccess { catalog ->
                    _uiState.update {
                        it.copy(
                            aiModelCatalog = catalog,
                            toastMessage = if (isCloudAuthenticated) {
                                "تم حذف النموذج من القائمة المركزية."
                            } else {
                                "تم حذف النموذج من الكتالوج المحلي."
                            }
                        )
                    }
                }
                .onFailure { error -> _uiState.update { it.copy(alert = AlertMessage("تعذر حذف النموذج", error.message ?: "قد يكون النموذج افتراضياً.")) } }
        }
    }

    fun setDefaultAiModel(provider: ProviderType, modelId: String) {
        if (!canManageSystemAiModels()) {
            _uiState.update { it.copy(alert = AlertMessage("صلاحية غير كافية", "تحديد النموذج الافتراضي متاح لمدير النظام فقط.")) }
            return
        }
        viewModelScope.launch {
            runCatching {
                if (isCloudAuthenticated) {
                    firestoreSync.setDefaultAiModel(provider, modelId)
                    runCatching { firestoreSync.fetchAiModelCatalog() }.getOrDefault(_uiState.value.aiModelCatalog)
                } else {
                    repository.setDefaultAiModel(provider, modelId)
                    repository.loadAiModelCatalog()
                }
            }
                .onSuccess { catalog ->
                    _uiState.update {
                        it.copy(
                            aiModelCatalog = catalog,
                            toastMessage = if (isCloudAuthenticated) {
                                "تم تغيير النموذج الافتراضي المركزي."
                            } else {
                                "تم تعيين النموذج الافتراضي محلياً."
                            }
                        )
                    }
                }
                .onFailure { error -> _uiState.update { it.copy(alert = AlertMessage("تعذر تغيير النموذج الافتراضي", error.message ?: "النموذج غير متاح.")) } }
        }
    }

    fun selectDefaultAiProvider(type: ProviderType) {
        viewModelScope.launch {
            runCatching { repository.saveSelectedProviderType(type) }
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            selectedProvider = type,
                            toastMessage = "تم تغيير مزود التوليد الافتراضي إلى ${type.displayName}. الطلبات الجديدة ستستخدم هذا المزود فقط."
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(alert = AlertMessage("تعذر تغيير مزود AI", error.message ?: "تعذر حفظ الاختيار"))
                    }
                }
        }
    }

    fun updateLessonQuizPassPercent(percent: Int) {
        val snapshot = _uiState.value
        val canManage = if (snapshot.isCloudAuthenticated) {
            snapshot.authenticatedUserRole == UserRole.ADMIN
        } else {
            snapshot.userRole == UserRole.ADMIN
        }
        if (!canManage) {
            _uiState.update {
                it.copy(
                    alert = AlertMessage(
                        "صلاحية غير كافية",
                        "تعديل نسبة اجتياز الدرس متاح للمدير أو المعلم فقط."
                    )
                )
            }
            return
        }
        val clamped = percent.coerceIn(
            EduMiniRepository.MIN_LESSON_QUIZ_PASS_PERCENT,
            EduMiniRepository.MAX_LESSON_QUIZ_PASS_PERCENT
        )
        repository.setLessonQuizPassPercent(clamped)
        _uiState.update {
            it.copy(
                lessonQuizPassPercent = clamped,
                toastMessage = "تم تحديث نسبة اجتياز الدرس إلى ${clamped}%"
            )
        }
    }

    fun updateProviderType(type: ProviderType) {
        _uiState.update { state ->
            state.copy(providerForm = state.providerForm.copy(provider = type))
        }
    }

    fun updateFormBaseUrl(value: String) {
        _uiState.update { it.copy(providerForm = it.providerForm.copy(baseUrl = value)) }
    }

    fun updateFormApiKey(value: String) {
        _uiState.update { it.copy(providerForm = it.providerForm.copy(apiKey = value)) }
    }

    fun startEditProvider(profile: ProviderConfig) {
        _uiState.update {
            it.copy(
                providerForm = ProviderFormState(
                    editingProviderId = profile.id,
                    provider = profile.provider,
                    baseUrl = profile.baseUrl.ifBlank { "https://api.openai.com/v1" },
                    apiKey = profile.apiKey,
                    dailyRequestLimit = profile.dailyRequestLimit.toString(),
                    quotaTimeZone = profile.quotaTimeZone
                )
            )
        }
    }

    fun cancelEditProvider() {
        _uiState.update { it.copy(providerForm = ProviderFormState()) }
    }

    fun testFormProvider() {
        val state = _uiState.value
        val form = state.providerForm
        if (form.apiKey.trim().isEmpty()) {
            _uiState.update {
                it.copy(alert = AlertMessage("بيانات ناقصة", "أدخل مفتاح API أولاً."))
            }
            return
        }
        val selectedModel = state.aiModelCatalog.firstOrNull {
            it.provider == form.provider && it.isDefault && it.isEnabled &&
                it.supportsGenerateContent && it.lifecycleStatus != AiModelDefinition.STATUS_DEPRECATED
        }?.modelId ?: state.aiModelCatalog.firstOrNull {
            it.provider == form.provider && it.isEnabled &&
                it.supportsGenerateContent && it.lifecycleStatus != AiModelDefinition.STATUS_DEPRECATED
        }?.modelId.orEmpty()
        if (selectedModel.isBlank()) {
            _uiState.update {
                it.copy(alert = AlertMessage("لا يوجد نموذج متاح", "أضف نموذجاً مفعّلاً لهذا المزود إلى كتالوج النماذج أولاً."))
            }
            return
        }
        val probe = ProviderConfig(
            id = form.editingProviderId ?: "probe",
            provider = form.provider,
            label = state.providers.firstOrNull { it.id == form.editingProviderId && it.provider == form.provider }?.label
                ?: ProviderApiKeyNames.nextName(form.provider, state.providers),
            model = selectedModel,
            baseUrl = form.baseUrl.trim(),
            apiKey = form.apiKey.trim(),
            enabled = true,
            createdAt = System.currentTimeMillis()
        )
        testSavedProvider(probe)
    }

    fun testSavedProvider(profile: ProviderConfig) {
        val state = _uiState.value
        if (state.isTestingProvider) return
        val testModel = profile.model.ifBlank {
            state.aiModelCatalog.firstOrNull {
                it.provider == profile.provider && it.isDefault && it.isEnabled &&
                    it.supportsGenerateContent && it.lifecycleStatus != AiModelDefinition.STATUS_DEPRECATED
            }?.modelId ?: state.aiModelCatalog.firstOrNull {
                it.provider == profile.provider && it.isEnabled &&
                    it.supportsGenerateContent && it.lifecycleStatus != AiModelDefinition.STATUS_DEPRECATED
            }?.modelId.orEmpty()
        }
        if (testModel.isBlank()) {
            _uiState.update {
                it.copy(alert = AlertMessage("لا يوجد نموذج متاح", "أضف نموذجاً مفعّلاً لهذا المزود إلى كتالوج النماذج أولاً."))
            }
            return
        }
        val profileToTest = profile.copy(model = testModel)
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingProvider = true) }
            try {
                val report = repository.testProviderConnection(profileToTest)
                _uiState.update {
                    it.copy(alert = AlertMessage("نجاح اختبار النموذج", report))
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: AiExecutionException) {
                val title = when (error.kind) {
                    AiExecutionFailureKind.INVALID_CREDENTIALS -> "مفتاح API غير صالح"
                    AiExecutionFailureKind.QUOTA_EXHAUSTED -> "حصة API مستنفدة"
                    AiExecutionFailureKind.RATE_LIMITED -> "النموذج مزدحم أو تجاوز حد الطلبات"
                    AiExecutionFailureKind.MODEL_UNAVAILABLE -> "النموذج غير متاح"
                    AiExecutionFailureKind.NETWORK_ERROR -> "خطأ في الاتصال"
                    AiExecutionFailureKind.EMPTY_RESPONSE -> "استجابة فارغة"
                    AiExecutionFailureKind.INVALID_REQUEST -> "طلب API غير صالح"
                    AiExecutionFailureKind.PROVIDER_UNAVAILABLE -> "تعذر الوصول إلى المزود"
                }
                _uiState.update {
                    it.copy(alert = AlertMessage(title, error.message ?: "تعذر اختبار النموذج"))
                }
            } catch (error: Exception) {
                val safeMessage = error.message.orEmpty()
                    .replace(profile.apiKey, "[مفتاح مخفي]")
                    .ifBlank { "تعذر اختبار النموذج بسبب خطأ غير متوقع." }
                _uiState.update {
                    it.copy(alert = AlertMessage("فشل اختبار النموذج", safeMessage))
                }
            } finally {
                _uiState.update { it.copy(isTestingProvider = false) }
            }
        }
    }

    fun clearRecentRuns() {
        viewModelScope.launch {
            repository.clearGenerationRuns()
            _uiState.update {
                it.copy(alert = AlertMessage("تم المسح", "تم مسح سجل آخر المحاولات."))
            }
        }
    }

    fun savePromptTemplate(title: String, task: TaskType, instructions: String, responseSchemaJson: String, responseMappingJson: String, templateId: String?) {
        if (title.isBlank() || instructions.isBlank()) return
        viewModelScope.launch {
            try {
                repository.savePromptTemplate(
                    title = title,
                    task = task,
                    instructions = instructions,
                    responseSchemaJson = if (task == TaskType.QUESTIONS) "" else responseSchemaJson,
                    responseMappingJson = if (task == TaskType.QUESTIONS) "" else responseMappingJson,
                    responseFormat = if (task == TaskType.QUESTIONS || responseSchemaJson.isNotBlank()) "json" else "text",
                    templateId = templateId
                )
                _uiState.update {
                    it.copy(alert = AlertMessage("تم الحفظ", if (templateId == null) {
                        "تمت إضافة قالب التوجيه «${title.trim()}»."
                    } else {
                        "تم تحديث القالب «${title.trim()}» وزيادة إصداره."
                    }))
                }
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(alert = AlertMessage("تعذر حفظ القالب", error.message ?: "تحقق من JSON الخاص بمخطط الاستجابة وخريطة الحقول."))
                }
            }
        }
    }

    fun deletePromptTemplate(id: String) {
        viewModelScope.launch {
            repository.deletePromptTemplate(id)
        }
    }

    fun saveGeneratedDraftToQuestionBank() {
        val snapshot = _uiState.value
        if (snapshot.task != TaskType.QUESTIONS) {
            _uiState.update {
                it.copy(alert = AlertMessage("إجراء غير متاح", "اعتماد بنك الأسئلة متاح لمهمة بنك الأسئلة فقط."))
            }
            return
        }
        val draftId = snapshot.activeDraftId
        if (draftId.isBlank()) {
            _uiState.update {
                it.copy(alert = AlertMessage("لا توجد مسودة محفوظة", "احفظ الناتج كمسودة أولاً ثم اعتمده لإضافته إلى بنك الأسئلة."))
            }
            return
        }
        viewModelScope.launch {
            runCatching { repository.approveDraft(draftId, approvedBy = currentUserId) }
                .onSuccess { count ->
                    _uiState.update {
                        it.copy(
                            toastMessage = "تم اعتماد المسودة. عدد الأسئلة التي تمت ترقيتها إلى البنك: $count.",
                            alert = null
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(alert = AlertMessage("تعذر اعتماد الأسئلة", error.message ?: "تحقق من بنية المسودة ثم أعد المحاولة."))
                    }
                }
        }
    }

    fun addManualQuestion(
        type: QuestionType,
        prompt: String,
        options: List<String>,
        correctAnswer: String,
        rationale: String,
        difficulty: QuestionDifficulty,
        conceptTag: String = "",
        cognitiveLevel: String = "",
        rubricCriteria: List<com.example.model.RubricCriterion> = emptyList()
    ) {
        val snapshot = _uiState.value
        val lesson = snapshot.selectedLesson ?: return
        viewModelScope.launch {
            repository.addManualQuestion(
                workspaceId = snapshot.workspace?.workspaceId.orEmpty(),
                lesson = lesson,
                type = type,
                prompt = prompt,
                options = options,
                correctAnswer = correctAnswer,
                rationale = rationale,
                difficulty = difficulty,
                conceptTag = conceptTag,
                cognitiveLevel = cognitiveLevel,
                rubricCriteria = rubricCriteria
            )
        }
    }

    fun updateQuestion(
        questionId: String,
        type: QuestionType,
        prompt: String,
        options: List<String>,
        correctAnswer: String,
        rationale: String,
        difficulty: QuestionDifficulty,
        conceptTag: String,
        reviewed: Boolean,
        cognitiveLevel: String = "",
        rubricCriteria: List<com.example.model.RubricCriterion> = emptyList()
    ) {
        viewModelScope.launch {
            repository.updateQuestion(
                questionId = questionId,
                type = type,
                prompt = prompt,
                options = options,
                correctAnswer = correctAnswer,
                rationale = rationale,
                difficulty = difficulty,
                conceptTag = conceptTag,
                reviewed = reviewed,
                cognitiveLevel = cognitiveLevel,
                rubricCriteria = rubricCriteria
            )
            _uiState.update { it.copy(toastMessage = "تم تحديث السؤال والمفهوم المرتبط") }
        }
    }

    fun toggleQuestionReviewed(questionId: String, currentlyReviewed: Boolean) {
        viewModelScope.launch {
            repository.toggleQuestionReviewed(questionId, currentlyReviewed)
        }
    }

    fun setQuestionIncludedInLessonPassQuiz(questionId: String, included: Boolean) {
        viewModelScope.launch {
            runCatching {
                repository.setQuestionIncludedInLessonPassQuiz(
                    questionId = questionId,
                    included = included,
                    targetLesson = null
                )
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        toastMessage = if (included) {
                            "تمت إضافة السؤال إلى اختبار اجتياز الدرس"
                        } else {
                            "تمت إزالة السؤال من اختبار اجتياز الدرس"
                        }
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        toastMessage = error.message ?: "السؤال غير مؤهل لاختبار اجتياز الدرس."
                    )
                }
            }
        }
    }

    fun includeAllEligiblePassQuestionsForLesson(lesson: LessonRef) {
        val workspaceId = _uiState.value.workspace?.workspaceId.orEmpty()
        viewModelScope.launch {
            runCatching {
                repository.includeEligibleLessonQuestionsInPassQuiz(
                    workspaceId = workspaceId,
                    lesson = lesson,
                    maxToAdd = 5
                )
            }.onSuccess { addedCount ->
                _uiState.update {
                    it.copy(
                        toastMessage = if (addedCount > 0) {
                            "تم ربط $addedCount سؤال مؤهل باختبار اجتياز «${lesson.title}» ✓"
                        } else {
                            "لا توجد أسئلة اختيار من متعدد أو صح وخطأ معتمدة وغير مربوطة بعد لهذا الدرس."
                        }
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        toastMessage = error.message ?: "تعذر ربط أسئلة الاجتياز للدرس."
                    )
                }
            }
        }
    }

    private fun buildAnonymizedAdaptiveLessonContext(lesson: LessonRef, targetTask: TaskType): String {
        if (targetTask !in setOf(TaskType.REMEDIATION, TaskType.DIFFICULTY_ADAPTER, TaskType.ASSESSMENT)) {
            return ""
        }
        val state = _uiState.value
        if (targetTask != TaskType.REMEDIATION && !state.includeAssessmentEvidenceForRemediation) {
            return ""
        }
        val built = RemediationEvidenceBuilder.build(
            lesson = lesson,
            lessonQuestions = workspaceQuestions.value,
            conceptSummaries = conceptMasterySummaries.value,
            learningReport = learningProgressReport.value,
            assessments = workspaceAssessments.value,
            assessmentAttempts = workspaceAttempts.value,
            questionResponses = learnerQuestionResponses.value,
            knownPersonNames = knownPersonNamesForPrivacy(state)
        )
        return if (built.promptSection.isBlank()) "" else "\n\n${built.promptSection}"
    }

    fun deleteQuestion(questionId: String) {
        viewModelScope.launch {
            repository.deleteQuestion(questionId)
        }
    }

    fun recordQuizCompleted(correct: Int, total: Int, earnedXp: Int, pendingReviewCount: Int = 0) {
        val activeUserId = _uiState.value.activeLearner.userId
        val selectedLessonKey = _uiState.value.selectedLesson?.lessonKey ?: "question_bank"
        val scorePercent = if (total > 0) ((correct * 100f) / total).toInt().coerceIn(0, 100) else 0
        val passThreshold = _uiState.value.lessonQuizPassPercent
        viewModelScope.launch {
            repository.recordStudyActivity(userId = activeUserId)
            analyticsTracker?.trackQuizAttemptSubmitted(
                lessonKey = selectedLessonKey,
                score = scorePercent,
                passed = pendingReviewCount == 0 && scorePercent >= passThreshold
            )
            _uiState.update {
                it.copy(
                    alert = AlertMessage(
                        if (pendingReviewCount > 0) "تم تسليم الاختبار" else "أحسنت!",
                        if (pendingReviewCount > 0) {
                            "تم تسجيل $correct إجابة صحيحة تلقائياً، وهناك $pendingReviewCount إجابة تحليلية بانتظار مراجعة المعلم. الدرجة النهائية لم تعتمد بعد."
                        } else {
                            "أنهيت الاختبار بنتيجة $correct/$total وحصلت على +$earnedXp XP."
                        }
                    )
                )
            }
        }
    }

    fun createAssessment(
        title: String,
        kind: AssessmentKind,
        questionIds: List<String>,
        timeLimitMinutes: Int,
        passScorePercent: Int,
        proctored: Boolean = false,
        aiQuestionsOnly: Boolean = true
    ) {
        val wsId = _uiState.value.workspace?.workspaceId.orEmpty()
        if (wsId.isBlank() || title.isBlank() || questionIds.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                repository.createAssessment(
                    workspaceId = wsId,
                    title = title,
                    kind = kind,
                    questionIds = questionIds,
                    timeLimitMinutes = timeLimitMinutes,
                    passScorePercent = passScorePercent,
                    proctored = proctored,
                    aiQuestionsOnly = aiQuestionsOnly
                )
            }.onSuccess { created ->
                val proctoringBadge = if (created.proctored) " • مراقب" else ""
                _uiState.update {
                    it.copy(
                        alert = AlertMessage(
                            "تم إنشاء التقييم",
                            "حُفظ «${created.title}» (${created.questionIds.size} سؤال • ${created.kind.labelAr}$proctoringBadge)."
                        )
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        alert = AlertMessage(
                            "تعذر إنشاء التقييم",
                            error.message ?: "تحقق من أهلية الأسئلة المحددة وأعد المحاولة."
                        )
                    )
                }
            }
        }
    }

    fun updateAssessment(
        assessmentId: String,
        title: String,
        kind: AssessmentKind,
        questionIds: List<String>,
        timeLimitMinutes: Int,
        passScorePercent: Int,
        proctored: Boolean = false,
        aiQuestionsOnly: Boolean = true
    ) {
        if (assessmentId.isBlank() || title.isBlank() || questionIds.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                repository.updateAssessment(
                    assessmentId = assessmentId,
                    title = title,
                    kind = kind,
                    questionIds = questionIds,
                    timeLimitMinutes = timeLimitMinutes,
                    passScorePercent = passScorePercent,
                    proctored = proctored,
                    aiQuestionsOnly = aiQuestionsOnly
                )
            }.onSuccess {
                _uiState.update { it.copy(toastMessage = "تم تحديث التقييم «${title.trim()}» ✓") }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(alert = AlertMessage("تعذر تحديث التقييم", error.message ?: "تحقق من البيانات وأعد المحاولة."))
                }
            }
        }
    }

    fun deleteAssessment(assessmentId: String) {
        viewModelScope.launch {
            repository.deleteAssessment(assessmentId)
            _uiState.update { it.copy(toastMessage = "تم حذف التقييم") }
        }
    }

    fun recordAssessmentAttempt(
        assessment: AssessmentRecord,
        questions: List<QuestionItem>,
        answers: Map<String, String>,
        correctCount: Int,
        totalQuestions: Int,
        scorePercent: Int,
        durationSeconds: Int,
        earnedXp: Int,
        proctored: Boolean = assessment.proctored,
        focusLossCount: Int = 0,
        proctoringStatus: String = if (assessment.proctored) "CLEAN" else "UNPROCTORED",
        proctoringNotes: String = ""
    ) {
        val activeUserId = _uiState.value.activeLearner.userId
        viewModelScope.launch {
            val record = repository.recordAssessmentAttempt(
                assessment = assessment,
                correctCount = correctCount,
                totalQuestions = totalQuestions,
                scorePercent = scorePercent,
                durationSeconds = durationSeconds,
                earnedXp = earnedXp,
                userId = activeUserId,
                proctored = proctored,
                focusLossCount = focusLossCount,
                proctoringStatus = proctoringStatus,
                proctoringNotes = proctoringNotes,
                questions = questions,
                answers = answers
            )
            val passLabel = when {
                record.gradingStatus == "PENDING_REVIEW" -> "تم تسليم التقييم وبانتظار تصحيح ${record.pendingReviewCount} إجابة تحليلية"
                record.passed -> "اجتزت التقييم بنجاح"
                else -> "لم تصل لدرجة النجاح (${assessment.passScorePercent}%)"
            }
            val proctoringLabel = if (record.proctored && record.focusLossCount > 0) {
                " • تنبيه مراقبة (${record.focusLossCount} خروج)"
            } else if (record.proctored) {
                " • مراقبة سليمة ✓"
            } else ""
            _uiState.update {
                it.copy(
                    alert = AlertMessage(
                        "نتيجة ${assessment.title}",
                        "$passLabel • ${record.correctCount}/${record.totalQuestions} (${record.scorePercent}%) • +${record.earnedXp} XP$proctoringLabel."
                    )
                )
            }
        }
    }

    fun createConceptDraft(conceptKey: String, title: String, description: String, sourceEvidence: String) {
        val snapshot = _uiState.value
        val authorizedTeacher = if (snapshot.isCloudAuthenticated) snapshot.authenticatedUserRole == UserRole.ADMIN
            else snapshot.userRole == UserRole.ADMIN
        val workspaceId = snapshot.workspace?.workspaceId.orEmpty()
        if (!authorizedTeacher || workspaceId.isBlank()) return
        viewModelScope.launch {
            runCatching {
                repository.createConceptDraft(workspaceId, conceptKey, title, description, sourceEvidence, currentUserId)
            }.onSuccess {
                _uiState.update { it.copy(alert = AlertMessage("تم حفظ المفهوم", "أُضيف المفهوم كمسودة ويحتاج إلى اعتماد المعلم.")) }
            }.onFailure { error ->
                _uiState.update { it.copy(alert = AlertMessage("تعذر حفظ المفهوم", error.message ?: "بيانات المفهوم غير مكتملة.")) }
            }
        }
    }

    fun approveConcept(conceptId: String) {
        val snapshot = _uiState.value
        val authorizedTeacher = if (snapshot.isCloudAuthenticated) snapshot.authenticatedUserRole == UserRole.ADMIN
            else snapshot.userRole == UserRole.ADMIN
        if (!authorizedTeacher) return
        viewModelScope.launch {
            runCatching { repository.approveConcept(conceptId, currentUserId) }
                .onSuccess { _uiState.update { it.copy(alert = AlertMessage("تم اعتماد المفهوم", "أصبح المفهوم متاحاً للربط بالأسئلة.")) } }
                .onFailure { error -> _uiState.update { it.copy(alert = AlertMessage("تعذر اعتماد المفهوم", error.message ?: "تعذر تحديث المفهوم.")) } }
        }
    }

    fun updateConcept(
        conceptId: String,
        title: String,
        description: String,
        sourceEvidence: String
    ) {
        val snapshot = _uiState.value
        val authorizedTeacher = if (snapshot.isCloudAuthenticated) snapshot.authenticatedUserRole == UserRole.ADMIN
            else snapshot.userRole == UserRole.ADMIN
        if (!authorizedTeacher) return
        viewModelScope.launch {
            runCatching {
                repository.updateConcept(conceptId, title, description, sourceEvidence)
            }.onSuccess {
                _uiState.update { it.copy(toastMessage = "تم تحديث المفهوم بنجاح ✓") }
            }.onFailure { error ->
                _uiState.update { it.copy(alert = AlertMessage("تعذر تحديث المفهوم", error.message ?: "تحقق من البيانات.")) }
            }
        }
    }

    fun deleteConcept(conceptId: String) {
        val snapshot = _uiState.value
        val authorizedTeacher = if (snapshot.isCloudAuthenticated) snapshot.authenticatedUserRole == UserRole.ADMIN
            else snapshot.userRole == UserRole.ADMIN
        if (!authorizedTeacher) return
        viewModelScope.launch {
            runCatching { repository.deleteConcept(conceptId) }
                .onSuccess { _uiState.update { it.copy(toastMessage = "تم حذف المفهوم وروابطه") } }
                .onFailure { error -> _uiState.update { it.copy(alert = AlertMessage("تعذر حذف المفهوم", error.message ?: "تعذر تنفيذ الحذف.")) } }
        }
    }

    fun createLearningObjective(
        lesson: LessonRef,
        objectiveKey: String,
        title: String,
        description: String,
        performanceIndicator: String,
        cognitiveLevel: String,
        sourceEvidence: String,
        priority: String
    ) {
        val snapshot = _uiState.value
        val authorizedTeacher = if (snapshot.isCloudAuthenticated) snapshot.authenticatedUserRole == UserRole.ADMIN
            else snapshot.userRole == UserRole.ADMIN
        val workspaceId = snapshot.workspace?.workspaceId.orEmpty()
        if (!authorizedTeacher || workspaceId.isBlank()) return
        viewModelScope.launch {
            runCatching {
                repository.createLearningObjective(
                    workspaceId = workspaceId,
                    lesson = lesson,
                    objectiveKey = objectiveKey,
                    title = title,
                    description = description,
                    performanceIndicator = performanceIndicator,
                    cognitiveLevel = cognitiveLevel,
                    sourceEvidence = sourceEvidence,
                    priority = priority,
                    createdBy = currentUserId
                )
            }.onSuccess {
                _uiState.update { it.copy(toastMessage = "تمت إضافة الهدف التعليمي بنجاح ✓") }
            }.onFailure { error ->
                _uiState.update { it.copy(alert = AlertMessage("تعذر إضافة الهدف", error.message ?: "تحقق من البيانات.")) }
            }
        }
    }

    fun updateLearningObjective(
        objectiveId: String,
        title: String,
        description: String,
        performanceIndicator: String,
        cognitiveLevel: String,
        sourceEvidence: String,
        priority: String
    ) {
        val snapshot = _uiState.value
        val authorizedTeacher = if (snapshot.isCloudAuthenticated) snapshot.authenticatedUserRole == UserRole.ADMIN
            else snapshot.userRole == UserRole.ADMIN
        if (!authorizedTeacher) return
        viewModelScope.launch {
            runCatching {
                repository.updateLearningObjective(
                    objectiveId = objectiveId,
                    title = title,
                    description = description,
                    performanceIndicator = performanceIndicator,
                    cognitiveLevel = cognitiveLevel,
                    sourceEvidence = sourceEvidence,
                    priority = priority
                )
            }.onSuccess {
                _uiState.update { it.copy(toastMessage = "تم تحديث الهدف التعليمي ✓") }
            }.onFailure { error ->
                _uiState.update { it.copy(alert = AlertMessage("تعذر تحديث الهدف", error.message ?: "تحقق من البيانات.")) }
            }
        }
    }

    fun deleteLearningObjective(objectiveId: String) {
        val snapshot = _uiState.value
        val authorizedTeacher = if (snapshot.isCloudAuthenticated) snapshot.authenticatedUserRole == UserRole.ADMIN
            else snapshot.userRole == UserRole.ADMIN
        if (!authorizedTeacher) return
        viewModelScope.launch {
            runCatching { repository.deleteLearningObjective(objectiveId) }
                .onSuccess { _uiState.update { it.copy(toastMessage = "تم حذف الهدف التعليمي") } }
                .onFailure { error -> _uiState.update { it.copy(alert = AlertMessage("تعذر حذف الهدف", error.message ?: "تعذر الحذف.")) } }
        }
    }

    fun mapQuestionToConcept(questionId: String, conceptId: String) {
        val snapshot = _uiState.value
        val authorizedTeacher = if (snapshot.isCloudAuthenticated) snapshot.authenticatedUserRole == UserRole.ADMIN
            else snapshot.userRole == UserRole.ADMIN
        val workspaceId = snapshot.workspace?.workspaceId.orEmpty()
        if (!authorizedTeacher || workspaceId.isBlank()) return
        viewModelScope.launch {
            runCatching {
                repository.mapQuestionToApprovedConcepts(workspaceId, questionId, listOf(conceptId), currentUserId)
            }.onSuccess { _uiState.update { it.copy(alert = AlertMessage("تم ربط السؤال", "حُفظ ارتباط السؤال بالمفهوم المعتمد.")) } }
                .onFailure { error -> _uiState.update { it.copy(alert = AlertMessage("تعذر ربط السؤال", error.message ?: "تعذر حفظ الارتباط.")) } }
        }
    }

    fun syncConceptQuestionMappings(conceptId: String, questionIds: List<String>) {
        val snapshot = _uiState.value
        val authorizedTeacher = if (snapshot.isCloudAuthenticated) snapshot.authenticatedUserRole == UserRole.ADMIN
            else snapshot.userRole == UserRole.ADMIN
        val workspaceId = snapshot.workspace?.workspaceId.orEmpty()
        if (!authorizedTeacher || workspaceId.isBlank()) return
        viewModelScope.launch {
            runCatching {
                repository.syncApprovedConceptQuestionMappings(workspaceId, conceptId, questionIds, currentUserId)
            }.onSuccess {
                val count = questionIds.distinct().size
                _uiState.update {
                    it.copy(
                        toastMessage = if (count == 0) "تم فك ارتباط المفهوم بالأسئلة"
                        else "تم ربط المفهوم بـ $count سؤالاً معتمداً"
                    )
                }
            }.onFailure { error ->
                _uiState.update { it.copy(alert = AlertMessage("تعذر ربط السؤال", error.message ?: "تعذر حفظ الارتباط.")) }
            }
        }
    }

    fun finalizeQuestionResponseGrade(
        responseId: String,
        awardedPoints: Double,
        feedback: String,
        overrideReason: String = "",
        acceptAiSuggestion: Boolean = false
    ) {
        val snapshot = _uiState.value
        val authorizedTeacher = if (snapshot.isCloudAuthenticated) {
            snapshot.authenticatedUserRole == UserRole.ADMIN
        } else snapshot.userRole == UserRole.ADMIN
        if (!authorizedTeacher) {
            _uiState.update { it.copy(alert = AlertMessage("صلاحية غير كافية", "اعتماد تصحيح الإجابات متاح للمدير أو المعلم فقط.")) }
            return
        }
        viewModelScope.launch {
            runCatching {
                repository.finalizeQuestionResponseGrade(
                    responseId, awardedPoints, feedback, currentUserId, overrideReason, acceptAiSuggestion
                )
            }.onSuccess {
                _uiState.update { it.copy(alert = AlertMessage("تم اعتماد التصحيح", "حُفظت الدرجة النهائية وملاحظات المعلم.")) }
            }.onFailure { error ->
                _uiState.update { it.copy(alert = AlertMessage("تعذر اعتماد التصحيح", error.message ?: "حدث خطأ غير متوقع.")) }
            }
        }
    }

    fun rejectAiQuestionGrade(responseId: String) {
        val snapshot = _uiState.value
        val authorizedTeacher = if (snapshot.isCloudAuthenticated) snapshot.authenticatedUserRole == UserRole.ADMIN
            else snapshot.userRole == UserRole.ADMIN
        if (!authorizedTeacher) return
        viewModelScope.launch {
            runCatching { repository.rejectAiQuestionGradeSuggestion(responseId) }
                .onSuccess { _uiState.update { it.copy(alert = AlertMessage("تم رفض اقتراح AI", "يمكنك الآن تصحيح الإجابة يدوياً.")) } }
                .onFailure { error -> _uiState.update { it.copy(alert = AlertMessage("تعذر رفض الاقتراح", error.message ?: "تعذر تحديث الإجابة.")) } }
        }
    }

    fun requestAiQuestionGrade(responseId: String) {
        val snapshot = _uiState.value
        val authorizedTeacher = if (snapshot.isCloudAuthenticated) {
            snapshot.authenticatedUserRole == UserRole.ADMIN
        } else snapshot.userRole == UserRole.ADMIN
        if (!authorizedTeacher) {
            _uiState.update { it.copy(alert = AlertMessage("صلاحية غير كافية", "التصحيح بمساعدة AI متاح للمدير أو المعلم فقط.")) }
            return
        }
        val profile = snapshot.providers
            .filter { it.provider == snapshot.selectedProvider && it.enabled }
            .sortedWith(compareBy<com.example.model.ProviderConfig> { it.priority }.thenBy { it.createdAt })
            .firstOrNull()
        val selectedModelIsValid = snapshot.aiModelCatalog.any {
            it.modelId == snapshot.selectedGenerationModelId &&
                it.provider == snapshot.selectedProvider && it.isEnabled &&
                it.supportsGenerateContent && it.lifecycleStatus != AiModelDefinition.STATUS_DEPRECATED
        }
        val modelId = if (selectedModelIsValid) snapshot.selectedGenerationModelId else {
            snapshot.aiModelCatalog.firstOrNull {
                it.provider == snapshot.selectedProvider && it.isEnabled && it.isDefault &&
                    it.supportsGenerateContent && it.lifecycleStatus != AiModelDefinition.STATUS_DEPRECATED
            }?.modelId.orEmpty()
        }
        if (profile == null || modelId.isBlank()) {
            _uiState.update { it.copy(alert = AlertMessage("إعدادات AI غير مكتملة", "فعّل مفتاح API واختر نموذجاً متاحاً من إعدادات المدير.")) }
            return
        }
        viewModelScope.launch {
            runCatching {
                repository.requestAiQuestionGrade(
                    responseId = responseId,
                    providers = snapshot.providers,
                    selectedProvider = snapshot.selectedProvider,
                    modelId = modelId,
                    profileId = profile.id,
                    knownPersonNames = knownPersonNamesForPrivacy(snapshot)
                )
            }.onSuccess { suggestion ->
                _uiState.update {
                    it.copy(alert = AlertMessage(
                        "اقتراح تصحيح جاهز",
                        if (suggestion.shouldAbstain) {
                            "اقتراح AI منخفض الثقة أو يحتاج مراجعة بشرية. لا تعتمد الدرجة المقترحة مباشرة؛ صحح الإجابة يدوياً."
                        } else {
                            "اقترح AI درجة ${suggestion.suggestedPoints}/${suggestion.maxPoints} (الثقة ${(suggestion.confidence * 100).toInt()}%). راجع المعايير واعتمد أو عدّل يدوياً."
                        }
                    ))
                }
            }.onFailure { error ->
                val title = if (error is QuestionGradingOutputException) "استجابة AI غير صالحة" else "تعذر اقتراح التصحيح"
                val message = if (error is QuestionGradingOutputException) {
                    "لم تتوافق نتيجة التصحيح مع معايير التقييم؛ لم تُحفظ كاقتراح. يمكنك إعادة الطلب أو التصحيح يدوياً."
                } else error.message ?: "حدث خطأ أثناء طلب AI."
                _uiState.update { it.copy(alert = AlertMessage(title, message)) }
            }
        }
    }

    fun prepareExportAssessmentMarkdown(assessment: AssessmentRecord) {
        _uiState.update { it.copy(pendingExportAssessment = assessment) }
    }

    fun exportPendingAssessmentMarkdown(uri: Uri) {
        val assessment = _uiState.value.pendingExportAssessment ?: return
        val questionsById = workspaceQuestions.value.associateBy { it.id }
        val assessmentQuestions = assessment.questionIds.mapNotNull { questionsById[it] }
        val markdown = QuestionBankEngine.exportAssessmentMarkdown(assessment, assessmentQuestions)
        viewModelScope.launch {
            try {
                val out = repository.openOutputStreamForUri(uri)
                    ?: throw IllegalStateException("تعذر فتح ملف التصدير")
                out.writer(Charsets.UTF_8).use { it.write(markdown) }
                _uiState.update {
                    it.copy(
                        pendingExportAssessment = null,
                        alert = AlertMessage("تم تصدير Markdown", "تم حفظ ملف «${assessment.title}» بصيغة Markdown بنجاح.")
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        pendingExportAssessment = null,
                        alert = AlertMessage("تعذر التصدير", e.message ?: "حدث خطأ أثناء الحفظ")
                    )
                }
            }
        }
    }

    fun exportLearningProgressReport(uri: Uri) {
        val snapshot = _uiState.value
        val learner = snapshot.activeLearner
        val report = learningProgressReport.value
        val summary = dashboardSummary.value
        val markdown = buildString {
            appendLine("# تقرير متابعة التعلّم")
            appendLine()
            appendLine("- المتعلّم: ${learner.displayName}")
            appendLine("- المكتبة: ${snapshot.workspace?.title.orEmpty()}")
            appendLine("- تاريخ التقرير: ${java.time.LocalDate.now()}")
            appendLine()
            appendLine("## ملخص الأداء")
            appendLine("- الدروس المكتملة: ${summary.completedLessons} من ${summary.totalLessons}")
            appendLine("- المحاولات المسجلة: ${report.questionAttemptsCount}")
            appendLine("- المفاهيم التي جرى قياسها: ${report.conceptsObserved}")
            appendLine("- دقة المحاولة الأولى: ${report.firstTryAccuracyPercent?.let { "$it%" } ?: "بيانات غير كافية"}")
            appendLine("- دقة أحدث المحاولات: ${report.latestAccuracyPercent?.let { "$it%" } ?: "بيانات غير كافية"}")
            appendLine("- المفاهيم ذات الإتقان المستقر: ${report.stableConceptsCount} من ${report.eligibleConceptsCount}")
            appendLine("- نسبة الإتقان المستقر: ${report.stableConceptsPercent?.let { "$it%" } ?: "لم تتوفر عينة كافية"}")
            appendLine("- الاسترجاع بعد أسبوع أو أكثر: ${report.delayedRecallPercent?.let { "$it%" } ?: "لم تتوفر عينة كافية"}")
            appendLine("- فارق الاسترجاع المؤجل: ${report.estimatedRecallDropPercent?.let { "$it%" } ?: "غير قابل للحساب حالياً"}")
            appendLine()
            appendLine("## أثر جلسات التقوية")
            appendLine(
                report.reinforcementImpactPercent?.let {
                    "- التغير في الأداء اللاحق على الأسئلة نفسها: ${if (it >= 0) "+" else ""}$it% عبر ${report.reinforcementImpactConceptCount} مفهوماً."
                } ?: "- لا توجد قياسات قبل جلسة التقوية وبعدها على عدد كافٍ من الأسئلة نفسها."
            )
            appendLine("هذا مؤشر ارتباطي بعد التدريب، وليس دليلاً سببياً على أثر الشرح وحده.")
            appendLine()
            appendLine("## الأخطاء المتكررة")
            appendLine("- المفاهيم ذات الأخطاء المتكررة: ${report.conceptsWithRecurringErrorsCount}")
            if (report.recurringConceptTags.isNotEmpty()) {
                appendLine("- المفاهيم: ${report.recurringConceptTags.joinToString("، ")}")
            }
            report.recurringMistakes.forEach { mistake ->
                appendLine("- ${mistake.conceptTag}: تكررت الإجابة «${mistake.selectedAnswer}» ${mistake.occurrences} مرات.")
                if (mistake.questionPrompt.isNotBlank()) appendLine("  - السؤال: ${mistake.questionPrompt}")
                if (mistake.expectedAnswer.isNotBlank()) appendLine("  - الإجابة المعتمدة: ${mistake.expectedAnswer}")
            }
            appendLine()
            appendLine("## نتائج التقييم الأسبوعية")
            if (report.weeklyAssessments.isEmpty()) appendLine("- لا توجد اختبارات مسجلة خلال الأسابيع الثمانية الأخيرة.")
            report.weeklyAssessments.forEach { week ->
                appendLine("- أسبوع ${week.label}: متوسط ${week.averageScorePercent}%، ${week.attemptsCount} اختبار، ${week.passedCount} اجتياز.")
            }
            appendLine()
            appendLine("## حدود التقرير")
            appendLine("- نسبة الاسترجاع المؤجل تُحسب فقط عند إعادة قياس السؤال نفسه بعد سبعة أيام على الأقل، وبعينة لا تقل عن ثلاثة أسئلة.")
            appendLine("- الإتقان المستقر يتطلب ثلاثة أسئلة على الأقل وقياساً في يومين مختلفين.")
            appendLine("- بيانات جلسات التقوية تقيس التحسن اللاحق في الأسئلة المشتركة، ولا تثبت بمفردها أن الشرح المولد هو سبب التحسن.")
            appendLine("- غياب البيانات لا يعني أن مستوى الطالب صفر؛ بل يعني أن القياس لم يكتمل.")
        }
        viewModelScope.launch {
            try {
                val out = repository.openOutputStreamForUri(uri)
                    ?: throw IllegalStateException("تعذر فتح ملف التقرير")
                out.writer(Charsets.UTF_8).use { it.write(markdown) }
                _uiState.update {
                    it.copy(alert = AlertMessage("تم إنشاء التقرير", "تم تصدير تقرير متابعة التعلّم للمتعلّم «${learner.displayName}»."))
                }
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(alert = AlertMessage("تعذر تصدير التقرير", error.message ?: "حدث خطأ أثناء حفظ التقرير"))
                }
            }
        }
    }

    fun exportLegacyWorkspaceZip(uri: Uri) {
        val workspace = _uiState.value.workspace ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                val out = repository.openOutputStreamForUri(uri)
                    ?: throw IllegalStateException("تعذر فتح ملف الحفظ المختار")
                val snapshot = _uiState.value
                val receipt = out.use { stream ->
                    repository.exportLegacyWorkspaceZip(
                        stream,
                        workspace,
                        learnerProfiles = snapshot.availableLearners,
                        activeLearnerId = snapshot.activeLearner.userId
                    )
                }
                _uiState.update {
                    it.copy(
                        alert = AlertMessage(
                            "تم تصدير الحزمة",
                            "تم إنشاء ملف ZIP بصيغة التوافق القديمة ويحتوي على ${receipt.entriesCount} ملف (${receipt.draftsCount} مسودة، ${receipt.questionsCount} سؤال) مع التحقق SHA-256."
                        )
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(alert = AlertMessage("تعذر التصدير", e.message ?: "حدث خطأ أثناء إنشاء ملف ZIP"))
                }
            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    fun exportFullBackupJson(uri: Uri) {
        val workspace = _uiState.value.workspace ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                val out = repository.openOutputStreamForUri(uri)
                    ?: throw IllegalStateException("تعذر فتح ملف النسخة الاحتياطية")
                val snapshot = _uiState.value
                val itemsCount = out.use { stream ->
                    repository.exportFullBackupJson(
                        stream,
                        workspace,
                        learnerProfiles = snapshot.availableLearners,
                        activeLearnerId = snapshot.activeLearner.userId
                    )
                }
                _uiState.update {
                    it.copy(
                        alert = AlertMessage(
                            "تم تصدير النسخة الاحتياطية",
                            "تم حفظ $itemsCount عنصر (المسودات، الأسئلة، التقييمات، الملاحظات) في ملف نسخة احتياطية محلي آمن دون مفاتيح API."
                        )
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(alert = AlertMessage("تعذر النسخ الاحتياطي", e.message ?: "حدث خطأ أثناء التصدير"))
                }
            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    fun restoreFullBackupJson(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                val raw = repository.readUtf8FromUri(uri)
                    ?: throw IllegalStateException("تعذر قراءة ملف النسخة الاحتياطية")
                val summaryMsg = repository.importFullBackupJson(
                    rawJson = raw,
                    targetWorkspaceId = _uiState.value.workspace?.workspaceId.orEmpty()
                )
                loadLearnerProfiles()
                _uiState.update {
                    it.copy(alert = AlertMessage("تمت الاستعادة", summaryMsg))
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(alert = AlertMessage("فشلت الاستعادة", e.message ?: "ملف النسخة الاحتياطية غير صالح"))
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
                    val activeGradeName = com.example.domain.curriculum.CurriculumDisplayFormatter.gradeDisplayName(
                        primary.gradeKey,
                        _uiState.value.curriculumGrades,
                        primary.title
                    )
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
                                "نشط الآن: $activeGradeName • ${primary.books.size} كتاب • ${primary.lessons.size} درس$warningNote"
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

    fun clearBulkGenerationSummary() {
        _uiState.update { it.copy(bulkGenerationSummary = "") }
    }

    fun generateContent(forceReextractLessonText: Boolean = false) {
        pendingForceReextractLessonText = forceReextractLessonText
        val snapshot = _uiState.value
        when (snapshot.studioGenerationMode) {
            StudioGenerationMode.SINGLE_LESSON -> {
                val lesson = snapshot.selectedLesson
                if (lesson == null) {
                    _uiState.update { it.copy(alert = AlertMessage("حدد الدرس", "اختر درساً من المكتبة أولاً.")) }
                    return
                }
                val selectedBook = snapshot.workspace?.books?.firstOrNull { it.bookKey == lesson.bookKey }
                val lessonSourceRange = LessonSourcePageRangeResolver.resolve(selectedBook?.schemaVersion, lesson)
                val hasLessonPageSource = (snapshot.attachPdfPages || forceReextractLessonText) && lessonSourceRange != null
                val hasStoredLessonText = currentLessonText.value?.content?.isNotBlank() == true
                if (snapshot.studioGenerationOperation != StudioGenerationOperation.GENERATE && snapshot.generatedResult.isBlank()) {
                    _uiState.update {
                        it.copy(alert = AlertMessage("لا يوجد محتوى سابق", "حمّل مسودة أو ولّد محتوى أولاً قبل التحديث أو المراجعة."))
                    }
                    return
                }
                if (!hasStoredLessonText && snapshot.sourceText.trim().isEmpty() && !hasLessonPageSource) {
                    _uiState.update {
                        it.copy(alert = AlertMessage("أدخل نص المصدر", "لا يوجد نص محفوظ للدرس في قاعدة البيانات. استخرج نص الدرس من صور صفحاته أولاً أو اكتب نص المصدر يدوياً."))
                    }
                    return
                }
            }
            StudioGenerationMode.SINGLE_LESSON_FULL_CONTENT -> {
                if (snapshot.workspace == null) {
                    _uiState.update { it.copy(alert = AlertMessage("لا توجد مساحة عمل", "اربط الكتاب أو المادة أولاً.")) }
                    return
                }
                if (snapshot.selectedLesson == null) {
                    _uiState.update { it.copy(alert = AlertMessage("حدد الدرس", "اختر درساً من المكتبة أولاً.")) }
                    return
                }
            }
            StudioGenerationMode.BULK_QUESTIONS,
            StudioGenerationMode.BULK_FULL_CONTENT -> {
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
        if (snapshot.studioGenerationMode == StudioGenerationMode.SINGLE_LESSON &&
            snapshot.task == TaskType.REMEDIATION &&
            snapshot.studioGenerationOperation != StudioGenerationOperation.REVIEW
        ) {
            val targetLesson = snapshot.selectedLesson
            val evidence = if (targetLesson != null) {
                RemediationEvidenceBuilder.build(
                    lesson = targetLesson,
                    lessonQuestions = workspaceQuestions.value,
                    conceptSummaries = conceptMasterySummaries.value,
                    learningReport = learningProgressReport.value,
                    assessments = workspaceAssessments.value,
                    assessmentAttempts = workspaceAttempts.value,
                    questionResponses = learnerQuestionResponses.value,
                    knownPersonNames = knownPersonNamesForPrivacy(snapshot)
                )
            } else RemediationEvidenceSummary()
            if (!evidence.hasEvidence) {
                _uiState.update {
                    it.copy(alert = AlertMessage(
                        "يتطلب نتائج تقييم المتعلّم",
                        "درس التقوية يُبنى حصرياً على نتائج تقييم وأخطاء المتعلّم (${snapshot.activeLearner.displayName}) في هذا الدرس، ولا يُولَّد بدون تقييم مسبق. أتمّ اختبار الدرس أو التقييم أولاً أو اختر متعلّماً لديه نتائج تقييم."
                    ))
                }
                return
            }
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
        pendingForceReextractLessonText = false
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
        val forceReextract = pendingForceReextractLessonText
        pendingForceReextractLessonText = false
        startGeneration(snapshot, modelId, forceReextractLessonText = forceReextract)
    }

    private fun startGeneration(
        snapshot: MainUiState,
        selectedModelId: String,
        forceReextractLessonText: Boolean = false
    ) {
        when (snapshot.studioGenerationMode) {
            StudioGenerationMode.SINGLE_LESSON -> Unit
            StudioGenerationMode.SINGLE_LESSON_FULL_CONTENT -> {
                val workspace = snapshot.workspace ?: return
                val lesson = snapshot.selectedLesson ?: run {
                    _uiState.update { it.copy(alert = AlertMessage("حدد الدرس", "اختر درساً من المكتبة أولاً.")) }
                    return
                }
                startMultiStageGeneration(
                    snapshot = snapshot,
                    selectedModelId = selectedModelId,
                    workspace = workspace,
                    lessons = listOf(lesson),
                    isSingleLessonPipeline = true
                )
                return
            }
            StudioGenerationMode.BULK_QUESTIONS,
            StudioGenerationMode.BULK_FULL_CONTENT -> {
                startBulkGeneration(snapshot, selectedModelId)
                return
            }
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
        val learnerEvidence = if (effectiveTask == TaskType.LEARNER_REPORT) {
            RemediationEvidenceBuilder.buildLearnerReportEvidence(
                learningReport = learningProgressReport.value,
                assessments = workspaceAssessments.value,
                assessmentAttempts = workspaceAttempts.value,
                questionResponses = learnerQuestionResponses.value,
                knownPersonNames = knownPersonNamesForPrivacy(snapshot)
            )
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
        val questionReviewContext = if (
            operation == StudioGenerationOperation.REVIEW && snapshot.task == TaskType.QUESTIONS
        ) QuestionReviewContextBuilder.build(workspaceQuestions.value, lesson) else ""
        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, activeDraftId = "", generatedResult = "", generatedDisplayResult = "", generationProgressPercent = 2, generationStage = "بدء تجهيز الطلب") }
            try {
                // Match bulk authoring: resolve the latest lesson-scoped objective and concept
                // drafts from Room before building downstream single-lesson requests.
                val workspace = snapshot.workspace
                val lessonDrafts = if (workspace != null) {
                    repository.getWorkspaceDraftsSnapshot(workspace.workspaceId, workspace.rootPath)
                        .filter {
                            it.bookKey == lesson.bookKey &&
                                it.unitKey == lesson.unitKey &&
                                it.lessonKey == lesson.lessonKey
                        }
                } else emptyList()
                val latestByTask = lessonDrafts.groupBy { it.task }.mapValues { (_, drafts) ->
                    drafts.maxByOrNull { it.version }
                }
                val reviewedDraft = if (operation == StudioGenerationOperation.REVIEW) {
                    lessonDrafts.firstOrNull {
                        it.id == snapshot.activeDraftId &&
                            it.task == snapshot.task &&
                            it.content == snapshot.generatedResult
                    } ?: latestByTask[snapshot.task]?.takeIf { it.content == snapshot.generatedResult }
                } else null
                val approvedRoomObjectives = repository.getLessonObjectivesSnapshot(
                    workspaceId = snapshot.workspace?.workspaceId.orEmpty(),
                    lesson = lesson,
                    approvedOnly = true
                )
                val objectiveContext = LearningMapContextBuilder.formatApprovedObjectives(approvedRoomObjectives)
                    .ifBlank { latestByTask[TaskType.OBJECTIVES]?.content.orEmpty() }
                val conceptContext = latestByTask[TaskType.CONCEPTS]?.content.orEmpty()
                val contextTask = if (operation == StudioGenerationOperation.REVIEW) snapshot.task else effectiveTask
                val approvedLessonConcepts = if (contextTask == TaskType.QUESTIONS) {
                    repository.getLessonConceptsSnapshot(
                        workspaceId = snapshot.workspace?.workspaceId.orEmpty(),
                        lesson = lesson,
                        approvedOnly = true
                    )
                } else emptyList()
                val draftLessonConcepts = if (
                    contextTask == TaskType.QUESTIONS &&
                    approvedLessonConcepts.isEmpty() &&
                    snapshot.allowExperimentalDraftConceptsForQuestions
                ) {
                    val dbDraftConcepts = repository.getLessonConceptsSnapshot(
                        workspaceId = snapshot.workspace?.workspaceId.orEmpty(),
                        lesson = lesson,
                        approvedOnly = false
                    ).filter { it.reviewStatus != "APPROVED" }
                    (dbDraftConcepts + ConceptQuestionGroundingEngine.extractDraftConceptOptions(conceptContext))
                        .distinctBy { it.conceptKey.ifBlank { it.title } }
                } else emptyList()
                val approvedConceptsContext = if (contextTask == TaskType.QUESTIONS) {
                    ConceptQuestionGroundingEngine.buildGroundingContext(
                        approvedConcepts = approvedLessonConcepts,
                        draftConcepts = draftLessonConcepts,
                        allowExperimentalDrafts = snapshot.allowExperimentalDraftConceptsForQuestions
                    )
                } else ""
                val learningMapContext = LearningMapContextBuilder.build(
                    task = contextTask,
                    objectiveContext = objectiveContext,
                    conceptContext = conceptContext,
                    approvedConceptsContext = approvedConceptsContext
                )
                val adaptiveLessonContext = buildAnonymizedAdaptiveLessonContext(lesson, contextTask)
                val storedLessonRecord = repository.getReassembledLessonTextSnapshot(
                    workspaceId = snapshot.workspace?.workspaceId.orEmpty(),
                    lesson = lesson
                )
                val selectedBookSchema = snapshot.workspace?.books
                    ?.firstOrNull { it.bookKey == lesson.bookKey }
                    ?.schemaVersion
                val hasWorkspaceRange = LessonSourcePageRangeResolver.resolve(selectedBookSchema, lesson) != null
                val storedMissingPages = storedLessonRecord?.missingPagesJson
                    ?.let { raw -> runCatching { kotlinx.serialization.json.Json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList()) }
                    .orEmpty()
                val sourceDecision = com.example.domain.content.LessonTextExtractionParser.resolveGenerationSource(
                    isLessonTextExtractionTask = effectiveTask == TaskType.LESSON_TEXT,
                    forceReextractFromImages = forceReextractLessonText,
                    storedLessonText = storedLessonRecord?.content.orEmpty(),
                    storedExtractionStatus = storedLessonRecord?.extractionStatusEnum(),
                    storedMissingPages = storedMissingPages,
                    userSuppliedSourceText = snapshot.sourceText,
                    userWantsMediaAttachment = snapshot.attachPdfPages,
                    hasWorkspacePageRange = hasWorkspaceRange,
                    mediaModeIsPdf = snapshot.lessonSourceAttachmentMode.equals("workspace_pdf", ignoreCase = true)
                )
                _uiState.update {
                    it.copy(activeGenerationSourceLabel = sourceDecision.kind.labelAr)
                }
                val requestExtra = buildString {
                    listOf(LessonAuthoringOrchestrator.masterContext(contextTask), effectiveExtra, learnerEvidence, interactiveLessonQuestionContext, learningMapContext, adaptiveLessonContext, questionReviewContext)
                        .filter { it.isNotBlank() }
                        .forEach { append(it).append("\n\n") }
                }.trim()
                val out = repository.generateContent(
                    workspaceId = snapshot.workspace?.workspaceId.orEmpty(),
                    lesson = lesson,
                    task = effectiveTask,
                    source = sourceDecision.effectiveSourceText,
                    extra = requestExtra,
                    providers = snapshot.providers,
                    selectedProvider = snapshot.selectedProvider,
                    selectedModelId = selectedModelId,
                    selectedProfileId = selectedApiKey.id,
                    questionCount = snapshot.questionCount,
                    questionTypeIds = snapshot.selectedQuestionTypeIds,
                    questionLanguage = snapshot.questionLanguage,
                    attachPdfPages = sourceDecision.shouldAttachWorkspaceMedia,
                    sourceAttachmentModeOverride = snapshot.lessonSourceAttachmentMode,
                    questionStyleHint = snapshot.questionStyle.takeIf { effectiveTask == TaskType.QUESTIONS && it != "متنوعة" }.orEmpty(),
                    difficultyHint = if (effectiveTask == TaskType.QUESTIONS) snapshot.questionDifficulty.id else "",
                    template = promptTemplates.value.firstOrNull { it.task == effectiveTask && it.id == snapshot.activePromptTemplateId }
                        ?: promptTemplates.value.firstOrNull { it.task == effectiveTask },
                    catalogModels = snapshot.aiModelCatalog,
                    knownPersonNames = knownPersonNamesForPrivacy(snapshot),
                    onProgress = { percent, stage ->
                        _uiState.update { it.copy(generationProgressPercent = percent, generationStage = stage) }
                    }
                )
                val outputText = if (effectiveTask == TaskType.CONTENT_REVIEW) {
                    ContentReviewReportLinker.attachTarget(
                        reportJson = out.text,
                        reviewedTask = snapshot.task,
                        reviewedDraftId = reviewedDraft?.id,
                        reviewedDraftVersion = reviewedDraft?.version,
                        reviewedContent = snapshot.generatedResult
                    )
                } else out.text
                val outputGeneration = if (effectiveTask == TaskType.CONTENT_REVIEW) {
                    out.copy(contentHash = ContentReviewReportLinker.contentSha256(outputText))
                } else out
                val wsId = snapshot.workspace?.workspaceId.orEmpty()
                val sourceQuestionsParsed = if (effectiveTask == TaskType.SOURCE_QUESTIONS) {
                    runCatching { QuestionBankEngine.parseSourceQuestions(out.text, wsId, lesson) }.getOrNull()
                } else null
                val interactiveLessonParsed = if (effectiveTask == TaskType.INTERACTIVE_LESSON) {
                    InteractiveLessonParser.parseStrictJson(out.text, allowedBookQuestionIds)
                } else null
                val questionCoverageReport = if (effectiveTask == TaskType.QUESTIONS) {
                    ConceptQuestionGroundingEngine.analyzeRawDraft(
                        rawDraftText = outputText,
                        workspaceId = wsId,
                        lesson = lesson,
                        approvedConcepts = approvedLessonConcepts,
                        usedExperimentalDraftConcepts = snapshot.allowExperimentalDraftConceptsForQuestions && approvedLessonConcepts.isEmpty()
                    )
                } else null
                // Surface the provider response immediately. Draft persistence and later
                // task/database validation must not hide content that the provider returned.
                _uiState.update {
                    it.copy(
                        task = effectiveTask,
                        generatedResult = outputText,
                        generatedDisplayResult = formatDraftDisplayResult(
                            task = effectiveTask,
                            rawText = outputText,
                            workspaceId = wsId,
                            lesson = lesson
                        ),
                        generatedQuestionExpectedCount = if (effectiveTask == TaskType.QUESTIONS) snapshot.questionCount else null,
                        generatedQuestionExpectedTypeIds = if (effectiveTask == TaskType.QUESTIONS) snapshot.selectedQuestionTypeIds else emptyList(),
                        generatedQuestionExpectedDifficultyId = if (effectiveTask == TaskType.QUESTIONS) snapshot.questionDifficulty.id else "",
                        questionConceptCoverage = questionCoverageReport,
                        activeDraftProvider = out.providerLabel,
                        activeDraftModel = out.model,
                        activeDraftTemplateId = out.templateId,
                        activeDraftTemplateVersion = out.templateVersion,
                        activeDraftResponseSchemaHash = out.responseSchemaHash,
                        activeDraftPromptUsed = out.promptUsed,
                        activeDraftResponseSchemaJson = out.responseSchemaJson,
                        activeDraftRequestFingerprint = out.requestFingerprint,
                        activeDraftContentHash = outputGeneration.contentHash,
                        activeDraftSourcePdfHash = out.sourcePdfHash,
                        generationProgressPercent = 94,
                        generationStage = "تم استلام المحتوى؛ جارٍ حفظ المسودة والتحقق"
                    )
                }
                val remediationTargetLearnerId = if (effectiveTask == TaskType.REMEDIATION) {
                    snapshot.activeLearner.userId
                } else ""
                val expectedLatestForTask = if (effectiveTask == TaskType.REMEDIATION) {
                    lessonDrafts.filter {
                        it.task == effectiveTask && it.targetLearnerId == remediationTargetLearnerId
                    }.maxOfOrNull { it.version } ?: 0
                } else {
                    latestByTask[effectiveTask]?.version ?: 0
                }
                val draftSaveResult = runCatching {
                    repository.persistDraft(
                        workspaceId = wsId,
                        lesson = lesson,
                        task = effectiveTask,
                        providerLabel = out.providerLabel,
                        model = out.model,
                        text = outputText,
                        title = if (operation == StudioGenerationOperation.REVIEW) "مراجعة " + snapshot.task.labelAr else lesson.title,
                        sourceText = snapshot.sourceText,
                        status = DraftStatus.DRAFT,
                        generation = outputGeneration,
                        expectedLatestVersion = expectedLatestForTask,
                        targetLearnerId = remediationTargetLearnerId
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
                val lessonTextParsed = if (effectiveTask == TaskType.LESSON_TEXT) {
                    com.example.domain.content.LessonTextExtractionParser.parseStructured(out.text)
                } else null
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
                    effectiveTask == TaskType.LESSON_TEXT && lessonTextParsed?.isApprovedReady == true ->
                        if (lessonTextParsed.extractionStatus == com.example.model.LessonTextExtractionStatus.PARTIAL) {
                            "تم استخراج نص الدرس جزئياً كمسودة (توجد صفحات غير مقروءة/مفقودة). راجعه قبل الاعتماد والحفظ في قاعدة البيانات."
                        } else {
                            "تم استخراج نص الدرس كمسودة منظمة (${lessonTextParsed.sections.size} أقسام). راجعه واعتمده لحفظه في قاعدة البيانات والعمل دون مساحة العمل."
                        }
                    effectiveTask == TaskType.LESSON_TEXT ->
                        "تم حفظ استجابة استخراج النص كمسودة، لكن بنيتها لا تطابق مخطط JSON المطلوب ولن تُعتمد قبل تصحيحها."
                    effectiveTask == TaskType.EDUCATIONAL_ACTIVITIES && interactiveParsed != null ->
                        "تم حفظ ${interactiveParsed.steps.size} عناصر تعليمية كمسودة قابلة للمعاينة؛ لن تُنشر للطالب قبل الاعتماد."
                    effectiveTask == TaskType.EDUCATIONAL_ACTIVITIES ->
                        "تم حفظ الأنشطة كمسودة، لكن بنيتها لا تجتاز التحقق الصارم بعد."
                    else ->
                        "تم استلام الاستجابة عبر ${out.providerLabel} (${out.model}) وحفظها كمسودة (المصدر: ${sourceDecision.kind.labelAr})."
                }
                val lessonTextValidationIssues = lessonTextParsed?.let { parsed ->
                    parsed.validationErrors + parsed.warnings
                }.orEmpty()
                val sourceQuestionValidationIssue = if (effectiveTask == TaskType.SOURCE_QUESTIONS && (sourceQuestionsParsed == null || sourceQuestionsParsed.isEmpty()))
                    "استخراج أسئلة الكتاب لا يطابق المخطط الحرفي أو لا يحتوي أسئلة قابلة للاستيراد." else null
                val activityValidationIssue = if (effectiveTask == TaskType.EDUCATIONAL_ACTIVITIES && interactiveParsed == null)
                    "بنية الأنشطة التعليمية لا تطابق مخطط الحزمة؛ لن يمكن نشرها." else null
                val interactiveLessonValidationIssue = if (
                    effectiveTask == TaskType.INTERACTIVE_LESSON && interactiveLessonParsed == null
                ) "بنية الدرس التفاعلي أو مراجع أسئلة الكتاب غير صالحة؛ لن يمكن اعتماد هذه المسودة." else null
                val reviewIssues = (out.validationIssues + sourceDecision.warnings + lessonTextValidationIssues + listOfNotNull(cloudSyncError, sourceQuestionValidationIssue, activityValidationIssue, interactiveLessonValidationIssue))
                    .filter { it.isNotBlank() }
                    .distinct()
                val resultMessage = if (reviewIssues.isEmpty()) {
                    resultSummary
                } else {
                    resultSummary + "\n\nملاحظات تحقق وتنبيهات:\n" +
                        reviewIssues.joinToString("\n") { "• $it" }
                }
                _uiState.update {
                    it.copy(
                        generatedResult = outputText,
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
        startMultiStageGeneration(
            snapshot = snapshot,
            selectedModelId = selectedModelId,
            workspace = workspace,
            lessons = lessons,
            isSingleLessonPipeline = false
        )
    }

    private fun startMultiStageGeneration(
        snapshot: MainUiState,
        selectedModelId: String,
        workspace: ImportedWorkspace,
        lessons: List<LessonRef>,
        isSingleLessonPipeline: Boolean
    ) {
        val apiKey = snapshot.providers
            .filter { it.provider == snapshot.selectedProvider && it.enabled && it.apiKey.isNotBlank() }
            .minWithOrNull(compareBy<ProviderConfig> { it.priority }.thenBy { it.createdAt })
        if (lessons.isEmpty() || apiKey == null) {
            _uiState.update { it.copy(alert = AlertMessage("تعذر بدء التوليد", "تحقق من اختيار المادة/الدرس ومفتاح API المفعّل.")) }
            return
        }

        val plannedTasks = when (snapshot.studioGenerationMode) {
            StudioGenerationMode.BULK_QUESTIONS -> listOf(TaskType.QUESTIONS)
            StudioGenerationMode.SINGLE_LESSON_FULL_CONTENT,
            StudioGenerationMode.BULK_FULL_CONTENT -> LessonAuthoringOrchestrator.fullLessonPlan()
            StudioGenerationMode.SINGLE_LESSON -> emptyList()
        }.filterNot { it == TaskType.REMEDIATION }
        val operation = snapshot.studioGenerationOperation
        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    bulkGenerationSummary = "",
                    generationProgressPercent = 0,
                    generationStage = if (isSingleLessonPipeline) {
                        "تهيئة خط إنتاج الدرس (14 مرحلة): ${lessons.first().title}"
                    } else {
                        "تهيئة دفعة " + lessons.size + " درساً"
                    }
                )
            }
            var savedCount = 0
            var skippedCount = 0
            val failures = mutableListOf<String>()
            val validationWarnings = mutableListOf<String>()
            var lastVisibleResult = ""
            var lastVisibleTask: TaskType? = null
            var lastQuestionCoverage: QuestionConceptCoverageReport? = null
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
                    if (source.isBlank() && isSingleLessonPipeline && lesson == snapshot.selectedLesson) {
                        source = snapshot.sourceText.trim()
                    }
                    val sourceWasStored = source.isNotBlank()
                    var conceptContext = latestByTask[TaskType.CONCEPTS]?.content.orEmpty()
                    val approvedRoomObjectives = repository.getLessonObjectivesSnapshot(
                        workspaceId = workspace.workspaceId,
                        lesson = lesson,
                        approvedOnly = true
                    )
                    var objectiveContext = LearningMapContextBuilder.formatApprovedObjectives(approvedRoomObjectives)
                        .ifBlank { latestByTask[TaskType.OBJECTIVES]?.content.orEmpty() }
                    val approvedLessonConcepts = repository.getLessonConceptsSnapshot(
                        workspaceId = workspace.workspaceId,
                        lesson = lesson,
                        approvedOnly = true
                    )
                    val dbDraftConcepts = repository.getLessonConceptsSnapshot(
                        workspaceId = workspace.workspaceId,
                        lesson = lesson,
                        approvedOnly = false
                    ).filter { it.reviewStatus != "APPROVED" }
                    val lessonTaskPlan = if (snapshot.studioGenerationMode == StudioGenerationMode.BULK_QUESTIONS) {
                        LessonAuthoringOrchestrator.questionBankPlan(
                            hasStoredLessonText = source.isNotBlank(),
                            hasObjectiveDraft = latestByTask[TaskType.OBJECTIVES] != null
                        )
                    } else plannedTasks

                    val bookSchemaVersion = workspace.books
                        .firstOrNull { it.bookKey == lesson.bookKey }
                        ?.schemaVersion
                    val lessonPageRange = LessonSourcePageRangeResolver.resolve(bookSchemaVersion, lesson)
                    if (source.isBlank() && lessonPageRange == null) {
                        failures += lesson.title + ": لا يوجد نص محفوظ أو ملف PDF يمكن استخراج النص منه."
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
                        val draftConceptsForQuestionTask = if (
                            originalTask == TaskType.QUESTIONS &&
                            approvedLessonConcepts.isEmpty() &&
                            (snapshot.allowExperimentalDraftConceptsForQuestions || isSingleLessonPipeline)
                        ) {
                            (dbDraftConcepts + ConceptQuestionGroundingEngine.extractDraftConceptOptions(conceptContext))
                                .distinctBy { it.conceptKey.ifBlank { it.title } }
                        } else emptyList()
                        val approvedConceptsContext = if (originalTask == TaskType.QUESTIONS) {
                            ConceptQuestionGroundingEngine.buildGroundingContext(
                                approvedConcepts = approvedLessonConcepts,
                                draftConcepts = draftConceptsForQuestionTask,
                                allowExperimentalDrafts = snapshot.allowExperimentalDraftConceptsForQuestions || isSingleLessonPipeline
                            )
                        } else ""
                        val extra = buildString {
                            append(BookIndexPromptRegistry.blueprintFor(effectiveTask).quickInstructions)
                            append("\n\n")
                            append(LessonAuthoringOrchestrator.masterContext(originalTask))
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
                            val learningMapContext = LearningMapContextBuilder.build(
                                task = originalTask,
                                objectiveContext = objectiveContext,
                                conceptContext = conceptContext,
                                approvedConceptsContext = approvedConceptsContext
                            )
                            if (learningMapContext.isNotBlank()) {
                                append("\n")
                                append(learningMapContext)
                            }
                            val adaptiveLessonContext = buildAnonymizedAdaptiveLessonContext(lesson, originalTask)
                            if (adaptiveLessonContext.isNotBlank()) {
                                append("\n")
                                append(adaptiveLessonContext)
                            }
                            if (operation == StudioGenerationOperation.REVIEW && originalTask == TaskType.QUESTIONS) {
                                val questionReviewContext = QuestionReviewContextBuilder.build(workspaceQuestions.value, lesson)
                                if (questionReviewContext.isNotBlank()) {
                                    append("\n\n")
                                    append(questionReviewContext)
                                }
                            }
                        }
                        val requestAttachPdf = sourceForRequest.isBlank() && lessonPageRange != null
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
                                attachPdfPages = requestAttachPdf,
                                sourceAttachmentModeOverride = snapshot.lessonSourceAttachmentMode,
                                questionTypeIds = snapshot.selectedQuestionTypeIds,
                                questionLanguage = snapshot.questionLanguage,
                                questionStyleHint = snapshot.questionStyle,
                                difficultyHint = snapshot.questionDifficulty.id,
                                template = promptTemplates.value.firstOrNull { it.task == effectiveTask },
                                catalogModels = snapshot.aiModelCatalog,
                                knownPersonNames = knownPersonNamesForPrivacy(snapshot),
                                onProgress = { percent, stage ->
                                    val totalSteps = (lessons.size * lessonTaskPlan.size).coerceAtLeast(1)
                                    val completedSteps = lessonIndex * lessonTaskPlan.size + taskIndex
                                    val overall = ((completedSteps * 100) / totalSteps) + (percent / totalSteps)
                                    _uiState.update {
                                        it.copy(
                                            generationProgressPercent = overall.coerceIn(0, 99),
                                            generationStage = lesson.title + " • " + originalTask.labelAr + ": " + stage
                                        )
                                    }
                                }
                            )
                            val outputText = if (effectiveTask == TaskType.CONTENT_REVIEW && existing != null) {
                                ContentReviewReportLinker.attachTarget(
                                    reportJson = output.text,
                                    reviewedTask = originalTask,
                                    reviewedDraftId = existing.id,
                                    reviewedDraftVersion = existing.version,
                                    reviewedContent = existing.content
                                )
                            } else output.text
                            val outputGeneration = if (effectiveTask == TaskType.CONTENT_REVIEW) {
                                output.copy(contentHash = ContentReviewReportLinker.contentSha256(outputText))
                            } else output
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
                                    text = outputText,
                                    title = if (operation == StudioGenerationOperation.REVIEW) "مراجعة " + originalTask.labelAr else lesson.title,
                                    sourceText = source.ifBlank { sourceForRequest },
                                    status = DraftStatus.DRAFT,
                                    generation = outputGeneration,
                                    expectedLatestVersion = latestByTask[effectiveTask]?.version ?: 0
                                )
                                savedCount++
                                if (output.validationIssues.isNotEmpty()) {
                                    validationWarnings += "${lesson.title} • ${effectiveTask.labelAr}: ${output.validationIssues.first()}"
                                }
                                lastVisibleResult = outputText
                                lastVisibleTask = effectiveTask
                                if (effectiveTask == TaskType.QUESTIONS) {
                                    lastQuestionCoverage = ConceptQuestionGroundingEngine.analyzeRawDraft(
                                        rawDraftText = outputText,
                                        workspaceId = workspace.workspaceId,
                                        lesson = lesson,
                                        approvedConcepts = approvedLessonConcepts,
                                        usedExperimentalDraftConcepts = snapshot.allowExperimentalDraftConceptsForQuestions && approvedLessonConcepts.isEmpty()
                                    )
                                }
                                if (isCloudAuthenticated) {
                                    runCatching { firestoreSync.upsertDraft(currentUserId, persisted) }
                                        .onFailure { if (it is CancellationException) throw it }
                                }
                            }
                            if (originalTask == TaskType.LESSON_TEXT && operation != StudioGenerationOperation.REVIEW) {
                                source = repository.extractLessonTextFromOutput(output.text)
                            }
                            if (originalTask == TaskType.OBJECTIVES && operation != StudioGenerationOperation.REVIEW) {
                                objectiveContext = output.text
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
                val prefix = if (isSingleLessonPipeline) "اكتمل خط إنتاج الدرس:" else "اكتملت الدفعة:"
                val warningsSuffix = if (validationWarnings.isNotEmpty()) " (${validationWarnings.size} مسودة تحتاج مراجعة بنية)" else ""
                val summary = "$prefix $savedCount مسودة محفوظة، $skippedCount مهمة متجاوزة، ${failures.size} إخفاق.$warningsSuffix"
                val detailMessage = buildString {
                    append(summary)
                    if (validationWarnings.isNotEmpty()) {
                        append("\n\nملاحظات تحقق تحتاج مراجعة:\n")
                        append(validationWarnings.take(10).joinToString("\n") { "• $it" })
                    }
                    if (failures.isNotEmpty()) {
                        append("\n\nتفاصيل الإخفاقات:\n")
                        append(failures.take(20).joinToString("\n") { "• $it" })
                    }
                }
                _uiState.update {
                    it.copy(
                        task = lastVisibleTask ?: it.task,
                        generatedResult = lastVisibleResult.ifBlank { it.generatedResult },
                        generatedDisplayResult = if (lastVisibleResult.isBlank()) it.generatedDisplayResult else formatDraftDisplayResult(
                            task = lastVisibleTask ?: it.task,
                            rawText = lastVisibleResult,
                            workspaceId = workspace.workspaceId,
                            lesson = lessons.lastOrNull() ?: it.selectedLesson
                        ),
                        questionConceptCoverage = lastQuestionCoverage ?: it.questionConceptCoverage,
                        bulkGenerationSummary = summary,
                        generationProgressPercent = 100,
                        generationStage = if (isSingleLessonPipeline) "انتهى خط إنتاج الدرس" else "انتهت معالجة الدفعة",
                        alert = AlertMessage(
                            title = when {
                                failures.isNotEmpty() -> "اكتمل جزئياً"
                                validationWarnings.isNotEmpty() -> "اكتمل مع ملاحظات مراجعة"
                                isSingleLessonPipeline -> "اكتمل خط إنتاج الدرس (14 مرحلة)"
                                else -> "اكتمل التوليد الجماعي"
                            },
                            message = detailMessage
                        ),
                        toastMessage = "تم حفظ المخرجات كمسودات؛ الخطوة التالية: اعتمد الأهداف والمفاهيم والأسئلة ثم اربط أسئلة الاجتياز لتفعيل المرحلة للطالب."
                    )
                }
            } catch (cancelled: CancellationException) {
                _uiState.update {
                    it.copy(
                        bulkGenerationSummary = "أُوقفت المعالجة بعد حفظ " + savedCount +
                            " مسودة. يمكن تشغيلها مجدداً؛ ستُتجاوز العناصر الموجودة عند اختيار «إنشاء».",
                        toastMessage = "تم إيقاف التشغيل مع الاحتفاظ بالمسودات المحفوظة."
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
            runCatching { repository.publishInteractivePackage(pkg) }
                .onSuccess {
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
                .onFailure { error ->
                    _uiState.update {
                        it.copy(alert = AlertMessage("تعذر نشر الحزمة", error.message ?: "حدث خطأ أثناء النشر."))
                    }
                }
        }
    }

    fun deletePackage(pkg: InteractivePackageRecord) {
        viewModelScope.launch {
            runCatching { repository.deleteInteractivePackage(pkg) }
                .onSuccess {
                    _uiState.update { state ->
                        val cleared = if (state.previewingPackage?.id == pkg.id) {
                            state.copy(previewingPackage = null)
                        } else state
                        cleared.copy(toastMessage = "تم حذف الحزمة v${pkg.version}")
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(alert = AlertMessage("تعذر حذف الحزمة", error.message ?: "حدث خطأ أثناء الحذف."))
                    }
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
        val trimmedBaseUrl = form.baseUrl.trim()
        if (form.provider == ProviderType.OPENAI_COMPATIBLE &&
            !com.example.data.ai.OpenAiEndpointPolicy.isAllowed(trimmedBaseUrl)
        ) {
            _uiState.update {
                it.copy(
                    alert = AlertMessage(
                        "رابط غير صالح",
                        com.example.data.ai.OpenAiEndpointPolicy.VALIDATION_MESSAGE_AR
                    )
                )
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
                            "تم التحقق من صور كتاب واحد وربطها بالكتاب المسجل مسبقاً في Room (" + importedCount + " صورة)."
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

    fun importWorkspaceBookImagesFolder(uri: Uri) {
        val current = _uiState.value
        val workspaceId = current.workspace?.workspaceId ?: current.selectedWorkspaceId
        val bookKey = current.selectedBookKey
        if (workspaceId.isNullOrBlank() || bookKey.isBlank()) {
            _uiState.update {
                it.copy(alert = AlertMessage(
                    "استيراد صور الكتاب",
                    "حدد مساحة عمل وكتاباً مسجلاً في Room أولاً."
                ))
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                val importedCount = repository.importWorkspaceBookImagesFolder(uri, workspaceId, bookKey)
                val refreshed = repository.getWorkspaceSnapshot(workspaceId)
                val diskBytes = refreshed?.let { repository.computeWorkspaceDiskBytes(it.rootPath) } ?: 0L
                _uiState.update {
                    it.copy(
                        workspace = refreshed,
                        selectedWorkspaceId = refreshed?.workspaceId ?: workspaceId,
                        activeWorkspaceDiskBytes = diskBytes,
                        alert = AlertMessage(
                            "تم استيراد صور الكتاب",
                            "تم التحقق من " + importedCount + " صورة وربطها بالكتاب المسجل في Room."
                        )
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(alert = AlertMessage(
                        "تعذر استيراد صور الكتاب",
                        e.message ?: "مجلد الصور غير صالح أو لا يطابق الكتاب المحدد."
                    ))
                }
            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    companion object {
        private const val TAG = "MainViewModel"
        private const val STOP_TIMEOUT_MILLIS = 5000L
        private const val LEARNER_PREFS_NAME = "edumini_learner_profiles"
        private const val KEY_LEARNER_PROFILES_JSON = "profiles_json"
        private const val KEY_ACTIVE_LEARNER_ID = "active_learner_id"
        private const val KEY_ACTIVE_PARENT_ID = "active_parent_id"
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
