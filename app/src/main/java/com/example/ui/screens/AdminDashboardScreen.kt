package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.UserAccountEntity
import com.example.model.LearnerProfile
import com.example.model.ParentProfile
import com.example.model.TeacherProfile
import com.example.model.WorkspaceSummary
import com.example.ui.CurriculumCatalogEntryItem
import com.example.ui.CurriculumComponentOption
import com.example.ui.components.AddComponentDialog
import com.example.ui.components.AddEditGradeDialog
import com.example.ui.components.AddEditParentDialog
import com.example.ui.components.AddEditSubjectDialog
import com.example.ui.components.AddEditTermDialog
import com.example.ui.components.AddEditUserDialog
import com.example.ui.components.AdminGradeRowModel
import com.example.ui.components.AdminStudentGradeFilter
import com.example.ui.components.AdminUserEditTarget
import com.example.ui.components.AdminUserRoleFilter
import com.example.ui.components.ConfirmAdminActionDialog
import com.example.ui.components.ParentStudentLinkBottomSheet
import com.example.ui.components.RenameComponentDialog
import com.example.ui.components.adminClassesTabItems
import com.example.ui.components.adminParentsTabItems
import com.example.ui.components.adminSubjectsTabItems
import com.example.ui.components.adminUsersTabItems
import com.example.ui.theme.EduAmberWarning
import com.example.ui.theme.EduAmberWarningBg
import java.util.Locale

private enum class AdminDashboardTab(
    val labelAr: String,
    val tagSuffix: String,
    val fabLabelAr: String,
    val icon: ImageVector
) {
    CLASSES("الصفوف", "classes", "إضافة صف", Icons.Rounded.School),
    SUBJECTS("المواد والأقسام", "subjects", "إضافة مادة", Icons.AutoMirrored.Rounded.MenuBook),
    STUDENTS("الطلاب", "students", "إضافة مستخدم", Icons.Rounded.Groups),
    PARENTS("أولياء الأمور", "parents", "إضافة ولي أمر", Icons.Rounded.FamilyRestroom)
}

