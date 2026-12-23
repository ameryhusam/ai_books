package com.example.ui

import com.example.model.*
import com.example.data.ai.AiModelDefinition
import com.example.data.workspace.BookIndexIntakeDraft
import com.example.data.workspace.PdfImageRenderProfile

/**
 * UI-facing state models shared by Compose screens and MainViewModel.
 * Kept separate from orchestration logic to make state contracts easier to review.
 */

data class AlertMessage(
    val title: String,
    val message: String
)

data class PdfPreviewPayload(
    val path: String,
    val title: String,
    val subtitle: String? = null
)

data class CurriculumComponentOption(
    val key: String,
    val displayName: String,
    val isEnabled: Boolean,
    val isBuiltIn: Boolean
)

data class CurriculumCatalogEntryItem(
    val kind: String,
    val key: String,
    val displayName: String,
    val isEnabled: Boolean,
    val isBuiltIn: Boolean
)

data class ProviderFormState(
    val editingProviderId: String? = null,
    val provider: ProviderType = ProviderType.GEMINI,
    val baseUrl: String = "https://api.openai.com/v1",
    val apiKey: String = "",
    val dailyRequestLimit: String = "0",
    val quotaTimeZone: String = "Asia/Aden"
)

data class WorkspaceOperationProgress(
    val title: String,
    val stage: String,
    val percent: Int? = null,
    val phaseLabel: String? = null,
    val completedCount: Int? = null,
    val totalCount: Int? = null,
    val remainingCount: Int? = null,
    val verificationStatus: String? = null,
    val canCancel: Boolean = false
)

data class ResumableConversionUiSummary(
    val validImagesCount: Int,
    val totalPages: Int,
    val lastFailedPdfPage: Int?,
    val profile: PdfImageRenderProfile
)

data class BookConversionOutcomeUiState(
    val failureKind: com.example.data.workspace.PdfConversionFailureKind,
    val title: String,
    val summary: String,
    val nextActionHint: String,
    val completedPages: Int,
    val totalPages: Int,
    val remainingPages: Int,
    val failedPdfPage: Int?,
    val technicalDetails: String
)

data class BookIndexReviewUiState(
    val pdfInfo: PdfBookInfo,
    val draft: BookIndexIntakeDraft,
    val selectedTemplateId: String = "ai_book_index_discovery",
    val discoveryHints: String = "",
    val tocPageStartInput: String = "",
    val tocPageEndInput: String = "",
    val preserveConfirmedOnRegenerate: Boolean = true,
    val lastAuditReportPath: String? = null,
    val aiProviderLabel: String? = null,
    val aiModel: String? = null,
    val discoveryError: String? = null,
    val discoveryValidationIssues: List<String> = emptyList(),
    val isDiscovering: Boolean = false,
    val coverPreviewPath: String? = null,
    val isRegistrationStage: Boolean = false,
    val isRegistered: Boolean = false,
    val renderProfile: PdfImageRenderProfile = PdfImageRenderProfile.STANDARD,
    val conversionOutcome: BookConversionOutcomeUiState? = null,
    val resumableSummary: ResumableConversionUiSummary? = null
)

enum class StudioGenerationMode(val labelAr: String) {
    SINGLE_LESSON("محتوى درس واحد"),
    SINGLE_LESSON_FULL_CONTENT("درس متكامل (14 مرحلة)"),
    BULK_QUESTIONS("بنك أسئلة لجميع الدروس"),
    BULK_FULL_CONTENT("كامل محتويات المادة")
}

enum class StudioGenerationOperation(val labelAr: String) {
    GENERATE("إنشاء"),
    UPDATE("تحديث"),
    REVIEW("مراجعة")
}

