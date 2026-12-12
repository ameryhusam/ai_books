package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.ConceptEntity
import com.example.data.local.QuestionConceptEntity
import com.example.domain.curriculum.CurriculumDisplayFormatter
import com.example.domain.curriculum.SubjectCatalogNormalizer
import com.example.model.AssessmentAttemptRecord
import com.example.model.AssessmentRecord
import com.example.model.ConceptMasterySummary
import com.example.model.ImportedWorkspace
import com.example.model.LearnerProfile
import com.example.model.LearningProgressReport
import com.example.model.MasteryStatus
import com.example.model.QuestionItem
import com.example.model.QuestionMasteryStats
import com.example.ui.components.AssessmentLaunchGuardAndRunner
import com.example.ui.components.EduPanel
import com.example.ui.components.EduPill
import com.example.ui.components.EduYellowButton
import com.example.ui.components.StudentPublishedAssessmentsCard
import com.example.ui.theme.EduBg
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
import com.example.ui.theme.EduWhite
import com.example.ui.theme.EduYellow

private enum class ConceptFilterMode(val labelAr: String) {
    ALL("الكل"),
    NEEDS_REVIEW("يحتاج تقوية"),
    MASTERED("متقن"),
    UNSEEN("لم يُختبَر")
}

private data class EnrichedConceptEntry(
    val summary: ConceptMasterySummary,
    val canonicalSubjectId: String?,
    val hierarchyBreadcrumb: String?
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LearnerMasteryScreen(
    concepts: List<ConceptMasterySummary>,
    questions: List<QuestionItem>,
    questionStats: Map<String, QuestionMasteryStats>,
    totalPoints: Int,
    onLaunchReinforcement: (String?) -> Unit,
    activeLearner: LearnerProfile = LearnerProfile.DEFAULT,
    learningProgressReport: LearningProgressReport = LearningProgressReport(),
    workspace: ImportedWorkspace? = null,
    subjectNamesByKey: Map<String, String> = emptyMap(),
    componentsBySubject: Map<String, Map<String, String>> = emptyMap(),
    curriculumConcepts: List<ConceptEntity> = emptyList(),
    questionConceptMappings: List<QuestionConceptEntity> = emptyList(),
    assessments: List<AssessmentRecord> = emptyList(),
    assessmentAttempts: List<AssessmentAttemptRecord> = emptyList(),
    onRecordAssessmentAttempt: (
        assessment: AssessmentRecord,
        examQuestions: List<QuestionItem>,
        answers: Map<String, String>,
        correctCount: Int,
        totalCount: Int,
        scorePercent: Int,
        elapsedSeconds: Int,
        earnedXp: Int,
        proctored: Boolean,
        focusLossCount: Int,
        proctoringStatus: String,
        proctoringNotes: String
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _ -> },
    modifier: Modifier = Modifier
) {
    var filterMode by remember { mutableStateOf(ConceptFilterMode.ALL) }
    var selectedSubjectKey by remember { mutableStateOf("") }
    var activeTimedAssessment by remember { mutableStateOf<AssessmentRecord?>(null) }

    val stableCount = learningProgressReport.stableConceptsCount
    val latestAccuracy = learningProgressReport.latestAccuracyPercent
    val reviewedQuestionsCount = remember(questions) { questions.count { it.reviewed && !it.id.startsWith("q-int-") } }
    val attemptedQuestionsCount = remember(questionStats) {
        questionStats.values.count { it.attemptsCount > 0 }
    }
    val questionsById = remember(questions) { questions.associateBy { it.id } }
    val books = remember(workspace) { workspace?.books.orEmpty() }
    val bookByKey = remember(books) { books.associateBy { it.bookKey } }
    val bookByTitle = remember(books) { books.associateBy { it.title.trim() } }
    val subjects = remember(books, subjectNamesByKey) {
        SubjectCatalogNormalizer.deduplicateSubjects(books, subjectNamesByKey)
    }

    val mergedConcepts = remember(concepts, curriculumConcepts, questionConceptMappings, questionsById, bookByKey) {
        val existingTags = concepts.map { it.conceptTag.trim().lowercase() }.toSet()
        val qIdsByConcept = questionConceptMappings
            .groupBy { it.conceptId }
            .mapValues { (_, list) -> list.map { it.questionId }.distinct() }
        val unassessedApproved = curriculumConcepts
            .filter { it.reviewStatus == "APPROVED" }
            .filter { it.title.trim().lowercase() !in existingTags }
            .distinctBy { it.title.trim().lowercase() }
            .map { entity ->
                val linkedQIds = qIdsByConcept[entity.id].orEmpty()
                val linkedQ = linkedQIds.firstNotNullOfOrNull { questionsById[it] }
                val linkedBook = linkedQ?.bookKey?.let { bookByKey[it] }
                ConceptMasterySummary(
                    conceptTag = entity.title,
                    lessonKey = linkedQ?.lessonKey,
                    lessonTitle = linkedQ?.lessonTitle,
                    bookTitle = linkedBook?.title,
                    questionsCount = linkedQIds.size,
                    attemptsCount = 0,
                    correctCount = 0,
                    wrongCount = 0,
                    accuracyPercent = 0,
                    status = MasteryStatus.UNSEEN
                )
            }
        concepts + unassessedApproved
    }

    val enrichedConcepts = remember(mergedConcepts, questions, bookByKey, bookByTitle, subjectNamesByKey, componentsBySubject) {
        mergedConcepts.map { item ->
            val matchedQ = questions.firstOrNull { q ->
                !item.bookKey.isNullOrBlank() &&
                    !item.lessonKey.isNullOrBlank() &&
                    q.bookKey == item.bookKey &&
                    (item.unitKey.isNullOrBlank() || q.unitKey == item.unitKey) &&
                    q.lessonKey == item.lessonKey &&
                    q.conceptTag.trim().equals(item.conceptTag.trim(), ignoreCase = true)
            } ?: questions.firstOrNull { q ->
                !item.bookKey.isNullOrBlank() &&
                    !item.lessonKey.isNullOrBlank() &&
                    q.bookKey == item.bookKey &&
                    (item.unitKey.isNullOrBlank() || q.unitKey == item.unitKey) &&
                    q.lessonKey == item.lessonKey
            } ?: questions.firstOrNull { q ->
                q.conceptTag.trim().equals(item.conceptTag.trim(), ignoreCase = true) &&
                    (item.lessonKey.isNullOrBlank() || q.lessonKey == item.lessonKey)
            } ?: questions.firstOrNull { q ->
                q.conceptTag.trim().equals(item.conceptTag.trim(), ignoreCase = true)
            }
            val matchedBook = item.bookKey?.takeIf { it.isNotBlank() }?.let { bookByKey[it] }
                ?: matchedQ?.bookKey?.let { bookByKey[it] }
                ?: item.bookTitle?.trim()?.let { bookByTitle[it] }
            val canonicalSubject = matchedBook?.let {
                SubjectCatalogNormalizer.canonicalSubjectId(it, subjectNamesByKey)
            }
            val bookHierarchy = matchedBook?.let {
                CurriculumDisplayFormatter.bookHierarchySubtitle(it, subjectNamesByKey, componentsBySubject)
            }
            val breadcrumb = listOfNotNull(
                bookHierarchy?.takeIf { it.isNotBlank() },
                item.bookTitle?.takeIf { it.isNotBlank() },
                item.lessonTitle?.takeIf { it.isNotBlank() }
            ).distinct().joinToString(" • ").takeIf { it.isNotBlank() }
            EnrichedConceptEntry(
                summary = item,
                canonicalSubjectId = canonicalSubject,
                hierarchyBreadcrumb = breadcrumb
            )
        }
    }

    val uncategorizedConceptsCount = remember(enrichedConcepts) {
        enrichedConcepts.count { it.canonicalSubjectId.isNullOrBlank() }
    }

    val subjectFilteredConcepts = remember(enrichedConcepts, selectedSubjectKey) {
        when {
            selectedSubjectKey.isBlank() -> enrichedConcepts
            selectedSubjectKey == "__UNCATEGORIZED__" -> enrichedConcepts.filter { it.canonicalSubjectId.isNullOrBlank() }
            else -> enrichedConcepts.filter { entry ->
                entry.canonicalSubjectId?.equals(selectedSubjectKey, ignoreCase = true) == true
            }
        }
    }

    val weakConcepts = remember(subjectFilteredConcepts) {
        subjectFilteredConcepts.filter {
            it.summary.status == MasteryStatus.NEEDS_REINFORCEMENT ||
                (it.summary.attemptsCount > 0 && it.summary.accuracyPercent < 75)
        }
    }
    val masteredConcepts = remember(subjectFilteredConcepts) {
        subjectFilteredConcepts.filter {
            it.summary.status == MasteryStatus.MASTERED ||
                (it.summary.attemptsCount > 0 && it.summary.accuracyPercent >= 75)
        }
    }
    val unseenConcepts = remember(subjectFilteredConcepts) {
        subjectFilteredConcepts.filter {
            it.summary.status == MasteryStatus.UNSEEN || it.summary.attemptsCount == 0
        }
    }

    val visibleConcepts = remember(subjectFilteredConcepts, weakConcepts, masteredConcepts, unseenConcepts, filterMode) {
        when (filterMode) {
            ConceptFilterMode.ALL -> subjectFilteredConcepts.sortedWith(
                compareByDescending<EnrichedConceptEntry> { it.summary.status == MasteryStatus.NEEDS_REINFORCEMENT }
                    .thenBy { it.summary.attemptsCount == 0 }
                    .thenBy { it.summary.accuracyPercent }
            )
            ConceptFilterMode.NEEDS_REVIEW -> weakConcepts.sortedBy { it.summary.accuracyPercent }
            ConceptFilterMode.MASTERED -> masteredConcepts.sortedByDescending { it.summary.accuracyPercent }
            ConceptFilterMode.UNSEEN -> unseenConcepts.sortedBy { it.summary.conceptTag }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 1040.dp)
                .fillMaxSize()
                .testTag("learner_mastery_scroll"),
            contentPadding = PaddingValues(start = 15.dp, end = 15.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "mastery_hero") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = EduGreenDark
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        com.example.ui.theme.EduSlateDark,
                                        EduGreenDark,
                                        EduPurple.copy(alpha = 0.88f)
                                    )
                                )
                            )
                    ) {
                        com.example.ui.components.EduTechnicalHeroBackdrop(
                            modifier = Modifier.matchParentSize(),
                            gridColor = EduWhite.copy(alpha = 0.055f),
                            arcColor = com.example.ui.theme.EduTealGlow.copy(alpha = 0.16f)
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = EduWhite.copy(alpha = 0.18f),
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoGraph,
                                        contentDescription = null,
                                        tint = EduYellow,
                                        modifier = Modifier.padding(9.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "رحلة الإتقان والتقييم الذاتي",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = EduWhite
                                    )
                                    Text(
                                        text = activeLearner.displayName.takeIf { it.isNotBlank() }?.let { "مسار الطالب: $it" }
                                            ?: "تتبع مفاهيمك وتعزيز نقاط القوة",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EduHeroKicker
                                    )
                                }
                            }

                            Text(
                                text = when {
                                    latestAccuracy == null -> "واصل حل الاختبارات والأنشطة التفاعلية لبدء بناء خريطة إتقان مفاهيمك."
                                    latestAccuracy >= 85 -> "أداؤك متميز! حافظ على هذا المستوى بالمراجعة المتباعدة للمفاهيم."
                                    latestAccuracy >= 65 -> "تقدمك ثابت وواضح. جلسات التقوية القصيرة سترفع دقة مفاهيمك سريعاً."
                                    else -> "كل محاولة تقرّبك من الإتقان. ابدأ بالمفاهيم ذات الأولوية خطوة بخطوة."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = EduHeroSub
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MasteryHeroMetricTile(
                                    value = latestAccuracy?.let { "$it%" } ?: "—",
                                    label = "أحدث دقة",
                                    accent = EduYellow,
                                    modifier = Modifier.weight(1f)
                                )
                                MasteryHeroMetricTile(
                                    value = if (learningProgressReport.eligibleConceptsCount > 0) "$stableCount" else "${masteredConcepts.size}",
                                    label = if (learningProgressReport.eligibleConceptsCount > 0) "مفاهيم مستقرة" else "مفاهيم متقنة",
                                    accent = EduHeroKicker,
                                    modifier = Modifier.weight(1f)
                                )
                                MasteryHeroMetricTile(
                                    value = "$totalPoints",
                                    label = "نقاط XP",
                                    accent = EduWhite,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            item(key = "mastery_next_step_card") {
                EduPanel(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = EduMint.copy(alpha = 0.45f),
                    borderColor = EduGreen.copy(alpha = 0.55f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Psychology,
                            contentDescription = null,
                            tint = EduGreenDark,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "خطوتك القادمة للتقوية",
                                style = MaterialTheme.typography.titleMedium,
                                color = EduInk
                            )
                            Text(
                                text = if (weakConcepts.isNotEmpty()) {
                                    "لديك ${weakConcepts.size} مفهوم يحتاج مراجعة مركزة؛ ابدأ جلسة قصيرة الآن لتعزيز التذكر."
                                } else {
                                    "المراجعة القصيرة المنتظمة تساعدك على تثبيت المعلومات واستخدامها في أسئلة جديدة."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = EduMuted
                            )
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MasteryMiniStatPill(
                            icon = Icons.Rounded.Quiz,
                            text = "أسئلة متاحة: $reviewedQuestionsCount"
                        )
                        MasteryMiniStatPill(
                            icon = Icons.Rounded.Bolt,
                            text = "أسئلة مُجابة: $attemptedQuestionsCount"
                        )
                    }
                    EduYellowButton(
                        text = if (weakConcepts.isNotEmpty()) "ابدأ جلسة تقوية مركزة" else "ابدأ جلسة مراجعة عامة",
                        icon = Icons.Rounded.Psychology,
                        enabled = reviewedQuestionsCount > 0,
                        onClick = { onLaunchReinforcement(weakConcepts.firstOrNull()?.summary?.conceptTag) },
                        testTag = "learner_start_reinforcement_button"
                    )
                    if (reviewedQuestionsCount == 0) {
                        Text(
                            text = "ستتوفر جلسات المراجعة بمجرد اعتماد أسئلة التقييم للدروس.",
                            style = MaterialTheme.typography.bodySmall,
                            color = EduMuted
                        )
                    }
                }
            }

            if (assessments.isNotEmpty() && questionsById.isNotEmpty()) {
                item(key = "mastery_assessments_section") {
                    StudentPublishedAssessmentsCard(
                        assessments = assessments,
                        attempts = assessmentAttempts,
                        allQuestionsById = questionsById,
                        onStartAssessment = { activeTimedAssessment = it },
                        testTagPrefix = "mastery"
                    )
                }
            }

            item(key = "mastery_concepts_header") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                                contentDescription = null,
                                tint = EduPurple,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "تحليل إتقان المفاهيم (${subjectFilteredConcepts.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = EduInk
                            )
                        }
                    }

                    if (subjects.size > 1 || uncategorizedConceptsCount > 0) {
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("mastery_subject_filter_strip"),
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            item(key = "mastery_sub_all") {
                                EduPill(
                                    text = "كل المواد (${enrichedConcepts.size})",
                                    active = selectedSubjectKey.isBlank(),
                                    onClick = { selectedSubjectKey = "" },
                                    testTag = "mastery_subject_filter_all"
                                )
                            }
                            items(
                                items = subjects,
                                key = { "mastery_sub_${it.canonicalKey}" }
                            ) { sub ->
                                val active = selectedSubjectKey.equals(sub.canonicalKey, ignoreCase = true)
                                val countForSub = enrichedConcepts.count {
                                    it.canonicalSubjectId?.equals(sub.canonicalKey, ignoreCase = true) == true
                                }
                                EduPill(
                                    text = "${sub.displayName} ($countForSub)",
                                    active = active,
                                    onClick = { selectedSubjectKey = if (active) "" else sub.canonicalKey },
                                    testTag = "mastery_subject_filter_${sub.canonicalKey}"
                                )
                            }
                            if (uncategorizedConceptsCount > 0) {
                                item(key = "mastery_sub_uncategorized") {
                                    val active = selectedSubjectKey == "__UNCATEGORIZED__"
                                    EduPill(
                                        text = "غير مصنّفة بمادة ($uncategorizedConceptsCount)",
                                        active = active,
                                        onClick = { selectedSubjectKey = if (active) "" else "__UNCATEGORIZED__" },
                                        testTag = "mastery_subject_filter_uncategorized"
                                    )
                                }
                            }
                        }
                    }

                    if (subjectFilteredConcepts.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            EduPill(
                                text = "${ConceptFilterMode.ALL.labelAr} (${subjectFilteredConcepts.size})",
                                active = filterMode == ConceptFilterMode.ALL,
                                onClick = { filterMode = ConceptFilterMode.ALL },
                                testTag = "mastery_filter_all"
                            )
                            EduPill(
                                text = "${ConceptFilterMode.NEEDS_REVIEW.labelAr} (${weakConcepts.size})",
                                active = filterMode == ConceptFilterMode.NEEDS_REVIEW,
                                onClick = { filterMode = ConceptFilterMode.NEEDS_REVIEW },
                                testTag = "mastery_filter_weak"
                            )
                            EduPill(
                                text = "${ConceptFilterMode.MASTERED.labelAr} (${masteredConcepts.size})",
                                active = filterMode == ConceptFilterMode.MASTERED,
                                onClick = { filterMode = ConceptFilterMode.MASTERED },
                                testTag = "mastery_filter_mastered"
                            )
                            if (unseenConcepts.isNotEmpty() || filterMode == ConceptFilterMode.UNSEEN) {
                                EduPill(
                                    text = "${ConceptFilterMode.UNSEEN.labelAr} (${unseenConcepts.size})",
                                    active = filterMode == ConceptFilterMode.UNSEEN,
                                    onClick = { filterMode = ConceptFilterMode.UNSEEN },
                                    testTag = "mastery_filter_unseen"
                                )
                            }
                        }
                    }
                }
            }

            if (visibleConcepts.isEmpty()) {
                item(key = "mastery_concepts_empty") {
                    EduPanel(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = EduWhite
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = EduLilac,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.School,
                                    contentDescription = null,
                                    tint = EduPurple,
                                    modifier = Modifier.padding(9.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (enrichedConcepts.isEmpty()) "لا توجد قياسات مفاهيم مسجّلة بعد" else "لا توجد مفاهيم ضمن هذا التصنيف",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = EduInk
                                )
                                Text(
                                    text = if (enrichedConcepts.isEmpty()) {
                                        "عند حل اختبارات الدروس ستظهر هنا نسبة إتقان كل مفهوم وفرص التقوية المخصصة لك."
                                    } else {
                                        "اختر مادة أو تصنيفاً آخر لعرض بقية المفاهيم."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EduMuted
                                )
                            }
                        }
                    }
                }
            } else {
                itemsIndexed(
                    items = visibleConcepts,
                    key = { idx, item -> "concept_${idx}_${item.summary.lessonKey.orEmpty()}_${item.summary.conceptTag}" }
                ) { _, entry ->
                    ConceptMasteryRowCard(
                        concept = entry.summary,
                        hierarchyBreadcrumb = entry.hierarchyBreadcrumb,
                        canPractice = reviewedQuestionsCount > 0,
                        onPracticeConcept = { onLaunchReinforcement(entry.summary.conceptTag) }
                    )
                }
            }
        }

        activeTimedAssessment?.let { asm ->
            AssessmentLaunchGuardAndRunner(
                assessment = asm,
                allQuestions = questions,
                questionStats = questionStats,
                onDismiss = { activeTimedAssessment = null },
                onRecordAssessmentAttempt = onRecordAssessmentAttempt
            )
        }
    }
}

