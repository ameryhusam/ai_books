package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.BookContentProgressSummary
import com.example.model.BookContentReadinessStatus
import com.example.ui.theme.EduBg
import com.example.ui.theme.EduBlue
import com.example.ui.theme.EduFieldBg
import com.example.ui.theme.EduGreen
import com.example.ui.theme.EduGreenDark
import com.example.ui.theme.EduInk
import com.example.ui.theme.EduLilac
import com.example.ui.theme.EduLine
import com.example.ui.theme.EduMint
import com.example.ui.theme.EduMuted
import com.example.ui.theme.EduOrange
import com.example.ui.theme.EduPurple
import com.example.ui.theme.EduWhite

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookContentProgressCard(
    bookContentProgress: List<BookContentProgressSummary>,
    modifier: Modifier = Modifier,
    selectedBookKey: String? = null,
    onSelectBook: ((String) -> Unit)? = null
) {
    val overall = remember(bookContentProgress) {
        val totalLessons = bookContentProgress.sumOf { it.totalLessons }
        val overallPercent = if (bookContentProgress.isEmpty()) {
            0
        } else {
            val weighted = bookContentProgress.sumOf { it.readinessPercent * it.totalLessons.coerceAtLeast(1) }
            val weightSum = bookContentProgress.sumOf { it.totalLessons.coerceAtLeast(1) }.coerceAtLeast(1)
            (weighted / weightSum).coerceIn(0, 100)
        }
        val approvedExplanations = bookContentProgress.sumOf { it.lessonsWithApprovedExplanationCount }
        val interactiveLessons = bookContentProgress.sumOf { it.lessonsWithInteractiveLessonCount }
        val reviewedBookQuestions = bookContentProgress.sumOf { it.reviewedBookQuestionsCount }
        val reviewedAiQuestions = bookContentProgress.sumOf { it.reviewedAiQuestionsCount }
        val publishedActivities = bookContentProgress.sumOf { it.publishedPackagesCount }
        listOf(
            totalLessons,
            overallPercent,
            approvedExplanations,
            interactiveLessons,
            reviewedBookQuestions,
            reviewedAiQuestions,
            publishedActivities
        )
    }

    val totalLessons = overall[0]
    val overallPercent = overall[1]
    val approvedExplanations = overall[2]
    val interactiveLessons = overall[3]
    val reviewedBookQuestions = overall[4]
    val reviewedAiQuestions = overall[5]
    val publishedActivities = overall[6]

    EduPanel(
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_book_content_progress_card"),
        borderColor = EduPurple.copy(alpha = 0.28f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            RadialProgressIndicator(
                percentage = overallPercent,
                size = 82.dp,
                strokeWidth = 8.dp,
                progressColors = listOf(EduPurple, EduGreen),
                label = "جاهزية",
                modifier = Modifier.testTag("admin_book_content_overall_radial")
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = EduPurple,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "تقدم إنجاز وتوليد محتويات الكتاب",
                        style = MaterialTheme.typography.titleSmall,
                        color = EduInk,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "${bookContentProgress.size} كتاب • $totalLessons درس مفهرس • الجاهزية العامة $overallPercent%",
                    style = MaterialTheme.typography.bodyMedium,
                    color = EduInk
                )
                Text(
                    text = "يتتبع توليد الشروح، الدروس التفاعلية، أسئلة الكتاب المعتمدة، وأسئلة الذكاء الاصطناعي للامتحانات.",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduMuted
                )
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AuthoringMetricChip(
                icon = Icons.AutoMirrored.Rounded.MenuBook,
                label = "شروح معتمدة: $approvedExplanations/$totalLessons",
                tint = EduGreenDark,
                container = EduMint
            )
            AuthoringMetricChip(
                icon = Icons.Rounded.Code,
                label = "دروس تفاعلية: $interactiveLessons/$totalLessons",
                tint = EduPurple,
                container = EduLilac
            )
            AuthoringMetricChip(
                icon = Icons.Rounded.CheckCircle,
                label = "أسئلة الكتاب المعتمدة: $reviewedBookQuestions",
                tint = EduBlue,
                container = EduBlue.copy(alpha = 0.10f)
            )
            AuthoringMetricChip(
                icon = Icons.Rounded.Quiz,
                label = "أسئلة AI للامتحانات: $reviewedAiQuestions",
                tint = EduOrange,
                container = EduOrange.copy(alpha = 0.12f)
            )
            if (publishedActivities > 0) {
                AuthoringMetricChip(
                    icon = Icons.Rounded.Description,
                    label = "أنشطة منشورة: $publishedActivities",
                    tint = EduGreenDark,
                    container = EduMint
                )
            }
        }

        if (bookContentProgress.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(top = 4.dp, bottom = 2.dp)
            ) {
                items(
                    items = bookContentProgress,
                    key = { "admin_content_${it.book.bookKey}" }
                ) { item ->
                    BookAuthoringCard(
                        summary = item,
                        isSelected = selectedBookKey == item.book.bookKey,
                        onClick = onSelectBook?.let { cb -> { cb(item.book.bookKey) } }
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthoringMetricChip(
    icon: ImageVector,
    label: String,
    tint: Color,
    container: Color
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = container
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun BookAuthoringCard(
    summary: BookContentProgressSummary,
    isSelected: Boolean,
    onClick: (() -> Unit)?
) {
    val shape = RoundedCornerShape(14.dp)
    val statusColor = when (summary.status) {
        BookContentReadinessStatus.READY -> EduGreenDark
        BookContentReadinessStatus.IN_PROGRESS -> EduPurple
        BookContentReadinessStatus.NOT_STARTED -> EduMuted
    }
    val statusBg = when (summary.status) {
        BookContentReadinessStatus.READY -> EduMint
        BookContentReadinessStatus.IN_PROGRESS -> EduLilac
        BookContentReadinessStatus.NOT_STARTED -> EduFieldBg
    }

    val baseModifier = Modifier
        .width(214.dp)
        .testTag("admin_book_authoring_card_${summary.book.bookKey}")
        .clip(shape)
        .let { mod ->
            if (onClick != null) {
                mod.minimumInteractiveComponentSize().clickable(onClick = onClick)
            } else {
                mod
            }
        }

    Surface(
        modifier = baseModifier,
        shape = shape,
        color = if (isSelected) EduMint.copy(alpha = 0.45f) else EduWhite,
        border = BorderStroke(1.2.dp, if (isSelected) EduGreen else EduLine)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = summary.book.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = EduInk,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Surface(shape = RoundedCornerShape(8.dp), color = statusBg) {
                    Text(
                        text = "${summary.readinessPercent}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { (summary.readinessPercent / 100f).coerceIn(0f, 1f) },
                color = statusColor,
                trackColor = EduBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp))
            )

            Text(
                text = "${summary.status.labelAr} • ${summary.totalLessons} درس",
                style = MaterialTheme.typography.labelSmall,
                color = statusColor,
                fontWeight = FontWeight.SemiBold
            )

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "نصوص الدروس: ${summary.lessonsWithTextCount}/${summary.totalLessons} • شروح: ${summary.lessonsWithApprovedExplanationCount}/${summary.totalLessons}",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "تفاعلي: ${summary.lessonsWithInteractiveLessonCount}/${summary.totalLessons} • أنشطة: ${summary.publishedPackagesCount}",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "أسئلة الكتاب: ${summary.reviewedBookQuestionsCount}/${summary.bookQuestionsCount} • أسئلة AI: ${summary.reviewedAiQuestionsCount}/${summary.aiQuestionsCount}",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