data class MainUiState(
    val userRole: UserRole = UserRole.ENTRY,
    val isCloudAuthenticated: Boolean = false,
    val authenticatedUserRole: UserRole? = null,
    val authRoleCheckState: AuthRoleCheckState = AuthRoleCheckState.Idle,
    val availableLearners: List<LearnerProfile> = listOf(LearnerProfile.DEFAULT),
    val activeLearner: LearnerProfile = LearnerProfile.DEFAULT,
    val availableParents: List<ParentProfile> = listOf(ParentProfile.DEFAULT),
    val activeParent: ParentProfile = ParentProfile.DEFAULT,
    val availableTeachers: List<TeacherProfile> = emptyList(),
    val parentLinksByParentId: Map<String, List<String>> = emptyMap(),
    val page: AppPage = AppPage.DASHBOARD,
    val learnerAssessmentsTab: StudentAssessmentsTab = StudentAssessmentsTab.ASSESSMENTS,
    val selectedWorkspaceId: String? = null,
    val workspace: ImportedWorkspace? = null,
    val workspaces: List<WorkspaceSummary> = emptyList(),
    val curriculumGrades: Map<String, String> = emptyMap(),
    val curriculumSubjects: Map<String, String> = emptyMap(),
    val curriculumTerms: Map<String, String> = emptyMap(),
    val curriculumAllGrades: List<CurriculumCatalogEntryItem> = emptyList(),
    val curriculumAllSubjects: List<CurriculumCatalogEntryItem> = emptyList(),
    val curriculumAllTerms: List<CurriculumCatalogEntryItem> = emptyList(),
    val curriculumGradeSubjects: Map<String, Set<String>> = emptyMap(),
    val curriculumSubjectGrades: Map<String, Set<String>> = emptyMap(),
    val curriculumGradeTerms: Map<String, Set<String>> = emptyMap(),
    val curriculumComponentsBySubject: Map<String, Map<String, String>> = emptyMap(),
    val curriculumAllComponentsBySubject: Map<String, List<CurriculumComponentOption>> = emptyMap(),
    val activeWorkspaceDiskBytes: Long = 0L,
    val selectedBookKey: String = "",
    val selectedLesson: LessonRef? = null,
    val task: TaskType = TaskType.QUESTIONS,
    val studioGenerationMode: StudioGenerationMode = StudioGenerationMode.SINGLE_LESSON,
    val studioGenerationOperation: StudioGenerationOperation = StudioGenerationOperation.GENERATE,
    val bulkGenerationSummary: String = "",
    val activePromptTemplateId: String = "",
    val questionCount: Int = 5,
    val selectedQuestionTypeIds: List<String> = QuestionType.DEFAULT_GENERATION_IDS,
    val questionLanguage: String = "ar",
    val questionStyle: String = "متنوعة",
    val questionDifficulty: QuestionDifficulty = QuestionDifficulty.MEDIUM,
    val attachPdfPages: Boolean = true,
    val lessonSourceAttachmentMode: String = "workspace_images",
    val activeGenerationSourceLabel: String = "",
    val pendingSyncCount: Int = 0,
    val allowExperimentalDraftConceptsForQuestions: Boolean = false,
    val includeAssessmentEvidenceForRemediation: Boolean = true,
    val questionConceptCoverage: QuestionConceptCoverageReport? = null,
    val sourceText: String = "",
    val extraInstructions: String = "",
    val generatedResult: String = "",
    val generatedDisplayResult: String = "",
    val generatedQuestionExpectedCount: Int? = null,
    val generatedQuestionExpectedTypeIds: List<String> = emptyList(),
    val generatedQuestionExpectedDifficultyId: String = "",
    val activeDraftId: String = "",
    val activeDraftProvider: String = "تحرير يدوي",
    val activeDraftModel: String = "local",
    val activeDraftTemplateId: String = "",
    val activeDraftTemplateVersion: Int = 1,
    val activeDraftResponseSchemaHash: String = "",
    val activeDraftPromptUsed: String = "",
    val activeDraftResponseSchemaJson: String = "",
    val activeDraftRequestFingerprint: String = "",
    val activeDraftContentHash: String = "",
    val activeDraftSourcePdfHash: String = "",
    val packageSourcePages: String = "",
    val previewingPackage: InteractivePackageRecord? = null,
    val studentPreviewMode: Boolean = false,
    val activeInteractiveActivity: InteractiveActivityModel? = null,
    val activeInteractiveLesson: LessonRef? = null,
    val studentStudyLesson: LessonRef? = null,
    val lastLessonQuizResult: LessonQuizCompletionResult? = null,
    val reinforcementConceptTitle: String? = null,
    val reinforcementQuestions: List<QuestionItem> = emptyList(),
    val directInspection: DirectWorkspaceInspection? = null,
    val bookIndexReview: BookIndexReviewUiState? = null,
    val previewingPdf: PdfPreviewPayload? = null,
    val previewingBookCover: BookRef? = null,
    val promptSourcesOpen: Boolean = false,
    val stagedPreview: StagedWorkspacePreview? = null,
    val globalSearchOpen: Boolean = false,
    val pendingExportAssessment: AssessmentRecord? = null,
    val providers: List<ProviderConfig> = emptyList(),
    val aiModelCatalog: List<AiModelDefinition> = emptyList(),
    val isSystemAdmin: Boolean = false,
    val isGenerationModelPickerOpen: Boolean = false,
    val selectedGenerationModelId: String = "",
    val selectedProvider: ProviderType = ProviderType.GEMINI,
    val providerForm: ProviderFormState = ProviderFormState(),
    val recentRuns: List<GenerationRunRecord> = emptyList(),
    val lessonQuizPassPercent: Int = com.example.data.repository.EduMiniRepository.LESSON_QUIZ_PASS_PERCENT,
    val isBusy: Boolean = false,
    val isTestingProvider: Boolean = false,
    val generationProgressPercent: Int? = null,
    val generationStage: String? = null,
    val workspaceOperation: WorkspaceOperationProgress? = null,
    val toastMessage: String? = null,
    val alert: AlertMessage? = null
) {
    val availableBoundGrades: List<String>
        get() = workspaces.map { it.gradeKey.uppercase() }.distinct().sorted()

    val authorizedLearnersForActiveParent: List<LearnerProfile>
        get() {
            val linkedIds = parentLinksByParentId[activeParent.userId].orEmpty().toSet()
            return when {
                linkedIds.isNotEmpty() -> availableLearners.filter { it.userId in linkedIds }
                activeParent.userId != ParentProfile.DEFAULT_PARENT_ID || isCloudAuthenticated -> emptyList()
                else -> availableLearners
            }
        }

    val isActiveParentExplicitlyLinked: Boolean
        get() = parentLinksByParentId[activeParent.userId].orEmpty().isNotEmpty() ||
            activeParent.userId != ParentProfile.DEFAULT_PARENT_ID ||
            isCloudAuthenticated
}