@Composable
private fun MasteryHeroMetricTile(
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = EduWhite.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, EduWhite.copy(alpha = 0.22f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accent,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = EduHeroSub
            )
        }
    }
}

@Composable
private fun MasteryMiniStatPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = EduWhite,
        border = BorderStroke(1.dp, EduLine)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = EduGreenDark, modifier = Modifier.size(14.dp))
            Text(text = text, style = MaterialTheme.typography.labelSmall, color = EduInk)
        }
    }
}

@Composable
private fun ConceptMasteryRowCard(
    concept: ConceptMasterySummary,
    hierarchyBreadcrumb: String?,
    canPractice: Boolean,
    onPracticeConcept: () -> Unit
) {
    val isUnseen = concept.status == MasteryStatus.UNSEEN || concept.attemptsCount == 0
    val needsHelp = !isUnseen && (concept.status == MasteryStatus.NEEDS_REINFORCEMENT || concept.accuracyPercent < 75)
    val statusColor = when {
        isUnseen -> EduMuted
        concept.accuracyPercent >= 80 -> EduGreenDark
        concept.accuracyPercent >= 55 -> EduOrange
        else -> EduRed
    }
    val statusBg = when {
        isUnseen -> EduBg
        concept.accuracyPercent >= 80 -> EduMint
        concept.accuracyPercent >= 55 -> EduOrange.copy(alpha = 0.16f)
        else -> EduRed.copy(alpha = 0.14f)
    }

    EduPanel(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mastery_concept_card_${concept.conceptTag}"),
        borderColor = if (needsHelp) EduOrange.copy(alpha = 0.45f) else EduLine,
        accentColor = statusColor
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = concept.conceptTag,
                    style = MaterialTheme.typography.titleSmall,
                    color = EduInk
                )
                val subtitle = listOfNotNull(
                    hierarchyBreadcrumb,
                    if (concept.attemptsCount > 0) "${concept.correctCount}/${concept.attemptsCount} محاولة صحيحة" else "${concept.questionsCount} سؤال متاح"
                ).joinToString(" • ")
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = EduMuted
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = statusBg
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (!needsHelp && !isUnseen) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = if (isUnseen) "لم يُختبَر" else "${concept.accuracyPercent}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = statusColor,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        LinearProgressIndicator(
            progress = { if (isUnseen) 0f else (concept.accuracyPercent / 100f).coerceIn(0f, 1f) },
            color = statusColor,
            trackColor = EduBg,
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(8.dp))
        )

        if ((needsHelp || isUnseen) && canPractice) {
            OutlinedButton(
                onClick = onPracticeConcept,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, EduPurple),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = EduPurple),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Psychology,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isUnseen) "ابدأ التدريب على هذا المفهوم" else "تدريب سريع على هذا المفهوم",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
