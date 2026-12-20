package com.example.ui.components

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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.LearningObjectiveEntity
import com.example.data.local.QuestionResponseEntity
import com.example.data.repository.EduMiniRepository
import com.example.data.repository.QuestionBankEngine
import com.example.data.repository.ResponseGradingMode
import com.example.data.repository.ResponseGradingStatus
import com.example.data.repository.StudentQuestionFeedbackRecord
import com.example.data.repository.QuestionGradingEngine
import com.example.data.repository.InteractiveLessonParser
import com.example.data.workspace.LessonSourcePageRangeResolver
import com.example.data.workspace.RoomBookIndexProjection
import com.example.domain.quiz.LessonQuizSourcePolicy
import com.example.model.DraftRecord
import com.example.model.DraftStatus
import com.example.model.InteractivePackageRecord
import com.example.model.InteractiveLessonSection
import com.example.model.LearnerProfile
import com.example.model.LessonConceptOption
import com.example.model.QuestionSourceType
import com.example.model.LessonQuizCompletionResult
import com.example.model.LessonRef
import com.example.model.QuestionItem
import com.example.model.QuestionMasteryStats
import com.example.model.TaskType
import com.example.ui.theme.EduBg
import com.example.ui.theme.EduBlue
import com.example.ui.theme.EduGreen
import com.example.ui.theme.EduGreenDark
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
import com.example.ui.theme.EduYellow

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentStudyDialog(
    lesson: LessonRef,
    bookRelativePath: String? = null,
    bookSchemaVersion: String? = null,
    bookHierarchyLabel: String? = null,
    drafts: List<DraftRecord>,
    packages: List<InteractivePackageRecord>,
    lessonQuestions: List<QuestionItem>,
    allLessonQuestionIds: Set<String> = emptySet(),
    learningObjectives: List<LearningObjectiveEntity> = emptyList(),
    lessonConcepts: List<LessonConceptOption> = emptyList(),
    questionStats: Map<String, QuestionMasteryStats> = emptyMap(),
    isCompleted: Boolean,
    hasNextLesson: Boolean = false,
    lastQuizResult: LessonQuizCompletionResult? = null,
    gradedFeedback: List<StudentQuestionFeedbackRecord> = emptyList(),
    userQuestionResponses: List<QuestionResponseEntity> = emptyList(),
    lessonQuizPassPercent: Int = EduMiniRepository.LESSON_QUIZ_PASS_PERCENT,
    activeLearnerId: String = LearnerProfile.DEFAULT_USER_ID,
    showAdminShortcuts: Boolean = false,
    onOpenGenerateQuestions: (() -> Unit)? = null,
    onSubmitLessonQuiz: (List<QuestionItem>, Map<String, String>) -> Unit,
    onOpenNextLesson: () -> Unit = {},
    onInteractiveXpEarned: (Int) -> Unit = {},
    onInteractiveQuestionAnswered: (
        prompt: String,
        conceptTag: String,
        selectedAnswer: String,
        correctAnswer: String,
        isCorrect: Boolean,
        options: List<String>,
        sourceMode: String
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    onDismiss: () -> Unit
) {
    val visibleDraftStatuses = remember(showAdminShortcuts) {
        if (showAdminShortcuts) {
            setOf(DraftStatus.PUBLISHED.id, DraftStatus.APPROVED.id)
        } else {
            setOf(DraftStatus.PUBLISHED.id)
        }
    }
    val pedagogicalTaskOrder = remember {
        mapOf(
            TaskType.OBJECTIVES to 0,
            TaskType.VOCABULARY to 1,
            TaskType.EXPLANATION to 2,
            TaskType.WORKED_EXAMPLES to 3,
            TaskType.SUMMARY to 4,
            TaskType.LESSON_REVIEW to 5,
            TaskType.DIFFICULTY_ADAPTER to 6
        )
    }
    val studyDrafts = remember(drafts, visibleDraftStatuses) {
        drafts.filter {
            it.status in visibleDraftStatuses &&
                it.task in pedagogicalTaskOrder.keys
        }.sortedWith(
            compareBy<DraftRecord> { pedagogicalTaskOrder[it.task] ?: 99 }
                .thenByDescending { it.version }
        )
    }
    val remediationDrafts = remember(drafts, visibleDraftStatuses, activeLearnerId) {
        drafts.filter {
            it.status in visibleDraftStatuses &&
                it.task == TaskType.REMEDIATION &&
                it.targetLearnerId.isNotBlank() &&
                it.targetLearnerId == activeLearnerId
        }.sortedByDescending { it.version }
    }
    val visibleObjectives = remember(learningObjectives, showAdminShortcuts) {
        if (showAdminShortcuts) learningObjectives else learningObjectives.filter { it.reviewStatus == "APPROVED" }
    }
    val visibleConcepts = remember(lessonConcepts, showAdminShortcuts) {
        if (showAdminShortcuts) lessonConcepts else lessonConcepts.filter { it.reviewStatus == "APPROVED" }
    }
    val approvedDrafts = studyDrafts
    val supportMaterialsCount = approvedDrafts.size + remediationDrafts.size
    val approvedInteractiveLessonDraft = remember(drafts, visibleDraftStatuses) {
        drafts.filter { it.status in visibleDraftStatuses && it.task == TaskType.INTERACTIVE_LESSON }
            .sortedWith(
                compareByDescending<DraftRecord> { it.status == DraftStatus.PUBLISHED.id }
                    .thenByDescending { it.version }
            )
            .firstOrNull()
    }
    val interactiveLesson = remember(approvedInteractiveLessonDraft) {
        approvedInteractiveLessonDraft?.let { InteractiveLessonParser.parseStrictJson(it.content) }
    }
    val linkedBookQuestions = remember(lessonQuestions, interactiveLesson) {
        val linkedIds = interactiveLesson?.bookQuestionIds.orEmpty().toSet()
        lessonQuestions.filter { it.id in linkedIds && it.sourceType == QuestionSourceType.BOOK_EXTRACTED && it.reviewed }
    }
    val lessonQuizQuestions = remember(lessonQuestions, lesson) {
        LessonQuizSourcePolicy.filterSelectedLessonPassQuizQuestions(
            lessonQuestions = lessonQuestions,
            targetLesson = lesson
        )
    }
    val effectiveHistoricalQuestionIds = remember(allLessonQuestionIds, lessonQuestions) {
        allLessonQuestionIds + lessonQuestions.map { it.id }
    }
    // Published activity packages are supplementary learning activities, not the lesson explanation.
    val publishedActivitiesPkg = remember(packages) { packages.firstOrNull { it.publishedForStudents } }
    val hasInteractive = interactiveLesson != null
    val lessonImagePaths = remember(bookRelativePath, bookSchemaVersion, lesson) {
        val bookPath = bookRelativePath?.takeIf { it.isNotBlank() }
        val pageRange = LessonSourcePageRangeResolver.resolve(bookSchemaVersion, lesson)
        // Original textbook pages are a teacher/admin source-review tool, not learner content.
        if (!showAdminShortcuts || bookPath == null || pageRange == null) {
            emptyList()
        } else {
            runCatching {
                RoomBookIndexProjection.lessonPageImageRelativePaths(
                    bookRelativePath = bookPath,
                    pdfPageStart = pageRange.start,
                    pdfPageEnd = pageRange.end,
                    directImageNumbering = pageRange.directImageNumbering
                )
            }.getOrDefault(emptyList())
        }
    }
    // Without a PDF, start directly in the published interactive lesson when available.
    var activeTab by rememberSaveable(lesson.lessonKey, lesson.bookKey, lesson.unitKey, lessonImagePaths.size, hasInteractive) {
        mutableIntStateOf(initialStudentStudyTab(hasPdf = lessonImagePaths.isNotEmpty()))
    }
    var showPagesAlongsideInteractive by remember(lesson.lessonKey, lesson.bookKey, lesson.unitKey, lessonImagePaths) {
        mutableStateOf(lessonImagePaths.isNotEmpty())
    }
    var interactiveCompletedXp by remember(lesson.bookKey, lesson.unitKey, lesson.lessonKey) {
        mutableStateOf<Int?>(null)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(8.dp),
            shape = RoundedCornerShape(20.dp),
            color = EduBg
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Surface(color = EduGreenDark, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                androidx.compose.ui.graphics.Brush.linearGradient(
                                    colors = listOf(com.example.ui.theme.EduSlateDark, EduGreenDark, EduGreen)
                                )
                            )
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = lesson.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = EduWhite,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            val hierarchyPrefix = bookHierarchyLabel?.takeIf { it.isNotBlank() } ?: lesson.bookTitle
                            Text(
                                text = "$hierarchyPrefix • ${lesson.unitTitle}" +
                                    (if (isCompleted) " • مكتمل ✓" else ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = EduWhite.copy(alpha = 0.92f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("close_student_study_dialog")
                        ) {
                            Icon(Icons.Outlined.Close, contentDescription = "إغلاق", tint = EduWhite)
                        }
                    }
                }

                // Clear separation between Learning Content (0, 1, 2) and Pass-Quiz Gate (3)
                val contentSteps = buildList {
                    if (lessonImagePaths.isNotEmpty()) {
                        add(0 to Triple("صفحات الكتاب", Icons.Outlined.Image, null))
                    }
                    add(1 to Triple("الدرس التفاعلي", Icons.Rounded.AutoAwesome, if (hasInteractive) "متاح" else null))
                    add(2 to Triple("الشرح والتقوية", Icons.AutoMirrored.Rounded.MenuBook, supportMaterialsCount.takeIf { it > 0 }?.toString()))
                }
                val isQuizMode = activeTab == 3
                Surface(
                    color = EduWhite,
                    border = BorderStroke(1.dp, EduLine),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            itemsIndexed(contentSteps) { _, (tabIndex, step) ->
                                val (label, icon, badgeText) = step
                                val selected = activeTab == tabIndex
                                val tabShape = RoundedCornerShape(14.dp)
                                Surface(
                                    shape = tabShape,
                                    color = if (selected) EduGreen else EduBg,
                                    border = BorderStroke(1.dp, if (selected) EduGreen else EduLine),
                                    modifier = Modifier
                                        .testTag("student_study_tab_$tabIndex")
                                        .minimumInteractiveComponentSize()
                                        .clip(tabShape)
                                        .clickable { activeTab = tabIndex }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = if (selected) EduWhite else EduGreenDark,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) EduWhite else EduInk,
                                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (!badgeText.isNullOrBlank()) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (selected) EduWhite.copy(alpha = 0.22f) else EduMint
                                            ) {
                                                Text(
                                                    text = badgeText,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (selected) EduWhite else EduGreenDark,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            item(key = "study_quiz_zone_divider") {
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(26.dp)
                                        .background(EduLine)
                                )
                            }

                            item(key = "study_quiz_gate_tab") {
                                val selected = isQuizMode
                                val tabShape = RoundedCornerShape(14.dp)
                                Surface(
                                    shape = tabShape,
                                    color = if (selected) EduPurple else EduLilac,
                                    border = BorderStroke(1.dp, if (selected) EduPurple else EduPurple.copy(alpha = 0.4f)),
                                    modifier = Modifier
                                        .testTag("student_study_tab_3")
                                        .minimumInteractiveComponentSize()
                                        .clip(tabShape)
                                        .clickable { activeTab = 3 }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Quiz,
                                            contentDescription = null,
                                            tint = if (selected) EduWhite else EduPurple,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "اختبار الاجتياز",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) EduWhite else EduPurple,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        lessonQuizQuestions.size.takeIf { it > 0 }?.let { qCount ->
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (selected) EduWhite.copy(alpha = 0.22f) else EduWhite
                                            ) {
                                                Text(
                                                    text = qCount.toString(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (selected) EduWhite else EduPurple,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Surface(
                            color = if (isQuizMode) EduLilac.copy(alpha = 0.65f) else EduMint.copy(alpha = 0.32f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("student_study_mode_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (isQuizMode) Icons.Rounded.Quiz else Icons.AutoMirrored.Rounded.MenuBook,
                                    contentDescription = null,
                                    tint = if (isQuizMode) EduPurple else EduGreenDark,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (isQuizMode) {
                                        "وضع التقييم وبوابة الاجتياز • يتطلب تحقيق ${lessonQuizPassPercent}%+ لإكمال الدرس"
                                    } else {
                                        "وضع المحتوى والشرح التفاعلي • استكمل الفهم قبل دخول اختبار الاجتياز"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isQuizMode) EduPurple else EduGreenDark,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    when (activeTab) {
                        0 -> {
                            val hasPdf = lessonImagePaths.isNotEmpty()
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (hasPdf) {
                                    LessonPageImageViewer(
                                        workspaceRoot = lesson.rootPath,
                                        imageRelativePaths = lessonImagePaths,
                                        title = lesson.title
                                    )
                                } else {
                                    EduPanel(modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            text = "لا تتوفر صور صفحات لهذا الدرس. تحقق من ربط صور الكتاب في مساحة العمل.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = EduMuted
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { activeTab = 1 },
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, EduPurple),
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("study_toggle_interactive_button")
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = EduPurple, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = if (hasInteractive) "فتح الدرس التفاعلي" else "الدرس التفاعلي",
                                            color = EduPurple,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                    Button(
                                        onClick = { activeTab = 3 },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = EduYellow, contentColor = EduInk),
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("study_finish_reading_quiz_button")
                                    ) {
                                        Icon(Icons.Rounded.Quiz, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text("اختبار الاجتياز", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        1 -> Column(modifier = Modifier.fillMaxSize()) {
                            Surface(
                                color = EduWhite,
                                border = BorderStroke(1.dp, EduLine),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (lessonImagePaths.isNotEmpty()) {
                                            OutlinedButton(
                                                onClick = { showPagesAlongsideInteractive = !showPagesAlongsideInteractive },
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(1.dp, EduGreen),
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("study_toggle_pdf_button")
                                            ) {
                                                Icon(Icons.Outlined.Image, contentDescription = null, tint = EduGreenDark, modifier = Modifier.size(15.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = if (showPagesAlongsideInteractive) "إخفاء صفحات الكتاب" else "عرض صفحات الكتاب بجانب الدرس",
                                                    color = EduGreenDark,
                                                    style = MaterialTheme.typography.labelMedium
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.weight(1f))
                                        Button(
                                            onClick = { activeTab = 3 },
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = EduYellow, contentColor = EduInk),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("study_interactive_to_quiz_button")
                                        ) {
                                            Text("اختبار الاجتياز", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                        }
                                    }

                                }
                            }

                            AnimatedVisibility(visible = interactiveCompletedXp != null) {
                                Surface(
                                    color = EduMint,
                                    border = BorderStroke(1.dp, EduGreen),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EduGreenDark, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = "أتممت الأنشطة التعليمية (+${interactiveCompletedXp ?: 0} XP)!",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = EduGreenDark,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Button(
                                            onClick = { activeTab = 3 },
                                            shape = RoundedCornerShape(8.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = EduGreen, contentColor = EduWhite),
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Text("ابدأ الاختبار", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }

                            val interactiveBody: @Composable (Modifier) -> Unit = { bodyMod ->
                                var focusCardMode by remember(lesson.lessonKey, approvedInteractiveLessonDraft?.id) {
                                    mutableStateOf(true)
                                }
                                var activeCardIndex by remember(lesson.lessonKey, approvedInteractiveLessonDraft?.id) {
                                    mutableIntStateOf(0)
                                }
                                val checkpointResults = remember(lesson.lessonKey, approvedInteractiveLessonDraft?.id) {
                                    mutableStateMapOf<Int, Boolean>()
                                }

                                Column(modifier = bodyMod) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                            .verticalScroll(rememberScrollState())
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        if (visibleObjectives.isNotEmpty() || visibleConcepts.isNotEmpty()) {
                                            LessonStructureOverviewCard(
                                                objectives = visibleObjectives,
                                                concepts = visibleConcepts
                                            )
                                        }
                                        if (interactiveLesson != null) {
                                            val totalDeckCards = 1 + interactiveLesson.sections.size + 1
                                            val clampedCardIndex = activeCardIndex.coerceIn(0, totalDeckCards - 1)
                                            if (clampedCardIndex != activeCardIndex) {
                                                activeCardIndex = clampedCardIndex
                                            }
                                            val totalCheckpoints = interactiveLesson.sections.count {
                                                it.checkpointQuestion.isNotBlank() && it.checkpointOptions.isNotEmpty()
                                            }
                                            val solvedCheckpoints = checkpointResults.count { it.value }
                                            val deckProgressTarget = if (focusCardMode) {
                                                (clampedCardIndex + 1).toFloat() / totalDeckCards.coerceAtLeast(1)
                                            } else if (totalCheckpoints > 0) {
                                                solvedCheckpoints.toFloat() / totalCheckpoints
                                            } else {
                                                1f
                                            }
                                            val animatedDeckProgress by animateFloatAsState(
                                                targetValue = deckProgressTarget.coerceIn(0f, 1f),
                                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                                label = "interactive_deck_progress"
                                            )

                                            // Progress & Focused Mode Controls
                                            Surface(
                                                shape = RoundedCornerShape(14.dp),
                                                color = EduWhite,
                                                border = BorderStroke(1.dp, EduPurple.copy(alpha = 0.25f)),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("study_interactive_progress_bar")
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(10.dp),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                                                imageVector = Icons.Rounded.Bolt,
                                                                contentDescription = null,
                                                                tint = EduPurple,
                                                                modifier = Modifier.size(17.dp)
                                                            )
                                                            Text(
                                                                text = if (focusCardMode) {
                                                                    "البطاقة ${clampedCardIndex + 1} من $totalDeckCards"
                                                                } else {
                                                                    "استعراض كامل الدرس (${interactiveLesson.sections.size} محطات)"
                                                                },
                                                                style = MaterialTheme.typography.labelLarge,
                                                                color = EduInk,
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                        }
                                                        if (totalCheckpoints > 0) {
                                                            Surface(
                                                                shape = RoundedCornerShape(999.dp),
                                                                color = if (solvedCheckpoints == totalCheckpoints) EduMint else EduLilac.copy(alpha = 0.65f)
                                                            ) {
                                                                Text(
                                                                    text = "تحقق الفهم: $solvedCheckpoints/$totalCheckpoints",
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = if (solvedCheckpoints == totalCheckpoints) EduGreenDark else EduPurple,
                                                                    fontWeight = FontWeight.Bold,
                                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                                )
                                                            }
                                                        }
                                                    }

                                                    LinearProgressIndicator(
                                                        progress = { animatedDeckProgress },
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(6.dp)
                                                            .clip(RoundedCornerShape(999.dp)),
                                                        color = if (solvedCheckpoints == totalCheckpoints && totalCheckpoints > 0) EduGreen else EduPurple,
                                                        trackColor = EduBg
                                                    )

                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Surface(
                                                            shape = RoundedCornerShape(10.dp),
                                                            color = if (focusCardMode) EduPurple else EduBg,
                                                            border = BorderStroke(1.dp, if (focusCardMode) EduPurple else EduLine),
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .minimumInteractiveComponentSize()
                                                                .clip(RoundedCornerShape(10.dp))
                                                                .clickable { focusCardMode = true }
                                                                .testTag("study_interactive_mode_stepper")
                                                        ) {
                                                            Text(
                                                                text = "بطاقة مركّزة (خطوة بخطوة)",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = if (focusCardMode) EduWhite else EduInk,
                                                                fontWeight = FontWeight.Bold,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                                            )
                                                        }
                                                        Surface(
                                                            shape = RoundedCornerShape(10.dp),
                                                            color = if (!focusCardMode) EduPurple else EduBg,
                                                            border = BorderStroke(1.dp, if (!focusCardMode) EduPurple else EduLine),
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .minimumInteractiveComponentSize()
                                                                .clip(RoundedCornerShape(10.dp))
                                                                .clickable { focusCardMode = false }
                                                                .testTag("study_interactive_mode_full")
                                                        ) {
                                                            Text(
                                                                text = "عرض كامل الدرس",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = if (!focusCardMode) EduWhite else EduInk,
                                                                fontWeight = FontWeight.Bold,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                                            )
                                                        }
                                                    }

                                                    if (focusCardMode) {
                                                        LazyRow(
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                            modifier = Modifier.fillMaxWidth()
                                                        ) {
                                                            item(key = "nav_intro") {
                                                                InteractiveDeckStepChip(
                                                                    label = "البداية",
                                                                    selected = clampedCardIndex == 0,
                                                                    solved = false,
                                                                    onClick = { activeCardIndex = 0 },
                                                                    testTag = "study_interactive_step_chip_0"
                                                                )
                                                            }
                                                            itemsIndexed(interactiveLesson.sections) { secIdx, sec ->
                                                                val cardIdx = secIdx + 1
                                                                val isSolved = checkpointResults[secIdx] == true
                                                                InteractiveDeckStepChip(
                                                                    label = "${secIdx + 1}. ${sec.title}",
                                                                    selected = clampedCardIndex == cardIdx,
                                                                    solved = isSolved,
                                                                    onClick = { activeCardIndex = cardIdx },
                                                                    testTag = "study_interactive_step_chip_$cardIdx"
                                                                )
                                                            }
                                                            item(key = "nav_summary") {
                                                                val summaryIdx = totalDeckCards - 1
                                                                InteractiveDeckStepChip(
                                                                    label = "الخلاصة",
                                                                    selected = clampedCardIndex == summaryIdx,
                                                                    solved = false,
                                                                    onClick = { activeCardIndex = summaryIdx },
                                                                    testTag = "study_interactive_step_chip_$summaryIdx"
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            // Card 0: Core Focus Hero Card
                                            if (!focusCardMode || clampedCardIndex == 0) {
                                                InteractiveLessonHeroFocusCard(
                                                    title = interactiveLesson.title,
                                                    objective = interactiveLesson.objective,
                                                    introduction = interactiveLesson.introduction,
                                                    keyPoints = interactiveLesson.keyPoints,
                                                    sectionsCount = interactiveLesson.sections.size
                                                )
                                            }

                                            // Interactive Station Cards
                                            interactiveLesson.sections.forEachIndexed { index, section ->
                                                val cardIdx = index + 1
                                                if (!focusCardMode || clampedCardIndex == cardIdx) {
                                                    InteractiveLessonStationCard(
                                                        index = index,
                                                        totalSections = interactiveLesson.sections.size,
                                                        section = section,
                                                        solvedCorrectly = checkpointResults[index] == true,
                                                        onCheckpointAnswered = { selected, correct, isCorrect ->
                                                            if (isCorrect) {
                                                                checkpointResults[index] = true
                                                            } else {
                                                                checkpointResults.putIfAbsent(index, false)
                                                            }
                                                            onInteractiveQuestionAnswered(
                                                                section.checkpointQuestion,
                                                                section.conceptTag.ifBlank { lesson.title },
                                                                selected,
                                                                correct,
                                                                isCorrect,
                                                                section.checkpointOptions,
                                                                "interactive_lesson_checkpoint"
                                                            )
                                                        }
                                                    )
                                                }
                                            }

                                            // Final Summary & Quiz Launch Card
                                            if (!focusCardMode || clampedCardIndex == totalDeckCards - 1) {
                                                InteractiveLessonWrapUpCard(
                                                    keyPoints = interactiveLesson.keyPoints,
                                                    summary = interactiveLesson.summary,
                                                    linkedBookQuestions = linkedBookQuestions,
                                                    onGoToQuiz = { activeTab = 3 }
                                                )
                                            }

                                            if (focusCardMode) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    if (clampedCardIndex > 0) {
                                                        OutlinedButton(
                                                            onClick = { activeCardIndex = (clampedCardIndex - 1).coerceAtLeast(0) },
                                                            shape = RoundedCornerShape(12.dp),
                                                            border = BorderStroke(1.dp, EduPurple.copy(alpha = 0.5f)),
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .minimumInteractiveComponentSize()
                                                                .testTag("study_interactive_prev_card_button")
                                                        ) {
                                                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = EduPurple, modifier = Modifier.size(16.dp))
                                                            Spacer(modifier = Modifier.width(5.dp))
                                                            Text("البطاقة السابقة", color = EduPurple, fontWeight = FontWeight.Bold)
                                                        }
                                                    }
                                                    if (clampedCardIndex < totalDeckCards - 1) {
                                                        Button(
                                                            onClick = { activeCardIndex = (clampedCardIndex + 1).coerceAtMost(totalDeckCards - 1) },
                                                            shape = RoundedCornerShape(12.dp),
                                                            colors = ButtonDefaults.buttonColors(containerColor = EduPurple, contentColor = EduWhite),
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .minimumInteractiveComponentSize()
                                                                .testTag("study_interactive_next_card_button")
                                                        ) {
                                                            Text(
                                                                text = if (clampedCardIndex == 0) "ابدأ المحطة الأولى"
                                                                else if (clampedCardIndex == totalDeckCards - 2) "إلى خلاصة الدرس"
                                                                else "المحطة التالية",
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                            Spacer(modifier = Modifier.width(5.dp))
                                                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        }
                                                    } else {
                                                        Button(
                                                            onClick = { activeTab = 3 },
                                                            shape = RoundedCornerShape(12.dp),
                                                            colors = ButtonDefaults.buttonColors(containerColor = EduGreen, contentColor = EduWhite),
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .minimumInteractiveComponentSize()
                                                                .testTag("study_interactive_start_quiz_cta")
                                                        ) {
                                                            Icon(Icons.Rounded.Quiz, contentDescription = null, modifier = Modifier.size(16.dp))
                                                            Spacer(modifier = Modifier.width(5.dp))
                                                            Text("ابدأ اختبار الاجتياز", fontWeight = FontWeight.Bold)
                                                        }
                                                    }
                                                }
                                            }
                                        } else {
                                            EduPanel(modifier = Modifier.fillMaxWidth()) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.AutoAwesome,
                                                        contentDescription = null,
                                                        tint = EduMuted,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                    Text(
                                                        text = if (showAdminShortcuts) {
                                                            "لا يوجد درس تفاعلي منشور أو معتمد لهذا الدرس بعد. يمكنك نشره من الاستوديو."
                                                        } else {
                                                            "الدرس التفاعلي لهذا الدرس غير منشور بعد. تصفح الشرح والملخص أو راجع معلمك."
                                                        },
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = EduMuted
                                                    )
                                                }
                                                if (supportMaterialsCount > 0) {
                                                    OutlinedButton(
                                                        onClick = { activeTab = 2 },
                                                        shape = RoundedCornerShape(10.dp),
                                                        border = BorderStroke(1.dp, EduGreen),
                                                        modifier = Modifier.minimumInteractiveComponentSize()
                                                    ) {
                                                        Text("الانتقال إلى الشرح والتقوية", color = EduGreenDark, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    if (publishedActivitiesPkg != null) {
                                        Surface(color = EduWhite, border = BorderStroke(1.dp, EduLine), modifier = Modifier.fillMaxWidth()) {
                                            Text("أنشطة تعليمية", modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), style = MaterialTheme.typography.titleMedium, color = EduGreenDark, fontWeight = FontWeight.Bold)
                                        }
                                        SandboxedPackageWebView(
                                            rootDir = publishedActivitiesPkg.rootDir,
                                            entryFile = publishedActivitiesPkg.entryFile,
                                            modifier = Modifier.fillMaxWidth().height(460.dp),
                                            onWebQuestionAnswered = { prompt, conceptTag, selected, correct, isCorrect ->
                                                onInteractiveQuestionAnswered(prompt, conceptTag.ifBlank { lesson.title }, selected, correct, isCorrect, emptyList(), "educational_activity_html")
                                            },
                                            onWebInteractiveCompleted = { _, earnedXp ->
                                                interactiveCompletedXp = earnedXp
                                                onInteractiveXpEarned(earnedXp)
                                            }
                                        )
                                    }
                                }
                            }

                            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                val showSplit = showPagesAlongsideInteractive && lessonImagePaths.isNotEmpty()
                                val wideSplit = maxWidth >= 720.dp
                                if (showSplit && wideSplit) {
                                    Row(modifier = Modifier.fillMaxSize()) {
                                        interactiveBody(Modifier.weight(1f).fillMaxHeight())
                                        LessonPageImageViewer(
                                            workspaceRoot = lesson.rootPath,
                                            imageRelativePaths = lessonImagePaths,
                                            title = "صفحات الدرس: ${lesson.title}",
                                            viewerMinHeight = 260.dp,
                                            viewerMaxHeight = 680.dp,
                                            modifier = Modifier
                                                .weight(0.95f)
                                                .fillMaxHeight()
                                                .padding(8.dp)
                                                .testTag("interactive_side_page_viewer")
                                        )
                                    }
                                } else {
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        if (showSplit) {
                                            LessonPageImageViewer(
                                                workspaceRoot = lesson.rootPath,
                                                imageRelativePaths = lessonImagePaths,
                                                title = "صفحات الدرس: ${lesson.title}",
                                                viewerMinHeight = 160.dp,
                                                viewerMaxHeight = 250.dp,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                                    .testTag("interactive_side_page_viewer")
                                            )
                                        }
                                        interactiveBody(Modifier.weight(1f).fillMaxWidth())
                                    }
                                }
                            }
                        }

                        2 -> Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (visibleObjectives.isNotEmpty() || visibleConcepts.isNotEmpty()) {
                                LessonStructureOverviewCard(
                                    objectives = visibleObjectives,
                                    concepts = visibleConcepts
                                )
                            }
                            if (remediationDrafts.isNotEmpty()) {
                                remediationDrafts.forEach { remediation ->
                                    val statusBadge = when (remediation.status) {
                                        DraftStatus.PUBLISHED.id -> "منشور ✓"
                                        DraftStatus.APPROVED.id -> "معتمد ✓"
                                        else -> "مسودة"
                                    }
                                    EduPanel(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("student_study_remediation_card"),
                                        containerColor = EduSecurityBg,
                                        borderColor = EduOrange.copy(alpha = 0.55f),
                                        accentColor = EduOrange
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = EduOrange.copy(alpha = 0.22f)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Lightbulb,
                                                        contentDescription = null,
                                                        tint = EduSecurityText,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Text(
                                                        text = "مسار التقوية المخصّص لك • $statusBadge",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = EduSecurityText,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                        EduMarkdownReader(
                                            text = remediation.content,
                                            headerLabel = "دعم المفاهيم • الإصدار ${remediation.version}"
                                        )
                                    }
                                }
                            }
                            if (approvedDrafts.isEmpty() && remediationDrafts.isEmpty()) {
                                EduPanel(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = EduMuted)
                                        Text(
                                            text = if (showAdminShortcuts) {
                                                "لا توجد شروحات أو خطط تقوية منشورة أو معتمدة لهذا الدرس بعد."
                                            } else {
                                                "لا توجد شروحات أو ملخصات منشورة لهذا الدرس بعد."
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = EduMuted
                                        )
                                    }
                                }
                            } else {
                                approvedDrafts.forEach { d ->
                                    val statusBadge = when (d.status) {
                                        DraftStatus.PUBLISHED.id -> "منشور ✓"
                                        DraftStatus.APPROVED.id -> "معتمد ✓"
                                        else -> "مسودة"
                                    }
                                    EduMarkdownReader(
                                        text = d.content,
                                        headerLabel = "${d.task.labelAr} • الإصدار ${d.version} • $statusBadge"
                                    )
                                }
                            }
                            Button(
                                onClick = { activeTab = 3 },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = EduYellow, contentColor = EduInk),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Rounded.Quiz, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("الانتقال لاختبار نهاية الدرس", fontWeight = FontWeight.Bold)
                            }
                        }

                        else -> StudentLessonQuizTab(
                            lesson = lesson,
                            questions = lessonQuizQuestions,
                            allLessonQuestionIds = effectiveHistoricalQuestionIds,
                            questionStats = questionStats,
                            lastQuizResult = lastQuizResult,
                            gradedFeedback = gradedFeedback,
                            userQuestionResponses = userQuestionResponses,
                            lessonQuizPassPercent = lessonQuizPassPercent,
                            isCompleted = isCompleted,
                            hasNextLesson = hasNextLesson,
                            showAdminShortcuts = showAdminShortcuts,
                            onOpenGenerateQuestions = onOpenGenerateQuestions,
                            onSubmitQuiz = { answers -> onSubmitLessonQuiz(lessonQuizQuestions, answers) },
                            onOpenNextLesson = onOpenNextLesson,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // Footer strictly enforces quiz-gated completion — no manual toggle
                Surface(
                    color = EduWhite,
                    border = BorderStroke(1.dp, EduLine),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isCompleted) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = EduMint,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("student_quiz_completed_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EduGreenDark, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "تم إكمال الدرس باجتياز الاختبار ✓",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = EduGreenDark,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            if (hasNextLesson) {
                                Button(
                                    onClick = onOpenNextLesson,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = EduGreen, contentColor = EduWhite),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("student_footer_next_lesson_button")
                                ) {
                                    Text("الدرس التالي", fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.Quiz, contentDescription = null, tint = EduPurple, modifier = Modifier.size(17.dp))
                                Text(
                                    text = "يكتمل الدرس تلقائياً عند اجتياز الاختبار (${lessonQuizPassPercent}%+).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EduMuted
                                )
                            }
                            if (activeTab != 3) {
                                OutlinedButton(
                                    onClick = { activeTab = 3 },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, EduGreen),
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Text("الاختبار", color = EduGreenDark, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyQuizSafeguardBanner(
    showAdminShortcuts: Boolean,
    onOpenGenerateQuestions: (() -> Unit)?
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = EduSecurityBg,
        border = BorderStroke(1.dp, EduOrange.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("student_study_empty_quiz_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = EduSecurityText,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "بوابة اجتياز الدرس بانتظار ربط الأسئلة",
                    style = MaterialTheme.typography.labelLarge,
                    color = EduSecurityText,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (showAdminShortcuts && onOpenGenerateQuestions != null) {
                        "لحماية تسلسل التعلّم، لن يفتح الدرس التالي للطلبة تلقائياً حتى تُعتمد وتُربط أسئلة الاجتياز من بنك الأسئلة."
                    } else {
                        "لا يمكن احتساب اجتياز هذا الدرس بعد؛ أخبر معلمك بإضافة وربط أسئلة الاختبار المعتمدة."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = EduInk
                )
            }
        }
    }
}
@Composable
private fun StudentLessonQuizTab(
    lesson: LessonRef,
    questions: List<QuestionItem>,
    allLessonQuestionIds: Set<String> = emptySet(),
    questionStats: Map<String, QuestionMasteryStats>,
    lastQuizResult: LessonQuizCompletionResult?,
    gradedFeedback: List<StudentQuestionFeedbackRecord>,
    userQuestionResponses: List<QuestionResponseEntity>,
    lessonQuizPassPercent: Int,
    isCompleted: Boolean,
    hasNextLesson: Boolean,
    showAdminShortcuts: Boolean = false,
    onOpenGenerateQuestions: (() -> Unit)? = null,
    onSubmitQuiz: (Map<String, String>) -> Unit,
    onOpenNextLesson: () -> Unit,
    modifier: Modifier = Modifier
) {
    val answers = remember(lesson.lessonKey) { mutableStateMapOf<String, String>() }
    var submitted by remember(lesson.lessonKey) { mutableStateOf(false) }
    var dismissedHistory by remember(lesson.lessonKey) { mutableStateOf(false) }

    val currentQuestionIds = remember(questions) { questions.map { it.id }.toSet() }
    val historicalQuestionIds = remember(allLessonQuestionIds, currentQuestionIds) {
        if (allLessonQuestionIds.isNotEmpty()) allLessonQuestionIds else currentQuestionIds
    }
    val latestQuizAttemptResponses = remember(userQuestionResponses, historicalQuestionIds, lesson.lessonKey) {
        if (historicalQuestionIds.isEmpty()) null else {
            userQuestionResponses
                .filter { it.sourceMode == "lesson_quiz" && it.questionId in historicalQuestionIds }
                .groupBy { it.attemptGroupId }
                .values
                .maxByOrNull { group -> group.maxOfOrNull { it.submittedAt } ?: "" }
        }
    }
    val latestFinalizedAttempt = remember(gradedFeedback, historicalQuestionIds, lesson.lessonKey) {
        if (historicalQuestionIds.isEmpty()) null else {
            gradedFeedback
                .filter { it.sourceMode == "lesson_quiz" && it.questionId in historicalQuestionIds }
                .groupBy { it.attemptGroupId }
                .values
                .maxByOrNull { group -> group.maxOfOrNull { it.submittedAt } ?: "" }
        }
    }
    val finalizedStatuses = remember {
        setOf(
            ResponseGradingStatus.GRADED_AUTO.id,
            ResponseGradingStatus.GRADED_MANUAL.id,
            ResponseGradingStatus.GRADED_AI_APPROVED.id
        )
    }

    LaunchedEffect(lastQuizResult?.lessonKey, lastQuizResult?.scorePercent) {
        if (lastQuizResult != null && lastQuizResult.lessonKey == lesson.lessonKey && !dismissedHistory) {
            submitted = true
        }
    }
    LaunchedEffect(latestQuizAttemptResponses?.maxOfOrNull { it.submittedAt }, dismissedHistory) {
        val persistedGroup = latestQuizAttemptResponses
        if (persistedGroup != null && !dismissedHistory) {
            if (answers.isEmpty()) {
                persistedGroup.forEach { response ->
                    answers[response.questionId] = response.responseText
                }
            }
            submitted = true
        }
    }
    LaunchedEffect(latestFinalizedAttempt?.maxOfOrNull { it.submittedAt }, dismissedHistory) {
        val finalizedGroup = latestFinalizedAttempt
        if (finalizedGroup != null && !dismissedHistory) {
            if (answers.isEmpty()) {
                finalizedGroup.forEach { feedback ->
                    answers[feedback.questionId] = feedback.learnerResponse
                }
            }
            submitted = true
        }
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (questions.isEmpty()) {
            if (isCompleted) {
                EduPanel(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lesson_quiz_completed_empty_banner"),
                    borderColor = EduGreen,
                    containerColor = EduMint.copy(alpha = 0.45f)
                ) {
                    Text(
                        text = "اجتزت اختبار هذا الدرس مسبقاً واكتمل الدرس ✓",
                        style = MaterialTheme.typography.titleSmall,
                        color = EduGreenDark,
                        fontWeight = FontWeight.Bold
                    )
                    if (hasNextLesson) {
                        Button(
                            onClick = onOpenNextLesson,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EduGreen, contentColor = EduWhite),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("lesson_quiz_next_lesson_button")
                        ) {
                            Text("الانتقال إلى الدرس التالي", fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            EmptyQuizSafeguardBanner(
                showAdminShortcuts = showAdminShortcuts,
                onOpenGenerateQuestions = onOpenGenerateQuestions
            )
            EduPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("lesson_quiz_empty_card")
            ) {
                Text(
                    text = "لا توجد أسئلة معتمدة لاختبار اجتياز هذا الدرس بعد.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = EduMuted
                )
                if (showAdminShortcuts && onOpenGenerateQuestions != null) {
                    Spacer(modifier = Modifier.padding(top = 4.dp))
                    OutlinedButton(
                        onClick = onOpenGenerateQuestions,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, EduPurple),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("study_admin_generate_questions_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = EduPurple, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("اختيار أسئلة الاجتياز من بنك الأسئلة", color = EduPurple, fontWeight = FontWeight.Bold)
                    }
                }
            }
            return@Column
        }

        val currentSessionResult = lastQuizResult?.takeIf { it.lessonKey == lesson.lessonKey }
        val activePersistedGroup = latestQuizAttemptResponses?.takeIf { !dismissedHistory }
        val approvedAttempt = latestFinalizedAttempt?.takeIf { !dismissedHistory }
        val persistedPendingCount = activePersistedGroup?.count { it.gradingStatus !in finalizedStatuses }
        val pendingReviewCount = if (submitted) {
            when {
                currentSessionResult != null -> currentSessionResult.pendingReviewCount
                approvedAttempt != null && (persistedPendingCount == null || persistedPendingCount == 0) -> 0
                persistedPendingCount != null -> persistedPendingCount
                else -> questions.count { QuestionGradingEngine.requiresTeacherReview(it.type) }
            }
        } else 0

        if (submitted) {
            val graded = QuestionBankEngine.gradeQuiz(questions, answers, passPercent = lessonQuizPassPercent)
            val attemptIsFullyFinalized = approvedAttempt != null && pendingReviewCount == 0 && currentSessionResult == null
            val finalizedAttempt = if (attemptIsFullyFinalized) approvedAttempt else null
            val approvedCorrect = finalizedAttempt?.count { it.awardedPoints >= it.maxPoints }
            val approvedPercent = finalizedAttempt?.let { group ->
                val maximum = group.sumOf { it.maxPoints }
                if (maximum > 0.0) QuestionGradingEngine.scorePercent(group.sumOf { it.awardedPoints }, maximum) else 0
            }
            val persistedMaxPoints = activePersistedGroup?.sumOf { it.maxPoints } ?: 0.0
            val persistedAwardedPoints = activePersistedGroup?.sumOf { it.awardedPoints ?: 0.0 } ?: 0.0
            val persistedCorrect = activePersistedGroup?.count { (it.awardedPoints ?: 0.0) >= it.maxPoints && it.maxPoints > 0.0 }
            val persistedPercent = if (activePersistedGroup != null && persistedMaxPoints > 0.0 && pendingReviewCount == 0) {
                QuestionGradingEngine.scorePercent(persistedAwardedPoints, persistedMaxPoints)
            } else null
            val displayPercent = currentSessionResult?.scorePercent
                ?: approvedPercent
                ?: persistedPercent
                ?: graded.scorePercent
            val displayCorrect = currentSessionResult?.correctCount
                ?: approvedCorrect
                ?: persistedCorrect
                ?: graded.correctCount
            val displayTotal = when {
                currentSessionResult != null -> currentSessionResult.totalQuestions
                finalizedAttempt != null -> finalizedAttempt.size
                activePersistedGroup != null -> activePersistedGroup.size
                else -> graded.totalQuestions
            }
            val finalizedAfterTeacherReview = finalizedAttempt != null &&
                finalizedAttempt.any { it.gradingMode != ResponseGradingMode.AUTOMATIC }
            val displayXp = when {
                currentSessionResult != null -> currentSessionResult.earnedXp
                finalizedAfterTeacherReview -> EduMiniRepository.POINTS_LESSON_COMPLETED + (approvedCorrect ?: 0) * 5
                persistedCorrect != null -> {
                    val baseCompletion = if (isCompleted || displayPercent >= lessonQuizPassPercent) EduMiniRepository.POINTS_LESSON_COMPLETED else 0
                    baseCompletion + persistedCorrect * 5
                }
                else -> graded.earnedXp
            }
            val passed = pendingReviewCount == 0 && (
                isCompleted || displayPercent >= lessonQuizPassPercent
            )
            val activeHistoryIds = remember(activePersistedGroup, approvedAttempt) {
                (activePersistedGroup?.map { it.questionId } ?: approvedAttempt?.map { it.questionId }).orEmpty().toSet()
            }
            val historyDiffersFromCurrentQuiz = currentSessionResult == null &&
                activeHistoryIds.isNotEmpty() &&
                activeHistoryIds != currentQuestionIds

            EduPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("lesson_quiz_result_panel"),
                borderColor = if (passed) EduGreen else EduOrange,
                containerColor = if (passed) EduMint.copy(alpha = 0.45f) else EduOrange.copy(alpha = 0.1f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    RadialProgressIndicator(
                        percentage = displayPercent,
                        size = 76.dp,
                        strokeWidth = 7.dp,
                        label = when {
                            finalizedAfterTeacherReview && passed -> "مكتمل"
                            pendingReviewCount > 0 -> "مبدئية"
                            passed -> "ناجح"
                            else -> "تقوية"
                        }
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = when {
                                pendingReviewCount > 0 -> "بانتظار مراجعة المعلم ($pendingReviewCount سؤال)"
                                passed -> "أحسنت! اجتزت اختبار الدرس ✓"
                                else -> "حاول مرة أخرى لتحقيق ${lessonQuizPassPercent}%+ وإكمال الدرس"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = if (passed) EduGreenDark else EduInk
                        )
                        Text(
                            text = when {
                                finalizedAfterTeacherReview && passed ->
                                    "اعتمد المعلم الإجابات التحليلية ($displayPercent%) واكتمل الدرس."
                                finalizedAfterTeacherReview ->
                                    "اعتمد المعلم التصحيح ($displayPercent%) — يلزم ${lessonQuizPassPercent}%+ لإكمال الدرس."
                                pendingReviewCount > 0 ->
                                    "نتيجة مبدئية: $displayCorrect / $displayTotal • +$displayXp XP موضوعي"
                                else -> "النتيجة: $displayCorrect / $displayTotal ($displayPercent%) • +$displayXp XP"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = EduInk
                        )
                    }
                }
                if (historyDiffersFromCurrentQuiz) {
                    Text(
                        text = "تم تحديث أسئلة اختبار هذا الدرس منذ آخر محاولة مسجّلة لك. يمكنك إعادة المحاولة على الأسئلة الحالية.",
                        style = MaterialTheme.typography.bodySmall,
                        color = EduMuted,
                        modifier = Modifier.testTag("lesson_quiz_history_updated_notice")
                    )
                }
                if (pendingReviewCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = EduSecurityBg,
                        border = BorderStroke(1.dp, EduOrange.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "هناك $pendingReviewCount إجابة بانتظار تصحيح المعلم. لن يعتمد النجاح أو إتقان المفهوم قبل التصحيح.",
                            style = MaterialTheme.typography.bodySmall,
                            color = EduSecurityText,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                } else if (finalizedAfterTeacherReview) {
                    Text(
                        "تم اعتماد التصحيح. راجع لوحة التقدم للاطلاع على مستوى إتقان المفاهيم المحدث.",
                        style = MaterialTheme.typography.bodySmall,
                        color = EduGreenDark
                    )
                }

                approvedAttempt.orEmpty().filter { it.feedback.isNotBlank() }.forEach { feedback ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = EduWhite,
                        border = BorderStroke(1.dp, EduLine),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("ملاحظات المعلم على إجابتك", style = MaterialTheme.typography.labelMedium, color = EduGreenDark)
                            Text(feedback.questionPrompt, style = MaterialTheme.typography.bodySmall, color = EduInk)
                            Text(
                                "درجتك: ${feedback.awardedPoints}/${feedback.maxPoints}",
                                style = MaterialTheme.typography.labelMedium,
                                color = EduGreenDark
                            )
                            Text(feedback.feedback, style = MaterialTheme.typography.bodySmall, color = EduInk)
                        }
                    }
                }

                val weak = currentSessionResult?.weakConcepts.orEmpty()
                if (weak.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = EduWhite,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = EduOrange, modifier = Modifier.size(16.dp))
                            Text(
                                text = "مفاهيم تحتاج تقوية: ${weak.joinToString("، ") { it.conceptTag }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = EduInk
                            )
                        }
                    }
                }

                if (passed && hasNextLesson) {
                    Button(
                        onClick = onOpenNextLesson,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EduGreen, contentColor = EduWhite),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("lesson_quiz_next_lesson_button")
                    ) {
                        Text("الانتقال إلى الدرس التالي", fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        val approvedAttemptByQuestionId = remember(approvedAttempt) {
            approvedAttempt?.associateBy { it.questionId }.orEmpty()
        }
        questions.forEachIndexed { idx, q ->
            val picked = answers[q.id].orEmpty()
            val stats = questionStats[q.id]
            EduPanel(modifier = Modifier.fillMaxWidth()) {
                QuestionMasteryDiagnosticBanner(
                    stats = stats,
                    currentAnswer = picked
                )
                Text(
                    text = "${idx + 1}. ${q.prompt}",
                    style = MaterialTheme.typography.titleSmall,
                    color = EduInk
                )
                QuestionAnswerInputArea(
                    question = q,
                    currentAnswer = picked,
                    locked = submitted,
                    previousSelectedAnswer = stats?.lastSelectedAnswer,
                    onAnswerChange = { answers[q.id] = it }
                )
                if (submitted) {
                    if (QuestionGradingEngine.requiresTeacherReview(q.type)) {
                        val gradedItem = approvedAttemptByQuestionId[q.id]
                        if (gradedItem != null) {
                            val fullPoints = gradedItem.awardedPoints >= gradedItem.maxPoints
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (fullPoints) EduMint else EduOrange.copy(alpha = 0.14f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "تم تصحيح المعلم: ${gradedItem.awardedPoints}/${gradedItem.maxPoints}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (fullPoints) EduGreenDark else EduInk
                                    )
                                    Text(
                                        text = "الإجابة النموذجية: ${q.correctAnswer}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = EduInk
                                    )
                                    if (gradedItem.feedback.isNotBlank()) {
                                        Text(
                                            text = "ملاحظة المعلم: ${gradedItem.feedback}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = EduMuted
                                        )
                                    }
                                }
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = EduOrange.copy(alpha = 0.12f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "تم تسجيل الإجابة وبانتظار مراجعة المعلم. لن تظهر الإجابة النموذجية قبل اعتماد التصحيح.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EduInk,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                    } else {
                        val rightNow = QuestionBankEngine.isAnswerCorrect(q, picked)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (rightNow) EduMint else EduRed.copy(alpha = 0.1f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = if (rightNow) "إجابة صحيحة ✓" else "الإجابة الصحيحة: ${q.correctAnswer}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (rightNow) EduGreenDark else EduRed
                                )
                                if (q.rationale.isNotBlank()) {
                                    Text(q.rationale, style = MaterialTheme.typography.bodySmall, color = EduInk)
                                }
                            }
                        }
                    }
                }
            }
        }

        val answeredCount = questions.count { !answers[it.id].isNullOrBlank() }
        if (!submitted) {
            EduYellowButton(
                text = "اعتماد اختبار الدرس (${answeredCount}/${questions.size})",
                onClick = {
                    dismissedHistory = false
                    submitted = true
                    onSubmitQuiz(answers.toMap())
                },
                enabled = answeredCount > 0,
                icon = Icons.Rounded.CheckCircle,
                testTag = "submit_lesson_quiz_button"
            )
        } else {
            OutlinedButton(
                onClick = {
                    answers.clear()
                    dismissedHistory = true
                    submitted = false
                },
                enabled = pendingReviewCount == 0,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, if (pendingReviewCount == 0) EduGreen else EduLine),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("retry_lesson_quiz_button")
            ) {
                Text(
                    text = if (pendingReviewCount > 0) {
                        "بانتظار مراجعة المعلم — لا يمكن إعادة المحاولة الآن"
                    } else {
                        "إعادة محاولة الاختبار"
                    },
                    color = if (pendingReviewCount == 0) EduGreenDark else EduMuted,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}


internal fun initialStudentStudyTab(hasPdf: Boolean): Int =
    if (hasPdf) 0 else 1

@Composable
private fun InteractiveDeckStepChip(
    label: String,
    selected: Boolean,
    solved: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = when {
            selected -> EduPurple
            solved -> EduMint
            else -> EduBg
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = when {
                selected -> EduPurple
                solved -> EduGreen
                else -> EduLine
            }
        ),
        modifier = Modifier
            .widthIn(max = 180.dp)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (solved) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "تم الفهم",
                    tint = if (selected) EduWhite else EduGreenDark,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = when {
                    selected -> EduWhite
                    solved -> EduGreenDark
                    else -> EduInk
                },
                fontWeight = if (selected || solved) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun InteractiveLessonHeroFocusCard(
    title: String,
    objective: String,
    introduction: String,
    keyPoints: List<String>,
    sectionsCount: Int
) {
    EduPanel(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("study_interactive_hero_card"),
        containerColor = EduWhite,
        borderColor = EduGreen.copy(alpha = 0.5f),
        accentColor = EduGreen
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = EduMint
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.Star, contentDescription = null, tint = EduGreenDark, modifier = Modifier.size(14.dp))
                    Text(
                        text = "المعلومة المركزية • $sectionsCount محطات",
                        style = MaterialTheme.typography.labelSmall,
                        color = EduGreenDark,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = EduInk,
            fontWeight = FontWeight.ExtraBold
        )
        if (objective.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = EduMint.copy(alpha = 0.4f),
                border = BorderStroke(1.dp, EduGreen.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Flag, contentDescription = null, tint = EduGreenDark, modifier = Modifier.size(16.dp))
                    Text(
                        text = "هدفك من الدرس: $objective",
                        style = MaterialTheme.typography.bodyMedium,
                        color = EduGreenDark,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        if (keyPoints.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = EduYellow.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, EduOrange.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("study_interactive_core_highlights")
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = EduOrange, modifier = Modifier.size(16.dp))
                        Text(
                            text = "ركّز على أهم النقاط أولاً",
                            style = MaterialTheme.typography.labelLarge,
                            color = EduInk,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    keyPoints.take(4).forEach { point ->
                        Text(
                            text = "✦ $point",
                            style = MaterialTheme.typography.bodySmall,
                            color = EduInk,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
        if (introduction.isNotBlank()) {
            EduMarkdownReader(text = introduction, headerLabel = "تمهيد سريع")
        }
    }
}

@Composable
private fun InteractiveLessonStationCard(
    index: Int,
    totalSections: Int,
    section: InteractiveLessonSection,
    solvedCorrectly: Boolean,
    onCheckpointAnswered: (selected: String, correct: String, isCorrect: Boolean) -> Unit
) {
    var showWorkedSolution by remember(section.id, section.title) { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("study_interactive_section_$index"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        EduPanel(
            modifier = Modifier.fillMaxWidth(),
            borderColor = if (solvedCorrectly) EduGreen.copy(alpha = 0.55f) else EduPurple.copy(alpha = 0.4f),
            accentColor = if (solvedCorrectly) EduGreen else EduPurple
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
                    Surface(
                        shape = CircleShape,
                        color = if (solvedCorrectly) EduGreen else EduPurple,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                color = EduWhite,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                    Text(
                        text = section.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = EduInk,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "${index + 1}/$totalSections",
                    style = MaterialTheme.typography.labelSmall,
                    color = EduMuted,
                    fontWeight = FontWeight.Bold
                )
            }

            if (section.conceptTag.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = EduLilac.copy(alpha = 0.65f)
                ) {
                    Text(
                        text = "المفهوم الأساسي: ${section.conceptTag}",
                        style = MaterialTheme.typography.labelMedium,
                        color = EduPurple,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            // Highlighted Focused Explanation
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = EduMint.copy(alpha = 0.25f),
                border = BorderStroke(1.dp, EduGreen.copy(alpha = 0.28f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(4.dp)) {
                    EduMarkdownReader(text = section.explanation, headerLabel = "الشرح المركّز")
                }
            }

            if (section.visualDescription.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EduLilac.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, EduPurple.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(4.dp)) {
                        EduMarkdownReader(
                            text = section.visualDescription,
                            headerLabel = if (section.visualType.isBlank()) "تصوّر بصري مساند" else "تصوّر بصري • ${section.visualType}"
                        )
                    }
                }
            }

            if (section.workedExample.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EduBg,
                    border = BorderStroke(1.dp, EduOrange.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .minimumInteractiveComponentSize()
                                .clickable { showWorkedSolution = !showWorkedSolution }
                                .testTag("study_worked_example_toggle_$index"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Visibility, contentDescription = null, tint = EduOrange, modifier = Modifier.size(17.dp))
                                Text(
                                    text = if (showWorkedSolution) "إخفاء خطوات المثال المحلول" else "مثال تطبيقي — جرّب التفكير ثم اضغط لعرض الحل",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EduInk,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Icon(
                                imageVector = if (showWorkedSolution) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (showWorkedSolution) "طي المثال" else "عرض المثال",
                                tint = EduOrange
                            )
                        }
                        AnimatedVisibility(visible = showWorkedSolution) {
                            EduMarkdownReader(text = section.workedExample, headerLabel = "خطوات الحل النموذجي")
                        }
                    }
                }
            }
        }

        if (section.checkpointQuestion.isNotBlank() && section.checkpointOptions.isNotEmpty()) {
            InteractiveLessonCheckpointCard(
                section = section,
                sectionIndex = index,
                onAnswered = onCheckpointAnswered
            )
        }
    }
}

@Composable
private fun InteractiveLessonWrapUpCard(
    keyPoints: List<String>,
    summary: String,
    linkedBookQuestions: List<QuestionItem>,
    onGoToQuiz: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("study_interactive_summary_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (keyPoints.isNotEmpty()) {
            EduPanel(
                modifier = Modifier.fillMaxWidth(),
                containerColor = EduMint.copy(alpha = 0.35f),
                borderColor = EduGreen.copy(alpha = 0.5f),
                accentColor = EduGreen
            ) {
                Text(
                    text = "خلاصة أهم معلومات الدرس",
                    style = MaterialTheme.typography.titleMedium,
                    color = EduGreenDark,
                    fontWeight = FontWeight.ExtraBold
                )
                keyPoints.forEachIndexed { idx, point ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = EduWhite,
                        border = BorderStroke(1.dp, EduGreen.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EduGreenDark, modifier = Modifier.size(16.dp))
                            Text(
                                text = "${idx + 1}. $point",
                                style = MaterialTheme.typography.bodyMedium,
                                color = EduInk,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
        if (summary.isNotBlank()) {
            EduMarkdownReader(text = summary, headerLabel = "ملخص الدرس الشامل")
        }
        if (linkedBookQuestions.isNotEmpty()) {
            EduPanel(modifier = Modifier.fillMaxWidth()) {
                Text("أسئلة الكتاب المرتبطة بهذا الدرس (${linkedBookQuestions.size})", style = MaterialTheme.typography.titleMedium, color = EduInk, fontWeight = FontWeight.Bold)
                Text("هذه الأسئلة معروضة من بنك الأسئلة مباشرة؛ نصوصها الأصلية لم تُنسخ إلى محتوى الدرس.", style = MaterialTheme.typography.bodySmall, color = EduMuted)
                linkedBookQuestions.forEachIndexed { index, question ->
                    Text("${index + 1}. ${question.prompt}", style = MaterialTheme.typography.bodyMedium, color = EduInk)
                    question.options.forEach { option -> Text("• $option", style = MaterialTheme.typography.bodySmall, color = EduMuted) }
                    if (!question.sourcePages.isNullOrBlank()) Text("صفحة الكتاب: ${question.sourcePages}", style = MaterialTheme.typography.labelSmall, color = EduGreenDark)
                }
                OutlinedButton(onClick = onGoToQuiz, modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()) {
                    Text("حل أسئلة الكتاب في اختبار الدرس")
                }
            }
        }
    }
}

@Composable
private fun InteractiveLessonCheckpointCard(
    section: InteractiveLessonSection,
    sectionIndex: Int = 0,
    onAnswered: (selected: String, correct: String, isCorrect: Boolean) -> Unit
) {
    var selected by remember(section.title, section.checkpointQuestion) { mutableStateOf("") }
    var checked by remember(section.title, section.checkpointQuestion) { mutableStateOf(false) }
    val isCorrectAnswer = checked && selected == section.checkpointAnswer
    EduPanel(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("study_checkpoint_card_$sectionIndex"),
        containerColor = if (isCorrectAnswer) EduMint.copy(alpha = 0.35f) else EduWhite,
        borderColor = when {
            isCorrectAnswer -> EduGreen
            checked -> EduOrange
            else -> EduPurple.copy(alpha = 0.45f)
        },
        accentColor = if (isCorrectAnswer) EduGreen else EduPurple
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = EduPurple, modifier = Modifier.size(17.dp))
            Text("تحدي فهم سريع", style = MaterialTheme.typography.titleSmall, color = EduPurple, fontWeight = FontWeight.ExtraBold)
        }
        Text(section.checkpointQuestion, style = MaterialTheme.typography.bodyMedium, color = EduInk, fontWeight = FontWeight.SemiBold)
        section.checkpointOptions.forEachIndexed { optIdx, option ->
            val pickedThis = selected == option
            val cardColor = when {
                checked && option == section.checkpointAnswer -> EduMint
                checked && pickedThis && option != section.checkpointAnswer -> EduOrange.copy(alpha = 0.16f)
                pickedThis -> EduLilac.copy(alpha = 0.65f)
                else -> EduBg
            }
            val cardBorder = when {
                checked && option == section.checkpointAnswer -> EduGreen
                checked && pickedThis && option != section.checkpointAnswer -> EduOrange
                pickedThis -> EduPurple
                else -> EduLine
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = cardColor,
                border = BorderStroke(if (pickedThis) 1.5.dp else 1.dp, cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = !checked) { selected = option }
                    .testTag("checkpoint_option_${sectionIndex}_$optIdx")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = pickedThis, onClick = { if (!checked) selected = option }, enabled = !checked)
                    Text(option, style = MaterialTheme.typography.bodySmall, color = EduInk, fontWeight = if (pickedThis) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
        Button(
            onClick = {
                checked = true
                onAnswered(selected, section.checkpointAnswer, selected == section.checkpointAnswer)
            },
            enabled = selected.isNotBlank() && !checked,
            colors = ButtonDefaults.buttonColors(containerColor = EduPurple, contentColor = EduWhite),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("checkpoint_submit_$sectionIndex")
        ) { Text("تحقق من الإجابة", fontWeight = FontWeight.Bold) }
        AnimatedVisibility(visible = checked) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isCorrectAnswer) EduMint else EduOrange.copy(alpha = 0.15f),
                border = BorderStroke(1.dp, if (isCorrectAnswer) EduGreen else EduOrange),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isCorrectAnswer) "إجابة دقيقة، أحسنت! تم تسجيل الفهم ✓" else "المعلومة الصحيحة: ${section.checkpointAnswer}",
                    color = if (isCorrectAnswer) EduGreenDark else EduInk,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LessonStructureOverviewCard(
    objectives: List<LearningObjectiveEntity>,
    concepts: List<LessonConceptOption>
) {
    if (objectives.isEmpty() && concepts.isEmpty()) return
    EduPanel(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("student_lesson_objectives_concepts_card"),
        borderColor = EduGreen.copy(alpha = 0.45f),
        containerColor = EduWhite
    ) {
        if (objectives.isNotEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.Flag, contentDescription = null, tint = EduGreenDark, modifier = Modifier.size(16.dp))
                Text(
                    text = "أهداف التعلم (${objectives.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = EduGreenDark,
                    fontWeight = FontWeight.Bold
                )
            }
            objectives.forEach { obj ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = EduMint.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "• ${obj.title}",
                                style = MaterialTheme.typography.bodySmall,
                                color = EduInk,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            if (obj.cognitiveLevel.isNotBlank()) {
                                com.example.ui.components.BloomLevelBadge(
                                    rawLevel = obj.cognitiveLevel
                                )
                            }
                        }
                        if (obj.performanceIndicator.isNotBlank()) {
                            Text(
                                text = "مؤشر الأداء: ${obj.performanceIndicator}",
                                style = MaterialTheme.typography.labelSmall,
                                color = EduMuted
                            )
                        }
                    }
                }
            }
        }
        if (concepts.isNotEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = EduPurple, modifier = Modifier.size(16.dp))
                Text(
                    text = "المفاهيم الأساسية (${concepts.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = EduPurple,
                    fontWeight = FontWeight.Bold
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                concepts.forEach { concept ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = EduLilac.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, EduPurple.copy(alpha = 0.28f))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = concept.title,
                                style = MaterialTheme.typography.labelMedium,
                                color = EduPurple,
                                fontWeight = FontWeight.Bold
                            )
                            if (concept.description.isNotBlank()) {
                                Text(
                                    text = concept.description,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EduInk,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