private sealed class AdminConfirmTarget {
    data class DeleteGrade(val row: AdminGradeRowModel) : AdminConfirmTarget()
    data class DeleteTerm(val term: CurriculumCatalogEntryItem) : AdminConfirmTarget()
    data class DeleteSubject(val subject: CurriculumCatalogEntryItem) : AdminConfirmTarget()
    data class UnlinkComponent(val subjectKey: String, val component: CurriculumComponentOption) : AdminConfirmTarget()
    data class DeleteLearner(val learner: LearnerProfile) : AdminConfirmTarget()
    data class DeleteTeacher(val teacher: TeacherProfile) : AdminConfirmTarget()
    data class DeleteParent(val parent: ParentProfile) : AdminConfirmTarget()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    workspaces: List<WorkspaceSummary>,
    activeWorkspaceId: String?,
    availableLearners: List<LearnerProfile>,
    activeLearner: LearnerProfile,
    onCreateClassroom: (gradeKey: String, title: String) -> Unit,
    onOpenClassInLibrary: (workspaceId: String) -> Unit,
    onDeleteClassroom: (workspaceId: String) -> Unit,
    onAddLearner: (displayName: String, enrolledGradeKey: String?) -> Unit,
    onUpdateLearnerGrade: (userId: String, enrolledGradeKey: String?) -> Unit,
    onDeleteLearner: (userId: String) -> Unit,
    availableParents: List<ParentProfile> = listOf(ParentProfile.DEFAULT),
    parentLinksByParentId: Map<String, List<String>> = emptyMap(),
    onAddParent: (displayName: String) -> Unit = {},
    onRenameParent: (parentUserId: String, newDisplayName: String) -> Unit = { _, _ -> },
    onDeleteParent: (parentUserId: String) -> Unit = {},
    onToggleParentStudentLink: (parentUserId: String, studentUserId: String) -> Unit = { _, _ -> },
    availableTeachers: List<TeacherProfile> = emptyList(),
    onAddTeacher: (displayName: String, assignedGradeKey: String?) -> Unit = { _, _ -> },
    onUpdateUserProfileDetails: (userId: String, role: String, displayName: String, gradeKey: String?) -> Unit = { _, _, _, _ -> },
    onDeleteTeacher: (teacherUserId: String) -> Unit = {},
    gradeNamesByKey: Map<String, String> = emptyMap(),
    curriculumAllGrades: List<CurriculumCatalogEntryItem> = emptyList(),
    curriculumAllSubjects: List<CurriculumCatalogEntryItem> = emptyList(),
    curriculumAllTerms: List<CurriculumCatalogEntryItem> = emptyList(),
    curriculumGradeSubjects: Map<String, Set<String>> = emptyMap(),
    curriculumSubjectGrades: Map<String, Set<String>> = emptyMap(),
    curriculumGradeTerms: Map<String, Set<String>> = emptyMap(),
    curriculumAllComponentsBySubject: Map<String, List<CurriculumComponentOption>> = emptyMap(),
    onActivateOrAddGrade: ((gradeKey: String?, displayName: String, termKeys: Set<String>, createWorkspace: Boolean) -> Unit)? = null,
    onAddCurriculumGrade: (gradeKey: String, displayName: String, termKeys: Set<String>) -> Unit = { _, _, _ -> },
    onUpdateCurriculumGrade: (gradeKey: String, displayName: String, enabled: Boolean, termKeys: Set<String>) -> Unit = { _, _, _, _ -> },
    onDeleteOrDisableCurriculumGrade: (gradeKey: String) -> Unit = {},
    onUpdateClassroomTitle: (workspaceId: String, newTitle: String) -> Unit = { _, _ -> },
    onAddCurriculumTerm: (termKey: String, displayName: String) -> Unit = { _, _ -> },
    onUpdateCurriculumTerm: (termKey: String, displayName: String, enabled: Boolean) -> Unit = { _, _, _ -> },
    onDeleteOrDisableCurriculumTerm: (termKey: String) -> Unit = {},
    onAddCurriculumSubject: (subjectKey: String, displayName: String, gradeKeys: Set<String>) -> Unit = { _, _, _ -> },
    onUpdateCurriculumSubject: (subjectKey: String, displayName: String, enabled: Boolean, gradeKeys: Set<String>) -> Unit = { _, _, _, _ -> },
    onDeleteOrDisableCurriculumSubject: (subjectKey: String) -> Unit = {},
    onRegisterCurriculumComponent: (subjectKey: String, componentKey: String, displayName: String) -> Unit = { _, _, _ -> },
    onRenameCurriculumComponent: (componentKey: String, newDisplayName: String) -> Unit = { _, _ -> },
    onToggleCurriculumComponentEnabled: (componentKey: String, enabled: Boolean) -> Unit = { _, _ -> },
    onUnlinkOrDisableSubjectComponent: (subjectKey: String, componentKey: String) -> Unit = { _, _ -> },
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
    var termsExpanded by rememberSaveable { mutableStateOf(false) }
    var referenceCatalogExpanded by rememberSaveable { mutableStateOf(false) }
    var subjectQuery by rememberSaveable { mutableStateOf("") }
    var subjectGradeFilter by rememberSaveable { mutableStateOf("") }
    var subjectsActiveOnly by rememberSaveable { mutableStateOf(true) }
    var userQuery by rememberSaveable { mutableStateOf("") }
    var userRoleFilterName by rememberSaveable { mutableStateOf(AdminUserRoleFilter.ALL.name) }
    var studentGradeFilterName by rememberSaveable { mutableStateOf(AdminStudentGradeFilter.ALL.name) }
    var studentSelectedGradeKey by rememberSaveable { mutableStateOf("") }

    var showGradeDialog by remember { mutableStateOf(false) }
    var editingGrade by remember { mutableStateOf<AdminGradeRowModel?>(null) }
    var showTermDialog by remember { mutableStateOf(false) }
    var editingTerm by remember { mutableStateOf<CurriculumCatalogEntryItem?>(null) }
    var showSubjectDialog by remember { mutableStateOf(false) }
    var editingSubject by remember { mutableStateOf<CurriculumCatalogEntryItem?>(null) }
    var addComponentForSubject by remember { mutableStateOf<Pair<String, String>?>(null) }
    var renameComponentTarget by remember { mutableStateOf<CurriculumComponentOption?>(null) }
    var showUserDialog by remember { mutableStateOf(false) }
    var editingUser by remember { mutableStateOf<AdminUserEditTarget?>(null) }
    var showParentDialog by remember { mutableStateOf(false) }
    var editingParent by remember { mutableStateOf<ParentProfile?>(null) }
    var linkingParent by remember { mutableStateOf<ParentProfile?>(null) }
    var confirmTarget by remember { mutableStateOf<AdminConfirmTarget?>(null) }

