package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
import com.example.ui.components.EduPanel
import com.example.ui.components.EduPill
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
import kotlinx.coroutines.delay

private enum class QuestionSourceFilter(val labelAr: String) {
    ALL("كل المصادر"),
    BOOK_EXTRACTED("أسئلة الكتاب"),
    AI_GENERATED("أسئلة AI للامتحانات")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuestionBankScreen(
    questions: List<QuestionItem>,
    assessments: List<AssessmentRecord> = emptyList(),
    attempts: List<AssessmentAttemptRecord> = emptyList(),
    questionStats: Map<String, QuestionMasteryStats> = emptyMap(),
    selectedLesson: LessonRef?,
    hasWorkspace: Boolean,
    onAddManualQuestion: (QuestionType, String, List<String>, String, String, QuestionDifficulty, String) -> Unit,
    onUpdateQuestion: (String, QuestionType, String, List<String>, String, String, QuestionDifficulty, String, Boolean) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onToggleReviewed: (String, Boolean) -> Unit,
    onSetLessonPassQuizMembership: (String, Boolean) -> Unit = { _, _ -> },
    onDeleteQuestion: (String) -> Unit,
    onQuizCompleted: (Int, Int, Int, Int) -> Unit,
    onRecordQuestionAttempts: (List<QuestionItem>, Map<String, String>, String) -> Unit = { _, _, _ -> },
    onCreateAssessment: (String, AssessmentKind, List<String>, Int, Int, Boolean, Boolean) -> Unit = { _, _, _, _, _, _, _ -> },
    onDeleteAssessment: (String) -> Unit = {},
    onRecordAssessmentAttempt: (AssessmentRecord, List<QuestionItem>, Map<String, String>, Int, Int, Int, Int, Int, Boolean, Int, String, String) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onExportAssessmentMarkdown: (AssessmentRecord) -> Unit = {},
    pendingResponses: List<com.example.data.repository.QuestionResponseReviewRecord> = emptyList(),
    canGradeResponses: Boolean = false,
    onFinalizeResponseGrade: (String, Double, String, String, Boolean) -> Unit = { _, _, _, _, _ -> },
    onRequestAiResponseGrade: (String) -> Unit = {},
    onRejectAiResponseGrade: (String) -> Unit = {},
    concepts: List<com.example.data.local.ConceptEntity> = emptyList(),
    canManageConcepts: Boolean = false,
    onCreateConceptDraft: (String, String, String, String) -> Unit = { _, _, _, _ -> },
    onApproveConcept: (String) -> Unit = {},
    onMapQuestionToConcept: (String, String) -> Unit = { _, _ -> },
    lessonQuizPassPercent: Int = com.example.data.repository.EduMiniRepository.LESSON_QUIZ_PASS_PERCENT,
    learnerNamesById: Map<String, String> = emptyMap(),
    onOpenStudio: () -> Unit,
    modifier: Modifier = Modifier,
    workspace: ImportedWorkspace? = null,
    workspaces: List<WorkspaceSummary> = emptyList(),
    onSelectWorkspace: (String) -> Unit = {},
    gradeNamesByKey: Map<String, String> = emptyMap(),
    subjectNamesByKey: Map<String, String> = emptyMap()
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0: Questions, 1: Assessments
    var searchQuery by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf<QuestionType?>(null) }
    var selectedDifficulty by remember { mutableStateOf<QuestionDifficulty?>(null) }
    var selectedSourceFilter by remember { mutableStateOf(QuestionSourceFilter.ALL) }
    var onlyCurrentLesson by remember { mutableStateOf(false) }
    var onlyLessonPassQuiz by remember { mutableStateOf(false) }
    var showTypeDifficultyFilters by remember { mutableStateOf(false) }
    var selectedSubjectKey by remember(workspace?.workspaceId) { mutableStateOf("") }
    var selectedBookKey by remember(workspace?.workspaceId) { mutableStateOf("") }
    var selectedUnitKey by remember(workspace?.workspaceId) { mutableStateOf("") }
    var selectedHierarchyLessonKey by remember(workspace?.workspaceId) { mutableStateOf("") }
    val approvedConceptTitlesByKey = remember(concepts) {
        concepts.filter { it.reviewStatus == "APPROVED" }
            .associate { it.conceptKey to it.title }
    }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingQuestion by remember { mutableStateOf<QuestionItem?>(null) }
    var showQuizDialog by remember { mutableStateOf(false) }
    var showFlashcardsDialog by remember { mutableStateOf(false) }
    var showCreateAssessmentDialog by remember { mutableStateOf(false) }
    var showConceptDialog by remember { mutableStateOf(false) }
    var mappingConcept by remember { mutableStateOf<com.example.data.local.ConceptEntity?>(null) }
    var activeTimedAssessment by remember { mutableStateOf<AssessmentRecord?>(null) }
    val clipboardManager = LocalClipboardManager.current

    val workspaceLessons = remember(workspace, questions) {
        workspace?.lessons.orEmpty().filter { lesson ->
            questions.any { it.bookKey == lesson.bookKey && it.unitKey == lesson.unitKey && it.lessonKey == lesson.lessonKey }
        }
    }
    val availableSubjects = remember(workspace, workspaceLessons) {
        workspace?.books.orEmpty()
            .filter { book -> workspaceLessons.any { it.bookKey == book.bookKey } }
            .distinctBy { it.subjectKey }
            .sortedBy { it.subjectName?.takeIf { name -> name.isNotBlank() } ?: it.subjectKey }
    }
    val questionsWithoutCurriculumLink = remember(questions, workspaceLessons) {
        questions.count { question ->
            workspaceLessons.none {
                it.bookKey == question.bookKey &&
                    it.unitKey == question.unitKey &&
                    it.lessonKey == question.lessonKey
            }
        }
    }
    val availableBooks = remember(workspace, selectedSubjectKey, workspaceLessons) {
        workspace?.books.orEmpty().filter { book ->
            (selectedSubjectKey.isBlank() || book.subjectKey == selectedSubjectKey) &&
                workspaceLessons.any { it.bookKey == book.bookKey }
        }
    }
    val availableUnits = remember(workspaceLessons, selectedBookKey) {
        workspaceLessons.filter { selectedBookKey.isBlank() || it.bookKey == selectedBookKey }
            .distinctBy { it.bookKey to it.unitKey }
    }
    val availableHierarchyLessons = remember(workspaceLessons, selectedBookKey, selectedUnitKey) {
        workspaceLessons.filter { lesson ->
            (selectedBookKey.isBlank() || lesson.bookKey == selectedBookKey) &&
                (selectedUnitKey.isBlank() || lesson.unitKey == selectedUnitKey)
        }
    }

