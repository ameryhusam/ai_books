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
import androidx.compose.ui.test.onAllNodesWithTag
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
import com.example.data.ai.BookIndexPromptRegistry
import com.example.data.local.CurriculumCatalogSeedCallback
import com.example.data.local.EduMiniDatabase
import com.example.data.packageimport.InteractivePackageImporter
import com.example.data.repository.EduMiniRepository
import com.example.data.security.ProviderStorage
import com.example.data.workspace.PdfBookSplitter
import com.example.data.workspace.WorkspaceImporter
import com.example.model.BookRef
import com.example.model.DraftRecord
import com.example.model.DraftStatus
import com.example.model.LessonRef
import com.example.model.QuestionDifficulty
import com.example.model.QuestionType
import com.example.model.TaskType
import com.example.ui.components.StudentStudyDialog
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.EduMiniTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class InteractiveLessonDeckAndStudioTracksTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun createTempEnv(context: Context, dbName: String): Pair<EduMiniDatabase, EduMiniRepository> {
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
        return db to repo
    }

    private fun sampleLesson(): LessonRef = LessonRef(
        grade = "G05",
        rootPath = "/tmp/ws_deck",
        bookKey = "G05_2026_SCI_COURSE_P01",
        bookTitle = "العلوم",
        subjectKey = "SCI",
        unitKey = "U01",
        unitTitle = "المادة وتغيراتها",
        lessonKey = "L02",
        title = "حالات المادة",
        workspaceId = "ws_deck"
    )

    @Test
    fun studentStudyDialogInteractiveDeckEngagesLearnerAndTracksCheckpoints() {
        val lesson = sampleLesson()
        val interactiveJson = """
            {
              "schemaVersion": 1,
              "title": "رحلة حالات المادة الثلاث",
              "objective": "يميز الطالب بين الحالة الصلبة والسائلة والغازية",
              "introduction": "تتغير حالة المادة بتغير درجة الحرارة.",
              "sections": [
                {
                  "id": "sec_solid",
                  "title": "الحالة الصلبة",
                  "conceptTag": "المادة الصلبة",
                  "explanation": "الجسيمات متقاربة وتهتز في موضعها فقط.",
                  "visualType": "diagram",
                  "visualDescription": "مكعب ثلج تتراص جزيئاته بانتظام.",
                  "workedExample": "الحديد يحافظ على شكله عند نقله إلى وعاء آخر.",
                  "checkpoint": {
                    "question": "أي العبارات تصف المادة الصلبة بدقة؟",
                    "options": ["لها شكل ثابت وحجم ثابت", "تأخذ شكل الوعاء دائماً"],
                    "answer": "لها شكل ثابت وحجم ثابت"
                  }
                },
                {
                  "id": "sec_liquid",
                  "title": "الحالة السائلة",
                  "conceptTag": "المادة السائلة",
                  "explanation": "الجسيمات متقاربة لكنها تنزلق فوق بعضها.",
                  "visualType": "comparison",
                  "visualDescription": "سكب الماء من كأس إلى دورق.",
                  "workedExample": "العصير يأخذ شكل الإناء مع ثبات حجمه.",
                  "checkpoint": {
                    "question": "ما الذي يتغير في السائل عند نقله لإناء أوسع؟",
                    "options": ["شكله", "حجمه"],
                    "answer": "شكله"
                  }
                }
              ],
              "keyPoints": [
                "الصلب ثابت الشكل والحجم",
                "السائل ثابت الحجم متغير الشكل",
                "الغاز متغير الشكل والحجم"
              ],
              "summary": "تتحدد حالة المادة بقوة التجاذب بين جسيماتها.",
              "bookQuestionIds": []
            }
        """.trimIndent()
        val publishedInteractive = DraftRecord(
            id = "d_interactive_1",
            workspaceId = "ws_deck",
            grade = "G05",
            bookKey = lesson.bookKey,
            unitKey = lesson.unitKey,
            lessonKey = lesson.lessonKey,
            task = TaskType.INTERACTIVE_LESSON,
            title = lesson.title,
            provider = "gemini",
            model = "gemini-2.5-flash",
            createdAt = "2026-12-11",
            content = interactiveJson,
            status = DraftStatus.PUBLISHED.id,
            version = 1
        )
        val answeredCheckpoints = mutableListOf<Triple<String, Boolean, String>>()

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    Box(modifier = Modifier.width(420.dp).height(900.dp)) {
                        StudentStudyDialog(
                            lesson = lesson,
                            drafts = listOf(publishedInteractive),
                            packages = emptyList(),
                            lessonQuestions = emptyList(),
                            isCompleted = false,
                            showAdminShortcuts = false,
                            onSubmitLessonQuiz = { _, _ -> },
                            onInteractiveQuestionAnswered = { prompt, _, _, _, isCorrect, _, sourceMode ->
                                answeredCheckpoints += Triple(prompt, isCorrect, sourceMode)
                            },
                            onDismiss = {}
                        )
                    }
                }
            }
        }

        // Open Interactive Lesson tab (tab 1) -> starts in Focused Card Deck mode on Card 1 of 4
        composeRule.onNodeWithTag("student_study_tab_1").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("study_interactive_progress_bar").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("البطاقة 1 من 4", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("study_interactive_hero_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("study_interactive_core_highlights").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithTag("study_interactive_section_0").assertCountEquals(0)

        // Advance to Station 0
        composeRule.onNodeWithTag("study_interactive_next_card_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("study_interactive_section_0").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("الحالة الصلبة").performScrollTo().assertIsDisplayed()

        // Active recall: worked example hidden initially, revealed on click
        composeRule.onAllNodesWithText("الحديد يحافظ على شكله عند نقله إلى وعاء آخر.").assertCountEquals(0)
        composeRule.onNodeWithTag("study_worked_example_toggle_0").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("الحديد يحافظ على شكله عند نقله إلى وعاء آخر.").performScrollTo().assertIsDisplayed()

        // Answer interactive checkpoint & confirm progress pill increments
        composeRule.onNodeWithTag("checkpoint_option_0_0").performScrollTo().performClick()
        composeRule.onNodeWithTag("checkpoint_submit_0").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(1, answeredCheckpoints.size)
        assertTrue(answeredCheckpoints.first().second)
        assertEquals("interactive_lesson_checkpoint", answeredCheckpoints.first().third)
        composeRule.onNodeWithText("تحقق الفهم: 1/2", substring = true).performScrollTo().assertIsDisplayed()

        // Jump to Summary card & toggle Full Lesson mode
        composeRule.onNodeWithTag("study_interactive_step_chip_3").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("study_interactive_summary_card").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("study_interactive_mode_full").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("study_interactive_section_0").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("study_interactive_section_1").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun studioExposesLessonIntakeControlsInComposeAndSourceTabsEvenWithoutGeneratedOutput() {
        val lesson = sampleLesson()
        var savedFromGeneratedCalls = mutableListOf<Boolean>()
        var loadStoredCalls = 0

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
                            studioGenerationMode = StudioGenerationMode.SINGLE_LESSON,
                            workspaceLessons = listOf(lesson),
                            task = TaskType.QUESTIONS,
                            questionCount = 5,
                            selectedQuestionTypeIds = listOf(QuestionType.MCQ.id),
                            questionLanguage = "ar",
                            questionStyle = "متنوعة",
                            questionDifficulty = QuestionDifficulty.MEDIUM,
                            attachPdfPages = false,
                            sourceText = "نص الدرس المضاف يدوياً لاختبار الحفظ",
                            extraInstructions = "",
                            generatedResult = "",
                            packageSourcePages = "",
                            lessonDrafts = emptyList(),
                            lessonPackages = emptyList(),
                            currentLessonTextContent = "نص محفوظ سابق في المرجع",
                            onSaveCurrentAsLessonText = { savedFromGeneratedCalls += it },
                            onUseStoredLessonTextAsSource = { loadStoredCalls++ },
                            isBusy = false,
                            onBackToLibrary = {},
                            onSelectTask = {},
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

        // Compose tab exposes inline quick-save & quick-load even when task != LESSON_TEXT and output == ""
        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_lesson_text_intake_bar"))
        composeRule.onNodeWithTag("studio_quick_save_lesson_text_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("studio_quick_load_lesson_text_button").assertIsDisplayed().performClick()
        assertEquals(listOf(false), savedFromGeneratedCalls)
        assertEquals(1, loadStoredCalls)

        // Source & Packages tab ALSO exposes manual lesson-text save even when generatedResult == ""
        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_tab_source"))
        composeRule.onNodeWithTag("studio_tab_source").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_lesson_text_management_panel"))
        composeRule.onNodeWithTag("studio_save_source_lesson_text_button").assertIsDisplayed().performClick()
        composeRule.onAllNodesWithTag("studio_save_output_lesson_text_button").assertCountEquals(0)
        assertEquals(listOf(false, false), savedFromGeneratedCalls)
    }

    @Test
    fun studioDifferentiatesRemediationInteractiveContentAndQuestionBankTracks() {
        val lesson = sampleLesson()
        var activeTask by mutableStateOf(TaskType.REMEDIATION)

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    Box(modifier = Modifier.width(600.dp).height(900.dp)) {
                        StudioScreen(
                            selectedLesson = lesson,
                            studioGenerationMode = StudioGenerationMode.SINGLE_LESSON,
                            workspaceLessons = listOf(lesson),
                            task = activeTask,
                            questionCount = 5,
                            selectedQuestionTypeIds = listOf(QuestionType.MCQ.id),
                            questionLanguage = "ar",
                            questionStyle = "متنوعة",
                            questionDifficulty = QuestionDifficulty.MEDIUM,
                            attachPdfPages = false,
                            sourceText = "نص الدرس",
                            extraInstructions = "",
                            generatedResult = "",
                            packageSourcePages = "",
                            lessonDrafts = emptyList(),
                            lessonPackages = emptyList(),
                            isBusy = false,
                            onBackToLibrary = {},
                            onSelectTask = { activeTask = it },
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

        // 1) Remediation track
        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_task_role_card"))
        composeRule.onNodeWithText("المسار العلاجي التكيفي").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("لا يضيف أسئلة إلى بنك الأسئلة الرسمي", substring = true).performScrollTo().assertIsDisplayed()

        // 2) Interactive lesson track
        composeRule.runOnIdle { activeTask = TaskType.INTERACTIVE_LESSON }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_task_role_card"))
        composeRule.onNodeWithText("المسار التفاعلي للطالب").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("لا يكرّر بنك الأسئلة أو تقارير العلاج", substring = true).performScrollTo().assertIsDisplayed()

        // 3) Question bank track
        composeRule.runOnIdle { activeTask = TaskType.QUESTIONS }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_task_role_card"))
        composeRule.onNodeWithText("مسار بنك الأسئلة والاجتياز").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("منفصل تماماً عن شرح البطاقات التفاعلية والعلاج", substring = true).performScrollTo().assertIsDisplayed()

        // 4) Lesson text track
        composeRule.runOnIdle { activeTask = TaskType.LESSON_TEXT }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_task_role_card"))
        composeRule.onNodeWithText("المسار المرجعي").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("مرجع نص الدرس المعتمد", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun promptRegistryEnforcesClearTrackSeparationWithoutStudentPii() {
        val lesson = sampleLesson()
        val remediationPrompt = BookIndexPromptRegistry.assemblePrompt(
            lesson = lesson,
            task = TaskType.REMEDIATION,
            source = "مفهوم الكثافة",
            extra = ""
        )
        val interactivePrompt = BookIndexPromptRegistry.assemblePrompt(
            lesson = lesson,
            task = TaskType.INTERACTIVE_LESSON,
            source = "مفهوم الكثافة",
            extra = ""
        )
        val questionPrompt = BookIndexPromptRegistry.assemblePrompt(
            lesson = lesson,
            task = TaskType.QUESTIONS,
            source = "مفهوم الكثافة",
            extra = ""
        )
        val lessonTextPrompt = BookIndexPromptRegistry.assemblePrompt(
            lesson = lesson,
            task = TaskType.LESSON_TEXT,
            source = "مفهوم الكثافة",
            extra = ""
        )

        assertTrue(remediationPrompt.contains("قيد إلزامي (المحتوى العلاجي)"))
        assertTrue(remediationPrompt.contains("دون أي أسماء أو بيانات شخصية للطلبة"))
        assertTrue(remediationPrompt.contains("دون إنشاء عناصر بنك أسئلة رسمي"))

        assertTrue(interactivePrompt.contains("قيد إلزامي (المحتوى التفاعلي)"))
        assertTrue(interactivePrompt.contains("bookQuestionIds"))
        assertTrue(interactivePrompt.contains("خطط تقوية علاجية"))

        assertTrue(questionPrompt.contains("قيد إلزامي (بنك الأسئلة)"))
        assertTrue(questionPrompt.contains("بوابة الاجتياز"))

        assertTrue(lessonTextPrompt.contains("قيد إلزامي (مرجع نص الدرس)"))
        assertFalse(lessonTextPrompt == interactivePrompt)
    }

    @Test
    fun lessonTextDraftApprovalExtractsStructuredJsonAndPersistsToLessonTexts() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "lesson-text-approval-${System.nanoTime()}.db"
        val (db, repo) = createTempEnv(context, dbName)
        try {
            val lesson = sampleLesson()
            val structuredJson = """
                {
                  "title": "حالات المادة الثلاث",
                  "sourcePages": "10–12",
                  "sections": [
                    { "heading": "المادة الصلبة", "body": "لها شكل وحجم ثابتان." },
                    { "heading": "المادة السائلة", "body": "لها حجم ثابت وتأخذ شكل الإناء." }
                  ],
                  "plainText": "حالات المادة الثلاث"
                }
            """.trimIndent()
            val draft = repo.persistDraft(
                workspaceId = lesson.workspaceId,
                lesson = lesson,
                task = TaskType.LESSON_TEXT,
                providerLabel = "gemini",
                model = "gemini-2.5-flash",
                text = structuredJson,
                title = lesson.title,
                sourceText = "source",
                status = DraftStatus.DRAFT
            )
            repo.approveDraft(draft.id, approvedBy = "teacher_1")

            val stored = repo.observeLessonText(lesson.workspaceId, lesson).first()
            assertNotNull(stored)
            assertEquals("ai_approved", stored?.extractionMethod)
            assertTrue(stored!!.content.contains("حالات المادة الثلاث"))
            assertTrue(stored.content.contains("## المادة الصلبة"))
            assertTrue(stored.content.contains("لها شكل وحجم ثابتان."))
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }
}
