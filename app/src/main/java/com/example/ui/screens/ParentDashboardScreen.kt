package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.LearnerProfile
import com.example.model.ParentProctoringSummary
import com.example.model.ParentProgressSummary
import com.example.model.ParentSubjectSummary
import com.example.ui.components.EduPanel
import com.example.ui.components.RadialProgressIndicator
import com.example.ui.theme.EduBg
import com.example.ui.theme.EduBlue
import com.example.ui.theme.EduBreakpoints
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
import com.example.ui.theme.EduRed
import com.example.ui.theme.EduSpacing
import com.example.ui.theme.EduWhite

/**
 * Dedicated Parent / Guardian Progress Screen:
 * Presents subject-level completion, quiz accuracy, proctored exam status,
 * strengths, support areas, and educational recommendations.
 * Never exposes full lesson texts, explanations, drafts, or PDF contents.
 */
private enum class ParentDashboardSection(val labelAr: String, val tagSuffix: String) {
    ALL("الكل", "all"),
    SUMMARY("الملخص والتوصيات", "summary"),
    SUBJECTS("المواد", "subjects"),
    EXAMS("الامتحانات", "exams")
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ParentDashboardScreen(
    summary: ParentProgressSummary,
    availableLearners: List<LearnerProfile>,
    onSelectLearner: (String) -> Unit,
    activeParentName: String? = null,
    isExplicitlyLinked: Boolean = false,
    gradeNamesByKey: Map<String, String> = emptyMap(),
    onExportLearningReport: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var activeSectionName by rememberSaveable { mutableStateOf(ParentDashboardSection.ALL.name) }
    val activeSection = remember(activeSectionName) {
        runCatching { ParentDashboardSection.valueOf(activeSectionName) }.getOrDefault(ParentDashboardSection.ALL)
    }

    var showPrivacyDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("parent_dashboard_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 980.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = EduSpacing.md, vertical = EduSpacing.md),
            verticalArrangement = Arrangement.spacedBy(EduSpacing.md)
        ) {
            item(key = "parent_hero") {
                ParentHeroCard(
                    summary = summary,
                    activeParentName = activeParentName,
                    isExplicitlyLinked = isExplicitlyLinked,
                    hasAuthorizedStudents = availableLearners.isNotEmpty(),
                    gradeNamesByKey = gradeNamesByKey,
                    onExportLearningReport = onExportLearningReport,
                    onOpenPrivacyInfo = { showPrivacyDialog = true }
                )
            }

            if (availableLearners.size > 1) {
                item(key = "parent_child_selector") {
                    EduPanel(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "اختيار الطالب للمتابعة:",
                            style = MaterialTheme.typography.titleSmall,
                            color = EduInk,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            availableLearners.forEach { child ->
                                val selected = child.userId == summary.learner.userId
                                val gradeText = child.enrolledGradeKey?.takeIf { it.isNotBlank() }?.let { key ->
                                    com.example.domain.curriculum.CurriculumDisplayFormatter.gradeDisplayName(key, gradeNamesByKey)
                                } ?: "عام"
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = if (selected) EduGreen else EduFieldBg,
                                    border = BorderStroke(1.dp, if (selected) EduGreenDark else EduLine),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(20.dp))
                                        .minimumInteractiveComponentSize()
                                        .clickable { onSelectLearner(child.userId) }
                                        .testTag("parent_learner_chip_${child.userId}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Person,
                                            contentDescription = null,
                                            tint = if (selected) EduWhite else EduMuted,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "${child.displayName} • $gradeText",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) EduWhite else EduInk,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (availableLearners.isEmpty()) {
                item(key = "parent_no_linked_students") {
                    EduPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("parent_no_linked_students_card"),
                        borderColor = EduOrange.copy(alpha = 0.5f),
                        containerColor = EduOrange.copy(alpha = 0.08f)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(EduSpacing.sm)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = EduOrange.copy(alpha = 0.16f),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.FamilyRestroom,
                                        contentDescription = null,
                                        tint = EduOrange,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Text(
                                text = "لا يوجد طلاب مرتبطون بحساب ولي الأمر حالياً",
                                style = MaterialTheme.typography.titleSmall,
                                color = EduInk,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "اطلب من مدير المدرسة أو المعلم ربط ملف الطالب بحساب «${activeParentName ?: "ولي الأمر"}» من قسم إدارة أولياء الأمور والربط بالطلاب.",
                                style = MaterialTheme.typography.bodySmall,
                                color = EduMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else if (!summary.hasWorkspace) {
                item(key = "parent_empty_workspace") {
                    EduPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(EduSpacing.sm)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = EduMint,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = EduGreenDark,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Text(
                                text = "لا توجد بيانات صف دراسي مرتبطة لهذا الطالب حالياً.",
                                style = MaterialTheme.typography.titleSmall,
                                color = EduInk,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "اطلب من مدير المدرسة أو المعلم ربط مجلد الصف وتعيين الطالب «${summary.learner.displayName}» لصفّه الدراسي.",
                                style = MaterialTheme.typography.bodySmall,
                                color = EduMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                // M3 SingleChoiceSegmentedButtonRow: equal-width tabs preventing orphan wrapping
                item(key = "parent_section_tabs") {
                    val sections = ParentDashboardSection.entries
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("parent_section_tabs")
                    ) {
                        sections.forEachIndexed { index, section ->
                            val selected = activeSection == section
                            val label = when (section) {
                                ParentDashboardSection.SUMMARY -> "الملخص"
                                ParentDashboardSection.SUBJECTS -> "${section.labelAr} (${summary.subjectSummaries.size})"
                                ParentDashboardSection.EXAMS -> {
                                    val flags = summary.proctoringSummary.flaggedExamsCount
                                    if (flags > 0) "${section.labelAr} ($flags)" else section.labelAr
                                }
                                else -> section.labelAr
                            }
                            SegmentedButton(
                                selected = selected,
                                onClick = { activeSectionName = section.name },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = sections.size
                                ),
                                icon = {},
                                colors = SegmentedButtonDefaults.colors(
                                    activeContainerColor = EduGreenDark,
                                    activeContentColor = EduWhite,
                                    inactiveContainerColor = EduWhite,
                                    inactiveContentColor = EduInk
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("parent_section_tab_${section.tagSuffix}")
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                val flaggedCount = summary.proctoringSummary.flaggedExamsCount
                val supportCount = summary.supportAreas.size
                if ((flaggedCount > 0 || supportCount > 0) && activeSection == ParentDashboardSection.ALL) {
                    item(key = "parent_attention_banner") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (flaggedCount > 0) EduRed.copy(alpha = 0.08f) else EduOrange.copy(alpha = 0.10f),
                            border = BorderStroke(
                                1.dp,
                                if (flaggedCount > 0) EduRed.copy(alpha = 0.35f) else EduOrange.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    activeSectionName = if (flaggedCount > 0) {
                                        ParentDashboardSection.EXAMS.name
                                    } else {
                                        ParentDashboardSection.SUMMARY.name
                                    }
                                }
                                .testTag("parent_attention_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = if (flaggedCount > 0) EduRed else EduOrange,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = buildString {
                                        if (flaggedCount > 0) append("$flaggedCount تنبيه في الامتحانات المراقبة")
                                        if (flaggedCount > 0 && supportCount > 0) append(" • ")
                                        if (supportCount > 0) append("$supportCount جانب يحتاج متابعة")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = EduInk,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "عرض ←",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (flaggedCount > 0) EduRed else EduOrange
                                )
                            }
                        }
                    }
                }

                if (activeSection == ParentDashboardSection.ALL || activeSection == ParentDashboardSection.SUMMARY) {
                    item(key = "parent_kpi_grid") {
                        ParentKpiGrid(summary = summary)
                    }
                }

                if (activeSection == ParentDashboardSection.ALL || activeSection == ParentDashboardSection.EXAMS) {
                    item(key = "parent_proctoring_summary") {
                        ParentProctoringCard(proctoring = summary.proctoringSummary)
                    }
                }

                if (activeSection == ParentDashboardSection.ALL || activeSection == ParentDashboardSection.SUBJECTS) {
                    item(key = "parent_subjects_header") {
                        Text(
                            text = "مستوى التقدم حسب المادة (${summary.subjectSummaries.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = EduInk,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    if (summary.subjectSummaries.isEmpty()) {
                        item(key = "parent_subjects_empty") {
                            EduPanel(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "لم تُفهرس مواد دراسية في هذا الصف بعد.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EduMuted
                                )
                            }
                        }
                    } else {
                        item(key = "parent_subjects_grid") {
                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                val isTablet = maxWidth >= EduBreakpoints.TabletMinWidth
                                if (isTablet) {
                                    val rows = summary.subjectSummaries.chunked(2)
                                    Column(verticalArrangement = Arrangement.spacedBy(EduSpacing.sm)) {
                                        rows.forEach { pair ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(EduSpacing.sm)
                                            ) {
                                                pair.forEach { subject ->
                                                    ParentSubjectCard(
                                                        subject = subject,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                                if (pair.size == 1) {
                                                    Spacer(modifier = Modifier.weight(1f))
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(EduSpacing.sm)) {
                                        summary.subjectSummaries.forEach { subject ->
                                            ParentSubjectCard(subject = subject)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (activeSection == ParentDashboardSection.ALL || activeSection == ParentDashboardSection.SUMMARY) {
                    item(key = "parent_strengths") {
                        ParentInsightListCard(
                            title = "نقاط القوة والتميز",
                            emptyText = "ستظهر نقاط القوة هنا تلقائياً بعد إكمال الطالب للاختبارات والدروس.",
                            items = summary.strengths,
                            icon = Icons.Rounded.Star,
                            accentColor = EduGreenDark,
                            containerColor = EduMint.copy(alpha = 0.25f),
                            testTag = "parent_strengths_card"
                        )
                    }

                    item(key = "parent_support_areas") {
                        ParentInsightListCard(
                            title = "جوانب تحتاج إلى متابعة",
                            emptyText = "لا توجد ملاحظات تعثّر حالياً؛ استمر في المتابعة الدورية.",
                            items = summary.supportAreas,
                            icon = Icons.Rounded.WarningAmber,
                            accentColor = EduOrange,
                            containerColor = EduOrange.copy(alpha = 0.08f),
                            testTag = "parent_support_areas_card"
                        )
                    }

                    item(key = "parent_recommendations") {
                        ParentInsightListCard(
                            title = "توصيات لولي الأمر",
                            emptyText = "شجّع الطالب على الاستمرار في خطة المذاكرة الأسبوعية.",
                            items = summary.recommendations,
                            icon = Icons.Rounded.Lightbulb,
                            accentColor = EduPurple,
                            containerColor = EduLilac.copy(alpha = 0.4f),
                            testTag = "parent_recommendations_card"
                        )
                    }
                }
            }
        }
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            containerColor = EduWhite,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = null,
                    tint = EduGreenDark
                )
            },
            title = {
                Text(
                    text = "خصوصية بيانات المتابعة",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = EduInk
                )
            },
            text = {
                Text(
                    text = "تعرض لوحة ولي الأمر ملخصاً فقط للإنجاز ونقاط القوة ومستوى الإتقان دون كشف نصوص الدروس الكاملة أو إجابات المحاولات الخام.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = EduMuted
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) {
                    Text("فهمت", color = EduGreenDark, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun ParentHeroCard(
    summary: ParentProgressSummary,
    activeParentName: String? = null,
    isExplicitlyLinked: Boolean = false,
    hasAuthorizedStudents: Boolean = true,
    gradeNamesByKey: Map<String, String> = emptyMap(),
    onExportLearningReport: (() -> Unit)? = null,
    onOpenPrivacyInfo: (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = EduGreenDark,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            com.example.ui.theme.EduSlateDark,
                            EduPurple.copy(alpha = 0.86f),
                            EduGreenDark.copy(alpha = 0.92f)
                        )
                    )
                )
        ) {
            com.example.ui.components.EduTechnicalHeroBackdrop(
                modifier = Modifier.matchParentSize(),
                gridColor = EduWhite.copy(alpha = 0.055f),
                arcColor = com.example.ui.theme.EduTealGlow.copy(alpha = 0.16f)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                RadialProgressIndicator(
                    percentage = if (hasAuthorizedStudents) summary.overallCompletionPercent else 0,
                    size = 86.dp,
                    strokeWidth = 8.dp,
                    trackColor = EduWhite.copy(alpha = 0.22f),
                    progressColors = listOf(EduMint, EduWhite),
                    centerTextColor = EduWhite,
                    label = "إنجاز"
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FamilyRestroom,
                                contentDescription = null,
                                tint = EduHeroKicker,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (!activeParentName.isNullOrBlank()) "لوحة $activeParentName" else "لوحة متابعة ولي الأمر",
                                style = MaterialTheme.typography.labelSmall,
                                color = EduHeroKicker
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (onOpenPrivacyInfo != null) {
                                IconButton(
                                    onClick = onOpenPrivacyInfo,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("parent_privacy_info_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Info,
                                        contentDescription = "معلومات الخصوصية",
                                        tint = EduWhite,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            if (hasAuthorizedStudents && onExportLearningReport != null) {
                                IconButton(
                                    onClick = onExportLearningReport,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("parent_export_report_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FileDownload,
                                        contentDescription = "تصدير تقرير المتابعة",
                                        tint = EduWhite,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = if (hasAuthorizedStudents) summary.learner.displayName else (activeParentName ?: "ولي الأمر"),
                        style = MaterialTheme.typography.headlineSmall,
                        color = EduWhite,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = when {
                            !hasAuthorizedStudents -> "بانتظار ربط حساب الطالب من إدارة المدرسة"
                            summary.hasWorkspace -> {
                                val linkedPrefix = if (isExplicitlyLinked) "مرتبط رسمياً • " else ""
                                val gradeDisplay = com.example.domain.curriculum.CurriculumDisplayFormatter.gradeDisplayName(
                                    summary.gradeKey,
                                    gradeNamesByKey,
                                    summary.workspaceTitle
                                )
                                val subtitleSuffix = if (summary.workspaceTitle.isNotBlank() && summary.workspaceTitle != gradeDisplay) {
                                    " • ${summary.workspaceTitle}"
                                } else ""
                                "$linkedPrefix$gradeDisplay$subtitleSuffix • ${summary.completedLessons}/${summary.totalLessons} درس"
                            }
                            else -> {
                                val enrolledLabel = summary.learner.enrolledGradeKey?.takeIf { it.isNotBlank() }?.let { key ->
                                    com.example.domain.curriculum.CurriculumDisplayFormatter.gradeDisplayName(key, gradeNamesByKey)
                                } ?: "غير محدد"
                                "الصف المسجّل: $enrolledLabel"
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = EduHeroSub
                    )
                }
            }
        }
    }
}

@Composable
private fun ParentKpiGrid(summary: ParentProgressSummary) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val wide = maxWidth >= EduBreakpoints.TabletMinWidth
        if (wide) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ParentStatTile(
                    title = "الإنجاز العام",
                    value = "${summary.overallCompletionPercent}%",
                    subtitle = "${summary.completedLessons}/${summary.totalLessons} درس",
                    icon = Icons.AutoMirrored.Rounded.TrendingUp,
                    accent = EduGreenDark,
                    modifier = Modifier.weight(1f)
                )
                ParentStatTile(
                    title = "دقة الاختبارات",
                    value = summary.quizAccuracyPercent?.let { "$it%" } ?: "—",
                    subtitle = "أحدث مستوى دقة",
                    icon = Icons.Rounded.CheckCircle,
                    accent = EduBlue,
                    modifier = Modifier.weight(1f)
                )
                ParentStatTile(
                    title = "النقاط والمستوى",
                    value = "${summary.learnerPoints} XP",
                    subtitle = "المستوى ${summary.level}",
                    icon = Icons.Rounded.AutoAwesome,
                    accent = EduPurple,
                    modifier = Modifier.weight(1f)
                )
                ParentStatTile(
                    title = "الالتزام اليومي",
                    value = "${summary.currentStreakDays} يوم",
                    subtitle = "الأطول: ${summary.longestStreakDays}",
                    icon = Icons.Rounded.LocalFireDepartment,
                    accent = EduOrange,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ParentStatTile(
                        title = "الإنجاز العام",
                        value = "${summary.overallCompletionPercent}%",
                        subtitle = "${summary.completedLessons}/${summary.totalLessons} درس",
                        icon = Icons.AutoMirrored.Rounded.TrendingUp,
                        accent = EduGreenDark,
                        modifier = Modifier.weight(1f)
                    )
                    ParentStatTile(
                        title = "دقة الاختبارات",
                        value = summary.quizAccuracyPercent?.let { "$it%" } ?: "—",
                        subtitle = "أحدث مستوى دقة",
                        icon = Icons.Rounded.CheckCircle,
                        accent = EduBlue,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ParentStatTile(
                        title = "النقاط والمستوى",
                        value = "${summary.learnerPoints} XP",
                        subtitle = "المستوى ${summary.level}",
                        icon = Icons.Rounded.AutoAwesome,
                        accent = EduPurple,
                        modifier = Modifier.weight(1f)
                    )
                    ParentStatTile(
                        title = "الالتزام اليومي",
                        value = "${summary.currentStreakDays} يوم",
                        subtitle = "الأطول: ${summary.longestStreakDays}",
                        icon = Icons.Rounded.LocalFireDepartment,
                        accent = EduOrange,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ParentStatTile(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    EduPanel(
        modifier = modifier,
        accentColor = accent,
        borderColor = accent.copy(alpha = 0.30f),
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Text(text = title, style = MaterialTheme.typography.labelMedium, color = EduMuted)
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = accent,
            fontWeight = FontWeight.ExtraBold
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = EduMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ParentProctoringCard(proctoring: ParentProctoringSummary) {
    val hasFlags = proctoring.flaggedExamsCount > 0
    EduPanel(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("parent_proctoring_summary_card"),
        borderColor = if (hasFlags) EduRed.copy(alpha = 0.5f) else EduLine
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Security,
                contentDescription = null,
                tint = if (hasFlags) EduRed else EduPurple,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "ملخص الامتحانات والمراقبة",
                style = MaterialTheme.typography.titleSmall,
                color = EduInk,
                fontWeight = FontWeight.Bold
            )
        }
        if (proctoring.totalExamsCount == 0) {
            Text(
                text = "لم يخض الطالب امتحانات مؤقتة مسجّلة حتى الآن.",
                style = MaterialTheme.typography.bodySmall,
                color = EduMuted
            )
        } else {
            Text(
                text = buildString {
                    append("الامتحانات المكتملة: ${proctoring.totalExamsCount}")
                    append(" • الناجح: ${proctoring.passedExamsCount}")
                    proctoring.averageExamScorePercent?.let { append(" • المتوسط: $it%") }
                },
                style = MaterialTheme.typography.bodyMedium,
                color = EduInk
            )
            Text(
                text = "المراقَبة: ${proctoring.proctoredExamsCount} • خروج من شاشة الامتحان: ${proctoring.totalFocusLossCount} • تنبيهات حرجة: ${proctoring.flaggedExamsCount}",
                style = MaterialTheme.typography.bodySmall,
                color = if (hasFlags) EduRed else EduGreenDark
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ParentSubjectCard(
    subject: ParentSubjectSummary,
    modifier: Modifier = Modifier
) {
    val badgeColor = when (subject.statusLabel) {
        "متفوق" -> EduGreenDark
        "يحتاج متابعة" -> EduOrange
        "تقدم منتظم" -> EduBlue
        else -> EduMuted
    }
    EduPanel(
        modifier = modifier
            .fillMaxWidth()
            .testTag("parent_subject_card_${subject.book.bookKey}"),
        accentColor = badgeColor
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = subject.book.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = EduInk,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${subject.completedLessons}/${subject.totalLessons} درس مكتمل (${subject.completionPercent}%)",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduMuted
                )
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = badgeColor.copy(alpha = 0.14f)
            ) {
                Text(
                    text = subject.statusLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
        LinearProgressIndicator(
            progress = { (subject.completionPercent / 100f).coerceIn(0f, 1f) },
            color = badgeColor,
            trackColor = EduBg,
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp))
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val accLabel = subject.quizAccuracyPercent?.let { "دقة الأسئلة: $it% (${subject.quizAttemptsCount} محاولة)" }
                ?: "لا توجد محاولات اختبار بعد"
            Text(text = accLabel, style = MaterialTheme.typography.bodySmall, color = EduInk)
            Text(
                text = "مفاهيم متقنة: ${subject.masteredConceptsCount} • تحتاج تقوية: ${subject.weakConceptsCount}",
                style = MaterialTheme.typography.bodySmall,
                color = EduMuted
            )
        }
    }
}

@Composable
private fun ParentInsightListCard(
    title: String,
    emptyText: String,
    items: List<String>,
    icon: ImageVector,
    accentColor: Color,
    containerColor: Color,
    testTag: String
) {
    EduPanel(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        containerColor = containerColor,
        borderColor = accentColor.copy(alpha = 0.35f)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = EduInk,
                fontWeight = FontWeight.Bold
            )
        }
        if (items.isEmpty()) {
            Text(
                text = emptyText,
                style = MaterialTheme.typography.bodySmall,
                color = EduMuted
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items.forEach { entry ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(text = "•", color = accentColor, fontWeight = FontWeight.Bold)
                        Text(text = entry, style = MaterialTheme.typography.bodySmall, color = EduInk)
                    }
                }
            }
        }
    }
}
