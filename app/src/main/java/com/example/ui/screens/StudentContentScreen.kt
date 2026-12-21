package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.local.LearningObjectiveEntity
import com.example.data.repository.EduMiniRepository
import com.example.data.repository.LessonSequenceGate
import com.example.domain.curriculum.CurriculumDisplayFormatter
import com.example.domain.curriculum.SubjectCatalogNormalizer
import com.example.model.BookProgressSummary
import com.example.model.DashboardSummary
import com.example.model.DraftRecord
import com.example.model.DraftStatus
import com.example.model.LearnerProfile
import com.example.model.LearningLessonNode
import com.example.model.LearningUnitPath
import com.example.model.LessonRef
import com.example.model.TaskType
import com.example.ui.components.BookCoverImage
import com.example.ui.components.DashboardEmptyOnboarding
import com.example.ui.components.EduPanel
import com.example.ui.components.EduPill
import com.example.ui.components.LessonMetaChip
import com.example.ui.components.StudentBooksShowcaseSection
import com.example.ui.theme.EduBg
import com.example.ui.theme.EduBlue
import com.example.ui.theme.EduBreakpoints
import com.example.ui.theme.EduFieldBg
import com.example.ui.theme.EduGreen
import com.example.ui.theme.EduGreenDark
import com.example.ui.theme.EduInk
import com.example.ui.theme.EduLilac
import com.example.ui.theme.EduLine
import com.example.ui.theme.EduMint
import com.example.ui.theme.EduMuted
import com.example.ui.theme.EduPurple
import com.example.ui.theme.EduSpacing
import com.example.ui.theme.EduWhite

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentContentScreen(
    summary: DashboardSummary,
    activeLearner: LearnerProfile = LearnerProfile.DEFAULT,
    availableGradesCount: Int = 0,
    gradeNamesByKey: Map<String, String> = emptyMap(),
    subjectNamesByKey: Map<String, String> = emptyMap(),
    componentsBySubject: Map<String, Map<String, String>> = emptyMap(),
    learningObjectives: List<LearningObjectiveEntity> = emptyList(),
    workspaceDrafts: List<DraftRecord> = emptyList(),
    selectedBookKey: String = "",
    bookCoversByKey: Map<String, String?> = emptyMap(),
    workspaceRootPath: String? = null,
    isCloudAuthenticated: Boolean = false,
    lessonQuizPassPercent: Int = EduMiniRepository.LESSON_QUIZ_PASS_PERCENT,
    onSelectBook: (String) -> Unit = {},
    onOpenStudentStudy: (LessonRef) -> Unit = {},
    onOpenGlobalSearch: (() -> Unit)? = null,
    onSignOut: () -> Unit = {},
    onSwitchToRoleEntry: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedSubjectKey by rememberSaveable { mutableStateOf("") }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var booksStripExpanded by rememberSaveable { mutableStateOf(true) }

    val subjects = remember(summary.bookProgress, subjectNamesByKey) {
        SubjectCatalogNormalizer.deduplicateSubjects(
            books = summary.bookProgress.map { it.book },
            subjectNamesByKey = subjectNamesByKey
        )
    }

    val filteredBooks = remember(summary.bookProgress, selectedSubjectKey, subjectNamesByKey) {
        if (selectedSubjectKey.isBlank()) {
            summary.bookProgress
        } else {
            summary.bookProgress.filter { bp ->
                SubjectCatalogNormalizer.matchesSubject(bp.book, selectedSubjectKey, subjectNamesByKey)
            }
        }
    }

    val effectiveSelectedBookKey = remember(filteredBooks, selectedBookKey) {
        val explicitMatch = filteredBooks.firstOrNull { it.book.bookKey == selectedBookKey }?.book?.bookKey
        explicitMatch ?: filteredBooks.firstOrNull()?.book?.bookKey.orEmpty()
    }

    val approvedObjectivesByLesson = remember(learningObjectives) {
        learningObjectives
            .filter { it.reviewStatus == "APPROVED" }
            .groupBy { Triple(it.bookKey, it.unitKey, it.lessonKey) }
            .mapValues { it.value.size }
    }

    val publishedStudyDraftsByLesson = remember(workspaceDrafts) {
        workspaceDrafts
            .filter {
                it.status == DraftStatus.PUBLISHED.id &&
                    it.task != TaskType.CONTENT_REVIEW &&
                    it.task != TaskType.LESSON_TEXT
            }
            .groupBy { Triple(it.bookKey, it.unitKey, it.lessonKey) }
    }

    val normalizedQuery = remember(searchQuery) { searchQuery.trim() }

    val allUnitPathsForBook = remember(summary.unitPaths, effectiveSelectedBookKey) {
        if (effectiveSelectedBookKey.isBlank()) {
            emptyList()
        } else {
            summary.unitPaths.filter { unitPath ->
                unitPath.bookKey == effectiveSelectedBookKey ||
                    unitPath.nodes.any { it.lesson.bookKey == effectiveSelectedBookKey }
            }
        }
    }

    val allBookNodes = remember(allUnitPathsForBook) { allUnitPathsForBook.flatMap { it.nodes } }
    val orderedBookLessons = remember(allBookNodes) { allBookNodes.map { it.lesson } }
    val completedLessonKeys = remember(allBookNodes) {
        allBookNodes.filter { it.isCompleted }
            .map { LessonSequenceGate.key(it.lesson) }
            .toSet()
    }

    val visibleUnits = remember(allUnitPathsForBook, normalizedQuery) {
        if (normalizedQuery.isBlank()) {
            allUnitPathsForBook
        } else {
            allUnitPathsForBook.mapNotNull { unit ->
                val matchesUnit = unit.unitTitle.contains(normalizedQuery, ignoreCase = true)
                val matchingNodes = if (matchesUnit) {
                    unit.nodes
                } else {
                    unit.nodes.filter {
                        it.lesson.title.contains(normalizedQuery, ignoreCase = true) ||
                            it.lesson.unitTitle.contains(normalizedQuery, ignoreCase = true)
                    }
                }
                if (matchingNodes.isEmpty()) null else unit.copy(nodes = matchingNodes)
            }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        if (!summary.hasWorkspace) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 1040.dp)
                    .fillMaxSize()
                    .testTag("student_content_scroll"),
                contentPadding = PaddingValues(EduSpacing.md),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "content_empty_onboarding") {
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
            }
        } else if (summary.bookProgress.isEmpty()) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 1040.dp)
                    .fillMaxSize()
                    .testTag("student_content_scroll"),
                contentPadding = PaddingValues(EduSpacing.md),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "content_no_books") {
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
                            text = "ستظهر كتبك ووحداتها ودروسها هنا تلقائياً فور إضافتها ونشرها من حساب المعلم أو مدير النظام.",
                            style = MaterialTheme.typography.bodySmall,
                            color = EduMuted
                        )
                    }
                }
            }
        } else {
            BoxWithConstraints(
                modifier = Modifier
                    .widthIn(max = 1120.dp)
                    .fillMaxSize()
            ) {
                val isWide = maxWidth >= EduBreakpoints.TabletMinWidth

                if (isWide) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = EduSpacing.md, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Start pane: Subjects + Books list
                        LazyColumn(
                            modifier = Modifier
                                .weight(0.38f)
                                .fillMaxHeight()
                                .testTag("student_content_master_pane"),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = EduSpacing.xxl)
                        ) {
                            item(key = "master_header") {
                                ContentCatalogHeaderPanel(
                                    booksCount = summary.bookProgress.size,
                                    searchQuery = searchQuery,
                                    onSearchChange = { searchQuery = it },
                                    onOpenGlobalSearch = onOpenGlobalSearch
                                )
                            }
                            if (subjects.size > 1) {
                                item(key = "master_subjects") {
                                    LazyRow(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("student_subject_filter_strip"),
                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        item(key = "sub_all") {
                                            EduPill(
                                                text = "كل المواد (${summary.bookProgress.size})",
                                                active = selectedSubjectKey.isBlank(),
                                                onClick = { selectedSubjectKey = "" },
                                                testTag = "student_subject_filter_all"
                                            )
                                        }
                                        items(
                                            items = subjects,
                                            key = { "sub_${it.canonicalKey}" }
                                        ) { sub ->
                                            val active = selectedSubjectKey.equals(sub.canonicalKey, ignoreCase = true) ||
                                                selectedSubjectKey.equals(sub.filterKey, ignoreCase = true)
                                            EduPill(
                                                text = "${sub.displayName} (${sub.bookCount})",
                                                active = active,
                                                onClick = { selectedSubjectKey = if (active) "" else sub.canonicalKey },
                                                testTag = "student_subject_filter_${sub.canonicalKey}"
                                            )
                                        }
                                    }
                                }
                            }
                            items(
                                items = filteredBooks,
                                key = { "master_book_${it.book.bookKey}" }
                            ) { bp ->
                                ContentBookListTile(
                                    bookProgress = bp,
                                    isSelected = bp.book.bookKey == effectiveSelectedBookKey,
                                    coverPath = bookCoversByKey[bp.book.bookKey] ?: bp.book.coverPath,
                                    workspaceRootPath = workspaceRootPath,
                                    subjectNamesByKey = subjectNamesByKey,
                                    componentsBySubject = componentsBySubject,
                                    onClick = { onSelectBook(bp.book.bookKey) }
                                )
                            }
                        }

                        // Detail pane: Selected Book Units & Lessons
                        val selectedBookSummary = filteredBooks.firstOrNull { it.book.bookKey == effectiveSelectedBookKey }
                        LazyColumn(
                            modifier = Modifier
                                .weight(0.62f)
                                .fillMaxHeight()
                                .testTag("student_content_detail_pane"),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = EduSpacing.xxl)
                        ) {
                            if (selectedBookSummary != null) {
                                item(key = "detail_book_banner") {
                                    SelectedBookContentBanner(
                                        bookProgress = selectedBookSummary,
                                        coverPath = bookCoversByKey[selectedBookSummary.book.bookKey] ?: selectedBookSummary.book.coverPath,
                                        workspaceRootPath = workspaceRootPath,
                                        subjectNamesByKey = subjectNamesByKey,
                                        componentsBySubject = componentsBySubject
                                    )
                                }
                            }
                            if (visibleUnits.isEmpty()) {
                                item(key = "detail_empty_units") {
                                    EmptyFilteredContentCard(
                                        hasSearchQuery = normalizedQuery.isNotBlank(),
                                        onResetSearch = { searchQuery = "" }
                                    )
                                }
                            } else {
                                visibleUnits.forEach { unit ->
                                    item(key = "content_unit_header_${unit.unitKey}") {
                                        ContentUnitHeader(unit = unit)
                                    }
                                    items(
                                        items = unit.nodes,
                                        key = { node -> "content_lesson_${node.lesson.bookKey}_${node.lesson.unitKey}_${node.lesson.lessonKey}" }
                                    ) { node ->
                                        val isLocked = !LessonSequenceGate.isUnlocked(
                                            lesson = node.lesson,
                                            orderedBookLessons = orderedBookLessons,
                                            completedLessonKeys = completedLessonKeys
                                        )
                                        val prevIndex = orderedBookLessons.indexOfFirst {
                                            it.unitKey == node.lesson.unitKey && it.lessonKey == node.lesson.lessonKey
                                        }
                                        val prevTitle = if (prevIndex > 0) orderedBookLessons[prevIndex - 1].title else null
                                        val keyTriple = Triple(node.lesson.bookKey, node.lesson.unitKey, node.lesson.lessonKey)
                                        val lessonPublishedDrafts = publishedStudyDraftsByLesson[keyTriple].orEmpty()
                                        val materialsCount = if (workspaceDrafts.isNotEmpty()) {
                                            lessonPublishedDrafts.size
                                        } else {
                                            node.approvedDraftsCount
                                        }
                                        val hasInteractive = lessonPublishedDrafts.any { it.task == TaskType.INTERACTIVE_LESSON }
                                        val objectivesCount = approvedObjectivesByLesson[keyTriple] ?: 0
                                        ContentLessonCard(
                                            node = node,
                                            isLocked = isLocked,
                                            previousLessonTitle = prevTitle,
                                            materialsCount = materialsCount,
                                            hasInteractiveLesson = hasInteractive,
                                            approvedObjectivesCount = objectivesCount,
                                            lessonQuizPassPercent = lessonQuizPassPercent,
                                            onOpenStudy = { onOpenStudentStudy(node.lesson) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Compact / Mobile: Showcase selector + Units & Lessons
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("student_content_scroll"),
                        contentPadding = PaddingValues(
                            start = EduSpacing.md,
                            end = EduSpacing.md,
                            top = 10.dp,
                            bottom = EduSpacing.xxl
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item(key = "content_header") {
                            ContentCatalogHeaderPanel(
                                booksCount = summary.bookProgress.size,
                                searchQuery = searchQuery,
                                onSearchChange = { searchQuery = it },
                                onOpenGlobalSearch = onOpenGlobalSearch
                            )
                        }

                        item(key = "student_books_showcase") {
                            if (booksStripExpanded) {
                                StudentBooksShowcaseSection(
                                    bookProgress = summary.bookProgress,
                                    bookCoversByKey = bookCoversByKey,
                                    workspaceRootPath = workspaceRootPath,
                                    selectedSubjectKey = selectedSubjectKey,
                                    selectedBookKey = effectiveSelectedBookKey,
                                    subjectNamesByKey = subjectNamesByKey,
                                    componentsBySubject = componentsBySubject,
                                    onSelectSubject = { subjectKey ->
                                        selectedSubjectKey = subjectKey
                                        val matchesStill = filteredBooks.any { it.book.bookKey == selectedBookKey }
                                        if (!matchesStill) {
                                            onSelectBook("")
                                        }
                                    },
                                    onSelectBook = { bookKey -> onSelectBook(bookKey) },
                                    onClearFilters = {
                                        selectedSubjectKey = ""
                                        onSelectBook("")
                                    },
                                    onCollapseShowcase = { booksStripExpanded = false }
                                )
                            } else {
                                val selectedBookTitle = filteredBooks.firstOrNull {
                                    it.book.bookKey == effectiveSelectedBookKey
                                }?.book?.title ?: "كل الكتب (${filteredBooks.size})"
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = EduWhite,
                                    border = BorderStroke(1.dp, EduLine),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("student_content_compact_books_bar")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "الكتاب المحدد",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = EduMuted
                                            )
                                            Text(
                                                text = selectedBookTitle,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = EduInk,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        TextButton(
                                            onClick = { booksStripExpanded = true },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("student_content_toggle_books_button")
                                        ) {
                                            Text(
                                                text = "تغيير الكتاب (${summary.bookProgress.size})",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = EduGreenDark,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (visibleUnits.isEmpty()) {
                            item(key = "mobile_empty_units") {
                                EmptyFilteredContentCard(
                                    hasSearchQuery = normalizedQuery.isNotBlank(),
                                    onResetSearch = { searchQuery = "" }
                                )
                            }
                        } else {
                            visibleUnits.forEach { unit ->
                                item(key = "content_unit_header_${unit.unitKey}") {
                                    ContentUnitHeader(unit = unit)
                                }
                                items(
                                    items = unit.nodes,
                                    key = { node -> "content_lesson_${node.lesson.bookKey}_${node.lesson.unitKey}_${node.lesson.lessonKey}" }
                                ) { node ->
                                    val isLocked = !LessonSequenceGate.isUnlocked(
                                        lesson = node.lesson,
                                        orderedBookLessons = orderedBookLessons,
                                        completedLessonKeys = completedLessonKeys
                                    )
                                    val prevIndex = orderedBookLessons.indexOfFirst {
                                        it.unitKey == node.lesson.unitKey && it.lessonKey == node.lesson.lessonKey
                                    }
                                    val prevTitle = if (prevIndex > 0) orderedBookLessons[prevIndex - 1].title else null
                                    val keyTriple = Triple(node.lesson.bookKey, node.lesson.unitKey, node.lesson.lessonKey)
                                    val lessonPublishedDrafts = publishedStudyDraftsByLesson[keyTriple].orEmpty()
                                    val materialsCount = if (workspaceDrafts.isNotEmpty()) {
                                        lessonPublishedDrafts.size
                                    } else {
                                        node.approvedDraftsCount
                                    }
                                    val hasInteractive = lessonPublishedDrafts.any { it.task == TaskType.INTERACTIVE_LESSON }
                                    val objectivesCount = approvedObjectivesByLesson[keyTriple] ?: 0
                                    ContentLessonCard(
                                        node = node,
                                        isLocked = isLocked,
                                        previousLessonTitle = prevTitle,
                                        materialsCount = materialsCount,
                                        hasInteractiveLesson = hasInteractive,
                                        approvedObjectivesCount = objectivesCount,
                                        lessonQuizPassPercent = lessonQuizPassPercent,
                                        onOpenStudy = { onOpenStudentStudy(node.lesson) }
                                    )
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
private fun ContentCatalogHeaderPanel(
    booksCount: Int,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onOpenGlobalSearch: (() -> Unit)? = null
) {
    EduPanel(
        modifier = Modifier.fillMaxWidth(),
        containerColor = EduWhite,
        borderColor = EduLine
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                contentDescription = null,
                tint = EduGreenDark,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "المحتوى الدراسي والكتب ($booksCount)",
                    style = MaterialTheme.typography.titleMedium,
                    color = EduInk,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "تصفح الكتب والوحدات والدروس المتاحة للدراسة التفاعلية والمراجعة",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduMuted
                )
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            singleLine = true,
            placeholder = { Text("تصفية دروس الكتاب المحدد...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = EduMuted) },
            trailingIcon = {
                if (searchQuery.isNotBlank()) {
                    IconButton(
                        onClick = { onSearchChange("") },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "مسح البحث", tint = EduMuted)
                    }
                }
            },
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = EduBg,
                unfocusedContainerColor = EduBg,
                focusedBorderColor = EduGreen,
                unfocusedBorderColor = EduLine
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("student_content_search_input")
        )
        if (onOpenGlobalSearch != null) {
            TextButton(
                onClick = onOpenGlobalSearch,
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("student_content_open_global_search_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = EduPurple,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "البحث في جميع الكتب والمواد والأسئلة",
                    style = MaterialTheme.typography.labelSmall,
                    color = EduPurple,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ContentBookListTile(
    bookProgress: BookProgressSummary,
    isSelected: Boolean,
    coverPath: String?,
    workspaceRootPath: String?,
    subjectNamesByKey: Map<String, String>,
    componentsBySubject: Map<String, Map<String, String>>,
    onClick: () -> Unit
) {
    val book = bookProgress.book
    val hierarchy = CurriculumDisplayFormatter.bookHierarchySubtitle(
        book = book,
        subjectNamesByKey = subjectNamesByKey,
        componentsBySubject = componentsBySubject
    )
    val shape = RoundedCornerShape(14.dp)
    Surface(
        shape = shape,
        color = if (isSelected) EduMint.copy(alpha = 0.55f) else EduWhite,
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) EduGreen else EduLine),
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag("student_book_card_${book.bookKey}")
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BookCoverImage(
                coverPath = coverPath,
                bookTitle = book.title,
                subjectKey = book.subjectKey,
                workspaceRootPath = workspaceRootPath,
                cornerRadius = 10.dp,
                targetWidthPx = 220,
                modifier = Modifier.size(width = 40.dp, height = 52.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                        color = if (isSelected) EduGreenDark else EduPurple,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${bookProgress.totalLessons} درس • ${bookProgress.completedLessons} مكتمل",
                    style = MaterialTheme.typography.labelSmall,
                    color = EduMuted
                )
            }
        }
    }
}

@Composable
private fun SelectedBookContentBanner(
    bookProgress: BookProgressSummary,
    coverPath: String?,
    workspaceRootPath: String?,
    subjectNamesByKey: Map<String, String>,
    componentsBySubject: Map<String, Map<String, String>>
) {
    val book = bookProgress.book
    val hierarchy = CurriculumDisplayFormatter.bookHierarchySubtitle(
        book = book,
        subjectNamesByKey = subjectNamesByKey,
        componentsBySubject = componentsBySubject
    )
    EduPanel(
        modifier = Modifier.fillMaxWidth(),
        containerColor = EduMint.copy(alpha = 0.4f),
        borderColor = EduGreen.copy(alpha = 0.45f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BookCoverImage(
                coverPath = coverPath,
                bookTitle = book.title,
                subjectKey = book.subjectKey,
                workspaceRootPath = workspaceRootPath,
                cornerRadius = 10.dp,
                targetWidthPx = 220,
                modifier = Modifier.size(width = 42.dp, height = 56.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = book.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = EduInk,
                    fontWeight = FontWeight.Bold
                )
                if (hierarchy.isNotBlank()) {
                    Text(
                        text = hierarchy,
                        style = MaterialTheme.typography.labelSmall,
                        color = EduGreenDark
                    )
                }
                Text(
                    text = "${bookProgress.completedLessons}/${bookProgress.totalLessons} درس مكتمل (${bookProgress.completionPercent}%)",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduMuted
                )
            }
        }
    }
}

@Composable
private fun ContentUnitHeader(unit: LearningUnitPath) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = EduLilac.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, EduPurple.copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("content_unit_header_${unit.unitKey}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = unit.unitTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = EduPurple,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${unit.bookTitle} • ${unit.totalCount} دروس",
                    style = MaterialTheme.typography.labelSmall,
                    color = EduMuted
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (unit.completedCount == unit.totalCount && unit.totalCount > 0) EduMint else EduWhite
            ) {
                Text(
                    text = "${unit.completedCount}/${unit.totalCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (unit.completedCount == unit.totalCount && unit.totalCount > 0) EduGreenDark else EduInk,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ContentLessonCard(
    node: LearningLessonNode,
    isLocked: Boolean,
    previousLessonTitle: String?,
    materialsCount: Int,
    hasInteractiveLesson: Boolean,
    approvedObjectivesCount: Int,
    lessonQuizPassPercent: Int,
    onOpenStudy: () -> Unit
) {
    EduPanel(
        modifier = Modifier
            .fillMaxWidth()
            .let { base ->
                if (isLocked) base.clickable(onClick = onOpenStudy) else base
            }
            .testTag("content_lesson_card_${node.lesson.lessonKey}"),
        containerColor = when {
            isLocked -> EduFieldBg
            node.isCompleted -> EduMint.copy(alpha = 0.35f)
            else -> EduWhite
        },
        borderColor = when {
            isLocked -> EduLine
            node.isCompleted -> EduGreen.copy(alpha = 0.55f)
            else -> EduLine
        },
        accentColor = if (node.isCompleted) EduGreen else if (!isLocked) EduBlue else null
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (node.isCompleted) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "مكتمل",
                            tint = EduGreenDark,
                            modifier = Modifier.size(16.dp)
                        )
                    } else if (isLocked) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = "مقفل",
                            tint = EduMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = node.lesson.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isLocked) EduMuted else EduInk,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = buildString {
                        if (isLocked && !previousLessonTitle.isNullOrBlank()) {
                            append("مقفل — أكمل «$previousLessonTitle» ($lessonQuizPassPercent%+) أولاً")
                        } else if (isLocked) {
                            append("مقفل حتى اجتياز الدروس السابقة")
                        } else {
                            append(node.lesson.unitTitle)
                        }
                        node.lesson.pageRange?.let { append(" • ص $it") }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = EduMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (approvedObjectivesCount > 0 || materialsCount > 0 || node.publishedPackagesCount > 0 || hasInteractiveLesson) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (approvedObjectivesCount > 0) {
                    LessonMetaChip(
                        icon = Icons.Rounded.Flag,
                        label = "أهداف ($approvedObjectivesCount)",
                        tint = EduGreenDark
                    )
                }
                if (hasInteractiveLesson) {
                    LessonMetaChip(
                        icon = Icons.Rounded.AutoAwesome,
                        label = "درس تفاعلي منشور",
                        tint = EduPurple
                    )
                }
                if (materialsCount > 0) {
                    LessonMetaChip(
                        icon = Icons.Rounded.Description,
                        label = "مواد تعليمية ($materialsCount)",
                        tint = EduBlue
                    )
                }
                if (node.publishedPackagesCount > 0) {
                    LessonMetaChip(
                        icon = Icons.Rounded.Code,
                        label = "أنشطة (${node.publishedPackagesCount})",
                        tint = EduPurple
                    )
                }
            }
        }

        Button(
            onClick = onOpenStudy,
            enabled = !isLocked,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = EduGreen,
                contentColor = EduWhite,
                disabledContainerColor = EduBg,
                disabledContentColor = EduMuted
            ),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("content_study_${node.lesson.lessonKey}")
        ) {
            Icon(
                imageVector = if (isLocked) Icons.Outlined.Lock else Icons.Rounded.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = when {
                    isLocked -> "مقفل — أكمل السابق"
                    node.isCompleted -> "مراجعة المحتوى"
                    else -> "فتح المحتوى والدراسة"
                },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun EmptyFilteredContentCard(
    hasSearchQuery: Boolean,
    onResetSearch: () -> Unit
) {
    EduPanel(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (hasSearchQuery) Icons.Rounded.Search else Icons.AutoMirrored.Rounded.MenuBook,
                contentDescription = null,
                tint = EduMuted,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = if (hasSearchQuery) "لا توجد دروس مطابقة لعبارة البحث في هذا الكتاب." else "لا توجد وحدات منشورة في هذا الكتاب بعد.",
                style = MaterialTheme.typography.bodyMedium,
                color = EduMuted
            )
        }
        if (hasSearchQuery) {
            TextButton(
                onClick = onResetSearch,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("عرض كل دروس الكتاب", color = EduGreenDark, fontWeight = FontWeight.Bold)
            }
        }
    }
}
