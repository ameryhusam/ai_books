package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.workspace.BookMetadataMapper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubjectComponentsManagementCard(
    grades: Map<String, String>,
    subjects: Map<String, String>,
    componentsBySubject: Map<String, Map<String, String>>,
    onRegisterComponent: (subjectKey: String, componentKey: String, displayName: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val subjectKeys = remember(subjects) { subjects.keys.sorted() }
    var selectedSubject by remember(subjectKeys) { mutableStateOf(subjectKeys.firstOrNull().orEmpty()) }
    var subjectExpanded by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    Surface(modifier = modifier.fillMaxWidth().testTag("subject_components_management_card"), shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("إدارة أقسام المادة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("اختر المادة لعرض أقسامها الافتراضية والمخصصة. تُقرأ المواد والأقسام مباشرة من قاعدة البيانات.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (subjectKeys.isEmpty()) Text("لا توجد مواد مفعّلة في كتالوج Room.") else {
                ExposedDropdownMenuBox(expanded = subjectExpanded, onExpandedChange = { subjectExpanded = it }) {
                    OutlinedTextField(value = subjects[selectedSubject] ?: selectedSubject, onValueChange = {}, readOnly = true, label = { Text("المادة") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(subjectExpanded) }, modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth().testTag("catalog_subject_dropdown"))
                    ExposedDropdownMenu(expanded = subjectExpanded, onDismissRequest = { subjectExpanded = false }) {
                        subjectKeys.forEach { key -> DropdownMenuItem(text = { Text(subjects[key] ?: key) }, onClick = { selectedSubject = key; subjectExpanded = false }, modifier = Modifier.testTag("catalog_subject_$key")) }
                    }
                }
                Text("الأقسام المسجلة: ${subjects[selectedSubject] ?: selectedSubject}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                val components = componentsBySubject[selectedSubject].orEmpty()
                if (components.isEmpty()) Text("لا توجد أقسام مرتبطة بهذه المادة حالياً.") else components.toSortedMap().forEach { (key, name) -> Text("• $name ($key)", style = MaterialTheme.typography.bodyMedium) }
                OutlinedButton(onClick = { showAddDialog = true }, modifier = Modifier.fillMaxWidth().testTag("open_add_subject_component_dialog")) { Text("إضافة قسم للمادة") }
            }
        }
    }
    if (showAddDialog) AddSubjectComponentDialog(grades, subjects, { showAddDialog = false }) { subject, key, name ->
        onRegisterComponent(subject, key, name)
        showAddDialog = false
    }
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
    val eligibleSubjectKeys = remember(selectedGrade, subjectKeys) {
        subjectKeys.filter { BookMetadataMapper.isValidBookIdentity(selectedGrade, it, null) }
    }
    val valid = selectedGrade in grades && selectedSubject in eligibleSubjectKeys &&
        componentKey.trim().matches(Regex("^[A-Z][A-Z0-9_]{1,31}$")) && displayName.isNotBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة قسم للمادة") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExposedDropdownMenuBox(expanded = gradeExpanded, onExpandedChange = { gradeExpanded = it }) {
                    OutlinedTextField(value = grades[selectedGrade] ?: "", onValueChange = {}, readOnly = true, label = { Text("1. اختر الصف") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(gradeExpanded) }, modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth().testTag("component_grade_dropdown"))
                    ExposedDropdownMenu(expanded = gradeExpanded, onDismissRequest = { gradeExpanded = false }) {
                        gradeKeys.forEach { key -> DropdownMenuItem(text = { Text(grades[key] ?: key) }, onClick = {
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
                            }, modifier = Modifier.testTag("component_grade_$key")) }
                    }
                }
                ExposedDropdownMenuBox(expanded = subjectExpanded, onExpandedChange = { subjectExpanded = it }) {
                    OutlinedTextField(value = subjects[selectedSubject] ?: "", onValueChange = {}, readOnly = true, label = { Text("2. اختر المادة") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(subjectExpanded) }, modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth().testTag("component_subject_dropdown"))
                Text("تُعرض المواد المتوافقة مع الصف المختار فقط. ربط القسم في الكتالوج يكون بالمادة ويُستخدم عبر صفوفها.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ExposedDropdownMenu(expanded = subjectExpanded, onDismissRequest = { subjectExpanded = false }) {
                        eligibleSubjectKeys.forEach { key -> DropdownMenuItem(text = { Text(subjects[key] ?: key) }, onClick = { selectedSubject = key; subjectExpanded = false }, modifier = Modifier.testTag("component_subject_$key")) }
                    }
                }
                OutlinedTextField(value = componentKey, onValueChange = { componentKey = it.uppercase().filter { ch -> ch.isLetterOrDigit() || ch == '_' } }, label = { Text("3. رمز القسم") }, supportingText = { Text("من 2 إلى 32 حرفاً أو رقماً أو _، ويبدأ بحرف") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("catalog_component_key_input"))
                OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("4. اسم القسم") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("catalog_component_name_input"))
            }
        },
        confirmButton = { Button(onClick = { onConfirm(selectedSubject, componentKey.trim(), displayName.trim()) }, enabled = valid, modifier = Modifier.testTag("catalog_register_component_button")) { Text("حفظ القسم") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
