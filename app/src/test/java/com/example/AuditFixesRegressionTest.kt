package com.example

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.LayoutDirection
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AiGenerationService
import com.example.data.ai.RemediationEvidenceBuilder
import com.example.data.firebase.FirestoreSyncRepository
import com.example.data.local.EduMiniDatabase
import com.example.data.local.PromptTemplateEntity
import com.example.data.local.QuestionResponseEntity
import com.example.data.packageimport.InteractivePackageImporter
import com.example.data.repository.EduMiniRepository
import com.example.data.security.ProviderStorage
import com.example.data.workspace.PdfBookSplitter
import com.example.data.workspace.WorkspaceImporter
import com.example.model.AssessmentAttemptRecord
import com.example.model.AssessmentKind
import com.example.model.AssessmentRecord
import com.example.model.LearnerProfile
import com.example.model.LearningProgressReport
import com.example.model.LessonRef
import com.example.model.PromptTemplateRecord
import com.example.model.ProviderType
import com.example.model.RepeatedMistakeSummary
import com.example.model.TaskType
import com.example.ui.ProviderFormState
import com.example.ui.screens.QuestionBankScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.EduMiniTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AuditFixesRegressionTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun firestoreProgressDocIdPreservesLegacyDefaultAndScopesOtherLearners() {
        val defaultId = FirestoreSyncRepository.progressDocId(
            workspaceId = "ws_01",
            bookKey = "MATH_G04",
            unitKey = "unit_01",
            lessonKey = "lesson_01",
            localLearnerId = LearnerProfile.DEFAULT_USER_ID
        )
        val blankId = FirestoreSyncRepository.progressDocId(
            workspaceId = "ws_01",
            bookKey = "MATH_G04",
            unitKey = "unit_01",
            lessonKey = "lesson_01",
            localLearnerId = ""
        )
        val learnerAId = FirestoreSyncRepository.progressDocId(
            workspaceId = "ws_01",
            bookKey = "MATH_G04",
            unitKey = "unit_01",
            lessonKey = "lesson_01",
            localLearnerId = "learner_a"
        )
        val learnerBId = FirestoreSyncRepository.progressDocId(
            workspaceId = "ws_01",
            bookKey = "MATH_G04",
            unitKey = "unit_01",
            lessonKey = "lesson_01",
            localLearnerId = "learner_b"
        )

        assertEquals(defaultId, blankId)
        assertFalse(defaultId.contains("learner_a"))
        assertNotEquals(defaultId, learnerAId)
        assertNotEquals(learnerAId, learnerBId)
    }

    @Test
    fun learnerReportEvidenceRedactsPiiAndIncludesTeacherFeedback() {
        val report = LearningProgressReport(
            questionAttemptsCount = 8,
            conceptsObserved = 3,
            firstTryAccuracyPercent = 62,
            latestAccuracyPercent = 75,
            stableConceptsPercent = 50,
            recurringMistakes = listOf(
                RepeatedMistakeSummary(
                    conceptTag = "الكسور",
                    questionPrompt = "سؤال للطالب خالد الشمري",
                    selectedAnswer = "إجابة خالد الشمري 3/4",
                    expectedAnswer = "1/2",
                    occurrences = 3,
                    lastSeenAt = "2026-12-10"
                )
            )
        )
        val assessments = listOf(
            AssessmentRecord(
                id = "a1",
                workspaceId = "ws-1",
                title = "تقييم خالد الشمري الأسبوعي",
                kind = AssessmentKind.QUIZ,
                questionIds = listOf("q1"),
                timeLimitMinutes = 15,
                passScorePercent = 70,
                createdAt = "2026-12-10"
            )
        )
        val attempts = listOf(
            AssessmentAttemptRecord(
                id = "att1",
                assessmentId = "a1",
                assessmentTitle = "تقييم خالد الشمري الأسبوعي",
                workspaceId = "ws-1",
                correctCount = 4,
                totalQuestions = 5,
                scorePercent = 80,
                passed = true,
                durationSeconds = 120,
                earnedXp = 30,
                completedAt = "2026-12-10",
                gradingStatus = "FINALIZED"
            )
        )
        val responses = listOf(
            QuestionResponseEntity(
                id = "qr1",
                workspaceId = "ws-1",
                userId = "learner-1",
                questionId = "q1",
                attemptGroupId = "g1",
                assessmentAttemptId = "att1",
                sourceMode = "timed_assessment",
                responseText = "الناتج 3/4",
                conceptIdsSnapshotJson = "[]",
                conceptTagSnapshot = "الكسور",
                maxPoints = 1.0,
                gradingStatus = "GRADED_MANUAL",
                gradingMode = "MANUAL",
                awardedPoints = 0.5,
                feedback = "أحسنت يا خالد الشمري، راجع توحيد المقامات",
                submittedAt = "2026-12-10T09:00:00Z",
                updatedAt = "2026-12-10T10:00:00Z"
            ),
            QuestionResponseEntity(
                id = "qr2",
                workspaceId = "ws-1",
                userId = "learner-1",
                questionId = "q2",
                attemptGroupId = "g1",
                assessmentAttemptId = "att1",
                sourceMode = "timed_assessment",
                responseText = "إجابة مفتوحة",
                conceptIdsSnapshotJson = "[]",
                conceptTagSnapshot = "القسمة",
                maxPoints = 1.0,
                gradingStatus = "PENDING_REVIEW",
                gradingMode = "MANUAL",
                awardedPoints = null,
                feedback = "",
                submittedAt = "2026-12-10T09:05:00Z",
                updatedAt = "2026-12-10T09:05:00Z"
            )
        )

        val text = RemediationEvidenceBuilder.buildLearnerReportEvidence(
            learningReport = report,
            assessments = assessments,
            assessmentAttempts = attempts,
            questionResponses = responses,
            knownPersonNames = listOf("خالد الشمري")
        )

        assertFalse(text.contains("خالد الشمري"))
        assertTrue(text.contains("[متعلم]"))
        assertTrue(text.contains("إجابات مفتوحة بانتظار تصحيح المعلم: 1"))
        assertTrue(text.contains("ملاحظات التصحيح المعتمدة:"))
        assertTrue(text.contains("راجع توحيد المقامات"))
    }

    @Test
    fun taskTypeContractLockCoversAllSchemaLockedTasks() {
        val locked = setOf(
            TaskType.QUESTIONS,
            TaskType.OBJECTIVES,
            TaskType.CONCEPTS,
            TaskType.SOURCE_QUESTIONS,
            TaskType.EDUCATIONAL_ACTIVITIES,
            TaskType.INTERACTIVE_LESSON,
            TaskType.CONTENT_REVIEW
        )
        TaskType.entries.forEach { task ->
            assertEquals("Mismatch for ${task.id}", task in locked, task.isContractLocked)
        }
    }

    @Test
    fun ensureDefaultPromptTemplatesUpdatesBuiltInV1WithoutOverwritingCustomizedV2() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.eduMiniDao()
            // Legacy v1 template with missing schema & format, plus user-edited v2 template
            dao.insertPromptTemplate(
                PromptTemplateEntity(
                    id = "builtin_interactive_lesson",
                    title = "درس تفاعلي قديم",
                    task = TaskType.INTERACTIVE_LESSON.id,
                    instructions = "تعليمات قديمة",
                    createdAt = "2026-01-01T00:00:00Z",
                    responseSchemaJson = "",
                    responseMappingJson = "",
                    responseFormat = "text",
                    sourceAttachmentMode = "pdf_native",
                    version = 1
                )
            )
            dao.insertPromptTemplate(
                PromptTemplateEntity(
                    id = "builtin_summary",
                    title = "ملخص مخصص للمعلم",
                    task = TaskType.SUMMARY.id,
                    instructions = "تعليمات المعلم الخاصة",
                    createdAt = "2026-01-01T00:00:00Z",
                    responseSchemaJson = "",
                    responseMappingJson = "",
                    responseFormat = "text",
                    sourceAttachmentMode = "pdf_native",
                    version = 2
                )
            )
            val repository = EduMiniRepository(
                dao = dao,
                providerStorage = ProviderStorage(context),
                workspaceImporter = WorkspaceImporter(context),
                aiGenerationService = AiGenerationService(),
                pdfBookSplitter = PdfBookSplitter(context),
                interactivePackageImporter = InteractivePackageImporter(context),
                appContext = context,
                roomDatabase = db
            )

            repository.ensureDefaultPromptTemplates()

            val all = dao.observePromptTemplates().first().associateBy { it.id }
            val syncedInteractive = all.getValue("builtin_interactive_lesson")
            assertEquals(1, syncedInteractive.version)
            assertEquals("json", syncedInteractive.responseFormat)
            assertTrue(syncedInteractive.responseSchemaJson.contains("\"sections\""))

            val syncedSourceQuestions = all.getValue("builtin_source_questions")
            assertEquals("json", syncedSourceQuestions.responseFormat)
            assertTrue(syncedSourceQuestions.responseSchemaJson.contains("\"questions\""))

            val customizedSummary = all.getValue("builtin_summary")
            assertEquals(2, customizedSummary.version)
            assertEquals("ملخص مخصص للمعلم", customizedSummary.title)
            assertEquals("تعليمات المعلم الخاصة", customizedSummary.instructions)
        } finally {
            db.close()
        }
    }

    @Test
    fun questionBankScreenUsesLocalizedStudioLabelWithoutEnglishJargon() {
        val lesson = LessonRef(
            grade = "G04",
            rootPath = "/tmp/ws",
            bookKey = "MATH",
            bookTitle = "الرياضيات",
            subjectKey = "MATH",
            unitKey = "u1",
            unitTitle = "الوحدة الأولى",
            lessonKey = "l1",
            title = "الجمع",
            workspaceId = "ws-1"
        )
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    QuestionBankScreen(
                        questions = emptyList(),
                        selectedLesson = lesson,
                        hasWorkspace = true,
                        onAddManualQuestion = { _, _, _, _, _, _, _ -> },
                        onToggleReviewed = { _, _ -> },
                        onDeleteQuestion = {},
                        onQuizCompleted = { _, _, _, _ -> },
                        onOpenStudio = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("question_bank_list")
            .performScrollToNode(hasAnyDescendant(hasText("الذهاب إلى استوديو المحتوى للتوليد")))
        composeRule.onNodeWithText("الذهاب إلى استوديو المحتوى للتوليد").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithText("Studio", substring = true).assertCountEquals(0)
    }

    @Test
    fun settingsScreenHidesSchemaAndMappingInputsForContractLockedTasks() {
        val lockedTpl = PromptTemplateRecord(
            id = "tpl_locked",
            title = "قالب الدرس التفاعلي",
            task = TaskType.INTERACTIVE_LESSON,
            instructions = "وصف مختصر",
            isBuiltIn = true,
            responseSchemaJson = "{\"type\":\"OBJECT\"}",
            responseFormat = "json"
        )
        val openTpl = PromptTemplateRecord(
            id = "tpl_open",
            title = "قالب شرح مفتوح",
            task = TaskType.EXPLANATION,
            instructions = "اشرح ببساطة",
            isBuiltIn = false,
            responseSchemaJson = "",
            responseFormat = "text"
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    SettingsScreen(
                        form = ProviderFormState(),
                        providers = emptyList(),
                        selectedProvider = ProviderType.GEMINI,
                        modelCatalog = emptyList(),
                        onSelectDefaultProvider = {},
                        recentRuns = emptyList(),
                        promptTemplates = listOf(lockedTpl, openTpl),
                        onBackToLibrary = {},
                        onSelectProviderType = {},
                        onBaseUrlChange = {},
                        onApiKeyChange = {},
                        onAddOrUpdateProvider = {},
                        onToggleProvider = {},
                        onMoveProvider = { _, _ -> },
                        onDeleteProvider = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("settings_lazy_list")
            .performScrollToNode(hasTestTag("settings_group_prompt_templates"))
        composeRule.onNodeWithTag("settings_group_prompt_templates").performClick()
        composeRule.waitForIdle()

        // By default newTplTask is EXPLANATION (unlocked) -> schema input exists
        composeRule.onNodeWithTag("settings_lazy_list")
            .performScrollToNode(hasAnyDescendant(hasTestTag("new_template_response_schema_input")))
        composeRule.onNodeWithTag("new_template_response_schema_input").assertExists()

        // Edit the contract-locked INTERACTIVE_LESSON template -> schema & mapping inputs hidden
        composeRule.onAllNodesWithText("تعديل")[0].performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("new_template_response_schema_input").assertCountEquals(0)
        composeRule.onAllNodesWithTag("new_template_response_mapping_input").assertCountEquals(0)
        composeRule.onNodeWithText("مخطط هذه المهمة مقفل ومُدار تلقائياً من عقد النظام المعتمد لضمان دقة البنية.")
            .performScrollTo()
            .assertIsDisplayed()
    }
}
