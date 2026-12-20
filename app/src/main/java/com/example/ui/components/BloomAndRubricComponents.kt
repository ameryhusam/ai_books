package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Grading
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.LearningObjectiveEntity
import com.example.data.repository.QuestionGradingEngine
import com.example.domain.curriculum.CurriculumDisplayFormatter
import com.example.model.BloomLevel
import com.example.model.QuestionItem
import com.example.model.QuestionType
import com.example.model.RubricCriterion
import com.example.ui.theme.EduBg
import com.example.ui.theme.EduBlue
import com.example.ui.theme.EduGreen
import com.example.ui.theme.EduGreenDark
import com.example.ui.theme.EduInk
import com.example.ui.theme.EduLilac
import com.example.ui.theme.EduLine
import com.example.ui.theme.EduMint
import com.example.ui.theme.EduMuted
import com.example.ui.theme.EduOrange
import com.example.ui.theme.EduPurple
import com.example.ui.theme.EduRed
import com.example.ui.theme.EduWhite
import kotlin.math.abs
import kotlin.math.roundToInt

/** Visual tonal palette for Revised Bloom's Taxonomy levels using project theme tokens. */
data class BloomTone(
    val container: Color,
    val content: Color,
    val bar: Color
)

fun bloomToneFor(rawLevel: String?): BloomTone = when (BloomLevel.fromIdOrNull(rawLevel)) {
    BloomLevel.REMEMBER -> BloomTone(EduBg, EduMuted, EduMuted.copy(alpha = 0.65f))
    BloomLevel.UNDERSTAND -> BloomTone(EduBlue.copy(alpha = 0.14f), EduBlue, EduBlue)
    BloomLevel.APPLY -> BloomTone(EduMint, EduGreenDark, EduGreen)
    BloomLevel.ANALYZE -> BloomTone(EduLilac, EduPurple, EduPurple)
    BloomLevel.EVALUATE -> BloomTone(EduOrange.copy(alpha = 0.15f), EduOrange, EduOrange)
    BloomLevel.CREATE -> BloomTone(EduPurple.copy(alpha = 0.16f), EduPurple, EduPurple.copy(alpha = 0.85f))
    null -> BloomTone(EduBg, EduMuted, EduLine)
}

data class BloomDistributionSummary(
    val totalQuestions: Int,
    val classifiedCount: Int,
    val unclassifiedCount: Int,
    val countsByLevel: Map<BloomLevel, Int>,
    val rememberSharePercent: Int,
    val alignmentHint: String?
)

object BloomAlignmentAnalyzer {
    fun analyze(
        questions: List<QuestionItem>,
        objectives: List<LearningObjectiveEntity> = emptyList()
    ): BloomDistributionSummary {
        val counts = linkedMapOf<BloomLevel, Int>()
        BloomLevel.entries.forEach { counts[it] = 0 }
        var unclassified = 0
        questions.forEach { question ->
            val level = BloomLevel.fromIdOrNull(question.cognitiveLevel)
            if (level == null) unclassified++
            else counts[level] = (counts[level] ?: 0) + 1
        }
        val classified = questions.size - unclassified
        val rememberCount = counts[BloomLevel.REMEMBER] ?: 0
        val rememberShare = if (classified > 0) {
            ((rememberCount.toDouble() / classified.toDouble()) * 100.0).roundToInt()
        } else 0

        val objectiveHigherLevels = objectives
            .mapNotNull { BloomLevel.fromIdOrNull(it.cognitiveLevel) }
            .filter { it.isHigherOrder }
            .toSet()
        val missingHigherLevels = objectiveHigherLevels.filter { (counts[it] ?: 0) == 0 }

        val hint = when {
            classified >= 4 && rememberShare >= 70 ->
                "ملاحظة تربوية: $rememberShare% من الأسئلة المصنّفة تقيس التذكّر فقط؛ فكّر في إضافة أسئلة فهم أو تطبيق بما يناسب أهداف الدرس (دون إجبار تغطية المستويات الستة)."
            classified >= 2 && missingHigherLevels.isNotEmpty() -> {
                val labels = missingHigherLevels.joinToString("، ") { it.labelAr }
                "ملاحظة اتساق: تتضمن أهداف الدرس مستويات عليا ($labels) لم تُغطَّ بأسئلة مصنّفة لها بعد."
            }
            else -> null
        }

        return BloomDistributionSummary(
            totalQuestions = questions.size,
            classifiedCount = classified,
            unclassifiedCount = unclassified,
            countsByLevel = counts,
            rememberSharePercent = rememberShare,
            alignmentHint = hint
        )
    }
}

