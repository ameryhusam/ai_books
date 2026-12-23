package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Preview
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import com.example.R
import com.example.data.workspace.LessonSourcePageRangeResolver
import com.example.domain.curriculum.CurriculumDisplayFormatter
import com.example.domain.curriculum.SubjectCatalogNormalizer
import com.example.model.BookContentProgressSummary
import com.example.model.BookRef
import com.example.model.ImportedWorkspace
import com.example.model.LessonContentReadiness
import com.example.model.LessonRef
import com.example.model.LibraryPartFilter
import com.example.ui.StudioGenerationMode
import com.example.ui.theme.EduAmberWarning
import com.example.ui.theme.EduAmberWarningBg
import com.example.ui.theme.EduBg
import com.example.ui.theme.EduBlue
import com.example.ui.theme.EduFieldBg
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
import com.example.ui.theme.EduWhite

private data class LibraryUnitBranch(
    val unitKey: String,
    val unitTitle: String,
    val partKey: String?,
    val sortOrder: Int,
    val lessons: List<LessonRef>,
    val readinessPercent: Int
)

private data class LibraryBookBranch(
    val book: BookRef,
    val summary: BookContentProgressSummary?,
    val units: List<LibraryUnitBranch>,
    val matchingLessonsCount: Int
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryBookTreeView(
    workspace: ImportedWorkspace?,
    selectedBookKey: String,
    selectedLesson: LessonRef?,
    bookContentProgress: List<BookContentProgressSummary>,
    lessonReadiness: Map<Triple<String, String, String>, LessonContentReadiness>,
    onSelectBook: (String) -> Unit,
    onPreviewBookCover: (BookRef) -> Unit,
    onOpenLessonInStudio: (LessonRef) -> Unit,
    onOpenBookInStudio: (String, StudioGenerationMode) -> Unit = { _, _ -> },
    onDeleteBook: ((BookRef) -> Unit)? = null,
    onOpenStudentStudy: (LessonRef) -> Unit,
    onPreviewPdf: (String, String, String?) -> Unit,
    modifier: Modifier = Modifier,
    curriculumGrades: Map<String, String> = emptyMap(),
    curriculumSubjects: Map<String, String> = emptyMap(),
    curriculumTerms: Map<String, String> = emptyMap(),
    curriculumComponentsBySubject: Map<String, Map<String, String>> = emptyMap(),
    archiveRootIsLocal: Boolean = true,
    isAdmin: Boolean = true,
    onEditBookIndex: ((BookRef) -> Unit)? = null,
    onOpenBookArchive: ((BookRef) -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedSubjectKey by remember(workspace?.workspaceId) { mutableStateOf("") }
    var selectedTermOrComp by remember(workspace?.workspaceId) { mutableStateOf("") }
    var partFilter by remember { mutableStateOf(LibraryPartFilter.ALL) }
    var pendingDeleteBook by remember { mutableStateOf<BookRef?>(null) }
    var expandedBookKeys by remember(workspace?.workspaceId) {
        mutableStateOf(
            setOfNotNull(
                selectedBookKey.takeIf { it.isNotBlank() }
                    ?: workspace?.books?.firstOrNull()?.bookKey
            )
        )
    }
    var expandedUnitIds by remember(workspace?.workspaceId) {
        mutableStateOf(emptySet<String>())
    }

    val summaryByBook = remember(bookContentProgress) {
        bookContentProgress.associateBy { it.book.bookKey }
    }
    val subjectOptions = remember(workspace?.books, curriculumSubjects) {
        SubjectCatalogNormalizer.deduplicateSubjects(workspace?.books.orEmpty(), curriculumSubjects)
    }
    val termOrComponentOptions = remember(workspace?.books, curriculumTerms, curriculumComponentsBySubject) {
        val books = workspace?.books.orEmpty()
        val opts = mutableListOf<EduDropdownOption<String>>()
        opts += EduDropdownOption("", "كل الفصول والأقسام", count = books.size, testTag = "library_term_comp_all")
        val termKeys = books.mapNotNull { it.termKey?.trim()?.uppercase()?.takeIf(String::isNotBlank) }.distinct().sorted()
        termKeys.forEach { termKey ->
            val count = books.count { it.termKey.equals(termKey, ignoreCase = true) }
            val label = curriculumTerms[termKey] ?: CurriculumDisplayFormatter.termDisplayName(termKey, curriculumTerms, null, null) ?: termKey
            opts += EduDropdownOption("TERM:$termKey", label, count = count, testTag = "library_term_filter_$termKey")
        }
        val partKeys = books.mapNotNull { it.partKey?.trim()?.uppercase()?.takeIf(String::isNotBlank) }.distinct().sorted()
        partKeys.forEach { partKey ->
            val count = books.count { it.partKey.equals(partKey, ignoreCase = true) }
            val label = CurriculumDisplayFormatter.partDisplayName(partKey, null) ?: partKey
            opts += EduDropdownOption("PART:$partKey", label, count = count, testTag = "library_part_key_filter_$partKey")
        }
        val compKeys = books.mapNotNull { it.componentKey?.trim()?.uppercase()?.takeIf(String::isNotBlank) }.distinct().sorted()
        compKeys.forEach { compKey ->
            val count = books.count { it.componentKey.equals(compKey, ignoreCase = true) }
            val resolvedName = books.firstOrNull { it.componentKey.equals(compKey, ignoreCase = true) }?.let { b ->
                val subKey = SubjectCatalogNormalizer.normalizeKey(b.subjectKey)
                curriculumComponentsBySubject[subKey]?.get(compKey)
            } ?: compKey
            opts += EduDropdownOption("COMP:$compKey", resolvedName, count = count, testTag = "library_comp_filter_$compKey")
        }
        opts
    }
    val localizedGrade = remember(workspace?.gradeKey, workspace?.title, curriculumGrades) {
        if (workspace == null) "" else CurriculumDisplayFormatter.gradeDisplayName(
            gradeKey = workspace.gradeKey,
            gradeNamesByKey = curriculumGrades,
            fallbackTitle = workspace.title
        )
    }

    val treeBranches = remember(
        workspace,
        searchQuery,
        selectedSubjectKey,
        selectedTermOrComp,
        partFilter,
        summaryByBook,
        lessonReadiness,
        curriculumSubjects,
        curriculumTerms,
        curriculumComponentsBySubject,
        localizedGrade
    ) {
        if (workspace == null) return@remember emptyList()
        val q = searchQuery.trim()
        val unitMetadataByKey = workspace.units.associateBy { it.bookKey to it.unitKey }
        val lessonsByBook = workspace.lessons.groupBy { it.bookKey }

        workspace.books.mapNotNull { book ->
            if (!SubjectCatalogNormalizer.matchesSubject(book, selectedSubjectKey, curriculumSubjects)) {
                return@mapNotNull null
            }
            if (selectedTermOrComp.isNotBlank()) {
                val matchesTermOrComp = when {
                    selectedTermOrComp.startsWith("TERM:") ->
                        book.termKey.equals(selectedTermOrComp.removePrefix("TERM:"), ignoreCase = true)
                    selectedTermOrComp.startsWith("PART:") ->
                        book.partKey.equals(selectedTermOrComp.removePrefix("PART:"), ignoreCase = true)
                    selectedTermOrComp.startsWith("COMP:") ->
                        book.componentKey.equals(selectedTermOrComp.removePrefix("COMP:"), ignoreCase = true)
                    else -> true
                }
                if (!matchesTermOrComp) return@mapNotNull null
            }
            val bookNeedsReview = book.requiresReview || !book.approvalStatus.equals("APPROVED", ignoreCase = true)
            val normSubKey = SubjectCatalogNormalizer.normalizeKey(book.subjectKey)
            val normCompKey = book.componentKey?.trim()?.uppercase().orEmpty()
            val compDisplayName = curriculumComponentsBySubject[normSubKey]?.get(normCompKey).orEmpty()
            val termDisplayName = book.termKey?.let { curriculumTerms[it.uppercase()] }.orEmpty()
            val bookMatchesQuery = q.isEmpty() ||
                book.title.contains(q, ignoreCase = true) ||
                (book.subjectName?.contains(q, ignoreCase = true) == true) ||
                book.editionKey.contains(q, ignoreCase = true) ||
                (book.componentKey?.contains(q, ignoreCase = true) == true) ||
                compDisplayName.contains(q, ignoreCase = true) ||
                (book.partKey?.contains(q, ignoreCase = true) == true) ||
                (book.termKey?.contains(q, ignoreCase = true) == true) ||
                termDisplayName.contains(q, ignoreCase = true) ||
                localizedGrade.contains(q, ignoreCase = true)

            val rawLessons = lessonsByBook[book.bookKey].orEmpty()
            val matchingLessons = rawLessons.filter { lesson ->
                val readiness = lessonReadiness[Triple(lesson.bookKey, lesson.unitKey, lesson.lessonKey)]
                val lessonNeedsReview = readiness != null && (
                    readiness.draftsCount > readiness.approvedDraftsCount ||
                        readiness.bookQuestionsCount > readiness.reviewedBookQuestionsCount ||
                        readiness.aiQuestionsCount > readiness.reviewedAiQuestionsCount
                    )
                val matchesPart = when (partFilter) {
                    LibraryPartFilter.ALL -> true
                    LibraryPartFilter.P01 -> lesson.partKey.equals("P01", ignoreCase = true)
                    LibraryPartFilter.P02 -> lesson.partKey.equals("P02", ignoreCase = true)
                    LibraryPartFilter.WITH_IMAGES -> LessonSourcePageRangeResolver.resolve(book.schemaVersion, lesson) != null
                    LibraryPartFilter.NEEDS_COMPLETION -> (readiness?.readinessPercent ?: 0) < 100
                    LibraryPartFilter.NEEDS_REVIEW -> bookNeedsReview || lessonNeedsReview
                }
                val matchesQuery = bookMatchesQuery ||
                    lesson.title.contains(q, ignoreCase = true) ||
                    lesson.unitTitle.contains(q, ignoreCase = true) ||
                    lesson.lessonKey.contains(q, ignoreCase = true)
                matchesPart && matchesQuery
            }

            if ((q.isNotEmpty() || partFilter != LibraryPartFilter.ALL) && matchingLessons.isEmpty()) {
                val bookLevelOnlyMatch = partFilter == LibraryPartFilter.NEEDS_REVIEW && bookNeedsReview && bookMatchesQuery
                if (!bookLevelOnlyMatch) {
                    return@mapNotNull null
                }
            }

            val units = matchingLessons
                .groupBy { it.unitKey }
                .map { (unitKey, unitLessons) ->
                    val unitMeta = unitMetadataByKey[book.bookKey to unitKey]
                    val sortedLessons = unitLessons.sortedWith(
                        compareBy<LessonRef> { it.sortOrder }.thenBy { it.lessonKey }
                    )
                    val readinessVals = sortedLessons.map { l ->
                        lessonReadiness[Triple(l.bookKey, l.unitKey, l.lessonKey)]?.readinessPercent ?: 0
                    }
                    val unitPercent = if (readinessVals.isEmpty()) 0 else readinessVals.average().toInt()
                    LibraryUnitBranch(
                        unitKey = unitKey,
                        unitTitle = unitMeta?.title?.takeIf { it.isNotBlank() }
                            ?: sortedLessons.firstOrNull()?.unitTitle.orEmpty().ifBlank { unitKey },
                        partKey = unitMeta?.partKey ?: sortedLessons.firstOrNull()?.partKey,
                        sortOrder = unitMeta?.sortOrder ?: Int.MAX_VALUE,
                        lessons = sortedLessons,
                        readinessPercent = unitPercent
                    )
                }
                .sortedWith(compareBy<LibraryUnitBranch> { it.sortOrder }.thenBy { it.unitKey })

            LibraryBookBranch(
                book = book,
                summary = summaryByBook[book.bookKey],
                units = units,
                matchingLessonsCount = matchingLessons.size
            )
        }
    }

    val groupedBySubject = remember(treeBranches, curriculumSubjects) {
        treeBranches
            .groupBy { SubjectCatalogNormalizer.canonicalSubjectId(it.book, curriculumSubjects) }
            .mapValues { (_, list) ->
                list.sortedWith(
                    compareBy<LibraryBookBranch> { it.book.termKey.orEmpty() }
                        .thenBy { it.book.partKey.orEmpty() }
                        .thenBy { it.book.componentKey.orEmpty() }
                        .thenBy { it.book.editionKey.orEmpty() }
                        .thenBy { it.book.title }
                )
            }
    }

    // Auto-expand matching books & units when search or filter is active.
    val isFiltering = searchQuery.isNotBlank() ||
        selectedSubjectKey.isNotBlank() ||
        selectedTermOrComp.isNotBlank() ||
        partFilter != LibraryPartFilter.ALL
    LaunchedEffect(isFiltering, treeBranches) {
        if (isFiltering && treeBranches.isNotEmpty()) {
            expandedBookKeys = treeBranches.map { it.book.bookKey }.toSet()
            expandedUnitIds = treeBranches.flatMap { branch ->
                branch.units.map { "${branch.book.bookKey}::${it.unitKey}" }
            }.toSet()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("library_book_tree_view"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        EduPanel(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.library_tree_heading),
                        style = MaterialTheme.typography.titleMedium,
                        color = EduInk,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "فهرس شجري منظم: الكتاب ← الوحدة ← الدروس وحالة جاهزية المحتوى.",
                        style = MaterialTheme.typography.bodySmall,
                        color = EduMuted
                    )
                }
                if (treeBranches.isNotEmpty()) {
                    val allUnitIds = remember(treeBranches) {
                        treeBranches.flatMap { b ->
                            b.units.map { "${b.book.bookKey}::${it.unitKey}" }
                        }.toSet()
                    }
                    val allExpanded = expandedBookKeys.size >= treeBranches.size &&
                        expandedUnitIds.size >= allUnitIds.size
                    TextButton(
                        onClick = {
                            if (allExpanded) {
                                expandedBookKeys = emptySet()
                                expandedUnitIds = emptySet()
                            } else {
                                expandedBookKeys = treeBranches.map { it.book.bookKey }.toSet()
                                expandedUnitIds = allUnitIds
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("tree_toggle_expand_all_button")
                    ) {
                        Icon(
                            imageVector = if (allExpanded) Icons.Rounded.UnfoldLess else Icons.Rounded.UnfoldMore,
                            contentDescription = if (allExpanded) "طي الكل" else "توسيع الكل",
                            tint = EduGreenDark,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (allExpanded) "طي الكل" else "توسيع الكل",
                            style = MaterialTheme.typography.labelMedium,
                            color = EduGreenDark,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (workspace != null && workspace.books.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("library_subject_filter_strip"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (subjectOptions.size > 1 || workspace.lessons.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (subjectOptions.size > 1) {
                                val subjectDropdownOptions = remember(subjectOptions, workspace.books.size) {
                                    buildList {
                                        add(
                                            EduDropdownOption(
                                                value = "",
                                                label = "كل المواد",
                                                count = workspace.books.size,
                                                testTag = "library_subject_filter_all"
                                            )
                                        )
                                        subjectOptions.forEach { subject ->
                                            add(
                                                EduDropdownOption(
                                                    value = subject.canonicalKey,
                                                    label = subject.displayName,
                                                    count = subject.bookCount,
                                                    testTag = "library_subject_filter_${subject.canonicalKey}"
                                                )
                                            )
                                        }
                                    }
                                }
                                EduOrderedFilterDropdown(
                                    label = "المادة",
                                    options = subjectDropdownOptions,
                                    selectedValue = selectedSubjectKey,
                                    onSelect = { selectedSubjectKey = it },
                                    activeHighlight = selectedSubjectKey.isNotBlank(),
                                    modifier = Modifier.weight(1f),
                                    testTag = "library_subject_dropdown"
                                )
                            }
                            if (workspace.lessons.isNotEmpty()) {
                                val partDropdownOptions = remember {
                                    LibraryPartFilter.entries.map { filter ->
                                        EduDropdownOption(
                                            value = filter,
                                            label = filter.labelAr,
                                            testTag = "library_filter_${filter.name.lowercase()}"
                                        )
                                    }
                                }
                                EduOrderedFilterDropdown(
                                    label = "الحالة والجاهزية",
                                    options = partDropdownOptions,
                                    selectedValue = partFilter,
                                    onSelect = { partFilter = it },
                                    activeHighlight = partFilter != LibraryPartFilter.ALL,
                                    modifier = Modifier.weight(1f),
                                    testTag = "library_part_dropdown"
                                )
                            }
                        }
                    }
                    if (termOrComponentOptions.size > 1) {
                        EduOrderedFilterDropdown(
                            label = "الفصل والقسم",
                            options = termOrComponentOptions,
                            selectedValue = selectedTermOrComp,
                            onSelect = { selectedTermOrComp = it },
                            activeHighlight = selectedTermOrComp.isNotBlank(),
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "library_term_component_dropdown"
                        )
                    }
                }
            if (isAdmin && !archiveRootIsLocal) {
                Text(
                    text = "تعديل الفهرس والأرشيف متاح للمجلدات المحلية فقط (المساحة الحالية عبر SAF للقراءة/العرض).",
                    style = MaterialTheme.typography.labelSmall,
                    color = EduAmberWarning,
                    modifier = Modifier.testTag("library_saf_archive_notice")
                )
            }
            if (workspace.lessons.isNotEmpty()) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        leadingIcon = {
                            Icon(imageVector = Icons.Rounded.Search, contentDescription = null, tint = EduMuted)
                        },
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("library_lesson_search_clear")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "مسح البحث",
                                        tint = EduMuted
                                    )
                                }
                            }
                        } else null,
                        placeholder = {
                            Text("ابحث عن كتاب أو وحدة أو درس...", style = MaterialTheme.typography.bodyMedium, color = EduMuted)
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
                            .testTag("library_lesson_search")
                    )
                }
            }
        }

        if (workspace == null || workspace.books.isEmpty()) {
            EduPanel(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FolderZip,
                        contentDescription = null,
                        tint = EduGreen,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = stringResource(R.string.empty_books_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = EduMuted
                    )
                }
            }
        } else if (treeBranches.isEmpty()) {
            EduPanel(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "لا توجد كتب أو دروس مطابقة للتصفية الحالية.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = EduMuted
                    )
                    OutlinedButton(
                        onClick = {
                            searchQuery = ""
                            selectedSubjectKey = ""
                            selectedTermOrComp = ""
                            partFilter = LibraryPartFilter.ALL
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, EduGreen),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("إعادة ضبط التصفية", color = EduGreenDark)
                    }
                }
            }
        } else {
            groupedBySubject.forEach { (subjectKey, subjectBranches) ->
                val subjectTitle = subjectBranches.firstOrNull()?.book?.let {
                    SubjectCatalogNormalizer.resolveDisplayName(it.subjectKey, it.subjectName, curriculumSubjects)
                } ?: subjectKey
                val localizedGrade = CurriculumDisplayFormatter.gradeDisplayName(
                    gradeKey = workspace.gradeKey,
                    gradeNamesByKey = curriculumGrades,
                    fallbackTitle = workspace.title
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EduMint.copy(alpha = 0.48f),
                    border = BorderStroke(1.dp, EduGreen.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("library_subject_group_$subjectKey")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                contentDescription = null,
                                tint = EduGreenDark,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "$subjectTitle • $localizedGrade",
                                style = MaterialTheme.typography.titleSmall,
                                color = EduGreenDark,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = EduWhite
                        ) {
                            Text(
                                text = "${subjectBranches.size} كتاب",
                                style = MaterialTheme.typography.labelSmall,
                                color = EduInk,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                subjectBranches.forEach { branch ->
                val book = branch.book
                val isBookExpanded = book.bookKey in expandedBookKeys
                val isBookSelected = selectedBookKey == book.bookKey
                val readinessPercent = branch.summary?.readinessPercent ?: 0

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tree_book_node_${book.bookKey}"),
                    shape = RoundedCornerShape(16.dp),
                    color = if (isBookSelected) EduMint.copy(alpha = 0.25f) else EduWhite,
                    border = BorderStroke(1.2.dp, if (isBookExpanded || isBookSelected) EduGreen else EduLine)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Level 1: Book Node
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectBook(book.bookKey)
                                    expandedBookKeys = if (isBookExpanded) {
                                        expandedBookKeys - book.bookKey
                                    } else {
                                        expandedBookKeys + book.bookKey
                                    }
                                }
                                .padding(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BookCoverImage(
                                coverPath = book.coverPath,
                                bookTitle = book.title,
                                subjectKey = book.subjectKey,
                                workspaceRootPath = workspace.rootPath,
                                cornerRadius = 12.dp,
                                targetWidthPx = 280,
                                modifier = Modifier
                                    .size(width = 72.dp, height = 100.dp)
                                    .clickable { onPreviewBookCover(book) }
                                    .semantics { contentDescription = "معاينة غلاف ${book.title}" }
                                    .testTag("book_cover_${book.bookKey}")
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = book.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = EduInk,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Surface(shape = RoundedCornerShape(8.dp), color = EduLilac) {
                                        Text(
                                            text = "جاهزية $readinessPercent%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EduPurple,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            expandedBookKeys = if (isBookExpanded) {
                                                expandedBookKeys - book.bookKey
                                            } else {
                                                expandedBookKeys + book.bookKey
                                            }
                                        },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("tree_book_expand_${book.bookKey}")
                                    ) {
                                        Icon(
                                            imageVector = if (isBookExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                            contentDescription = if (isBookExpanded) "طي وحدات الكتاب" else "فتح وحدات الكتاب",
                                            tint = EduGreenDark
                                        )
                                    }
                                }
                                Text(
                                    text = "${branch.units.size} وحدة • ${branch.matchingLessonsCount} درس",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val animatedReadiness by animateFloatAsState(
                                    targetValue = (readinessPercent / 100f).coerceIn(0f, 1f),
                                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    label = "book_readiness_${book.bookKey}"
                                )
                                LinearProgressIndicator(
                                    progress = { animatedReadiness },
                                    color = EduPurple,
                                    trackColor = EduBg,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    val needsReview = book.requiresReview || !book.approvalStatus.equals("APPROVED", ignoreCase = true)
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (needsReview) EduAmberWarningBg else EduMint
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (needsReview) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = if (needsReview) EduAmberWarning else EduGreenDark,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = if (needsReview) "يحتاج مراجعة" else "فهرس معتمد",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (needsReview) EduAmberWarning else EduGreenDark,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    val termBadgeLabel = if (!book.termKey.isNullOrBlank()) {
                                        CurriculumDisplayFormatter.termDisplayName(
                                            termKey = book.termKey,
                                            termNamesByKey = curriculumTerms,
                                            partKey = null,
                                            sourceLayout = null
                                        )
                                    } else null
                                    if (!termBadgeLabel.isNullOrBlank()) {
                                        Surface(shape = RoundedCornerShape(8.dp), color = EduFieldBg) {
                                            Text(
                                                text = termBadgeLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    val partBadgeLabel = CurriculumDisplayFormatter.partDisplayName(
                                        partKey = book.partKey,
                                        sourceLayout = book.sourceLayout
                                    )
                                    if (!partBadgeLabel.isNullOrBlank() && partBadgeLabel != termBadgeLabel) {
                                        Surface(shape = RoundedCornerShape(8.dp), color = EduFieldBg) {
                                            Text(
                                                text = partBadgeLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = EduMuted,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    val normSubjectKey = SubjectCatalogNormalizer.normalizeKey(book.subjectKey)
                                    val normCompKey = book.componentKey?.trim()?.uppercase().orEmpty()
                                    val catalogComponentName = curriculumComponentsBySubject[normSubjectKey]?.get(normCompKey)
                                        ?: curriculumComponentsBySubject.entries
                                            .firstOrNull { it.key.trim().equals(normSubjectKey, ignoreCase = true) }
                                            ?.value?.entries
                                            ?.firstOrNull { it.key.trim().equals(normCompKey, ignoreCase = true) }
                                            ?.value
                                    val componentBadgeLabel = catalogComponentName?.trim()?.takeIf { it.isNotEmpty() }
                                        ?: normCompKey.takeIf { it.isNotBlank() }
                                    if (!componentBadgeLabel.isNullOrBlank()) {
                                        Surface(shape = RoundedCornerShape(8.dp), color = EduFieldBg) {
                                            Text(
                                                text = componentBadgeLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = EduPurple,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    if (!book.editionKey.isNullOrBlank()) {
                                        Surface(shape = RoundedCornerShape(8.dp), color = EduFieldBg) {
                                            Text(
                                                text = "طبعة ${book.editionKey}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = EduMuted,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Always-accessible secondary book row (Cover preview, Index/Archive, PDF source preview, Delete)
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onPreviewBookCover(book) },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, EduLine),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("book_preview_cover_${book.bookKey}")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Preview,
                                    contentDescription = "معاينة غلاف الكتاب",
                                    tint = EduGreenDark,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("الغلاف", style = MaterialTheme.typography.labelSmall, color = EduGreenDark)
                            }
                            val hasSourceArchive = !book.sourceSha256.isNullOrBlank() && book.totalPdfPages >= 2
                            if (branch.matchingLessonsCount > 0 && hasSourceArchive && onEditBookIndex != null) {
                                OutlinedButton(
                                    onClick = { onEditBookIndex(book) },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, EduGreen.copy(alpha = 0.45f)),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("book_edit_index_${book.bookKey}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = "تعديل فهرس الكتاب",
                                        tint = EduGreenDark,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("تعديل الفهرس", style = MaterialTheme.typography.labelSmall, color = EduGreenDark)
                                }
                            } else if (branch.matchingLessonsCount == 0 && hasSourceArchive && onOpenBookArchive != null) {
                                OutlinedButton(
                                    onClick = {
                                        onSelectBook(book.bookKey)
                                        onOpenBookArchive(book)
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, EduOrange.copy(alpha = 0.65f)),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("book_archive_shortcut_${book.bookKey}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FolderOpen,
                                        contentDescription = "استعراض الأرشيف وتحديد الفهرس",
                                        tint = EduOrange,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("تحديد الفهرس من الأرشيف", style = MaterialTheme.typography.labelSmall, color = EduInk)
                                }
                            }
                            book.sourcePdfPath?.let { pdf ->
                                OutlinedButton(
                                    onClick = {
                                        val subjectLabel = CurriculumDisplayFormatter.subjectDisplayName(
                                            subjectKey = book.subjectKey,
                                            declaredName = book.subjectName,
                                            subjectNamesByKey = curriculumSubjects
                                        )
                                        onPreviewPdf(
                                            pdf,
                                            book.title,
                                            "$subjectLabel • صفحات الكتاب"
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, EduPurple.copy(alpha = 0.45f)),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Text("صفحات الكتاب", style = MaterialTheme.typography.labelSmall, color = EduPurple)
                                }
                            }
                            if (onDeleteBook != null) {
                                IconButton(
                                    onClick = { pendingDeleteBook = book },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("book_delete_${book.bookKey}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "حذف الكتاب من المكتبة",
                                        tint = EduRed,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }

                        // Direct Book -> Studio Authoring Actions (non-duplicated single handoff)
                        if ((isBookExpanded || isBookSelected) && branch.matchingLessonsCount > 0) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Button(
                                    onClick = {
                                        // Navigation is the primary action; optional haptics must never block it.
                                        onOpenBookInStudio(book.bookKey, StudioGenerationMode.SINGLE_LESSON)
                                        runCatching {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = EduGreen,
                                        contentColor = EduWhite
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("book_open_studio_${book.bookKey}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = if (readinessPercent < 100) "فتح الدرس الناقص في الاستوديو" else "فتح في الاستوديو",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        // Navigation is the primary action; optional haptics must never block it.
                                        onOpenBookInStudio(book.bookKey, StudioGenerationMode.BULK_QUESTIONS)
                                        runCatching {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, EduPurple.copy(alpha = 0.55f)),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("book_bulk_questions_${book.bookKey}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Quiz,
                                        contentDescription = null,
                                        tint = EduPurple,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "توليد أسئلة الكتاب",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EduPurple,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (readinessPercent < 100) {
                                    OutlinedButton(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onOpenBookInStudio(book.bookKey, StudioGenerationMode.BULK_FULL_CONTENT)
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, EduGreenDark.copy(alpha = 0.5f)),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("book_bulk_full_${book.bookKey}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = EduGreenDark,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = "استكمال كامل المحتوى",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = EduGreenDark,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                        // Level 2: Units inside Book
                        AnimatedVisibility(
                            visible = isBookExpanded,
                            enter = expandVertically(),
                            exit = shrinkVertically()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (branch.units.isEmpty()) {
                                    Text(
                                        text = "لا توجد وحدات أو دروس مفهرسة لهذا الكتاب بعد.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = EduMuted,
                                        modifier = Modifier.padding(vertical = 4.dp)
                                    )
                                } else {
                                    branch.units.forEach { unit ->
                                        val unitNodeId = "${book.bookKey}::${unit.unitKey}"
                                        val isUnitExpanded = unitNodeId in expandedUnitIds
                                        Surface(
                                            shape = RoundedCornerShape(13.dp),
                                            color = EduFieldBg,
                                            border = BorderStroke(
                                                1.dp,
                                                if (isUnitExpanded) EduPurple.copy(alpha = 0.45f) else EduLine
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("tree_unit_node_${book.bookKey}_${unit.unitKey}")
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .minimumInteractiveComponentSize()
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .clickable {
                                                            expandedUnitIds = if (isUnitExpanded) {
                                                                expandedUnitIds - unitNodeId
                                                            } else {
                                                                expandedUnitIds + unitNodeId
                                                            }
                                                        }
                                                        .padding(2.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Folder,
                                                        contentDescription = null,
                                                        tint = EduPurple,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = unit.unitTitle,
                                                            style = MaterialTheme.typography.titleSmall,
                                                            color = EduInk,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                        Text(
                                                            text = buildString {
                                                                append("${unit.lessons.size} درس")
                                                                val localizedPart = CurriculumDisplayFormatter.shortPartLabel(unit.partKey)
                                                                if (!localizedPart.isNullOrBlank()) {
                                                                    append(" • $localizedPart")
                                                                }
                                                                append(" • جاهزية ${unit.readinessPercent}%")
                                                            },
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = EduMuted
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = {
                                                            expandedUnitIds = if (isUnitExpanded) {
                                                                expandedUnitIds - unitNodeId
                                                            } else {
                                                                expandedUnitIds + unitNodeId
                                                            }
                                                        },
                                                        modifier = Modifier
                                                            .minimumInteractiveComponentSize()
                                                            .testTag("tree_unit_expand_${book.bookKey}_${unit.unitKey}")
                                                    ) {
                                                        Icon(
                                                            imageVector = if (isUnitExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                                            contentDescription = if (isUnitExpanded) "طي دروس الوحدة" else "عرض دروس الوحدة",
                                                            tint = EduPurple
                                                        )
                                                    }
                                                }

                                                // Level 3: Lessons inside Unit
                                                AnimatedVisibility(
                                                    visible = isUnitExpanded,
                                                    enter = expandVertically(),
                                                    exit = shrinkVertically()
                                                ) {
                                                    Column(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(start = 10.dp),
                                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        unit.lessons.forEachIndexed { lessonIndex, lesson ->
                                                            val readiness = lessonReadiness[
                                                                Triple(lesson.bookKey, lesson.unitKey, lesson.lessonKey)
                                                            ]
                                                            val resolvedPageRange = LessonSourcePageRangeResolver.resolve(book.schemaVersion, lesson)
                                                            TreeLessonLeafRow(
                                                                lesson = lesson,
                                                                lessonNumber = lessonIndex + 1,
                                                                bookSchemaVersion = book.schemaVersion,
                                                                readiness = readiness,
                                                                isSelected = selectedLesson?.bookKey == lesson.bookKey &&
                                                                    selectedLesson.unitKey == lesson.unitKey &&
                                                                    selectedLesson.lessonKey == lesson.lessonKey,
                                                                onOpenInStudio = { onOpenLessonInStudio(lesson) },
                                                                onOpenStudentStudy = { onOpenStudentStudy(lesson) },
                                                                onPreviewPdf = if (resolvedPageRange != null) {
                                                                    { onOpenStudentStudy(lesson) }
                                                                } else null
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
                    }
                }
            }
            }
        }
    }

    pendingDeleteBook?.let { targetBook ->
        AlertDialog(
            onDismissRequest = { pendingDeleteBook = null },
            containerColor = EduWhite,
            title = {
                Text("حذف كتاب «${targetBook.title}»؟", style = MaterialTheme.typography.titleMedium, color = EduInk)
            },
            text = {
                Text(
                    text = "سيتم حذف فهرس هذا الكتاب ودروسه ومسوداته وأسئلته من قاعدة البيانات المحلية دون التأثير على بقية كتب الصف.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = EduInk
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val bookToDelete = targetBook
                        pendingDeleteBook = null
                        onDeleteBook?.invoke(bookToDelete)
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("confirm_delete_book_button")
                ) {
                    Text("حذف الكتاب", color = EduRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDeleteBook = null },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("إلغاء", color = EduMuted)
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TreeLessonLeafRow(
    lesson: LessonRef,
    lessonNumber: Int = 1,
    bookSchemaVersion: String? = null,
    readiness: LessonContentReadiness?,
    isSelected: Boolean,
    onOpenInStudio: () -> Unit,
    onOpenStudentStudy: () -> Unit,
    onPreviewPdf: (() -> Unit)?
) {
    val shape = RoundedCornerShape(12.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("lesson_card_${lesson.lessonKey}")
            .clip(shape)
            .clickable(onClick = onOpenInStudio),
        shape = shape,
        color = if (isSelected) EduMint else EduWhite,
        border = BorderStroke(1.dp, if (isSelected) EduGreen else EduLine)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier.size(34.dp),
                    shape = RoundedCornerShape(9.dp),
                    color = EduLilac
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "$lessonNumber",
                            style = MaterialTheme.typography.labelMedium,
                            color = EduPurple,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 3.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = lesson.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = EduInk,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = remember(bookSchemaVersion, lesson, readiness?.readinessPercent) {
                        val resolvedRange = LessonSourcePageRangeResolver.resolve(bookSchemaVersion, lesson)
                        val pageLabel = lesson.pageRange?.takeIf { it.isNotBlank() }
                            ?: lesson.printedPageRange?.takeIf { it.isNotBlank() }
                            ?: resolvedRange?.let { "${it.start}-${it.end}" }
                        buildString {
                            val localizedPart = CurriculumDisplayFormatter.shortPartLabel(lesson.partKey)
                            if (!localizedPart.isNullOrBlank()) append(localizedPart)
                            if (!pageLabel.isNullOrBlank()) {
                                if (isNotEmpty()) append(" • ")
                                append("ص $pageLabel")
                            }
                            if (isNotEmpty()) append(" • ")
                            append("جاهزية ${readiness?.readinessPercent ?: 0}%")
                        }
                    }
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = EduMuted
                    )
                }
                if (onPreviewPdf != null) {
                    IconButton(
                        onClick = onPreviewPdf,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("lesson_pdf_${lesson.lessonKey}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Image,
                            contentDescription = "عرض صفحات الدرس",
                            tint = EduPurple,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onOpenStudentStudy,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("lesson_student_preview_${lesson.lessonKey}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.School,
                        contentDescription = "معاينة وضع الطالب",
                        tint = EduGreenDark,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(
                    onClick = onOpenInStudio,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("lesson_studio_${lesson.lessonKey}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "فتح الدرس في الاستوديو",
                        tint = EduInk,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (readiness != null) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ReadinessMicroBadge(
                        label = "نص",
                        ready = readiness.hasLessonText,
                        activeColor = EduBlue
                    )
                    ReadinessMicroBadge(
                        label = "شرح",
                        ready = readiness.hasApprovedExplanation,
                        activeColor = EduGreenDark
                    )
                    ReadinessMicroBadge(
                        label = "تفاعلي",
                        ready = readiness.hasInteractiveLesson,
                        activeColor = EduPurple
                    )
                    ReadinessMicroBadge(
                        label = "أسئلة كتاب (${readiness.reviewedBookQuestionsCount})",
                        ready = readiness.reviewedBookQuestionsCount > 0,
                        activeColor = EduGreenDark
                    )
                    ReadinessMicroBadge(
                        label = "أسئلة AI (${readiness.reviewedAiQuestionsCount})",
                        ready = readiness.reviewedAiQuestionsCount > 0,
                        activeColor = EduOrange
                    )
                    ReadinessMicroBadge(
                        label = "اجتياز (${readiness.lessonPassQuizQuestionsCount})",
                        ready = readiness.lessonPassQuizQuestionsCount > 0,
                        activeColor = EduGreen
                    )
                }
            }
        }
    }
}

@Composable
private fun ReadinessMicroBadge(
    label: String,
    ready: Boolean,
    activeColor: Color
) {
    Surface(
        shape = RoundedCornerShape(7.dp),
        color = if (ready) activeColor.copy(alpha = 0.13f) else EduFieldBg,
        border = BorderStroke(0.8.dp, if (ready) activeColor.copy(alpha = 0.45f) else EduLine)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = if (ready) Icons.Rounded.CheckCircle else Icons.Outlined.Description,
                contentDescription = null,
                tint = if (ready) activeColor else EduMuted,
                modifier = Modifier.size(11.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (ready) activeColor else EduMuted,
                fontWeight = if (ready) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}
