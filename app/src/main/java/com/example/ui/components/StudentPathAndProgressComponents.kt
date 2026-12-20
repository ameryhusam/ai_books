package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.repository.EduMiniRepository
import com.example.domain.curriculum.CurriculumDisplayFormatter
import com.example.model.AchievementBadge
import com.example.model.BadgeCategory
import com.example.model.DashboardSummary
import com.example.model.LearnerProfile
import com.example.model.LearningLessonNode
import com.example.model.LearningNodeStatus
import com.example.model.LearningUnitPath
import com.example.model.LessonRef
import com.example.model.UnitCompletionStatus
import com.example.ui.theme.EduBg
import com.example.ui.theme.EduBlue
import com.example.ui.theme.EduFieldBg
import com.example.ui.theme.EduGreen
import com.example.ui.theme.EduGreenDark
import com.example.ui.theme.EduHeroKicker
import com.example.ui.theme.EduHeroSub
import com.example.ui.theme.EduInk
import com.example.ui.theme.EduLilac
import com.example.ui.theme.EduLine
import com.example.ui.theme.EduMint
import com.example.ui.theme.EduMuted
import com.example.ui.theme.EduOrange
import com.example.ui.theme.EduPurple
import com.example.ui.theme.EduSlateDark
import com.example.ui.theme.EduTealGlow
import com.example.ui.theme.EduWhite
import com.example.ui.theme.EduYellow

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardHeroCard(
    summary: DashboardSummary,
    isLearner: Boolean,
    compact: Boolean = false,
    gradeLabel: String? = null,
    showSearchButton: Boolean = true,
    onOpenGlobalSearch: () -> Unit
) {
    val animatedCompletion by animateFloatAsState(
        targetValue = (summary.overallCompletionPercent / 100f).coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "completion_ring"
    )
    val animatedLevelProgress by animateFloatAsState(
        targetValue = (summary.pointsIntoLevel.toFloat() / summary.pointsPerLevel.coerceAtLeast(1)).coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "level_bar"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_hero_card"),
        shape = RoundedCornerShape(24.dp),
        color = EduGreen
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_dashboard_banner),
                contentDescription = stringResource(R.string.cd_dashboard_banner),
                contentScale = ContentScale.Crop,
                alpha = 0.24f,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                EduSlateDark.copy(alpha = 0.94f),
                                EduGreenDark.copy(alpha = 0.90f),
                                EduPurple.copy(alpha = 0.80f)
                            )
                        )
                    )
            )
            EduTechnicalHeroBackdrop(
                modifier = Modifier.matchParentSize(),
                gridColor = EduWhite.copy(alpha = 0.055f),
                arcColor = EduTealGlow.copy(alpha = 0.16f)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(if (compact) PaddingValues(horizontal = 12.dp, vertical = 9.dp) else PaddingValues(18.dp)),
                verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CompletionRing(
                        progress = animatedCompletion,
                        percentText = "${summary.overallCompletionPercent}%",
                        size = if (compact) 54.dp else 86.dp
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            FlowRow(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = EduWhite.copy(alpha = 0.18f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(
                                            horizontal = if (compact) 7.dp else 9.dp,
                                            vertical = if (compact) 2.dp else 3.dp
                                        ),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Star,
                                            contentDescription = null,
                                            tint = EduYellow,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = if (compact) "المستوى ${summary.level}" else "المستوى ${summary.level} • ${summary.levelTitle}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EduWhite,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = EduWhite.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, EduWhite.copy(alpha = 0.2f))
                                ) {
                                    Text(
                                        text = when {
                                            isLearner && !gradeLabel.isNullOrBlank() -> "مسار الطالب • $gradeLabel"
                                            isLearner -> "مسار الطالب"
                                            else -> "إشراف المعلم"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EduHeroKicker,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(
                                            horizontal = if (compact) 7.dp else 8.dp,
                                            vertical = if (compact) 2.dp else 3.dp
                                        )
                                    )
                                }
                                if (compact && summary.currentStreakDays > 0) {
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = EduOrange.copy(alpha = 0.26f),
                                        border = BorderStroke(1.dp, EduYellow.copy(alpha = 0.35f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.LocalFireDepartment,
                                                contentDescription = null,
                                                tint = EduYellow,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = "${summary.currentStreakDays} يوم",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = EduWhite
                                            )
                                        }
                                    }
                                }
                            }
                            if (compact && summary.hasWorkspace && showSearchButton) {
                                IconButton(
                                    onClick = onOpenGlobalSearch,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("dashboard_global_search_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = "البحث الشامل في الدروس والمسودات والأسئلة",
                                        tint = EduWhite
                                    )
                                }
                            }
                        }
                        Text(
                            text = if (compact && summary.hasWorkspace) {
                                "${summary.workspaceTitle} • ${summary.totalPoints} نقطة XP"
                            } else if (summary.hasWorkspace) {
                                summary.workspaceTitle
                            } else {
                                stringResource(R.string.dashboard_hero_title)
                            },
                            style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                            color = EduWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!compact || !summary.hasWorkspace) {
                            Text(
                                text = if (isLearner) "${summary.totalPoints} نقطة XP • واصل رحلتك التعليمية" else "${summary.totalPoints} نقطة XP • جاهزية المحتوى ${summary.preparationPercent}%",
                                style = MaterialTheme.typography.bodySmall,
                                color = EduHeroSub
                            )
                        }
                    }
                }

                if (compact) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Canvas(
                            modifier = Modifier
                                .weight(1f)
                                .height(5.dp)
                        ) {
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.22f),
                                cornerRadius = CornerRadius(12f, 12f),
                                size = size
                            )
                            drawRoundRect(
                                brush = Brush.horizontalGradient(listOf(EduYellow, EduHeroKicker)),
                                cornerRadius = CornerRadius(12f, 12f),
                                size = Size(width = size.width * animatedLevelProgress, height = size.height)
                            )
                        }
                        Text(
                            text = "${summary.pointsIntoLevel}/${summary.pointsPerLevel} XP للمستوى ${summary.level + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            color = EduYellow,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "التقدم نحو المستوى ${summary.level + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = EduHeroKicker
                            )
                            Text(
                                text = "${summary.pointsIntoLevel} / ${summary.pointsPerLevel} XP",
                                style = MaterialTheme.typography.labelSmall,
                                color = EduYellow
                            )
                        }
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(9.dp)
                        ) {
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.22f),
                                cornerRadius = CornerRadius(12f, 12f),
                                size = size
                            )
                            drawRoundRect(
                                brush = Brush.horizontalGradient(listOf(EduYellow, EduHeroKicker)),
                                cornerRadius = CornerRadius(12f, 12f),
                                size = Size(width = size.width * animatedLevelProgress, height = size.height)
                            )
                        }
                    }
                }

                if (summary.hasWorkspace && !compact && showSearchButton) {
                    OutlinedButton(
                        onClick = onOpenGlobalSearch,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, EduWhite.copy(alpha = 0.5f)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("dashboard_global_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = EduWhite,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "البحث الشامل في الدروس والمسودات والأسئلة",
                            style = MaterialTheme.typography.labelLarge,
                            color = EduWhite
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CompletionRing(
    progress: Float,
    percentText: String,
    size: Dp = 86.dp
) {
    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = if (size < 76.dp) 7.dp.toPx() else 9.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(this.size.width - strokeWidth, this.size.height - strokeWidth)
            drawArc(
                color = Color.White.copy(alpha = 0.22f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.sweepGradient(listOf(EduYellow, EduHeroKicker, EduYellow)),
                startAngle = -90f,
                sweepAngle = 360f * progress,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = percentText,
                style = if (size < 76.dp) {
                    MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                } else {
                    MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold)
                },
                color = EduWhite
            )
            Text(
                text = "إنجاز",
                style = MaterialTheme.typography.labelSmall,
                color = EduHeroKicker
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NextRecommendedStepCard(
    lesson: LessonRef,
    coverPath: String?,
    workspaceRootPath: String?,
    showStudioAction: Boolean,
    compact: Boolean = false,
    adaptiveCue: String? = null,
    onOpenStudentStudy: () -> Unit,
    onPreviewPdf: (() -> Unit)?,
    onOpenInStudio: () -> Unit
) {
    EduPanel(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_next_step_card"),
        contentPadding = if (compact) PaddingValues(10.dp) else PaddingValues(16.dp),
        containerColor = EduMint.copy(alpha = 0.55f),
        borderColor = EduGreen.copy(alpha = 0.5f),
        accentColor = EduGreen
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BookCoverImage(
                coverPath = coverPath,
                bookTitle = lesson.bookTitle,
                workspaceRootPath = workspaceRootPath,
                subjectKey = lesson.subjectKey,
                cornerRadius = 10.dp,
                targetWidthPx = 220,
                modifier = Modifier.size(width = if (compact) 36.dp else 44.dp, height = if (compact) 46.dp else 56.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                if (compact) {
                    Text(
                        text = "خطوتك التالية: ${lesson.title}",
                        style = MaterialTheme.typography.titleSmall,
                        color = EduInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "خطوتك التالية في مسار التعلّم",
                            style = MaterialTheme.typography.labelMedium,
                            color = EduGreenDark
                        )
                        if (!adaptiveCue.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = EduWhite,
                                border = BorderStroke(1.dp, EduGreen.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = adaptiveCue,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EduGreenDark,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = lesson.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = EduInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = buildString {
                        append("${lesson.bookTitle} • ${lesson.unitTitle}")
                        lesson.pageRange?.let { append(" • ص $it") }
                        if (compact && !adaptiveCue.isNullOrBlank()) append(" • $adaptiveCue")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = EduMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (compact && onPreviewPdf == null && !showStudioAction) {
                Button(
                    onClick = onOpenStudentStudy,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EduYellow,
                        contentColor = EduInk
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("dashboard_student_study_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.School,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "ابدأ",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
        if (!(compact && onPreviewPdf == null && !showStudioAction)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = onOpenStudentStudy,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EduYellow,
                        contentColor = EduInk
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("dashboard_student_study_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.School,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "ابدأ التعلّم والمذاكرة",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                if (onPreviewPdf != null) {
                    OutlinedButton(
                        onClick = onPreviewPdf,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, EduGreen),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("dashboard_next_pdf_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Image,
                            contentDescription = null,
                            tint = EduGreenDark,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "صفحات الدرس",
                            style = MaterialTheme.typography.labelLarge,
                            color = EduGreenDark
                        )
                    }
                }
                if (showStudioAction) {
                    OutlinedButton(
                        onClick = onOpenInStudio,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, EduLine),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("dashboard_continue_studio_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = EduMuted,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "توليد في الاستوديو",
                            style = MaterialTheme.typography.labelMedium,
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
fun BookmarkedLessonsStrip(
    lessons: List<LessonRef>,
    onOpenStudentStudy: (LessonRef) -> Unit,
    onPreviewLessonPdf: (LessonRef) -> Unit,
    showSourcePageAction: Boolean
) {
    EduPanel(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Bookmark,
                contentDescription = null,
                tint = EduOrange,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "الدروس المعلّمة للمتابعة السريعة (${lessons.size})",
                style = MaterialTheme.typography.titleSmall,
                color = EduInk
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            lessons.take(6).forEach { l ->
                EduPill(
                    text = l.title,
                    active = false,
                    onClick = { onOpenStudentStudy(l) },
                    testTag = "bookmark_pill_${l.lessonKey}"
                )
                if (showSourcePageAction && l.pdfPageStart != null && l.pdfPageEnd != null) {
                    EduPill(
                        text = "صور المصدر",
                        active = true,
                        onClick = { onPreviewLessonPdf(l) }
                    )
                }
            }
        }
    }
}

@Composable
fun StudyStreakCard(
    currentStreakDays: Int,
    longestStreakDays: Int
) {
    val goalDays = 5
    val goalReached = maxOf(currentStreakDays, longestStreakDays) >= goalDays
    val filledDays = currentStreakDays.coerceIn(0, goalDays)

    EduPanel(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_study_streak_card"),
        containerColor = if (goalReached) EduMint.copy(alpha = 0.45f) else EduWhite,
        borderColor = if (goalReached) EduGreen else EduOrange.copy(alpha = 0.45f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = if (currentStreakDays > 0) EduOrange.copy(alpha = 0.16f) else EduBg,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        tint = if (currentStreakDays > 0) EduOrange else EduMuted,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "سلسلة الدراسة المتواصلة",
                    style = MaterialTheme.typography.titleSmall,
                    color = EduInk
                )
                Text(
                    text = if (goalReached) {
                        "أنجزت هدف الـ 5 أيام! (+75 XP مفتوحة)"
                    } else {
                        "تبقّى ${goalDays - filledDays} أيام لفتح شارة مثابرة 5 أيام"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = EduMuted
                )
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = EduOrange.copy(alpha = 0.14f)
            ) {
                Text(
                    text = "$currentStreakDays / $goalDays أيام",
                    style = MaterialTheme.typography.labelMedium,
                    color = EduInk,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (day in 1..goalDays) {
                val active = day <= filledDays
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) EduOrange.copy(alpha = 0.18f) else EduBg,
                    border = BorderStroke(1.dp, if (active) EduOrange else EduLine)
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (active) Icons.Rounded.Check else Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            tint = if (active) EduOrange else EduMuted,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "يوم $day",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) EduInk else EduMuted
                        )
                    }
                }
            }
        }

        Text(
            text = "السلسلة الحالية: $currentStreakDays يوم • أطول سلسلة: $longestStreakDays يوم",
            style = MaterialTheme.typography.labelSmall,
            color = EduMuted
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BadgesAndMilestonesSection(
    badges: List<AchievementBadge>,
    unlockedCount: Int,
    selectedCategory: BadgeCategory?,
    onSelectCategory: (BadgeCategory?) -> Unit,
    onBadgeClick: (AchievementBadge) -> Unit
) {
    val filteredBadges = remember(badges, selectedCategory) {
        val list = if (selectedCategory == null) badges else badges.filter { it.category == selectedCategory }
        list.sortedByDescending { it.unlocked }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_badges_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.EmojiEvents,
                    contentDescription = null,
                    tint = EduOrange,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.dashboard_badges_heading),
                    style = MaterialTheme.typography.titleMedium,
                    color = EduInk
                )
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = EduYellow.copy(alpha = 0.28f)
            ) {
                Text(
                    text = "$unlockedCount / ${badges.size} مفتوحة",
                    style = MaterialTheme.typography.labelMedium,
                    color = EduInk,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        val badgeCategoryOptions = remember(badges) {
            buildList {
                add(
                    EduDropdownOption<BadgeCategory?>(
                        value = null,
                        label = "كل الأوسمة",
                        count = badges.size,
                        testTag = "badge_filter_all"
                    )
                )
                BadgeCategory.entries.forEach { cat ->
                    add(
                        EduDropdownOption<BadgeCategory?>(
                            value = cat,
                            label = cat.labelAr,
                            count = badges.count { it.category == cat },
                            testTag = "badge_filter_${cat.name.lowercase()}"
                        )
                    )
                }
            }
        }
        EduOrderedFilterDropdown(
            label = "تصنيف الأوسمة",
            options = badgeCategoryOptions,
            selectedValue = selectedCategory,
            onSelect = onSelectCategory,
            activeHighlight = selectedCategory != null,
            testTag = "dashboard_badge_filter_dropdown"
        )

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val columns = if (maxWidth >= 700.dp) 4 else 2
            val rows = filteredBadges.chunked(columns)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { rowBadges ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowBadges.forEach { badge ->
                            AchievementBadgeCard(
                                badge = badge,
                                onClick = { onBadgeClick(badge) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(columns - rowBadges.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AchievementBadgeCard(
    badge: AchievementBadge,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    val progressRatio = (badge.currentProgress.toFloat() / badge.targetProgress.coerceAtLeast(1)).coerceIn(0f, 1f)
    val badgeIcon = when {
        !badge.unlocked -> Icons.Outlined.Lock
        badge.category == BadgeCategory.STREAK -> Icons.Rounded.LocalFireDepartment
        badge.category == BadgeCategory.CREATION -> Icons.Rounded.AutoAwesome
        badge.category == BadgeCategory.MILESTONE -> Icons.Rounded.Star
        else -> Icons.Outlined.EmojiEvents
    }
    val accent = when (badge.category) {
        BadgeCategory.STREAK -> EduOrange
        BadgeCategory.CREATION -> EduPurple
        BadgeCategory.MILESTONE -> EduGreen
        BadgeCategory.MASTERY -> EduBlue
    }

    Surface(
        modifier = modifier
            .clip(shape)
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag("badge_card_${badge.id}"),
        shape = shape,
        color = if (badge.unlocked) EduWhite else EduBg.copy(alpha = 0.7f),
        border = BorderStroke(1.2.dp, if (badge.unlocked) EduYellow else EduLine)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (badge.unlocked) accent.copy(alpha = 0.18f) else EduLine,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = badgeIcon,
                            contentDescription = if (badge.unlocked) "${badge.title} مفتوحة" else "${badge.title} مقفلة",
                            tint = if (badge.unlocked) accent else EduMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (badge.unlocked) EduMint else EduBg
                ) {
                    Text(
                        text = if (badge.unlocked) "+${badge.pointsBonus} XP ✓" else "+${badge.pointsBonus} XP",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (badge.unlocked) EduGreenDark else EduMuted,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
            Text(
                text = badge.title,
                style = MaterialTheme.typography.titleSmall,
                color = if (badge.unlocked) EduInk else EduMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = badge.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = EduMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                ) {
                    drawRoundRect(
                        color = EduLine,
                        cornerRadius = CornerRadius(6f, 6f),
                        size = size
                    )
                    if (progressRatio > 0f) {
                        drawRoundRect(
                            color = if (badge.unlocked) EduGreen else accent.copy(alpha = 0.7f),
                            cornerRadius = CornerRadius(6f, 6f),
                            size = Size(width = size.width * progressRatio, height = size.height)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = badge.category.labelAr,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (badge.unlocked) accent else EduMuted
                    )
                    Text(
                        text = "${badge.currentProgress}/${badge.targetProgress}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (badge.unlocked) EduGreenDark else EduMuted
                    )
                }
            }
        }
    }
}

@Composable
fun BadgeDetailDialog(
    badge: AchievementBadge,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EduWhite,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (badge.unlocked) Icons.Outlined.EmojiEvents else Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = if (badge.unlocked) EduOrange else EduMuted
                )
                Text(
                    text = badge.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = EduInk
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (badge.unlocked) EduMint else EduBg
                ) {
                    Text(
                        text = if (badge.unlocked) "شارة مفتوحة ✓ • +${badge.pointsBonus} XP" else "شارة مقفلة • المكافأة +${badge.pointsBonus} XP",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (badge.unlocked) EduGreenDark else EduMuted,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                Text(
                    text = badge.requirementLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = EduInk
                )
                Text(
                    text = "التقدّم الحالي: ${badge.currentProgress} من ${badge.targetProgress}",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduMuted
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.alert_ok),
                    color = EduGreenDark,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    )
}

@Composable
fun UnitCompletedCelebrationBanner(
    unitTitle: String,
    onDismiss: () -> Unit
) {
    EduPanel(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_unit_celebration_banner"),
        containerColor = EduMint,
        borderColor = EduGreen
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = EduGreen,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.EmojiEvents,
                        contentDescription = null,
                        tint = EduWhite,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "إنجاز رائع! اكتملت وحدة «$unitTitle»",
                    style = MaterialTheme.typography.titleSmall,
                    color = EduGreenDark,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "اجتزت جميع اختبارات دروس هذه الوحدة بنجاح.",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduInk
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("dismiss_unit_celebration_button")
            ) {
                Icon(Icons.Outlined.Close, contentDescription = "إغلاق التنبيه", tint = EduGreenDark)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UnitStatusSummaryStrip(
    completedUnits: Int,
    inProgressUnits: Int,
    notStartedUnits: Int,
    allCollapsed: Boolean,
    onToggleExpandAll: () -> Unit
) {
    EduPanel(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_unit_status_strip"),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
        containerColor = EduWhite
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                UnitStatChip(label = "مكتملة: $completedUnits", containerColor = EduMint, textColor = EduGreenDark)
                UnitStatChip(label = "قيد الدراسة: $inProgressUnits", containerColor = EduOrange.copy(alpha = 0.14f), textColor = EduInk)
                UnitStatChip(label = "لم تبدأ: $notStartedUnits", containerColor = EduBg, textColor = EduMuted)
            }
            TextButton(
                onClick = onToggleExpandAll,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("dashboard_toggle_all_units")
            ) {
                Icon(
                    imageVector = if (allCollapsed) Icons.Rounded.UnfoldMore else Icons.Rounded.UnfoldLess,
                    contentDescription = null,
                    tint = EduPurple,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = if (allCollapsed) "توسيع الكل" else "طي الكل",
                    style = MaterialTheme.typography.labelSmall,
                    color = EduPurple
                )
            }
        }
    }
}

@Composable
private fun UnitStatChip(
    label: String,
    containerColor: Color,
    textColor: Color
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = containerColor
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun UnitPathHeaderCard(
    unitPath: LearningUnitPath,
    coverPath: String?,
    subjectKey: String,
    workspaceRootPath: String?,
    partLabel: String? = null,
    approvedObjectivesCount: Int = 0,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit
) {
    val (statusContainer, statusTextColor) = when (unitPath.status) {
        UnitCompletionStatus.COMPLETED -> EduMint to EduGreenDark
        UnitCompletionStatus.IN_PROGRESS -> EduOrange.copy(alpha = 0.16f) to EduInk
        UnitCompletionStatus.NOT_STARTED -> EduWhite to EduMuted
    }
    val cardBg = when (unitPath.status) {
        UnitCompletionStatus.COMPLETED -> EduMint.copy(alpha = 0.55f)
        UnitCompletionStatus.IN_PROGRESS -> EduLilac
        UnitCompletionStatus.NOT_STARTED -> EduLilac.copy(alpha = 0.72f)
    }
    val cardBorder = when (unitPath.status) {
        UnitCompletionStatus.COMPLETED -> EduGreen.copy(alpha = 0.5f)
        UnitCompletionStatus.IN_PROGRESS -> EduPurple.copy(alpha = 0.35f)
        UnitCompletionStatus.NOT_STARTED -> EduPurple.copy(alpha = 0.2f)
    }
    val shape = RoundedCornerShape(14.dp)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .clip(shape)
            .minimumInteractiveComponentSize()
            .clickable(onClick = onToggleExpand)
            .testTag("unit_header_${unitPath.unitKey}"),
        shape = shape,
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BookCoverImage(
                    coverPath = coverPath,
                    bookTitle = unitPath.bookTitle,
                    subjectKey = subjectKey,
                    workspaceRootPath = workspaceRootPath,
                    cornerRadius = 8.dp,
                    targetWidthPx = 140,
                    modifier = Modifier.size(width = 30.dp, height = 40.dp)
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = unitPath.unitTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (unitPath.status == UnitCompletionStatus.COMPLETED) EduGreenDark else EduPurple
                    )
                    Text(
                        text = buildString {
                            append(unitPath.bookTitle)
                            if (!partLabel.isNullOrBlank()) append(" • $partLabel")
                            if (approvedObjectivesCount > 0) append(" • $approvedObjectivesCount أهداف")
                            if (unitPath.questionsCount > 0) append(" • ${unitPath.questionsCount} سؤال")
                            if (unitPath.generatedContentCount > 0) append(" • ${unitPath.generatedContentCount} مورد")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = EduMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = statusContainer
                    ) {
                        Text(
                            text = unitPath.status.labelAr,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusTextColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "${unitPath.completedCount}/${unitPath.totalCount} (${unitPath.completionPercent}%)",
                            style = MaterialTheme.typography.labelSmall,
                            color = EduInk
                        )
                        Icon(
                            imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (isExpanded) "طي الوحدة" else "توسيع الوحدة",
                            tint = EduPurple,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            val unitRatio = (unitPath.completionPercent / 100f).coerceIn(0f, 1f)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
            ) {
                drawRoundRect(
                    color = EduWhite.copy(alpha = 0.8f),
                    cornerRadius = CornerRadius(8f, 8f),
                    size = size
                )
                if (unitRatio > 0f) {
                    drawRoundRect(
                        color = if (unitPath.status == UnitCompletionStatus.COMPLETED) EduGreen else EduPurple,
                        cornerRadius = CornerRadius(8f, 8f),
                        size = Size(width = size.width * unitRatio, height = size.height)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LearningPathNodeRow(
    stepNumber: Int,
    isLast: Boolean,
    isZigzagLearnerMode: Boolean = false,
    isRightAligned: Boolean = false,
    isLocked: Boolean = false,
    previousLessonTitle: String? = null,
    node: LearningLessonNode,
    approvedObjectivesCount: Int = 0,
    showApprovedOnly: Boolean,
    showStudioAction: Boolean,
    lessonQuizPassPercent: Int = EduMiniRepository.LESSON_QUIZ_PASS_PERCENT,
    onOpenStudentStudy: () -> Unit,
    onPreviewPdf: (() -> Unit)?,
    onOpenInStudio: () -> Unit
) {
    val visibleDraftsCount = if (showApprovedOnly) node.approvedDraftsCount else node.draftsCount
    val visiblePackagesCount = if (showApprovedOnly) node.publishedPackagesCount else node.packagesCount
    val displayStatus = if (
        showApprovedOnly &&
        node.status == LearningNodeStatus.IN_PROGRESS &&
        visibleDraftsCount == 0 &&
        visiblePackagesCount == 0 &&
        node.questionsCount == 0 &&
        node.quizAttemptedCount == 0
    ) LearningNodeStatus.NOT_STARTED else node.status
    val isCurrentActiveStage = isZigzagLearnerMode && !isLocked && !node.isCompleted
    val (nodeColor, borderColor, bgColor) = when {
        isLocked -> Triple(EduMuted, EduLine, EduFieldBg)
        displayStatus == LearningNodeStatus.COMPLETED -> Triple(EduGreen, EduGreen, EduMint.copy(alpha = 0.42f))
        isCurrentActiveStage -> Triple(EduPurple, EduPurple.copy(alpha = 0.72f), EduWhite)
        displayStatus == LearningNodeStatus.READY -> Triple(EduPurple, EduPurple.copy(alpha = 0.55f), EduWhite)
        displayStatus == LearningNodeStatus.IN_PROGRESS -> Triple(EduOrange, EduOrange.copy(alpha = 0.6f), EduWhite)
        else -> Triple(EduMuted, EduLine, EduWhite)
    }

    if (isZigzagLearnerMode) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("zigzag_stage_node_${node.lesson.lessonKey}"),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!isRightAligned) {
                    ZigzagStageMedallion(
                        stepNumber = stepNumber,
                        lessonKey = node.lesson.lessonKey,
                        nodeColor = nodeColor,
                        isCompleted = node.isCompleted,
                        isLocked = isLocked,
                        isCurrentActive = isCurrentActiveStage,
                        onClick = onOpenStudentStudy
                    )
                    LearningPathNodeCard(
                        modifier = Modifier.weight(1f),
                        stepNumber = stepNumber,
                        node = node,
                        approvedObjectivesCount = approvedObjectivesCount,
                        displayStatus = displayStatus,
                        isLocked = isLocked,
                        isCurrentActiveStage = isCurrentActiveStage,
                        compactMode = true,
                        previousLessonTitle = previousLessonTitle,
                        borderColor = borderColor,
                        bgColor = bgColor,
                        visibleDraftsCount = visibleDraftsCount,
                        visiblePackagesCount = visiblePackagesCount,
                        showStudioAction = showStudioAction,
                        lessonQuizPassPercent = lessonQuizPassPercent,
                        onOpenStudentStudy = onOpenStudentStudy,
                        onPreviewPdf = onPreviewPdf,
                        onOpenInStudio = onOpenInStudio
                    )
                    Spacer(modifier = Modifier.width(18.dp))
                } else {
                    Spacer(modifier = Modifier.width(18.dp))
                    LearningPathNodeCard(
                        modifier = Modifier.weight(1f),
                        stepNumber = stepNumber,
                        node = node,
                        approvedObjectivesCount = approvedObjectivesCount,
                        displayStatus = displayStatus,
                        isLocked = isLocked,
                        isCurrentActiveStage = isCurrentActiveStage,
                        compactMode = true,
                        previousLessonTitle = previousLessonTitle,
                        borderColor = borderColor,
                        bgColor = bgColor,
                        visibleDraftsCount = visibleDraftsCount,
                        visiblePackagesCount = visiblePackagesCount,
                        showStudioAction = showStudioAction,
                        lessonQuizPassPercent = lessonQuizPassPercent,
                        onOpenStudentStudy = onOpenStudentStudy,
                        onPreviewPdf = onPreviewPdf,
                        onOpenInStudio = onOpenInStudio
                    )
                    ZigzagStageMedallion(
                        stepNumber = stepNumber,
                        lessonKey = node.lesson.lessonKey,
                        nodeColor = nodeColor,
                        isCompleted = node.isCompleted,
                        isLocked = isLocked,
                        isCurrentActive = isCurrentActiveStage,
                        onClick = onOpenStudentStudy
                    )
                }
            }

            if (!isLast) {
                ZigzagStagePathConnector(
                    fromRightSwing = isRightAligned,
                    isCompletedSegment = node.isCompleted,
                    isNextLocked = !node.isCompleted
                )
            }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            if (isRightAligned) {
                Spacer(modifier = Modifier.width(16.dp))
                LearningPathNodeCard(
                    modifier = Modifier.weight(1f),
                    stepNumber = stepNumber,
                    node = node,
                    approvedObjectivesCount = approvedObjectivesCount,
                    displayStatus = displayStatus,
                    isLocked = isLocked,
                    isCurrentActiveStage = false,
                    previousLessonTitle = previousLessonTitle,
                    borderColor = borderColor,
                    bgColor = bgColor,
                    visibleDraftsCount = visibleDraftsCount,
                    visiblePackagesCount = visiblePackagesCount,
                    showStudioAction = showStudioAction,
                    lessonQuizPassPercent = lessonQuizPassPercent,
                    onOpenStudentStudy = onOpenStudentStudy,
                    onPreviewPdf = onPreviewPdf,
                    onOpenInStudio = onOpenInStudio
                )
                LearningPathTimelineRail(
                    stepNumber = stepNumber,
                    isLast = isLast,
                    nodeColor = nodeColor,
                    isCompleted = node.isCompleted,
                    isLocked = isLocked,
                    modifier = Modifier.width(34.dp).fillMaxHeight()
                )
            } else {
                LearningPathTimelineRail(
                    stepNumber = stepNumber,
                    isLast = isLast,
                    nodeColor = nodeColor,
                    isCompleted = node.isCompleted,
                    isLocked = isLocked,
                    modifier = Modifier.width(34.dp).fillMaxHeight()
                )
                LearningPathNodeCard(
                    modifier = Modifier.weight(1f),
                    stepNumber = stepNumber,
                    node = node,
                    approvedObjectivesCount = approvedObjectivesCount,
                    displayStatus = displayStatus,
                    isLocked = isLocked,
                    isCurrentActiveStage = false,
                    previousLessonTitle = previousLessonTitle,
                    borderColor = borderColor,
                    bgColor = bgColor,
                    visibleDraftsCount = visibleDraftsCount,
                    visiblePackagesCount = visiblePackagesCount,
                    showStudioAction = showStudioAction,
                    lessonQuizPassPercent = lessonQuizPassPercent,
                    onOpenStudentStudy = onOpenStudentStudy,
                    onPreviewPdf = onPreviewPdf,
                    onOpenInStudio = onOpenInStudio
                )
                Spacer(modifier = Modifier.width(16.dp))
            }
        }
    }
}

@Composable
private fun ZigzagStageMedallion(
    stepNumber: Int,
    lessonKey: String,
    nodeColor: Color,
    isCompleted: Boolean,
    isLocked: Boolean,
    isCurrentActive: Boolean,
    onClick: () -> Unit
) {
    val ringColor = when {
        isCompleted -> EduGreen
        isCurrentActive -> EduPurple
        else -> EduLine
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(if (isLocked) "path_stage_lock_$lessonKey" else "path_stage_badge_$lessonKey")
    ) {
        Surface(
            shape = CircleShape,
            color = when {
                isCompleted -> EduGreen
                isCurrentActive -> EduPurple
                else -> EduFieldBg
            },
            border = BorderStroke(if (isCurrentActive) 3.dp else 2.dp, ringColor),
            shadowElevation = if (isCurrentActive) 5.dp else if (isCompleted) 2.dp else 0.dp,
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                when {
                    isCompleted -> Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "المرحلة $stepNumber مكتملة",
                        tint = EduWhite,
                        modifier = Modifier.size(20.dp)
                    )
                    isLocked -> Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "المرحلة $stepNumber مقفلة",
                        tint = EduMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    else -> Text(
                        text = stepNumber.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isCurrentActive) EduWhite else nodeColor
                    )
                }
            }
        }
    }
}

@Composable
private fun ZigzagStagePathConnector(
    fromRightSwing: Boolean,
    isCompletedSegment: Boolean,
    isNextLocked: Boolean
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp)
    ) {
        val xStart = if (isRtl) {
            if (fromRightSwing) size.width * 0.12f else size.width * 0.88f
        } else {
            if (fromRightSwing) size.width * 0.88f else size.width * 0.12f
        }
        val xEnd = if (isRtl) {
            if (fromRightSwing) size.width * 0.88f else size.width * 0.12f
        } else {
            if (fromRightSwing) size.width * 0.12f else size.width * 0.88f
        }
        val curvePath = Path().apply {
            moveTo(xStart, 0f)
            cubicTo(
                xStart,
                size.height * 0.58f,
                xEnd,
                size.height * 0.42f,
                xEnd,
                size.height
            )
        }
        val lineColor = when {
            isCompletedSegment -> EduGreen
            isNextLocked -> EduLine
            else -> EduPurple.copy(alpha = 0.65f)
        }
        if (isCompletedSegment) {
            drawPath(
                path = curvePath,
                color = EduMint,
                style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        drawPath(
            path = curvePath,
            color = lineColor,
            style = Stroke(
                width = if (isCompletedSegment) 4.dp.toPx() else 3.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = if (isNextLocked) {
                    PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                } else null
            )
        )
    }
}

@Composable
private fun LearningPathTimelineRail(
    stepNumber: Int,
    isLast: Boolean,
    nodeColor: Color,
    isCompleted: Boolean,
    isLocked: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.fillMaxHeight()
    ) {
        Surface(
            shape = CircleShape,
            color = if (isCompleted) EduGreen else EduWhite,
            border = BorderStroke(2.dp, nodeColor),
            modifier = Modifier.size(32.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                when {
                    isCompleted -> Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "مكتمل",
                        tint = EduWhite,
                        modifier = Modifier.size(18.dp)
                    )
                    isLocked -> Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = "درس مقفل",
                        tint = EduMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    else -> Text(
                        text = stepNumber.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = nodeColor
                    )
                }
            }
        }
        if (!isLast) {
            Canvas(
                modifier = Modifier
                    .width(3.dp)
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(vertical = 4.dp)
            ) {
                drawLine(
                    color = if (isCompleted) EduGreen else EduLine,
                    start = Offset(size.width / 2f, 0f),
                    end = Offset(size.width / 2f, size.height),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LearningPathNodeCard(
    modifier: Modifier,
    stepNumber: Int = 1,
    node: LearningLessonNode,
    approvedObjectivesCount: Int = 0,
    displayStatus: LearningNodeStatus,
    isLocked: Boolean,
    isCurrentActiveStage: Boolean = false,
    compactMode: Boolean = false,
    previousLessonTitle: String? = null,
    borderColor: Color,
    bgColor: Color,
    visibleDraftsCount: Int,
    visiblePackagesCount: Int,
    showStudioAction: Boolean,
    lessonQuizPassPercent: Int,
    onOpenStudentStudy: () -> Unit,
    onPreviewPdf: (() -> Unit)?,
    onOpenInStudio: () -> Unit
) {
    EduPanel(
        modifier = modifier
            .padding(bottom = 2.dp)
            .let { base ->
                if (isLocked) {
                    base.clickable(onClick = onOpenStudentStudy)
                } else base
            },
        contentPadding = if (compactMode) PaddingValues(horizontal = 11.dp, vertical = 9.dp) else PaddingValues(12.dp),
        containerColor = bgColor,
        borderColor = borderColor,
        accentColor = if (isCurrentActiveStage) EduPurple else if (node.isCompleted) EduGreen else null
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = node.lesson.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isLocked) EduMuted else EduInk,
                    maxLines = if (compactMode) 1 else 2,
                    overflow = TextOverflow.Ellipsis
                )
                val details = buildString {
                    append(
                        when {
                            isLocked && !previousLessonTitle.isNullOrBlank() ->
                                "🔒 مقفل — أكمل «$previousLessonTitle» (${lessonQuizPassPercent}%+) أولاً"
                            isLocked -> "🔒 مقفل حتى اجتياز الدروس السابقة"
                            isCurrentActiveStage -> "المرحلة $stepNumber • متاح للدراسة والاجتياز"
                            else -> displayStatus.labelAr
                        }
                    )
                    node.lesson.pageRange?.let { append(" • ص $it") }
                    if (node.passQuizQuestionsCount > 0) {
                        append(" • اختبار الاجتياز: ${node.passQuizQuestionsCount} سؤال")
                    } else if (node.questionsCount > 0) {
                        append(" • ${node.questionsCount} سؤال")
                    }
                }
                Text(
                    text = details,
                    style = MaterialTheme.typography.bodySmall,
                    color = EduMuted,
                    maxLines = if (compactMode) 1 else 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isLocked) EduLine.copy(alpha = 0.45f) else EduYellow.copy(alpha = 0.25f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isLocked) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "مقفل",
                            tint = EduMuted,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    Text(
                        text = "${node.pointsEarned}/${node.maxPossiblePoints} XP",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isLocked) EduMuted else EduInk,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (node.hasGeneratedMaterials || node.quizAttemptedCount > 0 || approvedObjectivesCount > 0 || node.passQuizQuestionsCount > 0) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (approvedObjectivesCount > 0) {
                    LessonMetaChip(icon = Icons.Rounded.Flag, label = "أهداف ($approvedObjectivesCount)", tint = EduGreenDark)
                }
                if (visibleDraftsCount > 0) {
                    LessonMetaChip(icon = Icons.Rounded.Description, label = "ملخص/شرح ($visibleDraftsCount)", tint = EduBlue)
                }
                if (visiblePackagesCount > 0) {
                    LessonMetaChip(icon = Icons.Rounded.Code, label = "تفاعلي ($visiblePackagesCount)", tint = EduPurple)
                }
                if (node.passQuizQuestionsCount > 0) {
                    LessonMetaChip(
                        icon = Icons.Rounded.Quiz,
                        label = "أسئلة الاجتياز: ${node.passQuizQuestionsCount}",
                        tint = EduGreenDark
                    )
                } else if (node.questionsCount > 0) {
                    LessonMetaChip(
                        icon = Icons.Rounded.WarningAmber,
                        label = if (showStudioAction) "أسئلة (${node.questionsCount}) — لم تُربط للاجتياز" else "اختبار: ${node.questionsCount} سؤال",
                        tint = if (showStudioAction) EduOrange else EduGreenDark
                    )
                }
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Button(
                onClick = onOpenStudentStudy,
                shape = RoundedCornerShape(10.dp),
                enabled = !isLocked,
                contentPadding = if (compactMode) PaddingValues(horizontal = 12.dp, vertical = 6.dp) else ButtonDefaults.ContentPadding,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isCurrentActiveStage) EduPurple else EduGreen,
                    contentColor = EduWhite,
                    disabledContainerColor = EduBg,
                    disabledContentColor = EduMuted
                ),
                modifier = Modifier.minimumInteractiveComponentSize().testTag("path_study_${node.lesson.lessonKey}")
            ) {
                Icon(
                    imageVector = if (isLocked) Icons.Outlined.Lock else Icons.Rounded.School,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = when {
                        isLocked -> if (compactMode) "مقفل 🔒" else "مقفل — أكمل الدروس السابقة"
                        node.isCompleted -> "مراجعة الدرس"
                        isCurrentActiveStage -> if (compactMode) "ابدأ المرحلة" else "ابدأ المرحلة والاجتياز"
                        else -> if (compactMode) "دراسة واختبار" else "دراسة الدرس والاختبار"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1
                )
            }
            if (onPreviewPdf != null) {
                OutlinedButton(
                    onClick = onPreviewPdf,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, EduGreen),
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("path_pdf_${node.lesson.lessonKey}")
                ) {
                    Icon(imageVector = Icons.Outlined.Image, contentDescription = null, tint = EduGreenDark, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("صفحات", style = MaterialTheme.typography.labelMedium, color = EduGreenDark)
                }
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = when {
                    node.isCompleted -> EduMint
                    node.quizAttemptedCount > 0 -> EduOrange.copy(alpha = 0.14f)
                    else -> EduBg
                },
                border = BorderStroke(
                    1.dp,
                    when {
                        node.isCompleted -> EduGreen
                        node.quizAttemptedCount > 0 -> EduOrange
                        else -> EduLine
                    }
                )
            ) {
                Text(
                    text = when {
                        node.isCompleted -> "مكتمل بالاختبار ✓"
                        node.quizAttemptedCount > 0 -> "أعد الاختبار (${lessonQuizPassPercent}%+)"
                        isLocked -> "يُفتح باجتياز السابق"
                        compactMode -> "اجتياز ${lessonQuizPassPercent}%+"
                        else -> "يُكمل باجتياز الاختبار (${lessonQuizPassPercent}%+)"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        node.isCompleted -> EduGreenDark
                        node.quizAttemptedCount > 0 -> EduInk
                        else -> EduMuted
                    },
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)
                )
            }
            if (showStudioAction) {
                OutlinedButton(
                    onClick = onOpenInStudio,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, EduLine),
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("path_open_studio_${node.lesson.lessonKey}")
                ) {
                    Icon(imageVector = Icons.Rounded.AutoAwesome, contentDescription = "تحرير في الاستوديو", tint = EduMuted, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("الاستوديو", style = MaterialTheme.typography.labelSmall, color = EduMuted)
                }
            }
        }
    }
}

@Composable
fun LessonMetaChip(
    icon: ImageVector,
    label: String,
    tint: Color
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = tint.copy(alpha = 0.12f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
fun DashboardEmptyOnboarding(
    isLearner: Boolean,
    activeLearner: LearnerProfile,
    availableGradesCount: Int,
    gradeNamesByKey: Map<String, String> = emptyMap(),
    showAdminLibraryButton: Boolean,
    isCloudAuthenticated: Boolean,
    onSignOut: () -> Unit,
    onBindDirectFolder: () -> Unit,
    onOpenLibrary: () -> Unit,
    onSwitchToRoleEntry: () -> Unit
) {
    EduPanel(modifier = Modifier.fillMaxWidth()) {
        if (isLearner) {
            val enrolledGrade = activeLearner.enrolledGradeKey?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
            val enrolledGradeLabel = enrolledGrade?.let {
                CurriculumDisplayFormatter.gradeDisplayName(it, gradeNamesByKey)
            }
            Text(
                text = when {
                    enrolledGradeLabel != null -> "$enrolledGradeLabel غير متاح بعد"
                    availableGradesCount > 1 -> "لم يُحدَّد الصف الدراسي لهذا الطالب بعد"
                    else -> "لم يتم ربط الصف الدراسي بعد"
                },
                style = MaterialTheme.typography.titleMedium,
                color = EduInk
            )
            Text(
                text = when {
                    enrolledGradeLabel != null ->
                        "الطالب «${activeLearner.displayName}» مسجّل في $enrolledGradeLabel فقط. اطلب من مدير النظام ربط مجلد $enrolledGradeLabel من لوحة الإدارة."
                    availableGradesCount > 1 ->
                        "توجد عدة صفوف دراسية في النظام، ولم يسجّل مدير النظام صفّاً للطالب «${activeLearner.displayName}» حتى الآن."
                    else ->
                        "اطلب من مدير النظام ربط مجلد مساحة العمل وتعيين الصف الدراسي للبدء."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = EduMuted
            )
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedButton(
                onClick = if (isCloudAuthenticated) onSignOut else onSwitchToRoleEntry,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, EduGreen),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("learner_empty_switch_role_button")
            ) {
                Text(
                    text = if (isCloudAuthenticated) "تسجيل الخروج" else "العودة لاختيار الحساب أو الدخول كمدير",
                    color = EduGreenDark,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        } else {
            Text(
                text = stringResource(R.string.dashboard_empty_title),
                style = MaterialTheme.typography.titleMedium,
                color = EduInk
            )
            Text(
                text = stringResource(R.string.dashboard_empty_sub),
                style = MaterialTheme.typography.bodyMedium,
                color = EduMuted
            )
            Spacer(modifier = Modifier.height(4.dp))
            EduYellowButton(
                text = stringResource(R.string.bind_direct_folder_cta),
                onClick = onBindDirectFolder,
                icon = Icons.Rounded.FolderOpen,
                testTag = "dashboard_bind_folder_button"
            )
            if (showAdminLibraryButton) {
                OutlinedButton(
                    onClick = onOpenLibrary,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, EduLine),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                ) {
                    Text(
                        text = stringResource(R.string.nav_library),
                        color = EduInk,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}
