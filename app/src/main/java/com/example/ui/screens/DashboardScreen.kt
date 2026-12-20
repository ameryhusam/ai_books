package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.LearningObjectiveEntity
import com.example.data.repository.EduMiniRepository
import com.example.data.repository.LessonSequenceGate
import com.example.domain.curriculum.CurriculumDisplayFormatter
import com.example.domain.curriculum.SubjectCatalogNormalizer
import com.example.model.AchievementBadge
import com.example.model.AssessmentAttemptRecord
import com.example.model.AssessmentRecord
import com.example.model.BadgeCategory
import com.example.model.BookContentProgressSummary
import com.example.model.ConceptMasterySummary
import com.example.model.DashboardLessonFilter
import com.example.model.DashboardSummary
import com.example.model.LearnerProfile
import com.example.model.LearningNodeStatus
import com.example.model.LearningProgressReport
import com.example.model.LessonRef
import com.example.model.QuestionItem
import com.example.model.QuestionMasteryStats
import com.example.model.StudentDashboardState
import com.example.model.TaskType
import com.example.model.UnitCompletionStatus
import com.example.model.UserRole
import com.example.ui.components.AssessmentLaunchGuardAndRunner
import com.example.ui.components.BadgeDetailDialog
import com.example.ui.components.BadgesAndMilestonesSection
import com.example.ui.components.BookContentProgressCard
import com.example.ui.components.BookmarkedLessonsStrip
import com.example.ui.components.DashboardEmptyOnboarding
import com.example.ui.components.DashboardHeroCard
import com.example.ui.components.EduDropdownOption
import com.example.ui.components.EduOrderedFilterDropdown
import com.example.ui.components.EduPanel
import com.example.ui.components.LearningPathNodeRow
import com.example.ui.components.LocalPdfTextbookPickerCard
import com.example.ui.components.NextRecommendedStepCard
import com.example.ui.components.StudentBooksShowcaseSection
import com.example.ui.components.StudentPathBookGroupHeader
import com.example.ui.components.StudentPerformanceChartCard
import com.example.ui.components.StudentPublishedAssessmentsCard
import com.example.ui.components.StudyStreakCard
import com.example.ui.components.UnitCompletedCelebrationBanner
import com.example.ui.components.UnitPathHeaderCard
import com.example.ui.components.UnitStatusSummaryStrip
import com.example.ui.theme.EduBg
import com.example.ui.theme.EduBlue
import com.example.ui.theme.EduBreakpoints
import com.example.ui.theme.EduGreen
import com.example.ui.theme.EduGreenDark
import com.example.ui.theme.EduInk
import com.example.ui.theme.EduLine
import com.example.ui.theme.EduMuted
import com.example.ui.theme.EduOrange
import com.example.ui.theme.EduPurple
import com.example.ui.theme.EduRed
import com.example.ui.theme.EduSpacing
import com.example.ui.theme.EduWhite

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    summary: DashboardSummary,
    userRole: UserRole = UserRole.LEARNER,
    dashboardState: StudentDashboardState = StudentDashboardState(),
    bookContentProgress: List<BookContentProgressSummary> = emptyList(),
    conceptMasterySummaries: List<ConceptMasterySummary> = emptyList(),
    learningProgressReport: LearningProgressReport = LearningProgressReport(),
    onExportLearningReport: () -> Unit = {},
    activeLearner: LearnerProfile = LearnerProfile.DEFAULT,
    availableLearners: List<LearnerProfile> = listOf(LearnerProfile.DEFAULT),
    availableGrades: List<String> = emptyList(),
    gradeNamesByKey: Map<String, String> = emptyMap(),
    subjectNamesByKey: Map<String, String> = emptyMap(),
    componentsBySubject: Map<String, Map<String, String>> = emptyMap(),
    learningObjectives: List<LearningObjectiveEntity> = emptyList(),
    assessments: List<AssessmentRecord> = emptyList(),
    assessmentAttempts: List<AssessmentAttemptRecord> = emptyList(),
    workspaceQuestions: List<QuestionItem> = emptyList(),
    questionStats: Map<String, QuestionMasteryStats> = emptyMap(),
    onRecordAssessmentAttempt: (
        assessment: AssessmentRecord,
        examQuestions: List<QuestionItem>,
        answers: Map<String, String>,
        correctCount: Int,
        totalCount: Int,
        scorePercent: Int,
        elapsedSeconds: Int,
        earnedXp: Int,
        proctored: Boolean,
        focusLossCount: Int,
        proctoringStatus: String,
        proctoringNotes: String
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _ -> },
    selectedBookFilterKey: String = "",
    bookmarkedLessons: List<LessonRef> = emptyList(),
    bookCoversByKey: Map<String, String?> = emptyMap(),
    workspaceRootPath: String? = null,
    onSelectLearner: (String) -> Unit = {},
    onAddLearner: (String, String?) -> Unit = { _, _ -> },
    onSelectBookFilter: (String) -> Unit = {},
    onSelectLessonFilter: (DashboardLessonFilter) -> Unit = {},
    onToggleUnitExpanded: (String) -> Unit = {},
    onToggleAllUnitsExpanded: (List<String>) -> Unit = {},
    onDismissCompletedUnitBanner: () -> Unit = {},
    onOpenLessonInStudio: (LessonRef) -> Unit = {},
    onOpenStudentStudy: (LessonRef) -> Unit = {},
    onPreviewLessonPages: (LessonRef) -> Unit = {},
    onLaunchConceptReinforcement: (String?) -> Unit = {},
    onGenerateConceptRemediation: (String?, TaskType) -> Unit = { _, _ -> },
    onOpenGlobalSearch: () -> Unit = {},
    onBindDirectFolder: () -> Unit = {},
    onPickLocalTextbookPdf: () -> Unit = {},
    hasActiveAiProvider: Boolean = false,
    isBusy: Boolean = false,
    onPickZip: () -> Unit = {},
    onOpenLibrary: () -> Unit = {},
    isCloudAuthenticated: Boolean = false,
    onSignOut: () -> Unit = {},
    onSwitchToRoleEntry: () -> Unit = {},
    lessonQuizPassPercent: Int = EduMiniRepository.LESSON_QUIZ_PASS_PERCENT,
    modifier: Modifier = Modifier
) {
    if (userRole == UserRole.LEARNER) {
        StudentHomeScreen(
            summary = summary,
            activeLearner = activeLearner,
            availableGradesCount = availableGrades.size,
            gradeNamesByKey = gradeNamesByKey,
            subjectNamesByKey = subjectNamesByKey,
            componentsBySubject = componentsBySubject,
            assessments = assessments,
            assessmentAttempts = assessmentAttempts,
            workspaceQuestions = workspaceQuestions,
            bookmarkedLessons = bookmarkedLessons,
            bookCoversByKey = bookCoversByKey,
            workspaceRootPath = workspaceRootPath,
            isCloudAuthenticated = isCloudAuthenticated,
            onOpenStudentStudy = onOpenStudentStudy,
            onOpenGlobalSearch = onOpenGlobalSearch,
            onSignOut = onSignOut,
            onSwitchToRoleEntry = onSwitchToRoleEntry,
            modifier = modifier
        )
        return
    }
    var selectedBadge by remember { mutableStateOf<AchievementBadge?>(null) }
    var selectedCategory by remember { mutableStateOf<BadgeCategory?>(null) }
    var selectedSubjectKey by remember { mutableStateOf("") }
    var activeTimedAssessment by remember { mutableStateOf<AssessmentRecord?>(null) }
    val haptic = LocalHapticFeedback.current
    val isLearner = false
    val localizedGradeLabel = remember(activeLearner.enrolledGradeKey, summary.unitPaths, summary.bookProgress, gradeNamesByKey, summary.workspaceTitle) {
        val rawGrade = activeLearner.enrolledGradeKey?.takeIf { it.isNotBlank() }
            ?: summary.unitPaths.firstOrNull()?.nodes?.firstOrNull()?.lesson?.grade?.takeIf { it.isNotBlank() }
            ?: summary.bookProgress.firstOrNull()?.book?.gradeName?.takeIf { it.isNotBlank() }
        if (rawGrade.isNullOrBlank()) null else {
            CurriculumDisplayFormatter.gradeDisplayName(rawGrade, gradeNamesByKey, summary.workspaceTitle)
        }
    }
    val approvedObjectivesByLesson = remember(learningObjectives) {
        learningObjectives
            .filter { it.reviewStatus == "APPROVED" }
            .groupBy { Triple(it.bookKey, it.unitKey, it.lessonKey) }
            .mapValues { it.value.size }
    }
    val bookProgressByKey = remember(summary.bookProgress) {
        summary.bookProgress.associateBy { it.book.bookKey }
    }
    val questionsById = remember(workspaceQuestions) {
        workspaceQuestions.associateBy { it.id }
    }
    val displaySummary = remember(summary, isLearner) {
        if (!isLearner) {
            summary
        } else {
            val learnerPoints = summary.learnerPoints
            val levelStats = com.example.domain.progress.LearningProgressCalculator.resolveLevelStats(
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
    }
    val subjectBookKeys = remember(summary.bookProgress, selectedSubjectKey, subjectNamesByKey) {
        if (selectedSubjectKey.isBlank()) {
            emptySet()
        } else {
            summary.bookProgress
                .filter { SubjectCatalogNormalizer.matchesSubject(it.book, selectedSubjectKey, subjectNamesByKey) }
                .map { it.book.bookKey }
                .toSet()
        }
    }
    val activeBookKey = dashboardState.selectedBookKey.ifBlank { selectedBookFilterKey }
        .takeIf { it.isNotBlank() && (selectedSubjectKey.isBlank() || it in subjectBookKeys) }
        .orEmpty()

    val bookFilteredUnits = remember(summary.unitPaths, activeBookKey, selectedSubjectKey, subjectBookKeys) {
        when {
            activeBookKey.isNotBlank() -> summary.unitPaths.filter { unitPath ->
                unitPath.bookKey == activeBookKey || unitPath.nodes.any { it.lesson.bookKey == activeBookKey }
            }
            selectedSubjectKey.isNotBlank() -> summary.unitPaths.filter { unitPath ->
                unitPath.bookKey in subjectBookKeys || unitPath.nodes.any { it.lesson.bookKey in subjectBookKeys }
            }
            else -> summary.unitPaths
        }
    }
    val allBookNodes = remember(bookFilteredUnits) {
        bookFilteredUnits.flatMap { it.nodes }
    }
    val orderedLessonsByBook = remember(allBookNodes) {
        allBookNodes.groupBy { it.lesson.bookKey }
            .mapValues { (_, nodes) -> nodes.map { it.lesson } }
    }
    val completedLessonKeys = remember(allBookNodes) {
        allBookNodes.filter { it.isCompleted }
            .map { LessonSequenceGate.key(it.lesson) }
            .toSet()
    }
    val filterCounts = remember(allBookNodes, isLearner) {
        mapOf(
            DashboardLessonFilter.ALL to allBookNodes.size,
            DashboardLessonFilter.PENDING to allBookNodes.count { !it.isCompleted },
            DashboardLessonFilter.IN_PROGRESS to allBookNodes.count {
                !it.isCompleted && if (isLearner) {
                    it.quizAttemptedCount > 0
                } else {
                    it.status == LearningNodeStatus.IN_PROGRESS || it.quizAttemptedCount > 0
                }
            },
            DashboardLessonFilter.READY_FOR_QUIZ to allBookNodes.count { !it.isCompleted && it.questionsCount > 0 },
            DashboardLessonFilter.COMPLETED to allBookNodes.count { it.isCompleted }
        )
    }
    val visibleUnitPaths = remember(bookFilteredUnits, dashboardState.lessonFilter, isLearner) {
        if (dashboardState.lessonFilter == DashboardLessonFilter.ALL) {
            bookFilteredUnits
        } else {
            bookFilteredUnits.mapNotNull { unit ->
                val filteredNodes = unit.nodes.filter { node ->
                    when (dashboardState.lessonFilter) {
                        DashboardLessonFilter.ALL -> true
                        DashboardLessonFilter.PENDING -> !node.isCompleted
                        DashboardLessonFilter.IN_PROGRESS ->
                            !node.isCompleted && if (isLearner) {
                                node.quizAttemptedCount > 0
                            } else {
                                node.status == LearningNodeStatus.IN_PROGRESS || node.quizAttemptedCount > 0
                            }
                        DashboardLessonFilter.READY_FOR_QUIZ -> !node.isCompleted && node.questionsCount > 0
                        DashboardLessonFilter.COMPLETED -> node.isCompleted
                    }
                }
                if (filteredNodes.isEmpty()) null else unit.copy(nodes = filteredNodes)
            }
        }
    }
    val completedUnitsCount = remember(bookFilteredUnits) {
        bookFilteredUnits.count { it.status == UnitCompletionStatus.COMPLETED }
    }
    val inProgressUnitsCount = remember(bookFilteredUnits) {
        bookFilteredUnits.count { it.status == UnitCompletionStatus.IN_PROGRESS }
    }
    val notStartedUnitsCount = remember(bookFilteredUnits) {
        bookFilteredUnits.count { it.status == UnitCompletionStatus.NOT_STARTED }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 1040.dp)
                .fillMaxSize()
                .testTag("dashboard_screen_scroll"),
            contentPadding = PaddingValues(
                start = EduSpacing.md,
                end = EduSpacing.md,
                top = if (isLearner) 6.dp else EduSpacing.sm,
                bottom = EduSpacing.xxl
            ),
            verticalArrangement = Arrangement.spacedBy(if (isLearner) 7.dp else EduSpacing.sm)
        ) {
            item(key = "dashboard_hero") {
                DashboardHeroCard(
                    summary = displaySummary,
                    isLearner = isLearner,
                    compact = isLearner,
                    gradeLabel = localizedGradeLabel,
                    onOpenGlobalSearch = onOpenGlobalSearch
                )
            }

            if (summary.hasWorkspace && !isLearner) {
                item(key = "learning_progress_report") {
                    LearningProgressReportCard(
                        report = learningProgressReport,
                        isLearner = isLearner,
                        learnerName = activeLearner.displayName,
                        onExport = onExportLearningReport
                    )
                }
            }

            if (!summary.hasWorkspace) {
                item(key = "dashboard_empty") {
                    DashboardEmptyOnboarding(
                        isLearner = isLearner,
                        activeLearner = activeLearner,
                        availableGradesCount = availableGrades.size,
                        gradeNamesByKey = gradeNamesByKey,
                        showAdminLibraryButton = !isLearner,
                        isCloudAuthenticated = isCloudAuthenticated,
                        onSignOut = onSignOut,
                        onBindDirectFolder = onBindDirectFolder,
                        onOpenLibrary = onOpenLibrary,
                        onSwitchToRoleEntry = onSwitchToRoleEntry
                    )
                }

                if (!isLearner) {
                    item(key = "dashboard_empty_pdf_picker") {
                        LocalPdfTextbookPickerCard(
                            userRole = userRole,
                            hasActiveAiProvider = hasActiveAiProvider,
                            activeGradeKey = activeLearner.enrolledGradeKey,
                            isBusy = isBusy,
                            onPickPdf = onPickLocalTextbookPdf,
                            cardTestTag = "dashboard_empty_pdf_picker_card",
                            ctaTestTag = "dashboard_empty_pdf_picker_button"
                        )
                    }
                }

                if (displaySummary.badges.isNotEmpty()) {
                    item(key = "study_streak_empty") {
                        StudyStreakCard(
                            currentStreakDays = summary.currentStreakDays,
                            longestStreakDays = summary.longestStreakDays
                        )
                    }
                    item(key = "badges_section_empty") {
                        BadgesAndMilestonesSection(
                            badges = displaySummary.badges,
                            unlockedCount = displaySummary.unlockedBadgesCount,
                            selectedCategory = selectedCategory,
                            onSelectCategory = { selectedCategory = it },
                            onBadgeClick = { selectedBadge = it }
                        )
                    }
                }
            } else {
                summary.nextRecommendedLesson?.let { nextLesson ->
                    item(key = "next_step") {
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
                            showStudioAction = !isLearner,
                            compact = isLearner,
                            adaptiveCue = adaptiveCue,
                            onOpenStudentStudy = { onOpenStudentStudy(nextLesson) },
                            onPreviewPdf = if (
                                !isLearner &&
                                nextLesson.pdfPageStart != null &&
                                nextLesson.pdfPageEnd != null
                            ) {
                                { onPreviewLessonPages(nextLesson) }
                            } else null,
                            onOpenInStudio = { onOpenLessonInStudio(nextLesson) }
                        )
                    }
                }

                if (isLearner && summary.bookProgress.isNotEmpty()) {
                    item(key = "student_books_showcase") {
                        StudentBooksShowcaseSection(
                            bookProgress = summary.bookProgress,
                            bookCoversByKey = bookCoversByKey,
                            workspaceRootPath = workspaceRootPath,
                            selectedSubjectKey = selectedSubjectKey,
                            selectedBookKey = activeBookKey,
                            subjectNamesByKey = subjectNamesByKey,
                            componentsBySubject = componentsBySubject,
                            onSelectSubject = { subjectKey ->
                                selectedSubjectKey = subjectKey
                                if (activeBookKey.isNotBlank()) {
                                    onSelectBookFilter("")
                                }
                            },
                            onSelectBook = { bookKey ->
                                onSelectBookFilter(if (activeBookKey == bookKey) "" else bookKey)
                            },
                            onClearFilters = {
                                selectedSubjectKey = ""
                                onSelectBookFilter("")
                            }
                        )
                    }
                } else if (isLearner && summary.bookProgress.isEmpty()) {
                    item(key = "learner_no_books_notice") {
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

                if (summary.weakConcepts.isNotEmpty()) {
                    item(key = "weak_concepts_panel") {
                        WeakConceptsReinforcementCard(
                            weakConcepts = summary.weakConcepts,
                            showAdminGenerationActions = !isLearner,
                            onLaunchConceptReinforcement = onLaunchConceptReinforcement,
                            onGenerateConceptRemediation = onGenerateConceptRemediation
                        )
                    }
                }

                if (!isLearner && bookmarkedLessons.isNotEmpty()) {
                    item(key = "bookmarked_lessons") {
                        BookmarkedLessonsStrip(
                            lessons = bookmarkedLessons,
                            onOpenStudentStudy = onOpenStudentStudy,
                            onPreviewLessonPdf = onPreviewLessonPages,
                            showSourcePageAction = true
                        )
                    }
                }

                if (!isLearner) {
                    item(key = "kpi_grid") {
                        DashboardKpiGrid(summary = displaySummary, isLearner = false)
                    }

                    item(key = "student_performance_chart") {
                        StudentPerformanceChartCard(
                            concepts = conceptMasterySummaries,
                            unitPaths = bookFilteredUnits,
                            overallCompletionPercent = summary.overallCompletionPercent,
                            activeLearner = activeLearner,
                            availableLearners = availableLearners,
                            availableGrades = availableGrades,
                            gradeNamesByKey = gradeNamesByKey,
                            onSelectLearner = onSelectLearner,
                            onAddLearner = onAddLearner,
                            onSelectConceptForReinforcement = onLaunchConceptReinforcement
                        )
                    }

                    if (summary.bookProgress.isNotEmpty() || bookContentProgress.isNotEmpty()) {
                        item(key = "books_progress_heading") {
                            Text(
                                text = "تقدم إنجاز وتوليد محتويات الكتب",
                                style = MaterialTheme.typography.titleMedium,
                                color = EduInk,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        if (bookContentProgress.isNotEmpty()) {
                            item(key = "admin_content_progress") {
                                BookContentProgressCard(
                                    bookContentProgress = bookContentProgress,
                                    selectedBookKey = activeBookKey.ifBlank { null },
                                    onSelectBook = { bookKey ->
                                        onSelectBookFilter(if (activeBookKey == bookKey) "" else bookKey)
                                    }
                                )
                            }
                        }
                        if (summary.bookProgress.size > 1) {
                            item(key = "book_filter_strip") {
                                val bookFilterOptions = remember(summary.bookProgress, summary.totalLessons) {
                                    buildList {
                                        add(
                                            EduDropdownOption(
                                                value = "",
                                                label = "كل الكتب والمواد",
                                                count = summary.totalLessons,
                                                testTag = "dashboard_filter_all_books"
                                            )
                                        )
                                        summary.bookProgress.forEach { bp ->
                                            add(
                                                EduDropdownOption(
                                                    value = bp.book.bookKey,
                                                    label = bp.book.title,
                                                    count = bp.totalLessons,
                                                    subtitle = "${bp.completedLessons}/${bp.totalLessons} مكتمل",
                                                    testTag = "dashboard_filter_book_${bp.book.bookKey}"
                                                )
                                            )
                                        }
                                    }
                                }
                                EduOrderedFilterDropdown(
                                    label = "تصفية حسب الكتاب أو المادة",
                                    options = bookFilterOptions,
                                    selectedValue = activeBookKey,
                                    onSelect = { onSelectBookFilter(it) },
                                    activeHighlight = activeBookKey.isNotBlank(),
                                    testTag = "dashboard_book_filter_dropdown"
                                )
                            }
                        }
                    }

                    item(key = "study_streak_card") {
                        StudyStreakCard(
                            currentStreakDays = summary.currentStreakDays,
                            longestStreakDays = summary.longestStreakDays
                        )
                    }

                    item(key = "badges_section") {
                        BadgesAndMilestonesSection(
                            badges = displaySummary.badges,
                            unlockedCount = displaySummary.unlockedBadgesCount,
                            selectedCategory = selectedCategory,
                            onSelectCategory = { selectedCategory = it },
                            onBadgeClick = { selectedBadge = it }
                        )
                    }
                }

                if (!dashboardState.recentlyCompletedUnitTitle.isNullOrBlank()) {
                    item(key = "unit_celebration_banner") {
                        UnitCompletedCelebrationBanner(
                            unitTitle = dashboardState.recentlyCompletedUnitTitle,
                            onDismiss = onDismissCompletedUnitBanner
                        )
                    }
                }

                item(key = "learning_path_heading") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Route,
                                    contentDescription = null,
                                    tint = EduGreenDark,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = stringResource(R.string.dashboard_learning_path_heading),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = EduInk
                                )
                            }
                            Text(
                                text = "${summary.completedLessons}/${summary.totalLessons} مكتمل بالاختبار",
                                style = MaterialTheme.typography.labelMedium,
                                color = EduGreenDark
                            )
                        }

                        if (bookFilteredUnits.isNotEmpty()) {
                            if (!isLearner || bookFilteredUnits.size > 1) {
                                UnitStatusSummaryStrip(
                                    completedUnits = completedUnitsCount,
                                    inProgressUnits = inProgressUnitsCount,
                                    notStartedUnits = notStartedUnitsCount,
                                    allCollapsed = dashboardState.collapsedUnitKeys.size >= bookFilteredUnits.size,
                                    onToggleExpandAll = {
                                        onToggleAllUnitsExpanded(bookFilteredUnits.map { it.unitKey })
                                    }
                                )
                            }
                            val lessonFilterOptions = remember(filterCounts) {
                                DashboardLessonFilter.entries.map { filter ->
                                    EduDropdownOption(
                                        value = filter,
                                        label = filter.labelAr,
                                        count = filterCounts[filter] ?: 0,
                                        testTag = "dashboard_lesson_filter_${filter.name.lowercase()}"
                                    )
                                }
                            }
                            EduOrderedFilterDropdown(
                                label = "تصفية دروس المسار",
                                options = lessonFilterOptions,
                                selectedValue = dashboardState.lessonFilter,
                                onSelect = onSelectLessonFilter,
                                activeHighlight = dashboardState.lessonFilter != DashboardLessonFilter.ALL,
                                testTag = "dashboard_lesson_filter_dropdown"
                            )
                        }
                    }
                }

                if (visibleUnitPaths.isEmpty()) {
                    item(key = "empty_filtered_units") {
                        EduPanel(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "لا توجد دروس مطابقة للتصفية الحالية.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = EduMuted
                            )
                            OutlinedButton(
                                onClick = { onSelectLessonFilter(DashboardLessonFilter.ALL) },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, EduGreen),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text("عرض كل الدروس", color = EduGreenDark)
                            }
                        }
                    }
                } else {
                    val distinctVisibleBookKeys = visibleUnitPaths
                        .map { unit -> unit.bookKey.ifBlank { unit.nodes.firstOrNull()?.lesson?.bookKey.orEmpty() } }
                        .filter { it.isNotBlank() }
                        .distinct()
                    var lastEmittedBookKey = ""
                    visibleUnitPaths.forEach { unitPath ->
                        val unitBookKey = unitPath.bookKey.ifBlank {
                            unitPath.nodes.firstOrNull()?.lesson?.bookKey.orEmpty()
                        }
                        if (isLearner && distinctVisibleBookKeys.size > 1 && unitBookKey.isNotBlank() && unitBookKey != lastEmittedBookKey) {
                            lastEmittedBookKey = unitBookKey
                            val bp = bookProgressByKey[unitBookKey]
                            if (bp != null) {
                                item(key = "book_group_header_$unitBookKey") {
                                    StudentPathBookGroupHeader(
                                        book = bp.book,
                                        completedLessons = bp.completedLessons,
                                        totalLessons = bp.totalLessons,
                                        subjectNamesByKey = subjectNamesByKey,
                                        componentsBySubject = componentsBySubject
                                    )
                                }
                            }
                        }
                        val isExpanded = unitPath.unitKey !in dashboardState.collapsedUnitKeys
                        item(key = "unit_header_${unitPath.unitKey}") {
                            val unitLesson = unitPath.nodes.firstOrNull()?.lesson
                            val unitPartLabel = CurriculumDisplayFormatter.shortPartLabel(
                                unitPath.partKey ?: bookProgressByKey[unitBookKey]?.book?.partKey,
                                bookProgressByKey[unitBookKey]?.book?.sourceLayout
                            )
                            val unitObjectivesCount = unitPath.nodes.sumOf { n ->
                                approvedObjectivesByLesson[Triple(n.lesson.bookKey, n.lesson.unitKey, n.lesson.lessonKey)] ?: 0
                            }
                            UnitPathHeaderCard(
                                unitPath = unitPath,
                                coverPath = bookCoversByKey[unitBookKey],
                                subjectKey = unitLesson?.subjectKey ?: unitPath.subjectKey.ifBlank { unitBookKey },
                                workspaceRootPath = workspaceRootPath,
                                partLabel = unitPartLabel,
                                approvedObjectivesCount = unitObjectivesCount,
                                isExpanded = isExpanded,
                                onToggleExpand = { onToggleUnitExpanded(unitPath.unitKey) }
                            )
                        }
                        if (isExpanded) {
                            itemsIndexed(
                                items = unitPath.nodes,
                                key = { _, node -> "path_${node.lesson.bookKey}_${node.lesson.unitKey}_${node.lesson.lessonKey}" }
                            ) { idx, node ->
                                val lessonObjCount = approvedObjectivesByLesson[
                                    Triple(node.lesson.bookKey, node.lesson.unitKey, node.lesson.lessonKey)
                                ] ?: 0
                                val orderedForBook = orderedLessonsByBook[node.lesson.bookKey].orEmpty()
                                val bookIndex = orderedForBook.indexOfFirst {
                                    it.unitKey == node.lesson.unitKey && it.lessonKey == node.lesson.lessonKey
                                }
                                val previousLessonTitle = if (bookIndex > 0) {
                                    orderedForBook[bookIndex - 1].title
                                } else null
                                val isNodeLocked = isLearner && !LessonSequenceGate.isUnlocked(
                                    lesson = node.lesson,
                                    orderedBookLessons = orderedForBook,
                                    completedLessonKeys = completedLessonKeys
                                )
                                LearningPathNodeRow(
                                    stepNumber = idx + 1,
                                    isLast = idx == unitPath.nodes.lastIndex,
                                    isZigzagLearnerMode = isLearner,
                                    isRightAligned = isLearner && idx % 2 == 1,
                                    isLocked = isNodeLocked,
                                    previousLessonTitle = previousLessonTitle,
                                    node = node,
                                    approvedObjectivesCount = lessonObjCount,
                                    showApprovedOnly = isLearner,
                                    showStudioAction = !isLearner,
                                    lessonQuizPassPercent = lessonQuizPassPercent,
                                    onOpenStudentStudy = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onOpenStudentStudy(node.lesson)
                                    },
                                    onPreviewPdf = if (
                                        !isLearner &&
                                        node.lesson.pdfPageStart != null &&
                                        node.lesson.pdfPageEnd != null
                                    ) {
                                        { onPreviewLessonPages(node.lesson) }
                                    } else null,
                                    onOpenInStudio = { onOpenLessonInStudio(node.lesson) }
                                )
                            }
                        }
                    }
                }

                if (isLearner) {
                    if (assessments.isNotEmpty() && questionsById.isNotEmpty()) {
                        item(key = "student_assessments_section") {
                            StudentPublishedAssessmentsCard(
                                assessments = assessments,
                                attempts = assessmentAttempts,
                                allQuestionsById = questionsById,
                                onStartAssessment = { activeTimedAssessment = it }
                            )
                        }
                    }

                    if (bookmarkedLessons.isNotEmpty()) {
                        item(key = "bookmarked_lessons_learner") {
                            BookmarkedLessonsStrip(
                                lessons = bookmarkedLessons,
                                onOpenStudentStudy = onOpenStudentStudy,
                                onPreviewLessonPdf = onPreviewLessonPages,
                                showSourcePageAction = false
                            )
                        }
                    }

                    item(key = "kpi_grid_learner") {
                        DashboardKpiGrid(summary = displaySummary, isLearner = true)
                    }

                    item(key = "study_streak_card_learner") {
                        StudyStreakCard(
                            currentStreakDays = summary.currentStreakDays,
                            longestStreakDays = summary.longestStreakDays
                        )
                    }

                    item(key = "badges_section_learner") {
                        BadgesAndMilestonesSection(
                            badges = displaySummary.badges,
                            unlockedCount = displaySummary.unlockedBadgesCount,
                            selectedCategory = selectedCategory,
                            onSelectCategory = { selectedCategory = it },
                            onBadgeClick = { selectedBadge = it }
                        )
                    }

                    item(key = "learning_progress_report_learner") {
                        LearningProgressReportCard(
                            report = learningProgressReport,
                            isLearner = true,
                            learnerName = activeLearner.displayName,
                            onExport = onExportLearningReport
                        )
                    }
                }
            }
        }

        selectedBadge?.let { badge ->
            BadgeDetailDialog(
                badge = badge,
                onDismiss = { selectedBadge = null }
            )
        }

        activeTimedAssessment?.let { asm ->
            AssessmentLaunchGuardAndRunner(
                assessment = asm,
                allQuestions = workspaceQuestions,
                questionStats = questionStats,
                onDismiss = { activeTimedAssessment = null },
                onRecordAssessmentAttempt = onRecordAssessmentAttempt
            )
        }
    }
}


