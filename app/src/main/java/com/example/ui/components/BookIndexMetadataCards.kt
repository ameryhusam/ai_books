package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.workspace.BookIndexCoverageSummary
import com.example.data.workspace.BookIndexDraftEditor
import com.example.data.workspace.BookIndexIntakeDraft
import com.example.data.workspace.BookMetadataMapper
import com.example.data.workspace.WorkspacePathContract
import com.example.data.workspace.IndexSourceLayout
import com.example.ui.theme.EduFieldBg
import com.example.ui.theme.EduGreen
import com.example.ui.theme.EduGreenDark
import com.example.ui.theme.EduInk
import com.example.ui.theme.EduLine
import com.example.ui.theme.EduMint
import com.example.ui.theme.EduMuted
import com.example.ui.theme.EduOrange
import com.example.ui.theme.EduPurple
import com.example.ui.theme.EduSecurityBg
import com.example.ui.theme.EduSecurityText
import com.example.ui.theme.EduWhite

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookIndexCoverageSummaryCard(
    draft: BookIndexIntakeDraft,
    summary: BookIndexCoverageSummary,
    onConfirmAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val needsBatchConfirm = summary.assignedUnits < summary.totalUnits ||
        summary.assignedLessons < summary.totalLessons ||
        draft.sourceLayoutEvidence.isBlank()

    EduPanel(
        modifier = modifier
            .fillMaxWidth()
            .testTag("review_coverage_summary_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.review_parts_summary_heading),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${summary.coveredPagesCount} / ${summary.totalPdfPages} ص",
                style = MaterialTheme.typography.labelLarge,
                color = EduGreenDark,
                fontWeight = FontWeight.ExtraBold
            )
        }

        LinearProgressIndicator(
            progress = { summary.coverageFraction },
            modifier = Modifier.fillMaxWidth(),
            color = if (summary.invalidPageLessonsCount > 0) EduOrange else EduGreen,
            trackColor = EduLine
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SummaryMetricBadge(
                label = "الجزء الأول: ${summary.p01Units} وحدة",
                containerColor = EduMint,
                contentColor = EduGreenDark
            )
            SummaryMetricBadge(
                label = "الجزء الثاني: ${summary.p02Units} وحدة",
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = EduPurple
            )
            SummaryMetricBadge(
                label = "مؤكد: ${summary.assignedUnits}/${summary.totalUnits} وحدة • ${summary.assignedLessons}/${summary.totalLessons} درس",
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = EduInk
            )
            if (summary.unassignedUnits > 0) {
                SummaryMetricBadge(
                    label = "دون جزء: ${summary.unassignedUnits}",
                    containerColor = EduOrange.copy(alpha = 0.16f),
                    contentColor = EduInk
                )
            }
        }

        if (summary.overlappingRanges.isNotEmpty()) {
            Surface(
                color = EduOrange.copy(alpha = 0.12f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, EduOrange.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    summary.overlappingRanges.forEach { warning ->
                        Text(
                            text = "• $warning",
                            style = MaterialTheme.typography.bodySmall,
                            color = EduInk
                        )
                    }
                }
            }
        }

        if (draft.units.isNotEmpty() && needsBatchConfirm) {
            OutlinedButton(
                onClick = onConfirmAll,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, EduGreen),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("review_confirm_all_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DoneAll,
                    contentDescription = null,
                    tint = EduGreenDark,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.review_confirm_all_cta),
                    color = EduGreenDark,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun SummaryMetricBadge(
    label: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = containerColor
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookMetadataReviewCard(
    draft: BookIndexIntakeDraft,
    onUpdateDraft: ((BookIndexIntakeDraft) -> BookIndexIntakeDraft) -> Unit,
    modifier: Modifier = Modifier,
    availableGrades: Map<String, String> = BookMetadataMapper.allGrades(),
    availableSubjects: Map<String, String> = BookMetadataMapper.allSubjects(),
    availableComponentsBySubject: Map<String, Map<String, String>> = emptyMap()
) {
    val grades = availableGrades
    val subjects = availableSubjects
    val components = availableComponentsBySubject[draft.subjectKey.uppercase()].orEmpty()
    // Room catalog entries take precedence; the bundled canonical curriculum is a safe
    // fallback for already-recognized grade keys when a workspace has not loaded its catalog yet.
    val hasGrade = grades.containsKey(draft.gradeKey.uppercase()) ||
        BookMetadataMapper.gradeDisplayName(draft.gradeKey) != null
    val identityValid = remember(draft.gradeKey, draft.subjectKey, draft.componentKey, hasGrade, components, subjects) {
        hasGrade &&
            subjects.containsKey(draft.subjectKey.uppercase()) &&
            (draft.componentKey.isNullOrBlank() || components.containsKey(draft.componentKey.uppercase()))
    }
    val sortedGrades = remember(grades) { grades.toSortedMap() }
    val basicGrades = remember(sortedGrades) {
        sortedGrades.filterKeys { key ->
            val num = key.removePrefix("G").toIntOrNull()
            num != null && num in 1..9
        }
    }
    val secondaryGrades = remember(sortedGrades) {
        sortedGrades.filterKeys { key ->
            val num = key.removePrefix("G").toIntOrNull()
            num != null && num in 10..12
        }
    }
    val otherGrades = remember(sortedGrades, basicGrades, secondaryGrades) {
        sortedGrades.filterKeys { it !in basicGrades && it !in secondaryGrades }
    }

    var gradeExpanded by remember { mutableStateOf(false) }
    var subjectExpanded by remember { mutableStateOf(false) }
    var componentExpanded by remember { mutableStateOf(false) }

    val selectedGradeDisplay = grades[draft.gradeKey.uppercase()]
        ?: BookMetadataMapper.gradeDisplayName(draft.gradeKey)
        ?: draft.gradeName.takeIf { it.isNotBlank() }
        ?: "اختر الصف الدراسي"
    val selectedSubjectDisplay = if (!hasGrade) "اختر الصف أولاً" else {
        subjects[draft.subjectKey.uppercase()]
            ?: draft.subjectName?.takeIf { it.isNotBlank() }
            ?: "اختر المادة الدراسية"
    }
    val selectedComponentDisplay = draft.componentKey?.uppercase()?.let { cKey ->
        components[cKey] ?: BookMetadataMapper.componentDisplayName(cKey) ?: "قسم غير معروف"
    } ?: "بدون قسم"

    EduPanel(
        modifier = modifier
            .fillMaxWidth()
            .testTag("review_book_metadata_card")
    ) {
        Text(
            text = stringResource(R.string.review_section_book_meta),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold
        )
        val resolvedTitle = subjects[draft.subjectKey.uppercase()].orEmpty().ifBlank { "يُحدد تلقائياً عند اختيار المادة" }
        Text(
            text = "عنوان الكتاب المعتمد: $resolvedTitle",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.testTag("review_book_title_readonly")
        )

        // Fixed slot 2: Grade Dropdown (grouped Basic 1-9 / Secondary 10-12 inside menu)
        ExposedDropdownMenuBox(
            expanded = gradeExpanded,
            onExpandedChange = { gradeExpanded = !gradeExpanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = selectedGradeDisplay,
                onValueChange = {},
                readOnly = true,
                singleLine = true,
                label = { Text("الصف الدراسي", style = MaterialTheme.typography.labelSmall, color = EduMuted) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = gradeExpanded) },
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = EduWhite,
                    unfocusedContainerColor = EduWhite,
                    focusedBorderColor = EduGreen,
                    unfocusedBorderColor = EduLine,
                    focusedTextColor = EduInk,
                    unfocusedTextColor = EduInk
                ),
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                    .fillMaxWidth()
                    .testTag("review_grade_dropdown")
            )
            ExposedDropdownMenu(
                expanded = gradeExpanded,
                onDismissRequest = { gradeExpanded = false }
            ) {
                if (basicGrades.isNotEmpty()) {
                    Text(
                        text = "المرحلة الأساسية (1–9)",
                        style = MaterialTheme.typography.labelSmall,
                        color = EduGreenDark,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                    basicGrades.forEach { (gKey, gName) ->
                        val active = draft.gradeKey.equals(gKey, ignoreCase = true)
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = gName,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                    color = if (active) EduGreenDark else EduInk
                                )
                            },
                            trailingIcon = if (active) {
                                { Icon(Icons.Rounded.Check, contentDescription = null, tint = EduGreenDark, modifier = Modifier.size(16.dp)) }
                            } else null,
                            onClick = {
                                gradeExpanded = false
                                onUpdateDraft {
                                    BookIndexDraftEditor.updateBookMetadata(
                                        it,
                                        gradeKey = gKey,
                                        gradeName = gName
                                    )
                                }
                            },
                            modifier = Modifier.testTag("review_grade_pill_$gKey")
                        )
                    }
                }
                if (secondaryGrades.isNotEmpty()) {
                    if (basicGrades.isNotEmpty()) {
                        HorizontalDivider(color = EduLine)
                    }
                    Text(
                        text = "المرحلة الثانوية (10–12)",
                        style = MaterialTheme.typography.labelSmall,
                        color = EduPurple,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                    secondaryGrades.forEach { (gKey, gName) ->
                        val active = draft.gradeKey.equals(gKey, ignoreCase = true)
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = gName,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                    color = if (active) EduGreenDark else EduInk
                                )
                            },
                            trailingIcon = if (active) {
                                { Icon(Icons.Rounded.Check, contentDescription = null, tint = EduGreenDark, modifier = Modifier.size(16.dp)) }
                            } else null,
                            onClick = {
                                gradeExpanded = false
                                onUpdateDraft {
                                    BookIndexDraftEditor.updateBookMetadata(
                                        it,
                                        gradeKey = gKey,
                                        gradeName = gName
                                    )
                                }
                            },
                            modifier = Modifier.testTag("review_grade_pill_$gKey")
                        )
                    }
                }
                if (otherGrades.isNotEmpty()) {
                    if (basicGrades.isNotEmpty() || secondaryGrades.isNotEmpty()) {
                        HorizontalDivider(color = EduLine)
                    }
                    otherGrades.forEach { (gKey, gName) ->
                        val active = draft.gradeKey.equals(gKey, ignoreCase = true)
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = gName,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                    color = if (active) EduGreenDark else EduInk
                                )
                            },
                            trailingIcon = if (active) {
                                { Icon(Icons.Rounded.Check, contentDescription = null, tint = EduGreenDark, modifier = Modifier.size(16.dp)) }
                            } else null,
                            onClick = {
                                gradeExpanded = false
                                onUpdateDraft {
                                    BookIndexDraftEditor.updateBookMetadata(
                                        it,
                                        gradeKey = gKey,
                                        gradeName = gName
                                    )
                                }
                            },
                            modifier = Modifier.testTag("review_grade_pill_$gKey")
                        )
                    }
                }
            }
        }

        // Fixed slot 3: Subject Dropdown
        ExposedDropdownMenuBox(
            expanded = subjectExpanded,
            onExpandedChange = { expanded -> if (hasGrade) subjectExpanded = expanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = selectedSubjectDisplay,
                onValueChange = {},
                readOnly = true,
                enabled = hasGrade,
                singleLine = true,
                label = { Text("المادة الدراسية", style = MaterialTheme.typography.labelSmall, color = EduMuted) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = subjectExpanded) },
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = EduWhite,
                    unfocusedContainerColor = EduWhite,
                    focusedBorderColor = EduGreen,
                    unfocusedBorderColor = EduLine,
                    focusedTextColor = EduInk,
                    unfocusedTextColor = EduInk
                ),
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = hasGrade)
                    .fillMaxWidth()
                    .testTag("review_subject_dropdown")
            )
            ExposedDropdownMenu(
                expanded = subjectExpanded,
                onDismissRequest = { subjectExpanded = false }
            ) {
                subjects.forEach { (sKey, sName) ->
                    val active = draft.subjectKey.equals(sKey, ignoreCase = true)
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = sName,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                color = if (active) EduGreenDark else EduInk
                            )
                        },
                        trailingIcon = if (active) {
                            { Icon(Icons.Rounded.Check, contentDescription = null, tint = EduGreenDark, modifier = Modifier.size(16.dp)) }
                        } else null,
                        onClick = {
                            subjectExpanded = false
                            onUpdateDraft {
                                val allowed = availableComponentsBySubject[sKey].orEmpty().keys
                                BookIndexDraftEditor.updateBookMetadata(
                                    it,
                                    bookTitle = sName,
                                    subjectKey = sKey,
                                    subjectName = sName,
                                    componentKey = it.componentKey?.takeIf { key -> key in allowed }
                                )
                            }
                        },
                        modifier = Modifier.testTag("review_subject_pill_$sKey")
                    )
                }
            }
        }

        // القسم الاختياري: يظهر فقط للمواد التي لها مكونات مسجلة
        if (components.isNotEmpty()) {
            
            ExposedDropdownMenuBox(
                expanded = componentExpanded,
                onExpandedChange = { componentExpanded = !componentExpanded },
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = selectedComponentDisplay,
                    onValueChange = {},
                    readOnly = true,
                    singleLine = true,
                    label = { Text("قسم المادة (اختياري)", style = MaterialTheme.typography.labelSmall, color = EduMuted) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = componentExpanded) },
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = EduWhite,
                        unfocusedContainerColor = EduWhite,
                        focusedBorderColor = EduGreen,
                        unfocusedBorderColor = EduLine,
                        focusedTextColor = EduInk,
                        unfocusedTextColor = EduInk
                    ),
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                        .fillMaxWidth()
                        .testTag("review_component_dropdown")
                )
                ExposedDropdownMenu(
                    expanded = componentExpanded,
                    onDismissRequest = { componentExpanded = false }
                ) {
                    val noneActive = draft.componentKey.isNullOrBlank()
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "بدون قسم",
                                fontWeight = if (noneActive) FontWeight.Bold else FontWeight.Normal,
                                color = if (noneActive) EduGreenDark else EduInk
                            )
                        },
                        trailingIcon = if (noneActive) {
                            { Icon(Icons.Rounded.Check, contentDescription = null, tint = EduGreenDark, modifier = Modifier.size(16.dp)) }
                        } else null,
                        onClick = {
                            componentExpanded = false
                            onUpdateDraft { BookIndexDraftEditor.updateBookMetadata(it, componentKey = null) }
                        },
                        modifier = Modifier.testTag("review_component_pill_none")
                    )
                    components.forEach { (cKey, cName) ->
                        val active = draft.componentKey.equals(cKey, ignoreCase = true)
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = cName,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                    color = if (active) EduGreenDark else EduInk
                                )
                            },
                            trailingIcon = if (active) {
                                { Icon(Icons.Rounded.Check, contentDescription = null, tint = EduGreenDark, modifier = Modifier.size(16.dp)) }
                            } else null,
                            onClick = {
                                componentExpanded = false
                                onUpdateDraft { BookIndexDraftEditor.updateBookMetadata(it, componentKey = cKey) }
                            },
                            modifier = Modifier.testTag("review_component_pill_$cKey")
                        )
                    }
                }
            }
    
    
        }

        // الطبعة: قيمة مستقلة عن الصف والمادة والجزء
        ReviewTextField(
            label = "سنة الطبعة (4 أرقام)",
            value = draft.editionKey,
            onValueChange = { raw ->
                val normalized = WorkspacePathContract.normalizeEditionDigits(raw)
                onUpdateDraft { it.copy(editionKey = normalized, reviewerConfirmed = false) }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("review_edition_year_input")
        )

        if (!identityValid) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = EduOrange,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "تنبيه: التركيبة المحددة (${grades[draft.gradeKey.uppercase()] ?: BookMetadataMapper.gradeDisplayName(draft.gradeKey) ?: draft.gradeName.ifBlank { "صف غير محدد" }} / ${subjects[draft.subjectKey.uppercase()] ?: draft.subjectName?.ifBlank { "مادة غير محددة" } ?: "مادة غير محددة"}${draft.componentKey?.let { key -> " / ${components[key] ?: BookMetadataMapper.componentDisplayName(key) ?: "قسم غير معروف"}" } ?: ""}) غير مكتملة أو غير متوافقة مع كتالوج المناهج المعتمد.",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduOrange
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SourceLayoutAndPartsCard(
    draft: BookIndexIntakeDraft,
    onUpdateDraft: ((BookIndexIntakeDraft) -> BookIndexIntakeDraft) -> Unit,
    modifier: Modifier = Modifier
) {
    val conflicts = remember(draft) { BookIndexDraftEditor.detectRegistrationConflicts(draft) }
    val partDisplayLabel = when (draft.partKey) {
        "P01" -> "الجزء الأول"
        "P02" -> "الجزء الثاني"
        "BOTH" -> "كتاب كامل (الجزآن معاً)"
        else -> "الجزء المحدد"
    }
    var layoutExpanded by remember { mutableStateOf(false) }
    val selectedLayoutDisplay = when {
        draft.sourceLayout == IndexSourceLayout.MERGED_PARTS_FILE || draft.partKey == "BOTH" ->
            "كتاب كامل مدمج (الجزآن معاً)"
        draft.sourceLayout == IndexSourceLayout.SINGLE_PART_FILE && draft.partKey == "P02" ->
            "جزء مستقل — الجزء الثاني"
        draft.sourceLayout == IndexSourceLayout.SINGLE_PART_FILE && draft.partKey == "P01" ->
            "جزء مستقل — الجزء الأول"
        else -> "اختر بنية الملف والجزء"
    }

    EduPanel(
        modifier = modifier
            .fillMaxWidth()
            .testTag("review_layout_parts_card")
    ) {
        Text(
            text = stringResource(R.string.review_section_layout_parts),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold
        )
        ExposedDropdownMenuBox(
            expanded = layoutExpanded,
            onExpandedChange = { layoutExpanded = !layoutExpanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = selectedLayoutDisplay,
                onValueChange = {},
                readOnly = true,
                singleLine = true,
                label = { Text("بنية الملف والجزء الدراسي", style = MaterialTheme.typography.labelSmall, color = EduMuted) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = layoutExpanded) },
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = EduWhite,
                    unfocusedContainerColor = EduWhite,
                    focusedBorderColor = EduGreen,
                    unfocusedBorderColor = EduLine,
                    focusedTextColor = EduInk,
                    unfocusedTextColor = EduInk
                ),
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                    .fillMaxWidth()
                    .testTag("review_layout_dropdown")
            )
            ExposedDropdownMenu(
                expanded = layoutExpanded,
                onDismissRequest = { layoutExpanded = false }
            ) {
                val p01Active = draft.sourceLayout == IndexSourceLayout.SINGLE_PART_FILE && draft.partKey == "P01"
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "جزء مستقل — الجزء الأول",
                            fontWeight = if (p01Active) FontWeight.Bold else FontWeight.Normal,
                            color = if (p01Active) EduGreenDark else EduInk
                        )
                    },
                    trailingIcon = if (p01Active) {
                        { Icon(Icons.Rounded.Check, contentDescription = null, tint = EduGreenDark, modifier = Modifier.size(16.dp)) }
                    } else null,
                    onClick = {
                        layoutExpanded = false
                        onUpdateDraft {
                            BookIndexDraftEditor.setSinglePartKey(
                                BookIndexDraftEditor.setSourceLayout(it, IndexSourceLayout.SINGLE_PART_FILE),
                                "P01"
                            )
                        }
                    },
                    modifier = Modifier.testTag("review_single_part_pill_P01")
                )
                val p02Active = draft.sourceLayout == IndexSourceLayout.SINGLE_PART_FILE && draft.partKey == "P02"
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "جزء مستقل — الجزء الثاني",
                            fontWeight = if (p02Active) FontWeight.Bold else FontWeight.Normal,
                            color = if (p02Active) EduGreenDark else EduInk
                        )
                    },
                    trailingIcon = if (p02Active) {
                        { Icon(Icons.Rounded.Check, contentDescription = null, tint = EduGreenDark, modifier = Modifier.size(16.dp)) }
                    } else null,
                    onClick = {
                        layoutExpanded = false
                        onUpdateDraft {
                            BookIndexDraftEditor.setSinglePartKey(
                                BookIndexDraftEditor.setSourceLayout(it, IndexSourceLayout.SINGLE_PART_FILE),
                                "P02"
                            )
                        }
                    },
                    modifier = Modifier.testTag("review_single_part_pill_P02")
                )
                val mergedActive = draft.sourceLayout == IndexSourceLayout.MERGED_PARTS_FILE
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "كتاب كامل مدمج (الجزآن معاً)",
                            fontWeight = if (mergedActive) FontWeight.Bold else FontWeight.Normal,
                            color = if (mergedActive) EduGreenDark else EduInk
                        )
                    },
                    trailingIcon = if (mergedActive) {
                        { Icon(Icons.Rounded.Check, contentDescription = null, tint = EduGreenDark, modifier = Modifier.size(16.dp)) }
                    } else null,
                    onClick = {
                        layoutExpanded = false
                        onUpdateDraft { BookIndexDraftEditor.setSourceLayout(it, IndexSourceLayout.MERGED_PARTS_FILE) }
                    },
                    modifier = Modifier.testTag("review_layout_merged_parts_pill")
                )
            }
        }

        if (draft.sourceLayout == IndexSourceLayout.MERGED_PARTS_FILE) {
            Text(
                text = "وضع الكتاب الكامل: يمكن إسناد الوحدات لاحقاً بين الجزء الأول والجزء الثاني.",
                style = MaterialTheme.typography.bodySmall,
                color = EduGreenDark
            )
        }

        ReviewTextField(
            label = "سبب تصنيف بنية الملف",
            value = draft.sourceLayoutEvidence,
            onValueChange = { ev ->
                onUpdateDraft { it.copy(sourceLayoutEvidence = ev, reviewerConfirmed = false) }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("review_layout_evidence_input")
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TextButton(
                onClick = {
                    val autoEvidence = when (draft.sourceLayout) {
                        IndexSourceLayout.SINGLE_PART_FILE -> "تحقق المراجع من صفحة الغلاف أن الملف يمثل $partDisplayLabel"
                        IndexSourceLayout.MERGED_PARTS_FILE -> "تحقق المراجع من أن الملف مدمج ويحتوي الجزأين الأول والثاني معاً"
                        IndexSourceLayout.UNKNOWN -> "تحقق المراجع من بنية الملف والغلاف"
                    }
                    onUpdateDraft { it.copy(sourceLayoutEvidence = autoEvidence, reviewerConfirmed = false) }
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("review_fill_evidence_button")
            ) {
                Text("تعبئة دليل قياسي", color = EduGreenDark, style = MaterialTheme.typography.labelMedium)
            }
            listOf(
                "مذكور في صفحة الغلاف",
                "مذكور في الترويسة",
                "مستنتج من اسم الملف"
            ).forEach { prefix ->
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = EduFieldBg,
                    border = BorderStroke(1.dp, EduLine),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable {
                            val built = when (draft.sourceLayout) {
                                IndexSourceLayout.SINGLE_PART_FILE -> "$prefix أن الكتاب هو $partDisplayLabel"
                                IndexSourceLayout.MERGED_PARTS_FILE -> "$prefix أن الكتاب يضم الجزأين الأول والثاني معاً"
                                IndexSourceLayout.UNKNOWN -> prefix
                            }
                            onUpdateDraft { it.copy(sourceLayoutEvidence = built, reviewerConfirmed = false) }
                        }
                ) {
                    Text(
                        text = prefix,
                        style = MaterialTheme.typography.labelSmall,
                        color = EduInk,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }
        }

        if (conflicts.isNotEmpty()) {
            Surface(
                color = EduSecurityBg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, EduOrange.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("registration_conflict_warning_card")
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    conflicts.forEach { conflict ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = EduOrange,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = conflict.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = EduSecurityText
                            )
                        }
                        conflict.suggestedEvidenceFix?.let { fix ->
                            OutlinedButton(
                                onClick = {
                                    onUpdateDraft { it.copy(sourceLayoutEvidence = fix, reviewerConfirmed = false) }
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, EduOrange),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = EduSecurityText),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("apply_conflict_evidence_fix_button")
                            ) {
                                Text("تصحيح سبب التصنيف تلقائياً", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }

        if (!draft.directImageNumbering) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("معايرة ترقيم الصفحات", style = MaterialTheme.typography.labelLarge, color = EduInk)
                Text(
                    text = "الصفحة 1 المطبوعة تقابل الصفحة ${1 + draft.offset} في ملف PDF",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduMuted
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // First in RTL Row renders on the right (+ increases page offset)
                    OutlinedButton(
                        onClick = { onUpdateDraft { BookIndexDraftEditor.adjustOffset(it, 1) } },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("review_offset_plus_button")
                    ) { Text("+") }
                    ReviewSignedNumberField(
                        label = "الفرق",
                        value = draft.offset,
                        onValueChange = { newOffset ->
                            onUpdateDraft { BookIndexDraftEditor.setOffset(it, newOffset) }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("review_offset_input")
                    )
                    // Last in RTL Row renders on the left (- decreases page offset)
                    OutlinedButton(
                        onClick = { onUpdateDraft { BookIndexDraftEditor.adjustOffset(it, -1) } },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("review_offset_minus_button")
                    ) { Text("-") }
                }
            }
        } else {
            Text(
                "ترقيم الصور مباشر: رقم الصفحة المطبوعة يطابق اسم الصورة، ولا تُستخدم إزاحة الصفحات.",
                style = MaterialTheme.typography.bodySmall,
                color = EduMuted
            )
        }
    }
}

@Composable
fun ReviewTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, style = MaterialTheme.typography.labelSmall, color = EduMuted) },
        singleLine = true,
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = EduWhite,
            unfocusedContainerColor = EduWhite,
            focusedBorderColor = EduGreen,
            unfocusedBorderColor = EduLine,
            focusedTextColor = EduInk,
            unfocusedTextColor = EduInk
        ),
        modifier = modifier
    )
}

