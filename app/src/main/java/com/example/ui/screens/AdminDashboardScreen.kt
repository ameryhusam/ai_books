package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.BookContentProgressSummary
import com.example.model.LearnerProfile
import com.example.model.ParentProfile
import com.example.model.UserRole
import com.example.model.WorkspaceSummary
import com.example.ui.components.BookContentProgressCard
import com.example.ui.components.EduDropdownOption
import com.example.ui.components.EduOrderedFilterDropdown
import com.example.ui.components.EduPanel
import com.example.ui.components.EduPill
import com.example.ui.components.EduYellowButton
import com.example.ui.components.LocalPdfTextbookPickerCard
import com.example.ui.theme.EduBreakpoints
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
import com.example.ui.theme.EduSpacing
import com.example.ui.theme.EduWhite

private enum class AdminDashboardTab(val labelAr: String, val tagSuffix: String) {
    CLASSES("الصفوف", "classes"),
    STUDENTS("الطلاب", "students"),
    PARENTS("أولياء الأمور", "parents")
}

private enum class StudentRosterFilter {
    ALL,
    UNASSIGNED,
    BY_CLASS
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminDashboardScreen(
    workspaces: List<WorkspaceSummary>,
    activeWorkspaceId: String?,
    availableLearners: List<LearnerProfile>,
    activeLearner: LearnerProfile,
    onCreateClassroom: (gradeKey: String, title: String) -> Unit,
    onBindDirectFolder: () -> Unit,
    onPickLocalTextbookPdf: () -> Unit = {},
    hasActiveAiProvider: Boolean = false,
    isBusy: Boolean = false,
    bookContentProgress: List<BookContentProgressSummary> = emptyList(),
    onOpenBookInLibrary: (bookKey: String) -> Unit = {},
    onOpenClassInLibrary: (workspaceId: String) -> Unit,
    onDeleteClassroom: (workspaceId: String) -> Unit,
    onAddLearner: (displayName: String, enrolledGradeKey: String?) -> Unit,
    onUpdateLearnerGrade: (userId: String, enrolledGradeKey: String?) -> Unit,
    onDeleteLearner: (userId: String) -> Unit,
    availableParents: List<ParentProfile> = listOf(ParentProfile.DEFAULT),
    parentLinksByParentId: Map<String, List<String>> = emptyMap(),
    onAddParent: (displayName: String) -> Unit = {},
    onDeleteParent: (parentUserId: String) -> Unit = {},
    onToggleParentStudentLink: (parentUserId: String, studentUserId: String) -> Unit = { _, _ -> },
    gradeNamesByKey: Map<String, String> = emptyMap(),
    onOpenGlobalSearch: (() -> Unit)? = null,
    onExportLearningReport: (() -> Unit)? = null,
    onOpenLibrary: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var activeTabName by rememberSaveable { mutableStateOf(AdminDashboardTab.CLASSES.name) }
    val activeTab = remember(activeTabName) {
        runCatching { AdminDashboardTab.valueOf(activeTabName) }.getOrDefault(AdminDashboardTab.CLASSES)
    }
    var classQuery by rememberSaveable { mutableStateOf("") }
    var studentFilterName by rememberSaveable { mutableStateOf(StudentRosterFilter.ALL.name) }
    val studentFilter = remember(studentFilterName) {
        runCatching { StudentRosterFilter.valueOf(studentFilterName) }.getOrDefault(StudentRosterFilter.ALL)
    }
    var filterGradeKey by rememberSaveable { mutableStateOf("") }

    var showAddClassDialog by remember { mutableStateOf(false) }
    var showAddStudentDialog by remember { mutableStateOf(false) }
    var showAddParentDialog by remember { mutableStateOf(false) }
    var linkingParentTarget by remember { mutableStateOf<ParentProfile?>(null) }
    var assigningClassTarget by remember { mutableStateOf<WorkspaceSummary?>(null) }
    var pendingDeleteClass by remember { mutableStateOf<WorkspaceSummary?>(null) }

    val availableGrades = remember(workspaces) {
        workspaces.map { it.gradeKey.uppercase() }.distinct().sorted()
    }
    val availableGradeSet = remember(availableGrades) { availableGrades.toSet() }

    val filteredClasses = remember(workspaces, classQuery) {
        val q = classQuery.trim()
        if (q.isEmpty()) workspaces
        else workspaces.filter {
            it.gradeKey.contains(q, ignoreCase = true) ||
                it.title.contains(q, ignoreCase = true)
        }
    }

    val unassignedLearners = remember(availableLearners, availableGradeSet) {
        availableLearners.filter { student ->
            val g = student.enrolledGradeKey?.trim()?.uppercase().orEmpty()
            g.isBlank() || g !in availableGradeSet
        }
    }

    val unassignedPercent = if (availableLearners.isEmpty()) 0
        else (unassignedLearners.size * 100 / availableLearners.size)

    val filteredStudents = remember(availableLearners, studentFilter, filterGradeKey, availableGradeSet) {
        when (studentFilter) {
            StudentRosterFilter.ALL -> availableLearners
            StudentRosterFilter.UNASSIGNED -> availableLearners.filter { student ->
                val g = student.enrolledGradeKey?.trim()?.uppercase().orEmpty()
                g.isBlank() || g !in availableGradeSet
            }
            StudentRosterFilter.BY_CLASS -> availableLearners.filter { student ->
                student.enrolledGradeKey.equals(filterGradeKey, ignoreCase = true)
            }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        // 8.dp Grid System: 16.dp horizontal padding and 16.dp vertical spacing between main sections
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 1040.dp)
                .fillMaxSize()
                .testTag("admin_dashboard_list"),
            contentPadding = PaddingValues(horizontal = EduSpacing.md, vertical = EduSpacing.md),
            verticalArrangement = Arrangement.spacedBy(EduSpacing.md)
        ) {
            item(key = "admin_hero") {
                AdminHeroCard(
                    onOpenAddClass = { showAddClassDialog = true },
                    onBindDirectFolder = onBindDirectFolder,
                    onOpenGlobalSearch = onOpenGlobalSearch,
                    onExportLearningReport = onExportLearningReport
                )
            }

            // Equal-height 3 stat cards using IntrinsicSize.Max + min 110.dp height
            item(key = "admin_kpi_row") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(EduSpacing.sm)
                ) {
                    AdminStatCard(
                        value = workspaces.size.toString(),
                        label = "الصفوف المتاحة",
                        accent = EduGreenDark,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("admin_kpi_classes")
                    )
                    AdminStatCard(
                        value = availableLearners.size.toString(),
                        label = "إجمالي الطلاب",
                        accent = EduPurple,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("admin_kpi_students")
                    )
                    AdminStatCard(
                        value = unassignedLearners.size.toString(),
                        label = "بلا صف مسجّل • $unassignedPercent%",
                        accent = if (unassignedLearners.isNotEmpty()) EduOrange else EduGreen,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("admin_kpi_unassigned")
                    )
                }
            }

