package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.LearningObjectiveEntity
import com.example.data.repository.EduMiniRepository
import com.example.data.repository.LessonSequenceGate
import com.example.domain.curriculum.CurriculumDisplayFormatter
import com.example.domain.progress.LearningProgressCalculator
import com.example.model.AchievementBadge
import com.example.model.BadgeCategory
import com.example.model.DashboardLessonFilter
import com.example.model.DashboardSummary
import com.example.model.LearnerProfile
import com.example.model.LessonRef
import com.example.model.StudentDashboardState
import com.example.model.UnitCompletionStatus
import com.example.ui.components.BadgeDetailDialog
import com.example.ui.components.BadgesAndMilestonesSection
import com.example.ui.components.DashboardEmptyOnboarding
import com.example.ui.components.EduDropdownOption
import com.example.ui.components.EduOrderedFilterDropdown
import com.example.ui.components.EduPanel
import com.example.ui.components.LearningPathNodeRow
import com.example.ui.components.StudentPathBookGroupHeader
import com.example.ui.components.StudyStreakCard
import com.example.ui.components.UnitCompletedCelebrationBanner
import com.example.ui.components.UnitPathHeaderCard
import com.example.ui.components.UnitStatusSummaryStrip
import com.example.ui.theme.EduGreenDark
import com.example.ui.theme.EduInk
import com.example.ui.theme.EduLilac
import com.example.ui.theme.EduLine
import com.example.ui.theme.EduMint
import com.example.ui.theme.EduMuted
import com.example.ui.theme.EduPurple
import com.example.ui.theme.EduSecurityBg
import com.example.ui.theme.EduSecurityText
import com.example.ui.theme.EduSpacing
import com.example.ui.theme.EduWhite

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun StudentPathScreen(
    summary: DashboardSummary,
    dashboardState: StudentDashboardState = StudentDashboardState(),
    activeLearner: LearnerProfile = LearnerProfile.DEFAULT,
    availableGradesCount: Int = 0,
    gradeNamesByKey: Map<String, String> = emptyMap(),
    subjectNamesByKey: Map<String, String> = emptyMap(),
    componentsBySubject: Map<String, Map<String, String>> = emptyMap(),
    learningObjectives: List<LearningObjectiveEntity> = emptyList(),
    bookCoversByKey: Map<String, String?> = emptyMap(),
    workspaceRootPath: String? = null,
    isCloudAuthenticated: Boolean = false,
    lessonQuizPassPercent: Int = EduMiniRepository.LESSON_QUIZ_PASS_PERCENT,
    onSelectBookFilter: (String) -> Unit = {},
    onSelectLessonFilter: (DashboardLessonFilter) -> Unit = {},
    onToggleUnitExpanded: (String) -> Unit = {},
    onToggleAllUnitsExpanded: (List<String>) -> Unit = {},
    onDismissCompletedUnitBanner: () -> Unit = {},
    onOpenStudentStudy: (LessonRef) -> Unit = {},
    onSignOut: () -> Unit = {},
    onSwitchToRoleEntry: () -> Unit = {},
    onOpenGlobalSearch: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var selectedBadge by remember { mutableStateOf<AchievementBadge?>(null) }
    var selectedCategory by remember { mutableStateOf<BadgeCategory?>(null) }
    var showBadgesSheet by remember { mutableStateOf(false) }
    var manuallyExpandedCompletedUnitKeys by remember { mutableStateOf(setOf<String>()) }
    val haptic = LocalHapticFeedback.current

    val learnerDisplaySummary = remember(summary) {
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

    val approvedObjectivesByLesson = remember(learningObjectives) {
        learningObjectives
            .filter { it.reviewStatus == "APPROVED" }
            .groupBy { Triple(it.bookKey, it.unitKey, it.lessonKey) }
            .mapValues { it.value.size }
    }
    val bookProgressByKey = remember(summary.bookProgress) {
        summary.bookProgress.associateBy { it.book.bookKey }
    }

    val activeBookKey = dashboardState.selectedBookKey
        .takeIf { key -> key.isNotBlank() && summary.bookProgress.any { it.book.bookKey == key } }
        .orEmpty()

    val bookFilteredUnits = remember(summary.unitPaths, activeBookKey) {
        if (activeBookKey.isBlank()) {
            summary.unitPaths
        } else {
            summary.unitPaths.filter { unitPath ->
                unitPath.bookKey == activeBookKey || unitPath.nodes.any { it.lesson.bookKey == activeBookKey }
            }
        }
    }
    val allBookNodes = remember(bookFilteredUnits) { bookFilteredUnits.flatMap { it.nodes } }
    val orderedLessonsByBook = remember(allBookNodes) {
        allBookNodes.groupBy { it.lesson.bookKey }
            .mapValues { (_, nodes) -> nodes.map { it.lesson } }
    }
    val completedLessonKeys = remember(allBookNodes) {
        allBookNodes.filter { it.isCompleted }
            .map { LessonSequenceGate.key(it.lesson) }
            .toSet()
    }
    val filterCounts = remember(allBookNodes) {
        mapOf(
            DashboardLessonFilter.ALL to allBookNodes.size,
            DashboardLessonFilter.PENDING to allBookNodes.count { !it.isCompleted },
            DashboardLessonFilter.IN_PROGRESS to allBookNodes.count { !it.isCompleted && it.quizAttemptedCount > 0 },
            DashboardLessonFilter.READY_FOR_QUIZ to allBookNodes.count { !it.isCompleted && it.questionsCount > 0 },
            DashboardLessonFilter.COMPLETED to allBookNodes.count { it.isCompleted }
        )
    }
    val visibleUnitPaths = remember(bookFilteredUnits, dashboardState.lessonFilter) {
        if (dashboardState.lessonFilter == DashboardLessonFilter.ALL) {
            bookFilteredUnits
        } else {
            bookFilteredUnits.mapNotNull { unit ->
                val filteredNodes = unit.nodes.filter { node ->
                    when (dashboardState.lessonFilter) {
                        DashboardLessonFilter.ALL -> true
                        DashboardLessonFilter.PENDING -> !node.isCompleted
                        DashboardLessonFilter.IN_PROGRESS -> !node.isCompleted && node.quizAttemptedCount > 0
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
    val distinctVisibleBookKeys = remember(visibleUnitPaths) {
        visibleUnitPaths
            .map { unit -> unit.bookKey.ifBlank { unit.nodes.firstOrNull()?.lesson?.bookKey.orEmpty() } }
            .filter { it.isNotBlank() }
            .distinct()
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 1040.dp)
                .fillMaxSize()
                .testTag("student_path_scroll"),
            contentPadding = PaddingValues(
                start = EduSpacing.md,
                end = EduSpacing.md,
                top = 10.dp,
                bottom = EduSpacing.xxl
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!summary.hasWorkspace) {
                item(key = "path_empty") {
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
                item(key = "path_summary_header") {
                    EduPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("student_path_summary_card"),
                        containerColor = EduWhite,
                        borderColor = EduLine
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
                                    imageVector = Icons.Rounded.Route,
                                    contentDescription = null,
                                    tint = EduGreenDark,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.dashboard_learning_path_heading),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = EduInk,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "تتابع مراحل الدروس المتسلسلة • اجتياز ${lessonQuizPassPercent}%+ يفتح المرحلة التالية",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = EduMuted
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = EduMint
                                ) {
                                    Text(
                                        text = "${summary.completedLessons}/${summary.totalLessons} (${summary.overallCompletionPercent}%)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EduGreenDark,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                                if (onOpenGlobalSearch != null) {
                                    IconButton(
                                        onClick = onOpenGlobalSearch,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("student_path_global_search_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Search,
                                            contentDescription = "بحث شامل",
                                            tint = EduGreenDark,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (summary.currentStreakDays > 0 || learnerDisplaySummary.badges.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.testTag("student_path_gamification_summary_strip")
                            ) {
                                if (summary.currentStreakDays > 0) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = EduSecurityBg,
                                        border = BorderStroke(1.dp, EduSecurityText.copy(alpha = 0.25f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.LocalFireDepartment,
                                                contentDescription = null,
                                                tint = EduSecurityText,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "سلسلة ${summary.currentStreakDays} يوم",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = EduSecurityText,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                                if (learnerDisplaySummary.badges.isNotEmpty() || summary.longestStreakDays > 0) {
                                    Surface(
                                        onClick = { showBadgesSheet = true },
                                        shape = RoundedCornerShape(999.dp),
                                        color = EduLilac,
                                        border = BorderStroke(1.dp, EduPurple.copy(alpha = 0.25f)),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("student_path_badges_chip")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.EmojiEvents,
                                                contentDescription = null,
                                                tint = EduPurple,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "الشارات ${learnerDisplaySummary.unlockedBadgesCount}/${learnerDisplaySummary.badges.size}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = EduPurple,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (summary.bookProgress.size > 1) {
                            val bookFilterOptions = remember(summary.bookProgress, summary.totalLessons) {
                                buildList {
                                    add(
                                        EduDropdownOption(
                                            value = "",
                                            label = "كل الكتب والمواد",
                                            count = summary.totalLessons,
                                            testTag = "path_filter_all_books"
                                        )
                                    )
                                    summary.bookProgress.forEach { bp ->
                                        add(
                                            EduDropdownOption(
                                                value = bp.book.bookKey,
                                                label = bp.book.title,
                                                count = bp.totalLessons,
                                                subtitle = "${bp.completedLessons}/${bp.totalLessons} مكتمل",
                                                testTag = "path_filter_book_${bp.book.bookKey}"
                                            )
                                        )
                                    }
                                }
                            }
                            EduOrderedFilterDropdown(
                                label = "الكتاب في المسار",
                                options = bookFilterOptions,
                                selectedValue = activeBookKey,
                                onSelect = onSelectBookFilter,
                                activeHighlight = activeBookKey.isNotBlank(),
                                testTag = "student_path_book_filter_dropdown"
                            )
                        }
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

                if (bookFilteredUnits.isNotEmpty()) {
                    item(key = "path_unit_controls") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (bookFilteredUnits.size > 1) {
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
                    item(key = "path_empty_filtered_units") {
                        EduPanel(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "لا توجد دروس مطابقة للتصفية الحالية.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = EduMuted
                            )
                            OutlinedButton(
                                onClick = { onSelectLessonFilter(DashboardLessonFilter.ALL) },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, com.example.ui.theme.EduGreen),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text("عرض كل الدروس", color = EduGreenDark)
                            }
                        }
                    }
                } else {
                    var lastEmittedBookKey = ""
                    visibleUnitPaths.forEach { unitPath ->
                        val unitBookKey = unitPath.bookKey.ifBlank {
                            unitPath.nodes.firstOrNull()?.lesson?.bookKey.orEmpty()
                        }
                        if (distinctVisibleBookKeys.size > 1 && unitBookKey.isNotBlank() && unitBookKey != lastEmittedBookKey) {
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
                        val isCompletedUnit = unitPath.status == UnitCompletionStatus.COMPLETED
                        val isExpanded = if (isCompletedUnit) {
                            unitPath.unitKey in manuallyExpandedCompletedUnitKeys &&
                                unitPath.unitKey !in dashboardState.collapsedUnitKeys
                        } else {
                            unitPath.unitKey !in dashboardState.collapsedUnitKeys
                        }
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
                                onToggleExpand = {
                                    if (isCompletedUnit) {
                                        manuallyExpandedCompletedUnitKeys =
                                            if (unitPath.unitKey in manuallyExpandedCompletedUnitKeys) {
                                                manuallyExpandedCompletedUnitKeys - unitPath.unitKey
                                            } else {
                                                manuallyExpandedCompletedUnitKeys + unitPath.unitKey
                                            }
                                        if (unitPath.unitKey in dashboardState.collapsedUnitKeys) {
                                            onToggleUnitExpanded(unitPath.unitKey)
                                        }
                                    } else {
                                        onToggleUnitExpanded(unitPath.unitKey)
                                    }
                                }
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
                                val isNodeLocked = !LessonSequenceGate.isUnlocked(
                                    lesson = node.lesson,
                                    orderedBookLessons = orderedForBook,
                                    completedLessonKeys = completedLessonKeys
                                )
                                LearningPathNodeRow(
                                    stepNumber = idx + 1,
                                    isLast = idx == unitPath.nodes.lastIndex,
                                    isZigzagLearnerMode = true,
                                    isRightAligned = idx % 2 == 1,
                                    isLocked = isNodeLocked,
                                    previousLessonTitle = previousLessonTitle,
                                    node = node,
                                    approvedObjectivesCount = lessonObjCount,
                                    showApprovedOnly = true,
                                    showStudioAction = false,
                                    lessonQuizPassPercent = lessonQuizPassPercent,
                                    onOpenStudentStudy = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onOpenStudentStudy(node.lesson)
                                    },
                                    onPreviewPdf = null,
                                    onOpenInStudio = {}
                                )
                            }
                        }
                    }
                }

            }
        }

        if (showBadgesSheet) {
            val badgesSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { showBadgesSheet = false },
                sheetState = badgesSheetState,
                containerColor = EduWhite
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 28.dp)
                        .testTag("student_path_badges_sheet"),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StudyStreakCard(
                        currentStreakDays = summary.currentStreakDays,
                        longestStreakDays = summary.longestStreakDays
                    )
                    BadgesAndMilestonesSection(
                        badges = learnerDisplaySummary.badges,
                        unlockedCount = learnerDisplaySummary.unlockedBadgesCount,
                        selectedCategory = selectedCategory,
                        onSelectCategory = { selectedCategory = it },
                        onBadgeClick = { selectedBadge = it }
                    )
                }
            }
        }

        selectedBadge?.let { badge ->
            BadgeDetailDialog(
                badge = badge,
                onDismiss = { selectedBadge = null }
            )
        }
    }
}
