package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.DraftRecord
import com.example.model.DraftStatus
import com.example.model.InteractivePackageRecord
import com.example.model.LessonRef
import com.example.model.TaskType
import com.example.ui.theme.EduFieldBg
import com.example.ui.theme.EduGreen
import com.example.ui.theme.EduGreenDark
import com.example.ui.theme.EduInk
import com.example.ui.theme.EduLine
import com.example.ui.theme.EduMint
import com.example.ui.theme.EduMuted
import com.example.ui.theme.EduOrange
import com.example.ui.theme.EduPurple
import com.example.ui.theme.EduRadii
import com.example.ui.theme.EduSpacing

private enum class StudioComponentState(val labelAr: String) {
    PUBLISHED("منشور"),
    APPROVED("معتمد"),
    DRAFT("مسودة"),
    MISSING("غير مولّد")
}

private data class StudioReadinessNode(
    val task: TaskType,
    val label: String,
    val state: StudioComponentState
)

private fun resolveNode(
    taskType: TaskType,
    shortLabel: String,
    lessonDrafts: List<DraftRecord>,
    lessonPackages: List<InteractivePackageRecord>,
    hasStoredLessonText: Boolean
): StudioReadinessNode {
    val matching = lessonDrafts.filter { it.task == taskType }
    val hasPublishedPackage = (taskType == TaskType.EDUCATIONAL_ACTIVITIES || taskType == TaskType.INTERACTIVE_LESSON) &&
        lessonPackages.any { it.publishedForStudents || DraftStatus.fromId(it.status) == DraftStatus.PUBLISHED }
    val hasApprovedPackage = (taskType == TaskType.EDUCATIONAL_ACTIVITIES || taskType == TaskType.INTERACTIVE_LESSON) &&
        lessonPackages.any { DraftStatus.fromId(it.status) == DraftStatus.APPROVED }
    val hasAnyPackage = (taskType == TaskType.EDUCATIONAL_ACTIVITIES || taskType == TaskType.INTERACTIVE_LESSON) &&
        lessonPackages.isNotEmpty()
    val state = when {
        matching.any { DraftStatus.fromId(it.status) == DraftStatus.PUBLISHED } || hasPublishedPackage ->
            StudioComponentState.PUBLISHED
        matching.any { DraftStatus.fromId(it.status) == DraftStatus.APPROVED } ||
            hasApprovedPackage ||
            (taskType == TaskType.LESSON_TEXT && hasStoredLessonText) ->
            StudioComponentState.APPROVED
        matching.isNotEmpty() || hasAnyPackage -> StudioComponentState.DRAFT
        else -> StudioComponentState.MISSING
    }
    return StudioReadinessNode(task = taskType, label = shortLabel, state = state)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioLessonReadinessStrip(
    selectedLesson: LessonRef?,
    activeTask: TaskType,
    lessonDrafts: List<DraftRecord>,
    lessonPackages: List<InteractivePackageRecord>,
    hasStoredLessonText: Boolean,
    passQuizQuestionsCount: Int = 0,
    eligibleUnlinkedPassQuizCount: Int = 0,
    weakConceptsCount: Int = 0,
    onLinkPassQuizQuestions: (() -> Unit)? = null,
    onOpenPassQuizInBank: (() -> Unit)? = null,
    onSelectTask: (TaskType) -> Unit,
    modifier: Modifier = Modifier
) {
    if (selectedLesson == null) return

    val coreNodes = remember(lessonDrafts, lessonPackages, hasStoredLessonText) {
        listOf(
            TaskType.LESSON_TEXT to "نص الدرس",
            TaskType.OBJECTIVES to "الأهداف",
            TaskType.CONCEPTS to "المفاهيم",
            TaskType.EXPLANATION to "الشرح",
            TaskType.SUMMARY to "الملخص",
            TaskType.SOURCE_QUESTIONS to "أسئلة الكتاب",
            TaskType.QUESTIONS to "بنك الأسئلة",
            TaskType.INTERACTIVE_LESSON to "درس تفاعلي",
            TaskType.EDUCATIONAL_ACTIVITIES to "أنشطة"
        ).map { (taskType, shortLabel) ->
            resolveNode(taskType, shortLabel, lessonDrafts, lessonPackages, hasStoredLessonText)
        }
    }

    val extendedNodes = remember(lessonDrafts, lessonPackages, hasStoredLessonText) {
        listOf(
            TaskType.VOCABULARY to "المفردات",
            TaskType.WORKED_EXAMPLES to "أمثلة محلولة",
            TaskType.LESSON_REVIEW to "مراجعة وأخطاء",
            TaskType.DIFFICULTY_ADAPTER to "تكييف الصعوبة",
            TaskType.ASSESSMENT to "التقييم"
        ).map { (taskType, shortLabel) ->
            resolveNode(taskType, shortLabel, lessonDrafts, lessonPackages, hasStoredLessonText)
        }
    }

    val allNodesCount = coreNodes.size + extendedNodes.size
    val coreReadyCount = coreNodes.count {
        it.state == StudioComponentState.APPROVED || it.state == StudioComponentState.PUBLISHED
    }
    val extendedReadyCount = extendedNodes.count {
        it.state == StudioComponentState.APPROVED || it.state == StudioComponentState.PUBLISHED
    }
    val totalReadyCount = coreReadyCount + extendedReadyCount
    val activeInExtended = extendedNodes.any { it.task == activeTask }
    var showExtendedStages by rememberSaveable(
        selectedLesson.bookKey,
        selectedLesson.unitKey,
        selectedLesson.lessonKey
    ) {
        mutableStateOf(activeInExtended)
    }
    val progressRatio = (totalReadyCount.toFloat() / allNodesCount.coerceAtLeast(1)).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = progressRatio,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "studio_readiness_progress"
    )

    EduPanel(
        modifier = modifier
            .fillMaxWidth()
            .testTag("studio_readiness_strip"),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(EduSpacing.sm)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "جاهزية عناصر الدرس",
                    style = MaterialTheme.typography.titleSmall,
                    color = EduInk,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "اضغط على أي عنصر للانتقال مباشرة إلى مهمة توليده أو مراجعته ($totalReadyCount/$allNodesCount إجمالاً)",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduMuted
                )
            }
            Surface(
                shape = RoundedCornerShape(EduRadii.pill),
                color = if (totalReadyCount == allNodesCount) EduMint else EduFieldBg,
                border = BorderStroke(1.dp, if (totalReadyCount == allNodesCount) EduGreen else EduLine)
            ) {
                Text(
                    text = "$coreReadyCount/${coreNodes.size} أساسي",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (totalReadyCount == allNodesCount) EduGreenDark else EduInk,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = EduSpacing.xs + 2.dp, vertical = EduSpacing.xxs)
                )
            }
        }

        LinearProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(EduRadii.pill)),
            color = if (totalReadyCount == allNodesCount) EduGreen else EduPurple,
            trackColor = EduFieldBg
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(EduSpacing.xxs + 2.dp),
            verticalArrangement = Arrangement.spacedBy(EduSpacing.xxs + 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            coreNodes.forEach { node ->
                StudioReadinessNodeChip(
                    node = node,
                    isSelected = node.task == activeTask,
                    onClick = { onSelectTask(node.task) }
                )
            }
            val expandedVisible = showExtendedStages || activeInExtended
            Surface(
                shape = RoundedCornerShape(EduRadii.sm),
                color = EduPurple.copy(alpha = 0.09f),
                border = BorderStroke(1.dp, EduPurple.copy(alpha = 0.45f)),
                modifier = Modifier
                    .clip(RoundedCornerShape(EduRadii.sm))
                    .minimumInteractiveComponentSize()
                    .clickable { showExtendedStages = !showExtendedStages }
                    .testTag("toggle_extra_readiness_stages_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (expandedVisible) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expandedVisible) "إخفاء باقي المراحل" else "عرض باقي المراحل",
                        tint = EduPurple,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (expandedVisible) {
                            "إخفاء المراحل (${extendedNodes.size})"
                        } else {
                            "باقي المراحل (+${extendedNodes.size}) • $extendedReadyCount/${extendedNodes.size}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = EduPurple,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        val isRemediationActive = activeTask == TaskType.REMEDIATION
        AnimatedVisibility(visible = showExtendedStages || activeInExtended || isRemediationActive) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(EduSpacing.xxs + 2.dp),
                verticalArrangement = Arrangement.spacedBy(EduSpacing.xxs + 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                extendedNodes.forEach { node ->
                    StudioReadinessNodeChip(
                        node = node,
                        isSelected = node.task == activeTask,
                        onClick = { onSelectTask(node.task) }
                    )
                }
                Surface(
                    shape = RoundedCornerShape(EduRadii.sm),
                    color = if (isRemediationActive) EduPurple.copy(alpha = 0.14f) else EduOrange.copy(alpha = 0.10f),
                    border = BorderStroke(
                        width = if (isRemediationActive) 1.5.dp else 1.dp,
                        color = if (isRemediationActive) EduPurple else EduOrange.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(EduRadii.sm))
                        .minimumInteractiveComponentSize()
                        .clickable { onSelectTask(TaskType.REMEDIATION) }
                        .testTag("studio_readiness_chip_remediation")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = "العلاج والتقوية: مخصّص حسب تقييم كل طالب",
                            tint = if (isRemediationActive) EduPurple else EduInk,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "العلاج والتقوية • حسب تقييم كل طالب",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isRemediationActive) EduPurple else EduInk,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        val showPassQuizFooter = activeTask in setOf(
            TaskType.QUESTIONS,
            TaskType.SOURCE_QUESTIONS,
            TaskType.ASSESSMENT,
            TaskType.REMEDIATION,
            TaskType.DIFFICULTY_ADAPTER
        ) || passQuizQuestionsCount > 0 || eligibleUnlinkedPassQuizCount > 0 || weakConceptsCount > 0

        if (showPassQuizFooter) {
            // Pass-quiz gate & adaptive status footer
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("studio_readiness_pass_quiz_row")
            ) {
                Surface(
                    shape = RoundedCornerShape(EduRadii.sm),
                    color = if (passQuizQuestionsCount > 0) EduMint.copy(alpha = 0.72f) else EduOrange.copy(alpha = 0.12f),
                    border = BorderStroke(
                        1.dp,
                        if (passQuizQuestionsCount > 0) EduGreen.copy(alpha = 0.6f) else EduOrange.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(EduRadii.sm))
                        .let { mod ->
                            if (onOpenPassQuizInBank != null) mod.minimumInteractiveComponentSize().clickable(onClick = onOpenPassQuizInBank)
                            else mod
                        }
                        .testTag("studio_pass_quiz_status_chip")
                ) {
                    Text(
                        text = if (passQuizQuestionsCount > 0) {
                            "بوابة اجتياز الدرس: $passQuizQuestionsCount سؤال مربوط ✓"
                        } else {
                            "بوابة الاجتياز: غير مربوطة بأسئلة بعد"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (passQuizQuestionsCount > 0) EduGreenDark else EduInk,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
                if (eligibleUnlinkedPassQuizCount > 0 && onLinkPassQuizQuestions != null) {
                    Surface(
                        shape = RoundedCornerShape(EduRadii.sm),
                        color = EduPurple.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, EduPurple.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(EduRadii.sm))
                            .minimumInteractiveComponentSize()
                            .clickable(onClick = onLinkPassQuizQuestions)
                            .testTag("studio_quick_link_pass_quiz_chip")
                    ) {
                        Text(
                            text = "ربط $eligibleUnlinkedPassQuizCount سؤال للاجتياز ←",
                            style = MaterialTheme.typography.labelSmall,
                            color = EduPurple,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                }
                if (weakConceptsCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(EduRadii.sm),
                        color = EduOrange.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, EduOrange.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(EduRadii.sm))
                            .minimumInteractiveComponentSize()
                            .clickable { onSelectTask(TaskType.REMEDIATION) }
                            .testTag("studio_weak_concepts_remediation_chip")
                    ) {
                        Text(
                            text = "تكيّف: $weakConceptsCount مفهوم يحتاج تقوية ←",
                            style = MaterialTheme.typography.labelSmall,
                            color = EduInk,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioReadinessNodeChip(
    node: StudioReadinessNode,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val (bg, contentColor, borderColor, icon) = when (node.state) {
        StudioComponentState.PUBLISHED -> Quadruple(
            EduMint,
            EduGreenDark,
            EduGreen,
            Icons.Rounded.Verified
        )
        StudioComponentState.APPROVED -> Quadruple(
            EduMint.copy(alpha = 0.65f),
            EduGreenDark,
            EduGreen.copy(alpha = 0.55f),
            Icons.Rounded.CheckCircle
        )
        StudioComponentState.DRAFT -> Quadruple(
            EduOrange.copy(alpha = 0.14f),
            EduInk,
            EduOrange.copy(alpha = 0.55f),
            Icons.Rounded.EditNote
        )
        StudioComponentState.MISSING -> Quadruple(
            EduFieldBg,
            EduMuted,
            EduLine,
            Icons.Rounded.RadioButtonUnchecked
        )
    }
    Surface(
        shape = RoundedCornerShape(EduRadii.sm),
        color = if (isSelected) EduPurple.copy(alpha = 0.14f) else bg,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) EduPurple else borderColor
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(EduRadii.sm))
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag("studio_readiness_chip_${node.task.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = "${node.label}: ${node.state.labelAr}",
                tint = if (isSelected) EduPurple else contentColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "${node.label} • ${node.state.labelAr}",
                style = MaterialTheme.typography.labelSmall,
                color = if (isSelected) EduPurple else contentColor,
                fontWeight = if (isSelected || node.state != StudioComponentState.MISSING) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
