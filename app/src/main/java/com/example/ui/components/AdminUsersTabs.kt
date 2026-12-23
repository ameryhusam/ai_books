package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.local.UserAccountEntity
import com.example.model.LearnerProfile
import com.example.model.ParentProfile
import com.example.model.TeacherProfile
import com.example.ui.theme.EduAmberWarning
import com.example.ui.theme.EduAmberWarningBg

enum class AdminUserRoleFilter(val labelAr: String) {
    ALL("الكل"),
    STUDENTS("الطلاب"),
    TEACHERS("المعلمون")
}

enum class AdminStudentGradeFilter(val labelAr: String) {
    ALL("كل الصفوف"),
    UNASSIGNED("بلا صف مسجّل"),
    BY_CLASS("حسب الصف")
}

data class AdminUserEditTarget(
    val userId: String,
    val role: String,
    val displayName: String,
    val gradeKey: String?,
    val isDefaultProtected: Boolean
)

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.adminUsersTabItems(
    learners: List<LearnerProfile>,
    teachers: List<TeacherProfile>,
    gradeNamesByKey: Map<String, String>,
    availableGradeKeys: List<String>,
    roleFilter: AdminUserRoleFilter,
    onRoleFilterChange: (AdminUserRoleFilter) -> Unit,
    gradeFilter: AdminStudentGradeFilter,
    onGradeFilterChange: (AdminStudentGradeFilter) -> Unit,
    selectedGradeKey: String,
    onSelectedGradeKeyChange: (String) -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    onUpdateLearnerGrade: (userId: String, gradeKey: String?) -> Unit,
    onEditUser: (AdminUserEditTarget) -> Unit,
    onDeleteLearner: (LearnerProfile) -> Unit,
    onDeleteTeacher: (TeacherProfile) -> Unit
) {
    item(key = "admin_users_filters") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("ابحث بالاسم...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_users_search_input")
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AdminUserRoleFilter.entries.forEach { option ->
                    FilterChip(
                        selected = roleFilter == option,
                        onClick = { onRoleFilterChange(option) },
                        label = { Text(option.labelAr) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("admin_user_role_filter_${option.name.lowercase()}")
                    )
                }
            }
            if (roleFilter != AdminUserRoleFilter.TEACHERS) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AdminStudentGradeFilter.entries.forEach { option ->
                        FilterChip(
                            selected = gradeFilter == option,
                            onClick = { onGradeFilterChange(option) },
                            label = { Text(option.labelAr) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("admin_student_grade_filter_${option.name.lowercase()}")
                        )
                    }
                }
                if (gradeFilter == AdminStudentGradeFilter.BY_CLASS && availableGradeKeys.isNotEmpty()) {
                    EduOrderedFilterDropdown(
                        label = "الصف الدراسي",
                        selectedValue = selectedGradeKey,
                        options = buildList {
                            add(EduDropdownOption("", "كل الصفوف"))
                            availableGradeKeys.forEach { key ->
                                add(EduDropdownOption(key, gradeNamesByKey[key] ?: key))
                            }
                        },
                        onSelect = onSelectedGradeKeyChange,
                        testTag = "admin_student_grade_dropdown"
                    )
                }
            }
        }
    }

    val normalizedQuery = query.trim().lowercase()
    val visibleLearners = if (roleFilter == AdminUserRoleFilter.TEACHERS) {
        emptyList()
    } else {
        learners.filter { learner ->
            val matchesQuery = normalizedQuery.isBlank() ||
                learner.displayName.lowercase().contains(normalizedQuery)
            val matchesGrade = when (gradeFilter) {
                AdminStudentGradeFilter.ALL -> true
                AdminStudentGradeFilter.UNASSIGNED -> learner.enrolledGradeKey.isNullOrBlank()
                AdminStudentGradeFilter.BY_CLASS -> selectedGradeKey.isBlank() ||
                    learner.enrolledGradeKey.equals(selectedGradeKey, ignoreCase = true)
            }
            matchesQuery && matchesGrade
        }
    }

    val visibleTeachers = if (roleFilter == AdminUserRoleFilter.STUDENTS) {
        emptyList()
    } else {
        teachers.filter { teacher ->
            normalizedQuery.isBlank() || teacher.displayName.lowercase().contains(normalizedQuery)
        }
    }

    if (visibleLearners.isEmpty() && visibleTeachers.isEmpty()) {
        item(key = "admin_users_empty") {
            AdminEmptyStateCard(
                icon = Icons.Rounded.Person,
                title = "لا يوجد مستخدمون مطابقون",
                subtitle = "استخدم زر «إضافة مستخدم» في الأسفل لإضافة طالب أو معلم جديد."
            )
        }
    } else {
        items(visibleLearners, key = { "student_${it.userId}" }) { learner ->
            AdminStudentCard(
                learner = learner,
                gradeNamesByKey = gradeNamesByKey,
                availableGradeKeys = availableGradeKeys,
                onUpdateGrade = { onUpdateLearnerGrade(learner.userId, it) },
                onEdit = {
                    onEditUser(
                        AdminUserEditTarget(
                            userId = learner.userId,
                            role = UserAccountEntity.ROLE_LEARNER,
                            displayName = learner.displayName,
                            gradeKey = learner.enrolledGradeKey,
                            isDefaultProtected = learner.userId == LearnerProfile.DEFAULT_USER_ID
                        )
                    )
                },
                onDelete = { onDeleteLearner(learner) }
            )
        }
        items(visibleTeachers, key = { "teacher_${it.userId}" }) { teacher ->
            AdminTeacherCard(
                teacher = teacher,
                gradeNamesByKey = gradeNamesByKey,
                onEdit = {
                    onEditUser(
                        AdminUserEditTarget(
                            userId = teacher.userId,
                            role = UserAccountEntity.ROLE_TEACHER,
                            displayName = teacher.displayName,
                            gradeKey = teacher.assignedGradeKey,
                            isDefaultProtected = false
                        )
                    )
                },
                onDelete = { onDeleteTeacher(teacher) }
            )
        }
    }
}

