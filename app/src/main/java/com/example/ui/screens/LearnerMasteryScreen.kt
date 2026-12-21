package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ConceptEntity
import com.example.data.local.QuestionConceptEntity
import com.example.data.repository.ConceptMasteryEngine
import com.example.data.repository.StudentQuestionFeedbackRecord
import com.example.domain.curriculum.CurriculumDisplayFormatter
import com.example.domain.curriculum.SubjectCatalogNormalizer
import com.example.domain.progress.LearningProgressCalculator
import com.example.domain.quiz.LessonQuizSourcePolicy
import com.example.model.AssessmentAttemptRecord
import com.example.model.AssessmentRecord
import com.example.model.BookProgressSummary
import com.example.model.ConceptMasterySummary
import com.example.model.ImportedWorkspace
import com.example.model.LearnerProfile
import com.example.model.LearningProgressReport
import com.example.model.LessonRef
import com.example.model.MasteryStatus
import com.example.model.QuestionAttemptRecord
import com.example.model.QuestionItem
import com.example.model.QuestionMasteryStats
import com.example.model.StudentAssessmentsTab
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
import com.example.ui.theme.EduSecurityBg
import com.example.ui.theme.EduSecurityText
import com.example.ui.theme.EduWhite
import com.example.ui.theme.EduYellow

private enum class ConceptFilterMode(val labelAr: String) {
    ALL("الكل"),
    NEEDS_REVIEW("يحتاج تقوية"),
    MASTERED("متقن"),
    UNSEEN("لم يُختبَر")
}

private enum class AssessmentFilterMode(val labelAr: String) {
    ALL("الكل"),
    PENDING("بانتظار الإنجاز"),
    PASSED("مجتاز")
}

