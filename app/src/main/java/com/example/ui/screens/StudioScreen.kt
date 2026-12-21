package com.example.ui.screens

import com.example.ui.components.QuestionGenerationOptions
import com.example.ui.StudioGenerationMode
import com.example.ui.StudioGenerationOperation
import com.example.data.workspace.LessonSourcePageRangeResolver

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import android.content.ClipData
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Preview
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Publish
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import com.example.R
import com.example.data.ai.BookIndexPromptRegistry
import com.example.data.ai.LessonAuthoringOrchestrator
import com.example.data.ai.RemediationEvidenceSummary
import com.example.model.BookRef
import com.example.model.CloudDraft
import com.example.model.ConceptMasterySummary
import com.example.model.LearnerProfile
import com.example.model.DraftRecord
import com.example.model.DraftStatus
import com.example.model.InteractivePackageRecord
import com.example.model.InteractiveActivityModel
import com.example.data.repository.InteractiveActivityParser
import com.example.data.repository.InteractiveLessonExchange
import com.example.ui.components.ContentReviewReportPreview
import com.example.ui.components.ContentReviewReportPreviewParser
import com.example.data.repository.InteractiveLessonParser
import com.example.data.workspace.RoomBookIndexProjection
import com.example.data.repository.QuestionBankEngine
import com.example.model.LessonConceptOption
import com.example.model.MasteryStatus
import com.example.model.QuestionConceptCoverageReport
import com.example.model.QuestionConceptResolutionStatus
import com.example.model.QuestionContentPayload
import com.example.model.LessonRef
import com.example.model.LessonTextExtractionStatus
import com.example.model.LessonTextRecord
import com.example.model.LessonTextSyncStatus
import com.example.model.PromptTemplateRecord
import com.example.model.QuestionDifficulty
import com.example.model.SyncUiState
import com.example.model.TaskType
import com.example.model.TeacherNoteRecord
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import kotlinx.serialization.json.Json
import com.example.ui.components.BookCoverImage
import com.example.ui.components.EduMarkdownReader
import com.example.ui.components.EduPanel
import com.example.ui.components.EduPill
import com.example.ui.components.EduYellowButton
import com.example.ui.components.LessonPageImageViewer
import com.example.ui.components.StudioLessonReadinessStrip
import com.example.ui.theme.EduBg
import com.example.ui.theme.EduBlue
import com.example.ui.theme.EduBreakpoints
import com.example.ui.theme.EduFieldBg
import com.example.ui.theme.EduGreen
import com.example.ui.theme.EduGreenDark
import com.example.ui.theme.EduHeroKicker
import com.example.ui.theme.EduHeroSub
import com.example.ui.theme.EduInk
import com.example.ui.theme.EduLilac
import com.example.ui.theme.EduLine
import com.example.ui.theme.EduMint
import com.example.ui.theme.EduMuted
import com.example.ui.theme.EduOrange
import com.example.ui.theme.EduPurple
import com.example.ui.theme.EduRed
import com.example.ui.theme.EduSecurityBg
import com.example.ui.theme.EduSecurityText
import com.example.ui.theme.EduWhite
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.WarningAmber
import com.example.domain.curriculum.CurriculumDisplayFormatter
import com.example.domain.curriculum.SubjectCatalogNormalizer
import com.example.model.TaskCategory
import com.example.ui.components.EduDropdownOption
import com.example.ui.components.EduGroupedTaskSelector
import com.example.ui.components.EduOrderedFilterDropdown
import com.example.ui.components.EduSectionHeader
import com.example.ui.components.EduTechnicalHeroBackdrop
import com.example.ui.components.StudioBulkSummaryBanner
import com.example.ui.components.StudioLiveGenerationBanner
import com.example.ui.components.icon
import androidx.compose.runtime.saveable.rememberSaveable
import com.example.ui.theme.EduRadii
import com.example.ui.theme.EduSlateDark
import com.example.ui.theme.EduTealGlow
import com.example.ui.theme.EduYellow

