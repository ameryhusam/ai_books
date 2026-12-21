package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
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
import android.content.ClipData
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.repository.ConceptMasteryEngine
import com.example.data.repository.QuestionBankEngine
import com.example.data.repository.QuestionGradingEngine
import com.example.domain.exam.ExamProctoringReport
import com.example.domain.exam.ExamProctoringStatus
import com.example.domain.exam.ExamProctoringTracker
import com.example.domain.curriculum.CurriculumDisplayFormatter
import com.example.domain.curriculum.SubjectCatalogNormalizer
import com.example.domain.quiz.LessonQuizSourcePolicy
import com.example.model.AssessmentAttemptRecord
import com.example.model.AssessmentKind
import com.example.model.AssessmentRecord
import com.example.model.LessonRef
import com.example.model.ImportedWorkspace
import com.example.model.WorkspaceSummary
import com.example.model.MasteryStatus
import com.example.model.QuestionDifficulty
import com.example.model.QuestionItem
import com.example.model.QuestionSourceType
import com.example.model.QuestionMasteryStats
import com.example.model.QuestionType
import com.example.model.TaskType
import com.example.ui.components.EduDropdownOption
import com.example.ui.components.EduOrderedFilterDropdown
import com.example.ui.components.EduPanel
import com.example.ui.components.EduPill
import com.example.ui.components.EduSectionHeader
import com.example.ui.components.EduStatusBadge
import com.example.ui.components.EduYellowButton
import com.example.ui.components.QuestionAnswerInputArea
import com.example.ui.components.QuestionMasteryDiagnosticBanner
import com.example.ui.components.RadialProgressIndicator
import com.example.ui.theme.EduBg
import com.example.ui.theme.EduBlue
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
import com.example.ui.theme.EduWhite
import com.example.ui.theme.EduYellow
import kotlinx.coroutines.delay

