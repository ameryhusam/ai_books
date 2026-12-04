package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.example.ui.theme.EduBreakpoints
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioLessonReadinessStrip(
    selectedLesson: LessonRef?,
    activeTask: TaskType,
    lessonDrafts: List<DraftRecord>,
    lessonPackages: List<InteractivePackageRecord>,
    hasStoredLessonText: Boolean,
    onSelectTask: (TaskType) -> Unit,
    modifier: Modifier = Modifier
) {
    if (selectedLesson == null) return

    val readinessNodes = remember(lessonDrafts, lessonPackages, hasStoredLessonText) {
        val coreTasks = listOf(
            TaskType.LESSON_TEXT to "نص الدرس",
            TaskType.EXPLANATION to "الشرح",
            TaskType.SUMMARY to "الملخص",
            TaskType.OBJECTIVES to "الأهداف",
            TaskType.SOURCE_QUESTIONS to "أسئلة الكتاب",
            TaskType.QUESTIONS to "بنك الأسئلة",
            TaskType.INTERACTIVE_LESSON to "درس تفاعلي",
            TaskType.EDUCATIONAL_ACTIVITIES to "أنشطة"
        )
        coreTasks.map { (taskType, shortLabel) ->
            val matching = lessonDrafts.filter { it.task == taskType }
            val hasPublishedPackage = taskType == TaskType.EDUCATIONAL_ACTIVITIES &&
                lessonPackages.any { it.publishedForStudents || DraftStatus.fromId(it.status) == DraftStatus.PUBLISHED }
            val hasApprovedPackage = taskType == TaskType.EDUCATIONAL_ACTIVITIES &&
                lessonPackages.any { DraftStatus.fromId(it.status) == DraftStatus.APPROVED }
            val hasAnyPackage = taskType == TaskType.EDUCATIONAL_ACTIVITIES && lessonPackages.isNotEmpty()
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
            StudioReadinessNode(task = taskType, label = shortLabel, state = state)
        }
    }

    val readyCount = readinessNodes.count {
        it.state == StudioComponentState.APPROVED || it.state == StudioComponentState.PUBLISHED
    }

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
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "جاهزية عناصر الدرس",
                    style = MaterialTheme.typography.titleSmall,
                    color = EduInk,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "اضغط على أي عنصر للانتقال مباشرة إلى مهمة توليده أو مراجعته",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduMuted
                )
            }
            Surface(
                shape = RoundedCornerShape(EduRadii.pill),
                color = if (readyCount == readinessNodes.size) EduMint else EduFieldBg,
                border = BorderStroke(1.dp, if (readyCount == readinessNodes.size) EduGreen else EduLine)
            ) {
                Text(
                    text = "$readyCount/${readinessNodes.size} جاهز",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (readyCount == readinessNodes.size) EduGreenDark else EduInk,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            readinessNodes.forEach { node ->
                val isSelected = node.task == activeTask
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
                        .clickable { onSelectTask(node.task) }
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
        }
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
