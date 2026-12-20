package com.example.ui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AiGenerationService
import com.example.data.ai.PromptPrivacySanitizer
import com.example.data.ai.RemediationEvidenceBuilder
import com.example.data.ai.RemediationEvidenceSummary
import com.example.data.firebase.FirestoreSyncRepository
import com.example.data.local.BookEntity
import com.example.data.local.CurriculumCatalogSeedCallback
import com.example.data.local.DraftEntity
import com.example.data.local.EduMiniDatabase
import com.example.data.local.LessonEntity
import com.example.data.local.QuestionAttemptEntity
import com.example.data.local.QuestionEntity
import com.example.data.local.QuestionResponseEntity
import com.example.data.local.UserAccountEntity
import com.example.data.local.WorkspaceEntity
import com.example.data.local.WorkspaceUnitEntity
import com.example.data.packageimport.InteractivePackageImporter
import com.example.data.repository.EduMiniRepository
import com.example.data.repository.ResponseGradingStatus
import com.example.data.security.ProviderStorage
import com.example.data.workspace.PdfBookSplitter
import com.example.data.workspace.WorkspaceImporter
import com.example.model.AssessmentAttemptRecord
import com.example.model.AssessmentKind
import com.example.model.AssessmentRecord
import com.example.model.BookRef
import com.example.model.ConceptMasterySummary
import com.example.model.DraftRecord
import com.example.model.DraftStatus
import com.example.model.LearnerProfile
import com.example.model.LearningProgressReport
import com.example.model.LessonRef
import com.example.model.MasteryStatus
import com.example.model.QuestionAttemptRecord
import com.example.model.QuestionDifficulty
import com.example.model.QuestionItem
import com.example.model.QuestionSourceType
import com.example.model.QuestionType
import com.example.model.RepeatedMistakeSummary
import com.example.model.TaskType
import com.example.model.UserRole
import com.example.ui.components.StudentStudyDialog
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.EduMiniTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RemediationAndAuditFixesTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleLesson() = LessonRef(
        grade = "G07",
        rootPath = "/tmp/ws-rem-1",
        bookKey = "sci-g7",
        bookTitle = "العلوم",
        subjectKey = "SCI",
        unitKey = "U01",
        unitTitle = "المادة وتفاعلاتها",
        lessonKey = "L01",
        title = "الكثافة",
        partKey = "P01",
        workspaceId = "ws-rem-1",
        pdfPageStart = 10,
        pdfPageEnd = 15,
        sortOrder = 1
    )

    @Test
    fun promptPrivacySanitizerRedactsLearnerNamesAndPiiWhilePreservingCurriculumText() {
        val raw = """
            اسم الطالب: سارة المنصور
            ملاحظة: أخطأ خالد الشمري في حساب الكتلة = 250 جرام، والتركيز 15%.
            البريد: sara.mansour@school.edu والهاتف: +966501234567
            المادة: العلوم — الدرس: الكثافة
        """.trimIndent()

        val sanitized = PromptPrivacySanitizer.sanitize(
            value = raw,
            knownPersonNames = listOf("سارة المنصور", "خالد الشمري")
        )

        assertFalse(sanitized.contains("سارة"))
        assertFalse(sanitized.contains("المنصور"))
        assertFalse(sanitized.contains("خالد"))
        assertFalse(sanitized.contains("الشمري"))
        assertFalse(sanitized.contains("sara.mansour@school.edu"))
        assertFalse(sanitized.contains("966501234567"))
        assertTrue(sanitized.contains("[متعلم]"))
        assertTrue(sanitized.contains("[REDACTED_EMAIL]"))
        assertTrue(sanitized.contains("[REDACTED_PHONE]"))
        assertTrue(sanitized.contains("العلوم"))
        assertTrue(sanitized.contains("250"))
        assertTrue(sanitized.contains("15%"))
    }

    @Test
    fun remediationEvidenceBuilderUsesFinalizedAssessmentsAndGradedResponsesWithoutLeakingIds() {
        val lesson = sampleLesson()
        val q1 = QuestionItem(
            id = "q-dens-1",
            workspaceId = lesson.workspaceId,
            gradeKey = lesson.grade,
            bookKey = lesson.bookKey,
            unitKey = lesson.unitKey,
            lessonKey = lesson.lessonKey,
            lessonTitle = lesson.title,
            type = QuestionType.SHORT_ANSWER,
            conceptTag = "حساب الكثافة",
            prompt = "احسب كثافة جسم كتلته 20 جم وحجمه 4 سم3",
            options = emptyList(),
            correctAnswer = "5 جم/سم3",
            rationale = "الكثافة = الكتلة ÷ الحجم",
            difficulty = QuestionDifficulty.MEDIUM,
            sourceType = QuestionSourceType.AI_GENERATED,
            reviewed = true
        )
        val assessment = AssessmentRecord(
            id = "asm-1",
            workspaceId = lesson.workspaceId,
            title = "تقييم وحدة المادة",
            kind = AssessmentKind.DIAGNOSTIC,
            questionIds = listOf(q1.id),
            timeLimitMinutes = 15,
            passScorePercent = 70,
            createdAt = "2026-12-12T10:00:00Z"
        )
        val failedAttempt = AssessmentAttemptRecord(
            id = "att-1",
            assessmentId = assessment.id,
            assessmentTitle = assessment.title,
            workspaceId = lesson.workspaceId,
            correctCount = 2,
            totalQuestions = 5,
            scorePercent = 40,
            passed = false,
            durationSeconds = 320,
            earnedXp = 10,
            completedAt = "2026-12-12T10:15:00Z",
            gradingStatus = "FINALIZED"
        )
        val gradedResponse = QuestionResponseEntity(
            id = "resp-1",
            workspaceId = lesson.workspaceId,
            userId = "learner-secret-99",
            questionId = q1.id,
            attemptGroupId = "grp-1",
            assessmentAttemptId = failedAttempt.id,
            sourceMode = "assessment",
            responseText = "سارة المنصور كتبت: 20 × 4 = 80",
            conceptIdsSnapshotJson = "[]",
            conceptTagSnapshot = "حساب الكثافة",
            maxPoints = 2.0,
            gradingStatus = ResponseGradingStatus.GRADED_MANUAL.id,
            awardedPoints = 0.5,
            feedback = "الطالب خالد الشمري قسم بدلاً من الضرب أو خلط القانون",
            submittedAt = "2026-12-12T10:10:00Z",
            updatedAt = "2026-12-12T10:12:00Z"
        )
        val weakConcept = ConceptMasterySummary(
            conceptTag = "حساب الكثافة",
            bookKey = lesson.bookKey,
            unitKey = lesson.unitKey,
            lessonKey = lesson.lessonKey,
            questionsCount = 1,
            attemptsCount = 4,
            correctCount = 1,
            wrongCount = 3,
            accuracyPercent = 25,
            status = MasteryStatus.NEEDS_REINFORCEMENT
        )
        val report = LearningProgressReport(
            recurringMistakes = listOf(
                RepeatedMistakeSummary(
                    questionPrompt = q1.prompt,
                    conceptTag = "حساب الكثافة",
                    selectedAnswer = "80",
                    expectedAnswer = "5 جم/سم3",
                    occurrences = 3,
                    lastSeenAt = "2026-12-12T10:12:00Z"
                )
            )
        )

        val summary = RemediationEvidenceBuilder.build(
            lesson = lesson,
            lessonQuestions = listOf(q1),
            conceptSummaries = listOf(weakConcept),
            learningReport = report,
            assessments = listOf(assessment),
            assessmentAttempts = listOf(failedAttempt),
            questionResponses = listOf(gradedResponse),
            knownPersonNames = listOf("سارة المنصور", "خالد الشمري")
        )

        assertTrue(summary.hasEvidence)
        assertEquals(1, summary.weakConceptsCount)
        assertEquals(1, summary.assessmentsAnalyzedCount)
        assertEquals(1, summary.failedAssessmentsCount)
        assertEquals(1, summary.teacherFeedbackCount)
        assertEquals(1, summary.recurringMistakesCount)
        assertTrue(summary.promptSection.contains("حساب الكثافة"))
        assertTrue(summary.promptSection.contains("40%"))
        assertFalse(summary.promptSection.contains("learner-secret-99"))
        assertFalse(summary.promptSection.contains("سارة"))
        assertFalse(summary.promptSection.contains("خالد"))
    }

    @Test
    fun mainViewModelPublishDraftTransitionsRemediationDraftToPublished() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "publish-lifecycle-test-${System.nanoTime()}.db"
        val db = Room.databaseBuilder(context, EduMiniDatabase::class.java, dbName)
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()
        val repo = EduMiniRepository(
            dao = db.eduMiniDao(),
            providerStorage = ProviderStorage(context),
            workspaceImporter = WorkspaceImporter(context),
            aiGenerationService = AiGenerationService(),
            pdfBookSplitter = PdfBookSplitter(context),
            interactivePackageImporter = InteractivePackageImporter(context),
            appContext = context,
            roomDatabase = db,
            curriculumCatalogDao = db.curriculumCatalogDao()
        )
        try {
            val dao = db.eduMiniDao()
            dao.insertWorkspace(
                WorkspaceEntity(
                    workspaceId = "ws-pub",
                    gradeKey = "G07",
                    rootPath = "/tmp/ws-pub",
                    title = "الصف السابع",
                    filesCount = 1,
                    warningsJson = "[]",
                    importedAt = 100L
                )
            )
            dao.insertBooks(
                listOf(
                    BookEntity(
                        workspaceId = "ws-pub",
                        bookKey = "sci-g7",
                        editionKey = "2026",
                        title = "العلوم",
                        subjectKey = "SCI",
                        componentKey = null,
                        relativePath = "sci.pdf",
                        lessonsCount = 1
                    )
                )
            )
            dao.insertWorkspaceUnits(
                listOf(
                    WorkspaceUnitEntity(
                        workspaceId = "ws-pub",
                        bookKey = "sci-g7",
                        unitKey = "U01",
                        title = "الوحدة الأولى",
                        partKey = "P01",
                        sortOrder = 1,
                        sourceIndexPath = ""
                    )
                )
            )
            dao.insertLessons(
                listOf(
                    LessonEntity(
                        workspaceId = "ws-pub",
                        grade = "G07",
                        rootPath = "/tmp/ws-pub",
                        bookKey = "sci-g7",
                        bookTitle = "العلوم",
                        subjectKey = "SCI",
                        componentKey = null,
                        unitKey = "U01",
                        unitTitle = "الوحدة الأولى",
                        lessonKey = "L01",
                        title = "الكثافة",
                        partKey = "P01",
                        pageRange = null,
                        pdfPageStart = 1,
                        pdfPageEnd = 4,
                        sortOrder = 1
                    )
                )
            )
            dao.insertDraft(
                DraftEntity(
                    id = "rem-draft-1",
                    workspaceId = "ws-pub",
                    gradeKey = "G07",
                    bookKey = "sci-g7",
                    unitKey = "U01",
                    lessonKey = "L01",
                    task = TaskType.REMEDIATION.id,
                    title = "خطة تقوية الكثافة",
                    provider = "GEMINI",
                    model = "gemini-2.5-flash",
                    createdAt = "2026-12-12T00:00:00Z",
                    content = "شرح علاجي مبسط ومثال محلول خطوة بخطوة",
                    status = DraftStatus.DRAFT.id,
                    version = 1
                )
            )

            val vm = MainViewModel(
                repository = repo,
                firestoreSync = FirestoreSyncRepository(null),
                currentUserId = "admin-1",
                isCloudAuthenticated = false
            )
            vm.selectRole(UserRole.ADMIN)
            vm.selectWorkspace("ws-pub")
            vm.publishDraft("rem-draft-1")

            var attempts = 0
            while (dao.getDraftById("rem-draft-1")?.status != DraftStatus.PUBLISHED.id && attempts < 40) {
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                delay(25)
                attempts++
            }
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()

            assertEquals(DraftStatus.PUBLISHED.id, dao.getDraftById("rem-draft-1")?.status)
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun studioScreenShowsLifecycleBarAndRemediationEvidenceCardWithoutJargon() {
        val lesson = sampleLesson()
        var includeEvidence by mutableStateOf(true)
        val publishedIds = mutableListOf<String>()
        val draft = DraftRecord(
            id = "rem-draft-ui",
            workspaceId = lesson.workspaceId,
            grade = lesson.grade,
            bookKey = lesson.bookKey,
            unitKey = lesson.unitKey,
            lessonKey = lesson.lessonKey,
            task = TaskType.REMEDIATION,
            title = "خطة علاجية",
            provider = "GEMINI",
            model = "gemini-2.5-flash",
            createdAt = "2026-12-12",
            content = "شرح علاجي مركز لمفهوم حساب الكثافة",
            status = DraftStatus.APPROVED.id,
            version = 1
        )
        val summary = RemediationEvidenceSummary(
            weakConceptsCount = 1,
            weakConceptTitles = listOf("حساب الكثافة"),
            assessmentsAnalyzedCount = 1,
            failedAssessmentsCount = 1,
            teacherFeedbackCount = 1,
            recurringMistakesCount = 1,
            promptSection = "أدلة مجهولة الهوية",
            previewText = "مفاهيم تحتاج تعزيزاً: حساب الكثافة (25%)"
        )

        val alice = LearnerProfile(userId = "learner-alice", displayName = "أليس")
        val bob = LearnerProfile(userId = "learner-bob", displayName = "باسم")
        var currentTask by mutableStateOf(TaskType.REMEDIATION)
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    Box(modifier = Modifier.width(600.dp).height(900.dp)) {
                        StudioScreen(
                            selectedLesson = lesson,
                            workspaceBooks = listOf(
                                BookRef(
                                    bookKey = lesson.bookKey,
                                    title = lesson.bookTitle,
                                    subjectKey = lesson.subjectKey,
                                    relativePath = "sci.pdf",
                                    lessonsCount = 1
                                )
                            ),
                            workspaceLessons = listOf(lesson),
                            task = currentTask,
                            questionCount = 5,
                            selectedQuestionTypeIds = listOf(QuestionType.MCQ.id),
                            questionLanguage = "ar",
                            questionStyle = "متنوعة",
                            questionDifficulty = QuestionDifficulty.MEDIUM,
                            attachPdfPages = false,
                            sourceText = "نص الدرس المعتمد",
                            extraInstructions = "",
                            generatedResult = draft.content,
                            packageSourcePages = "",
                            lessonDrafts = listOf(draft.copy(targetLearnerId = alice.userId)),
                            lessonPackages = emptyList(),
                            isBusy = false,
                            activeDraftId = draft.id,
                            activeDraftStatus = DraftStatus.APPROVED,
                            remediationEvidenceSummary = summary,
                            includeAssessmentEvidenceForRemediation = includeEvidence,
                            onToggleIncludeAssessmentEvidenceForRemediation = { includeEvidence = !includeEvidence },
                            availableLearners = listOf(alice, bob),
                            activeLearner = alice,
                            onSelectLearner = {},
                            onBackToLibrary = {},
                            onSelectTask = { currentTask = it },
                            onQuestionCountChange = {},
                            onQuestionTypesChange = {},
                            onQuestionLanguageChange = {},
                            onQuestionStyleChange = {},
                            onQuestionDifficultyChange = {},
                            onToggleAttachPdfPages = {},
                            onSourceChange = {},
                            onExtraChange = {},
                            onGeneratedResultChange = {},
                            onPackageSourcePagesChange = {},
                            onGenerate = {},
                            onSaveEditedDraft = {},
                            onSaveToQuestionBank = {},
                            onApproveDraft = {},
                            onPublishDraft = { publishedIds += it },
                            onLoadDraft = {},
                            onDeleteDraft = {},
                            onPickInteractivePackage = {},
                            onPreviewPackage = { _, _ -> },
                            onPublishPackage = {},
                            onDeletePackage = {}
                        )
                    }
                }
            }
        }

        // Compose tab displays mandatory remediation evidence card, learner switcher, & preview
        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_remediation_evidence_card"))
        composeRule.onNodeWithTag("studio_remediation_evidence_card").assertIsDisplayed()
        composeRule.onNodeWithTag("studio_remediation_evidence_mandatory_badge").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("studio_remediation_learner_dropdown").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("remediation_evidence_preview_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("remediation_evidence_preview_text").performScrollTo().assertIsDisplayed()

        // Optional toggle appears for DIFFICULTY_ADAPTER (while REMEDIATION stays mandatory)
        currentTask = TaskType.DIFFICULTY_ADAPTER
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("toggle_remediation_assessment_evidence").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertFalse(includeEvidence)
        currentTask = TaskType.REMEDIATION
        composeRule.waitForIdle()

        // No developer jargon shown in Studio UI
        composeRule.onAllNodesWithText("Firestore", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("Edu Studio", substring = true).assertCountEquals(0)

        // Output tab exposes StudioPublishLifecycleBar, per-learner draft badge, and Publish CTA
        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_tab_output"))
        composeRule.onNodeWithTag("studio_tab_output").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_publish_lifecycle_bar"))
        composeRule.onNodeWithTag("studio_publish_lifecycle_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("publish_active_draft_button").performScrollTo().performClick()
        assertEquals(listOf("rem-draft-ui"), publishedIds)
    }

    @Test
    fun studentStudyDialogDisplaysPublishedRemediationScopedToActiveLearnerAndHidesOthers() {
        val lesson = sampleLesson()
        val aliceDraft = DraftRecord(
            id = "pub-rem-alice",
            workspaceId = lesson.workspaceId,
            grade = lesson.grade,
            bookKey = lesson.bookKey,
            unitKey = lesson.unitKey,
            lessonKey = lesson.lessonKey,
            task = TaskType.REMEDIATION,
            title = "خطة علاجية لأليس",
            provider = "GEMINI",
            model = "gemini-2.5-flash",
            createdAt = "2026-12-12",
            content = "شرح علاجي مبسط لمفهوم الكثافة",
            status = DraftStatus.PUBLISHED.id,
            version = 2,
            targetLearnerId = LearnerProfile.DEFAULT_USER_ID
        )
        val bobDraft = aliceDraft.copy(
            id = "pub-rem-bob",
            title = "خطة علاجية لباسم",
            content = "علاج خاص بمفهوم الحجم لطالب آخر",
            targetLearnerId = "learner-bob"
        )
        val legacyUnscopedDraft = aliceDraft.copy(
            id = "pub-rem-unscoped",
            title = "خطة عامة قديمة",
            content = "محتوى عام غير مرتبط بتقييم طالب",
            targetLearnerId = ""
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    Box(modifier = Modifier.width(420.dp).height(900.dp)) {
                        StudentStudyDialog(
                            lesson = lesson,
                            drafts = listOf(aliceDraft, bobDraft, legacyUnscopedDraft),
                            packages = emptyList(),
                            lessonQuestions = emptyList(),
                            isCompleted = false,
                            activeLearnerId = LearnerProfile.DEFAULT_USER_ID,
                            showAdminShortcuts = false,
                            onSubmitLessonQuiz = { _, _ -> },
                            onDismiss = {}
                        )
                    }
                }
            }
        }

        // No "Studio" jargon in student study view
        composeRule.onAllNodesWithText("Studio", substring = true).assertCountEquals(0)

        // Explanation & Remediation tab renders ONLY active learner's remediation draft
        composeRule.onNodeWithTag("student_study_tab_2").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("student_study_remediation_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("مسار التقوية المخصّص لك", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("شرح علاجي مبسط لمفهوم الكثافة", substring = true).assertIsDisplayed()
        composeRule.onAllNodesWithText("علاج خاص بمفهوم الحجم لطالب آخر", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("محتوى عام غير مرتبط بتقييم طالب", substring = true).assertCountEquals(0)

        // Quiz tab renders EmptyQuizSafeguardBanner alongside empty quiz card
        composeRule.onNodeWithTag("student_study_tab_3").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("student_study_empty_quiz_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("lesson_quiz_empty_card").assertIsDisplayed()
    }

    @Test
    fun mainViewModelBlocksRemediationWithoutAssessmentAndIsolatesPerStudentDrafts() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "rem-isolation-vm-test-${System.nanoTime()}.db"
        val db = Room.databaseBuilder(context, EduMiniDatabase::class.java, dbName)
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()
        val repo = EduMiniRepository(
            dao = db.eduMiniDao(),
            providerStorage = ProviderStorage(context),
            workspaceImporter = WorkspaceImporter(context),
            aiGenerationService = AiGenerationService(),
            pdfBookSplitter = PdfBookSplitter(context),
            interactivePackageImporter = InteractivePackageImporter(context),
            appContext = context,
            roomDatabase = db,
            curriculumCatalogDao = db.curriculumCatalogDao()
        )
        try {
            val dao = db.eduMiniDao()
            val lesson = sampleLesson()
            dao.insertWorkspace(
                WorkspaceEntity(
                    workspaceId = lesson.workspaceId,
                    gradeKey = lesson.grade,
                    rootPath = lesson.rootPath,
                    title = "الصف السابع",
                    filesCount = 1,
                    warningsJson = "[]",
                    importedAt = 100L
                )
            )
            dao.insertBooks(
                listOf(
                    BookEntity(
                        workspaceId = lesson.workspaceId,
                        bookKey = lesson.bookKey,
                        editionKey = "2026",
                        title = lesson.bookTitle,
                        subjectKey = lesson.subjectKey,
                        componentKey = null,
                        relativePath = "sci.pdf",
                        lessonsCount = 1
                    )
                )
            )
            dao.insertWorkspaceUnits(
                listOf(
                    WorkspaceUnitEntity(
                        workspaceId = lesson.workspaceId,
                        bookKey = lesson.bookKey,
                        unitKey = lesson.unitKey,
                        title = lesson.unitTitle,
                        partKey = lesson.partKey,
                        sortOrder = 1,
                        sourceIndexPath = ""
                    )
                )
            )
            dao.insertLessons(
                listOf(
                    LessonEntity(
                        workspaceId = lesson.workspaceId,
                        grade = lesson.grade,
                        rootPath = lesson.rootPath,
                        bookKey = lesson.bookKey,
                        bookTitle = lesson.bookTitle,
                        subjectKey = lesson.subjectKey,
                        componentKey = null,
                        unitKey = lesson.unitKey,
                        unitTitle = lesson.unitTitle,
                        lessonKey = lesson.lessonKey,
                        title = lesson.title,
                        partKey = lesson.partKey,
                        pageRange = null,
                        pdfPageStart = 10,
                        pdfPageEnd = 15,
                        sortOrder = 1
                    )
                )
            )
            dao.insertQuestions(
                listOf(
                    QuestionEntity(
                        id = "q-mass",
                        workspaceId = lesson.workspaceId,
                        gradeKey = lesson.grade,
                        bookKey = lesson.bookKey,
                        unitKey = lesson.unitKey,
                        lessonKey = lesson.lessonKey,
                        lessonTitle = lesson.title,
                        type = QuestionType.MCQ.id,
                        prompt = "ما تعريف الكتلة؟",
                        optionsJson = "[\"مقدار المادة\",\"الحجم\"]",
                        correctAnswer = "مقدار المادة",
                        rationale = "الكتلة مقدار ما يحتويه الجسم من مادة",
                        difficulty = QuestionDifficulty.EASY.id,
                        sourcePages = "10",
                        fingerprint = "fp-mass",
                        reviewed = true,
                        createdAt = "2026-12-12T00:00:00Z",
                        conceptTag = "مفهوم الكتلة",
                        sourceType = QuestionSourceType.AI_GENERATED.id
                    ),
                    QuestionEntity(
                        id = "q-volume",
                        workspaceId = lesson.workspaceId,
                        gradeKey = lesson.grade,
                        bookKey = lesson.bookKey,
                        unitKey = lesson.unitKey,
                        lessonKey = lesson.lessonKey,
                        lessonTitle = lesson.title,
                        type = QuestionType.MCQ.id,
                        prompt = "ما وحدة الحجم؟",
                        optionsJson = "[\"سم3\",\"كغم\"]",
                        correctAnswer = "سم3",
                        rationale = "الحجم يقاس بالسنتيمتر المكعب",
                        difficulty = QuestionDifficulty.EASY.id,
                        sourcePages = "11",
                        fingerprint = "fp-vol",
                        reviewed = true,
                        createdAt = "2026-12-12T00:00:00Z",
                        conceptTag = "قياس الحجم",
                        sourceType = QuestionSourceType.AI_GENERATED.id
                    )
                )
            )
            dao.upsertUserAccount(
                UserAccountEntity(
                    userId = "learner-a",
                    role = UserAccountEntity.ROLE_LEARNER,
                    displayName = "الطالب الأول",
                    enrolledGradeKey = "G07",
                    createdAt = "2026-12-12T00:00:00Z",
                    updatedAt = "2026-12-12T00:00:00Z"
                )
            )
            dao.upsertUserAccount(
                UserAccountEntity(
                    userId = "learner-b",
                    role = UserAccountEntity.ROLE_LEARNER,
                    displayName = "الطالب الثاني",
                    enrolledGradeKey = "G07",
                    createdAt = "2026-12-12T00:00:00Z",
                    updatedAt = "2026-12-12T00:00:00Z"
                )
            )
            dao.insertQuestionAttempts(
                listOf(
                    QuestionAttemptEntity(
                        id = "att-a-1",
                        workspaceId = lesson.workspaceId,
                        userId = "learner-a",
                        questionId = "q-mass",
                        conceptTag = "مفهوم الكتلة",
                        selectedAnswer = "الحجم",
                        isCorrect = false,
                        sourceMode = "lesson_quiz",
                        answeredAt = "2026-12-12T10:00:00Z"
                    ),
                    QuestionAttemptEntity(
                        id = "att-b-1",
                        workspaceId = lesson.workspaceId,
                        userId = "learner-b",
                        questionId = "q-volume",
                        conceptTag = "قياس الحجم",
                        selectedAnswer = "كغم",
                        isCorrect = false,
                        sourceMode = "lesson_quiz",
                        answeredAt = "2026-12-12T10:05:00Z"
                    )
                )
            )

            // No-evidence learner cannot generate REMEDIATION
            val vm = MainViewModel(
                repository = repo,
                firestoreSync = FirestoreSyncRepository(null),
                currentUserId = "admin-1",
                isCloudAuthenticated = false
            )
            vm.selectRole(UserRole.ADMIN)
            vm.selectWorkspace(lesson.workspaceId)
            vm.openLessonQuestionsInStudio(lesson, TaskType.REMEDIATION)
            vm.updateSourceText("نص درس الكثافة المعتمد")
            vm.addLearnerProfile("الطالب الجديد", "G07")
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            delay(100)
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()

            vm.generateContent()
            val alert = vm.uiState.value.alert
            assertEquals("يتطلب نتائج تقييم المتعلّم", alert?.title)
            assertFalse(vm.uiState.value.isGenerationModelPickerOpen)

            // Different students persist independent v1 remediation drafts scoped by targetLearnerId
            val draftA = repo.persistDraft(
                workspaceId = lesson.workspaceId,
                lesson = lesson,
                task = TaskType.REMEDIATION,
                providerLabel = "GEMINI",
                model = "gemini-2.5-flash",
                text = "تقوية الكتلة للطالب أ",
                title = "تقوية الكتلة",
                sourceText = "نص",
                status = DraftStatus.PUBLISHED,
                targetLearnerId = "learner-a"
            )
            val draftB = repo.persistDraft(
                workspaceId = lesson.workspaceId,
                lesson = lesson,
                task = TaskType.REMEDIATION,
                providerLabel = "GEMINI",
                model = "gemini-2.5-flash",
                text = "تقوية الحجم للطالب ب",
                title = "تقوية الحجم",
                sourceText = "نص",
                status = DraftStatus.PUBLISHED,
                targetLearnerId = "learner-b"
            )
            assertEquals(1, draftA.version)
            assertEquals(1, draftB.version)
            assertEquals("learner-a", draftA.targetLearnerId)
            assertEquals("learner-b", draftB.targetLearnerId)

            val storedDraftA = repo.getDraft(draftA.id)!!
            val storedDraftB = repo.getDraft(draftB.id)!!
            assertEquals("learner-a", storedDraftA.targetLearnerId)
            assertEquals("learner-b", storedDraftB.targetLearnerId)
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }
}