            item(key = "admin_tabs") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EduWhite,
                    border = BorderStroke(1.dp, EduLine),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_tabs_bar")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AdminDashboardTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            val count = when (tab) {
                                AdminDashboardTab.CLASSES -> workspaces.size
                                AdminDashboardTab.STUDENTS -> availableLearners.size
                                AdminDashboardTab.PARENTS -> availableParents.size
                            }
                            Surface(
                                onClick = { activeTabName = tab.name },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) EduGreenDark else EduWhite,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("admin_tab_${tab.tagSuffix}")
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${tab.labelAr} ($count)",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) EduWhite else EduInk,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (activeTab == AdminDashboardTab.CLASSES) {
            if (onOpenLibrary != null) {
                item(key = "admin_library_shortcut") {
                    Surface(
                        onClick = onOpenLibrary,
                        shape = RoundedCornerShape(14.dp),
                        color = EduWhite,
                        border = BorderStroke(1.dp, EduLine),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("admin_open_library_shortcut")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = EduGreenDark,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "استيراد الكتب وفهرستها في المكتبة",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = EduInk,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "المكتبة هي المصدر الموحد لاستيراد ملفات PDF وإدارة المناهج.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EduMuted
                                )
                            }
                        }
                    }
                }
            } else {
                item(key = "admin_pdf_textbook_picker") {
                    LocalPdfTextbookPickerCard(
                        userRole = UserRole.ADMIN,
                        hasActiveAiProvider = hasActiveAiProvider,
                        isBusy = isBusy,
                        compact = true,
                        onPickPdf = onPickLocalTextbookPdf,
                        cardTestTag = "admin_local_pdf_picker_card",
                        ctaTestTag = "admin_local_pdf_picker_button"
                    )
                }
            }

            if (bookContentProgress.isNotEmpty()) {
                item(key = "admin_book_content_progress") {
                    BookContentProgressCard(
                        bookContentProgress = bookContentProgress,
                        onSelectBook = onOpenBookInLibrary
                    )
                }
            }

            // Single Primary CTA lives in AdminHeroCard; header stays uncluttered without duplicate add button
            item(key = "classes_header") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "الصفوف والفصول الدراسية (${workspaces.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = EduInk
                    )
                    Text(
                        text = "استعرض الصفوف المتاحة، أضف صفّاً جديداً، أو عيّن الطلاب مباشرة لكل صف.",
                        style = MaterialTheme.typography.bodySmall,
                        color = EduMuted
                    )
                }
            }

            if (workspaces.size > 2) {
                item(key = "classes_search") {
                    OutlinedTextField(
                        value = classQuery,
                        onValueChange = { classQuery = it },
                        placeholder = {
                            Text("ابحث باسم الصف الدراسي (مثل الصف الرابع)...", style = MaterialTheme.typography.bodySmall)
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = EduMuted)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = EduWhite,
                            unfocusedContainerColor = EduWhite,
                            focusedBorderColor = EduGreen,
                            unfocusedBorderColor = EduLine
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_class_search_input")
                    )
                }
            }

            if (filteredClasses.isEmpty()) {
                item(key = "classes_empty") {
                    // Centered empty state: icon, clear text, 12.dp breathing room, and direct action buttons
                    EduPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_classes_empty_state"),
                        borderColor = EduGreen.copy(alpha = 0.25f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = EduSpacing.xs),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(EduSpacing.sm)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = EduMint,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.School,
                                        contentDescription = null,
                                        tint = EduGreenDark,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                            Text(
                                text = if (workspaces.isEmpty()) "لا توجد صفوف دراسية مضافة بعد" else "لا توجد نتائج مطابقة للبحث",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = EduInk,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "أضف صفّاً جديداً يدوياً أو اربط مجلد مساحة العمل لاكتشاف الصفوف وربطها تلقائياً.",
                                style = MaterialTheme.typography.bodySmall,
                                color = EduMuted,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(EduSpacing.sm)) {
                                Button(
                                    onClick = { showAddClassDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = EduGreen, contentColor = EduWhite),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("admin_empty_add_class_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("إضافة صف")
                                }
                                OutlinedButton(
                                    onClick = onBindDirectFolder,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("ربط مجلد")
                                }
                            }
                        }
                    }
                }
            } else {
                item(key = "classes_grid") {
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val isTablet = maxWidth >= EduBreakpoints.TabletMinWidth
                        if (isTablet) {
                            val rows = filteredClasses.chunked(2)
                            Column(verticalArrangement = Arrangement.spacedBy(EduSpacing.sm)) {
                                rows.forEach { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(EduSpacing.sm)
                                    ) {
                                        pair.forEach { classroom ->
                                            val roster = availableLearners.filter {
                                                it.enrolledGradeKey.equals(classroom.gradeKey, ignoreCase = true)
                                            }
                                            ClassroomCard(
                                                classroom = classroom,
                                                isActive = classroom.workspaceId == activeWorkspaceId,
                                                enrolledStudents = roster,
                                                onOpenInLibrary = { onOpenClassInLibrary(classroom.workspaceId) },
                                                onAssignStudents = { assigningClassTarget = classroom },
                                                onRequestDelete = { pendingDeleteClass = classroom },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (pair.size == 1) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(EduSpacing.sm)) {
                                filteredClasses.forEach { classroom ->
                                    val roster = availableLearners.filter {
                                        it.enrolledGradeKey.equals(classroom.gradeKey, ignoreCase = true)
                                    }
                                    ClassroomCard(
                                        classroom = classroom,
                                        isActive = classroom.workspaceId == activeWorkspaceId,
                                        enrolledStudents = roster,
                                        onOpenInLibrary = { onOpenClassInLibrary(classroom.workspaceId) },
                                        onAssignStudents = { assigningClassTarget = classroom },
                                        onRequestDelete = { pendingDeleteClass = classroom }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            } // End CLASSES tab

            if (activeTab == AdminDashboardTab.STUDENTS) {
            item(key = "students_header") {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "توزيع الطلاب على الصفوف (${availableLearners.size})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = EduInk
                        )
                        Text(
                            text = "كل طالب يرى محتوى الصف المخصّص له فقط عند تسجيل دخوله في وضع المتعلّم.",
                            style = MaterialTheme.typography.bodySmall,
                            color = EduMuted
                        )
                    }
                    // 12.dp spacer prevents crowding between description text and action button
                    Spacer(modifier = Modifier.width(EduSpacing.sm))
                    OutlinedButton(
                        onClick = { showAddStudentDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, EduPurple.copy(alpha = 0.6f)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("admin_dashboard_add_student_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "إضافة طالب جديد",
                            tint = EduPurple,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "إضافة طالب",
                            style = MaterialTheme.typography.labelMedium,
                            color = EduPurple,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            item(key = "student_filter_chips") {
                val rosterFilterValue = when (studentFilter) {
                    StudentRosterFilter.ALL -> "ALL"
                    StudentRosterFilter.UNASSIGNED -> "UNASSIGNED"
                    StudentRosterFilter.BY_CLASS -> "CLASS:$filterGradeKey"
                }
                val rosterOptions = buildList {
                    add(
                        EduDropdownOption(
                            value = "ALL",
                            label = "جميع الطلاب",
                            count = availableLearners.size,
                            testTag = "admin_filter_students_all"
                        )
                    )
                    add(
                        EduDropdownOption(
                            value = "UNASSIGNED",
                            label = "الطلاب غير المعيّنين",
                            count = unassignedLearners.size,
                            testTag = "admin_filter_students_unassigned"
                        )
                    )
                    availableGrades.forEach { grade ->
                        val count = availableLearners.count {
                            it.enrolledGradeKey.equals(grade, ignoreCase = true)
                        }
                        val gradeLabel = com.example.domain.curriculum.CurriculumDisplayFormatter.gradeDisplayName(grade, gradeNamesByKey)
                        add(
                            EduDropdownOption(
                                value = "CLASS:$grade",
                                label = "طلاب $gradeLabel",
                                count = count,
                                testTag = "admin_filter_students_$grade"
                            )
                        )
                    }
                }
                EduOrderedFilterDropdown(
                    label = "تصفية قائمة الطلاب",
                    options = rosterOptions,
                    selectedValue = rosterFilterValue,
                    onSelect = { selected ->
                        when {
                            selected == "ALL" -> studentFilterName = StudentRosterFilter.ALL.name
                            selected == "UNASSIGNED" -> studentFilterName = StudentRosterFilter.UNASSIGNED.name
                            selected.startsWith("CLASS:") -> {
                                studentFilterName = StudentRosterFilter.BY_CLASS.name
                                filterGradeKey = selected.removePrefix("CLASS:")
                            }
                        }
                    },
                    activeHighlight = studentFilter != StudentRosterFilter.ALL,
                    testTag = "admin_student_roster_filter_dropdown"
                )
            }

            if (filteredStudents.isEmpty()) {
                item(key = "students_empty") {
                    EduPanel(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = when (studentFilter) {
                                StudentRosterFilter.UNASSIGNED -> "جميع الطلاب معيّنون لصفوفهم الدراسية."
                                StudentRosterFilter.BY_CLASS -> {
                                    val gradeLabel = com.example.domain.curriculum.CurriculumDisplayFormatter.gradeDisplayName(filterGradeKey, gradeNamesByKey)
                                    "لا يوجد طلاب مسجّلون في $gradeLabel بعد."
                                }
                                StudentRosterFilter.ALL -> "لا يوجد طلاب مضافون بعد."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = EduMuted,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                items(filteredStudents, key = { "student_${it.userId}" }) { student ->
                    StudentAssignmentCard(
                        student = student,
                        isActive = student.userId == activeLearner.userId,
                        availableGrades = availableGrades,
                        availableGradeSet = availableGradeSet,
                        gradeNamesByKey = gradeNamesByKey,
                        onAssignGrade = { grade -> onUpdateLearnerGrade(student.userId, grade) },
                        onDelete = { onDeleteLearner(student.userId) }
                    )
                }
            }
            } // End STUDENTS tab

            if (activeTab == AdminDashboardTab.PARENTS) {
            item(key = "parents_header") {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "أولياء الأمور والربط بالطلاب (${availableParents.size})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = EduInk
                        )
                        Text(
                            text = "اربط كل ولي أمر بأبنائه الطلاب ليظهر له تقدمهم وإحصائياتهم فقط.",
                            style = MaterialTheme.typography.bodySmall,
                            color = EduMuted
                        )
                    }
                    Spacer(modifier = Modifier.width(EduSpacing.sm))
                    OutlinedButton(
                        onClick = { showAddParentDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, EduGreenDark.copy(alpha = 0.6f)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("admin_add_parent_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "إضافة ولي أمر",
                            tint = EduGreenDark,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "إضافة ولي أمر",
                            style = MaterialTheme.typography.labelMedium,
                            color = EduGreenDark,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            items(availableParents, key = { "parent_${it.userId}" }) { parent ->
                val linkedIds = parentLinksByParentId[parent.userId].orEmpty().toSet()
                val linkedStudents = availableLearners.filter { it.userId in linkedIds }
                ParentAccountCard(
                    parent = parent,
                    linkedStudents = linkedStudents,
                    gradeNamesByKey = gradeNamesByKey,
                    onManageLinks = { linkingParentTarget = parent },
                    onDeleteParent = { onDeleteParent(parent.userId) }
                )
            }
            } // End PARENTS tab
        }
    }

    if (showAddClassDialog) {
        AddClassroomDialog(
            existingGrades = availableGradeSet,
            onConfirm = { gradeKey, title ->
                onCreateClassroom(gradeKey, title)
                showAddClassDialog = false
            },
            onDismiss = { showAddClassDialog = false }
        )
    }

    if (showAddStudentDialog) {
        AddStudentToClassDialog(
            availableGrades = availableGrades,
            gradeNamesByKey = gradeNamesByKey,
            onConfirm = { name, gradeKey ->
                onAddLearner(name, gradeKey)
                showAddStudentDialog = false
            },
            onDismiss = { showAddStudentDialog = false }
        )
    }

    assigningClassTarget?.let { targetClass ->
        AssignStudentsToClassroomDialog(
            classroom = targetClass,
            students = availableLearners,
            gradeNamesByKey = gradeNamesByKey,
            onToggleStudent = { student, shouldAssign ->
                onUpdateLearnerGrade(
                    student.userId,
                    if (shouldAssign) targetClass.gradeKey else null
                )
            },
            onDismiss = { assigningClassTarget = null }
        )
    }

    if (showAddParentDialog) {
        AddParentAccountDialog(
            onConfirm = { name ->
                onAddParent(name)
                showAddParentDialog = false
            },
            onDismiss = { showAddParentDialog = false }
        )
    }

    linkingParentTarget?.let { parent ->
        val freshParent = availableParents.firstOrNull { it.userId == parent.userId } ?: parent
        LinkStudentsToParentDialog(
            parent = freshParent,
            students = availableLearners,
            linkedStudentIds = parentLinksByParentId[freshParent.userId].orEmpty().toSet(),
            gradeNamesByKey = gradeNamesByKey,
            onToggleLink = { studentId ->
                onToggleParentStudentLink(freshParent.userId, studentId)
            },
            onDismiss = { linkingParentTarget = null }
        )
    }

    pendingDeleteClass?.let { targetClass ->
        val targetGradeLabel = com.example.domain.curriculum.CurriculumDisplayFormatter.gradeDisplayName(
            targetClass.gradeKey,
            gradeNamesByKey,
            targetClass.title
        )
        AlertDialog(
            onDismissRequest = { pendingDeleteClass = null },
            containerColor = EduWhite,
            title = {
                Text("حذف $targetGradeLabel؟", style = MaterialTheme.typography.titleMedium, color = EduInk)
            },
            text = {
                Text(
                    text = "سيتم حذف «${targetClass.title}» وبياناته المرتبطة من الجهاز. يمكنك إعادة إضافته أو ربط مجلده لاحقاً.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = EduInk
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val id = targetClass.workspaceId
                        pendingDeleteClass = null
                        onDeleteClassroom(id)
                    }
                ) {
                    Text("حذف الصف", color = EduRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteClass = null }) {
                    Text("إلغاء", color = EduMuted)
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminHeroCard(
    onOpenAddClass: () -> Unit,
    onBindDirectFolder: () -> Unit,
    onOpenGlobalSearch: (() -> Unit)? = null,
    onExportLearningReport: (() -> Unit)? = null
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_dashboard_hero"),
        shape = RoundedCornerShape(22.dp),
        color = EduGreenDark
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_library_banner),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.22f,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                com.example.ui.theme.EduSlateDark.copy(alpha = 0.94f),
                                EduPurple.copy(alpha = 0.78f),
                                EduGreenDark.copy(alpha = 0.90f)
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
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AdminPanelSettings,
                            contentDescription = null,
                            tint = EduHeroKicker,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "مركز إدارة الصفوف والأسر",
                            style = MaterialTheme.typography.labelSmall,
                            color = EduHeroKicker
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (onOpenGlobalSearch != null) {
                            IconButton(
                                onClick = onOpenGlobalSearch,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("admin_global_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = "البحث الشامل",
                                    tint = EduWhite,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        if (onExportLearningReport != null) {
                            IconButton(
                                onClick = onExportLearningReport,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("admin_export_report_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Assessment,
                                    contentDescription = "تصدير تقرير التعلم",
                                    tint = EduWhite,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
                Text(
                    text = "لوحة تحكم مدير النظام",
                    style = MaterialTheme.typography.headlineMedium,
                    color = EduWhite
                )
                Text(
                    text = "استعرض جميع الصفوف المتاحة، أنشئ فصولاً جديدة، وعيّن كل طالب إلى صفّه الدراسي بدقة.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = EduHeroSub
                )
                Spacer(modifier = Modifier.height(2.dp))
                EduYellowButton(
                    text = "إضافة صف دراسي جديد",
                    onClick = onOpenAddClass,
                    icon = Icons.Rounded.Add,
                    testTag = "admin_add_class_button"
                )
                OutlinedButton(
                    onClick = onBindDirectFolder,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, EduWhite.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("admin_bind_folder_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = "ربط مجلد مساحة العمل",
                        tint = EduWhite,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "ربط أو استيراد صفوف من مجلد مساحة العمل",
                        style = MaterialTheme.typography.labelMedium,
                        color = EduWhite,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

// Equalized stat card: min 110.dp height, 16.dp padding, horizontally aligned value & maxLines=2 label
@Composable
private fun AdminStatCard(
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    EduPanel(
        modifier = modifier.heightIn(min = 110.dp),
        accentColor = accent,
        borderColor = accent.copy(alpha = 0.30f),
        contentPadding = PaddingValues(EduSpacing.md)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 74.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = accent,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClassroomCard(
    classroom: WorkspaceSummary,
    isActive: Boolean,
    enrolledStudents: List<LearnerProfile>,
    onOpenInLibrary: () -> Unit,
    onAssignStudents: () -> Unit,
    onRequestDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    EduPanel(
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_class_card_${classroom.gradeKey}"),
        borderColor = if (isActive) EduGreen else EduLine,
        containerColor = if (isActive) EduMint.copy(alpha = 0.25f) else EduWhite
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
                    shape = RoundedCornerShape(10.dp),
                    color = if (isActive) EduGreen else EduMint
                ) {
                    Text(
                        text = com.example.domain.curriculum.CurriculumDisplayFormatter.gradeDisplayName(classroom.gradeKey),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isActive) EduWhite else EduGreenDark,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = classroom.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = EduInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isActive) {
                            Surface(shape = RoundedCornerShape(6.dp), color = EduMint) {
                                Text(
                                    text = "محدد",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EduGreenDark,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = buildString {
                            append("${enrolledStudents.size} طالب مسجّل")
                            append(" • ")
                            append(
                                if (classroom.filesCount > 0) "${classroom.filesCount} ملف مفهرس"
                                else "بدون مجلد منهج مربوط بعد"
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = EduMuted
                    )
                }
            }
            IconButton(
                onClick = onRequestDelete,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("admin_delete_class_${classroom.gradeKey}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "حذف ${com.example.domain.curriculum.CurriculumDisplayFormatter.gradeDisplayName(classroom.gradeKey)}",
                    tint = EduRed,
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        if (enrolledStudents.isNotEmpty()) {
            val previewNames = enrolledStudents.take(4).joinToString("، ") { it.displayName }
            val extra = if (enrolledStudents.size > 4) " (+${enrolledStudents.size - 4})" else ""
            Text(
                text = "الطلاب: $previewNames$extra",
                style = MaterialTheme.typography.bodySmall,
                color = EduInk
            )
        } else {
            Text(
                text = "لم يُعيَّن أي طالب لهذا الصف بعد.",
                style = MaterialTheme.typography.bodySmall,
                color = EduMuted
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onAssignStudents,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, EduPurple.copy(alpha = 0.55f)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("admin_assign_class_students_${classroom.gradeKey}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.GroupAdd,
                    contentDescription = null,
                    tint = EduPurple,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "تعيين طلاب (${enrolledStudents.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = EduPurple,
                    fontWeight = FontWeight.Bold
                )
            }
            OutlinedButton(
                onClick = onOpenInLibrary,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, EduGreen.copy(alpha = 0.55f)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("admin_open_class_library_${classroom.gradeKey}")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.LibraryBooks,
                    contentDescription = null,
                    tint = EduGreenDark,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "فتح المكتبة",
                    style = MaterialTheme.typography.labelMedium,
                    color = EduGreenDark,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(2.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = EduGreenDark,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudentAssignmentCard(
    student: LearnerProfile,
    isActive: Boolean,
    availableGrades: List<String>,
    availableGradeSet: Set<String>,
    gradeNamesByKey: Map<String, String> = emptyMap(),
    onAssignGrade: (String?) -> Unit,
    onDelete: () -> Unit
) {
    val currentGrade = student.enrolledGradeKey?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
    val isMissingClass = currentGrade != null && currentGrade !in availableGradeSet

    EduPanel(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_dashboard_student_card_${student.userId}"),
        borderColor = when {
            currentGrade == null || isMissingClass -> EduOrange.copy(alpha = 0.55f)
            else -> EduLine
        }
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
                    shape = RoundedCornerShape(10.dp),
                    color = EduLilac,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = EduPurple,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = student.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            color = EduInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isActive) {
                            Surface(shape = RoundedCornerShape(6.dp), color = EduMint) {
                                Text(
                                    text = "النشط",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EduGreenDark,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (currentGrade == null || isMissingClass) {
                                Icons.Rounded.WarningAmber
                            } else {
                                Icons.Rounded.CheckCircle
                            },
                            contentDescription = null,
                            tint = if (currentGrade == null || isMissingClass) EduOrange else EduGreenDark,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = when {
                                currentGrade == null -> "غير معيّن لصف دراسي"
                                isMissingClass -> {
                                    val label = com.example.domain.curriculum.CurriculumDisplayFormatter.gradeDisplayName(currentGrade, gradeNamesByKey)
                                    "$label غير مضاف حالياً"
                                }
                                else -> {
                                    val label = com.example.domain.curriculum.CurriculumDisplayFormatter.gradeDisplayName(currentGrade, gradeNamesByKey)
                                    "الصف المسجّل: $label"
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (currentGrade == null || isMissingClass) EduOrange else EduGreenDark
                        )
                    }
                }
            }
            if (student.userId != LearnerProfile.DEFAULT_USER_ID) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("admin_dashboard_delete_student_${student.userId}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "حذف الطالب ${student.displayName}",
                        tint = EduRed,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        val gradeChoices = (availableGrades + listOfNotNull(currentGrade)).distinct().sorted()
        if (gradeChoices.isNotEmpty()) {
            val gradeOptions = buildList {
                add(
                    EduDropdownOption(
                        value = "",
                        label = "غير معيّن لصف",
                        testTag = "admin_dashboard_assign_${student.userId}_none"
                    )
                )
                gradeChoices.forEach { grade ->
                    add(
                        EduDropdownOption(
                            value = grade,
                            label = com.example.domain.curriculum.CurriculumDisplayFormatter.gradeDisplayName(grade, gradeNamesByKey),
                            testTag = "admin_dashboard_assign_${student.userId}_$grade"
                        )
                    )
                }
            }
            EduOrderedFilterDropdown(
                label = "تعيين الصف الدراسي",
                options = gradeOptions,
                selectedValue = currentGrade.orEmpty(),
                onSelect = { selected ->
                    onAssignGrade(selected.ifBlank { null })
                },
                activeHighlight = currentGrade != null && !isMissingClass,
                testTag = "admin_dashboard_assign_dropdown_${student.userId}"
            )
        } else {
            Text(
                text = "أضف صفّاً دراسياً أولاً لتعيين الطالب إليه.",
                style = MaterialTheme.typography.bodySmall,
                color = EduMuted
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddClassroomDialog(
    existingGrades: Set<String>,
    onConfirm: (gradeKey: String, title: String) -> Unit,
    onDismiss: () -> Unit
) {
    val suggested = listOf("G01", "G02", "G03", "G04", "G05", "G06", "G07", "G08", "G09")
        .filter { it !in existingGrades }
    var gradeKey by remember { mutableStateOf(suggested.firstOrNull().orEmpty()) }
    var title by remember { mutableStateOf("") }
    val normalized = gradeKey.trim().uppercase()
    val duplicateError = normalized.isNotEmpty() && normalized in existingGrades

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EduWhite,
        title = {
            Text("إضافة صف دراسي جديد", style = MaterialTheme.typography.titleMedium, color = EduInk)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (suggested.isNotEmpty()) {
                    Text("اختيار سريع للصف الدراسي:", style = MaterialTheme.typography.labelSmall, color = EduMuted)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        suggested.take(6).forEach { code ->
                            val gradeLabel = com.example.domain.curriculum.CurriculumDisplayFormatter.gradeDisplayName(code)
                            EduPill(
                                text = gradeLabel,
                                active = normalized == code,
                                onClick = {
                                    gradeKey = code
                                    if (title.isBlank()) title = gradeLabel
                                },
                                testTag = "admin_quick_grade_$code"
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = gradeKey,
                    onValueChange = { gradeKey = it },
                    label = { Text("معرّف الصف / الفصل (يُعبّأ تلقائياً)") },
                    placeholder = { Text("مثال: الصف الخامس الأساسي") },
                    singleLine = true,
                    isError = duplicateError,
                    supportingText = if (duplicateError) {
                        { Text("هذا الصف مُضاف مسبقاً", color = EduRed) }
                    } else null,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = EduFieldBg,
                        unfocusedContainerColor = EduFieldBg,
                        focusedBorderColor = EduGreen,
                        unfocusedBorderColor = EduLine
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_add_class_grade_input")
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("اسم الصف المعروض (اختياري)") },
                    placeholder = { Text("مثال: الصف الخامس الأساسي") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = EduFieldBg,
                        unfocusedContainerColor = EduFieldBg,
                        focusedBorderColor = EduGreen,
                        unfocusedBorderColor = EduLine
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_add_class_title_input")
                )
            }
        },
        confirmButton = {
            Button(
                enabled = normalized.isNotEmpty() && !duplicateError,
                onClick = { onConfirm(normalized, title.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = EduGreen, contentColor = EduWhite),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("admin_confirm_add_class_button")
            ) {
                Text("إنشاء الصف")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء", color = EduMuted)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddStudentToClassDialog(
    availableGrades: List<String>,
    gradeNamesByKey: Map<String, String> = emptyMap(),
    onConfirm: (displayName: String, enrolledGradeKey: String?) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedGrade by remember { mutableStateOf(availableGrades.firstOrNull().orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EduWhite,
        title = {
            Text("إضافة طالب جديد", style = MaterialTheme.typography.titleMedium, color = EduInk)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم الطالب") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = EduFieldBg,
                        unfocusedContainerColor = EduFieldBg,
                        focusedBorderColor = EduPurple,
                        unfocusedBorderColor = EduLine
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_add_student_name_input")
                )
                if (availableGrades.isNotEmpty()) {
                    Text("تعيين الصف الدراسي:", style = MaterialTheme.typography.labelSmall, color = EduMuted)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availableGrades.forEach { grade ->
                            EduPill(
                                text = com.example.domain.curriculum.CurriculumDisplayFormatter.gradeDisplayName(grade, gradeNamesByKey),
                                active = selectedGrade.equals(grade, ignoreCase = true),
                                onClick = {
                                    selectedGrade = if (selectedGrade.equals(grade, ignoreCase = true)) "" else grade
                                },
                                testTag = "admin_new_student_grade_$grade"
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.trim().isNotEmpty(),
                onClick = { onConfirm(name.trim(), selectedGrade.trim().takeIf { it.isNotBlank() }) },
                colors = ButtonDefaults.buttonColors(containerColor = EduPurple, contentColor = EduWhite),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("admin_confirm_new_student_button")
            ) {
                Text("حفظ الطالب")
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
private fun AssignStudentsToClassroomDialog(
    classroom: WorkspaceSummary,
    students: List<LearnerProfile>,
    gradeNamesByKey: Map<String, String> = emptyMap(),
    onToggleStudent: (student: LearnerProfile, assignToClass: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val classroomGradeLabel = com.example.domain.curriculum.CurriculumDisplayFormatter.gradeDisplayName(
        classroom.gradeKey,
        gradeNamesByKey,
        classroom.title
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EduWhite,
        title = {
            Text(
                text = "تعيين طلاب لـ$classroomGradeLabel",
                style = MaterialTheme.typography.titleMedium,
                color = EduInk
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = classroom.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = EduMuted
                )
                if (students.isEmpty()) {
                    Text("لا يوجد طلاب مضافون بعد.", style = MaterialTheme.typography.bodyMedium, color = EduInk)
                } else {
                    students.forEach { student ->
                        val assignedHere = student.enrolledGradeKey.equals(classroom.gradeKey, ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (assignedHere) EduMint.copy(alpha = 0.45f) else EduFieldBg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .minimumInteractiveComponentSize()
                                .clickable { onToggleStudent(student, !assignedHere) }
                                .testTag("admin_dialog_toggle_student_${student.userId}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = student.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = EduInk,
                                        fontWeight = if (assignedHere) FontWeight.Bold else FontWeight.Normal
                                    )
                                    val otherGrade = student.enrolledGradeKey?.takeIf {
                                        it.isNotBlank() && !it.equals(classroom.gradeKey, ignoreCase = true)
                                    }
                                    if (otherGrade != null) {
                                        val otherGradeLabel = com.example.domain.curriculum.CurriculumDisplayFormatter.gradeDisplayName(otherGrade, gradeNamesByKey)
                                        Text(
                                            text = "مسجّل حالياً في $otherGradeLabel (سيتم نقله)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EduOrange
                                        )
                                    }
                                }
                                Checkbox(
                                    checked = assignedHere,
                                    onCheckedChange = { checked -> onToggleStudent(student, checked) },
                                    colors = CheckboxDefaults.colors(checkedColor = EduGreen)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("admin_dialog_assign_done_button")
            ) {
                Text("تم", color = EduGreenDark, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ParentAccountCard(
    parent: ParentProfile,
    linkedStudents: List<LearnerProfile>,
    gradeNamesByKey: Map<String, String> = emptyMap(),
    onManageLinks: () -> Unit,
    onDeleteParent: () -> Unit
) {
    EduPanel(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_parent_card_${parent.userId}"),
        borderColor = if (linkedStudents.isNotEmpty()) EduGreen.copy(alpha = 0.45f) else EduLine
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = EduMint.copy(alpha = 0.65f),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.FamilyRestroom,
                        contentDescription = null,
                        tint = EduGreenDark,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = parent.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = EduInk,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (linkedStudents.isEmpty()) {
                        if (parent.isDefault) "وضع عام: يعرض كل الطلاب ما لم يُربط بطالب محدد"
                        else "غير مرتبط بأي طالب بعد"
                    } else {
                        "مرتبط بـ ${linkedStudents.size} طالب"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = EduMuted
                )
            }
            OutlinedButton(
                onClick = onManageLinks,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, EduGreenDark.copy(alpha = 0.5f)),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("admin_manage_parent_links_${parent.userId}")
            ) {
                Icon(Icons.Rounded.Link, contentDescription = null, tint = EduGreenDark, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("ربط الطلاب", style = MaterialTheme.typography.labelSmall, color = EduGreenDark, fontWeight = FontWeight.Bold)
            }
            if (!parent.isDefault && parent.userId != ParentProfile.DEFAULT_PARENT_ID) {
                IconButton(
                    onClick = onDeleteParent,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("admin_delete_parent_${parent.userId}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "حذف ولي الأمر",
                        tint = EduRed
                    )
                }
            }
        }
        if (linkedStudents.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                linkedStudents.forEach { student ->
                    val gradeTag = student.enrolledGradeKey?.takeIf { it.isNotBlank() }?.let { raw ->
                        com.example.domain.curriculum.CurriculumDisplayFormatter.gradeDisplayName(raw, gradeNamesByKey)
                    } ?: "عام"
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = EduMint.copy(alpha = 0.4f)
                    ) {
                        Text(
                            text = "${student.displayName} • $gradeTag",
                            style = MaterialTheme.typography.labelSmall,
                            color = EduGreenDark,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AddParentAccountDialog(
    onConfirm: (displayName: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EduWhite,
        title = {
            Text("إضافة حساب ولي أمر", style = MaterialTheme.typography.titleMedium, color = EduInk)
        },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("اسم ولي الأمر") },
                placeholder = { Text("مثال: والد الطالب أحمد") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = EduFieldBg,
                    unfocusedContainerColor = EduFieldBg,
                    focusedBorderColor = EduGreenDark,
                    unfocusedBorderColor = EduLine
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_add_parent_name_input")
            )
        },
        confirmButton = {
            Button(
                enabled = name.trim().isNotEmpty(),
                onClick = { onConfirm(name.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = EduGreenDark, contentColor = EduWhite),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("admin_confirm_add_parent_button")
            ) {
                Text("حفظ ولي الأمر")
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
private fun LinkStudentsToParentDialog(
    parent: ParentProfile,
    students: List<LearnerProfile>,
    linkedStudentIds: Set<String>,
    gradeNamesByKey: Map<String, String> = emptyMap(),
    onToggleLink: (studentUserId: String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EduWhite,
        title = {
            Text(
                text = "ربط الطلاب بـ ${parent.displayName}",
                style = MaterialTheme.typography.titleMedium,
                color = EduInk
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "اختر الطالب أو الطلاب الذين يتابعهم ولي الأمر:",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduMuted
                )
                if (students.isEmpty()) {
                    Text("لا يوجد طلاب مسجّلون بعد.", style = MaterialTheme.typography.bodyMedium, color = EduInk)
                } else {
                    students.forEach { student ->
                        val isLinked = student.userId in linkedStudentIds
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isLinked) EduMint.copy(alpha = 0.45f) else EduFieldBg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .minimumInteractiveComponentSize()
                                .clickable { onToggleLink(student.userId) }
                                .testTag("admin_dialog_toggle_parent_student_${student.userId}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = student.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = EduInk,
                                        fontWeight = if (isLinked) FontWeight.Bold else FontWeight.Normal
                                    )
                                    val studentGradeLabel = student.enrolledGradeKey?.takeIf { it.isNotBlank() }?.let { raw ->
                                        com.example.domain.curriculum.CurriculumDisplayFormatter.gradeDisplayName(raw, gradeNamesByKey)
                                    } ?: "غير مسجّل في صف"
                                    Text(
                                        text = studentGradeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EduMuted
                                    )
                                }
                                Checkbox(
                                    checked = isLinked,
                                    onCheckedChange = { onToggleLink(student.userId) },
                                    colors = CheckboxDefaults.colors(checkedColor = EduGreenDark)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("admin_dialog_parent_link_done_button")
            ) {
                Text("تم", color = EduGreenDark, fontWeight = FontWeight.Bold)
            }
        }
    )
}