@Suppress("UNUSED_PARAMETER")
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioScreen(
    selectedLesson: LessonRef?,
    allowedBookQuestionIds: Set<String> = emptySet(),
    workspaceBooks: List<BookRef> = emptyList(),
    selectedBookKey: String = "",
    studioGenerationMode: StudioGenerationMode = StudioGenerationMode.SINGLE_LESSON,
    studioGenerationOperation: StudioGenerationOperation = StudioGenerationOperation.GENERATE,
    onStudioGenerationModeChange: (StudioGenerationMode) -> Unit = {},
    onStudioGenerationOperationChange: (StudioGenerationOperation) -> Unit = {},
    onSelectBulkBook: (String) -> Unit = {},
    workspaceLessons: List<LessonRef> = emptyList(),
    workspaceRootPath: String? = null,
    task: TaskType,
    questionCount: Int,
    selectedQuestionTypeIds: List<String>,
    questionLanguage: String,
    questionStyle: String,
    questionDifficulty: QuestionDifficulty,
    attachPdfPages: Boolean,
    sourceAttachmentMode: String = "workspace_images",
    approvedLessonConcepts: List<LessonConceptOption> = emptyList(),
    approvedLessonObjectives: List<com.example.data.local.LearningObjectiveEntity> = emptyList(),
    draftLessonConcepts: List<LessonConceptOption> = emptyList(),
    allowExperimentalDraftConceptsForQuestions: Boolean = false,
    onToggleExperimentalDraftConceptsForQuestions: () -> Unit = {},
    questionConceptCoverage: QuestionConceptCoverageReport? = null,
    sourceText: String,
    extraInstructions: String,
    generatedResult: String,
    displayGeneratedResult: String = generatedResult,
    packageSourcePages: String,
    lessonDrafts: List<DraftRecord>,
    cloudDraftsState: SyncUiState<List<CloudDraft>> = SyncUiState.Loading,
    lessonPackages: List<InteractivePackageRecord>,
    currentLessonTextContent: String? = null,
    currentLessonTextRecord: LessonTextRecord? = null,
    activeGenerationSourceLabel: String = "",
    pendingSyncCount: Int = 0,
    onSaveCurrentAsLessonText: (Boolean) -> Unit = {},
    onUseStoredLessonTextAsSource: () -> Unit = {},
    onDeleteStoredLessonText: () -> Unit = {},
    onReextractLessonTextFromImages: () -> Unit = {},
    onSyncPendingCloud: () -> Unit = {},
    teacherNote: TeacherNoteRecord? = null,
    onDeleteTeacherNote: () -> Unit = {},
    onOpenQuestionBankAssessments: () -> Unit = {},
    promptTemplates: List<PromptTemplateRecord> = emptyList(),
    activePromptTemplateId: String = "",
    isBusy: Boolean,
    generationStage: String? = null,
    generationProgressPercent: Int? = null,
    bulkGenerationSummary: String = "",
    onClearBulkGenerationSummary: () -> Unit = {},
    curriculumGrades: Map<String, String> = emptyMap(),
    curriculumSubjects: Map<String, String> = emptyMap(),
    curriculumComponentsBySubject: Map<String, Map<String, String>> = emptyMap(),
    onBackToLibrary: () -> Unit = {},
    onSelectLesson: (LessonRef) -> Unit = {},
    onOpenPromptSourcesDialog: () -> Unit = {},
    onPreviewPdf: (String, String, String?) -> Unit = { _, _, _ -> },
    onShowFeedback: (String) -> Unit = {},
    onSelectTask: (TaskType) -> Unit,
    onQuestionCountChange: (Int) -> Unit,
    onQuestionTypesChange: (List<String>) -> Unit,
    onQuestionLanguageChange: (String) -> Unit,
    onQuestionStyleChange: (String) -> Unit,
    onQuestionDifficultyChange: (QuestionDifficulty) -> Unit,
    onToggleAttachPdfPages: () -> Unit,
    onSourceAttachmentModeChange: (String) -> Unit = {},
    onSourceChange: (String) -> Unit,
    onExtraChange: (String) -> Unit,
    onGeneratedResultChange: (String) -> Unit,
    onPackageSourcePagesChange: (String) -> Unit,
    onGenerate: () -> Unit,
    onCancelGeneration: () -> Unit = {},
    onSaveEditedDraft: () -> Unit,
    onSaveToQuestionBank: () -> Unit,
    onLaunchInteractiveActivity: (String, String) -> Unit = { _, _ -> },
    onPublishInteractiveBundle: (String?) -> Unit = {},
    onOpenStudentStudy: () -> Unit = {},
    onSaveTeacherNote: (String, Boolean) -> Unit = { _, _ -> },
    onApplyPromptTemplate: (PromptTemplateRecord) -> Unit = {},
    onApproveDraft: (String) -> Unit,
    onPublishDraft: (String) -> Unit = {},
    onLoadDraft: (DraftRecord) -> Unit,
    onDeleteDraft: (String) -> Unit,
    onLoadCloudDraft: (CloudDraft) -> Unit = {},
    onApproveCloudDraft: (CloudDraft) -> Unit = {},
    onDeleteCloudDraft: (CloudDraft) -> Unit = {},
    onPickInteractivePackage: () -> Unit,
    onPreviewPackage: (InteractivePackageRecord, Boolean) -> Unit,
    onPublishPackage: (InteractivePackageRecord) -> Unit,
    onDeletePackage: (InteractivePackageRecord) -> Unit,
    activeDraftId: String = "",
    activeDraftStatus: DraftStatus? = null,
    remediationEvidenceSummary: RemediationEvidenceSummary = RemediationEvidenceSummary(),
    includeAssessmentEvidenceForRemediation: Boolean = true,
    onToggleIncludeAssessmentEvidenceForRemediation: () -> Unit = {},
    availableLearners: List<LearnerProfile> = listOf(LearnerProfile.DEFAULT),
    activeLearner: LearnerProfile = LearnerProfile.DEFAULT,
    onSelectLearner: (String) -> Unit = {},
    passQuizQuestionsCount: Int = 0,
    eligibleUnlinkedPassQuizCount: Int = 0,
    reviewedQuestionsCountForLesson: Int = 0,
    weakLessonConcepts: List<ConceptMasterySummary> = emptyList(),
    lessonQuizPassPercent: Int = com.example.data.repository.EduMiniRepository.LESSON_QUIZ_PASS_PERCENT,
    onLinkPassQuizQuestions: () -> Unit = {},
    onOpenPassQuizBank: () -> Unit = {},
    onGenerateConceptRemediation: ((String?, TaskType) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showLessonSwitcher by remember { mutableStateOf(false) }

    val effectiveWorkspaceRoot = workspaceRootPath?.takeIf { it.isNotBlank() } ?: selectedLesson?.rootPath
    val activeBook = remember(workspaceBooks, selectedLesson) {
        workspaceBooks.firstOrNull { it.bookKey == selectedLesson?.bookKey }
    }
    val selectedLessonImagePaths = remember(activeBook, selectedLesson) {
        resolveLessonImagePaths(activeBook, selectedLesson)
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useSplitPane = maxWidth >= EduBreakpoints.TabletMinWidth && selectedLesson != null

        if (useSplitPane) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.40f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (selectedLessonImagePaths.isNotEmpty()) {
                        LessonPageImageViewer(
                            workspaceRoot = selectedLesson.rootPath,
                            imageRelativePaths = selectedLessonImagePaths,
                            title = selectedLesson.title
                        )
                    }
                    if (activeBook?.coverPath != null || activeBook?.sourcePdfPath != null) {
                        val bookLessonsCount = remember(workspaceLessons, activeBook) {
                            workspaceLessons.count { it.bookKey == activeBook.bookKey }
                                .takeIf { it > 0 } ?: activeBook.lessonsCount
                        }
                        StudioBookQuickReferenceCard(
                            book = activeBook,
                            workspaceRootPath = effectiveWorkspaceRoot,
                            lessonsCount = bookLessonsCount,
                            curriculumSubjects = curriculumSubjects,
                            curriculumComponentsBySubject = curriculumComponentsBySubject,
                            onPreviewFullBookPdf = activeBook.sourcePdfPath?.let { pdf ->
                                {
                                    val subjectDisplay = CurriculumDisplayFormatter.subjectDisplayName(
                                        subjectKey = activeBook.subjectKey,
                                        declaredName = activeBook.subjectName,
                                        subjectNamesByKey = curriculumSubjects
                                    )
                                    onPreviewPdf(pdf, activeBook.title, "$subjectDisplay • الكتاب الكامل")
                                }
                            }
                        )
                    }
                }
                StudioWorkbench(
                    selectedLesson = selectedLesson,
                    allowedBookQuestionIds = allowedBookQuestionIds,
                    activeBook = activeBook,
                    workspaceBooks = workspaceBooks,
                    workspaceLessons = workspaceLessons,
                    workspaceRootPath = effectiveWorkspaceRoot,
                    selectedBookKey = selectedBookKey,
                    studioGenerationMode = studioGenerationMode,
                    studioGenerationOperation = studioGenerationOperation,
                    onStudioGenerationModeChange = onStudioGenerationModeChange,
                    onStudioGenerationOperationChange = onStudioGenerationOperationChange,
                    onSelectBulkBook = onSelectBulkBook,
                    hasWorkspaceLessons = workspaceLessons.isNotEmpty(),
                    showInlinePdf = false,
                    task = task,
                    questionCount = questionCount,
                    selectedQuestionTypeIds = selectedQuestionTypeIds,
                    questionLanguage = questionLanguage,
                    questionStyle = questionStyle,
                    questionDifficulty = questionDifficulty,
                    attachPdfPages = attachPdfPages,
                    sourceAttachmentMode = sourceAttachmentMode,
                    approvedLessonConcepts = approvedLessonConcepts,
                    approvedLessonObjectives = approvedLessonObjectives,
                    draftLessonConcepts = draftLessonConcepts,
                    allowExperimentalDraftConceptsForQuestions = allowExperimentalDraftConceptsForQuestions,
                    onToggleExperimentalDraftConceptsForQuestions = onToggleExperimentalDraftConceptsForQuestions,
                    questionConceptCoverage = questionConceptCoverage,
                    sourceText = sourceText,
                    extraInstructions = extraInstructions,
                    generatedResult = generatedResult,
                    displayGeneratedResult = displayGeneratedResult,
                    packageSourcePages = packageSourcePages,
                    lessonDrafts = lessonDrafts,
                    cloudDraftsState = cloudDraftsState,
                    lessonPackages = lessonPackages,
                    currentLessonTextContent = currentLessonTextContent,
                    currentLessonTextRecord = currentLessonTextRecord,
                    activeGenerationSourceLabel = activeGenerationSourceLabel,
                    pendingSyncCount = pendingSyncCount,
                    onSaveCurrentAsLessonText = onSaveCurrentAsLessonText,
                    onUseStoredLessonTextAsSource = onUseStoredLessonTextAsSource,
                    onDeleteStoredLessonText = onDeleteStoredLessonText,
                    onReextractLessonTextFromImages = onReextractLessonTextFromImages,
                    onSyncPendingCloud = onSyncPendingCloud,
                    teacherNote = teacherNote,
                    onDeleteTeacherNote = onDeleteTeacherNote,
                    onOpenQuestionBankAssessments = onOpenQuestionBankAssessments,
                    promptTemplates = promptTemplates,
                    activePromptTemplateId = activePromptTemplateId,
                    isBusy = isBusy,
                    generationStage = generationStage,
                    generationProgressPercent = generationProgressPercent,
                    bulkGenerationSummary = bulkGenerationSummary,
                    onClearBulkGenerationSummary = onClearBulkGenerationSummary,
                    curriculumGrades = curriculumGrades,
                    curriculumSubjects = curriculumSubjects,
                    curriculumComponentsBySubject = curriculumComponentsBySubject,
                    onBackToLibrary = onBackToLibrary,
                    onOpenLessonSwitcher = { showLessonSwitcher = true },
                    onOpenPromptSourcesDialog = onOpenPromptSourcesDialog,
                    onPreviewPdf = onPreviewPdf,
                    onShowFeedback = onShowFeedback,
                    onSelectTask = onSelectTask,
                    onQuestionCountChange = onQuestionCountChange,
                    onQuestionTypesChange = onQuestionTypesChange,
                    onQuestionLanguageChange = onQuestionLanguageChange,
                    onQuestionStyleChange = onQuestionStyleChange,
                    onQuestionDifficultyChange = onQuestionDifficultyChange,
                    onToggleAttachPdfPages = onToggleAttachPdfPages,
                    onSourceAttachmentModeChange = onSourceAttachmentModeChange,
                    onSourceChange = onSourceChange,
                    onExtraChange = onExtraChange,
                    onGeneratedResultChange = onGeneratedResultChange,
                    onPackageSourcePagesChange = onPackageSourcePagesChange,
                    onGenerate = onGenerate,
                    onCancelGeneration = onCancelGeneration,
                    onSaveEditedDraft = onSaveEditedDraft,
                    onSaveToQuestionBank = onSaveToQuestionBank,
                    onLaunchInteractiveActivity = onLaunchInteractiveActivity,
                    onPublishInteractiveBundle = onPublishInteractiveBundle,
                    onOpenStudentStudy = onOpenStudentStudy,
                    onSaveTeacherNote = onSaveTeacherNote,
                    onApplyPromptTemplate = onApplyPromptTemplate,
                    onApproveDraft = onApproveDraft,
                    onPublishDraft = onPublishDraft,
                    onLoadDraft = onLoadDraft,
                    onDeleteDraft = onDeleteDraft,
                    onLoadCloudDraft = onLoadCloudDraft,
                    onApproveCloudDraft = onApproveCloudDraft,
                    onDeleteCloudDraft = onDeleteCloudDraft,
                    onPickInteractivePackage = onPickInteractivePackage,
                    onPreviewPackage = onPreviewPackage,
                    onPublishPackage = onPublishPackage,
                    onDeletePackage = onDeletePackage,
                    activeDraftId = activeDraftId,
                    activeDraftStatus = activeDraftStatus,
                    remediationEvidenceSummary = remediationEvidenceSummary,
                    includeAssessmentEvidenceForRemediation = includeAssessmentEvidenceForRemediation,
                    onToggleIncludeAssessmentEvidenceForRemediation = onToggleIncludeAssessmentEvidenceForRemediation,
                    availableLearners = availableLearners,
                    activeLearner = activeLearner,
                    onSelectLearner = onSelectLearner,
                    passQuizQuestionsCount = passQuizQuestionsCount,
                    eligibleUnlinkedPassQuizCount = eligibleUnlinkedPassQuizCount,
                    reviewedQuestionsCountForLesson = reviewedQuestionsCountForLesson,
                    weakLessonConcepts = weakLessonConcepts,
                    lessonQuizPassPercent = lessonQuizPassPercent,
                    onLinkPassQuizQuestions = onLinkPassQuizQuestions,
                    onOpenPassQuizBank = onOpenPassQuizBank,
                    onGenerateConceptRemediation = onGenerateConceptRemediation,
                    modifier = Modifier.weight(0.60f)
                )
            }
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                StudioWorkbench(
                    selectedLesson = selectedLesson,
                    allowedBookQuestionIds = allowedBookQuestionIds,
                    activeBook = activeBook,
                    workspaceBooks = workspaceBooks,
                    workspaceLessons = workspaceLessons,
                    workspaceRootPath = effectiveWorkspaceRoot,
                    selectedBookKey = selectedBookKey,
                    studioGenerationMode = studioGenerationMode,
                    studioGenerationOperation = studioGenerationOperation,
                    onStudioGenerationModeChange = onStudioGenerationModeChange,
                    onStudioGenerationOperationChange = onStudioGenerationOperationChange,
                    onSelectBulkBook = onSelectBulkBook,
                    hasWorkspaceLessons = workspaceLessons.isNotEmpty(),
                    showInlinePdf = selectedLesson != null,
                    task = task,
                    questionCount = questionCount,
                    selectedQuestionTypeIds = selectedQuestionTypeIds,
                    questionLanguage = questionLanguage,
                    questionStyle = questionStyle,
                    questionDifficulty = questionDifficulty,
                    attachPdfPages = attachPdfPages,
                    sourceAttachmentMode = sourceAttachmentMode,
                    approvedLessonConcepts = approvedLessonConcepts,
                    approvedLessonObjectives = approvedLessonObjectives,
                    draftLessonConcepts = draftLessonConcepts,
                    allowExperimentalDraftConceptsForQuestions = allowExperimentalDraftConceptsForQuestions,
                    onToggleExperimentalDraftConceptsForQuestions = onToggleExperimentalDraftConceptsForQuestions,
                    questionConceptCoverage = questionConceptCoverage,
                    sourceText = sourceText,
                    extraInstructions = extraInstructions,
                    generatedResult = generatedResult,
                    displayGeneratedResult = displayGeneratedResult,
                    packageSourcePages = packageSourcePages,
                    lessonDrafts = lessonDrafts,
                    cloudDraftsState = cloudDraftsState,
                    lessonPackages = lessonPackages,
                    currentLessonTextContent = currentLessonTextContent,
                    currentLessonTextRecord = currentLessonTextRecord,
                    activeGenerationSourceLabel = activeGenerationSourceLabel,
                    pendingSyncCount = pendingSyncCount,
                    onSaveCurrentAsLessonText = onSaveCurrentAsLessonText,
                    onUseStoredLessonTextAsSource = onUseStoredLessonTextAsSource,
                    onDeleteStoredLessonText = onDeleteStoredLessonText,
                    onReextractLessonTextFromImages = onReextractLessonTextFromImages,
                    onSyncPendingCloud = onSyncPendingCloud,
                    teacherNote = teacherNote,
                    onDeleteTeacherNote = onDeleteTeacherNote,
                    onOpenQuestionBankAssessments = onOpenQuestionBankAssessments,
                    promptTemplates = promptTemplates,
                    activePromptTemplateId = activePromptTemplateId,
                    isBusy = isBusy,
                    generationStage = generationStage,
                    generationProgressPercent = generationProgressPercent,
                    bulkGenerationSummary = bulkGenerationSummary,
                    onClearBulkGenerationSummary = onClearBulkGenerationSummary,
                    curriculumGrades = curriculumGrades,
                    curriculumSubjects = curriculumSubjects,
                    curriculumComponentsBySubject = curriculumComponentsBySubject,
                    onBackToLibrary = onBackToLibrary,
                    onOpenLessonSwitcher = { showLessonSwitcher = true },
                    onOpenPromptSourcesDialog = onOpenPromptSourcesDialog,
                    onPreviewPdf = onPreviewPdf,
                    onShowFeedback = onShowFeedback,
                    onSelectTask = onSelectTask,
                    onQuestionCountChange = onQuestionCountChange,
                    onQuestionTypesChange = onQuestionTypesChange,
                    onQuestionLanguageChange = onQuestionLanguageChange,
                    onQuestionStyleChange = onQuestionStyleChange,
                    onQuestionDifficultyChange = onQuestionDifficultyChange,
                    onToggleAttachPdfPages = onToggleAttachPdfPages,
                    onSourceAttachmentModeChange = onSourceAttachmentModeChange,
                    onSourceChange = onSourceChange,
                    onExtraChange = onExtraChange,
                    onGeneratedResultChange = onGeneratedResultChange,
                    onPackageSourcePagesChange = onPackageSourcePagesChange,
                    onGenerate = onGenerate,
                    onCancelGeneration = onCancelGeneration,
                    onSaveEditedDraft = onSaveEditedDraft,
                    onSaveToQuestionBank = onSaveToQuestionBank,
                    onLaunchInteractiveActivity = onLaunchInteractiveActivity,
                    onPublishInteractiveBundle = onPublishInteractiveBundle,
                    onOpenStudentStudy = onOpenStudentStudy,
                    onSaveTeacherNote = onSaveTeacherNote,
                    onApplyPromptTemplate = onApplyPromptTemplate,
                    onApproveDraft = onApproveDraft,
                    onPublishDraft = onPublishDraft,
                    onLoadDraft = onLoadDraft,
                    onDeleteDraft = onDeleteDraft,
                    onLoadCloudDraft = onLoadCloudDraft,
                    onApproveCloudDraft = onApproveCloudDraft,
                    onDeleteCloudDraft = onDeleteCloudDraft,
                    onPickInteractivePackage = onPickInteractivePackage,
                    onPreviewPackage = onPreviewPackage,
                    onPublishPackage = onPublishPackage,
                    onDeletePackage = onDeletePackage,
                    activeDraftId = activeDraftId,
                    activeDraftStatus = activeDraftStatus,
                    remediationEvidenceSummary = remediationEvidenceSummary,
                    includeAssessmentEvidenceForRemediation = includeAssessmentEvidenceForRemediation,
                    onToggleIncludeAssessmentEvidenceForRemediation = onToggleIncludeAssessmentEvidenceForRemediation,
                    availableLearners = availableLearners,
                    activeLearner = activeLearner,
                    onSelectLearner = onSelectLearner,
                    passQuizQuestionsCount = passQuizQuestionsCount,
                    eligibleUnlinkedPassQuizCount = eligibleUnlinkedPassQuizCount,
                    reviewedQuestionsCountForLesson = reviewedQuestionsCountForLesson,
                    weakLessonConcepts = weakLessonConcepts,
                    lessonQuizPassPercent = lessonQuizPassPercent,
                    onLinkPassQuizQuestions = onLinkPassQuizQuestions,
                    onOpenPassQuizBank = onOpenPassQuizBank,
                    onGenerateConceptRemediation = onGenerateConceptRemediation,
                    modifier = Modifier.widthIn(max = 1000.dp)
                )
            }
        }
    }

    if (showLessonSwitcher) {
        StudioLessonSwitcherDialog(
            books = workspaceBooks,
            lessons = workspaceLessons,
            selectedLesson = selectedLesson,
            onSelectLesson = { lesson ->
                showLessonSwitcher = false
                onSelectLesson(lesson)
                onShowFeedback("تم اختيار «${lesson.title}» داخل الاستوديو")
            },
            onDismiss = { showLessonSwitcher = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun StudioWorkbench(
    selectedLesson: LessonRef?,
    allowedBookQuestionIds: Set<String>,
    activeBook: BookRef?,
    workspaceBooks: List<BookRef>,
    workspaceLessons: List<LessonRef>,
    workspaceRootPath: String?,
    selectedBookKey: String,
    studioGenerationMode: StudioGenerationMode,
    studioGenerationOperation: StudioGenerationOperation,
    onStudioGenerationModeChange: (StudioGenerationMode) -> Unit,
    onStudioGenerationOperationChange: (StudioGenerationOperation) -> Unit,
    onSelectBulkBook: (String) -> Unit,
    hasWorkspaceLessons: Boolean,
    showInlinePdf: Boolean,
    task: TaskType,
    questionCount: Int,
    selectedQuestionTypeIds: List<String>,
    questionLanguage: String,
    questionStyle: String,
    questionDifficulty: QuestionDifficulty,
    attachPdfPages: Boolean,
    sourceAttachmentMode: String = "workspace_images",
    approvedLessonConcepts: List<LessonConceptOption> = emptyList(),
    approvedLessonObjectives: List<com.example.data.local.LearningObjectiveEntity> = emptyList(),
    draftLessonConcepts: List<LessonConceptOption> = emptyList(),
    allowExperimentalDraftConceptsForQuestions: Boolean = false,
    onToggleExperimentalDraftConceptsForQuestions: () -> Unit = {},
    questionConceptCoverage: QuestionConceptCoverageReport? = null,
    sourceText: String,
    extraInstructions: String,
    generatedResult: String,
    displayGeneratedResult: String,
    packageSourcePages: String,
    lessonDrafts: List<DraftRecord>,
    cloudDraftsState: SyncUiState<List<CloudDraft>>,
    lessonPackages: List<InteractivePackageRecord>,
    currentLessonTextContent: String?,
    currentLessonTextRecord: LessonTextRecord? = null,
    activeGenerationSourceLabel: String = "",
    pendingSyncCount: Int = 0,
    onSaveCurrentAsLessonText: (Boolean) -> Unit,
    onUseStoredLessonTextAsSource: () -> Unit,
    onDeleteStoredLessonText: () -> Unit,
    onReextractLessonTextFromImages: () -> Unit = {},
    onSyncPendingCloud: () -> Unit = {},
    teacherNote: TeacherNoteRecord?,
    onDeleteTeacherNote: () -> Unit,
    onOpenQuestionBankAssessments: () -> Unit,
    promptTemplates: List<PromptTemplateRecord>,
    activePromptTemplateId: String,
    isBusy: Boolean,
    generationStage: String?,
    generationProgressPercent: Int?,
    bulkGenerationSummary: String,
    onClearBulkGenerationSummary: () -> Unit,
    curriculumGrades: Map<String, String>,
    curriculumSubjects: Map<String, String>,
    curriculumComponentsBySubject: Map<String, Map<String, String>>,
    onBackToLibrary: () -> Unit,
    onOpenLessonSwitcher: () -> Unit,
    onOpenPromptSourcesDialog: () -> Unit,
    onPreviewPdf: (String, String, String?) -> Unit,
    onShowFeedback: (String) -> Unit,
    onSelectTask: (TaskType) -> Unit,
    onQuestionCountChange: (Int) -> Unit,
    onQuestionTypesChange: (List<String>) -> Unit,
    onQuestionLanguageChange: (String) -> Unit,
    onQuestionStyleChange: (String) -> Unit,
    onQuestionDifficultyChange: (QuestionDifficulty) -> Unit,
    onToggleAttachPdfPages: () -> Unit,
    onSourceAttachmentModeChange: (String) -> Unit = {},
    onSourceChange: (String) -> Unit,
    onExtraChange: (String) -> Unit,
    onGeneratedResultChange: (String) -> Unit,
    onPackageSourcePagesChange: (String) -> Unit,
    onGenerate: () -> Unit,
    onCancelGeneration: () -> Unit = {},
    onSaveEditedDraft: () -> Unit,
    onSaveToQuestionBank: () -> Unit,
    onLaunchInteractiveActivity: (String, String) -> Unit,
    onPublishInteractiveBundle: (String?) -> Unit,
    onOpenStudentStudy: () -> Unit,
    onSaveTeacherNote: (String, Boolean) -> Unit,
    onApplyPromptTemplate: (PromptTemplateRecord) -> Unit,
    onApproveDraft: (String) -> Unit,
    onPublishDraft: (String) -> Unit = {},
    onLoadDraft: (DraftRecord) -> Unit,
    onDeleteDraft: (String) -> Unit,
    onLoadCloudDraft: (CloudDraft) -> Unit,
    onApproveCloudDraft: (CloudDraft) -> Unit,
    onDeleteCloudDraft: (CloudDraft) -> Unit,
    onPickInteractivePackage: () -> Unit,
    onPreviewPackage: (InteractivePackageRecord, Boolean) -> Unit,
    onPublishPackage: (InteractivePackageRecord) -> Unit,
    onDeletePackage: (InteractivePackageRecord) -> Unit,
    activeDraftId: String = "",
    activeDraftStatus: DraftStatus? = null,
    remediationEvidenceSummary: RemediationEvidenceSummary = RemediationEvidenceSummary(),
    includeAssessmentEvidenceForRemediation: Boolean = true,
    onToggleIncludeAssessmentEvidenceForRemediation: () -> Unit = {},
    availableLearners: List<LearnerProfile> = listOf(LearnerProfile.DEFAULT),
    activeLearner: LearnerProfile = LearnerProfile.DEFAULT,
    onSelectLearner: (String) -> Unit = {},
    passQuizQuestionsCount: Int = 0,
    eligibleUnlinkedPassQuizCount: Int = 0,
    reviewedQuestionsCountForLesson: Int = 0,
    weakLessonConcepts: List<ConceptMasterySummary> = emptyList(),
    lessonQuizPassPercent: Int = com.example.data.repository.EduMiniRepository.LESSON_QUIZ_PASS_PERCENT,
    onLinkPassQuizQuestions: () -> Unit = {},
    onOpenPassQuizBank: () -> Unit = {},
    onGenerateConceptRemediation: ((String?, TaskType) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboard.current
    val clipboardScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var workbenchTab by rememberSaveable { mutableIntStateOf(0) } // 0: Compose, 1: Output & Drafts, 2: Source & Packages
    var showAdvancedOptionsSheet by remember { mutableStateOf(false) }
    val studioTask = if (studioGenerationMode == StudioGenerationMode.BULK_QUESTIONS) TaskType.QUESTIONS else task
    var formattedEditMode by remember(studioTask) { mutableStateOf(false) }
    val context = LocalContext.current
    var pendingLessonExport by remember { mutableStateOf<String?>(null) }
    val exportLessonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val payload = pendingLessonExport
        pendingLessonExport = null
        if (uri != null && payload != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(payload) }
                    ?: error("تعذر فتح ملف التصدير للكتابة.")
            }.onSuccess {
                onShowFeedback("تم تصدير ملف الدرس التفاعلي بنجاح.")
            }.onFailure { error ->
                onShowFeedback("تعذر تصدير الدرس: ${error.message ?: "خطأ غير معروف"}")
            }
        }
    }
    val importLessonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: error("تعذر قراءة ملف الدرس التفاعلي.")
                val imported = InteractiveLessonExchange.validateQuestionReferences(
                    InteractiveLessonExchange.importJson(raw),
                    allowedBookQuestionIds
                )
                val target = selectedLesson ?: error("اختر درساً من المكتبة أولاً.")
                require(imported.identity.gradeKey == target.grade &&
                    imported.identity.bookKey == target.bookKey &&
                    imported.identity.unitKey == target.unitKey &&
                    imported.identity.lessonKey == target.lessonKey
                ) { "هوية الملف لا تطابق الدرس المحدد. لم يتم تحميل المحتوى." }
                InteractiveLessonExchange.toDraftJson(imported)
            }.onSuccess { draftJson ->
                onGeneratedResultChange(draftJson)
                formattedEditMode = true
                workbenchTab = 1
                onShowFeedback("تم تحميل المحتوى كمسودة للمراجعة. لم يُحفظ أو يُعتمد بعد.")
            }.onFailure { error ->
                onShowFeedback("رفض استيراد الدرس: ${error.message ?: "ملف غير صالح"}")
            }
        }
    }
    val canEditFormattedContent = studioTask !in setOf(
        TaskType.EDUCATIONAL_ACTIVITIES,
        TaskType.LESSON_TEXT,
        TaskType.SOURCE_QUESTIONS,
        TaskType.CONTENT_REVIEW
    )
    var lastResultSeen by remember(selectedLesson) { mutableStateOf(generatedResult) }

    // Switch seamlessly to Output tab when a new result arrives from generation
    LaunchedEffect(generatedResult) {
        if (generatedResult.isNotBlank() && generatedResult != lastResultSeen) {
            lastResultSeen = generatedResult
            workbenchTab = 1
        }
    }

    val interactiveActivityPreview = remember(studioTask, generatedResult, selectedLesson) {
        if (studioTask == TaskType.EDUCATIONAL_ACTIVITIES) {
            InteractiveActivityParser.parseStrictJson(generatedResult, selectedLesson?.title ?: "أنشطة الدرس")
        } else null
    }

    val activeBlueprint = remember(studioTask) { BookIndexPromptRegistry.blueprintFor(studioTask) }
    val activePromptTemplate = remember(promptTemplates, activePromptTemplateId, studioTask) {
        promptTemplates.firstOrNull { it.id == activePromptTemplateId && it.task == studioTask }
            ?: promptTemplates.firstOrNull { it.task == studioTask }
    }
    val selectedLessonBook = remember(selectedLesson, workspaceBooks, activeBook) {
        selectedLesson?.let { lesson ->
            workspaceBooks.firstOrNull { it.bookKey == lesson.bookKey }
                ?: activeBook?.takeIf { it.bookKey == lesson.bookKey }
        }
    }
    val lessonSourceRange = selectedLesson?.let { lesson ->
        LessonSourcePageRangeResolver.resolve(selectedLessonBook?.schemaVersion, lesson)
    }
    val lessonSourcePageCount = lessonSourceRange?.pageCount ?: 0
    val hasLessonPageRange = lessonSourceRange != null
    val taskDrafts = remember(lessonDrafts, studioTask) {
        lessonDrafts.filter { it.task == studioTask }
    }

    Column(modifier = modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .testTag("studio_screen_scroll"),
        contentPadding = PaddingValues(start = 15.dp, end = 15.dp, top = 8.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "studio_hero_deck") {
            StudioModernHeroCard(
                selectedLesson = selectedLesson,
                activeBook = activeBook,
                workspaceRootPath = workspaceRootPath,
                hasWorkspaceLessons = hasWorkspaceLessons,
                draftsCount = taskDrafts.size,
                curriculumGrades = curriculumGrades,
                curriculumSubjects = curriculumSubjects,
                onOpenLessonSwitcher = onOpenLessonSwitcher,
                onPreviewLessonPdf = activeBook?.sourcePdfPath?.let { pdf ->
                    {
                        val subjectDisplay = CurriculumDisplayFormatter.subjectDisplayName(
                            subjectKey = activeBook.subjectKey,
                            declaredName = activeBook.subjectName,
                            subjectNamesByKey = curriculumSubjects
                        )
                        val previewTitle = selectedLesson?.title ?: activeBook.title
                        onPreviewPdf(pdf, previewTitle, "$subjectDisplay • ${activeBook.title}")
                    }
                },
                onOpenStudentStudy = onOpenStudentStudy
            )
        }

        if (selectedLesson == null) {
            item(key = "studio_empty_state") {
                EduPanel(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = EduMint.copy(alpha = 0.4f),
                    borderColor = EduGreen.copy(alpha = 0.5f)
                ) {
                    Text(
                        text = "استوديو التوليد مستقل عن مسار التعلّم",
                        style = MaterialTheme.typography.titleMedium,
                        color = EduInk
                    )
                    Text(
                        text = "يمكنك اختيار أي كتاب أو درس مباشرة من هنا لتوليد الشروح وبنوك الأسئلة والأنشطة التفاعلية من صفحات الكتاب أو النص المحفوظ.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = EduMuted
                    )
                    Button(
                        onClick = if (hasWorkspaceLessons) onOpenLessonSwitcher else onBackToLibrary,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EduGreen, contentColor = EduWhite),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("studio_empty_pick_button")
                    ) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (hasWorkspaceLessons) "اختر درساً من هنا" else "استيراد كتاب من المكتبة",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        if (selectedLesson != null &&
            (studioGenerationMode == StudioGenerationMode.SINGLE_LESSON ||
                studioGenerationMode == StudioGenerationMode.SINGLE_LESSON_FULL_CONTENT)
        ) {
            item(key = "studio_readiness_strip") {
                StudioLessonReadinessStrip(
                    selectedLesson = selectedLesson,
                    activeTask = studioTask,
                    lessonDrafts = lessonDrafts,
                    lessonPackages = lessonPackages,
                    hasStoredLessonText = !currentLessonTextContent.isNullOrBlank(),
                    passQuizQuestionsCount = passQuizQuestionsCount,
                    eligibleUnlinkedPassQuizCount = eligibleUnlinkedPassQuizCount,
                    weakConceptsCount = weakLessonConcepts.size,
                    onLinkPassQuizQuestions = if (eligibleUnlinkedPassQuizCount > 0) onLinkPassQuizQuestions else null,
                    onOpenPassQuizInBank = onOpenPassQuizBank,
                    onSelectTask = { clickedTask ->
                        onSelectTask(clickedTask)
                        if (studioGenerationMode == StudioGenerationMode.SINGLE_LESSON_FULL_CONTENT) {
                            onStudioGenerationModeChange(StudioGenerationMode.SINGLE_LESSON)
                        }
                        if (workbenchTab == 1 && lessonDrafts.none { it.task == clickedTask }) {
                            workbenchTab = 0
                        }
                    }
                )
            }
        }

        if (isBusy) {
            item(key = "studio_live_generation_banner") {
                StudioLiveGenerationBanner(
                    isBusy = isBusy,
                    generationStage = generationStage,
                    generationProgressPercent = generationProgressPercent,
                    onCancelGeneration = onCancelGeneration
                )
            }
        }

        if (bulkGenerationSummary.isNotBlank()) {
            item(key = "studio_bulk_summary_banner") {
                StudioBulkSummaryBanner(
                    summary = bulkGenerationSummary,
                    onDismiss = onClearBulkGenerationSummary
                )
            }
        }

        item(key = "workbench_segmented_tabs") {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = EduWhite,
                border = BorderStroke(1.dp, EduLine),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    StudioSegmentTab(
                        label = "التكوين والتوليد",
                        selected = workbenchTab == 0,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            workbenchTab = 0
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "studio_tab_compose"
                    )
                    val outBadge = if (taskDrafts.isNotEmpty()) " (${taskDrafts.size})" else ""
                    StudioSegmentTab(
                        label = "الناتج والمسودات$outBadge",
                        selected = workbenchTab == 1,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            workbenchTab = 1
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "studio_tab_output"
                    )
                    val pkgBadge = if (lessonPackages.isNotEmpty()) " (${lessonPackages.size})" else ""
                    StudioSegmentTab(
                        label = "المصدر والحزم$pkgBadge",
                        selected = workbenchTab == 2,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            workbenchTab = 2
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "studio_tab_source"
                    )
                }
            }
        }

        item(key = "workbench_tab_body") {
            AnimatedContent(
                targetState = workbenchTab,
                label = "studio_workbench_content"
            ) { tab ->
                when (tab) {
                    0 -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        StudioGenerationControlPanel(
                            mode = studioGenerationMode,
                            operation = studioGenerationOperation,
                            books = workspaceBooks,
                            lessons = workspaceLessons,
                            selectedLesson = selectedLesson,
                            selectedBookKey = selectedBookKey.ifBlank { selectedLesson?.bookKey.orEmpty() },
                            curriculumSubjects = curriculumSubjects,
                            curriculumComponentsBySubject = curriculumComponentsBySubject,
                            onModeChange = onStudioGenerationModeChange,
                            onOperationChange = onStudioGenerationOperationChange,
                            onSelectBook = onSelectBulkBook
                        )

                        if (studioGenerationMode == StudioGenerationMode.SINGLE_LESSON) {
                        // Task Blueprint Carousel
                        EduPanel(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.studio_task_heading),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = EduInk,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = onOpenPromptSourcesDialog,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, EduPurple.copy(alpha = 0.45f)),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("studio_prompt_sources_button")
                                ) {
                                    Text(
                                        text = "المخططات والأوامر",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EduPurple,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            val draftCountsByTask = remember(lessonDrafts) {
                                lessonDrafts.groupingBy { it.task }.eachCount()
                            }
                            EduGroupedTaskSelector(
                                selectedTask = task,
                                draftCountsByTask = draftCountsByTask,
                                onSelectTask = { item ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectTask(item)
                                }
                            )

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = EduMint.copy(alpha = 0.35f),
                                border = BorderStroke(1.dp, EduGreen.copy(alpha = 0.22f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = activeBlueprint.titleAr,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = EduGreenDark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = { showAdvancedOptionsSheet = true },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("studio_blueprint_info_button")
                                    ) {
                                        Text(
                                            text = "معيار الخرج",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = EduGreenDark
                                        )
                                    }
                                }
                            }

                            StudioTaskTrackDifferentiationCard(task = studioTask)

                            if (studioTask == TaskType.QUESTIONS || studioTask == TaskType.EDUCATIONAL_ACTIVITIES) {
                                Text(
                                    text = if (studioTask == TaskType.EDUCATIONAL_ACTIVITIES) "عدد الأنشطة التعليمية المطلوبة" else stringResource(R.string.studio_question_count_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EduInk,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                    verticalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    listOf(3, 5, 10, 15, 20).forEach { count ->
                                        EduPill(
                                            text = if (studioTask == TaskType.EDUCATIONAL_ACTIVITIES) "$count أنشطة" else "$count أسئلة",
                                            active = questionCount == count,
                                            onClick = { onQuestionCountChange(count) },
                                            testTag = "question_count_$count"
                                        )
                                    }
                                }
                            }

                            if (studioTask == TaskType.QUESTIONS) {
                                Text(
                                    text = "إعدادات توليد الأسئلة",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EduInk,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                                QuestionGenerationOptions(
                                    questionCount = questionCount,
                                    selectedQuestionTypeIds = selectedQuestionTypeIds,
                                    questionLanguage = questionLanguage,
                                    questionDifficulty = questionDifficulty,
                                    onQuestionCountChange = onQuestionCountChange,
                                    onQuestionTypesChange = onQuestionTypesChange,
                                    onQuestionLanguageChange = onQuestionLanguageChange,
                                    onQuestionDifficultyChange = onQuestionDifficultyChange,
                                    showCountSelector = false,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                StudioQuestionConceptGroundingCard(
                                    approvedConcepts = approvedLessonConcepts,
                                    draftConcepts = draftLessonConcepts,
                                    allowExperimentalDrafts = allowExperimentalDraftConceptsForQuestions,
                                    onToggleExperimentalDrafts = onToggleExperimentalDraftConceptsForQuestions,
                                    onGoToConcepts = { onSelectTask(TaskType.CONCEPTS) }
                                )
                            }
                        }

                        if (selectedLesson != null) {
                            StudioSequentialPrerequisitesBanner(
                                activeTask = studioTask,
                                hasStoredLessonText = !currentLessonTextContent.isNullOrBlank(),
                                lessonDrafts = lessonDrafts,
                                approvedConceptsCount = approvedLessonConcepts.size,
                                onSelectTask = { missingTask ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectTask(missingTask)
                                }
                            )
                        }

                        if (selectedLesson != null &&
                            approvedLessonObjectives.isNotEmpty() &&
                            studioTask in setOf(
                                TaskType.QUESTIONS,
                                TaskType.ASSESSMENT,
                                TaskType.EDUCATIONAL_ACTIVITIES,
                                TaskType.INTERACTIVE_LESSON,
                                TaskType.EXPLANATION
                            )
                        ) {
                            com.example.ui.components.StudioApprovedObjectivesBloomCard(
                                objectives = approvedLessonObjectives,
                                onManageObjectives = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectTask(TaskType.OBJECTIVES)
                                }
                            )
                        }

                        if (selectedLesson != null &&
                            studioTask in setOf(
                                TaskType.QUESTIONS,
                                TaskType.SOURCE_QUESTIONS,
                                TaskType.ASSESSMENT,
                                TaskType.REMEDIATION,
                                TaskType.DIFFICULTY_ADAPTER
                            )
                        ) {
                            StudioPassQuizAndAdaptivePanel(
                                activeTask = studioTask,
                                passQuizQuestionsCount = passQuizQuestionsCount,
                                eligibleUnlinkedPassQuizCount = eligibleUnlinkedPassQuizCount,
                                reviewedQuestionsCountForLesson = reviewedQuestionsCountForLesson,
                                lessonQuizPassPercent = lessonQuizPassPercent,
                                weakLessonConcepts = weakLessonConcepts,
                                onLinkPassQuizQuestions = onLinkPassQuizQuestions,
                                onOpenPassQuizBank = onOpenPassQuizBank,
                                onJumpToTask = onSelectTask,
                                onGenerateConceptRemediation = onGenerateConceptRemediation
                            )
                        }

                        if (selectedLesson != null &&
                            studioTask in setOf(
                                TaskType.REMEDIATION,
                                TaskType.DIFFICULTY_ADAPTER,
                                TaskType.ASSESSMENT
                            )
                        ) {
                            RemediationAssessmentEvidenceCard(
                                activeTask = studioTask,
                                summary = remediationEvidenceSummary,
                                includeEvidence = if (studioTask == TaskType.REMEDIATION) true else includeAssessmentEvidenceForRemediation,
                                onToggleIncludeEvidence = onToggleIncludeAssessmentEvidenceForRemediation,
                                availableLearners = availableLearners,
                                activeLearner = activeLearner,
                                onSelectLearner = onSelectLearner
                            )
                        }

                        // Source & Readiness Panel
                        EduPanel(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.studio_source_label),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = EduInk
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val imagePageCount = lessonSourcePageCount
                                    if (imagePageCount > 0) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(Icons.Outlined.Image, contentDescription = null, tint = EduGreenDark, modifier = Modifier.size(14.dp))
                                            Text(
                                                text = "$imagePageCount صورة صفحة",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = EduGreenDark,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    Surface(shape = RoundedCornerShape(8.dp), color = EduFieldBg) {
                                        Text(
                                            text = "${sourceText.length} حرف",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EduMuted,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            if (selectedLesson != null && hasLessonPageRange) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(onClick = onToggleAttachPdfPages)
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = attachPdfPages,
                                        onCheckedChange = { onToggleAttachPdfPages() },
                                        colors = CheckboxDefaults.colors(checkedColor = EduGreen),
                                        modifier = Modifier.testTag("attach_lesson_images_checkbox")
                                    )
                                    Text(
                                        text = "إرفاق صفحات الدرس",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = EduInk
                                    )
                                }
                                if (attachPdfPages) {
                                    Text("طريقة إرفاق المصدر", style = MaterialTheme.typography.labelMedium, color = EduMuted)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (sourceAttachmentMode == "workspace_images") {
                                            Button(
                                                onClick = { onSourceAttachmentModeChange("workspace_images") },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .minimumInteractiveComponentSize()
                                            ) {
                                                Text("صور مباشرة")
                                            }
                                        } else {
                                            OutlinedButton(
                                                onClick = { onSourceAttachmentModeChange("workspace_images") },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .minimumInteractiveComponentSize()
                                            ) {
                                                Text("صور مباشرة")
                                            }
                                        }
                                        if (sourceAttachmentMode == "workspace_pdf") {
                                            Button(
                                                onClick = { onSourceAttachmentModeChange("workspace_pdf") },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .minimumInteractiveComponentSize()
                                            ) {
                                                Text("PDF مؤقت (Gemini)")
                                            }
                                        } else {
                                            OutlinedButton(
                                                onClick = { onSourceAttachmentModeChange("workspace_pdf") },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .minimumInteractiveComponentSize()
                                            ) {
                                                Text("PDF مؤقت (Gemini)")
                                            }
                                        }
                                    }
                                    Text(
                                        text = if (sourceAttachmentMode == "workspace_pdf") {
                                            "سيُنشأ ملف PDF مؤقت من صفحات الدرس المحددة بالترتيب ويُرسل إلى Gemini فقط."
                                        } else {
                                            "ستُرسل جميع صور الصفحات المحددة من مساحة العمل مباشرة دون إسقاط أي صفحة."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = EduMuted,
                                        modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 4.dp)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = EduSecurityBg,
                                        border = BorderStroke(1.dp, EduOrange.copy(alpha = 0.45f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                            .testTag("studio_pdf_privacy_notice_banner")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.Top,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.WarningAmber,
                                                contentDescription = null,
                                                tint = EduSecurityText,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = stringResource(R.string.studio_pdf_privacy_notice),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = EduSecurityText
                                            )
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = sourceText,
                                onValueChange = onSourceChange,
                                placeholder = {
                                    Text(
                                        text = stringResource(R.string.studio_source_placeholder),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = EduMuted
                                    )
                                },
                                minLines = 3,
                                maxLines = 7,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = EduFieldBg,
                                    unfocusedContainerColor = EduFieldBg,
                                    focusedBorderColor = EduGreen,
                                    unfocusedBorderColor = EduLine,
                                    focusedTextColor = EduInk,
                                    unfocusedTextColor = EduInk
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 90.dp)
                                    .testTag("source_input")
                            )

                            if (selectedLesson != null) {
                                StudioLessonTextIntakeBar(
                                    hasSourceText = sourceText.isNotBlank(),
                                    storedLessonText = currentLessonTextContent,
                                    onSaveSourceAsLessonText = { onSaveCurrentAsLessonText(false) },
                                    onLoadStoredLessonText = onUseStoredLessonTextAsSource
                                )
                            }

                            OutlinedButton(
                                onClick = { showAdvancedOptionsSheet = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("studio_advanced_options_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (promptTemplates.isNotEmpty()) {
                                        "قوالب التوجيه ومسرّعات الكتابة (${promptTemplates.size})"
                                    } else {
                                        "خيارات التوليد المتقدمة ومسرّعات الكتابة"
                                    },
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }

                            Text(
                                text = stringResource(R.string.studio_extra_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = EduInk,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                            OutlinedTextField(
                                value = extraInstructions,
                                onValueChange = onExtraChange,
                                placeholder = {
                                    Text(
                                        text = stringResource(R.string.studio_extra_placeholder),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = EduMuted
                                    )
                                },
                                minLines = 2,
                                maxLines = 5,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = EduFieldBg,
                                    unfocusedContainerColor = EduFieldBg,
                                    focusedBorderColor = EduGreen,
                                    unfocusedBorderColor = EduLine,
                                    focusedTextColor = EduInk,
                                    unfocusedTextColor = EduInk
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 74.dp)
                                    .testTag("extra_input")
                            )
                        }
                        } else if (studioGenerationMode == StudioGenerationMode.BULK_QUESTIONS) {
                            EduPanel(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("studio_bulk_questions_panel")
                            ) {
                                Text(
                                    text = "مسار توليد بنك الأسئلة للمادة",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = EduInk
                                )
                                Text(
                                    text = "يقرأ النظام نص كل درس محفوظ أو ملف PDF الخاص به تلقائياً، ويستخرج المفاهيم عند الحاجة لربط الأسئلة بها، ثم يحفظ مسودة بنك الأسئلة لكل درس.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EduMuted
                                )
                                Text(
                                    text = stringResource(R.string.studio_question_count_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EduInk
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                    verticalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    listOf(3, 5, 10, 15, 20).forEach { count ->
                                        EduPill(
                                            text = "$count أسئلة",
                                            active = questionCount == count,
                                            onClick = { onQuestionCountChange(count) },
                                            testTag = "question_count_$count"
                                        )
                                    }
                                }
                                QuestionGenerationOptions(
                                    questionCount = questionCount,
                                    selectedQuestionTypeIds = selectedQuestionTypeIds,
                                    questionLanguage = questionLanguage,
                                    questionDifficulty = questionDifficulty,
                                    onQuestionCountChange = onQuestionCountChange,
                                    onQuestionTypesChange = onQuestionTypesChange,
                                    onQuestionLanguageChange = onQuestionLanguageChange,
                                    onQuestionDifficultyChange = onQuestionDifficultyChange,
                                    showCountSelector = false,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        } else if (studioGenerationMode == StudioGenerationMode.SINGLE_LESSON_FULL_CONTENT) {
                            StudioSingleLessonFullContentPanel(
                                selectedLesson = selectedLesson,
                                lessonDrafts = lessonDrafts,
                                currentLessonTextContent = currentLessonTextContent,
                                lessonPackages = lessonPackages,
                                questionCount = questionCount,
                                operation = studioGenerationOperation,
                                isBusy = isBusy,
                                onQuestionCountChange = onQuestionCountChange,
                                onOpenStage = { stageTask ->
                                    onSelectTask(stageTask)
                                    onStudioGenerationModeChange(StudioGenerationMode.SINGLE_LESSON)
                                },
                                onGenerate = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onGenerate()
                                },
                                onCancelGeneration = onCancelGeneration
                            )
                        } else {
                            EduPanel(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("studio_bulk_full_panel")
                            ) {
                                Text(
                                    text = "مسار تجهيز كامل محتوى المادة",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = EduInk
                                )
                                Text(
                                    text = "يشغّل خط الإنتاج الآلي لجميع دروس المادة المحددة اعتماداً على PDF/النص المحفوظ لكل درس، ويحفظ جميع المخرجات كمسودات للمراجعة:",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EduMuted
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        "نص الدرس والمفاهيم",
                                        "الأهداف والمفردات",
                                        "الشرح والملخص والأمثلة",
                                        "أسئلة الكتاب وبنك AI",
                                        "الدرس والأنشطة التفاعلية",
                                        "التقييم والتقوية"
                                    ).forEach { stage ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = EduMint.copy(alpha = 0.55f),
                                            border = BorderStroke(1.dp, EduGreen.copy(alpha = 0.25f))
                                        ) {
                                            Text(
                                                text = stage,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = EduGreenDark,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "عدد الأسئلة لخطوة بنك الأسئلة: $questionCount أسئلة",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EduInk
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                    verticalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    listOf(3, 5, 10, 15, 20).forEach { count ->
                                        EduPill(
                                            text = "$count أسئلة",
                                            active = questionCount == count,
                                            onClick = { onQuestionCountChange(count) },
                                            testTag = "question_count_$count"
                                        )
                                    }
                                }
                            }
                        }

                        if (generatedResult.isNotBlank()) {
                            EduPanel(
                                modifier = Modifier.fillMaxWidth(),
                                containerColor = EduMint.copy(alpha = 0.5f),
                                borderColor = EduGreen
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "يوجد ناتج جاهز للمراجعة والتحرير",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = EduGreenDark
                                        )
                                        Text(
                                            text = displayGeneratedResult.take(110).replace('\n', ' '),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = EduInk,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { workbenchTab = 1 },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = EduGreen, contentColor = EduWhite),
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("studio_jump_output_button")
                                    ) {
                                        Text("فتح الناتج والمسودات", fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            clipboardScope.launch {
                                                clipboard.setClipEntry(
                                                    ClipEntry(ClipData.newPlainText("studio_output", generatedResult))
                                                )
                                            }
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onShowFeedback("تم نسخ الناتج إلى الحافظة")
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, EduGreen),
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = "نسخ", tint = EduGreenDark, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }

                    1 -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        EduPanel(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.studio_draft_heading),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = EduInk
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    EduPill(
                                        text = "معاينة",
                                        active = !formattedEditMode,
                                        onClick = { formattedEditMode = false }
                                    )
                                    if (canEditFormattedContent) {
                                        EduPill(
                                            text = "تحرير المحتوى",
                                            active = formattedEditMode,
                                            onClick = { formattedEditMode = true }
                                        )
                                    }
                                }
                            }

                            if (studioTask == TaskType.INTERACTIVE_LESSON) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { importLessonLauncher.launch(arrayOf("application/json", "text/json")) },
                                        enabled = selectedLesson != null && !isBusy,
                                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                                            .testTag("import_interactive_lesson_json")
                                    ) {
                                        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("استيراد درس تفاعلي")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val lesson = selectedLesson
                                            if (lesson == null) {
                                                onShowFeedback("اختر درساً قبل التصدير.")
                                            } else {
                                                runCatching {
                                                    val model = InteractiveLessonParser.parseStrictJson(generatedResult, allowedBookQuestionIds)
                                                        ?: error("الناتج الحالي لا يطابق مخطط الدرس التفاعلي.")
                                                    InteractiveLessonExchange.exportJson(
                                                        gradeKey = lesson.grade,
                                                        bookKey = lesson.bookKey,
                                                        unitKey = lesson.unitKey,
                                                        lessonKey = lesson.lessonKey,
                                                        lessonTitle = lesson.title,
                                                        content = model
                                                    )
                                                }.onSuccess { payload ->
                                                    pendingLessonExport = payload
                                                    exportLessonLauncher.launch("${lesson.lessonKey}_interactive_lesson.json")
                                                }.onFailure { error ->
                                                    onShowFeedback("تعذر تجهيز التصدير: ${error.message ?: "المحتوى غير صالح"}")
                                                }
                                            }
                                        },
                                        enabled = selectedLesson != null && generatedResult.isNotBlank() && !isBusy,
                                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                                            .testTag("export_interactive_lesson_json")
                                    ) {
                                        Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("تصدير ملف التفاعلي")
                                    }
                                }
                                Text(
                                    "الاستيراد يحمّل المحتوى في المحرر كمسودة فقط. راجع المحتوى ثم احفظ نسخة، ولا يتم الاعتماد إلا عبر إجراء الاعتماد المنفصل.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EduMuted
                                )
                            }

                            if (generatedResult.isBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = EduFieldBg,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "لا يوجد ناتج مفتوح حالياً. ولّد محتوى من تبويب التكوين أو اختر مسودة محفوظة بالأسفل.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = EduMuted
                                        )
                                        OutlinedButton(
                                            onClick = { workbenchTab = 0 },
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, EduGreen),
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Text("العودة إلى التكوين والتوليد", color = EduGreenDark)
                                        }
                                    }
                                }
                            } else {
                                if (formattedEditMode && canEditFormattedContent && studioTask == TaskType.QUESTIONS) {
                                    QuestionBankStructuredEditor(
                                        rawContent = generatedResult,
                                        onRawContentChange = onGeneratedResultChange
                                    )
                                } else if (formattedEditMode && canEditFormattedContent) {
                                    OutlinedTextField(
                                        value = if (studioTask == TaskType.INTERACTIVE_LESSON) generatedResult else displayGeneratedResult,
                                        onValueChange = onGeneratedResultChange,
                                        minLines = 8,
                                        maxLines = 22,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedContainerColor = EduFieldBg,
                                            unfocusedContainerColor = EduFieldBg,
                                            focusedBorderColor = EduGreen,
                                            unfocusedBorderColor = EduLine,
                                            focusedTextColor = EduInk,
                                            unfocusedTextColor = EduInk
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("formatted_draft_editor")
                                    )
                                } else {
                                    when {
                                        studioTask == TaskType.CONTENT_REVIEW -> {
                                            val report = remember(generatedResult) {
                                                ContentReviewReportPreviewParser.parse(generatedResult)
                                            }
                                            val reviewedDraft = report?.let { metadata ->
                                                lessonDrafts.firstOrNull {
                                                    it.id == metadata.reviewedDraftId &&
                                                        it.version == metadata.reviewedDraftVersion &&
                                                        it.task.id == metadata.reviewedTask
                                                }
                                            }
                                            if (report != null) {
                                                ContentReviewReportPreview(
                                                    model = report,
                                                    reviewedDraft = reviewedDraft,
                                                    onOpenReviewedDraft = { reviewedDraft?.let(onLoadDraft) }
                                                )
                                            } else {
                                                EduMarkdownReader(text = generatedResult)
                                            }
                                        }
                                        studioTask == TaskType.EDUCATIONAL_ACTIVITIES && interactiveActivityPreview != null ->
                                            InteractiveActivityFormattedPreview(interactiveActivityPreview)
                                        studioTask == TaskType.EDUCATIONAL_ACTIVITIES ->
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = EduFieldBg,
                                                border = BorderStroke(1.dp, EduOrange),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    "تعذر عرض النشاط بصيغته التفاعلية؛ لم تطابق الاستجابة مخطط النشاط المعتمد. يمكنك مراجعة المسودة أو إعادة التوليد.",
                                                    modifier = Modifier.padding(14.dp),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = EduInk
                                                )
                                            }
                                        else -> EduMarkdownReader(
                                            text = displayGeneratedResult,
                                            onSwitchToEdit = if (canEditFormattedContent) {
                                                { formattedEditMode = true }
                                            } else null
                                        )
                                    }
                                }

                                if (studioTask == TaskType.QUESTIONS && questionConceptCoverage != null) {
                                    StudioQuestionConceptCoverageCard(coverage = questionConceptCoverage)
                                }

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSaveEditedDraft()
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, EduGreen),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("save_edited_draft_button")
                                    ) {
                                        Icon(Icons.Outlined.Save, contentDescription = null, tint = EduGreenDark, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("حفظ كنسخة", color = EduGreenDark, style = MaterialTheme.typography.labelMedium)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            clipboardScope.launch {
                                                clipboard.setClipEntry(
                                                    ClipEntry(ClipData.newPlainText("studio_output", generatedResult))
                                                )
                                            }
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onShowFeedback("تم نسخ المحتوى إلى الحافظة")
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, EduLine),
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, tint = EduInk, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("نسخ", color = EduInk, style = MaterialTheme.typography.labelMedium)
                                    }
                                    if (studioTask == TaskType.QUESTIONS) {
                                    OutlinedButton(
                                        onClick = onSaveToQuestionBank,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, EduGreen),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("save_to_question_bank_button")
                                    ) {
                                        Icon(Icons.Outlined.Quiz, contentDescription = null, tint = EduGreenDark, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("اعتماد آخر مسودة محفوظة", color = EduGreenDark, style = MaterialTheme.typography.labelMedium)
                                    }
                                    }
                                    if (studioTask == TaskType.ASSESSMENT) {
                                        OutlinedButton(
                                            onClick = onOpenQuestionBankAssessments,
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, EduBlue),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("studio_open_qb_assessments_button")
                                        ) {
                                            Icon(Icons.Outlined.Quiz, contentDescription = null, tint = EduBlue, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("إدارة التقييمات في البنك", color = EduBlue, style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }

                                if (studioTask == TaskType.EDUCATIONAL_ACTIVITIES) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = {
                                                onLaunchInteractiveActivity(
                                                    generatedResult,
                                                    selectedLesson?.title ?: "أنشطة تعليمية"
                                                )
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = EduPurple, contentColor = EduWhite),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .minimumInteractiveComponentSize()
                                                .testTag("run_interactive_json_button")
                                        ) {
                                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("معاينة الأنشطة التعليمية", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                            if (studioTask == TaskType.EDUCATIONAL_ACTIVITIES) {
                                OutlinedButton(
                                    onClick = { onPublishInteractiveBundle(null) },
                                    enabled = !isBusy && selectedLesson != null,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, EduGreen),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("publish_interactive_bundle_button")
                                ) {
                                    Icon(Icons.Rounded.Publish, contentDescription = null, tint = EduGreenDark, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("بناء ونشر حزمة الأنشطة للطالب", color = EduGreenDark, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                }
                            }
                            val resolvedActiveDraft = remember(lessonDrafts, activeDraftId) {
                                if (activeDraftId.isNotBlank()) lessonDrafts.firstOrNull { it.id == activeDraftId } else null
                            }
                            val resolvedActiveDraftId = activeDraftId.ifBlank { resolvedActiveDraft?.id.orEmpty() }
                            val resolvedActiveDraftStatus = activeDraftStatus
                                ?: resolvedActiveDraft?.status?.let(DraftStatus::fromId)
                                ?: if (generatedResult.isNotBlank()) DraftStatus.DRAFT else null
                            if (studioTask != TaskType.CONTENT_REVIEW &&
                                (resolvedActiveDraftId.isNotBlank() || generatedResult.isNotBlank())
                            ) {
                                StudioPublishLifecycleBar(
                                    activeDraftId = resolvedActiveDraftId,
                                    status = resolvedActiveDraftStatus ?: DraftStatus.DRAFT,
                                    isBusy = isBusy,
                                    onApproveDraft = { id ->
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onApproveDraft(id)
                                    },
                                    onPublishDraft = { id ->
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onPublishDraft(id)
                                    }
                                )
                            }
                            if (studioTask == TaskType.CONTENT_REVIEW || taskDrafts.any { it.task == TaskType.CONTENT_REVIEW }) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = EduLilac.copy(alpha = 0.55f),
                                    border = BorderStroke(1.dp, EduPurple.copy(alpha = 0.35f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("content_review_readonly_notice")
                                ) {
                                    Text(
                                        text = "تقارير المراجعة بالذكاء الاصطناعي مخصصة للقراءة والتدقيق فقط؛ لا تُعتمد ولا تُنشر للطلاب.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = EduInk,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }

                        if (lessonDrafts.isNotEmpty()) {
                            var draftFilterMode by rememberSaveable(studioTask.id) { mutableStateOf("ACTIVE_TASK") }
                            val draftFilterOptions = remember(lessonDrafts, studioTask) {
                                buildList {
                                    add(
                                        EduDropdownOption(
                                            value = "ACTIVE_TASK",
                                            label = "مسودات المهمة الحالية (${studioTask.labelAr})",
                                            count = lessonDrafts.count { it.task == studioTask },
                                            testTag = "studio_draft_filter_ACTIVE"
                                        )
                                    )
                                    add(
                                        EduDropdownOption(
                                            value = "ALL",
                                            label = "جميع مسودات الدرس مجمّعة حسب المرحلة",
                                            count = lessonDrafts.size,
                                            testTag = "studio_draft_filter_ALL"
                                        )
                                    )
                                    TaskCategory.entries.sortedBy { it.sortOrder }.forEach { cat ->
                                        val count = lessonDrafts.count { it.task.category == cat }
                                        if (count > 0) {
                                            add(
                                                EduDropdownOption(
                                                    value = cat.id,
                                                    label = cat.labelAr,
                                                    count = count,
                                                    subtitle = cat.subtitleAr,
                                                    testTag = "studio_draft_filter_${cat.id}"
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                            val displayedDrafts = remember(lessonDrafts, draftFilterMode, studioTask) {
                                when (draftFilterMode) {
                                    "ACTIVE_TASK" -> lessonDrafts.filter { it.task == studioTask }
                                    "ALL" -> lessonDrafts
                                    else -> lessonDrafts.filter { it.task.category.id == draftFilterMode }
                                }
                            }
                            val groupedDrafts = remember(displayedDrafts) {
                                displayedDrafts
                                    .groupBy { it.task.category }
                                    .entries
                                    .sortedBy { it.key.sortOrder }
                            }
                            Text(
                                text = stringResource(R.string.studio_saved_drafts_heading),
                                style = MaterialTheme.typography.titleMedium,
                                color = EduInk,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                            EduOrderedFilterDropdown(
                                label = "تصفية المسودات حسب المهمة والمرحلة",
                                options = draftFilterOptions,
                                selectedValue = draftFilterMode,
                                onSelect = { draftFilterMode = it },
                                icon = Icons.Rounded.FilterList,
                                activeHighlight = draftFilterMode != "ACTIVE_TASK",
                                testTag = "studio_draft_task_filter_dropdown"
                            )
                            groupedDrafts.forEach { (category, categoryDrafts) ->
                                EduSectionHeader(
                                    title = category.labelAr,
                                    subtitle = category.subtitleAr,
                                    icon = category.icon(),
                                    trailing = {
                                        com.example.ui.components.EduStatusBadge(label = "${categoryDrafts.size}")
                                    }
                                )
                                categoryDrafts.forEach { draft ->
                                val statusEnum = DraftStatus.fromId(draft.status)
                                val isFinalized = statusEnum == DraftStatus.APPROVED || statusEnum == DraftStatus.PUBLISHED
                                val canApproveDraft = draft.task != TaskType.CONTENT_REVIEW && !isFinalized
                                EduPanel(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { onLoadDraft(draft) }
                                        .testTag("studio_draft_card_${draft.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isFinalized) EduMint else EduLilac
                                        ) {
                                            Text(
                                                text = "v${draft.version} • ${draft.task.labelAr}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isFinalized) EduGreenDark else EduPurple,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${draft.provider} • ${statusEnum.labelAr}",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = EduInk
                                            )
                                            if (draft.task == TaskType.REMEDIATION && draft.targetLearnerId.isNotBlank()) {
                                                val targetName = availableLearners
                                                    .firstOrNull { it.userId == draft.targetLearnerId }
                                                    ?.displayName ?: "متعلّم مخصّص"
                                                Text(
                                                    text = "مخصّص لـ: $targetName",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = EduPurple,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Text(
                                                text = draft.content.take(90).replace('\n', ' '),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = EduMuted,
                                                maxLines = 2
                                            )
                                        }
                                        if (draft.task == TaskType.EDUCATIONAL_ACTIVITIES) {
                                            IconButton(
                                                onClick = { onLaunchInteractiveActivity(draft.content, draft.title) },
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.PlayArrow,
                                                    contentDescription = "معاينة الأنشطة التعليمية",
                                                    tint = EduPurple
                                                )
                                            }
                                        }
                                            if (canApproveDraft) {
                                                IconButton(
                                                    onClick = {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        onApproveDraft(draft.id)
                                                    },
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("approve_draft_${draft.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.CheckCircle,
                                                        contentDescription = "اعتماد المسودة",
                                                        tint = EduGreenDark
                                                    )
                                                }
                                            }
                                            if (draft.task != TaskType.CONTENT_REVIEW && statusEnum != DraftStatus.PUBLISHED) {
                                                IconButton(
                                                    onClick = {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        onPublishDraft(draft.id)
                                                    },
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("publish_draft_${draft.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Publish,
                                                        contentDescription = "نشر للطالب",
                                                        tint = EduPurple
                                                    )
                                                }
                                            }
                                            IconButton(
                                                onClick = { onDeleteDraft(draft.id) },
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.DeleteOutline,
                                                    contentDescription = "حذف المسودة",
                                                    tint = EduRed
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (cloudDraftsState is SyncUiState.Success) {
                            val matchingCloudDrafts = cloudDraftsState.data.filter { cd ->
                                selectedLesson == null || (cd.bookKey == selectedLesson.bookKey && cd.lessonKey == selectedLesson.lessonKey)
                            }.take(6)
                            if (matchingCloudDrafts.isNotEmpty()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(top = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CloudDone,
                                        contentDescription = null,
                                        tint = EduGreenDark,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "المسودات السحابية المتزامنة",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = EduInk
                                    )
                                }
                                matchingCloudDrafts.forEach { cd ->
                                    val cdStatus = cd.statusOrDefault()
                                    val isCdFinalized = cdStatus == DraftStatus.APPROVED || cdStatus == DraftStatus.PUBLISHED
                                    val canApproveCloud = cd.taskTypeOrDefault() != TaskType.CONTENT_REVIEW && !isCdFinalized
                                    EduPanel(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable { onLoadCloudDraft(cd) }
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (isCdFinalized) EduMint else EduLilac
                                            ) {
                                                Text(
                                                    text = "سحابة v${cd.version} • ${cd.taskTypeOrDefault().labelAr}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isCdFinalized) EduGreenDark else EduPurple,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${cd.title} • ${cd.provider} • ${cdStatus.labelAr}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = EduInk
                                                )
                                                Text(
                                                    text = cd.content.take(90).replace('\n', ' '),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = EduMuted,
                                                    maxLines = 2
                                                )
                                            }
                                            if (canApproveCloud) {
                                                IconButton(
                                                    onClick = { onApproveCloudDraft(cd) },
                                                    modifier = Modifier.minimumInteractiveComponentSize()
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.CheckCircle,
                                                        contentDescription = "اعتماد المسودة السحابية",
                                                        tint = EduGreenDark
                                                    )
                                                }
                                            }
                                            IconButton(
                                                onClick = { onDeleteCloudDraft(cd) },
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.DeleteOutline,
                                                    contentDescription = "حذف المسودة السحابية",
                                                    tint = EduRed
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else if (cloudDraftsState is SyncUiState.Error) {
                            EduPanel(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "تنبيه المزامنة السحابية: ${cloudDraftsState.message}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EduRed
                                )
                            }
                        }
                    }

                    else -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (showInlinePdf && selectedLesson != null) {
                            val lessonImagePaths = remember(activeBook, selectedLesson) {
                                resolveLessonImagePaths(activeBook, selectedLesson)
                            }
                            if (lessonImagePaths.isNotEmpty()) {
                                LessonPageImageViewer(
                                    workspaceRoot = selectedLesson.rootPath,
                                    imageRelativePaths = lessonImagePaths,
                                    title = selectedLesson.title
                                )
                            }
                        }

                        if (selectedLesson != null) {
                            val lessonKeyId = "${selectedLesson.bookKey}_${selectedLesson.unitKey}_${selectedLesson.lessonKey}"
                            var noteDraft by remember(lessonKeyId, teacherNote?.noteText) {
                                mutableStateOf(teacherNote?.noteText.orEmpty())
                            }
                            var isBookmarked by remember(lessonKeyId, teacherNote?.bookmarked) {
                                mutableStateOf(teacherNote?.bookmarked == true)
                            }
                            EduPanel(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "ملاحظات المعلم وإشارة مرجعية",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = EduInk
                                    )
                                    IconButton(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            val next = !isBookmarked
                                            isBookmarked = next
                                            onSaveTeacherNote(noteDraft, next)
                                        },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("studio_bookmark_button")
                                    ) {
                                        Icon(
                                            imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                            contentDescription = if (isBookmarked) "إزالة الإشارة المرجعية" else "إضافة إشارة مرجعية",
                                            tint = if (isBookmarked) EduOrange else EduMuted
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = noteDraft,
                                    onValueChange = { noteDraft = it },
                                    placeholder = { Text("دوّن ملاحظات التدريس أو نقاط التركيز لهذا الدرس...") },
                                    minLines = 2,
                                    maxLines = 4,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = EduFieldBg,
                                        unfocusedContainerColor = EduFieldBg,
                                        focusedBorderColor = EduGreen,
                                        unfocusedBorderColor = EduLine
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("teacher_note_input")
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSaveTeacherNote(noteDraft, isBookmarked)
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, EduGreen),
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("save_teacher_note_button")
                                    ) {
                                        Text("حفظ الملاحظة والإشارة", color = EduGreenDark, style = MaterialTheme.typography.labelMedium)
                                    }
                                    if (teacherNote != null && (teacherNote.noteText.isNotBlank() || teacherNote.bookmarked)) {
                                        OutlinedButton(
                                            onClick = {
                                                noteDraft = ""
                                                isBookmarked = false
                                                onDeleteTeacherNote()
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, EduRed.copy(alpha = 0.55f)),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("delete_teacher_note_button")
                                        ) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = EduRed, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("حذف", color = EduRed, style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }

                        if (!currentLessonTextContent.isNullOrBlank() || currentLessonTextRecord != null) {
                            val record = currentLessonTextRecord
                            val previewText = currentLessonTextContent ?: record?.content.orEmpty()
                            val missingPagesList = remember(record?.missingPagesJson) {
                                decodeStudioStringListJson(record?.missingPagesJson)
                            }
                            val warningsList = remember(record?.warningsJson) {
                                decodeStudioStringListJson(record?.warningsJson)
                            }
                            val extractionStatus = record?.extractionStatusEnum()
                            val syncStatus = record?.syncStatusEnum()
                            EduPanel(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("stored_lesson_text_status_panel")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "نص الدرس المحفوظ",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (record != null) {
                                        Text(
                                            text = "الإصدار ${record.version}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (record != null) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        val (extLabel, extBg, extFg) = when (extractionStatus) {
                                            LessonTextExtractionStatus.COMPLETE -> Triple(
                                                "استخراج مكتمل",
                                                MaterialTheme.colorScheme.primaryContainer,
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                            LessonTextExtractionStatus.PARTIAL -> Triple(
                                                "استخراج جزئي",
                                                MaterialTheme.colorScheme.tertiaryContainer,
                                                MaterialTheme.colorScheme.onTertiaryContainer
                                            )
                                            LessonTextExtractionStatus.FAILED -> Triple(
                                                "فشل الاستخراج",
                                                MaterialTheme.colorScheme.errorContainer,
                                                MaterialTheme.colorScheme.onErrorContainer
                                            )
                                            LessonTextExtractionStatus.MANUAL, null -> Triple(
                                                "إدخال يدوي",
                                                MaterialTheme.colorScheme.secondaryContainer,
                                                MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                        Surface(
                                            color = extBg,
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.testTag("lesson_text_extraction_status_badge")
                                        ) {
                                            Text(
                                                text = extLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = extFg,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.testTag("lesson_text_chunk_count_badge")
                                        ) {
                                            Text(
                                                text = "${record.chunkCount.coerceAtLeast(1)} مقطع",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                        val syncBadge = when (syncStatus) {
                                            LessonTextSyncStatus.SYNCED -> LessonTextSyncBadgeSpec(
                                                label = "متزامن سحابياً",
                                                icon = Icons.Rounded.CloudDone,
                                                background = MaterialTheme.colorScheme.primaryContainer,
                                                foreground = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                            LessonTextSyncStatus.PENDING_UPLOAD -> LessonTextSyncBadgeSpec(
                                                label = "بانتظار المزامنة",
                                                icon = Icons.Rounded.Sync,
                                                background = MaterialTheme.colorScheme.tertiaryContainer,
                                                foreground = MaterialTheme.colorScheme.onTertiaryContainer
                                            )
                                            LessonTextSyncStatus.CONFLICT -> LessonTextSyncBadgeSpec(
                                                label = "تعارض نسخ",
                                                icon = Icons.Rounded.WarningAmber,
                                                background = MaterialTheme.colorScheme.errorContainer,
                                                foreground = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                            LessonTextSyncStatus.FAILED -> LessonTextSyncBadgeSpec(
                                                label = "فشلت المزامنة",
                                                icon = Icons.Rounded.ErrorOutline,
                                                background = MaterialTheme.colorScheme.errorContainer,
                                                foreground = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                            LessonTextSyncStatus.LOCAL_ONLY, null -> LessonTextSyncBadgeSpec(
                                                label = "محلي فقط",
                                                icon = Icons.Rounded.CloudOff,
                                                background = MaterialTheme.colorScheme.surfaceVariant,
                                                foreground = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Surface(
                                            color = syncBadge.background,
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.testTag("lesson_text_sync_status_badge")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = syncBadge.icon,
                                                    contentDescription = null,
                                                    tint = syncBadge.foreground,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = syncBadge.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = syncBadge.foreground
                                                )
                                            }
                                        }
                                    }
                                    if (!record.syncError.isNullOrBlank()) {
                                        Text(
                                            text = "سبب خطأ المزامنة: ${record.syncError}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.testTag("lesson_text_sync_error")
                                        )
                                    }
                                    if (missingPagesList.isNotEmpty()) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("lesson_text_missing_pages_banner")
                                        ) {
                                            Text(
                                                text = "صفحات غير مقروءة أو مفقودة: ${missingPagesList.joinToString("، ")}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                    if (warningsList.isNotEmpty()) {
                                        Text(
                                            text = "تنبيهات: ${warningsList.joinToString(" • ")}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (previewText.isNotBlank()) {
                                    Text(
                                        text = previewText.take(260),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 4,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = onUseStoredLessonTextAsSource,
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Text("استخدام النص المحفوظ كمصدر")
                                    }
                                    OutlinedButton(
                                        onClick = onReextractLessonTextFromImages,
                                        enabled = !isBusy,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("reextract_lesson_text_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("إعادة الاستخراج من الصور")
                                    }
                                    OutlinedButton(
                                        onClick = onDeleteStoredLessonText,
                                        border = BorderStroke(1.dp, EduRed.copy(alpha = 0.55f)),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("delete_stored_lesson_text_button")
                                    ) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = EduRed, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("حذف النص", color = EduRed)
                                    }
                                }
                            }
                        }
                        val outputSupportsLessonText = studioTask in setOf(
                            TaskType.EXPLANATION,
                            TaskType.SUMMARY,
                            TaskType.OBJECTIVES,
                            TaskType.VOCABULARY,
                            TaskType.WORKED_EXAMPLES,
                            TaskType.LESSON_REVIEW,
                            TaskType.DIFFICULTY_ADAPTER,
                            TaskType.LESSON_TEXT
                        )
                        val canSaveOutputAsLessonText = generatedResult.isNotBlank() && outputSupportsLessonText
                        val canSaveSourceAsLessonText = sourceText.isNotBlank()
                        if (selectedLesson != null && (canSaveOutputAsLessonText || canSaveSourceAsLessonText)) {
                            EduPanel(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("studio_lesson_text_management_panel")
                            ) {
                                Text("إدارة نص الدرس المرجعي", style = MaterialTheme.typography.titleMedium, color = EduInk)
                                Text(
                                    "ثبّت مرجع نص الدرس المعتمد في قاعدة البيانات من النص المدخل أو من الناتج المراجع؛ يُستخدم هذا المرجع لاحقاً لتوليد الشرح التفاعلي والعلاج وبنك الأسئلة.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EduMuted
                                )
                                if (canSaveOutputAsLessonText) {
                                    Button(
                                        onClick = { onSaveCurrentAsLessonText(true) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                            .testTag("studio_save_output_lesson_text_button")
                                    ) { Text("حفظ الناتج كنص للدرس") }
                                }
                                if (canSaveSourceAsLessonText) {
                                    OutlinedButton(
                                        onClick = { onSaveCurrentAsLessonText(false) },
                                        border = BorderStroke(1.dp, EduGreen.copy(alpha = 0.65f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                            .testTag("studio_save_source_lesson_text_button")
                                    ) { Text("حفظ نص المصدر كنص للدرس", color = EduGreenDark, fontWeight = FontWeight.Bold) }
                                }
                            }
                        }

                        EduPanel(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = stringResource(R.string.package_section_heading),
                                style = MaterialTheme.typography.titleMedium,
                                color = EduInk
                            )
                            Text(
                                text = stringResource(R.string.package_section_sub),
                                style = MaterialTheme.typography.bodySmall,
                                color = EduMuted
                            )
                            OutlinedTextField(
                                value = packageSourcePages,
                                onValueChange = onPackageSourcePagesChange,
                                label = {
                                    Text(
                                        text = stringResource(R.string.package_source_pages_label),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = EduMuted
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = EduFieldBg,
                                    unfocusedContainerColor = EduFieldBg,
                                    focusedBorderColor = EduGreen,
                                    unfocusedBorderColor = EduLine,
                                    focusedTextColor = EduInk,
                                    unfocusedTextColor = EduInk
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("package_pages_input")
                            )
                            Button(
                                onClick = onPickInteractivePackage,
                                enabled = !isBusy && selectedLesson != null,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EduGreen,
                                    contentColor = EduWhite
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("upload_interactive_package_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.UploadFile,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.package_upload_cta),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (lessonPackages.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.package_versions_heading),
                                style = MaterialTheme.typography.titleMedium,
                                color = EduInk
                            )
                            lessonPackages.forEach { pkg ->
                                InteractivePackageVersionCard(
                                    pkg = pkg,
                                    onPreviewTeacher = { onPreviewPackage(pkg, false) },
                                    onPreviewStudent = { onPreviewPackage(pkg, true) },
                                    onPublish = { onPublishPackage(pkg) },
                                    onDelete = { onDeletePackage(pkg) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    if (workbenchTab == 0) {
        Surface(
            color = EduWhite,
            shadowElevation = 6.dp,
            border = BorderStroke(1.dp, EduLine),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("studio_sticky_generate_bar")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (activeGenerationSourceLabel.isNotBlank() || pendingSyncCount > 0) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (activeGenerationSourceLabel.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.testTag("active_generation_source_chip")
                            ) {
                                Text(
                                    text = "المصدر الفعلي: $activeGenerationSourceLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                        if (pendingSyncCount > 0) {
                            OutlinedButton(
                                onClick = onSyncPendingCloud,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("pending_sync_retry_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Sync,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "بانتظار المزامنة ($pendingSyncCount)",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
                StudioGenerateActionButtons(
                    mode = studioGenerationMode,
                    operation = studioGenerationOperation,
                    isBusy = isBusy,
                    onGenerate = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onGenerate()
                    },
                    onCancelGeneration = onCancelGeneration
                )
            }
        }
    }
    }

    if (showAdvancedOptionsSheet) {
        val advancedSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAdvancedOptionsSheet = false },
            sheetState = advancedSheetState,
            containerColor = EduWhite,
            modifier = Modifier.testTag("studio_advanced_options_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "قوالب التوجيه والخيارات المتقدمة",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = EduInk
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EduMint.copy(alpha = 0.42f),
                    border = BorderStroke(1.dp, EduGreen.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = activeBlueprint.titleAr,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = EduGreenDark
                        )
                        Text(
                            text = "معيار الخرج: ${activeBlueprint.outputContract}",
                            style = MaterialTheme.typography.bodySmall,
                            color = EduInk
                        )
                    }
                }
                HorizontalDivider(color = EduLine)
                Text(
                    text = "مسرّعات سريعة للتعليمات الإضافية",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = EduInk
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "أمثلة من واقع الطالب",
                        "ربط صريح برقم الصفحة",
                        "تنظيم في نقاط مرقمة"
                    ).forEach { chip ->
                        EduPill(
                            text = "+ $chip",
                            active = extraInstructions.contains(chip),
                            onClick = {
                                val updated = if (extraInstructions.contains(chip)) {
                                    extraInstructions
                                } else if (extraInstructions.isBlank()) {
                                    chip
                                } else {
                                    "$extraInstructions\n• $chip"
                                }
                                onExtraChange(updated)
                            }
                        )
                    }
                }
                if (promptTemplates.isNotEmpty()) {
                    HorizontalDivider(color = EduLine)
                    Text(
                        text = "قوالب التوجيه الجاهزة",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = EduInk
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        promptTemplates.forEach { tpl ->
                            EduPill(
                                text = tpl.title,
                                active = task == tpl.task && extraInstructions.contains(tpl.instructions),
                                onClick = {
                                    onApplyPromptTemplate(tpl)
                                    showAdvancedOptionsSheet = false
                                },
                                testTag = "template_pill_${tpl.id}"
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = { showAdvancedOptionsSheet = false },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                ) {
                    Text("تم")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RemediationAssessmentEvidenceCard(
    activeTask: TaskType,
    summary: RemediationEvidenceSummary,
    includeEvidence: Boolean,
    onToggleIncludeEvidence: () -> Unit,
    availableLearners: List<LearnerProfile>,
    activeLearner: LearnerProfile,
    onSelectLearner: (String) -> Unit
) {
    var previewExpanded by remember { mutableStateOf(false) }
    val isMandatoryForRemediation = activeTask == TaskType.REMEDIATION
    val effectiveIncludeEvidence = if (isMandatoryForRemediation) true else includeEvidence

    EduPanel(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("studio_remediation_evidence_card"),
        containerColor = if (effectiveIncludeEvidence && summary.hasEvidence) EduSecurityBg else EduFieldBg,
        borderColor = if (effectiveIncludeEvidence && summary.hasEvidence) EduOrange.copy(alpha = 0.55f) else EduLine,
        accentColor = if (effectiveIncludeEvidence) EduOrange else EduMuted
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Psychology,
                    contentDescription = null,
                    tint = if (effectiveIncludeEvidence) EduSecurityText else EduMuted,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = if (isMandatoryForRemediation) {
                            "نتائج تقييم المتعلّم المجهّلة (أساس التقوية)"
                        } else {
                            "أدلة التقييم المجهّلة لدعم التخصيص"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = EduInk,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = when {
                            isMandatoryForRemediation -> "إلزامي • يُبنى درس التقوية حصرياً وفق أخطاء المتعلّم وتقييماته"
                            effectiveIncludeEvidence -> "مفعّل • تُحقن مؤشرات الأداء والأخطاء مع التوليد"
                            else -> "متوقف • سيُبنى المحتوى على نص الدرس العام فقط"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = EduMuted
                    )
                }
            }
            if (isMandatoryForRemediation) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = EduMint,
                    border = BorderStroke(1.dp, EduGreen.copy(alpha = 0.6f)),
                    modifier = Modifier.testTag("studio_remediation_evidence_mandatory_badge")
                ) {
                    Text(
                        text = "إلزامي للتقوية",
                        style = MaterialTheme.typography.labelSmall,
                        color = EduGreenDark,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            } else {
                Switch(
                    checked = effectiveIncludeEvidence,
                    onCheckedChange = { onToggleIncludeEvidence() },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = EduWhite,
                        checkedTrackColor = EduGreen
                    ),
                    modifier = Modifier.testTag("toggle_remediation_assessment_evidence")
                )
            }
        }

        if (isMandatoryForRemediation && availableLearners.isNotEmpty()) {
            val learnerOptions = remember(availableLearners) {
                availableLearners.map { learner ->
                    EduDropdownOption(
                        value = learner.userId,
                        label = learner.displayName,
                        testTag = "studio_remediation_learner_${learner.userId}"
                    )
                }
            }
            if (availableLearners.size > 1) {
                EduOrderedFilterDropdown(
                    label = "المتعلّم المستهدف (تخصيص محلي لنتائج التقييم)",
                    options = learnerOptions,
                    selectedValue = activeLearner.userId,
                    onSelect = onSelectLearner,
                    activeHighlight = true,
                    testTag = "studio_remediation_learner_dropdown"
                )
            } else {
                Text(
                    text = "المتعلّم المستهدف محلياً: ${activeLearner.displayName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = EduInk,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag("studio_remediation_learner_label")
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(999.dp),
            color = EduSecurityBg,
            border = BorderStroke(1.dp, EduOrange.copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = EduSecurityText,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "بيانات مجهّلة الهوية — بدون إرسال أسماء أو معرفات الطلبة لمزود الذكاء الاصطناعي",
                    style = MaterialTheme.typography.labelSmall,
                    color = EduSecurityText,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (isMandatoryForRemediation && !summary.hasEvidence) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = EduOrange.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, EduOrange.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("studio_remediation_missing_evidence_notice")
            ) {
                Text(
                    text = "لا توجد نتائج تقييم أو أخطاء مسجّلة للمتعلّم «${activeLearner.displayName}» في هذا الدرس بعد؛ لا يمكن توليد درس تقوية عام بدون تقييم مسبق.",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduInk,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            RemediationMetricChip(
                label = "مفاهيم ضعيفة: ${summary.weakConceptsCount}",
                highlight = summary.weakConceptsCount > 0
            )
            RemediationMetricChip(
                label = "تقييمات محللة: ${summary.assessmentsAnalyzedCount}",
                highlight = summary.assessmentsAnalyzedCount > 0
            )
            if (summary.failedAssessmentsCount > 0) {
                RemediationMetricChip(
                    label = "تقييمات تحتاج دعماً: ${summary.failedAssessmentsCount}",
                    highlight = true
                )
            }
            if (summary.teacherFeedbackCount > 0) {
                RemediationMetricChip(
                    label = "ملاحظات مصححين: ${summary.teacherFeedbackCount}",
                    highlight = true
                )
            }
        }

        if (summary.weakConceptTitles.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                summary.weakConceptTitles.take(5).forEach { conceptTitle ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = EduWhite,
                        border = BorderStroke(1.dp, EduOrange.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = conceptTitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = EduInk,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        if (summary.previewText.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .minimumInteractiveComponentSize()
                    .clickable { previewExpanded = !previewExpanded }
                    .testTag("remediation_evidence_preview_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (previewExpanded) "إخفاء معاينة الملخص المجهّل المرسل للتوليد" else "معاينة الملخص المجهّل المرسل مع الموجه",
                    style = MaterialTheme.typography.labelMedium,
                    color = EduGreenDark,
                    fontWeight = FontWeight.Bold
                )
                Icon(
                    imageVector = if (previewExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (previewExpanded) "طي المعاينة" else "توسيع المعاينة",
                    tint = EduGreenDark
                )
            }
            AnimatedVisibility(visible = previewExpanded) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = EduWhite,
                    border = BorderStroke(1.dp, EduLine),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("remediation_evidence_preview_text")
                ) {
                    Text(
                        text = summary.previewText,
                        style = MaterialTheme.typography.bodySmall,
                        color = EduInk,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun RemediationMetricChip(
    label: String,
    highlight: Boolean
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (highlight) EduWhite else EduBg,
        border = BorderStroke(1.dp, if (highlight) EduOrange.copy(alpha = 0.45f) else EduLine)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (highlight) EduSecurityText else EduMuted,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudioPublishLifecycleBar(
    activeDraftId: String,
    status: DraftStatus,
    isBusy: Boolean,
    onApproveDraft: (String) -> Unit,
    onPublishDraft: (String) -> Unit
) {
    val currentStageIndex = when (status) {
        DraftStatus.DRAFT, DraftStatus.ARCHIVED -> 0
        DraftStatus.APPROVED -> 1
        DraftStatus.PUBLISHED -> 2
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (status == DraftStatus.PUBLISHED) EduMint.copy(alpha = 0.45f) else EduFieldBg,
        border = BorderStroke(1.dp, if (status == DraftStatus.PUBLISHED) EduGreen else EduLine),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("studio_publish_lifecycle_bar")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (status == DraftStatus.PUBLISHED) Icons.Rounded.Verified else Icons.Rounded.Publish,
                        contentDescription = null,
                        tint = if (status == DraftStatus.PUBLISHED) EduGreenDark else EduPurple,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "دورة اعتماد ونشر المحتوى",
                        style = MaterialTheme.typography.labelLarge,
                        color = EduInk,
                        fontWeight = FontWeight.Bold
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (status == DraftStatus.PUBLISHED) EduGreen else EduLilac
                ) {
                    Text(
                        text = status.labelAr,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (status == DraftStatus.PUBLISHED) EduWhite else EduPurple,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("مسودة", "معتمد", "منشور للطالب").forEachIndexed { index, stageLabel ->
                    val reached = index <= currentStageIndex
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = when {
                            index == 2 && reached -> EduGreen
                            reached -> EduMint
                            else -> EduWhite
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (reached) EduGreen else EduLine
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (reached && index < 2 || (index == 2 && reached)) "$stageLabel ✓" else stageLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    index == 2 && reached -> EduWhite
                                    reached -> EduGreenDark
                                    else -> EduMuted
                                },
                                fontWeight = if (reached) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (activeDraftId.isNotBlank()) {
                when (status) {
                    DraftStatus.DRAFT -> {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onApproveDraft(activeDraftId) },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, EduGreen),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("lifecycle_approve_active_draft_button")
                            ) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = EduGreenDark, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("اعتماد المسودة", color = EduGreenDark, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { onPublishDraft(activeDraftId) },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = EduPurple, contentColor = EduWhite),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("publish_active_draft_button")
                            ) {
                                Icon(Icons.Rounded.Publish, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("نشر للطالب", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    DraftStatus.APPROVED -> {
                        Button(
                            onClick = { onPublishDraft(activeDraftId) },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EduPurple, contentColor = EduWhite),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("publish_active_draft_button")
                        ) {
                            Icon(Icons.Rounded.Publish, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("نشر للطالب لإتاحته في مسار التعلّم", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                    DraftStatus.PUBLISHED -> {
                        Text(
                            text = "هذا المحتوى منشور ومتاح الآن في نافذة دراسة الطالب.",
                            style = MaterialTheme.typography.bodySmall,
                            color = EduGreenDark,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    DraftStatus.ARCHIVED -> {
                        Text(
                            text = "هذه النسخة مؤرشفة؛ احفظ نسخة جديدة لاعتمادها ونشرها للطالب.",
                            style = MaterialTheme.typography.bodySmall,
                            color = EduMuted
                        )
                    }
                }
            } else {
                Text(
                    text = "احفظ المحتوى كنسخة أولاً لتفعيل خطوات الاعتماد والنشر للطالب.",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduMuted
                )
            }
        }
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudioModernHeroCard(
    selectedLesson: LessonRef?,
    activeBook: BookRef?,
    workspaceRootPath: String?,
    hasWorkspaceLessons: Boolean,
    draftsCount: Int,
    curriculumGrades: Map<String, String> = emptyMap(),
    curriculumSubjects: Map<String, String> = emptyMap(),
    onOpenLessonSwitcher: () -> Unit,
    onPreviewLessonPdf: (() -> Unit)?,
    onOpenStudentStudy: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = EduGreenDark
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            com.example.ui.theme.EduSlateDark,
                            EduGreenDark,
                            EduGreen
                        )
                    )
                )
        ) {
            com.example.ui.components.EduTechnicalHeroBackdrop(
                modifier = Modifier.matchParentSize(),
                gridColor = EduWhite.copy(alpha = 0.055f),
                arcColor = com.example.ui.theme.EduTealGlow.copy(alpha = 0.16f)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BookCoverImage(
                        coverPath = activeBook?.coverPath,
                        workspaceRootPath = workspaceRootPath,
                        bookTitle = selectedLesson?.bookTitle ?: activeBook?.title ?: "استوديو الإعداد",
                        subjectKey = selectedLesson?.subjectKey ?: activeBook?.subjectKey ?: "AI",
                        cornerRadius = 11.dp,
                        targetWidthPx = 220,
                        modifier = Modifier.size(width = 56.dp, height = 76.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.studio_kicker),
                            style = MaterialTheme.typography.labelSmall,
                            color = EduHeroKicker
                        )
                        Text(
                            text = stringResource(R.string.studio_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = EduWhite
                        )
                        Text(
                            text = selectedLesson?.title ?: stringResource(R.string.studio_pick_lesson),
                            style = MaterialTheme.typography.bodyMedium,
                            color = EduYellow,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (selectedLesson != null) {
                            val pageLabel = selectedLesson.pageRange?.takeIf { it.isNotBlank() }
                                ?: selectedLesson.printedPageRange?.takeIf { it.isNotBlank() }
                            val localizedGrade = CurriculumDisplayFormatter.gradeDisplayName(
                                gradeKey = selectedLesson.grade,
                                gradeNamesByKey = curriculumGrades
                            )
                            val localizedSubject = CurriculumDisplayFormatter.subjectDisplayName(
                                subjectKey = selectedLesson.subjectKey,
                                declaredName = activeBook?.subjectName,
                                subjectNamesByKey = curriculumSubjects
                            )
                            Text(
                                text = "$localizedGrade • $localizedSubject • ${selectedLesson.bookTitle} • ${selectedLesson.unitTitle}" +
                                    (pageLabel?.let { " • ص $it" } ?: "") +
                                    " • $draftsCount مسودة",
                                style = MaterialTheme.typography.bodySmall,
                                color = EduHeroSub,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (hasWorkspaceLessons) {
                        Button(
                            onClick = onOpenLessonSwitcher,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EduYellow,
                                contentColor = EduInk
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("studio_switch_lesson_button")
                        ) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("تبديل الدرس", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    if (onPreviewLessonPdf != null) {
                        OutlinedButton(
                            onClick = onPreviewLessonPdf,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, EduWhite.copy(alpha = 0.45f)),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = EduWhite, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("عرض PDF", style = MaterialTheme.typography.labelMedium, color = EduWhite)
                        }
                    }
                    if (selectedLesson != null) {
                        OutlinedButton(
                            onClick = onOpenStudentStudy,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, EduWhite.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("studio_student_study_button")
                        ) {
                            Icon(Icons.Rounded.School, contentDescription = null, tint = EduWhite, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("معاينة الطالب", style = MaterialTheme.typography.labelMedium, color = EduWhite)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioSegmentTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) EduGreen else Color.Transparent
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                color = if (selected) EduWhite else EduMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StudioBookQuickReferenceCard(
    book: BookRef?,
    workspaceRootPath: String?,
    lessonsCount: Int,
    curriculumSubjects: Map<String, String> = emptyMap(),
    curriculumComponentsBySubject: Map<String, Map<String, String>> = emptyMap(),
    onPreviewFullBookPdf: (() -> Unit)?
) {
    if (book == null) return
    val hierarchySubtitle = CurriculumDisplayFormatter.bookHierarchySubtitle(
        book = book,
        subjectNamesByKey = curriculumSubjects,
        componentsBySubject = curriculumComponentsBySubject
    )
    EduPanel(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BookCoverImage(
                coverPath = book.coverPath,
                workspaceRootPath = workspaceRootPath,
                bookTitle = book.title,
                subjectKey = book.subjectKey,
                cornerRadius = 8.dp,
                targetWidthPx = 180,
                modifier = Modifier.size(width = 44.dp, height = 60.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(book.title, style = MaterialTheme.typography.titleSmall, color = EduInk)
                Text(
                    text = listOf(hierarchySubtitle.takeIf { it.isNotBlank() }, "$lessonsCount درس")
                        .filterNotNull()
                        .joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = EduMuted
                )
            }
        }
        if (onPreviewFullBookPdf != null) {
            OutlinedButton(
                onClick = onPreviewFullBookPdf,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, EduGreen),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = EduGreenDark, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("PDF الكتاب", color = EduGreenDark, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun QuestionBankStructuredEditor(
    rawContent: String,
    onRawContentChange: (String) -> Unit
) {
    var questions by remember(rawContent) {
        mutableStateOf(QuestionBankEngine.parseQuestionPayloads(rawContent))
    }
    fun updateQuestion(index: Int, transform: (QuestionContentPayload) -> QuestionContentPayload) {
        val updated = questions.toMutableList()
        updated[index] = transform(updated[index])
        questions = updated
        onRawContentChange(QuestionBankEngine.serializeQuestionPayloads(updated))
    }

    if (questions.isEmpty()) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = EduFieldBg,
            border = BorderStroke(1.dp, EduOrange),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                "تعذر تحويل استجابة بنك الأسئلة إلى محرر الأسئلة المنظم. لن تُفتح البيانات الخام للتحرير.",
                modifier = Modifier.padding(14.dp),
                color = EduInk,
                style = MaterialTheme.typography.bodyMedium
            )
        }
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "محرر الأسئلة",
            style = MaterialTheme.typography.titleSmall,
            color = EduGreenDark
        )
        questions.forEachIndexed { index, question ->
            EduPanel(modifier = Modifier.fillMaxWidth()) {
                Text("السؤال " + (index + 1), style = MaterialTheme.typography.titleSmall, color = EduInk)
                Text(
                    question.type + " • " + question.difficulty,
                    style = MaterialTheme.typography.labelSmall,
                    color = EduMuted
                )
                OutlinedTextField(
                    value = question.prompt,
                    onValueChange = { value -> updateQuestion(index) { it.copy(prompt = value) } },
                    label = { Text("نص السؤال") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 5
                )
                OutlinedTextField(
                    value = question.conceptTag,
                    onValueChange = { value -> updateQuestion(index) { it.copy(conceptTag = value) } },
                    label = { Text("المفهوم المرتبط") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                question.options.forEachIndexed { optionIndex, option ->
                    OutlinedTextField(
                        value = option,
                        onValueChange = { value ->
                            updateQuestion(index) { current ->
                                current.copy(options = current.options.toMutableList().also { it[optionIndex] = value })
                            }
                        },
                        label = { Text("الخيار " + (optionIndex + 1)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
                OutlinedTextField(
                    value = question.correctAnswer,
                    onValueChange = { value -> updateQuestion(index) { it.copy(correctAnswer = value) } },
                    label = { Text("الإجابة الصحيحة") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Text(
                    "يجب أن تطابق الإجابة الصحيحة أحد الخيارات حرفياً.",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduMuted
                )
                OutlinedTextField(
                    value = question.rationale,
                    onValueChange = { value -> updateQuestion(index) { it.copy(rationale = value) } },
                    label = { Text("التفسير") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InteractiveActivityFormattedPreview(activity: InteractiveActivityModel) {
    EduPanel(modifier = Modifier.fillMaxWidth()) {
        Text(activity.title, style = MaterialTheme.typography.titleMedium, color = EduInk)
        if (activity.objective.isNotBlank()) {
            Text("الهدف: " + activity.objective, style = MaterialTheme.typography.bodyMedium, color = EduMuted)
        }
        activity.steps.forEachIndexed { index, step ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = EduFieldBg,
                border = BorderStroke(1.dp, EduLine),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("المحطة " + (index + 1) + " • " + step.title, style = MaterialTheme.typography.titleSmall, color = EduGreenDark)
                    if (step.conceptTag.isNotBlank()) {
                        Text("المفهوم: " + step.conceptTag, style = MaterialTheme.typography.labelSmall, color = EduPurple)
                    }
                    Text(step.body, style = MaterialTheme.typography.bodyMedium, color = EduInk)
                    if (step.checkpointQuestion.isNotBlank()) {
                        Text("تحقق من فهمك", style = MaterialTheme.typography.labelLarge, color = EduGreenDark)
                        Text(step.checkpointQuestion, style = MaterialTheme.typography.bodyMedium, color = EduInk)
                        step.checkpointOptions.forEachIndexed { optionIndex, option ->
                            Text(('أ'.code + optionIndex).toChar().toString() + ") " + option, style = MaterialTheme.typography.bodySmall, color = EduMuted)
                        }
                        if (step.checkpointAnswer.isNotBlank()) {
                            Text("الإجابة: " + step.checkpointAnswer, style = MaterialTheme.typography.bodySmall, color = EduGreenDark)
                        }
                    }
                }
            }
        }
        if (activity.orderingItems.isNotEmpty()) {
            Text("مهمة الترتيب", style = MaterialTheme.typography.titleSmall, color = EduGreenDark)
            activity.orderingItems.forEachIndexed { index, item ->
                Text((index + 1).toString() + ". " + item, style = MaterialTheme.typography.bodyMedium, color = EduInk)
            }
        }
        if (activity.matchingPairs.isNotEmpty()) {
            Text("مهمة المطابقة", style = MaterialTheme.typography.titleSmall, color = EduGreenDark)
            activity.matchingPairs.forEach { pair ->
                Text(pair.left + "  ←  " + pair.right, style = MaterialTheme.typography.bodyMedium, color = EduInk)
            }
        }
    }
}

@Composable
private fun StudioGenerateActionButtons(
    mode: StudioGenerationMode,
    operation: StudioGenerationOperation,
    isBusy: Boolean,
    onGenerate: () -> Unit,
    onCancelGeneration: () -> Unit
) {
    val fullPlanStagesCount = remember { LessonAuthoringOrchestrator.fullLessonPlan().size }
    EduYellowButton(
        text = if (isBusy) {
            stringResource(R.string.studio_generating_cta)
        } else {
            when (mode) {
                StudioGenerationMode.SINGLE_LESSON -> when (operation) {
                    StudioGenerationOperation.GENERATE -> "توليد محتوى الدرس"
                    StudioGenerationOperation.UPDATE -> "تحديث محتوى الدرس"
                    StudioGenerationOperation.REVIEW -> "مراجعة محتوى الدرس"
                }
                StudioGenerationMode.SINGLE_LESSON_FULL_CONTENT -> when (operation) {
                    StudioGenerationOperation.GENERATE -> "بدء دورة التأليف المتكاملة للدرس ($fullPlanStagesCount)"
                    StudioGenerationOperation.UPDATE -> "تحديث دورة التأليف الكاملة للدرس"
                    StudioGenerationOperation.REVIEW -> "مراجعة مخرجات الدرس الكاملة"
                }
                StudioGenerationMode.BULK_QUESTIONS -> "بدء توليد بنك الأسئلة للمادة"
                StudioGenerationMode.BULK_FULL_CONTENT -> "بدء توليد كامل محتوى المادة"
            }
        },
        onClick = onGenerate,
        enabled = !isBusy,
        icon = Icons.Rounded.AutoAwesome,
        testTag = "generate_button",
        modifier = Modifier.padding(top = 4.dp)
    )
    if (isBusy) {
        OutlinedButton(
            onClick = onCancelGeneration,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, EduRed),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("cancel_generation_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Stop,
                contentDescription = null,
                tint = EduRed,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "إيقاف التوليد الحالي",
                style = MaterialTheme.typography.labelLarge,
                color = EduRed,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudioGenerationControlPanel(
    mode: StudioGenerationMode,
    operation: StudioGenerationOperation,
    books: List<BookRef>,
    lessons: List<LessonRef>,
    selectedLesson: LessonRef?,
    selectedBookKey: String,
    curriculumSubjects: Map<String, String> = emptyMap(),
    curriculumComponentsBySubject: Map<String, Map<String, String>> = emptyMap(),
    onModeChange: (StudioGenerationMode) -> Unit,
    onOperationChange: (StudioGenerationOperation) -> Unit,
    onSelectBook: (String) -> Unit
) {
    val fullPlanStagesCount = remember { LessonAuthoringOrchestrator.fullLessonPlan().size }
    val selectedBook = remember(books, selectedBookKey) {
        books.firstOrNull { it.bookKey == selectedBookKey }
    }
    val subjectBooks = remember(books) {
        books.distinctBy {
            SubjectCatalogNormalizer.canonicalSubjectId(it) + "|" + it.componentKey.orEmpty().trim().uppercase()
        }
    }
    val lessonCount = remember(selectedBook, lessons) {
        selectedBook?.let { selected ->
            lessons.count {
                if (selected.subjectKey.isBlank()) it.bookKey == selected.bookKey
                else it.subjectKey == selected.subjectKey && it.componentKey == selected.componentKey
            }.takeIf { it > 0 } ?: lessons.count { it.bookKey == selected.bookKey }
        } ?: 0
    }
    val isBulkMode = mode == StudioGenerationMode.BULK_QUESTIONS || mode == StudioGenerationMode.BULK_FULL_CONTENT

    EduPanel(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("نطاق التوليد والعملية", style = MaterialTheme.typography.titleSmall, color = EduInk)
            if (isBulkMode && selectedBook != null) {
                Surface(shape = RoundedCornerShape(8.dp), color = EduMint) {
                    Text(
                        text = "$lessonCount درس",
                        style = MaterialTheme.typography.labelSmall,
                        color = EduGreenDark,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            } else if (mode == StudioGenerationMode.SINGLE_LESSON_FULL_CONTENT && selectedLesson != null) {
                Surface(shape = RoundedCornerShape(8.dp), color = EduMint) {
                    Text(
                        text = selectedLesson.title,
                        style = MaterialTheme.typography.labelSmall,
                        color = EduGreenDark,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            EduPill(
                text = "درس واحد",
                active = mode == StudioGenerationMode.SINGLE_LESSON,
                onClick = { onModeChange(StudioGenerationMode.SINGLE_LESSON) },
                testTag = "studio_mode_single_lesson"
            )
            EduPill(
                text = "درس متكامل ($fullPlanStagesCount)",
                active = mode == StudioGenerationMode.SINGLE_LESSON_FULL_CONTENT,
                onClick = { onModeChange(StudioGenerationMode.SINGLE_LESSON_FULL_CONTENT) },
                testTag = "studio_mode_single_lesson_full_content"
            )
            EduPill(
                text = "بنك أسئلة المادة",
                active = mode == StudioGenerationMode.BULK_QUESTIONS,
                onClick = { onModeChange(StudioGenerationMode.BULK_QUESTIONS) },
                testTag = "studio_mode_bulk_questions"
            )
            EduPill(
                text = "كامل المادة",
                active = mode == StudioGenerationMode.BULK_FULL_CONTENT,
                onClick = { onModeChange(StudioGenerationMode.BULK_FULL_CONTENT) },
                testTag = "studio_mode_bulk_full_content"
            )
        }

        if (isBulkMode && subjectBooks.isNotEmpty()) {
            val bookDropdownOptions = remember(subjectBooks, curriculumSubjects, curriculumComponentsBySubject) {
                subjectBooks.map { book ->
                    val canonical = SubjectCatalogNormalizer.canonicalSubjectId(book, curriculumSubjects)
                    val baseLabel = CurriculumDisplayFormatter.subjectDisplayName(
                        subjectKey = book.subjectKey,
                        declaredName = book.subjectName,
                        subjectNamesByKey = curriculumSubjects
                    )
                    val hasSameSubjectSiblings = subjectBooks.count {
                        SubjectCatalogNormalizer.canonicalSubjectId(it, curriculumSubjects) == canonical
                    } > 1
                    val localizedComp = CurriculumDisplayFormatter.componentDisplayName(
                        subjectKey = book.subjectKey,
                        componentKey = book.componentKey,
                        componentsBySubject = curriculumComponentsBySubject
                    )
                    val localizedPart = CurriculumDisplayFormatter.shortPartLabel(book.partKey, book.sourceLayout)
                    val label = if (hasSameSubjectSiblings) {
                        listOfNotNull(
                            baseLabel,
                            localizedComp?.takeIf { !baseLabel.contains(it, ignoreCase = true) },
                            localizedPart
                        ).joinToString(" • ").ifBlank { book.title }
                    } else {
                        baseLabel
                    }
                    EduDropdownOption(
                        value = book.bookKey,
                        label = label,
                        subtitle = book.title.takeIf { it != label }
                    )
                }
            }
            val selectedDropdownBookKey = remember(selectedBook, subjectBooks) {
                val activeCanonical = selectedBook?.let { SubjectCatalogNormalizer.canonicalSubjectId(it) }
                subjectBooks.firstOrNull {
                    SubjectCatalogNormalizer.canonicalSubjectId(it) == activeCanonical &&
                        it.componentKey == selectedBook?.componentKey
                }?.bookKey ?: subjectBooks.first().bookKey
            }
            EduOrderedFilterDropdown(
                label = "الكتاب / المادة المستهدفة",
                options = bookDropdownOptions,
                selectedValue = selectedDropdownBookKey,
                onSelect = onSelectBook,
                icon = Icons.AutoMirrored.Rounded.MenuBook,
                testTag = "studio_bulk_book_dropdown"
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            StudioModeChoiceCompact(
                label = "إنشاء",
                selected = operation == StudioGenerationOperation.GENERATE,
                modifier = Modifier.weight(1f),
                testTag = "studio_op_generate"
            ) {
                onOperationChange(StudioGenerationOperation.GENERATE)
            }
            StudioModeChoiceCompact(
                label = "تحديث",
                selected = operation == StudioGenerationOperation.UPDATE,
                modifier = Modifier.weight(1f),
                testTag = "studio_op_update"
            ) {
                onOperationChange(StudioGenerationOperation.UPDATE)
            }
            StudioModeChoiceCompact(
                label = "مراجعة",
                selected = operation == StudioGenerationOperation.REVIEW,
                modifier = Modifier.weight(1f),
                testTag = "studio_op_review"
            ) {
                onOperationChange(StudioGenerationOperation.REVIEW)
            }
        }

        Text(
            text = when (operation) {
                StudioGenerationOperation.GENERATE -> "الإنشاء يحفظ مسودة جديدة، ويتجاوز العناصر المكتملة في الدفعات."
                StudioGenerationOperation.UPDATE -> "التحديث يطوّر المسودة السابقة بإصدار جديد دون حذف القديم."
                StudioGenerationOperation.REVIEW -> "المراجعة تُنشئ تقرير تدقيق منفصلاً دون تعديل المحتوى الأصلي."
            },
            style = MaterialTheme.typography.bodySmall,
            color = EduMuted
        )
    }
}

@Composable
private fun StudioModeChoiceCompact(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    testTag: String = "",
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) EduGreen else EduFieldBg,
        border = BorderStroke(1.dp, if (selected) EduGreen else EduLine),
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .let { if (testTag.isNotBlank()) it.testTag(testTag) else it }
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) EduWhite else EduInk
            )
        }
    }
}

@Composable
private fun StudioLessonSwitcherDialog(
    books: List<BookRef>,
    lessons: List<LessonRef>,
    selectedLesson: LessonRef?,
    onSelectLesson: (LessonRef) -> Unit,
    onDismiss: () -> Unit
) {
    var activeBookKey by remember(books, selectedLesson) {
        mutableStateOf(selectedLesson?.bookKey ?: books.firstOrNull()?.bookKey.orEmpty())
    }
    var query by remember { mutableStateOf("") }

    val filtered = remember(lessons, activeBookKey, query) {
        val q = query.trim()
        lessons.filter { lesson ->
            val matchBook = activeBookKey.isBlank() || lesson.bookKey == activeBookKey
            val matchQuery = q.isBlank() ||
                lesson.title.contains(q, ignoreCase = true) ||
                lesson.unitTitle.contains(q, ignoreCase = true) ||
                lesson.lessonKey.contains(q, ignoreCase = true)
            matchBook && matchQuery
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            shape = RoundedCornerShape(22.dp),
            color = EduBg
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Surface(color = EduGreenDark, modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(EduSlateDark, EduGreenDark, EduGreen)
                                )
                            )
                    ) {
                        EduTechnicalHeroBackdrop(
                            modifier = Modifier.matchParentSize(),
                            gridColor = EduWhite.copy(alpha = 0.055f),
                            arcColor = EduTealGlow.copy(alpha = 0.16f)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = EduWhite)
                            Text(
                                text = "اختيار الكتاب والدرس في الاستوديو",
                                style = MaterialTheme.typography.titleMedium,
                                color = EduWhite,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Outlined.Close, contentDescription = "إغلاق", tint = EduWhite)
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (books.isNotEmpty()) {
                        EduOrderedFilterDropdown(
                            label = "الكتاب",
                            options = listOf(EduDropdownOption("", "كل الكتب")) +
                                books.map { b -> EduDropdownOption(b.bookKey, b.title) },
                            selectedValue = activeBookKey,
                            onSelect = { activeBookKey = it },
                            testTag = "studio_switcher_book_dropdown"
                        )
                    }
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = EduMuted) },
                        trailingIcon = if (query.isNotEmpty()) {
                            {
                                IconButton(
                                    onClick = { query = "" },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("studio_switcher_search_clear")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "مسح البحث",
                                        tint = EduMuted
                                    )
                                }
                            }
                        } else null,
                        placeholder = { Text("ابحث عن درس أو وحدة...") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = EduWhite,
                            unfocusedContainerColor = EduWhite,
                            focusedBorderColor = EduGreen,
                            unfocusedBorderColor = EduLine
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("studio_switcher_search")
                    )
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { "${it.bookKey}_${it.unitKey}_${it.lessonKey}" }) { lesson ->
                        val isCurrent = selectedLesson?.bookKey == lesson.bookKey &&
                            selectedLesson.unitKey == lesson.unitKey &&
                            selectedLesson.lessonKey == lesson.lessonKey
                        val bookSchema = remember(books, lesson.bookKey) {
                            books.firstOrNull { it.bookKey == lesson.bookKey }?.schemaVersion
                        }
                        val resolvedPageRange = remember(bookSchema, lesson) {
                            LessonSourcePageRangeResolver.resolve(bookSchema, lesson)
                        }
                        val pageLabel = lesson.pageRange?.takeIf { it.isNotBlank() }
                            ?: lesson.printedPageRange?.takeIf { it.isNotBlank() }
                            ?: resolvedPageRange?.let { "${it.start}-${it.end}" }
                        EduPanel(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectLesson(lesson) },
                            containerColor = if (isCurrent) EduMint else EduWhite,
                            borderColor = if (isCurrent) EduGreen else EduLine
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Description,
                                    contentDescription = null,
                                    tint = if (resolvedPageRange != null) EduGreenDark else EduMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(lesson.title, style = MaterialTheme.typography.titleSmall, color = EduInk)
                                    Text(
                                        text = "${lesson.unitTitle}" + (pageLabel?.let { " • ص $it" } ?: ""),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = EduMuted
                                    )
                                }
                                if (isCurrent) {
                                    Icon(Icons.Rounded.Check, contentDescription = "الدرس النشط", tint = EduGreenDark)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InteractivePackageVersionCard(
    pkg: InteractivePackageRecord,
    onPreviewTeacher: () -> Unit,
    onPreviewStudent: () -> Unit,
    onPublish: () -> Unit,
    onDelete: () -> Unit
) {
    EduPanel(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (pkg.publishedForStudents) EduGreen else EduLine,
        containerColor = if (pkg.publishedForStudents) EduMint.copy(alpha = 0.45f) else EduWhite
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "v${pkg.version} • ${pkg.title}",
                    style = MaterialTheme.typography.titleSmall,
                    color = EduInk
                )
                Text(
                    text = "${pkg.kind.labelAr} • ${pkg.report.totalFiles} ملف" +
                        (if (pkg.report.has3dAssets) " • 3D/GLB" else "") +
                        (if (pkg.publishedForStudents) " • منشور للطلاب" else ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (pkg.publishedForStudents) EduGreenDark else EduMuted
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "حذف الإصدار",
                    tint = EduRed
                )
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(
                onClick = onPreviewTeacher,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, EduGreen),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Outlined.Preview,
                    contentDescription = null,
                    tint = EduGreenDark,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("معاينة وفحص", color = EduGreenDark, style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = onPreviewStudent,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, EduLine),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("عرض الطالب", color = EduInk, style = MaterialTheme.typography.labelMedium)
            }
            if (!pkg.publishedForStudents && !pkg.report.hasBlockers) {
                Button(
                    onClick = onPublish,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EduGreen,
                        contentColor = EduWhite
                    ),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Publish,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("نشر / استرجاع", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}


private fun resolveLessonImagePaths(
    book: BookRef?,
    lesson: LessonRef?
): List<String> {
    if (book == null || lesson == null) return emptyList()
    val pageRange = LessonSourcePageRangeResolver.resolve(book.schemaVersion, lesson) ?: return emptyList()
    return runCatching {
        RoomBookIndexProjection.lessonPageImageRelativePaths(
            bookRelativePath = book.relativePath,
            pdfPageStart = pageRange.start,
            pdfPageEnd = pageRange.end,
            directImageNumbering = pageRange.directImageNumbering
        )
    }.getOrDefault(emptyList())
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudioQuestionConceptGroundingCard(
    approvedConcepts: List<LessonConceptOption>,
    draftConcepts: List<LessonConceptOption>,
    allowExperimentalDrafts: Boolean,
    onToggleExperimentalDrafts: () -> Unit,
    onGoToConcepts: () -> Unit
) {
    val hasApproved = approvedConcepts.isNotEmpty()
    val borderColor = when {
        hasApproved -> EduGreen.copy(alpha = 0.55f)
        draftConcepts.isNotEmpty() -> EduOrange.copy(alpha = 0.7f)
        else -> EduOrange
    }
    val bgColor = when {
        hasApproved -> EduMint.copy(alpha = 0.45f)
        else -> EduYellow.copy(alpha = 0.14f)
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .testTag("studio_question_concept_grounding_card")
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
                Text(
                    text = "أساس المفاهيم للأسئلة",
                    style = MaterialTheme.typography.titleSmall,
                    color = EduInk,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (hasApproved) EduGreen else EduOrange
                ) {
                    Text(
                        text = if (hasApproved) "${approvedConcepts.size} مفهوم معتمد" else "دون مفاهيم معتمدة",
                        style = MaterialTheme.typography.labelSmall,
                        color = EduWhite,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            if (hasApproved) {
                Text(
                    text = "سيتم حقن المفاهيم المعتمدة في الموجّه لربط كل سؤال بمفهومه الصحيح والتحقق من التغطية.",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduInk
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    approvedConcepts.take(8).forEach { concept ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = EduWhite,
                            border = BorderStroke(1.dp, EduGreen.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = concept.title,
                                style = MaterialTheme.typography.labelSmall,
                                color = EduGreenDark,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (approvedConcepts.size > 8) {
                        Text(
                            text = "+${approvedConcepts.size - 8} أخرى",
                            style = MaterialTheme.typography.labelSmall,
                            color = EduMuted,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                }
            } else {
                Text(
                    text = if (draftConcepts.isNotEmpty()) {
                        "توجد ${draftConcepts.size} مسودات مفاهيم غير معتمدة. يُفضّل اعتماد المفاهيم أولاً لضمان تغطية دقيقة وربط موثوق."
                    } else {
                        "لا توجد مفاهيم معتمدة لهذا الدرس بعد. يُنصح بتوليد واعتماد المفاهيم أولاً، ويمكنك متابعة التوليد دونها إذا رغبت."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = EduInk
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = onGoToConcepts,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, EduGreen),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("studio_go_to_concepts_button")
                    ) {
                        Text(
                            text = "الانتقال إلى المفاهيم",
                            style = MaterialTheme.typography.labelMedium,
                            color = EduGreenDark,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (draftConcepts.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "تضمين مسودات المفاهيم تجريبياً (${draftConcepts.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = EduInk
                        )
                        Text(
                            text = "تُوسم كمسودات تجريبية ولا تُعتمد تلقائياً كروابط رسمية.",
                            style = MaterialTheme.typography.bodySmall,
                            color = EduMuted
                        )
                    }
                    Switch(
                        checked = allowExperimentalDrafts,
                        onCheckedChange = { onToggleExperimentalDrafts() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = EduWhite,
                            checkedTrackColor = EduGreen
                        ),
                        modifier = Modifier.testTag("studio_experimental_draft_concepts_toggle")
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudioSingleLessonFullContentPanel(
    selectedLesson: LessonRef?,
    lessonDrafts: List<DraftRecord>,
    currentLessonTextContent: String?,
    lessonPackages: List<InteractivePackageRecord>,
    questionCount: Int,
    operation: StudioGenerationOperation,
    isBusy: Boolean,
    onQuestionCountChange: (Int) -> Unit,
    onOpenStage: (TaskType) -> Unit,
    onGenerate: () -> Unit,
    onCancelGeneration: () -> Unit
) {
    val stages = remember { LessonAuthoringOrchestrator.fullLessonPlan() }
    val approvedStatuses = remember { setOf(DraftStatus.APPROVED.id, DraftStatus.PUBLISHED.id) }
    val draftsByTask = remember(lessonDrafts) { lessonDrafts.groupBy { it.task } }
    val completedCount = remember(stages, draftsByTask, currentLessonTextContent, lessonPackages) {
        stages.count { stage ->
            val stageDrafts = draftsByTask[stage].orEmpty()
            when (stage) {
                TaskType.LESSON_TEXT -> !currentLessonTextContent.isNullOrBlank() ||
                    stageDrafts.any { it.status in approvedStatuses }
                TaskType.INTERACTIVE_LESSON -> lessonPackages.any { it.publishedForStudents } ||
                    stageDrafts.any { it.status in approvedStatuses }
                else -> stageDrafts.any { it.status in approvedStatuses }
            }
        }
    }
    val progressFraction = if (stages.isEmpty()) 0f else completedCount.toFloat() / stages.size.toFloat()
    val animatedProgress by animateFloatAsState(
        targetValue = progressFraction,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "full_lesson_stage_progress"
    )

    EduPanel(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("studio_single_lesson_full_panel")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "مسار التأليف المتكامل للدرس (${stages.size} مرحلة)",
                    style = MaterialTheme.typography.titleMedium,
                    color = EduInk
                )
                Text(
                    text = "ينسّق استخراج النص، الأهداف، المفاهيم، الشرح، الأسئلة، والأنشطة التفاعلية بالترتيب المعتمد ويحفظ كل مرحلة للمراجعة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduMuted
                )
            }
            Surface(shape = RoundedCornerShape(8.dp), color = EduMint) {
                Text(
                    text = "$completedCount / ${stages.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = EduGreenDark,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        LinearProgressIndicator(
            progress = { animatedProgress },
            color = EduGreen,
            trackColor = EduMint,
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(EduRadii.pill))
        )

        if (selectedLesson == null) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = EduYellow.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, EduOrange),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "اختر درساً من المكتبة أو من زر تبديل الدرس أعلى الشاشة قبل بدء دورة التأليف المتكاملة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduInk,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            stages.forEachIndexed { index, stage ->
                val stageDrafts = draftsByTask[stage].orEmpty()
                val isApproved = when (stage) {
                    TaskType.LESSON_TEXT -> !currentLessonTextContent.isNullOrBlank() ||
                        stageDrafts.any { it.status in approvedStatuses }
                    TaskType.INTERACTIVE_LESSON -> lessonPackages.any { it.publishedForStudents } ||
                        stageDrafts.any { it.status in approvedStatuses }
                    else -> stageDrafts.any { it.status in approvedStatuses }
                }
                val hasDraft = stageDrafts.isNotEmpty()
                val stageBg = when {
                    isApproved -> EduMint
                    hasDraft -> EduYellow.copy(alpha = 0.18f)
                    else -> EduFieldBg
                }
                val stageBorder = when {
                    isApproved -> EduGreen
                    hasDraft -> EduOrange
                    else -> EduLine
                }
                val stageInk = when {
                    isApproved -> EduGreenDark
                    hasDraft -> EduInk
                    else -> EduMuted
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = stageBg,
                    border = BorderStroke(1.dp, stageBorder),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .minimumInteractiveComponentSize()
                        .clickable { onOpenStage(stage) }
                        .testTag("full_lesson_stage_${stage.id}")
                ) {
                    Text(
                        text = "${index + 1}. ${stage.labelAr}",
                        style = MaterialTheme.typography.labelSmall,
                        color = stageInk,
                        fontWeight = if (isApproved || hasDraft) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }
        }

        Text(
            text = "عدد الأسئلة لمرحلة بنك الأسئلة: $questionCount أسئلة",
            style = MaterialTheme.typography.labelMedium,
            color = EduInk
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            listOf(3, 5, 10, 15, 20).forEach { count ->
                EduPill(
                    text = "$count أسئلة",
                    active = questionCount == count,
                    onClick = { onQuestionCountChange(count) },
                    testTag = "question_count_$count"
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudioQuestionConceptCoverageCard(
    coverage: QuestionConceptCoverageReport
) {
    val hasIssues = coverage.unresolvedLinksCount > 0 ||
        coverage.unspecifiedConceptCount > 0 ||
        coverage.uncoveredApprovedConcepts.isNotEmpty() ||
        coverage.heavyConcepts.isNotEmpty()

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (hasIssues) EduYellow.copy(alpha = 0.14f) else EduMint.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, if (hasIssues) EduOrange else EduGreen),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("studio_question_concept_coverage_card")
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
                Text(
                    text = "تشخيص تغطية المفاهيم",
                    style = MaterialTheme.typography.titleSmall,
                    color = EduInk,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (hasIssues) EduOrange else EduGreen
                ) {
                    Text(
                        text = "${coverage.linkedQuestionsCount}/${coverage.totalQuestions} مرتبط",
                        style = MaterialTheme.typography.labelSmall,
                        color = EduWhite,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            if (coverage.usedExperimentalDraftConcepts) {
                Text(
                    text = "تم توليد هذه المسودة بالاستناد إلى مفاهيم تجريبية غير معتمدة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduOrange,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (coverage.unresolvedLinksCount > 0 || coverage.unspecifiedConceptCount > 0) {
                Text(
                    text = "روابط غير مطابقة: ${coverage.unresolvedLinksCount} • دون مفهوم محدد: ${coverage.unspecifiedConceptCount} (تُحفظ الأسئلة دون حذف).",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduInk
                )
            }

            if (coverage.uncoveredApprovedConcepts.isNotEmpty()) {
                Text(
                    text = "مفاهيم معتمدة غير مغطاة (${coverage.uncoveredApprovedConcepts.size}): ${coverage.uncoveredApprovedConcepts.joinToString("، ") { it.title }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduInk
                )
            }

            if (coverage.heavyConcepts.isNotEmpty()) {
                Text(
                    text = "تركّز مرتفع على: ${coverage.heavyConcepts.joinToString("، ") { "${it.first.title} (${it.second})" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduInk
                )
            }

            if (coverage.diagnostics.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    coverage.diagnostics.take(6).forEach { diag ->
                        val chipColor = when (diag.status) {
                            QuestionConceptResolutionStatus.LINKED -> EduMint
                            QuestionConceptResolutionStatus.UNRESOLVED -> EduRed.copy(alpha = 0.14f)
                            QuestionConceptResolutionStatus.UNSPECIFIED -> EduFieldBg
                        }
                        val chipInk = when (diag.status) {
                            QuestionConceptResolutionStatus.LINKED -> EduGreenDark
                            QuestionConceptResolutionStatus.UNRESOLVED -> EduRed
                            QuestionConceptResolutionStatus.UNSPECIFIED -> EduMuted
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = chipColor,
                            border = BorderStroke(1.dp, chipInk.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = "س${diag.questionIndex}: ${diag.resolvedConceptTitle ?: diag.rawConceptTag.ifBlank { "غير محدد" }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = chipInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudioSequentialPrerequisitesBanner(
    activeTask: TaskType,
    hasStoredLessonText: Boolean,
    lessonDrafts: List<DraftRecord>,
    approvedConceptsCount: Int,
    onSelectTask: (TaskType) -> Unit
) {
    val approvedStatuses = remember { setOf(DraftStatus.APPROVED.id, DraftStatus.PUBLISHED.id) }
    val rawDeps = remember(activeTask) {
        buildList {
            if (activeTask != TaskType.LESSON_TEXT) add(TaskType.LESSON_TEXT)
            addAll(LessonAuthoringOrchestrator.dependencies(activeTask))
        }.distinct()
    }
    if (rawDeps.isEmpty()) return

    val pendingDeps = remember(rawDeps, hasStoredLessonText, lessonDrafts, approvedConceptsCount) {
        rawDeps.mapNotNull { dep ->
            val matching = lessonDrafts.filter { it.task == dep }
            val isApproved = when (dep) {
                TaskType.LESSON_TEXT -> hasStoredLessonText || matching.any { it.status in approvedStatuses }
                TaskType.CONCEPTS -> approvedConceptsCount > 0 || matching.any { it.status in approvedStatuses }
                else -> matching.any { it.status in approvedStatuses }
            }
            if (isApproved) null
            else dep to matching.isNotEmpty()
        }
    }
    if (pendingDeps.isEmpty()) return

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = EduYellow.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, EduOrange.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("studio_sequential_prerequisites_banner")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "التسلسل التربوي الموصى به قبل «${activeTask.labelAr}»",
                style = MaterialTheme.typography.titleSmall,
                color = EduInk,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "لضمان اتساق الأهداف والمفاهيم مع الأسئلة والأنشطة، استكمل أو اعتمد المراحل السابقة بالضغط عليها:",
                style = MaterialTheme.typography.bodySmall,
                color = EduMuted
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                pendingDeps.forEach { (depTask, hasDraft) ->
                    val statusHint = if (hasDraft) "مسودة بحاجة لاعتماد" else "غير مولّد"
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = EduWhite,
                        border = BorderStroke(1.dp, EduOrange.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .minimumInteractiveComponentSize()
                            .clickable { onSelectTask(depTask) }
                            .testTag("studio_prereq_chip_${depTask.id}")
                    ) {
                        Text(
                            text = "${depTask.labelAr} • $statusHint ←",
                            style = MaterialTheme.typography.labelSmall,
                            color = EduInk,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudioPassQuizAndAdaptivePanel(
    activeTask: TaskType,
    passQuizQuestionsCount: Int,
    eligibleUnlinkedPassQuizCount: Int,
    reviewedQuestionsCountForLesson: Int,
    lessonQuizPassPercent: Int,
    weakLessonConcepts: List<ConceptMasterySummary>,
    onLinkPassQuizQuestions: () -> Unit,
    onOpenPassQuizBank: () -> Unit,
    onJumpToTask: (TaskType) -> Unit,
    onGenerateConceptRemediation: ((String?, TaskType) -> Unit)? = null
) {
    val needsLinkingAttention = passQuizQuestionsCount == 0
    val isAdaptiveFocused = activeTask == TaskType.REMEDIATION ||
        activeTask == TaskType.DIFFICULTY_ADAPTER ||
        activeTask == TaskType.ASSESSMENT

    EduPanel(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("studio_pass_quiz_adaptive_panel")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "بوابة اجتياز الدرس والتكيّف التعليمي",
                    style = MaterialTheme.typography.titleSmall,
                    color = EduInk,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "تُحتسب أسئلة الاجتياز المربوطة عند إكمال الطالب للدرس لفتح المرحلة التالية ($lessonQuizPassPercent%+).",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduMuted
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (needsLinkingAttention) EduOrange.copy(alpha = 0.16f) else EduMint,
                border = BorderStroke(1.dp, if (needsLinkingAttention) EduOrange else EduGreen)
            ) {
                Text(
                    text = if (needsLinkingAttention) "غير مربوطة 🔒" else "$passQuizQuestionsCount مربوط ✓",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (needsLinkingAttention) EduInk else EduGreenDark,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        Text(
            text = "أسئلة معتمدة في الدرس: $reviewedQuestionsCountForLesson • أسئلة مربوطة لاختبار الاجتياز: $passQuizQuestionsCount",
            style = MaterialTheme.typography.bodySmall,
            color = EduInk
        )

        if (needsLinkingAttention) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = EduOrange.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, EduOrange.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (eligibleUnlinkedPassQuizCount > 0) {
                        "توجد $eligibleUnlinkedPassQuizCount أسئلة مراجَعة ومؤهلة (اختيار من متعدد / صح وخطأ) جاهزة للربط باختبار اجتياز هذا الدرس."
                    } else {
                        "لا توجد أسئلة معتمدة ومربوطة للاجتياز حتى الآن؛ ولّد أسئلة أو اعتمدها في بنك الأسئلة واربطها لاجتياز الدرس."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = EduInk,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (eligibleUnlinkedPassQuizCount > 0) {
                Button(
                    onClick = onLinkPassQuizQuestions,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EduGreen, contentColor = EduWhite),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("studio_link_pass_quiz_button")
                ) {
                    Text(
                        text = "ربط أسئلة الاجتياز ($eligibleUnlinkedPassQuizCount)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            OutlinedButton(
                onClick = onOpenPassQuizBank,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, EduPurple.copy(alpha = 0.55f)),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("studio_open_pass_quiz_bank_button")
            ) {
                Text(
                    text = "بنك أسئلة الاجتياز",
                    style = MaterialTheme.typography.labelMedium,
                    color = EduPurple,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (weakLessonConcepts.isNotEmpty() || isAdaptiveFocused) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (weakLessonConcepts.isNotEmpty()) EduLilac.copy(alpha = 0.45f) else EduFieldBg,
                border = BorderStroke(1.dp, if (weakLessonConcepts.isNotEmpty()) EduPurple.copy(alpha = 0.35f) else EduLine),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("studio_adaptive_weak_concepts_box")
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (weakLessonConcepts.isNotEmpty()) {
                            "إشارات التكيّف المجهّلة الهوية (${weakLessonConcepts.size} مفهوم يحتاج تعزيزاً)"
                        } else {
                            "إشارات التكيّف: لم تُسجّل مفاهيم ضعيفة في هذا الدرس بعد"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = EduInk,
                        fontWeight = FontWeight.Bold
                    )
                    if (weakLessonConcepts.isNotEmpty()) {
                        Text(
                            text = "تُحقن نسب الدقة المجهّلة الهوية أدناه تلقائياً في موجهات التقوية وتكييف الصعوبة والتقييم دون أي بيانات شخصية للطلبة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = EduMuted
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            weakLessonConcepts.take(6).forEachIndexed { index, concept ->
                                val toneColor = if (concept.status == MasteryStatus.NEEDS_REINFORCEMENT) EduRed else EduOrange
                                if (onGenerateConceptRemediation != null) {
                                    Surface(
                                        onClick = {
                                            onGenerateConceptRemediation(concept.conceptTag, TaskType.REMEDIATION)
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        color = toneColor.copy(alpha = 0.12f),
                                        border = BorderStroke(1.dp, toneColor.copy(alpha = 0.45f)),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("studio_weak_concept_chip_$index")
                                    ) {
                                        Text(
                                            text = "${concept.conceptTag} • ${concept.accuracyPercent}% (${concept.attemptsCount} محاولة)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EduInk,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = toneColor.copy(alpha = 0.12f),
                                        border = BorderStroke(1.dp, toneColor.copy(alpha = 0.45f))
                                    ) {
                                        Text(
                                            text = "${concept.conceptTag} • ${concept.accuracyPercent}% (${concept.attemptsCount} محاولة)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EduInk,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                        if (activeTask != TaskType.REMEDIATION && activeTask != TaskType.DIFFICULTY_ADAPTER) {
                            OutlinedButton(
                                onClick = {
                                    if (onGenerateConceptRemediation != null) {
                                        onGenerateConceptRemediation(null, TaskType.REMEDIATION)
                                    } else {
                                        onJumpToTask(TaskType.REMEDIATION)
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, EduPurple.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("studio_jump_remediation_button")
                            ) {
                                Text(
                                    text = "توليد خطة علاج وتقوية للمفاهيم الضعيفة",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EduPurple,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioTaskTrackDifferentiationCard(task: TaskType) {
    data class TrackSpec(
        val badge: String,
        val title: String,
        val role: String,
        val destinationAndBoundary: String,
        val containerColor: Color,
        val borderColor: Color,
        val accentColor: Color
    )

    val spec = when (task) {
        TaskType.LESSON_TEXT -> TrackSpec(
            badge = "المسار المرجعي",
            title = "إدخال وتثبيت نص الدرس الأساسي",
            role = "استخراج أو تنسيق نص الدرس الكامل من الصفحات أو المحرر ليكون المصدر الموثوق.",
            destinationAndBoundary = "يُحفظ في مرجع نص الدرس المعتمد عند الحفظ أو الاعتماد — لا ينشئ أسئلة اختبار أو خطط علاج.",
            containerColor = EduMint.copy(alpha = 0.38f),
            borderColor = EduGreen.copy(alpha = 0.45f),
            accentColor = EduGreenDark
        )
        TaskType.REMEDIATION, TaskType.DIFFICULTY_ADAPTER -> TrackSpec(
            badge = "المسار العلاجي التكيفي",
            title = "المحتوى العلاجي ومعالجة المفاهيم الضعيفة",
            role = "تفسير بديل متدرج وتفكيك الأخطاء الشائعة للمفاهيم الضعيفة (بإشارات مجهّلة الهوية دون أسماء طلبة).",
            destinationAndBoundary = "يُحفظ كمسودة علاج/مواءمة مستقلة — لا يضيف أسئلة إلى بنك الأسئلة الرسمي ولا يبدّل نص الدرس المرجعي.",
            containerColor = EduOrange.copy(alpha = 0.11f),
            borderColor = EduOrange.copy(alpha = 0.55f),
            accentColor = EduOrange
        )
        TaskType.INTERACTIVE_LESSON, TaskType.EDUCATIONAL_ACTIVITIES -> TrackSpec(
            badge = "المسار التفاعلي للطالب",
            title = "المحتوى التفاعلي والبطاقات والأنشطة",
            role = "بطاقات تعلّم مركّزة، أمثلة محلولة، وسائل بصرية، نقاط تحقق، وأنشطة HTML/JS تفاعلية ممتعة.",
            destinationAndBoundary = "يُعرض في نافذة دراسة الطالب بعد النشر — يشير لمعرفات أسئلة الكتاب فقط ولا يكرّر بنك الأسئلة أو تقارير العلاج.",
            containerColor = EduLilac.copy(alpha = 0.50f),
            borderColor = EduPurple.copy(alpha = 0.45f),
            accentColor = EduPurple
        )
        TaskType.QUESTIONS, TaskType.SOURCE_QUESTIONS, TaskType.ASSESSMENT -> TrackSpec(
            badge = "مسار بنك الأسئلة والاجتياز",
            title = "بنك الأسئلة وبوابة اجتياز المرحلة",
            role = "استخراج أسئلة الكتاب أو توليد أسئلة تقويمية مضبوطة المخطط والمفاهيم لفتح المراحل وتكوين الاختبارات.",
            destinationAndBoundary = "يُحفظ في بنك الأسئلة وبوابة الاجتياز (بعد المراجعة) — منفصل تماماً عن شرح البطاقات التفاعلية والعلاج.",
            containerColor = EduBlue.copy(alpha = 0.09f),
            borderColor = EduBlue.copy(alpha = 0.45f),
            accentColor = EduBlue
        )
        TaskType.EXPLANATION, TaskType.SUMMARY, TaskType.VOCABULARY,
        TaskType.WORKED_EXAMPLES, TaskType.LESSON_REVIEW -> TrackSpec(
            badge = "مسار الشرح التعلّمي",
            title = "شروح وملخصات ودعم التعلم",
            role = "توليد شروح وملخصات ومفردات وأمثلة محلولة من نص الدرس وصفحاته لدعم تبويب الشرح.",
            destinationAndBoundary = "يُحفظ كمسودة درس قابلة للنشر — منفصل عن بنك الأسئلة الرسمي وخطط التقوية العلاجية.",
            containerColor = EduFieldBg,
            borderColor = EduLine,
            accentColor = EduPurple
        )
        TaskType.OBJECTIVES, TaskType.CONCEPTS, TaskType.CONTENT_REVIEW, TaskType.LEARNER_REPORT -> TrackSpec(
            badge = "مسار الخريطة والتدقيق",
            title = "التخطيط التربوي وضبط الجودة",
            role = "بناء الأهداف وخريطة المفاهيم أو تدقيق جودة المحتوى وتلخيص حالة المتعلم وفق الأدلة.",
            destinationAndBoundary = "للمراجعة وبناء الخريطة التربوية — لا يولّد محتوى درس عشوائي ولا يدرج في بنك الأسئلة مباشرة.",
            containerColor = EduFieldBg,
            borderColor = EduLine,
            accentColor = EduInk
        )
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = spec.containerColor,
        border = BorderStroke(1.dp, spec.borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("studio_task_role_card")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = spec.accentColor
                ) {
                    Text(
                        text = spec.badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = EduWhite,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = spec.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = EduInk,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                text = "الدور: ${spec.role}",
                style = MaterialTheme.typography.bodySmall,
                color = EduInk
            )
            Text(
                text = "النطاق والحفظ: ${spec.destinationAndBoundary}",
                style = MaterialTheme.typography.bodySmall,
                color = EduMuted
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudioLessonTextIntakeBar(
    hasSourceText: Boolean,
    storedLessonText: String?,
    onSaveSourceAsLessonText: () -> Unit,
    onLoadStoredLessonText: () -> Unit
) {
    val savedTrimmed = storedLessonText?.trim().orEmpty()
    val hasSavedText = savedTrimmed.isNotEmpty()
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (hasSavedText) EduMint.copy(alpha = 0.28f) else EduFieldBg,
        border = BorderStroke(1.dp, if (hasSavedText) EduGreen.copy(alpha = 0.45f) else EduLine),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("studio_lesson_text_intake_bar")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (hasSavedText) {
                        "مرجع نص الدرس محفوظ (${savedTrimmed.length} حرف) ✓"
                    } else {
                        "لم يُحفظ نص مرجعي للدرس بعد"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (hasSavedText) EduGreenDark else EduInk,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (hasSourceText) {
                    OutlinedButton(
                        onClick = onSaveSourceAsLessonText,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, EduGreen.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("studio_quick_save_lesson_text_button")
                    ) {
                        Text(
                            text = "حفظ نص المصدر كمرجع للدرس",
                            style = MaterialTheme.typography.labelSmall,
                            color = EduGreenDark,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (hasSavedText) {
                    OutlinedButton(
                        onClick = onLoadStoredLessonText,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, EduBlue.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("studio_quick_load_lesson_text_button")
                    ) {
                        Text(
                            text = "استيراد المرجع المحفوظ للمحرر",
                            style = MaterialTheme.typography.labelSmall,
                            color = EduBlue,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

private data class LessonTextSyncBadgeSpec(
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val background: Color,
    val foreground: Color
)

private fun decodeStudioStringListJson(raw: String?): List<String> {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty() || trimmed == "[]") return emptyList()
    return runCatching {
        Json.decodeFromString<List<String>>(trimmed)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }.getOrDefault(emptyList())
}



