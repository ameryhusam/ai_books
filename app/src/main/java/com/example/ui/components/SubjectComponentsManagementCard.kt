package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubjectComponentsManagementCard(
    subjects: Map<String, String>,
    componentsBySubject: Map<String, Map<String, String>>,
    onRegisterComponent: (subjectKey: String, componentKey: String, displayName: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val subjectKeys = remember(subjects) { subjects.keys.sorted() }
    var selectedSubject by remember(subjectKeys) { mutableStateOf(subjectKeys.firstOrNull().orEmpty()) }
    var componentKey by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    val components = componentsBySubject[selectedSubject].orEmpty()

    Surface(
        modifier = modifier.fillMaxWidth().testTag("subject_components_management_card"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "إدارة أقسام المادة",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "اختر المادة لعرض أقسامها أو لإضافة قسم مرتبط بها. ترك القسم فارغاً أثناء تسجيل الكتاب يعني عدم إضافة مجلد قسم إلى المسار.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (subjectKeys.isEmpty()) {
                Text("لا توجد مواد مفعّلة في كتالوج Room.")
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    subjectKeys.forEach { key ->
                        if (selectedSubject == key) {
                            Button(onClick = { selectedSubject = key }, modifier = Modifier.testTag("catalog_subject_$key")) {
                                Text(subjects[key] ?: key)
                            }
                        } else {
                            OutlinedButton(onClick = { selectedSubject = key }, modifier = Modifier.testTag("catalog_subject_$key")) {
                                Text(subjects[key] ?: key)
                            }
                        }
                    }
                }
                Text(
                    text = "الأقسام المسجلة للمادة: \${subjects[selectedSubject] ?: selectedSubject}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                if (components.isEmpty()) {
                    Text("لا توجد أقسام مرتبطة بهذه المادة حالياً.")
                } else {
                    components.toSortedMap().forEach { (key, name) ->
                        Text("• $name ($key)", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                OutlinedTextField(
                    value = componentKey,
                    onValueChange = { componentKey = it.uppercase().filter { ch -> ch.isLetterOrDigit() || ch == '_' } },
                    label = { Text("رمز القسم") },
                    supportingText = { Text("2–32 حرفاً أو رقماً أو _، ويبدأ بحرف") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("catalog_component_key_input")
                )
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("اسم القسم") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    modifier = Modifier.fillMaxWidth().testTag("catalog_component_name_input")
                )
                Button(
                    onClick = {
                        onRegisterComponent(selectedSubject, componentKey.trim(), displayName.trim())
                        componentKey = ""
                        displayName = ""
                    },
                    enabled = selectedSubject.isNotBlank() &&
                        componentKey.trim().matches(Regex("^[A-Z][A-Z0-9_]{1,31}$")) &&
                        displayName.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().testTag("catalog_register_component_button")
                ) {
                    Text("إضافة القسم للمادة")
                }
            }
        }
    }
}