@Composable
private fun DashboardKpiGrid(summary: DashboardSummary, isLearner: Boolean = false) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val isWide = maxWidth >= EduBreakpoints.TabletMinWidth
        if (isLearner) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KpiCard(
                    title = "نسبة الإنجاز",
                    value = "${summary.overallCompletionPercent}%",
                    subtitle = "من دروس المسار",
                    icon = Icons.Rounded.Route,
                    accent = EduGreen,
                    modifier = Modifier.weight(1f)
                )
                KpiCard(
                    title = "الدروس",
                    value = "${summary.completedLessons}/${summary.totalLessons}",
                    subtitle = "مكتملة",
                    icon = Icons.Rounded.Check,
                    accent = EduBlue,
                    modifier = Modifier.weight(1f)
                )
                KpiCard(
                    title = "نقاطك",
                    value = "${summary.totalPoints}",
                    subtitle = "XP",
                    icon = Icons.Rounded.Bolt,
                    accent = EduOrange,
                    modifier = Modifier.weight(1f)
                )
            }
        } else if (isWide) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KpiCard(
                    title = "نسبة الإنجاز",
                    value = "${summary.overallCompletionPercent}%",
                    subtitle = "من إجمالي الدروس",
                    icon = Icons.Rounded.Route,
                    accent = EduGreen,
                    modifier = Modifier.weight(1f)
                )
                KpiCard(
                    title = "الدروس المكتملة",
                    value = "${summary.completedLessons}/${summary.totalLessons}",
                    subtitle = "مُجهّز: ${summary.preparedLessons}",
                    icon = Icons.Rounded.Check,
                    accent = EduBlue,
                    modifier = Modifier.weight(1f)
                )
                KpiCard(
                    title = "المحتوى المعتمد",
                    value = summary.approvedItemsCount.toString(),
                    subtitle = "مسودات وحزم منشورة",
                    icon = Icons.Rounded.AutoAwesome,
                    accent = EduPurple,
                    modifier = Modifier.weight(1f)
                )
                KpiCard(
                    title = "مجموع النقاط",
                    value = "${summary.totalPoints}",
                    subtitle = "XP مكتسبة",
                    icon = Icons.Rounded.Bolt,
                    accent = EduOrange,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KpiCard(
                        title = "نسبة الإنجاز",
                        value = "${summary.overallCompletionPercent}%",
                        subtitle = "من إجمالي الدروس",
                        icon = Icons.Rounded.Route,
                        accent = EduGreen,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "الدروس المكتملة",
                        value = "${summary.completedLessons}/${summary.totalLessons}",
                        subtitle = "مُجهّز: ${summary.preparedLessons}",
                        icon = Icons.Rounded.Check,
                        accent = EduBlue,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KpiCard(
                        title = "المحتوى المعتمد",
                        value = summary.approvedItemsCount.toString(),
                        subtitle = "مسودات وحزم منشورة",
                        icon = Icons.Rounded.AutoAwesome,
                        accent = EduPurple,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "مجموع النقاط",
                        value = "${summary.totalPoints}",
                        subtitle = "XP مكتسبة",
                        icon = Icons.Rounded.Bolt,
                        accent = EduOrange,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun KpiCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    EduPanel(
        modifier = modifier,
        contentPadding = PaddingValues(12.dp),
        borderColor = accent.copy(alpha = 0.30f),
        accentColor = accent
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = EduMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = CircleShape,
                color = accent.copy(alpha = 0.14f),
                modifier = Modifier.size(28.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
            color = EduInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = EduMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeakConceptsReinforcementCard(
    weakConcepts: List<ConceptMasterySummary>,
    showAdminGenerationActions: Boolean = true,
    onLaunchConceptReinforcement: (String?) -> Unit,
    onGenerateConceptRemediation: (String?, TaskType) -> Unit
) {
    EduPanel(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_weak_concepts_card"),
        containerColor = EduOrange.copy(alpha = 0.08f),
        borderColor = EduOrange.copy(alpha = 0.55f)
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = EduOrange.copy(alpha = 0.18f),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Psychology,
                            contentDescription = null,
                            tint = EduOrange,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = "مفاهيم تحتاج تقوية ومراجعة (${weakConcepts.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = EduInk,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "رُصدت من إجاباتك المتكررة أو المتذبذبة في الاختبارات",
                        style = MaterialTheme.typography.bodySmall,
                        color = EduMuted
                    )
                }
            }
            OutlinedButton(
                onClick = { onLaunchConceptReinforcement(null) },
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, EduOrange),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("تقوية شاملة", style = MaterialTheme.typography.labelSmall, color = EduOrange)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            weakConcepts.take(4).forEach { item ->
                val accuracyColor = when {
                    item.accuracyPercent >= 70 -> EduGreenDark
                    item.accuracyPercent >= 45 -> EduOrange
                    else -> EduRed
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EduWhite,
                    border = BorderStroke(1.dp, EduLine),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = accuracyColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.conceptTag,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = EduInk,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${item.wrongCount} خطأ • ${item.correctCount} صحيح",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EduMuted
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = accuracyColor.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "${item.accuracyPercent}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accuracyColor,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        val animatedAccuracy by animateFloatAsState(
                            targetValue = (item.accuracyPercent / 100f).coerceIn(0f, 1f),
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "weak_concept_accuracy_${item.conceptTag}"
                        )
                        LinearProgressIndicator(
                            progress = { animatedAccuracy },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = accuracyColor,
                            trackColor = EduBg
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Button(
                                onClick = { onLaunchConceptReinforcement(item.conceptTag) },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EduPurple,
                                    contentColor = EduWhite
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("reinforce_concept_${item.conceptTag}")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("تدريب", style = MaterialTheme.typography.labelSmall)
                            }
                            if (showAdminGenerationActions) {
                                OutlinedButton(
                                    onClick = { onGenerateConceptRemediation(item.conceptTag, TaskType.REMEDIATION) },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, EduOrange.copy(alpha = 0.65f)),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("generate_remediation_${item.conceptTag}")
                                ) {
                                    Text("خطة علاج", style = MaterialTheme.typography.labelSmall, color = EduOrange, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { onGenerateConceptRemediation(item.conceptTag, TaskType.EXPLANATION) },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, EduLine),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("generate_explanation_${item.conceptTag}")
                                ) {
                                    Text("شرح تقوية", style = MaterialTheme.typography.labelSmall, color = EduInk)
                                }
                                OutlinedButton(
                                    onClick = { onGenerateConceptRemediation(item.conceptTag, TaskType.QUESTIONS) },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, EduLine),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("generate_adaptive_questions_${item.conceptTag}")
                                ) {
                                    Text("أسئلة تكيفية", style = MaterialTheme.typography.labelSmall, color = EduInk)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
