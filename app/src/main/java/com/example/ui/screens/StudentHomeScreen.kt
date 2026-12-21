package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.repository.StudentQuestionFeedbackRecord
import com.example.domain.curriculum.CurriculumDisplayFormatter
import com.example.domain.progress.LearningProgressCalculator
import com.example.domain.quiz.LessonQuizSourcePolicy
import com.example.model.AssessmentAttemptRecord
import com.example.model.AssessmentRecord
import com.example.model.BadgeCategory
import com.example.model.DashboardSummary
import com.example.model.LearnerProfile
import com.example.model.LessonRef
import com.example.model.QuestionItem
import com.example.model.StudentAssessmentsTab
import com.example.ui.components.BookCoverImage
import com.example.ui.components.BookmarkedLessonsStrip
import com.example.ui.components.DashboardEmptyOnboarding
import com.example.ui.components.DashboardHeroCard
import com.example.ui.components.EduPanel
import com.example.ui.components.NextRecommendedStepCard
import com.example.ui.theme.EduBg
import com.example.ui.theme.EduGreen
import com.example.ui.theme.EduGreenDark
import com.example.ui.theme.EduInk
import com.example.ui.theme.EduLilac
import com.example.ui.theme.EduLine
import com.example.ui.theme.EduMint
import com.example.ui.theme.EduMuted
import com.example.ui.theme.EduOrange
import com.example.ui.theme.EduPurple
import com.example.ui.theme.EduSecurityBg
import com.example.ui.theme.EduSecurityText
import com.example.ui.theme.EduSpacing
import com.example.ui.theme.EduWhite

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentHomeScreen(
    summary: DashboardSummary,
    activeLearner: LearnerProfile = LearnerProfile.DEFAULT,
    availableGradesCount: Int = 0,
    gradeNamesByKey: Map<String, String> = emptyMap(),
    subjectNamesByKey: Map<String, String> = emptyMap(),
    componentsBySubject: Map<String, Map<String, String>> = emptyMap(),
    assessments: List<AssessmentRecord> = emptyList(),
    assessmentAttempts: List<AssessmentAttemptRecord> = emptyList(),
    workspaceQuestions: List<QuestionItem> = emptyList(),
    gradedFeedback: List<StudentQuestionFeedbackRecord> = emptyList(),
    bookmarkedLessons: List<LessonRef> = emptyList(),
    bookCoversByKey: Map<String, String?> = emptyMap(),
    workspaceRootPath: String? = null,
    isCloudAuthenticated: Boolean = false,
    onOpenStudentStudy: (LessonRef) -> Unit = {},
    onOpenContentForBook: (String?) -> Unit = {},
    onOpenPath: () -> Unit = {},
    onOpenAssessments: (StudentAssessmentsTab) -> Unit = {},
    onOpenGlobalSearch: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onSwitchToRoleEntry: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val localizedGradeLabel = remember(
        activeLearner.enrolledGradeKey,
        summary.unitPaths,
        summary.bookProgress,
        gradeNamesByKey,
        summary.workspaceTitle
    ) {
        val rawGrade = activeLearner.enrolledGradeKey?.takeIf { it.isNotBlank() }
            ?: summary.unitPaths.firstOrNull()?.nodes?.firstOrNull()?.lesson?.grade?.takeIf { it.isNotBlank() }
            ?: summary.bookProgress.firstOrNull()?.book?.gradeName?.takeIf { it.isNotBlank() }
        if (rawGrade.isNullOrBlank()) null else {
            CurriculumDisplayFormatter.gradeDisplayName(rawGrade, gradeNamesByKey, summary.workspaceTitle)
        }
    }

    val displaySummary = remember(summary) {
        val learnerPoints = summary.learnerPoints
        val levelStats = LearningProgressCalculator.resolveLevelStats(
            totalPoints = learnerPoints,
            pointsPerLevel = summary.pointsPerLevel
        )
        val learnerBadges = summary.badges.filter { it.category != BadgeCategory.CREATION }
        summary.copy(
            totalPoints = learnerPoints,
            level = levelStats.level,
            levelTitle = levelStats.levelTitle,
            pointsIntoLevel = levelStats.pointsIntoLevel,
            badges = learnerBadges,
            unlockedBadgesCount = learnerBadges.count { it.unlocked }
        )
    }

    val questionsById = remember(workspaceQuestions) { workspaceQuestions.associateBy { it.id } }
    val launchableAssessments = remember(assessments, questionsById) {
        if (questionsById.isEmpty()) emptyList() else {
            assessments.filter { asm ->
                LessonQuizSourcePolicy.validateAssessmentForLaunch(asm, questionsById).isValid
            }
        }
    }
    val passedAssessmentIds = remember(assessmentAttempts) {
        assessmentAttempts.filter { it.passed }.map { it.assessmentId }.toSet()
    }
    val pendingAssessmentsCount = remember(launchableAssessments, passedAssessmentIds) {
        launchableAssessments.count { it.id !in passedAssessmentIds }
    }
    val teacherFeedbackNotes = remember(gradedFeedback) {
        gradedFeedback.filter { it.feedback.isNotBlank() }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 1040.dp)
                .fillMaxSize()
                .testTag("student_home_scroll"),
            contentPadding = PaddingValues(
                start = EduSpacing.md,
                end = EduSpacing.md,
                top = EduSpacing.md,
                bottom = EduSpacing.xxl
            ),
            verticalArrangement = Arrangement.spacedBy(EduSpacing.md)
        ) {
            item(key = "student_home_hero") {
                DashboardHeroCard(
                    summary = displaySummary,
                    isLearner = true,
                    compact = true,
                    gradeLabel = localizedGradeLabel,
                    showSearchButton = false,
                    onOpenGlobalSearch = onOpenGlobalSearch
                )
            }

            if (!summary.hasWorkspace) {
                item(key = "student_home_empty") {
                    DashboardEmptyOnboarding(
                        isLearner = true,
                        activeLearner = activeLearner,
                        availableGradesCount = availableGradesCount,
                        gradeNamesByKey = gradeNamesByKey,
                        showAdminLibraryButton = false,
                        isCloudAuthenticated = isCloudAuthenticated,
                        onSignOut = onSignOut,
                        onBindDirectFolder = {},
                        onOpenLibrary = {},
                        onSwitchToRoleEntry = onSwitchToRoleEntry
                    )
                }
            } else {
                summary.nextRecommendedLesson?.let { nextLesson ->
                    item(key = "student_home_next_step") {
                        val nextNode = remember(summary.unitPaths, nextLesson) {
                            summary.unitPaths.asSequence().flatMap { it.nodes.asSequence() }.firstOrNull {
                                it.lesson.bookKey == nextLesson.bookKey &&
                                    it.lesson.unitKey == nextLesson.unitKey &&
                                    it.lesson.lessonKey == nextLesson.lessonKey
                            }
                        }
                        val adaptiveCue = when {
                            nextNode == null -> null
                            nextNode.quizAttemptedCount > 0 && !nextNode.isCompleted -> "يحتاج إعادة اجتياز"
                            nextNode.hasGeneratedMaterials -> "جاهز للمذاكرة"
                            else -> null
                        }
                        NextRecommendedStepCard(
                            lesson = nextLesson,
                            coverPath = bookCoversByKey[nextLesson.bookKey],
                            workspaceRootPath = workspaceRootPath,
                            showStudioAction = false,
                            compact = true,
                            adaptiveCue = adaptiveCue,
                            onOpenStudentStudy = { onOpenStudentStudy(nextLesson) },
                            onPreviewPdf = null,
                            onOpenInStudio = {}
                        )
                    }
                }

                if (launchableAssessments.isNotEmpty() || summary.weakConcepts.isNotEmpty() || teacherFeedbackNotes.isNotEmpty()) {
                    item(key = "student_home_cross_links") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (launchableAssessments.isNotEmpty()) {
                                EduPanel(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("student_home_assessments_link_card"),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    containerColor = EduLilac.copy(alpha = 0.65f),
                                    borderColor = EduPurple.copy(alpha = 0.35f),
                                    accentColor = EduPurple
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = EduPurple.copy(alpha = 0.14f),
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Quiz,
                                                    contentDescription = null,
                                                    tint = EduPurple,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (pendingAssessmentsCount > 0) {
                                                    "لديك $pendingAssessmentsCount تقييم بانتظار الإنجاز"
                                                } else {
                                                    "جميع التقييمات المعتمدة (${launchableAssessments.size}) مجتازة"
                                                },
                                                style = MaterialTheme.typography.titleSmall,
                                                color = EduInk,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "انتقل لمركز التقييمات والنتائج لبدء الاختبارات الموقوتة أو مراجعة درجاتك",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = EduMuted,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Button(
                                            onClick = { onOpenAssessments(StudentAssessmentsTab.ASSESSMENTS) },
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = EduPurple,
                                                contentColor = EduWhite
                                            ),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("student_home_open_assessments_button")
                                        ) {
                                            Text("فتح", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }

                            if (summary.weakConcepts.isNotEmpty()) {
                                EduPanel(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("student_home_reinforcement_link_card"),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    containerColor = EduSecurityBg,
                                    borderColor = EduOrange.copy(alpha = 0.55f),
                                    accentColor = EduOrange
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = EduOrange.copy(alpha = 0.2f),
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Psychology,
                                                    contentDescription = null,
                                                    tint = EduSecurityText,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${summary.weakConcepts.size} مفاهيم تحتاج تقوية سريعة",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = EduInk,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = summary.weakConcepts.take(2).joinToString(" • ") { it.conceptTag },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = EduSecurityText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { onOpenAssessments(StudentAssessmentsTab.CONCEPTS) },
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, EduSecurityText.copy(alpha = 0.7f)),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("student_home_open_reinforcement_button")
                                        ) {
                                            Text("التقوية", style = MaterialTheme.typography.labelMedium, color = EduSecurityText, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }

                            if (teacherFeedbackNotes.isNotEmpty()) {
                                EduPanel(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("student_home_feedback_link_card"),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    containerColor = EduMint.copy(alpha = 0.45f),
                                    borderColor = EduGreen.copy(alpha = 0.45f),
                                    accentColor = EduGreen
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = EduGreen.copy(alpha = 0.16f),
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Rounded.RateReview,
                                                    contentDescription = null,
                                                    tint = EduGreenDark,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "لديك ${teacherFeedbackNotes.size} ملاحظة تصحيح من المعلم",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = EduInk,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = teacherFeedbackNotes.first().feedback,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = EduGreenDark,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { onOpenAssessments(StudentAssessmentsTab.RESULTS) },
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, EduGreenDark),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("student_home_open_feedback_button")
                                        ) {
                                            Text("عرض", style = MaterialTheme.typography.labelMedium, color = EduGreenDark, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "student_home_quick_navigation") {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenPath,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, EduGreen),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("student_home_open_path_button")
                        ) {
                            Icon(Icons.Rounded.Route, contentDescription = null, tint = EduGreenDark, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "مسار التعلّم (${summary.completedLessons}/${summary.totalLessons})",
                                color = EduGreenDark,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        OutlinedButton(
                            onClick = { onOpenAssessments(StudentAssessmentsTab.RESULTS) },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, EduLine),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("student_home_open_results_button")
                        ) {
                            Icon(Icons.Rounded.AutoGraph, contentDescription = null, tint = EduInk, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "النتائج والتقرير",
                                color = EduInk,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (summary.bookProgress.isNotEmpty()) {
                    item(key = "student_home_quick_books") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                        imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                        contentDescription = null,
                                        tint = EduGreenDark,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "كتبي الدراسية (${summary.bookProgress.size})",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = EduInk,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                TextButton(
                                    onClick = { onOpenContentForBook(null) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("student_home_view_all_content_button")
                                ) {
                                    Text(
                                        text = "تصفح المحتوى",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EduGreenDark,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        tint = EduGreenDark,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }

                            LazyRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("student_home_quick_books_row"),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(vertical = 2.dp)
                            ) {
                                items(
                                    items = summary.bookProgress,
                                    key = { "home_book_${it.book.bookKey}" }
                                ) { bp ->
                                    val book = bp.book
                                    val coverPath = bookCoversByKey[book.bookKey] ?: book.coverPath
                                    val hierarchy = CurriculumDisplayFormatter.bookHierarchySubtitle(
                                        book = book,
                                        subjectNamesByKey = subjectNamesByKey,
                                        componentsBySubject = componentsBySubject
                                    )
                                    val shape = RoundedCornerShape(14.dp)
                                    Surface(
                                        shape = shape,
                                        color = EduWhite,
                                        border = BorderStroke(1.dp, EduLine),
                                        modifier = Modifier
                                            .width(214.dp)
                                            .clip(shape)
                                            .minimumInteractiveComponentSize()
                                            .clickable { onOpenContentForBook(book.bookKey) }
                                            .testTag("home_quick_book_card_${book.bookKey}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            BookCoverImage(
                                                coverPath = coverPath,
                                                bookTitle = book.title,
                                                subjectKey = book.subjectKey,
                                                workspaceRootPath = workspaceRootPath,
                                                cornerRadius = 10.dp,
                                                targetWidthPx = 220,
                                                modifier = Modifier.size(width = 36.dp, height = 46.dp)
                                            )
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = book.title,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = EduInk,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (hierarchy.isNotBlank()) {
                                                    Text(
                                                        text = hierarchy,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = EduPurple,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Text(
                                                    text = "${bp.completedLessons}/${bp.totalLessons} • ${bp.completionPercent}%",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = EduMuted,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    item(key = "student_home_no_books_notice") {
                        EduPanel(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("learner_no_books_notice"),
                            containerColor = EduBg,
                            borderColor = EduLine
                        ) {
                            Text(
                                text = "لا توجد كتب دراسية مضافة لهذا الصف بعد.",
                                style = MaterialTheme.typography.titleSmall,
                                color = EduInk
                            )
                            Text(
                                text = "ستظهر كتبك ومسار الدروس هنا تلقائياً فور إضافتها ونشرها من حساب المعلم أو مدير النظام.",
                                style = MaterialTheme.typography.bodySmall,
                                color = EduMuted
                            )
                        }
                    }
                }

                if (bookmarkedLessons.isNotEmpty()) {
                    item(key = "student_home_bookmarked_lessons") {
                        BookmarkedLessonsStrip(
                            lessons = bookmarkedLessons,
                            onOpenStudentStudy = onOpenStudentStudy,
                            onPreviewLessonPdf = {},
                            showSourcePageAction = false
                        )
                    }
                }
            }
        }
    }
}
