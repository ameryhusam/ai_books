package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.theme.EduBreakpoints
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.workspace.LessonSourcePageRangeResolver
import com.example.data.workspace.UriIO
import com.example.model.BookContentProgressSummary
import com.example.model.BookRef
import com.example.model.CloudDraft
import com.example.model.ImportedWorkspace
import com.example.model.LessonContentReadiness
import com.example.model.LessonProgress
import com.example.model.LessonRef
import com.example.model.SyncUiState
import com.example.model.UserRole
import com.example.model.WorkspaceSummary
import com.example.ui.StudioGenerationMode
import com.example.ui.components.EduPanel
import com.example.ui.components.EduPill
import com.example.ui.components.EduYellowButton
import com.example.ui.components.LibraryBookTreeView
import com.example.ui.components.BookTocImageSelector
import com.example.ui.components.SubjectComponentsManagementCard
import com.example.ui.components.LocalPdfTextbookPickerCard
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
    workspace: ImportedWorkspace?,
    workspaces: List<WorkspaceSummary>,
    selectedBookKey: String,
    selectedLesson: LessonRef?,
    activeProvidersCount: Int = 0,
    hasActiveAiProvider: Boolean = activeProvidersCount > 0,
    isBusy: Boolean = false,
    diskUsageBytes: Long = 0L,
    bookContentProgress: List<BookContentProgressSummary> = emptyList(),
    lessonContentReadiness: Map<Triple<String, String, String>, LessonContentReadiness> = emptyMap(),
    cloudDraftsState: SyncUiState<List<CloudDraft>> = SyncUiState.Loading,
    cloudProgressState: SyncUiState<List<LessonProgress>> = SyncUiState.Loading,
    onSyncWorkspaceToCloud: () -> Unit = {},
    onPullWorkspaceFromCloud: (() -> Unit)? = null,
    onBindDirectFolder: () -> Unit = {},
    onRefreshIndex: () -> Unit = {},
    onPickZip: () -> Unit = {},
    onPickWorkspacePackageZip: () -> Unit = {},
    onPickImagesFolder: () -> Unit = {},
    onPickStandalonePdf: () -> Unit = {},
    onSelectWorkspace: (String) -> Unit,
    onDeleteWorkspace: (String, String) -> Unit = { _, _ -> },
    onSelectBook: (String) -> Unit,
    onPreviewBookCover: (BookRef) -> Unit = {},
    onSaveTocPageRange: (BookRef, Int, Int) -> Unit = { _, _, _ -> },
    onDiscoverBookIndex: (BookRef) -> Unit = {},
    onOpenLesson: (LessonRef) -> Unit,
    onOpenBookInStudio: (String, StudioGenerationMode) -> Unit = { _, _ -> },
    onDeleteBook: (BookRef) -> Unit = {},
    onOpenStudentStudy: (LessonRef) -> Unit = {},
    onPreviewPdf: (String, String, String?) -> Unit = { _, _, _ -> },
    onOpenGlobalSearch: () -> Unit = {},
    onExportWorkspace: () -> Unit = {},
    onExportBackupJson: () -> Unit = {},
    onRestoreBackupJson: () -> Unit = {},
    isAdmin: Boolean = false,
    curriculumGrades: Map<String, String> = emptyMap(),
    curriculumSubjects: Map<String, String> = emptyMap(),
    curriculumComponentsBySubject: Map<String, Map<String, String>> = emptyMap(),
    onRegisterCurriculumComponent: (String, String, String) -> Unit = { _, _, _ -> },
    curriculumAllComponentsBySubject: Map<String, List<com.example.ui.CurriculumComponentOption>> = emptyMap(),
    onRenameCurriculumComponent: (String, String) -> Unit = { _, _ -> },
    onToggleCurriculumComponentEnabled: (String, Boolean) -> Unit = { _, _ -> },
    onEditBookIndex: (BookRef) -> Unit = {},
    onOpenBackupSettings: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var confirmDeleteWorkspace by remember { mutableStateOf(false) }
    var archiveBook by remember(workspace?.workspaceId) { mutableStateOf<BookRef?>(null) }
    var archiveTocStart by remember(archiveBook?.bookKey) {
        mutableStateOf(archiveBook?.tocPdfPageStart?.toString().orEmpty())
    }
    var archiveTocEnd by remember(archiveBook?.bookKey) {
        mutableStateOf(archiveBook?.tocPdfPageEnd?.toString().orEmpty())
    }
    var toolsExpanded by remember(workspace?.workspaceId, workspace?.warnings?.size) {
        mutableStateOf(workspace?.warnings?.isNotEmpty() == true)
    }

    val books = workspace?.books.orEmpty()
    val lessons = workspace?.lessons.orEmpty()
    val selectedArchiveBook = remember(books, selectedBookKey) {
        books.firstOrNull { it.bookKey == selectedBookKey }
    }
    val archiveRootIsLocal = remember(workspace?.workspaceId, workspace?.rootPath) {
        workspace != null && workspace.rootPath.isNotBlank() &&
            !UriIO.isContentUri(workspace.rootPath) && !workspace.rootPath.startsWith("safroot::")
    }
    val bookSchemaByKey = remember(books) { books.associate { it.bookKey to it.schemaVersion } }
    val imageReadyLessonsCount = remember(lessons, bookSchemaByKey) {
        lessons.count { lesson ->
            LessonSourcePageRangeResolver.resolve(bookSchemaByKey[lesson.bookKey], lesson) != null
        }
    }
    val reviewNeededBooks = remember(books) {
        books.filter { it.requiresReview || !it.approvalStatus.equals("APPROVED", ignoreCase = true) }
    }
    val overallReadinessPercent = remember(bookContentProgress) {
        if (bookContentProgress.isEmpty()) {
            0
        } else {
            val weighted = bookContentProgress.sumOf { it.readinessPercent * it.totalLessons.coerceAtLeast(1) }
            val weightSum = bookContentProgress.sumOf { it.totalLessons.coerceAtLeast(1) }.coerceAtLeast(1)
            (weighted / weightSum).coerceIn(0, 100)
        }
    }
    val readyBooksCount = remember(bookContentProgress) {
        bookContentProgress.count { it.readinessPercent >= 100 }
    }
    val priorityIncompleteBook = remember(bookContentProgress) {
        bookContentProgress
            .filter { it.totalLessons > 0 && it.readinessPercent < 100 }
            .minByOrNull { it.readinessPercent }
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val isTablet = maxWidth >= EduBreakpoints.TabletMinWidth

        if (isTablet) {
            Row(
                modifier = Modifier
                    .widthIn(max = 1200.dp)
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                LazyColumn(
                    modifier = Modifier
                        .weight(0.58f)
                        .fillMaxHeight()
                        .testTag("library_screen_scroll"),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item(key = "library_command_header") {
                        LibraryCommandHeader(
                            workspace = workspace,
                            workspaces = workspaces,
                            curriculumGrades = curriculumGrades,
                            onBindDirectFolder = onBindDirectFolder,
                            onSelectWorkspace = onSelectWorkspace,
                            onOpenGlobalSearch = onOpenGlobalSearch
                        )
                    }
                    item(key = "library_kpis") {
                        LibraryKpisRow(
                            booksCount = books.size,
                            reviewNeededCount = reviewNeededBooks.size,
                            lessonsCount = lessons.size,
                            imageReadyLessonsCount = imageReadyLessonsCount,
                            overallReadinessPercent = overallReadinessPercent,
                            readyBooksCount = readyBooksCount,
                            gradeKey = workspace?.gradeKey,
                            curriculumGrades = curriculumGrades,
                            workspaceTitle = workspace?.title
                        )
                    }
                    if (workspace != null && books.isNotEmpty()) {
                        item(key = "priority_next_action") {
                            LibraryPriorityActionCard(
                                reviewNeededBooks = reviewNeededBooks,
                                priorityIncompleteBook = priorityIncompleteBook,
                                onSelectBook = onSelectBook,
                                onEditBookIndex = if (isAdmin) onEditBookIndex else null,
                                onOpenBookArchive = if (isAdmin) { book ->
                                    onSelectBook(book.bookKey)
                                    archiveBook = book
                                } else null,
                                onOpenBookInStudio = onOpenBookInStudio
                            )
                        }
                    }
                    item(key = "library_book_tree") {
                        LibraryBookTreeView(
                            workspace = workspace,
                            selectedBookKey = selectedBookKey,
                            selectedLesson = selectedLesson,
                            bookContentProgress = bookContentProgress,
                            lessonReadiness = lessonContentReadiness,
                            onSelectBook = onSelectBook,
                            onPreviewBookCover = onPreviewBookCover,
                            onOpenLessonInStudio = onOpenLesson,
                            onOpenBookInStudio = onOpenBookInStudio,
                            onDeleteBook = onDeleteBook,
                            onOpenStudentStudy = onOpenStudentStudy,
                            onPreviewPdf = onPreviewPdf,
                            curriculumGrades = curriculumGrades,
                            curriculumSubjects = curriculumSubjects,
                            curriculumComponentsBySubject = curriculumComponentsBySubject,
                            onEditBookIndex = if (isAdmin && archiveRootIsLocal) onEditBookIndex else null,
                            onOpenBookArchive = if (isAdmin && archiveRootIsLocal) { book -> archiveBook = book } else null
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(0.42f)
                        .fillMaxHeight()
                        .testTag("library_secondary_pane"),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item(key = "pdf_textbook_picker") {
                        LocalPdfTextbookPickerCard(
                            userRole = UserRole.ADMIN,
                            hasActiveAiProvider = hasActiveAiProvider,
                            activeGradeKey = workspace?.gradeKey,
                            isBusy = isBusy,
                            compact = true,
                            onPickPdf = onPickStandalonePdf,
                            cardTestTag = "library_local_pdf_picker_card",
                            ctaTestTag = "open_standalone_pdf_button"
                        )
                    }
                    if (isAdmin && selectedArchiveBook != null) {
                        item(key = "selected_book_archive_browser") {
                            SelectedBookArchiveBrowserCard(
                                selectedArchiveBook = selectedArchiveBook,
                                isBusy = isBusy,
                                archiveRootIsLocal = archiveRootIsLocal,
                                onOpenArchive = { archiveBook = selectedArchiveBook },
                                onDiscoverBookIndex = { onDiscoverBookIndex(selectedArchiveBook) }
                            )
                        }
                    }
                    if (isAdmin) {
                        item(key = "subject_components_management") {
                            SubjectComponentsManagementCard(
                                grades = curriculumGrades,
                                subjects = curriculumSubjects,
                                componentsBySubject = curriculumComponentsBySubject,
                                onRegisterComponent = onRegisterCurriculumComponent,
                                allComponentsBySubject = curriculumAllComponentsBySubject,
                                onRenameComponent = onRenameCurriculumComponent,
                                onToggleComponentEnabled = onToggleCurriculumComponentEnabled
                            )
                        }
                    }
                    item(key = "workspace_tools_drawer") {
                        WorkspaceMaintenanceDrawer(
                            workspace = workspace,
                            selectedBookKey = selectedBookKey,
                            isBusy = isBusy,
                            diskUsageBytes = diskUsageBytes,
                            cloudDraftsState = cloudDraftsState,
                            cloudProgressState = cloudProgressState,
                            expanded = toolsExpanded,
                            onToggleExpanded = { toolsExpanded = !toolsExpanded },
                            onSyncWorkspaceToCloud = onSyncWorkspaceToCloud,
                            onPullWorkspaceFromCloud = onPullWorkspaceFromCloud,
                            onRefreshIndex = onRefreshIndex,
                            onPickZip = onPickZip,
                            onPickWorkspacePackageZip = onPickWorkspacePackageZip,
                            onPickImagesFolder = onPickImagesFolder,
                            onExportBackupJson = onExportBackupJson,
                            onRestoreBackupJson = onRestoreBackupJson,
                            onExportWorkspace = onExportWorkspace,
                            onOpenBackupSettings = onOpenBackupSettings,
                            onRequestDeleteWorkspace = { confirmDeleteWorkspace = true }
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 1000.dp)
                    .fillMaxSize()
                    .testTag("library_screen_scroll"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item(key = "library_command_header") {
                    LibraryCommandHeader(
                        workspace = workspace,
                        workspaces = workspaces,
                        curriculumGrades = curriculumGrades,
                        onBindDirectFolder = onBindDirectFolder,
                        onSelectWorkspace = onSelectWorkspace,
                        onOpenGlobalSearch = onOpenGlobalSearch
                    )
                }

                item(key = "pdf_textbook_picker") {
                    LocalPdfTextbookPickerCard(
                        userRole = UserRole.ADMIN,
                        hasActiveAiProvider = hasActiveAiProvider,
                        activeGradeKey = workspace?.gradeKey,
                        isBusy = isBusy,
                        compact = true,
                        onPickPdf = onPickStandalonePdf,
                        cardTestTag = "library_local_pdf_picker_card",
                        ctaTestTag = "open_standalone_pdf_button"
                    )
                }

                item(key = "library_kpis") {
                    LibraryKpisRow(
                        booksCount = books.size,
                        reviewNeededCount = reviewNeededBooks.size,
                        lessonsCount = lessons.size,
                        imageReadyLessonsCount = imageReadyLessonsCount,
                        overallReadinessPercent = overallReadinessPercent,
                        readyBooksCount = readyBooksCount,
                        gradeKey = workspace?.gradeKey,
                        curriculumGrades = curriculumGrades,
                        workspaceTitle = workspace?.title
                    )
                }

                if (workspace != null && books.isNotEmpty()) {
                    item(key = "priority_next_action") {
                        LibraryPriorityActionCard(
                            reviewNeededBooks = reviewNeededBooks,
                            priorityIncompleteBook = priorityIncompleteBook,
                            onSelectBook = onSelectBook,
                            onEditBookIndex = if (isAdmin) onEditBookIndex else null,
                            onOpenBookArchive = if (isAdmin) { book ->
                                onSelectBook(book.bookKey)
                                archiveBook = book
                            } else null,
                            onOpenBookInStudio = onOpenBookInStudio
                        )
                    }
                }

                item(key = "library_book_tree") {
                    LibraryBookTreeView(
                        workspace = workspace,
                        selectedBookKey = selectedBookKey,
                        selectedLesson = selectedLesson,
                        bookContentProgress = bookContentProgress,
                        lessonReadiness = lessonContentReadiness,
                        onSelectBook = onSelectBook,
                        onPreviewBookCover = onPreviewBookCover,
                        onOpenLessonInStudio = onOpenLesson,
                        onOpenBookInStudio = onOpenBookInStudio,
                        onDeleteBook = onDeleteBook,
                        onOpenStudentStudy = onOpenStudentStudy,
                        onPreviewPdf = onPreviewPdf,
                        curriculumGrades = curriculumGrades,
                        curriculumSubjects = curriculumSubjects,
                        curriculumComponentsBySubject = curriculumComponentsBySubject,
                        onEditBookIndex = if (isAdmin && archiveRootIsLocal) onEditBookIndex else null,
                        onOpenBookArchive = if (isAdmin && archiveRootIsLocal) { book -> archiveBook = book } else null
                    )
                }

                if (isAdmin && selectedArchiveBook != null) {
                    item(key = "selected_book_archive_browser") {
                        SelectedBookArchiveBrowserCard(
                            selectedArchiveBook = selectedArchiveBook,
                            isBusy = isBusy,
                            archiveRootIsLocal = archiveRootIsLocal,
                            onOpenArchive = { archiveBook = selectedArchiveBook },
                            onDiscoverBookIndex = { onDiscoverBookIndex(selectedArchiveBook) }
                        )
                    }
                }

                if (isAdmin) {
                    item(key = "subject_components_management") {
                        SubjectComponentsManagementCard(
                            grades = curriculumGrades,
                            subjects = curriculumSubjects,
                            componentsBySubject = curriculumComponentsBySubject,
                            onRegisterComponent = onRegisterCurriculumComponent,
                            allComponentsBySubject = curriculumAllComponentsBySubject,
                            onRenameComponent = onRenameCurriculumComponent,
                            onToggleComponentEnabled = onToggleCurriculumComponentEnabled
                        )
                    }
                }

                item(key = "workspace_tools_drawer") {
                    WorkspaceMaintenanceDrawer(
                        workspace = workspace,
                        selectedBookKey = selectedBookKey,
                        isBusy = isBusy,
                        diskUsageBytes = diskUsageBytes,
                        cloudDraftsState = cloudDraftsState,
                        cloudProgressState = cloudProgressState,
                        expanded = toolsExpanded,
                        onToggleExpanded = { toolsExpanded = !toolsExpanded },
                        onSyncWorkspaceToCloud = onSyncWorkspaceToCloud,
                        onPullWorkspaceFromCloud = onPullWorkspaceFromCloud,
                        onRefreshIndex = onRefreshIndex,
                        onPickZip = onPickZip,
                        onPickWorkspacePackageZip = onPickWorkspacePackageZip,
                        onPickImagesFolder = onPickImagesFolder,
                        onExportBackupJson = onExportBackupJson,
                        onRestoreBackupJson = onRestoreBackupJson,
                        onExportWorkspace = onExportWorkspace,
                        onOpenBackupSettings = onOpenBackupSettings,
                        onRequestDeleteWorkspace = { confirmDeleteWorkspace = true }
                    )
                }
            }
        }
    }

    archiveBook?.let { book ->
        val rootPath = workspace?.rootPath.orEmpty()
        AlertDialog(
            onDismissRequest = { archiveBook = null },
            title = { Text("استعراض أرشيف ${book.title}") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 620.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("اختر نطاقاً متتابعاً من صور الفهرس. الغلاف cover.png مستثنى دائماً؛ أرقام الصفحات المعروضة هي أرقام صفحات PDF المسجلة، والصفحة 2 تقابل الصورة 1.png.", style = MaterialTheme.typography.bodySmall, color = EduMuted)
                    BookTocImageSelector(
                        workspaceRoot = rootPath,
                        bookRelativePath = book.relativePath,
                        totalPdfPages = book.totalPdfPages,
                        startPage = archiveTocStart,
                        endPage = archiveTocEnd,
                        onRangeChanged = { start, end ->
                            // Selection is an in-dialog draft. Persist only after explicit confirmation.
                            archiveTocStart = start
                            archiveTocEnd = end
                        }
                    )
                }
            },
            confirmButton = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { archiveBook = null }) { Text("إلغاء") }
                    val startPage = archiveTocStart.toIntOrNull()
                    val endPage = archiveTocEnd.toIntOrNull()
                    val validRange = startPage != null &&
                        endPage != null &&
                        startPage >= 2 &&
                        endPage >= startPage &&
                        endPage <= book.totalPdfPages
                    Button(
                        onClick = {
                            if (startPage != null && endPage != null && validRange) {
                                onSaveTocPageRange(book, startPage, endPage)
                                archiveBook = null
                            }
                        },
                        enabled = validRange,
                        modifier = Modifier.testTag("save_toc_page_range_button")
                    ) {
                        Text("حفظ نطاق الفهرس")
                    }
                }
            }
        )
    }

    if (confirmDeleteWorkspace && workspace != null) {
        AlertDialog(
            onDismissRequest = { confirmDeleteWorkspace = false },
            containerColor = EduWhite,
            title = {
                Text("حذف مساحة العمل؟", style = MaterialTheme.typography.titleMedium, color = EduInk)
            },
            text = {
                Text(
                    text = "سيتم حذف «${workspace.title}» وجميع المسودات والأسئلة والملفات المحلية الخاصة بها نهائياً.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = EduInk
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDeleteWorkspace = false
                        onDeleteWorkspace(workspace.workspaceId, workspace.rootPath)
                    },
                    modifier = Modifier.testTag("confirm_delete_workspace_button")
                ) {
                    Text("حذف نهائي", color = EduRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteWorkspace = false }) {
                    Text("إلغاء", color = EduMuted)
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LibraryCommandHeader(
    workspace: ImportedWorkspace?,
    workspaces: List<WorkspaceSummary>,
    curriculumGrades: Map<String, String> = emptyMap(),
    onBindDirectFolder: () -> Unit,
    onSelectWorkspace: (String) -> Unit,
    onOpenGlobalSearch: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("library_command_header"),
        shape = RoundedCornerShape(22.dp),
        color = EduGreen
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_library_banner),
                contentDescription = stringResource(R.string.cd_hero_banner),
                contentScale = ContentScale.Crop,
                alpha = 0.24f,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                com.example.ui.theme.EduSlateDark.copy(alpha = 0.88f),
                                EduGreenDark.copy(alpha = 0.82f),
                                EduGreen.copy(alpha = 0.88f)
                            )
                        )
                    )
            )
            com.example.ui.components.EduTechnicalHeroBackdrop(
                modifier = Modifier.matchParentSize(),
                gridColor = EduWhite.copy(alpha = 0.055f),
                arcColor = com.example.ui.theme.EduTealGlow.copy(alpha = 0.16f)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "المكتبة • إدارة الكتب والفهارس",
                            style = MaterialTheme.typography.labelSmall,
                            color = EduHeroKicker
                        )
                        Text(
                            text = "إدارة المكتبة والكتب",
                            style = MaterialTheme.typography.titleLarge,
                            color = EduWhite,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = workspace?.let {
                                val localizedGrade = com.example.domain.curriculum.CurriculumDisplayFormatter.gradeDisplayName(
                                    gradeKey = it.gradeKey,
                                    gradeNamesByKey = curriculumGrades,
                                    fallbackTitle = it.title
                                )
                                val cleanTitle = it.title.trim()
                                val displayTitle = when {
                                    cleanTitle.isBlank() || cleanTitle.equals(it.gradeKey, ignoreCase = true) -> localizedGrade
                                    cleanTitle.startsWith("${it.gradeKey} •", ignoreCase = true) ->
                                        "$localizedGrade • ${cleanTitle.substringAfter("•").trim()}"
                                    cleanTitle.contains(localizedGrade) -> cleanTitle
                                    else -> "$localizedGrade • $cleanTitle"
                                }
                                "الصف المعروض: $displayTitle • ${it.books.size} كتاب"
                            } ?: "اربط مجلد صف أو استورد كتاب PDF لتجهيز الفهارس والدروس",
                            style = MaterialTheme.typography.bodySmall,
                            color = EduHeroSub,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (workspace != null) {
                        IconButton(
                            onClick = onOpenGlobalSearch,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("library_global_search_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "بحث شامل في المكتبة",
                                tint = EduWhite
                            )
                        }
                    }
                }

                if (workspaces.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        workspaces.forEach { ws ->
                            val active = ws.workspaceId == workspace?.workspaceId
                            val pillLabel = com.example.domain.curriculum.CurriculumDisplayFormatter.gradeDisplayName(
                                gradeKey = ws.gradeKey,
                                gradeNamesByKey = curriculumGrades,
                                fallbackTitle = ws.title
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (active) EduWhite else EduGreenDark.copy(alpha = 0.52f),
                                border = BorderStroke(
                                    1.dp,
                                    if (active) EduWhite else EduWhite.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { onSelectWorkspace(ws.workspaceId) }
                                    .testTag("ws_pill_${ws.workspaceId}")
                            ) {
                                Text(
                                    text = pillLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium,
                                    color = if (active) EduGreenDark else EduWhite,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = EduGreenDark.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, EduWhite.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(onClick = onBindDirectFolder)
                                .testTag("add_more_grades_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = EduWhite,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "إضافة صف",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EduWhite,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                EduYellowButton(
                    text = stringResource(R.string.bind_direct_folder_cta),
                    onClick = onBindDirectFolder,
                    icon = Icons.Rounded.FolderOpen,
                    testTag = "bind_direct_folder_button"
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LibraryPriorityActionCard(
    reviewNeededBooks: List<BookRef>,
    priorityIncompleteBook: BookContentProgressSummary?,
    onSelectBook: (String) -> Unit,
    onEditBookIndex: ((BookRef) -> Unit)? = null,
    onOpenBookArchive: ((BookRef) -> Unit)? = null,
    onOpenBookInStudio: (String, StudioGenerationMode) -> Unit
) {
    val firstReviewBook = reviewNeededBooks.firstOrNull()
    when {
        firstReviewBook != null -> {
            EduPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("library_priority_action_card"),
                containerColor = EduOrange.copy(alpha = 0.08f),
                borderColor = EduOrange.copy(alpha = 0.45f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = EduOrange,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "أولوية العمل: كتب تحتاج مراجعة الفهرس (${reviewNeededBooks.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = EduInk,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "ابدأ بالتحقق من «${firstReviewBook.title}» وتأكيد نطاقات الصفحات قبل إنتاج الدروس.",
                            style = MaterialTheme.typography.bodySmall,
                            color = EduMuted
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = { onSelectBook(firstReviewBook.bookKey) },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, EduOrange),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("library_priority_review_button")
                    ) {
                        Text(
                            text = "الانتقال إلى «${firstReviewBook.title}»",
                            color = EduInk,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    val hasSource = !firstReviewBook.sourceSha256.isNullOrBlank() && firstReviewBook.totalPdfPages >= 2
                    if (hasSource && firstReviewBook.lessonsCount > 0 && onEditBookIndex != null) {
                        Button(
                            onClick = { onEditBookIndex(firstReviewBook) },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EduGreen, contentColor = EduWhite),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("library_priority_edit_index_button")
                        ) {
                            Text("مراجعة واعتماد الفهرس", fontWeight = FontWeight.Bold)
                        }
                    } else if (hasSource && firstReviewBook.lessonsCount == 0 && onOpenBookArchive != null) {
                        Button(
                            onClick = { onOpenBookArchive(firstReviewBook) },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EduGreen, contentColor = EduWhite),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("library_priority_archive_button")
                        ) {
                            Text("تحديد الفهرس من الأرشيف", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        priorityIncompleteBook != null -> {
            val remainingLessons = (priorityIncompleteBook.totalLessons - priorityIncompleteBook.lessonsReadyForStudentsCount)
                .coerceAtLeast(1)
            EduPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("library_priority_action_card"),
                containerColor = EduLilac.copy(alpha = 0.36f),
                borderColor = EduPurple.copy(alpha = 0.35f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = EduPurple,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "أولوية العمل الحالية: ${priorityIncompleteBook.book.title}",
                            style = MaterialTheme.typography.titleSmall,
                            color = EduInk,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "الجاهزية الحالية ${priorityIncompleteBook.readinessPercent}% • متبقٍ نحو $remainingLessons درس بحاجة لتوليد أو نشر.",
                            style = MaterialTheme.typography.bodySmall,
                            color = EduMuted
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Button(
                        onClick = {
                            onOpenBookInStudio(
                                priorityIncompleteBook.book.bookKey,
                                StudioGenerationMode.BULK_FULL_CONTENT
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EduGreen,
                            contentColor = EduWhite
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("library_priority_studio_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("استكمال المحتوى في الاستوديو", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            onOpenBookInStudio(
                                priorityIncompleteBook.book.bookKey,
                                StudioGenerationMode.BULK_QUESTIONS
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, EduPurple.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("library_priority_questions_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Quiz,
                            contentDescription = null,
                            tint = EduPurple,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("توليد بنك الأسئلة", color = EduPurple, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        else -> {
            EduPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("library_priority_action_card"),
                containerColor = EduMint.copy(alpha = 0.42f),
                borderColor = EduGreen.copy(alpha = 0.45f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = EduGreenDark,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "جميع كتب الصف جاهزة للنشر والتعلّم",
                            style = MaterialTheme.typography.titleSmall,
                            color = EduGreenDark,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "يمكنك فتح أي درس في الاستوديو لتحديث مسودة أو نشر حزمة تفاعلية جديدة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = EduMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkspaceMaintenanceDrawer(
    workspace: ImportedWorkspace?,
    selectedBookKey: String,
    isBusy: Boolean,
    diskUsageBytes: Long,
    cloudDraftsState: SyncUiState<List<CloudDraft>>,
    cloudProgressState: SyncUiState<List<LessonProgress>>,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onSyncWorkspaceToCloud: () -> Unit,
    onPullWorkspaceFromCloud: (() -> Unit)? = null,
    onRefreshIndex: () -> Unit,
    onPickZip: () -> Unit,
    onPickWorkspacePackageZip: () -> Unit,
    onPickImagesFolder: () -> Unit,
    onExportBackupJson: () -> Unit,
    onRestoreBackupJson: () -> Unit,
    onExportWorkspace: () -> Unit,
    onOpenBackupSettings: (() -> Unit)? = null,
    onRequestDeleteWorkspace: () -> Unit
) {
    val cloudStatusText = when {
        cloudDraftsState is SyncUiState.Error -> cloudDraftsState.message
        cloudProgressState is SyncUiState.Error -> cloudProgressState.message
        cloudDraftsState is SyncUiState.Success && cloudProgressState is SyncUiState.Success ->
            "${cloudDraftsState.data.size} مسودة • ${cloudProgressState.data.size} تقدم محفوظ سحابياً"
        else -> "جارٍ المزامنة مع السحابة..."
    }

    EduPanel(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("workspace_tools_drawer")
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
                    imageVector = Icons.Rounded.CloudDone,
                    contentDescription = null,
                    tint = EduGreenDark,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = stringResource(R.string.cloud_sync_heading),
                        style = MaterialTheme.typography.titleSmall,
                        color = EduInk
                    )
                    Text(
                        text = "$cloudStatusText • الخيارات الكاملة في الإعدادات",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (cloudDraftsState is SyncUiState.Error) EduRed else EduMuted
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (workspace != null) {
                    TextButton(
                        onClick = onSyncWorkspaceToCloud,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("library_sync_cloud_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudSync,
                            contentDescription = null,
                            tint = EduGreenDark,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("مزامنة", color = EduGreenDark, fontWeight = FontWeight.Bold)
                    }
                }
                if (onPullWorkspaceFromCloud != null) {
                    TextButton(
                        onClick = onPullWorkspaceFromCloud,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("library_pull_cloud_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileDownload,
                            contentDescription = "سحب من السحابة",
                            tint = EduGreenDark,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("سحب", color = EduGreenDark, fontWeight = FontWeight.Bold)
                    }
                }
                IconButton(
                    onClick = onToggleExpanded,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("library_tools_toggle_button")
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "إخفاء أدوات الصيانة والنسخ الاحتياطي" else "إظهار أدوات الصيانة والنسخ الاحتياطي",
                        tint = EduInk
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onToggleExpanded)
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = null,
                tint = EduMuted,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = when {
                    workspace == null && expanded -> "إخفاء أدوات النسخ الاحتياطي ونقل الحزم"
                    workspace == null -> "أدوات النسخ الاحتياطي واستعادة قاعدة البيانات / ZIP"
                    expanded -> "إخفاء أدوات مساحة العمل والنسخ الاحتياطي"
                    else -> "أدوات مساحة العمل والنسخ الاحتياطي (${workspace.filesCount} ملف)"
                },
                style = MaterialTheme.typography.labelMedium,
                color = EduMuted
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (workspace != null) {
                    val isDirectWorkspace = remember(workspace.workspaceId, workspace.rootPath) {
                        workspace.workspaceId.startsWith("direct-") || UriIO.isContentUri(workspace.rootPath)
                    }
                    val diskLabel = remember(diskUsageBytes) {
                        val mb = diskUsageBytes / (1024.0 * 1024.0)
                        if (mb >= 1.0) String.format(java.util.Locale.US, "%.1f MB", mb) else "${(diskUsageBytes / 1024L).coerceAtLeast(1L)} KB"
                    }
                    Text(
                        text = if (isDirectWorkspace) {
                            "${workspace.title} • ربط مباشر محلي (بدون نسخ) • ${workspace.filesCount} ملف"
                        } else {
                            "${workspace.title} • ${workspace.filesCount} ملف • الحجم على القرص: $diskLabel"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = EduMuted
                    )

                    if (workspace.warnings.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = EduOrange.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = EduOrange,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = workspace.warnings.joinToString("\n"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EduInk
                                )
                            }
                        }
                    }

                    if (isDirectWorkspace) {
                        OutlinedButton(
                            onClick = onRefreshIndex,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, EduGreen),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("refresh_workspace_index_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = EduGreenDark,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "مزامنة الفهرس من مساحة التخزين",
                                color = EduGreenDark,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                if (onOpenBackupSettings != null) {
                    OutlinedButton(
                        onClick = onOpenBackupSettings,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, EduGreen),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("library_open_backup_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Backup,
                            contentDescription = null,
                            tint = EduGreenDark,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "النسخ الاحتياطي وتصدير الحزم (الإعدادات)",
                            color = EduGreenDark,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onPickWorkspacePackageZip,
                            enabled = !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, EduGreen),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("import_workspace_package_zip_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FileUpload,
                                contentDescription = null,
                                tint = EduGreenDark,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("استيراد حزمة ZIP", color = EduGreenDark, style = MaterialTheme.typography.labelMedium)
                        }
                        if (workspace != null) {
                            OutlinedButton(
                                onClick = onExportWorkspace,
                                enabled = !isBusy,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, EduGreen),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("export_workspace_zip_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FileDownload,
                                    contentDescription = null,
                                    tint = EduGreenDark,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "تصدير حزمة ZIP",
                                    color = EduGreenDark,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (workspace != null) {
                            OutlinedButton(
                                onClick = onExportBackupJson,
                                enabled = !isBusy,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, EduLine),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("export_backup_json_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Backup,
                                    contentDescription = null,
                                    tint = EduInk,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("نسخ احتياطي قاعدة البيانات", color = EduInk, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        OutlinedButton(
                            onClick = onRestoreBackupJson,
                            enabled = !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, EduLine),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("restore_backup_json_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Restore,
                                contentDescription = null,
                                tint = EduGreenDark,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("استعادة قاعدة البيانات", color = EduGreenDark, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                if (workspace != null) {
                    Text(
                        text = "استورد ZIP يحتوي صور كتاب واحد مسجل مسبقاً في Room، أو اختر مجلد الصور للكتاب المحدد. لا ينشئ هذا المسار كتاباً جديداً.",
                        style = MaterialTheme.typography.bodySmall,
                        color = EduMuted,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onPickZip,
                            enabled = !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, EduLine),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("import_workspace_images_zip_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FileUpload,
                                contentDescription = null,
                                tint = EduInk,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("استيراد صور ZIP", color = EduInk, style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = onRequestDeleteWorkspace,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, EduRed.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("delete_workspace_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "حذف مساحة العمل",
                                tint = EduRed,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("حذف الصف", color = EduRed, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    if (selectedBookKey.isNotBlank()) {
                        OutlinedButton(
                            onClick = onPickImagesFolder,
                            enabled = !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, EduLine),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("import_selected_book_images_folder_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = EduInk,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("استيراد مجلد صور الكتاب المحدد", color = EduInk, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryKpisRow(
    booksCount: Int,
    reviewNeededCount: Int,
    lessonsCount: Int,
    imageReadyLessonsCount: Int,
    overallReadinessPercent: Int,
    readyBooksCount: Int,
    gradeKey: String?,
    curriculumGrades: Map<String, String> = emptyMap(),
    workspaceTitle: String? = null
) {
    // M3 8dp grid: equal-height KPI cards using IntrinsicSize.Max and 12.dp gap
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max)
            .testTag("library_kpi_row"),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LibraryKpiCard(
            value = booksCount.toString(),
            label = "الكتب",
            sublabel = if (reviewNeededCount > 0) {
                "$reviewNeededCount للمراجعة"
            } else if (booksCount > 0) {
                "$booksCount معتمد"
            } else {
                com.example.domain.curriculum.CurriculumDisplayFormatter.gradeDisplayName(
                    gradeKey = gradeKey,
                    gradeNamesByKey = curriculumGrades,
                    fallbackTitle = workspaceTitle
                )
            },
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .testTag("library_kpi_books")
        )
        LibraryKpiCard(
            value = lessonsCount.toString(),
            label = stringResource(R.string.stat_lessons_label),
            sublabel = "$imageReadyLessonsCount بنطاق صور",
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .testTag("library_kpi_lessons")
        )
        LibraryKpiCard(
            value = "$overallReadinessPercent%",
            label = "جاهزية المحتوى",
            sublabel = if (booksCount > 0) "$readyBooksCount/$booksCount مكتمل" else "بانتظار كتاب",
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .testTag("library_kpi_readiness")
        )
    }
}

@Composable
private fun SelectedBookArchiveBrowserCard(
    selectedArchiveBook: BookRef,
    isBusy: Boolean,
    archiveRootIsLocal: Boolean,
    onOpenArchive: () -> Unit,
    onDiscoverBookIndex: () -> Unit
) {
    EduPanel(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "أرشيف صور الكتاب",
                style = MaterialTheme.typography.titleSmall,
                color = EduInk,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${selectedArchiveBook.title} • ${selectedArchiveBook.totalPdfPages.coerceAtLeast(0)} صفحة PDF مسجلة",
                style = MaterialTheme.typography.bodySmall,
                color = EduMuted
            )
            OutlinedButton(
                onClick = onOpenArchive,
                enabled = !isBusy && archiveRootIsLocal && selectedArchiveBook.totalPdfPages > 1,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("open_registered_book_archive_button")
            ) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("استعراض الصور وتحديد صفحات الفهرس")
            }
            if (!archiveRootIsLocal) {
                Text(
                    text = "هذا المجلد مرتبط بمصدر SAF خارجي. استورد الصور إلى مساحة العمل المحلية أولاً حتى يعمل العارض دون الاعتماد على URI خارجي.",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduOrange
                )
            } else if (selectedArchiveBook.totalPdfPages <= 1) {
                Text(
                    text = "لا توجد صفحات محتوى مسجلة بعد الغلاف.",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduMuted
                )
            }
            val savedTocRange = selectedArchiveBook.tocPdfPageStart != null &&
                selectedArchiveBook.tocPdfPageEnd != null
            OutlinedButton(
                onClick = onDiscoverBookIndex,
                enabled = !isBusy && archiveRootIsLocal && savedTocRange,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("discover_registered_book_index_button")
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("استخراج الفهرس بالذكاء الاصطناعي")
            }
            if (!savedTocRange) {
                Text(
                    text = "احفظ نطاق صفحات الفهرس أولاً قبل بدء الاستخراج.",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduMuted
                )
            }
        }
    }
}

@Composable
private fun LibraryKpiCard(
    value: String,
    label: String,
    sublabel: String,
    modifier: Modifier = Modifier
) {
    // Unified min height (110.dp), 16.dp internal padding, and aligned text baselines
    EduPanel(
        modifier = modifier.heightIn(min = 110.dp),
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.ExtraBold
                ),
                color = EduGreen,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = EduInk,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = sublabel,
                style = MaterialTheme.typography.bodySmall,
                color = EduMuted,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