private enum class QuestionSourceFilter(val labelAr: String) {
    ALL("كل المصادر"),
    BOOK_EXTRACTED("أسئلة الكتاب"),
    AI_GENERATED("أسئلة AI للامتحانات")
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun QuestionBankScreen(
    questions: List<QuestionItem>,
    assessments: List<AssessmentRecord> = emptyList(),
    attempts: List<AssessmentAttemptRecord> = emptyList(),
    questionStats: Map<String, QuestionMasteryStats> = emptyMap(),
    selectedLesson: LessonRef?,
    hasWorkspace: Boolean,
    // Legacy callback retained as default no-op for backward compatibility; prefer onAddManualQuestionWithBloom.
    onAddManualQuestion: (QuestionType, String, List<String>, String, String, QuestionDifficulty, String) -> Unit = { _, _, _, _, _, _, _ -> },
    onUpdateQuestion: (String, QuestionType, String, List<String>, String, String, QuestionDifficulty, String, Boolean) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onAddManualQuestionWithBloom: ((QuestionType, String, List<String>, String, String, QuestionDifficulty, String, String, List<com.example.model.RubricCriterion>) -> Unit)? = null,
    onUpdateQuestionWithBloom: ((String, QuestionType, String, List<String>, String, String, QuestionDifficulty, String, Boolean, String, List<com.example.model.RubricCriterion>) -> Unit)? = null,
    onToggleReviewed: (String, Boolean) -> Unit,
    onSetLessonPassQuizMembership: (String, Boolean) -> Unit = { _, _ -> },
    onIncludeAllEligiblePassQuiz: (LessonRef) -> Unit = {},
    onDeleteQuestion: (String) -> Unit,
    onQuizCompleted: (Int, Int, Int, Int) -> Unit,
    onRecordQuestionAttempts: (List<QuestionItem>, Map<String, String>, String) -> Unit = { _, _, _ -> },
    onCreateAssessment: (String, AssessmentKind, List<String>, Int, Int, Boolean, Boolean) -> Unit = { _, _, _, _, _, _, _ -> },
    onUpdateAssessment: (String, String, AssessmentKind, List<String>, Int, Int, Boolean, Boolean) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onDeleteAssessment: (String) -> Unit = {},
    onRecordAssessmentAttempt: (AssessmentRecord, List<QuestionItem>, Map<String, String>, Int, Int, Int, Int, Int, Boolean, Int, String, String) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onExportAssessmentMarkdown: (AssessmentRecord) -> Unit = {},
    pendingResponses: List<com.example.data.repository.QuestionResponseReviewRecord> = emptyList(),
    canGradeResponses: Boolean = false,
    onFinalizeResponseGrade: (String, Double, String, String, Boolean) -> Unit = { _, _, _, _, _ -> },
    onRequestAiResponseGrade: (String) -> Unit = {},
    onRejectAiResponseGrade: (String) -> Unit = {},
    concepts: List<com.example.data.local.ConceptEntity> = emptyList(),
    learningObjectives: List<com.example.data.local.LearningObjectiveEntity> = emptyList(),
    questionConceptMappings: List<com.example.data.local.QuestionConceptEntity> = emptyList(),
    canManageConcepts: Boolean = false,
    onCreateConceptDraft: (String, String, String, String) -> Unit = { _, _, _, _ -> },
    onUpdateConcept: (String, String, String, String) -> Unit = { _, _, _, _ -> },
    onApproveConcept: (String) -> Unit = {},
    onDeleteConcept: (String) -> Unit = {},
    onCreateLearningObjective: (LessonRef, String, String, String, String, String, String, String) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onUpdateLearningObjective: (String, String, String, String, String, String, String) -> Unit = { _, _, _, _, _, _, _ -> },
    onDeleteLearningObjective: (String) -> Unit = {},
    onMapQuestionToConcept: (String, String) -> Unit = { _, _ -> },
    onSyncConceptQuestions: (String, List<String>) -> Unit = { conceptId, questionIds ->
        questionIds.forEach { qId -> onMapQuestionToConcept(qId, conceptId) }
    },
    lessonQuizPassPercent: Int = com.example.data.repository.EduMiniRepository.LESSON_QUIZ_PASS_PERCENT,
    learnerNamesById: Map<String, String> = emptyMap(),
    onOpenStudio: () -> Unit,
    modifier: Modifier = Modifier,
    workspace: ImportedWorkspace? = null,
    workspaces: List<WorkspaceSummary> = emptyList(),
    onSelectWorkspace: (String) -> Unit = {},
    gradeNamesByKey: Map<String, String> = emptyMap(),
    subjectNamesByKey: Map<String, String> = emptyMap(),
    onOpenGlobalSearch: (() -> Unit)? = null,
    onGenerateConceptRemediation: ((String?, TaskType) -> Unit)? = null
) {
    var activeTab by rememberSaveable { mutableIntStateOf(0) } // 0: Questions, 1: Assessments
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedTypeName by rememberSaveable { mutableStateOf("") }
    val selectedType = remember(selectedTypeName) {
        selectedTypeName.takeIf { it.isNotBlank() }?.let { name -> QuestionType.entries.firstOrNull { it.name == name } }
    }
    var selectedDifficultyName by rememberSaveable { mutableStateOf("") }
    val selectedDifficulty = remember(selectedDifficultyName) {
        selectedDifficultyName.takeIf { it.isNotBlank() }?.let { name -> QuestionDifficulty.entries.firstOrNull { it.name == name } }
    }
    var selectedBloomId by rememberSaveable { mutableStateOf("") }
    var selectedSourceFilterName by rememberSaveable { mutableStateOf(QuestionSourceFilter.ALL.name) }
    val selectedSourceFilter = remember(selectedSourceFilterName) {
        runCatching { QuestionSourceFilter.valueOf(selectedSourceFilterName) }.getOrDefault(QuestionSourceFilter.ALL)
    }
    var onlyCurrentLesson by rememberSaveable { mutableStateOf(false) }
    var onlyLessonPassQuiz by rememberSaveable { mutableStateOf(false) }
    var selectedAssessmentKindFilterName by rememberSaveable { mutableStateOf("") }
    val selectedAssessmentKindFilter = remember(selectedAssessmentKindFilterName) {
        selectedAssessmentKindFilterName.takeIf { it.isNotBlank() }?.let { name -> AssessmentKind.entries.firstOrNull { it.name == name } }
    }
    var conceptTaskFilter by rememberSaveable { mutableStateOf("ALL") } // ALL, OBJECTIVES, CONCEPTS
    var conceptStatusFilter by rememberSaveable { mutableStateOf("ALL") } // ALL, APPROVED, DRAFT
    var selectedSubjectKey by rememberSaveable(workspace?.workspaceId) { mutableStateOf("") }
    var selectedPartKey by rememberSaveable(workspace?.workspaceId) { mutableStateOf("") }
    var selectedBookKey by rememberSaveable(workspace?.workspaceId) { mutableStateOf("") }
    var selectedUnitKey by rememberSaveable(workspace?.workspaceId) { mutableStateOf("") }
    var selectedHierarchyLessonKey by rememberSaveable(workspace?.workspaceId) { mutableStateOf("") }
    var showFiltersSheet by remember { mutableStateOf(false) }
    var bloomExpanded by rememberSaveable { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingQuestion by remember { mutableStateOf<QuestionItem?>(null) }
    var showQuizDialog by remember { mutableStateOf(false) }
    var showFlashcardsDialog by remember { mutableStateOf(false) }
    var showCreateAssessmentDialog by remember { mutableStateOf(false) }
    var editingAssessment by remember { mutableStateOf<AssessmentRecord?>(null) }
    var showConceptDialog by remember { mutableStateOf(false) }
    var editingConcept by remember { mutableStateOf<com.example.data.local.ConceptEntity?>(null) }
    var showObjectiveDialog by remember { mutableStateOf(false) }
    var editingObjective by remember { mutableStateOf<com.example.data.local.LearningObjectiveEntity?>(null) }
    var mappingConcept by remember { mutableStateOf<com.example.data.local.ConceptEntity?>(null) }
    var activeTimedAssessment by remember { mutableStateOf<AssessmentRecord?>(null) }
    val clipboard = LocalClipboard.current
    val clipboardScope = rememberCoroutineScope()

    val allWorkspaceBooks = remember(workspace) { workspace?.books.orEmpty() }
    val allWorkspaceLessons = remember(workspace) { workspace?.lessons.orEmpty() }
    val booksByKey = remember(allWorkspaceBooks) { allWorkspaceBooks.associateBy { it.bookKey } }
    val questionsById = remember(questions) { questions.associateBy { it.id } }

    // Include empty subjects/books/lessons so teachers can select them before authoring questions or objectives
    val availableSubjects = remember(allWorkspaceBooks, subjectNamesByKey) {
        SubjectCatalogNormalizer.deduplicateSubjects(allWorkspaceBooks, subjectNamesByKey)
    }
    val questionsWithoutCurriculumLink = remember(questions, allWorkspaceLessons) {
        if (allWorkspaceLessons.isEmpty()) 0 else questions.count { question ->
            allWorkspaceLessons.none {
                it.bookKey == question.bookKey &&
                    it.unitKey == question.unitKey &&
                    it.lessonKey == question.lessonKey
            }
        }
    }
    // Derive real partKey options (P01 / P02 / BOTH) from the actual data model rather than inventing a semester field
    val availablePartKeys = remember(allWorkspaceBooks, selectedSubjectKey, subjectNamesByKey) {
        allWorkspaceBooks
            .filter { selectedSubjectKey.isBlank() || SubjectCatalogNormalizer.matchesSubject(it, selectedSubjectKey, subjectNamesByKey) }
            .mapNotNull { it.partKey?.trim()?.uppercase()?.takeIf { pk -> pk.isNotBlank() && pk != "BOTH" } }
            .distinct()
            .sorted()
    }
    val availableBooks = remember(allWorkspaceBooks, selectedSubjectKey, selectedPartKey, subjectNamesByKey) {
        allWorkspaceBooks.filter { book ->
            val matchesSubject = SubjectCatalogNormalizer.matchesSubject(book, selectedSubjectKey, subjectNamesByKey)
            val normalizedPart = book.partKey?.trim()?.uppercase().orEmpty()
            val matchesPart = selectedPartKey.isBlank() || normalizedPart == selectedPartKey || normalizedPart == "BOTH"
            matchesSubject && matchesPart
        }
    }
    val availableUnits = remember(allWorkspaceLessons, selectedBookKey, selectedSubjectKey, selectedPartKey, booksByKey, subjectNamesByKey) {
        allWorkspaceLessons.filter { lesson ->
            val book = booksByKey[lesson.bookKey]
            val matchesSubject = selectedSubjectKey.isBlank() || (book != null && SubjectCatalogNormalizer.matchesSubject(book, selectedSubjectKey, subjectNamesByKey))
            val lessonPart = (lesson.partKey ?: book?.partKey)?.trim()?.uppercase().orEmpty()
            val matchesPart = selectedPartKey.isBlank() || lessonPart == selectedPartKey || lessonPart == "BOTH"
            val matchesBook = selectedBookKey.isBlank() || lesson.bookKey == selectedBookKey
            matchesSubject && matchesPart && matchesBook
        }.distinctBy { it.bookKey to it.unitKey }
    }
    val availableHierarchyLessons = remember(allWorkspaceLessons, selectedBookKey, selectedUnitKey, selectedSubjectKey, selectedPartKey, booksByKey, subjectNamesByKey) {
        allWorkspaceLessons.filter { lesson ->
            val book = booksByKey[lesson.bookKey]
            val matchesSubject = selectedSubjectKey.isBlank() || (book != null && SubjectCatalogNormalizer.matchesSubject(book, selectedSubjectKey, subjectNamesByKey))
            val lessonPart = (lesson.partKey ?: book?.partKey)?.trim()?.uppercase().orEmpty()
            val matchesPart = selectedPartKey.isBlank() || lessonPart == selectedPartKey || lessonPart == "BOTH"
            val matchesBook = selectedBookKey.isBlank() || lesson.bookKey == selectedBookKey
            val matchesUnit = selectedUnitKey.isBlank() || lesson.unitKey == selectedUnitKey
            matchesSubject && matchesPart && matchesBook && matchesUnit
        }
    }

    val hasHierarchyScope = selectedSubjectKey.isNotBlank() ||
        selectedPartKey.isNotBlank() ||
        selectedBookKey.isNotBlank() ||
        selectedUnitKey.isNotBlank() ||
        selectedHierarchyLessonKey.isNotBlank()

    fun matchesHierarchy(bookKey: String, unitKey: String, lessonKey: String): Boolean {
        val book = booksByKey[bookKey]
        val matchesSubject = selectedSubjectKey.isBlank() ||
            (book != null && SubjectCatalogNormalizer.matchesSubject(book, selectedSubjectKey, subjectNamesByKey))
        val normalizedPart = book?.partKey?.trim()?.uppercase().orEmpty()
        val matchesPart = selectedPartKey.isBlank() || normalizedPart == selectedPartKey || normalizedPart == "BOTH"
        val matchesBook = selectedBookKey.isBlank() || bookKey == selectedBookKey
        val matchesUnit = selectedUnitKey.isBlank() || unitKey == selectedUnitKey
        val matchesLesson = selectedHierarchyLessonKey.isBlank() || lessonKey == selectedHierarchyLessonKey
        return matchesSubject && matchesPart && matchesBook && matchesUnit && matchesLesson
    }

    // Unified curriculum-scoped collections shared across ALL 4 tabs, KPIs, and Bloom distribution
    val scopedBankQuestions = remember(
        questions,
        selectedSubjectKey,
        selectedPartKey,
        selectedBookKey,
        selectedUnitKey,
        selectedHierarchyLessonKey,
        booksByKey,
        subjectNamesByKey
    ) {
        questions.filter { item ->
            item.sourceType != QuestionSourceType.INTERACTIVE_CHECKPOINT &&
                !item.id.startsWith("q-int-") &&
                matchesHierarchy(item.bookKey, item.unitKey, item.lessonKey)
        }
    }
    val scopedAssessments = remember(
        assessments,
        questionsById,
        hasHierarchyScope,
        selectedSubjectKey,
        selectedPartKey,
        selectedBookKey,
        selectedUnitKey,
        selectedHierarchyLessonKey,
        booksByKey,
        subjectNamesByKey
    ) {
        if (!hasHierarchyScope) assessments else assessments.filter { asm ->
            asm.questionIds.any { qId ->
                questionsById[qId]?.let { q -> matchesHierarchy(q.bookKey, q.unitKey, q.lessonKey) } == true
            }
        }
    }
    val scopedPendingResponses = remember(
        pendingResponses,
        questionsById,
        hasHierarchyScope,
        selectedSubjectKey,
        selectedPartKey,
        selectedBookKey,
        selectedUnitKey,
        selectedHierarchyLessonKey,
        booksByKey,
        subjectNamesByKey
    ) {
        if (!hasHierarchyScope) pendingResponses else pendingResponses.filter { resp ->
            questionsById[resp.questionId]?.let { q -> matchesHierarchy(q.bookKey, q.unitKey, q.lessonKey) } == true
        }
    }
    val scopedLearningObjectives = remember(
        learningObjectives,
        hasHierarchyScope,
        selectedSubjectKey,
        selectedPartKey,
        selectedBookKey,
        selectedUnitKey,
        selectedHierarchyLessonKey,
        booksByKey,
        subjectNamesByKey
    ) {
        if (!hasHierarchyScope) learningObjectives else learningObjectives.filter { obj ->
            matchesHierarchy(obj.bookKey, obj.unitKey, obj.lessonKey)
        }
    }
    // ConceptEntity stores workspaceId only (no book/unit/lesson columns), so scope mapped concepts via questionConceptMappings
    val questionIdsByConceptId = remember(questionConceptMappings) {
        questionConceptMappings.groupBy(
            keySelector = { it.conceptId },
            valueTransform = { it.questionId }
        )
    }
    val scopedConcepts = remember(
        concepts,
        questionIdsByConceptId,
        questionsById,
        hasHierarchyScope,
        selectedSubjectKey,
        selectedPartKey,
        selectedBookKey,
        selectedUnitKey,
        selectedHierarchyLessonKey,
        booksByKey,
        subjectNamesByKey
    ) {
        if (!hasHierarchyScope) concepts else concepts.filter { concept ->
            val mappedQIds = questionIdsByConceptId[concept.id].orEmpty()
            mappedQIds.isEmpty() || mappedQIds.any { qId ->
                questionsById[qId]?.let { q -> matchesHierarchy(q.bookKey, q.unitKey, q.lessonKey) } == true
            }
        }
    }

    val filtered = remember(
        scopedBankQuestions,
        searchQuery,
        selectedType,
        selectedDifficulty,
        selectedBloomId,
        selectedSourceFilter,
        onlyCurrentLesson,
        onlyLessonPassQuiz,
        selectedLesson
    ) {
        val q = searchQuery.trim()
        scopedBankQuestions.filter { item ->
            val matchesSource = when (selectedSourceFilter) {
                QuestionSourceFilter.ALL -> true
                QuestionSourceFilter.BOOK_EXTRACTED -> item.sourceType == QuestionSourceType.BOOK_EXTRACTED
                QuestionSourceFilter.AI_GENERATED -> item.sourceType == QuestionSourceType.AI_GENERATED ||
                    item.sourceType == QuestionSourceType.AI_REFORMULATED
            }
            val matchesLesson = !onlyCurrentLesson || selectedLesson == null ||
                (item.bookKey == selectedLesson.bookKey && item.unitKey == selectedLesson.unitKey && item.lessonKey == selectedLesson.lessonKey)
            val matchesPassQuiz = !onlyLessonPassQuiz || item.includedInLessonPassQuiz
            val matchesType = selectedType == null || item.type == selectedType
            val matchesDiff = selectedDifficulty == null || item.difficulty == selectedDifficulty
            val matchesBloom = selectedBloomId.isBlank() ||
                com.example.model.BloomLevel.normalize(item.cognitiveLevel) == selectedBloomId
            val matchesSearch = q.isEmpty() ||
                item.prompt.contains(q, ignoreCase = true) ||
                item.lessonTitle.contains(q, ignoreCase = true) ||
                item.conceptTag.contains(q, ignoreCase = true) ||
                item.rationale.contains(q, ignoreCase = true)
            matchesSource && matchesLesson && matchesPassQuiz && matchesType && matchesDiff && matchesBloom && matchesSearch
        }
    }

    val activeSecondaryFilterCount = listOf(
        selectedSourceFilter != QuestionSourceFilter.ALL,
        onlyCurrentLesson || onlyLessonPassQuiz,
        selectedType != null,
        selectedDifficulty != null,
        selectedBloomId.isNotBlank()
    ).count { it }

    val reviewedCount = remember(scopedBankQuestions) { scopedBankQuestions.count { it.reviewed } }
    val duplicatesCount = remember(scopedBankQuestions) { scopedBankQuestions.count { it.isDuplicate } }
    val selectedPassQuizForLesson = remember(questions, selectedLesson) {
        if (selectedLesson != null) {
            LessonQuizSourcePolicy.filterSelectedLessonPassQuizQuestions(questions, selectedLesson)
        } else {
            emptyList()
        }
    }
    val eligibleUnlinkedForSelectedLesson = remember(questions, selectedLesson) {
        if (selectedLesson == null) emptyList()
        else questions.filter { q ->
            q.bookKey == selectedLesson.bookKey &&
                q.unitKey == selectedLesson.unitKey &&
                q.lessonKey == selectedLesson.lessonKey &&
                !q.includedInLessonPassQuiz &&
                LessonQuizSourcePolicy.isEligibleForLessonPassQuiz(q, selectedLesson)
        }
    }
    val selectedPassQuizAllLessons = remember(scopedBankQuestions) {
        LessonQuizSourcePolicy.filterSelectedLessonPassQuizQuestions(scopedBankQuestions, null)
    }
    val effectiveSelectedPassQuizCount = if (selectedLesson != null && !hasHierarchyScope) {
        selectedPassQuizForLesson.size
    } else if (selectedLesson != null) {
        selectedPassQuizForLesson.count { matchesHierarchy(it.bookKey, it.unitKey, it.lessonKey) }
    } else {
        selectedPassQuizAllLessons.size
    }
    val playableQuestions = remember(filtered) {
        filtered.filter { it.reviewed && (it.options.isNotEmpty() || it.correctAnswer.isNotBlank()) }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 1000.dp)
                .fillMaxSize()
                .testTag("question_bank_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Slim M3 Hero Header: title + 3 compact KPIs + single contextual Primary CTA
            item(key = "qb_hero") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = com.example.ui.theme.EduSlateDark
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                androidx.compose.ui.graphics.Brush.linearGradient(
                                    colors = listOf(
                                        com.example.ui.theme.EduSlateDark,
                                        EduGreenDark,
                                        EduGreen.copy(alpha = 0.88f)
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
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(1.dp)
                                ) {
                                    Text(
                                        text = "إدارة الأسئلة والتقويم التربوي",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EduHeroKicker
                                    )
                                    Text(
                                        text = stringResource(R.string.quiz_bank_title),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = EduWhite,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (duplicatesCount > 0) {
                                        Surface(
                                            shape = RoundedCornerShape(20.dp),
                                            color = EduOrange.copy(alpha = 0.24f),
                                            border = BorderStroke(1.dp, EduOrange.copy(alpha = 0.7f))
                                        ) {
                                            Text(
                                                text = "تكرار: $duplicatesCount",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = EduWhite,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    if (onOpenGlobalSearch != null) {
                                        IconButton(
                                            onClick = onOpenGlobalSearch,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("question_bank_global_search_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Search,
                                                contentDescription = "بحث شامل",
                                                tint = EduWhite,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                com.example.ui.components.EduTelemetryChip(
                                    label = "الأسئلة",
                                    value = "${scopedBankQuestions.size}",
                                    accentColor = EduWhite,
                                    modifier = Modifier.weight(1f)
                                )
                                com.example.ui.components.EduTelemetryChip(
                                    label = "معتمد",
                                    value = "$reviewedCount",
                                    accentColor = EduHeroKicker,
                                    modifier = Modifier.weight(1f)
                                )
                                com.example.ui.components.EduTelemetryChip(
                                    label = "تقييمات",
                                    value = "${scopedAssessments.size}",
                                    accentColor = EduYellow,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (canGradeResponses && scopedPendingResponses.isNotEmpty() && activeTab != 2) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = EduOrange.copy(alpha = 0.22f),
                                    border = BorderStroke(1.dp, EduOrange.copy(alpha = 0.7f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { activeTab = 2 }
                                        .testTag("qb_pending_grading_alert")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "لديك ${scopedPendingResponses.size} إجابة بانتظار التصحيح اليدوي",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = EduWhite,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "فتح المراجعة ←",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EduYellow,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                            }
                            if (activeTab == 0 && hasWorkspace && selectedLesson != null) {
                                EduYellowButton(
                                    text = "إضافة سؤال يدوي للدرس الحالي",
                                    onClick = { showAddDialog = true },
                                    icon = Icons.Rounded.Add,
                                    testTag = "add_manual_question_button"
                                )
                            } else if (activeTab == 1 && hasWorkspace && questions.isNotEmpty()) {
                                EduYellowButton(
                                    text = "إنشاء تقييم مؤقت جديد",
                                    onClick = { showCreateAssessmentDialog = true },
                                    icon = Icons.Outlined.Timer,
                                    testTag = "create_assessment_button"
                                )
                            }
                        }
                    }
                }
            }

            // 2. Clean M3 Segmented Tab Bar outside the hero card (equal-width, 48dp touch targets)
            item(key = "qb_tabs") {
                val tabSpecs = buildList {
                    add(Triple(0, "الأسئلة (${scopedBankQuestions.size})", "qb_tab_questions"))
                    add(Triple(1, "التقييمات (${scopedAssessments.size})", "qb_tab_assessments"))
                    if (canGradeResponses) {
                        add(Triple(2, "التصحيح (${scopedPendingResponses.size})", "qb_tab_grading"))
                    }
                    if (canManageConcepts) {
                        add(Triple(3, "المفاهيم (${scopedLearningObjectives.size + scopedConcepts.size})", "qb_tab_concepts"))
                    }
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("qb_tabs_bar"),
                    shape = RoundedCornerShape(14.dp),
                    color = EduWhite,
                    border = BorderStroke(1.dp, EduLine)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        tabSpecs.forEach { (tabId, label, tag) ->
                            val selected = activeTab == tabId
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { activeTab = tabId }
                                    .testTag(tag),
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) EduGreenDark else EduWhite
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 6.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) EduWhite else EduInk,
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Global Curriculum Context Bar (scopes ALL 4 tabs, KPIs, and analytics)
            if (workspace != null) {
                item(key = "qb_hierarchy_filters") {
                    EduPanel(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (workspaces.isNotEmpty()) {
                                    val gradeOptions = workspaces
                                        .sortedByDescending { it.workspaceId == workspace.workspaceId }
                                        .distinctBy { it.gradeKey }
                                        .map { gradeWorkspace ->
                                            EduDropdownOption(
                                                value = gradeWorkspace.workspaceId,
                                                label = CurriculumDisplayFormatter.gradeDisplayName(
                                                    gradeWorkspace.gradeKey,
                                                    gradeNamesByKey,
                                                    gradeWorkspace.title
                                                ),
                                                testTag = "qb_hierarchy_grade_${gradeWorkspace.gradeKey}"
                                            )
                                        }
                                    EduOrderedFilterDropdown(
                                        label = "المسار الأكاديمي",
                                        options = gradeOptions,
                                        selectedValue = workspace.workspaceId,
                                        onSelect = { wsId ->
                                            if (wsId != workspace.workspaceId) onSelectWorkspace(wsId)
                                        },
                                        modifier = Modifier.weight(1f),
                                        testTag = "qb_hierarchy_grade"
                                    )
                                } else {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(EduFieldBg)
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(1.dp)
                                    ) {
                                        Text(
                                            text = "المسار الأكاديمي",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EduGreenDark,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.testTag("qb_hierarchy_grade")
                                        )
                                        Text(
                                            text = gradeNamesByKey[workspace.gradeKey]?.takeIf { it.isNotBlank() } ?: "الصف الحالي",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = EduInk,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (availableSubjects.isNotEmpty()) {
                                    val subjectOptions = buildList {
                                        add(EduDropdownOption("", "كل المواد", testTag = "qb_hierarchy_all_subjects"))
                                        availableSubjects.forEach { subject ->
                                            val display = subjectNamesByKey[subject.canonicalKey]?.takeIf { it.isNotBlank() }
                                                ?: subject.displayName
                                            add(
                                                EduDropdownOption(
                                                    value = subject.canonicalKey,
                                                    label = display,
                                                    count = subject.bookCount,
                                                    testTag = "qb_hierarchy_subject_${subject.canonicalKey}"
                                                )
                                            )
                                        }
                                    }
                                    EduOrderedFilterDropdown(
                                        label = "المادة",
                                        options = subjectOptions,
                                        selectedValue = selectedSubjectKey,
                                        onSelect = { sKey ->
                                            selectedSubjectKey = sKey
                                            selectedPartKey = ""
                                            selectedBookKey = ""
                                            selectedUnitKey = ""
                                            selectedHierarchyLessonKey = ""
                                        },
                                        activeHighlight = selectedSubjectKey.isNotBlank(),
                                        modifier = Modifier.weight(1f),
                                        testTag = "qb_hierarchy_subject_dropdown"
                                    )
                                }
                            }
                            if (availablePartKeys.size > 1 || selectedSubjectKey.isNotBlank() || availableBooks.size > 1) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (availablePartKeys.size > 1) {
                                        val partOptions = buildList {
                                            add(EduDropdownOption("", "كل الأجزاء", testTag = "qb_hierarchy_all_parts"))
                                            availablePartKeys.forEach { pk ->
                                                add(
                                                    EduDropdownOption(
                                                        value = pk,
                                                        label = CurriculumDisplayFormatter.shortPartLabel(pk) ?: pk,
                                                        testTag = "qb_hierarchy_part_${pk.lowercase()}"
                                                    )
                                                )
                                            }
                                        }
                                        EduOrderedFilterDropdown(
                                            label = "الجزء",
                                            options = partOptions,
                                            selectedValue = selectedPartKey,
                                            onSelect = { pk ->
                                                selectedPartKey = pk
                                                selectedBookKey = ""
                                                selectedUnitKey = ""
                                                selectedHierarchyLessonKey = ""
                                            },
                                            activeHighlight = selectedPartKey.isNotBlank(),
                                            modifier = Modifier.weight(1f),
                                            testTag = "qb_hierarchy_part_dropdown"
                                        )
                                    }
                                    if (selectedSubjectKey.isNotBlank() || availableBooks.size > 1) {
                                        val bookOptions = buildList {
                                            add(EduDropdownOption("", "كل الكتب", testTag = "qb_hierarchy_all_books"))
                                            availableBooks.forEach { book ->
                                                add(
                                                    EduDropdownOption(
                                                        value = book.bookKey,
                                                        label = book.title,
                                                        testTag = "qb_hierarchy_book_${book.bookKey}"
                                                    )
                                                )
                                            }
                                        }
                                        EduOrderedFilterDropdown(
                                            label = "الكتاب",
                                            options = bookOptions,
                                            selectedValue = selectedBookKey,
                                            onSelect = { bKey ->
                                                selectedBookKey = bKey
                                                selectedUnitKey = ""
                                                selectedHierarchyLessonKey = ""
                                            },
                                            activeHighlight = selectedBookKey.isNotBlank(),
                                            modifier = Modifier.weight(1f),
                                            testTag = "qb_hierarchy_book_dropdown"
                                        )
                                    }
                                }
                            }
                            if ((selectedBookKey.isNotBlank() && availableUnits.isNotEmpty()) ||
                                (selectedUnitKey.isNotBlank() && availableHierarchyLessons.isNotEmpty())
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (selectedBookKey.isNotBlank() && availableUnits.isNotEmpty()) {
                                        val unitOptions = buildList {
                                            add(EduDropdownOption("", "كل الوحدات", testTag = "qb_hierarchy_all_units"))
                                            availableUnits.forEach { unit ->
                                                add(
                                                    EduDropdownOption(
                                                        value = unit.unitKey,
                                                        label = unit.unitTitle,
                                                        testTag = "qb_hierarchy_unit_${unit.unitKey}"
                                                    )
                                                )
                                            }
                                        }
                                        EduOrderedFilterDropdown(
                                            label = "الوحدة",
                                            options = unitOptions,
                                            selectedValue = selectedUnitKey,
                                            onSelect = { uKey ->
                                                selectedUnitKey = uKey
                                                selectedHierarchyLessonKey = ""
                                            },
                                            activeHighlight = selectedUnitKey.isNotBlank(),
                                            modifier = Modifier.weight(1f),
                                            testTag = "qb_hierarchy_unit_dropdown"
                                        )
                                    }
                                    if (selectedUnitKey.isNotBlank() && availableHierarchyLessons.isNotEmpty()) {
                                        val lessonOptions = buildList {
                                            add(EduDropdownOption("", "كل الدروس", testTag = "qb_hierarchy_all_lessons"))
                                            availableHierarchyLessons.forEach { lesson ->
                                                add(
                                                    EduDropdownOption(
                                                        value = lesson.lessonKey,
                                                        label = lesson.title,
                                                        testTag = "qb_hierarchy_lesson_${lesson.lessonKey}"
                                                    )
                                                )
                                            }
                                        }
                                        EduOrderedFilterDropdown(
                                            label = "الدرس",
                                            options = lessonOptions,
                                            selectedValue = selectedHierarchyLessonKey,
                                            onSelect = { selectedHierarchyLessonKey = it },
                                            activeHighlight = selectedHierarchyLessonKey.isNotBlank(),
                                            modifier = Modifier.weight(1f),
                                            testTag = "qb_hierarchy_lesson_dropdown"
                                        )
                                    }
                                }
                            }
                            if (questionsWithoutCurriculumLink > 0) {
                                Text(
                                    text = "$questionsWithoutCurriculumLink سؤالاً لا يملك ارتباطاً مطابقاً في فهرس دروس مساحة العمل؛ ستظل متاحة في العرض العام.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EduOrange,
                                    modifier = Modifier.testTag("qb_hierarchy_unlinked_questions")
                                )
                            }
                        }
                    }
                }
            }

            if (activeTab == 0) {
                // 4. Compact Search + Filter ModalBottomSheet trigger (frees >40% viewport height)
                item(key = "qb_filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                leadingIcon = {
                                    Icon(imageVector = Icons.Rounded.Search, contentDescription = null, tint = EduMuted)
                                },
                                trailingIcon = if (searchQuery.isNotBlank()) {
                                    {
                                        IconButton(
                                            onClick = { searchQuery = "" },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(Icons.Rounded.Close, contentDescription = "مسح البحث", tint = EduMuted)
                                        }
                                    }
                                } else null,
                                placeholder = {
                                    Text("ابحث في الأسئلة أو الدروس...", style = MaterialTheme.typography.bodyMedium, color = EduMuted)
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = EduWhite,
                                    unfocusedContainerColor = EduWhite,
                                    focusedBorderColor = EduGreen,
                                    unfocusedBorderColor = EduLine,
                                    focusedTextColor = EduInk,
                                    unfocusedTextColor = EduInk
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("question_search_input")
                            )
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (activeSecondaryFilterCount > 0) EduGreenDark else EduWhite,
                                border = BorderStroke(1.dp, if (activeSecondaryFilterCount > 0) EduGreenDark else EduLine),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { showFiltersSheet = true }
                                    .testTag("qb_open_filters_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FilterList,
                                        contentDescription = "تصفية الأسئلة",
                                        tint = if (activeSecondaryFilterCount > 0) EduWhite else EduInk,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (activeSecondaryFilterCount > 0) "فلتر ($activeSecondaryFilterCount)" else "فلتر",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (activeSecondaryFilterCount > 0) EduWhite else EduInk,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        if (activeSecondaryFilterCount > 0) {
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("qb_active_filters_row"),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (selectedSourceFilter != QuestionSourceFilter.ALL) {
                                    EduPill(
                                        text = "${selectedSourceFilter.labelAr} ×",
                                        active = true,
                                        onClick = { selectedSourceFilterName = QuestionSourceFilter.ALL.name },
                                        testTag = "qb_active_chip_source"
                                    )
                                }
                                if (onlyCurrentLesson) {
                                    EduPill(
                                        text = "الدرس الحالي ×",
                                        active = true,
                                        onClick = { onlyCurrentLesson = false },
                                        testTag = "qb_active_chip_lesson"
                                    )
                                }
                                if (onlyLessonPassQuiz) {
                                    EduPill(
                                        text = "اختبار الاجتياز ×",
                                        active = true,
                                        onClick = { onlyLessonPassQuiz = false },
                                        testTag = "qb_active_chip_pass_quiz"
                                    )
                                }
                                selectedType?.let { type ->
                                    EduPill(
                                        text = "${type.labelAr} ×",
                                        active = true,
                                        onClick = { selectedTypeName = "" },
                                        testTag = "qb_active_chip_type"
                                    )
                                }
                                selectedDifficulty?.let { diff ->
                                    EduPill(
                                        text = "${diff.labelAr} ×",
                                        active = true,
                                        onClick = { selectedDifficultyName = "" },
                                        testTag = "qb_active_chip_diff"
                                    )
                                }
                                if (selectedBloomId.isNotBlank()) {
                                    val bloomLabel = com.example.model.BloomLevel.entries
                                        .firstOrNull { it.id == selectedBloomId }?.labelAr ?: selectedBloomId
                                    EduPill(
                                        text = "بلوم: $bloomLabel ×",
                                        active = true,
                                        onClick = { selectedBloomId = "" },
                                        testTag = "qb_active_chip_bloom"
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        selectedSourceFilterName = QuestionSourceFilter.ALL.name
                                        onlyCurrentLesson = false
                                        onlyLessonPassQuiz = false
                                        selectedTypeName = ""
                                        selectedDifficultyName = ""
                                        selectedBloomId = ""
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("qb_clear_filters_button")
                                ) {
                                    Text("مسح الكل", color = EduRed, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // 5. Compact Lesson Pass Quiz Ribbon (teacher authoring status before preview controls)
                item(key = "qb_pass_quiz_summary") {
                    EduPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lesson_pass_quiz_summary_card"),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        borderColor = if (effectiveSelectedPassQuizCount > 0) EduGreen else EduLine,
                        containerColor = if (effectiveSelectedPassQuizCount > 0) EduMint.copy(alpha = 0.25f) else EduWhite
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = if (selectedLesson != null) {
                                        "اجتياز الدرس: ${selectedLesson.title}"
                                    } else {
                                        "أسئلة اختبار اجتياز الدرس"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = EduInk,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "المختار: $effectiveSelectedPassQuizCount • الإجمالي: ${selectedPassQuizAllLessons.size}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (effectiveSelectedPassQuizCount > 0) EduGreenDark else EduMuted,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.testTag("lesson_pass_quiz_selected_count")
                                )
                            }
                            if (selectedLesson != null && eligibleUnlinkedForSelectedLesson.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { onIncludeAllEligiblePassQuiz(selectedLesson) },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, EduGreenDark),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("qb_include_eligible_pass_quiz_button")
                                ) {
                                    Text(
                                        text = "إدراج المؤهل (${eligibleUnlinkedForSelectedLesson.size})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EduGreenDark,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        if (effectiveSelectedPassQuizCount == 0) {
                            Text(
                                text = "لم يُختر سؤال لاجتياز الدرس بعد — فعّل التبديل على الأسئلة المعتمدة.",
                                style = MaterialTheme.typography.labelSmall,
                                color = EduOrange,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("lesson_pass_quiz_empty_state")
                            )
                        }
                    }
                }

                // 6. Dedicated Student Preview Strip (only shown when playable questions exist)
                if (playableQuestions.isNotEmpty()) {
                    item(key = "qb_student_preview_strip") {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("qb_student_preview_strip"),
                            shape = RoundedCornerShape(14.dp),
                            color = EduWhite,
                            border = BorderStroke(1.dp, EduLine)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "معاينة كطالب",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EduMuted,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.weight(1f))
                                Button(
                                    onClick = { showQuizDialog = true },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = EduGreenDark,
                                        contentColor = EduWhite,
                                        disabledContainerColor = EduFieldBg,
                                        disabledContentColor = EduMuted
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("start_interactive_quiz_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("اختبار تفاعلي", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { showFlashcardsDialog = true },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, EduGreenDark.copy(alpha = 0.45f)),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("start_flashcards_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Style,
                                        contentDescription = null,
                                        tint = EduGreenDark,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("بطاقات مراجعة", color = EduGreenDark, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // 7. Collapsible Bloom Distribution Ribbon (keeps questions prominently visible)
                item(key = "qb_bloom_distribution") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { bloomExpanded = !bloomExpanded }
                                .testTag("qb_bloom_toggle_header"),
                            shape = RoundedCornerShape(12.dp),
                            color = EduWhite,
                            border = BorderStroke(1.dp, if (selectedBloomId.isNotBlank()) EduPurple else EduLine)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (selectedBloomId.isNotBlank()) {
                                        val bLabel = com.example.model.BloomLevel.entries.firstOrNull { it.id == selectedBloomId }?.labelAr ?: selectedBloomId
                                        "توزيع مستويات بلوم • نشط: $bLabel"
                                    } else {
                                        "توزيع مستويات بلوم (${scopedBankQuestions.size} سؤال)"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selectedBloomId.isNotBlank()) EduPurple else EduInk,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(
                                    imageVector = if (bloomExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = if (bloomExpanded) "طي توزيع بلوم" else "عرض توزيع بلوم",
                                    tint = EduMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        if (bloomExpanded) {
                            com.example.ui.components.BloomDistributionCard(
                                questions = scopedBankQuestions,
                                objectives = scopedLearningObjectives,
                                selectedBloomId = selectedBloomId,
                                onSelectBloom = { selectedBloomId = it }
                            )
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item(key = "qb_empty") {
                        EduPanel(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Quiz,
                                    contentDescription = null,
                                    tint = EduGreenDark,
                                    modifier = Modifier.size(24.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "لا توجد أسئلة محفوظة حتى الآن",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = EduInk
                                    )
                                    Text(
                                        text = "ولّد أسئلة من استوديو المحتوى ثم اضغط «حفظ في بنك الأسئلة»، أو أضف سؤالاً يدوياً.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = EduMuted
                                    )
                                }
                            }
                            if (selectedLesson != null) {
                                OutlinedButton(
                                    onClick = onOpenStudio,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, EduGreen),
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Text("الذهاب إلى استوديو المحتوى للتوليد", color = EduGreenDark)
                                }
                            }
                        }
                    }
                } else {
                    items(
                        items = filtered,
                        key = { it.id }
                    ) { item ->
                        QuestionBankCard(
                            item = item,
                            stats = questionStats[item.id],
                            targetLesson = if (onlyCurrentLesson) selectedLesson else null,
                            onEdit = { editingQuestion = item },
                            onToggleReviewed = { onToggleReviewed(item.id, item.reviewed) },
                            onToggleLessonPassQuiz = {
                                onSetLessonPassQuizMembership(item.id, !item.includedInLessonPassQuiz)
                            },
                            onDelete = { onDeleteQuestion(item.id) }
                        )
                    }
                }
            } else if (activeTab == 1) {
                if (scopedAssessments.isNotEmpty()) {
                    item(key = "asm_filter_bar") {
                        val kindOptions = buildList {
                            add(EduDropdownOption<AssessmentKind?>(null, "كل أنواع التقييم", count = scopedAssessments.size))
                            AssessmentKind.entries.forEach { kind ->
                                add(
                                    EduDropdownOption<AssessmentKind?>(
                                        value = kind,
                                        label = kind.labelAr,
                                        count = scopedAssessments.count { it.kind == kind },
                                        testTag = "qb_asm_kind_${kind.id}"
                                    )
                                )
                            }
                        }
                        EduOrderedFilterDropdown(
                            label = "تصفية التقييمات حسب النوع",
                            options = kindOptions,
                            selectedValue = selectedAssessmentKindFilter,
                            onSelect = { selectedAssessmentKindFilterName = it?.name.orEmpty() },
                            activeHighlight = selectedAssessmentKindFilter != null,
                            testTag = "qb_assessment_kind_dropdown"
                        )
                    }
                }
                val visibleAssessments = if (selectedAssessmentKindFilter == null) {
                    scopedAssessments
                } else {
                    scopedAssessments.filter { it.kind == selectedAssessmentKindFilter }
                }
                if (visibleAssessments.isEmpty()) {
                    item(key = "asm_empty") {
                        EduPanel(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = if (scopedAssessments.isEmpty()) "لا توجد تقييمات مؤقتة ضمن النطاق الحالي" else "لا توجد تقييمات مطابقة للنوع المحدد",
                                style = MaterialTheme.typography.titleSmall,
                                color = EduInk
                            )
                            Text(
                                text = "أنشئ اختباراً قبلياً أو تكوينياً أو نهائياً من أسئلة البنك مع مؤقت زمني ونسبة نجاح.",
                                style = MaterialTheme.typography.bodySmall,
                                color = EduMuted
                            )
                        }
                    }
                } else {
                    items(items = visibleAssessments, key = { "asm_${it.id}" }) { asm ->
                        val resolvedQs = remember(asm, questions) {
                            val byId = questions.associateBy { it.id }
                            asm.questionIds.mapNotNull { byId[it] }
                        }
                        AssessmentCard(
                            assessment = asm,
                            resolvedCount = resolvedQs.size,
                            onStartExam = { activeTimedAssessment = asm },
                            onEdit = { editingAssessment = asm },
                            onExportMarkdown = { onExportAssessmentMarkdown(asm) },
                            onCopyMarkdown = {
                                val md = QuestionBankEngine.exportAssessmentMarkdown(asm, resolvedQs)
                                clipboardScope.launch {
                                    clipboard.setClipEntry(
                                        ClipEntry(ClipData.newPlainText("assessment_markdown", md))
                                    )
                                }
                            },
                            onDelete = { onDeleteAssessment(asm.id) }
                        )
                    }
                }

                if (attempts.isNotEmpty()) {
                    item(key = "attempts_heading") {
                        Text(
                            text = "سجل محاولات التقييم (${attempts.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = EduInk,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                    items(items = attempts, key = { "att_${it.id}" }) { att ->
                        val proctorStatus = ExamProctoringStatus.fromId(att.proctoringStatus)
                        EduPanel(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = if (att.passed) EduGreen else EduOrange,
                            containerColor = if (att.passed) EduMint.copy(alpha = 0.25f) else EduWhite
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = att.assessmentTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = EduInk
                                    )
                                    Text(
                                        text = "${att.correctCount}/${att.totalQuestions} (${att.scorePercent}%) • ${att.durationSeconds}ث • +${att.earnedXp} XP",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = EduMuted
                                    )
                                    if (att.proctored) {
                                        val proctorColor = when (proctorStatus) {
                                            ExamProctoringStatus.CLEAN -> EduGreenDark
                                            ExamProctoringStatus.WARNING -> EduOrange
                                            ExamProctoringStatus.FLAGGED -> EduRed
                                            ExamProctoringStatus.UNPROCTORED -> EduMuted
                                        }
                                        Text(
                                            text = "${proctorStatus.labelAr} • خروج: ${att.focusLossCount}${if (att.proctoringNotes.isNotBlank()) " (${att.proctoringNotes})" else ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = proctorColor
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (att.passed) EduMint else EduOrange.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = when {
                                            att.gradingStatus == "PENDING_REVIEW" -> "بانتظار تصحيح ${att.pendingReviewCount}"
                                            att.passed -> "ناجح"
                                            else -> "لم يجتز"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (att.passed) EduGreenDark else EduOrange,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (activeTab == 2 && canGradeResponses) {
                if (scopedPendingResponses.isEmpty()) {
                    item(key = "grading_queue_empty") {
                        EduPanel(modifier = Modifier.fillMaxWidth()) {
                            Text("لا توجد إجابات بانتظار التصحيح ضمن النطاق الحالي", style = MaterialTheme.typography.titleSmall, color = EduInk)
                            Text(
                                "ستظهر هنا إجابات أسئلة الإجابة القصيرة وإكمال الفراغ واكتشف الخطأ وصحّح الخطأ بعد تسليمها.",
                                style = MaterialTheme.typography.bodySmall,
                                color = EduMuted
                            )
                        }
                    }
                } else {
                    items(items = scopedPendingResponses, key = { "response_${it.responseId}" }) { response ->
                        TeacherResponseReviewCard(
                            response = response,
                            learnerDisplayName = learnerNamesById[response.userId] ?: response.userId,
                            onRequestAi = { onRequestAiResponseGrade(response.responseId) },
                            onRejectAi = { onRejectAiResponseGrade(response.responseId) },
                            onFinalize = { points, feedback, override, acceptAi ->
                                onFinalizeResponseGrade(response.responseId, points, feedback, override, acceptAi)
                            }
                        )
                    }
                }
            } else if (activeTab == 3 && canManageConcepts) {
                val lessonTitleByTriple = workspace?.lessons.orEmpty().associate {
                    Triple(it.bookKey, it.unitKey, it.lessonKey) to it.title
                }
                val visibleObjectives = scopedLearningObjectives.filter { obj ->
                    when (conceptStatusFilter) {
                        "APPROVED" -> obj.reviewStatus == "APPROVED"
                        "DRAFT" -> obj.reviewStatus != "APPROVED"
                        else -> true
                    }
                }
                val visibleConcepts = scopedConcepts.filter { c ->
                    when (conceptStatusFilter) {
                        "APPROVED" -> c.reviewStatus == "APPROVED"
                        "DRAFT" -> c.reviewStatus != "APPROVED"
                        else -> true
                    }
                }
                item(key = "concept_management_header") {
                    EduPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("المفاهيم والأهداف المصنّفة حسب المهمة", style = MaterialTheme.typography.titleMedium, color = EduInk)
                            Text(
                                "أدر أهداف التعلم ومفاهيم الدرس بدليل مصدر معتمد واربطها بالأسئلة منظمَة حسب نوع المهمة.",
                                style = MaterialTheme.typography.bodySmall,
                                color = EduMuted
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                EduOrderedFilterDropdown(
                                    label = "المهمة",
                                    options = listOf(
                                        EduDropdownOption("ALL", "الأهداف والمفاهيم", count = scopedLearningObjectives.size + scopedConcepts.size),
                                        EduDropdownOption("OBJECTIVES", TaskType.OBJECTIVES.labelAr, count = scopedLearningObjectives.size),
                                        EduDropdownOption("CONCEPTS", TaskType.CONCEPTS.labelAr, count = scopedConcepts.size)
                                    ),
                                    selectedValue = conceptTaskFilter,
                                    onSelect = { conceptTaskFilter = it },
                                    activeHighlight = conceptTaskFilter != "ALL",
                                    modifier = Modifier.weight(1f),
                                    testTag = "qb_concepts_task_filter_dropdown"
                                )
                                EduOrderedFilterDropdown(
                                    label = "حالة الاعتماد",
                                    options = listOf(
                                        EduDropdownOption("ALL", "الكل"),
                                        EduDropdownOption("APPROVED", "معتمد فقط"),
                                        EduDropdownOption("DRAFT", "مسودة فقط")
                                    ),
                                    selectedValue = conceptStatusFilter,
                                    onSelect = { conceptStatusFilter = it },
                                    activeHighlight = conceptStatusFilter != "ALL",
                                    modifier = Modifier.weight(1f),
                                    testTag = "qb_concepts_status_filter_dropdown"
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { showObjectiveDialog = true },
                                    enabled = selectedLesson != null || !workspace?.lessons.isNullOrEmpty(),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, EduBlue),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("add_objective_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, tint = EduBlue, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("إضافة هدف", color = EduBlue, style = MaterialTheme.typography.labelLarge)
                                }
                                Button(
                                    onClick = { showConceptDialog = true },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = EduGreen, contentColor = EduWhite),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("add_concept_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("إضافة مفهوم", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }

                if (conceptTaskFilter == "ALL" || conceptTaskFilter == "OBJECTIVES") {
                    item(key = "objectives_group_header") {
                        EduSectionHeader(
                            title = "${TaskType.OBJECTIVES.labelAr} (${visibleObjectives.size})",
                            subtitle = TaskType.OBJECTIVES.category.labelAr
                        )
                    }
                    if (visibleObjectives.isEmpty()) {
                        item(key = "objectives_empty") {
                            EduPanel(modifier = Modifier.fillMaxWidth()) {
                                Text("لا توجد أهداف تعلم محفوظة ضمن التصفية الحالية", style = MaterialTheme.typography.titleSmall, color = EduInk)
                                Text("أنشئ هدفاً تعليمياً يدوياً أو اعتمد مسودة أهداف من الاستوديو.", style = MaterialTheme.typography.bodySmall, color = EduMuted)
                            }
                        }
                    } else {
                        items(items = visibleObjectives, key = { "obj_${it.id}" }) { obj ->
                            val lessonTitle = lessonTitleByTriple[Triple(obj.bookKey, obj.unitKey, obj.lessonKey)] ?: "درس محدد"
                            EduPanel(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("objective_card_${obj.id}")
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(obj.title, style = MaterialTheme.typography.titleSmall, color = EduInk)
                                            Text(
                                                text = "$lessonTitle • ${CurriculumDisplayFormatter.cognitiveLevelLabel(obj.cognitiveLevel)} • أولوية: ${CurriculumDisplayFormatter.objectivePriorityLabel(obj.priority)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = EduMuted
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = { editingObjective = obj },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("edit_objective_${obj.id}")
                                            ) {
                                                Icon(Icons.Rounded.Edit, contentDescription = "تعديل الهدف", tint = EduPurple)
                                            }
                                            IconButton(
                                                onClick = { onDeleteLearningObjective(obj.id) },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("delete_objective_${obj.id}")
                                            ) {
                                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف الهدف", tint = EduRed)
                                            }
                                        }
                                    }
                                    if (obj.description.isNotBlank()) {
                                        Text(obj.description, style = MaterialTheme.typography.bodySmall, color = EduInk)
                                    }
                                    if (obj.performanceIndicator.isNotBlank()) {
                                        Text("مؤشر الأداء: ${obj.performanceIndicator}", style = MaterialTheme.typography.bodySmall, color = EduGreenDark)
                                    }
                                    if (obj.sourceEvidence.isNotBlank()) {
                                        Text("دليل المصدر: ${obj.sourceEvidence}", style = MaterialTheme.typography.labelSmall, color = EduMuted)
                                    }
                                }
                            }
                        }
                    }
                }

                if (conceptTaskFilter == "ALL" || conceptTaskFilter == "CONCEPTS") {
                    item(key = "concepts_group_header") {
                        EduSectionHeader(
                            title = "${TaskType.CONCEPTS.labelAr} (${visibleConcepts.size})",
                            subtitle = TaskType.CONCEPTS.category.labelAr
                        )
                    }
                    if (visibleConcepts.isEmpty()) {
                        item(key = "concepts_empty") {
                            EduPanel(modifier = Modifier.fillMaxWidth()) {
                                Text("لا توجد مفاهيم محفوظة ضمن التصفية الحالية", style = MaterialTheme.typography.titleSmall, color = EduInk)
                                Text("ابدأ بإضافة مفهوم مع دليل من نص الدرس.", style = MaterialTheme.typography.bodySmall, color = EduMuted)
                            }
                        }
                    } else {
                        items(items = visibleConcepts, key = { "concept_${it.id}" }) { concept ->
                            EduPanel(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("concept_card_${concept.id}")
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = concept.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = EduInk,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (concept.reviewStatus == "APPROVED") EduMint else EduOrange.copy(alpha = 0.15f)
                                        ) {
                                            Text(
                                                if (concept.reviewStatus == "APPROVED") "معتمد" else "مسودة",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (concept.reviewStatus == "APPROVED") EduGreenDark else EduOrange,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { editingConcept = concept },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("edit_concept_${concept.id}")
                                        ) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "تعديل المفهوم", tint = EduPurple)
                                        }
                                        IconButton(
                                            onClick = { onDeleteConcept(concept.id) },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("delete_concept_${concept.id}")
                                        ) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف المفهوم", tint = EduRed)
                                        }
                                    }
                                    if (concept.description.isNotBlank()) {
                                        Text(concept.description, style = MaterialTheme.typography.bodySmall, color = EduMuted)
                                    }
                                    Text("دليل المصدر: ${concept.sourceEvidence}", style = MaterialTheme.typography.bodySmall, color = EduInk)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (concept.reviewStatus == "DRAFT") {
                                            OutlinedButton(
                                                onClick = { onApproveConcept(concept.id) },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("approve_concept_${concept.id}")
                                            ) { Text("اعتماد المفهوم") }
                                        } else {
                                            OutlinedButton(
                                                onClick = { mappingConcept = concept },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("map_concept_questions_${concept.id}")
                                            ) { Text("ربط بالأسئلة") }
                                            if (onGenerateConceptRemediation != null) {
                                                OutlinedButton(
                                                    onClick = {
                                                        onGenerateConceptRemediation(
                                                            concept.conceptKey.ifBlank { concept.title },
                                                            TaskType.REMEDIATION
                                                        )
                                                    },
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("qb_remediate_concept_${concept.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.AutoAwesome,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("توليد علاج")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFiltersSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showFiltersSheet = false },
            sheetState = sheetState,
            containerColor = EduWhite,
            modifier = Modifier.testTag("qb_filters_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "تصفية الأسئلة",
                        style = MaterialTheme.typography.titleMedium,
                        color = EduInk,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(
                        onClick = {
                            selectedSourceFilterName = QuestionSourceFilter.ALL.name
                            onlyCurrentLesson = false
                            onlyLessonPassQuiz = false
                            selectedTypeName = ""
                            selectedDifficultyName = ""
                            selectedBloomId = ""
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("مسح الكل", color = EduRed, style = MaterialTheme.typography.labelLarge)
                    }
                }
                HorizontalDivider(color = EduLine)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier.testTag("qb_source_filter_dropdown"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "مصدر الأسئلة",
                            style = MaterialTheme.typography.labelLarge,
                            color = EduInk,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QuestionSourceFilter.entries.forEach { sf ->
                                EduPill(
                                    text = sf.labelAr,
                                    active = selectedSourceFilter == sf,
                                    onClick = { selectedSourceFilterName = sf.name },
                                    testTag = "qb_source_filter_${sf.name.lowercase()}"
                                )
                            }
                        }
                    }
                    val scopeSelected = when {
                        onlyLessonPassQuiz -> "PASS_QUIZ"
                        onlyCurrentLesson && selectedLesson != null -> "CURRENT_LESSON"
                        else -> "ALL_SCOPE"
                    }
                    Column(
                        modifier = Modifier.testTag("qb_scope_filter_dropdown"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "النطاق والاجتياز",
                            style = MaterialTheme.typography.labelLarge,
                            color = EduInk,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EduPill(
                                text = "كل الدروس (${scopedBankQuestions.size})",
                                active = scopeSelected == "ALL_SCOPE",
                                onClick = {
                                    onlyLessonPassQuiz = false
                                    onlyCurrentLesson = false
                                },
                                testTag = "qb_filter_scope_all"
                            )
                            if (selectedLesson != null) {
                                EduPill(
                                    text = "الدرس الحالي",
                                    active = scopeSelected == "CURRENT_LESSON",
                                    onClick = {
                                        onlyLessonPassQuiz = false
                                        onlyCurrentLesson = true
                                    },
                                    testTag = "qb_filter_current_lesson"
                                )
                            }
                            EduPill(
                                text = "اختبار الاجتياز (${selectedPassQuizAllLessons.size})",
                                active = scopeSelected == "PASS_QUIZ",
                                onClick = {
                                    onlyLessonPassQuiz = true
                                    onlyCurrentLesson = false
                                },
                                testTag = "qb_filter_pass_quiz_only"
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.testTag("qb_type_filter_dropdown"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "نوع السؤال",
                            style = MaterialTheme.typography.labelLarge,
                            color = EduInk,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EduPill(
                                text = "كل الأنواع",
                                active = selectedType == null,
                                onClick = { selectedTypeName = "" },
                                testTag = "qb_type_all"
                            )
                            QuestionType.entries.forEach { t ->
                                EduPill(
                                    text = t.labelAr,
                                    active = selectedType == t,
                                    onClick = { selectedTypeName = if (selectedType == t) "" else t.name },
                                    testTag = "qb_type_${t.id}"
                                )
                            }
                        }
                    }
                    Column(
                        modifier = Modifier.testTag("qb_difficulty_filter_dropdown"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "مستوى الصعوبة",
                            style = MaterialTheme.typography.labelLarge,
                            color = EduInk,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EduPill(
                                text = "كل المستويات",
                                active = selectedDifficulty == null,
                                onClick = { selectedDifficultyName = "" },
                                testTag = "qb_diff_all"
                            )
                            QuestionDifficulty.entries.forEach { d ->
                                EduPill(
                                    text = d.labelAr,
                                    active = selectedDifficulty == d,
                                    onClick = { selectedDifficultyName = if (selectedDifficulty == d) "" else d.name },
                                    testTag = "qb_diff_${d.name.lowercase()}"
                                )
                            }
                        }
                    }
                    Text(
                        text = "مستوى بلوم المعرفي",
                        style = MaterialTheme.typography.labelLarge,
                        color = EduInk,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EduPill(
                            text = "الكل",
                            active = selectedBloomId.isBlank(),
                            onClick = { selectedBloomId = "" },
                            testTag = "qb_sheet_bloom_all"
                        )
                        com.example.model.BloomLevel.entries.forEach { level ->
                            EduPill(
                                text = level.labelAr,
                                active = selectedBloomId == level.id,
                                onClick = { selectedBloomId = if (selectedBloomId == level.id) "" else level.id },
                                testTag = "qb_sheet_bloom_${level.id}"
                            )
                        }
                    }
                }
                HorizontalDivider(color = EduLine)
                Button(
                    onClick = { showFiltersSheet = false },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EduGreenDark, contentColor = EduWhite),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("qb_filters_sheet_apply_button")
                ) {
                    Text("عرض النتائج (${filtered.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showConceptDialog) {
        ConceptEditorDialog(
            dialogTitle = "إضافة مفهوم تعليمي",
            onDismiss = { showConceptDialog = false },
            onSave = { key, title, description, evidence ->
                onCreateConceptDraft(key, title, description, evidence)
                showConceptDialog = false
            }
        )
    }
    editingConcept?.let { concept ->
        ConceptEditorDialog(
            dialogTitle = "تعديل المفهوم التعليمي",
            initialKey = concept.conceptKey,
            initialTitle = concept.title,
            initialDescription = concept.description,
            initialEvidence = concept.sourceEvidence,
            isEditing = true,
            onDismiss = { editingConcept = null },
            onSave = { _, title, description, evidence ->
                onUpdateConcept(concept.id, title, description, evidence)
                editingConcept = null
            }
        )
    }
    if (showObjectiveDialog) {
        val targetLesson = selectedLesson ?: workspace?.lessons?.firstOrNull()
        if (targetLesson != null) {
            LearningObjectiveEditorDialog(
                dialogTitle = "إضافة هدف تعليمي",
                onDismiss = { showObjectiveDialog = false },
                onSave = { key, title, desc, indicator, level, evidence, priority ->
                    onCreateLearningObjective(targetLesson, key, title, desc, indicator, level, evidence, priority)
                    showObjectiveDialog = false
                }
            )
        }
    }
    editingObjective?.let { obj ->
        LearningObjectiveEditorDialog(
            dialogTitle = "تعديل الهدف التعليمي",
            initialKey = obj.objectiveKey,
            initialTitle = obj.title,
            initialDescription = obj.description,
            initialIndicator = obj.performanceIndicator,
            initialLevel = obj.cognitiveLevel,
            initialEvidence = obj.sourceEvidence,
            initialPriority = obj.priority,
            isEditing = true,
            onDismiss = { editingObjective = null },
            onSave = { _, title, desc, indicator, level, evidence, priority ->
                onUpdateLearningObjective(obj.id, title, desc, indicator, level, evidence, priority)
                editingObjective = null
            }
        )
    }
    mappingConcept?.let { concept ->
        val initiallyLinked = remember(concept.id, questionConceptMappings) {
            questionConceptMappings
                .filter { it.conceptId == concept.id }
                .map { it.questionId }
                .toSet()
        }
        ConceptQuestionMappingDialog(
            concept = concept,
            questions = questions.filter { it.reviewed },
            initiallyLinkedQuestionIds = initiallyLinked,
            onDismiss = { mappingConcept = null },
            onSave = { questionIds ->
                onSyncConceptQuestions(concept.id, questionIds)
                mappingConcept = null
            }
        )
    }

    if (showAddDialog) {
        QuestionEditorDialog(
            dialogTitle = "إضافة سؤال جديد",
            initialConcept = selectedLesson?.title.orEmpty(),
            onDismiss = { showAddDialog = false },
            onSave = { type, prompt, options, correctAnswer, rationale, diff, conceptTag, _, cognitiveLevel, rubricCriteria ->
                if (onAddManualQuestionWithBloom != null) {
                    onAddManualQuestionWithBloom(type, prompt, options, correctAnswer, rationale, diff, conceptTag, cognitiveLevel, rubricCriteria)
                } else {
                    onAddManualQuestion(type, prompt, options, correctAnswer, rationale, diff, conceptTag)
                }
                showAddDialog = false
            }
        )
    }

    editingQuestion?.let { qToEdit ->
        QuestionEditorDialog(
            dialogTitle = "تعديل السؤال والمفهوم",
            initialType = qToEdit.type,
            initialDifficulty = qToEdit.difficulty,
            initialPrompt = qToEdit.prompt,
            initialOptions = qToEdit.options,
            initialCorrectAnswer = qToEdit.correctAnswer,
            initialRationale = qToEdit.rationale,
            initialConcept = qToEdit.conceptTag.ifBlank { qToEdit.lessonTitle },
            initialReviewed = qToEdit.reviewed,
            initialCognitiveLevel = qToEdit.cognitiveLevel,
            initialRubricCriteria = qToEdit.rubricCriteria,
            showReviewedToggle = true,
            preserveSourceText = qToEdit.sourceType == QuestionSourceType.BOOK_EXTRACTED,
            onDismiss = { editingQuestion = null },
            onSave = { type, prompt, options, correctAnswer, rationale, diff, conceptTag, reviewed, cognitiveLevel, rubricCriteria ->
                if (onUpdateQuestionWithBloom != null) {
                    onUpdateQuestionWithBloom(qToEdit.id, type, prompt, options, correctAnswer, rationale, diff, conceptTag, reviewed, cognitiveLevel, rubricCriteria)
                } else {
                    onUpdateQuestion(qToEdit.id, type, prompt, options, correctAnswer, rationale, diff, conceptTag, reviewed)
                }
                editingQuestion = null
            }
        )
    }

    if (showQuizDialog && playableQuestions.isNotEmpty()) {
        InteractiveQuizDialog(
            questions = playableQuestions.take(15),
            questionStats = questionStats,
            passPercent = lessonQuizPassPercent,
            onDismiss = { showQuizDialog = false },
            onFinished = { correct, total, xp, recordedAnswers, pendingReviewCount ->
                onRecordQuestionAttempts(playableQuestions.take(15), recordedAnswers, "bank_quiz")
                onQuizCompleted(correct, total, xp, pendingReviewCount)
            }
        )
    }

    if (showFlashcardsDialog && playableQuestions.isNotEmpty()) {
        FlashcardsDialog(
            questions = playableQuestions.take(20),
            onDismiss = { showFlashcardsDialog = false }
        )
    }

    if (showCreateAssessmentDialog) {
        AssessmentEditorDialog(
            dialogTitle = "إنشاء تقييم مؤقت جديد",
            questions = questions.filter { it.reviewed },
            defaultPassPercent = lessonQuizPassPercent,
            onDismiss = { showCreateAssessmentDialog = false },
            onSave = { title, kind, qIds, minutes, passPercent, proctored, aiQuestionsOnly ->
                onCreateAssessment(title, kind, qIds, minutes, passPercent, proctored, aiQuestionsOnly)
                showCreateAssessmentDialog = false
            }
        )
    }

    editingAssessment?.let { asm ->
        AssessmentEditorDialog(
            dialogTitle = "تعديل التقييم",
            questions = questions.filter { it.reviewed },
            defaultPassPercent = asm.passScorePercent,
            initialTitle = asm.title,
            initialKind = asm.kind,
            initialMinutes = asm.timeLimitMinutes,
            initialSelectedQuestionIds = asm.questionIds,
            initialProctored = asm.proctored,
            initialAiOnly = asm.aiQuestionsOnly,
            onDismiss = { editingAssessment = null },
            onSave = { title, kind, qIds, minutes, passPercent, proctored, aiQuestionsOnly ->
                onUpdateAssessment(asm.id, title, kind, qIds, minutes, passPercent, proctored, aiQuestionsOnly)
                editingAssessment = null
            }
        )
    }

    activeTimedAssessment?.let { asm ->
        com.example.ui.components.AssessmentLaunchGuardAndRunner(
            assessment = asm,
            allQuestions = questions,
            questionStats = questionStats,
            onDismiss = { activeTimedAssessment = null },
            onRecordAssessmentAttempt = onRecordAssessmentAttempt
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuestionBankCard(
    item: QuestionItem,
    stats: QuestionMasteryStats?,
    targetLesson: LessonRef?,
    onEdit: () -> Unit,
    onToggleReviewed: () -> Unit,
    onToggleLessonPassQuiz: () -> Unit,
    onDelete: () -> Unit
) {
    val ineligibilityReason = remember(item, targetLesson) {
        LessonQuizSourcePolicy.lessonPassQuizIneligibilityReasonAr(item, targetLesson)
    }
    val isEligibleForPassQuiz = ineligibilityReason == null
    EduPanel(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("question_card_${item.id}"),
        borderColor = if (item.reviewed) EduGreen else EduLine,
        containerColor = if (item.reviewed) EduMint.copy(alpha = 0.25f) else EduWhite
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(shape = RoundedCornerShape(8.dp), color = EduLilac) {
                    Text(
                        text = item.type.labelAr,
                        style = MaterialTheme.typography.labelSmall,
                        color = EduPurple,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                if (item.sourceType == QuestionSourceType.BOOK_EXTRACTED) {
                    Surface(shape = RoundedCornerShape(8.dp), color = EduMint) {
                        Text("سؤال من الكتاب", style = MaterialTheme.typography.labelSmall, color = EduGreenDark, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                    }
                } else if (item.sourceType == QuestionSourceType.AI_GENERATED || item.sourceType == QuestionSourceType.AI_REFORMULATED) {
                    Surface(shape = RoundedCornerShape(8.dp), color = EduLilac) {
                        Text("سؤال AI للامتحان", style = MaterialTheme.typography.labelSmall, color = EduPurple, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                    }
                }
                if (item.sourceType != QuestionSourceType.BOOK_EXTRACTED) {
                    Surface(shape = RoundedCornerShape(8.dp), color = EduBg) {
                        Text(
                            text = item.difficulty.labelAr,
                            style = MaterialTheme.typography.labelSmall,
                            color = EduBlue,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                if (item.cognitiveLevel.isNotBlank()) {
                    com.example.ui.components.BloomLevelBadge(
                        rawLevel = item.cognitiveLevel,
                        modifier = Modifier.testTag("question_bloom_badge_${item.id}")
                    )
                }
                val conceptLabel = ConceptMasteryEngine.effectiveConceptTag(item)
                if (conceptLabel.isNotBlank()) {
                    Surface(shape = RoundedCornerShape(8.dp), color = EduMint) {
                        Text(
                            text = if (item.sourceType == QuestionSourceType.BOOK_EXTRACTED) "التصنيف: $conceptLabel" else conceptLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = EduGreenDark,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                if (item.includedInLessonPassQuiz) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isEligibleForPassQuiz) EduMint else EduOrange.copy(alpha = 0.16f),
                        modifier = Modifier.testTag("pass_quiz_badge_${item.id}")
                    ) {
                        Text(
                            text = if (isEligibleForPassQuiz) "في اختبار اجتياز الدرس" else "مُضمّن لكنه غير مؤهل حالياً",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isEligibleForPassQuiz) EduGreenDark else EduOrange,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                if (stats != null && stats.attemptsCount > 0) {
                    val masteryBg = when (stats.status) {
                        MasteryStatus.MASTERED -> EduMint
                        MasteryStatus.NEEDS_REINFORCEMENT -> EduOrange.copy(alpha = 0.16f)
                        MasteryStatus.UNSEEN -> EduBg
                    }
                    val masteryColor = when (stats.status) {
                        MasteryStatus.MASTERED -> EduGreenDark
                        MasteryStatus.NEEDS_REINFORCEMENT -> EduRed
                        MasteryStatus.UNSEEN -> EduMuted
                    }
                    Surface(shape = RoundedCornerShape(8.dp), color = masteryBg) {
                        Text(
                            text = "${stats.status.labelAr} (${stats.correctCount}/${stats.attemptsCount})",
                            style = MaterialTheme.typography.labelSmall,
                            color = masteryColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                if (item.isDuplicate) {
                    Surface(shape = RoundedCornerShape(8.dp), color = EduOrange.copy(alpha = 0.16f)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = EduOrange,
                                modifier = Modifier.size(12.dp)
                            )
                            Text("تكرار محتمل", style = MaterialTheme.typography.labelSmall, color = EduOrange)
                        }
                    }
                }
            }
            Row {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("edit_question_${item.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "تعديل السؤال",
                        tint = EduPurple
                    )
                }
                IconButton(
                    onClick = onToggleReviewed,
                    enabled = item.reviewed || item.correctAnswer.isNotBlank(),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = if (item.reviewed) "إلغاء اعتماد المراجعة" else "اعتماد المراجعة",
                        tint = if (item.reviewed) EduGreenDark else EduMuted
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "حذف السؤال",
                        tint = EduRed
                    )
                }
            }
        }

        Text(
            text = item.prompt,
            style = MaterialTheme.typography.titleSmall,
            color = EduInk
        )

        if (item.options.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                item.options.forEach { opt ->
                    val isCorrect = opt.equals(item.correctAnswer, ignoreCase = true)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isCorrect) EduMint else EduBg.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, if (isCorrect) EduGreen else EduLine),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isCorrect) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "إجابة صحيحة",
                                    tint = EduGreenDark,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            Text(
                                text = opt,
                                style = MaterialTheme.typography.bodySmall,
                                color = EduInk
                            )
                        }
                    }
                }
            }
        } else if (item.correctAnswer.isNotBlank()) {
            Text(
                text = "الإجابة النموذجية: ${item.correctAnswer}",
                style = MaterialTheme.typography.bodySmall,
                color = EduGreenDark,
                fontWeight = FontWeight.Bold
            )
        }

        if (item.sourceType == QuestionSourceType.BOOK_EXTRACTED && item.correctAnswer.isBlank()) {
            Text(
                text = "يلزم إدخال الإجابة النموذجية ومراجعتها قبل اعتماد السؤال للاختبارات.",
                style = MaterialTheme.typography.bodySmall,
                color = EduOrange
            )
        }

        if (item.rationale.isNotBlank()) {
            Text(
                text = "التفسير: ${item.rationale}",
                style = MaterialTheme.typography.bodySmall,
                color = EduMuted
            )
        }

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (item.includedInLessonPassQuiz) EduMint.copy(alpha = 0.5f) else EduBg.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, if (item.includedInLessonPassQuiz) EduGreen else EduLine),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "إدراج في اختبار اجتياز الدرس",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isEligibleForPassQuiz || item.includedInLessonPassQuiz) EduInk else EduMuted
                    )
                    if (ineligibilityReason != null) {
                        Text(
                            text = ineligibilityReason,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (item.includedInLessonPassQuiz) EduOrange else EduMuted,
                            modifier = Modifier.testTag("pass_quiz_ineligible_reason_${item.id}")
                        )
                    } else {
                        Text(
                            text = if (item.includedInLessonPassQuiz) {
                                "مفعّل ضمن أسئلة اجتياز درس «${item.lessonTitle}»"
                            } else {
                                "مؤهل لاختبار اجتياز درس «${item.lessonTitle}»"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (item.includedInLessonPassQuiz) EduGreenDark else EduMuted
                        )
                    }
                }
                Switch(
                    checked = item.includedInLessonPassQuiz,
                    onCheckedChange = { onToggleLessonPassQuiz() },
                    enabled = item.includedInLessonPassQuiz || isEligibleForPassQuiz,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = EduWhite,
                        checkedTrackColor = EduGreen,
                        uncheckedThumbColor = EduWhite,
                        uncheckedTrackColor = EduLine
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("toggle_pass_quiz_${item.id}")
                )
            }
        }

        val meta = buildString {
            append(item.lessonTitle)
            if (item.sourceType == QuestionSourceType.BOOK_EXTRACTED) append(" • المصدر: الكتاب")
            if (!item.sourcePages.isNullOrBlank()) append(" • ص ${item.sourcePages}")
            if (item.reviewed) append(" • مُراجَع ✓")
        }
        Text(text = meta, style = MaterialTheme.typography.labelSmall, color = EduMuted)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuestionEditorDialog(
    dialogTitle: String,
    initialType: QuestionType = QuestionType.MCQ,
    initialDifficulty: QuestionDifficulty = QuestionDifficulty.MEDIUM,
    initialPrompt: String = "",
    initialOptions: List<String> = emptyList(),
    initialCorrectAnswer: String = "",
    initialRationale: String = "",
    initialConcept: String = "",
    initialReviewed: Boolean = false,
    initialCognitiveLevel: String = "",
    initialRubricCriteria: List<com.example.model.RubricCriterion> = emptyList(),
    showReviewedToggle: Boolean = false,
    preserveSourceText: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (QuestionType, String, List<String>, String, String, QuestionDifficulty, String, Boolean, String, List<com.example.model.RubricCriterion>) -> Unit
) {
    var type by remember { mutableStateOf(initialType) }
    var difficulty by remember { mutableStateOf(initialDifficulty) }
    var prompt by remember { mutableStateOf(initialPrompt) }
    var optionsRaw by remember { mutableStateOf(initialOptions.joinToString("\n")) }
    var correctAnswer by remember { mutableStateOf(initialCorrectAnswer) }
    var rationale by remember { mutableStateOf(initialRationale) }
    var conceptTag by remember { mutableStateOf(initialConcept) }
    var reviewed by remember { mutableStateOf(initialReviewed) }
    var cognitiveLevel by remember { mutableStateOf(com.example.model.BloomLevel.normalize(initialCognitiveLevel)) }
    var rubricCriteria by remember { mutableStateOf(initialRubricCriteria) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EduWhite,
        title = {
            Text(dialogTitle, style = MaterialTheme.typography.titleMedium, color = EduInk)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (preserveSourceText) {
                    Text("نوع السؤال الأصلي: ${type.labelAr} • نص السؤال والخيارات محفوظان كما وردا في الكتاب.", style = MaterialTheme.typography.bodySmall, color = EduGreenDark)
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        QuestionType.entries.forEach { t ->
                            EduPill(text = t.labelAr, active = type == t, onClick = {
                                type = t
                                if (t == QuestionType.TRUE_FALSE && correctAnswer.isBlank()) correctAnswer = "صح"
                            })
                        }
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    QuestionDifficulty.entries.forEach { d ->
                        EduPill(text = d.labelAr, active = difficulty == d, onClick = { difficulty = d })
                    }
                }
                EduOrderedFilterDropdown(
                    label = "المستوى المعرفي (تصنيف بلوم — اختياري)",
                    options = buildList {
                        add(EduDropdownOption("", "غير محدد", testTag = "question_editor_bloom_none"))
                        com.example.model.BloomLevel.entries.forEach { lvl ->
                            add(EduDropdownOption(lvl.id, lvl.labelAr, testTag = "question_editor_bloom_${lvl.id}"))
                        }
                    },
                    selectedValue = cognitiveLevel,
                    onSelect = { cognitiveLevel = it },
                    activeHighlight = cognitiveLevel.isNotBlank(),
                    testTag = "question_editor_bloom_dropdown"
                )
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    enabled = !preserveSourceText,
                    label = { Text("نص السؤال") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = conceptTag,
                    onValueChange = { conceptTag = it },
                    label = {
                        Text(
                            if (preserveSourceText) "التصنيف وفق الكتاب / المفهوم التعليمي"
                            else "المفهوم التعليمي المرتبط (لتتبع الإتقان والتقوية)"
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                val optionsHint = when (type) {
                    QuestionType.MCQ -> "الخيارات (سطر لكل خيار)"
                    QuestionType.ORDERING -> "العناصر بالترتيب الصحيح (سطر لكل عنصر)"
                    QuestionType.MATCHING -> "أزواج التوصيل (مثال: المفهوم = التعريف في كل سطر)"
                    else -> ""
                }
                if (optionsHint.isNotBlank()) {
                    OutlinedTextField(
                        value = optionsRaw,
                        onValueChange = { optionsRaw = it },
                        enabled = !preserveSourceText,
                        label = { Text(optionsHint) },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (type != QuestionType.ORDERING && type != QuestionType.MATCHING) {
                    OutlinedTextField(
                        value = correctAnswer,
                        onValueChange = { correctAnswer = it },
                        label = { Text(if (type == QuestionType.TRUE_FALSE) "مفتاح التصحيح (صح أو خطأ)" else "مفتاح التصحيح / الإجابة النموذجية") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = rationale,
                    onValueChange = { rationale = it },
                    enabled = !preserveSourceText,
                    label = { Text("التفسير (اختياري)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                com.example.ui.components.RubricCriteriaEditorSection(
                    questionType = type,
                    criteria = rubricCriteria,
                    onCriteriaChange = { rubricCriteria = it }
                )
                if (showReviewedToggle) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { reviewed = !reviewed },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = reviewed,
                            onCheckedChange = { reviewed = it },
                            colors = CheckboxDefaults.colors(checkedColor = EduGreen)
                        )
                        Text("سؤال معتمد ومُراجع", style = MaterialTheme.typography.bodyMedium, color = EduInk)
                    }
                }
            }
        },
        confirmButton = {
            val rawLines = optionsRaw.lines().map { it.trim() }.filter { it.isNotBlank() }
            val ready = prompt.isNotBlank() && when (type) {
                QuestionType.ORDERING -> rawLines.size >= 2
                QuestionType.MATCHING -> rawLines.count { it.contains("=") } >= 2
                QuestionType.FIND_ERROR, QuestionType.CORRECT_ERROR ->
                    correctAnswer.isNotBlank() && rationale.isNotBlank()
                else -> correctAnswer.isNotBlank()
            }
            TextButton(
                enabled = ready,
                onClick = {
                    val opts = if (preserveSourceText) initialOptions else when (type) {
                        QuestionType.TRUE_FALSE -> listOf("صح", "خطأ")
                        QuestionType.MCQ, QuestionType.ORDERING, QuestionType.MATCHING -> rawLines
                        QuestionType.FILL_BLANK, QuestionType.SHORT_ANSWER,
                        QuestionType.FIND_ERROR, QuestionType.CORRECT_ERROR -> emptyList()
                    }
                    val finalAnswer = when (type) {
                        QuestionType.ORDERING -> rawLines.joinToString(" | ")
                        QuestionType.MATCHING -> rawLines.joinToString(";")
                        else -> correctAnswer.trim()
                    }
                    onSave(type, if (preserveSourceText) initialPrompt else prompt, opts, finalAnswer, rationale, difficulty, conceptTag.trim(), reviewed, cognitiveLevel, rubricCriteria)
                }
            ) {
                Text("حفظ", color = EduGreenDark, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء", color = EduMuted)
            }
        }
    )
}

@Composable
private fun InteractiveQuizDialog(
    questions: List<QuestionItem>,
    questionStats: Map<String, QuestionMasteryStats>,
    passPercent: Int = com.example.data.repository.EduMiniRepository.LESSON_QUIZ_PASS_PERCENT,
    onDismiss: () -> Unit,
    onFinished: (correct: Int, total: Int, xp: Int, answers: Map<String, String>, pendingReviewCount: Int) -> Unit
) {
    var index by remember { mutableIntStateOf(0) }
    val answers = remember { mutableStateMapOf<String, String>() }
    var checkedCurrent by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }

    val current = questions.getOrNull(index)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EduWhite,
        title = {
            Text(
                text = if (finished) "نتيجة الاختبار التفاعلي" else "سؤال ${index + 1} من ${questions.size}",
                style = MaterialTheme.typography.titleMedium,
                color = EduInk
            )
        },
        text = {
            if (finished) {
                val summary = QuestionBankEngine.gradeQuiz(questions, answers, passPercent = passPercent)
                val pendingReviewCount = questions.count { QuestionGradingEngine.requiresTeacherReview(it.type) }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RadialProgressIndicator(
                        percentage = summary.scorePercent,
                        size = 96.dp,
                        strokeWidth = 9.dp,
                        label = if (pendingReviewCount > 0) "مبدئية" else "النتيجة"
                    )
                    Text(
                        text = "إجابات صحيحة تلقائياً: ${summary.correctCount} من ${summary.totalQuestions}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = EduInk
                    )
                    if (pendingReviewCount > 0) {
                        Text(
                            text = "تم تسليم $pendingReviewCount إجابة تحليلية للمراجعة. النتيجة النهائية وإتقان المفاهيم ينتظران اعتماد المعلم.",
                            style = MaterialTheme.typography.bodySmall,
                            color = EduOrange
                        )
                    }
                    Surface(shape = RoundedCornerShape(12.dp), color = EduMint) {
                        Text(
                            text = "+${summary.earnedXp} XP من الإجابات الموضوعية المعتمدة",
                            style = MaterialTheme.typography.labelLarge,
                            color = EduGreenDark,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            } else if (current != null) {
                val picked = answers[current.id].orEmpty()
                val stats = questionStats[current.id]
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LinearProgressIndicator(
                        progress = { (index + 1).toFloat() / questions.size.coerceAtLeast(1) },
                        color = EduGreen,
                        trackColor = EduBg,
                        modifier = Modifier.fillMaxWidth()
                    )
                    QuestionMasteryDiagnosticBanner(
                        stats = stats,
                        currentAnswer = picked
                    )
                    Text(text = current.prompt, style = MaterialTheme.typography.titleSmall, color = EduInk)

                    QuestionAnswerInputArea(
                        question = current,
                        currentAnswer = picked,
                        locked = checkedCurrent,
                        previousSelectedAnswer = stats?.lastSelectedAnswer,
                        onAnswerChange = { answers[current.id] = it }
                    )

                    if (checkedCurrent) {
                        if (QuestionGradingEngine.requiresTeacherReview(current.type)) {
                            Surface(shape = RoundedCornerShape(10.dp), color = EduOrange.copy(alpha = 0.12f)) {
                                Text(
                                    "تم تسجيل إجابتك. سيقوم المعلم بمراجعة التحليل والتصحيح قبل اعتماد النتيجة.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EduInk,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        } else {
                            Surface(shape = RoundedCornerShape(10.dp), color = EduMint.copy(alpha = 0.5f)) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "الإجابة الصحيحة: ${current.correctAnswer}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = EduGreenDark
                                    )
                                    if (current.rationale.isNotBlank()) {
                                        Text(
                                            text = current.rationale,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = EduInk
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (finished) {
                TextButton(onClick = onDismiss) {
                    Text("إغلاق", color = EduGreenDark, fontWeight = FontWeight.Bold)
                }
            } else if (!checkedCurrent) {
                TextButton(
                    enabled = current != null && !answers[current.id].isNullOrBlank(),
                    onClick = { checkedCurrent = true }
                ) {
                    Text(
                        if (current != null && QuestionGradingEngine.requiresTeacherReview(current.type)) "تسجيل الإجابة"
                        else "تحقق من الإجابة",
                        color = EduGreenDark,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                TextButton(onClick = {
                    if (index < questions.lastIndex) {
                        index++
                        checkedCurrent = false
                    } else {
                        val summary = QuestionBankEngine.gradeQuiz(questions, answers, passPercent = passPercent)
                        val pendingReviewCount = questions.count { QuestionGradingEngine.requiresTeacherReview(it.type) }
                        finished = true
                        onFinished(summary.correctCount, questions.size, summary.earnedXp, answers.toMap(), pendingReviewCount)
                    }
                }) {
                    Text(
                        text = if (index < questions.lastIndex) "السؤال التالي" else "إنهاء الاختبار",
                        color = EduGreenDark,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        dismissButton = {
            if (!finished) {
                TextButton(onClick = onDismiss) {
                    Text("خروج", color = EduMuted)
                }
            }
        }
    )
}

@Composable
private fun FlashcardsDialog(
    questions: List<QuestionItem>,
    onDismiss: () -> Unit
) {
    var index by remember { mutableIntStateOf(0) }
    var flipped by remember { mutableStateOf(false) }
    val current = questions.getOrNull(index)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EduWhite,
        title = {
            Text(
                text = "بطاقة مراجعة ${index + 1} / ${questions.size}",
                style = MaterialTheme.typography.titleMedium,
                color = EduInk
            )
        },
        text = {
            if (current != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (flipped) EduMint.copy(alpha = 0.5f) else EduLilac.copy(alpha = 0.55f),
                    border = BorderStroke(1.2.dp, if (flipped) EduGreen else EduPurple),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .minimumInteractiveComponentSize()
                        .clickable { flipped = !flipped }
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (flipped) "الإجابة والشرح" else "السؤال (اضغط لقلب البطاقة)",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (flipped) EduGreenDark else EduPurple
                        )
                        Text(
                            text = if (flipped) current.correctAnswer else current.prompt,
                            style = MaterialTheme.typography.titleMedium,
                            color = EduInk
                        )
                        if (flipped && current.rationale.isNotBlank()) {
                            Text(
                                text = current.rationale,
                                style = MaterialTheme.typography.bodySmall,
                                color = EduMuted
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (index > 0) {
                    TextButton(onClick = {
                        index--
                        flipped = false
                    }) {
                        Text("السابق", color = EduMuted)
                    }
                }
                TextButton(onClick = {
                    if (index < questions.lastIndex) {
                        index++
                        flipped = false
                    } else {
                        onDismiss()
                    }
                }) {
                    Text(
                        text = if (index < questions.lastIndex) "التالي" else "تم",
                        color = EduGreenDark,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق", color = EduMuted)
            }
        }
    )
}


@Composable
private fun AssessmentCard(
    assessment: AssessmentRecord,
    resolvedCount: Int,
    onStartExam: () -> Unit,
    onEdit: () -> Unit,
    onExportMarkdown: () -> Unit,
    onCopyMarkdown: () -> Unit,
    onDelete: () -> Unit
) {
    EduPanel(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(assessment.title, style = MaterialTheme.typography.titleSmall, color = EduInk)
                Text(
                    text = "${assessment.kind.labelAr} • $resolvedCount سؤال • ${if (assessment.timeLimitMinutes > 0) "${assessment.timeLimitMinutes} دقيقة" else "بدون حد زمني"} • النجاح ${assessment.passScorePercent}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduMuted
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (assessment.proctored) {
                        Surface(shape = RoundedCornerShape(8.dp), color = EduMint) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Security,
                                    contentDescription = null,
                                    tint = EduGreenDark,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "مراقب",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EduGreenDark,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    if (assessment.aiQuestionsOnly) {
                        Surface(shape = RoundedCornerShape(8.dp), color = EduLilac) {
                            Text(
                                text = "أسئلة AI",
                                style = MaterialTheme.typography.labelSmall,
                                color = EduPurple,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
            Row {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("edit_assessment_${assessment.id}")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = "تعديل التقييم", tint = EduPurple)
                }
                IconButton(onClick = onCopyMarkdown, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = "نسخ Markdown", tint = EduGreenDark)
                }
                IconButton(onClick = onExportMarkdown, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Outlined.Description, contentDescription = "تصدير Markdown", tint = EduBlue)
                }
                IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف التقييم", tint = EduRed)
                }
            }
        }
        Button(
            onClick = onStartExam,
            enabled = resolvedCount > 0,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = EduGreen, contentColor = EduWhite),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("start_assessment_${assessment.id}")
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (assessment.proctored) "بدء الامتحان المراقب" else "بدء التقييم المؤقت",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun AssessmentEditorDialog(
    dialogTitle: String,
    questions: List<QuestionItem>,
    defaultPassPercent: Int = com.example.data.repository.EduMiniRepository.LESSON_QUIZ_PASS_PERCENT,
    initialTitle: String = "امتحان الدرس التكويني",
    initialKind: AssessmentKind = AssessmentKind.FORMATIVE,
    initialMinutes: Int = 10,
    initialSelectedQuestionIds: List<String>? = null,
    initialProctored: Boolean = true,
    initialAiOnly: Boolean = true,
    onDismiss: () -> Unit,
    onSave: (String, AssessmentKind, List<String>, Int, Int, Boolean, Boolean) -> Unit
) {
    var title by remember { mutableStateOf(initialTitle) }
    var kind by remember { mutableStateOf(initialKind) }
    var minutesText by remember { mutableStateOf(initialMinutes.toString()) }
    var passText by remember(defaultPassPercent) { mutableStateOf(defaultPassPercent.toString()) }
    var filterQuery by remember { mutableStateOf("") }
    var aiQuestionsOnly by remember { mutableStateOf(initialAiOnly) }
    var proctored by remember { mutableStateOf(initialProctored) }

    val candidateQuestions = remember(questions, aiQuestionsOnly) {
        LessonQuizSourcePolicy.filterQuestionsForFormalExam(
            questions = questions,
            aiQuestionsOnly = aiQuestionsOnly
        )
    }

    val selectedIds = remember(questions, initialSelectedQuestionIds) {
        mutableStateListOf<String>().apply {
            initialSelectedQuestionIds?.let { addAll(it) }
        }
    }
    LaunchedEffect(candidateQuestions) {
        val allowedIds = candidateQuestions.map { it.id }.toSet()
        selectedIds.retainAll { it in allowedIds }
        if (selectedIds.isEmpty() && candidateQuestions.isNotEmpty()) {
            selectedIds.addAll(candidateQuestions.take(10).map { it.id })
        }
    }

    val visibleQuestions = remember(candidateQuestions, filterQuery) {
        val q = filterQuery.trim()
        if (q.isEmpty()) candidateQuestions
        else candidateQuestions.filter {
            it.prompt.contains(q, ignoreCase = true) ||
                it.lessonTitle.contains(q, ignoreCase = true) ||
                it.conceptTag.contains(q, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EduWhite,
        title = { Text(dialogTitle, style = MaterialTheme.typography.titleMedium, color = EduInk) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان التقييم") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                EduOrderedFilterDropdown(
                    label = "نوع التقييم",
                    options = AssessmentKind.entries.map { k ->
                        EduDropdownOption(k, k.labelAr, testTag = "editor_assessment_kind_${k.id}")
                    },
                    selectedValue = kind,
                    onSelect = { kind = it },
                    testTag = "editor_assessment_kind_dropdown"
                )
                val parsedMinutes = minutesText.toIntOrNull()
                val parsedPass = passText.toIntOrNull()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = minutesText,
                        onValueChange = { minutesText = it.filter { c -> c.isDigit() } },
                        label = { Text("المدة (دقائق)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = minutesText.isNotEmpty() && (parsedMinutes == null || parsedMinutes <= 0),
                        supportingText = if (minutesText.isNotEmpty() && (parsedMinutes == null || parsedMinutes <= 0)) {
                            { Text("أدخل عدداً أكبر من 0") }
                        } else null,
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = passText,
                        onValueChange = { passText = it.filter { c -> c.isDigit() } },
                        label = { Text("درجة النجاح %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = passText.isNotEmpty() && (parsedPass == null || parsedPass !in 1..100),
                        supportingText = if (passText.isNotEmpty() && (parsedPass == null || parsedPass !in 1..100)) {
                            { Text("النسبة بين 1 و 100") }
                        } else null,
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { aiQuestionsOnly = !aiQuestionsOnly }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = aiQuestionsOnly,
                        onCheckedChange = { aiQuestionsOnly = it },
                        colors = CheckboxDefaults.colors(checkedColor = EduGreen),
                        modifier = Modifier.testTag("assessment_ai_only_checkbox")
                    )
                    Text(
                        text = "استخدام الأسئلة المولدة بالذكاء الاصطناعي فقط (موصى به للامتحانات)",
                        style = MaterialTheme.typography.bodySmall,
                        color = EduInk
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { proctored = !proctored }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = proctored,
                        onCheckedChange = { proctored = it },
                        colors = CheckboxDefaults.colors(checkedColor = EduGreen),
                        modifier = Modifier.testTag("assessment_proctored_checkbox")
                    )
                    Text(
                        text = "تفعيل مراقبة الامتحان (رصد الخروج من الشاشة)",
                        style = MaterialTheme.typography.bodySmall,
                        color = EduInk
                    )
                }
                if (aiQuestionsOnly && candidateQuestions.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = EduOrange.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, EduOrange.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "لا توجد أسئلة مولدة بالذكاء الاصطناعي ومعتمدة بعد. ولّد أسئلة من استوديو المحتوى واعتمدها، أو ألغِ هذا الخيار لاستخدام أسئلة أخرى معتمدة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = EduInk,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = filterQuery,
                    onValueChange = { filterQuery = it },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = EduMuted) },
                    placeholder = { Text("تصفية الأسئلة حسب النص أو المفهوم...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "الأسئلة المختارة (${selectedIds.size}/${candidateQuestions.size}):",
                        style = MaterialTheme.typography.labelMedium,
                        color = EduInk
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = {
                            visibleQuestions.forEach { q ->
                                if (!selectedIds.contains(q.id)) selectedIds.add(q.id)
                            }
                        }) {
                            Text("تحديد المعروض", style = MaterialTheme.typography.labelSmall, color = EduGreenDark)
                        }
                        TextButton(onClick = { selectedIds.clear() }) {
                            Text("إلغاء الكل", style = MaterialTheme.typography.labelSmall, color = EduMuted)
                        }
                    }
                }
                visibleQuestions.forEach { q ->
                    val checked = selectedIds.contains(q.id)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                if (checked) selectedIds.remove(q.id) else selectedIds.add(q.id)
                            }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = {
                                if (checked) selectedIds.remove(q.id) else selectedIds.add(q.id)
                            },
                            colors = CheckboxDefaults.colors(checkedColor = EduGreen)
                        )
                        Text(q.prompt, style = MaterialTheme.typography.bodySmall, color = EduInk, maxLines = 2)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank() && selectedIds.isNotEmpty(),
                onClick = {
                    val mins = minutesText.toIntOrNull() ?: 10
                    val pass = passText.toIntOrNull() ?: defaultPassPercent
                    onSave(title, kind, selectedIds.toList(), mins, pass, proctored, aiQuestionsOnly)
                }
            ) {
                Text("حفظ التقييم", color = EduGreenDark, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء", color = EduMuted)
            }
        }
    )
}




@Composable
private fun TeacherResponseReviewCard(
    response: com.example.data.repository.QuestionResponseReviewRecord,
    learnerDisplayName: String = response.userId,
    onRequestAi: () -> Unit,
    onRejectAi: () -> Unit,
    onFinalize: (Double, String, String, Boolean) -> Unit
) {
    var pointsText by remember(response.responseId, response.aiSuggestedPoints) {
        mutableStateOf((response.aiSuggestedPoints ?: 0.0).toString())
    }
    var feedback by remember(response.responseId) { mutableStateOf(response.aiSuggestedFeedback) }
    var overrideReason by remember(response.responseId) { mutableStateOf("") }
    val points = pointsText.toDoubleOrNull()
    val validPoints = points?.takeIf { it.isFinite() && it in 0.0..response.maxPoints && feedback.isNotBlank() }
    val suggestedPoints = response.aiSuggestedPoints
    val hasSuggestion = suggestedPoints != null
    val canAcceptSuggestion = hasSuggestion && !response.aiRequiresManualReview
    val supportsAiSuggestion = QuestionGradingEngine.supportsAiGradingSuggestion(
        type = response.questionType,
        hasCustomRubric = response.hasCustomRubric
    )

    EduPanel(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("teacher_review_card_${response.responseId}"),
        borderColor = EduPurple
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(response.questionType.labelAr, style = MaterialTheme.typography.labelLarge, color = EduPurple)
                Text(response.conceptTag, style = MaterialTheme.typography.labelSmall, color = EduMuted)
            }
            Text(response.questionPrompt, style = MaterialTheme.typography.titleSmall, color = EduInk)
            Surface(shape = RoundedCornerShape(10.dp), color = EduMint.copy(alpha = 0.35f)) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("الإجابة النموذجية المعتمدة", style = MaterialTheme.typography.labelMedium, color = EduGreenDark)
                    Text(response.approvedAnswerKey, style = MaterialTheme.typography.bodyMedium, color = EduInk)
                    if (response.approvedRationale.isNotBlank()) {
                        Text("التعليل: ${response.approvedRationale}", style = MaterialTheme.typography.bodySmall, color = EduMuted)
                    }
                }
            }
            Text("الطالب: $learnerDisplayName", style = MaterialTheme.typography.labelSmall, color = EduMuted)
            Text("إجابة الطالب", style = MaterialTheme.typography.labelMedium, color = EduMuted)
            Text(response.learnerResponse.ifBlank { "لم يكتب الطالب إجابة." }, style = MaterialTheme.typography.bodyMedium, color = EduInk)
            if (response.rubricCriteria.isNotEmpty()) {
                com.example.ui.components.RubricCriteriaReadOnlyRow(criteria = response.rubricCriteria)
            }
            if (!supportsAiSuggestion) {
                Surface(shape = RoundedCornerShape(8.dp), color = EduBg) {
                    Text(
                        text = if (response.questionType == QuestionType.SHORT_ANSWER) {
                            "هذا السؤال يخضع للتصحيح اليدوي حالياً. أضف سلم تقدير (Rubric) للسؤال من بنك الأسئلة لتفعيل اقتراح AI."
                        } else {
                            "هذا السؤال يخضع للتصحيح اليدوي المباشر من المعلم (بدون اقتراح AI)."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = EduMuted,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
            if (hasSuggestion) {
                Surface(shape = RoundedCornerShape(10.dp), color = EduLilac.copy(alpha = 0.45f)) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            "اقتراح AI: ${response.aiSuggestedPoints}/${response.maxPoints}" +
                                (response.aiSuggestionConfidence?.let { " • الثقة ${(it * 100).toInt()}%" } ?: ""),
                            style = MaterialTheme.typography.labelLarge,
                            color = EduPurple
                        )
                        if (response.aiSuggestedRationale.isNotBlank()) {
                            Text(response.aiSuggestedRationale, style = MaterialTheme.typography.bodySmall, color = EduInk)
                        }
                        if (response.aiSuggestedFeedback.isNotBlank()) {
                            Text("ملاحظة مقترحة: ${response.aiSuggestedFeedback}", style = MaterialTheme.typography.bodySmall, color = EduMuted)
                        }
                        response.aiCriteria.forEach { criterion ->
                            Text(
                                "• ${criterion.title}: ${criterion.awardedPoints}/${criterion.maxPoints} — ${criterion.rationale}",
                                style = MaterialTheme.typography.bodySmall,
                                color = EduInk
                            )
                        }
                        if (response.aiRequiresManualReview) {
                            Text("طلب AI مراجعة بشرية؛ لا يمكن اعتماد اقتراحه مباشرة.", style = MaterialTheme.typography.labelSmall, color = EduOrange)
                        }
                    }
                }
                if (response.gradingStatus == com.example.data.repository.ResponseGradingStatus.AI_SUGGESTED) {
                    OutlinedButton(
                        onClick = onRejectAi,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                    ) {
                        Text("رفض اقتراح AI والانتقال للتصحيح اليدوي")
                    }
                } else if (response.gradingStatus == com.example.data.repository.ResponseGradingStatus.RETURNED_FOR_REVIEW) {
                    Text("تم رفض الاقتراح؛ التصحيح اليدوي مطلوب.", style = MaterialTheme.typography.labelSmall, color = EduOrange)
                }
            }
            val pointsError = pointsText.isNotBlank() && (points == null || !points.isFinite() || points !in 0.0..response.maxPoints)
            OutlinedTextField(
                value = pointsText,
                onValueChange = { pointsText = it },
                label = { Text("الدرجة من ${response.maxPoints}") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                isError = pointsError,
                supportingText = if (pointsError) {
                    { Text("أدخل درجة بين 0 و ${response.maxPoints}") }
                } else null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = feedback,
                onValueChange = { feedback = it },
                label = { Text("ملاحظات المعلم للطالب") },
                supportingText = if (feedback.isBlank()) {
                    { Text("اكتب ملاحظة للطالب لتفعيل زر الاعتماد.") }
                } else null,
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            if (suggestedPoints != null && points != null &&
                kotlin.math.abs(points - suggestedPoints) > 0.001
            ) {
                OutlinedTextField(
                    value = overrideReason,
                    onValueChange = { overrideReason = it },
                    label = { Text("سبب تعديل اقتراح AI") },
                    minLines = 1,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                if (supportsAiSuggestion) {
                    OutlinedButton(
                        onClick = onRequestAi,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("request_ai_grade_button_${response.responseId}")
                    ) { Text(if (hasSuggestion) "إعادة طلب اقتراح AI" else "اقتراح تصحيح AI") }
                }
                Button(
                    onClick = { validPoints?.let { onFinalize(it, feedback, overrideReason, false) } },
                    enabled = validPoints != null,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("finalize_manual_grade_button_${response.responseId}")
                ) { Text("اعتماد يدوياً") }
            }
            if (canAcceptSuggestion && validPoints != null && suggestedPoints != null &&
                kotlin.math.abs(validPoints - suggestedPoints) < 0.001
            ) {
                OutlinedButton(
                    onClick = { onFinalize(validPoints, feedback, overrideReason, true) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                ) { Text("اعتماد اقتراح AI بعد المراجعة") }
            }
            if (suggestedPoints != null && validPoints != null &&
                kotlin.math.abs(validPoints - suggestedPoints) > 0.001 &&
                overrideReason.isNotBlank()
            ) {
                OutlinedButton(
                    onClick = { onFinalize(validPoints, feedback, overrideReason, true) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                ) { Text("اعتماد الدرجة المعدّلة بمساعدة AI") }
            }
        }
    }
}


@Composable
private fun ConceptEditorDialog(
    dialogTitle: String,
    initialKey: String = "",
    initialTitle: String = "",
    initialDescription: String = "",
    initialEvidence: String = "",
    isEditing: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit
) {
    var key by remember { mutableStateOf(initialKey) }
    var title by remember { mutableStateOf(initialTitle) }
    var description by remember { mutableStateOf(initialDescription) }
    var evidence by remember { mutableStateOf(initialEvidence) }
    var titleTouched by remember { mutableStateOf(false) }
    var evidenceTouched by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle, color = EduInk) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it },
                    enabled = !isEditing,
                    label = { Text("مفتاح المفهوم (بالإنجليزية)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        titleTouched = true
                        title = it
                    },
                    label = { Text("اسم المفهوم") },
                    isError = titleTouched && title.isBlank(),
                    supportingText = if (titleTouched && title.isBlank()) {
                        { Text("اسم المفهوم مطلوب.") }
                    } else null,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("concept_editor_title_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("وصف المفهوم") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = evidence,
                    onValueChange = {
                        evidenceTouched = true
                        evidence = it
                    },
                    label = { Text("دليل من نص الدرس أو الصفحة") },
                    isError = evidenceTouched && evidence.isBlank(),
                    supportingText = if (evidenceTouched && evidence.isBlank()) {
                        { Text("أدخل دليلاً نصياً أو رقم صفحة من الدرس.") }
                    } else null,
                    minLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("concept_editor_evidence_input")
                )
                if (!isEditing) {
                    Text(
                        "سيُحفظ المفهوم كمسودة حتى يعتمد المعلم صحته ودليل المصدر.",
                        style = MaterialTheme.typography.bodySmall,
                        color = EduMuted
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = (isEditing || key.isNotBlank()) && title.isNotBlank() && evidence.isNotBlank(),
                onClick = { onSave(key.trim(), title.trim(), description.trim(), evidence.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = EduGreen, contentColor = EduWhite),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("concept_editor_save_button")
            ) { Text(if (isEditing) "حفظ التعديل" else "حفظ المسودة") }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) { Text("إلغاء", color = EduMuted) }
        },
        containerColor = EduWhite
    )
}

@Composable
private fun LearningObjectiveEditorDialog(
    dialogTitle: String,
    initialKey: String = "",
    initialTitle: String = "",
    initialDescription: String = "",
    initialIndicator: String = "",
    initialLevel: String = "understand",
    initialEvidence: String = "",
    initialPriority: String = "CORE",
    isEditing: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, String) -> Unit
) {
    var key by remember { mutableStateOf(initialKey) }
    var title by remember { mutableStateOf(initialTitle) }
    var description by remember { mutableStateOf(initialDescription) }
    var indicator by remember { mutableStateOf(initialIndicator) }
    var level by remember { mutableStateOf(com.example.model.BloomLevel.normalizeOrDefault(initialLevel)) }
    var evidence by remember { mutableStateOf(initialEvidence) }
    var priority by remember { mutableStateOf(com.example.model.ObjectivePriority.normalize(initialPriority)) }
    var titleTouched by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle, color = EduInk) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it },
                    enabled = !isEditing,
                    label = { Text("مفتاح الهدف (اختياري/بالإنجليزية)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        titleTouched = true
                        title = it
                    },
                    label = { Text("عنوان الهدف التعليمي") },
                    isError = titleTouched && title.isBlank(),
                    supportingText = if (titleTouched && title.isBlank()) {
                        { Text("عنوان الهدف التعليمي مطلوب.") }
                    } else null,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("objective_editor_title_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("وصف الهدف") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = indicator,
                    onValueChange = { indicator = it },
                    label = { Text("مؤشر الأداء القابل للقياس") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                EduOrderedFilterDropdown(
                    label = "المستوى المعرفي (تصنيف بلوم المعدّل)",
                    options = com.example.model.BloomLevel.entries.map { lvl ->
                        EduDropdownOption(lvl.id, lvl.labelAr, testTag = "objective_bloom_${lvl.id}")
                    },
                    selectedValue = level,
                    onSelect = { level = it },
                    testTag = "objective_editor_level_dropdown"
                )
                EduOrderedFilterDropdown(
                    label = "الأولوية",
                    options = com.example.model.ObjectivePriority.entries.map { p ->
                        EduDropdownOption(p.id, p.labelAr, testTag = "objective_priority_${p.id.lowercase()}")
                    },
                    selectedValue = priority,
                    onSelect = { priority = it },
                    testTag = "objective_editor_priority_dropdown"
                )
                OutlinedTextField(
                    value = evidence,
                    onValueChange = { evidence = it },
                    label = { Text("دليل من نص الدرس") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank(),
                onClick = {
                    onSave(
                        key.trim().ifBlank { title.trim() },
                        title.trim(),
                        description.trim(),
                        indicator.trim(),
                        level.trim(),
                        evidence.trim(),
                        priority.trim()
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = EduGreen, contentColor = EduWhite),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("objective_editor_save_button")
            ) { Text(if (isEditing) "حفظ التعديل" else "حفظ الهدف") }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) { Text("إلغاء", color = EduMuted) }
        },
        containerColor = EduWhite
    )
}

@Composable
private fun ConceptQuestionMappingDialog(
    concept: com.example.data.local.ConceptEntity,
    questions: List<QuestionItem>,
    initiallyLinkedQuestionIds: Set<String> = emptySet(),
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit
) {
    val selectedIds = remember(concept.id, initiallyLinkedQuestionIds) {
        mutableStateListOf<String>().apply {
            addAll(initiallyLinkedQuestionIds)
        }
    }
    var searchQuery by remember(concept.id) { mutableStateOf("") }
    val filteredQuestions = remember(questions, searchQuery) {
        val q = searchQuery.trim()
        if (q.isBlank()) questions
        else questions.filter {
            it.prompt.contains(q, ignoreCase = true) ||
                it.lessonTitle.contains(q, ignoreCase = true) ||
                it.conceptTag.contains(q, ignoreCase = true)
        }
    }
    val hasChanges = selectedIds.toSet() != initiallyLinkedQuestionIds
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ربط أسئلة بمفهوم: ${concept.title}", color = EduInk) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "اختر الأسئلة المعتمدة التي تقيس هذا المفهوم (${selectedIds.size} محدد). يمكن ربط السؤال بأكثر من مفهوم.",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduMuted
                )
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = EduMuted) },
                    placeholder = { Text("ابحث في الأسئلة المعتمدة...") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("concept_mapping_search_input")
                )
                if (filteredQuestions.isEmpty()) {
                    Text(
                        text = if (questions.isEmpty()) "لا توجد أسئلة معتمدة في مساحة العمل بعد."
                        else "لا توجد أسئلة مطابقة لبحثك.",
                        style = MaterialTheme.typography.bodySmall,
                        color = EduMuted
                    )
                } else {
                    filteredQuestions.forEach { question ->
                        val isChecked = question.id in selectedIds
                        val toggleSelection = {
                            if (isChecked) selectedIds.remove(question.id)
                            else selectedIds.add(question.id)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .minimumInteractiveComponentSize()
                                .clickable { toggleSelection() }
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                                .testTag("concept_mapping_row_${question.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { toggleSelection() }
                            )
                            Text(
                                text = question.prompt,
                                style = MaterialTheme.typography.bodySmall,
                                color = EduInk,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = hasChanges || (selectedIds.isNotEmpty() && initiallyLinkedQuestionIds.isEmpty()),
                onClick = { onSave(selectedIds.toList()) },
                colors = ButtonDefaults.buttonColors(containerColor = EduGreen, contentColor = EduWhite),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("concept_mapping_save_button")
            ) { Text("حفظ الربط (${selectedIds.size})") }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) { Text("إلغاء", color = EduMuted) }
        },
        containerColor = EduWhite
    )
}