    val effectiveGradeNames = remember(gradeNamesByKey, curriculumAllGrades, workspaces) {
        buildMap {
            putAll(gradeNamesByKey)
            curriculumAllGrades.forEach { put(it.key.uppercase(Locale.ROOT), it.displayName) }
            workspaces.forEach { ws ->
                val key = ws.gradeKey.uppercase(Locale.ROOT)
                if (!containsKey(key)) put(key, ws.title)
            }
        }
    }

    val effectiveTermNames = remember(curriculumAllTerms) {
        curriculumAllTerms.associate { it.key.uppercase(Locale.ROOT) to it.displayName }
    }

    val allGradeRows = remember(
        curriculumAllGrades,
        workspaces,
        availableLearners,
        curriculumGradeSubjects,
        curriculumGradeTerms,
        effectiveGradeNames
    ) {
        val workspaceByGrade = workspaces.associateBy { it.gradeKey.uppercase(Locale.ROOT) }
        val studentsByGrade = availableLearners
            .mapNotNull { it.enrolledGradeKey?.uppercase(Locale.ROOT) }
            .groupingBy { it }
            .eachCount()

        val rows = mutableListOf<AdminGradeRowModel>()
        val seenKeys = mutableSetOf<String>()

        curriculumAllGrades.forEach { entry ->
            val key = entry.key.uppercase(Locale.ROOT)
            seenKeys += key
            rows += AdminGradeRowModel(
                gradeKey = key,
                displayName = entry.displayName,
                isEnabled = entry.isEnabled,
                isBuiltIn = entry.isBuiltIn,
                isCatalogEntry = true,
                workspace = workspaceByGrade[key],
                studentsCount = studentsByGrade[key] ?: 0,
                subjectsCount = curriculumGradeSubjects[key].orEmpty().size,
                activeTermKeys = curriculumGradeTerms[key].orEmpty()
            )
        }
        workspaces.forEach { ws ->
            val key = ws.gradeKey.uppercase(Locale.ROOT)
            if (seenKeys.add(key)) {
                rows += AdminGradeRowModel(
                    gradeKey = key,
                    displayName = effectiveGradeNames[key] ?: ws.title,
                    isEnabled = true,
                    isBuiltIn = false,
                    isCatalogEntry = false,
                    workspace = ws,
                    studentsCount = studentsByGrade[key] ?: 0,
                    subjectsCount = curriculumGradeSubjects[key].orEmpty().size,
                    activeTermKeys = curriculumGradeTerms[key].orEmpty()
                )
            }
        }
        rows.sortedWith(compareBy({ gradeSortOrder(it.gradeKey) }, { it.gradeKey }))
    }

    val activeGradeRows = remember(allGradeRows) {
        allGradeRows.filter { it.workspace != null || it.studentsCount > 0 || !it.isBuiltIn }
    }
    val referenceCatalogGrades = remember(allGradeRows) {
        allGradeRows.filter { it.isBuiltIn && it.workspace == null && it.studentsCount == 0 }
    }
    val availableCatalogGradesForAdd = remember(allGradeRows) {
        allGradeRows.filter { it.workspace == null && it.isCatalogEntry && it.isEnabled }
    }

    val filteredActiveGradeRows = remember(activeGradeRows, classQuery) {
        val q = classQuery.trim().lowercase()
        if (q.isBlank()) activeGradeRows else activeGradeRows.filter {
            it.displayName.lowercase().contains(q) ||
                it.gradeKey.lowercase().contains(q) ||
                it.workspace?.title?.lowercase()?.contains(q) == true
        }
    }

