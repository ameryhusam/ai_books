package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.example.model.QuestionSourceType
import com.example.model.LessonQuizCompletionResult
import com.example.model.LessonRef
import com.example.model.QuestionItem
import com.example.model.QuestionMasteryStats
import com.example.model.TaskType
import com.example.ui.theme.EduBg
import com.example.ui.theme.EduGreen
import com.example.ui.theme.EduGreenDark
import com.example.ui.theme.EduInk
import com.example.ui.theme.EduLine
import com.example.ui.theme.EduMint
import com.example.ui.theme.EduMuted
import com.example.ui.theme.EduOrange
import com.example.ui.theme.EduPurple
import com.example.ui.theme.EduRed
import com.example.ui.theme.EduWhite
import com.example.ui.theme.EduYellow

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentStudyDialog(
    lesson: LessonRef,
    bookRelativePath: String? = null,
    bookSchemaVersion: String? = null,
    drafts: List<DraftRecord>,
    packages: List<InteractivePackageRecord>,
    lessonQuestions: List<QuestionItem>,
    allLessonQuestionIds: Set<String> = emptySet(),
    questionStats: Map<String, QuestionMasteryStats> = emptyMap(),
    isCompleted: Boolean,
    hasNextLesson: Boolean = false,
    lastQuizResult: LessonQuizCompletionResult? = null,
    gradedFeedback: List<StudentQuestionFeedbackRecord> = emptyList(),
    userQuestionResponses: List<QuestionResponseEntity> = emptyList(),
    lessonQuizPassPercent: Int = EduMiniRepository.LESSON_QUIZ_PASS_PERCENT,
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
    val studyDrafts = remember(drafts) {
        drafts.filter {
            it.status == DraftStatus.APPROVED.id &&
                it.task in setOf(
                    TaskType.EXPLANATION,
                    TaskType.SUMMARY,
                    TaskType.OBJECTIVES,
                    TaskType.VOCABULARY,
                    TaskType.WORKED_EXAMPLES,
                    TaskType.LESSON_REVIEW,
                    TaskType.DIFFICULTY_ADAPTER
                )
        }.sortedByDescending { it.version }
    }
    val approvedDrafts = studyDrafts
    val approvedInteractiveLessonDraft = remember(drafts) {
        drafts.filter { it.status == DraftStatus.APPROVED.id && it.task == TaskType.INTERACTIVE_LESSON }
            .maxByOrNull { it.version }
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
    var activeTab by remember(lesson.lessonKey, lesson.bookKey, lesson.unitKey, lessonImagePaths, hasInteractive) {
        mutableIntStateOf(initialStudentStudyTab(hasPdf = lessonImagePaths.isNotEmpty()))
    }
    var showPagesAlongsideInteractive by remember(lesson.lessonKey, lesson.bookKey, lesson.unitKey, lessonImagePaths) {
        mutableStateOf(lessonImagePaths.isNotEmpty())
    }
    var interactiveCompletedXp by remember(lesson.lessonKey) { mutableStateOf<Int?>(null) }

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
                Surface(color = EduGreen, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = lesson.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = EduWhite
                            )
                            Text(
                                text = "${lesson.bookTitle} • ${lesson.unitTitle}" +
                                    (if (isCompleted) " • مكتمل ✓" else ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = EduWhite.copy(alpha = 0.92f)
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

                // Compact horizontal 4-step study bar: القراءة <-> التفاعلي <-> الشرح <-> الاختبار
                val studySteps = buildList {
                    if (lessonImagePaths.isNotEmpty()) {
                        add(0 to Triple("صفحات الكتاب", Icons.Outlined.Image, null))
                    }
                    add(1 to Triple("الدرس التفاعلي", Icons.Rounded.Code, if (hasInteractive) "متاح" else null))
                    add(2 to Triple("الشرح والملخص", Icons.Rounded.MenuBook, approvedDrafts.size.takeIf { it > 0 }?.toString()))
                    add(3 to Triple("الاختبار", Icons.Rounded.Quiz, lessonQuizQuestions.size.takeIf { it > 0 }?.toString()))
                }
                Surface(
                    color = EduWhite,
                    border = BorderStroke(1.dp, EduLine),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(studySteps) { _, (tabIndex, step) ->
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
                                        Icon(Icons.Rounded.Code, contentDescription = null, tint = EduPurple, modifier = Modifier.size(16.dp))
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
                                        Text("إنهاء القراءة ← الاختبار", fontWeight = FontWeight.Bold)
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
                                            Text("اختبار الدرس", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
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
                                Column(modifier = bodyMod) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                            .verticalScroll(rememberScrollState())
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        if (interactiveLesson != null) {
                                            EduPanel(modifier = Modifier.fillMaxWidth()) {
                                                Text(interactiveLesson.title, style = MaterialTheme.typography.titleLarge, color = EduInk, fontWeight = FontWeight.Bold)
                                                if (interactiveLesson.objective.isNotBlank()) Text("هدف الدرس: ${interactiveLesson.objective}", style = MaterialTheme.typography.bodyMedium, color = EduGreenDark)
                                                if (interactiveLesson.introduction.isNotBlank()) EduMarkdownReader(text = interactiveLesson.introduction, headerLabel = "تمهيد الدرس")
                                            }
                                            interactiveLesson.sections.forEachIndexed { index, section ->
                                                EduPanel(modifier = Modifier.fillMaxWidth()) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                    ) {
                                                        Surface(
                                                            color = EduMint,
                                                            shape = RoundedCornerShape(12.dp),
                                                            modifier = Modifier.size(42.dp)
                                                        ) {
                                                            androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                                                Text(
                                                                    (index + 1).toString(),
                                                                    color = EduGreenDark,
                                                                    style = MaterialTheme.typography.titleMedium,
                                                                    fontWeight = FontWeight.ExtraBold
                                                                )
                                                            }
                                                        }
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                "المحور ${index + 1} من ${interactiveLesson.sections.size}",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = EduMuted
                                                            )
                                                            Text(
                                                                "${index + 1}. ${section.title}",
                                                                style = MaterialTheme.typography.titleMedium,
                                                                color = EduInk,
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                            if (section.conceptTag.isNotBlank()) {
                                                                Text(
                                                                    section.conceptTag,
                                                                    style = MaterialTheme.typography.labelMedium,
                                                                    color = EduPurple
                                                                )
                                                            }
                                                        }
                                                    }
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    EduMarkdownReader(
                                                        text = section.explanation,
                                                        headerLabel = "افهم الفكرة"
                                                    )
                                                    if (section.visualDescription.isNotBlank()) {
                                                        Surface(
                                                            color = EduBg,
                                                            shape = RoundedCornerShape(14.dp),
                                                            modifier = Modifier.fillMaxWidth()
                                                        ) {
                                                            Column(
                                                                modifier = Modifier.padding(12.dp),
                                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                                            ) {
                                                                Row(
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                                ) {
                                                                    Icon(
                                                                        Icons.Outlined.Image,
                                                                        contentDescription = null,
                                                                        tint = EduGreenDark,
                                                                        modifier = Modifier.size(18.dp)
                                                                    )
                                                                    Text(
                                                                        text = when (section.visualType) {
                                                                            "diagram" -> "العلاقة بين العناصر"
                                                                            "table" -> "عرض منظم للمعلومات"
                                                                            "process" -> "خطوات متتابعة"
                                                                            "comparison" -> "قارن بين المفاهيم"
                                                                            "timeline" -> "الترتيب الزمني"
                                                                            "formula" -> "القاعدة أو القانون"
                                                                            else -> "توضيح إضافي"
                                                                        },
                                                                        style = MaterialTheme.typography.labelLarge,
                                                                        color = EduGreenDark,
                                                                        fontWeight = FontWeight.Bold
                                                                    )
                                                                }
                                                                EduMarkdownReader(text = section.visualDescription)
                                                            }
                                                        }
                                                    }
                                                    if (section.workedExample.isNotBlank()) {
                                                        Surface(
                                                            color = EduYellow.copy(alpha = 0.12f),
                                                            shape = RoundedCornerShape(14.dp),
                                                            border = BorderStroke(1.dp, EduYellow.copy(alpha = 0.35f)),
                                                            modifier = Modifier.fillMaxWidth()
                                                        ) {
                                                            Column(
                                                                modifier = Modifier.padding(12.dp),
                                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                                            ) {
                                                                Text(
                                                                    "تطبيق عملي",
                                                                    style = MaterialTheme.typography.labelLarge,
                                                                    color = EduGreenDark,
                                                                    fontWeight = FontWeight.Bold
                                                                )
                                                                EduMarkdownReader(text = section.workedExample)
                                                            }
                                                        }
                                                    }
                                                }
                                                if (section.checkpointQuestion.isNotBlank() && section.checkpointOptions.isNotEmpty()) {
                                                    InteractiveLessonCheckpointCard(
                                                        section = section,
                                                        onAnswered = { selected, correct, isCorrect ->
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
                                            if (interactiveLesson.keyPoints.isNotEmpty()) {
                                                EduPanel(modifier = Modifier.fillMaxWidth()) {
                                                    Text("أهم نقاط المذاكرة", style = MaterialTheme.typography.titleMedium, color = EduGreenDark, fontWeight = FontWeight.Bold)
                                                    interactiveLesson.keyPoints.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, color = EduInk) }
                                                }
                                            }
                                            if (interactiveLesson.summary.isNotBlank()) EduMarkdownReader(text = interactiveLesson.summary, headerLabel = "ملخص الدرس")
                                            if (linkedBookQuestions.isNotEmpty()) {
                                                EduPanel(modifier = Modifier.fillMaxWidth()) {
                                                    Text("أسئلة الكتاب المرتبطة بهذا الدرس", style = MaterialTheme.typography.titleMedium, color = EduInk, fontWeight = FontWeight.Bold)
                                                    Text("هذه الأسئلة معروضة من بنك الأسئلة مباشرة؛ نصوصها الأصلية لم تُنسخ إلى محتوى الدرس.", style = MaterialTheme.typography.bodySmall, color = EduMuted)
                                                    linkedBookQuestions.forEachIndexed { index, question ->
                                                        Text("${index + 1}. ${question.prompt}", style = MaterialTheme.typography.bodyMedium, color = EduInk)
                                                        question.options.forEach { option -> Text("• $option", style = MaterialTheme.typography.bodySmall, color = EduMuted) }
                                                        if (!question.sourcePages.isNullOrBlank()) Text("صفحة الكتاب: ${question.sourcePages}", style = MaterialTheme.typography.labelSmall, color = EduGreenDark)
                                                    }
                                                    OutlinedButton(onClick = { activeTab = 3 }, modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()) {
                                                        Text("حل أسئلة الكتاب في اختبار الدرس")
                                                    }
                                                }
                                            }
                                        } else {
                                            EduPanel(modifier = Modifier.fillMaxWidth()) {
                                                Text("لم يتم اعتماد درس تفاعلي كامل لهذا الدرس بعد. ملف المصدر النصي لا يظهر للطالب؛ يرجى مراجعة المعلم لتجهيز الدرس.", style = MaterialTheme.typography.bodyMedium, color = EduMuted)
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
                            if (approvedDrafts.isEmpty()) {
                                EduPanel(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = EduMuted)
                                        Text(
                                            text = "لا توجد مسودات أو شروحات منشورة لهذا الدرس بعد.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = EduMuted
                                        )
                                    }
                                }
                            } else {
                                approvedDrafts.forEach { d ->
                                    val statusBadge = if (d.status == DraftStatus.APPROVED.id) "معتمد ✓" else "مسودة"
                                    EduMarkdownReader(
                                        text = d.content,
                                        headerLabel = "${d.task.labelAr} • v${d.version} • $statusBadge"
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
            val approvedCorrect = if (attemptIsFullyFinalized) {
                approvedAttempt?.count { it.awardedPoints >= it.maxPoints }
            } else null
            val approvedPercent = if (attemptIsFullyFinalized) {
                approvedAttempt?.let { group ->
                    val maximum = group.sumOf { it.maxPoints }
                    if (maximum > 0.0) QuestionGradingEngine.scorePercent(group.sumOf { it.awardedPoints }, maximum) else 0
                }
            } else null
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
                attemptIsFullyFinalized -> approvedAttempt?.size ?: graded.totalQuestions
                activePersistedGroup != null -> activePersistedGroup.size
                else -> graded.totalQuestions
            }
            val finalizedAfterTeacherReview = attemptIsFullyFinalized &&
                approvedAttempt?.any { it.gradingMode != ResponseGradingMode.AUTOMATIC } == true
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
                    Text(
                        "هناك $pendingReviewCount إجابة بانتظار تصحيح المعلم. لن يعتمد النجاح أو إتقان المفهوم قبل التصحيح.",
                        style = MaterialTheme.typography.bodySmall,
                        color = EduOrange
                    )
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
                        val gradedItem = approvedAttempt?.firstOrNull { it.questionId == q.id }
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
private fun InteractiveLessonCheckpointCard(
    section: InteractiveLessonSection,
    onAnswered: (selected: String, correct: String, isCorrect: Boolean) -> Unit
) {
    var selected by remember(section.title, section.checkpointQuestion) { mutableStateOf("") }
    var checked by remember(section.title, section.checkpointQuestion) { mutableStateOf(false) }
    EduPanel(modifier = Modifier.fillMaxWidth()) {
        Text("تحقق من فهمك", style = MaterialTheme.typography.titleSmall, color = EduPurple, fontWeight = FontWeight.Bold)
        Text(section.checkpointQuestion, style = MaterialTheme.typography.bodyMedium, color = EduInk)
        section.checkpointOptions.forEach { option ->
            Row(modifier = Modifier.fillMaxWidth().clickable(enabled = !checked) { selected = option }, verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = selected == option, onClick = { if (!checked) selected = option }, enabled = !checked)
                Text(option, style = MaterialTheme.typography.bodySmall, color = EduInk)
            }
        }
        Button(
            onClick = {
                checked = true
                onAnswered(selected, section.checkpointAnswer, selected == section.checkpointAnswer)
            },
            enabled = selected.isNotBlank() && !checked,
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()
        ) { Text("تحقق من الإجابة") }
        if (checked) {
            Text(
                if (selected == section.checkpointAnswer) "إجابة صحيحة، أحسنت!" else "الإجابة الصحيحة: ${section.checkpointAnswer}",
                color = if (selected == section.checkpointAnswer) EduGreenDark else EduOrange,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