    val filtered = remember(
        questions,
        searchQuery,
        selectedType,
        selectedDifficulty,
        selectedSourceFilter,
        onlyCurrentLesson,
        onlyLessonPassQuiz,
        selectedLesson,
        selectedSubjectKey,
        selectedBookKey,
        selectedUnitKey,
        selectedHierarchyLessonKey
    ) {
        val q = searchQuery.trim()
        questions.filter { item ->
            if (item.sourceType == QuestionSourceType.INTERACTIVE_CHECKPOINT || item.id.startsWith("q-int-")) return@filter false
            val matchesSource = when (selectedSourceFilter) {
                QuestionSourceFilter.ALL -> true
                QuestionSourceFilter.BOOK_EXTRACTED -> item.sourceType == QuestionSourceType.BOOK_EXTRACTED
                QuestionSourceFilter.AI_GENERATED -> item.sourceType == QuestionSourceType.AI_GENERATED ||
                    item.sourceType == QuestionSourceType.AI_REFORMULATED
            }
            val matchesLesson = !onlyCurrentLesson || selectedLesson == null ||
                (item.bookKey == selectedLesson.bookKey && item.unitKey == selectedLesson.unitKey && item.lessonKey == selectedLesson.lessonKey)
            val matchesPassQuiz = !onlyLessonPassQuiz || item.includedInLessonPassQuiz
            val matchesSubject = selectedSubjectKey.isBlank() ||
                workspace?.books?.any { it.bookKey == item.bookKey && it.subjectKey == selectedSubjectKey } == true
            val matchesBook = selectedBookKey.isBlank() || item.bookKey == selectedBookKey
            val matchesUnit = selectedUnitKey.isBlank() || item.unitKey == selectedUnitKey
            val matchesHierarchyLesson = selectedHierarchyLessonKey.isBlank() || item.lessonKey == selectedHierarchyLessonKey
            val matchesType = selectedType == null || item.type == selectedType
            val matchesDiff = selectedDifficulty == null || item.difficulty == selectedDifficulty
            val matchesSearch = q.isEmpty() ||
                item.prompt.contains(q, ignoreCase = true) ||
                item.lessonTitle.contains(q, ignoreCase = true) ||
                item.conceptTag.contains(q, ignoreCase = true) ||
                item.rationale.contains(q, ignoreCase = true)
            matchesSource && matchesLesson && matchesPassQuiz && matchesSubject && matchesBook && matchesUnit && matchesHierarchyLesson && matchesType && matchesDiff && matchesSearch
        }
    }

