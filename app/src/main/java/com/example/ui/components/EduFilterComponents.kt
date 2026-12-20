package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.TaskCategory
import com.example.model.TaskType
import com.example.ui.theme.EduBlue
import com.example.ui.theme.EduFieldBg
import com.example.ui.theme.EduInk
import com.example.ui.theme.EduLine
import com.example.ui.theme.EduMuted
import com.example.ui.theme.EduRadii
import com.example.ui.theme.EduWhite

data class EduDropdownOption<T>(
    val value: T,
    val label: String,
    val count: Int? = null,
    val subtitle: String? = null,
    val testTag: String? = null
)

@Composable
fun <T> EduOrderedFilterDropdown(
    label: String,
    options: List<EduDropdownOption<T>>,
    selectedValue: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    activeHighlight: Boolean = false,
    testTag: String? = null
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedOption = options.firstOrNull { it.value == selectedValue } ?: options.firstOrNull()
    val shape = RoundedCornerShape(EduRadii.sm + 2.dp)
    val borderColor = when {
        !enabled -> EduLine.copy(alpha = 0.6f)
        expanded || activeHighlight -> EduBlue
        else -> EduLine
    }
    val containerColor = when {
        !enabled -> EduFieldBg.copy(alpha = 0.6f)
        activeHighlight -> EduBlue.copy(alpha = 0.10f)
        else -> EduWhite
    }

    Box(modifier = modifier) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
                .minimumInteractiveComponentSize()
                .heightIn(min = 48.dp)
                .clip(shape)
                .clickable(enabled = enabled && options.isNotEmpty()) {
                    expanded = !expanded
                },
            shape = shape,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (activeHighlight) EduBlue else EduMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = EduMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val displayText = buildString {
                        append(selectedOption?.label ?: "غير محدد")
                        selectedOption?.count?.let { count ->
                            append(" ($count)")
                        }
                    }
                    Text(
                        text = displayText,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (enabled) EduInk else EduMuted,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = label,
                    tint = if (activeHighlight) EduBlue else EduMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { option ->
                val isSelected = option.value == selectedValue
                DropdownMenuItem(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .then(if (option.testTag != null) Modifier.testTag(option.testTag) else Modifier),
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                    color = if (isSelected) EduBlue else EduInk
                                )
                                option.count?.let { c ->
                                    Text(
                                        text = "($c)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EduMuted
                                    )
                                }
                            }
                            if (!option.subtitle.isNullOrBlank()) {
                                Text(
                                    text = option.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EduMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    trailingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "محدد",
                                tint = EduBlue,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else null,
                    onClick = {
                        expanded = false
                        onSelect(option.value)
                    }
                )
            }
        }
    }
}