@Composable
fun ReviewOptionalIntField(
    label: String,
    value: Int?,
    placeholder: String = "",
    onValueChange: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value?.toString() ?: "",
        onValueChange = { raw ->
            val digits = raw.filter { it.isDigit() }
            onValueChange(if (digits.isEmpty()) null else digits.toIntOrNull())
        },
        label = { Text(label, style = MaterialTheme.typography.labelSmall, color = EduMuted) },
        placeholder = if (placeholder.isNotBlank()) {
            { Text(placeholder, style = MaterialTheme.typography.bodySmall, color = EduMuted) }
        } else null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = EduWhite,
            unfocusedContainerColor = EduWhite,
            focusedBorderColor = EduGreen,
            unfocusedBorderColor = EduLine,
            focusedTextColor = EduInk,
            unfocusedTextColor = EduInk
        ),
        modifier = modifier
    )
}

@Composable
fun ReviewSignedNumberField(
    label: String,
    value: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value.toString(),
        onValueChange = { raw ->
            val cleaned = raw.filterIndexed { i, ch -> ch.isDigit() || (i == 0 && ch == '-') }
            cleaned.toIntOrNull()?.let(onValueChange)
        },
        label = { Text(label, style = MaterialTheme.typography.labelSmall, color = EduMuted) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = EduWhite,
            unfocusedContainerColor = EduWhite,
            focusedBorderColor = EduGreen,
            unfocusedBorderColor = EduLine,
            focusedTextColor = EduInk,
            unfocusedTextColor = EduInk
        ),
        modifier = modifier
    )
}