    val activeGradeKeys = remember(activeGradeRows) {
        activeGradeRows.filter { it.isEnabled }.map { it.gradeKey }
    }
    val activeGradeKeySet = remember(activeGradeKeys) { activeGradeKeys.toSet() }

    val orderedGradesForFilter = remember(allGradeRows, activeGradeKeySet) {
        allGradeRows
            .filter { it.isCatalogEntry }
            .sortedWith(
                compareByDescending<AdminGradeRowModel> { it.gradeKey in activeGradeKeySet }
                    .thenBy { gradeSortOrder(it.gradeKey) }
                    .thenBy { it.gradeKey }
            )
            .map {
                CurriculumCatalogEntryItem(
                    kind = "GRADE",
                    key = it.gradeKey,
                    displayName = it.displayName,
                    isEnabled = it.isEnabled,
                    isBuiltIn = it.isBuiltIn
                )
            }
    }

    val filteredSubjects = remember(
        curriculumAllSubjects,
        subjectQuery,
        subjectGradeFilter,
        subjectsActiveOnly,
        activeGradeKeySet,
        curriculumSubjectGrades,
        curriculumAllComponentsBySubject
    ) {
        val q = subjectQuery.trim().lowercase()
        curriculumAllSubjects.filter { subject ->
            val linkedGrades = curriculumSubjectGrades[subject.key].orEmpty()
            val matchesGrade = when {
                subjectGradeFilter.isNotBlank() ->
                    subjectGradeFilter.uppercase(Locale.ROOT) in linkedGrades
                activeGradeKeySet.isNotEmpty() && subjectsActiveOnly ->
                    !subject.isBuiltIn || linkedGrades.any { it in activeGradeKeySet }
                else -> true
            }
            val matchesQuery = q.isBlank() ||
                subject.displayName.lowercase().contains(q) ||
                subject.key.lowercase().contains(q) ||
                curriculumAllComponentsBySubject[subject.key].orEmpty().any {
                    it.displayName.lowercase().contains(q)
                }
            matchesGrade && matchesQuery
        }
    }