@Composable
fun BloomLevelBadge(
    rawLevel: String?,
    modifier: Modifier = Modifier
) {
    val label = CurriculumDisplayFormatter.cognitiveLevelLabel(rawLevel)
    val tone = bloomToneFor(rawLevel)
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = tone.container,
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tone.content,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BloomDistributionCard(
    questions: List<QuestionItem>,
    objectives: List<LearningObjectiveEntity>,
    selectedBloomId: String,
    onSelectBloom: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val summary = remember(questions, objectives) {
        BloomAlignmentAnalyzer.analyze(questions, objectives)
    }
    if (summary.totalQuestions == 0) return

    EduPanel(
        modifier = modifier
            .fillMaxWidth()
            .testTag("bloom_distribution_card"),
        contentPadding = PaddingValues(12.dp),
        borderColor = if (summary.alignmentHint != null) EduOrange.copy(alpha = 0.6f) else EduLine
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Psychology,
                        contentDescription = null,
                        tint = EduPurple,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "توزيع الأسئلة حسب تصنيف بلوم",
                        style = MaterialTheme.typography.titleSmall,
                        color = EduInk
                    )
                }
                Text(
                    text = "${summary.classifiedCount}/${summary.totalQuestions} مصنّف",
                    style = MaterialTheme.typography.labelSmall,
                    color = EduMuted
                )
            }

            if (summary.classifiedCount > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(EduBg),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    BloomLevel.entries.forEach { level ->
                        val count = summary.countsByLevel[level] ?: 0
                        if (count > 0) {
                            Box(
                                modifier = Modifier
                                    .weight(count.toFloat())
                                    .height(10.dp)
                                    .background(bloomToneFor(level.id).bar)
                            )
                        }
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                BloomLevel.entries.forEach { level ->
                    val count = summary.countsByLevel[level] ?: 0
                    val isSelected = selectedBloomId == level.id
                    val tone = bloomToneFor(level.id)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) tone.content else tone.container,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) tone.content else tone.bar.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                onSelectBloom(if (isSelected) "" else level.id)
                            }
                            .testTag("bloom_filter_chip_${level.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = level.labelAr,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) EduWhite else tone.content
                            )
                            Text(
                                text = count.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) EduWhite else EduInk
                            )
                        }
                    }
                }
                if (selectedBloomId.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = EduBg,
                        border = BorderStroke(1.dp, EduLine),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectBloom("") }
                            .testTag("bloom_filter_clear")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "مسح تصفية بلوم",
                                tint = EduMuted,
                                modifier = Modifier.size(14.dp)
                            )
                            Text("مسح", style = MaterialTheme.typography.labelSmall, color = EduMuted)
                        }
                    }
                }
            }

            if (summary.unclassifiedCount > 0) {
                Text(
                    text = "يوجد ${summary.unclassifiedCount} سؤال بدون مستوى بلوم بعد؛ يمكنك تصنيفه من نافذة تعديل السؤال.",
                    style = MaterialTheme.typography.labelSmall,
                    color = EduMuted
                )
            }

            AnimatedVisibility(
                visible = summary.alignmentHint != null,
                enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = EduOrange.copy(alpha = 0.12f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bloom_alignment_hint")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = EduOrange,
                            modifier = Modifier.size(16.dp).padding(top = 1.dp)
                        )
                        Text(
                            text = summary.alignmentHint.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = EduInk
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RubricCriteriaReadOnlyRow(
    criteria: List<RubricCriterion>,
    modifier: Modifier = Modifier
) {
    if (criteria.isEmpty()) return
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = EduBg,
        border = BorderStroke(1.dp, EduLine),
        modifier = modifier
            .fillMaxWidth()
            .testTag("rubric_criteria_readonly")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Grading,
                    contentDescription = null,
                    tint = EduPurple,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "سلم التقدير المعتمد (${criteria.size} معايير)",
                    style = MaterialTheme.typography.labelMedium,
                    color = EduPurple,
                    fontWeight = FontWeight.Bold
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                criteria.forEach { criterion ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = EduWhite,
                        border = BorderStroke(1.dp, EduLine)
                    ) {
                        Text(
                            text = "${criterion.title} (${formatPoints(criterion.maxPoints)})",
                            style = MaterialTheme.typography.labelSmall,
                            color = EduInk,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RubricCriteriaEditorSection(
    questionType: QuestionType,
    criteria: List<RubricCriterion>,
    onCriteriaChange: (List<RubricCriterion>) -> Unit,
    modifier: Modifier = Modifier
) {
    val supportsRubric = questionType in setOf(
        QuestionType.FIND_ERROR,
        QuestionType.CORRECT_ERROR,
        QuestionType.SHORT_ANSWER
    )
    if (!supportsRubric) return

    val activeTotal = criteria.sumOf { if (it.maxPoints.isFinite() && it.maxPoints > 0) it.maxPoints else 0.0 }
    val totalBalanced = criteria.isEmpty() || abs(activeTotal - 1.0) <= 0.01

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = EduLilac.copy(alpha = 0.28f),
        border = BorderStroke(1.dp, if (totalBalanced) EduLine else EduOrange),
        modifier = modifier
            .fillMaxWidth()
            .testTag("rubric_editor_section")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "سلم التقدير (Rubric)",
                    style = MaterialTheme.typography.labelLarge,
                    color = EduPurple,
                    fontWeight = FontWeight.Bold
                )
                TextButton(
                    onClick = { onCriteriaChange(QuestionGradingEngine.defaultRubricFor(questionType)) },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.RestartAlt,
                        contentDescription = null,
                        tint = EduPurple,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = " الافتراضي",
                        style = MaterialTheme.typography.labelSmall,
                        color = EduPurple
                    )
                }
            }

            if (criteria.isEmpty()) {
                Text(
                    text = "سيُستخدم السلم الافتراضي عند التصحيح. يمكنك تخصيص معاييرك بالضغط على «إضافة معيار» أو «الافتراضي».",
                    style = MaterialTheme.typography.labelSmall,
                    color = EduMuted
                )
            } else {
                criteria.forEachIndexed { idx, criterion ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = criterion.title,
                            onValueChange = { newTitle ->
                                onCriteriaChange(
                                    criteria.mapIndexed { i, item ->
                                        if (i == idx) item.copy(title = newTitle) else item
                                    }
                                )
                            },
                            label = { Text("المعيار ${idx + 1}") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = formatPoints(criterion.maxPoints),
                            onValueChange = { raw ->
                                val parsed = raw.toDoubleOrNull()?.coerceIn(0.0, 10.0)
                                if (parsed != null) {
                                    onCriteriaChange(
                                        criteria.mapIndexed { i, item ->
                                            if (i == idx) item.copy(maxPoints = parsed) else item
                                        }
                                    )
                                }
                            },
                            label = { Text("الوزن") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(0.45f)
                        )
                        IconButton(
                            onClick = {
                                onCriteriaChange(criteria.filterIndexed { i, _ -> i != idx })
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "حذف المعيار",
                                tint = EduRed
                            )
                        }
                    }
                }
                Text(
                    text = "مجموع الأوزان: ${formatPoints(activeTotal)} (يُعاد توزيعه تلقائياً ليطابق درجة السؤال عند الحاجة).",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (totalBalanced) EduGreenDark else EduOrange
                )
            }

            OutlinedButton(
                onClick = {
                    val nextNum = criteria.size + 1
                    onCriteriaChange(
                        criteria + RubricCriterion(
                            id = "criterion_$nextNum",
                            title = "معيار $nextNum",
                            maxPoints = 0.25
                        )
                    )
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Text(" إضافة معيار تقدير", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

private fun formatPoints(value: Double): String {
    val rounded = (value * 100.0).roundToInt() / 100.0
    return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioApprovedObjectivesBloomCard(
    objectives: List<LearningObjectiveEntity>,
    onManageObjectives: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (objectives.isEmpty()) return
    val levelCounts = remember(objectives) {
        val map = linkedMapOf<BloomLevel, Int>()
        objectives.forEach { obj ->
            val level = BloomLevel.fromIdOrNull(obj.cognitiveLevel) ?: return@forEach
            map[level] = (map[level] ?: 0) + 1
        }
        map
    }
    val totalCategorized = remember(levelCounts) { levelCounts.values.sum().coerceAtLeast(1) }
    val cardGradient = Brush.verticalGradient(
        colors = listOf(EduLilac.copy(alpha = 0.38f), EduWhite)
    )
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = EduWhite,
        tonalElevation = 1.dp,
        shadowElevation = 1.dp,
        border = BorderStroke(1.dp, EduPurple.copy(alpha = 0.18f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("studio_approved_objectives_bloom_card")
    ) {
        Column(
            modifier = Modifier
                .background(cardGradient)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = EduPurple.copy(alpha = 0.12f),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Psychology,
                                contentDescription = null,
                                tint = EduPurple,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "الأهداف المعتمدة ومستويات بلوم",
                            style = MaterialTheme.typography.titleSmall,
                            color = EduInk,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${objectives.size} أهداف مرتبطة بهذا الدرس",
                            style = MaterialTheme.typography.labelSmall,
                            color = EduMuted
                        )
                    }
                }
                TextButton(
                    onClick = onManageObjectives,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("studio_open_objectives_button")
                ) {
                    Text(
                        text = "الأهداف",
                        style = MaterialTheme.typography.labelMedium,
                        color = EduPurple,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (levelCounts.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(EduLine.copy(alpha = 0.45f)),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    levelCounts.forEach { (level, count) ->
                        val tone = bloomToneFor(level.id)
                        Box(
                            modifier = Modifier
                                .weight(count.toFloat() / totalCategorized.toFloat())
                                .height(8.dp)
                                .background(tone.bar)
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    levelCounts.forEach { (level, count) ->
                        val tone = bloomToneFor(level.id)
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = tone.container,
                            border = BorderStroke(1.dp, tone.bar.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(tone.bar)
                                )
                                Text(
                                    text = "${level.labelAr}: $count",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tone.content,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                objectives.take(3).forEach { objective ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = EduWhite.copy(alpha = 0.86f),
                        border = BorderStroke(1.dp, EduLine.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BloomLevelBadge(rawLevel = objective.cognitiveLevel)
                            Text(
                                text = objective.title,
                                style = MaterialTheme.typography.bodySmall,
                                color = EduInk,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
            if (objectives.size > 3) {
                Text(
                    text = "و ${objectives.size - 3} أهداف معتمدة أخرى.",
                    style = MaterialTheme.typography.labelSmall,
                    color = EduMuted
                )
            }
        }
    }
}