private data class EnrichedConceptEntry(
    val summary: ConceptMasterySummary,
    val canonicalSubjectId: String?,
    val hierarchyBreadcrumb: String?,
    val matchedLesson: LessonRef?
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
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
    gradedFeedback: List<StudentQuestionFeedbackRecord> = emptyList(),
    bookProgress: List<BookProgressSummary> = emptyList(),
    questionAttempts: List<QuestionAttemptRecord> = emptyList(),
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
    selectedTab: StudentAssessmentsTab = StudentAssessmentsTab.ASSESSMENTS,
    onSelectTab: (StudentAssessmentsTab) -> Unit = {},
    onOpenLessonInContent: (LessonRef) -> Unit = {},
    onExportLearningReport: () -> Unit = {},
    onOpenGlobalSearch: (() -> Unit)? = null,
    onGenerateConceptRemediation: ((String?, com.example.model.TaskType) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var localTabName by rememberSaveable(selectedTab) { mutableStateOf(selectedTab.name) }
    val activeTab = remember(localTabName, selectedTab) {
        runCatching { StudentAssessmentsTab.valueOf(localTabName) }.getOrDefault(selectedTab)
    }
    fun selectTab(tab: StudentAssessmentsTab) {
        localTabName = tab.name
        onSelectTab(tab)
    }

    var assessmentFilterName by rememberSaveable { mutableStateOf(AssessmentFilterMode.ALL.name) }
    val assessmentFilter = remember(assessmentFilterName) {
        runCatching { AssessmentFilterMode.valueOf(assessmentFilterName) }.getOrDefault(AssessmentFilterMode.ALL)
    }
    fun setAssessmentFilter(mode: AssessmentFilterMode) {
        assessmentFilterName = mode.name
    }

    var filterModeName by rememberSaveable { mutableStateOf(ConceptFilterMode.ALL.name) }
    val filterMode = remember(filterModeName) {
        runCatching { ConceptFilterMode.valueOf(filterModeName) }.getOrDefault(ConceptFilterMode.ALL)
    }
    fun setFilterMode(mode: ConceptFilterMode) {
        filterModeName = mode.name
    }
    var selectedSubjectKey by rememberSaveable { mutableStateOf("") }
    var activeTimedAssessment by remember { mutableStateOf<AssessmentRecord?>(null) }

    val stableCount = learningProgressReport.stableConceptsCount
    val latestAccuracy = learningProgressReport.latestAccuracyPercent
    val reviewedQuestionsCount = remember(questions) { questions.count { it.reviewed && !it.id.startsWith("q-int-") } }
    val attemptedQuestionsCount = remember(questionStats) {
        questionStats.values.count { it.attemptsCount > 0 }
    }
    val feedbackNotes = remember(gradedFeedback) {
        gradedFeedback.filter { it.feedback.isNotBlank() }
    }
    val questionsById = remember(questions) { questions.associateBy { it.id } }
    val books = remember(workspace) { workspace?.books.orEmpty() }
    val lessons = remember(workspace) { workspace?.lessons.orEmpty() }
    val lessonByBookUnitLesson = remember(lessons) {
        lessons.associateBy { Triple(it.bookKey, it.unitKey, it.lessonKey) }
    }
    val lessonByBookLesson = remember(lessons) {
        lessons.associateBy { it.bookKey to it.lessonKey }
    }
    val lessonByKey = remember(lessons) {
        lessons.associateBy { it.lessonKey }
    }
    val bookByKey = remember(books) { books.associateBy { it.bookKey } }
    val bookByTitle = remember(books) { books.associateBy { it.title.trim() } }
    val subjects = remember(books, subjectNamesByKey) {
        SubjectCatalogNormalizer.deduplicateSubjects(books, subjectNamesByKey)
    }

    val launchableAssessments = remember(assessments, questionsById) {
        if (questionsById.isEmpty()) emptyList() else {
            assessments.filter { asm ->
                LessonQuizSourcePolicy.validateAssessmentForLaunch(asm, questionsById).isValid
            }
        }
    }
    val passedAssessmentIds = remember(assessmentAttempts) {
        assessmentAttempts.filter { it.passed }.map { it.assessmentId }.toSet()
    }
    val passedAssessmentsCount = remember(launchableAssessments, passedAssessmentIds) {
        launchableAssessments.count { it.id in passedAssessmentIds }
    }
    val filteredAssessments = remember(launchableAssessments, passedAssessmentIds, assessmentFilter) {
        when (assessmentFilter) {
            AssessmentFilterMode.ALL -> launchableAssessments
            AssessmentFilterMode.PENDING -> launchableAssessments.filter { it.id !in passedAssessmentIds }
            AssessmentFilterMode.PASSED -> launchableAssessments.filter { it.id in passedAssessmentIds }
        }
    }
    val sortedAttempts = remember(assessmentAttempts) {
        assessmentAttempts.sortedByDescending { it.completedAt }
    }
    val assessmentsById = remember(assessments) {
        assessments.associateBy { it.id }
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
        val byBookLessonTag = HashMap<Triple<String, String, String>, QuestionItem>(questions.size)
        val byBookLesson = HashMap<Pair<String, String>, QuestionItem>(questions.size)
        val byLessonTag = HashMap<Pair<String, String>, QuestionItem>(questions.size)
        val byTag = HashMap<String, QuestionItem>(questions.size)
        val byBookUnitLessonTag = HashMap<String, QuestionItem>(questions.size)
        val byBookUnitLesson = HashMap<String, QuestionItem>(questions.size)
        questions.forEach { q ->
            val normTag = q.conceptTag.trim().lowercase()
            val bltKey = Triple(q.bookKey, q.lessonKey, normTag)
            val blKey = q.bookKey to q.lessonKey
            val ltKey = q.lessonKey to normTag
            val bultKey = "${q.bookKey}|${q.unitKey}|${q.lessonKey}|$normTag"
            val bulKey = "${q.bookKey}|${q.unitKey}|${q.lessonKey}"
            if (bltKey !in byBookLessonTag) byBookLessonTag[bltKey] = q
            if (blKey !in byBookLesson) byBookLesson[blKey] = q
            if (ltKey !in byLessonTag) byLessonTag[ltKey] = q
            if (normTag !in byTag) byTag[normTag] = q
            if (bultKey !in byBookUnitLessonTag) byBookUnitLessonTag[bultKey] = q
            if (bulKey !in byBookUnitLesson) byBookUnitLesson[bulKey] = q
        }
        mergedConcepts.map { item ->
            val normTag = item.conceptTag.trim().lowercase()
            val bk = item.bookKey.orEmpty()
            val uk = item.unitKey.orEmpty()
            val lk = item.lessonKey.orEmpty()
            val matchedQ = when {
                bk.isNotBlank() && lk.isNotBlank() && uk.isNotBlank() ->
                    byBookUnitLessonTag["$bk|$uk|$lk|$normTag"]
                        ?: byBookUnitLesson["$bk|$uk|$lk"]
                        ?: byLessonTag[lk to normTag]
                        ?: byTag[normTag]
                bk.isNotBlank() && lk.isNotBlank() ->
                    byBookLessonTag[Triple(bk, lk, normTag)]
                        ?: byBookLesson[bk to lk]
                        ?: byLessonTag[lk to normTag]
                        ?: byTag[normTag]
                lk.isNotBlank() ->
                    byLessonTag[lk to normTag] ?: byTag[normTag]
                else -> byTag[normTag]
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
            val matchedLesson = when {
                bk.isNotBlank() && uk.isNotBlank() && lk.isNotBlank() ->
                    lessonByBookUnitLesson[Triple(bk, uk, lk)] ?: lessonByBookLesson[bk to lk] ?: lessonByKey[lk]
                bk.isNotBlank() && lk.isNotBlank() ->
                    lessonByBookLesson[bk to lk] ?: lessonByKey[lk]
                lk.isNotBlank() -> lessonByKey[lk]
                matchedQ != null ->
                    lessonByBookUnitLesson[Triple(matchedQ.bookKey, matchedQ.unitKey, matchedQ.lessonKey)]
                        ?: lessonByBookLesson[matchedQ.bookKey to matchedQ.lessonKey]
                        ?: lessonByKey[matchedQ.lessonKey]
                else -> null
            }
            EnrichedConceptEntry(
                summary = item,
                canonicalSubjectId = canonicalSubject,
                hierarchyBreadcrumb = breadcrumb,
                matchedLesson = matchedLesson
            )
        }
    }

    val conceptCountsBySubject = remember(enrichedConcepts) {
        enrichedConcepts
            .mapNotNull { it.canonicalSubjectId?.lowercase() }
            .groupingBy { it }
            .eachCount()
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
        subjectFilteredConcepts.filter { it.summary.status == MasteryStatus.NEEDS_REINFORCEMENT }
    }
    val masteredConcepts = remember(subjectFilteredConcepts) {
        subjectFilteredConcepts.filter { it.summary.status == MasteryStatus.MASTERED }
    }
    val unseenConcepts = remember(subjectFilteredConcepts) {
        subjectFilteredConcepts.filter {
            it.summary.status == MasteryStatus.UNSEEN || it.summary.attemptsCount == 0
        }
    }

    val learnerSubjectMetrics = remember(bookProgress, enrichedConcepts, questionsById, questionAttempts, subjectNamesByKey) {
        if (bookProgress.isEmpty()) emptyList() else {
            val attemptsByBook = questionAttempts
                .filterNot { ConceptMasteryEngine.isStudioPreview(it.sourceMode) }
                .groupBy { questionsById[it.questionId]?.bookKey.orEmpty() }
            bookProgress.map { bp ->
                val canonicalId = SubjectCatalogNormalizer.canonicalSubjectId(bp.book, subjectNamesByKey)
                val bAttempts = attemptsByBook[bp.book.bookKey].orEmpty()
                val accuracy = if (bAttempts.isEmpty()) null else {
                    LearningProgressCalculator.calculateCompletionPercent(
                        bAttempts.count { it.isCorrect },
                        bAttempts.size
                    )
                }
                val scopedConcepts = enrichedConcepts.filter { entry ->
                    entry.summary.bookKey == bp.book.bookKey ||
                        (entry.summary.bookKey.isNullOrBlank() && entry.canonicalSubjectId.equals(canonicalId, ignoreCase = true))
                }
                LearnerSubjectMasteryMetric(
                    bookKey = bp.book.bookKey,
                    canonicalSubjectId = canonicalId,
                    title = bp.book.title,
                    completedLessons = bp.completedLessons,
                    totalLessons = bp.totalLessons,
                    completionPercent = bp.completionPercent,
                    quizAccuracyPercent = accuracy,
                    attemptsCount = bAttempts.size,
                    masteredCount = scopedConcepts.count { it.summary.status == MasteryStatus.MASTERED },
                    weakCount = scopedConcepts.count { it.summary.status == MasteryStatus.NEEDS_REINFORCEMENT }
                )
            }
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
    val stableConceptItems = remember(visibleConcepts) {
        val seen = HashMap<String, Int>(visibleConcepts.size)
        visibleConcepts.map { entry ->
            val base = "concept_${entry.summary.bookKey.orEmpty()}_${entry.summary.unitKey.orEmpty()}_${entry.summary.lessonKey.orEmpty()}_${entry.summary.conceptTag}"
            val dup = seen.getOrDefault(base, 0)
            seen[base] = dup + 1
            val key = if (dup == 0) base else "${base}_$dup"
            key to entry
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
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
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
                                if (onOpenGlobalSearch != null) {
                                    IconButton(
                                        onClick = onOpenGlobalSearch,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("mastery_global_search_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Search,
                                            contentDescription = "بحث شامل",
                                            tint = EduWhite,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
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

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    MasteryHeroMetricTile(
                                        value = if (launchableAssessments.isNotEmpty()) "$passedAssessmentsCount/${launchableAssessments.size}" else "0",
                                        label = "التقييمات المجتازة",
                                        accent = EduMint,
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
            }

            stickyHeader(key = "mastery_tabs_row") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = EduWhite,
                    shadowElevation = 2.dp,
                    border = BorderStroke(1.dp, EduLine),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mastery_tabs_row"),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val tabs = listOf(
                            Triple(
                                StudentAssessmentsTab.ASSESSMENTS,
                                "${StudentAssessmentsTab.ASSESSMENTS.labelAr} (${launchableAssessments.size})",
                                Icons.Rounded.Quiz to "mastery_tab_assessments"
                            ),
                            Triple(
                                StudentAssessmentsTab.CONCEPTS,
                                "${StudentAssessmentsTab.CONCEPTS.labelAr} (${weakConcepts.size})",
                                Icons.Rounded.Psychology to "mastery_tab_concepts"
                            ),
                            Triple(
                                StudentAssessmentsTab.RESULTS,
                                StudentAssessmentsTab.RESULTS.labelAr,
                                Icons.Rounded.AutoGraph to "mastery_tab_results"
                            )
                        )
                        items(items = tabs, key = { (tab, _, _) -> tab.name }) { (tab, label, iconAndTag) ->
                            val (icon, tag) = iconAndTag
                            val isSelected = activeTab == tab
                            val pillShape = RoundedCornerShape(12.dp)
                            Surface(
                                shape = pillShape,
                                color = if (isSelected) EduGreenDark else EduBg,
                                border = BorderStroke(1.dp, if (isSelected) EduGreenDark else EduLine),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(pillShape)
                                    .clickable { selectTab(tab) }
                                    .testTag(tag)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (isSelected) EduYellow else EduGreenDark,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isSelected) EduWhite else EduInk,
                                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            when (activeTab) {
                StudentAssessmentsTab.ASSESSMENTS -> {
                    if (launchableAssessments.isNotEmpty()) {
                        item(key = "assessments_filter_strip") {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val pendingCount = launchableAssessments.size - passedAssessmentsCount
                                EduPill(
                                    text = "${AssessmentFilterMode.ALL.labelAr} (${launchableAssessments.size})",
                                    active = assessmentFilter == AssessmentFilterMode.ALL,
                                    onClick = { setAssessmentFilter(AssessmentFilterMode.ALL) },
                                    testTag = "assessments_filter_all"
                                )
                                EduPill(
                                    text = "${AssessmentFilterMode.PENDING.labelAr} ($pendingCount)",
                                    active = assessmentFilter == AssessmentFilterMode.PENDING,
                                    onClick = { setAssessmentFilter(AssessmentFilterMode.PENDING) },
                                    testTag = "assessments_filter_pending"
                                )
                                EduPill(
                                    text = "${AssessmentFilterMode.PASSED.labelAr} ($passedAssessmentsCount)",
                                    active = assessmentFilter == AssessmentFilterMode.PASSED,
                                    onClick = { setAssessmentFilter(AssessmentFilterMode.PASSED) },
                                    testTag = "assessments_filter_passed"
                                )
                            }
                        }
                    }

                    if (filteredAssessments.isNotEmpty() && questionsById.isNotEmpty()) {
                        item(key = "mastery_assessments_section") {
                            StudentPublishedAssessmentsCard(
                                assessments = filteredAssessments,
                                attempts = assessmentAttempts,
                                allQuestionsById = questionsById,
                                onStartAssessment = { activeTimedAssessment = it },
                                testTagPrefix = "mastery"
                            )
                        }
                    } else {
                        item(key = "mastery_assessments_empty_card") {
                            EduPanel(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("mastery_assessments_empty_card"),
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
                                            imageVector = Icons.Rounded.Quiz,
                                            contentDescription = null,
                                            tint = EduPurple,
                                            modifier = Modifier.padding(9.dp)
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = if (launchableAssessments.isEmpty()) {
                                                "لا توجد اختبارات منشورة حالياً"
                                            } else {
                                                "لا توجد تقييمات ضمن هذا التصنيف"
                                            },
                                            style = MaterialTheme.typography.titleSmall,
                                            color = EduInk,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (launchableAssessments.isEmpty()) {
                                                "ستظهر هنا الاختبارات الدورية والشاملة فور نشرها من قِبل المعلم. يمكنك متابعة التقوية وتدريب المفاهيم في الأثناء."
                                            } else {
                                                "بدّل التصفية لعرض بقية التقييمات المتاحة."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = EduMuted
                                        )
                                    }
                                }
                                if (reviewedQuestionsCount > 0 || weakConcepts.isNotEmpty()) {
                                    OutlinedButton(
                                        onClick = { selectTab(StudentAssessmentsTab.CONCEPTS) },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, EduGreenDark),
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Rounded.Psychology, contentDescription = null, tint = EduGreenDark, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "الانتقال إلى التقوية والمفاهيم",
                                            color = EduGreenDark,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                StudentAssessmentsTab.CONCEPTS -> {
                    item(key = "mastery_next_step_card") {
                        EduPanel(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("mastery_next_step_card"),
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
                                        val countForSub = conceptCountsBySubject[sub.canonicalKey.lowercase()] ?: 0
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

                            if (learnerSubjectMetrics.isNotEmpty()) {
                                LearnerSubjectSummaryStrip(
                                    metrics = learnerSubjectMetrics,
                                    selectedSubjectKey = selectedSubjectKey,
                                    onSelectSubject = { subjectId ->
                                        selectedSubjectKey = if (selectedSubjectKey.equals(subjectId, ignoreCase = true)) "" else subjectId
                                    }
                                )
                            }

                            // Horizontal scroll row prevents orphan chip wrapping on compact screens
                            if (subjectFilteredConcepts.isNotEmpty()) {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    item(key = "filter_all") {
                                        EduPill(
                                            text = "${ConceptFilterMode.ALL.labelAr} (${subjectFilteredConcepts.size})",
                                            active = filterMode == ConceptFilterMode.ALL,
                                            onClick = { setFilterMode(ConceptFilterMode.ALL) },
                                            testTag = "mastery_filter_all"
                                        )
                                    }
                                    item(key = "filter_weak") {
                                        EduPill(
                                            text = "${ConceptFilterMode.NEEDS_REVIEW.labelAr} (${weakConcepts.size})",
                                            active = filterMode == ConceptFilterMode.NEEDS_REVIEW,
                                            onClick = { setFilterMode(ConceptFilterMode.NEEDS_REVIEW) },
                                            testTag = "mastery_filter_weak"
                                        )
                                    }
                                    item(key = "filter_mastered") {
                                        EduPill(
                                            text = "${ConceptFilterMode.MASTERED.labelAr} (${masteredConcepts.size})",
                                            active = filterMode == ConceptFilterMode.MASTERED,
                                            onClick = { setFilterMode(ConceptFilterMode.MASTERED) },
                                            testTag = "mastery_filter_mastered"
                                        )
                                    }
                                    if (unseenConcepts.isNotEmpty() || filterMode == ConceptFilterMode.UNSEEN) {
                                        item(key = "filter_unseen") {
                                            EduPill(
                                                text = "${ConceptFilterMode.UNSEEN.labelAr} (${unseenConcepts.size})",
                                                active = filterMode == ConceptFilterMode.UNSEEN,
                                                onClick = { setFilterMode(ConceptFilterMode.UNSEEN) },
                                                testTag = "mastery_filter_unseen"
                                            )
                                        }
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
                        items(
                            items = stableConceptItems,
                            key = { (stableKey, _) -> stableKey }
                        ) { (_, entry) ->
                            ConceptMasteryRowCard(
                                concept = entry.summary,
                                hierarchyBreadcrumb = entry.hierarchyBreadcrumb,
                                canPractice = reviewedQuestionsCount > 0,
                                matchedLesson = entry.matchedLesson,
                                onPracticeConcept = { onLaunchReinforcement(entry.summary.conceptTag) },
                                onOpenLesson = entry.matchedLesson?.let { target -> { onOpenLessonInContent(target) } },
                                onGenerateRemediation = onGenerateConceptRemediation?.let { callback ->
                                    { callback(entry.summary.conceptTag, com.example.model.TaskType.REMEDIATION) }
                                }
                            )
                        }
                    }
                }

                StudentAssessmentsTab.RESULTS -> {
                    item(key = "mastery_results_report") {
                        LearningProgressReportCard(
                            report = learningProgressReport,
                            isLearner = true,
                            learnerName = activeLearner.displayName,
                            onExport = onExportLearningReport
                        )
                    }

                    if (feedbackNotes.isNotEmpty()) {
                        item(key = "mastery_teacher_feedback_card") {
                            TeacherFeedbackHighlightsCard(feedbackNotes = feedbackNotes)
                        }
                    }

                    item(key = "mastery_attempts_history_card") {
                        AssessmentAttemptsHistoryCard(
                            attempts = sortedAttempts,
                            assessmentsById = assessmentsById
                        )
                    }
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

private data class LearnerSubjectMasteryMetric(
    val bookKey: String,
    val canonicalSubjectId: String,
    val title: String,
    val completedLessons: Int,
    val totalLessons: Int,
    val completionPercent: Int,
    val quizAccuracyPercent: Int?,
    val attemptsCount: Int,
    val masteredCount: Int,
    val weakCount: Int
)

@Composable
private fun LearnerSubjectSummaryStrip(
    metrics: List<LearnerSubjectMasteryMetric>,
    selectedSubjectKey: String,
    onSelectSubject: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("learner_subject_summary_strip"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "تقدّمك حسب المادة",
            style = MaterialTheme.typography.labelLarge,
            color = EduInk,
            fontWeight = FontWeight.Bold
        )
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(metrics, key = { "subj_metric_${it.bookKey}" }) { item ->
                val active = selectedSubjectKey.equals(item.canonicalSubjectId, ignoreCase = true)
                val accent = when {
                    item.weakCount > 0 || (item.quizAccuracyPercent != null && item.quizAccuracyPercent < 65) -> EduOrange
                    item.completionPercent >= 80 -> EduGreenDark
                    else -> EduPurple
                }
                Surface(
                    onClick = { onSelectSubject(item.canonicalSubjectId) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (active) accent.copy(alpha = 0.12f) else EduBg,
                    border = BorderStroke(if (active) 1.5.dp else 1.dp, if (active) accent else EduLine),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("learner_subject_summary_card_${item.bookKey}")
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(min = 172.dp, max = 230.dp)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = EduInk,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${item.completionPercent}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = accent,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (item.completionPercent / 100f).coerceIn(0f, 1f) },
                            color = accent,
                            trackColor = EduWhite,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                        Text(
                            text = buildString {
                                append("${item.completedLessons}/${item.totalLessons} درس")
                                item.quizAccuracyPercent?.let { append(" • دقة $it%") }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = EduMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "متقنة: ${item.masteredCount} • تقوية: ${item.weakCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (item.weakCount > 0) EduOrange else EduGreenDark,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConceptMasteryRowCard(
    concept: ConceptMasterySummary,
    hierarchyBreadcrumb: String?,
    canPractice: Boolean,
    matchedLesson: LessonRef? = null,
    onPracticeConcept: () -> Unit,
    onOpenLesson: (() -> Unit)? = null,
    onGenerateRemediation: (() -> Unit)? = null
) {
    val isUnseen = concept.status == MasteryStatus.UNSEEN || concept.attemptsCount == 0
    val needsHelp = !isUnseen && concept.status == MasteryStatus.NEEDS_REINFORCEMENT
    val statusColor = when {
        isUnseen -> EduMuted
        !needsHelp -> EduGreenDark
        concept.accuracyPercent >= 55 -> EduOrange
        else -> EduRed
    }
    val statusBg = when {
        isUnseen -> EduBg
        !needsHelp -> EduMint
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

        val animatedConceptProgress by animateFloatAsState(
            targetValue = if (isUnseen) 0f else (concept.accuracyPercent / 100f).coerceIn(0f, 1f),
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "concept_mastery_bar"
        )
        LinearProgressIndicator(
            progress = { animatedConceptProgress },
            color = statusColor,
            trackColor = EduBg,
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(8.dp))
        )

        val showPracticeAction = (needsHelp || isUnseen) && canPractice
        val showLessonAction = matchedLesson != null && onOpenLesson != null
        val showRemediationAction = needsHelp && onGenerateRemediation != null
        if (showPracticeAction || showLessonAction || showRemediationAction) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (showPracticeAction) {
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
                if (showRemediationAction) {
                    OutlinedButton(
                        onClick = onGenerateRemediation!!,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, EduOrange),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = EduOrange),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("mastery_remediate_concept_${concept.conceptTag}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "خطة تقوية ذكية",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (showLessonAction) {
                    OutlinedButton(
                        onClick = onOpenLesson!!,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, EduGreenDark),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = EduGreenDark),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("mastery_open_lesson_${concept.conceptTag}")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "فتح الدرس",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TeacherFeedbackHighlightsCard(
    feedbackNotes: List<StudentQuestionFeedbackRecord>
) {
    EduPanel(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mastery_teacher_feedback_card"),
        borderColor = EduGreen.copy(alpha = 0.45f),
        containerColor = EduWhite,
        accentColor = EduGreen
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.RateReview,
                contentDescription = null,
                tint = EduGreenDark,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "ملاحظات المعلم على إجاباتك (${feedbackNotes.size})",
                style = MaterialTheme.typography.titleMedium,
                color = EduInk,
                fontWeight = FontWeight.Bold
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            feedbackNotes.take(8).forEach { note ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EduMint.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, EduGreen.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = note.questionPrompt,
                                style = MaterialTheme.typography.labelMedium,
                                color = EduInk,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = EduWhite
                            ) {
                                Text(
                                    text = "${note.awardedPoints}/${note.maxPoints}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EduGreenDark,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = note.feedback,
                            style = MaterialTheme.typography.bodySmall,
                            color = EduGreenDark
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssessmentAttemptsHistoryCard(
    attempts: List<AssessmentAttemptRecord>,
    assessmentsById: Map<String, AssessmentRecord>
) {
    var showAll by rememberSaveable { mutableStateOf(false) }
    val visibleAttempts = remember(attempts, showAll) {
        if (showAll) attempts else attempts.take(5)
    }
    EduPanel(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mastery_attempts_history_card"),
        borderColor = EduLine,
        containerColor = EduWhite,
        accentColor = EduPurple
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.History,
                contentDescription = null,
                tint = EduPurple,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "سجل محاولات الاختبارات (${attempts.size})",
                style = MaterialTheme.typography.titleMedium,
                color = EduInk,
                fontWeight = FontWeight.Bold
            )
        }

        if (attempts.isEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Quiz,
                    contentDescription = null,
                    tint = EduMuted,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "لم تُسجَّل محاولات اختبارات موقوتة بعد. ستظهر هنا نتائجك التفصيلية فور إتمام أول اختبار.",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduMuted
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                visibleAttempts.forEach { attempt ->
                    val title = attempt.assessmentTitle.ifBlank {
                        assessmentsById[attempt.assessmentId]?.title ?: "تقييم"
                    }
                    val minutes = attempt.durationSeconds / 60
                    val seconds = attempt.durationSeconds % 60
                    val durationText = if (minutes > 0) "${minutes}د ${seconds}ث" else "${seconds}ث"
                    val isPendingReview = attempt.pendingReviewCount > 0 || attempt.gradingStatus == "PENDING_REVIEW"
                    val statusLabel = when {
                        isPendingReview -> "بانتظار مراجعة (${attempt.pendingReviewCount.coerceAtLeast(1)})"
                        attempt.passed -> "ناجح"
                        else -> "يحتاج إعادة"
                    }
                    val statusColor = when {
                        isPendingReview -> EduPurple
                        attempt.passed -> EduGreenDark
                        else -> EduSecurityText
                    }
                    val statusBg = when {
                        isPendingReview -> EduLilac
                        attempt.passed -> EduMint
                        else -> EduSecurityBg
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = EduBg,
                        border = BorderStroke(1.dp, EduLine),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mastery_attempt_row_${attempt.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = EduInk,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = statusBg
                                    ) {
                                        Text(
                                            text = statusLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = statusColor,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = "${attempt.correctCount}/${attempt.totalQuestions} صحيح • $durationText • +${attempt.earnedXp} XP",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EduMuted
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = statusBg
                            ) {
                                Text(
                                    text = "${attempt.scorePercent}%",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = statusColor,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
                if (attempts.size > 5) {
                    TextButton(
                        onClick = { showAll = !showAll },
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .minimumInteractiveComponentSize()
                            .testTag("mastery_attempts_toggle_all")
                    ) {
                        Text(
                            text = if (showAll) "عرض أحدث 15 محاولة فقط" else "عرض جميع المحاولات (${attempts.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = EduPurple,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
