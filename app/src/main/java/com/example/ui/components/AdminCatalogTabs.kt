package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.LearnerProfile
import com.example.model.WorkspaceSummary
import com.example.ui.CurriculumCatalogEntryItem
import com.example.ui.CurriculumComponentOption
import com.example.ui.theme.EduAmberWarning
import com.example.ui.theme.EduAmberWarningBg
import com.example.ui.theme.EduBlue
import java.util.Locale

data class AdminGradeRowModel(
    val gradeKey: String,
    val displayName: String,
    val isEnabled: Boolean,
    val isBuiltIn: Boolean,
    val isCatalogEntry: Boolean,
    val workspace: WorkspaceSummary?,
    val studentsCount: Int,
    val subjectsCount: Int,
    val activeTermKeys: Set<String>
)

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.adminClassesTabItems(
    gradeRows: List<AdminGradeRowModel>,
    referenceCatalogGrades: List<AdminGradeRowModel>,
    hasAnyActiveGrades: Boolean,
    terms: List<CurriculumCatalogEntryItem>,
    termNamesByKey: Map<String, String>,
    classQuery: String,
    onClassQueryChange: (String) -> Unit,
    onOpenLibrary: (() -> Unit)?,
    onOpenClassInLibrary: (String) -> Unit,
    onActivateReferenceGrade: (AdminGradeRowModel) -> Unit,
    onEditGrade: (AdminGradeRowModel) -> Unit,
    onDeleteGrade: (AdminGradeRowModel) -> Unit,
    onAddTerm: () -> Unit,
    onEditTerm: (CurriculumCatalogEntryItem) -> Unit,
    onDeleteTerm: (CurriculumCatalogEntryItem) -> Unit,
    termsExpanded: Boolean,
    onToggleTermsExpanded: () -> Unit,
    referenceCatalogExpanded: Boolean,
    onToggleReferenceCatalogExpanded: () -> Unit
) {
    if (onOpenLibrary != null) {
        item(key = "admin_library_banner") {
            AdminCompactLibraryBanner(onClick = onOpenLibrary)
        }
    }

    if (hasAnyActiveGrades || classQuery.isNotBlank()) {
        item(key = "admin_classes_search") {
            OutlinedTextField(
                value = classQuery,
                onValueChange = onClassQueryChange,
                placeholder = { Text("ابحث في الصفوف المفعّلة...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_classes_search_input")
            )
        }
    }

    if (gradeRows.isEmpty()) {
        item(key = "admin_classes_empty") {
            val catalogHint = if (referenceCatalogGrades.isNotEmpty()) {
                "يتوفر ${referenceCatalogGrades.size} صف دراسي مخزّن في الدليل المرجعي بقاعدة البيانات. اضغط زر «إضافة صف» في الأسفل لاختيار صف أو إنشاء صف مخصص."
            } else {
                "استخدم زر «إضافة صف» في الأسفل لإنشاء صف دراسي جديد."
            }
            AdminEmptyStateCard(
                icon = Icons.Rounded.School,
                title = if (classQuery.isBlank()) "لا توجد صفوف مضافة في الواجهة بعد" else "لا توجد صفوف مطابقة",
                subtitle = if (classQuery.isBlank()) catalogHint else "جرّب تعديل نص البحث لعرض الصفوف المضافة."
            )
        }
    } else {
        val groupedByStage = gradeRows.groupBy { gradeStageLabel(it.gradeKey) }
        val multipleStages = groupedByStage.size > 1
        groupedByStage.forEach { (stageTitle, stageRows) ->
            item(key = "admin_classes_stage_${stageTitle}") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (multipleStages) stageTitle else "الصفوف المفعّلة • $stageTitle",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    AdminStatusBadge(
                        label = "${stageRows.size} صف",
                        bgColor = MaterialTheme.colorScheme.primaryContainer,
                        textColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            items(stageRows, key = { "grade_${it.gradeKey}" }) { row ->
                AdminGradeCard(
                    row = row,
                    termNamesByKey = termNamesByKey,
                    onOpenInLibrary = { row.workspace?.let { onOpenClassInLibrary(it.workspaceId) } },
                    onActivateWorkspace = { onActivateReferenceGrade(row) },
                    onEdit = { onEditGrade(row) },
                    onDelete = { onDeleteGrade(row) }
                )
            }
        }
    }

    item(key = "admin_reference_section_title") {
        Text(
            text = "إعدادات الفصول والدليل المرجعي",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp, start = 4.dp, end = 4.dp)
        )
    }

    item(key = "admin_terms_collapsible") {
        AdminTermsCollapsibleCard(
            terms = terms,
            expanded = termsExpanded,
            onToggleExpanded = onToggleTermsExpanded,
            onAddTerm = onAddTerm,
            onEditTerm = onEditTerm,
            onDeleteTerm = onDeleteTerm
        )
    }

    if (referenceCatalogGrades.isNotEmpty()) {
        item(key = "admin_reference_catalog_collapsible") {
            AdminReferenceCatalogCollapsibleCard(
                grades = referenceCatalogGrades,
                expanded = referenceCatalogExpanded,
                onToggleExpanded = onToggleReferenceCatalogExpanded,
                onActivateGrade = onActivateReferenceGrade,
                onEditGrade = onEditGrade
            )
        }
    }
}

@Composable
private fun AdminCompactLibraryBanner(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .testTag("admin_open_library_shortcut")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.LibraryBooks,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "استيراد الكتب وفهرستها في المكتبة",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "انتقل لإضافة ملفات PDF والمجلدات التعليمية",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = "الانتقال إلى المكتبة",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminTermsCollapsibleCard(
    terms: List<CurriculumCatalogEntryItem>,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onAddTerm: () -> Unit,
    onEditTerm: (CurriculumCatalogEntryItem) -> Unit,
    onDeleteTerm: (CurriculumCatalogEntryItem) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_terms_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clickable(onClick = onToggleExpanded)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("admin_terms_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "الفصول الدراسية (${terms.size})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = terms.filter { it.isEnabled }.joinToString(" • ") { it.displayName }
                            .ifBlank { "لا توجد فصول دراسية مفعّلة" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "طي الفصول الدراسية" else "توسيع الفصول الدراسية",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    terms.forEach { term ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_term_row_${term.key}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = term.displayName,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = if (term.isEnabled) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (term.isEnabled) "مفعّل" else "معطّل",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (term.isEnabled) MaterialTheme.colorScheme.primary
                                    else EduAmberWarning
                                )
                            }
                            IconButton(
                                onClick = { onEditTerm(term) },
                                modifier = Modifier.testTag("admin_term_edit_${term.key}")
                            ) {
                                Icon(
                                    Icons.Outlined.Edit,
                                    contentDescription = "تعديل ${term.displayName}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = { onDeleteTerm(term) },
                                modifier = Modifier.testTag("admin_term_delete_${term.key}")
                            ) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = "حذف أو تعطيل ${term.displayName}",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = onAddTerm,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_term_add_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("إضافة فصل دراسي")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminReferenceCatalogCollapsibleCard(
    grades: List<AdminGradeRowModel>,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onActivateGrade: (AdminGradeRowModel) -> Unit,
    onEditGrade: (AdminGradeRowModel) -> Unit
) {
    var stageFilter by rememberSaveable { mutableStateOf("ALL") }
    val visibleGrades = remember(grades, stageFilter) {
        when (stageFilter) {
            "BASIC" -> grades.filter { gradeStageLabel(it.gradeKey) == "المرحلة الأساسية" }
            "HIGH" -> grades.filter { gradeStageLabel(it.gradeKey) == "المرحلة الثانوية" }
            else -> grades
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_reference_catalog_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clickable(onClick = onToggleExpanded)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("admin_reference_catalog_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderCopy,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "الدليل المرجعي للصفوف (${grades.size})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "صفوف مخزّنة في قاعدة البيانات للإضافة السريعة عند الحاجة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "طي الدليل المرجعي" else "توسيع الدليل المرجعي",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("ALL" to "الكل", "BASIC" to "الأساسية", "HIGH" to "الثانوية").forEach { (key, title) ->
                            FilterChip(
                                selected = stageFilter == key,
                                onClick = { stageFilter = key },
                                label = { Text(title) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                        }
                    }
                    visibleGrades.forEach { grade ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("admin_reference_grade_row_${grade.gradeKey}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val badgeNum = gradeNumberLabel(grade.gradeKey)
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(MaterialTheme.colorScheme.surface),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = badgeNum ?: "•",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = grade.displayName,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${gradeStageLabel(grade.gradeKey)} • ${grade.subjectsCount} مادة",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onEditGrade(grade) },
                                modifier = Modifier.testTag("admin_reference_grade_edit_${grade.gradeKey}")
                            ) {
                                Icon(
                                    Icons.Outlined.Edit,
                                    contentDescription = "تعديل ${grade.displayName}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            FilledTonalButton(
                                onClick = { onActivateGrade(grade) },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("admin_reference_grade_activate_${grade.gradeKey}")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("إضافة")
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun gradeNumberLabel(gradeKey: String): String? {
    val match = Regex("^G(\\d{1,2})$", RegexOption.IGNORE_CASE).matchEntire(gradeKey.trim())
    return match?.groupValues?.get(1)?.toIntOrNull()?.toString()
}

private fun gradeStageLabel(gradeKey: String): String {
    val match = Regex("^G(\\d{1,2})$", RegexOption.IGNORE_CASE).matchEntire(gradeKey.trim())
    val num = match?.groupValues?.get(1)?.toIntOrNull()
    return when {
        num != null && num in 1..9 -> "المرحلة الأساسية"
        num != null && num in 10..12 -> "المرحلة الثانوية"
        else -> "صف مخصص"
    }
}

@Composable
private fun gradeStageColors(row: AdminGradeRowModel): Pair<Color, Color> {
    if (!row.isEnabled) return EduAmberWarning to EduAmberWarningBg
    val num = gradeNumberLabel(row.gradeKey)?.toIntOrNull()
    return when {
        num != null && num in 10..12 -> MaterialTheme.colorScheme.secondary to MaterialTheme.colorScheme.secondaryContainer
        num == null -> EduBlue to EduBlue.copy(alpha = 0.14f)
        else -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.primaryContainer
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminGradeCard(
    row: AdminGradeRowModel,
    termNamesByKey: Map<String, String>,
    onOpenInLibrary: () -> Unit,
    onActivateWorkspace: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val (stageAccent, stageContainer) = gradeStageColors(row)
    val gradeNum = gradeNumberLabel(row.gradeKey)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (row.isEnabled) MaterialTheme.colorScheme.outlineVariant
            else EduAmberWarning.copy(alpha = 0.45f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_grade_card_${row.gradeKey}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(stageAccent)
            )
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(stageContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        if (gradeNum != null) {
                            Text(
                                text = gradeNum,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = stageAccent
                            )
                        } else {
                            Icon(
                                Icons.Rounded.School,
                                contentDescription = null,
                                tint = stageAccent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = row.displayName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = gradeStageLabel(row.gradeKey),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    AdminStatusBadge(
                        label = when {
                            !row.isEnabled -> "معطّل"
                            row.workspace != null -> "نشط"
                            else -> "بلا مساحة"
                        },
                        bgColor = if (row.isEnabled && row.workspace != null) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            EduAmberWarningBg
                        },
                        textColor = if (row.isEnabled && row.workspace != null) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            EduAmberWarning
                        }
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AdminInlineMetric(
                            icon = Icons.Rounded.Person,
                            text = "${row.studentsCount} طالب"
                        )
                        AdminInlineMetric(
                            icon = Icons.AutoMirrored.Rounded.MenuBook,
                            text = "${row.subjectsCount} مادة"
                        )
                        AdminInlineMetric(
                            icon = Icons.Rounded.FolderCopy,
                            text = if (row.workspace != null) "${row.workspace.filesCount} ملف" else "غير مفعّلة"
                        )
                    }
                }

                if (row.activeTermKeys.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        row.activeTermKeys.sorted().forEach { termKey ->
                            AdminStatusBadge(
                                label = termNamesByKey[termKey] ?: termKey,
                                bgColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                textColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (row.workspace != null) {
                        FilledTonalButton(
                            onClick = onOpenInLibrary,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("admin_grade_open_library_${row.gradeKey}")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.LibraryBooks,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("فتح المكتبة")
                        }
                    } else {
                        FilledTonalButton(
                            onClick = onActivateWorkspace,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("admin_grade_activate_workspace_${row.gradeKey}")
                        ) {
                            Icon(
                                Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("تفعيل المساحة")
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.testTag("admin_grade_edit_${row.gradeKey}")
                        ) {
                            Icon(
                                Icons.Outlined.Edit,
                                contentDescription = "تعديل ${row.displayName}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("admin_grade_delete_${row.gradeKey}")
                        ) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = "حذف أو تعطيل ${row.displayName}",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminInlineMetric(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.adminSubjectsTabItems(
    subjects: List<CurriculumCatalogEntryItem>,
    allGrades: List<CurriculumCatalogEntryItem>,
    subjectGrades: Map<String, Set<String>>,
    allComponentsBySubject: Map<String, List<CurriculumComponentOption>>,
    selectedGradeFilter: String,
    onSelectGradeFilter: (String) -> Unit,
    subjectQuery: String,
    onSubjectQueryChange: (String) -> Unit,
    onEditSubject: (CurriculumCatalogEntryItem) -> Unit,
    onDeleteSubject: (CurriculumCatalogEntryItem) -> Unit,
    onAddComponent: (subjectKey: String, subjectName: String) -> Unit,
    onRenameComponent: (subjectKey: String, component: CurriculumComponentOption) -> Unit,
    onToggleComponentEnabled: (componentKey: String, enabled: Boolean) -> Unit,
    onUnlinkComponent: (subjectKey: String, component: CurriculumComponentOption) -> Unit,
    subjectsActiveOnly: Boolean = false,
    onToggleSubjectsActiveOnly: (Boolean) -> Unit = {},
    hasActiveClasses: Boolean = false
) {
    item(key = "admin_subjects_filters") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = subjectQuery,
                onValueChange = onSubjectQueryChange,
                placeholder = { Text("ابحث عن مادة أو قسم...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_subjects_search_input")
            )
            if (hasActiveClasses && selectedGradeFilter.isBlank()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = subjectsActiveOnly,
                        onClick = { onToggleSubjectsActiveOnly(true) },
                        label = { Text("مواد الصفوف المفعّلة") },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("admin_subjects_scope_active")
                    )
                    FilterChip(
                        selected = !subjectsActiveOnly,
                        onClick = { onToggleSubjectsActiveOnly(false) },
                        label = { Text("كل مواد الدليل") },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("admin_subjects_scope_all")
                    )
                }
            }
            EduOrderedFilterDropdown(
                label = "تصفية حسب الصف",
                selectedValue = selectedGradeFilter,
                options = buildList {
                    add(EduDropdownOption("", if (hasActiveClasses && subjectsActiveOnly) "الصفوف المفعّلة" else "كل الصفوف"))
                    allGrades.forEach { add(EduDropdownOption(it.key, it.displayName)) }
                },
                onSelect = onSelectGradeFilter,
                testTag = "admin_subjects_grade_filter"
            )
        }
    }

    if (subjects.isEmpty()) {
        item(key = "admin_subjects_empty") {
            AdminEmptyStateCard(
                icon = Icons.AutoMirrored.Rounded.MenuBook,
                title = "لا توجد مواد مطابقة",
                subtitle = if (hasActiveClasses && subjectsActiveOnly && selectedGradeFilter.isBlank()) {
                    "لا توجد مواد مرتبطة بالصفوف المفعّلة حالياً. يمكنك عرض «كل مواد الدليل» أو إضافة مادة جديدة من الزر في الأسفل."
                } else {
                    "استخدم زر «إضافة مادة» في الأسفل لإنشاء مادة جديدة أو عدّل عامل التصفية."
                }
            )
        }
    } else {
        items(subjects, key = { "subject_${it.key}" }) { subject ->
            val linkedGradeKeys = subjectGrades[subject.key].orEmpty()
            val components = allComponentsBySubject[subject.key].orEmpty()
            AdminSubjectCard(
                subject = subject,
                linkedGradeNames = linkedGradeKeys.sorted().map { key ->
                    allGrades.firstOrNull { it.key == key }?.displayName ?: key
                },
                components = components,
                onEditSubject = { onEditSubject(subject) },
                onDeleteSubject = { onDeleteSubject(subject) },
                onAddComponent = { onAddComponent(subject.key, subject.displayName) },
                onRenameComponent = { onRenameComponent(subject.key, it) },
                onToggleComponentEnabled = onToggleComponentEnabled,
                onUnlinkComponent = { onUnlinkComponent(subject.key, it) }
            )
        }
    }
}

@Composable
private fun subjectAccentColors(subjectKey: String): Pair<Color, Color> {
    return when (kotlin.math.abs(subjectKey.hashCode()) % 4) {
        0 -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.primaryContainer
        1 -> MaterialTheme.colorScheme.secondary to MaterialTheme.colorScheme.secondaryContainer
        2 -> EduBlue to EduBlue.copy(alpha = 0.14f)
        else -> EduAmberWarning to EduAmberWarningBg
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminSubjectCard(
    subject: CurriculumCatalogEntryItem,
    linkedGradeNames: List<String>,
    components: List<CurriculumComponentOption>,
    onEditSubject: () -> Unit,
    onDeleteSubject: () -> Unit,
    onAddComponent: () -> Unit,
    onRenameComponent: (CurriculumComponentOption) -> Unit,
    onToggleComponentEnabled: (String, Boolean) -> Unit,
    onUnlinkComponent: (CurriculumComponentOption) -> Unit
) {
    var expanded by rememberSaveable(subject.key) { mutableStateOf(false) }
    val (accent, accentBg) = if (subject.isEnabled) {
        subjectAccentColors(subject.key)
    } else {
        EduAmberWarning to EduAmberWarningBg
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (subject.isEnabled) MaterialTheme.colorScheme.outlineVariant
            else EduAmberWarning.copy(alpha = 0.4f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_subject_card_${subject.key}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(accent)
            )
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(accentBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.MenuBook,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = subject.displayName,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${linkedGradeNames.size} صف مرتبط • ${components.size} قسم",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                if (!subject.isEnabled) {
                    AdminStatusBadge(
                        label = "معطّلة",
                        bgColor = EduAmberWarningBg,
                        textColor = EduAmberWarning
                    )
                }
                IconButton(
                    onClick = onEditSubject,
                    modifier = Modifier.testTag("admin_subject_edit_${subject.key}")
                ) {
                    Icon(
                        Icons.Outlined.Edit,
                        contentDescription = "تعديل ${subject.displayName}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onDeleteSubject,
                    modifier = Modifier.testTag("admin_subject_delete_${subject.key}")
                ) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = "حذف أو تعطيل ${subject.displayName}",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (linkedGradeNames.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val preview = linkedGradeNames.take(4)
                    preview.forEach { gradeName ->
                        AdminStatusBadge(
                            label = gradeName,
                            bgColor = MaterialTheme.colorScheme.surfaceVariant,
                            textColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (linkedGradeNames.size > 4) {
                        AdminStatusBadge(
                            label = "+${linkedGradeNames.size - 4}",
                            bgColor = MaterialTheme.colorScheme.surfaceVariant,
                            textColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { expanded = !expanded }
                    .padding(vertical = 6.dp)
                    .testTag("admin_subject_components_toggle_${subject.key}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "أقسام المادة (${components.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "إخفاء الأقسام" else "عرض الأقسام",
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (components.isEmpty()) {
                        Text(
                            text = "لا توجد أقسام مرتبطة بهذه المادة بعد.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        components.forEach { comp ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                    .testTag("admin_component_row_${subject.key}_${comp.key}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = comp.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (comp.isEnabled) MaterialTheme.colorScheme.onSurface
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (comp.isBuiltIn) "افتراضي" else "مخصص",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = comp.isEnabled,
                                    onCheckedChange = { onToggleComponentEnabled(comp.key, it) },
                                    modifier = Modifier.testTag("admin_component_toggle_${subject.key}_${comp.key}")
                                )
                                IconButton(
                                    onClick = { onRenameComponent(comp) },
                                    modifier = Modifier.testTag("admin_component_edit_${subject.key}_${comp.key}")
                                ) {
                                    Icon(
                                        Icons.Outlined.Edit,
                                        contentDescription = "إعادة تسمية ${comp.displayName}",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onUnlinkComponent(comp) },
                                    modifier = Modifier.testTag("admin_component_delete_${subject.key}_${comp.key}")
                                ) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "فصل أو تعطيل ${comp.displayName}",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = onAddComponent,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_component_add_${subject.key}")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("إضافة قسم للمادة")
                    }
                }
            }
        }
        }
    }
}

@Composable
fun AdminStatusBadge(
    label: String,
    bgColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun AdminEmptyStateCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditGradeDialog(
    editing: AdminGradeRowModel?,
    allTerms: List<CurriculumCatalogEntryItem>,
    availableCatalogGrades: List<AdminGradeRowModel> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (gradeKey: String, displayName: String, enabled: Boolean, termKeys: Set<String>, createWorkspaceIfNew: Boolean) -> Unit
) {
    val canPickFromCatalog = editing == null && availableCatalogGrades.isNotEmpty()
    var useCatalogMode by remember(editing, availableCatalogGrades.size) { mutableStateOf(canPickFromCatalog) }
    val initialCatalog = remember(availableCatalogGrades) { availableCatalogGrades.firstOrNull() }
    var selectedCatalogKey by remember(editing, initialCatalog) {
        mutableStateOf(if (canPickFromCatalog) initialCatalog?.gradeKey.orEmpty() else "")
    }
    var keyText by remember(editing, canPickFromCatalog, initialCatalog) {
        mutableStateOf(
            editing?.gradeKey ?: if (canPickFromCatalog) initialCatalog?.gradeKey.orEmpty() else ""
        )
    }
    var nameText by remember(editing, canPickFromCatalog, initialCatalog) {
        mutableStateOf(
            editing?.displayName ?: if (canPickFromCatalog) initialCatalog?.displayName.orEmpty() else ""
        )
    }
    var enabled by remember(editing) { mutableStateOf(editing?.isEnabled ?: true) }
    var selectedTerms by remember(editing, allTerms, canPickFromCatalog, initialCatalog) {
        mutableStateOf(
            editing?.activeTermKeys
                ?: initialCatalog?.activeTermKeys?.takeIf { canPickFromCatalog && it.isNotEmpty() }
                ?: allTerms.filter { it.isEnabled }.map { it.key }.toSet()
        )
    }
    var createWorkspace by remember(editing) { mutableStateOf(editing == null) }

    val normalizedKey = keyText.trim().uppercase(Locale.ROOT)
    val validKeyRegex = Regex("^[A-Z][A-Z0-9_]{1,31}$")
    val customKeyValid = normalizedKey.isBlank() || validKeyRegex.matches(normalizedKey)
    val isValid = nameText.trim().isNotBlank() && when {
        editing != null -> normalizedKey.isNotBlank()
        useCatalogMode -> normalizedKey.isNotBlank()
        else -> customKeyValid
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editing == null) "إضافة صف دراسي" else "تعديل الصف الدراسي") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (canPickFromCatalog) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = useCatalogMode,
                            onClick = {
                                useCatalogMode = true
                                val chosen = availableCatalogGrades.firstOrNull { it.gradeKey == selectedCatalogKey }
                                    ?: availableCatalogGrades.firstOrNull()
                                if (chosen != null) {
                                    selectedCatalogKey = chosen.gradeKey
                                    keyText = chosen.gradeKey
                                    nameText = chosen.displayName
                                    if (chosen.activeTermKeys.isNotEmpty()) {
                                        selectedTerms = chosen.activeTermKeys
                                    }
                                }
                            },
                            label = { Text("من الدليل المرجعي") },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("admin_dialog_grade_mode_catalog")
                        )
                        FilterChip(
                            selected = !useCatalogMode,
                            onClick = {
                                useCatalogMode = false
                                keyText = ""
                                nameText = ""
                                selectedTerms = allTerms.filter { it.isEnabled }.map { it.key }.toSet()
                            },
                            label = { Text("صف مخصص جديد") },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("admin_dialog_grade_mode_custom")
                        )
                    }
                }

                if (canPickFromCatalog && useCatalogMode) {
                    EduOrderedFilterDropdown(
                        label = "اختر الصف من قاعدة البيانات",
                        selectedValue = selectedCatalogKey,
                        options = availableCatalogGrades.map { row ->
                            EduDropdownOption(row.gradeKey, "${row.displayName} (${gradeStageLabel(row.gradeKey)})")
                        },
                        onSelect = { chosenKey ->
                            selectedCatalogKey = chosenKey
                            val chosen = availableCatalogGrades.firstOrNull { it.gradeKey == chosenKey }
                            keyText = chosenKey
                            if (chosen != null) {
                                nameText = chosen.displayName
                                if (chosen.activeTermKeys.isNotEmpty()) {
                                    selectedTerms = chosen.activeTermKeys
                                }
                            }
                        },
                        testTag = "admin_dialog_grade_catalog_picker"
                    )
                }

                OutlinedTextField(
                    value = nameText,
                    onValueChange = { nameText = it },
                    label = { Text("اسم الصف المعروض") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_dialog_grade_name")
                )

                if (editing != null || !useCatalogMode) {
                    OutlinedTextField(
                        value = keyText,
                        onValueChange = { if (editing == null) keyText = it },
                        enabled = editing == null,
                        isError = editing == null && !customKeyValid,
                        label = {
                            Text(
                                if (editing == null) "رمز الصف (اختياري — يُولّد تلقائياً)"
                                else "رمز الصف"
                            )
                        },
                        supportingText = if (editing == null && !customKeyValid) {
                            { Text("استخدم أحرفاً إنجليزية كبيرة أو أرقاماً أو _ (مثل G13 أو KG_1).") }
                        } else null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_dialog_grade_key")
                    )
                }

                if (editing != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("الصف مفعّل", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = enabled, onCheckedChange = { enabled = it })
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { createWorkspace = !createWorkspace },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = createWorkspace, onCheckedChange = { createWorkspace = it })
                        Text("إنشاء مساحة عمل (فصل) لهذا الصف أيضاً", style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (allTerms.isNotEmpty()) {
                    Text(
                        "الفصول الدراسية المتاحة لهذا الصف:",
                        style = MaterialTheme.typography.labelLarge
                    )
                    allTerms.forEach { term ->
                        val checked = term.key in selectedTerms
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    selectedTerms = if (checked) selectedTerms - term.key else selectedTerms + term.key
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    selectedTerms = if (isChecked) selectedTerms + term.key else selectedTerms - term.key
                                }
                            )
                            Text(term.displayName, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(normalizedKey, nameText.trim(), enabled, selectedTerms, createWorkspace) },
                enabled = isValid,
                modifier = Modifier.testTag("admin_dialog_grade_save")
            ) {
                Text(if (editing == null) "إضافة" else "حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun AddEditTermDialog(
    editing: CurriculumCatalogEntryItem?,
    onDismiss: () -> Unit,
    onSave: (termKey: String, displayName: String, enabled: Boolean) -> Unit
) {
    var keyText by remember(editing) { mutableStateOf(editing?.key ?: "") }
    var nameText by remember(editing) { mutableStateOf(editing?.displayName ?: "") }
    var enabled by remember(editing) { mutableStateOf(editing?.isEnabled ?: true) }
    val normalizedKey = keyText.trim().uppercase(Locale.ROOT)
    val keyValid = normalizedKey.isBlank() || Regex("^[A-Z][A-Z0-9_]{1,31}$").matches(normalizedKey)
    val isValid = nameText.trim().isNotBlank() && (if (editing != null) normalizedKey.isNotBlank() else keyValid)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editing == null) "إضافة فصل دراسي" else "تعديل الفصل الدراسي") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = nameText,
                    onValueChange = { nameText = it },
                    label = { Text("اسم الفصل الدراسي") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_dialog_term_name")
                )
                OutlinedTextField(
                    value = keyText,
                    onValueChange = { if (editing == null) keyText = it },
                    enabled = editing == null,
                    isError = editing == null && !keyValid,
                    label = {
                        Text(
                            if (editing == null) "رمز الفصل (اختياري — يُولّد تلقائياً)"
                            else "رمز الفصل"
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_dialog_term_key")
                )
                if (editing != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("مفعّل", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = enabled, onCheckedChange = { enabled = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(normalizedKey, nameText.trim(), enabled) },
                enabled = isValid,
                modifier = Modifier.testTag("admin_dialog_term_save")
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditSubjectDialog(
    editing: CurriculumCatalogEntryItem?,
    initialGradeKeys: Set<String>,
    allGrades: List<CurriculumCatalogEntryItem>,
    onDismiss: () -> Unit,
    onSave: (subjectKey: String, displayName: String, enabled: Boolean, gradeKeys: Set<String>) -> Unit
) {
    var keyText by remember(editing) { mutableStateOf(editing?.key ?: "") }
    var nameText by remember(editing) { mutableStateOf(editing?.displayName ?: "") }
    var enabled by remember(editing) { mutableStateOf(editing?.isEnabled ?: true) }
    var selectedGrades by remember(editing, initialGradeKeys) { mutableStateOf(initialGradeKeys) }
    val normalizedKey = keyText.trim().uppercase(Locale.ROOT)
    val keyValid = normalizedKey.isBlank() || Regex("^[A-Z][A-Z0-9_]{1,31}$").matches(normalizedKey)
    val isValid = nameText.trim().isNotBlank() && (if (editing != null) normalizedKey.isNotBlank() else keyValid)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editing == null) "إضافة مادة دراسية" else "تعديل المادة الدراسية") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = nameText,
                    onValueChange = { nameText = it },
                    label = { Text("اسم المادة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_dialog_subject_name")
                )
                OutlinedTextField(
                    value = keyText,
                    onValueChange = { if (editing == null) keyText = it },
                    enabled = editing == null,
                    isError = editing == null && !keyValid,
                    label = {
                        Text(
                            if (editing == null) "رمز المادة (اختياري — يُولّد تلقائياً)"
                            else "رمز المادة"
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_dialog_subject_key")
                )
                if (editing != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("المادة مفعّلة", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = enabled, onCheckedChange = { enabled = it })
                    }
                }
                Text("الصفوف المرتبطة بالمادة:", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    allGrades.forEach { grade ->
                        val selected = grade.key in selectedGrades
                        FilterChip(
                            selected = selected,
                            onClick = {
                                selectedGrades = if (selected) selectedGrades - grade.key else selectedGrades + grade.key
                            },
                            label = { Text(grade.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(normalizedKey, nameText.trim(), enabled, selectedGrades) },
                enabled = isValid,
                modifier = Modifier.testTag("admin_dialog_subject_save")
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
fun AddComponentDialog(
    subjectName: String,
    onDismiss: () -> Unit,
    onSave: (componentKey: String, displayName: String) -> Unit
) {
    var keyText by remember { mutableStateOf("") }
    var nameText by remember { mutableStateOf("") }
    val normalizedKey = keyText.trim().uppercase(Locale.ROOT)
    val keyValid = normalizedKey.isBlank() || Regex("^[A-Z][A-Z0-9_]{1,31}$").matches(normalizedKey)
    val isValid = nameText.trim().isNotBlank() && keyValid

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة قسم لمادة $subjectName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = nameText,
                    onValueChange = { nameText = it },
                    label = { Text("اسم القسم") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_dialog_component_name")
                )
                OutlinedTextField(
                    value = keyText,
                    onValueChange = { keyText = it },
                    isError = !keyValid,
                    label = { Text("رمز القسم (اختياري — يُولّد تلقائياً)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_dialog_component_key")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(normalizedKey, nameText.trim()) },
                enabled = isValid,
                modifier = Modifier.testTag("admin_dialog_component_save")
            ) {
                Text("إضافة")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun RenameComponentDialog(
    component: CurriculumComponentOption,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var nameText by remember(component) { mutableStateOf(component.displayName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعديل اسم القسم") },
        text = {
            OutlinedTextField(
                value = nameText,
                onValueChange = { nameText = it },
                label = { Text("الاسم الجديد") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("admin_dialog_component_rename_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(nameText.trim()) },
                enabled = nameText.trim().isNotBlank(),
                modifier = Modifier.testTag("admin_dialog_component_rename_save")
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
fun ConfirmAdminActionDialog(
    title: String,
    message: String,
    confirmLabel: String = "تأكيد",
    isDestructive: Boolean = true,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = if (isDestructive) {
                    ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                } else {
                    ButtonDefaults.buttonColors()
                },
                modifier = Modifier.testTag("admin_confirm_dialog_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
