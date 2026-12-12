package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.workspace.BookMetadataMapper
import com.example.ui.CurriculumComponentOption
import com.example.ui.theme.EduFieldBg
import com.example.ui.theme.EduGreen
import com.example.ui.theme.EduGreenDark
import com.example.ui.theme.EduInk
import com.example.ui.theme.EduLine
import com.example.ui.theme.EduMint
import com.example.ui.theme.EduMuted
import com.example.ui.theme.EduOrange
import com.example.ui.theme.EduPurple
import com.example.ui.theme.EduWhite

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SubjectComponentsManagementCard(
    grades: Map<String, String>,
    subjects: Map<String, String>,
    componentsBySubject: Map<String, Map<String, String>>,
    onRegisterComponent: (subjectKey: String, componentKey: String, displayName: String) -> Unit,
    modifier: Modifier = Modifier,
    allComponentsBySubject: Map<String, List<CurriculumComponentOption>> = emptyMap(),
    onRenameComponent: ((componentKey: String, newDisplayName: String) -> Unit)? = null,
    onToggleComponentEnabled: ((componentKey: String, enabled: Boolean) -> Unit)? = null
) {
    val subjectKeys = remember(subjects) { subjects.keys.sorted() }
    var selectedSubject by remember(subjectKeys) { mutableStateOf(subjectKeys.firstOrNull().orEmpty()) }
    var subjectExpanded by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<CurriculumComponentOption?>(null) }

    val componentRows = remember(selectedSubject, componentsBySubject, allComponentsBySubject) {
        val fullList = allComponentsBySubject[selectedSubject]
        if (!fullList.isNullOrEmpty()) {
            fullList.sortedBy { it.key }
        } else {
            componentsBySubject[selectedSubject].orEmpty()
                .toSortedMap()
                .map { (key, name) ->
                    CurriculumComponentOption(
                        key = key,
                        displayName = name,
                        isEnabled = true,
                        isBuiltIn = key in BookMetadataMapper.allComponents()
                    )
                }
        }
    }

    EduPanel(
        modifier = modifier
            .fillMaxWidth()
            .testTag("subject_components_management_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = EduMint,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Category,
                    contentDescription = null,
                    tint = EduGreenDark,
                    modifier = Modifier.padding(8.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "إدارة أقسام المادة",
                    style = MaterialTheme.typography.titleMedium,
                    color = EduInk,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "اختر المادة لعرض أقسامها الافتراضية والمخصصة، أو تعديل أسمائها وإتاحتها.",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduMuted
                )
            }
        }

        if (subjectKeys.isEmpty()) {
            Text("لا توجد مواد مفعّلة في كتالوج Room.", color = EduMuted, style = MaterialTheme.typography.bodyMedium)
        } else {
            ExposedDropdownMenuBox(expanded = subjectExpanded, onExpandedChange = { subjectExpanded = it }) {
                OutlinedTextField(
                    value = subjects[selectedSubject] ?: selectedSubject,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("المادة") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(subjectExpanded) },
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
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                        .testTag("catalog_subject_dropdown")
                )
                ExposedDropdownMenu(expanded = subjectExpanded, onDismissRequest = { subjectExpanded = false }) {
                    subjectKeys.forEach { key ->
                        DropdownMenuItem(
                            text = { Text(subjects[key] ?: key) },
                            onClick = { selectedSubject = key; subjectExpanded = false },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("catalog_subject_$key")
                        )
                    }
                }
            }

            Text(
                text = "الأقسام المسجلة: ${subjects[selectedSubject] ?: selectedSubject}",
                style = MaterialTheme.typography.labelLarge,
                color = EduGreenDark,
                fontWeight = FontWeight.SemiBold
            )

            if (componentRows.isEmpty()) {
                Text(
                    text = "لا توجد أقسام مرتبطة بهذه المادة حالياً.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = EduMuted
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    componentRows.forEach { item ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (item.isEnabled) EduFieldBg else EduFieldBg.copy(alpha = 0.55f),
                            border = BorderStroke(
                                1.dp,
                                if (item.isEnabled) EduLine else EduOrange.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("component_row_${item.key}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "• ${item.displayName} (${item.key})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (item.isEnabled) EduInk else EduMuted,
                                        fontWeight = if (item.isEnabled) FontWeight.Medium else FontWeight.Normal
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = if (item.isBuiltIn) "افتراضي" else "مخصص",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (item.isBuiltIn) EduMuted else EduPurple
                                        )
                                        if (!item.isEnabled) {
                                            Text(
                                                text = "• معطّل للاختيارات الجديدة",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = EduOrange
                                            )
                                        }
                                    }
                                }
                                if (onRenameComponent != null) {
                                    IconButton(
                                        onClick = { renameTarget = item },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("component_edit_${item.key}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Edit,
                                            contentDescription = "تعديل اسم القسم ${item.displayName}",
                                            tint = EduGreenDark,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                if (onToggleComponentEnabled != null) {
                                    IconButton(
                                        onClick = { onToggleComponentEnabled(item.key, !item.isEnabled) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("component_toggle_${item.key}")
                                    ) {
                                        Icon(
                                            imageVector = if (item.isEnabled) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                                            contentDescription = if (item.isEnabled) "تعطيل القسم" else "تفعيل القسم",
                                            tint = if (item.isEnabled) EduInk else EduOrange,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = { showAddDialog = true },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, EduGreen),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("open_add_subject_component_dialog")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = EduGreenDark, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("إضافة قسم للمادة", color = EduGreenDark, fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showAddDialog) AddSubjectComponentDialog(grades, subjects, { showAddDialog = false }) { subject, key, name ->
        onRegisterComponent(subject, key, name)
        showAddDialog = false
    }

    renameTarget?.let { target ->
        RenameSubjectComponentDialog(
            component = target,
            onDismiss = { renameTarget = null },
            onConfirm = { newName ->
                onRenameComponent?.invoke(target.key, newName)
                renameTarget = null
            }
        )
    }
}

@Composable
private fun RenameSubjectComponentDialog(
    component: CurriculumComponentOption,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var editedName by remember(component.key) { mutableStateOf(component.displayName) }
    val valid = editedName.trim().isNotBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EduWhite,
        title = { Text("تعديل اسم القسم (${component.key})", color = EduInk) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "يُحدّث هذا الاسم العرض الظاهر للمستخدم دون تغيير الرمز المرجعي (${component.key}) أو المسارات المحفوظة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduMuted
                )
                OutlinedTextField(
                    value = editedName,
                    onValueChange = { editedName = it },
                    label = { Text("الاسم المعروض للقسم") },
                    isError = !valid,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_component_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(editedName.trim()) },
                enabled = valid,
                colors = ButtonDefaults.buttonColors(containerColor = EduGreen, contentColor = EduWhite),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("confirm_rename_component_button")
            ) {
                Text("حفظ الاسم")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("إلغاء", color = EduMuted)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddSubjectComponentDialog(
    grades: Map<String, String>,
    subjects: Map<String, String>,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String) -> Unit
) {
    val gradeKeys = remember(grades) { grades.keys.sorted() }
    val subjectKeys = remember(subjects) { subjects.keys.sorted() }
    var selectedGrade by remember { mutableStateOf("G04".takeIf { it in grades } ?: gradeKeys.firstOrNull().orEmpty()) }
    var selectedSubject by remember(subjectKeys) { mutableStateOf(subjectKeys.firstOrNull().orEmpty()) }
    var gradeExpanded by remember { mutableStateOf(false) }
    var subjectExpanded by remember { mutableStateOf(false) }
    var componentKey by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var componentKeyTouched by remember { mutableStateOf(false) }
    var displayNameTouched by remember { mutableStateOf(false) }
    val eligibleSubjectKeys = remember(selectedGrade, subjectKeys) {
        subjectKeys.filter { BookMetadataMapper.isValidBookIdentity(selectedGrade, it, null) }
    }
    val keyValid = componentKey.trim().matches(Regex("^[A-Z][A-Z0-9_]{1,31}$"))
    val nameValid = displayName.isNotBlank()
    val valid = selectedGrade in grades && selectedSubject in eligibleSubjectKeys && keyValid && nameValid
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة قسم للمادة") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExposedDropdownMenuBox(expanded = gradeExpanded, onExpandedChange = { gradeExpanded = it }) {
                    OutlinedTextField(value = grades[selectedGrade] ?: "", onValueChange = {}, readOnly = true, label = { Text("1. اختر الصف") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(gradeExpanded) }, modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth().testTag("component_grade_dropdown"))
                    ExposedDropdownMenu(expanded = gradeExpanded, onDismissRequest = { gradeExpanded = false }) {
                        gradeKeys.forEach { key ->
                            DropdownMenuItem(
                                text = { Text(grades[key] ?: key) },
                                onClick = {
                                    selectedGrade = key
                                    if (selectedSubject !in subjectKeys.filter { subject ->
                                            BookMetadataMapper.isValidBookIdentity(key, subject, null)
                                        }
                                    ) {
                                        selectedSubject = subjectKeys.firstOrNull { subject ->
                                            BookMetadataMapper.isValidBookIdentity(key, subject, null)
                                        }.orEmpty()
                                    }
                                    gradeExpanded = false
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("component_grade_$key")
                            )
                        }
                    }
                }
                ExposedDropdownMenuBox(expanded = subjectExpanded, onExpandedChange = { subjectExpanded = it }) {
                    OutlinedTextField(value = subjects[selectedSubject] ?: "", onValueChange = {}, readOnly = true, label = { Text("2. اختر المادة") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(subjectExpanded) }, modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth().testTag("component_subject_dropdown"))
                    ExposedDropdownMenu(expanded = subjectExpanded, onDismissRequest = { subjectExpanded = false }) {
                        eligibleSubjectKeys.forEach { key ->
                            DropdownMenuItem(
                                text = { Text(subjects[key] ?: key) },
                                onClick = { selectedSubject = key; subjectExpanded = false },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("component_subject_$key")
                            )
                        }
                    }
                }
                Text(
                    text = "تُعرض المواد المتوافقة مع الصف المختار فقط. ربط القسم في الكتالوج يكون بالمادة ويُستخدم عبر صفوفها.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = componentKey,
                    onValueChange = {
                        componentKeyTouched = true
                        componentKey = it.uppercase().filter { ch -> ch.isLetterOrDigit() || ch == '_' }
                    },
                    label = { Text("3. رمز القسم") },
                    isError = componentKeyTouched && !keyValid,
                    supportingText = {
                        Text(
                            if (componentKeyTouched && !keyValid) {
                                "أدخل رمزاً إنجليزياً من 2 إلى 32 حرفاً يبدأ بحرف كبير (مثال: WORKBOOK)"
                            } else {
                                "من 2 إلى 32 حرفاً أو رقماً أو _، ويبدأ بحرف"
                            }
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("catalog_component_key_input")
                )
                OutlinedTextField(
                    value = displayName,
                    onValueChange = {
                        displayNameTouched = true
                        displayName = it
                    },
                    label = { Text("4. اسم القسم") },
                    isError = displayNameTouched && !nameValid,
                    supportingText = if (displayNameTouched && !nameValid) {
                        { Text("اسم القسم مطلوب ولا يمكن أن يكون فارغاً.") }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("catalog_component_name_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedSubject, componentKey.trim(), displayName.trim()) },
                enabled = valid,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("catalog_register_component_button")
            ) { Text("حفظ القسم") }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) { Text("إلغاء") }
        }
    )
}