    val reviewedCount = remember(questions) { questions.count { it.reviewed } }
    val duplicatesCount = remember(questions) { questions.count { it.isDuplicate } }
    val selectedPassQuizForLesson = remember(questions, selectedLesson) {
        if (selectedLesson != null) {
            LessonQuizSourcePolicy.filterSelectedLessonPassQuizQuestions(questions, selectedLesson)
        } else {
            emptyList()
        }
    }
    val selectedPassQuizAllLessons = remember(questions) {
        LessonQuizSourcePolicy.filterSelectedLessonPassQuizQuestions(questions, null)
    }
    val effectiveSelectedPassQuizCount = if (selectedLesson != null) {
        selectedPassQuizForLesson.size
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
            contentPadding = PaddingValues(start = 15.dp, end = 15.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "qb_hero") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = EduGreen
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "QUESTION BANK & ASSESSMENT",
                            style = MaterialTheme.typography.labelSmall,
                            color = EduHeroKicker
                        )
                        Text(
                            text = stringResource(R.string.quiz_bank_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = EduWhite
                        )
                        Text(
                            text = "${questions.size} سؤال • $reviewedCount معتمد • ${assessments.size} تقييم مؤقت • $duplicatesCount تكرار",
                            style = MaterialTheme.typography.bodyMedium,
                            color = EduHeroSub
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            EduPill(
                                text = "بنك الأسئلة (${questions.size})",
                                active = activeTab == 0,
                                onClick = { activeTab = 0 },
                                testTag = "qb_tab_questions"
                            )
                            EduPill(
                                text = "التقييمات المؤقتة (${assessments.size})",
                                active = activeTab == 1,
                                onClick = { activeTab = 1 },
                                testTag = "qb_tab_assessments"
                            )
                            if (canGradeResponses) {
                                EduPill(
                                    text = "مراجعة الإجابات (${pendingResponses.size})",
                                    active = activeTab == 2,
                                    onClick = { activeTab = 2 },
                                    testTag = "qb_tab_grading"
                                )
                            }
                            if (canManageConcepts) {
                                EduPill(
                                    text = "المفاهيم (${concepts.size})",
                                    active = activeTab == 3,
                                    onClick = { activeTab = 3 },
                                    testTag = "qb_tab_concepts"
                                )
                            }
                        }
                        if (activeTab == 0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { showQuizDialog = true },
                                    enabled = playableQuestions.isNotEmpty(),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = EduWhite,
                                        contentColor = EduGreenDark
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("start_interactive_quiz_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("اختبار تفاعلي", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { showFlashcardsDialog = true },
                                    enabled = playableQuestions.isNotEmpty(),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, EduWhite.copy(alpha = 0.6f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("start_flashcards_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Style,
                                        contentDescription = null,
                                        tint = EduWhite,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("بطاقات مراجعة", color = EduWhite, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                            if (hasWorkspace && selectedLesson != null) {
                                EduYellowButton(
                                    text = "إضافة سؤال يدوي للدرس الحالي",
                                    onClick = { showAddDialog = true },
                                    icon = Icons.Rounded.Add,
                                    testTag = "add_manual_question_button"
                                )
                            }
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

            if (activeTab == 0) {
                item(key = "qb_pass_quiz_summary") {
                    EduPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lesson_pass_quiz_summary_card"),
                        contentPadding = PaddingValues(10.dp),
                        borderColor = if (effectiveSelectedPassQuizCount > 0) EduGreen else EduLine,
                        containerColor = if (effectiveSelectedPassQuizCount > 0) EduMint.copy(alpha = 0.25f) else EduWhite
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = if (selectedLesson != null) {
                                        "اختبار اجتياز الدرس: ${selectedLesson.title}"
                                    } else {
                                        "أسئلة اختبار اجتياز الدرس"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = EduInk
                                )
                                Text(
                                    text = if (selectedLesson != null) {
                                        "المختار للدرس الحالي: $effectiveSelectedPassQuizCount سؤال • إجمالي كل الدروس: ${selectedPassQuizAllLessons.size}"
                                    } else {
                                        "إجمالي الأسئلة المختارة لاجتياز الدروس: $effectiveSelectedPassQuizCount سؤال"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (effectiveSelectedPassQuizCount > 0) EduGreenDark else EduMuted,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.testTag("lesson_pass_quiz_selected_count")
                                )
                            }
                        }
                        if (effectiveSelectedPassQuizCount == 0) {
                            Text(
                                text = if (selectedLesson != null) {
                                    "لم يُختر أي سؤال لاختبار اجتياز الدرس بعد. فعّل التبديل على أسئلة الاختيار من متعدد أو الصح والخطأ المعتمدة فقط — لا يتم اعتماد أسئلة الكتاب تلقائياً."
                                } else {
                                    "فعّل التبديل على الأسئلة المعتمدة لاختيارها لاختبار اجتياز الدرس."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = EduOrange,
                                modifier = Modifier.testTag("lesson_pass_quiz_empty_state")
                            )
                        }
                    }
                }

                item(key = "qb_filters") {
                    EduPanel(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(10.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            leadingIcon = {
                                Icon(imageVector = Icons.Rounded.Search, contentDescription = null, tint = EduMuted)
                            },
                            placeholder = {
                                Text("ابحث في الأسئلة أو الدروس...", style = MaterialTheme.typography.bodyMedium, color = EduMuted)
                            },
                            singleLine = true,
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
                                .testTag("question_search_input")
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            QuestionSourceFilter.entries.forEach { sf ->
                                EduPill(
                                    text = sf.labelAr,
                                    active = selectedSourceFilter == sf,
                                    onClick = { selectedSourceFilter = sf },
                                    testTag = "qb_source_filter_${sf.name.lowercase()}"
                                )
                            }
                            EduPill(
                                text = "في اختبار اجتياز الدرس (${selectedPassQuizAllLessons.size})",
                                active = onlyLessonPassQuiz,
                                onClick = { onlyLessonPassQuiz = !onlyLessonPassQuiz },
                                testTag = "qb_filter_pass_quiz_only"
                            )
                            val activeMoreCount = (if (selectedType != null) 1 else 0) +
                                (if (selectedDifficulty != null) 1 else 0) +
                                (if (selectedLesson != null && onlyCurrentLesson) 1 else 0)
                            EduPill(
                                text = if (showTypeDifficultyFilters) {
                                    "إخفاء نوع/مستوى السؤال"
                                } else if (activeMoreCount > 0) {
                                    "تصفية النوع والمستوى ($activeMoreCount)"
                                } else {
                                    "تصفية النوع والمستوى"
                                },
                                active = showTypeDifficultyFilters || activeMoreCount > 0,
                                onClick = { showTypeDifficultyFilters = !showTypeDifficultyFilters },
                                testTag = "qb_toggle_type_difficulty_filters"
                            )
                        }

                        if (showTypeDifficultyFilters) {
                            if (selectedLesson != null) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    EduPill(
                                        text = "كل الدروس (${questions.size})",
                                        active = !onlyCurrentLesson,
                                        onClick = { onlyCurrentLesson = false }
                                    )
                                    EduPill(
                                        text = "الدرس: ${selectedLesson.title}",
                                        active = onlyCurrentLesson,
                                        onClick = { onlyCurrentLesson = true }
                                    )
                                }
                            }

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                EduPill(
                                    text = "كل الأنواع",
                                    active = selectedType == null,
                                    onClick = { selectedType = null }
                                )
                                QuestionType.entries.forEach { t ->
                                    EduPill(
                                        text = t.labelAr,
                                        active = selectedType == t,
                                        onClick = { selectedType = t }
                                    )
                                }
                            }

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                EduPill(
                                    text = "كل المستويات",
                                    active = selectedDifficulty == null,
                                    onClick = { selectedDifficulty = null }
                                )
                                QuestionDifficulty.entries.forEach { d ->
                                    EduPill(
                                        text = d.labelAr,
                                        active = selectedDifficulty == d,
                                        onClick = { selectedDifficulty = d }
                                    )
                                }
                            }
                        }
                    }
                }

                if (workspace != null) {
                    item(key = "qb_hierarchy_filters") {
                        EduPanel(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(10.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                if (workspaces.isNotEmpty()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = "المسار الأكاديمي",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = EduGreenDark,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.testTag("qb_hierarchy_grade")
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                                        ) {
                                            workspaces.sortedByDescending { it.workspaceId == workspace.workspaceId }
                                                .distinctBy { it.gradeKey }.forEach { gradeWorkspace ->
                                                EduPill(
                                                    text = gradeNamesByKey[gradeWorkspace.gradeKey]?.takeIf { it.isNotBlank() } ?: "الصف الدراسي",
                                                    active = gradeWorkspace.workspaceId == workspace.workspaceId,
                                                    onClick = {
                                                        if (gradeWorkspace.workspaceId != workspace.workspaceId) {
                                                            onSelectWorkspace(gradeWorkspace.workspaceId)
                                                        }
                                                    },
                                                    testTag = "qb_hierarchy_grade_${gradeWorkspace.gradeKey}"
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "المسار الأكاديمي",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = EduGreenDark,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.testTag("qb_hierarchy_grade")
                                        )
                                        Text(
                                            text = gradeNamesByKey[workspace.gradeKey]?.takeIf { it.isNotBlank() } ?: "الصف الحالي",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = EduInk
                                        )
                                    }
                                }
                                if (questionsWithoutCurriculumLink > 0) {
                                    Text(
                                        text = "$questionsWithoutCurriculumLink سؤالاً لا يملك ارتباطاً مطابقاً في فهرس دروس مساحة العمل؛ ستظل الأسئلة متاحة في العرض العام.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = EduOrange,
                                        modifier = Modifier.testTag("qb_hierarchy_unlinked_questions")
                                    )
                                }
                                if (availableSubjects.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        EduPill(
                                            text = "كل المواد",
                                            active = selectedSubjectKey.isBlank(),
                                            onClick = {
                                                selectedSubjectKey = ""
                                                selectedBookKey = ""
                                                selectedUnitKey = ""
                                                selectedHierarchyLessonKey = ""
                                            },
                                            testTag = "qb_hierarchy_all_subjects"
                                        )
                                        availableSubjects.forEach { subject ->
                                            EduPill(
                                                text = subjectNamesByKey[subject.subjectKey]?.takeIf { it.isNotBlank() }
                                                    ?: subject.subjectName?.takeIf { it.isNotBlank() }
                                                    ?: "مادة غير مسماة",
                                                active = selectedSubjectKey == subject.subjectKey,
                                                onClick = {
                                                    selectedSubjectKey = subject.subjectKey
                                                    selectedBookKey = ""
                                                    selectedUnitKey = ""
                                                    selectedHierarchyLessonKey = ""
                                                },
                                                testTag = "qb_hierarchy_subject_${subject.subjectKey}"
                                            )
                                        }
                                    }
                                }
                                if (selectedSubjectKey.isNotBlank() || availableBooks.size > 1) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        EduPill(
                                            text = "كل الكتب",
                                            active = selectedBookKey.isBlank(),
                                            onClick = {
                                                selectedBookKey = ""
                                                selectedUnitKey = ""
                                                selectedHierarchyLessonKey = ""
                                            }
                                        )
                                        availableBooks.forEach { book ->
                                            EduPill(
                                                text = book.title,
                                                active = selectedBookKey == book.bookKey,
                                                onClick = {
                                                    selectedBookKey = book.bookKey
                                                    selectedUnitKey = ""
                                                    selectedHierarchyLessonKey = ""
                                                },
                                                testTag = "qb_hierarchy_book_${book.bookKey}"
                                            )
                                        }
                                    }
                                }
                                if (selectedBookKey.isNotBlank() && availableUnits.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        EduPill(
                                            text = "كل الوحدات",
                                            active = selectedUnitKey.isBlank(),
                                            onClick = {
                                                selectedUnitKey = ""
                                                selectedHierarchyLessonKey = ""
                                            }
                                        )
                                        availableUnits.forEach { unit ->
                                            EduPill(
                                                text = unit.unitTitle,
                                                active = selectedUnitKey == unit.unitKey,
                                                onClick = {
                                                    selectedUnitKey = unit.unitKey
                                                    selectedHierarchyLessonKey = ""
                                                },
                                                testTag = "qb_hierarchy_unit_${unit.unitKey}"
                                            )
                                        }
                                    }
                                }
                                if (selectedUnitKey.isNotBlank() && availableHierarchyLessons.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        EduPill(
                                            text = "كل الدروس",
                                            active = selectedHierarchyLessonKey.isBlank(),
                                            onClick = { selectedHierarchyLessonKey = "" }
                                        )
                                        availableHierarchyLessons.forEach { lesson ->
                                            EduPill(
                                                text = lesson.title,
                                                active = selectedHierarchyLessonKey == lesson.lessonKey,
                                                onClick = { selectedHierarchyLessonKey = lesson.lessonKey },
                                                testTag = "qb_hierarchy_lesson_${lesson.lessonKey}"
                                            )
                                        }
                                    }
                                }
                            }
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
                                        text = "ولّد أسئلة من Studio ثم اضغط «حفظ في بنك الأسئلة»، أو أضف سؤالاً يدوياً.",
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
                                    Text("الذهاب إلى Studio للتوليد", color = EduGreenDark)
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
                            approvedConceptTitlesByKey = approvedConceptTitlesByKey,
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
                if (assessments.isEmpty()) {
                    item(key = "asm_empty") {
                        EduPanel(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "لا توجد تقييمات مؤقتة بعد",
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
                    items(items = assessments, key = { "asm_${it.id}" }) { asm ->
                        val resolvedQs = remember(asm, questions) {
                            val byId = questions.associateBy { it.id }
                            asm.questionIds.mapNotNull { byId[it] }
                        }
                        AssessmentCard(
                            assessment = asm,
                            resolvedCount = resolvedQs.size,
                            onStartExam = { activeTimedAssessment = asm },
                            onExportMarkdown = { onExportAssessmentMarkdown(asm) },
                            onCopyMarkdown = {
                                val md = QuestionBankEngine.exportAssessmentMarkdown(asm, resolvedQs)
                                clipboardManager.setText(AnnotatedString(md))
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
                if (pendingResponses.isEmpty()) {
                    item(key = "grading_queue_empty") {
                        EduPanel(modifier = Modifier.fillMaxWidth()) {
                            Text("لا توجد إجابات بانتظار التصحيح", style = MaterialTheme.typography.titleSmall, color = EduInk)
                            Text(
                                "ستظهر هنا إجابات أسئلة الإجابة القصيرة وإكمال الفراغ واكتشف الخطأ وصحّح الخطأ بعد تسليمها.",
                                style = MaterialTheme.typography.bodySmall,
                                color = EduMuted
                            )
                        }
                    }
                } else {
                    items(items = pendingResponses, key = { "response_${it.responseId}" }) { response ->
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
                item(key = "concept_management_header") {
                    EduPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("المفاهيم التعليمية", style = MaterialTheme.typography.titleMedium, color = EduInk)
                            Text(
                                "أنشئ مفاهيم مرتبطة بدليل من الدرس، ثم اعتمدها واربطها بالأسئلة. لا تدخل المفاهيم غير المعتمدة في التحليل.",
                                style = MaterialTheme.typography.bodySmall,
                                color = EduMuted
                            )
                            EduYellowButton(
                                text = "إضافة مفهوم",
                                onClick = { showConceptDialog = true },
                                icon = Icons.Rounded.Add,
                                testTag = "add_concept_button"
                            )
                        }
                    }
                }
                if (concepts.isEmpty()) {
                    item(key = "concepts_empty") {
                        EduPanel(modifier = Modifier.fillMaxWidth()) {
                            Text("لا توجد مفاهيم محفوظة", style = MaterialTheme.typography.titleSmall, color = EduInk)
                            Text("ابدأ بإضافة مفهوم مع دليل من نص الدرس.", style = MaterialTheme.typography.bodySmall, color = EduMuted)
                        }
                    }
                } else {
                    items(items = concepts, key = { "concept_${it.id}" }) { concept ->
                        EduPanel(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(concept.title, style = MaterialTheme.typography.titleSmall, color = EduInk)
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
                                }
                                Text(concept.description, style = MaterialTheme.typography.bodySmall, color = EduMuted)
                                Text("دليل المصدر: ${concept.sourceEvidence}", style = MaterialTheme.typography.bodySmall, color = EduInk)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (concept.reviewStatus == "DRAFT") {
                                        OutlinedButton(onClick = { onApproveConcept(concept.id) }) { Text("اعتماد المفهوم") }
                                    } else {
                                        OutlinedButton(onClick = { mappingConcept = concept }) { Text("ربط بالأسئلة") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showConceptDialog) {
        ConceptDraftDialog(
            onDismiss = { showConceptDialog = false },
            onSave = { key, title, description, evidence ->
                onCreateConceptDraft(key, title, description, evidence)
                showConceptDialog = false
            }
        )
    }
    mappingConcept?.let { concept ->
        ConceptQuestionMappingDialog(
            concept = concept,
            questions = questions.filter { it.reviewed },
            onDismiss = { mappingConcept = null },
            onSave = { questionIds ->
                questionIds.forEach { questionId -> onMapQuestionToConcept(questionId, concept.id) }
                mappingConcept = null
            }
        )
    }

    if (showAddDialog) {
        QuestionEditorDialog(
            dialogTitle = "إضافة سؤال جديد",
            initialConcept = selectedLesson?.title.orEmpty(),
            onDismiss = { showAddDialog = false },
            onSave = { type, prompt, options, correctAnswer, rationale, diff, conceptTag, _ ->
                onAddManualQuestion(type, prompt, options, correctAnswer, rationale, diff, conceptTag)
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
            initialApprovedConceptTitles = qToEdit.conceptKeys.mapNotNull(approvedConceptTitlesByKey::get).distinct(),
            initialReviewed = qToEdit.reviewed,
            showReviewedToggle = true,
            preserveSourceText = qToEdit.sourceType == QuestionSourceType.BOOK_EXTRACTED,
            onDismiss = { editingQuestion = null },
            onSave = { type, prompt, options, correctAnswer, rationale, diff, conceptTag, reviewed ->
                onUpdateQuestion(qToEdit.id, type, prompt, options, correctAnswer, rationale, diff, conceptTag, reviewed)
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
        CreateAssessmentDialog(
            questions = questions.filter { it.reviewed },
            defaultPassPercent = lessonQuizPassPercent,
            onDismiss = { showCreateAssessmentDialog = false },
            onSave = { title, kind, qIds, minutes, passPercent, proctored, aiQuestionsOnly ->
                onCreateAssessment(title, kind, qIds, minutes, passPercent, proctored, aiQuestionsOnly)
                showCreateAssessmentDialog = false
            }
        )
    }

    activeTimedAssessment?.let { asm ->
        val byId = questions.associateBy { it.id }
        val launchValidation = LessonQuizSourcePolicy.validateAssessmentForLaunch(asm, byId)
        if (!launchValidation.isValid) {
            AlertDialog(
                onDismissRequest = { activeTimedAssessment = null },
                containerColor = EduWhite,
                title = { Text("تعذر بدء التقييم", color = EduInk) },
                text = {
                    Text(
                        text = launchValidation.failureReasonAr.ifBlank {
                            "تعذر تشغيل التقييم لعدم مطابقة الأسئلة لسياسة الامتحان المعتمدة."
                        },
                        color = EduInk,
                        modifier = Modifier.testTag("assessment_launch_blocked_reason")
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = { activeTimedAssessment = null },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("assessment_launch_blocked_confirm")
                    ) {
                        Text("حسناً", color = EduGreenDark, fontWeight = FontWeight.Bold)
                    }
                },
                modifier = Modifier.testTag("assessment_launch_blocked_dialog")
            )
        } else {
            val examQuestions = launchValidation.eligibleQuestions
            TimedExamRunnerDialog(
                assessment = asm,
                questions = examQuestions,
                questionStats = questionStats,
                onDismiss = { activeTimedAssessment = null },
                onCompleted = { correct, total, percent, elapsedSec, xp, recordedAnswers, proctored, focusLossCount, proctoringStatus, proctoringNotes ->
                    onRecordAssessmentAttempt(
                        asm,
                        examQuestions,
                        recordedAnswers,
                        correct,
                        total,
                        percent,
                        elapsedSec,
                        xp,
                        proctored,
                        focusLossCount,
                        proctoringStatus,
                        proctoringNotes
                    )
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuestionBankCard(
    item: QuestionItem,
    approvedConceptTitlesByKey: Map<String, String>,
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
                val linkedConceptTitles = item.conceptKeys.mapNotNull(approvedConceptTitlesByKey::get).distinct()
                val conceptLabels = linkedConceptTitles.ifEmpty {
                    listOf(ConceptMasteryEngine.effectiveConceptTag(item)).filter(String::isNotBlank)
                }
                conceptLabels.forEach { conceptLabel ->
                    Surface(shape = RoundedCornerShape(8.dp), color = EduMint) {
                        Text(
                            text = if (linkedConceptTitles.isNotEmpty()) conceptLabel
                                else if (item.sourceType == QuestionSourceType.BOOK_EXTRACTED) "التصنيف: $conceptLabel" else conceptLabel,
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
    initialApprovedConceptTitles: List<String> = emptyList(),
    initialReviewed: Boolean = false,
    showReviewedToggle: Boolean = false,
    preserveSourceText: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (QuestionType, String, List<String>, String, String, QuestionDifficulty, String, Boolean) -> Unit
) {
    var type by remember { mutableStateOf(initialType) }
    var difficulty by remember { mutableStateOf(initialDifficulty) }
    var prompt by remember { mutableStateOf(initialPrompt) }
    var optionsRaw by remember { mutableStateOf(initialOptions.joinToString("\n")) }
    var correctAnswer by remember { mutableStateOf(initialCorrectAnswer) }
    var rationale by remember { mutableStateOf(initialRationale) }
    var conceptTag by remember { mutableStateOf(initialConcept) }
    var reviewed by remember { mutableStateOf(initialReviewed) }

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
                if (initialApprovedConceptTitles.isNotEmpty()) {
                    Surface(
                        color = EduMint.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                "المفاهيم المعتمدة المرتبطة",
                                style = MaterialTheme.typography.labelMedium,
                                color = EduGreenDark,
                                fontWeight = FontWeight.Bold
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                initialApprovedConceptTitles.forEach { title ->
                                    Surface(
                                        color = EduWhite,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, EduGreen.copy(alpha = 0.35f))
                                    ) {
                                        Text(
                                            title,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EduGreenDark,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                "تُحفظ هذه الروابط كما هي عند تعديل السؤال. لإضافتها أو تغييرها استخدم إدارة المفاهيم.",
                                style = MaterialTheme.typography.bodySmall,
                                color = EduMuted
                            )
                        }
                    }
                }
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
                    onSave(type, if (preserveSourceText) initialPrompt else prompt, opts, finalAnswer, rationale, difficulty, conceptTag.trim(), reviewed)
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


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssessmentCard(
    assessment: AssessmentRecord,
    resolvedCount: Int,
    onStartExam: () -> Unit,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateAssessmentDialog(
    questions: List<QuestionItem>,
    defaultPassPercent: Int = com.example.data.repository.EduMiniRepository.LESSON_QUIZ_PASS_PERCENT,
    onDismiss: () -> Unit,
    onSave: (String, AssessmentKind, List<String>, Int, Int, Boolean, Boolean) -> Unit
) {
    var title by remember { mutableStateOf("امتحان الدرس التكويني") }
    var kind by remember { mutableStateOf(AssessmentKind.FORMATIVE) }
    var minutesText by remember { mutableStateOf("10") }
    var passText by remember(defaultPassPercent) { mutableStateOf(defaultPassPercent.toString()) }
    var filterQuery by remember { mutableStateOf("") }
    var aiQuestionsOnly by remember { mutableStateOf(true) }
    var proctored by remember { mutableStateOf(true) }

    val candidateQuestions = remember(questions, aiQuestionsOnly) {
        LessonQuizSourcePolicy.filterQuestionsForFormalExam(
            questions = questions,
            aiQuestionsOnly = aiQuestionsOnly
        )
    }

    val selectedIds = remember(questions) {
        mutableStateListOf<String>()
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
        title = { Text("إنشاء تقييم مؤقت جديد", style = MaterialTheme.typography.titleMedium, color = EduInk) },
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
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AssessmentKind.entries.forEach { k ->
                        EduPill(text = k.labelAr, active = kind == k, onClick = { kind = k })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = minutesText,
                        onValueChange = { minutesText = it.filter { c -> c.isDigit() } },
                        label = { Text("المدة (دقائق)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = passText,
                        onValueChange = { passText = it.filter { c -> c.isDigit() } },
                        label = { Text("درجة النجاح %") },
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
                            text = "لا توجد أسئلة مولدة بالذكاء الاصطناعي ومعتمدة بعد. ولّد أسئلة من Studio واعتمدها، أو ألغِ هذا الخيار لاستخدام أسئلة أخرى معتمدة.",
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
private fun TimedExamRunnerDialog(
    assessment: AssessmentRecord,
    questions: List<QuestionItem>,
    questionStats: Map<String, QuestionMasteryStats>,
    onDismiss: () -> Unit,
    onCompleted: (
        correct: Int,
        total: Int,
        scorePercent: Int,
        elapsedSeconds: Int,
        xp: Int,
        answers: Map<String, String>,
        proctored: Boolean,
        focusLossCount: Int,
        proctoringStatus: String,
        proctoringNotes: String
    ) -> Unit
) {
    val answers = remember(assessment.id) { mutableStateMapOf<String, String>() }
    val totalAllowedSeconds = (assessment.timeLimitMinutes * 60).coerceAtLeast(0)
    var remainingSeconds by remember(assessment.id) { mutableIntStateOf(totalAllowedSeconds) }
    var elapsedSeconds by remember(assessment.id) { mutableIntStateOf(0) }
    var finished by remember(assessment.id) { mutableStateOf(false) }
    var focusLossCount by remember(assessment.id) { mutableIntStateOf(0) }
    var showFocusWarning by remember(assessment.id) { mutableStateOf(false) }
    var finalProctorReport by remember(assessment.id) { mutableStateOf<ExamProctoringReport?>(null) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, assessment.proctored, finished) {
        if (!assessment.proctored || finished) {
            onDispose {}
        } else {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_PAUSE && !finished) {
                    focusLossCount += 1
                    showFocusWarning = true
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }
    }

    fun finishExam(timedOut: Boolean = false) {
        if (finished) return
        finished = true
        val summary = QuestionBankEngine.gradeQuiz(questions, answers)
        val report = ExamProctoringTracker.evaluate(
            proctored = assessment.proctored,
            focusLossCount = focusLossCount,
            timedOut = timedOut
        )
        finalProctorReport = report
        onCompleted(
            summary.correctCount,
            summary.totalQuestions,
            summary.scorePercent,
            elapsedSeconds,
            summary.earnedXp,
            answers.toMap(),
            report.proctored,
            report.focusLossCount,
            report.status.id,
            report.notes
        )
    }

    LaunchedEffect(assessment.id, finished) {
        while (!finished) {
            delay(1000L)
            elapsedSeconds++
            if (totalAllowedSeconds > 0) {
                remainingSeconds = (remainingSeconds - 1).coerceAtLeast(0)
                if (remainingSeconds == 0) {
                    finishExam(timedOut = true)
                    break
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EduWhite,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(assessment.title, style = MaterialTheme.typography.titleMedium, color = EduInk, modifier = Modifier.weight(1f))
                    if (totalAllowedSeconds > 0 && !finished) {
                        val mins = remainingSeconds / 60
                        val secs = remainingSeconds % 60
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (remainingSeconds <= 60) EduRed.copy(alpha = 0.14f) else EduMint
                        ) {
                            Text(
                                text = String.format("%02d:%02d", mins, secs),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (remainingSeconds <= 60) EduRed else EduGreenDark,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                if (assessment.proctored) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (focusLossCount == 0) EduMint else EduOrange.copy(alpha = 0.18f),
                        modifier = Modifier.testTag("exam_proctoring_status_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Security,
                                contentDescription = null,
                                tint = if (focusLossCount == 0) EduGreenDark else EduOrange,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "مراقب • خروج: $focusLossCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (focusLossCount == 0) EduGreenDark else EduOrange,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (finished) {
                    val summary = QuestionBankEngine.gradeQuiz(questions, answers)
                    val pendingReviewCount = questions.count { QuestionGradingEngine.requiresTeacherReview(it.type) }
                    val passed = pendingReviewCount == 0 && summary.scorePercent >= assessment.passScorePercent
                    val proctorReport = finalProctorReport
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RadialProgressIndicator(
                            percentage = summary.scorePercent,
                            size = 96.dp,
                            strokeWidth = 9.dp,
                            label = when {
                                pendingReviewCount > 0 -> "بانتظار التصحيح"
                                passed -> "ناجح"
                                else -> "لم يجتز"
                            }
                        )
                        Text(
                            text = "${summary.correctCount}/${summary.totalQuestions} إجابة موضوعية صحيحة • الزمن: ${elapsedSeconds}ث",
                            style = MaterialTheme.typography.bodyMedium,
                            color = EduInk
                        )
                        Text(
                            text = if (pendingReviewCount > 0) {
                                "نتيجة مبدئية • بانتظار مراجعة $pendingReviewCount إجابة تحليلية"
                            } else {
                                "نسبة النجاح المطلوبة: ${assessment.passScorePercent}% • +${summary.earnedXp} XP"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (passed) EduGreenDark else EduOrange
                        )
                        if (proctorReport != null && proctorReport.proctored) {
                            val badgeColor = when (proctorReport.status) {
                                ExamProctoringStatus.CLEAN -> EduMint
                                ExamProctoringStatus.WARNING -> EduOrange.copy(alpha = 0.16f)
                                ExamProctoringStatus.FLAGGED -> EduRed.copy(alpha = 0.14f)
                                ExamProctoringStatus.UNPROCTORED -> EduBg
                            }
                            val textColor = when (proctorReport.status) {
                                ExamProctoringStatus.CLEAN -> EduGreenDark
                                ExamProctoringStatus.WARNING -> EduOrange
                                ExamProctoringStatus.FLAGGED -> EduRed
                                ExamProctoringStatus.UNPROCTORED -> EduMuted
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = badgeColor,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = proctorReport.status.labelAr,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = textColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (proctorReport.notes.isNotBlank()) {
                                        Text(
                                            text = proctorReport.notes,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = EduInk
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (assessment.proctored) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (showFocusWarning) EduOrange.copy(alpha = 0.16f) else EduMint.copy(alpha = 0.45f),
                            border = BorderStroke(
                                1.dp,
                                if (showFocusWarning) EduOrange else EduGreen.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("exam_proctoring_banner")
                        ) {
                            Text(
                                text = if (showFocusWarning) {
                                    "تنبيه مراقبة: تم رصد مغادرة شاشة الامتحان ($focusLossCount). يُسجَّل ذلك في تقرير المراقبة لولي الأمر والمعلم."
                                } else {
                                    "هذا الامتحان مراقب: يُرجى البقاء داخل شاشة الامتحان حتى إتمام التسليم."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = EduInk,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    questions.forEachIndexed { idx, q ->
                        val picked = answers[q.id].orEmpty()
                        val stats = questionStats[q.id]
                        EduPanel(modifier = Modifier.fillMaxWidth()) {
                            QuestionMasteryDiagnosticBanner(stats = stats, currentAnswer = picked)
                            Text("${idx + 1}. ${q.prompt}", style = MaterialTheme.typography.titleSmall, color = EduInk)
                            QuestionAnswerInputArea(
                                question = q,
                                currentAnswer = picked,
                                locked = false,
                                previousSelectedAnswer = stats?.lastSelectedAnswer,
                                onAnswerChange = { answers[q.id] = it }
                            )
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
            } else {
                TextButton(onClick = { finishExam(timedOut = false) }) {
                    Text("تسليم التقييم", color = EduGreenDark, fontWeight = FontWeight.Bold)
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
    val canSave = points != null && points.isFinite() && points in 0.0..response.maxPoints && feedback.isNotBlank()
    val hasSuggestion = response.aiSuggestedPoints != null
    val canAcceptSuggestion = hasSuggestion && !response.aiRequiresManualReview
    val supportsAiSuggestion = response.questionType in setOf(
        QuestionType.FIND_ERROR,
        QuestionType.CORRECT_ERROR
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
            if (!supportsAiSuggestion) {
                Surface(shape = RoundedCornerShape(8.dp), color = EduBg) {
                    Text(
                        text = "هذا السؤال يخضع للتصحيح اليدوي المباشر من المعلم (بدون اقتراح AI).",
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
            OutlinedTextField(
                value = pointsText,
                onValueChange = { pointsText = it },
                label = { Text("الدرجة من ${response.maxPoints}") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = feedback,
                onValueChange = { feedback = it },
                label = { Text("ملاحظات المعلم للطالب") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            if (hasSuggestion && points != null &&
                kotlin.math.abs(points - (response.aiSuggestedPoints ?: points)) > 0.001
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
                    onClick = { if (canSave && points != null) onFinalize(points, feedback, overrideReason, false) },
                    enabled = canSave,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("finalize_manual_grade_button_${response.responseId}")
                ) { Text("اعتماد يدوياً") }
            }
            if (canAcceptSuggestion && canSave && points != null &&
                kotlin.math.abs(points - (response.aiSuggestedPoints ?: points)) < 0.001
            ) {
                OutlinedButton(
                    onClick = { onFinalize(points, feedback, overrideReason, true) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                ) { Text("اعتماد اقتراح AI بعد المراجعة") }
            }
            if (hasSuggestion && canSave && points != null &&
                kotlin.math.abs(points - (response.aiSuggestedPoints ?: points)) > 0.001 &&
                overrideReason.isNotBlank()
            ) {
                OutlinedButton(
                    onClick = { onFinalize(points, feedback, overrideReason, true) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                ) { Text("اعتماد الدرجة المعدّلة بمساعدة AI") }
            }
        }
    }
}


@Composable
private fun ConceptDraftDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit
) {
    var key by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var evidence by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة مفهوم تعليمي", color = EduInk) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(key, { key = it }, label = { Text("مفتاح المفهوم (بالإنجليزية)") }, singleLine = true)
                OutlinedTextField(title, { title = it }, label = { Text("اسم المفهوم") }, singleLine = true)
                OutlinedTextField(description, { description = it }, label = { Text("وصف المفهوم") }, minLines = 2)
                OutlinedTextField(evidence, { evidence = it }, label = { Text("دليل من نص الدرس أو الصفحة") }, minLines = 3)
                Text("سيُحفظ المفهوم كمسودة حتى يعتمد المعلم صحته ودليل المصدر.", style = MaterialTheme.typography.bodySmall, color = EduMuted)
            }
        },
        confirmButton = {
            TextButton(
                enabled = key.isNotBlank() && title.isNotBlank() && evidence.isNotBlank(),
                onClick = { onSave(key.trim(), title.trim(), description.trim(), evidence.trim()) }
            ) { Text("حفظ المسودة", color = EduGreenDark) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء", color = EduMuted) } },
        containerColor = EduWhite
    )
}

@Composable
private fun ConceptQuestionMappingDialog(
    concept: com.example.data.local.ConceptEntity,
    questions: List<QuestionItem>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit
) {
    val selectedIds = remember(concept.id) { mutableStateListOf<String>() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ربط أسئلة بمفهوم: ${concept.title}", color = EduInk) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("اختر الأسئلة التي تقيس هذا المفهوم. يمكن ربط السؤال بأكثر من مفهوم.", style = MaterialTheme.typography.bodySmall, color = EduMuted)
                questions.forEach { question ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = question.id in selectedIds,
                            onCheckedChange = { checked ->
                                if (checked && question.id !in selectedIds) selectedIds.add(question.id)
                                else selectedIds.remove(question.id)
                            }
                        )
                        Text(question.prompt, style = MaterialTheme.typography.bodySmall, color = EduInk)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = selectedIds.isNotEmpty(),
                onClick = { onSave(selectedIds.toList()) }
            ) { Text("حفظ الربط", color = EduGreenDark) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء", color = EduMuted) } },
        containerColor = EduWhite
    )
}
