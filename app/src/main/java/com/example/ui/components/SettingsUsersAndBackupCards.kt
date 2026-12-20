package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import com.example.data.workspace.BookMetadataMapper
import com.example.domain.curriculum.CurriculumDisplayFormatter
import com.example.model.LearnerProfile
import com.example.model.ParentProfile
import com.example.ui.theme.EduFieldBg
import com.example.ui.theme.EduGreen
import com.example.ui.theme.EduGreenDark
import com.example.ui.theme.EduInk
import com.example.ui.theme.EduLine
import com.example.ui.theme.EduMuted
import com.example.ui.theme.EduWhite

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SettingsUsersManagementCard(
    availableLearners: List<LearnerProfile>,
    activeLearner: LearnerProfile,
    availableParents: List<ParentProfile>,
    activeParent: ParentProfile,
    parentLinksByParentId: Map<String, List<String>>,
    gradeNamesByKey: Map<String, String>,
    onAddLearner: (displayName: String, enrolledGradeKey: String?) -> Unit,
    onSelectLearner: (String) -> Unit,
    onUpdateLearnerGrade: (String, String?) -> Unit,
    onDeleteLearner: (String) -> Unit,
    onAddParent: (displayName: String) -> Unit,
    onSelectParent: (String) -> Unit,
    onDeleteParent: (String) -> Unit,
    onToggleParentStudentLink: (parentUserId: String, studentUserId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    var expanded by rememberSaveable { mutableStateOf(true) }
    var showAddLearnerDialog by remember { mutableStateOf(false) }
    var showAddParentDialog by remember { mutableStateOf(false) }
    var editingGradeForLearner by remember { mutableStateOf<LearnerProfile?>(null) }

    val availableGradeKeys = remember(gradeNamesByKey) {
        (gradeNamesByKey.keys + BookMetadataMapper.allGrades().keys)
            .map { it.trim().uppercase() }
            .filter { it.isNotBlank() }
            .distinct()
    }

    AiSettingsCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_users_management_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(10.dp))
                .clickable { expanded = !expanded }
                .padding(vertical = 4.dp)
                .testTag("settings_users_toggle_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Group,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = "إدارة المستخدمين (الطلاب وأولياء الأمور)",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onSurface
                    )
                    Text(
                        text = "الطلاب: ${availableLearners.size} • أولياء الأمور: ${availableParents.size} • الإدارة الكاملة للصفوف في لوحة الإدارة",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "طي إدارة المستخدمين" else "توسيع إدارة المستخدمين",
                tint = colors.onSurfaceVariant
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ملفات الطلاب",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedButton(
                        onClick = { showAddLearnerDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("settings_add_learner_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("إضافة طالب")
                    }
                }

                availableLearners.forEach { learner ->
                    val isActive = learner.userId == activeLearner.userId
                    val gradeLabel = learner.enrolledGradeKey?.takeIf { it.isNotBlank() }?.let {
                        CurriculumDisplayFormatter.gradeDisplayName(it, gradeNamesByKey)
                    } ?: "تلقائي"
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isActive) colors.primaryContainer.copy(alpha = 0.45f) else colors.surfaceVariant.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, if (isActive) colors.primary else colors.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_learner_row_${learner.userId}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.School,
                                contentDescription = null,
                                tint = if (isActive) colors.primary else colors.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isActive) "${learner.displayName} (نشط)" else learner.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.onSurface
                                )
                                Text(
                                    text = "الصف: $gradeLabel",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                            TextButton(
                                onClick = { editingGradeForLearner = learner },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("settings_learner_grade_${learner.userId}")
                            ) {
                                Text("تعيين الصف")
                            }
                            if (!isActive) {
                                TextButton(
                                    onClick = { onSelectLearner(learner.userId) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("settings_select_learner_${learner.userId}")
                                ) {
                                    Text("تفعيل")
                                }
                            }
                            if (learner.userId != LearnerProfile.DEFAULT_USER_ID) {
                                IconButton(
                                    onClick = { onDeleteLearner(learner.userId) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("settings_delete_learner_${learner.userId}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "حذف الطالب ${learner.displayName}",
                                        tint = colors.error
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "حسابات أولياء الأمور وربط الأبناء",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedButton(
                        onClick = { showAddParentDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("settings_add_parent_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("إضافة ولي أمر")
                    }
                }

                availableParents.forEach { parent ->
                    val isActive = parent.userId == activeParent.userId
                    val linkedIds = parentLinksByParentId[parent.userId].orEmpty().toSet()
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isActive) colors.primaryContainer.copy(alpha = 0.4f) else colors.surfaceVariant.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, if (isActive) colors.primary else colors.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_parent_row_${parent.userId}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FamilyRestroom,
                                    contentDescription = null,
                                    tint = if (isActive) colors.primary else colors.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (isActive) "${parent.displayName} (نشط)" else parent.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                if (!isActive) {
                                    TextButton(
                                        onClick = { onSelectParent(parent.userId) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("settings_select_parent_${parent.userId}")
                                    ) {
                                        Text("تفعيل")
                                    }
                                }
                                if (parent.userId != ParentProfile.DEFAULT_PARENT_ID && !parent.isDefault) {
                                    IconButton(
                                        onClick = { onDeleteParent(parent.userId) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("settings_delete_parent_${parent.userId}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "حذف ولي الأمر ${parent.displayName}",
                                            tint = colors.error
                                        )
                                    }
                                }
                            }
                            if (availableLearners.isNotEmpty()) {
                                Text(
                                    text = "ربط الطلاب المرتبطين بهذا الحساب:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    availableLearners.forEach { learner ->
                                        val linked = learner.userId in linkedIds
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = if (linked) EduGreen else EduFieldBg,
                                            border = BorderStroke(1.dp, if (linked) EduGreenDark else EduLine),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(16.dp))
                                                .minimumInteractiveComponentSize()
                                                .clickable { onToggleParentStudentLink(parent.userId, learner.userId) }
                                                .testTag("settings_link_${parent.userId}_${learner.userId}")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Person,
                                                    contentDescription = null,
                                                    tint = if (linked) EduWhite else EduMuted,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = if (linked) "${learner.displayName} ✓" else learner.displayName,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (linked) EduWhite else EduInk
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

    if (showAddLearnerDialog) {
        var name by remember { mutableStateOf("") }
        var grade by remember { mutableStateOf<String?>(null) }
        var gradeExpanded by remember { mutableStateOf(false) }
        val gradeDisplay = grade?.let { CurriculumDisplayFormatter.gradeDisplayName(it, gradeNamesByKey) } ?: "تلقائي"
        AlertDialog(
            onDismissRequest = { showAddLearnerDialog = false },
            containerColor = EduWhite,
            title = { Text("إضافة طالب جديد", color = EduInk) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("اسم الطالب") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_new_learner_name_input")
                    )
                    ExposedDropdownMenuBox(
                        expanded = gradeExpanded,
                        onExpandedChange = { gradeExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = gradeDisplay,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("الصف الدراسي") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(gradeExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .testTag("settings_learner_grade_dropdown")
                        )
                        ExposedDropdownMenu(
                            expanded = gradeExpanded,
                            onDismissRequest = { gradeExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("تلقائي") },
                                onClick = {
                                    grade = null
                                    gradeExpanded = false
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                            availableGradeKeys.forEach { key ->
                                DropdownMenuItem(
                                    text = { Text(CurriculumDisplayFormatter.gradeDisplayName(key, gradeNamesByKey)) },
                                    onClick = {
                                        grade = key
                                        gradeExpanded = false
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddLearner(name.trim(), grade)
                        showAddLearnerDialog = false
                    },
                    enabled = name.trim().isNotEmpty(),
                    modifier = Modifier.testTag("settings_confirm_add_learner_button")
                ) {
                    Text("إضافة")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddLearnerDialog = false }) { Text("إلغاء") }
            }
        )
    }

    if (showAddParentDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddParentDialog = false },
            containerColor = EduWhite,
            title = { Text("إضافة ولي أمر جديد", color = EduInk) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم ولي الأمر") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_new_parent_name_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddParent(name.trim())
                        showAddParentDialog = false
                    },
                    enabled = name.trim().isNotEmpty(),
                    modifier = Modifier.testTag("settings_confirm_add_parent_button")
                ) {
                    Text("إضافة")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddParentDialog = false }) { Text("إلغاء") }
            }
        )
    }

    editingGradeForLearner?.let { learner ->
        var selectedGrade by remember(learner.userId) { mutableStateOf(learner.enrolledGradeKey) }
        var gradeExpanded by remember(learner.userId) { mutableStateOf(false) }
        val selectedLabel = selectedGrade?.let { CurriculumDisplayFormatter.gradeDisplayName(it, gradeNamesByKey) } ?: "تلقائي"
        AlertDialog(
            onDismissRequest = { editingGradeForLearner = null },
            containerColor = EduWhite,
            title = { Text("تعيين الصف للطالب «${learner.displayName}»", color = EduInk) },
            text = {
                ExposedDropdownMenuBox(
                    expanded = gradeExpanded,
                    onExpandedChange = { gradeExpanded = it }
                ) {
                    OutlinedTextField(
                        value = selectedLabel,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("الصف الدراسي") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(gradeExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = gradeExpanded,
                        onDismissRequest = { gradeExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("تلقائي") },
                            onClick = {
                                selectedGrade = null
                                gradeExpanded = false
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                        availableGradeKeys.forEach { key ->
                            DropdownMenuItem(
                                text = { Text(CurriculumDisplayFormatter.gradeDisplayName(key, gradeNamesByKey)) },
                                onClick = {
                                    selectedGrade = key
                                    gradeExpanded = false
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateLearnerGrade(learner.userId, selectedGrade)
                        editingGradeForLearner = null
                    }
                ) {
                    Text("حفظ")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingGradeForLearner = null }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
fun SettingsBackupAndDataCard(
    hasWorkspace: Boolean,
    workspaceLabel: String?,
    onExportBackupJson: () -> Unit,
    onRestoreBackupJson: () -> Unit,
    onExportWorkspaceZip: () -> Unit,
    onImportWorkspacePackageZip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    AiSettingsCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_backup_management_card")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Archive,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(
                    text = "النسخ الاحتياطي ونقل مساحة العمل",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface
                )
                Text(
                    text = workspaceLabel?.takeIf { it.isNotBlank() }?.let { "الصف الحالي: $it" }
                        ?: "يمكنك استعادة نسخة احتياطية JSON أو استيراد حزمة ZIP حتى قبل ربط مجلد صف.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onExportBackupJson,
                enabled = hasWorkspace,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("settings_export_backup_json_button")
            ) {
                Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("تصدير JSON")
            }
            OutlinedButton(
                onClick = onRestoreBackupJson,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("settings_restore_backup_json_button")
            ) {
                Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("استعادة JSON")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onExportWorkspaceZip,
                enabled = hasWorkspace,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("settings_export_workspace_zip_button")
            ) {
                Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("تصدير حزمة ZIP")
            }
            OutlinedButton(
                onClick = onImportWorkspacePackageZip,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("settings_import_workspace_package_zip_button")
            ) {
                Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("استيراد حزمة ZIP")
            }
        }
    }
}