    val availableGradeKeys = remember(activeGradeKeys, allGradeRows) {
        if (activeGradeKeys.isNotEmpty()) activeGradeKeys
        else allGradeRows.filter { it.isEnabled }.map { it.gradeKey }
    }
    val unassignedStudentsCount = remember(availableLearners) {
        availableLearners.count { it.enrolledGradeKey.isNullOrBlank() }
    }
    val classesCount = activeGradeRows.count { it.isEnabled }
    val userRoleFilter = remember(userRoleFilterName) {
        runCatching { AdminUserRoleFilter.valueOf(userRoleFilterName) }.getOrDefault(AdminUserRoleFilter.ALL)
    }
    val studentGradeFilter = remember(studentGradeFilterName) {
        runCatching { AdminStudentGradeFilter.valueOf(studentGradeFilterName) }.getOrDefault(AdminStudentGradeFilter.ALL)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                modifier = Modifier.height(64.dp),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                ),
                title = {
                    Text(
                        text = "لوحة الإدارة",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                actions = {
                    if (onOpenGlobalSearch != null) {
                        IconButton(
                            onClick = onOpenGlobalSearch,
                            modifier = Modifier.testTag("admin_global_search_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "بحث شامل",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (onExportLearningReport != null) {
                        IconButton(
                            onClick = onExportLearningReport,
                            modifier = Modifier.testTag("admin_export_report_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Assessment,
                                contentDescription = "تصدير تقرير المتابعة",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    when (activeTab) {
                        AdminDashboardTab.CLASSES -> {
                            editingGrade = null
                            showGradeDialog = true
                        }
                        AdminDashboardTab.SUBJECTS -> {
                            editingSubject = null
                            showSubjectDialog = true
                        }
                        AdminDashboardTab.STUDENTS -> {
                            editingUser = null
                            showUserDialog = true
                        }
                        AdminDashboardTab.PARENTS -> {
                            editingParent = null
                            showParentDialog = true
                        }
                    }
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .navigationBarsPadding()
                    .testTag("admin_primary_fab")
            ) {
                Icon(
                    imageVector = when (activeTab) {
                        AdminDashboardTab.CLASSES -> Icons.Rounded.Add
                        AdminDashboardTab.SUBJECTS -> Icons.AutoMirrored.Rounded.MenuBook
                        AdminDashboardTab.STUDENTS -> Icons.Rounded.PersonAdd
                        AdminDashboardTab.PARENTS -> Icons.Rounded.FamilyRestroom
                    },
                    contentDescription = null
                )
                Spacer(Modifier.size(8.dp))
                Text(activeTab.fabLabelAr)
            }
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val maxContentWidth = if (maxWidth >= 840.dp) 960.dp else 640.dp
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = maxContentWidth)
                        .testTag("admin_dashboard_list"),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = 88.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "admin_kpi_row") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max)
                                .testTag("admin_kpi_row"),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AdminKpiCard(
                                label = "الصفوف النشطة",
                                value = classesCount.toString(),
                                icon = Icons.Rounded.School,
                                accentColor = MaterialTheme.colorScheme.primary,
                                iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                containerColor = MaterialTheme.colorScheme.surface,
                                selected = activeTab == AdminDashboardTab.CLASSES,
                                onClick = { activeTabName = AdminDashboardTab.CLASSES.name },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .testTag("admin_kpi_classes")
                            )
                            AdminKpiCard(
                                label = "إجمالي الطلاب",
                                value = availableLearners.size.toString(),
                                icon = Icons.Rounded.Groups,
                                accentColor = MaterialTheme.colorScheme.secondary,
                                iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                containerColor = MaterialTheme.colorScheme.surface,
                                selected = activeTab == AdminDashboardTab.STUDENTS &&
                                    studentGradeFilter != AdminStudentGradeFilter.UNASSIGNED,
                                onClick = {
                                    activeTabName = AdminDashboardTab.STUDENTS.name
                                    userRoleFilterName = AdminUserRoleFilter.STUDENTS.name
                                    studentGradeFilterName = AdminStudentGradeFilter.ALL.name
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .testTag("admin_kpi_students")
                            )
                            AdminKpiCard(
                                label = "بلا صف مسجّل",
                                value = unassignedStudentsCount.toString(),
                                icon = Icons.Rounded.PersonOff,
                                accentColor = if (unassignedStudentsCount > 0) EduAmberWarning
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                iconContainerColor = if (unassignedStudentsCount > 0) EduAmberWarningBg
                                else MaterialTheme.colorScheme.surfaceVariant,
                                containerColor = if (unassignedStudentsCount > 0) EduAmberWarningBg.copy(alpha = 0.42f)
                                else MaterialTheme.colorScheme.surface,
                                selected = activeTab == AdminDashboardTab.STUDENTS &&
                                    studentGradeFilter == AdminStudentGradeFilter.UNASSIGNED,
                                onClick = {
                                    activeTabName = AdminDashboardTab.STUDENTS.name
                                    userRoleFilterName = AdminUserRoleFilter.STUDENTS.name
                                    studentGradeFilterName = AdminStudentGradeFilter.UNASSIGNED.name
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .testTag("admin_kpi_unassigned")
                            )
                        }
                    }

                    item(key = "admin_tabs_bar") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_tabs_bar")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AdminDashboardTab.entries.forEach { tab ->
                                    val selected = activeTab == tab
                                    Surface(
                                        onClick = { activeTabName = tab.name },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                        else Color.Transparent,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("admin_tab_${tab.tagSuffix}")
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 4.dp, vertical = 6.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = tab.icon,
                                                contentDescription = null,
                                                tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = tab.labelAr,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    when (activeTab) {
                        AdminDashboardTab.CLASSES -> adminClassesTabItems(
                            gradeRows = filteredActiveGradeRows,
                            referenceCatalogGrades = referenceCatalogGrades,
                            hasAnyActiveGrades = activeGradeRows.isNotEmpty(),
                            terms = curriculumAllTerms,
                            termNamesByKey = effectiveTermNames,
                            classQuery = classQuery,
                            onClassQueryChange = { classQuery = it },
                            onOpenLibrary = onOpenLibrary,
                            onOpenClassInLibrary = onOpenClassInLibrary,
                            onActivateReferenceGrade = { row ->
                                if (onActivateOrAddGrade != null) {
                                    onActivateOrAddGrade(row.gradeKey, row.displayName, row.activeTermKeys, true)
                                } else {
                                    onCreateClassroom(row.gradeKey, row.displayName)
                                }
                            },
                            onEditGrade = { row ->
                                editingGrade = row
                                showGradeDialog = true
                            },
                            onDeleteGrade = { row ->
                                confirmTarget = AdminConfirmTarget.DeleteGrade(row)
                            },
                            onAddTerm = {
                                editingTerm = null
                                showTermDialog = true
                            },
                            onEditTerm = { term ->
                                editingTerm = term
                                showTermDialog = true
                            },
                            onDeleteTerm = { term ->
                                confirmTarget = AdminConfirmTarget.DeleteTerm(term)
                            },
                            termsExpanded = termsExpanded,
                            onToggleTermsExpanded = { termsExpanded = !termsExpanded },
                            referenceCatalogExpanded = referenceCatalogExpanded,
                            onToggleReferenceCatalogExpanded = {
                                referenceCatalogExpanded = !referenceCatalogExpanded
                            }
                        )

                        AdminDashboardTab.SUBJECTS -> adminSubjectsTabItems(
                            subjects = filteredSubjects,
                            allGrades = orderedGradesForFilter.ifEmpty { curriculumAllGrades },
                            subjectGrades = curriculumSubjectGrades,
                            allComponentsBySubject = curriculumAllComponentsBySubject,
                            selectedGradeFilter = subjectGradeFilter,
                            onSelectGradeFilter = { subjectGradeFilter = it },
                            subjectQuery = subjectQuery,
                            onSubjectQueryChange = { subjectQuery = it },
                            onEditSubject = { subject ->
                                editingSubject = subject
                                showSubjectDialog = true
                            },
                            onDeleteSubject = { subject ->
                                confirmTarget = AdminConfirmTarget.DeleteSubject(subject)
                            },
                            onAddComponent = { key, name ->
                                addComponentForSubject = key to name
                            },
                            onRenameComponent = { _, comp ->
                                renameComponentTarget = comp
                            },
                            onToggleComponentEnabled = onToggleCurriculumComponentEnabled,
                            onUnlinkComponent = { subjectKey, comp ->
                                confirmTarget = AdminConfirmTarget.UnlinkComponent(subjectKey, comp)
                            },
                            subjectsActiveOnly = subjectsActiveOnly,
                            onToggleSubjectsActiveOnly = { subjectsActiveOnly = it },
                            hasActiveClasses = activeGradeKeySet.isNotEmpty()
                        )

                        AdminDashboardTab.STUDENTS -> adminUsersTabItems(
                            learners = availableLearners,
                            teachers = availableTeachers,
                            gradeNamesByKey = effectiveGradeNames,
                            availableGradeKeys = availableGradeKeys,
                            roleFilter = userRoleFilter,
                            onRoleFilterChange = { userRoleFilterName = it.name },
                            gradeFilter = studentGradeFilter,
                            onGradeFilterChange = { studentGradeFilterName = it.name },
                            selectedGradeKey = studentSelectedGradeKey,
                            onSelectedGradeKeyChange = { studentSelectedGradeKey = it },
                            query = userQuery,
                            onQueryChange = { userQuery = it },
                            onUpdateLearnerGrade = onUpdateLearnerGrade,
                            onEditUser = { target ->
                                editingUser = target
                                showUserDialog = true
                            },
                            onDeleteLearner = { learner ->
                                confirmTarget = AdminConfirmTarget.DeleteLearner(learner)
                            },
                            onDeleteTeacher = { teacher ->
                                confirmTarget = AdminConfirmTarget.DeleteTeacher(teacher)
                            }
                        )

                        AdminDashboardTab.PARENTS -> adminParentsTabItems(
                            parents = availableParents,
                            learners = availableLearners,
                            parentLinksByParentId = parentLinksByParentId,
                            gradeNamesByKey = effectiveGradeNames,
                            onManageLinks = { parent -> linkingParent = parent },
                            onRenameParent = { parent ->
                                editingParent = parent
                                showParentDialog = true
                            },
                            onDeleteParent = { parent ->
                                confirmTarget = AdminConfirmTarget.DeleteParent(parent)
                            }
                        )
                    }
                }
            }
        }
    }

    if (showGradeDialog) {
        AddEditGradeDialog(
            editing = editingGrade,
            allTerms = curriculumAllTerms,
            availableCatalogGrades = availableCatalogGradesForAdd,
            onDismiss = { showGradeDialog = false },
            onSave = { key, name, enabled, termKeys, createWorkspace ->
                if (editingGrade == null) {
                    if (onActivateOrAddGrade != null) {
                        onActivateOrAddGrade(key.ifBlank { null }, name, termKeys, createWorkspace)
                    } else {
                        val existsInCatalog = key.isNotBlank() &&
                            curriculumAllGrades.any { it.key.equals(key, ignoreCase = true) }
                        if (existsInCatalog) {
                            onUpdateCurriculumGrade(key, name, true, termKeys)
                        } else if (key.isNotBlank()) {
                            onAddCurriculumGrade(key, name, termKeys)
                        }
                        if (createWorkspace && key.isNotBlank()) {
                            onCreateClassroom(key, name)
                        }
                    }
                } else {
                    val row = editingGrade!!
                    if (row.isCatalogEntry) {
                        onUpdateCurriculumGrade(key, name, enabled, termKeys)
                    }
                    row.workspace?.let { ws ->
                        if (ws.title != name) onUpdateClassroomTitle(ws.workspaceId, name)
                    }
                }
                showGradeDialog = false
            }
        )
    }

    if (showTermDialog) {
        AddEditTermDialog(
            editing = editingTerm,
            onDismiss = { showTermDialog = false },
            onSave = { key, name, enabled ->
                if (editingTerm == null) {
                    onAddCurriculumTerm(key, name)
                } else {
                    onUpdateCurriculumTerm(key, name, enabled)
                }
                showTermDialog = false
            }
        )
    }

    if (showSubjectDialog) {
        AddEditSubjectDialog(
            editing = editingSubject,
            initialGradeKeys = editingSubject?.let { curriculumSubjectGrades[it.key].orEmpty() }
                ?: if (subjectGradeFilter.isNotBlank()) setOf(subjectGradeFilter)
                else activeGradeKeySet,
            allGrades = orderedGradesForFilter.ifEmpty { curriculumAllGrades },
            onDismiss = { showSubjectDialog = false },
            onSave = { key, name, enabled, gradeKeys ->
                if (editingSubject == null) {
                    onAddCurriculumSubject(key, name, gradeKeys)
                } else {
                    onUpdateCurriculumSubject(key, name, enabled, gradeKeys)
                }
                showSubjectDialog = false
            }
        )
    }

    addComponentForSubject?.let { (subjectKey, subjectName) ->
        AddComponentDialog(
            subjectName = subjectName,
            onDismiss = { addComponentForSubject = null },
            onSave = { componentKey, displayName ->
                onRegisterCurriculumComponent(subjectKey, componentKey, displayName)
                addComponentForSubject = null
            }
        )
    }

    renameComponentTarget?.let { component ->
        RenameComponentDialog(
            component = component,
            onDismiss = { renameComponentTarget = null },
            onSave = { newName ->
                onRenameCurriculumComponent(component.key, newName)
                renameComponentTarget = null
            }
        )
    }

    if (showUserDialog) {
        AddEditUserDialog(
            editing = editingUser,
            availableGradeKeys = availableGradeKeys,
            gradeNamesByKey = effectiveGradeNames,
            onDismiss = { showUserDialog = false },
            onSave = { role, displayName, gradeKey ->
                val target = editingUser
                if (target == null) {
                    if (role == UserAccountEntity.ROLE_TEACHER) {
                        onAddTeacher(displayName, gradeKey)
                    } else {
                        onAddLearner(displayName, gradeKey)
                    }
                } else {
                    onUpdateUserProfileDetails(target.userId, role, displayName, gradeKey)
                }
                showUserDialog = false
            }
        )
    }

    if (showParentDialog) {
        AddEditParentDialog(
            editing = editingParent,
            onDismiss = { showParentDialog = false },
            onSave = { displayName ->
                val target = editingParent
                if (target == null) {
                    onAddParent(displayName)
                } else {
                    onRenameParent(target.userId, displayName)
                }
                showParentDialog = false
            }
        )
    }

    linkingParent?.let { parent ->
        ParentStudentLinkBottomSheet(
            parent = parent,
            learners = availableLearners,
            linkedStudentIds = parentLinksByParentId[parent.userId].orEmpty().toSet(),
            gradeNamesByKey = effectiveGradeNames,
            onToggleLink = { studentId -> onToggleParentStudentLink(parent.userId, studentId) },
            onDismiss = { linkingParent = null }
        )
    }

    confirmTarget?.let { target ->
        val (title, message, onConfirm) = when (target) {
            is AdminConfirmTarget.DeleteGrade -> Triple(
                if (target.row.isBuiltIn) "إزالة أو تعطيل الصف" else "حذف أو تعطيل الصف",
                if (target.row.isBuiltIn) {
                    "سيُزال صف «${target.row.displayName}» من الواجهة إن لم يكن مرتبطاً بكتب أو طلاب (مع بقائه في الدليل المرجعي)، وإلا فسيتم تعطيله لحماية البيانات."
                } else {
                    "سيُحذف صف «${target.row.displayName}» نهائياً إن لم يكن مرتبطاً بكتب أو طلاب، وإلا فسيتم تعطيله لحماية البيانات."
                },
                {
                    if (target.row.isCatalogEntry) {
                        onDeleteOrDisableCurriculumGrade(target.row.gradeKey)
                    } else {
                        target.row.workspace?.let { onDeleteClassroom(it.workspaceId) }
                    }
                }
            )
            is AdminConfirmTarget.DeleteTerm -> Triple(
                "حذف أو تعطيل الفصل الدراسي",
                "سيُحذف «${target.term.displayName}» إن لم يكن مرتبطاً بكتب، وإلا فسيتم تعطيله.",
                { onDeleteOrDisableCurriculumTerm(target.term.key) }
            )
            is AdminConfirmTarget.DeleteSubject -> Triple(
                "حذف أو تعطيل المادة",
                "ستُحذف مادة «${target.subject.displayName}» إن لم تكن مرتبطة بكتب، وإلا فسيتم تعطيلها.",
                { onDeleteOrDisableCurriculumSubject(target.subject.key) }
            )
            is AdminConfirmTarget.UnlinkComponent -> Triple(
                "فصل أو تعطيل القسم",
                "سيُفصل قسم «${target.component.displayName}» عن المادة، وإن لم يكن مرتبطاً بكتب سيُحذف وإلا سيُعطّل.",
                { onUnlinkOrDisableSubjectComponent(target.subjectKey, target.component.key) }
            )
            is AdminConfirmTarget.DeleteLearner -> Triple(
                "حذف حساب الطالب",
                "هل تريد حذف ملف الطالب «${target.learner.displayName}»؟",
                { onDeleteLearner(target.learner.userId) }
            )
            is AdminConfirmTarget.DeleteTeacher -> Triple(
                "حذف حساب المعلم",
                "هل تريد حذف حساب المعلم «${target.teacher.displayName}»؟",
                { onDeleteTeacher(target.teacher.userId) }
            )
            is AdminConfirmTarget.DeleteParent -> Triple(
                "حذف حساب ولي الأمر",
                "هل تريد حذف حساب ولي الأمر «${target.parent.displayName}» وجميع ارتباطاته بالأبناء؟",
                { onDeleteParent(target.parent.userId) }
            )
        }
        ConfirmAdminActionDialog(
            title = title,
            message = message,
            confirmLabel = "تأكيد",
            isDestructive = true,
            onDismiss = { confirmTarget = null },
            onConfirm = {
                onConfirm()
                confirmTarget = null
            }
        )
    }
}

@Composable
private fun AdminKpiCard(
    label: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    iconContainerColor: Color,
    containerColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accentColor.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .heightIn(min = 100.dp)
            .semantics(mergeDescendants = true) {}
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(iconContainerColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = accentColor,
                    maxLines = 1
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Start,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private fun gradeSortOrder(gradeKey: String): Int {
    val match = Regex("^G(\\d{1,2})$", RegexOption.IGNORE_CASE).matchEntire(gradeKey.trim())
    return match?.groupValues?.get(1)?.toIntOrNull() ?: 1000
}