@Composable
private fun AdminStudentCard(
    learner: LearnerProfile,
    gradeNamesByKey: Map<String, String>,
    availableGradeKeys: List<String>,
    onUpdateGrade: (String?) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val gradeKey = learner.enrolledGradeKey?.uppercase()
    val gradeLabel = gradeKey?.let { gradeNamesByKey[it] ?: it }
    val isDefault = learner.userId == LearnerProfile.DEFAULT_USER_ID
    val initial = learner.displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "ط"
    var gradeMenuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (gradeLabel == null) EduAmberWarning.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_dashboard_student_card_${learner.userId}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (gradeLabel == null) EduAmberWarningBg
                            else MaterialTheme.colorScheme.primaryContainer
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = if (gradeLabel == null) EduAmberWarning
                        else MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = learner.displayName,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        AdminStatusBadge(
                            label = "طالب",
                            bgColor = MaterialTheme.colorScheme.primaryContainer,
                            textColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Text(
                        text = if (gradeLabel != null) "الصف المسجّل: $gradeLabel" else "بلا صف مسجّل",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (gradeLabel != null) MaterialTheme.colorScheme.onSurfaceVariant
                        else EduAmberWarning
                    )
                }
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("admin_user_edit_${learner.userId}")
                ) {
                    Icon(
                        Icons.Outlined.Edit,
                        contentDescription = "تعديل ${learner.displayName}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                if (!isDefault) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("admin_user_delete_${learner.userId}")
                    ) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = "حذف ${learner.displayName}",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            if (availableGradeKeys.isNotEmpty()) {
                Box {
                    Surface(
                        onClick = { gradeMenuExpanded = true },
                        shape = RoundedCornerShape(10.dp),
                        color = if (gradeLabel == null) EduAmberWarningBg.copy(alpha = 0.7f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        border = BorderStroke(
                            1.dp,
                            if (gradeLabel == null) EduAmberWarning.copy(alpha = 0.35f)
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("admin_student_assign_grade_${learner.userId}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (gradeLabel != null) "تعيين الصف: $gradeLabel" else "اختر الصف الدراسي للطالب",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (gradeLabel == null) EduAmberWarning else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "تغيير الصف",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = gradeMenuExpanded,
                        onDismissRequest = { gradeMenuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("بلا صف مسجّل") },
                            trailingIcon = if (gradeKey.isNullOrBlank()) {
                                { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            } else null,
                            onClick = {
                                gradeMenuExpanded = false
                                onUpdateGrade(null)
                            }
                        )
                        availableGradeKeys.forEach { key ->
                            val selected = gradeKey.equals(key, ignoreCase = true)
                            DropdownMenuItem(
                                text = { Text(gradeNamesByKey[key] ?: key) },
                                trailingIcon = if (selected) {
                                    { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                } else null,
                                onClick = {
                                    gradeMenuExpanded = false
                                    onUpdateGrade(key)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminTeacherCard(
    teacher: TeacherProfile,
    gradeNamesByKey: Map<String, String>,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val gradeLabel = teacher.assignedGradeKey?.uppercase()?.let { gradeNamesByKey[it] ?: it }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_dashboard_teacher_card_${teacher.userId}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.School,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = teacher.displayName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    AdminStatusBadge(
                        label = "معلم",
                        bgColor = MaterialTheme.colorScheme.secondaryContainer,
                        textColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                Text(
                    text = if (gradeLabel != null) "الصف المعيّن: $gradeLabel" else "غير مقيد بصف محدد",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onEdit,
                modifier = Modifier.testTag("admin_user_edit_${teacher.userId}")
            ) {
                Icon(
                    Icons.Outlined.Edit,
                    contentDescription = "تعديل ${teacher.displayName}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("admin_user_delete_${teacher.userId}")
            ) {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = "حذف ${teacher.displayName}",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.adminParentsTabItems(
    parents: List<ParentProfile>,
    learners: List<LearnerProfile>,
    parentLinksByParentId: Map<String, List<String>>,
    gradeNamesByKey: Map<String, String>,
    onManageLinks: (ParentProfile) -> Unit,
    onRenameParent: (ParentProfile) -> Unit,
    onDeleteParent: (ParentProfile) -> Unit
) {
    if (parents.isEmpty()) {
        item(key = "admin_parents_empty") {
            AdminEmptyStateCard(
                icon = Icons.Rounded.FamilyRestroom,
                title = "لا يوجد أولياء أمور مسجلون",
                subtitle = "استخدم زر «إضافة ولي أمر» في الأسفل لإنشاء حساب جديد."
            )
        }
    } else {
        items(parents, key = { "parent_${it.userId}" }) { parent ->
            val linkedIds = parentLinksByParentId[parent.userId].orEmpty().toSet()
            val linkedChildren = learners.filter { it.userId in linkedIds }
            val isDefault = parent.userId == ParentProfile.DEFAULT_PARENT_ID

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_parent_card_${parent.userId}")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.FamilyRestroom,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = parent.displayName,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (linkedChildren.isEmpty()) "لا يوجد أبناء مرتبطون بعد"
                                else "${linkedChildren.size} ابن مرتبط",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { onRenameParent(parent) },
                            modifier = Modifier.testTag("admin_parent_edit_${parent.userId}")
                        ) {
                            Icon(
                                Icons.Outlined.Edit,
                                contentDescription = "تعديل ${parent.displayName}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        if (!isDefault) {
                            IconButton(
                                onClick = { onDeleteParent(parent) },
                                modifier = Modifier.testTag("admin_parent_delete_${parent.userId}")
                            ) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = "حذف ${parent.displayName}",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    if (linkedChildren.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            linkedChildren.forEach { child ->
                                val gradeName = child.enrolledGradeKey?.uppercase()?.let { key ->
                                    gradeNamesByKey[key] ?: key
                                }
                                val chipText = if (!gradeName.isNullOrBlank()) {
                                    "${child.displayName} • $gradeName"
                                } else {
                                    child.displayName
                                }
                                AdminStatusBadge(
                                    label = chipText,
                                    bgColor = MaterialTheme.colorScheme.primaryContainer,
                                    textColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    FilledTonalButton(
                        onClick = { onManageLinks(parent) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("admin_parent_manage_links_${parent.userId}")
                    ) {
                        Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("ربط أو فصل الأبناء")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditUserDialog(
    editing: AdminUserEditTarget?,
    availableGradeKeys: List<String>,
    gradeNamesByKey: Map<String, String>,
    onDismiss: () -> Unit,
    onSave: (role: String, displayName: String, gradeKey: String?) -> Unit
) {
    var displayName by remember(editing) { mutableStateOf(editing?.displayName ?: "") }
    var role by remember(editing) { mutableStateOf(editing?.role ?: UserAccountEntity.ROLE_LEARNER) }
    var selectedGrade by remember(editing) { mutableStateOf(editing?.gradeKey?.uppercase().orEmpty()) }
    val roleLocked = editing?.isDefaultProtected == true

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editing == null) "إضافة مستخدم جديد" else "تعديل بيانات المستخدم") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("الاسم الكامل") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_dialog_user_name")
                )
                if (!roleLocked) {
                    Text("نوع الحساب:", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = role == UserAccountEntity.ROLE_LEARNER,
                            onClick = { role = UserAccountEntity.ROLE_LEARNER },
                            label = { Text("طالب") },
                            modifier = Modifier.testTag("admin_dialog_user_role_student")
                        )
                        FilterChip(
                            selected = role == UserAccountEntity.ROLE_TEACHER,
                            onClick = { role = UserAccountEntity.ROLE_TEACHER },
                            label = { Text("معلم") },
                            modifier = Modifier.testTag("admin_dialog_user_role_teacher")
                        )
                    }
                }
                if (availableGradeKeys.isNotEmpty()) {
                    EduOrderedFilterDropdown(
                        label = if (role == UserAccountEntity.ROLE_LEARNER) "الصف المسجّل" else "الصف المعيّن (اختياري)",
                        selectedValue = selectedGrade,
                        options = buildList {
                            add(EduDropdownOption("", "بلا صف محدد"))
                            availableGradeKeys.forEach { key ->
                                add(EduDropdownOption(key, gradeNamesByKey[key] ?: key))
                            }
                        },
                        onSelect = { selectedGrade = it },
                        testTag = "admin_dialog_user_grade"
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(role, displayName.trim(), selectedGrade.ifBlank { null }) },
                enabled = displayName.trim().isNotBlank(),
                modifier = Modifier.testTag("admin_dialog_user_save")
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun AddEditParentDialog(
    editing: ParentProfile?,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var nameText by remember(editing) { mutableStateOf(editing?.displayName ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editing == null) "إضافة ولي أمر" else "تعديل اسم ولي الأمر") },
        text = {
            OutlinedTextField(
                value = nameText,
                onValueChange = { nameText = it },
                label = { Text("اسم ولي الأمر") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("admin_dialog_parent_name")
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(nameText.trim()) },
                enabled = nameText.trim().isNotBlank(),
                modifier = Modifier.testTag("admin_dialog_parent_save")
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ParentStudentLinkBottomSheet(
    parent: ParentProfile,
    learners: List<LearnerProfile>,
    linkedStudentIds: Set<String>,
    gradeNamesByKey: Map<String, String>,
    onToggleLink: (studentUserId: String) -> Unit,
    onDismiss: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val filtered = remember(learners, search) {
        val q = search.trim().lowercase()
        if (q.isBlank()) learners else learners.filter { it.displayName.lowercase().contains(q) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier.testTag("admin_parent_links_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "الأبناء المرتبطون بـ ${parent.displayName}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "المحدد حالياً: ${linkedStudentIds.size} من ${learners.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("ابحث عن طالب...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("admin_parent_links_search")
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(filtered, key = { "link_student_${it.userId}" }) { student ->
                    val isLinked = student.userId in linkedStudentIds
                    val gradeName = student.enrolledGradeKey?.uppercase()?.let { gradeNamesByKey[it] ?: it }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onToggleLink(student.userId) }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("admin_parent_link_item_${student.userId}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = isLinked,
                            onCheckedChange = { onToggleLink(student.userId) }
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = student.displayName,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = gradeName ?: "بلا صف مسجّل",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (gradeName != null) MaterialTheme.colorScheme.onSurfaceVariant
                                else EduAmberWarning
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("admin_parent_links_done")
            ) {
                Text("تم")
            }
        }
    }
}