fun TaskCategory.icon(): ImageVector = when (this) {
    TaskCategory.SOURCE_STRUCTURE -> Icons.AutoMirrored.Rounded.MenuBook
    TaskCategory.OBJECTIVES_CONCEPTS -> Icons.Rounded.Psychology
    TaskCategory.EXPLANATION_LEARNING -> Icons.Rounded.AutoAwesome
    TaskCategory.PRACTICE_ASSESSMENT -> Icons.Rounded.Quiz
    TaskCategory.REMEDIATION_QA -> Icons.Rounded.Verified
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EduGroupedTaskSelector(
    selectedTask: TaskType,
    onSelectTask: (TaskType) -> Unit,
    modifier: Modifier = Modifier,
    dropdownTestTag: String = "studio_task_category_dropdown",
    draftCountsByTask: Map<TaskType, Int> = emptyMap()
) {
    var selectedCategoryFilter by rememberSaveable { mutableStateOf<String>("ALL") }
    var collapsedCategoryIdsRaw by rememberSaveable { mutableStateOf("") }
    val collapsedCategoryIds = remember(collapsedCategoryIdsRaw) {
        collapsedCategoryIdsRaw.split(',').filter { it.isNotBlank() }.toSet()
    }
    fun toggleCategoryCollapsed(categoryId: String) {
        val next = collapsedCategoryIds.toMutableSet()
        if (!next.add(categoryId)) next.remove(categoryId)
        collapsedCategoryIdsRaw = next.joinToString(",")
    }
    val grouped = remember { TaskType.groupedByCategory() }
    val categoryOptions = remember(grouped) {
        buildList {
            add(
                EduDropdownOption(
                    value = "ALL",
                    label = "كل مجموعات المهام",
                    count = TaskType.entries.size,
                    subtitle = "عرض المراحل الخمس مرتبة حسب سير التأليف",
                    testTag = "task_category_filter_ALL"
                )
            )
            grouped.entries
                .sortedBy { it.key.sortOrder }
                .forEach { (category, tasks) ->
                    add(
                        EduDropdownOption(
                            value = category.id,
                            label = category.labelAr,
                            count = tasks.size,
                            subtitle = category.subtitleAr,
                            testTag = "task_category_filter_${category.id}"
                        )
                    )
                }
        }
    }

    val visibleCategories = remember(grouped, selectedCategoryFilter) {
        grouped.entries
            .sortedBy { it.key.sortOrder }
            .filter { selectedCategoryFilter == "ALL" || it.key.id == selectedCategoryFilter }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        EduOrderedFilterDropdown(
            label = "تصنيف المهام حسب المرحلة",
            options = categoryOptions,
            selectedValue = selectedCategoryFilter,
            onSelect = { selectedCategoryFilter = it },
            icon = Icons.Rounded.Category,
            activeHighlight = selectedCategoryFilter != "ALL",
            testTag = dropdownTestTag
        )

        if (selectedCategoryFilter == "ALL") {
            val coreTasks = remember {
                listOf(
                    TaskType.LESSON_TEXT,
                    TaskType.INTERACTIVE_LESSON,
                    TaskType.EXPLANATION,
                    TaskType.QUESTIONS,
                    TaskType.REMEDIATION
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("studio_quick_core_tasks"),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "اختصار للمهام الأساسية:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = EduMuted
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    coreTasks.forEach { coreTask ->
                        val active = coreTask == selectedTask
                        Surface(
                            modifier = Modifier
                                .testTag("quick_task_pill_${coreTask.id}")
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(EduRadii.pill))
                                .clickable { onSelectTask(coreTask) },
                            shape = RoundedCornerShape(EduRadii.pill),
                            color = if (active) EduBlue else EduFieldBg,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (active) EduBlue else EduLine
                            )
                        ) {
                            Text(
                                text = (draftCountsByTask[coreTask] ?: 0).let { count ->
                                    if (count > 0) "${coreTask.labelAr} ($count)" else coreTask.labelAr
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (active) Color.White else EduInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }

        visibleCategories.forEach { (category, tasks) ->
            val isCollapsed = selectedCategoryFilter == "ALL" && category.id in collapsedCategoryIds
            val groupDraftTotal = tasks.sumOf { draftCountsByTask[it] ?: 0 }
            EduPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("task_category_group_${category.id}"),
                containerColor = EduFieldBg.copy(alpha = 0.72f),
                borderColor = if (selectedTask.category == category) EduBlue.copy(alpha = 0.55f) else EduLine,
                contentPadding = PaddingValues(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = selectedCategoryFilter == "ALL") {
                            toggleCategoryCollapsed(category.id)
                        }
                        .testTag("task_category_toggle_${category.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = category.icon(),
                        contentDescription = null,
                        tint = if (selectedTask.category == category) EduBlue else EduMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = category.labelAr,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = EduInk
                        )
                        Text(
                            text = category.subtitleAr,
                            style = MaterialTheme.typography.labelSmall,
                            color = EduMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (groupDraftTotal > 0) {
                        EduStatusBadge(
                            label = "$groupDraftTotal مسودة",
                            tone = com.example.ui.theme.EduStatusTone.SUCCESS
                        )
                    }
                    EduStatusBadge(
                        label = "${tasks.size}",
                        tone = if (selectedTask.category == category) com.example.ui.theme.EduStatusTone.INFO else com.example.ui.theme.EduStatusTone.NEUTRAL
                    )
                    if (selectedCategoryFilter == "ALL") {
                        Icon(
                            imageVector = if (isCollapsed) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
                            contentDescription = if (isCollapsed) "توسيع ${category.labelAr}" else "طي ${category.labelAr}",
                            tint = EduMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                AnimatedVisibility(visible = !isCollapsed) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        tasks.forEach { task ->
                            val active = task == selectedTask
                            val draftCount = draftCountsByTask[task] ?: 0
                            Surface(
                                modifier = Modifier
                                    .testTag("task_pill_${task.id}")
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(EduRadii.pill))
                                    .clickable { onSelectTask(task) },
                                shape = RoundedCornerShape(EduRadii.pill),
                                color = if (active) EduBlue else EduWhite,
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (active) EduBlue else EduLine
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (active) {
                                        Icon(
                                            imageVector = Icons.Rounded.FactCheck,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                    Text(
                                        text = if (draftCount > 0) "${task.labelAr} ($draftCount)" else task.labelAr,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = if (active) Color.White else EduInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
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
